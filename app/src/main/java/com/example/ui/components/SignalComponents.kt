package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.central.CentralDecision
import com.example.central.CentralEngineSnapshot
import com.example.central.HiveMindReport
import com.example.central.HiveVote
import com.example.domain.PRICE_MISMATCH_WARNING_ARABIC
import com.example.domain.PriceAccuracyResult
import com.example.domain.SciFiAnalyticsEngine
import com.example.model.Candle
import com.example.model.CandlePressure
import com.example.model.ConfidenceBoosterBreakdown
import com.example.model.DarkPoolLiquidityZone
import com.example.model.GatekeeperStatus
import com.example.model.InsideCandleAnalysis
import com.example.model.SafetyFilterResult
import com.example.model.SignalDirection
import com.example.model.SignalQuality
import com.example.model.SignalResult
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
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NeutralAmber
import com.example.ui.theme.NeutralContainer
import com.example.ui.theme.NumericTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.IndicatorDisplayMode
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

@Composable
fun SignalHeroCard(
    signal: SignalResult,
    onRefresh: () -> Unit,
    onGenerateSignal: () -> Unit,
    modifier: Modifier = Modifier,
    candleCountdownText: String = "",
    lastTickText: String = "",
    autoStreamEnabled: Boolean = true,
    onToggleAutoStream: (() -> Unit)? = null,
    priceAccuracyStatus: PriceAccuracyResult? = null
) {
    val accentColor = when (signal.direction) {
        SignalDirection.BULLISH -> BullishGreen
        SignalDirection.BEARISH -> BearishRed
        SignalDirection.NEUTRAL -> NeutralAmber
    }
    val glowBrush = Brush.verticalGradient(
        colors = listOf(
            CardElevated.copy(alpha = 0.35f),
            CardDark,
            CardDark
        )
    )
    val animatedProgress by animateFloatAsState(
        targetValue = signal.confidencePercent / 100f,
        animationSpec = tween(durationMillis = 600),
        label = "signal_gauge_progress"
    )
    val livePulse = rememberInfiniteTransition(label = "hero_live_pulse")
    val pulseAlpha by livePulse.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hero_dot_alpha"
    )
    val decimals = signal.instrument.decimals

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("signal_result_card"),
        shape = RoundedCornerShape(24.dp),
        color = CardDark,
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.85f))
    ) {
        Column(
            modifier = Modifier
                .background(glowBrush)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .alpha(if (autoStreamEnabled) pulseAlpha else 0.4f)
                            .clip(CircleShape)
                            .background(if (autoStreamEnabled) BullishGreen else NeutralAmber)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (autoStreamEnabled) "بث حي • أحدث إشارة" else "أحدث إشارة",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onToggleAutoStream != null) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onToggleAutoStream)
                                .testTag("hero_auto_stream_toggle"),
                            shape = RoundedCornerShape(50),
                            color = if (autoStreamEnabled) BullishContainer else ObsidianBg,
                            border = BorderStroke(
                                1.dp,
                                if (autoStreamEnabled) BullishGreen.copy(alpha = 0.7f) else BorderSubtle
                            )
                        ) {
                            Text(
                                text = if (autoStreamEnabled) "تلقائي" else "متوقف",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (autoStreamEnabled) BullishGreen else TextMuted,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = lastTickText.ifBlank { signal.timestampDisplay },
                        style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("refresh_signal_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "تحديث الإشارة",
                            tint = EmeraldTeal
                        )
                    }
                }
            }

            if (candleCountdownText.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, BorderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = EmeraldTeal,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "إغلاق الشمعة:",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(
                            text = candleCountdownText,
                            style = NumericTextStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                            color = EmeraldTeal
                        )
                    }
                }
            }

            if (priceAccuracyStatus?.isBlocked == true) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .testTag("signal_price_mismatch_warning"),
                    shape = RoundedCornerShape(16.dp),
                    color = BearishContainer,
                    border = BorderStroke(1.5.dp, BearishRed)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = BearishRed,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = priceAccuracyStatus.warningMessage ?: PRICE_MISMATCH_WARNING_ARABIC,
                            style = MaterialTheme.typography.titleMedium,
                            color = BearishRed,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "سعر التطبيق: ${formatPrice(priceAccuracyStatus.appPrice, decimals)}  •  سعر البروكر/MT5: ${
                                priceAccuracyStatus.brokerPrice?.let { formatPrice(it, decimals) } ?: "-"
                            }  •  الفرق: ${String.format(Locale.US, "%.2f%%", priceAccuracyStatus.diffPercent)}",
                            style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "لن يتم عرض الإشارة إذا تجاوز الفرق 0.1%. استخدم مزامنة السعر بالأسفل لإدخال سعر MT5.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else if (signal.isBlockedByGatekeepers) {
                GatekeeperBlockedNoticeCard(
                    isWeekendClosed = false,
                    passedCount = signal.safetyPassedCount,
                    totalCount = signal.safetyFilters.size.coerceAtLeast(5),
                    modifier = Modifier.padding(vertical = 8.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onGenerateSignal,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("generate_signal_cta")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = ObsidianBg,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "إعادة فحص الفلاتر (${signal.safetyFilters.size.coerceAtLeast(5)} فلاتر)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ObsidianBg
                    )
                }
            } else {
                if (signal.gatekeeperStatus == GatekeeperStatus.WARNING ||
                    signal.gatekeeperStatus == GatekeeperStatus.MEDIUM_RISK
                ) {
                    MediumRiskWarningBanner(
                        passedCount = signal.safetyPassedCount,
                        totalCount = signal.safetyFilters.size.coerceAtLeast(5),
                        gatekeeperStatus = signal.gatekeeperStatus,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }
            // 4K Crisp Precision Radial Gauge + Live 360° Radar behind Signal Circle
            Box(
                modifier = Modifier.size(210.dp),
                contentAlignment = Alignment.Center
            ) {
                LiveRadarSweepCanvas(
                    accentColor = accentColor,
                    whaleDetected = signal.indicators.whaleDetected,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                )

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 10.dp.toPx()
                    val pad = strokeWidth / 2f + 10.dp.toPx()
                    val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                    val topLeft = Offset(pad, pad)
                    val cx = size.width / 2f
                    val cy = size.height / 2f

                    // Precision outer tick marks
                    val outerTickRadius = (size.minDimension / 2f) - 2.dp.toPx()
                    val innerTickRadius = outerTickRadius - 4.5.dp.toPx()
                    for (deg in 0 until 360 step 15) {
                        val rad = deg * PI / 180.0
                        val isMajor = deg % 45 == 0
                        drawLine(
                            color = if (isMajor) TextMuted.copy(alpha = 0.65f) else BorderSubtle.copy(alpha = 0.7f),
                            start = Offset(
                                cx + (innerTickRadius * cos(rad)).toFloat(),
                                cy + (innerTickRadius * sin(rad)).toFloat()
                            ),
                            end = Offset(
                                cx + (outerTickRadius * cos(rad)).toFloat(),
                                cy + (outerTickRadius * sin(rad)).toFloat()
                            ),
                            strokeWidth = if (isMajor) 1.6.dp.toPx() else 1.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }

                    // Track arc
                    drawArc(
                        color = Color(0xFF1A2833),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )

                    // Semi-transparent core so the 360° radar & red whale dot stay visible behind text
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.14f),
                                ObsidianBg.copy(alpha = 0.45f)
                            )
                        ),
                        radius = (size.minDimension / 2f) - pad - 5.dp.toPx()
                    )

                    // Crisp inner hairline ring
                    drawCircle(
                        color = accentColor.copy(alpha = 0.35f),
                        radius = (size.minDimension / 2f) - pad - 8.dp.toPx(),
                        style = Stroke(width = 1.dp.toPx())
                    )

                    // Active confidence sweep arc
                    drawArc(
                        color = accentColor,
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = when (signal.direction) {
                            SignalDirection.BULLISH -> Icons.Rounded.ArrowUpward
                            SignalDirection.BEARISH -> Icons.Rounded.ArrowDownward
                            SignalDirection.NEUTRAL -> Icons.Rounded.Remove
                        },
                        contentDescription = signal.direction.arabicTitle,
                        tint = accentColor,
                        modifier = Modifier.size(46.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = signal.direction.arabicTitle,
                        style = MaterialTheme.typography.headlineLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${signal.confidencePercent}% نسبة الثقة",
                        style = NumericTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        color = TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Metadata Strip matching screenshot
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF103038),
                    border = BorderStroke(1.2.dp, EmeraldTeal)
                ) {
                    Text(
                        text = signal.sourceBadge,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldTeal,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = signal.timeframe.shortLabel,
                    style = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    color = EmeraldTeal
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "·", color = TextMuted, fontSize = 16.sp)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = signal.instrument.symbol,
                    style = NumericTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = formatPrice(signal.currentPrice, decimals),
                    style = NumericTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                    color = GoldAccent
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            val qualityBg = when (signal.quality) {
                SignalQuality.HIGH_PROBABILITY -> BullishContainer
                SignalQuality.MODERATE -> NeutralContainer
                SignalQuality.WAIT_RANGE -> CardElevated
            }
            val qualityBorder = when (signal.quality) {
                SignalQuality.HIGH_PROBABILITY -> BullishGreen
                SignalQuality.MODERATE -> NeutralAmber
                SignalQuality.WAIT_RANGE -> BorderSubtle
            }
            val qualityColor = when (signal.quality) {
                SignalQuality.HIGH_PROBABILITY -> BullishGreen
                SignalQuality.MODERATE -> NeutralAmber
                SignalQuality.WAIT_RANGE -> TextSecondary
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(50),
                color = qualityBg,
                border = BorderStroke(1.2.dp, qualityBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (signal.quality == SignalQuality.HIGH_PROBABILITY) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.Schedule
                        },
                        contentDescription = null,
                        tint = qualityColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = signal.quality.arabicLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = qualityColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = signal.summaryArabic,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Pending Order Card ("أمر معلق")
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pending_order_card"),
                shape = RoundedCornerShape(16.dp),
                color = ObsidianBg,
                border = BorderStroke(1.3.dp, BorderGlow)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "أمر معلق",
                            style = MaterialTheme.typography.titleSmall,
                            color = EmeraldTeal
                        )
                        Text(
                            text = signal.pendingOrderTypeArabic,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    val actionWord = when (signal.direction) {
                        SignalDirection.BEARISH -> "أمر بيع معلق"
                        SignalDirection.BULLISH -> "أمر شراء معلق"
                        SignalDirection.NEUTRAL -> "مراقبة اختراق"
                    }
                    Text(
                        text = "$actionWord عند ${formatPrice(signal.entryPrice, decimals)}، وقف الخسارة ${formatPrice(signal.stopLoss, decimals)}، الهدف ${formatPrice(signal.takeProfit, decimals)}",
                        style = NumericTextStyle.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 22.sp
                        ),
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "العائد / المخاطرة :",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary
                        )
                        Text(
                            text = String.format(Locale.US, "1:%.1f", signal.riskRewardRatio),
                            style = NumericTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                            color = EmeraldTeal
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Strong Forecast Card ("🎯 التوقع القوي")
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = ObsidianBg,
                border = BorderStroke(1.3.dp, accentColor.copy(alpha = 0.75f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.TrackChanges,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "التوقع القوي",
                            style = MaterialTheme.typography.titleSmall,
                            color = accentColor
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = signal.strongForecastArabic,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = GoldAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = signal.invalidationArabic,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Main Glowing CTA ("⚡ توليد إشارة") matching screenshot
            Button(
                onClick = onGenerateSignal,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("generate_signal_cta")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = ObsidianBg,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "توليد إشارة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ObsidianBg
                )
            }
            }
        }
    }
}

