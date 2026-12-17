package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicNone
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.PRICE_MISMATCH_WARNING_ARABIC
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.audio.BeastVoiceCommand
import com.example.data.audio.BeastVoiceRecognizerController
import com.example.data.audio.CommandCenterAudioEngine
import com.example.data.audio.STARK_DESK_GREETING_ARABIC
import com.example.data.audio.buildBeastDetailedWhyExplanation
import com.example.data.audio.buildBeastVoiceSignalSummary
import com.example.data.audio.parseBeastVoiceCommand
import com.example.model.InstrumentCatalog
import com.example.model.SafetyFilterResult
import com.example.model.SignalDirection
import com.example.model.Timeframe
import com.example.model.formatPrice
import com.example.ui.components.AirplaneFlyoverEffect
import com.example.ui.components.DeepMarketPowerSection
import com.example.ui.components.HolographicCentralReactorDial
import com.example.ui.components.HolographicGlassPanel
import com.example.ui.components.MiniCandlestickChart
import com.example.ui.components.TradeSimulatorCard
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.CardElevated
import com.example.ui.theme.EmeraldTeal
import com.example.ui.theme.EmeraldTealSoft
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.HoloBlue
import com.example.ui.theme.HudTagTextStyle
import com.example.ui.theme.NeutralAmber
import com.example.ui.theme.NumericTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.SciFiViewModel
import com.example.ui.viewmodel.SignalEngineViewModel
import com.example.ui.viewmodel.SignalUiState
import kotlinx.coroutines.launch

private val StarkDeskPairs = listOf(
    "XAU/USD", "EUR/USD", "GBP/USD", "USD/JPY", "BTC/USD", "XAG/USD"
)

private val StarkDeskTimeframes = listOf(
    Timeframe.M5, Timeframe.M15, Timeframe.M30, Timeframe.H1, Timeframe.H4, Timeframe.D1
)

private val VoiceExamplePhrases = listOf(
    "اعطيني تحليل الذهب 15 دقيقة",
    "تحليل اليورو 5 دقائق",
    "تحليل الباوند ساعة",
    "افتح الإعدادات"
)

