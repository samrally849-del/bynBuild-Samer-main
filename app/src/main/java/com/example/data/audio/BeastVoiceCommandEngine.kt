package com.example.data.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.domain.AutonomousAgentEngine
import com.example.domain.BeastCompanionEngine
import com.example.domain.BeastSovereignEngine
import com.example.domain.BrutalHonestyEngine
import com.example.domain.CompanionTopic
import com.example.domain.HONEST_CHOPPY_REFUSAL_ARABIC
import com.example.domain.RobotActionTrick
import com.example.domain.RobotAnimationEngine
import com.example.domain.SentimentMirrorResult
import com.example.model.InstrumentCatalog
import com.example.model.SignalDirection
import com.example.model.SignalResult
import com.example.model.Timeframe
import com.example.model.formatPrice
import java.util.Locale

const val BEAST_GREETING_ARABIC = "أهلاً بك! أنا بيست، مساعدك الذكي. كيف أقدر أساعدك اليوم؟"
const val STARK_DESK_GREETING_ARABIC = "مكتب ستارك الهولوغرافي جاهز. تحدث معي الآن لطلب تحليل أي زوج وفريم، مثل: اعطيني تحليل الذهب 15 دقيقة."

enum class BeastFollowUpTopic {
    TARGET,
    STOP_LOSS,
    ENTRY,
    CONFIDENCE,
    DIRECTION,
    FILTERS
}

data class BeastFallbackSuggestion(
    val rawTranscript: String,
    val optionOneLabel: String,
    val optionTwoLabel: String,
    val optionOneCommand: BeastVoiceCommand,
    val optionTwoCommand: BeastVoiceCommand
) {
    val promptArabic: String
        get() = "لم أفهم قصدك، هل تقصد $optionOneLabel أم $optionTwoLabel؟"
}

data class BeastCommandMemoryEntry(
    val rawTranscript: String,
    val commandNameArabic: String,
    val symbol: String? = null,
    val timeframe: Timeframe? = null,
    val route: String? = null
)

data class BeastConversationContext(
    val lastSymbol: String? = null,
    val lastTimeframe: Timeframe? = null,
    val currentRoute: String = "signal_engine",
    val currentScreenLabelArabic: String = "المحلل ومحرك الإشارات",
    val routeHistory: List<String> = emptyList(),
    val recentCommands: List<BeastCommandMemoryEntry> = emptyList(),
    val pendingOptionOne: BeastVoiceCommand? = null,
    val pendingOptionTwo: BeastVoiceCommand? = null
) {
    fun withRecordedCommand(
        rawTranscript: String,
        commandNameArabic: String,
        symbol: String? = null,
        timeframe: Timeframe? = null,
        route: String? = null
    ): BeastConversationContext {
        val entry = BeastCommandMemoryEntry(
            rawTranscript = rawTranscript,
            commandNameArabic = commandNameArabic,
            symbol = symbol,
            timeframe = timeframe,
            route = route
        )
        return copy(
            lastSymbol = symbol ?: lastSymbol,
            lastTimeframe = timeframe ?: lastTimeframe,
            recentCommands = (listOf(entry) + recentCommands).take(3),
            pendingOptionOne = null,
            pendingOptionTwo = null
        )
    }

    fun resolveContextSymbol(): String? =
        recentCommands.firstOrNull { it.symbol != null }?.symbol ?: lastSymbol

    fun resolveContextTimeframe(): Timeframe? =
        recentCommands.firstOrNull { it.timeframe != null }?.timeframe ?: lastTimeframe
}

sealed interface BeastVoiceCommand {
    data object GoMainPage : BeastVoiceCommand
    data object GoBack : BeastVoiceCommand
    data object WhereAmI : BeastVoiceCommand
    data object RecallMemory : BeastVoiceCommand
    data object OpenAgentRoom : BeastVoiceCommand
    data object GreetRoyalKing : BeastVoiceCommand
    data object OpenHolographicDesk : BeastVoiceCommand
    data object OpenThroneRoom : BeastVoiceCommand
    data object OpenSciFiHub : BeastVoiceCommand
    data object OpenOracle : BeastVoiceCommand
    data object OpenKineticMemory : BeastVoiceCommand
    data object OpenSettings : BeastVoiceCommand
    data object OpenScanner : BeastVoiceCommand
    data object OpenNews : BeastVoiceCommand
    data object OpenCurrencyStrength : BeastVoiceCommand
    data object OpenSafetyFilters : BeastVoiceCommand
    data object OpenLiveChart : BeastVoiceCommand
    data object OpenChat : BeastVoiceCommand
    data object OpenMultiAgentBot : BeastVoiceCommand
    data class ToggleEagleEye(val enable: Boolean? = null) : BeastVoiceCommand
    data class GoToPage(val pageNumber1Based: Int) : BeastVoiceCommand
    data object NextPage : BeastVoiceCommand
    data object PreviousPage : BeastVoiceCommand
    data class AnalyzePair(val symbol: String?, val timeframe: Timeframe? = null) : BeastVoiceCommand
    data class FollowUpQuestion(
        val topic: BeastFollowUpTopic,
        val symbolOverride: String? = null
    ) : BeastVoiceCommand
    data object ScrollDown : BeastVoiceCommand
    data object ScrollUp : BeastVoiceCommand
    data object ExplainWhy : BeastVoiceCommand
    data class WhyPriceLevel(val price: Double, val rawQuery: String) : BeastVoiceCommand
    data object TakeCareOfEverything : BeastVoiceCommand
    data object ShowLearningLessons : BeastVoiceCommand
    data object SimulateTrade : BeastVoiceCommand
    data class OpenDirectionalTrade(
        val requestedDirection: SignalDirection,
        val symbol: String? = null
    ) : BeastVoiceCommand
    data class RecallSubconsciousMemory(val query: String) : BeastVoiceCommand
    data object ConfirmHalfProfitLock : BeastVoiceCommand
    data class SocialCompanionVoice(val topic: CompanionTopic, val rawTranscript: String) : BeastVoiceCommand
    data class PerformRobotTrick(val trick: RobotActionTrick, val rawTranscript: String) : BeastVoiceCommand
    data object StartAllBots : BeastVoiceCommand
    data object StopAllBots : BeastVoiceCommand
    data object QueryDailyProfit : BeastVoiceCommand
    data object QueryCentralEngine : BeastVoiceCommand
    data object QueryHiveMind : BeastVoiceCommand
    data object QueryInsideCandle : BeastVoiceCommand
    data class SwitchIndicatorMode(val rsiOnly: Boolean) : BeastVoiceCommand
    data object CloseAllTrades : BeastVoiceCommand
    data class ClarifyIntent(val suggestion: BeastFallbackSuggestion) : BeastVoiceCommand
}

