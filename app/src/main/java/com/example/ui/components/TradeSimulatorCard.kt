package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.SignalDirection
import com.example.model.SimulatedTrade
import com.example.model.SimulatedTradeStatus
import com.example.model.formatPrice
import com.example.ui.theme.BearishContainer
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BullishContainer
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.CardDark
import com.example.ui.theme.EmeraldTeal
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NumericTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.abs

@Composable
fun TradeSimulatorCard(
    simulatedTrade: SimulatedTrade?,
    hasActiveSignal: Boolean,
    onSimulateTrade: () -> Unit,
    onRefreshTick: () -> Unit,
    onCloseTrade: () -> Unit,
    onCloseHalfProfit: () -> Unit = {},
    onDismissHalfPrompt: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("trade_simulator_card"),
        shape = RoundedCornerShape(20.dp),
        color = CardDark.copy(alpha = 0.95f),
        border = BorderStroke(1.2.dp, BorderSubtle)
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.TrendingUp,
                        contentDescription = null,
                        tint = GoldAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "محاكي الصفقات الحي",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (simulatedTrade != null) {
                    val statusColor = when (simulatedTrade.status) {
                        SimulatedTradeStatus.OPEN -> EmeraldTeal
                        SimulatedTradeStatus.HIT_TARGET -> BullishGreen
                        SimulatedTradeStatus.HIT_STOP_LOSS -> BearishRed
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = statusColor.copy(alpha = 0.15f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.65f))
                    ) {
                        Text(
                            text = simulatedTrade.status.arabicLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (simulatedTrade == null) {
                Text(
                    text = "افتح صفقة افتراضية فورية بناءً على الإشارة الحالية وتابع حركتها لحظياً حتى تضرب الهدف أو وقف الخسارة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                Button(
                    onClick = onSimulateTrade,
                    enabled = hasActiveSignal,
                    colors = ButtonDefaults.buttonColors(containerColor = GoldAccent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("simulate_trade_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = ObsidianBg,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "محاكاة صفقة (Simulate Trade)",
                        style = MaterialTheme.typography.titleSmall,
                        color = ObsidianBg,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                val pnlPositive = simulatedTrade.pnlUsd >= 0.0
                val pnlColor = if (pnlPositive) BullishGreen else BearishRed
                val dirLabel = if (simulatedTrade.direction == SignalDirection.BEARISH) "بيع SELL" else "شراء BUY"
                val dirColor = if (simulatedTrade.direction == SignalDirection.BEARISH) BearishRed else BullishGreen

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (pnlPositive) BullishContainer.copy(alpha = 0.45f) else BearishContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, pnlColor.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${simulatedTrade.symbol} • $dirLabel",
                                style = MaterialTheme.typography.labelLarge,
                                color = dirColor,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "حجم اللوت: ${String.format(Locale.US, "%.2f", simulatedTrade.lotSize)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Text(
                            text = String.format(
                                Locale.US,
                                "%s$%.2f",
                                if (pnlPositive) "+" else "-",
                                abs(simulatedTrade.pnlUsd)
                            ),
                            style = NumericTextStyle.copy(fontSize = 24.sp, fontWeight = FontWeight.ExtraBold),
                            color = pnlColor
                        )
                    }
                }

                // Price ladder metrics
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SimulatorMetricTile(
                        label = "الدخول",
                        value = formatPrice(simulatedTrade.entryPrice, simulatedTrade.decimals),
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    SimulatorMetricTile(
                        label = "السعر الحي",
                        value = formatPrice(simulatedTrade.currentPrice, simulatedTrade.decimals),
                        color = GoldAccent,
                        modifier = Modifier.weight(1f)
                    )
                    SimulatorMetricTile(
                        label = "الوقف SL",
                        value = formatPrice(simulatedTrade.stopLoss, simulatedTrade.decimals),
                        color = BearishRed,
                        modifier = Modifier.weight(1f)
                    )
                    SimulatorMetricTile(
                        label = "الهدف TP",
                        value = formatPrice(simulatedTrade.takeProfit, simulatedTrade.decimals),
                        color = BullishGreen,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Progress bar between SL (0%) and TP (100%)
                val totalSpan = abs(simulatedTrade.takeProfit - simulatedTrade.stopLoss).coerceAtLeast(1e-8)
                val progressFromSl = if (simulatedTrade.direction == SignalDirection.BEARISH) {
                    ((simulatedTrade.stopLoss - simulatedTrade.currentPrice) / totalSpan).toFloat()
                } else {
                    ((simulatedTrade.currentPrice - simulatedTrade.stopLoss) / totalSpan).toFloat()
                }.coerceIn(0f, 1f)

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "وقف الخسارة", style = MaterialTheme.typography.labelSmall, color = BearishRed)
                        Text(
                            text = "التقدم نحو الهدف ${(progressFromSl * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(text = "الهدف", style = MaterialTheme.typography.labelSmall, color = BullishGreen)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(ObsidianBg)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFromSl.coerceAtLeast(0.03f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(50))
                                .background(if (progressFromSl >= 0.45f) BullishGreen else BearishRed)
                        )
                    }
                }

                // 7. Profit Lock (قفل الأرباح): 50% Half-Close Prompt / BE Status / 80% Auto-Close
                if (simulatedTrade.status == SimulatedTradeStatus.OPEN &&
                    simulatedTrade.progressToTargetPercent >= 50 &&
                    !simulatedTrade.promptedHalfClose &&
                    !simulatedTrade.halfClosed
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = GoldAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.2.dp, GoldAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profit_lock_50_prompt")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "🔒 قفل الأرباح (${simulatedTrade.progressToTargetPercent}%): ${com.example.domain.PROFIT_LOCK_ASK_HALF_ARABIC}",
                                style = MaterialTheme.typography.labelMedium,
                                color = GoldAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onCloseHalfProfit,
                                    colors = ButtonDefaults.buttonColors(containerColor = BullishGreen),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("profit_lock_close_half_button")
                                ) {
                                    Text("إغلاق النصف (تأمين BE)", color = ObsidianBg, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = onDismissHalfPrompt,
                                    border = BorderStroke(1.dp, GoldAccent),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("profit_lock_keep_button")
                                ) {
                                    Text("إبقاء الصفقة", color = GoldAccent, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else if (simulatedTrade.halfClosed && simulatedTrade.status == SimulatedTradeStatus.OPEN) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = BullishContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, BullishGreen)
                    ) {
                        Text(
                            text = "🛡️ تم إغلاق نصف الصفقة وتأمين نقطة الدخول (BE) — بانتظار إغلاق 80% التلقائي",
                            style = MaterialTheme.typography.labelSmall,
                            color = BullishGreen,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                if (simulatedTrade.closedAt80Auto) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = BullishContainer,
                        border = BorderStroke(1.2.dp, BullishGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profit_lock_80_badge")
                    ) {
                        Text(
                            text = "👑 قفل الأرباح التلقائي (80%+): ${com.example.domain.PROFIT_LOCK_80_AUTO_ARABIC}",
                            style = MaterialTheme.typography.labelMedium,
                            color = BullishGreen,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (simulatedTrade.status == SimulatedTradeStatus.OPEN) {
                        Button(
                            onClick = onRefreshTick,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("refresh_simulated_trade_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = ObsidianBg,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "تحديث السعر",
                                style = MaterialTheme.typography.labelLarge,
                                color = ObsidianBg,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        Button(
                            onClick = onSimulateTrade,
                            enabled = hasActiveSignal,
                            colors = ButtonDefaults.buttonColors(containerColor = GoldAccent),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("simulate_trade_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = ObsidianBg,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "صفقة جديدة",
                                style = MaterialTheme.typography.labelLarge,
                                color = ObsidianBg,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onCloseTrade,
                        border = BorderStroke(1.dp, BorderSubtle),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("close_simulated_trade_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "إغلاق",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SimulatorMetricTile(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = ObsidianBg,
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = NumericTextStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                color = color,
                maxLines = 1
            )
        }
    }
}