@Composable
fun HolographicDeskScreen(
    signalViewModel: SignalEngineViewModel,
    sciFiViewModel: SciFiViewModel,
    audioEngine: CommandCenterAudioEngine?,
    onNavigateRoute: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val selectedInstrument by signalViewModel.selectedInstrument.collectAsStateWithLifecycle()
    val selectedTimeframe by signalViewModel.selectedTimeframe.collectAsStateWithLifecycle()
    val signalState by signalViewModel.signalState.collectAsStateWithLifecycle()
    val mt5SyncInput by signalViewModel.mt5SyncInput.collectAsStateWithLifecycle()
    val priceAccuracyStatus by signalViewModel.priceAccuracyStatus.collectAsStateWithLifecycle()
    val simulatedTrade by signalViewModel.simulatedTrade.collectAsStateWithLifecycle()
    val isSoundEnabled by signalViewModel.isSoundEnabled.collectAsStateWithLifecycle()
    val sciFiPersisted by sciFiViewModel.persistedState.collectAsStateWithLifecycle()
    val multiDimPrediction by sciFiViewModel.multiDimPrediction.collectAsStateWithLifecycle()
    val kineticMatch by sciFiViewModel.kineticMemoryMatch.collectAsStateWithLifecycle()
    val smartMoneyPulse by sciFiViewModel.smartMoneyPulse.collectAsStateWithLifecycle()

    var selectedFilterNode by remember { mutableStateOf<SafetyFilterResult?>(null) }
    var isListening by remember { mutableStateOf(false) }
    var handsFreeArmed by remember { mutableStateOf(false) }
    var lastTranscript by remember { mutableStateOf("") }
    var deskVoiceStatus by remember { mutableStateOf(STARK_DESK_GREETING_ARABIC) }
    var micNotice by remember { mutableStateOf<String?>(null) }
    var pendingVoiceSummary by remember { mutableStateOf(false) }
    var airplaneTrigger by remember { mutableIntStateOf(1) }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    fun speakHud(text: String) {
        deskVoiceStatus = text
        if (isSoundEnabled) {
            audioEngine?.speakArabic(text)
        }
    }

    fun handleVoiceCommand(cmd: BeastVoiceCommand) {
        when (cmd) {
            is BeastVoiceCommand.AnalyzePair -> {
                val sym = cmd.symbol ?: selectedInstrument.symbol
                val tf = cmd.timeframe ?: selectedTimeframe
                val arabicName = InstrumentCatalog.findBySymbol(sym).arabicName.substringBefore('/').trim()
                speakHud("تم استلام الأمر: جاري تحليل $arabicName على فريم ${tf.arabicLabel}...")
                pendingVoiceSummary = true
                signalViewModel.analyzeByVoice(sym, tf)
            }
            BeastVoiceCommand.OpenSettings -> {
                speakHud("جاري فتح شاشة الإعدادات")
                onNavigateRoute("settings")
            }
            BeastVoiceCommand.OpenScanner -> {
                speakHud("جاري فتح محرك الإشارات")
                onNavigateRoute("signal_engine")
            }
            BeastVoiceCommand.OpenNews -> {
                speakHud("جاري فتح رادار الأخبار")
                onNavigateRoute("news_impact")
            }
            BeastVoiceCommand.OpenCurrencyStrength -> {
                speakHud("جاري فتح قوة العملات")
                onNavigateRoute("currency_strength")
            }
            BeastVoiceCommand.OpenSafetyFilters -> {
                speakHud("جاري فتح فلاتر الأمان السبعة")
                onNavigateRoute("safety_filters")
            }
            BeastVoiceCommand.OpenLiveChart -> {
                speakHud("جاري فتح الشارت والمؤشرات")
                onNavigateRoute("live_chart")
            }
            BeastVoiceCommand.OpenThroneRoom -> {
                speakHud("جاري الانتقال إلى قاعة العرش")
                onNavigateRoute("throne_room")
            }
            BeastVoiceCommand.OpenSciFiHub -> {
                speakHud("جاري فتح غرفة المستقبل")
                onNavigateRoute("scifi_hub")
            }
            BeastVoiceCommand.OpenHolographicDesk -> {
                speakHud("مكتب ستارك الهولوغرافي نشط بالفعل")
            }
            BeastVoiceCommand.ExplainWhy -> {
                val sig = (signalState as? SignalUiState.Success)?.signal
                if (sig != null) {
                    speakHud(buildBeastDetailedWhyExplanation(sig))
                }
            }
            BeastVoiceCommand.SimulateTrade -> {
                if (signalState is SignalUiState.Success) {
                    signalViewModel.openSimulatedTrade()
                    speakHud("تم فتح صفقة محاكاة افتراضية على المكتب الهولوغرافي")
                }
            }
            BeastVoiceCommand.ScrollDown -> {
                speakHud("تم التمرير للأسفل")
                coroutineScope.launch { listState.animateScrollBy(520f) }
            }
            BeastVoiceCommand.ScrollUp -> {
                speakHud("تم التمرير للأعلى")
                coroutineScope.launch { listState.animateScrollBy(-520f) }
            }
        }
    }

    val voiceController = remember(context) {
        BeastVoiceRecognizerController(
            context = context,
            onCommandRecognized = { cmd, raw ->
                lastTranscript = raw
                handleVoiceCommand(cmd)
            },
            onTranscriptUpdate = { txt ->
                lastTranscript = txt
            },
            onListeningChanged = { listening ->
                isListening = listening
            },
            onAvailabilityError = { err ->
                micNotice = err
            }
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            micNotice = null
            voiceController.startContinuousListening()
        } else {
            micNotice = "امنح صلاحية الميكروفون للتحدث مع مكتب ستارك بدون أي أزرار."
        }
    }

    fun activateVoiceDesk() {
        handsFreeArmed = true
        if (hasMicPermission) {
            if (!isListening) {
                voiceController.startContinuousListening()
            }
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Auto-start listening if permission already granted, and greet once
    LaunchedEffect(Unit) {
        airplaneTrigger++
        if (isSoundEnabled) {
            audioEngine?.startAmbientHum()
            audioEngine?.speakArabic(STARK_DESK_GREETING_ARABIC)
        }
        if (hasMicPermission) {
            handsFreeArmed = true
            voiceController.startContinuousListening()
        }
    }

    // Speak signal result automatically after voice-triggered analysis completes (blocked if mismatch > 0.1%)
    LaunchedEffect(signalState, priceAccuracyStatus) {
        val ok = signalState as? SignalUiState.Success ?: return@LaunchedEffect
        if (pendingVoiceSummary) {
            pendingVoiceSummary = false
            if (priceAccuracyStatus?.isBlocked == true) {
                speakHud(PRICE_MISMATCH_WARNING_ARABIC)
            } else {
                speakHud(buildBeastVoiceSignalSummary(ok.signal))
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            voiceController.release()
            audioEngine?.stopAmbientHum()
        }
    }

    val successState = signalState as? SignalUiState.Success
    val activeSignal = successState?.signal
    val activeCandles = successState?.candles.orEmpty()
    val isLoading = signalState is SignalUiState.Loading
    val isPriceBlocked = priceAccuracyStatus?.isBlocked == true

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(hasMicPermission, isListening) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.any { it.changedToUpIgnoreConsumed() }) {
                            if (!handsFreeArmed || !isListening) {
                                activateVoiceDesk()
                            }
                        }
                    }
                }
            }
            .testTag("holographic_desk_screen")
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Airplane flyover effect preserved at top of HUD
            item {
                Box(modifier = Modifier.fillMaxWidth()) {
                    AirplaneFlyoverEffect(
                        trigger = airplaneTrigger,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    )
                }
            }

            // 1. JARVIS / BEAST Hands-Free Voice Telemetry Header
            item {
                HolographicGlassPanel(
                    borderColor = if (isListening) BullishGreen else BorderGlow,
                    phaseOffsetMs = 0,
                    modifier = Modifier.testTag("stark_voice_hud_panel")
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
                            Surface(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        if (isListening) voiceController.stopListening() else activateVoiceDesk()
                                    }
                                    .testTag("stark_mic_toggle"),
                                shape = CircleShape,
                                color = if (isListening) BullishGreen.copy(alpha = 0.22f) else EmeraldTealSoft,
                                border = BorderStroke(
                                    1.4.dp,
                                    if (isListening) BullishGreen else BorderGlow
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isListening) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                                        contentDescription = "تفعيل الميكروفون الهولوغرافي",
                                        tint = if (isListening) BullishGreen else EmeraldTeal,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "STARK HOLOGRAPHIC DESK • BEAST VOICE",
                                    style = HudTagTextStyle.copy(fontSize = 11.sp),
                                    color = EmeraldTeal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isListening) "الاستماع المستمر نشط — تحدث الآن" else "اضغط في أي مكان لتفعيل التحكم الصوتي",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                pendingVoiceSummary = true
                                signalViewModel.refreshSignal(bypassNewsShield = true)
                            },
                            border = BorderStroke(1.dp, BorderGlow.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("stark_scan_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = EmeraldTeal, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("مسح", color = EmeraldTeal)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianBg.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, HoloBlue.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = EmeraldTeal, modifier = Modifier.size(16.dp))
                                Text(
                                    text = deskVoiceStatus,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                            }
                            if (lastTranscript.isNotBlank()) {
                                Text(
                                    text = "آخر أمر صوتي: \"$lastTranscript\"",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldAccent
                                )
                            }
                            if (!micNotice.isNullOrBlank()) {
                                Text(
                                    text = micNotice!!,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeutralAmber
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Voice command quick-trigger HUD chips (for silent/emulator testing as well as guidance)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VoiceExamplePhrases.forEach { phrase ->
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 42.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        lastTranscript = phrase
                                        parseBeastVoiceCommand(phrase)?.let(::handleVoiceCommand)
                                    },
                                shape = RoundedCornerShape(50),
                                color = CardElevated.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, EmeraldTeal.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.MicNone, contentDescription = null, tint = EmeraldTeal, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = "\"$phrase\"",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Quick Pair & Timeframe Holographic Selectors
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StarkDeskPairs.forEach { sym ->
                            val selected = selectedInstrument.symbol == sym
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { signalViewModel.selectPairBySymbol(sym) }
                                    .testTag("desk_pair_$sym"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) EmeraldTealSoft else CardElevated.copy(alpha = 0.55f),
                                border = BorderStroke(1.2.dp, if (selected) BorderGlow else HoloBlue.copy(alpha = 0.35f))
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = sym,
                                        style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                        color = if (selected) EmeraldTeal else TextPrimary
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StarkDeskTimeframes.forEach { tf ->
                            val selected = selectedTimeframe == tf
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { signalViewModel.onTimeframeSelected(tf) }
                                    .testTag("desk_tf_${tf.shortLabel}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) EmeraldTealSoft else ObsidianBg.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, if (selected) BorderGlow else HoloBlue.copy(alpha = 0.35f))
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = tf.arabicLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) EmeraldTeal else TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Centerpiece Iron Man Floating Holographic Circle + 7 Orbital Filter Nodes + Live Source & Price Sync
            item {
                HolographicGlassPanel(
                    borderColor = if (isPriceBlocked) BearishRed else BorderGlow,
                    floatAmplitudeDp = 3.2f,
                    phaseOffsetMs = 200
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ARC REACTOR SIGNAL CORE",
                            style = HudTagTextStyle.copy(fontSize = 11.sp),
                            color = if (isPriceBlocked) BearishRed else EmeraldTeal
                        )
                        Text(
                            text = if (isPriceBlocked) "إشارة محجوبة (فرق السعر > 0.1%)" else "${activeSignal?.safetyPassedCount ?: 0}/7 فلاتر أمان",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isPriceBlocked) BearishRed else BullishGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (activeSignal != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = EmeraldTealSoft,
                                border = BorderStroke(1.dp, EmeraldTeal),
                                modifier = Modifier.testTag("stark_source_badge")
                            ) {
                                Text(
                                    text = activeSignal.sourceBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldTeal,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = "${activeSignal.instrument.symbol}: ${formatPrice(activeSignal.currentPrice, activeSignal.instrument.decimals)}",
                                style = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                color = GoldAccent
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (isPriceBlocked && priceAccuracyStatus != null) {
                        val acc = priceAccuracyStatus!!
                        val decimals = activeSignal?.instrument?.decimals ?: selectedInstrument.decimals
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("stark_price_mismatch_warning"),
                            shape = RoundedCornerShape(16.dp),
                            color = BearishRed.copy(alpha = 0.16f),
                            border = BorderStroke(1.6.dp, BearishRed)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = acc.warningMessage ?: PRICE_MISMATCH_WARNING_ARABIC,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = BearishRed,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "سعر التطبيق: ${formatPrice(acc.appPrice, decimals)}  •  سعر البروكر/MT5: ${
                                        acc.brokerPrice?.let { formatPrice(it, decimals) } ?: "-"
                                    }  •  الفرق: ${String.format(java.util.Locale.US, "%.2f%%", acc.diffPercent)}",
                                    style = NumericTextStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                                    color = TextPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "تم إخفاء الإشارة مؤقتاً لحماية حسابك (الحد المسموح 0.1%). أدخل سعر MT5 واضغط مزامنة السعر:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        HolographicCentralReactorDial(
                            signal = activeSignal,
                            isLoading = isLoading,
                            selectedFilterId = selectedFilterNode?.id,
                            onSelectFilterNode = { node ->
                                selectedFilterNode = node
                                val statusText = if (node.passed) "ناجح" else "تحذير"
                                speakHud("فلتر ${node.id}: ${node.nameArabic}، الحالة $statusText. ${node.detailArabic}")
                            }
                        )

                        // Inspected Orbital Filter Node Hologram Pill
                        AnimatedVisibility(visible = selectedFilterNode != null) {
                            selectedFilterNode?.let { node ->
                                val fColor = if (node.passed) BullishGreen else BearishRed
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    color = fColor.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, fColor.copy(alpha = 0.7f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = fColor, modifier = Modifier.size(18.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "F${node.id} • ${node.nameArabic}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = fColor,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = node.detailArabic,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (activeSignal != null) {
                            val d = activeSignal.instrument.decimals
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HoloMetricCell(
                                    label = "سعر الدخول",
                                    value = formatPrice(activeSignal.entryPrice, d),
                                    color = EmeraldTeal,
                                    modifier = Modifier.weight(1f)
                                )
                                HoloMetricCell(
                                    label = "وقف الخسارة",
                                    value = formatPrice(activeSignal.stopLoss, d),
                                    color = BearishRed,
                                    modifier = Modifier.weight(1f)
                                )
                                HoloMetricCell(
                                    label = "الهدف",
                                    value = formatPrice(activeSignal.takeProfit, d),
                                    color = BullishGreen,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { speakHud(buildBeastVoiceSignalSummary(activeSignal)) },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal, contentColor = ObsidianBg),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("stark_speak_signal_button")
                                ) {
                                    Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("قراءة التحليل", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { signalViewModel.openSimulatedTrade() },
                                    border = BorderStroke(1.2.dp, GoldAccent),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("stark_simulate_trade_button")
                                ) {
                                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("محاكاة صفقة", color = GoldAccent, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Always-available MT5 Price Sync ("مزامنة السعر") right next to the signal
                    if (activeSignal != null) {
                        val d = activeSignal.instrument.decimals
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = mt5SyncInput,
                                onValueChange = signalViewModel::onMt5SyncInputChanged,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("stark_mt5_sync_input"),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                placeholder = {
                                    Text(
                                        text = "سعر MT5 (مثال: ${formatPrice(activeSignal.currentPrice, d)})",
                                        style = NumericTextStyle.copy(fontSize = 12.5.sp),
                                        color = TextMuted
                                    )
                                },
                                textStyle = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = if (isPriceBlocked) BearishRed else EmeraldTeal,
                                    unfocusedBorderColor = HoloBlue.copy(alpha = 0.5f),
                                    focusedContainerColor = ObsidianBg.copy(alpha = 0.85f),
                                    unfocusedContainerColor = ObsidianBg.copy(alpha = 0.85f),
                                    focusedTextColor = GoldAccent,
                                    unfocusedTextColor = GoldAccent
                                )
                            )
                            Button(
                                onClick = { signalViewModel.applyMt5SyncPrice() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isPriceBlocked) BearishRed else EmeraldTeal,
                                    contentColor = ObsidianBg
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .heightIn(min = 52.dp)
                                    .testTag("stark_mt5_sync_button")
                            ) {
                                Text("مزامنة السعر", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 4. Trade Simulator if active
            if (simulatedTrade != null) {
                item {
                    TradeSimulatorCard(
                        simulatedTrade = simulatedTrade,
                        hasActiveSignal = activeSignal != null,
                        onSimulateTrade = { signalViewModel.openSimulatedTrade() },
                        onRefreshTick = { signalViewModel.refreshSimulatedTradeTick() },
                        onCloseTrade = { signalViewModel.closeSimulatedTrade() }
                    )
                }
            }

            // 5. Floating Holographic Chart Sub-Screen
            if (activeSignal != null && activeCandles.isNotEmpty()) {
                item {
                    HolographicGlassPanel(
                        borderColor = HoloBlue,
                        floatAmplitudeDp = 2.4f,
                        phaseOffsetMs = 450
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "HOLOGRAPHIC PROJECTION • ${activeSignal.instrument.symbol}",
                                style = HudTagTextStyle.copy(fontSize = 11.sp),
                                color = HoloBlue
                            )
                            Text(
                                text = formatPrice(activeSignal.currentPrice, activeSignal.instrument.decimals),
                                style = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                color = EmeraldTeal
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        MiniCandlestickChart(
                            candles = activeCandles,
                            signal = activeSignal,
                            chartHeight = 200.dp
                        )
                    }
                }
            }

            // 6. Floating Deep Market Power Screens (Multi-Dim ETA, Kinetic Memory, Smart Money Pulse)
            item {
                HolographicGlassPanel(
                    borderColor = EmeraldTeal,
                    floatAmplitudeDp = 2.2f,
                    phaseOffsetMs = 700
                ) {
                    Text(
                        text = "DEEP MARKET POWER MODULES",
                        style = HudTagTextStyle.copy(fontSize = 11.sp),
                        color = EmeraldTeal
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    DeepMarketPowerSection(
                        prediction = multiDimPrediction,
                        kineticMatch = kineticMatch,
                        pulse = smartMoneyPulse,
                        storedPatternCount = sciFiPersisted.kineticPatterns.size
                    )
                }
            }

            // 7. Quick Holographic Module Navigation Deck
            item {
                HolographicGlassPanel(
                    borderColor = HoloBlue,
                    floatAmplitudeDp = 1.8f,
                    phaseOffsetMs = 950
                ) {
                    Text(
                        text = "COMMAND MODULES • وحدات النظام",
                        style = HudTagTextStyle.copy(fontSize = 11.sp),
                        color = HoloBlue
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HoloModuleShortcut(
                            title = "قاعة العرش",
                            icon = Icons.Rounded.WorkspacePremium,
                            accent = GoldAccent,
                            onClick = { onNavigateRoute("throne_room") },
                            modifier = Modifier.weight(1f)
                        )
                        HoloModuleShortcut(
                            title = "المساعد بيست",
                            icon = Icons.Rounded.Psychology,
                            accent = EmeraldTeal,
                            onClick = { onNavigateRoute("ai_command_center") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HoloModuleShortcut(
                            title = "الدردشة الذكية",
                            icon = Icons.Rounded.Forum,
                            accent = EmeraldTeal,
                            onClick = { onNavigateRoute("chat") },
                            modifier = Modifier.weight(1f)
                        )
                        HoloModuleShortcut(
                            title = "غرفة المستقبل",
                            icon = Icons.Rounded.Hub,
                            accent = HoloBlue,
                            onClick = { onNavigateRoute("scifi_hub") },
                            modifier = Modifier.weight(1f)
                        )
                        HoloModuleShortcut(
                            title = "الإعدادات",
                            icon = Icons.Rounded.Settings,
                            accent = TextSecondary,
                            onClick = { onNavigateRoute("settings") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun HoloMetricCell(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = ObsidianBg.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1
            )
            Text(
                text = value,
                style = NumericTextStyle.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HoloModuleShortcut(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = ObsidianBg.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
