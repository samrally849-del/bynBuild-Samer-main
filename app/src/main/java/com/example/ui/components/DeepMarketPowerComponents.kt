package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.KineticMemoryMatch
import com.example.model.MultiDimensionalPrediction
import com.example.model.SmartMoneyPulse
import com.example.model.formatPrice
import com.example.ui.theme.BearishContainer
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BullishContainer
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.CardDark
import com.example.ui.theme.EmeraldTeal
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NeutralAmber
import com.example.ui.theme.NumericTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun DeepMarketPowerSection(
    prediction: MultiDimensionalPrediction?,
    kineticMatch: KineticMemoryMatch?,
    pulse: SmartMoneyPulse?,
    storedPatternCount: Int,
    modifier: Modifier = Modifier
) {
    if (prediction == null && kineticMatch == null && pulse == null) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (pulse != null) {
            SmartMoneyPulseMeterCard(pulse = pulse)
        }
        if (prediction != null) {
            MultiDimensionalPredictionCard(prediction = prediction)
        }
        if (kineticMatch != null) {
            KineticMemoryCard(
                match = kineticMatch,
                storedPatternCount = storedPatternCount
            )
        }
    }
}

@Composable
fun SmartMoneyPulseMeterCard(
    pulse: SmartMoneyPulse,
    modifier: Modifier = Modifier
) {
    val animatedScore by animateFloatAsState(
        targetValue = pulse.pulseScore.toFloat(),
        animationSpec = tween(durationMillis = 650),
        label = "smart_money_pulse_anim"
    )
    val accent = when {
        pulse.pulseScore >= 65 -> BullishGreen
        pulse.pulseScore <= 35 -> BearishRed
        else -> NeutralAmber
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pulse_meter_card"),
        shape = RoundedCornerShape(20.dp),
        color = CardDark.copy(alpha = 0.95f),
        border = BorderStroke(1.3.dp, accent.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = "مقياس نبض الأموال الذكية",
                        tint = accent,
                        modifier = Modifier.size(21.dp)
                    )
                    Column {
                        Text(
                            text = "مقياس نبض الأموال الذكية (The Pulse Meter)",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = pulse.labelArabic,
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accent)
                ) {
                    Text(
                        text = "${pulse.pulseScore} / 100",
                        style = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Black),
                        color = accent,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            // Precision 180-degree Smart Money Pulse Arc Gauge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                ) {
                    val strokeW = 12.dp.toPx()
                    val diameter = (size.height * 1.65f).coerceAtMost(size.width * 0.72f)
                    val topLeft = Offset((size.width - diameter) / 2f, size.height - diameter / 2f - 8.dp.toPx())
                    val arcSize = Size(diameter, diameter)

                    // Background track
                    drawArc(
                        color = ObsidianBg,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )

                    // Bearish zone (0-35), Neutral (35-65), Bullish (65-100)
                    drawArc(
                        color = BearishRed.copy(alpha = 0.28f),
                        startAngle = 180f,
                        sweepAngle = 63f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                    )
                    drawArc(
                        color = BullishGreen.copy(alpha = 0.28f),
                        startAngle = 297f,
                        sweepAngle = 63f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                    )

                    // Active pulse sweep
                    val sweep = (animatedScore / 100f).coerceIn(0f, 1f) * 180f
                    drawArc(
                        color = accent,
                        startAngle = 180f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )

                    // Needle pointing to current Smart Money score
                    val center = Offset(topLeft.x + diameter / 2f, topLeft.y + diameter / 2f)
                    val rad = ((180.0 + sweep) * PI) / 180.0
                    val needleLen = (diameter / 2f) - 10.dp.toPx()
                    val tip = Offset(
                        x = center.x + (cos(rad) * needleLen).toFloat(),
                        y = center.y + (sin(rad) * needleLen).toFloat()
                    )
                    drawLine(
                        color = Color.White,
                        start = center,
                        end = tip,
                        strokeWidth = 2.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = accent, radius = 6.dp.toPx(), center = center)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${pulse.pulseScore}",
                        style = NumericTextStyle.copy(fontSize = 26.sp, fontWeight = FontWeight.Black),
                        color = accent
                    )
                    Text(
                        text = if (pulse.pulseScore >= 60) "شراء حيتان" else if (pulse.pulseScore <= 40) "بيع حيتان" else "توازن سيولة",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = BullishContainer.copy(alpha = 0.55f),
                    border = BorderStroke(0.9.dp, BullishGreen.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("ضغط الشراء", style = MaterialTheme.typography.labelMedium, color = BullishGreen, fontWeight = FontWeight.Bold)
                        Text("${pulse.buyingPressurePercent}%", style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Black), color = BullishGreen)
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = BearishContainer.copy(alpha = 0.55f),
                    border = BorderStroke(0.9.dp, BearishRed.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("ضغط البيع", style = MaterialTheme.typography.labelMedium, color = BearishRed, fontWeight = FontWeight.Bold)
                        Text("${pulse.sellingPressurePercent}%", style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Black), color = BearishRed)
                    }
                }
            }

            Text(
                text = pulse.detailArabic,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
fun MultiDimensionalPredictionCard(
    prediction: MultiDimensionalPrediction,
    modifier: Modifier = Modifier
) {
    val pbColor = when {
        prediction.pullbackProbabilityPercent >= 62 -> BearishRed
        prediction.pullbackProbabilityPercent >= 40 -> NeutralAmber
        else -> BullishGreen
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("multi_dimensional_prediction_card"),
        shape = RoundedCornerShape(20.dp),
        color = CardDark.copy(alpha = 0.95f),
        border = BorderStroke(1.2.dp, BorderGlow.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = "التنبؤ متعدد الأبعاد",
                        tint = EmeraldTeal,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "التنبؤ متعدد الأبعاد (Multi-Dimensional)",
                        style = MaterialTheme.typography.titleSmall,
                        color = EmeraldTeal,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = prediction.symbol,
                    style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    color = GoldAccent
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, BorderSubtle)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text("السعر المستهدف", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text(
                            text = formatPrice(prediction.targetPrice, prediction.decimals),
                            style = NumericTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Black),
                            color = BullishGreen
                        )
                    }
                }
                Surface(
                    modifier = Modifier.weight(1.25f),
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, EmeraldTeal.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text("الزمن المتوقع للوصول", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text(
                            text = prediction.etaDisplayArabic,
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldTeal,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianBg,
                border = BorderStroke(1.dp, pbColor.copy(alpha = 0.55f))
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
                            text = "احتمال التصحيح قبل بلوغ الهدف",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${prediction.pullbackProbabilityPercent}%",
                            style = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Black),
                            color = pbColor
                        )
                    }
                    Text(
                        text = prediction.pullbackDetailArabic,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun KineticMemoryCard(
    match: KineticMemoryMatch,
    storedPatternCount: Int,
    modifier: Modifier = Modifier
) {
    val dirColor = if (match.isBullishMove) BullishGreen else BearishRed

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("kinetic_memory_card"),
        shape = RoundedCornerShape(20.dp),
        color = CardDark.copy(alpha = 0.95f),
        border = BorderStroke(1.2.dp, GoldAccent.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = "الذاكرة الحركية للأنماط",
                        tint = GoldAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "الذاكرة الحركية (Kinetic Memory)",
                            style = MaterialTheme.typography.titleSmall,
                            color = GoldAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "مقارنة مع $storedPatternCount أنماط محفوظة + الأرشيف المباشر",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = GoldAccent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, GoldAccent)
                ) {
                    Text(
                        text = "تطابق ${match.similarityPercent}%",
                        style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Black),
                        color = GoldAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianBg,
                border = BorderStroke(1.dp, dirColor.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (match.isBullishMove) Icons.AutoMirrored.Rounded.TrendingUp else Icons.AutoMirrored.Rounded.TrendingDown,
                        contentDescription = null,
                        tint = dirColor,
                        modifier = Modifier.size(24.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = match.summaryMessageArabic,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (match.isBullishMove) "الاتجاه التاريخي: صعود" else "الاتجاه التاريخي: هبوط",
                                style = MaterialTheme.typography.labelSmall,
                                color = dirColor,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (match.isFromStoredMemory) "• من الذاكرة الدائمة" else "• من تاريخ الشارت",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldTeal
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CompactDeepPowerSummaryStrip(
    prediction: MultiDimensionalPrediction?,
    kineticMatch: KineticMemoryMatch?,
    pulse: SmartMoneyPulse?,
    onOpenSignalEngine: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (prediction == null && kineticMatch == null && pulse == null) return

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("throne_deep_power_strip"),
        shape = RoundedCornerShape(20.dp),
        color = CardDark.copy(alpha = 0.94f),
        border = BorderStroke(1.2.dp, EmeraldTeal.copy(alpha = 0.6f)),
        onClick = onOpenSignalEngine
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(18.dp))
                    Text(
                        text = "قوة السوق العميقة (النبض • الزمن • الذاكرة)",
                        style = MaterialTheme.typography.titleSmall,
                        color = EmeraldTeal,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (pulse != null) {
                    val col = if (pulse.pulseScore >= 60) BullishGreen else if (pulse.pulseScore <= 40) BearishRed else NeutralAmber
                    Text(
                        text = "نبض ${pulse.pulseScore}/100",
                        style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Black),
                        color = col
                    )
                }
            }
            if (prediction != null) {
                Text(
                    text = "⏱️ الوصول للهدف: ${prediction.etaDisplayArabic} | احتمال التصحيح: ${prediction.pullbackProbabilityPercent}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
            }
            if (kineticMatch != null) {
                Text(
                    text = "🧠 ${kineticMatch.summaryMessageArabic}",
                    style = MaterialTheme.typography.labelSmall,
                    color = GoldAccent
                )
            }
        }
    }
}
