package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.model.ChartAnalysisReport
import com.example.model.SignalDirection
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
import com.example.ui.viewmodel.ChartAnalyzerUiState
import com.example.ui.viewmodel.ChartAnalyzerViewModel

private val QuickChartSymbols = listOf(
    "XAU/USD", "XAG/USD", "EUR/USD",
    "GBP/USD", "USD/JPY", "EUR/JPY",
    "BTC/USD", "ETH/USD", "SOL/USD",
    "US30", "NAS100", "SPX500"
)

private val QuickChartTimeframes = listOf("1m", "5m", "15m", "1h", "4h", "1d")

@Composable
fun ChartAnalyzerScreen(
    viewModel: ChartAnalyzerViewModel,
    modifier: Modifier = Modifier
) {
    val selectedUri by viewModel.selectedImageUri.collectAsStateWithLifecycle()
    val pairHint by viewModel.pairHint.collectAsStateWithLifecycle()
    val timeframeHint by viewModel.timeframeHint.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onImageSelected(uri)
        }
    }

    fun launchPicker() {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CardDark,
                    border = BorderStroke(1.2.dp, BorderSubtle)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = EmeraldTeal,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "محلل الشارت بالصور",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "ارفع لقطة شارت من MT5 أو TradingView لقراءة الاتجاه والنماذج السعرية وتحديد الدخول والهدف ووقف الخسارة.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Dashed Upload Dropzone matching screenshot
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 175.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(ObsidianBg)
                                .clickable { launchPicker() }
                                .testTag("pick_chart_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.matchParentSize()) {
                                drawRoundRect(
                                    color = if (selectedUri != null) EmeraldTeal else BorderSubtle,
                                    cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                                    style = Stroke(
                                        width = 1.5.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                                    )
                                )
                            }

                            if (selectedUri != null) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    AsyncImage(
                                        model = selectedUri,
                                        contentDescription = "صورة الشارت المختارة",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 160.dp, max = 230.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "اضغط لتغيير الصورة",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldTeal
                                    )
                                }
                            } else {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = CardDark,
                                        border = BorderStroke(1.dp, BorderSubtle)
                                    ) {
                                        Box(
                                            modifier = Modifier.size(48.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.CloudUpload,
                                                contentDescription = "رفع صورة الشارت",
                                                tint = EmeraldTeal,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "ارفع صورة الشارت",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "PNG أو JPG من MT5 أو الهاتف",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "اختيار سريع للزوج أو الأصل",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        // 3-Column Quick Pair Grid matching screenshot
                        QuickChartSymbols.chunked(3).forEach { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                row.forEach { sym ->
                                    val isSelected = pairHint.equals(sym, ignoreCase = true)
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { viewModel.onPairHintChanged(sym) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSelected) EmeraldTealSoft else ObsidianBg,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSelected) EmeraldTeal else BorderSubtle
                                        )
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = sym,
                                                style = NumericTextStyle.copy(
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = when {
                                                    isSelected -> EmeraldTeal
                                                    sym.startsWith("XA") -> GoldAccent
                                                    else -> TextPrimary
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Quick Timeframes Row
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            items(QuickChartTimeframes) { tf ->
                                val isSelected = timeframeHint.equals(tf, ignoreCase = true)
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { viewModel.onTimeframeHintChanged(tf) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) EmeraldTealSoft else ObsidianBg,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) EmeraldTeal else BorderSubtle
                                    )
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    ) {
                                        Text(
                                            text = tf,
                                            style = NumericTextStyle.copy(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (isSelected) EmeraldTeal else TextPrimary
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = pairHint,
                                onValueChange = viewModel::onPairHintChanged,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chart_pair_hint"),
                                singleLine = true,
                                label = { Text("الزوج (اختياري)") },
                                placeholder = { Text("XAU/USD") },
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = EmeraldTeal,
                                    unfocusedBorderColor = BorderSubtle,
                                    focusedContainerColor = ObsidianBg,
                                    unfocusedContainerColor = ObsidianBg
                                )
                            )
                            OutlinedTextField(
                                value = timeframeHint,
                                onValueChange = viewModel::onTimeframeHintChanged,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chart_timeframe_hint"),
                                singleLine = true,
                                label = { Text("الفريم (اختياري)") },
                                placeholder = { Text("1h / 15m") },
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = EmeraldTeal,
                                    unfocusedBorderColor = BorderSubtle,
                                    focusedContainerColor = ObsidianBg,
                                    unfocusedContainerColor = ObsidianBg
                                )
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = viewModel::analyzeSelectedChart,
                            enabled = selectedUri != null && uiState !is ChartAnalyzerUiState.Loading,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("analyze_chart_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = ObsidianBg,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "تحليل الشارت بالذكاء الاصطناعي",
                                style = MaterialTheme.typography.titleSmall,
                                color = ObsidianBg,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            when (val state = uiState) {
                ChartAnalyzerUiState.Idle -> Unit

                ChartAnalyzerUiState.Loading -> {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = CardDark,
                            border = BorderStroke(1.2.dp, BorderSubtle)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(color = EmeraldTeal)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "جاري قراءة الشموع والنماذج السعرية بالذكاء الاصطناعي...",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = TextPrimary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                is ChartAnalyzerUiState.Error -> {
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chart_error_card"),
                            shape = RoundedCornerShape(18.dp),
                            color = BearishContainer,
                            border = BorderStroke(1.2.dp, BearishRed)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = BearishRed
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }

                is ChartAnalyzerUiState.Success -> {
                    item {
                        ChartAnalysisReportCard(report = state.report)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartAnalysisReportCard(report: ChartAnalysisReport) {
    val accent = when (report.direction) {
        SignalDirection.BULLISH -> BullishGreen
        SignalDirection.BEARISH -> BearishRed
        SignalDirection.NEUTRAL -> NeutralAmber
    }
    val badgeBg = when (report.direction) {
        SignalDirection.BULLISH -> BullishContainer
        SignalDirection.BEARISH -> BearishContainer
        SignalDirection.NEUTRAL -> NeutralContainer
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chart_analysis_report_card"),
        shape = RoundedCornerShape(22.dp),
        color = CardDark,
        border = BorderStroke(1.2.dp, BorderGlow)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${report.detectedPairOrAsset} • ${report.detectedTimeframe}",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = report.patternName,
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldTeal
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = badgeBg,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "${report.direction.arabicTitle}  ${report.confidencePercent}%",
                        style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = accent,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReportDetailBox(
                    title = "مناطق الدعم",
                    value = report.supportLevels,
                    accent = BullishGreen,
                    modifier = Modifier.weight(1f)
                )
                ReportDetailBox(
                    title = "مناطق المقاومة",
                    value = report.resistanceLevels,
                    accent = BearishRed,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReportDetailBox(
                    title = "الدخول المقترح",
                    value = report.entrySuggestion,
                    accent = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                ReportDetailBox(
                    title = "وقف الخسارة",
                    value = report.stopLossSuggestion,
                    accent = BearishRed,
                    modifier = Modifier.weight(1f)
                )
                ReportDetailBox(
                    title = "الهدف",
                    value = report.takeProfitSuggestion,
                    accent = BullishGreen,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CardElevated.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                Text(
                    text = report.summaryArabic,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun ReportDetailBox(
    title: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianBg)
            .padding(10.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = accent,
            fontWeight = FontWeight.SemiBold
        )
    }
}
