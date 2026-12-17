package com.example.data.remote

import com.example.model.Candle
import com.example.model.Timeframe
import com.example.model.TradingInstrument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.min

open class DerivApiClient(
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) {

    open suspend fun fetchCandles(
        instrument: TradingInstrument,
        timeframe: Timeframe,
        appId: String,
        apiToken: String
    ): Result<MarketCandlesPayload> = withContext(Dispatchers.IO) {
        val cleanAppId = appId.trim().ifEmpty { "1089" }
        val cleanToken = apiToken.trim()
        val (granularitySec, resampleFactor) = mapDerivGranularity(timeframe)
        val countToRequest = (200 * resampleFactor).coerceAtMost(1000)

        try {
            withTimeout(22_000L) {
                suspendCancellableCoroutine { cont ->
                    val url = "wss://ws.derivws.com/websockets/v3?app_id=$cleanAppId"
                    val request = Request.Builder().url(url).build()
                    var wsRef: WebSocket? = null
                    var settled = false

                    fun finish(result: Result<MarketCandlesPayload>) {
                        if (!settled && cont.isActive) {
                            settled = true
                            wsRef?.close(1000, "done")
                            cont.resume(result)
                        }
                    }

                    val listener = object : WebSocketListener() {
                        override fun onOpen(webSocket: WebSocket, response: Response) {
                            if (cleanToken.isNotEmpty()) {
                                val authPayload = JSONObject().put("authorize", cleanToken)
                                webSocket.send(authPayload.toString())
                            } else {
                                sendCandlesRequest(webSocket, instrument.derivSymbol, granularitySec, countToRequest)
                            }
                        }

                        override fun onMessage(webSocket: WebSocket, text: String) {
                            try {
                                val json = JSONObject(text)
                                val errorObj = json.optJSONObject("error")
                                if (errorObj != null) {
                                    val msg = errorObj.optString("message", "خطأ من خادم Deriv")
                                    finish(Result.failure(IllegalStateException("Deriv: $msg")))
                                    return
                                }

                                when (json.optString("msg_type")) {
                                    "authorize" -> {
                                        sendCandlesRequest(webSocket, instrument.derivSymbol, granularitySec, countToRequest)
                                    }
                                    "candles" -> {
                                        val arr = json.optJSONArray("candles")
                                        if (arr == null || arr.length() == 0) {
                                            finish(Result.failure(IllegalStateException("لم يرجع Deriv شموعاً للرمز ${instrument.symbol}.")))
                                            return
                                        }

                                        val sdf = SimpleDateFormat("HH:mm", Locale.US).apply {
                                            timeZone = TimeZone.getDefault()
                                        }
                                        val dateSdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                            timeZone = TimeZone.getDefault()
                                        }

                                        val rawCandles = ArrayList<Candle>(arr.length())
                                        for (i in 0 until arr.length()) {
                                            val item = arr.optJSONObject(i) ?: continue
                                            val epoch = item.optLong("epoch", 0L)
                                            val o = item.optDouble("open", Double.NaN)
                                            val h = item.optDouble("high", Double.NaN)
                                            val l = item.optDouble("low", Double.NaN)
                                            val c = item.optDouble("close", Double.NaN)
                                            if (o.isNaN() || h.isNaN() || l.isNaN() || c.isNaN()) continue

                                            val dt = Date(epoch * 1000L)
                                            val label = if (timeframe in listOf(Timeframe.D1, Timeframe.W1, Timeframe.MN1)) {
                                                dateSdf.format(dt)
                                            } else {
                                                sdf.format(dt)
                                            }
                                            rawCandles.add(Candle(datetime = label, open = o, high = h, low = l, close = c, volume = 0.0))
                                        }

                                        val candles = if (resampleFactor > 1) {
                                            rawCandles.chunked(resampleFactor).map { grp ->
                                                var maxH = Double.MIN_VALUE
                                                var minL = Double.MAX_VALUE
                                                grp.forEach {
                                                    maxH = max(maxH, it.high)
                                                    minL = min(minL, it.low)
                                                }
                                                Candle(
                                                    datetime = grp.last().datetime,
                                                    open = grp.first().open,
                                                    high = maxH,
                                                    low = minL,
                                                    close = grp.last().close,
                                                    volume = 0.0
                                                )
                                            }
                                        } else {
                                            rawCandles
                                        }.takeLast(200)

                                        if (candles.size < 30) {
                                            finish(Result.failure(IllegalStateException("عدد شموع Deriv (${candles.size}) غير كافٍ للتحليل.")))
                                        } else {
                                            finish(Result.success(MarketCandlesPayload(candles = candles, sourceBadge = "Live Price from: Deriv")))
                                        }
                                    }
                                }
                            } catch (e: Exception) {
                                finish(Result.failure(IllegalStateException("تعذر قراءة بيانات Deriv: ${e.localizedMessage}")))
                            }
                        }

                        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                            finish(Result.failure(IllegalStateException("تعذر الاتصال بخادم Deriv WebSocket. تحقق من الإنترنت و App ID.")))
                        }
                    }

                    wsRef = okHttpClient.newWebSocket(request, listener)
                    cont.invokeOnCancellation {
                        wsRef?.cancel()
                    }
                }
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("انتهت مهلة الاتصال بخادم Deriv أو حدث خطأ في الشبكة."))
        }
    }

    open suspend fun fetchLatestSpotClose(
        instrument: TradingInstrument,
        appId: String = "1089",
        apiToken: String = ""
    ): Double? = withContext(Dispatchers.IO) {
        val cleanAppId = appId.trim().ifEmpty { "1089" }
        val cleanToken = apiToken.trim()
        runCatching {
            withTimeout(5_000L) {
                suspendCancellableCoroutine<Double?> { cont ->
                    val url = "wss://ws.derivws.com/websockets/v3?app_id=$cleanAppId"
                    val request = Request.Builder().url(url).build()
                    var wsRef: WebSocket? = null
                    var settled = false

                    fun finish(price: Double?) {
                        if (!settled && cont.isActive) {
                            settled = true
                            wsRef?.close(1000, "done")
                            cont.resume(price)
                        }
                    }

                    val listener = object : WebSocketListener() {
                        override fun onOpen(webSocket: WebSocket, response: Response) {
                            if (cleanToken.isNotEmpty()) {
                                webSocket.send(JSONObject().put("authorize", cleanToken).toString())
                            } else {
                                sendCandlesRequest(webSocket, instrument.derivSymbol, 60, 2)
                            }
                        }

                        override fun onMessage(webSocket: WebSocket, text: String) {
                            runCatching {
                                val json = JSONObject(text)
                                if (json.optJSONObject("error") != null) {
                                    finish(null)
                                    return
                                }
                                when (json.optString("msg_type")) {
                                    "authorize" -> sendCandlesRequest(webSocket, instrument.derivSymbol, 60, 2)
                                    "candles" -> {
                                        val arr = json.optJSONArray("candles")
                                        val last = if (arr != null && arr.length() > 0) {
                                            arr.optJSONObject(arr.length() - 1)?.optDouble("close", Double.NaN)
                                        } else {
                                            null
                                        }
                                        finish(if (last != null && !last.isNaN() && last > 0.0) last else null)
                                    }
                                }
                            }.onFailure { finish(null) }
                        }

                        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                            finish(null)
                        }
                    }

                    wsRef = okHttpClient.newWebSocket(request, listener)
                    cont.invokeOnCancellation { wsRef?.cancel() }
                }
            }
        }.getOrNull()
    }

    suspend fun testConnection(appId: String, apiToken: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanAppId = appId.trim()
        val cleanToken = apiToken.trim()
        if (cleanAppId.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("يرجى إدخال Deriv App ID أولاً (مثال: 1089)."))
        }

        try {
            withTimeout(18_000L) {
                suspendCancellableCoroutine { cont ->
                    val url = "wss://ws.derivws.com/websockets/v3?app_id=$cleanAppId"
                    val request = Request.Builder().url(url).build()
                    var wsRef: WebSocket? = null
                    var settled = false

                    fun finish(res: Result<String>) {
                        if (!settled && cont.isActive) {
                            settled = true
                            wsRef?.close(1000, "done")
                            cont.resume(res)
                        }
                    }

                    val listener = object : WebSocketListener() {
                        override fun onOpen(webSocket: WebSocket, response: Response) {
                            if (cleanToken.isNotEmpty()) {
                                webSocket.send(JSONObject().put("authorize", cleanToken).toString())
                            } else {
                                sendCandlesRequest(webSocket, "frxXAUUSD", 3600, 3)
                            }
                        }

                        override fun onMessage(webSocket: WebSocket, text: String) {
                            try {
                                val json = JSONObject(text)
                                val err = json.optJSONObject("error")
                                if (err != null) {
                                    finish(Result.failure(IllegalStateException("Deriv: ${err.optString("message")}")))
                                    return
                                }
                                when (json.optString("msg_type")) {
                                    "authorize" -> {
                                        val auth = json.optJSONObject("authorize")
                                        val loginId = auth?.optString("loginid").orEmpty()
                                        finish(Result.success("تم ربط Deriv بنجاح! الحساب: $loginId (App ID: $cleanAppId)"))
                                    }
                                    "candles" -> {
                                        val arr = json.optJSONArray("candles")
                                        val lastClose = arr?.optJSONObject(arr.length() - 1)?.optDouble("close")
                                        finish(Result.success("تم الاتصال بخادم Deriv (App ID: $cleanAppId)! سعر XAU/USD: $lastClose"))
                                    }
                                }
                            } catch (e: Exception) {
                                finish(Result.failure(IllegalStateException("تعذر التحقق من استجابة Deriv.")))
                            }
                        }

                        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                            finish(Result.failure(IllegalStateException("تعذر الاتصال بـ Deriv WebSocket. تأكد من App ID والإنترنت.")))
                        }
                    }

                    wsRef = okHttpClient.newWebSocket(request, listener)
                    cont.invokeOnCancellation { wsRef?.cancel() }
                }
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("انتهت مهلة اختبار الاتصال بـ Deriv."))
        }
    }

    private fun sendCandlesRequest(
        webSocket: WebSocket,
        symbol: String,
        granularitySec: Int,
        count: Int
    ) {
        val req = JSONObject()
            .put("ticks_history", symbol)
            .put("style", "candles")
            .put("granularity", granularitySec)
            .put("end", "latest")
            .put("count", count)
            .put("adjust_start_time", 1)
        webSocket.send(req.toString())
    }

    private fun mapDerivGranularity(timeframe: Timeframe): Pair<Int, Int> {
        return when (timeframe) {
            Timeframe.M1 -> 60 to 1
            Timeframe.M5 -> 300 to 1
            Timeframe.M15 -> 900 to 1
            Timeframe.M30 -> 1800 to 1
            Timeframe.M45 -> 900 to 3
            Timeframe.H1 -> 3600 to 1
            Timeframe.H2 -> 7200 to 1
            Timeframe.H4 -> 14400 to 1
            Timeframe.H8 -> 28800 to 1
            Timeframe.D1 -> 86400 to 1
            Timeframe.W1 -> 86400 to 5
            Timeframe.MN1 -> 86400 to 20
        }
    }

    open suspend fun fetchCandlesByDerivSymbol(
        derivSymbol: String,
        displaySymbol: String,
        timeframe: Timeframe,
        appId: String,
        apiToken: String
    ): Result<MarketCandlesPayload> {
        val tempInstrument = TradingInstrument(
            symbol = displaySymbol,
            arabicName = displaySymbol,
            category = com.example.model.InstrumentCategory.INDICES,
            decimals = if (derivSymbol.startsWith("frxEUR") || derivSymbol.startsWith("frxGBP")) 5 else 2,
            yahooSymbol = displaySymbol,
            derivSymbol = derivSymbol,
            typicalSpread = 0.2,
            pipSize = 0.01,
            contractSize = 1.0
        )
        return fetchCandles(tempInstrument, timeframe, appId, apiToken)
    }

    open suspend fun authorizeAccount(
        appId: String,
        apiToken: String
    ): Result<DerivAccountInfo> = withContext(Dispatchers.IO) {
        val cleanAppId = appId.trim().ifEmpty { "1089" }
        val cleanToken = apiToken.trim()
        if (cleanToken.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("يرجى إدخال Deriv API Token أولاً."))
        }
        try {
            withTimeout(15_000L) {
                suspendCancellableCoroutine { cont ->
                    val url = "wss://ws.derivws.com/websockets/v3?app_id=$cleanAppId"
                    val request = Request.Builder().url(url).build()
                    var wsRef: WebSocket? = null
                    var settled = false

                    fun finish(res: Result<DerivAccountInfo>) {
                        if (!settled && cont.isActive) {
                            settled = true
                            wsRef?.close(1000, "done")
                            cont.resume(res)
                        }
                    }

                    val listener = object : WebSocketListener() {
                        override fun onOpen(webSocket: WebSocket, response: Response) {
                            webSocket.send(JSONObject().put("authorize", cleanToken).toString())
                        }

                        override fun onMessage(webSocket: WebSocket, text: String) {
                            runCatching {
                                val json = JSONObject(text)
                                val err = json.optJSONObject("error")
                                if (err != null) {
                                    finish(Result.failure(IllegalStateException("Deriv: ${err.optString("message")}")))
                                    return
                                }
                                if (json.optString("msg_type") == "authorize") {
                                    val auth = json.optJSONObject("authorize") ?: JSONObject()
                                    finish(
                                        Result.success(
                                            DerivAccountInfo(
                                                loginId = auth.optString("loginid"),
                                                isVirtual = auth.optInt("is_virtual", 1) == 1,
                                                currency = auth.optString("currency", "USD").ifBlank { "USD" },
                                                balance = auth.optDouble("balance", 0.0),
                                                email = auth.optString("email")
                                            )
                                        )
                                    )
                                }
                            }.onFailure {
                                finish(Result.failure(IllegalStateException("تعذر قراءة بيانات الحساب من Deriv.")))
                            }
                        }

                        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                            finish(Result.failure(IllegalStateException("تعذر الاتصال بخادم Deriv WebSocket.")))
                        }
                    }

                    wsRef = okHttpClient.newWebSocket(request, listener)
                    cont.invokeOnCancellation { wsRef?.cancel() }
                }
            }
        } catch (_: Exception) {
            Result.failure(IllegalStateException("انتهت مهلة التحقق من حساب Deriv."))
        }
    }

    open suspend fun placeBinaryOptionTrade(
        appId: String,
        apiToken: String,
        expectedDemoMode: Boolean,
        derivSymbol: String,
        contractType: String,
        stakeUsd: Double,
        durationMinutes: Int
    ): Result<DerivOpenedContract> = withContext(Dispatchers.IO) {
        val cleanAppId = appId.trim().ifEmpty { "1089" }
        val cleanToken = apiToken.trim()
        if (cleanToken.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("يرجى إدخال Deriv API Token في الإعدادات لتنفيذ الصفقات."))
        }
        val normalizedType = if (contractType.equals("PUT", ignoreCase = true)) "PUT" else "CALL"
        val cleanStake = String.format(Locale.US, "%.2f", stakeUsd.coerceAtLeast(0.35)).toDouble()

        try {
            withTimeout(22_000L) {
                suspendCancellableCoroutine { cont ->
                    val url = "wss://ws.derivws.com/websockets/v3?app_id=$cleanAppId"
                    val request = Request.Builder().url(url).build()
                    var wsRef: WebSocket? = null
                    var settled = false
                    var accountLoginId = ""
                    var accountIsVirtual = true
                    var accountCurrency = "USD"
                    var proposalPayout = cleanStake * 1.9
                    var proposalSpot = 0.0

                    fun finish(res: Result<DerivOpenedContract>) {
                        if (!settled && cont.isActive) {
                            settled = true
                            wsRef?.close(1000, "done")
                            cont.resume(res)
                        }
                    }

                    val listener = object : WebSocketListener() {
                        override fun onOpen(webSocket: WebSocket, response: Response) {
                            webSocket.send(JSONObject().put("authorize", cleanToken).toString())
                        }

                        override fun onMessage(webSocket: WebSocket, text: String) {
                            try {
                                val json = JSONObject(text)
                                val err = json.optJSONObject("error")
                                if (err != null) {
                                    finish(Result.failure(IllegalStateException("Deriv: ${err.optString("message")}")))
                                    return
                                }
                                when (json.optString("msg_type")) {
                                    "authorize" -> {
                                        val auth = json.optJSONObject("authorize") ?: JSONObject()
                                        accountLoginId = auth.optString("loginid")
                                        accountIsVirtual = auth.optInt("is_virtual", 1) == 1
                                        accountCurrency = auth.optString("currency", "USD").ifBlank { "USD" }

                                        if (expectedDemoMode && !accountIsVirtual) {
                                            finish(Result.failure(IllegalStateException("تنبيه أمان: التوكن لحساب حقيقي ($accountLoginId) بينما البوت على وضع Demo.")))
                                            return
                                        }
                                        if (!expectedDemoMode && accountIsVirtual) {
                                            finish(Result.failure(IllegalStateException("تنبيه أمان: التوكن لحساب تجريبي ($accountLoginId) بينما البوت على وضع Live.")))
                                            return
                                        }

                                        val proposalReq = JSONObject()
                                            .put("proposal", 1)
                                            .put("amount", cleanStake)
                                            .put("basis", "stake")
                                            .put("contract_type", normalizedType)
                                            .put("currency", accountCurrency)
                                            .put("duration", durationMinutes)
                                            .put("duration_unit", "m")
                                            .put("symbol", derivSymbol)
                                        webSocket.send(proposalReq.toString())
                                    }

                                    "proposal" -> {
                                        val proposal = json.optJSONObject("proposal")
                                        if (proposal == null) {
                                            finish(Result.failure(IllegalStateException("لم يرجع Deriv تسعيرة العقد.")))
                                            return
                                        }
                                        val proposalId = proposal.optString("id")
                                        val askPrice = proposal.optDouble("ask_price", cleanStake)
                                        proposalPayout = proposal.optDouble("payout", cleanStake * 1.9)
                                        proposalSpot = proposal.optDouble("spot", 0.0)
                                        val buyReq = JSONObject()
                                            .put("buy", proposalId)
                                            .put("price", askPrice)
                                        webSocket.send(buyReq.toString())
                                    }

                                    "buy" -> {
                                        val buy = json.optJSONObject("buy")
                                        if (buy == null) {
                                            finish(Result.failure(IllegalStateException("فشل تنفيذ أمر الشراء على Deriv.")))
                                            return
                                        }
                                        finish(
                                            Result.success(
                                                DerivOpenedContract(
                                                    contractId = buy.optLong("contract_id", 0L).toString(),
                                                    buyPrice = buy.optDouble("buy_price", cleanStake),
                                                    payout = buy.optDouble("payout", proposalPayout),
                                                    entrySpot = proposalSpot,
                                                    currency = accountCurrency,
                                                    loginId = accountLoginId,
                                                    isVirtual = accountIsVirtual,
                                                    longcode = buy.optString("longcode")
                                                )
                                            )
                                        )
                                    }
                                }
                            } catch (e: Exception) {
                                finish(Result.failure(IllegalStateException("خطأ في معالجة صفقة Deriv: ${e.localizedMessage}")))
                            }
                        }

                        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                            finish(Result.failure(IllegalStateException("انقطع الاتصال بـ Deriv WebSocket أثناء تنفيذ الصفقة.")))
                        }
                    }

                    wsRef = okHttpClient.newWebSocket(request, listener)
                    cont.invokeOnCancellation { wsRef?.cancel() }
                }
            }
        } catch (_: Exception) {
            Result.failure(IllegalStateException("انتهت مهلة فتح الصفقة على Deriv."))
        }
    }

    open suspend fun fetchOpenContractStatus(
        appId: String,
        apiToken: String,
        contractId: String
    ): Result<DerivContractOutcome> = withContext(Dispatchers.IO) {
        val cleanAppId = appId.trim().ifEmpty { "1089" }
        val cleanToken = apiToken.trim()
        val numericId = contractId.toLongOrNull()
        if (cleanToken.isEmpty() || numericId == null || numericId <= 0L) {
            return@withContext Result.failure(IllegalArgumentException("بيانات العقد غير صالحة."))
        }

        try {
            withTimeout(15_000L) {
                suspendCancellableCoroutine { cont ->
                    val url = "wss://ws.derivws.com/websockets/v3?app_id=$cleanAppId"
                    val request = Request.Builder().url(url).build()
                    var wsRef: WebSocket? = null
                    var settled = false

                    fun finish(res: Result<DerivContractOutcome>) {
                        if (!settled && cont.isActive) {
                            settled = true
                            wsRef?.close(1000, "done")
                            cont.resume(res)
                        }
                    }

                    val listener = object : WebSocketListener() {
                        override fun onOpen(webSocket: WebSocket, response: Response) {
                            webSocket.send(JSONObject().put("authorize", cleanToken).toString())
                        }

                        override fun onMessage(webSocket: WebSocket, text: String) {
                            runCatching {
                                val json = JSONObject(text)
                                val err = json.optJSONObject("error")
                                if (err != null) {
                                    finish(Result.failure(IllegalStateException("Deriv: ${err.optString("message")}")))
                                    return
                                }
                                when (json.optString("msg_type")) {
                                    "authorize" -> {
                                        val req = JSONObject()
                                            .put("proposal_open_contract", 1)
                                            .put("contract_id", numericId)
                                        webSocket.send(req.toString())
                                    }
                                    "proposal_open_contract" -> {
                                        val poc = json.optJSONObject("proposal_open_contract")
                                        if (poc == null) {
                                            finish(Result.failure(IllegalStateException("لا توجد تفاصيل للعقد.")))
                                            return
                                        }
                                        val isSold = poc.optInt("is_sold", 0) == 1
                                        val isValidToSell = poc.optInt("is_valid_to_sell", 1) == 1
                                        val buyPrice = poc.optDouble("buy_price", 0.0)
                                        val sellPrice = poc.optDouble("sell_price", 0.0)
                                        val profit = poc.optDouble("profit", if (isSold) sellPrice - buyPrice else 0.0)
                                        val entrySpot = poc.optDouble("entry_tick", 0.0)
                                        val currentSpot = poc.optDouble("current_spot", entrySpot)
                                        val exitSpot = poc.optDouble("exit_tick", currentSpot)
                                        val status = poc.optString("status", "open")
                                        finish(
                                            Result.success(
                                                DerivContractOutcome(
                                                    contractId = contractId,
                                                    isSold = isSold,
                                                    status = status,
                                                    profit = profit,
                                                    buyPrice = buyPrice,
                                                    sellPrice = sellPrice,
                                                    entrySpot = entrySpot,
                                                    exitSpot = exitSpot,
                                                    currentSpot = currentSpot,
                                                    isValidToSell = isValidToSell
                                                )
                                            )
                                        )
                                    }
                                }
                            }.onFailure {
                                finish(Result.failure(IllegalStateException("تعذر قراءة نتيجة العقد من Deriv.")))
                            }
                        }

                        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                            finish(Result.failure(IllegalStateException("فشل فحص حالة العقد من Deriv.")))
                        }
                    }

                    wsRef = okHttpClient.newWebSocket(request, listener)
                    cont.invokeOnCancellation { wsRef?.cancel() }
                }
            }
        } catch (_: Exception) {
            Result.failure(IllegalStateException("انتهت مهلة متابعة العقد."))
        }
    }

    open suspend fun sellContract(
        appId: String,
        apiToken: String,
        contractId: String
    ): Result<DerivSoldContract> = withContext(Dispatchers.IO) {
        val cleanAppId = appId.trim().ifEmpty { "1089" }
        val cleanToken = apiToken.trim()
        val numericId = contractId.toLongOrNull()
        if (cleanToken.isEmpty() || numericId == null || numericId <= 0L) {
            return@withContext Result.failure(IllegalArgumentException("بيانات العقد غير صالحة للبيع المبكر."))
        }

        try {
            withTimeout(15_000L) {
                suspendCancellableCoroutine { cont ->
                    val url = "wss://ws.derivws.com/websockets/v3?app_id=$cleanAppId"
                    val request = Request.Builder().url(url).build()
                    var wsRef: WebSocket? = null
                    var settled = false

                    fun finish(res: Result<DerivSoldContract>) {
                        if (!settled && cont.isActive) {
                            settled = true
                            wsRef?.close(1000, "done")
                            cont.resume(res)
                        }
                    }

                    val listener = object : WebSocketListener() {
                        override fun onOpen(webSocket: WebSocket, response: Response) {
                            webSocket.send(JSONObject().put("authorize", cleanToken).toString())
                        }

                        override fun onMessage(webSocket: WebSocket, text: String) {
                            runCatching {
                                val json = JSONObject(text)
                                val err = json.optJSONObject("error")
                                if (err != null) {
                                    finish(Result.failure(IllegalStateException("Deriv: ${err.optString("message")}")))
                                    return
                                }
                                when (json.optString("msg_type")) {
                                    "authorize" -> {
                                        val req = JSONObject()
                                            .put("sell", numericId)
                                            .put("price", 0)
                                        webSocket.send(req.toString())
                                    }
                                    "sell" -> {
                                        val sell = json.optJSONObject("sell")
                                        if (sell == null) {
                                            finish(Result.failure(IllegalStateException("لم يرجع Deriv تأكيد الإغلاق المبكر.")))
                                            return
                                        }
                                        finish(
                                            Result.success(
                                                DerivSoldContract(
                                                    contractId = contractId,
                                                    soldFor = sell.optDouble("sold_for", 0.0),
                                                    transactionId = sell.optLong("transaction_id", 0L).toString()
                                                )
                                            )
                                        )
                                    }
                                }
                            }.onFailure {
                                finish(Result.failure(IllegalStateException("تعذر تنفيذ الإغلاق المبكر للعقد.")))
                            }
                        }

                        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                            finish(Result.failure(IllegalStateException("فشل الاتصال بـ Deriv أثناء الإغلاق المبكر.")))
                        }
                    }

                    wsRef = okHttpClient.newWebSocket(request, listener)
                    cont.invokeOnCancellation { wsRef?.cancel() }
                }
            }
        } catch (_: Exception) {
            Result.failure(IllegalStateException("انتهت مهلة الإغلاق المبكر للعقد."))
        }
    }
}

data class DerivAccountInfo(
    val loginId: String,
    val isVirtual: Boolean,
    val currency: String,
    val balance: Double,
    val email: String
)

data class DerivOpenedContract(
    val contractId: String,
    val buyPrice: Double,
    val payout: Double,
    val entrySpot: Double,
    val currency: String,
    val loginId: String,
    val isVirtual: Boolean,
    val longcode: String
)

data class DerivContractOutcome(
    val contractId: String,
    val isSold: Boolean,
    val status: String,
    val profit: Double,
    val buyPrice: Double,
    val sellPrice: Double,
    val entrySpot: Double,
    val exitSpot: Double,
    val currentSpot: Double = exitSpot,
    val isValidToSell: Boolean = true
)

data class DerivSoldContract(
    val contractId: String,
    val soldFor: Double,
    val transactionId: String
)