fun normalizeArabicVoiceText(raw: String): String {
    return raw.trim()
        .lowercase(Locale.ROOT)
        .replace('٠', '0').replace('١', '1').replace('٢', '2')
        .replace('٣', '3').replace('٤', '4').replace('٥', '5')
        .replace('٦', '6').replace('٧', '7').replace('٨', '8')
        .replace('٩', '9')
        .replace('أ', 'ا')
        .replace('إ', 'ا')
        .replace('آ', 'ا')
        .replace('ى', 'ي')
        .replace('ة', 'ه')
        .replace(Regex("[\\u064B-\\u065F\\u0670]"), "")
        .replace(Regex("[؟?!.,،;:\"'()\\[\\]]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}

fun parseVoiceTimeframe(norm: String): Timeframe? {
    return when {
        Regex("""\b45\b|45\s*(د|m|min)|خمسه واربعين""").containsMatchIn(norm) -> Timeframe.M45
        Regex("""\b30\b|30\s*(د|m|min)|نصف ساعه|نص ساعه|ثلاثين دقيقه""").containsMatchIn(norm) -> Timeframe.M30
        Regex("""\b15\b|15\s*(د|m|min)|ربع ساعه|خمستاشر""").containsMatchIn(norm) -> Timeframe.M15
        Regex("""\b5\b|5\s*(د|m|min)|خمس دق|خمس دقايق|five min""").containsMatchIn(norm) -> Timeframe.M5
        Regex("""\b1\s*(د|دقيقه|m|min)\b|فريم دقيقه|دقيقه واحده|\bدقيقه\b|one minute""").containsMatchIn(norm) -> Timeframe.M1
        Regex("""\b8\s*(ساعات|ساعه|h|hr|hour)\b|ثمان ساعات|8h""").containsMatchIn(norm) -> Timeframe.H8
        Regex("""\b4\s*(ساعات|ساعه|h|hr|hour)\b|اربع ساعات|4h|four hour""").containsMatchIn(norm) -> Timeframe.H4
        Regex("""\b2\s*(ساعات|ساعه|h|hr|hour)\b|ساعتين|2h|two hour""").containsMatchIn(norm) -> Timeframe.H2
        Regex("""\b1\s*(ساعه|h|hr|hour)\b|فريم ساعه|ساعه واحده|\bالساعه\b|\bساعه\b|1h|one hour""").containsMatchIn(norm) -> Timeframe.H1
        Regex("""يومي|يوم واحد|1d|daily""").containsMatchIn(norm) -> Timeframe.D1
        Regex("""اسبوعي|اسبوع|1w|weekly""").containsMatchIn(norm) -> Timeframe.W1
        Regex("""شهري|شهر|1mth|monthly""").containsMatchIn(norm) -> Timeframe.MN1
        else -> null
    }
}

fun parseVoicePairSymbol(norm: String): String? {
    val hasEuro = norm.contains("يورو") || Regex("""\beur\b|euro""").containsMatchIn(norm)
    val hasPound = norm.contains("باوند") || norm.contains("جنيه") || norm.contains("استرليني") ||
        Regex("""\bgbp\b|pound""").containsMatchIn(norm)
    val hasJpy = Regex("""\bالين\b|\bين\b|\bjpy\b|\byen\b""").containsMatchIn(norm)
    val hasAud = norm.contains("استرالي") || Regex("""\baud\b""").containsMatchIn(norm)
    val hasChf = norm.contains("فرنك") || Regex("""\bchf\b""").containsMatchIn(norm)
    val hasCad = norm.contains("كندي") || Regex("""\bcad\b""").containsMatchIn(norm)
    val hasNzd = norm.contains("نيوزيلندي") || Regex("""\bnzd\b""").containsMatchIn(norm)

    return when {
        // Cross pairs first
        hasEuro && hasJpy -> "EUR/JPY"
        hasPound && hasJpy -> "GBP/JPY"
        hasEuro && hasPound -> "EUR/GBP"
        hasAud && hasJpy -> "AUD/JPY"
        hasChf && hasJpy -> "CHF/JPY"
        hasEuro && hasAud -> "EUR/AUD"
        hasEuro && hasChf -> "EUR/CHF"
        hasPound && hasAud -> "GBP/AUD"
        hasPound && hasCad -> "GBP/CAD"
        hasNzd && hasJpy -> "NZD/JPY"
        hasCad && hasJpy -> "CAD/JPY"
        // Metals
        norm.contains("ذهب") || Regex("""\bxau\b|\bgold\b""").containsMatchIn(norm) -> "XAU/USD"
        norm.contains("فضه") || Regex("""\bxag\b|\bsilver\b""").containsMatchIn(norm) -> "XAG/USD"
        norm.contains("بلاتين") || Regex("""\bxpt\b|platinum""").containsMatchIn(norm) -> "XPT/USD"
        // Majors
        hasEuro -> "EUR/USD"
        hasPound -> "GBP/USD"
        hasJpy -> "USD/JPY"
        hasChf -> "USD/CHF"
        hasCad -> "USD/CAD"
        hasAud -> "AUD/USD"
        hasNzd -> "NZD/USD"
        // Crypto
        norm.contains("بيتكوين") || norm.contains("بتكوين") || Regex("""\bbtc\b|bitcoin""").containsMatchIn(norm) -> "BTC/USD"
        norm.contains("ايثيريوم") || norm.contains("ايثريوم") || Regex("""\beth\b|ethereum""").containsMatchIn(norm) -> "ETH/USD"
        norm.contains("بينانس") || Regex("""\bbnb\b""").containsMatchIn(norm) -> "BNB/USD"
        norm.contains("سولانا") || Regex("""\bsol\b|solana""").containsMatchIn(norm) -> "SOL/USD"
        norm.contains("ريبل") || Regex("""\bxrp\b|ripple""").containsMatchIn(norm) -> "XRP/USD"
        norm.contains("دوج") || Regex("""\bdoge\b|dogecoin""").containsMatchIn(norm) -> "DOGE/USD"
        norm.contains("كاردانو") || Regex("""\bada\b|cardano""").containsMatchIn(norm) -> "ADA/USD"
        // Indices
        norm.contains("داو") || norm.contains("us30") || Regex("""\bdow\b|dow jones""").containsMatchIn(norm) -> "US30"
        norm.contains("ناسداك") || norm.contains("nas100") || norm.contains("nasdaq") -> "NAS100"
        norm.contains("ستاندرد") || Regex("""\bspx\b|sp500""").containsMatchIn(norm) -> "SPX500"
        else -> null
    }
}

private fun parsePageNumberIntent(norm: String): Int? {
    val hasPageNoun = norm.contains("page") || norm.contains("tab") || norm.contains("screen") ||
        norm.contains("صفحه") || norm.contains("تبويب") || norm.contains("شاشه")
    if (!hasPageNoun) return null

    Regex("""\b(\d+)\b""").find(norm)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { n ->
        if (n in 1..20) return n
    }
    return when {
        norm.contains("first") || norm.contains("one") || norm.contains("الاولي") || norm.contains("الاول") || norm.contains("واحد") -> 1
        norm.contains("second") || norm.contains("two") || norm.contains("الثانيه") || norm.contains("الثاني") || norm.contains("ثاني") || norm.contains("اثنين") -> 2
        norm.contains("third") || norm.contains("three") || norm.contains("الثالثه") || norm.contains("الثالث") || norm.contains("ثالث") || norm.contains("ثلاثه") -> 3
        norm.contains("fourth") || norm.contains("four") || norm.contains("الرابعه") || norm.contains("الرابع") || norm.contains("رابع") || norm.contains("اربعه") -> 4
        norm.contains("fifth") || norm.contains("five") || norm.contains("الخامسه") || norm.contains("الخامس") || norm.contains("خامس") || norm.contains("خمسه") -> 5
        norm.contains("sixth") || norm.contains("six") || norm.contains("السادسه") || norm.contains("السادس") -> 6
        norm.contains("seventh") || norm.contains("seven") || norm.contains("السابعه") || norm.contains("السابع") -> 7
        norm.contains("eighth") || norm.contains("eight") || norm.contains("الثامنه") || norm.contains("الثامن") -> 8
        norm.contains("ninth") || norm.contains("nine") || norm.contains("التاسعه") || norm.contains("التاسع") -> 9
        norm.contains("tenth") || norm.contains("ten") || norm.contains("العاشره") || norm.contains("العاشر") -> 10
        else -> null
    }
}

private fun parseFollowUpTopic(norm: String): BeastFollowUpTopic? {
    return when {
        norm.contains("target") || norm.contains("take profit") || Regex("""\btp\b""").containsMatchIn(norm) ||
            norm.contains("الهدف") || norm.contains("هدف") -> BeastFollowUpTopic.TARGET
        norm.contains("stop loss") || norm.contains("stop") || Regex("""\bsl\b""").containsMatchIn(norm) ||
            norm.contains("وقف الخساره") || norm.contains("الوقف") || norm.contains("ستوب") -> BeastFollowUpTopic.STOP_LOSS
        norm.contains("entry") || norm.contains("enter") || norm.contains("سعر الدخول") ||
            norm.contains("الدخول") || norm.contains("ادخل") -> BeastFollowUpTopic.ENTRY
        norm.contains("confidence") || norm.contains("probability") || norm.contains("strong") ||
            norm.contains("الثقه") || norm.contains("نسبه النجاح") -> BeastFollowUpTopic.CONFIDENCE
        norm.contains("direction") || norm.contains("buy or sell") || norm.contains("trend") ||
            norm.contains("الاتجاه") || norm.contains("شراء ولا بيع") || norm.contains("التوصيه") -> BeastFollowUpTopic.DIRECTION
        norm.contains("how many filter") || norm.contains("filter status") || norm.contains("passed") ||
            norm.contains("حاله الفلاتر") || norm.contains("كم فلتر") -> BeastFollowUpTopic.FILTERS
        else -> null
    }
}

fun buildBeastFallbackSuggestion(
    rawTranscript: String,
    context: BeastConversationContext = BeastConversationContext()
): BeastFallbackSuggestion {
    val norm = normalizeArabicVoiceText(rawTranscript)
    val contextSym = context.resolveContextSymbol() ?: "XAU/USD"
    val contextTf = context.resolveContextTimeframe()
    val contextArabic = InstrumentCatalog.findBySymbol(contextSym).arabicName.substringBefore('/').trim()

    return when {
        norm.contains("open") || norm.contains("show") || norm.contains("go") || norm.contains("page") ||
            norm.contains("افتح") || norm.contains("وريني") || norm.contains("صفحه") || norm.contains("روح") -> {
            BeastFallbackSuggestion(
                rawTranscript = rawTranscript,
                optionOneLabel = "العودة للصفحة الرئيسية (المحلل)",
                optionTwoLabel = "فتح البصيرة (خريطة الاحتمالات)",
                optionOneCommand = BeastVoiceCommand.GoMainPage,
                optionTwoCommand = BeastVoiceCommand.OpenOracle
            )
        }
        norm.contains("price") || norm.contains("profit") || norm.contains("trade") ||
            norm.contains("سعر") || norm.contains("صفقه") || norm.contains("ربح") -> {
            BeastFallbackSuggestion(
                rawTranscript = rawTranscript,
                optionOneLabel = "تحليل $contextArabic",
                optionTwoLabel = "معرفة الهدف ووقف الخسارة",
                optionOneCommand = BeastVoiceCommand.AnalyzePair(contextSym, contextTf),
                optionTwoCommand = BeastVoiceCommand.FollowUpQuestion(BeastFollowUpTopic.TARGET, contextSym)
            )
        }
        else -> {
            BeastFallbackSuggestion(
                rawTranscript = rawTranscript,
                optionOneLabel = "تحليل $contextArabic",
                optionTwoLabel = "العودة للصفحة الرئيسية",
                optionOneCommand = BeastVoiceCommand.AnalyzePair(contextSym, contextTf),
                optionTwoCommand = BeastVoiceCommand.GoMainPage
            )
        }
    }
}

fun buildBeastFollowUpReply(
    topic: BeastFollowUpTopic,
    signal: SignalResult
): String {
    val assetArabic = signal.instrument.arabicName.substringBefore('/').trim()
    val d = signal.instrument.decimals
    if (signal.isBlockedByGatekeepers) {
        return "بخصوص $assetArabic: الفلاتر غير مكتملة حالياً (${signal.safetyPassedCount} من ${signal.safetyFilters.size.coerceAtLeast(5)})، يلزم 3 فلاتر على الأقل."
    }
    return when (topic) {
        BeastFollowUpTopic.TARGET ->
            "هدف $assetArabic على فريم ${signal.timeframe.arabicLabel} هو ${formatPrice(signal.takeProfit, d)}."
        BeastFollowUpTopic.STOP_LOSS ->
            "وقف الخسارة لـ $assetArabic هو ${formatPrice(signal.stopLoss, d)}."
        BeastFollowUpTopic.ENTRY ->
            "نقطة دخول $assetArabic المقترحة هي ${formatPrice(signal.entryPrice, d)}."
        BeastFollowUpTopic.CONFIDENCE ->
            "نسبة الثقة في إشارة $assetArabic هي ${signal.confidencePercent} بالمئة (${signal.safetyPassedCount} من ${signal.safetyFilters.size.coerceAtLeast(5)} فلاتر)."
        BeastFollowUpTopic.DIRECTION -> {
            val dirWord = when (signal.direction) {
                SignalDirection.BULLISH -> "شراء صاعد"
                SignalDirection.BEARISH -> "بيع هابط"
                SignalDirection.NEUTRAL -> "محايد بانتظار الكسر"
            }
            "اتجاه $assetArabic الآن $dirWord على فريم ${signal.timeframe.arabicLabel}."
        }
        BeastFollowUpTopic.FILTERS ->
            "فلاتر الأمان لـ $assetArabic: نجح ${signal.safetyPassedCount} من ${signal.safetyFilters.size.coerceAtLeast(5)} فلاتر."
    }
}

fun parseBeastVoiceCommand(
    transcript: String,
    context: BeastConversationContext = BeastConversationContext()
): BeastVoiceCommand? {
    val norm = normalizeArabicVoiceText(transcript)
    if (norm.isBlank()) return null

    // 0. If Beast just offered two fallback options, let user pick option 1 or option 2 naturally
    if (context.pendingOptionOne != null &&
        (norm == "1" || norm.contains("الاول") || norm.contains("first") || norm.contains("الخيار الاول"))
    ) {
        return context.pendingOptionOne
    }
    if (context.pendingOptionTwo != null &&
        (norm == "2" || norm.contains("الثاني") || norm.contains("second") || norm.contains("الخيار الثاني"))
    ) {
        return context.pendingOptionTwo
    }

    // 1. Spatial Awareness & No-Stuck Return-to-Main / Back intents (work from ANY sub-page)
    if (norm.contains("main page") || norm.contains("home page") || norm.contains("analyzer page") ||
        norm.contains("back to main") || norm.contains("back to analyzer") ||
        Regex("""\b(home|analyzer|analyser)\b""").containsMatchIn(norm) ||
        norm.contains("الصفحه الرئيسيه") || norm.contains("الرئيسيه") || norm.contains("شاشه المحلل") ||
        norm.contains("المحلل") || norm.contains("رجعني للرئيسيه") || norm.contains("ارجع للرئيسيه")
    ) {
        return BeastVoiceCommand.GoMainPage
    }

    if (norm.contains("where am i") || norm.contains("what page") || norm.contains("which page") ||
        norm.contains("which screen") || norm.contains("current page") ||
        norm.contains("وين انا") || norm.contains("انا فين") || norm.contains("اي صفحه") ||
        norm.contains("في اي شاشه") || norm.contains("اين انا")
    ) {
        return BeastVoiceCommand.WhereAmI
    }

    if (norm.contains("take care of everything") || norm.contains("handle everything") ||
        norm.contains("do everything") || norm.contains("run everything") ||
        norm.contains("اهتم بكل شيء") || norm.contains("اهتم بكل شي") ||
        norm.contains("تولي كل شيء") || norm.contains("تولي الامور") ||
        norm.contains("اداره كل شيء") || norm.contains("سوي كل شيء")
    ) {
        return BeastVoiceCommand.TakeCareOfEverything
    }

    if (norm.contains("what did i ask") || norm.contains("last commands") || norm.contains("command history") ||
        norm.contains("ماذا طلبت") || norm.contains("اخر اوامر") || norm.contains("ذاكره بيست")
    ) {
        return BeastVoiceCommand.RecallMemory
    }

    if (norm.contains("learning lesson") || norm.contains("my mistake") || norm.contains("why do i lose") ||
        norm.contains("دروس الخسائر") || norm.contains("دروس التعلم") || norm.contains("اخطائي") ||
        norm.contains("لماذا اخسر") || norm.contains("ليش اخسر")
    ) {
        return BeastVoiceCommand.ShowLearningLessons
    }

    AutonomousAgentEngine.parsePriceWhyQuery(transcript)?.let { priceQuery ->
        return BeastVoiceCommand.WhyPriceLevel(price = priceQuery, rawQuery = transcript)
    }

    // 2. Relative Navigation ("go to the page next to it", "the next tab", "go to the previous page", "return")
    if (norm.contains("next to it") || norm.contains("adjacent page") || norm.contains("adjacent tab") ||
        norm.contains("next page") || norm.contains("next tab") || norm.contains("next screen") ||
        norm.contains("الصفحه التاليه") || norm.contains("التبويب التالي") ||
        norm.contains("الصفحه اللي بعدها") || norm.contains("الصفحه اللي جنبها") ||
        norm.contains("اللي جنبها") || norm.contains("التبويب اللي جنبه") || norm == "التالي"
    ) {
        return BeastVoiceCommand.NextPage
    }

    if (norm.contains("previous page") || norm.contains("prev page") || norm.contains("previous tab") ||
        norm.contains("page before") || norm.contains("الصفحه السابقه") ||
        norm.contains("التبويب السابق") || norm.contains("الصفحه اللي قبلها")
    ) {
        return BeastVoiceCommand.PreviousPage
    }

    if (norm == "return" || norm == "back" || norm.contains("go back") || norm.contains("take me back") ||
        norm.contains("ارجع") || norm.contains("رجوع") || norm.contains("عوده") || norm.contains("للخلف")
    ) {
        return BeastVoiceCommand.GoBack
    }

    // 3. Three Institutional Features: Eagle Eye, The Oracle, Kinetic Memory
    if (norm.contains("eagle eye") || norm.contains("eagle") || norm.contains("x ray") ||
        norm.contains("xray") || norm.contains("dark pool") || norm.contains("darkpool") ||
        norm.contains("عين الصقر") || norm.contains("الصقر") || norm.contains("السيوله المخفيه")
    ) {
        val wantsOff = norm.contains("off") || norm.contains("hide") || norm.contains("close") ||
            norm.contains("disable") || norm.contains("stop") ||
            norm.contains("اطف") || norm.contains("اوقف") || norm.contains("اخف") ||
            norm.contains("الغ") || norm.contains("اغلق")
        return BeastVoiceCommand.ToggleEagleEye(enable = !wantsOff)
    }

    if (norm.contains("oracle") || norm.contains("scenario") || norm.contains("heatmap") ||
        norm.contains("البصيره") || norm.contains("توقعات البصيره") || norm.contains("خريطه الاحتمالات")
    ) {
        return BeastVoiceCommand.OpenOracle
    }

    if (norm.contains("kinetic") || norm.contains("similar pattern") ||
        norm.contains("الذاكره الحركيه") || norm == "الذاكره"
    ) {
        return BeastVoiceCommand.OpenKineticMemory
    }

    if (norm.contains("غرفه الوكلاء") || norm.contains("الوكلاء الثلاثه") || norm.contains("الروبوتات") ||
        norm.contains("agent room") || norm.contains("robots room")
    ) {
        return BeastVoiceCommand.OpenAgentRoom
    }

    if (norm.contains("اهلا بك") || norm.contains("السلام عليكم") || norm.contains("مرحبا بيست") ||
        norm.contains("hello beast") || norm.contains("hi beast")
    ) {
        return BeastVoiceCommand.GreetRoyalKing
    }

    if (norm.contains("اغلق النصف") || norm.contains("اغلاق النصف") || norm.contains("قفل النصف") ||
        norm.contains("close half")
    ) {
        return BeastVoiceCommand.ConfirmHalfProfitLock
    }

    // 3b. Supreme Commander controls: Indicator mode, Bots Start/Stop, Daily Profit, Close Open Trades
    val mentionsRsi = Regex("""\brsi\b""").containsMatchIn(norm) ||
        norm.contains("ار اس اي") ||
        norm.contains("القوه النسبيه")
    if (mentionsRsi && (norm.contains("فقط") || norm.contains("بس") || norm.contains("only") || norm.contains("استخدم"))) {
        return BeastVoiceCommand.SwitchIndicatorMode(rsiOnly = true)
    }
    if (norm.contains("كل المؤشرات") || norm.contains("جميع المؤشرات") ||
        norm.contains("رجع المؤشرات") || norm.contains("ارجع المؤشرات") ||
        norm.contains("all indicators") || norm.contains("restore indicators") ||
        norm.contains("restore all indicators") || norm.contains("reset indicators")
    ) {
        return BeastVoiceCommand.SwitchIndicatorMode(rsiOnly = false)
    }

    val mentionsBotOrAgent = norm.contains("بوت") || norm.contains("البوتات") ||
        norm.contains("الوكلاء") || norm.contains("وكلاء") ||
        Regex("""\b(bots?|agents?)\b""").containsMatchIn(norm)
    val wantsStartBot = norm.contains("شغل") || norm.contains("فعل") || norm.contains("ابدا") ||
        norm.contains("تشغيل") || Regex("""\b(start|activate|enable|run|resume)\b""").containsMatchIn(norm)
    val wantsStopBot = norm.contains("طفي") || norm.contains("اطفي") || norm.contains("اطفئ") ||
        norm.contains("اوقف") || norm.contains("وقف") || norm.contains("ايقاف") ||
        norm.contains("عطل") || Regex("""\b(stop|pause|disable|halt|shutdown|shut down)\b""").containsMatchIn(norm)
    if (mentionsBotOrAgent && wantsStartBot && !wantsStopBot) {
        return BeastVoiceCommand.StartAllBots
    }
    if (mentionsBotOrAgent && wantsStopBot && !wantsStartBot) {
        return BeastVoiceCommand.StopAllBots
    }

    if (norm.contains("العقل الجمعي") || norm.contains("تصويت الوكلاء") ||
        norm.contains("الوكلاء العشره") || norm.contains("hive mind") ||
        norm.contains("hivemind")
    ) {
        return BeastVoiceCommand.QueryHiveMind
    }

    if (norm.contains("تشريح الشمعه") || norm.contains("داخل الشمعه") ||
        norm.contains("نقاط الشمعه") || norm.contains("التحكم في الشمعه") ||
        norm.contains("inside candle") || norm.contains("candle score")
    ) {
        return BeastVoiceCommand.QueryInsideCandle
    }

    if (norm.contains("المحرك المركزي") || norm.contains("تقرير المحرك") ||
        norm.contains("حاله المحرك") || norm.contains("central engine")
    ) {
        return BeastVoiceCommand.QueryCentralEngine
    }

    if (norm.contains("كم ربحنا") || norm.contains("كم ربح") || norm.contains("ربح اليوم") ||
        norm.contains("ارباح اليوم") || norm.contains("ارباحنا اليوم") || norm.contains("الربح اليوم") ||
        norm.contains("كم كسبنا") || norm.contains("نتائج اليوم") ||
        norm.contains("daily profit") || norm.contains("today profit") ||
        norm.contains("todays profit") || norm.contains("today s profit") ||
        norm.contains("how much did we make") || norm.contains("profit today")
    ) {
        return BeastVoiceCommand.QueryDailyProfit
    }

    if (norm.contains("اغلق الصفقه") || norm.contains("اغلق الصفقات") ||
        norm.contains("اقفل الصفقه") || norm.contains("اقفل الصفقات") ||
        norm.contains("قفل الصفقه") || norm.contains("قفل الصفقات") ||
        norm.contains("اغلاق الصفقات") || norm.contains("سكر الصفقه") ||
        Regex("""\bclose\s+(the\s+|all\s+)?trades?\b""").containsMatchIn(norm) ||
        Regex("""\bexit\s+(all\s+)?trades?\b""").containsMatchIn(norm)
    ) {
        return BeastVoiceCommand.CloseAllTrades
    }

    if (BeastSovereignEngine.isSubconsciousRecallQuery(transcript)) {
        return BeastVoiceCommand.RecallSubconsciousMemory(transcript)
    }

    // 4. Ordinal page navigation ("take me to the second page")
    parsePageNumberIntent(norm)?.let { pageNum ->
        return BeastVoiceCommand.GoToPage(pageNum)
    }

    // 5. Context-aware follow-up questions using 3-command memory ("what about the target?", "الهدف؟")
    val detectedPair = parseVoicePairSymbol(norm)
    val detectedTf = parseVoiceTimeframe(norm)
    val followUpTopic = parseFollowUpTopic(norm)
    val rememberedSymbol = context.resolveContextSymbol()
    val rememberedTimeframe = context.resolveContextTimeframe()

    if (followUpTopic != null && detectedTf == null) {
        return BeastVoiceCommand.FollowUpQuestion(
            topic = followUpTopic,
            symbolOverride = detectedPair ?: rememberedSymbol
        )
    }

    // 5b. Explicit directional trade request ("افتح صفقة شراء", "اشتري الذهب", "sell now")
    val hasExplicitBuyVerb = norm.contains("صفقه شراء") || norm.contains("افتح شراء") ||
        norm.contains("افتح صفقه شراء") || norm.contains("ادخل شراء") || norm.contains("اشتري") ||
        Regex("""\b(buy|open buy|open call|place buy|go long)\b""").containsMatchIn(norm)
    val hasExplicitSellVerb = norm.contains("صفقه بيع") || norm.contains("افتح بيع") ||
        norm.contains("افتح صفقه بيع") || norm.contains("ادخل بيع") ||
        Regex("""\b(بيع|ابيع|sell|open sell|open put|place sell|go short)\b""").containsMatchIn(norm)
    val isPureAnalysisQuery = norm.contains("تحليل") || norm.contains("حلل") ||
        norm.contains("توقع") || norm.contains("اتجاه") || norm.contains("direction")
    if (!isPureAnalysisQuery) {
        if (hasExplicitBuyVerb && !hasExplicitSellVerb) {
            return BeastVoiceCommand.OpenDirectionalTrade(
                requestedDirection = SignalDirection.BULLISH,
                symbol = detectedPair ?: rememberedSymbol
            )
        }
        if (hasExplicitSellVerb && !hasExplicitBuyVerb) {
            return BeastVoiceCommand.OpenDirectionalTrade(
                requestedDirection = SignalDirection.BEARISH,
                symbol = detectedPair ?: rememberedSymbol
            )
        }
    }

    // 6. Pair + Timeframe analysis (uses last 3 commands' pair/timeframe context)
    val asksAnalysis = norm.contains("تحليل") || norm.contains("حلل") || norm.contains("اعطيني") ||
        norm.contains("توقع") || norm.contains("اشاره") || norm.contains("فريم") ||
        norm.contains("what about") || norm.contains("how about") || norm.contains("check") ||
        norm.contains("analyze") || norm.contains("analyse") || norm.contains("signal") ||
        norm.contains("شوف") || norm.contains("طيب")

    val hasOpenVerb = norm.contains("افتح") || norm.contains("open")
    if (detectedPair != null && (asksAnalysis || detectedTf != null || !hasOpenVerb)) {
        return BeastVoiceCommand.AnalyzePair(
            symbol = detectedPair,
            timeframe = detectedTf ?: rememberedTimeframe
        )
    }
    if (detectedTf != null && (asksAnalysis || rememberedSymbol != null)) {
        return BeastVoiceCommand.AnalyzePair(
            symbol = rememberedSymbol,
            timeframe = detectedTf
        )
    }
    if (asksAnalysis && (norm.contains("market") || norm.contains("السوق") || norm.contains("الاسواق"))) {
        return BeastVoiceCommand.AnalyzePair(
            symbol = rememberedSymbol ?: "XAU/USD",
            timeframe = rememberedTimeframe
        )
    }

    // 6b. Social Companion Mode (casual chat, Arabic humor/jokes, market stories, emotional support)
    BeastCompanionEngine.detectCompanionIntent(transcript)?.let { companion ->
        return BeastVoiceCommand.SocialCompanionVoice(
            topic = companion.topic,
            rawTranscript = transcript
        )
    }

    // 6c. Dynamic Robot Action Tricks ("Good job"/profit jump, "Bad trade" head shake, "Spin", "Celebrate" backflip)
    RobotAnimationEngine.detectRobotActionTrick(transcript)?.let { trick ->
        return BeastVoiceCommand.PerformRobotTrick(
            trick = trick,
            rawTranscript = transcript
        )
    }

    // 7. Flexible Scroll intents ("go down", "scroll down a bit", "show me more", "انزل لتحت")
    if (norm.contains("scroll down") || norm.contains("go down") || norm.contains("move down") ||
        norm.contains("page down") || norm.contains("show me more") || norm.contains("show more") ||
        norm.contains("see more") || norm == "down" || norm.contains("more below") ||
        norm.contains("انزل") || norm.contains("نزل") || norm.contains("لتحت") ||
        norm.contains("تحت") || norm.contains("اسفل") || norm.contains("وريني اكثر") ||
        norm.contains("كمل لتحت")
    ) {
        return BeastVoiceCommand.ScrollDown
    }
    if (norm.contains("scroll up") || norm.contains("go up") || norm.contains("move up") ||
        norm.contains("page up") || norm.contains("back to top") || norm == "up" ||
        norm.contains("اطلع") || norm.contains("طلع") || norm.contains("لفوق") ||
        norm.contains("فوق") || norm.contains("اعلي") || norm.contains("للبدايه")
    ) {
        return BeastVoiceCommand.ScrollUp
    }

    // 8. Flexible Screen Navigation & Actions (Arabic & English)
    return when {
        norm.contains("مكتب") || norm.contains("ستارك") || norm.contains("ايرون") ||
            norm.contains("هولوغرافي") || norm.contains("desk") || norm.contains("command center") ->
            BeastVoiceCommand.OpenHolographicDesk
        norm.contains("عرش") || norm.contains("قاعه العرش") || norm.contains("throne") ->
            BeastVoiceCommand.OpenThroneRoom
        norm.contains("مستقبل") || norm.contains("خيال علمي") || norm.contains("حيتان") ||
            norm.contains("future") || norm.contains("scifi") || norm.contains("sci fi") ->
            BeastVoiceCommand.OpenSciFiHub
        norm.contains("اعداد") || norm.contains("setting") || norm.contains("preference") ||
            norm.contains("config") ->
            BeastVoiceCommand.OpenSettings
        norm.contains("بوت") || norm.contains("deriv") || norm.contains("multi agent") ||
            norm.contains("scalper") || norm.contains("trading bot") ->
            BeastVoiceCommand.OpenMultiAgentBot
        norm.contains("دردش") || norm.contains("محادث") || norm.contains("شات") ||
            norm.contains("chat") ->
            BeastVoiceCommand.OpenChat
        norm.contains("ماسح") || norm.contains("اشار") || norm.contains("scanner") ||
            norm.contains("signals") || norm.contains("signal engine") ->
            BeastVoiceCommand.OpenScanner
        norm.contains("اخبار") || norm.contains("خبر") || norm.contains("news") ->
            BeastVoiceCommand.OpenNews
        norm.contains("قوه العمل") || norm.contains("العملات") || norm.contains("strength") ||
            norm.contains("currenc") ->
            BeastVoiceCommand.OpenCurrencyStrength
        norm.contains("فلاتر") || norm.contains("فلتر") || norm.contains("filter") ->
            BeastVoiceCommand.OpenSafetyFilters
        norm.contains("شارت") || norm.contains("رسم") || norm.contains("chart") ->
            BeastVoiceCommand.OpenLiveChart
        norm.contains("لماذا") || norm.contains("ليش") || norm.contains("اشرح") ||
            norm.contains("السبب") || norm.contains("why") || norm.contains("explain") ||
            norm.contains("reason") ->
            BeastVoiceCommand.ExplainWhy
        norm.contains("محاكا") || norm.contains("حاكي") || norm.contains("صفقه") ||
            norm.contains("simulate") || norm.contains("demo trade") ->
            BeastVoiceCommand.SimulateTrade
        else -> null
    }
}

fun buildBeastVoiceSignalSummary(signal: SignalResult): String {
    val totalFilters = signal.safetyFilters.size.coerceAtLeast(5)
    if (BrutalHonestyEngine.isChoppyMarket(signal)) {
        val filterNote = if (signal.isBlockedByGatekeepers) {
            " — الفلاتر غير مكتملة (${signal.safetyPassedCount} من $totalFilters)."
        } else {
            " — مؤشر الاتجاه ADX عند ${signal.indicators.adx14.toInt()}."
        }
        return "$HONEST_CHOPPY_REFUSAL_ARABIC$filterNote"
    }
    if (signal.isBlockedByGatekeepers) {
        return "لا، الفلاتر غير مكتملة (${signal.safetyPassedCount} من $totalFilters) — لا تتداول، يلزم نجاح 3 فلاتر على الأقل."
    }
    val actionSpeech = when (signal.direction) {
        SignalDirection.BULLISH -> "إشارة شراء"
        SignalDirection.BEARISH -> "إشارة بيع"
        SignalDirection.NEUTRAL -> "إشارة انتظار"
    }
    val spokenAsset = signal.instrument.arabicName.substringBefore('/').trim()
    val d = signal.instrument.decimals
    val riskPrefix = when (signal.gatekeeperStatus) {
        com.example.model.GatekeeperStatus.WARNING ->
            "⚠️ تنبيه: نجاح ${signal.safetyPassedCount} من $totalFilters فلاتر. "
        com.example.model.GatekeeperStatus.MEDIUM_RISK ->
            "⚠️ تحذير مخاطرة متوسطة (${signal.safetyPassedCount} من $totalFilters فلاتر). "
        else -> ""
    }
    val hiveNote = signal.hiveMind?.let { h ->
        " توافق العقل الجمعي ${h.agreeingCount} من ${h.totalAgents}."
    } ?: ""
    val candleNote = signal.insideCandle?.let { ic ->
        " نقاط الشمعة ${ic.candleScore} من 100 (${ic.nextCandlePrediction.arabicTitle})."
    } ?: ""
    return "${riskPrefix}تحليل $spokenAsset على فريم ${signal.timeframe.arabicLabel}: " +
        "$actionSpeech بنسبة ثقة ${signal.confidencePercent} بالمئة." +
        hiveNote + candleNote + " " +
        "الدخول ${formatPrice(signal.entryPrice, d)}، " +
        "الوقف ${formatPrice(signal.stopLoss, d)}، " +
        "والهدف ${formatPrice(signal.takeProfit, d)}."
}

fun buildBeastDetailedWhyExplanation(signal: SignalResult): String {
    val totalFilters = signal.safetyFilters.size.coerceAtLeast(5)
    if (signal.isBlockedByGatekeepers) {
        val failedFilters = signal.safetyFilters.filter { !it.passed }.map { it.nameArabic }
        val failedTxt = if (failedFilters.isNotEmpty()) {
            "\nالفلاتر غير المكتملة: ${failedFilters.joinToString("، ")}."
        } else ""
        return "⏸️ الفلاتر غير مكتملة (${signal.safetyPassedCount}/$totalFilters).$failedTxt"
    }

    val ind = signal.indicators
    val d = signal.instrument.decimals
    val actionWord = when (signal.direction) {
        SignalDirection.BULLISH -> "شراء (BUY)"
        SignalDirection.BEARISH -> "بيع (SELL)"
        SignalDirection.NEUTRAL -> "انتظار (WAIT)"
    }
    val ema50M15Relation = if (signal.currentPrice >= ind.ema50M15) {
        "أعلى EMA 50 على فريم 15 دقيقة (${formatPrice(ind.ema50M15, d)}) مما يدعم النظرة الصاعدة"
    } else {
        "أسفل EMA 50 على فريم 15 دقيقة (${formatPrice(ind.ema50M15, d)}) مما يضع ضغطاً بيعياً"
    }
    val emaCross = if (ind.ema20 >= ind.ema50) {
        "متوسط EMA 20 يتمركز فوق EMA 50 بزخم صاعد"
    } else {
        "متوسط EMA 20 يتمركز أسفل EMA 50 بضغط هابط"
    }
    val rsiState = when {
        ind.rsi14 >= 70.0 -> "تشبع شرائي مرتفع"
        ind.rsi14 <= 30.0 -> "تشبع بيعي قوي قد يدعم الارتداد"
        ind.rsi14 >= 52.0 -> "زخم إيجابي مائل للصعود"
        ind.rsi14 <= 48.0 -> "زخم سلبي مائل للهبوط"
        else -> "نطاق متعادل"
    }
    val macdState = if (ind.macdLine >= ind.macdSignal) {
        "إيجابي أعلى خط الإشارة"
    } else {
        "سلبي أسفل خط الإشارة"
    }
    val failedFilters = signal.safetyFilters.filter { !it.passed }.map { it.nameArabic }
    val filterSummary = when {
        failedFilters.isEmpty() ->
            "جميع الفلاتر الـ $totalFilters متوافقة بنجاح (${signal.safetyPassedCount}/$totalFilters)."
        signal.gatekeeperStatus == com.example.model.GatekeeperStatus.WARNING ->
            "نجح ${signal.safetyPassedCount}/$totalFilters فلاتر (⚠️ تنبيه)، مع ملاحظة: ${failedFilters.joinToString("، ")}."
        else ->
            "نجح ${signal.safetyPassedCount}/$totalFilters فلاتر (⚠️ مخاطرة متوسطة Medium Risk)، مع تنبيه على: ${failedFilters.joinToString("، ")}."
    }
    val adxThresholdText = if (ind.adx14 >= 15.0) "مقبول ≥ 15" else "ضعيف < 15"
    val bd = signal.confidenceBreakdown
    val boostersSummary = "• محفزات الثقة (حتى 98%): السيولة المؤسسية (${if (bd.institutionalLiquidityDelta >= 0) "+${bd.institutionalLiquidityDelta}" else "${bd.institutionalLiquidityDelta}"}%)" +
        "، توافق 5m/15m/1h (${if (bd.timeframeAlignmentDelta >= 0) "+${bd.timeframeAlignmentDelta}" else "${bd.timeframeAlignmentDelta}"}%)" +
        "، زخم 3 شموع (${if (bd.momentumDelta >= 0) "+${bd.momentumDelta}" else "${bd.momentumDelta}"}%)" +
        "، نبض السوق (${if (bd.marketPulseDelta >= 0) "+${bd.marketPulseDelta}" else "${bd.marketPulseDelta}"}%)."

    return "بيست يوضح سبب توصية $actionWord على ${signal.instrument.symbol} (${signal.timeframe.shortLabel}) بنسبة ثقة ${signal.confidencePercent}%:\n" +
        "• الاتجاه العام (15m): السعر $ema50M15Relation، و$emaCross.\n" +
        "• القوة والزخم: مؤشر ADX عند ${String.format(Locale.US, "%.1f", ind.adx14)} (${ind.adxLabelArabic} • $adxThresholdText)، ومؤشر RSI عند ${String.format(Locale.US, "%.1f", ind.rsi14)} ($rsiState).\n" +
        "• الزخم السعري MACD: $macdState، مع مؤشر خوف وطمع ${ind.fearGreedScore} (${ind.fearGreedLabelArabic}).\n" +
        "$boostersSummary\n" +
        "• فلاتر الأمان ($totalFilters): $filterSummary"
}

/**
 * Continuous hands-free Arabic & English SpeechRecognizer controller for "BEAST" with:
 * - Immediate mic mute while TTS is speaking
 * - 2-second post-speech echo cooldown before re-opening the mic
 * - Echo transcript rejection against recent app speech
 * - Strict single execution per final spoken utterance
 */
class BeastVoiceRecognizerController(
    context: Context,
    private val onCommandRecognized: (BeastVoiceCommand, String) -> Unit,
    private val onTranscriptUpdate: (String) -> Unit,
    private val onListeningChanged: (Boolean) -> Unit,
    private val onAvailabilityError: (String) -> Unit,
    private val contextProvider: () -> BeastConversationContext = { BeastConversationContext() },
    private val echoChecker: (String) -> Boolean = { false },
    private val onVocalSentimentDetected: (SentimentMirrorResult, String) -> Unit = { _, _ -> }
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var keepListening = false
    private var released = false
    private var pausedForTts = false
    private var cooldownUntilMs = 0L
    private var lastCommandTimestamp = 0L
    private var lastExecutedNormTranscript = ""
    private var utteranceHandled = false
    private val currentUtteranceRmsSamples = mutableListOf<Float>()

    private val restartRunnable = Runnable {
        if (keepListening && !released && !pausedForTts && System.currentTimeMillis() >= cooldownUntilMs) {
            beginRecognitionSession()
        }
    }

    private val cooldownResumeRunnable = Runnable {
        if (keepListening && !released && !pausedForTts) {
            beginRecognitionSession()
        }
    }

    fun isAvailable(): Boolean {
        return runCatching { SpeechRecognizer.isRecognitionAvailable(appContext) }.getOrDefault(false)
    }

    /**
     * Mutes the microphone immediately when Beast starts speaking, and enforces a 2-second
     * cooldown after Beast finishes speaking before re-activating the microphone.
     */
    fun onAppSpeechStateChanged(isSpeaking: Boolean) {
        if (released) return
        if (isSpeaking) {
            pausedForTts = true
            mainHandler.removeCallbacks(restartRunnable)
            mainHandler.removeCallbacks(cooldownResumeRunnable)
            mainHandler.post {
                runCatching { speechRecognizer?.cancel() }
                runCatching { speechRecognizer?.destroy() }
                speechRecognizer = null
                onListeningChanged(false)
            }
        } else if (pausedForTts) {
            pausedForTts = false
            cooldownUntilMs = System.currentTimeMillis() + CommandCenterAudioEngine.POST_SPEECH_MIC_COOLDOWN_MS
            mainHandler.removeCallbacks(cooldownResumeRunnable)
            if (keepListening && !released) {
                mainHandler.postDelayed(
                    cooldownResumeRunnable,
                    CommandCenterAudioEngine.POST_SPEECH_MIC_COOLDOWN_MS
                )
            }
        }
    }

    fun startContinuousListening() {
        if (released || keepListening) return
        if (!isAvailable()) {
            onAvailabilityError("خدمة التعرف الصوتي غير متوفرة على هذا الجهاز/المحاكي.")
            onListeningChanged(false)
            return
        }
        keepListening = true
        if (!pausedForTts && System.currentTimeMillis() >= cooldownUntilMs) {
            mainHandler.post { beginRecognitionSession() }
        }
    }

    fun stopListening() {
        keepListening = false
        pausedForTts = false
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.removeCallbacks(cooldownResumeRunnable)
        mainHandler.post {
            runCatching { speechRecognizer?.cancel() }
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
            onListeningChanged(false)
        }
    }

    fun release() {
        released = true
        stopListening()
    }

    private fun beginRecognitionSession() {
        if (!keepListening || released || pausedForTts) return
        val remainingCooldown = cooldownUntilMs - System.currentTimeMillis()
        if (remainingCooldown > 0L) {
            mainHandler.removeCallbacks(cooldownResumeRunnable)
            mainHandler.postDelayed(cooldownResumeRunnable, remainingCooldown)
            return
        }
        mainHandler.removeCallbacks(restartRunnable)
        utteranceHandled = false
        runCatching {
            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                    setRecognitionListener(listener)
                }
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            speechRecognizer?.startListening(intent)
            onListeningChanged(true)
        }.onFailure { err ->
            onListeningChanged(false)
            onAvailabilityError(err.localizedMessage ?: "تعذر تشغيل الميكروفون.")
        }
    }

    private fun scheduleRestart(delayMs: Long = 500L) {
        if (!keepListening || released || pausedForTts) return
        val effectiveDelay = maxOf(delayMs, cooldownUntilMs - System.currentTimeMillis())
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.postDelayed(restartRunnable, effectiveDelay)
    }

    private fun handleTranscriptCandidates(candidates: List<String>, isFinal: Boolean) {
        if (pausedForTts || System.currentTimeMillis() < cooldownUntilMs) return
        val text = candidates.firstOrNull { it.isNotBlank() } ?: return
        if (candidates.any { echoChecker(it) }) {
            return
        }
        onTranscriptUpdate(text)

        // Strict single execution: execute only on final utterance (never repeat during interim partials)
        if (!isFinal || utteranceHandled) return

        val normText = normalizeArabicVoiceText(text)
        val now = System.currentTimeMillis()
        if (normText.isBlank()) return
        if (normText == lastExecutedNormTranscript && now - lastCommandTimestamp < 3_500L) {
            return
        }

        val ctx = contextProvider()

        // Evaluate real microphone RMS telemetry for Vocal Sentiment Mirror
        val rmsSnapshot = synchronized(currentUtteranceRmsSamples) {
            currentUtteranceRmsSamples.toList().also { currentUtteranceRmsSamples.clear() }
        }
        val sentiment = AutonomousAgentEngine.analyzeVocalStressSamples(rmsSnapshot, text)
        if (sentiment.isStressed) {
            onVocalSentimentDetected(sentiment, text)
        }

        for (candidate in candidates) {
            val cmd = parseBeastVoiceCommand(candidate, ctx)
            if (cmd != null) {
                utteranceHandled = true
                lastCommandTimestamp = now
                lastExecutedNormTranscript = normalizeArabicVoiceText(candidate)
                onCommandRecognized(cmd, candidate)
                return
            }
        }

        // Unrecognized speech -> helpful Arabic clarification prompt (never silent)
        utteranceHandled = true
        lastCommandTimestamp = now
        lastExecutedNormTranscript = normText
        val suggestion = buildBeastFallbackSuggestion(text, ctx)
        onCommandRecognized(BeastVoiceCommand.ClarifyIntent(suggestion), text)
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            utteranceHandled = false
            synchronized(currentUtteranceRmsSamples) {
                currentUtteranceRmsSamples.clear()
            }
            if (!pausedForTts) {
                onListeningChanged(true)
            }
        }

        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {
            if (!pausedForTts && rmsdB.isFinite()) {
                synchronized(currentUtteranceRmsSamples) {
                    if (currentUtteranceRmsSamples.size < 160) {
                        currentUtteranceRmsSamples.add(rmsdB)
                    }
                }
            }
        }
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}

        override fun onError(error: Int) {
            if (pausedForTts) return
            val delay = when (error) {
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 700L
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 350L
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    keepListening = false
                    onListeningChanged(false)
                    onAvailabilityError("يرجى منح صلاحية الميكروفون لتفعيل بيست بدون كبس.")
                    return
                }
                else -> 1200L
            }
            scheduleRestart(delay)
        }

        override fun onResults(results: Bundle?) {
            val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            handleTranscriptCandidates(list, isFinal = true)
            scheduleRestart(750L)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val list = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            handleTranscriptCandidates(list, isFinal = false)
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }
}
