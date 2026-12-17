package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicNone
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.audio.BEAST_GREETING_ARABIC
import com.example.data.audio.CommandCenterAudioEngine
import com.example.data.audio.buildBeastDetailedWhyExplanation
import com.example.data.audio.buildBeastVoiceSignalSummary
import com.example.ui.components.GlobalBeastAgentHandle
import com.example.ui.components.GlobalBeastUiState
import com.example.model.GatekeeperStatus
import com.example.model.SignalDirection
import com.example.model.SignalResult
import com.example.model.Timeframe
import com.example.model.formatPrice
import com.example.ui.components.AirplaneFlyoverEffect
import com.example.ui.components.DeepMarketPowerSection
import com.example.ui.components.GatekeeperBlockedNoticeCard
import com.example.ui.components.GlowingConfidenceMeter
import com.example.ui.components.MatrixDigitalRainBackground
import com.example.ui.components.MediumRiskWarningBanner
import com.example.ui.components.SovereignBeastMindCard
import com.example.ui.components.TradeSimulatorCard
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
import com.example.model.MonitoredOpenTrade
import com.example.ui.viewmodel.SciFiViewModel
import com.example.ui.viewmodel.SignalEngineViewModel
import com.example.ui.viewmodel.SignalUiState
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private val QuickAssistantPairs = listOf(
    "XAU/USD", "XAG/USD", "EUR/USD", "GBP/USD", "USD/JPY", "BTC/USD"
)

private val QuickAssistantTimeframes = listOf(
    Timeframe.M1, Timeframe.M5, Timeframe.M15, Timeframe.H1, Timeframe.H4, Timeframe.D1
)

