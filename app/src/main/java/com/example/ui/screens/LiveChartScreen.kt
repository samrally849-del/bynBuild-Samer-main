package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.Timeframe
import com.example.model.formatPrice
import com.example.ui.components.IndicatorsBreakdownCard
import com.example.ui.components.MiniCandlestickChart
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BullishContainer
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.CardDark
import com.example.ui.theme.EmeraldTeal
import com.example.ui.theme.EmeraldTealSoft
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NeutralAmber
import com.example.ui.theme.NumericTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.IndicatorDisplayMode
import com.example.ui.viewmodel.SciFiViewModel
import com.example.ui.viewmodel.SignalEngineViewModel
import com.example.ui.viewmodel.SignalInputMode
import com.example.ui.viewmodel.SignalUiState

@Composable
fun LiveChartScreen(
    viewModel: SignalEngineViewModel,
    modifier: Modifier = Modifier,
    sciFiViewModel: SciFiViewModel? = null
) {
    val signalState by viewModel.signalState.collectAsStateWithLifecycle()
    val eagleEyeEnabled by sciFiViewModel?.eagleEyeEnabled?.collectAsStateWithLifecycle()
        ?: androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val darkPoolZones by sciFiViewModel?.darkPoolZones?.collectAsStateWithLifecycle()
        ?: androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(emptyList()) }
    val selectedInstrument by viewModel.selectedInstrument.collectAsStateWithLifecycle()
    val selectedTimeframe by viewModel.selectedTimeframe.collectAsStateWithLifecycle()
    val autoStreamEnabled by viewModel.autoStreamEnabled.collectAsStateWithLifecycle()
    val candleCountdownText by viewModel.candleCountdownText.collectAsStateWithLifecycle()
    val lastTickClockText by viewModel.lastTickClockText.collectAsStateWithLifecycle()
    val inputMode by viewModel.inputMode.collectAsStateWithLifecycle()
    val indicatorDisplayMode by viewModel.indicatorDisplayMode.collectAsStateWithLifecycle()

    val pulse = rememberInfiniteTransition(label = "live_chart_header_pulse")
    val dotAlpha by pulse.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_chart_dot_alpha"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("live_chart_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = CardDark,
                    border = BorderStroke(1.2.dp, BorderSubtle)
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.CandlestickChart,
                                    contentDescription = null,
                                    tint = EmeraldTeal,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "الشارت الحي والمؤشرات الفنية",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${selectedInstrument.symbol} • ${selectedInstrument.arabicName} • ${selectedTimeframe.shortLabel}",
                                        style = NumericTextStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                                        color = GoldAccent
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable(onClick = viewModel::toggleAutoStream)
                                        .testTag("chart_auto_stream_toggle"),
                                    shape = RoundedCornerShape(50),
                                    color = if (autoStreamEnabled) BullishContainer else ObsidianBg,
                                    border = BorderStroke(
                                        1.dp,
                                        if (autoStreamEnabled) BullishGreen.copy(alpha = 0.7f) else BorderSubtle
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .alpha(if (autoStreamEnabled) dotAlpha else 0.45f)
                                                .clip(CircleShape)
                                                .background(if (autoStreamEnabled) BullishGreen else NeutralAmber)
                                        )
                                        Text(
                                            text = if (autoStreamEnabled) "بث حي" else "متوقف",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (autoStreamEnabled) BullishGreen else TextMuted,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                IconButton(
                                    onClick = {
                                        if (inputMode == SignalInputMode.LIVE_MARKET) {
                                            viewModel.refreshSignal(bypassNewsShield = true)
                                        } else {
                                            viewModel.analyzeManualPrice()
                                        }
                                    },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "تحديث الشارت",
                                        tint = EmeraldTeal
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = null,
                                    tint = EmeraldTeal,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "إغلاق الشمعة: $candleCountdownText",
                                    style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                    color = EmeraldTeal
                                )
                            }
                            if (lastTickClockText.isNotEmpty()) {
                                Text(
                                    text = "آخر نبضة: $lastTickClockText",
                                    style = NumericTextStyle.copy(fontSize = 11.5.sp),
                                    color = TextSecondary
                                )
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(Timeframe.entries) { tf ->
                                val selected = tf == selectedTimeframe
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { viewModel.onTimeframeSelected(tf) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) EmeraldTealSoft else ObsidianBg,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) EmeraldTeal else BorderSubtle
                                    )
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = tf.shortLabel,
                                            style = NumericTextStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                                            color = if (selected) EmeraldTeal else TextPrimary
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val isRsiOnly = indicatorDisplayMode == IndicatorDisplayMode.RSI_ONLY
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        viewModel.setIndicatorDisplayMode(
                                            if (isRsiOnly) IndicatorDisplayMode.ALL else IndicatorDisplayMode.RSI_ONLY
                                        )
                                    }
                                    .testTag("chart_indicator_mode_chip"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (isRsiOnly) EmeraldTealSoft else ObsidianBg,
                                border = BorderStroke(1.dp, if (isRsiOnly) EmeraldTeal else BorderSubtle)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (isRsiOnly) "المؤشر النشط: RSI فقط (اضغط لاستعادة الكل)" else "المؤشرات النشطة: الكل (EMA + MACD + RSI + ADX)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isRsiOnly) EmeraldTeal else TextSecondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            when (val state = signalState) {
                SignalUiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = EmeraldTeal)
                        }
                    }
                }
                is SignalUiState.Error -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = CardDark,
                            border = BorderStroke(1.dp, BearishRed.copy(alpha = 0.6f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = { viewModel.refreshSignal(bypassNewsShield = true) },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal)
                                ) {
                                    Text("تحديث البيانات", color = ObsidianBg, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                is SignalUiState.Success -> {
                    if (state.candles.isNotEmpty()) {
                        item {
                            MiniCandlestickChart(
                                candles = state.candles,
                                signal = state.signal,
                                chartHeight = 290.dp,
                                eagleEyeEnabled = if (sciFiViewModel != null) eagleEyeEnabled else null,
                                darkPoolZones = if (sciFiViewModel != null && darkPoolZones.isNotEmpty()) darkPoolZones else null,
                                onToggleEagleEye = sciFiViewModel?.let { vm -> { vm.toggleEagleEye() } },
                                indicatorDisplayMode = indicatorDisplayMode
                            )
                        }
                    } else {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = CardDark,
                                border = BorderStroke(1.dp, BorderSubtle)
                            ) {
                                Text(
                                    text = "تم حساب المؤشرات بناءً على السعر اليدوي (${formatPrice(state.signal.currentPrice, state.signal.instrument.decimals)}). فعّل السوق المباشر لعرض شموع الشارت الحية.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }

                    item {
                        IndicatorsBreakdownCard(
                            signal = state.signal,
                            recommendedLotSize = state.recommendedLotSize,
                            indicatorDisplayMode = indicatorDisplayMode,
                            onRestoreAllIndicators = { viewModel.setIndicatorDisplayMode(IndicatorDisplayMode.ALL) }
                        )
                    }
                }
            }
        }
    }
}
