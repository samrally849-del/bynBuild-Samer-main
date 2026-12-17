package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BullishContainer
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.CardDark
import com.example.ui.theme.EmeraldTeal
import com.example.ui.theme.EmeraldTealSoft
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NeutralAmber
import com.example.ui.theme.NeutralContainer
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

import com.example.data.audio.BeastVoiceTone
import com.example.domain.HierarchicalCommandTrace
import com.example.domain.RobotActionTrick
import com.example.domain.RobotEmotionState
import com.example.ui.viewmodel.IndicatorDisplayMode

data class GlobalBeastUiState(
    val isListening: Boolean = false,
    val isAppSpeaking: Boolean = false,
    val handsFreeArmed: Boolean = false,
    val replyBubble: String = "",
    val lastHeardTranscript: String = "",
    val voiceAvailabilityMessage: String? = null,
    val currentRoute: String = "signal_engine",
    val currentScreenLabelArabic: String = "المحلل ومحرك الإشارات",
    val recentCommandLabels: List<String> = emptyList(),
    val sentimentWarningMessage: String? = null,
    val vocalStressScore: Int = 0,
    val autonomousRoutineActive: Boolean = false,
    val activeVoiceTone: BeastVoiceTone = BeastVoiceTone.CALM,
    val activeEmotion: RobotEmotionState = RobotEmotionState.CALM_BLUE,
    val isHonestyOppositionActive: Boolean = false,
    val activeTrick: RobotActionTrick = RobotActionTrick.NONE,
    val trickTriggerSeq: Long = 0L,
    val workspaceTypingTriggerSeq: Long = 0L,
    val trickEmotionOverride: RobotEmotionState? = null,
    val indicatorDisplayMode: IndicatorDisplayMode = IndicatorDisplayMode.ALL,
    val lastCommandTrace: HierarchicalCommandTrace? = null
)

