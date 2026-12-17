package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ExternalTtsProvider
import com.example.model.GeminiVoiceCatalog
import com.example.model.MarketDataProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.signalRadarDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "signal_radar_settings"
)

data class AppSettings(
    val dataProvider: MarketDataProvider = MarketDataProvider.DERIV,
    val twelveDataApiKey: String = "",
    val derivApiToken: String = "",
    val derivAppId: String = "1089",
    val derivAccountMode: String = "DEMO",
    val scalperStakeUsd: Float = 1.0f,
    val swingStakeUsd: Float = 5.0f,
    val botDerivSymbol: String = "R_100",
    val preferFreeLiveFeed: Boolean = false,
    val targetRiskReward: Float = 2.4f,
    val atrStopMultiplier: Float = 1.5f,
    val telegramBotToken: String = "",
    val telegramChatId: String = "",
    val accountBalanceUsd: Float = 200f,
    val riskPercent: Float = 1.0f,
    val defaultSymbol: String = "XAU/USD",
    val defaultTimeframe: String = "1h",
    val newsShieldEnabled: Boolean = true,
    val externalTtsProvider: ExternalTtsProvider = ExternalTtsProvider.GEMINI_TTS,
    val externalTtsApiKey: String = "",
    val voiceLocaleTag: String = "ar-SA",
    val geminiVoiceName: String = GeminiVoiceCatalog.DEFAULT_VOICE_ID,
    val analystAvatarPath: String = "",
    val executorAvatarPath: String = "",
    val guardianAvatarPath: String = "",
    val robotStateIdlePath: String = "",
    val robotStateTypingPath: String = "",
    val robotStateSpeakingPath: String = "",
    val robotStateHappyPath: String = "",
    val robotStateAngryPath: String = "",
    val backgroundMonitorEnabled: Boolean = true,
    val pushNotificationsEnabled: Boolean = true,
    val backgroundTelegramAlertsEnabled: Boolean = true,
    val sentinel24x7ServiceEnabled: Boolean = false,
    val isFlagSecureEnabled: Boolean = false
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val DATA_PROVIDER = stringPreferencesKey("market_data_provider")
        val TWELVE_DATA_API_KEY = stringPreferencesKey("twelvedata_api_key")
        val DERIV_API_TOKEN = stringPreferencesKey("deriv_api_token")
        val DERIV_APP_ID = stringPreferencesKey("deriv_app_id")
        val DERIV_ACCOUNT_MODE = stringPreferencesKey("deriv_account_mode")
        val SCALPER_STAKE_USD = floatPreferencesKey("scalper_stake_usd")
        val SWING_STAKE_USD = floatPreferencesKey("swing_stake_usd")
        val BOT_DERIV_SYMBOL = stringPreferencesKey("bot_deriv_symbol")
        val PREFER_FREE_LIVE_FEED = booleanPreferencesKey("prefer_free_live_feed")
        val TARGET_RISK_REWARD = floatPreferencesKey("target_risk_reward")
        val ATR_STOP_MULTIPLIER = floatPreferencesKey("atr_stop_multiplier")
        val TELEGRAM_BOT_TOKEN = stringPreferencesKey("telegram_bot_token")
        val TELEGRAM_CHAT_ID = stringPreferencesKey("telegram_chat_id")
        val ACCOUNT_BALANCE_USD = floatPreferencesKey("account_balance_usd")
        val RISK_PERCENT = floatPreferencesKey("risk_percent")
        val DEFAULT_SYMBOL = stringPreferencesKey("default_symbol")
        val DEFAULT_TIMEFRAME = stringPreferencesKey("default_timeframe")
        val NEWS_SHIELD_ENABLED = booleanPreferencesKey("news_shield_enabled")
        val EXTERNAL_TTS_PROVIDER = stringPreferencesKey("external_tts_provider")
        val EXTERNAL_TTS_API_KEY = stringPreferencesKey("external_tts_api_key")
        val VOICE_LOCALE_TAG = stringPreferencesKey("voice_locale_tag")
        val GEMINI_VOICE_NAME = stringPreferencesKey("gemini_tts_voice_name")
        val ANALYST_AVATAR_PATH = stringPreferencesKey("agent_avatar_analyst_path")
        val EXECUTOR_AVATAR_PATH = stringPreferencesKey("agent_avatar_executor_path")
        val GUARDIAN_AVATAR_PATH = stringPreferencesKey("agent_avatar_guardian_path")
        val STATE_IDLE_PATH = stringPreferencesKey("robot_state_idle_path")
        val STATE_TYPING_PATH = stringPreferencesKey("robot_state_typing_path")
        val STATE_SPEAKING_PATH = stringPreferencesKey("robot_state_speaking_path")
        val STATE_HAPPY_PATH = stringPreferencesKey("robot_state_happy_path")
        val STATE_ANGRY_PATH = stringPreferencesKey("robot_state_angry_path")
        val BACKGROUND_MONITOR_ENABLED = booleanPreferencesKey("background_monitor_enabled")
        val PUSH_NOTIFICATIONS_ENABLED = booleanPreferencesKey("push_notifications_enabled")
        val BACKGROUND_TELEGRAM_ALERTS_ENABLED = booleanPreferencesKey("background_telegram_alerts_enabled")
        val SENTINEL_24X7_SERVICE_ENABLED = booleanPreferencesKey("sentinel_24x7_service_enabled")
        val FLAG_SECURE_ENABLED = booleanPreferencesKey("flag_secure_enabled")
    }

    val settingsFlow: Flow<AppSettings> = context.signalRadarDataStore.data.map { prefs ->
        val rawProvider = prefs[Keys.DATA_PROVIDER]
        val parsedProvider = runCatching {
            if (rawProvider != null) MarketDataProvider.valueOf(rawProvider) else null
        }.getOrNull() ?: MarketDataProvider.DERIV

        val rawTtsProvider = prefs[Keys.EXTERNAL_TTS_PROVIDER]
        val parsedTtsProvider = runCatching {
            if (rawTtsProvider != null) ExternalTtsProvider.valueOf(rawTtsProvider) else null
        }.getOrNull() ?: ExternalTtsProvider.GEMINI_TTS

        val rawLocale = prefs[Keys.VOICE_LOCALE_TAG]
        val normalizedLocale = if (rawLocale == "ar-EG") "ar-EG" else "ar-SA"
        val normalizedGeminiVoice = GeminiVoiceCatalog.findById(prefs[Keys.GEMINI_VOICE_NAME]).id
        val rawMode = prefs[Keys.DERIV_ACCOUNT_MODE]
        val normalizedMode = if (rawMode == "LIVE") "LIVE" else "DEMO"

        AppSettings(
            dataProvider = parsedProvider,
            twelveDataApiKey = prefs[Keys.TWELVE_DATA_API_KEY].orEmpty(),
            derivApiToken = prefs[Keys.DERIV_API_TOKEN].orEmpty(),
            derivAppId = prefs[Keys.DERIV_APP_ID]?.ifBlank { "1089" } ?: "1089",
            derivAccountMode = normalizedMode,
            scalperStakeUsd = (prefs[Keys.SCALPER_STAKE_USD] ?: 1.0f).coerceIn(0.35f, 5000f),
            swingStakeUsd = (prefs[Keys.SWING_STAKE_USD] ?: 5.0f).coerceIn(0.35f, 5000f),
            botDerivSymbol = prefs[Keys.BOT_DERIV_SYMBOL]?.ifBlank { "R_100" } ?: "R_100",
            preferFreeLiveFeed = prefs[Keys.PREFER_FREE_LIVE_FEED] ?: false,
            targetRiskReward = prefs[Keys.TARGET_RISK_REWARD] ?: 2.4f,
            atrStopMultiplier = prefs[Keys.ATR_STOP_MULTIPLIER] ?: 1.5f,
            telegramBotToken = prefs[Keys.TELEGRAM_BOT_TOKEN].orEmpty(),
            telegramChatId = prefs[Keys.TELEGRAM_CHAT_ID].orEmpty(),
            accountBalanceUsd = prefs[Keys.ACCOUNT_BALANCE_USD] ?: 200f,
            riskPercent = prefs[Keys.RISK_PERCENT] ?: 1.0f,
            defaultSymbol = prefs[Keys.DEFAULT_SYMBOL] ?: "XAU/USD",
            defaultTimeframe = prefs[Keys.DEFAULT_TIMEFRAME] ?: "1h",
            newsShieldEnabled = prefs[Keys.NEWS_SHIELD_ENABLED] ?: true,
            externalTtsProvider = parsedTtsProvider,
            externalTtsApiKey = prefs[Keys.EXTERNAL_TTS_API_KEY].orEmpty(),
            voiceLocaleTag = normalizedLocale,
            geminiVoiceName = normalizedGeminiVoice,
            analystAvatarPath = prefs[Keys.ANALYST_AVATAR_PATH].orEmpty(),
            executorAvatarPath = prefs[Keys.EXECUTOR_AVATAR_PATH].orEmpty(),
            guardianAvatarPath = prefs[Keys.GUARDIAN_AVATAR_PATH].orEmpty(),
            robotStateIdlePath = prefs[Keys.STATE_IDLE_PATH].orEmpty(),
            robotStateTypingPath = prefs[Keys.STATE_TYPING_PATH].orEmpty(),
            robotStateSpeakingPath = prefs[Keys.STATE_SPEAKING_PATH].orEmpty(),
            robotStateHappyPath = prefs[Keys.STATE_HAPPY_PATH].orEmpty(),
            robotStateAngryPath = prefs[Keys.STATE_ANGRY_PATH].orEmpty(),
            backgroundMonitorEnabled = prefs[Keys.BACKGROUND_MONITOR_ENABLED] ?: true,
            pushNotificationsEnabled = prefs[Keys.PUSH_NOTIFICATIONS_ENABLED] ?: true,
            backgroundTelegramAlertsEnabled = prefs[Keys.BACKGROUND_TELEGRAM_ALERTS_ENABLED] ?: true,
            sentinel24x7ServiceEnabled = prefs[Keys.SENTINEL_24X7_SERVICE_ENABLED] ?: false,
            isFlagSecureEnabled = prefs[Keys.FLAG_SECURE_ENABLED] ?: false
        )
    }

    suspend fun saveApiKey(apiKey: String) {
        context.signalRadarDataStore.edit { prefs ->
            prefs[Keys.TWELVE_DATA_API_KEY] = apiKey.trim()
        }
    }

    suspend fun setPreferFreeLiveFeed(preferFree: Boolean) {
        context.signalRadarDataStore.edit { prefs ->
            prefs[Keys.PREFER_FREE_LIVE_FEED] = preferFree
        }
    }

    suspend fun saveBotTradeSettings(
        accountMode: String,
        scalperStakeUsd: Float,
        swingStakeUsd: Float,
        botDerivSymbol: String
    ) {
        context.signalRadarDataStore.edit { prefs ->
            prefs[Keys.DERIV_ACCOUNT_MODE] = if (accountMode == "LIVE") "LIVE" else "DEMO"
            prefs[Keys.SCALPER_STAKE_USD] = scalperStakeUsd.coerceIn(0.35f, 5000f)
            prefs[Keys.SWING_STAKE_USD] = swingStakeUsd.coerceIn(0.35f, 5000f)
            prefs[Keys.BOT_DERIV_SYMBOL] = botDerivSymbol.ifBlank { "R_100" }
        }
    }

    suspend fun saveBackgroundMonitorSettings(
        backgroundMonitorEnabled: Boolean,
        pushNotificationsEnabled: Boolean,
        backgroundTelegramAlertsEnabled: Boolean,
        sentinel24x7ServiceEnabled: Boolean
    ) {
        context.signalRadarDataStore.edit { prefs ->
            prefs[Keys.BACKGROUND_MONITOR_ENABLED] = backgroundMonitorEnabled
            prefs[Keys.PUSH_NOTIFICATIONS_ENABLED] = pushNotificationsEnabled
            prefs[Keys.BACKGROUND_TELEGRAM_ALERTS_ENABLED] = backgroundTelegramAlertsEnabled
            prefs[Keys.SENTINEL_24X7_SERVICE_ENABLED] = sentinel24x7ServiceEnabled
        }
    }

    suspend fun saveAllSettings(settings: AppSettings) {
        context.signalRadarDataStore.edit { prefs ->
            prefs[Keys.DATA_PROVIDER] = settings.dataProvider.name
            prefs[Keys.TWELVE_DATA_API_KEY] = settings.twelveDataApiKey.trim()
            prefs[Keys.DERIV_API_TOKEN] = settings.derivApiToken.trim()
            prefs[Keys.DERIV_APP_ID] = settings.derivAppId.trim()
            prefs[Keys.DERIV_ACCOUNT_MODE] = if (settings.derivAccountMode == "LIVE") "LIVE" else "DEMO"
            prefs[Keys.SCALPER_STAKE_USD] = settings.scalperStakeUsd.coerceIn(0.35f, 5000f)
            prefs[Keys.SWING_STAKE_USD] = settings.swingStakeUsd.coerceIn(0.35f, 5000f)
            prefs[Keys.BOT_DERIV_SYMBOL] = settings.botDerivSymbol.ifBlank { "R_100" }
            prefs[Keys.PREFER_FREE_LIVE_FEED] = settings.preferFreeLiveFeed
            prefs[Keys.TARGET_RISK_REWARD] = settings.targetRiskReward.coerceIn(1.2f, 4.0f)
            prefs[Keys.ATR_STOP_MULTIPLIER] = settings.atrStopMultiplier.coerceIn(1.0f, 3.0f)
            prefs[Keys.TELEGRAM_BOT_TOKEN] = settings.telegramBotToken.trim()
            prefs[Keys.TELEGRAM_CHAT_ID] = settings.telegramChatId.trim()
            prefs[Keys.ACCOUNT_BALANCE_USD] = settings.accountBalanceUsd.coerceAtLeast(10f)
            prefs[Keys.RISK_PERCENT] = settings.riskPercent.coerceIn(0.25f, 10.0f)
            prefs[Keys.DEFAULT_SYMBOL] = settings.defaultSymbol
            prefs[Keys.DEFAULT_TIMEFRAME] = settings.defaultTimeframe
            prefs[Keys.NEWS_SHIELD_ENABLED] = settings.newsShieldEnabled
            prefs[Keys.EXTERNAL_TTS_PROVIDER] = settings.externalTtsProvider.name
            prefs[Keys.EXTERNAL_TTS_API_KEY] = settings.externalTtsApiKey.trim()
            prefs[Keys.VOICE_LOCALE_TAG] = if (settings.voiceLocaleTag == "ar-EG") "ar-EG" else "ar-SA"
            prefs[Keys.GEMINI_VOICE_NAME] = GeminiVoiceCatalog.findById(settings.geminiVoiceName).id
            prefs[Keys.BACKGROUND_MONITOR_ENABLED] = settings.backgroundMonitorEnabled
            prefs[Keys.PUSH_NOTIFICATIONS_ENABLED] = settings.pushNotificationsEnabled
            prefs[Keys.BACKGROUND_TELEGRAM_ALERTS_ENABLED] = settings.backgroundTelegramAlertsEnabled
            prefs[Keys.SENTINEL_24X7_SERVICE_ENABLED] = settings.sentinel24x7ServiceEnabled
            if (settings.analystAvatarPath.isNotBlank()) {
                prefs[Keys.ANALYST_AVATAR_PATH] = settings.analystAvatarPath
            }
            if (settings.executorAvatarPath.isNotBlank()) {
                prefs[Keys.EXECUTOR_AVATAR_PATH] = settings.executorAvatarPath
            }
            if (settings.guardianAvatarPath.isNotBlank()) {
                prefs[Keys.GUARDIAN_AVATAR_PATH] = settings.guardianAvatarPath
            }
            if (settings.robotStateIdlePath.isNotBlank()) prefs[Keys.STATE_IDLE_PATH] = settings.robotStateIdlePath
            if (settings.robotStateTypingPath.isNotBlank()) prefs[Keys.STATE_TYPING_PATH] = settings.robotStateTypingPath
            if (settings.robotStateSpeakingPath.isNotBlank()) prefs[Keys.STATE_SPEAKING_PATH] = settings.robotStateSpeakingPath
            if (settings.robotStateHappyPath.isNotBlank()) prefs[Keys.STATE_HAPPY_PATH] = settings.robotStateHappyPath
            if (settings.robotStateAngryPath.isNotBlank()) prefs[Keys.STATE_ANGRY_PATH] = settings.robotStateAngryPath
            prefs[Keys.FLAG_SECURE_ENABLED] = settings.isFlagSecureEnabled
        }
    }

    suspend fun setFlagSecureEnabled(enabled: Boolean) {
        context.signalRadarDataStore.edit { prefs ->
            prefs[Keys.FLAG_SECURE_ENABLED] = enabled
        }
    }

    suspend fun saveAgentAvatarPath(roleStorageKey: String, path: String) {
        context.signalRadarDataStore.edit { prefs ->
            when (roleStorageKey) {
                "analyst" -> prefs[Keys.ANALYST_AVATAR_PATH] = path
                "executor" -> prefs[Keys.EXECUTOR_AVATAR_PATH] = path
                "guardian" -> prefs[Keys.GUARDIAN_AVATAR_PATH] = path
                "state_idle" -> prefs[Keys.STATE_IDLE_PATH] = path
                "state_typing" -> prefs[Keys.STATE_TYPING_PATH] = path
                "state_speaking" -> prefs[Keys.STATE_SPEAKING_PATH] = path
                "state_happy" -> prefs[Keys.STATE_HAPPY_PATH] = path
                "state_angry" -> prefs[Keys.STATE_ANGRY_PATH] = path
            }
        }
    }
}
