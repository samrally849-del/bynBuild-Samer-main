package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.background.BeastNotificationHelper
import com.example.central.CentralDecision
import com.example.data.audio.BeastVoiceTone
import com.example.data.audio.CommandCenterAudioEngine
import com.example.data.local.AppSettings
import com.example.domain.AGENT_ROOM_ROYAL_GREETING_ARABIC
import com.example.domain.AgentRoomEngine
import com.example.domain.BeastCompanionEngine
import com.example.domain.BrutalHonestyEngine
import com.example.domain.CompanionIntent
import com.example.domain.CompanionTopic
import com.example.domain.HONEST_CHOPPY_REFUSAL_ARABIC
import com.example.domain.RobotActionTrick
import com.example.domain.RobotAnimationEngine
import com.example.domain.RobotEmotionState
import com.example.domain.WorkspaceCommandPhase
import com.example.model.SignalDirection
import com.example.ui.components.CinematicAgentWorkspace
import com.example.ui.components.GlobalBeastAgentHandle
import com.example.ui.media.AgentAvatarRole
import com.example.ui.media.RobotAvatarProcessor
import com.example.ui.theme.AnalystCyanBlue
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
import com.example.ui.theme.ExecutorDeepBlue
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GuardianLightBlue
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.MultiAgentBotViewModel
import com.example.ui.viewmodel.SciFiViewModel
import com.example.ui.viewmodel.SignalEngineViewModel
import com.example.ui.viewmodel.SignalUiState
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

private data class AgentStationSpec(
    val role: AgentAvatarRole,
    val badgeTitle: String,
    val subtitle: String,
    val accentColor: Color,
    val defaultDrawableRes: Int,
    val customPath: String,
    val liveStatusLabel: String,
    val idleBubbleText: String,
    val openModuleLabel: String,
    val speakBriefingText: String,
    val onOpenModule: () -> Unit
)

