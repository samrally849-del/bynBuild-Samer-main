package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ProphecyStatus
import com.example.model.SignalDirection
import com.example.model.TwinEmotionalState
import com.example.model.formatPrice
import com.example.ui.theme.BearishContainer
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BullishContainer
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.CardDark
import com.example.ui.theme.CardElevated
import com.example.ui.theme.EmeraldTeal
import com.example.ui.theme.EmeraldTealSoft
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NeutralAmber
import com.example.ui.theme.NeutralContainer
import com.example.ui.theme.NumericTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.FloorTickerFeed
import com.example.ui.viewmodel.SciFiViewModel
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

private val CyberCyan = Color(0xFF38BDF8)
private val NeonViolet = Color(0xFFA855F7)

private data class FloorWindowBox(
    val id: String,
    val title: String,
    val xPx: Float,
    val yPx: Float,
    val widthDp: Float,
    val heightDp: Float
)

@Composable
fun TradingFloorScreen(
    sciFiViewModel: SciFiViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val feeds by sciFiViewModel.floorFeeds.collectAsStateWithLifecycle()
    val news by sciFiViewModel.floorNews.collectAsStateWithLifecycle()
    val isLoading by sciFiViewModel.isFloorLoading.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        if (feeds.isEmpty()) {
            sciFiViewModel.refreshTradingFloor()
        }
    }

    val windows = remember {
        mutableStateMapOf(
            "XAU/USD" to FloorWindowBox("XAU/USD", "الذهب XAU/USD", 12f, 12f, 220f, 175f),
            "EUR/USD" to FloorWindowBox("EUR/USD", "اليورو EUR/USD", 244f, 12f, 220f, 175f),
            "BTC/USD" to FloorWindowBox("BTC/USD", "البيتكوين BTC/USD", 12f, 200f, 220f, 175f),
            "NEWS" to FloorWindowBox("NEWS", "رادار الأخبار العالمي", 244f, 200f, 220f, 175f)
        )
    }

    fun resetWindows(maxW: Float) {
        val compact = maxW < 490f
        val colW = if (compact) (maxW - 30f).coerceAtLeast(180f) else ((maxW - 36f) / 2f).coerceIn(190f, 340f)
        windows["XAU/USD"] = FloorWindowBox("XAU/USD", "الذهب XAU/USD", 12f, 12f, colW, 172f)
        windows["EUR/USD"] = FloorWindowBox("EUR/USD", "اليورو EUR/USD", if (compact) 12f else (colW + 24f), if (compact) 196f else 12f, colW, 172f)
        windows["BTC/USD"] = FloorWindowBox("BTC/USD", "البيتكوين BTC/USD", 12f, if (compact) 380f else 196f, colW, 172f)
        windows["NEWS"] = FloorWindowBox("NEWS", "رادار الأخبار العالمي", if (compact) 12f else (colW + 24f), if (compact) 564f else 196f, colW, 172f)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("trading_floor_screen")
    ) {
        SciFiSubScreenTopBar(
            title = "غرفة التداول المؤسسية",
            subtitle = "اسحب أي شاشة لتحريكها أو اسحب الزاوية السفلية لتكبيرها/تصغيرها",
            onBack = onBack,
            trailingAction = {
                IconButton(
                    onClick = { sciFiViewModel.refreshTradingFloor() },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("floor_refresh_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "تحديث الشاشات", tint = EmeraldTeal)
                }
            }
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg)
                .padding(8.dp)
        ) {
            val density = LocalDensity.current
            val containerW = maxWidth.value
            val containerH = maxHeight.value

            LaunchedEffect(containerW) {
                if (containerW < 490f && (windows["EUR/USD"]?.xPx ?: 0f) > 20f) {
                    resetWindows(containerW)
                }
            }

            val keysOrder = listOf("XAU/USD", "EUR/USD", "BTC/USD", "NEWS")
            keysOrder.forEach { key ->
                val win = windows[key] ?: return@forEach
                val maxOffsetX = with(density) { (containerW - win.widthDp).coerceAtLeast(0f).dp.toPx() }
                val maxOffsetY = with(density) { (containerH - win.heightDp).coerceAtLeast(0f).dp.toPx() }
                val clampedX = win.xPx.coerceIn(0f, maxOffsetX)
                val clampedY = win.yPx.coerceIn(0f, maxOffsetY)

                Surface(
                    modifier = Modifier
                        .offset { IntOffset(clampedX.roundToInt(), clampedY.roundToInt()) }
                        .size(width = win.widthDp.dp, height = win.heightDp.dp)
                        .testTag("floor_window_$key"),
                    shape = RoundedCornerShape(16.dp),
                    color = CardDark,
                    border = BorderStroke(1.2.dp, if (key == "NEWS") GoldAccent.copy(alpha = 0.65f) else EmeraldTeal.copy(alpha = 0.65f))
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Draggable Header
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(CardElevated)
                                    .pointerInput(key, containerW, containerH) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            val cur = windows[key] ?: return@detectDragGestures
                                            val maxX = with(density) { (containerW - cur.widthDp).coerceAtLeast(0f).dp.toPx() }
                                            val maxY = with(density) { (containerH - cur.heightDp).coerceAtLeast(0f).dp.toPx() }
                                            windows[key] = cur.copy(
                                                xPx = (cur.xPx + dragAmount.x).coerceIn(0f, maxX),
                                                yPx = (cur.yPx + dragAmount.y).coerceIn(0f, maxY)
                                            )
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = win.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = Icons.Rounded.DragIndicator,
                                    contentDescription = "اسحب لتحريك الشاشة",
                                    tint = EmeraldTeal,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            if (key == "NEWS") {
                                LazyColumn(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (news.isEmpty()) {
                                        item {
                                            Text(
                                                text = if (isLoading) "جاري جلب الأخبار..." else "اضغط تحديث لجلب الأخبار المباشرة",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextMuted
                                            )
                                        }
                                    } else {
                                        items(news.take(5)) { ev ->
                                            Text(
                                                text = "• [${ev.currency}] ${ev.title} (${ev.timeLabel})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            } else {
                                val feed = feeds[key]
                                FloorTickerPanelBody(
                                    feed = feed,
                                    isLoading = isLoading,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(10.dp)
                                )
                            }
                        }

                        // Resize Handle at Bottom-End
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(34.dp)
                                .pointerInput(key, containerW, containerH) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        val cur = windows[key] ?: return@detectDragGestures
                                        val dxDp = with(density) { dragAmount.x.toDp().value }
                                        val dyDp = with(density) { dragAmount.y.toDp().value }
                                        windows[key] = cur.copy(
                                            widthDp = (cur.widthDp + dxDp).coerceIn(170f, containerW.coerceAtLeast(220f)),
                                            heightDp = (cur.heightDp + dyDp).coerceIn(140f, containerH.coerceAtLeast(200f))
                                        )
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInFull,
                                contentDescription = "تغيير حجم الشاشة",
                                tint = GoldAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloorTickerPanelBody(
    feed: FloorTickerFeed?,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    if (feed == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (isLoading) {
                CircularProgressIndicator(color = EmeraldTeal, modifier = Modifier.size(22.dp))
            } else {
                Text("جاري التحميل...", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
        }
        return
    }
    val isUp = feed.changePct >= 0.0
    val accent = if (isUp) BullishGreen else BearishRed
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatPrice(feed.price, feed.decimals),
                style = NumericTextStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.ExtraBold),
                color = TextPrimary
            )
            Text(
                text = "${if (isUp) "+" else ""}${String.format(Locale.US, "%.2f", feed.changePct)}%",
                style = NumericTextStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                color = accent
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 4.dp)
        ) {
            val closes = feed.candles.map { it.close }
            if (closes.size < 2) return@Canvas
            val minC = closes.minOrNull() ?: return@Canvas
            val maxC = max(closes.maxOrNull() ?: minC, minC + 1e-6)
            val span = maxC - minC
            val stepX = size.width / (closes.size - 1).toFloat()
            val path = Path()
            closes.forEachIndexed { idx, c ->
                val x = idx * stepX
                val y = size.height - (((c - minC) / span).toFloat() * size.height)
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = accent,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        Text(
            text = feed.trendArabic,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ProphecyLogScreen(
    sciFiViewModel: SciFiViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val persisted by sciFiViewModel.persistedState.collectAsStateWithLifecycle()
    val prophecies = persisted.prophecies
    val resolved = prophecies.filter { it.status != ProphecyStatus.PENDING }
    val correctCount = resolved.count { it.status == ProphecyStatus.CORRECT }
    val accuracyPct = if (resolved.isEmpty()) 0 else (correctCount * 100) / resolved.size

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("prophecy_log_screen")
    ) {
        SciFiSubScreenTopBar(
            title = "سجل النبوءات (Prophecy Log)",
            subtitle = "آخر ${prophecies.size} توقعات لـ BEAST وتقييم دقتها بالأسعار الحية",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = CardDark,
                    border = BorderStroke(1.3.dp, EmeraldTeal.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "نسبة دقة نبوءات BEAST",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "محسوبة من ${resolved.size} نبوءة مكتملة ($correctCount ناجحة من أصل ${prophecies.size} مسجلة)",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = EmeraldTealSoft,
                            border = BorderStroke(2.dp, EmeraldTeal)
                        ) {
                            Box(
                                modifier = Modifier.size(68.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$accuracyPct%",
                                    style = NumericTextStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold),
                                    color = EmeraldTeal
                                )
                            }
                        }
                    }
                }
            }

            if (prophecies.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CardDark,
                        border = BorderStroke(1.dp, BorderSubtle)
                    ) {
                        Text(
                            text = "لا توجد نبوءات مسجلة بعد. قم بتوليد إشارة في المحرك أو مركز القيادة لتسجيلها تلقائياً هنا.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(prophecies) { entry ->
                    val statusColor = when (entry.status) {
                        ProphecyStatus.CORRECT -> BullishGreen
                        ProphecyStatus.MISSED -> BearishRed
                        ProphecyStatus.PENDING -> GoldAccent
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CardDark,
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.6f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${entry.symbol} (${entry.timeframeLabel}) • ${entry.direction.arabicTitle} (${entry.confidencePercent}%)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = entry.status.arabicLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "دخول: ${formatPrice(entry.entryPrice, entry.decimals)}  |  هدف: ${formatPrice(entry.takeProfit, entry.decimals)}  |  وقف: ${formatPrice(entry.stopLoss, entry.decimals)}",
                                style = NumericTextStyle.copy(fontSize = 11.5.sp),
                                color = TextSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = entry.timestampDisplay,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                                OutlinedButton(
                                    onClick = { sciFiViewModel.saveProphecyToVault(entry) },
                                    border = BorderStroke(1.dp, NeonViolet.copy(alpha = 0.7f)),
                                    modifier = Modifier.heightIn(min = 40.dp)
                                ) {
                                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = NeonViolet, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("حفظ في الخزانة", color = NeonViolet, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VaultScreen(
    sciFiViewModel: SciFiViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val persisted by sciFiViewModel.persistedState.collectAsStateWithLifecycle()
    val isUnlocked by sciFiViewModel.isVaultUnlocked.collectAsStateWithLifecycle()
    val vaultError by sciFiViewModel.vaultError.collectAsStateWithLifecycle()

    var pinInput by remember { mutableStateOf("") }
    var titleInput by remember { mutableStateOf("") }
    var symbolInput by remember { mutableStateOf("XAU/USD") }
    var entryInput by remember { mutableStateOf("") }
    var exitInput by remember { mutableStateOf("") }
    var profitInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("vault_screen")
    ) {
        SciFiSubScreenTopBar(
            title = "خزانة الأسرار (The Vault)",
            subtitle = "أرشيف خاص مشفّر بكلمة سر لأفضل صفقاتك الرابحة",
            onBack = onBack,
            trailingAction = {
                if (isUnlocked) {
                    IconButton(
                        onClick = { sciFiViewModel.lockVault() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("vault_lock_button")
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = "قفل الخزانة", tint = GoldAccent)
                    }
                }
            }
        )

        if (!isUnlocked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.widthIn(max = 420.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = CardDark,
                    border = BorderStroke(1.3.dp, NeonViolet.copy(alpha = 0.75f))
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (persisted.hasVaultPin) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = null,
                            tint = NeonViolet,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = if (persisted.hasVaultPin) "أدخل الرمز السري لفتح الخزانة" else "أنشئ رمزاً سرياً للخزانة (4 خانات+)",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { pinInput = it },
                            label = { Text("الرمز السري (PIN / Password)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonViolet,
                                unfocusedBorderColor = BorderSubtle,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vault_pin_input")
                        )
                        if (!vaultError.isNullOrBlank()) {
                            Text(
                                text = vaultError.orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                color = BearishRed
                            )
                        }
                        Button(
                            onClick = {
                                if (persisted.hasVaultPin) {
                                    sciFiViewModel.unlockVault(pinInput)
                                } else {
                                    sciFiViewModel.createVaultPin(pinInput)
                                }
                                pinInput = ""
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonViolet),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("vault_unlock_button")
                        ) {
                            Text(
                                text = if (persisted.hasVaultPin) "فتح الخزانة" else "حفظ الرمز السري وفتح الخزانة",
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = CardDark,
                        border = BorderStroke(1.1.dp, NeonViolet.copy(alpha = 0.65f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "حفظ صفقة رابحة أو ملاحظة سرية جديدة",
                                style = MaterialTheme.typography.titleSmall,
                                color = NeonViolet,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedTextField(
                                value = titleInput,
                                onValueChange = { titleInput = it },
                                label = { Text("عنوان الصفقة (مثال: قنص ذهب لندن)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = symbolInput,
                                    onValueChange = { symbolInput = it },
                                    label = { Text("الزوج") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = profitInput,
                                    onValueChange = { profitInput = it },
                                    label = { Text("الربح $") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = entryInput,
                                    onValueChange = { entryInput = it },
                                    label = { Text("سعر الدخول") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = exitInput,
                                    onValueChange = { exitInput = it },
                                    label = { Text("سعر الخروج") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = noteInput,
                                onValueChange = { noteInput = it },
                                label = { Text("سر نجاح الصفقة") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    sciFiViewModel.saveEntryToVault(
                                        title = titleInput,
                                        symbol = symbolInput,
                                        direction = SignalDirection.BULLISH,
                                        entryPrice = entryInput.toDoubleOrNull() ?: 0.0,
                                        exitPrice = exitInput.toDoubleOrNull() ?: 0.0,
                                        profitUsd = profitInput.toDoubleOrNull() ?: 0.0,
                                        note = noteInput
                                    )
                                    titleInput = ""
                                    entryInput = ""
                                    exitInput = ""
                                    profitInput = ""
                                    noteInput = ""
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonViolet),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("vault_save_entry_button")
                            ) {
                                Text("حفظ في خزانة الأسرار", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                items(persisted.vaultEntries) { item ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CardDark,
                        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "${item.title} • ${item.symbol}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = GoldAccent,
                                    fontWeight = FontWeight.Bold
                                )
                                if (item.profitUsd != 0.0) {
                                    Text(
                                        text = "الربح الصافي: +$${String.format(Locale.US, "%.2f", item.profitUsd)}",
                                        style = NumericTextStyle.copy(fontSize = 12.5.sp),
                                        color = BullishGreen
                                    )
                                }
                                if (item.note.isNotBlank()) {
                                    Text(
                                        text = item.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                                Text(
                                    text = item.savedDateLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                            IconButton(
                                onClick = { sciFiViewModel.deleteVaultEntry(item.id) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "حذف", tint = BearishRed)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NewsHunterScreen(
    sciFiViewModel: SciFiViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val alert by sciFiViewModel.newsHunterAlert.collectAsStateWithLifecycle()
    val events by sciFiViewModel.floorNews.collectAsStateWithLifecycle()
    val customInput by sciFiViewModel.newsHunterHeadlineInput.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("news_hunter_screen")
    ) {
        SciFiSubScreenTopBar(
            title = "المخبر السري • صياد الأخبار",
            subtitle = "فحص العناوين العالمية للكلمات الخطرة (Fed / War / Crash / CPI)",
            onBack = onBack,
            trailingAction = {
                IconButton(
                    onClick = { sciFiViewModel.scanNewsHunter() },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "فحص الآن", tint = EmeraldTeal)
                }
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                val accent = if (alert.hasDanger) BearishRed else BullishGreen
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (alert.hasDanger) BearishContainer else BullishContainer,
                    border = BorderStroke(1.4.dp, accent)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (alert.hasDanger) Icons.Rounded.WarningAmber else Icons.Rounded.Newspaper,
                                contentDescription = null,
                                tint = accent
                            )
                            Text(
                                text = alert.severityArabic,
                                style = MaterialTheme.typography.titleMedium,
                                color = accent,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Text(
                            text = alert.headline,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        if (alert.matchedKeyword != null) {
                            val voiceText = alert.informantVoiceWarningArabic.ifBlank { alert.voiceWarningArabic }
                            Text(
                                text = "الكلمة المرصودة: ${alert.matchedKeyword} • تحذير المخبر السري: «$voiceText»",
                                style = MaterialTheme.typography.labelMedium,
                                color = GoldAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = CardDark,
                    border = BorderStroke(1.dp, BorderSubtle)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "فحص خبر عاجل يدوياً عبر رادار بيست",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = customInput,
                            onValueChange = { sciFiViewModel.onNewsHunterInputChanged(it) },
                            label = { Text("الصق عنوان الخبر (مثال: Fed emergency rate hike / War)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("news_hunter_input")
                        )
                        Button(
                            onClick = { sciFiViewModel.scanNewsHunter(customInput) },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("news_hunter_scan_button")
                        ) {
                            Text("فحص الخبر الآن", color = ObsidianBg, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            items(events.take(15)) { ev ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CardDark,
                    border = BorderStroke(1.dp, BorderSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "[${ev.currency}] ${ev.title}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = ev.timeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        Text(
                            text = ev.impact.name,
                            style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = GoldAccent
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DigitalTwinScreen(
    sciFiViewModel: SciFiViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val twin by sciFiViewModel.digitalTwinProfile.collectAsStateWithLifecycle()

    val auraColor = when (twin.emotionalState) {
        TwinEmotionalState.DISCIPLINED -> BullishGreen
        TwinEmotionalState.CAUTIOUS -> NeutralAmber
        TwinEmotionalState.EMOTIONAL -> BearishRed
    }

    val pulse = rememberInfiniteTransition(label = "twin_pulse")
    val auraScale by pulse.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "twin_aura"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("digital_twin_screen")
    ) {
        SciFiSubScreenTopBar(
            title = "التوأم الرقمي (Digital Twin)",
            subtitle = "مرآة انضباطك النفسي وسجلك الواقعي في السوق",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CardDark,
                    border = BorderStroke(1.3.dp, auraColor.copy(alpha = 0.75f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Holographic Avatar Canvas
                        Canvas(modifier = Modifier.size(150.dp)) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(auraColor.copy(alpha = 0.35f), Color.Transparent)
                                ),
                                radius = (size.minDimension * 0.45f) * auraScale,
                                center = Offset(cx, cy)
                            )
                            drawCircle(
                                color = auraColor,
                                radius = size.minDimension * 0.36f,
                                center = Offset(cx, cy),
                                style = Stroke(width = 2.5.dp.toPx())
                            )
                            // Holographic head + shoulders silhouette
                            drawCircle(
                                color = auraColor.copy(alpha = 0.85f),
                                radius = size.minDimension * 0.12f,
                                center = Offset(cx, cy - size.minDimension * 0.10f)
                            )
                            drawArc(
                                color = auraColor.copy(alpha = 0.75f),
                                startAngle = 195f,
                                sweepAngle = 150f,
                                useCenter = false,
                                topLeft = Offset(cx - size.minDimension * 0.20f, cy + size.minDimension * 0.06f),
                                size = androidx.compose.ui.geometry.Size(size.minDimension * 0.40f, size.minDimension * 0.28f),
                                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }

                        Text(
                            text = twin.emotionalState.arabicLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = auraColor,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = twin.warningArabic,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = twin.coachingTipArabic,
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldTeal,
                            textAlign = TextAlign.Center
                        )

                        if (twin.isStressInterventionActive) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = BearishContainer,
                                border = BorderStroke(1.3.dp, BearishRed),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("digital_twin_stress_stop_banner")
                            ) {
                                Text(
                                    text = "🛑 تدخل التوأم الرقمي: ${twin.stressStopMessageArabic.ifBlank { "أنت متوتر، دعنا نتوقف" }}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = BearishRed,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TwinStatBox("صفقات رابحة", "${twin.winCount}", BullishGreen, Modifier.weight(1f))
                            TwinStatBox("صفقات خاسرة", "${twin.lossCount}", BearishRed, Modifier.weight(1f))
                            TwinStatBox("خطر العاطفة", "${twin.emotionalRiskScore}%", auraColor, Modifier.weight(1f))
                            TwinStatBox("توتر الصوت", "${twin.vocalStressScore}%", GoldAccent, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TwinStatBox(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = ObsidianBg,
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Text(
                text = value,
                style = NumericTextStyle.copy(fontSize = 17.sp, fontWeight = FontWeight.ExtraBold),
                color = color
            )
        }
    }
}

@Composable
fun TimeLockScreen(
    sciFiViewModel: SciFiViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val persisted by sciFiViewModel.persistedState.collectAsStateWithLifecycle()
    val nowMillis by sciFiViewModel.nowMillis.collectAsStateWithLifecycle()
    val lock = persisted.timeLockState
    val isLocked = lock.isLocked(nowMillis)

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("time_lock_screen")
    ) {
        SciFiSubScreenTopBar(
            title = "القفل الزمني (Time Lock)",
            subtitle = "حماية تلقائية لمدة 24 ساعة عند تسجيل 3 خسائر متتالية",
            onBack = onBack
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 460.dp),
                shape = RoundedCornerShape(22.dp),
                color = if (isLocked) BearishContainer else CardDark,
                border = BorderStroke(1.4.dp, if (isLocked) BearishRed else GoldAccent)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LockClock,
                        contentDescription = null,
                        tint = if (isLocked) BearishRed else GoldAccent,
                        modifier = Modifier.size(52.dp)
                    )
                    Text(
                        text = if (isLocked) "بيست يحميك: خذ استراحة، السوق لا يهرب" else "درع الانضباط النفسي نشط",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                    if (isLocked) {
                        Text(
                            text = formatDurationMs(lock.remainingMillis(nowMillis)),
                            style = NumericTextStyle.copy(fontSize = 30.sp, fontWeight = FontWeight.ExtraBold),
                            color = BearishRed
                        )
                        Text(
                            text = "تم تفعيل القفل تلقائياً بعد 3 صفقات خاسرة متتالية لمنع التداول الانتقامي وحماية رأس المال.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Text(
                            text = "عداد الخسائر المتتالية الحالي: ${lock.consecutiveLosses} / 3",
                            style = NumericTextStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                            color = GoldAccent
                        )
                        Text(
                            text = "عند خسارة 3 صفقات متتالية في المحاكي، سيقوم بيست بقفل توليد الإشارات والتداول لمدة 24 ساعة تلقائياً.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GlobalTimeLockBanner(
    remainingMillis: Long,
    onOpenTimeLock: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onOpenTimeLock() }
            .testTag("global_time_lock_banner"),
        shape = RoundedCornerShape(14.dp),
        color = BearishContainer,
        border = BorderStroke(1.3.dp, BearishRed)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.LockClock, contentDescription = null, tint = BearishRed, modifier = Modifier.size(20.dp))
                Text(
                    text = "🔒 بيست يحميك: خذ استراحة، السوق لا يهرب",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = formatDurationMs(remainingMillis),
                style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold),
                color = BearishRed
            )
        }
    }
}

private fun formatDurationMs(millis: Long): String {
    val totalSec = (millis / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
}