@Composable
fun ExecutionDeskCard(
    signal: SignalResult,
    recommendedLotSize: Double,
    mt5Input: String,
    sendingTelegram: Boolean,
    onMt5InputChanged: (String) -> Unit,
    onMt5SyncApply: () -> Unit,
    onOpenManualSyncModal: () -> Unit,
    onSendToTelegram: () -> Unit,
    modifier: Modifier = Modifier,
    priceAccuracyStatus: PriceAccuracyResult? = null
) {
    val decimals = signal.instrument.decimals
    val isPriceBlocked = priceAccuracyStatus?.isBlocked == true
    val isGatekeeperBlocked = signal.isBlockedByGatekeepers

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = CardDark,
        border = BorderStroke(1.2.dp, BorderSubtle)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!isPriceBlocked && !isGatekeeperBlocked) {
            // Execute Now Box ("🕒 نفذ الآن")
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianBg,
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = EmeraldTeal,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "نفذ الآن",
                                style = MaterialTheme.typography.titleSmall,
                                color = EmeraldTeal
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = CardElevated,
                            border = BorderStroke(1.dp, EmeraldTeal.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "لوت مقترح: ${String.format(Locale.US, "%.2f", recommendedLotSize)}",
                                style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                color = GoldAccent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "على وسيطك استخدم Timer واضبطه على ${signal.timeframe.timerDisplay} ثم افتح الصفقة فوراً.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            // Bid / Ask / Spread Strip
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ObsidianBg,
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Spread ${formatPrice(signal.spreadValue, decimals)}",
                        style = NumericTextStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                        color = TextSecondary
                    )
                    Text(
                        text = "Ask ${formatPrice(signal.askPrice, decimals)}",
                        style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = BearishRed
                    )
                    Text(
                        text = "Bid ${formatPrice(signal.bidPrice, decimals)}",
                        style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = BullishGreen
                    )
                }
            }

            // 3 Entry / SL / TP Boxes matching screenshot
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.3.dp, EmeraldTeal.copy(alpha = 0.8f))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "الدخول • BID",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldTeal
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formatPrice(signal.entryPrice, decimals),
                            style = NumericTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.2.dp, BorderSubtle)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "وقف الخسارة",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formatPrice(signal.stopLoss, decimals),
                            style = NumericTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                            color = BearishRed
                        )
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.2.dp, BorderSubtle)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "الهدف",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formatPrice(signal.takeProfit, decimals),
                            style = NumericTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                            color = BullishGreen
                        )
                    }
                }
            }
            } else if (isGatekeeperBlocked) {
                GatekeeperBlockedNoticeCard(
                    isWeekendClosed = false,
                    passedCount = signal.safetyPassedCount,
                    totalCount = signal.safetyFilters.size.coerceAtLeast(5)
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = BearishContainer,
                    border = BorderStroke(1.2.dp, BearishRed)
                ) {
                    Text(
                        text = priceAccuracyStatus?.warningMessage ?: PRICE_MISMATCH_WARNING_ARABIC,
                        style = MaterialTheme.typography.titleSmall,
                        color = BearishRed,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    )
                }
            }

            // Inline MT5 Sync Row ("مزامنة السعر | سعر MT5")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onMt5SyncApply,
                    border = BorderStroke(1.2.dp, if (isPriceBlocked) BearishRed else EmeraldTeal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("mt5_sync_apply_button")
                ) {
                    Text(
                        text = "مزامنة السعر",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (isPriceBlocked) BearishRed else EmeraldTeal
                    )
                }
                OutlinedTextField(
                    value = mt5Input,
                    onValueChange = onMt5InputChanged,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mt5_sync_input"),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    placeholder = {
                        Text(
                            text = "سعر MT5 (${formatPrice(signal.entryPrice, decimals)})",
                            style = NumericTextStyle.copy(fontSize = 13.sp),
                            color = TextMuted
                        )
                    },
                    textStyle = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldTeal,
                        unfocusedBorderColor = BorderSubtle,
                        focusedContainerColor = ObsidianBg,
                        unfocusedContainerColor = ObsidianBg,
                        focusedTextColor = GoldAccent,
                        unfocusedTextColor = GoldAccent
                    )
                )
            }

            Text(
                text = "اكتب السعر الظاهر على شاشة MT5 — يتحرك معه الوقف والهدف ويبقى نفس معدل R:R.",
                style = MaterialTheme.typography.labelMedium,
                color = TextMuted
            )

            // Bottom Action Buttons: Manual Sync Modal + Send to Telegram
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenManualSyncModal,
                    border = BorderStroke(1.2.dp, BorderSubtle),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("open_manual_sync_modal_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = EmeraldTeal,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "مزامنة يدوية",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary
                    )
                }

                if (!isGatekeeperBlocked) {
                    OutlinedButton(
                        onClick = onSendToTelegram,
                        enabled = !sendingTelegram,
                        border = BorderStroke(1.2.dp, EmeraldTeal.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("send_telegram_signal_button")
                    ) {
                        if (sendingTelegram) {
                            CircularProgressIndicator(
                                color = EmeraldTeal,
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = null,
                                tint = EmeraldTeal,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "إرسال لتيليجرام",
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldTeal
                        )
                    }
                }
            }
        }
    }
}