@Composable
fun AgentRoomScreen(
    appSettings: AppSettings,
    signalViewModel: SignalEngineViewModel,
    sciFiViewModel: SciFiViewModel,
    multiAgentBotViewModel: MultiAgentBotViewModel,
    audioEngine: CommandCenterAudioEngine,
    beastAgent: GlobalBeastAgentHandle,
    hasCompletedInitialGreeting: Boolean,
    onMarkInitialGreetingDone: () -> Unit,
    onOpenSignalEngine: () -> Unit,
    onOpenMultiAgentBot: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSciFiHub: () -> Unit,
    onToggleSentinel24x7: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val roomContext = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleSentinel24x7(true)
            beastAgent.speakBeastWithTone(
                "تم تفعيل الحارس الليلي 24 ساعة وإشعارات الهاتف بنجاح يا ملك.",
                BeastVoiceTone.CHEERFUL
            )
        }
    }
    val analystSnapshot by multiAgentBotViewModel.analystAgentState.collectAsStateWithLifecycle()
    val executorSnapshot by multiAgentBotViewModel.executorAgentState.collectAsStateWithLifecycle()
    val guardianSnapshot by multiAgentBotViewModel.guardianAgentState.collectAsStateWithLifecycle()
    val signalState by signalViewModel.signalState.collectAsStateWithLifecycle()
    val marketSentiment by signalViewModel.marketSentiment.collectAsStateWithLifecycle()
    val honestyOppositionEvent by signalViewModel.honestyOppositionEvent.collectAsStateWithLifecycle()
    val nightVision by signalViewModel.nightVisionState.collectAsStateWithLifecycle()
    val newsHunterAlert by sciFiViewModel.newsHunterAlert.collectAsStateWithLifecycle()
    val isSpeaking by audioEngine.isSpeaking.collectAsStateWithLifecycle()
    val lastSpokenText by audioEngine.lastSpokenText.collectAsStateWithLifecycle()
    val activeVoiceTone by audioEngine.activeVoiceTone.collectAsStateWithLifecycle()
    val selfAwareness by sciFiViewModel.selfAwarenessProfile.collectAsStateWithLifecycle()
    val centralSnapshot by signalViewModel.centralEngineSnapshot?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(null) }

    var selectedRole by remember { mutableStateOf(AgentAvatarRole.ANALYST) }

    val beastState = beastAgent.uiState
    val activeSpeechText = remember(lastSpokenText, beastState.replyBubble, isSpeaking) {
        if (isSpeaking && lastSpokenText.isNotBlank()) {
            lastSpokenText
        } else {
            beastState.replyBubble.ifBlank { lastSpokenText }
        }
    }

    val isRoyalGreetingActive = remember(activeSpeechText) {
        AgentRoomEngine.isRoyalGreetingPhrase(activeSpeechText)
    }

    val resolvedSpeakingRole = remember(activeSpeechText, selectedRole) {
        AgentRoomEngine.resolveSpeakingAgentRole(activeSpeechText, selectedRole)
    }

    val activeSignal = (signalState as? SignalUiState.Success)?.signal
    val roomEmotion = remember(
        activeSignal,
        marketSentiment,
        honestyOppositionEvent,
        beastState.isHonestyOppositionActive,
        newsHunterAlert.hasDanger,
        nightVision.isWatchmanMode,
        isSpeaking,
        beastState.isListening
    ) {
        BrutalHonestyEngine.resolveRobotEmotion(
            signal = activeSignal,
            sentiment = marketSentiment,
            hasUserMistakeOrOpposition = beastState.isHonestyOppositionActive ||
                (honestyOppositionEvent?.second?.isApproved == false),
            hasDangerNews = newsHunterAlert.hasDanger,
            isWaitingOrIdle = (activeSignal == null || nightVision.isWatchmanMode) &&
                !isSpeaking && !beastState.isListening
        )
    }

    val effectiveEmotion = beastState.trickEmotionOverride ?: roomEmotion
    val emotionAccentColor = when (effectiveEmotion) {
        RobotEmotionState.ANGRY_RED -> BearishRed
        RobotEmotionState.HAPPY_GREEN -> BullishGreen
        RobotEmotionState.CALM_BLUE -> AnalystCyanBlue
    }
    val emotionContainerColor = when (effectiveEmotion) {
        RobotEmotionState.ANGRY_RED -> BearishContainer
        RobotEmotionState.HAPPY_GREEN -> BullishContainer
        RobotEmotionState.CALM_BLUE -> ObsidianBg
    }

    var isTypingHoldActive by remember { mutableStateOf(false) }
    LaunchedEffect(beastState.workspaceTypingTriggerSeq) {
        if (beastState.workspaceTypingTriggerSeq > 0L) {
            isTypingHoldActive = true
            delay(1800L)
            isTypingHoldActive = false
        }
    }

    val workspacePhase = remember(signalState, isSpeaking, isTypingHoldActive) {
        RobotAnimationEngine.resolveWorkspacePhase(
            isAnalyzingSignal = signalState is SignalUiState.Loading,
            isSpeakingNow = isSpeaking,
            isTypingHoldActive = isTypingHoldActive
        )
    }
    val liveCandles = (signalState as? SignalUiState.Success)?.candles.orEmpty()

    LaunchedEffect(Unit) {
        if (!hasCompletedInitialGreeting) {
            onMarkInitialGreetingDone()
            selectedRole = AgentAvatarRole.ANALYST
            beastAgent.speakBeastWithTone(AGENT_ROOM_ROYAL_GREETING_ARABIC, BeastVoiceTone.CHEERFUL)
        }
    }

    val liveSignalSummary = when (val s = signalState) {
        is SignalUiState.Success -> {
            val sig = s.signal
            if (BrutalHonestyEngine.isChoppyMarket(sig, marketSentiment)) {
                "$HONEST_CHOPPY_REFUSAL_ARABIC (${sig.instrument.symbol})"
            } else {
                "${sig.instrument.symbol} • ${sig.direction.arabicTitle} (${sig.confidencePercent}%)"
            }
        }
        is SignalUiState.Loading -> "جاري مسح السوق..."
        is SignalUiState.Error -> "في انتظار تحديث السوق"
    }

    val analystBriefing = when (val s = signalState) {
        is SignalUiState.Success -> {
            val sig = s.signal
            if (BrutalHonestyEngine.isChoppyMarket(sig, marketSentiment)) {
                "$HONEST_CHOPPY_REFUSAL_ARABIC — أنا المحلل وأرفض إعطاء إشارة في سوق متذبذب."
            } else if (sig.isBlockedByGatekeepers) {
                val totalF = sig.safetyFilters.size.coerceAtLeast(5)
                "لا، الفلاتر غير مكتملة (${sig.safetyPassedCount} من $totalF) — لا تتداول حالياً."
            } else {
                "أنا المحلل. نراقب ${sig.instrument.arabicName}، الاتجاه ${sig.direction.arabicTitle} بثقة ${sig.confidencePercent} بالمئة."
            }
        }
        else -> "أنا المحلل، أراقب السيولة والمؤشرات الثمانية على مدار الساعة يا ملك."
    }
    val executorBriefing = if (BrutalHonestyEngine.isBadOrBlockedSetup(activeSignal, marketSentiment)) {
        "$HONEST_CHOPPY_REFUSAL_ARABIC — أنا المنفذ ولن أفتح أي صفقة على وضع غير آمن."
    } else {
        "أنا المنفذ، ${executorSnapshot.statusLabelArabic}. ${executorSnapshot.detailArabic}"
    }
    val guardianBriefing = if (nightVision.isWatchmanMode) {
        "أنا الحارس. ${nightVision.messageArabic}"
    } else if (newsHunterAlert.hasDanger) {
        "يا ملك، هناك خبر خطير قادم، لا تتداول الآن! أنا الحارس أحمي رأس مالك."
    } else {
        "أنا الحارس، ${guardianSnapshot.statusLabelArabic}. أؤمن أرباحك عند 50 و80 بالمئة وأحمي رأس المال."
    }

    val stations = listOf(
        AgentStationSpec(
            role = AgentAvatarRole.ANALYST,
            badgeTitle = "المحلل • Analyst",
            subtitle = "الروبوت 1 (أزرق/أبيض)",
            accentColor = AnalystCyanBlue,
            defaultDrawableRes = R.drawable.robot_analyst_default,
            customPath = appSettings.analystAvatarPath,
            liveStatusLabel = analystSnapshot.statusLabelArabic,
            idleBubbleText = "$liveSignalSummary — ${analystSnapshot.detailArabic}",
            openModuleLabel = "شاشة المحلل",
            speakBriefingText = analystBriefing,
            onOpenModule = onOpenSignalEngine
        ),
        AgentStationSpec(
            role = AgentAvatarRole.EXECUTOR,
            badgeTitle = "المنفذ • Executor",
            subtitle = "الروبوت 2 (أزرق داكن)",
            accentColor = ExecutorDeepBlue,
            defaultDrawableRes = R.drawable.robot_executor_default,
            customPath = appSettings.executorAvatarPath,
            liveStatusLabel = executorSnapshot.statusLabelArabic,
            idleBubbleText = executorSnapshot.detailArabic,
            openModuleLabel = "بوت التنفيذ",
            speakBriefingText = executorBriefing,
            onOpenModule = onOpenMultiAgentBot
        ),
        AgentStationSpec(
            role = AgentAvatarRole.GUARDIAN,
            badgeTitle = "الحارس • Guardian",
            subtitle = "الروبوت 3 (أزرق فاتح)",
            accentColor = GuardianLightBlue,
            defaultDrawableRes = R.drawable.robot_guardian_default,
            customPath = appSettings.guardianAvatarPath,
            liveStatusLabel = if (nightVision.isWatchmanMode) "وضع الحارس الليلي" else guardianSnapshot.statusLabelArabic,
            idleBubbleText = if (nightVision.isWatchmanMode) nightVision.messageArabic else guardianSnapshot.detailArabic,
            openModuleLabel = "الحماية والمستقبل",
            speakBriefingText = guardianBriefing,
            onOpenModule = onOpenSciFiHub
        )
    )

    val scrollState = rememberScrollState()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ObsidianBg,
                        ObsidianSurface,
                        ObsidianBg
                    )
                )
            )
            .drawBehind {
                // Subtle futuristic cyber-floor grid
                val step = 44.dp.toPx()
                val gridColor = BorderSubtle.copy(alpha = 0.28f)
                var x = 0f
                while (x <= size.width) {
                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                    x += step
                }
                var y = 0f
                while (y <= size.height) {
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    y += step
                }
            }
            .testTag("agent_room_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWideSideBySide = maxWidth >= 560.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1100.dp)
                .verticalScroll(scrollState)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Room Header & Quick Controls
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = CardDark.copy(alpha = 0.92f),
                border = BorderStroke(
                    1.2.dp,
                    if (isRoyalGreetingActive) GoldAccent else if (isSpeaking) EmeraldTeal else BorderSubtle
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = EmeraldTealSoft,
                                border = BorderStroke(1.dp, EmeraldTeal),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Groups,
                                        contentDescription = null,
                                        tint = EmeraldTeal,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "غرفة الوكلاء • Agent Room",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = selfAwareness.identityGreetingArabic,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = when {
                                isRoyalGreetingActive -> GoldAccent.copy(alpha = 0.16f)
                                isSpeaking -> EmeraldTealSoft
                                beastState.isListening -> BullishContainer
                                else -> ObsidianBg
                            },
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isRoyalGreetingActive -> GoldAccent
                                    isSpeaking -> EmeraldTeal
                                    beastState.isListening -> BullishGreen
                                    else -> BorderSubtle
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = when {
                                        isRoyalGreetingActive -> Icons.Rounded.WavingHand
                                        isSpeaking -> Icons.Rounded.GraphicEq
                                        beastState.isListening -> Icons.Rounded.Mic
                                        else -> Icons.Rounded.SmartToy
                                    },
                                    contentDescription = null,
                                    tint = when {
                                        isRoyalGreetingActive -> GoldAccent
                                        isSpeaking -> EmeraldTeal
                                        beastState.isListening -> BullishGreen
                                        else -> TextSecondary
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        isRoyalGreetingActive && isSpeaking -> "تحية الملك"
                                        isSpeaking -> "بيست يتحدث"
                                        beastState.isListening -> "يستمع لك"
                                        else -> "في الخدمة"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Emotional Expression & Voice Tone Live Status Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = emotionContainerColor,
                            border = BorderStroke(1.dp, emotionAccentColor),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("agent_room_emotion_badge")
                        ) {
                            Text(
                                text = "المزاج: ${roomEmotion.arabicLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = emotionAccentColor,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ObsidianBg,
                            border = BorderStroke(1.dp, BorderSubtle),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("agent_room_voice_tone_badge")
                        ) {
                            Text(
                                text = activeVoiceTone.arabicLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }

                    centralSnapshot?.let { central ->
                        val centralColor = when (central.decision) {
                            CentralDecision.BUY -> BullishGreen
                            CentralDecision.SELL -> BearishRed
                            CentralDecision.WAIT -> GoldAccent
                        }
                        val hive = central.hiveMindReport
                        val candleScore = central.insideCandleAnalysis?.candleScore ?: hive?.candleScore ?: 0
                        val hiveSummaryText = if (hive != null) {
                            "🧠 العقل الجمعي: ${hive.decision.name} (${hive.agreeingCount}/10 • ${hive.confidencePercent}%) • شمعة $candleScore/100"
                        } else {
                            "🧠 المحرك المركزي: ${central.decision.name} • ${central.weightedConfidencePercent}% (${central.passedFiltersCount}/${central.totalFiltersCount})"
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ObsidianBg,
                            border = BorderStroke(1.dp, centralColor.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { beastAgent.submitTextCommand("العقل الجمعي") }
                                .testTag("agent_room_central_engine_strip")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = hiveSummaryText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = centralColor,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "تعلّم: ${central.totalLearnedTrades} • ${if (central.autoExecutionEnabled) "آلي ✅" else "مراقبة"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldTeal,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Primary Room Action Buttons (all >= 48dp touch targets)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { beastAgent.toggleHandsFree() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (beastState.isListening) BullishGreen else EmeraldTeal
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1.1f)
                                .heightIn(min = 48.dp)
                                .testTag("agent_room_voice_button")
                        ) {
                            Icon(
                                imageVector = if (beastState.isListening) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                                contentDescription = "تحدث مع الوكلاء",
                                tint = ObsidianBg,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (beastState.isListening) "أسمعك الآن..." else "تحدّث معهم",
                                color = ObsidianBg,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                selectedRole = AgentAvatarRole.ANALYST
                                beastAgent.speakBeastWithTone(
                                    AGENT_ROOM_ROYAL_GREETING_ARABIC,
                                    BeastVoiceTone.CHEERFUL
                                )
                            },
                            border = BorderStroke(1.2.dp, GoldAccent),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("agent_room_royal_greeting_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WavingHand,
                                contentDescription = "تحية الملك",
                                tint = GoldAccent,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "أهلاً بك يا ملك",
                                color = GoldAccent,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                fontSize = 12.sp
                            )
                        }

                        OutlinedButton(
                            onClick = onOpenSettings,
                            border = BorderStroke(1.dp, BorderGlow.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("agent_room_upload_avatars_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = "رفع صور الروبوتات",
                                tint = EmeraldTeal,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Brutally Honest Trade Proposal Buttons (Opposes wrong / choppy trades immediately)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                selectedRole = AgentAvatarRole.EXECUTOR
                                val verdict = signalViewModel.tryOpenHonestSimulatedTrade(
                                    requestedDirection = SignalDirection.BULLISH,
                                    hasDangerNews = newsHunterAlert.hasDanger
                                )
                                beastAgent.speakBeastWithTone(
                                    verdict.spokenVerdictArabic,
                                    verdict.voiceTone
                                )
                            },
                            border = BorderStroke(1.dp, BullishGreen.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("agent_room_test_buy_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TrendingUp,
                                contentDescription = "استشارة فتح شراء",
                                tint = BullishGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "استشارة شراء",
                                color = BullishGreen,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                selectedRole = AgentAvatarRole.EXECUTOR
                                val verdict = signalViewModel.tryOpenHonestSimulatedTrade(
                                    requestedDirection = SignalDirection.BEARISH,
                                    hasDangerNews = newsHunterAlert.hasDanger
                                )
                                beastAgent.speakBeastWithTone(
                                    verdict.spokenVerdictArabic,
                                    verdict.voiceTone
                                )
                            },
                            border = BorderStroke(1.dp, BearishRed.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("agent_room_test_sell_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TrendingDown,
                                contentDescription = "استشارة فتح بيع",
                                tint = BearishRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "استشارة بيع",
                                color = BearishRed,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                    }

                    // Social Companion (Jokes, Support) & 24/7 Sentinel Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                selectedRole = AgentAvatarRole.ANALYST
                                val jokeReply = BeastCompanionEngine.buildCompanionReply(
                                    CompanionIntent(
                                        topic = CompanionTopic.JOKE_HUMOR,
                                        rawQuery = "احكي لي نكتة",
                                        isArabic = true
                                    )
                                )
                                beastAgent.speakBeastWithTone(jokeReply.text, jokeReply.voiceTone)
                            },
                            border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("agent_room_joke_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SentimentVerySatisfied,
                                contentDescription = "نكتة وتسلية",
                                tint = GoldAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "نكتة بيست",
                                color = GoldAccent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                selectedRole = AgentAvatarRole.GUARDIAN
                                val supportReply = BeastCompanionEngine.buildCompanionReply(
                                    CompanionIntent(
                                        topic = CompanionTopic.EMOTIONAL_SUPPORT,
                                        rawQuery = "أنا متوتر",
                                        isArabic = true
                                    )
                                )
                                beastAgent.speakBeastWithTone(supportReply.text, supportReply.voiceTone)
                            },
                            border = BorderStroke(1.dp, EmeraldTeal.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("agent_room_comfort_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = "دعم معنوي",
                                tint = EmeraldTeal,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "دعم معنوي",
                                color = EmeraldTeal,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                maxLines = 1
                            )
                        }

                        val is24x7On = appSettings.sentinel24x7ServiceEnabled
                        OutlinedButton(
                            onClick = {
                                val next = !is24x7On
                                if (next && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !BeastNotificationHelper.hasNotificationPermission(roomContext)
                                ) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onToggleSentinel24x7(next)
                                    val msg = if (next) {
                                        "تم تفعيل المراقبة 24/7 وإشعارات الهاتف وتيليجرام."
                                    } else {
                                        "تم إيقاف خدمة المراقبة المستمرة في الشريط العلوي."
                                    }
                                    beastAgent.speakBeastWithTone(msg, BeastVoiceTone.CALM)
                                }
                            },
                            border = BorderStroke(
                                1.dp,
                                if (is24x7On) BullishGreen else BorderSubtle
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("agent_room_24x7_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = "تبديل مراقبة 24/7",
                                tint = if (is24x7On) BullishGreen else TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (is24x7On) "24/7 نشط" else "تفعيل 24/7",
                                color = if (is24x7On) BullishGreen else TextSecondary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                maxLines = 1
                            )
                        }
                    }

                    if (beastState.lastHeardTranscript.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ObsidianBg,
                            border = BorderStroke(1.dp, BorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = BullishGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "سمعتك: «${beastState.lastHeardTranscript}»",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Supreme Commander Hierarchical Console: Voice OR Text -> Beast -> Agents -> Execution -> User
                    var commanderTextInput by remember { mutableStateOf("") }
                    val quickCommanderChips = remember {
                        listOf(
                            "العقل الجمعي",
                            "تشريح الشمعة",
                            "شغل البوتات",
                            "طفي البوتات",
                            "المحرك المركزي",
                            "كم ربحنا اليوم؟",
                            "استخدم RSI فقط",
                            "رجع كل المؤشرات",
                            "اغلق الصفقات"
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, EmeraldTeal.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("supreme_commander_console")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "👑 القائد الأعلى (أنت ← بيست ← المحلل / المنفذ / الحارس ← التنفيذ)",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedTextField(
                                    value = commanderTextInput,
                                    onValueChange = { commanderTextInput = it },
                                    placeholder = {
                                        Text(
                                            text = "اكتب أو تكلّم مع بيست (مثال: شغل البوتات)...",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                    keyboardActions = KeyboardActions(
                                        onSend = {
                                            val clean = commanderTextInput.trim()
                                            if (clean.isNotEmpty()) {
                                                beastAgent.submitTextCommand(clean)
                                                commanderTextInput = ""
                                            }
                                        }
                                    ),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = EmeraldTeal,
                                        unfocusedBorderColor = BorderSubtle,
                                        focusedTextColor = TextPrimary,
                                        unfocusedTextColor = TextPrimary,
                                        focusedContainerColor = CardDark,
                                        unfocusedContainerColor = CardDark
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("supreme_commander_text_input")
                                )
                                Button(
                                    onClick = {
                                        val clean = commanderTextInput.trim()
                                        if (clean.isNotEmpty()) {
                                            beastAgent.submitTextCommand(clean)
                                            commanderTextInput = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("supreme_commander_send_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "إرسال الأمر لبيست",
                                        tint = ObsidianBg,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(quickCommanderChips) { chipCmd ->
                                    Surface(
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(50))
                                            .clickable { beastAgent.submitTextCommand(chipCmd) }
                                            .testTag("commander_chip_$chipCmd"),
                                        shape = RoundedCornerShape(50),
                                        color = CardDark,
                                        border = BorderStroke(1.dp, EmeraldTeal.copy(alpha = 0.55f))
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = chipCmd,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EmeraldTeal,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            beastState.lastCommandTrace?.let { trace ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = CardDark,
                                    border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.6f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("supreme_commander_trace_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = trace.stage1UserToBeastArabic,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = trace.stage2BeastToAgentsArabic,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AnalystCyanBlue,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = trace.stage3AgentsExecutionArabic,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldTeal
                                        )
                                        Text(
                                            text = trace.stage4BeastToUserArabic,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BullishGreen,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Cinematic Futuristic Command Center Office Scene (Static Backdrop + Live Candlestick HUD + Animated State GIFs)
            CinematicAgentWorkspace(
                appSettings = appSettings,
                phase = workspacePhase,
                emotion = effectiveEmotion,
                activeTrick = beastState.activeTrick,
                trickTriggerSeq = beastState.trickTriggerSeq,
                isSpeakingNow = isSpeaking,
                isListeningNow = beastState.isListening,
                speechText = activeSpeechText,
                activeSignal = activeSignal,
                candles = liveCandles,
                onAnalyzeGoldClick = {
                    selectedRole = AgentAvatarRole.ANALYST
                    beastAgent.triggerAnalyzeGoldInRoom()
                },
                onTriggerTrick = { trick ->
                    beastAgent.triggerRobotTrick(trick, null)
                }
            )

            // 3 Robot Agents Stage (Side-by-side on wide screens, cleanly stacked on compact mobile)
            val isAnalyzingPhase = workspacePhase == WorkspaceCommandPhase.ANALYZING_TYPING
            if (isWideSideBySide) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("agent_room_row_layout"),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    stations.forEach { spec ->
                        val isActiveSpeaker = (isSpeaking && resolvedSpeakingRole == spec.role) ||
                            (!isSpeaking && selectedRole == spec.role && activeSpeechText.isNotBlank())
                        val showSpeechBubble = isActiveSpeaker || isRoyalGreetingActive
                        val bubbleText = when {
                            isRoyalGreetingActive && isActiveSpeaker -> activeSpeechText
                            isRoyalGreetingActive -> "أهلاً بك يا ملك! أنا ${spec.badgeTitle.substringBefore("•").trim()} في خدمتك 👋"
                            isActiveSpeaker && activeSpeechText.isNotBlank() -> activeSpeechText
                            else -> spec.idleBubbleText
                        }
                        RobotAgentStageCard(
                            spec = spec,
                            emotion = effectiveEmotion,
                            activeTrick = if (selectedRole == spec.role || beastState.activeTrick == RobotActionTrick.BACKFLIP) {
                                beastState.activeTrick
                            } else {
                                RobotActionTrick.NONE
                            },
                            trickTriggerSeq = beastState.trickTriggerSeq,
                            bubbleText = bubbleText,
                            isBubbleHighlighted = showSpeechBubble,
                            isSpeakingNow = isSpeaking && (resolvedSpeakingRole == spec.role || isRoyalGreetingActive),
                            isListeningNow = beastState.isListening,
                            isAnalyzingNow = isAnalyzingPhase,
                            typingGifPath = appSettings.robotStateTypingPath,
                            isWavingNow = isRoyalGreetingActive,
                            isSelected = selectedRole == spec.role,
                            onTapRobot = {
                                selectedRole = spec.role
                                beastAgent.speakBeast(spec.speakBriefingText)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("agent_room_stacked_layout"),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    stations.forEach { spec ->
                        val isActiveSpeaker = (isSpeaking && resolvedSpeakingRole == spec.role) ||
                            (!isSpeaking && selectedRole == spec.role && activeSpeechText.isNotBlank())
                        val showSpeechBubble = isActiveSpeaker || isRoyalGreetingActive
                        val bubbleText = when {
                            isRoyalGreetingActive && isActiveSpeaker -> activeSpeechText
                            isRoyalGreetingActive -> "أهلاً بك يا ملك! أنا ${spec.badgeTitle.substringBefore("•").trim()} في خدمتك 👋"
                            isActiveSpeaker && activeSpeechText.isNotBlank() -> activeSpeechText
                            else -> spec.idleBubbleText
                        }
                        RobotAgentStageCard(
                            spec = spec,
                            emotion = effectiveEmotion,
                            activeTrick = if (selectedRole == spec.role || beastState.activeTrick == RobotActionTrick.BACKFLIP) {
                                beastState.activeTrick
                            } else {
                                RobotActionTrick.NONE
                            },
                            trickTriggerSeq = beastState.trickTriggerSeq,
                            bubbleText = bubbleText,
                            isBubbleHighlighted = showSpeechBubble,
                            isSpeakingNow = isSpeaking && (resolvedSpeakingRole == spec.role || isRoyalGreetingActive),
                            isListeningNow = beastState.isListening,
                            isAnalyzingNow = isAnalyzingPhase,
                            typingGifPath = appSettings.robotStateTypingPath,
                            isWavingNow = isRoyalGreetingActive,
                            isSelected = selectedRole == spec.role,
                            onTapRobot = {
                                selectedRole = spec.role
                                beastAgent.speakBeast(spec.speakBriefingText)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Room Footer Navigation Shortcuts
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = CardDark.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onOpenSignalEngine,
                        border = BorderStroke(1.dp, AnalystCyanBlue.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = AnalystCyanBlue, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("المحرك", color = AnalystCyanBlue, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = onOpenMultiAgentBot,
                        border = BorderStroke(1.dp, ExecutorDeepBlue.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.SmartToy, contentDescription = null, tint = ExecutorDeepBlue, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("بوت Deriv", color = ExecutorDeepBlue, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = onOpenSciFiHub,
                        border = BorderStroke(1.dp, GuardianLightBlue.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = GuardianLightBlue, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("المستقبل", color = GuardianLightBlue, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun RobotAgentStageCard(
    spec: AgentStationSpec,
    emotion: RobotEmotionState,
    activeTrick: RobotActionTrick,
    trickTriggerSeq: Long,
    bubbleText: String,
    isBubbleHighlighted: Boolean,
    isSpeakingNow: Boolean,
    isListeningNow: Boolean,
    isAnalyzingNow: Boolean,
    typingGifPath: String,
    isWavingNow: Boolean,
    isSelected: Boolean,
    onTapRobot: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val gifImageLoader = remember(context) { RobotAvatarProcessor.createGifImageLoader(context) }
    val infiniteTransition = rememberInfiniteTransition(label = "robot_${spec.role.storageKey}")

    val floatOffsetDp by infiniteTransition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_${spec.role.storageKey}"
    )

    val blinkClock by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "blink_${spec.role.storageKey}"
    )
    val eyeOpenScale = if (blinkClock in 0.90f..0.95f) 0.15f else 1f

    val speechPulse by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 360, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "speech_pulse_${spec.role.storageKey}"
    )

    val waveRotation by infiniteTransition.animateFloat(
        initialValue = -7.5f,
        targetValue = 7.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 340, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wave_rot_${spec.role.storageKey}"
    )

    val listeningSonar by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "listen_sonar_${spec.role.storageKey}"
    )

    val trickJumpY = remember { Animatable(0f) }
    val trickYawDeg = remember { Animatable(0f) }
    val trickPitchDeg = remember { Animatable(0f) }

    LaunchedEffect(trickTriggerSeq, activeTrick) {
        if (trickTriggerSeq == 0L || activeTrick == RobotActionTrick.NONE) return@LaunchedEffect
        trickJumpY.snapTo(0f)
        trickYawDeg.snapTo(0f)
        trickPitchDeg.snapTo(0f)
        when (activeTrick) {
            RobotActionTrick.JUMP -> {
                trickJumpY.animateTo(-42f, tween(210, easing = FastOutSlowInEasing))
                trickJumpY.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow))
            }
            RobotActionTrick.HEAD_SHAKE -> {
                listOf(-18f, 16f, -13f, 10f, -6f, 0f).forEach { deg ->
                    trickYawDeg.animateTo(deg, tween(80, easing = FastOutSlowInEasing))
                }
            }
            RobotActionTrick.SPIN_360 -> {
                trickYawDeg.animateTo(360f, tween(760, easing = FastOutSlowInEasing))
                trickYawDeg.snapTo(0f)
            }
            RobotActionTrick.BACKFLIP -> {
                coroutineScope {
                    launch {
                        trickJumpY.animateTo(-52f, tween(300, easing = FastOutSlowInEasing))
                        trickJumpY.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow))
                    }
                    trickPitchDeg.animateTo(-360f, tween(680, easing = FastOutSlowInEasing))
                }
                trickPitchDeg.snapTo(0f)
            }
            RobotActionTrick.NONE -> Unit
        }
    }

    val scaleTarget = when {
        isWavingNow -> 1.05f
        isSpeakingNow -> 1.04f
        isListeningNow -> 1.02f
        isSelected -> 1.015f
        else -> 1.0f
    }
    val animScale by animateFloatAsState(
        targetValue = scaleTarget,
        animationSpec = spring(dampingRatio = 0.65f),
        label = "scale_${spec.role.storageKey}"
    )

    val emotionColor = when {
        isWavingNow -> GoldAccent
        emotion == RobotEmotionState.ANGRY_RED -> BearishRed
        emotion == RobotEmotionState.HAPPY_GREEN -> BullishGreen
        else -> AnalystCyanBlue
    }

    val activeBorderColor by animateColorAsState(
        targetValue = when {
            isWavingNow -> GoldAccent
            emotion == RobotEmotionState.ANGRY_RED -> BearishRed
            emotion == RobotEmotionState.HAPPY_GREEN -> BullishGreen
            isSpeakingNow -> spec.accentColor
            isListeningNow -> BullishGreen
            isSelected -> spec.accentColor.copy(alpha = 0.75f)
            else -> BorderSubtle
        },
        label = "border_${spec.role.storageKey}"
    )

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable { onTapRobot() }
            .testTag("agent_station_${spec.role.storageKey}"),
        shape = RoundedCornerShape(24.dp),
        color = CardDark.copy(alpha = 0.88f),
        border = BorderStroke(
            if (isSpeakingNow || isWavingNow || isListeningNow || emotion != RobotEmotionState.CALM_BLUE) 1.8.dp else 1.1.dp,
            activeBorderColor
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Role Header Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = spec.badgeTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = spec.accentColor,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = spec.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = spec.accentColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, spec.accentColor.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = if (isSpeakingNow) "يتحدث الآن" else spec.liveStatusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSpeakingNow) TextPrimary else spec.accentColor,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Speech Bubble Directly Above Robot
            RobotSpeechBubble(
                text = bubbleText,
                accentColor = when {
                    isWavingNow -> GoldAccent
                    isSpeakingNow -> spec.accentColor
                    isListeningNow -> BullishGreen
                    else -> spec.accentColor.copy(alpha = 0.7f)
                },
                highlighted = isBubbleHighlighted || isSpeakingNow || isListeningNow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("agent_speech_bubble_${spec.role.storageKey}")
            )

            // Transparent Robot Avatar with Eyes/Mouth Glow, Listening Rings, & Wave Motion
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .drawBehind {
                        val center = Offset(size.width / 2f, size.height * 0.48f)
                        val glowStrength = when {
                            isWavingNow -> 0.34f + 0.18f * speechPulse
                            isSpeakingNow -> 0.30f + 0.22f * speechPulse
                            emotion == RobotEmotionState.ANGRY_RED -> 0.28f + 0.14f * speechPulse
                            emotion == RobotEmotionState.HAPPY_GREEN -> 0.24f + 0.10f * speechPulse
                            isListeningNow -> 0.20f + 0.18f * abs(1f - listeningSonar)
                            else -> 0.14f
                        }
                        val auraColor = when {
                            isWavingNow -> GoldAccent
                            emotion == RobotEmotionState.ANGRY_RED -> BearishRed
                            emotion == RobotEmotionState.HAPPY_GREEN -> BullishGreen
                            else -> AnalystCyanBlue
                        }
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    auraColor.copy(alpha = glowStrength),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = size.minDimension * 0.56f
                            ),
                            radius = size.minDimension * 0.56f,
                            center = center
                        )

                        // Sonar voice-listening ripple rings when user speaks
                        if (isListeningNow) {
                            val ringRadius = (size.minDimension * 0.24f) +
                                (size.minDimension * 0.28f * listeningSonar)
                            drawCircle(
                                color = BullishGreen.copy(alpha = (1f - listeningSonar) * 0.65f),
                                radius = ringRadius,
                                center = center,
                                style = Stroke(width = 3.dp.toPx())
                            )
                        }

                        // Holographic Floor Podium Ring beneath robot feet
                        val podiumY = size.height * 0.88f
                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    auraColor.copy(alpha = 0.28f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width / 2f, podiumY),
                                radius = size.width * 0.38f
                            ),
                            topLeft = Offset(size.width * 0.15f, podiumY - 12.dp.toPx()),
                            size = Size(size.width * 0.70f, 24.dp.toPx())
                        )
                        drawOval(
                            color = auraColor.copy(alpha = if (isSpeakingNow || isWavingNow) 0.75f else 0.38f),
                            topLeft = Offset(size.width * 0.20f, podiumY - 9.dp.toPx()),
                            size = Size(size.width * 0.60f, 18.dp.toPx()),
                            style = Stroke(width = 1.6.dp.toPx())
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                val activeRotZ = when {
                    isWavingNow -> waveRotation
                    isSpeakingNow -> waveRotation * 0.45f
                    isListeningNow -> waveRotation * 0.32f
                    else -> 0f
                }
                val activeTranslationY = when {
                    isWavingNow -> floatOffsetDp * 1.4f - 4f
                    isSpeakingNow -> floatOffsetDp * 1.25f
                    else -> floatOffsetDp * 0.65f
                } + trickJumpY.value

                val cardTurnYaw by animateFloatAsState(
                    targetValue = if (isAnalyzingNow) -18f else 0f,
                    animationSpec = spring(dampingRatio = 0.72f),
                    label = "card_turn_${spec.role.storageKey}"
                )

                Box(
                    modifier = Modifier
                        .size(182.dp)
                        .graphicsLayer {
                            cameraDistance = 12f * density
                            scaleX = animScale
                            scaleY = animScale
                            rotationZ = activeRotZ
                            rotationY = cardTurnYaw + trickYawDeg.value
                            rotationX = trickPitchDeg.value + if (isSpeakingNow) (speechPulse - 0.5f) * 8f else 0f
                            translationY = activeTranslationY
                            transformOrigin = TransformOrigin(0.5f, 0.82f)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val typingCustomFile = remember(typingGifPath) {
                        typingGifPath.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
                    }
                    val customFile = remember(spec.customPath) {
                        spec.customPath.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
                    }
                    val effectiveModel: Any = when {
                        isAnalyzingNow && spec.role == AgentAvatarRole.ANALYST && typingCustomFile != null -> typingCustomFile
                        isAnalyzingNow && spec.role == AgentAvatarRole.ANALYST -> R.drawable.robot_typing_default
                        customFile != null -> customFile
                        else -> spec.defaultDrawableRes
                    }
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(effectiveModel)
                            .crossfade(true)
                            .build(),
                        imageLoader = gifImageLoader,
                        contentDescription = spec.badgeTitle,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag(
                                if (customFile != null) "agent_avatar_custom_${spec.role.storageKey}"
                                else "agent_avatar_default_${spec.role.storageKey}"
                            )
                    )

                    // Emotional Facial Expressions (Angry Red, Happy Green, Calm Blue) + Speaking Equalizer
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val eyeY = size.height * 0.29f
                        val leftEyeX = size.width * 0.42f
                        val rightEyeX = size.width * 0.58f
                        val eyeGlowAlpha = when {
                            isSpeakingNow || isWavingNow -> 0.52f + 0.42f * speechPulse
                            emotion == RobotEmotionState.ANGRY_RED -> 0.65f + 0.25f * speechPulse
                            emotion == RobotEmotionState.HAPPY_GREEN -> 0.60f
                            isListeningNow -> 0.45f + 0.25f * abs(1f - listeningSonar)
                            else -> 0.42f
                        }
                        val eyeColor = when {
                            isWavingNow -> GoldAccent
                            emotion == RobotEmotionState.ANGRY_RED -> BearishRed
                            emotion == RobotEmotionState.HAPPY_GREEN -> BullishGreen
                            isListeningNow && !isSpeakingNow -> BullishGreen
                            else -> AnalystCyanBlue
                        }

                        // Soft visor color aura across the robot's face screen
                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    emotionColor.copy(alpha = if (emotion == RobotEmotionState.ANGRY_RED) 0.28f else 0.18f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.32f),
                                radius = size.width * 0.24f
                            ),
                            topLeft = Offset(size.width * 0.28f, size.height * 0.18f),
                            size = Size(size.width * 0.44f, size.height * 0.28f)
                        )

                        // Glowing Eyes (with natural blinking scale)
                        val blinkRadiusLeft = size.width * 0.088f * eyeOpenScale
                        val blinkRadiusRight = size.width * 0.088f * eyeOpenScale
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(eyeColor.copy(alpha = eyeGlowAlpha), Color.Transparent),
                                center = Offset(leftEyeX, eyeY),
                                radius = blinkRadiusLeft.coerceAtLeast(2f)
                            ),
                            radius = blinkRadiusLeft.coerceAtLeast(2f),
                            center = Offset(leftEyeX, eyeY)
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(eyeColor.copy(alpha = eyeGlowAlpha), Color.Transparent),
                                center = Offset(rightEyeX, eyeY),
                                radius = blinkRadiusRight.coerceAtLeast(2f)
                            ),
                            radius = blinkRadiusRight.coerceAtLeast(2f),
                            center = Offset(rightEyeX, eyeY)
                        )

                        // Emotional Eyebrows
                        when {
                            emotion == RobotEmotionState.ANGRY_RED && !isWavingNow -> {
                                // Furrowed V-shaped angry eyebrows
                                drawLine(
                                    color = BearishRed,
                                    start = Offset(leftEyeX - size.width * 0.055f, eyeY - size.height * 0.058f),
                                    end = Offset(leftEyeX + size.width * 0.045f, eyeY - size.height * 0.024f),
                                    strokeWidth = 3.2.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = BearishRed,
                                    start = Offset(rightEyeX + size.width * 0.055f, eyeY - size.height * 0.058f),
                                    end = Offset(rightEyeX - size.width * 0.045f, eyeY - size.height * 0.024f),
                                    strokeWidth = 3.2.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }
                            emotion == RobotEmotionState.HAPPY_GREEN || isWavingNow -> {
                                val browColor = if (isWavingNow) GoldAccent else BullishGreen
                                drawArc(
                                    color = browColor,
                                    startAngle = 200f,
                                    sweepAngle = 140f,
                                    useCenter = false,
                                    topLeft = Offset(leftEyeX - size.width * 0.045f, eyeY - size.height * 0.06f),
                                    size = Size(size.width * 0.09f, size.height * 0.045f),
                                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = browColor,
                                    startAngle = 200f,
                                    sweepAngle = 140f,
                                    useCenter = false,
                                    topLeft = Offset(rightEyeX - size.width * 0.045f, eyeY - size.height * 0.06f),
                                    size = Size(size.width * 0.09f, size.height * 0.045f),
                                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                            else -> Unit
                        }

                        // Mouth: Pulsing equalizer when speaking, or emotional frown/smile/calm line when idle
                        val mouthCenterY = size.height * 0.385f
                        if (isSpeakingNow) {
                            val barW = 4.dp.toPx()
                            val gap = 3.dp.toPx()
                            val heights = listOf(
                                5.dp.toPx() + 9.dp.toPx() * speechPulse,
                                7.dp.toPx() + 12.dp.toPx() * (1.15f - speechPulse).coerceIn(0.15f, 1f),
                                5.dp.toPx() + 9.dp.toPx() * speechPulse
                            )
                            val startX = (size.width / 2f) - ((barW * 3 + gap * 2) / 2f)
                            heights.forEachIndexed { idx, h ->
                                val x = startX + idx * (barW + gap)
                                drawRoundRect(
                                    color = emotionColor.copy(alpha = 0.94f),
                                    topLeft = Offset(x, mouthCenterY - h / 2f),
                                    size = Size(barW, h),
                                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                                )
                            }
                        } else {
                            when {
                                emotion == RobotEmotionState.ANGRY_RED -> {
                                    // Angry frown arc
                                    drawArc(
                                        color = BearishRed,
                                        startAngle = 200f,
                                        sweepAngle = 140f,
                                        useCenter = false,
                                        topLeft = Offset(size.width * 0.43f, mouthCenterY - 2.dp.toPx()),
                                        size = Size(size.width * 0.14f, 10.dp.toPx()),
                                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                }
                                emotion == RobotEmotionState.HAPPY_GREEN || isWavingNow -> {
                                    // Cheerful smile arc
                                    val smileColor = if (isWavingNow) GoldAccent else BullishGreen
                                    drawArc(
                                        color = smileColor,
                                        startAngle = 20f,
                                        sweepAngle = 140f,
                                        useCenter = false,
                                        topLeft = Offset(size.width * 0.42f, mouthCenterY - 6.dp.toPx()),
                                        size = Size(size.width * 0.16f, 11.dp.toPx()),
                                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                }
                                else -> {
                                    // Calm horizontal mouth glow
                                    drawLine(
                                        color = AnalystCyanBlue.copy(alpha = 0.85f),
                                        start = Offset(size.width * 0.44f, mouthCenterY),
                                        end = Offset(size.width * 0.56f, mouthCenterY),
                                        strokeWidth = 2.6.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                        }
                    }
                }

                // Royal Wave Badge when Beast greets "أهلاً بك يا ملك"
                androidx.compose.animation.AnimatedVisibility(
                    visible = isWavingNow,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = GoldAccent.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, GoldAccent)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WavingHand,
                                contentDescription = "تحية",
                                tint = GoldAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "أهلاً يا ملك",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Bottom Action Buttons for each Robot
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onTapRobot,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = spec.accentColor.copy(alpha = 0.18f)
                    ),
                    border = BorderStroke(1.dp, spec.accentColor.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("agent_speak_button_${spec.role.storageKey}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = spec.accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "تقرير",
                        color = spec.accentColor,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = spec.onOpenModule,
                    border = BorderStroke(1.dp, BorderSubtle),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1.1f)
                        .heightIn(min = 48.dp)
                        .testTag("agent_open_module_${spec.role.storageKey}")
                ) {
                    Text(
                        text = spec.openModuleLabel,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun RobotSpeechBubble(
    text: String,
    accentColor: Color,
    highlighted: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = if (highlighted) CardElevated else ObsidianBg,
            border = BorderStroke(
                width = if (highlighted) 1.5.dp else 1.dp,
                color = if (highlighted) accentColor else BorderSubtle
            )
        ) {
            AnimatedContent(
                targetState = text,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                label = "speech_bubble_anim"
            ) { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (highlighted) TextPrimary else TextSecondary,
                    fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        }
        // Speech Bubble Tail Triangle pointing down toward the robot
        Canvas(
            modifier = Modifier
                .width(18.dp)
                .height(8.dp)
        ) {
            val fillColor = if (highlighted) CardElevated else ObsidianBg
            val path = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width / 2f, size.height)
                close()
            }
            drawPath(path = path, color = fillColor)
            drawLine(
                color = if (highlighted) accentColor else BorderSubtle,
                start = Offset(0f, 0f),
                end = Offset(size.width / 2f, size.height),
                strokeWidth = 1.5.dp.toPx()
            )
            drawLine(
                color = if (highlighted) accentColor else BorderSubtle,
                start = Offset(size.width, 0f),
                end = Offset(size.width / 2f, size.height),
                strokeWidth = 1.5.dp.toPx()
            )
        }
    }
}
