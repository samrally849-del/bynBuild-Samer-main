package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ai.BeastCompanionAiRepository
import com.example.data.audio.BEAST_GREETING_ARABIC
import com.example.data.audio.BeastConversationContext
import com.example.data.audio.BeastFollowUpTopic
import com.example.data.audio.BeastVoiceCommand
import com.example.data.audio.BeastVoiceRecognizerController
import com.example.data.audio.BeastVoiceTone
import com.example.data.audio.CommandCenterAudioEngine
import com.example.data.audio.buildBeastDetailedWhyExplanation
import com.example.data.audio.buildBeastFollowUpReply
import com.example.data.audio.buildBeastFallbackSuggestion
import com.example.data.audio.buildBeastVoiceSignalSummary
import com.example.data.audio.parseBeastVoiceCommand
import com.example.domain.AGENT_ROOM_ROYAL_GREETING_ARABIC
import com.example.domain.AutonomousAgentEngine
import com.example.domain.BeastCompanionEngine
import com.example.domain.BrutalHonestyEngine
import com.example.domain.CommandInputSource
import com.example.domain.CommanderDispatchPlan
import com.example.domain.CompanionIntent
import com.example.domain.CompanionTopic
import com.example.domain.DIGITAL_TWIN_STRESS_STOP_ARABIC
import com.example.domain.HONEST_WRONG_DECISION_ARABIC
import com.example.domain.HierarchicalCommandTrace
import com.example.domain.RobotActionTrick
import com.example.domain.RobotAnimationEngine
import com.example.domain.RobotEmotionState
import com.example.domain.SupremeCommanderEngine
import com.example.model.InstrumentCatalog
import com.example.model.SignalDirection
import com.example.model.SignalResult
import com.example.model.Timeframe
import com.example.ui.viewmodel.IndicatorDisplayMode
import com.example.ui.viewmodel.MultiAgentBotViewModel
import com.example.ui.viewmodel.SciFiViewModel
import com.example.ui.viewmodel.SignalEngineViewModel
import com.example.ui.viewmodel.SignalUiState
import com.example.ui.viewmodel.computeDailyProfitSummary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun beastRouteLabelArabic(route: String?): String = when (route) {
    "agent_room" -> "غرفة الوكلاء"
    "signal_engine" -> "المحلل ومحرك الإشارات"
    "multi_agent_bot" -> "بوت Deriv المتعدد"
    "chat" -> "الدردشة الذكية"
    "throne_room" -> "قاعة العرش"
    "live_chart" -> "الشارت والمؤشرات"
    "currency_strength" -> "قوة العملات"
    "news_impact" -> "تأثير الأخبار"
    "safety_filters" -> "فلاتر الأمان"
    "ai_command_center" -> "مركز القيادة (بيست)"
    "scifi_hub" -> "غرفة المستقبل"
    "chart_analyzer" -> "محلل الشارت"
    "settings" -> "الإعدادات"
    "the_oracle" -> "البصيرة (خريطة الاحتمالات)"
    "whale_map_3d" -> "خريطة الحيتان"
    "market_heatmap" -> "خريطة الحرارة"
    "trading_floor" -> "طابق التداول"
    "prophecy_log" -> "سجل النبوءات"
    "the_vault" -> "خزانة الأسرار"
    "news_hunter" -> "صياد الأخبار"
    "the_dream" -> "منظار الحلم"
    "digital_twin" -> "التوأم الرقمي"
    "time_lock" -> "قفل الحماية الزمني"
    "neural_mesh" -> "الشبكة العصبية"
    else -> "المحلل ومحرك الإشارات"
}

class GlobalBeastAgentHandle(
    val uiState: GlobalBeastUiState,
    val showDetailedWhy: Boolean,
    val onSetShowDetailedWhy: (Boolean) -> Unit,
    val activateHandsFree: () -> Unit,
    val toggleHandsFree: () -> Unit,
    val speakBeast: (String) -> Unit,
    val speakBeastWithTone: (String, BeastVoiceTone) -> Unit = { text, _ -> speakBeast(text) },
    val speakSignalSummary: (SignalResult) -> Unit,
    val prepareVoiceSignalAnnouncement: (Boolean) -> Unit,
    val runTakeCareOfEverything: () -> Unit,
    val dismissSentimentWarning: () -> Unit,
    val triggerRobotTrick: (RobotActionTrick, String?) -> Unit = { _, _ -> },
    val triggerAnalyzeGoldInRoom: () -> Unit = {},
    val submitTextCommand: (String) -> Unit = {}
)

