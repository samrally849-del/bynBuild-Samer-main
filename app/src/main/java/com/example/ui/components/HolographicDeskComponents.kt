package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.SafetyFilterResult
import com.example.model.SignalDirection
import com.example.model.SignalResult
import com.example.model.formatPrice
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.CardDark
import com.example.ui.theme.EmeraldTeal
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.HoloBlue
import com.example.ui.theme.HoloBlueDeep
import com.example.ui.theme.HudTagTextStyle
import com.example.ui.theme.NeutralAmber
import com.example.ui.theme.NumericTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Full-screen Iron Man Holographic Grid + Moving Laser Scanline Backdrop.
 */
@Composable
fun HolographicGridAndScannerBackground(
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "stark_hud_bg")
    val scanFraction by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scan_line_y"
    )
    val horizScan by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scan_line_x"
    )

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("holographic_grid_backdrop")
    ) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF06203E),
                    Color(0xFF031022),
                    ObsidianBg
                ),
                center = Offset(size.width * 0.5f, size.height * 0.38f),
                radius = size.maxDimension * 0.85f
            )
        )

        // Subtle glowing cyan grid lines
        val minorStep = 34.dp.toPx()
        val majorStep = minorStep * 4f
        var x = 0f
        var xi = 0
        while (x <= size.width) {
            val isMajor = xi % 4 == 0
            drawLine(
                color = EmeraldTeal.copy(alpha = if (isMajor) 0.14f else 0.055f),
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = if (isMajor) 1.dp.toPx() else 0.6.dp.toPx()
            )
            x += minorStep
            xi++
        }

        var y = 0f
        var yi = 0
        while (y <= size.height) {
            val isMajor = yi % 4 == 0
            drawLine(
                color = HoloBlue.copy(alpha = if (isMajor) 0.14f else 0.055f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = if (isMajor) 1.dp.toPx() else 0.6.dp.toPx()
            )
            y += minorStep
            yi++
        }

        // Moving horizontal holographic radar scanning beam
        val scanY = size.height * scanFraction
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    EmeraldTeal.copy(alpha = 0.16f),
                    Color.Transparent
                ),
                startY = (scanY - 40.dp.toPx()).coerceAtLeast(0f),
                endY = (scanY + 40.dp.toPx()).coerceAtMost(size.height)
            ),
            topLeft = Offset(0f, (scanY - 40.dp.toPx()).coerceAtLeast(0f)),
            size = Size(size.width, 80.dp.toPx())
        )
        drawLine(
            color = BorderGlow.copy(alpha = 0.55f),
            start = Offset(0f, scanY),
            end = Offset(size.width, scanY),
            strokeWidth = 1.6.dp.toPx()
        )

        // Secondary vertical faint radar sweep line
        val scanX = size.width * horizScan
        drawLine(
            color = HoloBlue.copy(alpha = 0.16f),
            start = Offset(scanX, 0f),
            end = Offset(scanX, size.height),
            strokeWidth = 1.dp.toPx()
        )
    }
}

/**
 * Semi-transparent Iron Man floating holographic glass panel with smooth levitation & corner reticles.
 */
@Composable
fun HolographicGlassPanel(
    modifier: Modifier = Modifier,
    borderColor: Color = BorderGlow,
    floatAmplitudeDp: Float = 2.6f,
    phaseOffsetMs: Int = 0,
    content: @Composable ColumnScope.() -> Unit
) {
    val transition = rememberInfiniteTransition(label = "holo_float_$phaseOffsetMs")
    val floatOffset by transition.animateFloat(
        initialValue = -floatAmplitudeDp,
        targetValue = floatAmplitudeDp,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200 + phaseOffsetMs),
            repeatMode = RepeatMode.Reverse
        ),
        label = "panel_levitate"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = floatOffset.dp.toPx()
            },
        shape = RoundedCornerShape(20.dp),
        color = CardDark,
        border = BorderStroke(1.2.dp, borderColor.copy(alpha = 0.65f))
    ) {
        Box {
            Canvas(modifier = Modifier.matchParentSize()) {
                val len = 14.dp.toPx()
                val stroke = 2.dp.toPx()
                val c = borderColor.copy(alpha = 0.9f)
                // Top-left & Top-right HUD corner accents
                drawLine(c, Offset(0f, len), Offset(0f, 0f), stroke)
                drawLine(c, Offset(0f, 0f), Offset(len, 0f), stroke)
                drawLine(c, Offset(size.width - len, 0f), Offset(size.width, 0f), stroke)
                drawLine(c, Offset(size.width, 0f), Offset(size.width, len), stroke)
                // Bottom subtle edge glow line
                drawLine(
                    c.copy(alpha = 0.35f),
                    Offset(24.dp.toPx(), size.height - 1f),
                    Offset(size.width - 24.dp.toPx(), size.height - 1f),
                    1.2.dp.toPx()
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                HoloBlueDeep.copy(alpha = 0.35f),
                                Color.Transparent,
                                HoloBlueDeep.copy(alpha = 0.25f)
                            )
                        )
                    )
                    .padding(14.dp),
                content = content
            )
        }
    }
}

