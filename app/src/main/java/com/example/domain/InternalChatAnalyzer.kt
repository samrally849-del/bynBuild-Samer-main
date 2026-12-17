package com.example.domain

import com.example.data.audio.buildBeastDetailedWhyExplanation
import com.example.data.audio.normalizeArabicVoiceText
import com.example.data.audio.parseVoicePairSymbol
import com.example.data.audio.parseVoiceTimeframe
import com.example.model.GatekeeperStatus
import com.example.model.InternalChatMessage
import com.example.model.SignalDirection
import com.example.model.SignalResult
import com.example.model.Timeframe
import com.example.model.formatPrice

sealed interface InternalChatIntent {
    data class AnalyzeSignal(val symbol: String, val timeframe: Timeframe) : InternalChatIntent
    data class WhyPriceLevel(val price: Double, val rawQuery: String) : InternalChatIntent
    data class RecallSubconsciousMemory(val query: String) : InternalChatIntent
    data class SocialCompanion(val topic: CompanionTopic, val rawQuery: String) : InternalChatIntent
    data object ExplainWhy : InternalChatIntent
    data object ShowLessons : InternalChatIntent
    data object ShowHelp : InternalChatIntent
    data class Unrecognized(val suggestionArabic: String) : InternalChatIntent
}

/**
 * Unified chat parser supporting both professional trading analysis/filters and Social Companion Mode
 * (casual conversation, Arabic jokes/stories, and emotional support).
 */
fun parseInternalChatQuery(
    rawText: String,
    fallbackSymbol: String = "XAU/USD",
    fallbackTimeframe: Timeframe = Timeframe.M15
): InternalChatIntent {
    val norm = normalizeArabicVoiceText(rawText)
    if (norm.isBlank()) {
        return InternalChatIntent.Unrecognized(
            "يرجى كتابة أو نطق طلب التحليل، مثل: «حلل الذهب 15 دقيقة» أو «احكي لي نكتة»."
        )
    }

    if (BeastSovereignEngine.isSubconsciousRecallQuery(rawText)) {
        return InternalChatIntent.RecallSubconsciousMemory(rawText)
    }

    if (norm.contains("دروس") || norm.contains("اخطائي") || norm.contains("خسائري") ||
        norm.contains("lesson") || norm.contains("mistake") || norm.contains("why do i lose")
    ) {
        return InternalChatIntent.ShowLessons
    }

    AutonomousAgentEngine.parsePriceWhyQuery(rawText)?.let { queriedPrice ->
        return InternalChatIntent.WhyPriceLevel(price = queriedPrice, rawQuery = rawText)
    }

    // Explicit Help requests must stay exact (e.g. "مرحبا مساعدة")
    if (norm.contains("مساعد") || norm.contains("اوامر") || norm.contains("help")) {
        return InternalChatIntent.ShowHelp
    }

    // Check explicit emotional support, humor, market stories & casual greetings BEFORE generic trading words
    BeastCompanionEngine.detectCompanionIntent(rawText)?.let { companion ->
        return InternalChatIntent.SocialCompanion(topic = companion.topic, rawQuery = rawText)
    }

    val detectedPair = parseVoicePairSymbol(norm)
    val detectedTf = parseVoiceTimeframe(norm)

    if (detectedPair != null || detectedTf != null) {
        return InternalChatIntent.AnalyzeSignal(
            symbol = detectedPair ?: fallbackSymbol,
            timeframe = detectedTf ?: fallbackTimeframe
        )
    }

    val asksWhyGeneral = norm.contains("لماذا") || norm.contains("ليش") || norm.contains("السبب") ||
        norm.contains("why") || norm.contains("explain") || norm.contains("reason")
    if (asksWhyGeneral) {
        return InternalChatIntent.ExplainWhy
    }

    val asksGeneralAnalysis = norm.contains("حلل") ||
        norm.contains("تحليل") ||
        norm.contains("توصيه") ||
        norm.contains("اشاره") ||
        norm.contains("السوق") ||
        norm.contains("analyze") ||
        norm.contains("signal")
    if (asksGeneralAnalysis) {
        return InternalChatIntent.AnalyzeSignal(
            symbol = fallbackSymbol,
            timeframe = fallbackTimeframe
        )
    }

    val bareGreetingOnly = norm == "مرحبا" || norm == "اهلا" || norm == "سلام" || norm == "من انت"
    if (bareGreetingOnly) {
        return InternalChatIntent.ShowHelp
    }

    // Any remaining open-ended non-trading message seamlessly enters Social Companion AI mode
    return InternalChatIntent.SocialCompanion(
        topic = CompanionTopic.GENERAL_SOCIAL,
        rawQuery = rawText
    )
}

