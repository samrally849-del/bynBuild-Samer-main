package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import com.example.model.MarketSentimentLevel
import com.example.model.SignalDirection
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.CardDark
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NeutralAmber
import com.example.ui.theme.NumericTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val SentimentCalmBlue = Color(0xFF38BDF8)
private val SentimentChoppyPurple = Color(0xFFA855F7)
private val SentimentExplosiveRed = Color(0xFFFF3B5C)
private val ConfidenceYellow = Color(0xFFFACC15)

@Composable
fun MarketSentimentSubconsciousBar(
    sentiment: MarketSentimentLevel,
    isSoundEnabled: Boolean,
    onToggleSound: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when (sentiment) {
        MarketSentimentLevel.CALM -> SentimentCalmBlue
        MarketSentimentLevel.CHOPPY -> SentimentChoppyPurple
        MarketSentimentLevel.EXPLOSIVE -> SentimentExplosiveRed
    }

    val pulseTransition = rememberInfiniteTransition(label = "subconscious_pulse")
    val glowAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (sentiment == MarketSentimentLevel.EXPLOSIVE) 450 else 1100
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sentiment_glow_alpha"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("market_sentiment_bar"),
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.3.dp, accent.copy(alpha = glowAlpha))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.18f * glowAlpha),
                            CardDark.copy(alpha = 0.85f),
                            accent.copy(alpha = 0.14f * glowAlpha)
                        )
                    )
                )
                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .alpha(glowAlpha)
                        .clip(CircleShape)
                        .background(accent)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Rounded.Psychology,
                    contentDescription = "العقل الباطن للسوق",
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "مشاعر السوق • العقل الباطن",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = sentiment.messageArabic,
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onToggleSound,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("sound_toggle_button")
            ) {
                Icon(
                    imageVector = if (isSoundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                    contentDescription = if (isSoundEnabled) "كتم المساعد الصوتي" else "تفعيل المساعد الصوتي",
                    tint = if (isSoundEnabled) accent else TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun GlitchAndShakeWrapper(
    shockTriggerId: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val progress = remember { Animatable(1f) }

    LaunchedEffect(shockTriggerId) {
        if (shockTriggerId > 0) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1000, easing = LinearEasing)
            )
        }
    }

    val p = progress.value
    val isActiveShock = shockTriggerId > 0 && p < 0.995f
    val decay = (1f - p).coerceIn(0f, 1f)
    val shakeX = if (isActiveShock) sin(p * PI * 22.0).toFloat() * 14f * decay else 0f
    val shakeY = if (isActiveShock) cos(p * PI * 18.0).toFloat() * 9f * decay else 0f

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = shakeX
                    translationY = shakeY
                }
        ) {
            content()
        }

        if (isActiveShock) {
            val whiteFlashAlpha = when {
                p < 0.16f -> (1f - p / 0.16f) * 0.65f
                p in 0.34f..0.44f -> 0.32f
                p in 0.62f..0.70f -> 0.18f
                else -> 0f
            }
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("glitch_shock_overlay")
            ) {
                if (whiteFlashAlpha > 0f) {
                    drawRect(color = Color.White.copy(alpha = whiteFlashAlpha))
                }
                // High-voltage horizontal white & cyan glitch scanlines
                val bandCount = 7
                for (i in 0 until bandCount) {
                    val phase = ((p * 9f + i * 0.17f) % 1f)
                    val y = size.height * phase
                    val bandHeight = (6.dp.toPx() + (i % 3) * 4.dp.toPx()) * decay
                    val xShift = if (i % 2 == 0) 24.dp.toPx() * decay else -24.dp.toPx() * decay
                    drawRect(
                        color = Color.White.copy(alpha = 0.42f * decay),
                        topLeft = Offset(xShift, y),
                        size = Size(size.width, bandHeight)
                    )
                    drawRect(
                        color = BullishGreen.copy(alpha = 0.25f * decay),
                        topLeft = Offset(-xShift * 0.5f, y + bandHeight * 0.5f),
                        size = Size(size.width * 0.85f, bandHeight * 0.5f)
                    )
                }
            }
        }
    }
}

