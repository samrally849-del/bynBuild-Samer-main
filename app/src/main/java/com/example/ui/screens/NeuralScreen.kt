package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.CardDark
import com.example.ui.theme.EmeraldTeal
import com.example.ui.theme.NumericTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private data class NeuralNode3D(val x: Float, val y: Float, val z: Float, val isBright: Boolean)

@Composable
fun NeuralScreen(
    onEnterPlatform: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "neural_mesh_anim")
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 22000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "neural_rotation"
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "neural_pulse"
    )

    // Fibonacci 3D sphere of 96 points for dense, smooth 3D mesh without frame drops
    val nodes = remember {
        val count = 96
        val goldenAngle = PI * (3.0 - sqrt(5.0))
        List(count) { i ->
            val y = 1.0 - (i / (count - 1).toDouble()) * 2.0
            val radius = sqrt(1.0 - y * y)
            val theta = goldenAngle * i
            val x = cos(theta) * radius
            val z = sin(theta) * radius
            NeuralNode3D(
                x = x.toFloat(),
                y = y.toFloat(),
                z = z.toFloat(),
                isBright = i % 5 == 0
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF0A242D),
                        ObsidianBg,
                        ObsidianBg
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        // Animated 3D Neural Mesh Background Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.44f
            val sphereRadius = size.minDimension * 0.44f

            val cosA = cos(rotationAngle)
            val sinA = sin(rotationAngle)
            val tilt = 0.28f
            val cosT = cos(tilt)
            val sinT = sin(tilt)

            val projected = nodes.map { node ->
                val rx = node.x * cosA - node.z * sinA
                val rz = node.x * sinA + node.z * cosA
                val ry = node.y * cosT - rz * sinT
                val fz = node.y * sinT + rz * cosT

                val perspective = 1.8f / (2.5f - fz)
                val sx = cx + rx * sphereRadius * perspective
                val sy = cy + ry * sphereRadius * perspective
                Triple(Offset(sx, sy), fz, node.isBright)
            }

            // Connect nearby nodes in 2D/3D to form synaptic web
            for (i in projected.indices) {
                val (p1, z1, _) = projected[i]
                for (j in i + 1 until projected.size) {
                    val (p2, z2, _) = projected[j]
                    val dx = p1.x - p2.x
                    val dy = p1.y - p2.y
                    val distSq = dx * dx + dy * dy
                    val maxDist = sphereRadius * 0.42f
                    if (distSq < maxDist * maxDist) {
                        val depthFactor = ((z1 + z2 + 2f) / 4f).coerceIn(0.15f, 1f)
                        drawLine(
                            color = EmeraldTeal.copy(alpha = 0.16f * depthFactor * pulse),
                            start = p1,
                            end = p2,
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                }
            }

            // Draw Glowing Neural Nodes
            projected.forEach { (pt, z, bright) ->
                val depthAlpha = ((z + 1f) / 2f).coerceIn(0.25f, 1f)
                val r = (if (bright) 3.8.dp else 2.2.dp).toPx() * (0.7f + 0.4f * depthAlpha)
                val dotColor = if (bright) EmeraldTeal else Color(0xFF4BE3C8)
                drawCircle(
                    color = dotColor.copy(alpha = 0.22f * depthAlpha * pulse),
                    radius = r * 2.4f,
                    center = pt
                )
                drawCircle(
                    color = dotColor.copy(alpha = depthAlpha),
                    radius = r,
                    center = pt
                )
            }
        }

        // Foreground Content matching Screenshot
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // Status Pill ("الشبكة العصبية •")
                Surface(
                    shape = RoundedCornerShape(50),
                    color = CardDark.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, EmeraldTeal.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(BullishGreen)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "الشبكة العصبية",
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldTeal
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Samer AI Headline
                Text(
                    text = "Samer AI",
                    style = NumericTextStyle.copy(
                        fontSize = 46.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "شبكة استدلال حية • 128 عقدة",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 3 Stat Tiles matching screenshot (3D MESH | 24H LIVE | 128 NODES)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NeuralStatTile(
                        value = "3D",
                        label = "MESH",
                        modifier = Modifier.weight(1f)
                    )
                    NeuralStatTile(
                        value = "24H",
                        label = "LIVE",
                        modifier = Modifier.weight(1f)
                    )
                    NeuralStatTile(
                        value = "128",
                        label = "NODES",
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = onEnterPlatform,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("enter_platform_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        tint = ObsidianBg
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ادخل إلى المنصة",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = ObsidianBg
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "B E A S T   A N A L Y Z E R",
                    style = NumericTextStyle.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 3.sp
                    ),
                    color = TextMuted
                )
            }
        }
    }
}

@Composable
private fun NeuralStatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = CardDark.copy(alpha = 0.85f),
        border = BorderStroke(1.2.dp, BorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = NumericTextStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                color = EmeraldTeal
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                color = TextMuted
            )
        }
    }
}
