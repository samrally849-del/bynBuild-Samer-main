package com.example

import com.example.data.audio.BeastVoiceCommand
import com.example.data.audio.parseBeastVoiceCommand
import com.example.data.local.BotAgentType
import com.example.data.local.BotTradeEntity
import com.example.data.local.BotTradeStatus
import com.example.domain.CommandInputSource
import com.example.domain.SupremeCommanderEngine
import com.example.domain.TriAgentRole
import com.example.model.SignalDirection
import com.example.model.SimulatedTrade
import com.example.model.SimulatedTradeStatus
import com.example.ui.viewmodel.computeDailyProfitSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class SupremeCommanderVoiceTest {

    @Test
    fun parsesSupremeCommanderBotAndIndicatorAndTradeVoiceCommands() {
        assertEquals(BeastVoiceCommand.StartAllBots, parseBeastVoiceCommand("شغل البوتات"))
        assertEquals(BeastVoiceCommand.StartAllBots, parseBeastVoiceCommand("شغل الوكلاء"))
        assertEquals(BeastVoiceCommand.StartAllBots, parseBeastVoiceCommand("start bots"))
        assertEquals(BeastVoiceCommand.StartAllBots, parseBeastVoiceCommand("activate agents"))

        assertEquals(BeastVoiceCommand.StopAllBots, parseBeastVoiceCommand("طفي البوتات"))
        assertEquals(BeastVoiceCommand.StopAllBots, parseBeastVoiceCommand("طفي الوكلاء"))
        assertEquals(BeastVoiceCommand.StopAllBots, parseBeastVoiceCommand("stop bots"))
        assertEquals(BeastVoiceCommand.StopAllBots, parseBeastVoiceCommand("pause agents"))

        assertEquals(BeastVoiceCommand.QueryDailyProfit, parseBeastVoiceCommand("كم ربحنا اليوم؟"))
        assertEquals(BeastVoiceCommand.QueryDailyProfit, parseBeastVoiceCommand("ربح اليوم"))
        assertEquals(BeastVoiceCommand.QueryDailyProfit, parseBeastVoiceCommand("how much did we make today"))

        assertEquals(BeastVoiceCommand.SwitchIndicatorMode(rsiOnly = true), parseBeastVoiceCommand("استخدم RSI فقط"))
        assertEquals(BeastVoiceCommand.SwitchIndicatorMode(rsiOnly = true), parseBeastVoiceCommand("use rsi only"))
        assertEquals(BeastVoiceCommand.SwitchIndicatorMode(rsiOnly = false), parseBeastVoiceCommand("رجع كل المؤشرات"))
        assertEquals(BeastVoiceCommand.SwitchIndicatorMode(rsiOnly = false), parseBeastVoiceCommand("restore all indicators"))

        assertEquals(BeastVoiceCommand.CloseAllTrades, parseBeastVoiceCommand("اغلق الصفقات"))
        assertEquals(BeastVoiceCommand.CloseAllTrades, parseBeastVoiceCommand("اقفل الصفقة"))
        assertEquals(BeastVoiceCommand.CloseAllTrades, parseBeastVoiceCommand("close all trades"))

        // Existing commands remain non-colliding
        assertEquals(BeastVoiceCommand.ConfirmHalfProfitLock, parseBeastVoiceCommand("اغلق النصف"))
        assertEquals(BeastVoiceCommand.ToggleEagleEye(enable = false), parseBeastVoiceCommand("اطفي عين الصقر"))
        assertEquals(BeastVoiceCommand.OpenAgentRoom, parseBeastVoiceCommand("افتح غرفة الوكلاء"))
        assertEquals(BeastVoiceCommand.OpenMultiAgentBot, parseBeastVoiceCommand("open the trading bot"))
    }

    @Test
    fun hierarchicalSupremeCommanderRoutesUserToBeastToAgentsAndConfirmsToUser() {
        val startPlan = SupremeCommanderEngine.buildDispatchPlan(BeastVoiceCommand.StartAllBots)
        assertEquals(
            listOf(TriAgentRole.ANALYST_A, TriAgentRole.EXECUTOR_B, TriAgentRole.GUARDIAN_C),
            startPlan.targetRoles
        )
        val trace = SupremeCommanderEngine.buildTrace(
            rawUserCommand = "شغل البوتات",
            source = CommandInputSource.TEXT,
            plan = startPlan,
            executionResultArabic = startPlan.executionActionLabelArabic,
            finalReplyToUserArabic = "تم تشغيل الوكلاء يا ملك!"
        )
        assertTrue(trace.stage1UserToBeastArabic.contains("شغل البوتات"))
        assertTrue(trace.stage2BeastToAgentsArabic.contains("جميع الوكلاء"))
        assertTrue(trace.stage3AgentsExecutionArabic.contains("تفعيل"))
        assertTrue(trace.stage4BeastToUserArabic.contains("تم تشغيل الوكلاء"))

        val rsiPlan = SupremeCommanderEngine.buildDispatchPlan(BeastVoiceCommand.SwitchIndicatorMode(rsiOnly = true))
        assertEquals(listOf(TriAgentRole.ANALYST_A), rsiPlan.targetRoles)

        val closePlan = SupremeCommanderEngine.buildDispatchPlan(BeastVoiceCommand.CloseAllTrades)
        assertEquals(listOf(TriAgentRole.EXECUTOR_B, TriAgentRole.GUARDIAN_C), closePlan.targetRoles)

        val navSettingsPlan = SupremeCommanderEngine.buildDispatchPlan(BeastVoiceCommand.OpenSettings)
        assertEquals(listOf(TriAgentRole.GUARDIAN_C), navSettingsPlan.targetRoles)
    }

    @Test
    fun computesDailyProfitSummaryAcrossBotAndSimulatedTradesForTodayOnly() {
        val tz = TimeZone.getTimeZone("UTC")
        val now = 1_750_000_000_000L // arbitrary mid-day UTC timestamp
        val twoDaysAgo = now - 48L * 3_600_000L

        val trades = listOf(
            BotTradeEntity(
                id = 1L,
                agentType = BotAgentType.SCALPER.name,
                accountMode = "DEMO",
                symbol = "XAU/USD",
                derivSymbol = "frxXAUUSD",
                timeframe = "5m",
                contractType = "CALL",
                stakeUsd = 10.0,
                payoutUsd = 19.5,
                entryPrice = 3000.0,
                pnlUsd = 9.5,
                status = BotTradeStatus.WIN.name,
                openedAtMillis = now - 3_600_000L,
                closedAtMillis = now - 1_800_000L
            ),
            BotTradeEntity(
                id = 2L,
                agentType = BotAgentType.SWING.name,
                accountMode = "DEMO",
                symbol = "EUR/USD",
                derivSymbol = "frxEURUSD",
                timeframe = "15m",
                contractType = "PUT",
                stakeUsd = 10.0,
                payoutUsd = 0.0,
                entryPrice = 1.10,
                pnlUsd = -3.0,
                status = BotTradeStatus.LOSS.name,
                openedAtMillis = now - 7_200_000L,
                closedAtMillis = now - 900_000L
            ),
            // Yesterday / old trade must NOT be included in today's profit
            BotTradeEntity(
                id = 3L,
                agentType = BotAgentType.SWING.name,
                accountMode = "DEMO",
                symbol = "GBP/USD",
                derivSymbol = "frxGBPUSD",
                timeframe = "15m",
                contractType = "CALL",
                stakeUsd = 10.0,
                payoutUsd = 19.5,
                entryPrice = 1.25,
                pnlUsd = 50.0,
                status = BotTradeStatus.WIN.name,
                openedAtMillis = twoDaysAgo,
                closedAtMillis = twoDaysAgo + 900_000L
            )
        )

        val sim = SimulatedTrade(
            id = 99L,
            symbol = "XAU/USD",
            decimals = 2,
            direction = SignalDirection.BULLISH,
            entryPrice = 3010.0,
            currentPrice = 3015.0,
            stopLoss = 3000.0,
            takeProfit = 3030.0,
            lotSize = 0.1,
            pnlUsd = 4.0,
            status = SimulatedTradeStatus.OPEN
        )

        val summary = computeDailyProfitSummary(
            trades = trades,
            simulatedTrade = sim,
            nowMillis = now,
            timeZone = tz
        )

        assertEquals(10.5, summary.netPnlUsd, 0.001)
        assertEquals(1, summary.wins)
        assertEquals(1, summary.losses)
        assertEquals(1, summary.openTrades)
        assertTrue(summary.toArabicReport().contains("+10.50"))
    }
}
