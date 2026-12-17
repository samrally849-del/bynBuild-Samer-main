package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.SciFiPersistedState
import com.example.model.InstrumentCategory
import com.example.model.NewsShieldStatus
import com.example.model.Timeframe
import com.example.model.TradingInstrument
import com.example.model.formatPrice
import com.example.ui.components.CentralEngineTelemetryCard
import com.example.ui.components.CompactDualGaugesRow
import com.example.ui.components.ConfidenceBoostersBreakdownCard
import com.example.ui.components.DeepMarketPowerSection
import com.example.ui.components.ExecutionDeskCard
import com.example.ui.components.ExecutionTipsAndProximitySection
import com.example.ui.components.HiveMindCommandCard
import com.example.ui.components.InsideCandleAnalysisCard
import com.example.ui.components.ManualSyncModalDialog
import com.example.ui.components.NewsShieldBanner
import com.example.ui.components.SessionsClockDialog
import com.example.ui.components.SignalHeroCard
import com.example.ui.theme.BearishContainer
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BullishContainer
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.CardDark
import com.example.ui.theme.CardElevated
import com.example.ui.theme.EmeraldTeal
import com.example.ui.theme.EmeraldTealSoft
import com.example.ui.theme.GoldAccent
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
fun SignalEngineScreen(
    viewModel: SignalEngineViewModel,
    onNavigateToSettings: () -> Unit,
    onNavigateToLiveChart: () -> Unit = {},
    onNavigateToCurrencyStrength: () -> Unit = {},
    onNavigateToNewsImpact: () -> Unit = {},
    onNavigateToSafetyFilters: () -> Unit = {},
    onNavigateToOracle: () -> Unit = {},
    scrollRequest: Pair<Int, Int> = 0 to 0,
    modifier: Modifier = Modifier,
    sciFiViewModel: SciFiViewModel? = null
) {
    val listState = rememberLazyListState()
    LaunchedEffect(scrollRequest.first) {
        if (scrollRequest.first > 0) {
            listState.animateScrollBy(if (scrollRequest.second >= 0) 480f else -480f)
        }
    }

    val inputMode by viewModel.inputMode.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val filteredInstruments by viewModel.filteredInstruments.collectAsStateWithLifecycle()
    val selectedInstrument by viewModel.selectedInstrument.collectAsStateWithLifecycle()
    val selectedTimeframe by viewModel.selectedTimeframe.collectAsStateWithLifecycle()
    val mt5SyncInput by viewModel.mt5SyncInput.collectAsStateWithLifecycle()
    val manualPrice by viewModel.manualPriceInput.collectAsStateWithLifecycle()
    val manualHigh by viewModel.manualHighInput.collectAsStateWithLifecycle()
    val manualLow by viewModel.manualLowInput.collectAsStateWithLifecycle()
    val manualPrevClose by viewModel.manualPrevCloseInput.collectAsStateWithLifecycle()
    val signalState by viewModel.signalState.collectAsStateWithLifecycle()
    val priceAccuracyStatus by viewModel.priceAccuracyStatus.collectAsStateWithLifecycle()
    val newsShieldState by viewModel.newsShieldState.collectAsStateWithLifecycle()
    val sendingTelegram by viewModel.sendingTelegram.collectAsStateWithLifecycle()
    val telegramFeedback by viewModel.telegramFeedback.collectAsStateWithLifecycle()
    val autoStreamEnabled by viewModel.autoStreamEnabled.collectAsStateWithLifecycle()
    val candleCountdownText by viewModel.candleCountdownText.collectAsStateWithLifecycle()
    val lastTickClockText by viewModel.lastTickClockText.collectAsStateWithLifecycle()
    val multiDimPrediction by sciFiViewModel?.multiDimPrediction?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(null) }
    val kineticMatch by sciFiViewModel?.kineticMemoryMatch?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(null) }
    val smartMoneyPulse by sciFiViewModel?.smartMoneyPulse?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(null) }
    val sciFiPersisted by sciFiViewModel?.persistedState?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(SciFiPersistedState()) }
    val nightVisionState by viewModel.nightVisionState.collectAsStateWithLifecycle()
    val indicatorDisplayMode by viewModel.indicatorDisplayMode.collectAsStateWithLifecycle()
    val centralSnapshot by viewModel.centralEngineSnapshot?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(null) }
    val intuitionWarning by sciFiViewModel?.intuitionWarning?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(com.example.domain.IntuitionWarningState()) }

    var pairsExpanded by remember { mutableStateOf(false) }
    var binanceGuideExpanded by remember { mutableStateOf(false) }
    var showSessionsDialog by remember { mutableStateOf(false) }
    var showManualSyncDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Pro Tools Quick Pills Bar (opens dedicated standalone screens)
            item {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        ProToolQuickChip(
                            icon = Icons.Rounded.Visibility,
                            label = "البصيرة (3 سيناريوهات)",
                            onClick = onNavigateToOracle,
                            modifier = Modifier.testTag("open_oracle_quick_button")
                        )
                    }
                    item {
                        ProToolQuickChip(
                            icon = Icons.Rounded.CandlestickChart,
                            label = "الشارت والمؤشرات",
                            onClick = onNavigateToLiveChart,
                            modifier = Modifier.testTag("open_live_chart_button")
                        )
                    }
                    item {
                        ProToolQuickChip(
                            icon = Icons.Rounded.CurrencyExchange,
                            label = "قوة العملات",
                            onClick = onNavigateToCurrencyStrength,
                            modifier = Modifier.testTag("open_currency_strength_button")
                        )
                    }
                    item {
                        ProToolQuickChip(
                            icon = Icons.Rounded.Public,
                            label = "تأثير الأخبار",
                            onClick = onNavigateToNewsImpact,
                            modifier = Modifier.testTag("open_calendar_quick_button")
                        )
                    }
                    item {
                        ProToolQuickChip(
                            icon = Icons.Rounded.Schedule,
                            label = "جلسات التداول",
                            onClick = { showSessionsDialog = true },
                            modifier = Modifier.testTag("open_sessions_clock_button")
                        )
                    }
                }
            }

            // News Shield Card ("فلتر الأخبار آمن")
            item {
                NewsShieldBanner(
                    state = newsShieldState,
                    onOpenNewsModal = onNavigateToNewsImpact
                )
            }

            if (nightVisionState.signalsSuppressed) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CardDark,
                        border = BorderStroke(1.3.dp, GoldAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("signal_night_vision_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "🌙 الرؤية الليلية • ${nightVisionState.sessionLabelArabic}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = GoldAccent,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = com.example.domain.NIGHT_VISION_WATCHMAN_ARABIC,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = {
                                    viewModel.setNightVisionOverride(false)
                                    sciFiViewModel?.setNightVisionOverride(false)
                                },
                                border = BorderStroke(1.dp, GoldAccent),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("bypass_night_vision_button")
                            ) {
                                Text("تجاوز الحارس", color = GoldAccent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (intuitionWarning.hasWarning) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = BearishContainer.copy(alpha = 0.7f),
                        border = BorderStroke(1.2.dp, BearishRed),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("signal_intuition_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "🔮 حدس بيست (${intuitionWarning.anomalyScore}%): ${intuitionWarning.messageArabic}",
                                style = MaterialTheme.typography.labelLarge,
                                color = BearishRed,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = intuitionWarning.reasonArabic,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }

            // Mode Switcher: Live Market vs Manual Price Entry
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardDark,
                    border = BorderStroke(1.2.dp, BorderSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(5.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SignalInputMode.entries.forEach { mode ->
                            val selected = mode == inputMode
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { viewModel.onInputModeChanged(mode) }
                                    .testTag("mode_tab_${mode.name}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) EmeraldTeal else CardElevated
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (mode == SignalInputMode.LIVE_MARKET) {
                                            Icons.AutoMirrored.Rounded.ShowChart
                                        } else {
                                            Icons.Rounded.Edit
                                        },
                                        contentDescription = null,
                                        tint = if (selected) ObsidianBg else TextPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = mode.arabicLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) ObsidianBg else TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Pair Selector Card (Categories + Search + Quick Strip + Binance Guide)
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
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
                                    text = "${selectedInstrument.symbol}  •  ${selectedInstrument.arabicName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = GoldAccent
                                )
                                Text(
                                    text = "الأصول المتاحة (${filteredInstruments.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary
                                )
                            }
                            TextButton(
                                onClick = { pairsExpanded = !pairsExpanded },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("toggle_pairs_grid_button")
                            ) {
                                Text(
                                    text = if (pairsExpanded) "إخفاء القائمة" else "كل الأزواج",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = EmeraldTeal
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = if (pairsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = if (pairsExpanded) "إخفاء" else "كل الأزواج",
                                    tint = EmeraldTeal,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        // Category Filter Chips always visible for fast switching
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 6.dp)
                        ) {
                            items(InstrumentCategory.entries) { category ->
                                val isSelected = category == selectedCategory
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 44.dp)
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            viewModel.onCategorySelected(category)
                                            pairsExpanded = true
                                        }
                                        .testTag("category_chip_${category.name}"),
                                    shape = RoundedCornerShape(50),
                                    color = if (isSelected) EmeraldTealSoft else ObsidianBg,
                                    border = BorderStroke(
                                        1.2.dp,
                                        if (isSelected) EmeraldTeal else BorderSubtle
                                    )
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = category.arabicLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isSelected) EmeraldTeal else TextPrimary,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        if (!pairsExpanded) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(filteredInstruments.take(8)) { item ->
                                    val isSelected = item.symbol == selectedInstrument.symbol
                                    Surface(
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { viewModel.onInstrumentSelected(item) }
                                            .testTag("quick_pair_${item.symbol}"),
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isSelected) EmeraldTealSoft else ObsidianBg,
                                        border = BorderStroke(
                                            1.2.dp,
                                            if (isSelected) EmeraldTeal else BorderSubtle
                                        )
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = item.symbol,
                                                style = NumericTextStyle.copy(
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = if (isSelected) EmeraldTeal else TextPrimary
                                            )
                                            Text(
                                                text = item.arabicName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (pairsExpanded) {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = viewModel::onSearchQueryChanged,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pair_search_input"),
                                singleLine = true,
                                placeholder = {
                                    Text(
                                        text = "ابحث عن زوج، ذهب، فضة، بيتكوين أو مؤشر...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextMuted
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = "بحث",
                                        tint = TextSecondary
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = EmeraldTeal,
                                    unfocusedBorderColor = BorderSubtle,
                                    focusedContainerColor = ObsidianBg,
                                    unfocusedContainerColor = ObsidianBg,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary
                                )
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            PairSelectionGrid(
                                instruments = filteredInstruments,
                                selectedSymbol = selectedInstrument.symbol,
                                onSelect = {
                                    viewModel.onInstrumentSelected(it)
                                    pairsExpanded = false
                                }
                            )
                        }

                        // Binance quick trading guide shown when Crypto category or asset is active
                        if (selectedCategory == InstrumentCategory.CRYPTO ||
                            selectedInstrument.category == InstrumentCategory.CRYPTO
                        ) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { binanceGuideExpanded = !binanceGuideExpanded },
                                shape = RoundedCornerShape(12.dp),
                                color = ObsidianBg,
                                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.5f))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.Info,
                                                contentDescription = null,
                                                tint = GoldAccent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "كيف تتداول على بينانس؟",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = GoldAccent,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Icon(
                                            imageVector = if (binanceGuideExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                            tint = GoldAccent
                                        )
                                    }
                                    AnimatedVisibility(visible = binanceGuideExpanded) {
                                        Text(
                                            text = "1) اختر نوع الأمر (Limit أو Market) حسب إشارة الدخول.\n2) ضع وقف الخسارة (SL) وجني الأرباح (TP) فوراً في خانات TP/SL.\n3) التزم بحجم المخاطرة الموصى به ولا تتجاوز 1%-2% من المحفظة.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                            modifier = Modifier.padding(top = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // All 12 Timeframes Strip
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = CardDark,
                    border = BorderStroke(1.2.dp, BorderSubtle)
                ) {
                    Column(modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp)) {
                        Text(
                            text = "جميع الفريمات الزمنية",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(Timeframe.entries) { tf ->
                                val isSelected = tf == selectedTimeframe
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 50.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { viewModel.onTimeframeSelected(tf) }
                                        .testTag("timeframe_${tf.shortLabel}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) EmeraldTealSoft else ObsidianBg,
                                    border = BorderStroke(
                                        1.2.dp,
                                        if (isSelected) EmeraldTeal else BorderSubtle
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = tf.shortLabel,
                                            style = NumericTextStyle.copy(
                                                fontSize = 14.5.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (isSelected) EmeraldTeal else TextPrimary
                                        )
                                        Text(
                                            text = tf.arabicLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSelected) EmeraldTeal else TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Manual Price Entry Card when in MANUAL_PRICE mode
            if (inputMode == SignalInputMode.MANUAL_PRICE) {
                item {
                    ManualPriceEntryCard(
                        symbol = selectedInstrument.symbol,
                        manualPrice = manualPrice,
                        manualHigh = manualHigh,
                        manualLow = manualLow,
                        manualPrevClose = manualPrevClose,
                        onPriceChange = viewModel::onManualPriceChanged,
                        onHighChange = viewModel::onManualHighChanged,
                        onLowChange = viewModel::onManualLowChanged,
                        onPrevCloseChange = viewModel::onManualPrevCloseChanged,
                        onAnalyzeClick = viewModel::analyzeManualPrice
                    )
                }
            }

            // Telegram send feedback banner if present
            if (telegramFeedback != null) {
                item {
                    val isOk = telegramFeedback!!.contains("نجاح")
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isOk) BullishContainer else BearishContainer,
                        border = BorderStroke(1.2.dp, if (isOk) BullishGreen else BearishRed)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = telegramFeedback.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = viewModel::clearTelegramFeedback) {
                                Text("إغلاق", color = EmeraldTeal)
                            }
                        }
                    }
                }
            }

            // Signal Output Section
            when (val state = signalState) {
                SignalUiState.Loading -> {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            color = CardDark,
                            border = BorderStroke(1.2.dp, BorderSubtle)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 40.dp, horizontal = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(
                                    color = EmeraldTeal,
                                    modifier = Modifier.size(46.dp)
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = "جاري جلب بيانات ${selectedInstrument.symbol} (${selectedTimeframe.shortLabel}) وحساب المؤشرات...",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = TextPrimary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                is SignalUiState.Error -> {
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("signal_error_card"),
                            shape = RoundedCornerShape(20.dp),
                            color = BearishContainer,
                            border = BorderStroke(1.2.dp, BearishRed)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = "خطأ",
                                    tint = BearishRed,
                                    modifier = Modifier.size(38.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = TextPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = {
                                            if (inputMode == SignalInputMode.LIVE_MARKET) {
                                                viewModel.refreshSignal(bypassNewsShield = true)
                                            } else {
                                                viewModel.analyzeManualPrice()
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("retry_signal_button")
                                    ) {
                                        val label = if (newsShieldState.status == NewsShieldStatus.LOCKED_IMMINENT) {
                                            "توليد رغم الأخبار"
                                        } else {
                                            "إعادة المحاولة"
                                        }
                                        Text(label, color = ObsidianBg, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = onNavigateToSettings,
                                        border = BorderStroke(1.2.dp, BorderSubtle),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("الإعدادات", color = TextPrimary)
                                    }
                                }
                            }
                        }
                    }
                }

                is SignalUiState.Success -> {
                    item {
                        SignalHeroCard(
                            signal = state.signal,
                            candleCountdownText = candleCountdownText,
                            lastTickText = lastTickClockText,
                            autoStreamEnabled = autoStreamEnabled,
                            onToggleAutoStream = viewModel::toggleAutoStream,
                            priceAccuracyStatus = priceAccuracyStatus,
                            onRefresh = {
                                if (inputMode == SignalInputMode.LIVE_MARKET) {
                                    viewModel.refreshSignal(bypassNewsShield = true)
                                } else {
                                    viewModel.analyzeManualPrice()
                                }
                            },
                            onGenerateSignal = {
                                if (inputMode == SignalInputMode.LIVE_MARKET) {
                                    viewModel.refreshSignal(bypassNewsShield = true)
                                } else {
                                    viewModel.analyzeManualPrice()
                                }
                            }
                        )
                    }

                    // Live Filter Board (لوحة الفلاتر الحية • 8 حراس) directly on Main Screen
                    item {
                        com.example.ui.components.LiveEightGatekeepersBoard(
                            filters = state.signal.safetyFilters,
                            passedCount = state.signal.safetyPassedCount,
                            isWeekendClosed = state.signal.isWeekendClosed,
                            gatekeeperStatus = state.signal.gatekeeperStatus,
                            modifier = Modifier.testTag("main_live_filter_board")
                        )
                    }

                    // 4 Institutional Confidence Boosters (up to 98%)
                    item {
                        ConfidenceBoostersBreakdownCard(
                            breakdown = state.signal.confidenceBreakdown
                        )
                    }

                    // 10-Agent Hive Mind Consensus (Sole Source of Truth)
                    val hiveReportToDisplay = centralSnapshot?.hiveMindReport ?: state.signal.hiveMind
                    hiveReportToDisplay?.let { hiveReport ->
                        item {
                            HiveMindCommandCard(
                                report = hiveReport,
                                onRefreshClick = {
                                    if (inputMode == SignalInputMode.LIVE_MARKET) {
                                        viewModel.refreshSignal(bypassNewsShield = true)
                                    } else {
                                        viewModel.analyzeManualPrice()
                                    }
                                }
                            )
                        }
                    }

                    // Inside Candle Analysis & Candle Control Gate (> 80)
                    val insideCandleToDisplay = centralSnapshot?.insideCandleAnalysis ?: state.signal.insideCandle
                    insideCandleToDisplay?.let { insideCandle ->
                        item {
                            InsideCandleAnalysisCard(analysis = insideCandle)
                        }
                    }

                    // 6-Layer Central Engine Telemetry & Auto-Execution Backbone
                    centralSnapshot?.let { snapshot ->
                        item {
                            CentralEngineTelemetryCard(
                                snapshot = snapshot,
                                onToggleAutoExecute = viewModel::toggleCentralAutoExecution,
                                onRunCycleNow = {
                                    if (inputMode == SignalInputMode.LIVE_MARKET) {
                                        viewModel.refreshSignal(bypassNewsShield = true)
                                    } else {
                                        viewModel.analyzeManualPrice()
                                    }
                                }
                            )
                        }
                    }

                    item {
                        ExecutionDeskCard(
                            signal = state.signal,
                            recommendedLotSize = state.recommendedLotSize,
                            mt5Input = mt5SyncInput,
                            sendingTelegram = sendingTelegram,
                            onMt5InputChanged = viewModel::onMt5SyncInputChanged,
                            onMt5SyncApply = { viewModel.applyMt5SyncPrice() },
                            onOpenManualSyncModal = { showManualSyncDialog = true },
                            onSendToTelegram = viewModel::sendCurrentSignalToTelegram,
                            priceAccuracyStatus = priceAccuracyStatus
                        )
                    }

                    if (!state.signal.isBlockedByGatekeepers) {
                        if (indicatorDisplayMode == IndicatorDisplayMode.RSI_ONLY) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = CardDark,
                                    border = BorderStroke(1.2.dp, EmeraldTeal.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("signal_rsi_only_card")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "وضع القائد: RSI (14) فقط",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = EmeraldTeal,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "قيمة RSI الحالية: ${String.format(java.util.Locale.US, "%.1f", state.signal.indicators.rsi14)} • قل «رجع كل المؤشرات» لاستعادة البقية",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { viewModel.setIndicatorDisplayMode(IndicatorDisplayMode.ALL) },
                                            border = BorderStroke(1.dp, EmeraldTeal),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("استعادة الكل", color = EmeraldTeal)
                                        }
                                    }
                                }
                            }
                        } else {
                            // COMPACT Side-by-Side ADX & Fear & Greed Gauges per user request!
                            item {
                                CompactDualGaugesRow(
                                    adxValue = state.signal.indicators.adx14,
                                    adxLabel = state.signal.indicators.adxLabelArabic,
                                    fearGreedScore = state.signal.indicators.fearGreedScore,
                                    fearGreedLabel = state.signal.indicators.fearGreedLabelArabic
                                )
                            }
                        }

                        // 3 Deep Market Power Features (Pulse Meter, Multi-Dim Prediction, Kinetic Memory)
                        if (multiDimPrediction != null || kineticMatch != null || smartMoneyPulse != null) {
                            item {
                                DeepMarketPowerSection(
                                    prediction = multiDimPrediction,
                                    kineticMatch = kineticMatch,
                                    pulse = smartMoneyPulse,
                                    storedPatternCount = sciFiPersisted.kineticPatterns.size
                                )
                            }
                        }
                    }

                    // Compact 1-Row Jump Pills to Standalone Dedicated Screens (NO stacked charts/indicators here)
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(onClick = onNavigateToLiveChart)
                                    .testTag("live_chart_quick_banner"),
                                shape = RoundedCornerShape(14.dp),
                                color = CardDark,
                                border = BorderStroke(1.2.dp, EmeraldTeal.copy(alpha = 0.6f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.CandlestickChart,
                                            contentDescription = null,
                                            tint = EmeraldTeal,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "الشارت الحي والمؤشرات الفنية",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "فتح الشاشة ←",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldTeal,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            val passed = state.signal.safetyPassedCount
                            val total = state.signal.safetyFilters.size.coerceAtLeast(5)
                            val badgeColor = when {
                                state.signal.isBlockedByGatekeepers -> BearishRed
                                passed >= total -> BullishGreen
                                else -> GoldAccent
                            }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(onClick = onNavigateToSafetyFilters)
                                    .testTag("safety_filters_quick_banner"),
                                shape = RoundedCornerShape(14.dp),
                                color = CardDark,
                                border = BorderStroke(1.2.dp, badgeColor.copy(alpha = 0.6f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.VerifiedUser,
                                            contentDescription = null,
                                            tint = badgeColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "لوحة الفلاتر الحية — $total فلاتر ($passed / $total)",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "عرض التفاصيل ←",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = badgeColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    if (!state.signal.isBlockedByGatekeepers) {
                        item {
                            ExecutionTipsAndProximitySection(signal = state.signal)
                        }
                    }
                }
            }
        }
    }

    if (showManualSyncDialog) {
        val currentHint = (signalState as? SignalUiState.Success)?.let {
            formatPrice(it.signal.currentPrice, it.signal.instrument.decimals)
        }.orEmpty()
        ManualSyncModalDialog(
            currentPriceHint = currentHint,
            onDismiss = { showManualSyncDialog = false },
            onConfirmSync = { typed ->
                viewModel.applyMt5SyncPrice(typed)
                showManualSyncDialog = false
            }
        )
    }

    if (showSessionsDialog) {
        val (utcHour, sessions) = viewModel.getCurrentTradingSessions()
        val candles = (signalState as? SignalUiState.Success)?.candles.orEmpty()
        SessionsClockDialog(
            utcHour = utcHour,
            sessions = sessions,
            hourlyProfile = viewModel.getHourlyVolatilityProfile(candles),
            onDismiss = { showSessionsDialog = false }
        )
    }
}

@Composable
private fun ProToolQuickChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = CardDark,
        border = BorderStroke(1.2.dp, BorderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = EmeraldTeal,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ManualPriceEntryCard(
    symbol: String,
    manualPrice: String,
    manualHigh: String,
    manualLow: String,
    manualPrevClose: String,
    onPriceChange: (String) -> Unit,
    onHighChange: (String) -> Unit,
    onLowChange: (String) -> Unit,
    onPrevCloseChange: (String) -> Unit,
    onAnalyzeClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("manual_price_card"),
        shape = RoundedCornerShape(20.dp),
        color = CardDark,
        border = BorderStroke(1.2.dp, EmeraldTeal.copy(alpha = 0.65f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Calculate,
                    contentDescription = null,
                    tint = EmeraldTeal,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "تحليل السعر اليدوي ($symbol)",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "اكتب السعر الذي تراه على منصتك وسيتم حساب الإشارة ونقاط الدخول والهدف ووقف الخسارة فوراً.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = manualPrice,
                onValueChange = onPriceChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_price_input"),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                label = { Text("السعر الحالي (مطلوب)") },
                placeholder = { Text("مثال: 3874.06") },
                textStyle = NumericTextStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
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

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = manualHigh,
                    onValueChange = onHighChange,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("manual_high_input"),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    label = { Text("أعلى قمة") },
                    placeholder = { Text("اختياري") },
                    textStyle = NumericTextStyle.copy(fontSize = 14.sp),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldTeal,
                        unfocusedBorderColor = BorderSubtle,
                        focusedContainerColor = ObsidianBg,
                        unfocusedContainerColor = ObsidianBg,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                OutlinedTextField(
                    value = manualLow,
                    onValueChange = onLowChange,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("manual_low_input"),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    label = { Text("أدنى قاع") },
                    placeholder = { Text("اختياري") },
                    textStyle = NumericTextStyle.copy(fontSize = 14.sp),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldTeal,
                        unfocusedBorderColor = BorderSubtle,
                        focusedContainerColor = ObsidianBg,
                        unfocusedContainerColor = ObsidianBg,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                OutlinedTextField(
                    value = manualPrevClose,
                    onValueChange = onPrevCloseChange,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("manual_prev_close_input"),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    label = { Text("إغلاق سابق") },
                    placeholder = { Text("اختياري") },
                    textStyle = NumericTextStyle.copy(fontSize = 14.sp),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldTeal,
                        unfocusedBorderColor = BorderSubtle,
                        focusedContainerColor = ObsidianBg,
                        unfocusedContainerColor = ObsidianBg,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = onAnalyzeClick,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("analyze_manual_price_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = ObsidianBg
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "تحليل السعر الآن",
                    style = MaterialTheme.typography.titleSmall,
                    color = ObsidianBg,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun PairSelectionGrid(
    instruments: List<TradingInstrument>,
    selectedSymbol: String,
    onSelect: (TradingInstrument) -> Unit
) {
    if (instruments.isEmpty()) {
        Text(
            text = "لا توجد أزواج مطابقة لبحثك.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            modifier = Modifier.padding(vertical = 12.dp)
        )
        return
    }

    val rows = instruments.chunked(2)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { item ->
                    val isSelected = item.symbol == selectedSymbol
                    val isMetal = item.category == InstrumentCategory.METALS
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(item) }
                            .testTag("pair_chip_${item.symbol}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) EmeraldTealSoft else ObsidianBg,
                        border = BorderStroke(
                            1.3.dp,
                            when {
                                isSelected -> EmeraldTeal
                                isMetal -> GoldAccent.copy(alpha = 0.6f)
                                else -> BorderSubtle
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = item.symbol,
                                style = NumericTextStyle.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = when {
                                    isSelected -> EmeraldTeal
                                    isMetal -> GoldAccent
                                    else -> TextPrimary
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.arabicName,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
