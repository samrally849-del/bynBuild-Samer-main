package com.example.di

import android.content.Context
import com.example.data.ai.ChartAiRepository
import com.example.data.audio.CommandCenterAudioEngine
import com.example.data.local.BotTradeDatabase
import com.example.data.local.BotTradeRepository
import com.example.data.local.SciFiPlatformRepository
import com.example.data.local.SettingsRepository
import com.example.data.remote.BotSignalBackendService
import com.example.data.remote.DerivApiClient
import com.example.data.remote.MarketDataRepository
import com.example.data.remote.NewsRepository
import com.example.data.remote.TelegramRepository
import com.example.domain.MultiAgentBotEngine
import com.example.domain.SciFiAnalyticsEngine
import com.example.domain.TechnicalIndicatorEngine

import com.example.security.DeviceBindingManager
import com.example.security.FortressVaultRepository
import com.example.security.MilitaryCryptoManager
import com.example.security.RootAndTamperDetector

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val militaryCryptoManager: MilitaryCryptoManager by lazy {
        MilitaryCryptoManager()
    }

    val fortressVaultRepository: FortressVaultRepository by lazy {
        FortressVaultRepository(appContext, militaryCryptoManager)
    }

    val rootAndTamperDetector: RootAndTamperDetector by lazy {
        RootAndTamperDetector(appContext)
    }

    val deviceBindingManager: DeviceBindingManager by lazy {
        DeviceBindingManager(appContext)
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(appContext)
    }

    val botTradeDatabase: BotTradeDatabase by lazy {
        BotTradeDatabase.getInstance(appContext)
    }

    val botTradeRepository: BotTradeRepository by lazy {
        BotTradeRepository(botTradeDatabase.botTradeDao())
    }

    val sciFiPlatformRepository: SciFiPlatformRepository by lazy {
        SciFiPlatformRepository(appContext)
    }

    val derivApiClient: DerivApiClient by lazy {
        DerivApiClient()
    }

    val marketDataRepository: MarketDataRepository by lazy {
        MarketDataRepository(derivApiClient = derivApiClient)
    }

    val newsRepository: NewsRepository by lazy {
        NewsRepository()
    }

    val telegramRepository: TelegramRepository by lazy {
        TelegramRepository()
    }

    val indicatorEngine: TechnicalIndicatorEngine by lazy {
        TechnicalIndicatorEngine()
    }

    val multiAgentBotEngine: MultiAgentBotEngine by lazy {
        MultiAgentBotEngine(indicatorEngine = indicatorEngine)
    }

    val sciFiAnalyticsEngine: SciFiAnalyticsEngine by lazy {
        SciFiAnalyticsEngine()
    }

    val botSignalBackendService: BotSignalBackendService by lazy {
        BotSignalBackendService(
            marketDataRepository = marketDataRepository,
            indicatorEngine = indicatorEngine
        )
    }

    val centralEngineDatabase: com.example.data.local.CentralEngineDatabase by lazy {
        com.example.data.local.CentralEngineDatabase.getInstance(appContext)
    }

    val centralEngineRepository: com.example.data.local.CentralEngineRepository by lazy {
        com.example.data.local.CentralEngineRepository(centralEngineDatabase.centralEngineDao())
    }

    val centralEngine: com.example.central.CentralEngine by lazy {
        com.example.central.CentralEngine(
            botSignalBackendService = botSignalBackendService,
            centralRepository = centralEngineRepository,
            derivApiClient = derivApiClient,
            botTradeRepository = botTradeRepository,
            indicatorEngine = indicatorEngine
        )
    }

    val chartAiRepository: ChartAiRepository by lazy {
        ChartAiRepository(appContext)
    }

    val beastCompanionAiRepository: com.example.data.ai.BeastCompanionAiRepository by lazy {
        com.example.data.ai.BeastCompanionAiRepository()
    }

    val geminiTtsRepository: com.example.data.audio.GeminiTtsRepository by lazy {
        com.example.data.audio.GeminiTtsRepository()
    }

    val commandCenterAudioEngine: CommandCenterAudioEngine by lazy {
        CommandCenterAudioEngine(
            context = appContext,
            geminiTtsRepository = geminiTtsRepository
        )
    }
}