@Composable
fun AiCommandCenterScreen(
    viewModel: SignalEngineViewModel,
    modifier: Modifier = Modifier,
    audioEngine: CommandCenterAudioEngine? = null,
    sciFiViewModel: SciFiViewModel? = null,
    beastAgent: GlobalBeastAgentHandle? = null,
    scrollRequest: Pair<Int, Int> = 0 to 0,
    externalTerminalRunId: Int = 0
) {
    val listState = rememberLazyListState()

    val selectedInstrument by viewModel.selectedInstrument.collectAsStateWithLifecycle()
    val selectedTimeframe by viewModel.selectedTimeframe.collectAsStateWithLifecycle()
    val signalState by viewModel.signalState.collectAsStateWithLifecycle()
    val simulatedTrade by viewModel.simulatedTrade.collectAsStateWithLifecycle()
    val isSoundEnabled by viewModel.isSoundEnabled.collectAsStateWithLifecycle()
    val sciFiPersisted by sciFiViewModel?.persistedState?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(com.example.data.local.SciFiPersistedState()) }
    val nowMillis by sciFiViewModel?.nowMillis?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(System.currentTimeMillis()) }
    val multiDimPrediction by sciFiViewModel?.multiDimPrediction?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(null) }
    val kineticMatch by sciFiViewModel?.kineticMemoryMatch?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(null) }
    val smartMoneyPulse by sciFiViewModel?.smartMoneyPulse?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(null) }
    val selfAwareness by sciFiViewModel?.selfAwarenessProfile?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(com.example.domain.BeastSelfAwarenessProfile()) }
    val intuitionWarning by sciFiViewModel?.intuitionWarning?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(com.example.domain.IntuitionWarningState()) }
    val evolutionState by sciFiViewModel?.evolutionState?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(com.example.domain.EvolutionState()) }
    val nightVisionState by viewModel.nightVisionState.collectAsStateWithLifecycle()
    val subconsciousMemories by sciFiViewModel?.subconsciousMemories?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(emptyList()) }
    val subconsciousRecallReply by sciFiViewModel?.subconsciousRecallReply?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf("") }
    val isTimeLocked = sciFiPersisted.timeLockState.isLocked(nowMillis)

    var terminalRunId by remember { mutableIntStateOf(0) }
    var visibleSteps by remember { mutableIntStateOf(5) }
    var isThinking by remember { mutableStateOf(false) }
    var showSidePanelOverlay by remember { mutableStateOf(false) }
    var airplaneTrigger by remember { mutableIntStateOf(1) }

    val beastUi = beastAgent?.uiState ?: GlobalBeastUiState(replyBubble = BEAST_GREETING_ARABIC)
    val showDetailedWhy = beastAgent?.showDetailedWhy ?: false

    fun speakBeast(text: String) {
        if (beastAgent != null) {
            beastAgent.speakBeast(text)
        } else if (isSoundEnabled) {
            audioEngine?.speakArabic(text)
        }
    }

    fun speakSignalSummary(signal: SignalResult) {
        if (beastAgent != null) {
            beastAgent.speakSignalSummary(signal)
        } else {
            speakBeast(buildBeastVoiceSignalSummary(signal))
        }
    }

    fun triggerGenerateSignal(announce: Boolean = true) {
        if (isTimeLocked) {
            speakBeast("بيست يحميك: خذ استراحة، السوق لا يهرب")
            return
        }
        terminalRunId++
        beastAgent?.prepareVoiceSignalAnnouncement(announce)
        viewModel.refreshSignal(bypassNewsShield = true)
    }

    fun activateBeastHandsFree() {
        beastAgent?.activateHandsFree()
    }

    // Sync external Beast voice triggers into live thinking terminal animation
    LaunchedEffect(externalTerminalRunId) {
        if (externalTerminalRunId > 0) {
            terminalRunId++
        }
    }

    // Global Beast voice scroll requests
    LaunchedEffect(scrollRequest.first) {
        if (scrollRequest.first > 0) {
            listState.animateScrollBy(if (scrollRequest.second >= 0) 480f else -480f)
        }
    }

    // Greet user when AI Command Center opens + fetch fresh market signal
    LaunchedEffect(Unit) {
        speakBeast(BEAST_GREETING_ARABIC)
        if (signalState !is SignalUiState.Success) {
            viewModel.refreshSignal(bypassNewsShield = true)
        }
    }

    // Low cinematic drone hum in background (never release global Beast recognizer here)
    DisposableEffect(isSoundEnabled, audioEngine) {
        if (isSoundEnabled) {
            audioEngine?.startAmbientHum()
        } else {
            audioEngine?.stopAmbientHum()
        }
        onDispose {
            audioEngine?.stopAmbientHum()
        }
    }

    // Trigger live thinking steps whenever user presses Generate Signal
    LaunchedEffect(terminalRunId) {
        if (terminalRunId > 0) {
            isThinking = true
            visibleSteps = 1
            delay(260L)
            visibleSteps = 2
            delay(280L)
            visibleSteps = 3
            delay(300L)
            visibleSteps = 4
            delay(260L)
            visibleSteps = 5
            isThinking = false
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.any { it.changedToUpIgnoreConsumed() }) {
                            activateBeastHandsFree()
                        }
                    }
                }
            }
            .testTag("ai_command_center_screen")
    ) {
        val isWideLayout = maxWidth >= 760.dp

        // Subtle green Matrix digital rain background
        MatrixDigitalRainBackground(modifier = Modifier.fillMaxSize())

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1.35f)
                    .widthIn(max = 720.dp)
                    .fillMaxHeight(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Command Center BEAST Header + Hands-Free Voice Status + Pair/TF Controls
                item {
                    val activeSignal = (signalState as? SignalUiState.Success)?.signal
                    CommandCenterHeaderCard(
                        selectedSymbol = selectedInstrument.symbol,
                        selectedTimeframe = selectedTimeframe,
                        showGuideToggle = !isWideLayout,
                        isThinking = isThinking || signalState is SignalUiState.Loading,
                        hasSpeakableSignal = activeSignal != null,
                        isBeastListening = beastUi.isListening,
                        isAppSpeaking = beastUi.isAppSpeaking,
                        beastHandsFreeArmed = beastUi.handsFreeArmed,
                        beastReplyBubble = beastUi.replyBubble.ifBlank { BEAST_GREETING_ARABIC },
                        lastHeardTranscript = beastUi.lastHeardTranscript,
                        voiceAvailabilityMessage = beastUi.voiceAvailabilityMessage,
                        sentimentWarningMessage = beastUi.sentimentWarningMessage,
                        onDismissSentimentWarning = { beastAgent?.dismissSentimentWarning?.invoke() },
                        onTakeCareOfEverything = beastAgent?.runTakeCareOfEverything,
                        onActivateHandsFree = ::activateBeastHandsFree,
                        onSelectPair = { viewModel.selectPairBySymbol(it) },
                        onSelectTimeframe = { viewModel.onTimeframeSelected(it) },
                        onGenerateSignal = { triggerGenerateSignal(true) },
                        onSpeakCurrentSignal = { activeSignal?.let(::speakSignalSummary) },
                        onToggleGuidePanel = { showSidePanelOverlay = true },
                        onReplayAirplane = { airplaneTrigger++ }
                    )
                }

                // Sovereign Beast Mind Card (Self-Awareness, Night Vision, Intuition, Evolution, 30-day Subconscious)
                if (sciFiViewModel != null) {
                    item {
                        SovereignBeastMindCard(
                            selfAwareness = selfAwareness,
                            intuitionWarning = intuitionWarning,
                            evolutionState = evolutionState,
                            nightVisionState = nightVisionState,
                            subconsciousMemories = subconsciousMemories,
                            subconsciousRecallReply = subconsciousRecallReply,
                            onSearchSubconscious = { q ->
                                val reply = sciFiViewModel.searchSubconsciousMemory(q)
                                speakBeast(reply)
                            },
                            onToggleNightVisionOverride = { force ->
                                viewModel.setNightVisionOverride(force)
                                sciFiViewModel.setNightVisionOverride(force)
                            }
                        )
                    }
                }

                // Live Market Analysis Structured Card (التحليل الحي)
                item {
                    val successState = signalState as? SignalUiState.Success
                    if (successState != null) {
                        LiveMarketAnalysisCard(
                            signal = successState.signal
                        )
                    }
                }

                // 3 Deep Market Power Features inside BEAST Command Center (hidden when blocked by 8 Gatekeepers)
                val activeUnblockedSignal = (signalState as? SignalUiState.Success)?.signal?.takeIf { !it.isBlockedByGatekeepers }
                if (activeUnblockedSignal != null && (multiDimPrediction != null || kineticMatch != null || smartMoneyPulse != null)) {
                    item {
                        DeepMarketPowerSection(
                            prediction = multiDimPrediction,
                            kineticMatch = kineticMatch,
                            pulse = smartMoneyPulse,
                            storedPatternCount = sciFiPersisted.kineticPatterns.size
                        )
                    }
                }

                // Glowing Circular Confidence Meter + 360° Radar (hidden when blocked)
                item {
                    if (activeUnblockedSignal != null) {
                        GlowingConfidenceMeter(
                            confidencePercent = activeUnblockedSignal.confidencePercent,
                            direction = activeUnblockedSignal.direction,
                            whaleDetected = activeUnblockedSignal.indicators.whaleDetected
                        )
                    }
                }

                // 1. Live Thinking Process Terminal
                item {
                    val successState = signalState as? SignalUiState.Success
                    LiveThinkingTerminalCard(
                        symbol = selectedInstrument.symbol,
                        timeframe = selectedTimeframe,
                        signalState = signalState,
                        visibleSteps = if (terminalRunId == 0 && successState != null) 5 else visibleSteps,
                        isThinking = isThinking || signalState is SignalUiState.Loading
                    )
                }

                // 2. Live Trade Simulator
                item {
                    val activeSig = (signalState as? SignalUiState.Success)?.signal
                    val simAllowed = activeSig != null && !activeSig.isBlockedByGatekeepers && !isTimeLocked
                    TradeSimulatorCard(
                        simulatedTrade = simulatedTrade,
                        hasActiveSignal = simAllowed,
                        onSimulateTrade = {
                            if (isTimeLocked) {
                                speakBeast("بيست يحميك: خذ استراحة، السوق لا يهرب")
                            } else if (activeSig == null || activeSig.isBlockedByGatekeepers) {
                                speakBeast("⏸️ السوق مغلق أو الفلاتر غير مكتملة")
                            } else {
                                viewModel.openSimulatedTrade()
                                speakBeast("بيست فتح لك صفقة محاكاة افتراضية الآن")
                            }
                        },
                        onRefreshTick = { viewModel.refreshSimulatedTradeTick() },
                        onCloseTrade = { viewModel.closeSimulatedTrade() },
                        onCloseHalfProfit = {
                            viewModel.closeHalfSimulatedTrade()
                            speakBeast("حاضر يا ملك، تم إغلاق نصف الصفقة وتأمين نقطة الدخول.")
                        },
                        onDismissHalfPrompt = { viewModel.dismissHalfClosePrompt() }
                    )
                }

                // 3. The All-Seeing Eye (العين الساهرة — مراقبة صفقاتك المفتوحة)
                if (sciFiViewModel != null) {
                    item {
                        AllSeeingEyeMonitorCard(
                            selectedSymbol = selectedInstrument.symbol,
                            currentPrice = (signalState as? SignalUiState.Success)?.signal?.currentPrice ?: 0.0,
                            decimals = selectedInstrument.decimals,
                            monitoredTrades = sciFiPersisted.monitoredTrades,
                            onAddTrade = { sym, dir, entry, sl, lot ->
                                sciFiViewModel.addMonitoredTrade(sym, dir, entry, sl, lot)
                            },
                            onRemoveTrade = { id ->
                                sciFiViewModel.removeMonitoredTrade(id)
                            }
                        )
                    }
                }

                // 3. Why This Decision? — ONLY shown when 8 Gatekeepers allow signal
                item {
                    val successState = signalState as? SignalUiState.Success
                    if (successState != null && !successState.signal.isBlockedByGatekeepers) {
                        WhyThisDecisionCard(
                            signal = successState.signal,
                            expanded = showDetailedWhy,
                            onToggleWhy = {
                                val nextExpanded = !showDetailedWhy
                                beastAgent?.onSetShowDetailedWhy?.invoke(nextExpanded)
                                if (nextExpanded) {
                                    speakBeast(buildBeastDetailedWhyExplanation(successState.signal))
                                }
                            }
                        )
                    } else if (signalState is SignalUiState.Error) {
                        val err = (signalState as SignalUiState.Error).message
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = BearishContainer,
                            border = BorderStroke(1.2.dp, BearishRed)
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                // Compact fallback guide card on mobile (always reachable + side drawer option)
                if (!isWideLayout) {
                    item {
                        AppFeaturesSidePanel(
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Wide-screen permanent Side Panel
            if (isWideLayout) {
                Box(
                    modifier = Modifier
                        .weight(0.95f)
                        .widthIn(max = 380.dp)
                        .fillMaxHeight()
                        .padding(top = 12.dp, end = 14.dp, bottom = 12.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    AppFeaturesSidePanel(modifier = Modifier.fillMaxWidth())
                }
            }
        }

        // Mobile Slide-In Side Panel Drawer Overlay
        AnimatedVisibility(
            visible = !isWideLayout && showSidePanelOverlay,
            enter = fadeIn(tween(200)) + slideInHorizontally(initialOffsetX = { it / 2 }),
            exit = fadeOut(tween(180)) + slideOutHorizontally(targetOffsetX = { it / 2 })
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg.copy(alpha = 0.72f))
                    .clickable { showSidePanelOverlay = false },
                contentAlignment = Alignment.CenterEnd
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxHeight()
                        .widthIn(max = 340.dp)
                        .fillMaxWidth(0.88f)
                        .clickable(enabled = false) {},
                    color = ObsidianBg,
                    border = BorderStroke(1.2.dp, BorderGlow)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "لوحة شرح التطبيق والمميزات",
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldTeal,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(
                                onClick = { showSidePanelOverlay = false },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("close_side_panel_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "إغلاق اللوحة الجانبية",
                                    tint = TextPrimary
                                )
                            }
                        }
                        AppFeaturesSidePanel(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        // 4. Airplane Effect flying across screen when page opens
        AirplaneFlyoverEffect(
            trigger = airplaneTrigger,
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .align(Alignment.TopCenter)
        )
    }
}

@Composable
private fun CommandCenterHeaderCard(
    selectedSymbol: String,
    selectedTimeframe: Timeframe,
    showGuideToggle: Boolean,
    isThinking: Boolean,
    hasSpeakableSignal: Boolean,
    isBeastListening: Boolean,
    isAppSpeaking: Boolean,
    beastHandsFreeArmed: Boolean,
    beastReplyBubble: String,
    lastHeardTranscript: String,
    voiceAvailabilityMessage: String?,
    sentimentWarningMessage: String?,
    onDismissSentimentWarning: () -> Unit,
    onTakeCareOfEverything: (() -> Unit)?,
    onActivateHandsFree: () -> Unit,
    onSelectPair: (String) -> Unit,
    onSelectTimeframe: (Timeframe) -> Unit,
    onGenerateSignal: () -> Unit,
    onSpeakCurrentSignal: () -> Unit,
    onToggleGuidePanel: () -> Unit,
    onReplayAirplane: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = CardDark.copy(alpha = 0.94f),
        border = BorderStroke(1.3.dp, BorderGlow)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = EmeraldTealSoft,
                        border = BorderStroke(1.dp, EmeraldTeal.copy(alpha = 0.6f))
                    ) {
                        Box(
                            modifier = Modifier.size(42.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Psychology,
                                contentDescription = "BEAST المساعد الذكي",
                                tint = EmeraldTeal,
                                modifier = Modifier.size(25.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "BEAST • بيست",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isBeastListening) BullishContainer else EmeraldTealSoft,
                                border = BorderStroke(1.dp, if (isBeastListening) BullishGreen else EmeraldTeal)
                            ) {
                                Text(
                                    text = if (isBeastListening) "LIVE VOICE" else "AI",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isBeastListening) BullishGreen else EmeraldTeal,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "المساعد الصوتي التفاعلي بدون كبس",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldTeal
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasSpeakableSignal) {
                        IconButton(
                            onClick = onSpeakCurrentSignal,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("speak_signal_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = "نطق الإشارة بالعربية",
                                tint = EmeraldTeal,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onReplayAirplane,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("replay_airplane_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Flight,
                            contentDescription = "إعادة عرض الطائرة",
                            tint = GoldAccent,
                            modifier = Modifier
                                .size(20.dp)
                                .rotate(45f)
                        )
                    }
                    if (showGuideToggle) {
                        OutlinedButton(
                            onClick = onToggleGuidePanel,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, EmeraldTeal.copy(alpha = 0.7f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("open_side_panel_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MenuBook,
                                contentDescription = null,
                                tint = EmeraldTeal,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "الدليل",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldTeal,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // BEAST Hands-Free Voice Status & Greeting Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onActivateHandsFree() }
                    .testTag("beast_voice_status_card"),
                shape = RoundedCornerShape(14.dp),
                color = if (isBeastListening) BullishContainer.copy(alpha = 0.55f) else ObsidianBg,
                border = BorderStroke(
                    1.2.dp,
                    if (isBeastListening) BullishGreen.copy(alpha = 0.85f) else EmeraldTeal.copy(alpha = 0.55f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isBeastListening) Icons.Rounded.GraphicEq else if (beastHandsFreeArmed) Icons.Rounded.Mic else Icons.Rounded.MicNone,
                                contentDescription = "حالة ميكروفون بيست",
                                tint = if (isBeastListening) BullishGreen else GoldAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = when {
                                    isAppSpeaking -> "🔇 الميكروفون مكتوم مؤقتاً أثناء نطق بيست (حماية من الصدى 2ث)"
                                    isBeastListening -> "🎙️ بيست يستمع الآن باستمرار (بدون كبس)..."
                                    voiceAvailabilityMessage != null -> "🎙️ بيست جاهز (الميكروفون غير متاح هنا)"
                                    else -> "🎙️ اضغط في أي مكان لتفعيل الاستماع المستمر"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isAppSpeaking) NeutralAmber else if (isBeastListening) BullishGreen else GoldAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Text(
                        text = beastReplyBubble,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Medium
                    )

                    if (lastHeardTranscript.isNotBlank()) {
                        Text(
                            text = "آخر أمر مسموع: «$lastHeardTranscript»",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldTeal
                        )
                    }
                    if (!voiceAvailabilityMessage.isNullOrBlank()) {
                        Text(
                            text = voiceAvailabilityMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = NeutralAmber
                        )
                    } else {
                        Text(
                            text = "الأوامر الصوتية: «افتح الإعدادات» • «افتح الماسح» • «افتح الأخبار» • «حلل الذهب» • «انزل لتحت»",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    if (!sentimentWarningMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = NeutralContainer,
                            border = BorderStroke(1.dp, NeutralAmber),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                                .clickable { onDismissSentimentWarning() }
                                .testTag("command_center_sentiment_banner")
                        ) {
                            Text(
                                text = "🪞 مرآة المشاعر: $sentimentWarningMessage",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeutralAmber,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Quick Pair Selector
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(QuickAssistantPairs) { sym ->
                    val active = sym.equals(selectedSymbol, ignoreCase = true)
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectPair(sym) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) EmeraldTealSoft else ObsidianBg,
                        border = BorderStroke(1.dp, if (active) EmeraldTeal else BorderSubtle)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = sym,
                                style = NumericTextStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                                color = if (active) EmeraldTeal else TextPrimary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Quick Timeframe Selector
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(QuickAssistantTimeframes) { tf ->
                    val active = tf == selectedTimeframe
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectTimeframe(tf) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) EmeraldTealSoft else ObsidianBg,
                        border = BorderStroke(1.dp, if (active) EmeraldTeal else BorderSubtle)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tf.shortLabel,
                                style = NumericTextStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                                color = if (active) EmeraldTeal else TextSecondary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onGenerateSignal,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .heightIn(min = 52.dp)
                        .testTag("ai_generate_signal_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = ObsidianBg,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isThinking) "بيست يحلل..." else "توليد إشارة",
                        style = MaterialTheme.typography.titleSmall,
                        color = ObsidianBg,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (onTakeCareOfEverything != null) {
                    OutlinedButton(
                        onClick = onTakeCareOfEverything,
                        border = BorderStroke(1.2.dp, GoldAccent),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("ai_take_care_of_everything_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Psychology,
                            contentDescription = null,
                            tint = GoldAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "اهتم بكل شيء",
                            style = MaterialTheme.typography.labelLarge,
                            color = GoldAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveMarketAnalysisCard(signal: SignalResult) {
    val isBlocked = signal.isBlockedByGatekeepers
    val accent = when {
        isBlocked -> NeutralAmber
        signal.direction == SignalDirection.BULLISH -> BullishGreen
        signal.direction == SignalDirection.BEARISH -> BearishRed
        else -> NeutralAmber
    }
    val totalFilters = signal.safetyFilters.size.coerceAtLeast(5)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("beast_live_analysis_card"),
        shape = RoundedCornerShape(20.dp),
        color = CardDark.copy(alpha = 0.94f),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "التحليل الحي للسوق — BEAST",
                style = MaterialTheme.typography.titleSmall,
                color = EmeraldTeal,
                fontWeight = FontWeight.Bold
            )
            if (isBlocked) {
                GatekeeperBlockedNoticeCard(
                    isWeekendClosed = false,
                    passedCount = signal.safetyPassedCount,
                    totalCount = totalFilters
                )
            } else {
                if (signal.gatekeeperStatus == GatekeeperStatus.WARNING ||
                    signal.gatekeeperStatus == GatekeeperStatus.MEDIUM_RISK
                ) {
                    MediumRiskWarningBanner(
                        passedCount = signal.safetyPassedCount,
                        totalCount = totalFilters,
                        gatekeeperStatus = signal.gatekeeperStatus
                    )
                }
                val directionWord = when (signal.direction) {
                    SignalDirection.BULLISH -> "صاعد"
                    SignalDirection.BEARISH -> "هابط"
                    SignalDirection.NEUTRAL -> "متذبذب"
                }
                val recommendationWord = when (signal.direction) {
                    SignalDirection.BULLISH -> "شراء"
                    SignalDirection.BEARISH -> "بيع"
                    SignalDirection.NEUTRAL -> "انتظار"
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, BorderSubtle)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "📊 التحليل الحالي: ${signal.instrument.symbol} على فريم ${signal.timeframe.shortLabel}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "📈 الاتجاه: $directionWord",
                            style = MaterialTheme.typography.bodyMedium,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "🛡️ حالة الفلاتر: ${signal.safetyPassedCount}/$totalFilters ناجحة",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GoldAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "🎯 التوصية: $recommendationWord (${signal.confidencePercent}%)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = accent,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveThinkingTerminalCard(
    symbol: String,
    timeframe: Timeframe,
    signalState: SignalUiState,
    visibleSteps: Int,
    isThinking: Boolean
) {
    val cursorPulse = rememberInfiniteTransition(label = "terminal_cursor")
    val cursorAlpha by cursorPulse.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursor_blink"
    )

    val lines: List<Pair<String, Color>> = remember(symbol, timeframe, signalState, visibleSteps) {
        val out = mutableListOf<Pair<String, Color>>()
        if (visibleSteps >= 1) {
            out.add("📡 Reading candles from ${timeframe.shortLabel} timeframe ($symbol)..." to TextSecondary)
        }
        when (signalState) {
            is SignalUiState.Success -> {
                val sig = signalState.signal
                val ind = sig.indicators
                val d = sig.instrument.decimals
                if (visibleSteps >= 2) {
                    val rsiTxt = String.format(Locale.US, "%.1f", ind.rsi14)
                    val adxTxt = String.format(Locale.US, "%.1f", ind.adx14)
                    val ema50M15Txt = formatPrice(ind.ema50M15, d)
                    out.add("🧮 Calculating RSI ($rsiTxt), ADX ($adxTxt ≥ 15), EMA 50 15m ($ema50M15Txt)..." to EmeraldTeal)
                }
                if (visibleSteps >= 3) {
                    val f1 = if (sig.safetyFilters.firstOrNull { it.id == 1 }?.passed == true) "✅" else "❌"
                    val f2 = if (sig.safetyFilters.firstOrNull { it.id == 2 }?.passed == true) "✅" else "❌"
                    val f3 = if (sig.safetyFilters.firstOrNull { it.id == 3 }?.passed == true) "✅" else "❌"
                    val tot = sig.safetyFilters.size.coerceAtLeast(5)
                    out.add("🛡️ Checking 5 Core Filters: Fake-out $f1, Stop Hunt $f2, Candle $f3 (${sig.safetyPassedCount}/$tot)" to GoldAccent)
                }
                if (visibleSteps >= 4) {
                    if (sig.isBlockedByGatekeepers) {
                        val tot = sig.safetyFilters.size.coerceAtLeast(5)
                        out.add("⏸️ الفلاتر غير مكتملة (${sig.safetyPassedCount}/$tot)" to BearishRed)
                    } else {
                        val actionLabel = when (sig.direction) {
                            SignalDirection.BULLISH -> "BUY (شراء)"
                            SignalDirection.BEARISH -> "SELL (بيع)"
                            SignalDirection.NEUTRAL -> "WAIT (انتظار)"
                        }
                        val decColor = when (sig.direction) {
                            SignalDirection.BULLISH -> BullishGreen
                            SignalDirection.BEARISH -> BearishRed
                            SignalDirection.NEUTRAL -> NeutralAmber
                        }
                        out.add("🎯 Decision: $actionLabel with ${sig.confidencePercent}% confidence." to decColor)
                    }
                }
                if (visibleSteps >= 5 && !sig.isBlockedByGatekeepers) {
                    val tp = formatPrice(sig.takeProfit, d)
                    val sl = formatPrice(sig.stopLoss, d)
                    val lot = String.format(Locale.US, "%.2f", signalState.recommendedLotSize)
                    out.add("💰 Risk Management: Target $tp, Stop Loss $sl, Lot $lot." to TextPrimary)
                }
            }
            SignalUiState.Loading -> {
                if (visibleSteps >= 2) {
                    out.add("🧮 Calculating RSI, ADX ≥ 15, EMA 50 (15m)..." to EmeraldTeal)
                }
                if (visibleSteps >= 3) {
                    out.add("🛡️ Checking Golden Filters & multi-timeframe flow..." to GoldAccent)
                }
            }
            is SignalUiState.Error -> {
                out.add("⚠️ ${signalState.message}" to BearishRed)
            }
        }
        out
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("live_thinking_terminal"),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF060B10),
        border = BorderStroke(1.2.dp, EmeraldTeal.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(BearishRed))
                    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(GoldAccent))
                    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(BullishGreen))
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.Terminal,
                        contentDescription = null,
                        tint = EmeraldTeal,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "التفكير الحي للمساعد",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldTeal,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = if (isThinking) "RUNNING" else "READY",
                    style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    color = if (isThinking) GoldAccent else BullishGreen
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                lines.forEach { (lineText, lineColor) ->
                    Text(
                        text = lineText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 18.sp
                        ),
                        color = lineColor
                    )
                }
                if (isThinking) {
                    Text(
                        text = "> _",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = EmeraldTeal,
                        modifier = Modifier.alpha(cursorAlpha)
                    )
                }
            }
        }
    }
}

@Composable
private fun WhyThisDecisionCard(
    signal: SignalResult,
    expanded: Boolean,
    onToggleWhy: () -> Unit
) {
    val accent = when (signal.direction) {
        SignalDirection.BULLISH -> BullishGreen
        SignalDirection.BEARISH -> BearishRed
        SignalDirection.NEUTRAL -> NeutralAmber
    }
    val containerBg = when (signal.direction) {
        SignalDirection.BULLISH -> BullishContainer.copy(alpha = 0.45f)
        SignalDirection.BEARISH -> BearishContainer.copy(alpha = 0.45f)
        SignalDirection.NEUTRAL -> NeutralContainer.copy(alpha = 0.45f)
    }

    val ind = signal.indicators
    val ema200Relation = if (signal.currentPrice >= ind.ema200) "صاعد أعلى EMA 200" else "هابط أسفل EMA 200"
    val emaTrend = if (ind.ema20 >= ind.ema50) "اتجاه المتوسطات صاعد" else "اتجاه المتوسطات هابط"
    val candleStrong = signal.safetyFilters.firstOrNull { it.id == 3 }?.passed == true
    val candleDesc = if (candleStrong) "وإغلاق شمعة الابتلاع على فريم ${signal.timeframe.shortLabel} قوي ومؤكد" else "مع مراقبة إغلاق الشمعة الحالية على فريم ${signal.timeframe.shortLabel}"

    val reasonSentence = when (signal.direction) {
        SignalDirection.BULLISH ->
            "اختار بيست الشراء (BUY) لأن $emaTrend، ومؤشر EMA 200 ($ema200Relation)، ومؤشر ADX عند ${String.format(Locale.US, "%.1f", ind.adx14)} $candleDesc."
        SignalDirection.BEARISH ->
            "اختار بيست البيع (SELL) لأن $emaTrend، ومؤشر EMA 200 ($ema200Relation)، ومؤشر ADX عند ${String.format(Locale.US, "%.1f", ind.adx14)} $candleDesc."
        SignalDirection.NEUTRAL ->
            "نصح بيست بالانتظار (WAIT) لأن الزخم متوازن حالياً ($ema200Relation) ويفضل انتظار تأكيد أوضح من الحراس الثمانية."
    }

    val detailedBreakdown = remember(signal, expanded) {
        if (expanded) buildBeastDetailedWhyExplanation(signal) else ""
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("why_this_decision_card"),
        shape = RoundedCornerShape(20.dp),
        color = CardDark,
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.65f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "لماذا هذا القرار؟",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onToggleWhy,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.2.dp, accent),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("why_explain_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HelpOutline,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (expanded) "إخفاء الشرح" else "لماذا؟ (Why?)",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = containerBg,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
            ) {
                Text(
                    text = reasonSentence,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    modifier = Modifier.padding(12.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .testTag("why_detailed_breakdown"),
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, EmeraldTeal.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = detailedBreakdown,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                        color = TextSecondary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReasonMetricChip(
                    title = "EMA 50 (15m)",
                    value = formatPrice(ind.ema50M15, signal.instrument.decimals),
                    accent = accent,
                    modifier = Modifier.weight(1f)
                )
                ReasonMetricChip(
                    title = "ADX (≥ 15)",
                    value = String.format(Locale.US, "%.1f", ind.adx14),
                    accent = EmeraldTeal,
                    modifier = Modifier.weight(1f)
                )
                ReasonMetricChip(
                    title = "الفلاتر",
                    value = "${signal.safetyPassedCount}/${signal.safetyFilters.size.coerceAtLeast(5)}",
                    accent = GoldAccent,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ReasonMetricChip(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = ObsidianBg,
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = title, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                color = accent
            )
        }
    }
}

@Composable
private fun AppFeaturesSidePanel(
    modifier: Modifier = Modifier
) {
    val features = remember {
        listOf(
            "5 فلاتر مرنة (5 Core Filters)" to "ماسح الاختراق الكاذب، صائد السيولة، شمعة الاتجاه (صاعدة/هابطة)، الجلسة، والعائد ≥ 1:1.5 — مع السماح بـ 4/5 (تنبيه) و3/5 (مخاطرة متوسطة)، وتوافق EMA 50 (15m) وADX ≥ 15.",
            "البث التلقائي (Auto-Pilot)" to "تحديث آلي مستمر للشموع والأسعار لحظة بلحظة.",
            "تنبيهات تيليجرام (Telegram Alerts)" to "إرسال الإشارة والهدف ووقف الخسارة واللوت إلى قناتك فوراً.",
            "درع الأخبار 30 دقيقة (News Shield)" to "تحذير وتأمين قبل وبعد الأخبار الاقتصادية عالية التأثير بـ 30 دقيقة.",
            "التحليل متعدد الفريمات (Multi-Timeframe)" to "مزامنة قراءة الزخم عبر الفريمات الصغيرة والكبيرة لرفع الدقة."
        )
    }

    Surface(
        modifier = modifier.testTag("app_features_side_panel"),
        shape = RoundedCornerShape(20.dp),
        color = CardDark,
        border = BorderStroke(1.2.dp, BorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // What is this app?
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = EmeraldTeal,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ما هو هذا التطبيق؟",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "أداة تحليل ذكية تراقب الأسواق المباشرة وتحسب المؤشرات الفنية وفلاتر الأمان لمساعدتك على اتخاذ قرار تداول مدروس.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            // How to use it?
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CardElevated.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.HelpOutline,
                            contentDescription = null,
                            tint = GoldAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "كيف تستخدمه؟",
                            style = MaterialTheme.typography.titleSmall,
                            color = GoldAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "1. اختر الزوج والفريم الزمني المناسب.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "2. اضغط على «توليد إشارة» وشاهد التحليل الحي.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "3. ادخل الصفقة بلوت مناسب (مثل 0.01 لوت) مع الهدف ووقف الخسارة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                }
            }

            // Key Features
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = BullishGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "المميزات الرئيسية",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                features.forEach { (title, desc) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, BorderSubtle)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldTeal,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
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
private fun AllSeeingEyeMonitorCard(
    selectedSymbol: String,
    currentPrice: Double,
    decimals: Int,
    monitoredTrades: List<MonitoredOpenTrade>,
    onAddTrade: (symbol: String, direction: SignalDirection, entry: Double, sl: Double?, lot: Double) -> Unit,
    onRemoveTrade: (Long) -> Unit
) {
    var tradeDirection by remember { mutableStateOf(SignalDirection.BULLISH) }
    var entryText by remember(selectedSymbol, currentPrice) {
        mutableStateOf(if (currentPrice > 0.0) formatPrice(currentPrice, decimals) else "")
    }
    var stopLossText by remember { mutableStateOf("") }
    var lotText by remember { mutableStateOf("0.01") }

    val hasDanger = monitoredTrades.any { it.isReversingAgainstUser }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("all_seeing_eye_card"),
        shape = RoundedCornerShape(20.dp),
        color = CardDark.copy(alpha = 0.95f),
        border = BorderStroke(1.3.dp, if (hasDanger) BearishRed else EmeraldTeal.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (hasDanger) Icons.Rounded.WarningAmber else Icons.Rounded.Visibility,
                    contentDescription = "العين الساهرة",
                    tint = if (hasDanger) BearishRed else EmeraldTeal
                )
                Column {
                    Text(
                        text = "العين الساهرة (The All-Seeing Eye) • بيست",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "أدخل صفقاتك المفتوحة ليراقبها بيست وينبهك فور انعكاس السوق ضدك",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }

            if (hasDanger) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BearishContainer,
                    border = BorderStroke(1.2.dp, BearishRed)
                ) {
                    Text(
                        text = "🚨 بيست ينبهك: السوق بدأ يقلب ضدك، اخرج الآن!",
                        style = MaterialTheme.typography.labelLarge,
                        color = BearishRed,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { tradeDirection = SignalDirection.BULLISH },
                    border = BorderStroke(
                        1.2.dp,
                        if (tradeDirection == SignalDirection.BULLISH) BullishGreen else BorderSubtle
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(
                        text = "صفقة شراء (BUY)",
                        color = if (tradeDirection == SignalDirection.BULLISH) BullishGreen else TextSecondary,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = { tradeDirection = SignalDirection.BEARISH },
                    border = BorderStroke(
                        1.2.dp,
                        if (tradeDirection == SignalDirection.BEARISH) BearishRed else BorderSubtle
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(
                        text = "صفقة بيع (SELL)",
                        color = if (tradeDirection == SignalDirection.BEARISH) BearishRed else TextSecondary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = entryText,
                    onValueChange = { entryText = it },
                    label = { Text("سعر الدخول ($selectedSymbol)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("all_seeing_eye_entry_input")
                )
                OutlinedTextField(
                    value = stopLossText,
                    onValueChange = { stopLossText = it },
                    label = { Text("وقف الخسارة (اختياري)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = lotText,
                    onValueChange = { lotText = it },
                    label = { Text("اللوت") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(0.7f)
                )
                Button(
                    onClick = {
                        val entry = entryText.toDoubleOrNull() ?: currentPrice
                        if (entry > 0.0) {
                            onAddTrade(
                                selectedSymbol,
                                tradeDirection,
                                entry,
                                stopLossText.toDoubleOrNull(),
                                lotText.toDoubleOrNull() ?: 0.01
                            )
                            stopLossText = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal),
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 48.dp)
                        .testTag("all_seeing_eye_add_button")
                ) {
                    Text("تفعيل مراقبة الصفقة", color = ObsidianBg, fontWeight = FontWeight.Bold)
                }
            }

            monitoredTrades.forEach { trade ->
                val accent = if (trade.isReversingAgainstUser) BearishRed else BullishGreen
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (trade.isReversingAgainstUser) BearishContainer else ObsidianBg,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${trade.symbol} • ${trade.direction.arabicTitle} @ ${trade.entryPrice} (${trade.lotSize} lot)",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = trade.alertReasonArabic.ifBlank { "قيد المراقبة اللحظية بواسطة بيست..." },
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                        }
                        IconButton(
                            onClick = { onRemoveTrade(trade.id) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = "إيقاف المراقبة", tint = TextMuted)
                        }
                    }
                }
            }
        }
    }
}