@Composable
fun MatrixDigitalRainBackground(
    modifier: Modifier = Modifier
) {
    var tick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        while (isActive) {
            tick += 1L
            delay(50L)
        }
    }

    val columns = remember {
        List(18) { index ->
            Triple(
                (index + 0.5f) / 18f,
                0.7f + ((index * 37) % 10) * 0.11f,
                (index * 19) % 100
            )
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("matrix_rain_background")
    ) {
        val colWidth = size.width / columns.size.toFloat()
        val cellStep = 14.dp.toPx()

        columns.forEachIndexed { idx, (xFraction, speed, seedOffset) ->
            val x = size.width * xFraction
            val travel = ((tick * speed * 6.5f) + seedOffset * 11f) % (size.height + 240f)
            val trailLen = 10 + (idx % 5)

            for (step in 0 until trailLen) {
                val y = travel - step * cellStep
                if (y in -cellStep..size.height) {
                    val fade = (1f - step / trailLen.toFloat()).coerceIn(0f, 1f)
                    val isHead = step == 0
                    val dotColor = if (isHead) {
                        Color.White.copy(alpha = 0.26f)
                    } else {
                        BullishGreen.copy(alpha = 0.18f * fade)
                    }
                    val glyphWidth = (colWidth * 0.22f).coerceIn(2.dp.toPx(), 4.dp.toPx())
                    val glyphHeight = if ((step + idx + (tick / 4).toInt()) % 3 == 0) 7.dp.toPx() else 4.dp.toPx()
                    drawRect(
                        color = dotColor,
                        topLeft = Offset(x - glyphWidth / 2f, y),
                        size = Size(glyphWidth, glyphHeight)
                    )
                }
            }
        }
    }
}