/**
 * COMPACT side-by-side gauges per user's explicit instruction:
 * "بس محرك الخوف والطمع سوي لي اياهن صغار اثنيناتهم ما بتخليهم كبار"
 */
@Composable
fun CompactDualGaugesRow(
    adxValue: Double,
    adxLabel: String,
    fearGreedScore: Int,
    fearGreedLabel: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("compact_dual_gauges_row"),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val adxColor = when {
            adxValue >= 35.0 -> BullishGreen
            adxValue >= 22.0 -> EmeraldTeal
            else -> NeutralAmber
        }
        CompactSemiGaugeCard(
            badge = "ADX",
            title = "قوة الترند",
            value = adxValue.toInt().coerceIn(0, 99),
            statusLabel = adxLabel,
            accentColor = adxColor,
            modifier = Modifier
                .weight(1f)
                .testTag("compact_adx_gauge")
        )

        val fgColor = when {
            fearGreedScore >= 65 -> BullishGreen
            fearGreedScore >= 42 -> NeutralAmber
            else -> BearishRed
        }
        CompactSemiGaugeCard(
            badge = "F&G",
            title = "الخوف والطمع",
            value = fearGreedScore.coerceIn(0, 100),
            statusLabel = fearGreedLabel,
            accentColor = fgColor,
            modifier = Modifier
                .weight(1f)
                .testTag("compact_fg_gauge")
        )
    }
}

