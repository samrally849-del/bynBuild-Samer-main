package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.background.BackgroundMonitorCoordinator
import com.example.background.MarketSentinelScheduler
import com.example.data.local.AppSettings
import com.example.data.local.SettingsRepository
import com.example.data.remote.MarketDataRepository
import com.example.data.remote.TelegramRepository
import com.example.model.ExternalTtsProvider
import com.example.model.GeminiVoiceCatalog
import com.example.model.MarketDataProvider
import com.example.model.Timeframe
import com.example.model.InstrumentCatalog
import com.example.ui.media.AgentAvatarRole
import com.example.ui.media.RobotAvatarProcessor
import com.example.ui.media.RobotStateGifSlot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

sealed interface KeyValidationState {
    data object Idle : KeyValidationState
    data object Testing : KeyValidationState
    data class Valid(val message: String) : KeyValidationState
    data class Invalid(val message: String) : KeyValidationState
}

sealed interface ActionFeedbackState {
    data object Idle : ActionFeedbackState
    data object Loading : ActionFeedbackState
    data class Success(val message: String) : ActionFeedbackState
    data class Error(val message: String) : ActionFeedbackState
}

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val marketDataRepository: MarketDataRepository,
    private val telegramRepository: TelegramRepository
) : ViewModel() {

    private val _dataProvider = MutableStateFlow(MarketDataProvider.DERIV)
    val dataProvider: StateFlow<MarketDataProvider> = _dataProvider.asStateFlow()

    private val _apiKeyInput = MutableStateFlow("")
    val apiKeyInput: StateFlow<String> = _apiKeyInput.asStateFlow()

    private val _derivTokenInput = MutableStateFlow("")
    val derivTokenInput: StateFlow<String> = _derivTokenInput.asStateFlow()

    private val _derivAppIdInput = MutableStateFlow("1089")
    val derivAppIdInput: StateFlow<String> = _derivAppIdInput.asStateFlow()

    private val _derivAccountMode = MutableStateFlow("DEMO")
    val derivAccountMode: StateFlow<String> = _derivAccountMode.asStateFlow()

    private val _scalperStakeInput = MutableStateFlow("1.0")
    val scalperStakeInput: StateFlow<String> = _scalperStakeInput.asStateFlow()

    private val _swingStakeInput = MutableStateFlow("5.0")
    val swingStakeInput: StateFlow<String> = _swingStakeInput.asStateFlow()

    private val _botDerivSymbol = MutableStateFlow("R_100")
    val botDerivSymbol: StateFlow<String> = _botDerivSymbol.asStateFlow()

    private val _preferFreeLiveFeed = MutableStateFlow(false)
    val preferFreeLiveFeed: StateFlow<Boolean> = _preferFreeLiveFeed.asStateFlow()

    private val _targetRiskReward = MutableStateFlow(2.4f)
    val targetRiskReward: StateFlow<Float> = _targetRiskReward.asStateFlow()

    private val _atrStopMultiplier = MutableStateFlow(1.5f)
    val atrStopMultiplier: StateFlow<Float> = _atrStopMultiplier.asStateFlow()

    private val _telegramBotToken = MutableStateFlow("")
    val telegramBotToken: StateFlow<String> = _telegramBotToken.asStateFlow()

    private val _telegramChatId = MutableStateFlow("")
    val telegramChatId: StateFlow<String> = _telegramChatId.asStateFlow()

    private val _accountBalanceInput = MutableStateFlow("200")
    val accountBalanceInput: StateFlow<String> = _accountBalanceInput.asStateFlow()

    private val _riskPercent = MutableStateFlow(1.0f)
    val riskPercent: StateFlow<Float> = _riskPercent.asStateFlow()

    private val _defaultSymbol = MutableStateFlow("XAU/USD")
    val defaultSymbol: StateFlow<String> = _defaultSymbol.asStateFlow()

    private val _defaultTimeframe = MutableStateFlow("1h")
    val defaultTimeframe: StateFlow<String> = _defaultTimeframe.asStateFlow()

    private val _newsShieldEnabled = MutableStateFlow(true)
    val newsShieldEnabled: StateFlow<Boolean> = _newsShieldEnabled.asStateFlow()

    private val _externalTtsProvider = MutableStateFlow(ExternalTtsProvider.GEMINI_TTS)
    val externalTtsProvider: StateFlow<ExternalTtsProvider> = _externalTtsProvider.asStateFlow()

    private val _externalTtsApiKey = MutableStateFlow("")
    val externalTtsApiKey: StateFlow<String> = _externalTtsApiKey.asStateFlow()

    private val _voiceLocaleTag = MutableStateFlow("ar-SA")
    val voiceLocaleTag: StateFlow<String> = _voiceLocaleTag.asStateFlow()

    private val _geminiVoiceName = MutableStateFlow(GeminiVoiceCatalog.DEFAULT_VOICE_ID)
    val geminiVoiceName: StateFlow<String> = _geminiVoiceName.asStateFlow()

    private val _validationState = MutableStateFlow<KeyValidationState>(KeyValidationState.Idle)
    val validationState: StateFlow<KeyValidationState> = _validationState.asStateFlow()

    private val _telegramStatus = MutableStateFlow<ActionFeedbackState>(ActionFeedbackState.Idle)
    val telegramStatus: StateFlow<ActionFeedbackState> = _telegramStatus.asStateFlow()

    private val _saveFeedback = MutableStateFlow<String?>(null)
    val saveFeedback: StateFlow<String?> = _saveFeedback.asStateFlow()

    private val _analystAvatarPath = MutableStateFlow("")
    val analystAvatarPath: StateFlow<String> = _analystAvatarPath.asStateFlow()

    private val _executorAvatarPath = MutableStateFlow("")
    val executorAvatarPath: StateFlow<String> = _executorAvatarPath.asStateFlow()

    private val _guardianAvatarPath = MutableStateFlow("")
    val guardianAvatarPath: StateFlow<String> = _guardianAvatarPath.asStateFlow()

    private val _stateIdleGifPath = MutableStateFlow("")
    val stateIdleGifPath: StateFlow<String> = _stateIdleGifPath.asStateFlow()

    private val _stateTypingGifPath = MutableStateFlow("")
    val stateTypingGifPath: StateFlow<String> = _stateTypingGifPath.asStateFlow()

    private val _stateSpeakingGifPath = MutableStateFlow("")
    val stateSpeakingGifPath: StateFlow<String> = _stateSpeakingGifPath.asStateFlow()

    private val _stateHappyGifPath = MutableStateFlow("")
    val stateHappyGifPath: StateFlow<String> = _stateHappyGifPath.asStateFlow()

    private val _stateAngryGifPath = MutableStateFlow("")
    val stateAngryGifPath: StateFlow<String> = _stateAngryGifPath.asStateFlow()

    private val _uploadingAvatarRole = MutableStateFlow<AgentAvatarRole?>(null)
    val uploadingAvatarRole: StateFlow<AgentAvatarRole?> = _uploadingAvatarRole.asStateFlow()

    private val _uploadingStateSlot = MutableStateFlow<RobotStateGifSlot?>(null)
    val uploadingStateSlot: StateFlow<RobotStateGifSlot?> = _uploadingStateSlot.asStateFlow()

    private val _avatarFeedback = MutableStateFlow<String?>(null)
    val avatarFeedback: StateFlow<String?> = _avatarFeedback.asStateFlow()

    private val _backgroundMonitorEnabled = MutableStateFlow(true)
    val backgroundMonitorEnabled: StateFlow<Boolean> = _backgroundMonitorEnabled.asStateFlow()

    private val _pushNotificationsEnabled = MutableStateFlow(true)
    val pushNotificationsEnabled: StateFlow<Boolean> = _pushNotificationsEnabled.asStateFlow()

    private val _backgroundTelegramAlertsEnabled = MutableStateFlow(true)
    val backgroundTelegramAlertsEnabled: StateFlow<Boolean> = _backgroundTelegramAlertsEnabled.asStateFlow()

    private val _sentinel24x7ServiceEnabled = MutableStateFlow(false)
    val sentinel24x7ServiceEnabled: StateFlow<Boolean> = _sentinel24x7ServiceEnabled.asStateFlow()

    private val _isFlagSecureEnabled = MutableStateFlow(false)
    val isFlagSecureEnabled: StateFlow<Boolean> = _isFlagSecureEnabled.asStateFlow()

    private val _backgroundTestStatus = MutableStateFlow<ActionFeedbackState>(ActionFeedbackState.Idle)
    val backgroundTestStatus: StateFlow<ActionFeedbackState> = _backgroundTestStatus.asStateFlow()

    init {
        viewModelScope.launch {
            val saved = settingsRepository.settingsFlow.first()
            _dataProvider.value = saved.dataProvider
            _apiKeyInput.value = saved.twelveDataApiKey
            _derivTokenInput.value = saved.derivApiToken
            _derivAppIdInput.value = saved.derivAppId.ifBlank { "1089" }
            _derivAccountMode.value = saved.derivAccountMode
            _scalperStakeInput.value = saved.scalperStakeUsd.toString()
            _swingStakeInput.value = saved.swingStakeUsd.toString()
            _botDerivSymbol.value = saved.botDerivSymbol
            _preferFreeLiveFeed.value = saved.preferFreeLiveFeed
            _targetRiskReward.value = saved.targetRiskReward
            _atrStopMultiplier.value = saved.atrStopMultiplier
            _telegramBotToken.value = saved.telegramBotToken
            _telegramChatId.value = saved.telegramChatId
            _accountBalanceInput.value = saved.accountBalanceUsd.toInt().toString()
            _riskPercent.value = saved.riskPercent
            _defaultSymbol.value = saved.defaultSymbol
            _defaultTimeframe.value = saved.defaultTimeframe
            _newsShieldEnabled.value = saved.newsShieldEnabled
            _externalTtsProvider.value = saved.externalTtsProvider
            _externalTtsApiKey.value = saved.externalTtsApiKey
            _voiceLocaleTag.value = saved.voiceLocaleTag
            _geminiVoiceName.value = saved.geminiVoiceName
            _analystAvatarPath.value = saved.analystAvatarPath
            _executorAvatarPath.value = saved.executorAvatarPath
            _guardianAvatarPath.value = saved.guardianAvatarPath
            _stateIdleGifPath.value = saved.robotStateIdlePath
            _stateTypingGifPath.value = saved.robotStateTypingPath
            _stateSpeakingGifPath.value = saved.robotStateSpeakingPath
            _stateHappyGifPath.value = saved.robotStateHappyPath
            _stateAngryGifPath.value = saved.robotStateAngryPath
            _backgroundMonitorEnabled.value = saved.backgroundMonitorEnabled
            _pushNotificationsEnabled.value = saved.pushNotificationsEnabled
            _backgroundTelegramAlertsEnabled.value = saved.backgroundTelegramAlertsEnabled
            _sentinel24x7ServiceEnabled.value = saved.sentinel24x7ServiceEnabled
            _isFlagSecureEnabled.value = saved.isFlagSecureEnabled
            when {
                saved.dataProvider == MarketDataProvider.DERIV ->
                    _validationState.value = KeyValidationState.Valid("بيانات Deriv WebSocket جاهزة (أدق مصدر لأسعار MT5).")
                saved.dataProvider == MarketDataProvider.TWELVEDATA && saved.twelveDataApiKey.isNotBlank() ->
                    _validationState.value = KeyValidationState.Valid("مفتاح TwelveData محفوظ وجاهز للاستخدام.")
            }
        }
    }

    fun onDataProviderChanged(provider: MarketDataProvider) {
        _dataProvider.value = provider
        _preferFreeLiveFeed.value = (provider == MarketDataProvider.FREE_LIVE)
        if (_validationState.value !is KeyValidationState.Testing) {
            _validationState.value = KeyValidationState.Idle
        }
    }

    fun onApiKeyChanged(value: String) {
        _apiKeyInput.value = value
        if (_validationState.value !is KeyValidationState.Testing) {
            _validationState.value = KeyValidationState.Idle
        }
    }

    fun onDerivTokenChanged(value: String) {
        _derivTokenInput.value = value
        if (_validationState.value !is KeyValidationState.Testing) {
            _validationState.value = KeyValidationState.Idle
        }
    }

    fun onDerivAppIdChanged(value: String) {
        _derivAppIdInput.value = value
        if (_validationState.value !is KeyValidationState.Testing) {
            _validationState.value = KeyValidationState.Idle
        }
    }

    fun onDerivAccountModeChanged(isLive: Boolean) {
        _derivAccountMode.value = if (isLive) "LIVE" else "DEMO"
    }

    fun onScalperStakeChanged(value: String) {
        _scalperStakeInput.value = value
    }

    fun onSwingStakeChanged(value: String) {
        _swingStakeInput.value = value
    }

    fun onPreferFreeLiveFeedChanged(preferFree: Boolean) {
        _preferFreeLiveFeed.value = preferFree
        if (preferFree) {
            _dataProvider.value = MarketDataProvider.FREE_LIVE
        }
    }

    fun onRiskRewardChanged(value: Float) {
        _targetRiskReward.value = (kotlin.math.round(value * 10f) / 10f).coerceIn(1.2f, 4.0f)
    }

    fun onAtrMultiplierChanged(value: Float) {
        _atrStopMultiplier.value = (kotlin.math.round(value * 10f) / 10f).coerceIn(1.0f, 3.0f)
    }

    fun onTelegramBotTokenChanged(value: String) {
        _telegramBotToken.value = value
        _telegramStatus.value = ActionFeedbackState.Idle
    }

    fun onTelegramChatIdChanged(value: String) {
        _telegramChatId.value = value
        _telegramStatus.value = ActionFeedbackState.Idle
    }

    fun onAccountBalanceChanged(value: String) {
        _accountBalanceInput.value = value
    }

    fun onRiskPercentChanged(value: Float) {
        _riskPercent.value = (kotlin.math.round(value * 4f) / 4f).coerceIn(0.25f, 10.0f)
    }

    fun onDefaultSymbolChanged(symbol: String) {
        _defaultSymbol.value = symbol
    }

    fun onDefaultTimeframeChanged(tf: String) {
        _defaultTimeframe.value = tf
    }

    fun onNewsShieldChanged(enabled: Boolean) {
        _newsShieldEnabled.value = enabled
    }

    fun onExternalTtsProviderChanged(provider: ExternalTtsProvider) {
        _externalTtsProvider.value = provider
        viewModelScope.launch {
            settingsRepository.saveAllSettings(buildCurrentSettings())
        }
    }

    fun onExternalTtsApiKeyChanged(value: String) {
        _externalTtsApiKey.value = value
    }

    fun onVoiceLocaleTagChanged(tag: String) {
        _voiceLocaleTag.value = if (tag == "ar-EG") "ar-EG" else "ar-SA"
        viewModelScope.launch {
            settingsRepository.saveAllSettings(buildCurrentSettings())
        }
    }

    fun onGeminiVoiceNameChanged(voiceId: String) {
        _geminiVoiceName.value = GeminiVoiceCatalog.findById(voiceId).id
        viewModelScope.launch {
            settingsRepository.saveAllSettings(buildCurrentSettings())
        }
    }

    fun onBackgroundMonitorChanged(enabled: Boolean) {
        _backgroundMonitorEnabled.value = enabled
        persistBackgroundFlags()
    }

    fun onPushNotificationsChanged(enabled: Boolean) {
        _pushNotificationsEnabled.value = enabled
        persistBackgroundFlags()
    }

    fun onBackgroundTelegramAlertsChanged(enabled: Boolean) {
        _backgroundTelegramAlertsEnabled.value = enabled
        persistBackgroundFlags()
    }

    fun onSentinel24x7ServiceChanged(context: Context, enabled: Boolean) {
        _sentinel24x7ServiceEnabled.value = enabled
        if (enabled) {
            _backgroundMonitorEnabled.value = true
        }
        viewModelScope.launch {
            settingsRepository.saveBackgroundMonitorSettings(
                backgroundMonitorEnabled = _backgroundMonitorEnabled.value,
                pushNotificationsEnabled = _pushNotificationsEnabled.value,
                backgroundTelegramAlertsEnabled = _backgroundTelegramAlertsEnabled.value,
                sentinel24x7ServiceEnabled = enabled
            )
            MarketSentinelScheduler.syncBackgroundExecution(context.applicationContext, buildCurrentSettings())
        }
    }

    fun sendInstantTestAlert(context: Context) {
        viewModelScope.launch {
            _backgroundTestStatus.value = ActionFeedbackState.Loading
            val current = buildCurrentSettings()
            settingsRepository.saveAllSettings(current)
            val res = BackgroundMonitorCoordinator.sendInstantTestPushAndTelegram(context, current)
            _backgroundTestStatus.value = res.fold(
                onSuccess = { msg -> ActionFeedbackState.Success(msg) },
                onFailure = { err ->
                    ActionFeedbackState.Error(err.localizedMessage ?: "تعذر إرسال التنبيه التجريبي.")
                }
            )
        }
    }

    private fun persistBackgroundFlags() {
        viewModelScope.launch {
            settingsRepository.saveBackgroundMonitorSettings(
                backgroundMonitorEnabled = _backgroundMonitorEnabled.value,
                pushNotificationsEnabled = _pushNotificationsEnabled.value,
                backgroundTelegramAlertsEnabled = _backgroundTelegramAlertsEnabled.value,
                sentinel24x7ServiceEnabled = _sentinel24x7ServiceEnabled.value
            )
        }
    }

    private fun buildCurrentSettings(): AppSettings {
        val balance = _accountBalanceInput.value.trim().replace(',', '.').toFloatOrNull() ?: 200f
        val scalperStake = _scalperStakeInput.value.trim().replace(',', '.').toFloatOrNull() ?: 1.0f
        val swingStake = _swingStakeInput.value.trim().replace(',', '.').toFloatOrNull() ?: 5.0f
        return AppSettings(
            dataProvider = _dataProvider.value,
            twelveDataApiKey = _apiKeyInput.value.trim(),
            derivApiToken = _derivTokenInput.value.trim(),
            derivAppId = _derivAppIdInput.value.trim(),
            derivAccountMode = _derivAccountMode.value,
            scalperStakeUsd = scalperStake.coerceIn(0.35f, 5000f),
            swingStakeUsd = swingStake.coerceIn(0.35f, 5000f),
            botDerivSymbol = _botDerivSymbol.value,
            preferFreeLiveFeed = _preferFreeLiveFeed.value,
            targetRiskReward = _targetRiskReward.value,
            atrStopMultiplier = _atrStopMultiplier.value,
            telegramBotToken = _telegramBotToken.value.trim(),
            telegramChatId = _telegramChatId.value.trim(),
            accountBalanceUsd = balance.coerceAtLeast(10f),
            riskPercent = _riskPercent.value,
            defaultSymbol = _defaultSymbol.value,
            defaultTimeframe = _defaultTimeframe.value,
            newsShieldEnabled = _newsShieldEnabled.value,
            externalTtsProvider = _externalTtsProvider.value,
            externalTtsApiKey = _externalTtsApiKey.value.trim(),
            voiceLocaleTag = _voiceLocaleTag.value,
            geminiVoiceName = _geminiVoiceName.value,
            analystAvatarPath = _analystAvatarPath.value,
            executorAvatarPath = _executorAvatarPath.value,
            guardianAvatarPath = _guardianAvatarPath.value,
            robotStateIdlePath = _stateIdleGifPath.value,
            robotStateTypingPath = _stateTypingGifPath.value,
            robotStateSpeakingPath = _stateSpeakingGifPath.value,
            robotStateHappyPath = _stateHappyGifPath.value,
            robotStateAngryPath = _stateAngryGifPath.value,
            backgroundMonitorEnabled = _backgroundMonitorEnabled.value,
            pushNotificationsEnabled = _pushNotificationsEnabled.value,
            backgroundTelegramAlertsEnabled = _backgroundTelegramAlertsEnabled.value,
            sentinel24x7ServiceEnabled = _sentinel24x7ServiceEnabled.value,
            isFlagSecureEnabled = _isFlagSecureEnabled.value
        )
    }

    fun onFlagSecureChanged(enabled: Boolean) {
        _isFlagSecureEnabled.value = enabled
        viewModelScope.launch {
            settingsRepository.setFlagSecureEnabled(enabled)
        }
    }

    fun uploadAgentAvatar(context: Context, role: AgentAvatarRole, uri: Uri) {
        viewModelScope.launch {
            _uploadingAvatarRole.value = role
            _avatarFeedback.value = null
            val res = RobotAvatarProcessor.importAndCropTransparentAvatar(
                context = context,
                uri = uri,
                role = role
            )
            _uploadingAvatarRole.value = null
            res.fold(
                onSuccess = { path ->
                    when (role) {
                        AgentAvatarRole.ANALYST -> _analystAvatarPath.value = path
                        AgentAvatarRole.EXECUTOR -> _executorAvatarPath.value = path
                        AgentAvatarRole.GUARDIAN -> _guardianAvatarPath.value = path
                    }
                    settingsRepository.saveAgentAvatarPath(role.storageKey, path)
                    _avatarFeedback.value = "تم قص الخلفية وحفظ صورة ${role.titleArabic} بشفافية كاملة ✅"
                },
                onFailure = { err ->
                    _avatarFeedback.value = err.localizedMessage ?: "تعذر معالجة صورة الروبوت."
                }
            )
        }
    }

    fun resetAgentAvatar(role: AgentAvatarRole) {
        viewModelScope.launch {
            val oldPath = when (role) {
                AgentAvatarRole.ANALYST -> _analystAvatarPath.value.also { _analystAvatarPath.value = "" }
                AgentAvatarRole.EXECUTOR -> _executorAvatarPath.value.also { _executorAvatarPath.value = "" }
                AgentAvatarRole.GUARDIAN -> _guardianAvatarPath.value.also { _guardianAvatarPath.value = "" }
            }
            RobotAvatarProcessor.deleteAvatarFile(oldPath)
            settingsRepository.saveAgentAvatarPath(role.storageKey, "")
            _avatarFeedback.value = "تمت استعادة الصورة الافتراضية الشفافة لـ ${role.titleArabic}."
        }
    }

    fun uploadStateGif(context: Context, slot: RobotStateGifSlot, uri: Uri) {
        viewModelScope.launch {
            _uploadingStateSlot.value = slot
            _avatarFeedback.value = null
            val res = RobotAvatarProcessor.importStateGifOrImage(
                context = context,
                uri = uri,
                slot = slot
            )
            _uploadingStateSlot.value = null
            res.fold(
                onSuccess = { path ->
                    when (slot) {
                        RobotStateGifSlot.IDLE -> _stateIdleGifPath.value = path
                        RobotStateGifSlot.TYPING -> _stateTypingGifPath.value = path
                        RobotStateGifSlot.SPEAKING -> _stateSpeakingGifPath.value = path
                        RobotStateGifSlot.HAPPY -> _stateHappyGifPath.value = path
                        RobotStateGifSlot.ANGRY -> _stateAngryGifPath.value = path
                    }
                    settingsRepository.saveAgentAvatarPath(slot.storageKey, path)
                    _avatarFeedback.value = "تم حفظ حركة ${slot.titleArabic} بنجاح ✅"
                },
                onFailure = { err ->
                    _avatarFeedback.value = err.localizedMessage ?: "تعذر حفظ ملف GIF."
                }
            )
        }
    }

    fun resetStateGif(slot: RobotStateGifSlot) {
        viewModelScope.launch {
            val oldPath = when (slot) {
                RobotStateGifSlot.IDLE -> _stateIdleGifPath.value.also { _stateIdleGifPath.value = "" }
                RobotStateGifSlot.TYPING -> _stateTypingGifPath.value.also { _stateTypingGifPath.value = "" }
                RobotStateGifSlot.SPEAKING -> _stateSpeakingGifPath.value.also { _stateSpeakingGifPath.value = "" }
                RobotStateGifSlot.HAPPY -> _stateHappyGifPath.value.also { _stateHappyGifPath.value = "" }
                RobotStateGifSlot.ANGRY -> _stateAngryGifPath.value.also { _stateAngryGifPath.value = "" }
            }
            RobotAvatarProcessor.deleteAvatarFile(oldPath)
            settingsRepository.saveAgentAvatarPath(slot.storageKey, "")
            _avatarFeedback.value = "تمت استعادة الحركة الافتراضية لـ ${slot.titleArabic}."
        }
    }

    fun clearAvatarFeedback() {
        _avatarFeedback.value = null
    }

    fun saveAllSettings() {
        viewModelScope.launch {
            settingsRepository.saveAllSettings(buildCurrentSettings())
            _saveFeedback.value = "تم حفظ جميع الإعدادات وتحديث المحرك بنجاح."
        }
    }

    fun clearSaveFeedback() {
        _saveFeedback.value = null
    }

    fun sendTelegramTestMessage() {
        viewModelScope.launch {
            _telegramStatus.value = ActionFeedbackState.Loading
            val res = telegramRepository.sendTestMessage(
                botToken = _telegramBotToken.value,
                chatId = _telegramChatId.value
            )
            res.fold(
                onSuccess = { msg ->
                    saveAllSettings()
                    _telegramStatus.value = ActionFeedbackState.Success(msg)
                },
                onFailure = { err ->
                    _telegramStatus.value = ActionFeedbackState.Error(
                        err.localizedMessage ?: "فشل إرسال رسالة الاختبار."
                    )
                }
            )
        }
    }

    fun saveAndTestProviderConnection() {
        val provider = _dataProvider.value
        viewModelScope.launch {
            _validationState.value = KeyValidationState.Testing
            try {
                when (provider) {
                    MarketDataProvider.TWELVEDATA -> {
                        val key = _apiKeyInput.value.trim()
                        if (key.isEmpty()) {
                            _validationState.value = KeyValidationState.Invalid("يرجى إدخال مفتاح TwelveData API أولاً.")
                            return@launch
                        }
                        val result = marketDataRepository.testApiKey(key)
                        result.fold(
                            onSuccess = { message ->
                                _preferFreeLiveFeed.value = false
                                settingsRepository.saveAllSettings(buildCurrentSettings().copy(preferFreeLiveFeed = false))
                                _validationState.value = KeyValidationState.Valid(message)
                            },
                            onFailure = { error ->
                                _validationState.value = KeyValidationState.Invalid(
                                    error.localizedMessage ?: "فشل التحقق من مفتاح TwelveData."
                                )
                            }
                        )
                    }
                    MarketDataProvider.DERIV -> {
                        val effectiveAppId = _derivAppIdInput.value.trim().ifEmpty { "1089" }
                        val token = _derivTokenInput.value.trim()
                        if (_derivAppIdInput.value.isBlank()) {
                            _derivAppIdInput.value = effectiveAppId
                        }
                        val result = marketDataRepository.testDerivConnection(appId = effectiveAppId, apiToken = token)
                        result.fold(
                            onSuccess = { message ->
                                _preferFreeLiveFeed.value = false
                                settingsRepository.saveAllSettings(buildCurrentSettings().copy(preferFreeLiveFeed = false))
                                _validationState.value = KeyValidationState.Valid(message)
                            },
                            onFailure = { error ->
                                _validationState.value = KeyValidationState.Invalid(
                                    error.localizedMessage ?: "تعذر الاتصال بخادم Deriv WebSocket."
                                )
                            }
                        )
                    }
                    MarketDataProvider.FREE_LIVE -> {
                        val result = marketDataRepository.fetchCandles(
                            instrument = InstrumentCatalog.all.first(),
                            timeframe = Timeframe.H1,
                            provider = MarketDataProvider.FREE_LIVE,
                            preferFreeFeed = true
                        )
                        result.fold(
                            onSuccess = { payload ->
                                _preferFreeLiveFeed.value = true
                                settingsRepository.saveAllSettings(buildCurrentSettings().copy(preferFreeLiveFeed = true))
                                val lastPrice = payload.candles.lastOrNull()?.close ?: 0.0
                                _validationState.value = KeyValidationState.Valid(
                                    "تم الاتصال بالبيانات المجانية المباشرة بنجاح! (${payload.candles.size} شمعة • XAU/USD: $lastPrice)"
                                )
                            },
                            onFailure = { error ->
                                _validationState.value = KeyValidationState.Invalid(
                                    error.localizedMessage ?: "تعذر اختبار البيانات المجانية المباشرة."
                                )
                            }
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _validationState.value = KeyValidationState.Invalid(
                    e.localizedMessage ?: "تعذر اختبار الاتصال."
                )
            }
        }
    }

    fun testAndSaveApiKey() = saveAndTestProviderConnection()

    class Factory(
        private val settingsRepository: SettingsRepository,
        private val marketDataRepository: MarketDataRepository,
        private val telegramRepository: TelegramRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(
                settingsRepository = settingsRepository,
                marketDataRepository = marketDataRepository,
                telegramRepository = telegramRepository
            ) as T
        }
    }
}