@Composable
fun LiveRadarSweepCanvas(
    accentColor: Color,
    whaleDetected: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "live_radar_sweep")
    val sweepAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radar_angle"
    )
    val whalePulse by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "whale_blip_pulse"
    )

    Canvas(
        modifier = modifier.testTag("live_radar_canvas")
    ) {
        val radius = (size.minDimension / 2f).coerceAtLeast(10f)
        val center = Offset(size.width / 2f, size.height / 2f)

        // Concentric radar rings
        listOf(0.42f, 0.70f, 0.98f).forEach { ringFactor ->
            drawCircle(
                color = accentColor.copy(alpha = 0.18f),
                radius = radius * ringFactor,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // Crosshairs
        drawLine(
            color = accentColor.copy(alpha = 0.14f),
            start = Offset(center.x - radius, center.y),
            end = Offset(center.x + radius, center.y),
            strokeWidth = 0.9.dp.toPx()
        )
        drawLine(
            color = accentColor.copy(alpha = 0.14f),
            start = Offset(center.x, center.y - radius),
            end = Offset(center.x, center.y + radius),
            strokeWidth = 0.9.dp.toPx()
        )

        // Rotating 360-degree radar sweep sector
        rotate(degrees = sweepAngle, pivot = center) {
            drawArc(
                brush = Brush.sweepGradient(
                    0.0f to Color.Transparent,
                    0.72f to Color.Transparent,
                    0.96f to accentColor.copy(alpha = 0.30f),
                    1.0f to accentColor.copy(alpha = 0.55f),
                    center = center
                ),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = true,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f)
            )
            drawLine(
                color = accentColor.copy(alpha = 0.75f),
                start = center,
                end = Offset(center.x + radius, center.y),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Red whale blip dot when whale activity is detected
        if (whaleDetected) {
            val blipAngleRad = 52.0 * PI / 180.0
            val blipRadius = radius * 0.68f
            val blipCenter = Offset(
                x = center.x + (blipRadius * cos(blipAngleRad)).toFloat(),
                y = center.y - (blipRadius * sin(blipAngleRad)).toFloat()
            )
            drawCircle(
                color = SentimentExplosiveRed.copy(alpha = 0.35f * whalePulse),
                radius = 12.dp.toPx() * (0.85f + 0.35f * whalePulse),
                center = blipCenter
            )
            drawCircle(
                color = SentimentExplosiveRed,
                radius = 5.5.dp.toPx(),
                center = blipCenter
            )
            drawCircle(
                color = Color.White.copy(alpha = whalePulse),
                radius = 2.dp.toPx(),
                center = blipCenter
            )
        }
    }
}

@Composable
fun GlowingConfidenceMeter(
    confidencePercent: Int,
    direction: SignalDirection,
    whaleDetected: Boolean,
    modifier: Modifier = Modifier
) {
    val clamped = confidencePercent.coerceIn(0, 100)
    val meterColor = when {
        clamped >= 90 -> BullishGreen
        clamped >= 70 -> ConfidenceYellow
        direction == SignalDirection.BEARISH -> BearishRed
        else -> NeutralAmber
    }
    val tierLabel = when {
        clamped >= 90 -> "ثقة ذهبية فائقة (90%+)"
        clamped >= 70 -> "ثقة قوية (70% - 89%)"
        else -> "ثقة حذرة (< 70%)"
    }

    val animatedProgress by animateFloatAsState(
        targetValue = clamped / 100f,
        animationSpec = tween(durationMillis = 650),
        label = "glowing_confidence_sweep"
    )
    val glowPulse = rememberInfiniteTransition(label = "confidence_halo")
    val haloAlpha by glowPulse.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_alpha"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("glowing_confidence_meter"),
        shape = RoundedCornerShape(20.dp),
        color = CardDark.copy(alpha = 0.94f),
        border = BorderStroke(1.3.dp, meterColor.copy(alpha = 0.72f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "مؤشر الثقة والرادار الحي",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (whaleDetected) SentimentExplosiveRed.copy(alpha = 0.18f) else ObsidianBg,
                    border = BorderStroke(
                        1.dp,
                        if (whaleDetected) SentimentExplosiveRed else BorderSubtle
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Waves,
                            contentDescription = null,
                            tint = if (whaleDetected) SentimentExplosiveRed else GoldAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (whaleDetected) "حوت مرصود 🔴" else "الرادار يمسح 360°",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (whaleDetected) SentimentExplosiveRed else TextMuted,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier.size(188.dp),
                contentAlignment = Alignment.Center
            ) {
                LiveRadarSweepCanvas(
                    accentColor = meterColor,
                    whaleDetected = whaleDetected,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                )

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeW = 10.dp.toPx()
                    val pad = strokeW / 2f + 8.dp.toPx()
                    val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                    val topLeft = Offset(pad, pad)

                    drawArc(
                        color = Color(0xFF17232E),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )

                    // Outer bloom arc
                    drawArc(
                        color = meterColor.copy(alpha = haloAlpha * 0.4f),
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW + 7.dp.toPx(), cap = StrokeCap.Round)
                    )

                    // Crisp glowing ring
                    drawArc(
                        color = meterColor,
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$clamped%",
                        style = NumericTextStyle.copy(
                            fontSize = 34.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = meterColor
                    )
                    Text(
                        text = direction.arabicTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                shape = RoundedCornerShape(50),
                color = meterColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, meterColor.copy(alpha = 0.6f))
            ) {
                Text(
                    text = tierLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = meterColor,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
fun AirplaneFlyoverEffect(
    trigger: Int,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(0f) }

    LaunchedEffect(trigger) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 2400, easing = FastOutSlowInEasing)
        )
    }

    val p = progress.value
    if (p <= 0f || p >= 0.995f) return

    val fadeAlpha = when {
        p < 0.1f -> p / 0.1f
        p > 0.85f -> ((1f - p) / 0.15f).coerceIn(0f, 1f)
        else -> 1f
    }

    BoxWithConstraints(
        modifier = modifier
            .alpha(fadeAlpha)
            .testTag("airplane_effect_overlay")
    ) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val xPos = -40f + (widthPx + 80f) * p
        val arcOffset = sin(p * PI).toFloat() * (heightPx * 0.42f)
        val yPos = (heightPx * 0.62f) - arcOffset

        Canvas(modifier = Modifier.fillMaxSize()) {
            val trailStartX = (xPos - size.width * 0.28f).coerceAtLeast(0f)
            val trailStartY = (heightPx * 0.62f) - sin(((p - 0.18f).coerceAtLeast(0f)) * PI).toFloat() * (heightPx * 0.42f)
            drawLine(
                color = com.example.ui.theme.EmeraldTeal.copy(alpha = 0.55f),
                start = Offset(trailStartX, trailStartY),
                end = Offset(xPos, yPos),
                strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
            )
            drawCircle(
                color = GoldAccent.copy(alpha = 0.35f),
                radius = 12.dp.toPx(),
                center = Offset(xPos, yPos)
            )
        }

        Icon(
            imageVector = Icons.Rounded.Flight,
            contentDescription = "طائرة المساعد الذكي",
            tint = com.example.ui.theme.EmeraldTeal,
            modifier = Modifier
                .size(28.dp)
                .offset {
                    IntOffset(
                        x = (xPos - 36f).roundToInt(),
                        y = (yPos - 36f).roundToInt()
                    )
                }
                .rotate(82f)
        )
    }
}