fun buildInternalChatHelpReply(timestampDisplay: String, id: Long = System.currentTimeMillis()): InternalChatMessage {
    return InternalChatMessage(
        id = id,
        isUser = false,
        text = "أهلاً يا ملك! أنا بيست — صديقك ومستشار التداول الذكي 🛡️\n" +
            "يمكنك الدردشة معي كصديق (نكت، قصص، أو دعم وقت التوتر)، أو سؤالي في أي لحظة للعودة فوراً لوضع التداول الاحترافي والفلاتر الخمسة.\n\n" +
            "جرّب الآن:\n" +
            "• حلل الذهب 15 دقيقة (تداول احترافي)\n" +
            "• كيف حالك؟ / ما لونك المفضل؟\n" +
            "• أنا زهقان، احكي لي نكتة\n" +
            "• أنا متوتر / خسرت صفقة",
        timestampDisplay = timestampDisplay
    )
}

fun formatChatSignalReply(
    signal: SignalResult,
    timestampDisplay: String,
    id: Long = System.currentTimeMillis()
): InternalChatMessage {
    val totalFilters = signal.safetyFilters.size.coerceAtLeast(5)
    if (signal.isBlockedByGatekeepers) {
        val failedNames = signal.safetyFilters.filter { !it.passed }.joinToString("، ") { it.nameArabic }
        val replyBody = buildString {
            appendLine("📊 فحص ${signal.instrument.arabicName} (${signal.instrument.symbol}) • فريم ${signal.timeframe.arabicLabel}")
            appendLine("⏸️ الفلاتر غير مكتملة")
            append("🛡️ الفلاتر: ${signal.safetyPassedCount}/$totalFilters")
            if (failedNames.isNotBlank()) {
                append("\n❌ لم يجتز: $failedNames")
            }
        }
        return InternalChatMessage(
            id = id,
            isUser = false,
            text = replyBody,
            timestampDisplay = timestampDisplay,
            symbol = signal.instrument.symbol,
            timeframeLabel = signal.timeframe.shortLabel,
            signalDirection = null,
            confidencePercent = null,
            entryPrice = null,
            stopLoss = null,
            takeProfit = null,
            safetyPassedCount = signal.safetyPassedCount,
            reasonText = null,
            isBlocked = true,
            isWeekendClosed = false,
            isMediumRisk = false
        )
    }

    val d = signal.instrument.decimals
    val actionLabel = when (signal.direction) {
        SignalDirection.BULLISH -> "شراء (BUY) 🟢"
        SignalDirection.BEARISH -> "بيع (SELL) 🔴"
        SignalDirection.NEUTRAL -> "انتظار (WAIT) 🟡"
    }
    val entryStr = formatPrice(signal.entryPrice, d)
    val slStr = formatPrice(signal.stopLoss, d)
    val tpStr = formatPrice(signal.takeProfit, d)
    val whyReason = buildBeastDetailedWhyExplanation(signal)
    val isWarning = signal.gatekeeperStatus == GatekeeperStatus.WARNING
    val isMedRisk = signal.gatekeeperStatus == GatekeeperStatus.MEDIUM_RISK

    val replyBody = buildString {
        appendLine("📊 تحليل ${signal.instrument.arabicName} (${signal.instrument.symbol}) • فريم ${signal.timeframe.arabicLabel}")
        if (isWarning) {
            appendLine("⚠️ تنبيه (${signal.safetyPassedCount}/$totalFilters) — راقب الشرط الناقص")
        } else if (isMedRisk) {
            appendLine("⚠️ مخاطرة متوسطة (Medium Risk) — ${signal.safetyPassedCount}/$totalFilters")
        }
        appendLine("• الإشارة: $actionLabel")
        appendLine("• نسبة الثقة: ${signal.confidencePercent}%")
        appendLine("• سعر الدخول: $entryStr")
        appendLine("• وقف الخسارة (SL): $slStr")
        appendLine("• الهدف (TP): $tpStr")
        appendLine("• الفلاتر الأساسية: ${signal.safetyPassedCount}/$totalFilters")
        appendLine()
        append("💡 السبب:\n$whyReason")
    }

    return InternalChatMessage(
        id = id,
        isUser = false,
        text = replyBody,
        timestampDisplay = timestampDisplay,
        symbol = signal.instrument.symbol,
        timeframeLabel = signal.timeframe.shortLabel,
        signalDirection = signal.direction,
        confidencePercent = signal.confidencePercent,
        entryPrice = entryStr,
        stopLoss = slStr,
        takeProfit = tpStr,
        safetyPassedCount = signal.safetyPassedCount,
        reasonText = whyReason,
        isBlocked = false,
        isWeekendClosed = false,
        isMediumRisk = isMedRisk || isWarning
    )
}

fun appendChatMessageCapped(
    current: List<InternalChatMessage>,
    newMessage: InternalChatMessage,
    maxCount: Int = 10
): List<InternalChatMessage> {
    return (current + newMessage).takeLast(maxCount)
}