/**
 * Centerpiece Tony Stark Holographic Signal Circle with the 7 Safety Filters orbiting as glowing nodes.
 */
@Composable
fun HolographicCentralReactorDial(
    signal: SignalResult?,
    isLoading: Boolean,
    selectedFilterId: Int?,
    onSelectFilterNode: (SafetyFilterResult) -> Unit,
    modifier: Modifier = Modifier
) {
    val dirColor = when (signal?.direction) {
        SignalDirection.BULLISH -> BullishGreen
        SignalDirection.BEARISH -> BearishRed
        SignalDirection.NEUTRAL -> NeutralAmber
        null -> EmeraldTeal
    }

    val transition = rememberInfiniteTransition(label = "stark_reactor")
    val outerRotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_hud_ring"
    )
    val innerRotation by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_hud_ring"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100),
            repeatMode = RepeatMode.Reverse
        ),
        label = "reactor_pulse"
    )

    val filters = signal?.safetyFilters ?: (1..7).map { id ->
        SafetyFilterResult(id, "فلتر $id", false, "جاري الفحص...")
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("stark_central_reactor"),
        contentAlignment = Alignment.Center
    ) {
        val stageSize = minOf(maxWidth, 360.dp)
        val density = LocalDensity.current
        val stagePx = with(density) { stageSize.toPx() }
        val nodeSizeDp = 50.dp
        val nodeHalfPx = with(density) { (nodeSizeDp / 2).toPx() }
        val orbitRadiusPx = stagePx * 0.405f

        Box(
            modifier = Modifier.size(stageSize),
            contentAlignment = Alignment.Center
        ) {
            // Holographic Arc Reactor Canvas + Orbit Ring + Radar Sweep
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val coreRadius = size.minDimension * 0.285f

                // Outer orbital track for the 7 filter nodes
                drawCircle(
                    color = EmeraldTeal.copy(alpha = 0.25f),
                    radius = orbitRadiusPx,
                    center = center,
                    style = Stroke(
                        width = 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                    )
                )

                // Draw radial energy beams to each of the 7 orbital filter nodes
                filters.take(7).forEachIndexed { idx, filter ->
                    val angleRad = (-90.0 + idx * (360.0 / 7.0)) * PI / 180.0
                    val nx = center.x + (orbitRadiusPx * cos(angleRad)).toFloat()
                    val ny = center.y + (orbitRadiusPx * sin(angleRad)).toFloat()
                    val beamColor = if (filter.passed) EmeraldTeal else BearishRed
                    drawLine(
                        color = beamColor.copy(alpha = 0.28f),
                        start = Offset(
                            center.x + (coreRadius * 1.05f * cos(angleRad)).toFloat(),
                            center.y + (coreRadius * 1.05f * sin(angleRad)).toFloat()
                        ),
                        end = Offset(nx, ny),
                        strokeWidth = 1.1.dp.toPx()
                    )
                }

                // Rotating outer arc segments
                rotate(degrees = outerRotation, pivot = center) {
                    val r = coreRadius * 1.14f
                    val arcRect = Size(r * 2f, r * 2f)
                    val tl = Offset(center.x - r, center.y - r)
                    listOf(0f, 120f, 240f).forEach { startDeg ->
                        drawArc(
                            color = EmeraldTeal.copy(alpha = 0.72f),
                            startAngle = startDeg,
                            sweepAngle = 72f,
                            useCenter = false,
                            topLeft = tl,
                            size = arcRect,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }

                // Counter-rotating inner precision ring
                rotate(degrees = innerRotation, pivot = center) {
                    val r = coreRadius * 0.96f
                    drawCircle(
                        color = dirColor.copy(alpha = 0.45f),
                        radius = r,
                        center = center,
                        style = Stroke(
                            width = 2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 9f), 0f)
                        )
                    )
                }

                // Glowing Arc-Reactor Core Fill
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            dirColor.copy(alpha = 0.22f * pulse),
                            HoloBlueDeep.copy(alpha = 0.84f),
                            Color(0xE6031226)
                        ),
                        center = center,
                        radius = coreRadius
                    ),
                    radius = coreRadius,
                    center = center
                )

                // Confidence arc gauge inside central circle
                val confFrac = ((signal?.confidencePercent ?: 0).coerceIn(0, 100)) / 100f
                val gPad = coreRadius * 0.87f
                drawArc(
                    color = dirColor.copy(alpha = 0.95f),
                    startAngle = -90f,
                    sweepAngle = 360f * confFrac,
                    useCenter = false,
                    topLeft = Offset(center.x - gPad, center.y - gPad),
                    size = Size(gPad * 2f, gPad * 2f),
                    style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Center Hologram Readout
            Column(
                modifier = Modifier.size(stageSize * 0.48f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = signal?.instrument?.symbol ?: "XAU/USD",
                    style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    color = EmeraldTeal,
                    maxLines = 1
                )
                Text(
                    text = signal?.timeframe?.shortLabel?.uppercase() ?: "H1",
                    style = HudTagTextStyle.copy(fontSize = 11.sp),
                    color = TextMuted
                )
                Spacer(modifier = Modifier.height(2.dp))
                if (isLoading) {
                    Text(
                        text = "SCANNING...",
                        style = HudTagTextStyle.copy(fontSize = 14.sp),
                        color = EmeraldTeal
                    )
                } else {
                    val arrowIcon = when (signal?.direction) {
                        SignalDirection.BULLISH -> Icons.Rounded.ArrowUpward
                        SignalDirection.BEARISH -> Icons.Rounded.ArrowDownward
                        else -> Icons.Rounded.Pause
                    }
                    Icon(
                        imageVector = arrowIcon,
                        contentDescription = "اتجاه الإشارة",
                        tint = dirColor,
                        modifier = Modifier.size(30.dp)
                    )
                    Text(
                        text = when (signal?.direction) {
                            SignalDirection.BULLISH -> "شراء • UP"
                            SignalDirection.BEARISH -> "بيع • DOWN"
                            SignalDirection.NEUTRAL -> "تريث • WAIT"
                            null -> "READY"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = dirColor,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "${signal?.confidencePercent ?: 0}%",
                        style = NumericTextStyle.copy(fontSize = 24.sp, fontWeight = FontWeight.ExtraBold),
                        color = TextPrimary
                    )
                    if (signal != null) {
                        val d = signal.instrument.decimals
                        Text(
                            text = "SL ${formatPrice(signal.stopLoss, d)} | TP ${formatPrice(signal.takeProfit, d)}",
                            style = NumericTextStyle.copy(fontSize = 10.sp),
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 7 Safety Filter Orbital Nodes arranged around the Central Holographic Circle
            filters.take(7).forEachIndexed { idx, filter ->
                val angleRad = (-90.0 + idx * (360.0 / 7.0)) * PI / 180.0
                val xOff = (orbitRadiusPx * cos(angleRad) - nodeHalfPx).roundToInt()
                val yOff = (orbitRadiusPx * sin(angleRad) - nodeHalfPx).roundToInt()
                val isSelected = selectedFilterId == filter.id
                val nodeColor = when {
                    filter.passed -> BullishGreen
                    else -> BearishRed
                }

                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset {
                            IntOffset(
                                x = (stagePx / 2f + xOff).roundToInt(),
                                y = (stagePx / 2f + yOff).roundToInt()
                            )
                        }
                        .size(nodeSizeDp)
                        .clip(CircleShape)
                        .clickable { onSelectFilterNode(filter) }
                        .testTag("orbital_filter_node_${filter.id}"),
                    shape = CircleShape,
                    color = if (isSelected) nodeColor.copy(alpha = 0.28f) else Color(0xCC04172E),
                    border = BorderStroke(
                        width = if (isSelected) 2.2.dp else 1.4.dp,
                        color = if (isSelected) GoldAccent else nodeColor.copy(alpha = 0.85f)
                    )
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (filter.passed) Icons.Rounded.Check else Icons.Rounded.Close,
                            contentDescription = filter.nameArabic,
                            tint = nodeColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "F${filter.id}",
                            style = NumericTextStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                    }
                }
            }
        }
    }
}