@Composable
private fun CompactSemiGaugeCard(
    badge: String,
    title: String,
    value: Int,
    statusLabel: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val animatedSweep by animateFloatAsState(
        targetValue = (value / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 550),
        label = "compact_gauge_$badge"
    )

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = CardDark,
        border = BorderStroke(1.2.dp, BorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accentColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = badge,
                        style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Compact Semi-Circular Arc + Needle
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Canvas(
                    modifier = Modifier
                        .size(width = 112.dp, height = 62.dp)
                ) {
                    val strokeW = 7.dp.toPx()
                    val pad = strokeW / 2f + 5.dp.toPx()
                    val arcDiameter = min(size.width - pad * 2, (size.height - pad) * 2f)
                    val left = (size.width - arcDiameter) / 2f
                    val top = size.height - arcDiameter / 2f - 4.dp.toPx()
                    val arcSize = Size(arcDiameter, arcDiameter)
                    val cx = left + arcDiameter / 2f
                    val cy = top + arcDiameter / 2f

                    // Precision outer scale ticks
                    val tickOuter = (arcDiameter / 2f) + strokeW * 0.65f
                    val tickInner = tickOuter - 3.dp.toPx()
                    for (step in 0..4) {
                        val aRad = (180.0 + step * 45.0) * PI / 180.0
                        drawLine(
                            color = TextMuted.copy(alpha = 0.7f),
                            start = Offset(cx + (tickInner * cos(aRad)).toFloat(), cy + (tickInner * sin(aRad)).toFloat()),
                            end = Offset(cx + (tickOuter * cos(aRad)).toFloat(), cy + (tickOuter * sin(aRad)).toFloat()),
                            strokeWidth = 1.4.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }

                    drawArc(
                        color = Color(0xFF1A2833),
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(left, top),
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )

                    drawArc(
                        color = accentColor,
                        startAngle = 180f,
                        sweepAngle = 180f * animatedSweep,
                        useCenter = false,
                        topLeft = Offset(left, top),
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )

                    // Crisp Needle
                    val angleRad = (180.0 + 180.0 * animatedSweep) * PI / 180.0
                    val needleLen = (arcDiameter / 2f) - strokeW * 0.65f
                    val nx = cx + (needleLen * cos(angleRad)).toFloat()
                    val ny = cy + (needleLen * sin(angleRad)).toFloat()

                    drawLine(
                        color = TextPrimary,
                        start = Offset(cx, cy),
                        end = Offset(nx, ny),
                        strokeWidth = 2.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = TextPrimary,
                        radius = 3.5.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = value.toString(),
                    style = NumericTextStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "• $statusLabel",
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun MiniCandlestickChart(
    candles: List<Candle>,
    signal: SignalResult,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 230.dp,
    eagleEyeEnabled: Boolean? = null,
    darkPoolZones: List<DarkPoolLiquidityZone>? = null,
    onToggleEagleEye: (() -> Unit)? = null,
    indicatorDisplayMode: IndicatorDisplayMode = IndicatorDisplayMode.ALL
) {
    if (candles.isEmpty()) return

    var windowCount by remember { mutableIntStateOf(45) }
    var panOffsetFromEnd by remember { mutableIntStateOf(0) }
    var inspectedIndex by remember { mutableStateOf<Int?>(null) }
    var dragAccumPx by remember { mutableFloatStateOf(0f) }
    var localEagleEye by remember { mutableStateOf(false) }

    val activeEagleEye = eagleEyeEnabled ?: localEagleEye
    val resolvedDarkPools = remember(candles, signal.currentPrice, darkPoolZones) {
        darkPoolZones ?: SciFiAnalyticsEngine().detectDarkPoolLiquidityZones(candles, signal.currentPrice)
    }

    val clampedWindow = windowCount.coerceIn(18, min(140, candles.size))
    val maxPan = (candles.size - clampedWindow).coerceAtLeast(0)
    val clampedPan = panOffsetFromEnd.coerceIn(0, maxPan)
    val endExclusive = (candles.size - clampedPan).coerceIn(1, candles.size)
    val startIndex = (endExclusive - clampedWindow).coerceAtLeast(0)
    val visibleCandles = candles.subList(startIndex, endExclusive)
    if (visibleCandles.isEmpty()) return

    fun sliceEmaTail(fullSeries: List<Double>): List<Double> {
        if (fullSeries.isEmpty()) return emptyList()
        val offset = candles.size - fullSeries.size
        val mappedStart = (startIndex - offset).coerceIn(0, fullSeries.size)
        val mappedEnd = (endExclusive - offset).coerceIn(mappedStart, fullSeries.size)
        return fullSeries.subList(mappedStart, mappedEnd)
    }

    val ema20Tail = sliceEmaTail(signal.indicators.ema20Series)
    val ema50Tail = sliceEmaTail(signal.indicators.ema50Series)
    val decimals = signal.instrument.decimals

    val pulse = rememberInfiniteTransition(label = "live_candle_pulse")
    val liveGlowAlpha by pulse.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_candle_glow"
    )

    val inspectedCandle = inspectedIndex?.takeIf { it in visibleCandles.indices }?.let { visibleCandles[it] }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("interactive_candlestick_chart"),
        shape = RoundedCornerShape(18.dp),
        color = CardDark,
        border = BorderStroke(1.2.dp, BorderSubtle)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "الشارت التفاعلي (${visibleCandles.size} شمعة)",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "اسحب يميناً/يساراً للتمرير • المس الشمعة للتفاصيل",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (indicatorDisplayMode == IndicatorDisplayMode.RSI_ONLY) {
                        LegendDot(
                            label = "RSI(14): ${String.format(Locale.US, "%.1f", signal.indicators.rsi14)}",
                            color = EmeraldTeal
                        )
                    } else {
                        LegendDot("EMA20", EmeraldTeal)
                        LegendDot("EMA50", GoldAccent)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Interactive Zoom & Reset Controls Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                windowCount = (windowCount - 10).coerceAtLeast(18)
                                inspectedIndex = null
                            }
                            .testTag("chart_zoom_in_button"),
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, BorderSubtle)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "تكبير",
                                tint = EmeraldTeal,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                windowCount = (windowCount + 10).coerceAtMost(min(140, candles.size))
                                inspectedIndex = null
                            }
                            .testTag("chart_zoom_out_button"),
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, BorderSubtle)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "تصغير",
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (clampedPan > 0 || inspectedCandle != null) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    panOffsetFromEnd = 0
                                    inspectedIndex = null
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = EmeraldTeal.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, EmeraldTeal.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = "الأحدث",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldTeal,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                // Eagle Eye X-Ray Toggle + Live Price Badge
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (onToggleEagleEye != null) {
                                    onToggleEagleEye()
                                } else {
                                    localEagleEye = !localEagleEye
                                }
                            }
                            .testTag("eagle_eye_toggle_button"),
                        shape = RoundedCornerShape(8.dp),
                        color = if (activeEagleEye) Color(0xFF1A103D) else ObsidianBg,
                        border = BorderStroke(
                            1.1.dp,
                            if (activeEagleEye) Color(0xFF38BDF8) else BorderSubtle
                        )
                    ) {
                        Text(
                            text = if (activeEagleEye) "🦅 عين الصقر X-Ray" else "🦅 عين الصقر",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (activeEagleEye) Color(0xFF38BDF8) else TextSecondary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = formatPrice(signal.currentPrice, decimals),
                            style = NumericTextStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                            color = GoldAccent,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (activeEagleEye) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("eagle_eye_xray_banner"),
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF101936),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.65f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "🦅 وضع الأشعة السينية (Eagle Eye): تم رصد ${resolvedDarkPools.size} جيوب سيولة مخفية (Dark Pools)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF38BDF8),
                            fontWeight = FontWeight.Bold
                        )
                        if (resolvedDarkPools.isNotEmpty()) {
                            Text(
                                text = resolvedDarkPools.joinToString(" • ") { zone ->
                                    "${if (zone.isBullishSupport) "طلب" else "عرض"} @ ${formatPrice(zone.centerPrice, decimals)}"
                                },
                                style = NumericTextStyle.copy(fontSize = 10.5.sp),
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            if (inspectedCandle != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, EmeraldTeal.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = inspectedCandle.datetime.substringAfter(' ', inspectedCandle.datetime).take(8),
                            style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = EmeraldTeal
                        )
                        Text(
                            text = "O:${formatPrice(inspectedCandle.open, decimals)}  H:${formatPrice(inspectedCandle.high, decimals)}  L:${formatPrice(inspectedCandle.low, decimals)}  C:${formatPrice(inspectedCandle.close, decimals)}",
                            style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeight)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianBg)
                    .pointerInput(visibleCandles.size, candles.size, clampedWindow) {
                        detectTapGestures { offset ->
                            val idx = ((offset.x / size.width) * visibleCandles.size)
                                .toInt()
                                .coerceIn(0, visibleCandles.lastIndex)
                            inspectedIndex = if (inspectedIndex == idx) null else idx
                        }
                    }
                    .pointerInput(visibleCandles.size, candles.size, clampedWindow) {
                        detectHorizontalDragGestures(
                            onDragEnd = { dragAccumPx = 0f },
                            onHorizontalDrag = { _, dragAmount ->
                                dragAccumPx += dragAmount
                                val pxPerCandle = (size.width / visibleCandles.size.toFloat()).coerceAtLeast(8f)
                                val deltaCandles = (dragAccumPx / pxPerCandle).toInt()
                                if (deltaCandles != 0) {
                                    dragAccumPx -= deltaCandles * pxPerCandle
                                    panOffsetFromEnd = (panOffsetFromEnd + deltaCandles).coerceIn(0, maxPan)
                                    inspectedIndex = null
                                }
                            }
                        )
                    }
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                val allPrices = buildList {
                    visibleCandles.forEach {
                        add(it.high)
                        add(it.low)
                    }
                    if (clampedPan == 0) {
                        add(signal.entryPrice)
                        add(signal.stopLoss)
                        add(signal.takeProfit)
                    }
                }
                val minP = allPrices.minOrNull() ?: return@Canvas
                val maxP = allPrices.maxOrNull() ?: return@Canvas
                val range = max(maxP - minP, 1e-6)

                fun yFor(price: Double): Float {
                    val ratio = ((price - minP) / range).toFloat()
                    return size.height - (ratio * size.height)
                }

                for (g in 1..3) {
                    val gy = size.height * (g / 4f)
                    drawLine(
                        color = BorderSubtle.copy(alpha = 0.6f),
                        start = Offset(0f, gy),
                        end = Offset(size.width, gy),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // 12. Eagle Eye X-Ray: Render Hidden Dark Pool Liquidity Bands
                if (activeEagleEye && resolvedDarkPools.isNotEmpty()) {
                    resolvedDarkPools.forEach { pool ->
                        val topPoolY = yFor(pool.priceHigh).coerceIn(0f, size.height)
                        val botPoolY = yFor(pool.priceLow).coerceIn(0f, size.height)
                        val bandHeight = max(8.dp.toPx(), botPoolY - topPoolY)
                        val poolColor = if (pool.isBullishSupport) {
                            Color(0xFF38BDF8)
                        } else {
                            Color(0xFFD946EF)
                        }
                        drawRect(
                            color = poolColor.copy(alpha = 0.16f * pool.strength + 0.08f),
                            topLeft = Offset(0f, topPoolY),
                            size = Size(size.width, bandHeight)
                        )
                        drawLine(
                            color = poolColor.copy(alpha = 0.85f),
                            start = Offset(0f, topPoolY),
                            end = Offset(size.width, topPoolY),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                        )
                        drawLine(
                            color = poolColor.copy(alpha = 0.65f),
                            start = Offset(0f, topPoolY + bandHeight),
                            end = Offset(size.width, topPoolY + bandHeight),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                        )
                    }
                }

                val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                val tpY = yFor(signal.takeProfit).coerceIn(0f, size.height)
                val slY = yFor(signal.stopLoss).coerceIn(0f, size.height)
                val curY = yFor(signal.currentPrice).coerceIn(0f, size.height)
                drawLine(
                    color = BullishGreen.copy(alpha = 0.65f),
                    start = Offset(0f, tpY),
                    end = Offset(size.width, tpY),
                    strokeWidth = 1.2.dp.toPx(),
                    pathEffect = dash
                )
                drawLine(
                    color = BearishRed.copy(alpha = 0.65f),
                    start = Offset(0f, slY),
                    end = Offset(size.width, slY),
                    strokeWidth = 1.2.dp.toPx(),
                    pathEffect = dash
                )
                drawLine(
                    color = GoldAccent.copy(alpha = 0.75f),
                    start = Offset(0f, curY),
                    end = Offset(size.width, curY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
                )

                val stepX = size.width / visibleCandles.size.toFloat()
                val candleBodyWidth = max(2.5.dp.toPx(), stepX * 0.62f)

                visibleCandles.forEachIndexed { idx, c ->
                    val cx = idx * stepX + stepX / 2f
                    val isUp = c.close >= c.open
                    val color = if (isUp) BullishGreen else BearishRed
                    val isNewestLive = clampedPan == 0 && idx == visibleCandles.lastIndex

                    if (isNewestLive) {
                        drawCircle(
                            color = color.copy(alpha = 0.22f * liveGlowAlpha),
                            radius = max(8.dp.toPx(), candleBodyWidth * 1.4f),
                            center = Offset(cx, yFor(c.close))
                        )
                    }

                    drawLine(
                        color = color,
                        start = Offset(cx, yFor(c.high)),
                        end = Offset(cx, yFor(c.low)),
                        strokeWidth = 1.4.dp.toPx()
                    )

                    val topY = yFor(max(c.open, c.close))
                    val botY = yFor(min(c.open, c.close))
                    val bodyH = max(2.5.dp.toPx(), botY - topY)
                    drawRect(
                        color = color,
                        topLeft = Offset(cx - candleBodyWidth / 2f, topY),
                        size = Size(candleBodyWidth, bodyH)
                    )
                }

                fun drawEmaPath(series: List<Double>, lineColor: Color) {
                    if (series.size < 2) return
                    val path = Path()
                    val offsetIdx = (visibleCandles.size - series.size).coerceAtLeast(0)
                    series.forEachIndexed { idx, value ->
                        val x = (idx + offsetIdx) * stepX + stepX / 2f
                        val y = yFor(value).coerceIn(0f, size.height)
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = lineColor,
                        style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                if (indicatorDisplayMode == IndicatorDisplayMode.ALL) {
                    drawEmaPath(ema50Tail, GoldAccent)
                    drawEmaPath(ema20Tail, EmeraldTeal)
                }

                // Interactive Crosshair Overlay for inspected candle
                val selIdx = inspectedIndex
                if (selIdx != null && selIdx in visibleCandles.indices) {
                    val selCandle = visibleCandles[selIdx]
                    val sx = selIdx * stepX + stepX / 2f
                    val sy = yFor(selCandle.close).coerceIn(0f, size.height)
                    val crossDash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    drawLine(
                        color = EmeraldTeal.copy(alpha = 0.85f),
                        start = Offset(sx, 0f),
                        end = Offset(sx, size.height),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = crossDash
                    )
                    drawLine(
                        color = EmeraldTeal.copy(alpha = 0.85f),
                        start = Offset(0f, sy),
                        end = Offset(size.width, sy),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = crossDash
                    )
                    drawCircle(
                        color = EmeraldTeal,
                        radius = 4.5.dp.toPx(),
                        center = Offset(sx, sy)
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
            color = TextSecondary
        )
    }
}

@Composable
fun IndicatorsBreakdownCard(
    signal: SignalResult,
    recommendedLotSize: Double,
    modifier: Modifier = Modifier,
    indicatorDisplayMode: IndicatorDisplayMode = IndicatorDisplayMode.ALL,
    onRestoreAllIndicators: (() -> Unit)? = null
) {
    val snap = signal.indicators
    val decimals = signal.instrument.decimals

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("indicators_breakdown_card"),
        shape = RoundedCornerShape(18.dp),
        color = CardDark,
        border = BorderStroke(1.2.dp, BorderSubtle)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (indicatorDisplayMode == IndicatorDisplayMode.RSI_ONLY) {
                        "المؤشر النشط: RSI (14) فقط"
                    } else {
                        "المؤشرات الفنية ومستويات الارتكاز"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                if (indicatorDisplayMode == IndicatorDisplayMode.RSI_ONLY && onRestoreAllIndicators != null) {
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { onRestoreAllIndicators() }
                            .testTag("restore_all_indicators_button"),
                        shape = RoundedCornerShape(50),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, EmeraldTeal.copy(alpha = 0.7f))
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "استعادة الكل",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldTeal,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            val rsiColor = when {
                snap.rsi14 >= 70.0 -> BearishRed
                snap.rsi14 <= 30.0 -> BullishGreen
                snap.rsi14 >= 52.0 -> BullishGreen
                snap.rsi14 <= 48.0 -> BearishRed
                else -> NeutralAmber
            }
            val rsiSubtitle = when {
                snap.rsi14 >= 70 -> "تشبع شرائي"
                snap.rsi14 <= 30 -> "تشبع بيعي"
                snap.rsi14 >= 50 -> "زخم صاعد"
                else -> "زخم هابط"
            }

            if (indicatorDisplayMode == IndicatorDisplayMode.RSI_ONLY) {
                IndicatorPill(
                    title = "RSI (14) — القوة النسبية",
                    value = String.format(Locale.US, "%.1f", snap.rsi14),
                    subtitle = "$rsiSubtitle • تم إخفاء بقية المؤشرات بأمر القائد",
                    accent = rsiColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rsi_only_indicator_pill")
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IndicatorPill(
                        title = "RSI (14)",
                        value = String.format(Locale.US, "%.1f", snap.rsi14),
                        subtitle = rsiSubtitle,
                        accent = rsiColor,
                        modifier = Modifier.weight(1f)
                    )

                    val macdColor = if (snap.macdHistogram >= 0) BullishGreen else BearishRed
                    IndicatorPill(
                        title = "MACD",
                        value = String.format(Locale.US, "%+.4f", snap.macdHistogram),
                        subtitle = if (snap.macdLine >= snap.macdSignal) "تقاطع إيجابي" else "تقاطع سلبي",
                        accent = macdColor,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val emaColor = if (snap.ema20 >= snap.ema50) BullishGreen else BearishRed
                    IndicatorPill(
                        title = "EMA 20 / 50",
                        value = formatPrice(snap.ema20, decimals),
                        subtitle = if (snap.ema20 >= snap.ema50) "ترتيب صاعد" else "ترتيب هابط",
                        accent = emaColor,
                        modifier = Modifier.weight(1f)
                    )

                    IndicatorPill(
                        title = "ADX (14) +DI/-DI",
                        value = String.format(Locale.US, "%.1f", snap.adx14),
                        subtitle = "+DI ${String.format(Locale.US, "%.0f", snap.plusDi)} / -DI ${String.format(Locale.US, "%.0f", snap.minusDi)}",
                        accent = EmeraldTeal,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IndicatorPill(
                        title = "ATR (14) التقلب",
                        value = formatPrice(snap.atr14, decimals),
                        subtitle = "أساس وقف الخسارة",
                        accent = EmeraldTeal,
                        modifier = Modifier.weight(1f)
                    )

                    IndicatorPill(
                        title = "حجم اللوت الذكي",
                        value = String.format(Locale.US, "%.2f Lot", recommendedLotSize),
                        subtitle = "حماية حسب رأس المال",
                        accent = GoldAccent,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Pivot Support & Resistance Strip
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, BorderSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("S1 دعم", style = MaterialTheme.typography.labelSmall, color = BullishGreen)
                            Text(
                                text = formatPrice(snap.pivots.s1, decimals),
                                style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("PP ارتكاز", style = MaterialTheme.typography.labelSmall, color = EmeraldTeal)
                            Text(
                                text = formatPrice(snap.pivots.pivot, decimals),
                                style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("R1 مقاومة", style = MaterialTheme.typography.labelSmall, color = BearishRed)
                            Text(
                                text = formatPrice(snap.pivots.r1, decimals),
                                style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IndicatorPill(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(CardElevated)
            .border(1.2.dp, BorderSubtle, RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = NumericTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
            color = TextPrimary
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelMedium,
            color = accent
        )
    }
}

@Composable
fun ExecutionTipsAndProximitySection(
    signal: SignalResult,
    modifier: Modifier = Modifier
) {
    val decimals = signal.instrument.decimals
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Target Proximity / Breakeven Guard Banner matching screenshot
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF20190B),
            border = BorderStroke(1.2.dp, GoldAccent.copy(alpha = 0.65f))
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.LockOpen,
                    contentDescription = null,
                    tint = GoldAccent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "حماية الأرباح (تأمين نقطة الدخول)",
                        style = MaterialTheme.typography.titleSmall,
                        color = GoldAccent
                    )
                    Text(
                        text = "عند وصول ${signal.instrument.symbol} إلى ${formatPrice(signal.breakevenTriggerPrice, decimals)}، حرك وقف الخسارة إلى نقطة الدخول ${formatPrice(signal.entryPrice, decimals)}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                }
            }
        }

        // 3 Execution Tip Cards matching screenshot
        ExecutionTipCard(
            icon = Icons.AutoMirrored.Rounded.TrendingUp,
            iconTint = TextSecondary,
            title = "الشارت = ${signal.timeframe.shortLabel.uppercase()} بانتظار الإغلاق",
            body = "التزم بنفس الإطار الزمني المختار عند مطابقة الإشارة على منصة التداول."
        )
        ExecutionTipCard(
            icon = Icons.Rounded.Timer,
            iconTint = TextSecondary,
            title = "غيّر المؤقت فقط",
            body = "اضبط مؤقت الصفقة على ${signal.timeframe.timerDisplay} وفق مدة الشمعة المختارة."
        )
        ExecutionTipCard(
            icon = Icons.Rounded.WarningAmber,
            iconTint = BearishRed,
            title = "انضباط وقف الخسارة",
            body = "لا تحرك وقف الخسارة عكس الاتجاه أبداً؛ الالتزام بنسبة العائد ${String.format(Locale.US, "1:%.1f", signal.riskRewardRatio)} سر الاستمرارية."
        )
    }
}

@Composable
private fun ExecutionTipCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    body: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = CardDark,
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = CardElevated,
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                Box(
                    modifier = Modifier.size(36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
fun GatekeeperBlockedNoticeCard(
    isWeekendClosed: Boolean = false,
    passedCount: Int,
    totalCount: Int = 8,
    modifier: Modifier = Modifier
) {
    val accent = NeutralAmber
    val bg = NeutralContainer.copy(alpha = 0.7f)
    val minRequired = if (totalCount >= 8) 5 else 3
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("gatekeeper_blocked_banner"),
        shape = RoundedCornerShape(18.dp),
        color = bg,
        border = BorderStroke(1.4.dp, accent)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = "حجب الإشارة من الفلاتر",
                tint = accent,
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = "⏸️ الفلاتر غير مكتملة ($passedCount/$totalCount)",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "نجح $passedCount من أصل $totalCount فلاتر فقط. يلزم نجاح $minRequired فلاتر على الأقل لإصدار الإشارة.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun MediumRiskWarningBanner(
    passedCount: Int,
    totalCount: Int = 8,
    gatekeeperStatus: GatekeeperStatus = GatekeeperStatus.MEDIUM_RISK,
    modifier: Modifier = Modifier
) {
    val isWarningTier = gatekeeperStatus == GatekeeperStatus.WARNING ||
        (totalCount >= 8 && passedCount == 6) ||
        (totalCount < 8 && passedCount == 4)
    val accent = if (isWarningTier) GoldAccent else NeutralAmber
    val labelText = if (isWarningTier) {
        "⚠️ تنبيه: $passedCount / $totalCount فلاتر ناجحة — تحقق من الشرط المتبقي"
    } else {
        "⚠️ مخاطرة متوسطة (Medium Risk) — $passedCount / $totalCount فلاتر ناجحة"
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("medium_risk_warning_banner"),
        shape = RoundedCornerShape(12.dp),
        color = NeutralContainer.copy(alpha = 0.75f),
        border = BorderStroke(1.2.dp, accent)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = "تحذير الفلاتر",
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = labelText,
                style = MaterialTheme.typography.labelLarge,
                color = accent,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun LiveEightGatekeepersBoard(
    filters: List<SafetyFilterResult>,
    passedCount: Int,
    isWeekendClosed: Boolean = false,
    gatekeeperStatus: GatekeeperStatus = if (filters.size >= 8) {
        when {
            passedCount >= 7 -> GatekeeperStatus.CLEAN_PASS
            passedCount == 6 -> GatekeeperStatus.WARNING
            passedCount == 5 -> GatekeeperStatus.MEDIUM_RISK
            else -> GatekeeperStatus.BLOCKED
        }
    } else {
        when {
            passedCount >= 5 -> GatekeeperStatus.CLEAN_PASS
            passedCount == 4 -> GatekeeperStatus.WARNING
            passedCount == 3 -> GatekeeperStatus.MEDIUM_RISK
            else -> GatekeeperStatus.BLOCKED
        }
    },
    modifier: Modifier = Modifier
) {
    SevenSafetyFiltersCard(
        filters = filters,
        passedCount = passedCount,
        isWeekendClosed = isWeekendClosed,
        gatekeeperStatus = gatekeeperStatus,
        modifier = modifier
    )
}

@Composable
fun SevenSafetyFiltersCard(
    filters: List<SafetyFilterResult>,
    passedCount: Int,
    modifier: Modifier = Modifier,
    isWeekendClosed: Boolean = false,
    gatekeeperStatus: GatekeeperStatus = if (filters.size >= 8) {
        when {
            passedCount >= 7 -> GatekeeperStatus.CLEAN_PASS
            passedCount == 6 -> GatekeeperStatus.WARNING
            passedCount == 5 -> GatekeeperStatus.MEDIUM_RISK
            else -> GatekeeperStatus.BLOCKED
        }
    } else {
        when {
            passedCount >= 5 -> GatekeeperStatus.CLEAN_PASS
            passedCount == 4 -> GatekeeperStatus.WARNING
            passedCount == 3 -> GatekeeperStatus.MEDIUM_RISK
            else -> GatekeeperStatus.BLOCKED
        }
    }
) {
    if (filters.isEmpty()) return

    val totalCount = filters.size.coerceAtLeast(5)
    val effectiveStatus = if (totalCount >= 8) {
        when {
            passedCount >= 7 -> GatekeeperStatus.CLEAN_PASS
            passedCount == 6 -> GatekeeperStatus.WARNING
            passedCount == 5 -> GatekeeperStatus.MEDIUM_RISK
            else -> GatekeeperStatus.BLOCKED
        }
    } else {
        when {
            passedCount >= totalCount -> GatekeeperStatus.CLEAN_PASS
            passedCount == 4 -> GatekeeperStatus.WARNING
            passedCount == 3 -> GatekeeperStatus.MEDIUM_RISK
            else -> GatekeeperStatus.BLOCKED
        }
    }

    val headerAccent = when (effectiveStatus) {
        GatekeeperStatus.CLEAN_PASS -> BullishGreen
        GatekeeperStatus.WARNING -> GoldAccent
        GatekeeperStatus.MEDIUM_RISK -> NeutralAmber
        GatekeeperStatus.BLOCKED -> BearishRed
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("seven_safety_filters_card"),
        shape = RoundedCornerShape(20.dp),
        color = CardDark,
        border = BorderStroke(1.3.dp, headerAccent.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = "لوحة الفلاتر الحية",
                        tint = headerAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "لوحة الفلاتر الحية • $totalCount فلاتر",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = headerAccent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, headerAccent.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "$passedCount / $totalCount",
                        style = NumericTextStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                        color = headerAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = headerAccent.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, headerAccent.copy(alpha = 0.55f))
            ) {
                Text(
                    text = when (effectiveStatus) {
                        GatekeeperStatus.CLEAN_PASS -> "✅ إشارة نظيفة مكتملة الشروط ($passedCount/$totalCount)"
                        GatekeeperStatus.WARNING -> "⚠️ تنبيه ($passedCount/$totalCount) — مسموحة مع مراقبة الشرط الناقص"
                        GatekeeperStatus.MEDIUM_RISK -> "⚠️ مخاطرة متوسطة (Medium Risk) — $passedCount/$totalCount"
                        GatekeeperStatus.BLOCKED -> "⏸️ الفلاتر غير مكتملة ($passedCount/$totalCount)"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = headerAccent,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                filters.forEach { filter ->
                    val statusColor = if (filter.passed) BullishGreen else BearishRed
                    val statusBg = if (filter.passed) BullishContainer.copy(alpha = 0.45f) else BearishContainer.copy(alpha = 0.45f)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, if (filter.passed) BullishGreen.copy(alpha = 0.45f) else BearishRed.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 11.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (filter.passed) "✅" else "❌",
                                    fontSize = 14.sp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${filter.id}. ${filter.nameArabic}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = statusBg,
                                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = filter.detailArabic,
                                    style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                    color = statusColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ConfidenceBoostersBreakdownCard(
    breakdown: ConfidenceBoosterBreakdown,
    modifier: Modifier = Modifier
) {
    val accent = when {
        breakdown.finalConfidencePercent >= 90 -> BullishGreen
        breakdown.finalConfidencePercent >= 75 -> GoldAccent
        else -> NeutralAmber
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("confidence_boosters_card"),
        shape = RoundedCornerShape(20.dp),
        color = CardDark,
        border = BorderStroke(1.3.dp, accent.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = "معززات الثقة إلى 98%",
                        tint = GoldAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "محفزات الثقة المؤسسية (حتى 98%)",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.7f))
                ) {
                    Text(
                        text = "${breakdown.finalConfidencePercent}%",
                        style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            BoosterFactorRow(
                title = "1. السيولة المؤسسية + بلوك الأوامر",
                detail = breakdown.institutionalLiquidityDetailArabic,
                delta = breakdown.institutionalLiquidityDelta
            )
            BoosterFactorRow(
                title = "2. توافق الفريمات (5m / 15m / 1h)",
                detail = breakdown.timeframeAlignmentLabelArabic,
                delta = breakdown.timeframeAlignmentDelta
            )
            BoosterFactorRow(
                title = "3. زخم آخر 3 شموع + الحجم",
                detail = breakdown.momentumDetailArabic,
                delta = breakdown.momentumDelta
            )
            BoosterFactorRow(
                title = "4. نبض السوق والتقلب (ATR)",
                detail = breakdown.marketPulseLabelArabic,
                delta = breakdown.marketPulseDelta
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ObsidianBg,
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "الأساس ${breakdown.baseIndicatorConfidence}% • تعديل أوزان التعلم ${if (breakdown.weightedFilterAdjustmentDelta >= 0) "+${breakdown.weightedFilterAdjustmentDelta}" else "${breakdown.weightedFilterAdjustmentDelta}"}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Text(
                        text = "الصافي: ${breakdown.finalConfidencePercent}%",
                        style = NumericTextStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                        color = accent
                    )
                }
            }
        }
    }
}

@Composable
private fun BoosterFactorRow(
    title: String,
    detail: String,
    delta: Int
) {
    val badgeColor = when {
        delta > 0 -> BullishGreen
        delta < 0 -> BearishRed
        else -> TextSecondary
    }
    val deltaText = when {
        delta > 0 -> "+$delta%"
        delta < 0 -> "$delta%"
        else -> "0%"
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianBg,
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = badgeColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.6f))
            ) {
                Text(
                    text = deltaText,
                    style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun CentralEngineTelemetryCard(
    snapshot: CentralEngineSnapshot,
    onToggleAutoExecute: (Boolean) -> Unit,
    onRunCycleNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val decisionColor = when (snapshot.decision) {
        CentralDecision.BUY -> BullishGreen
        CentralDecision.SELL -> BearishRed
        CentralDecision.WAIT -> GoldAccent
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("central_engine_telemetry_card"),
        shape = RoundedCornerShape(20.dp),
        color = CardDark,
        border = BorderStroke(1.4.dp, decisionColor.copy(alpha = 0.75f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "المحرك المركزي (6 طبقات • SQLite)",
                        style = MaterialTheme.typography.titleSmall,
                        color = EmeraldTeal,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${snapshot.activeSymbol} • ${snapshot.activeTimeframe.shortLabel} • ثقة موزونة ${snapshot.weightedConfidencePercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = decisionColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, decisionColor)
                    ) {
                        Text(
                            text = snapshot.decision.name,
                            style = NumericTextStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                            color = decisionColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    IconButton(
                        onClick = onRunCycleNow,
                        modifier = Modifier.testTag("central_engine_run_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "تشغيل دورة المحرك المركزي",
                            tint = EmeraldTeal
                        )
                    }
                }
            }

            CentralLayerRow(
                layerTitle = "1. طبقة البيانات (Deriv / TwelveData → SQLite)",
                detail = "المصدر ${snapshot.dataSourceBadge} • شموع مخزنة: ${snapshot.storedCandlesCount} • فريمات متعددة: ${snapshot.multiTimeframeReadyCount}/3",
                accent = EmeraldTeal
            )
            CentralLayerRow(
                layerTitle = "2. طبقة التحليل (المؤشرات + 4 محفزات → SQLite)",
                detail = "تحليلات محفوظة: ${snapshot.analysisStoredCount} • دعم RSI / MACD / ADX / EMA / ATR / الحيتان",
                accent = GoldAccent
            )
            CentralLayerRow(
                layerTitle = "3. طبقة القرار (8 فلاتر + ثقة موزونة)",
                detail = snapshot.decisionSummaryArabic,
                accent = decisionColor
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ObsidianBg,
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "4. طبقة التنفيذ الآلي (Deriv)",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = snapshot.lastExecutionOutcome?.statusArabic
                                ?: "تنفيذ تلقائي عند BUY/SELL • إجمالي المنفّذ: ${snapshot.totalExecutedCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = snapshot.autoExecutionEnabled,
                        onCheckedChange = onToggleAutoExecute,
                        modifier = Modifier.testTag("central_engine_auto_exec_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBg,
                            checkedTrackColor = BullishGreen
                        )
                    )
                }
            }
            CentralLayerRow(
                layerTitle = "5. طبقة التعلم الذاتي (تطور الأوزان في SQLite)",
                detail = "${snapshot.lastLearningSummaryArabic} • صفقات متعلَّمة: ${snapshot.totalLearnedTrades} (متوسط الوزن ${String.format(Locale.US, "%.2f", snapshot.averageFilterWeight)})",
                accent = BullishGreen
            )
            CentralLayerRow(
                layerTitle = "6. طبقة الأمان والحماية (Fortress)",
                detail = snapshot.securityStatus.summaryArabic,
                accent = if (snapshot.securityStatus.canExecuteLiveTrades) EmeraldTeal else BearishRed
            )
        }
    }
}

@Composable
private fun CentralLayerRow(
    layerTitle: String,
    detail: String,
    accent: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianBg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = layerTitle,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
fun HiveMindCommandCard(
    report: HiveMindReport,
    onRefreshClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val decisionColor = when (report.decision) {
        CentralDecision.BUY -> BullishGreen
        CentralDecision.SELL -> BearishRed
        CentralDecision.WAIT -> GoldAccent
    }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = CardDark,
        border = BorderStroke(1.3.dp, decisionColor.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("hive_mind_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "العقل الجمعي",
                        tint = GoldAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "العقل الجمعي (Hive Mind • 10 وكلاء)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "مصدر القرار الوحيد للتطبيق والبوتات",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
                if (onRefreshClick != null) {
                    IconButton(
                        onClick = onRefreshClick,
                        modifier = Modifier.testTag("hive_mind_refresh_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "تحديث تصويت العقل الجمعي",
                            tint = EmeraldTeal
                        )
                    }
                }
            }

            // Decision & Confidence Banner
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = decisionColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, decisionColor.copy(alpha = 0.65f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "القرار الحاسم: ${report.decision.name} (${report.decision.arabicTitle})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = decisionColor
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = ObsidianBg,
                            border = BorderStroke(1.dp, decisionColor)
                        ) {
                            Text(
                                text = "ثقة ${report.confidencePercent}% • ${report.agreeingCount}/${report.totalAgents}",
                                style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                color = decisionColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = report.decisionReasonArabic,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HiveVoteStatChip(
                            label = "شراء ${report.buyVotes}",
                            color = BullishGreen,
                            modifier = Modifier.weight(1f)
                        )
                        HiveVoteStatChip(
                            label = "بيع ${report.sellVotes}",
                            color = BearishRed,
                            modifier = Modifier.weight(1f)
                        )
                        HiveVoteStatChip(
                            label = "انتظار ${report.waitVotes}",
                            color = NeutralAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (report.candleGateBlocked || report.hasConflict) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = BearishContainer,
                            border = BorderStroke(1.dp, BearishRed.copy(alpha = 0.7f))
                        ) {
                            Text(
                                text = if (report.candleGateBlocked) {
                                    "⛔ بوابة التحكم بالشمعة: النقاط ${report.candleScore}/100 (يجب > 80 للسماح بالتداول)"
                                } else {
                                    "⚠️ تضارب بين الوكلاء — العقل الجمعي يفرض وضع الانتظار لحمايتك"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = BearishRed,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // 10 Agents Grid (2 columns)
            val rows = report.votes.chunked(2)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { agentVote ->
                            val voteColor = when (agentVote.vote) {
                                HiveVote.BUY -> BullishGreen
                                HiveVote.SELL -> BearishRed
                                HiveVote.WAIT -> NeutralAmber
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ObsidianBg,
                                border = BorderStroke(1.dp, voteColor.copy(alpha = 0.45f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${agentVote.agent.orderIndex}. ${agentVote.agent.arabicTitle}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = voteColor.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = agentVote.vote.name,
                                                style = NumericTextStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                                color = voteColor,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = agentVote.agent.specialtyArabic,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldTeal
                                    )
                                    Text(
                                        text = agentVote.reasonArabic,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HiveVoteStatChip(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ObsidianBg,
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp, horizontal = 4.dp)
        )
    }
}

@Composable
fun InsideCandleAnalysisCard(
    analysis: InsideCandleAnalysis,
    modifier: Modifier = Modifier
) {
    val gatePassed = analysis.passesCandleControlGate
    val gateColor = if (gatePassed) BullishGreen else BearishRed
    val predictionColor = when (analysis.nextCandlePrediction) {
        SignalDirection.BULLISH -> BullishGreen
        SignalDirection.BEARISH -> BearishRed
        SignalDirection.NEUTRAL -> NeutralAmber
    }
    val pressureColor = when (analysis.pressure) {
        CandlePressure.BUYING_PRESSURE -> BullishGreen
        CandlePressure.SELLING_PRESSURE -> BearishRed
        CandlePressure.BALANCED -> EmeraldTeal
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = CardDark,
        border = BorderStroke(1.3.dp, gateColor.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("inside_candle_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = "تشريح الشمعة من الداخل",
                        tint = EmeraldTeal,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "تشريح الشمعة من الداخل (Inside Candle)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "تحليل الجسم والفتائل والحجم والزمن وبوابة (> 80)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (gatePassed) BullishContainer else BearishContainer,
                    border = BorderStroke(1.dp, gateColor),
                    modifier = Modifier.testTag("inside_candle_score_badge")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${analysis.candleScore}/100",
                            style = NumericTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                            color = gateColor
                        )
                        Text(
                            text = if (gatePassed) "مسموح (>80)" else "محظور (≤80)",
                            style = MaterialTheme.typography.labelSmall,
                            color = gateColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Segmented Anatomy Bar (Upper Wick / Body / Lower Wick)
            val totalSpan = (analysis.upperWickPercent + analysis.bodyPercent + analysis.lowerWickPercent)
                .coerceAtLeast(1.0)
            val upperFrac = (analysis.upperWickPercent / totalSpan).toFloat().coerceIn(0.03f, 1f)
            val bodyFrac = (analysis.bodyPercent / totalSpan).toFloat().coerceIn(0.03f, 1f)
            val lowerFrac = (analysis.lowerWickPercent / totalSpan).toFloat().coerceIn(0.03f, 1f)

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "بنية الشمعة (% من المدى الكامل)",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(upperFrac)
                            .fillMaxSize()
                            .background(BearishRed.copy(alpha = 0.8f))
                    )
                    Box(
                        modifier = Modifier
                            .weight(bodyFrac)
                            .fillMaxSize()
                            .background(EmeraldTeal)
                    )
                    Box(
                        modifier = Modifier
                            .weight(lowerFrac)
                            .fillMaxSize()
                            .background(BullishGreen.copy(alpha = 0.85f))
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "ذيل علوي ${String.format(Locale.US, "%.1f", analysis.upperWickPercent)}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = BearishRed
                    )
                    Text(
                        text = "الجسم ${String.format(Locale.US, "%.1f", analysis.bodyPercent)}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldTeal,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "ذيل سفلي ${String.format(Locale.US, "%.1f", analysis.lowerWickPercent)}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = BullishGreen
                    )
                }
            }

            // Pressure, Volume (>2x Whale), Time Momentum Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, pressureColor.copy(alpha = 0.55f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("ضغط الشمعة", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text(
                            text = analysis.pressure.arabicLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = pressureColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianBg,
                    border = BorderStroke(
                        1.dp,
                        if (analysis.isWhaleActivity) GoldAccent else BorderSubtle
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("حجم 20 شمعة", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text(
                            text = "${String.format(Locale.US, "%.2f", analysis.volumeRatio)}x ${if (analysis.isWhaleActivity) "🐋 حيتان" else ""}".trim(),
                            style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            color = if (analysis.isWhaleActivity) GoldAccent else TextPrimary
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ObsidianBg,
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "الزمن والسرعة:",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Text(
                        text = analysis.timeMomentum.arabicLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldTeal,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Next Candle Prediction Callout
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = predictionColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, predictionColor.copy(alpha = 0.65f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "توقع الشمعة القادمة: ${analysis.nextCandlePrediction.arabicTitle}",
                        style = MaterialTheme.typography.labelLarge,
                        color = predictionColor,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = analysis.predictionHeadlineArabic,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                }
            }
        }
    }
}