@Composable
fun rememberGlobalBeastAgent(
    signalViewModel: SignalEngineViewModel,
    sciFiViewModel: SciFiViewModel,
    audioEngine: CommandCenterAudioEngine,
    currentRoute: String?,
    mainTabRoutes: List<String>,
    onNavigateToRoute: (String) -> Unit,
    onGoBack: () -> String?,
    onRequestScroll: (Int) -> Unit,
    onTerminalRunTriggered: () -> Unit,
    multiAgentBotViewModel: MultiAgentBotViewModel? = null,
    companionAiRepository: BeastCompanionAiRepository? = null
): GlobalBeastAgentHandle {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val selectedInstrument by signalViewModel.selectedInstrument.collectAsStateWithLifecycle()
    val selectedTimeframe by signalViewModel.selectedTimeframe.collectAsStateWithLifecycle()
    val signalState by signalViewModel.signalState.collectAsStateWithLifecycle()
    val simulatedTrade by signalViewModel.simulatedTrade.collectAsStateWithLifecycle()
    val indicatorDisplayMode by signalViewModel.indicatorDisplayMode.collectAsStateWithLifecycle()
    val marketSentiment by signalViewModel.marketSentiment.collectAsStateWithLifecycle()
    val honestyOppositionEvent by signalViewModel.honestyOppositionEvent.collectAsStateWithLifecycle()
    val isSoundEnabled by signalViewModel.isSoundEnabled.collectAsStateWithLifecycle()
    val isAppSpeaking by audioEngine.isSpeaking.collectAsStateWithLifecycle()
    val activeVoiceTone by audioEngine.activeVoiceTone.collectAsStateWithLifecycle()
    val eagleEyeEnabled by sciFiViewModel.eagleEyeEnabled.collectAsStateWithLifecycle()
    val kineticMatch by sciFiViewModel.kineticMemoryMatch.collectAsStateWithLifecycle()
    val darkPoolZones by sciFiViewModel.darkPoolZones.collectAsStateWithLifecycle()
    val newsHunterAlert by sciFiViewModel.newsHunterAlert.collectAsStateWithLifecycle()
    val sciFiPersisted by sciFiViewModel.persistedState.collectAsStateWithLifecycle()

    var isBeastListening by remember { mutableStateOf(false) }
    var beastHandsFreeArmed by remember { mutableStateOf(false) }
    var userPausedHandsFree by remember { mutableStateOf(false) }
    var autoMicRequestedOnce by remember { mutableStateOf(false) }
    var lastHeardTranscript by remember { mutableStateOf("") }
    var beastReplyBubble by remember { mutableStateOf(BEAST_GREETING_ARABIC) }
    var voiceAvailabilityMessage by remember { mutableStateOf<String?>(null) }
    var sentimentWarningMessage by remember { mutableStateOf<String?>(null) }
    var vocalStressScore by remember { mutableIntStateOf(0) }
    var showDetailedWhy by remember { mutableStateOf(false) }
    var pendingVoiceAnnouncement by remember { mutableStateOf(false) }
    var pendingAnalyzeSymbol by remember { mutableStateOf<String?>(null) }
    var pendingFollowUpTopic by remember { mutableStateOf<BeastFollowUpTopic?>(null) }
    var pendingFollowUpSymbol by remember { mutableStateOf<String?>(null) }
    var requestSeq by remember { mutableIntStateOf(0) }
    var lastAnnouncedSeq by remember { mutableIntStateOf(0) }
    var takeCareRoutineTrigger by remember { mutableIntStateOf(0) }
    var autonomousRoutineActive by remember { mutableStateOf(false) }
    var activeTrick by remember { mutableStateOf(RobotActionTrick.NONE) }
    var trickTriggerSeq by remember { mutableStateOf(0L) }
    var workspaceTypingTriggerSeq by remember { mutableStateOf(0L) }
    var trickEmotionOverride by remember { mutableStateOf<RobotEmotionState?>(null) }
    var lastCommandTrace by remember { mutableStateOf<HierarchicalCommandTrace?>(null) }
    var pendingTraceContext by remember { mutableStateOf<Triple<String, CommandInputSource, CommanderDispatchPlan>?>(null) }

    LaunchedEffect(trickTriggerSeq) {
        if (trickTriggerSeq > 0L) {
            delay(2800L)
            activeTrick = RobotActionTrick.NONE
            trickEmotionOverride = null
        }
    }

    var beastContext by remember {
        mutableStateOf(
            BeastConversationContext(
                lastSymbol = selectedInstrument.symbol,
                lastTimeframe = selectedTimeframe,
                currentRoute = currentRoute ?: "signal_engine",
                currentScreenLabelArabic = beastRouteLabelArabic(currentRoute)
            )
        )
    }

    // Keep spatial context & active pair synchronized
    LaunchedEffect(currentRoute) {
        val activeRoute = currentRoute ?: "signal_engine"
        val prevRoute = beastContext.currentRoute
        val updatedHistory = if (prevRoute.isNotBlank() && prevRoute != activeRoute) {
            (listOf(prevRoute) + beastContext.routeHistory.filter { it != prevRoute }).take(10)
        } else {
            beastContext.routeHistory
        }
        beastContext = beastContext.copy(
            currentRoute = activeRoute,
            currentScreenLabelArabic = beastRouteLabelArabic(activeRoute),
            routeHistory = updatedHistory
        )
    }

    LaunchedEffect(selectedInstrument.symbol, selectedTimeframe) {
        beastContext = beastContext.copy(
            lastSymbol = selectedInstrument.symbol,
            lastTimeframe = selectedTimeframe
        )
    }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var isHonestyOppositionActive by remember { mutableStateOf(false) }

    fun speakBeastWithTone(text: String, tone: BeastVoiceTone? = null) {
        beastReplyBubble = text
        pendingTraceContext?.let { (rawCmd, source, plan) ->
            lastCommandTrace = SupremeCommanderEngine.buildTrace(
                rawUserCommand = rawCmd,
                source = source,
                plan = plan,
                executionResultArabic = plan.executionActionLabelArabic,
                finalReplyToUserArabic = text
            )
            pendingTraceContext = null
        }
        val resolved = tone ?: BrutalHonestyEngine.resolveVoiceToneForText(text)
        isHonestyOppositionActive = resolved == BeastVoiceTone.FIRM_SERIOUS
        if (resolved != BeastVoiceTone.FIRM_SERIOUS) {
            signalViewModel.dismissHonestyOpposition()
        }
        if (isSoundEnabled) {
            audioEngine.speakArabic(text, resolved)
        }
    }

    fun speakBeast(text: String) {
        speakBeastWithTone(text, tone = null)
    }

    fun speakSignalSummary(signal: SignalResult) {
        val summary = buildBeastVoiceSignalSummary(signal)
        val isBad = BrutalHonestyEngine.isBadOrBlockedSetup(signal, marketSentiment)
        val tone = if (isBad) BeastVoiceTone.FIRM_SERIOUS else BeastVoiceTone.CHEERFUL
        activeTrick = if (isBad) RobotActionTrick.HEAD_SHAKE else RobotActionTrick.JUMP
        trickEmotionOverride = if (isBad) RobotEmotionState.ANGRY_RED else RobotEmotionState.HAPPY_GREEN
        trickTriggerSeq++
        speakBeastWithTone(summary, tone)
    }

    fun recordAndExecute(
        cmd: BeastVoiceCommand,
        rawTranscript: String,
        source: CommandInputSource = CommandInputSource.VOICE
    ) {
        val cleanRaw = rawTranscript.ifBlank { cmd::class.simpleName.orEmpty() }
        val plan = SupremeCommanderEngine.buildDispatchPlan(cmd)
        pendingTraceContext = Triple(cleanRaw, source, plan)
        lastCommandTrace = SupremeCommanderEngine.buildTrace(
            rawUserCommand = cleanRaw,
            source = source,
            plan = plan,
            executionResultArabic = plan.executionActionLabelArabic,
            finalReplyToUserArabic = "جاري التنفيذ وتأكيد النتيجة..."
        )
        multiAgentBotViewModel?.dispatchAgentDirective(plan)

        fun navigateWithSpatialCheck(targetRoute: String, targetLabel: String, memTitle: String) {
            beastContext = beastContext.withRecordedCommand(
                rawTranscript = cleanRaw,
                commandNameArabic = memTitle,
                route = targetRoute
            )
            if (beastContext.currentRoute == targetRoute) {
                speakBeast("أنت بالفعل في صفحة $targetLabel")
            } else {
                speakBeast("بيست تحت أمرك، جاري فتح $targetLabel")
                onNavigateToRoute(targetRoute)
            }
        }

        when (cmd) {
            BeastVoiceCommand.GoMainPage -> {
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = "العودة للصفحة الرئيسية",
                    route = "signal_engine"
                )
                if (beastContext.currentRoute == "signal_engine") {
                    speakBeast("أنت بالفعل في الصفحة الرئيسية (${beastRouteLabelArabic("signal_engine")})")
                } else {
                    speakBeast("بيست يعود بك الآن إلى الصفحة الرئيسية (المحلل)")
                    onNavigateToRoute("signal_engine")
                }
            }
            BeastVoiceCommand.GoBack -> {
                val target = onGoBack()
                val label = beastRouteLabelArabic(target)
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = "رجوع إلى $label",
                    route = target
                )
                speakBeast("بيست يرجعك إلى $label")
            }
            BeastVoiceCommand.WhereAmI -> {
                val curRoute = beastContext.currentRoute
                val curLabel = beastRouteLabelArabic(curRoute)
                val tabIdx = mainTabRoutes.indexOf(curRoute)
                val nextInfo = if (tabIdx >= 0 && mainTabRoutes.isNotEmpty()) {
                    val nextRoute = mainTabRoutes[(tabIdx + 1) % mainTabRoutes.size]
                    "والصفحة التي بجانبها هي ${beastRouteLabelArabic(nextRoute)}."
                } else {
                    "ويمكنك قول «الصفحة الرئيسية» للعودة للمحلل."
                }
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = "معرفة الموقع: $curLabel",
                    route = curRoute
                )
                speakBeast("أنت الآن في صفحة $curLabel. $nextInfo")
            }
            BeastVoiceCommand.RecallMemory -> {
                val memories = beastContext.recentCommands
                if (memories.isEmpty()) {
                    speakBeast("ذاكرة بيست فارغة حالياً، لم تصدر أوامر سابقة في هذه الجلسة.")
                } else {
                    val summary = memories.mapIndexed { idx, entry ->
                        "${idx + 1}: ${entry.commandNameArabic}"
                    }.joinToString("، ")
                    speakBeast("آخر أوامرك المحفوظة في ذاكرة بيست: $summary.")
                }
            }
            BeastVoiceCommand.OpenOracle -> {
                navigateWithSpatialCheck(
                    targetRoute = "the_oracle",
                    targetLabel = "البصيرة (خريطة الاحتمالات الثلاثية)",
                    memTitle = "فتح البصيرة"
                )
            }
            BeastVoiceCommand.OpenKineticMemory -> {
                val matchMsg = kineticMatch?.summaryMessageArabic
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = "فحص الذاكرة الحركية",
                    symbol = beastContext.resolveContextSymbol(),
                    route = "signal_engine"
                )
                if (matchMsg != null) {
                    speakBeast("الذاكرة الحركية تقول: $matchMsg")
                } else {
                    speakBeast("الذاكرة الحركية تراقب الأنماط التاريخية الآن على شاشة المحلل.")
                }
                if (beastContext.currentRoute != "signal_engine" &&
                    beastContext.currentRoute != "ai_command_center"
                ) {
                    onNavigateToRoute("signal_engine")
                }
            }
            BeastVoiceCommand.OpenAgentRoom ->
                navigateWithSpatialCheck("agent_room", "غرفة الوكلاء", "فتح غرفة الوكلاء")
            BeastVoiceCommand.GreetRoyalKing -> {
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = "تحية الملك",
                    route = beastContext.currentRoute
                )
                speakBeastWithTone(AGENT_ROOM_ROYAL_GREETING_ARABIC, BeastVoiceTone.CHEERFUL)
            }
            BeastVoiceCommand.OpenHolographicDesk ->
                navigateWithSpatialCheck("signal_engine", "محرك الإشارات", "فتح محرك الإشارات")
            BeastVoiceCommand.OpenThroneRoom ->
                navigateWithSpatialCheck("throne_room", "قاعة العرش", "فتح قاعة العرش")
            BeastVoiceCommand.OpenSciFiHub ->
                navigateWithSpatialCheck("scifi_hub", "غرفة المستقبل", "فتح غرفة المستقبل")
            BeastVoiceCommand.OpenSettings ->
                navigateWithSpatialCheck("settings", "الإعدادات", "فتح الإعدادات")
            BeastVoiceCommand.OpenScanner ->
                navigateWithSpatialCheck("signal_engine", "الماسح ومحرك الإشارات", "فتح الماسح")
            BeastVoiceCommand.OpenNews ->
                navigateWithSpatialCheck("news_impact", "تأثير الأخبار", "فتح الأخبار")
            BeastVoiceCommand.OpenCurrencyStrength ->
                navigateWithSpatialCheck("currency_strength", "قوة العملات", "فتح قوة العملات")
            BeastVoiceCommand.OpenSafetyFilters ->
                navigateWithSpatialCheck("safety_filters", "لوحة الفلاتر الحية", "فتح الفلاتر")
            BeastVoiceCommand.OpenLiveChart ->
                navigateWithSpatialCheck("live_chart", "الشارت والمؤشرات", "فتح الشارت")
            BeastVoiceCommand.OpenChat ->
                navigateWithSpatialCheck("chat", "الدردشة الذكية", "فتح الدردشة")
            BeastVoiceCommand.OpenMultiAgentBot ->
                navigateWithSpatialCheck("multi_agent_bot", "بوت التداول المتعدد", "فتح بوت Deriv")
            is BeastVoiceCommand.ToggleEagleEye -> {
                val targetOn = cmd.enable ?: !eagleEyeEnabled
                sciFiViewModel.setEagleEyeEnabled(targetOn)
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = if (targetOn) "تفعيل عين الصقر" else "إيقاف عين الصقر",
                    route = if (targetOn) "live_chart" else beastContext.currentRoute
                )
                if (targetOn) {
                    speakBeast("بيست تحت أمرك، تم تفعيل عين الصقر وفتح السيولة المخفية على الشارت")
                    if (beastContext.currentRoute != "live_chart") {
                        onNavigateToRoute("live_chart")
                    }
                } else {
                    speakBeast("تم إيقاف وضع عين الصقر")
                }
            }
            is BeastVoiceCommand.GoToPage -> {
                if (mainTabRoutes.isNotEmpty()) {
                    val idx = (cmd.pageNumber1Based - 1).coerceIn(0, mainTabRoutes.lastIndex)
                    val targetRoute = mainTabRoutes[idx]
                    val label = beastRouteLabelArabic(targetRoute)
                    beastContext = beastContext.withRecordedCommand(
                        rawTranscript = cleanRaw,
                        commandNameArabic = "الانتقال إلى $label",
                        route = targetRoute
                    )
                    speakBeast("بيست تحت أمرك، الانتقال إلى الصفحة رقم ${cmd.pageNumber1Based}: $label")
                    onNavigateToRoute(targetRoute)
                }
            }
            BeastVoiceCommand.NextPage -> {
                if (mainTabRoutes.isNotEmpty()) {
                    val curIdx = mainTabRoutes.indexOf(beastContext.currentRoute).let { if (it >= 0) it else 0 }
                    val nextIdx = (curIdx + 1) % mainTabRoutes.size
                    val targetRoute = mainTabRoutes[nextIdx]
                    val label = beastRouteLabelArabic(targetRoute)
                    beastContext = beastContext.withRecordedCommand(
                        rawTranscript = cleanRaw,
                        commandNameArabic = "الصفحة التالية: $label",
                        route = targetRoute
                    )
                    speakBeast("بيست تحت أمرك، الانتقال إلى الصفحة التالية: $label")
                    onNavigateToRoute(targetRoute)
                }
            }
            BeastVoiceCommand.PreviousPage -> {
                if (mainTabRoutes.isNotEmpty()) {
                    val curIdx = mainTabRoutes.indexOf(beastContext.currentRoute).let { if (it >= 0) it else 0 }
                    val prevIdx = ((curIdx - 1) % mainTabRoutes.size + mainTabRoutes.size) % mainTabRoutes.size
                    val targetRoute = mainTabRoutes[prevIdx]
                    val label = beastRouteLabelArabic(targetRoute)
                    beastContext = beastContext.withRecordedCommand(
                        rawTranscript = cleanRaw,
                        commandNameArabic = "الصفحة السابقة: $label",
                        route = targetRoute
                    )
                    speakBeast("بيست تحت أمرك، العودة إلى الصفحة السابقة: $label")
                    onNavigateToRoute(targetRoute)
                }
            }
            is BeastVoiceCommand.AnalyzePair -> {
                val targetSym = cmd.symbol ?: beastContext.resolveContextSymbol() ?: selectedInstrument.symbol
                val targetTf = cmd.timeframe ?: beastContext.resolveContextTimeframe() ?: selectedTimeframe
                val assetArabic = InstrumentCatalog.findBySymbol(targetSym).arabicName.substringBefore('/').trim()
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = "تحليل $assetArabic (${targetTf.shortLabel})",
                    symbol = targetSym,
                    timeframe = targetTf
                )
                workspaceTypingTriggerSeq++
                speakBeast("بيست تحت أمرك، جاري تحليل $assetArabic على فريم ${targetTf.arabicLabel}")
                onTerminalRunTriggered()
                requestSeq++
                pendingAnalyzeSymbol = targetSym
                pendingFollowUpTopic = null
                pendingFollowUpSymbol = null
                pendingVoiceAnnouncement = true
                signalViewModel.analyzeByVoice(targetSym, targetTf)
            }
            is BeastVoiceCommand.FollowUpQuestion -> {
                val targetSym = cmd.symbolOverride ?: beastContext.resolveContextSymbol() ?: selectedInstrument.symbol
                val active = (signalState as? SignalUiState.Success)?.signal
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = "سؤال متابعة عن $targetSym",
                    symbol = targetSym
                )
                if (active != null && active.instrument.symbol == targetSym) {
                    speakBeast(buildBeastFollowUpReply(cmd.topic, active))
                } else {
                    val targetTf = beastContext.resolveContextTimeframe() ?: selectedTimeframe
                    val assetArabic = InstrumentCatalog.findBySymbol(targetSym).arabicName.substringBefore('/').trim()
                    speakBeast("جاري فحص $assetArabic للإجابة على سؤالك...")
                    onTerminalRunTriggered()
                    requestSeq++
                    pendingFollowUpTopic = cmd.topic
                    pendingFollowUpSymbol = targetSym
                    pendingAnalyzeSymbol = null
                    pendingVoiceAnnouncement = false
                    signalViewModel.analyzeByVoice(targetSym, targetTf)
                }
            }
            BeastVoiceCommand.ScrollDown -> {
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = "نزول للأسفل",
                    route = beastContext.currentRoute
                )
                speakBeast("بيست تحت أمرك، تم النزول للأسفل")
                onRequestScroll(1)
            }
            BeastVoiceCommand.ScrollUp -> {
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = "صعود للأعلى",
                    route = beastContext.currentRoute
                )
                speakBeast("بيست تحت أمرك، تم الصعود للأعلى")
                onRequestScroll(-1)
            }
            BeastVoiceCommand.ExplainWhy -> {
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = "شرح سبب الإشارة",
                    symbol = beastContext.resolveContextSymbol()
                )
                val active = (signalState as? SignalUiState.Success)?.signal
                if (active == null) {
                    speakBeast("بيست ينتظر اكتمال التحليل الحالي لشرح السبب")
                } else if (active.isBlockedByGatekeepers) {
                    showDetailedWhy = false
                    speakBeast(buildBeastVoiceSignalSummary(active))
                } else {
                    showDetailedWhy = true
                    speakBeast(buildBeastDetailedWhyExplanation(active))
                }
            }
            is BeastVoiceCommand.WhyPriceLevel -> {
                val active = (signalState as? SignalUiState.Success)?.signal
                val explanation = AutonomousAgentEngine.explainPriceLevel(
                    queryPrice = cmd.price,
                    signal = active,
                    darkPoolZones = darkPoolZones
                )
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = "تفسير مستوى ${cmd.price}",
                    symbol = active?.instrument?.symbol ?: beastContext.resolveContextSymbol()
                )
                speakBeast(explanation)
            }
            BeastVoiceCommand.ShowLearningLessons -> {
                val lessons = sciFiPersisted.tradingLessons
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = "دروس الخسائر",
                    route = "multi_agent_bot"
                )
                if (lessons.isEmpty()) {
                    speakBeast("سجلك نظيف حالياً من أخطاء الخسائر؛ استمر في الالتزام بفلتر الأخبار وإدارة المخاطر 5%.")
                } else {
                    speakBeast("أهم درس تعلّمه بيست من تداولاتك: ${lessons.first().lessonArabic}")
                }
            }
            BeastVoiceCommand.TakeCareOfEverything -> {
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = "إدارة شاملة مستقلة",
                    route = "multi_agent_bot"
                )
                takeCareRoutineTrigger++
            }
            BeastVoiceCommand.SimulateTrade -> {
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = "فحص وتقييم الصفقة",
                    symbol = beastContext.resolveContextSymbol()
                )
                val assessment = signalViewModel.tryOpenHonestSimulatedTrade(
                    requestedDirection = null,
                    hasDangerNews = newsHunterAlert.hasDanger
                )
                activeTrick = if (assessment.isApproved) RobotActionTrick.JUMP else RobotActionTrick.HEAD_SHAKE
                trickEmotionOverride = assessment.emotion
                trickTriggerSeq++
                speakBeastWithTone(assessment.spokenVerdictArabic, assessment.voiceTone)
            }
            is BeastVoiceCommand.OpenDirectionalTrade -> {
                val targetSym = cmd.symbol ?: beastContext.resolveContextSymbol() ?: selectedInstrument.symbol
                val dirLabel = if (cmd.requestedDirection == SignalDirection.BULLISH) "شراء" else "بيع"
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = "قرار $dirLabel صريح",
                    symbol = targetSym
                )
                val active = (signalState as? SignalUiState.Success)?.signal
                if (active != null && !active.instrument.symbol.equals(targetSym, ignoreCase = true)) {
                    signalViewModel.selectPairBySymbol(targetSym)
                }
                val assessment = signalViewModel.tryOpenHonestSimulatedTrade(
                    requestedDirection = cmd.requestedDirection,
                    hasDangerNews = newsHunterAlert.hasDanger
                )
                activeTrick = if (assessment.isApproved) RobotActionTrick.JUMP else RobotActionTrick.HEAD_SHAKE
                trickEmotionOverride = assessment.emotion
                trickTriggerSeq++
                speakBeastWithTone(assessment.spokenVerdictArabic, assessment.voiceTone)
            }
            is BeastVoiceCommand.RecallSubconsciousMemory -> {
                val reply = sciFiViewModel.searchSubconsciousMemory(cmd.query)
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = "استرجاع العقل الباطن (30 يوم)",
                    symbol = beastContext.resolveContextSymbol()
                )
                speakBeast(reply)
            }
            BeastVoiceCommand.ConfirmHalfProfitLock -> {
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = "قفل نصف الأرباح (50%)",
                    symbol = beastContext.resolveContextSymbol()
                )
                signalViewModel.closeHalfSimulatedTrade()
                multiAgentBotViewModel?.confirmDerivHalfClose()
                activeTrick = RobotActionTrick.JUMP
                trickEmotionOverride = RobotEmotionState.HAPPY_GREEN
                trickTriggerSeq++
                speakBeast("حاضر يا ملك، تم إغلاق النصف وتأمين الأرباح على نقطة الدخول.")
            }
            is BeastVoiceCommand.SocialCompanionVoice -> {
                val isArabic = cmd.rawTranscript.any { it in '\u0600'..'\u06FF' }
                val companionReply = BeastCompanionEngine.buildCompanionReply(
                    CompanionIntent(
                        topic = cmd.topic,
                        rawQuery = cmd.rawTranscript,
                        isArabic = isArabic
                    )
                )
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = when (cmd.topic) {
                        CompanionTopic.JOKE_HUMOR -> "نكتة وتسلية"
                        CompanionTopic.EMOTIONAL_SUPPORT -> "دعم معنوي"
                        CompanionTopic.MARKET_STORY_OR_FACT -> "قصة ومعلومة"
                        else -> "دردشة ودية"
                    }
                )
                if (cmd.topic == CompanionTopic.EMOTIONAL_SUPPORT) {
                    activeTrick = RobotActionTrick.HEAD_SHAKE
                    trickTriggerSeq++
                }
                speakBeastWithTone(companionReply.text, companionReply.voiceTone)
            }
            is BeastVoiceCommand.PerformRobotTrick -> {
                val isArabic = !cmd.rawTranscript.any { it in 'a'..'z' || it in 'A'..'Z' } ||
                    cmd.rawTranscript.any { it in '\u0600'..'\u06FF' }
                val outcome = RobotAnimationEngine.buildTrickOutcome(cmd.trick, isArabic = isArabic)
                activeTrick = outcome.trick
                trickEmotionOverride = outcome.emotionOverride
                trickTriggerSeq++
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = outcome.trick.arabicLabel
                )
                speakBeastWithTone(outcome.spokenReplyArabic, outcome.voiceTone)
            }
            BeastVoiceCommand.StartAllBots -> {
                val reply = multiAgentBotViewModel?.startAllAgentsByCommand()
                    ?: "أبشر يا ملك! شغلت المراقبة المستمرة، افتح صفحة البوت المتعدد لمتابعة الصفقات."
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = "تشغيل البوتات والوكلاء"
                )
                activeTrick = RobotActionTrick.JUMP
                trickEmotionOverride = RobotEmotionState.HAPPY_GREEN
                trickTriggerSeq++
                speakBeastWithTone(reply, BeastVoiceTone.CHEERFUL)
            }
            BeastVoiceCommand.StopAllBots -> {
                val reply = multiAgentBotViewModel?.stopAllAgentsByCommand()
                    ?: "تم إيقاف البوتات والوكلاء مؤقتاً بأمرك يا ملك."
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = "إيقاف البوتات والوكلاء"
                )
                activeTrick = RobotActionTrick.NONE
                trickEmotionOverride = RobotEmotionState.CALM_BLUE
                trickTriggerSeq++
                speakBeastWithTone(reply, BeastVoiceTone.CALM)
            }
            BeastVoiceCommand.QueryDailyProfit -> {
                val reply = multiAgentBotViewModel?.buildTodayProfitSummaryArabic(simulatedTrade)
                    ?: computeDailyProfitSummary(emptyList(), simulatedTrade).toArabicReport()
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = "استعلام أرباح اليوم"
                )
                val hasLoss = reply.contains("خسارة -")
                val hasGain = reply.contains("صافي ربح +")
                activeTrick = when {
                    hasGain -> RobotActionTrick.JUMP
                    hasLoss -> RobotActionTrick.HEAD_SHAKE
                    else -> RobotActionTrick.NONE
                }
                trickEmotionOverride = when {
                    hasGain -> RobotEmotionState.HAPPY_GREEN
                    hasLoss -> RobotEmotionState.ANGRY_RED
                    else -> RobotEmotionState.CALM_BLUE
                }
                trickTriggerSeq++
                speakBeastWithTone(
                    reply,
                    if (hasGain) BeastVoiceTone.CHEERFUL else if (hasLoss) BeastVoiceTone.FIRM_SERIOUS else BeastVoiceTone.CALM
                )
            }
            BeastVoiceCommand.QueryCentralEngine -> {
                val c = signalViewModel.centralEngineSnapshot?.value
                val reply = if (c == null) {
                    "المحرك المركزي متصل بالطبقات الست وجاهز يا ملك."
                } else {
                    "تقرير المحرك المركزي على ${c.activeSymbol} (${c.activeTimeframe.shortLabel}): " +
                        "القرار ${c.decision.arabicTitle} بثقة موزونة ${c.weightedConfidencePercent}% " +
                        "(${c.passedFiltersCount}/${c.totalFiltersCount} فلاتر). " +
                        "مخزون SQLite: ${c.storedCandlesCount} شمعة و${c.analysisStoredCount} تحليل، تعلّمنا من ${c.totalLearnedTrades} صفقة. " +
                        "الأمان: ${c.securityStatus.summaryArabic}."
                }
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = "تقرير المحرك المركزي"
                )
                trickEmotionOverride = when (c?.decision) {
                    com.example.central.CentralDecision.BUY -> RobotEmotionState.HAPPY_GREEN
                    com.example.central.CentralDecision.SELL -> RobotEmotionState.ANGRY_RED
                    else -> RobotEmotionState.CALM_BLUE
                }
                trickTriggerSeq++
                speakBeastWithTone(reply, BeastVoiceTone.CALM)
            }
            BeastVoiceCommand.QueryHiveMind -> {
                val c = signalViewModel.centralEngineSnapshot?.value
                val hive = c?.hiveMindReport
                val reply = if (hive == null) {
                    "العقل الجمعي يضم 10 وكلاء متخصصين وجاهز للتحليل بمجرد وصول الشموع يا ملك."
                } else {
                    "${hive.decisionReasonArabic}. التوزيع: شراء ${hive.buyVotes}، بيع ${hive.sellVotes}، انتظار ${hive.waitVotes}."
                }
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = "تصويت العقل الجمعي"
                )
                trickEmotionOverride = when {
                    hive == null -> RobotEmotionState.CALM_BLUE
                    hive.hasConflict || hive.candleGateBlocked -> RobotEmotionState.ANGRY_RED
                    hive.decision == com.example.central.CentralDecision.BUY -> RobotEmotionState.HAPPY_GREEN
                    hive.decision == com.example.central.CentralDecision.SELL -> RobotEmotionState.ANGRY_RED
                    else -> RobotEmotionState.CALM_BLUE
                }
                trickTriggerSeq++
                speakBeastWithTone(
                    reply,
                    if (hive?.decision == com.example.central.CentralDecision.WAIT) BeastVoiceTone.FIRM_SERIOUS else BeastVoiceTone.CHEERFUL
                )
            }
            BeastVoiceCommand.QueryInsideCandle -> {
                val c = signalViewModel.centralEngineSnapshot?.value
                val activeSig = (signalState as? SignalUiState.Success)?.signal
                val ic = activeSig?.insideCandle ?: c?.insideCandleAnalysis
                val reply = if (ic == null) {
                    "تشريح الشمعة من الداخل جاهز؛ افتح التحليل على أي زوج لحساب النقاط من 100."
                } else {
                    "تشريح الشمعة الحالية: النقاط ${ic.candleScore} من 100 (${if (ic.passesCandleControlGate) "مسموح بالتداول أكبر من 80" else "محظور حتى تتجاوز 80"}). " +
                        "الجسم ${ic.bodyPercent}%، الفتيل العلوي ${ic.upperWickPercent}%، السفلي ${ic.lowerWickPercent}% (${ic.pressure.arabicLabel}). " +
                        "الحجم ${String.format(java.util.Locale.US, "%.2f", ic.volumeRatio)} ضعف المتوسط${if (ic.isWhaleActivity) " مع نشاط حيتان" else ""}، " +
                        "وتوقع الشمعة القادمة: ${ic.nextCandlePrediction.arabicTitle}."
                }
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = "تشريح الشمعة من الداخل"
                )
                trickEmotionOverride = when {
                    ic == null -> RobotEmotionState.CALM_BLUE
                    !ic.passesCandleControlGate -> RobotEmotionState.ANGRY_RED
                    ic.nextCandlePrediction == com.example.model.SignalDirection.BULLISH -> RobotEmotionState.HAPPY_GREEN
                    else -> RobotEmotionState.CALM_BLUE
                }
                trickTriggerSeq++
                speakBeastWithTone(
                    reply,
                    if (ic?.passesCandleControlGate == false) BeastVoiceTone.FIRM_SERIOUS else BeastVoiceTone.CALM
                )
            }
            is BeastVoiceCommand.SwitchIndicatorMode -> {
                val targetMode = if (cmd.rsiOnly) IndicatorDisplayMode.RSI_ONLY else IndicatorDisplayMode.ALL
                signalViewModel.setIndicatorDisplayMode(targetMode)
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = if (cmd.rsiOnly) "تفعيل مؤشر RSI فقط" else "استعادة كل المؤشرات"
                )
                trickEmotionOverride = RobotEmotionState.HAPPY_GREEN
                trickTriggerSeq++
                val reply = if (cmd.rsiOnly) {
                    "أبشر يا ملك، حولت الشارت والمؤشرات إلى عرض RSI فقط."
                } else {
                    "حاضر يا ملك، أعدت عرض جميع المؤشرات الفنية بالكامل."
                }
                speakBeastWithTone(reply, BeastVoiceTone.CHEERFUL)
            }
            BeastVoiceCommand.CloseAllTrades -> {
                val hadSimOpen = simulatedTrade != null
                signalViewModel.closeSimulatedTrade()
                beastContext = beastContext.withRecordedCommand(
                    rawTranscript = cleanRaw,
                    commandNameArabic = "إغلاق الصفقات المفتوحة"
                )
                if (multiAgentBotViewModel != null) {
                    multiAgentBotViewModel.closeAllOpenTradesByCommand { botReply ->
                        val finalReply = if (hadSimOpen && botReply.contains("لا توجد صفقات")) {
                            "تم يا ملك، أغلقت الصفقة التجريبية المفتوحة الآن."
                        } else {
                            botReply
                        }
                        activeTrick = RobotActionTrick.JUMP
                        trickEmotionOverride = RobotEmotionState.HAPPY_GREEN
                        trickTriggerSeq++
                        speakBeastWithTone(finalReply, BeastVoiceTone.CHEERFUL)
                    }
                } else {
                    val reply = if (hadSimOpen) {
                        "تم يا ملك، أغلقت الصفقة المفتوحة فوراً."
                    } else {
                        "لا توجد صفقات مفتوحة حالياً لإغلاقها يا ملك."
                    }
                    speakBeastWithTone(reply, BeastVoiceTone.CALM)
                }
            }
            is BeastVoiceCommand.ClarifyIntent -> {
                val spokenText = cmd.suggestion.rawTranscript
                if (companionAiRepository != null && spokenText.isNotBlank()) {
                    beastReplyBubble = "بيست يسمعك ويفكر في الرد..."
                    coroutineScope.launch {
                        val aiResult = companionAiRepository.streamCompanionReply(
                            userMessage = spokenText
                        )
                        val replyText = aiResult.getOrNull()?.takeIf { it.isNotBlank() }
                            ?: BeastCompanionEngine.buildCompanionReply(
                                CompanionIntent(
                                    topic = CompanionTopic.GENERAL_SOCIAL,
                                    rawQuery = spokenText,
                                    isArabic = spokenText.any { it in '\u0600'..'\u06FF' }
                                )
                            ).text
                        beastContext = beastContext.withRecordedCommand(
                            rawTranscript = cleanRaw,
                            commandNameArabic = "محادثة حرة مع القائد"
                        )
                        speakBeastWithTone(replyText, BeastVoiceTone.CHEERFUL)
                    }
                } else {
                    beastContext = beastContext.copy(
                        pendingOptionOne = cmd.suggestion.optionOneCommand,
                        pendingOptionTwo = cmd.suggestion.optionTwoCommand
                    )
                    speakBeast(cmd.suggestion.promptArabic)
                }
            }
        }
    }

    // Autonomous "Beast, take care of everything" multi-screen walkthrough & briefing
    LaunchedEffect(takeCareRoutineTrigger) {
        if (takeCareRoutineTrigger > 0) {
            autonomousRoutineActive = true
            try {
                speakBeast("بيست يتولى كل شيء الآن: فحص الفلاتر والأخبار والسيولة وتجهيز الوكيل المستقل.")
                signalViewModel.refreshNewsShield()
                signalViewModel.refreshSignal(bypassNewsShield = false, silent = true)
                sciFiViewModel.refreshHeatmap()
                sciFiViewModel.scanNewsHunter()

                onNavigateToRoute("safety_filters")
                delay(950L)
                onNavigateToRoute("news_impact")
                delay(950L)
                onNavigateToRoute("the_oracle")
                delay(950L)
                sciFiViewModel.setEagleEyeEnabled(true)
                onNavigateToRoute("live_chart")
                delay(950L)

                multiAgentBotViewModel?.toggleAutonomousMode(enable = true, forceDemoFirst = true)
                onNavigateToRoute("multi_agent_bot")

                val activeSig = (signalState as? SignalUiState.Success)?.signal
                val briefing = if (activeSig != null && !activeSig.isBlockedByGatekeepers) {
                    val totalF = activeSig.safetyFilters.size.coerceAtLeast(5)
                    "اكتمل الفحص الشامل: ${activeSig.instrument.symbol} (${activeSig.safetyPassedCount}/$totalF فلاتر)، البصيرة وعين الصقر جاهزتان، والوكيل المستقل مفعّل على Demo."
                } else {
                    "اكتمل الفحص الشامل: السوق قيد المراقبة، وتم تفعيل الوكيل المستقل على الحساب التجريبي Demo لحمايتك 24/7."
                }
                speakBeast(briefing)
            } finally {
                autonomousRoutineActive = false
            }
        }
    }

    // Global Beast SpeechRecognizer owned at app root (NEVER destroyed on screen navigation!)
    val voiceController = remember(context) {
        BeastVoiceRecognizerController(
            context = context,
            onCommandRecognized = { cmd, raw ->
                lastHeardTranscript = raw
                val pendingProposal = multiAgentBotViewModel?.negotiationProposal?.value
                val norm = com.example.data.audio.normalizeArabicVoiceText(raw)
                when {
                    pendingProposal != null && (norm.contains("نعم") || norm.contains("موافق") || norm.contains("yes") || norm.contains("proceed")) -> {
                        val activeSig = (signalState as? SignalUiState.Success)?.signal
                        val badMarket = BrutalHonestyEngine.isBadOrBlockedSetup(activeSig, marketSentiment) ||
                            newsHunterAlert.hasDanger ||
                            pendingProposal.confidencePercent < 70 ||
                            pendingProposal.filterSummary.contains("❌")
                        if (badMarket) {
                            speakBeastWithTone(HONEST_WRONG_DECISION_ARABIC, BeastVoiceTone.FIRM_SERIOUS)
                        } else {
                            multiAgentBotViewModel.replyNegotiationProceed()
                            speakBeastWithTone(
                                "تم التأكيد يا ملك! الوكيل المنفّذ يفتح الصفقة الآن.",
                                BeastVoiceTone.CHEERFUL
                            )
                        }
                    }
                    pendingProposal != null && (norm.contains("انتظار") || norm.contains("انتظر") || norm.contains("wait")) -> {
                        multiAgentBotViewModel.replyNegotiationWait()
                        speakBeast("حسناً، سينتظر الوكيل التفاوضي حتى تصل الثقة إلى خمسة وثمانين بالمئة فأكثر.")
                    }
                    else -> {
                        recordAndExecute(cmd, raw)
                    }
                }
            },
            onTranscriptUpdate = { txt ->
                lastHeardTranscript = txt
            },
            onListeningChanged = { listening ->
                isBeastListening = listening
            },
            onAvailabilityError = { err ->
                voiceAvailabilityMessage = err
            },
            contextProvider = { beastContext },
            echoChecker = { transcript -> audioEngine.isLikelyEchoOfAppSpeech(transcript) },
            onVocalSentimentDetected = { sentiment, raw ->
                vocalStressScore = sentiment.stressScore
                sciFiViewModel.updateVocalStressScore(sentiment.stressScore, sentiment.isStressed)
                val companionMatch = BeastCompanionEngine.detectCompanionIntent(raw)
                if (companionMatch?.topic != CompanionTopic.EMOTIONAL_SUPPORT) {
                    val calmMessage = "$DIGITAL_TWIN_STRESS_STOP_ARABIC — ${sentiment.messageForTranscript(raw)}"
                    sentimentWarningMessage = calmMessage
                    speakBeast(calmMessage)
                }
            }
        )
    }

    // Mute mic while speaking + 2s echo cooldown across ALL screens
    LaunchedEffect(isAppSpeaking) {
        voiceController.onAppSpeechStateChanged(isAppSpeaking)
    }

    // Release ONLY when entire SignalRadarApp leaves composition
    DisposableEffect(voiceController) {
        onDispose {
            voiceController.release()
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            voiceAvailabilityMessage = null
            beastHandsFreeArmed = true
            voiceController.startContinuousListening()
        } else {
            beastHandsFreeArmed = false
            voiceAvailabilityMessage = "يرجى السماح بصلاحية الميكروفون لتشغيل بيست بدون كبس."
        }
    }

    fun activateHandsFree() {
        userPausedHandsFree = false
        if (!beastHandsFreeArmed) {
            beastHandsFreeArmed = true
        }
        if (hasMicPermission) {
            if (!isBeastListening) {
                voiceController.startContinuousListening()
            }
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun toggleHandsFree() {
        if (beastHandsFreeArmed || isBeastListening) {
            userPausedHandsFree = true
            beastHandsFreeArmed = false
            voiceController.stopListening()
        } else {
            activateHandsFree()
        }
    }

    // Supreme Commander: automatically arm hands-free listening so user controls everything by voice without pressing buttons
    LaunchedEffect(hasMicPermission) {
        if (hasMicPermission && !userPausedHandsFree && !beastHandsFreeArmed) {
            activateHandsFree()
        } else if (!hasMicPermission && !autoMicRequestedOnce) {
            autoMicRequestedOnce = true
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Speak generated signal or follow-up answer globally regardless of active tab
    LaunchedEffect(signalState, pendingVoiceAnnouncement, pendingFollowUpTopic, requestSeq) {
        val success = signalState as? SignalUiState.Success ?: return@LaunchedEffect
        val followTopic = pendingFollowUpTopic
        if (followTopic != null && (pendingFollowUpSymbol == null || success.signal.instrument.symbol == pendingFollowUpSymbol)) {
            pendingFollowUpTopic = null
            pendingFollowUpSymbol = null
            lastAnnouncedSeq = requestSeq
            speakBeast(buildBeastFollowUpReply(followTopic, success.signal))
        } else if (pendingVoiceAnnouncement && (pendingAnalyzeSymbol == null || success.signal.instrument.symbol == pendingAnalyzeSymbol) && lastAnnouncedSeq != requestSeq) {
            pendingVoiceAnnouncement = false
            pendingAnalyzeSymbol = null
            lastAnnouncedSeq = requestSeq
            delay(1550L)
            speakSignalSummary(success.signal)
        }
    }

    val currentActiveSignal = (signalState as? SignalUiState.Success)?.signal
    val resolvedEmotion = BrutalHonestyEngine.resolveRobotEmotion(
        signal = currentActiveSignal,
        sentiment = marketSentiment,
        hasUserMistakeOrOpposition = isHonestyOppositionActive ||
            (honestyOppositionEvent?.second?.isApproved == false),
        hasDangerNews = newsHunterAlert.hasDanger,
        isWaitingOrIdle = currentActiveSignal == null && !isBeastListening && !isAppSpeaking
    )

    val uiState = GlobalBeastUiState(
        isListening = isBeastListening,
        isAppSpeaking = isAppSpeaking,
        handsFreeArmed = beastHandsFreeArmed,
        replyBubble = beastReplyBubble,
        lastHeardTranscript = lastHeardTranscript,
        voiceAvailabilityMessage = voiceAvailabilityMessage,
        currentRoute = beastContext.currentRoute,
        currentScreenLabelArabic = beastContext.currentScreenLabelArabic,
        recentCommandLabels = beastContext.recentCommands.map { it.commandNameArabic },
        sentimentWarningMessage = sentimentWarningMessage,
        vocalStressScore = vocalStressScore,
        autonomousRoutineActive = autonomousRoutineActive,
        activeVoiceTone = activeVoiceTone,
        activeEmotion = trickEmotionOverride ?: resolvedEmotion,
        isHonestyOppositionActive = isHonestyOppositionActive,
        activeTrick = activeTrick,
        trickTriggerSeq = trickTriggerSeq,
        workspaceTypingTriggerSeq = workspaceTypingTriggerSeq,
        trickEmotionOverride = trickEmotionOverride,
        indicatorDisplayMode = indicatorDisplayMode,
        lastCommandTrace = lastCommandTrace
    )

    fun submitTextCommand(rawText: String) {
        val clean = rawText.trim()
        if (clean.isEmpty()) return
        lastHeardTranscript = clean
        val parsed = parseBeastVoiceCommand(clean, beastContext)
            ?: BeastVoiceCommand.ClarifyIntent(buildBeastFallbackSuggestion(clean, beastContext))
        recordAndExecute(parsed, clean, CommandInputSource.TEXT)
    }

    return GlobalBeastAgentHandle(
        uiState = uiState,
        showDetailedWhy = showDetailedWhy,
        onSetShowDetailedWhy = { showDetailedWhy = it },
        activateHandsFree = ::activateHandsFree,
        toggleHandsFree = ::toggleHandsFree,
        speakBeast = ::speakBeast,
        speakBeastWithTone = { txt, tone -> speakBeastWithTone(txt, tone) },
        speakSignalSummary = ::speakSignalSummary,
        prepareVoiceSignalAnnouncement = { announce ->
            requestSeq++
            pendingAnalyzeSymbol = null
            pendingVoiceAnnouncement = announce
        },
        runTakeCareOfEverything = {
            val cmd = BeastVoiceCommand.TakeCareOfEverything
            val plan = SupremeCommanderEngine.buildDispatchPlan(cmd)
            pendingTraceContext = Triple("تولّ الأمر بالكامل", CommandInputSource.TEXT, plan)
            multiAgentBotViewModel?.dispatchAgentDirective(plan)
            takeCareRoutineTrigger++
        },
        dismissSentimentWarning = {
            sentimentWarningMessage = null
        },
        triggerRobotTrick = { trick, customSpeech ->
            val outcome = RobotAnimationEngine.buildTrickOutcome(trick, isArabic = true)
            activeTrick = trick
            trickEmotionOverride = outcome.emotionOverride
            trickTriggerSeq++
            val speech = customSpeech ?: outcome.spokenReplyArabic
            if (speech.isNotBlank()) {
                speakBeastWithTone(speech, outcome.voiceTone)
            }
        },
        triggerAnalyzeGoldInRoom = {
            recordAndExecute(
                BeastVoiceCommand.AnalyzePair(symbol = "XAU/USD", timeframe = Timeframe.M15),
                "تحليل الذهب 15 دقيقة",
                CommandInputSource.TEXT
            )
        },
        submitTextCommand = ::submitTextCommand
    )
}