@Composable
fun GlobalBeastAgentBar(
    beastState: GlobalBeastUiState,
    showMainShortcut: Boolean,
    showOracleShortcut: Boolean,
    onToggleHandsFree: () -> Unit,
    onGoMainPage: () -> Unit,
    onOpenOracle: () -> Unit,
    onRunTakeCareOfEverything: (() -> Unit)? = null,
    onDismissSentimentWarning: (() -> Unit)? = null,
    onSubmitTextCommand: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showTextComposer by remember { mutableStateOf(false) }
    var quickCommandText by remember { mutableStateOf("") }
    val activeAccent = when {
        beastState.autonomousRoutineActive -> EmeraldTeal
        beastState.isAppSpeaking -> NeutralAmber
        beastState.isListening -> BullishGreen
        beastState.handsFreeArmed -> EmeraldTeal
        else -> GoldAccent
    }
    val containerColor = when {
        beastState.autonomousRoutineActive -> EmeraldTealSoft.copy(alpha = 0.45f)
        beastState.isAppSpeaking -> NeutralContainer.copy(alpha = 0.72f)
        beastState.isListening -> BullishContainer.copy(alpha = 0.65f)
        else -> CardDark
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("global_beast_agent_bar"),
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(
            width = 1.dp,
            color = if (beastState.isListening || beastState.isAppSpeaking || beastState.autonomousRoutineActive) {
                activeAccent.copy(alpha = 0.85f)
            } else {
                BorderSubtle
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onToggleHandsFree() }
                        .testTag("global_beast_mic_button"),
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianBg.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, activeAccent.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when {
                                beastState.isAppSpeaking -> Icons.Rounded.MicOff
                                beastState.isListening -> Icons.Rounded.GraphicEq
                                beastState.handsFreeArmed -> Icons.Rounded.Mic
                                else -> Icons.Rounded.Psychology
                            },
                            contentDescription = "تفعيل أو إيقاف المساعد الصوتي بيست",
                            tint = activeAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    beastState.autonomousRoutineActive -> "🤖 بيست يدير المنصة تلقائياً الآن..."
                                    beastState.isAppSpeaking -> "🔇 بيست يتحدث (كتم الصدى 2ث)"
                                    beastState.isListening -> "👑 القائد الأعلى • بيست يسمعك • ${beastState.currentScreenLabelArabic}"
                                    beastState.handsFreeArmed -> "👑 القائد الأعلى جاهز • ${beastState.currentScreenLabelArabic}"
                                    else -> "🧠 فعّل القائد الأعلى • ${beastState.currentScreenLabelArabic}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = activeAccent,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val modeTag = if (beastState.indicatorDisplayMode == IndicatorDisplayMode.RSI_ONLY) {
                                " • [RSI فقط]"
                            } else {
                                ""
                            }
                            val subLine = when {
                                beastState.lastHeardTranscript.isNotBlank() && beastState.handsFreeArmed ->
                                    "آخر أمر: «${beastState.lastHeardTranscript}»$modeTag"
                                beastState.recentCommandLabels.isNotEmpty() ->
                                    "الذاكرة (${beastState.recentCommandLabels.size}/3): ${beastState.recentCommandLabels.first()}$modeTag"
                                else ->
                                    "قل: «شغل البوتات» • «كم ربحنا اليوم؟» • «استخدم RSI فقط»$modeTag"
                            }
                            Text(
                                text = subLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (showMainShortcut || showOracleShortcut || onRunTakeCareOfEverything != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (onRunTakeCareOfEverything != null) {
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onRunTakeCareOfEverything() }
                                    .testTag("global_beast_autopilot_button"),
                                shape = RoundedCornerShape(10.dp),
                                color = EmeraldTealSoft,
                                border = BorderStroke(1.dp, EmeraldTeal.copy(alpha = 0.7f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Psychology,
                                        contentDescription = "بيست اهتم بكل شيء",
                                        tint = EmeraldTeal,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "تولّ الأمر",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldTeal,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        if (showOracleShortcut) {
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenOracle() }
                                    .testTag("global_beast_oracle_button"),
                                shape = RoundedCornerShape(10.dp),
                                color = EmeraldTealSoft,
                                border = BorderStroke(1.dp, EmeraldTeal.copy(alpha = 0.65f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Visibility,
                                        contentDescription = "فتح البصيرة",
                                        tint = EmeraldTeal,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "البصيرة",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldTeal,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        if (onSubmitTextCommand != null) {
                            Surface(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showTextComposer = !showTextComposer }
                                    .testTag("global_beast_text_toggle_button"),
                                shape = RoundedCornerShape(10.dp),
                                color = if (showTextComposer) EmeraldTealSoft else CardDark,
                                border = BorderStroke(
                                    1.dp,
                                    if (showTextComposer) EmeraldTeal else BorderSubtle
                                )
                            ) {
                                androidx.compose.foundation.layout.Box(
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "كتابة أمر لبيست",
                                        tint = if (showTextComposer) EmeraldTeal else TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        if (showMainShortcut) {
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onGoMainPage() }
                                    .testTag("global_beast_home_button"),
                                shape = RoundedCornerShape(10.dp),
                                color = CardDark,
                                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.7f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Home,
                                        contentDescription = "العودة للصفحة الرئيسية",
                                        tint = GoldAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "الرئيسية",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = GoldAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = showTextComposer && onSubmitTextCommand != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = quickCommandText,
                        onValueChange = { quickCommandText = it },
                        placeholder = {
                            Text(
                                text = "اكتب أمراً لبيست (مثل: شغل البوتات، استخدم RSI فقط)",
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
                                val cmdText = quickCommandText.trim()
                                if (cmdText.isNotEmpty()) {
                                    onSubmitTextCommand?.invoke(cmdText)
                                    quickCommandText = ""
                                }
                            }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = EmeraldTeal,
                            unfocusedBorderColor = BorderSubtle,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedContainerColor = ObsidianBg,
                            unfocusedContainerColor = ObsidianBg
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("global_beast_text_input")
                    )
                    IconButton(
                        onClick = {
                            val cmdText = quickCommandText.trim()
                            if (cmdText.isNotEmpty()) {
                                onSubmitTextCommand?.invoke(cmdText)
                                quickCommandText = ""
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("global_beast_text_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "إرسال الأمر إلى بيست",
                            tint = EmeraldTeal
                        )
                    }
                }
            }

            if (!beastState.sentimentWarningMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = NeutralContainer,
                    border = BorderStroke(1.dp, NeutralAmber),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onDismissSentimentWarning?.invoke() }
                        .testTag("sentiment_mirror_banner")
                ) {
                    Text(
                        text = "🪞 مرآة المشاعر (${beastState.vocalStressScore}%): ${beastState.sentimentWarningMessage}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeutralAmber,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            beastState.lastCommandTrace?.let { trace ->
                Text(
                    text = "${trace.stage2BeastToAgentsArabic} ← ${trace.stage4BeastToUserArabic}",
                    style = MaterialTheme.typography.labelSmall,
                    color = GoldAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(horizontal = 2.dp)
                        .testTag("global_beast_trace_line")
                )
            }

            if ((beastState.handsFreeArmed || beastState.autonomousRoutineActive) && beastState.replyBubble.isNotBlank()) {
                Text(
                    text = "بيست: ${beastState.replyBubble}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
        }
    }
}
