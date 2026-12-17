package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.audio.CommandCenterAudioEngine
import com.example.model.InternalChatMessage
import com.example.model.SignalDirection
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.CardDark
import com.example.ui.theme.CardElevated
import com.example.ui.theme.EmeraldTeal
import com.example.ui.theme.EmeraldTealSoft
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NeutralAmber
import com.example.ui.theme.NumericTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.InternalChatViewModel
import com.example.ui.viewmodel.SignalEngineViewModel

private val ChatQuickPrompts = listOf(
    "كيف حالك يا بيست؟",
    "احكي لي نكتة 😄",
    "أنا متوتر",
    "خسرت صفقة",
    "احكي لي قصة عن السوق",
    "حلل الذهب 15 دقيقة",
    "لماذا 3800؟",
    "دروس الخسائر",
    "مساعدة"
)

@Composable
fun ChatScreen(
    chatViewModel: InternalChatViewModel,
    signalViewModel: SignalEngineViewModel,
    audioEngine: CommandCenterAudioEngine? = null,
    beastAgent: com.example.ui.components.GlobalBeastAgentHandle? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val messages by chatViewModel.messages.collectAsStateWithLifecycle()
    val isAnalyzing by chatViewModel.isAnalyzing.collectAsStateWithLifecycle()
    val selectedInstrument by signalViewModel.selectedInstrument.collectAsStateWithLifecycle()
    val selectedTimeframe by signalViewModel.selectedTimeframe.collectAsStateWithLifecycle()
    val isSoundEnabled by signalViewModel.isSoundEnabled.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    var isDictating by remember { mutableStateOf(false) }
    var voiceStatusNotice by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    val isAppSpeaking by audioEngine?.isSpeaking?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(false) }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val speechRecognizer = remember(context) {
        if (runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)) {
            runCatching { SpeechRecognizer.createSpeechRecognizer(context.applicationContext) }.getOrNull()
        } else {
            null
        }
    }

    LaunchedEffect(isAppSpeaking) {
        if (isAppSpeaking && isDictating) {
            runCatching { speechRecognizer?.cancel() }
            isDictating = false
            voiceStatusNotice = "🔇 تم إيقاف الميكروفون مؤقتاً أثناء نطق المساعد."
        }
    }

    fun submitQuery(textToSend: String) {
        val clean = textToSend.trim()
        if (clean.isEmpty()) return
        inputText = ""
        voiceStatusNotice = null

        val commanderCmd = com.example.data.audio.parseBeastVoiceCommand(clean)
        val isHierarchicalAgentCmd = commanderCmd is com.example.data.audio.BeastVoiceCommand.StartAllBots ||
            commanderCmd is com.example.data.audio.BeastVoiceCommand.StopAllBots ||
            commanderCmd is com.example.data.audio.BeastVoiceCommand.SwitchIndicatorMode ||
            commanderCmd is com.example.data.audio.BeastVoiceCommand.QueryDailyProfit ||
            commanderCmd is com.example.data.audio.BeastVoiceCommand.CloseAllTrades ||
            commanderCmd is com.example.data.audio.BeastVoiceCommand.ConfirmHalfProfitLock ||
            commanderCmd is com.example.data.audio.BeastVoiceCommand.OpenDirectionalTrade ||
            commanderCmd is com.example.data.audio.BeastVoiceCommand.SimulateTrade ||
            commanderCmd is com.example.data.audio.BeastVoiceCommand.ToggleEagleEye ||
            commanderCmd is com.example.data.audio.BeastVoiceCommand.TakeCareOfEverything ||
            commanderCmd is com.example.data.audio.BeastVoiceCommand.OpenSettings ||
            commanderCmd is com.example.data.audio.BeastVoiceCommand.OpenAgentRoom ||
            commanderCmd is com.example.data.audio.BeastVoiceCommand.OpenLiveChart ||
            commanderCmd is com.example.data.audio.BeastVoiceCommand.OpenMultiAgentBot ||
            commanderCmd is com.example.data.audio.BeastVoiceCommand.OpenSafetyFilters ||
            commanderCmd is com.example.data.audio.BeastVoiceCommand.OpenNews ||
            commanderCmd is com.example.data.audio.BeastVoiceCommand.OpenOracle ||
            commanderCmd is com.example.data.audio.BeastVoiceCommand.GoMainPage

        if (isHierarchicalAgentCmd && beastAgent != null && commanderCmd != null) {
            val plan = com.example.domain.SupremeCommanderEngine.buildDispatchPlan(commanderCmd)
            beastAgent.submitTextCommand(clean)
            val confirmedReply = beastAgent.uiState.replyBubble.ifBlank {
                "تم إرسال أمرك إلى ${plan.targetRolesSummaryArabic}: ${plan.executionActionLabelArabic}"
            }
            chatViewModel.recordSupremeCommanderExchange(
                userText = clean,
                replyText = "👑 ${plan.targetRolesSummaryArabic}\n$confirmedReply"
            )
            return
        }

        chatViewModel.sendMessage(
            rawText = clean,
            fallbackSymbol = selectedInstrument.symbol,
            fallbackTimeframe = selectedTimeframe,
            onAnalyzedPair = { sym, tf ->
                signalViewModel.analyzeByVoice(sym, tf)
            }
        )
    }

    fun startSingleVoiceDictation() {
        val rec = speechRecognizer
        if (rec == null) {
            voiceStatusNotice = "خدمة التعرف الصوتي غير متوفرة على هذا الجهاز."
            return
        }
        rec.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isDictating = true
                voiceStatusNotice = "🎙️ استمع الآن... انطق مثل: حلل الذهب 15 دقيقة"
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isDictating = false
            }

            override fun onError(error: Int) {
                isDictating = false
                voiceStatusNotice = "لم يتم التقاط الصوت بوضوح، حاول مرة أخرى أو اكتب الأمر."
            }

            override fun onResults(results: Bundle?) {
                isDictating = false
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull { it.isNotBlank() }
                    .orEmpty()
                if (spoken.isNotBlank() &&
                    !isAppSpeaking &&
                    audioEngine?.isLikelyEchoOfAppSpeech(spoken) != true
                ) {
                    submitQuery(spoken)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull { it.isNotBlank() }
                if (!partial.isNullOrBlank()) {
                    inputText = partial
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        runCatching {
            rec.startListening(intent)
        }.onFailure {
            isDictating = false
            voiceStatusNotice = "تعذر تشغيل الميكروفون."
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            startSingleVoiceDictation()
        } else {
            voiceStatusNotice = "يرجى السماح بصلاحية الميكروفون لاستخدام الإدخال الصوتي."
        }
    }

    DisposableEffect(speechRecognizer) {
        onDispose {
            runCatching {
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
            }
        }
    }

    LaunchedEffect(messages.size, isAnalyzing) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .testTag("chat_screen")
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter)
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            // 1. Clean Dark Chat Header
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = CardDark,
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            modifier = Modifier.size(44.dp),
                            shape = CircleShape,
                            color = EmeraldTealSoft,
                            border = BorderStroke(1.3.dp, EmeraldTeal)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = EmeraldTeal,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "بيست • الصديق الذكي ومحلل الفلاتر",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldTeal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "دردشة ودية • دعم نفسي • تحليل فوري",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "سولف معي كصديق أو اطلب «حلل الذهب» للعودة للتداول",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = { chatViewModel.clearHistory() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "مسح سجل المحادثة",
                            tint = TextSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 2. Chat Bubbles Feed (Last 10 Messages)
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("chat_messages_list"),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    WhatsAppStyleChatBubble(
                        message = msg,
                        onSpeakMessage = { textToSpeak ->
                            if (isSoundEnabled) {
                                audioEngine?.speakArabic(textToSpeak)
                            }
                        }
                    )
                }

                if (isAnalyzing) {
                    item(key = "typing_indicator") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Surface(
                                shape = RoundedCornerShape(
                                    topStart = 4.dp,
                                    topEnd = 18.dp,
                                    bottomStart = 18.dp,
                                    bottomEnd = 18.dp
                                ),
                                color = CardElevated.copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, EmeraldTeal.copy(alpha = 0.6f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = EmeraldTeal
                                    )
                                    Text(
                                        text = "بيست يفكر في الرد...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Optional voice status hint
            if (!voiceStatusNotice.isNullOrBlank()) {
                Text(
                    text = voiceStatusNotice!!,
                    style = MaterialTheme.typography.labelSmall,
                    color = GoldAccent,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }

            // 3. Quick Suggestion Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChatQuickPrompts.forEach { prompt ->
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable(enabled = !isAnalyzing) { submitQuery(prompt) }
                            .testTag("chat_prompt_${prompt.hashCode()}"),
                        shape = RoundedCornerShape(50),
                        color = CardDark,
                        border = BorderStroke(1.dp, BorderSubtle)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            // 4. WhatsApp-style Bottom Composer (Text Input + Voice Mic + Send)
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = CardDark,
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (isDictating) {
                                runCatching { speechRecognizer?.stopListening() }
                                isDictating = false
                            } else if (hasMicPermission) {
                                startSingleVoiceDictation()
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (isDictating) BullishGreen.copy(alpha = 0.25f) else EmeraldTealSoft)
                            .testTag("chat_voice_button")
                    ) {
                        Icon(
                            imageVector = if (isDictating) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                            contentDescription = "إدخال صوتي",
                            tint = if (isDictating) BullishGreen else EmeraldTeal
                        )
                    }

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_input_field"),
                        placeholder = {
                            Text(
                                text = "دردش معي أو اكتب: حلل الذهب 15 دقيقة...",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submitQuery(inputText) }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = EmeraldTeal
                        )
                    )

                    IconButton(
                        onClick = { submitQuery(inputText) },
                        enabled = inputText.isNotBlank() && !isAnalyzing,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (inputText.isNotBlank()) EmeraldTeal else CardElevated)
                            .testTag("chat_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "إرسال",
                            tint = if (inputText.isNotBlank()) ObsidianBg else TextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WhatsAppStyleChatBubble(
    message: InternalChatMessage,
    onSpeakMessage: (String) -> Unit
) {
    val isUser = message.isUser
    val signalAccent = when (message.signalDirection) {
        SignalDirection.BULLISH -> BullishGreen
        SignalDirection.BEARISH -> BearishRed
        SignalDirection.NEUTRAL -> NeutralAmber
        null -> EmeraldTeal
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        // In RTL, Arrangement.Start puts user bubble on the right, Arrangement.End puts assistant bubble on the left (classic WhatsApp!)
        horizontalArrangement = if (isUser) Arrangement.Start else Arrangement.End
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 330.dp)
                .testTag(if (isUser) "chat_bubble_user" else "chat_bubble_assistant"),
            shape = if (isUser) {
                RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
            } else {
                RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
            },
            color = if (isUser) EmeraldTealSoft else CardElevated,
            border = BorderStroke(
                width = 1.dp,
                color = if (isUser) EmeraldTeal.copy(alpha = 0.5f) else signalAccent.copy(alpha = 0.55f)
            )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!isUser && message.isBlocked) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = NeutralAmber.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, NeutralAmber)
                        ) {
                            Text(
                                text = "⏸️ الفلاتر غير مكتملة",
                                style = NumericTextStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                color = NeutralAmber,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        if (message.safetyPassedCount != null) {
                            Text(
                                text = "فلاتر ${message.safetyPassedCount}/5",
                                style = MaterialTheme.typography.labelSmall,
                                color = BearishRed,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else if (!isUser && message.signalDirection != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = signalAccent.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, signalAccent)
                        ) {
                            Text(
                                text = when (message.signalDirection) {
                                    SignalDirection.BULLISH -> "BUY • شراء ${message.confidencePercent ?: 0}%"
                                    SignalDirection.BEARISH -> "SELL • بيع ${message.confidencePercent ?: 0}%"
                                    SignalDirection.NEUTRAL -> "WAIT • انتظار ${message.confidencePercent ?: 0}%"
                                },
                                style = NumericTextStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                color = signalAccent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        if (message.safetyPassedCount != null) {
                            Text(
                                text = if (message.isMediumRisk) {
                                    "⚠️ ${message.safetyPassedCount}/5"
                                } else {
                                    "فلاتر ${message.safetyPassedCount}/5"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (message.isMediumRisk) NeutralAmber else BullishGreen,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (message.entryPrice != null && message.stopLoss != null && message.takeProfit != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ChatPricePill("الدخول", message.entryPrice, EmeraldTeal, Modifier.weight(1f))
                            ChatPricePill("SL", message.stopLoss, BearishRed, Modifier.weight(1f))
                            ChatPricePill("TP", message.takeProfit, BullishGreen, Modifier.weight(1f))
                        }
                    }
                }

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = message.timestampDisplay,
                        style = NumericTextStyle.copy(fontSize = 10.sp),
                        color = TextMuted
                    )

                    if (!isUser) {
                        IconButton(
                            onClick = { onSpeakMessage(message.text) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = "قراءة الرد صوتياً",
                                tint = EmeraldTeal,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatPricePill(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = ObsidianBg.copy(alpha = 0.72f),
        border = BorderStroke(0.9.dp, color.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                fontSize = 10.sp
            )
            Text(
                text = value,
                style = NumericTextStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
