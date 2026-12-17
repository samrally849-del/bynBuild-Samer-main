package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.audio.CommandCenterAudioEngine
import com.example.data.audio.VoiceEngineStatus
import com.example.model.ExternalTtsProvider
import com.example.model.GeminiVoiceCatalog
import com.example.model.InstrumentCatalog
import com.example.model.MarketDataProvider
import com.example.model.Timeframe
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
import com.example.ui.viewmodel.ActionFeedbackState
import com.example.ui.viewmodel.KeyValidationState
import com.example.ui.viewmodel.SettingsViewModel
import java.util.Locale

import com.example.ui.components.AgentAvatarsSettingsCard
import com.example.ui.components.BackgroundSentinelSettingsCard
import com.example.ui.components.FortressSecuritySettingsCard
import com.example.ui.viewmodel.FortressSecurityViewModel

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    audioEngine: CommandCenterAudioEngine? = null,
    securityViewModel: FortressSecurityViewModel? = null,
    modifier: Modifier = Modifier
) {
    val dataProvider by viewModel.dataProvider.collectAsStateWithLifecycle()
    val apiKeyInput by viewModel.apiKeyInput.collectAsStateWithLifecycle()
    val derivTokenInput by viewModel.derivTokenInput.collectAsStateWithLifecycle()
    val derivAppIdInput by viewModel.derivAppIdInput.collectAsStateWithLifecycle()
    val derivAccountMode by viewModel.derivAccountMode.collectAsStateWithLifecycle()
    val scalperStakeInput by viewModel.scalperStakeInput.collectAsStateWithLifecycle()
    val swingStakeInput by viewModel.swingStakeInput.collectAsStateWithLifecycle()
    val preferFreeFeed by viewModel.preferFreeLiveFeed.collectAsStateWithLifecycle()
    val targetRiskReward by viewModel.targetRiskReward.collectAsStateWithLifecycle()
    val atrMultiplier by viewModel.atrStopMultiplier.collectAsStateWithLifecycle()
    val telegramBotToken by viewModel.telegramBotToken.collectAsStateWithLifecycle()
    val telegramChatId by viewModel.telegramChatId.collectAsStateWithLifecycle()
    val accountBalance by viewModel.accountBalanceInput.collectAsStateWithLifecycle()
    val riskPercent by viewModel.riskPercent.collectAsStateWithLifecycle()
    val defaultSymbol by viewModel.defaultSymbol.collectAsStateWithLifecycle()
    val defaultTimeframe by viewModel.defaultTimeframe.collectAsStateWithLifecycle()
    val newsShieldEnabled by viewModel.newsShieldEnabled.collectAsStateWithLifecycle()
    val externalTtsProvider by viewModel.externalTtsProvider.collectAsStateWithLifecycle()
    val externalTtsApiKey by viewModel.externalTtsApiKey.collectAsStateWithLifecycle()
    val voiceLocaleTag by viewModel.voiceLocaleTag.collectAsStateWithLifecycle()
    val geminiVoiceName by viewModel.geminiVoiceName.collectAsStateWithLifecycle()
    val validationState by viewModel.validationState.collectAsStateWithLifecycle()
    val telegramStatus by viewModel.telegramStatus.collectAsStateWithLifecycle()
    val saveFeedback by viewModel.saveFeedback.collectAsStateWithLifecycle()
    val isFlagSecureEnabled by viewModel.isFlagSecureEnabled.collectAsStateWithLifecycle()
    val voiceStatus = audioEngine?.voiceStatus?.collectAsStateWithLifecycle()?.value ?: VoiceEngineStatus()

    var showKey by remember { mutableStateOf(false) }
    var showDerivToken by remember { mutableStateOf(false) }
    var showBotToken by remember { mutableStateOf(false) }
    var showExternalTtsKey by remember { mutableStateOf(false) }
    var geminiVoiceMenuOpen by remember { mutableStateOf(false) }
    var symbolMenuOpen by remember { mutableStateOf(false) }
    var timeframeMenuOpen by remember { mutableStateOf(false) }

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
            if (securityViewModel != null) {
                item {
                    FortressSecuritySettingsCard(
                        securityViewModel = securityViewModel,
                        isFlagSecureEnabled = isFlagSecureEnabled,
                        onToggleFlagSecure = viewModel::onFlagSecureChanged
                    )
                }
            }

            item {
                AgentAvatarsSettingsCard(viewModel = viewModel)
            }

            item {
                BackgroundSentinelSettingsCard(viewModel = viewModel)
            }

            // Card 1: API Keys Integration (TwelveData + Deriv WebSocket + Free Live)
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CardDark,
                    border = BorderStroke(1.2.dp, BorderSubtle)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                tint = EmeraldTeal,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "مفاتيح الـ API ومزود البيانات",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "اختر مزود الأسعار المفضل وأدخل مفتاح TwelveData أو بيانات Deriv WebSocket ثم اضغط حفظ واختبار الاتصال.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Provider Selector Pills
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                MarketDataProvider.TWELVEDATA to "TwelveData",
                                MarketDataProvider.DERIV to "Deriv API",
                                MarketDataProvider.FREE_LIVE to "مباشر مجاني"
                            ).forEach { (provider, shortTitle) ->
                                val selected = dataProvider == provider
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { viewModel.onDataProviderChanged(provider) }
                                        .testTag("provider_chip_${provider.name}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) EmeraldTealSoft else ObsidianBg,
                                    border = BorderStroke(1.2.dp, if (selected) EmeraldTeal else BorderSubtle)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                        Text(
                                            text = shortTitle,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) EmeraldTeal else TextPrimary,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = apiKeyInput,
                            onValueChange = viewModel::onApiKeyChanged,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("api_key_input"),
                            singleLine = true,
                            label = { Text("TwelveData API Key") },
                            placeholder = { Text("ألصق مفتاح TwelveData هنا...") },
                            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(
                                    onClick = { showKey = !showKey },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (showKey) "إخفاء" else "إظهار",
                                        tint = TextSecondary
                                    )
                                }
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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = derivAppIdInput,
                                onValueChange = viewModel::onDerivAppIdChanged,
                                modifier = Modifier
                                    .weight(0.42f)
                                    .testTag("deriv_app_id_input"),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                label = { Text("Deriv App ID") },
                                placeholder = { Text("1089") },
                                textStyle = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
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

                            OutlinedTextField(
                                value = derivTokenInput,
                                onValueChange = viewModel::onDerivTokenChanged,
                                modifier = Modifier
                                    .weight(0.58f)
                                    .testTag("deriv_api_token_input"),
                                singleLine = true,
                                label = { Text("Deriv API Token") },
                                placeholder = { Text("توكن Deriv (اختياري/موصى به)") },
                                visualTransformation = if (showDerivToken) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(
                                        onClick = { showDerivToken = !showDerivToken },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (showDerivToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (showDerivToken) "إخفاء" else "إظهار",
                                            tint = TextSecondary
                                        )
                                    }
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
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Demo / Live Mode Toggle + Per-Agent Stakes
                        val isLive = derivAccountMode == "LIVE"
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ObsidianBg,
                            border = BorderStroke(1.dp, if (isLive) BearishRed.copy(alpha = 0.6f) else BorderSubtle)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "وضع التداول التلقائي على Deriv",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (isLive) "LIVE حقيقي — ينفذ على حسابك الفعلي" else "DEMO تجريبي — آمن للاختبار",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isLive) BearishRed else BullishGreen
                                        )
                                    }
                                    Switch(
                                        checked = isLive,
                                        onCheckedChange = viewModel::onDerivAccountModeChanged,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = ObsidianBg,
                                            checkedTrackColor = BearishRed,
                                            uncheckedThumbColor = ObsidianBg,
                                            uncheckedTrackColor = BullishGreen
                                        ),
                                        modifier = Modifier.testTag("settings_demo_live_switch")
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = scalperStakeInput,
                                        onValueChange = viewModel::onScalperStakeChanged,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("scalper_stake_input"),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        label = { Text("مبلغ السكالبر 5m ($)") },
                                        textStyle = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = EmeraldTeal,
                                            unfocusedBorderColor = BorderSubtle,
                                            focusedContainerColor = CardDark,
                                            unfocusedContainerColor = CardDark,
                                            focusedTextColor = EmeraldTeal,
                                            unfocusedTextColor = EmeraldTeal
                                        )
                                    )

                                    OutlinedTextField(
                                        value = swingStakeInput,
                                        onValueChange = viewModel::onSwingStakeChanged,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("swing_stake_input"),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        label = { Text("مبلغ السوينغ 15m ($)") },
                                        textStyle = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = GoldAccent,
                                            unfocusedBorderColor = BorderSubtle,
                                            focusedContainerColor = CardDark,
                                            unfocusedContainerColor = CardDark,
                                            focusedTextColor = GoldAccent,
                                            unfocusedTextColor = GoldAccent
                                        )
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "استخدام البيانات المجانية المباشرة دائماً",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "تجاوز مفاتيح TwelveData وDeriv عند التفعيل",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                            Switch(
                                checked = preferFreeFeed,
                                onCheckedChange = viewModel::onPreferFreeLiveFeedChanged,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianBg,
                                    checkedTrackColor = EmeraldTeal
                                ),
                                modifier = Modifier.testTag("prefer_free_feed_switch")
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = viewModel::saveAndTestProviderConnection,
                            enabled = validationState !is KeyValidationState.Testing,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("save_test_key_button")
                        ) {
                            if (validationState is KeyValidationState.Testing) {
                                CircularProgressIndicator(
                                    color = ObsidianBg,
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("جاري حفظ واختبار الاتصال...", color = ObsidianBg, fontWeight = FontWeight.Bold)
                            } else {
                                Text("حفظ واختبار الاتصال (Save & Test)", color = ObsidianBg, fontWeight = FontWeight.Bold)
                            }
                        }

                        when (val state = validationState) {
                            KeyValidationState.Idle, KeyValidationState.Testing -> Unit
                            is KeyValidationState.Valid -> {
                                Spacer(modifier = Modifier.height(10.dp))
                                FeedbackBanner(isSuccess = true, message = state.message)
                            }
                            is KeyValidationState.Invalid -> {
                                Spacer(modifier = Modifier.height(10.dp))
                                FeedbackBanner(isSuccess = false, message = state.message)
                            }
                        }
                    }
                }
            }

            // Card 2: Telegram Bot Integration ("الإرسال عبر Telegram") matching screenshot
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CardDark,
                    border = BorderStroke(1.2.dp, BorderSubtle)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = null,
                                tint = EmeraldTeal,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "الإرسال عبر Telegram",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = telegramBotToken,
                            onValueChange = viewModel::onTelegramBotTokenChanged,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("telegram_bot_token_input"),
                            singleLine = true,
                            label = { Text("Bot Token") },
                            placeholder = { Text("123456789:ABC...") },
                            visualTransformation = if (showBotToken) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(
                                    onClick = { showBotToken = !showBotToken },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (showBotToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = null,
                                        tint = TextSecondary
                                    )
                                }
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

                        OutlinedTextField(
                            value = telegramChatId,
                            onValueChange = viewModel::onTelegramChatIdChanged,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("telegram_chat_id_input"),
                            singleLine = true,
                            label = { Text("Chat ID") },
                            placeholder = { Text("مثال: -100123456789") },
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

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedButton(
                            onClick = viewModel::sendTelegramTestMessage,
                            enabled = telegramStatus !is ActionFeedbackState.Loading,
                            border = BorderStroke(1.2.dp, BorderSubtle),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("test_telegram_button")
                        ) {
                            if (telegramStatus is ActionFeedbackState.Loading) {
                                CircularProgressIndicator(
                                    color = EmeraldTeal,
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("جاري الإرسال...", color = EmeraldTeal)
                            } else {
                                Text("إرسال رسالة تجريبية", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        when (val tg = telegramStatus) {
                            ActionFeedbackState.Idle, ActionFeedbackState.Loading -> Unit
                            is ActionFeedbackState.Success -> {
                                Spacer(modifier = Modifier.height(10.dp))
                                FeedbackBanner(isSuccess = true, message = tg.message)
                            }
                            is ActionFeedbackState.Error -> {
                                Spacer(modifier = Modifier.height(10.dp))
                                FeedbackBanner(isSuccess = false, message = tg.message)
                            }
                        }
                    }
                }
            }

            // Card 2.5: Beast Human Voice Settings (Gemini 3.8 TTS + Voice Library + Fallback)
            item {
                val activeGeminiVoice = GeminiVoiceCatalog.findById(geminiVoiceName)
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CardDark,
                    border = BorderStroke(1.2.dp, BorderSubtle)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = null,
                                tint = GoldAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "صوت المساعد البشري (Gemini TTS)",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "نطق عربي بشري طبيعي عبر Gemini 3.8 Flash TTS (يعمل تلقائياً بدون مفتاح API مع التحويل التلقائي لصوت الجهاز عند انقطاع الشبكة).",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // TTS Provider Pills (2x2 grid for clean readability)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExternalTtsProvider.entries.chunked(2).forEach { rowProviders ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowProviders.forEach { ttsProv ->
                                        val selected = externalTtsProvider == ttsProv
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    viewModel.onExternalTtsProviderChanged(ttsProv)
                                                    audioEngine?.updateVoiceSettings(
                                                        provider = ttsProv,
                                                        apiKey = externalTtsApiKey,
                                                        localeTag = voiceLocaleTag,
                                                        geminiVoiceName = geminiVoiceName
                                                    )
                                                }
                                                .testTag("tts_provider_chip_${ttsProv.name}"),
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (selected) EmeraldTealSoft else ObsidianBg,
                                            border = BorderStroke(1.2.dp, if (selected) EmeraldTeal else BorderSubtle)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 8.dp)
                                            ) {
                                                Text(
                                                    text = ttsProv.arabicLabel,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (selected) EmeraldTeal else TextPrimary,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Google AI Studio Voice Library Dropdown (Kore, Puck, Charon, etc.)
                        Text(
                            text = "اختيار الصوت من مكتبة Google AI Studio",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { geminiVoiceMenuOpen = true }
                                    .testTag("gemini_voice_dropdown_button"),
                                shape = RoundedCornerShape(14.dp),
                                color = ObsidianBg,
                                border = BorderStroke(1.2.dp, GoldAccent.copy(alpha = 0.65f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${activeGeminiVoice.id} (${activeGeminiVoice.arabicName})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = GoldAccent,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${activeGeminiVoice.genderArabic} • ${activeGeminiVoice.styleArabic}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ExpandMore,
                                        contentDescription = "فتح قائمة الأصوات العربية",
                                        tint = GoldAccent
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = geminiVoiceMenuOpen,
                                onDismissRequest = { geminiVoiceMenuOpen = false }
                            ) {
                                GeminiVoiceCatalog.voices.forEach { voice ->
                                    val isCurrent = voice.id.equals(activeGeminiVoice.id, ignoreCase = true)
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(
                                                    text = "${voice.id} (${voice.arabicName}) • ${voice.genderArabic}",
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isCurrent) EmeraldTeal else TextPrimary
                                                )
                                                Text(
                                                    text = voice.styleArabic,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextSecondary
                                                )
                                            }
                                        },
                                        trailingIcon = if (isCurrent) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = "الصوت المحدد حالياً",
                                                    tint = EmeraldTeal,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        } else null,
                                        onClick = {
                                            geminiVoiceMenuOpen = false
                                            viewModel.onGeminiVoiceNameChanged(voice.id)
                                            audioEngine?.updateVoiceSettings(
                                                provider = externalTtsProvider,
                                                apiKey = externalTtsApiKey,
                                                localeTag = voiceLocaleTag,
                                                geminiVoiceName = voice.id
                                            )
                                        },
                                        modifier = Modifier.testTag("gemini_voice_option_${voice.id}")
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Arabic Dialect Selector (ar-SA / ar-EG)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "ar-SA" to "العربية الفصحى/السعودية (ar-XA)",
                                "ar-EG" to "العربية المصرية (ar-EG)"
                            ).forEach { (tag, label) ->
                                val selected = voiceLocaleTag == tag
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            viewModel.onVoiceLocaleTagChanged(tag)
                                            audioEngine?.updateVoiceSettings(
                                                provider = externalTtsProvider,
                                                apiKey = externalTtsApiKey,
                                                localeTag = tag,
                                                geminiVoiceName = geminiVoiceName
                                            )
                                        }
                                        .testTag("voice_locale_chip_$tag"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) GoldAccent.copy(alpha = 0.16f) else ObsidianBg,
                                    border = BorderStroke(1.2.dp, if (selected) GoldAccent else BorderSubtle)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 8.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) GoldAccent else TextPrimary,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        if (externalTtsProvider == ExternalTtsProvider.ELEVENLABS ||
                            externalTtsProvider == ExternalTtsProvider.GOOGLE_CLOUD ||
                            externalTtsApiKey.isNotBlank()
                        ) {
                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedTextField(
                                value = externalTtsApiKey,
                                onValueChange = { key ->
                                    viewModel.onExternalTtsApiKeyChanged(key)
                                    audioEngine?.updateVoiceSettings(
                                        provider = externalTtsProvider,
                                        apiKey = key,
                                        localeTag = voiceLocaleTag,
                                        geminiVoiceName = geminiVoiceName
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("external_tts_api_key_input"),
                                singleLine = true,
                                label = { Text("مفتاح ElevenLabs / Google Cloud (اختياري)") },
                                placeholder = { Text("ألصق مفتاح ElevenLabs أو Google Cloud TTS...") },
                                visualTransformation = if (showExternalTtsKey) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(
                                        onClick = { showExternalTtsKey = !showExternalTtsKey },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (showExternalTtsKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (showExternalTtsKey) "إخفاء" else "إظهار",
                                            tint = TextSecondary
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = GoldAccent,
                                    unfocusedBorderColor = BorderSubtle,
                                    focusedContainerColor = ObsidianBg,
                                    unfocusedContainerColor = ObsidianBg,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary
                                )
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ObsidianBg,
                            border = BorderStroke(1.dp, BorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = voiceStatus.activeEngineLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (voiceStatus.isNeuralOrNatural) EmeraldTeal else GoldAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "الصوت: ${voiceStatus.selectedVoiceName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                                Text(
                                    text = "السرعة ${voiceStatus.speechRate} • النبرة ${voiceStatus.speechPitch}",
                                    style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                    color = TextPrimary
                                )
                            }
                        }

                        if (!voiceStatus.lastError.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            FeedbackBanner(isSuccess = false, message = voiceStatus.lastError)
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedButton(
                            onClick = {
                                viewModel.saveAllSettings()
                                audioEngine?.updateVoiceSettings(
                                    provider = externalTtsProvider,
                                    apiKey = externalTtsApiKey,
                                    localeTag = voiceLocaleTag,
                                    geminiVoiceName = geminiVoiceName
                                )
                                audioEngine?.speakArabic(
                                    "أهلاً بك يا ملك، بيست يتحدث معك الآن بصوت ${activeGeminiVoice.arabicName} الطبيعي من مكتبة غوغل."
                                )
                            },
                            border = BorderStroke(1.2.dp, GoldAccent),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("test_beast_voice_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = GoldAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "تجربة صوت بيست الآن",
                                color = GoldAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Card 3: Smart Risk Calculator ("حاسبة المخاطر الذكية") matching screenshot
            item {
                val parsedBalance = accountBalance.trim().replace(',', '.').toDoubleOrNull() ?: 200.0
                val riskUsd = parsedBalance * (riskPercent / 100.0)

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CardDark,
                    border = BorderStroke(1.2.dp, BorderSubtle)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Calculate,
                                contentDescription = null,
                                tint = GoldAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "حاسبة المخاطر الذكية",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = accountBalance,
                                onValueChange = viewModel::onAccountBalanceChanged,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("account_balance_input"),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                label = { Text("رأس المال ($)") },
                                textStyle = NumericTextStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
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

                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 60.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = ObsidianBg,
                                border = BorderStroke(1.dp, BorderSubtle)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "قيمة المخاطرة",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                    Text(
                                        text = String.format(Locale.US, "$%.2f", riskUsd),
                                        style = NumericTextStyle.copy(
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = GoldAccent
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "نسبة المخاطرة لكل صفقة",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = String.format(Locale.US, "%.2f%%", riskPercent),
                                style = NumericTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                                color = EmeraldTeal
                            )
                        }
                        Slider(
                            value = riskPercent,
                            onValueChange = viewModel::onRiskPercentChanged,
                            valueRange = 0.25f..5.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = EmeraldTeal,
                                activeTrackColor = EmeraldTeal,
                                inactiveTrackColor = BorderSubtle
                            )
                        )
                    }
                }
            }

            // Card 4: Engine Settings ("إعدادات المحرك") matching screenshot
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CardDark,
                    border = BorderStroke(1.2.dp, BorderSubtle)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = EmeraldTeal,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "إعدادات المحرك",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Default Symbol & Default Timeframe Dropdowns
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { symbolMenuOpen = true },
                                    border = BorderStroke(1.dp, BorderSubtle),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 50.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("الزوج الافتراضي", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                        Text(
                                            text = defaultSymbol,
                                            style = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                            color = GoldAccent
                                        )
                                    }
                                    Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = TextSecondary)
                                }
                                DropdownMenu(
                                    expanded = symbolMenuOpen,
                                    onDismissRequest = { symbolMenuOpen = false }
                                ) {
                                    InstrumentCatalog.all.forEach { inst ->
                                        DropdownMenuItem(
                                            text = { Text("${inst.symbol} — ${inst.arabicName}") },
                                            onClick = {
                                                viewModel.onDefaultSymbolChanged(inst.symbol)
                                                symbolMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { timeframeMenuOpen = true },
                                    border = BorderStroke(1.dp, BorderSubtle),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 50.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("الفريم الافتراضي", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                        Text(
                                            text = defaultTimeframe,
                                            style = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                            color = EmeraldTeal
                                        )
                                    }
                                    Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = TextSecondary)
                                }
                                DropdownMenu(
                                    expanded = timeframeMenuOpen,
                                    onDismissRequest = { timeframeMenuOpen = false }
                                ) {
                                    Timeframe.entries.forEach { tf ->
                                        DropdownMenuItem(
                                            text = { Text("${tf.shortLabel} (${tf.arabicLabel})") },
                                            onClick = {
                                                viewModel.onDefaultTimeframeChanged(tf.shortLabel)
                                                timeframeMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // News Shield Toggle ("درع الأخبار") matching screenshot
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ObsidianBg,
                            border = BorderStroke(1.dp, BorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = BullishGreen,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "درع الأخبار",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = "إيقاف الإشارات تلقائياً 15 دقيقة قبل أي خبر عالي التأثير",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted
                                        )
                                    }
                                }
                                Switch(
                                    checked = newsShieldEnabled,
                                    onCheckedChange = viewModel::onNewsShieldChanged,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = ObsidianBg,
                                        checkedTrackColor = BullishGreen
                                    ),
                                    modifier = Modifier.testTag("news_shield_switch")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "نسبة العائد إلى المخاطرة المستهدفة",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = String.format(Locale.US, "1:%.1f", targetRiskReward),
                                style = NumericTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                                color = EmeraldTeal
                            )
                        }
                        Slider(
                            value = targetRiskReward,
                            onValueChange = viewModel::onRiskRewardChanged,
                            valueRange = 1.2f..3.5f,
                            colors = SliderDefaults.colors(
                                thumbColor = EmeraldTeal,
                                activeTrackColor = EmeraldTeal,
                                inactiveTrackColor = BorderSubtle
                            ),
                            modifier = Modifier.testTag("risk_reward_slider")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "معامل وقف الخسارة (مضاعف ATR 14)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = String.format(Locale.US, "%.1fx", atrMultiplier),
                                style = NumericTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                                color = EmeraldTeal
                            )
                        }
                        Slider(
                            value = atrMultiplier,
                            onValueChange = viewModel::onAtrMultiplierChanged,
                            valueRange = 1.0f..2.5f,
                            colors = SliderDefaults.colors(
                                thumbColor = EmeraldTeal,
                                activeTrackColor = EmeraldTeal,
                                inactiveTrackColor = BorderSubtle
                            ),
                            modifier = Modifier.testTag("atr_multiplier_slider")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Button(
                            onClick = viewModel::saveAllSettings,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("save_all_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Save,
                                contentDescription = null,
                                tint = ObsidianBg
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "حفظ الإعدادات",
                                style = MaterialTheme.typography.titleSmall,
                                color = ObsidianBg,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (saveFeedback != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            FeedbackBanner(isSuccess = true, message = saveFeedback.orEmpty()) {
                                TextButton(onClick = viewModel::clearSaveFeedback) {
                                    Text("تم", color = EmeraldTeal)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CardElevated.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, BorderSubtle)
                        ) {
                            Text(
                                text = "جميع التحليلات والإشارات خوارزمية مبنية على EMA وRSI وMACD وADX وATR ومستويات الارتكاز، وليست نصيحة استثمارية.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedbackBanner(
    isSuccess: Boolean,
    message: String,
    trailing: (@Composable () -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSuccess) BullishContainer else BearishContainer,
        border = BorderStroke(1.2.dp, if (isSuccess) BullishGreen else BearishRed)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isSuccess) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = if (isSuccess) BullishGreen else BearishRed
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = if (isSuccess) BullishGreen else TextPrimary,
                modifier = Modifier.weight(1f)
            )
            if (trailing != null) {
                trailing()
            }
        }
    }
}
