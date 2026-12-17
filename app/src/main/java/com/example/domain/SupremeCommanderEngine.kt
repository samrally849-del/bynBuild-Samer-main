package com.example.domain

import com.example.data.audio.BeastVoiceCommand

enum class CommandInputSource(val arabicLabel: String) {
    VOICE("صوت"),
    TEXT("نص")
}

data class CommanderDispatchPlan(
    val targetRoles: List<TriAgentRole>,
    val instructionArabic: String,
    val executionActionLabelArabic: String
) {
    val targetRolesSummaryArabic: String
        get() = when {
            targetRoles.size >= 3 -> "جميع الوكلاء (المحلل + المنفذ + الحارس)"
            targetRoles.isEmpty() -> "بيست (القائد المركزي)"
            else -> targetRoles.joinToString(" + ") { role ->
                when (role) {
                    TriAgentRole.ANALYST_A -> "المحلل"
                    TriAgentRole.EXECUTOR_B -> "المنفذ"
                    TriAgentRole.GUARDIAN_C -> "الحارس"
                }
            }
        }
}

data class HierarchicalCommandTrace(
    val rawUserCommand: String,
    val source: CommandInputSource,
    val stage1UserToBeastArabic: String,
    val stage2BeastToAgentsArabic: String,
    val stage3AgentsExecutionArabic: String,
    val stage4BeastToUserArabic: String,
    val targetRoles: List<TriAgentRole>,
    val timestampMillis: Long = System.currentTimeMillis()
)

object SupremeCommanderEngine {

    fun buildDispatchPlan(command: BeastVoiceCommand): CommanderDispatchPlan {
        return when (command) {
            BeastVoiceCommand.StartAllBots -> CommanderDispatchPlan(
                targetRoles = listOf(TriAgentRole.ANALYST_A, TriAgentRole.EXECUTOR_B, TriAgentRole.GUARDIAN_C),
                instructionArabic = "تشغيل البوتات وتفعيل الفحص والتنفيذ والحماية على السوق",
                executionActionLabelArabic = "تفعيل المحلل (5m/15m) + المنفذ + الحارس 24/7"
            )
            BeastVoiceCommand.StopAllBots -> CommanderDispatchPlan(
                targetRoles = listOf(TriAgentRole.ANALYST_A, TriAgentRole.EXECUTOR_B, TriAgentRole.GUARDIAN_C),
                instructionArabic = "إيقاف جميع البوتات والانتقال إلى وضع السكون",
                executionActionLabelArabic = "إيقاف حلقات الفحص والتداول مؤقتاً"
            )
            is BeastVoiceCommand.SwitchIndicatorMode -> CommanderDispatchPlan(
                targetRoles = listOf(TriAgentRole.ANALYST_A),
                instructionArabic = if (command.rsiOnly) {
                    "تبديل مجموعة المؤشرات إلى RSI (14) فقط"
                } else {
                    "استعادة جميع المؤشرات الفنية (EMA + MACD + RSI + ADX)"
                },
                executionActionLabelArabic = if (command.rsiOnly) {
                    "تحديث الشارت ولوحة المؤشرات إلى RSI فقط"
                } else {
                    "إعادة رسم كل المؤشرات على الشارت والمحلل"
                }
            )
            BeastVoiceCommand.QueryDailyProfit -> CommanderDispatchPlan(
                targetRoles = listOf(TriAgentRole.ANALYST_A, TriAgentRole.GUARDIAN_C),
                instructionArabic = "جرد أرباح وخسائر اليوم وحساب الصفقات المفتوحة",
                executionActionLabelArabic = "قراءة سجل الصفقات اليومية وحساب صافي الربح"
            )
            BeastVoiceCommand.QueryCentralEngine -> CommanderDispatchPlan(
                targetRoles = listOf(TriAgentRole.ANALYST_A, TriAgentRole.EXECUTOR_B, TriAgentRole.GUARDIAN_C),
                instructionArabic = "تقرير الطبقات الست للمحرك المركزي (البيانات، التحليل، 8 فلاتر، التنفيذ، التعلم، والأمان)",
                executionActionLabelArabic = "قراءة حالة SQLite وأوزان الفلاتر وطبقة الأمان"
            )
            BeastVoiceCommand.QueryHiveMind -> CommanderDispatchPlan(
                targetRoles = listOf(TriAgentRole.ANALYST_A, TriAgentRole.EXECUTOR_B, TriAgentRole.GUARDIAN_C),
                instructionArabic = "جمع تصويت العقل الجمعي من الوكلاء العشرة وتحديد القرار الوحيد",
                executionActionLabelArabic = "قراءة إجماع الوكلاء العشرة (BUY / SELL / WAIT) وثقة 98% / 75%"
            )
            BeastVoiceCommand.QueryInsideCandle -> CommanderDispatchPlan(
                targetRoles = listOf(TriAgentRole.ANALYST_A, TriAgentRole.GUARDIAN_C),
                instructionArabic = "تشريح الشمعة الحالية من الداخل وحساب نقاط التحكم (> 80)",
                executionActionLabelArabic = "فحص الجسم والفتائل وحجم 20 شمعة والزخم وتوقع الشمعة القادمة"
            )
            BeastVoiceCommand.CloseAllTrades -> CommanderDispatchPlan(
                targetRoles = listOf(TriAgentRole.EXECUTOR_B, TriAgentRole.GUARDIAN_C),
                instructionArabic = "إغلاق جميع الصفقات المفتوحة وتأمين الرصيد فوراً",
                executionActionLabelArabic = "إرسال أمر بيع العقود المفتوحة وإغلاق المراكز"
            )
            BeastVoiceCommand.ConfirmHalfProfitLock -> CommanderDispatchPlan(
                targetRoles = listOf(TriAgentRole.EXECUTOR_B, TriAgentRole.GUARDIAN_C),
                instructionArabic = "إغلاق 50% من الصفقة ونقل الوقف لنقطة الدخول",
                executionActionLabelArabic = "تأمين نصف الأرباح وتفعيل Break-Even"
            )
            is BeastVoiceCommand.OpenDirectionalTrade -> CommanderDispatchPlan(
                targetRoles = listOf(TriAgentRole.ANALYST_A, TriAgentRole.EXECUTOR_B, TriAgentRole.GUARDIAN_C),
                instructionArabic = "فحص شروط الصراحة والأمان قبل فتح صفقة ${command.requestedDirection.arabicTitle}",
                executionActionLabelArabic = "التحقق من الاتجاه والفلاتر وتنفيذ الصفقة أو رفضها"
            )
            BeastVoiceCommand.SimulateTrade -> CommanderDispatchPlan(
                targetRoles = listOf(TriAgentRole.EXECUTOR_B, TriAgentRole.GUARDIAN_C),
                instructionArabic = "تقييم وفتح صفقة تجريبية متوافقة مع الاتجاه",
                executionActionLabelArabic = "فحص جودة الإشارة وفتح المحاكاة"
            )
            is BeastVoiceCommand.AnalyzePair -> CommanderDispatchPlan(
                targetRoles = listOf(TriAgentRole.ANALYST_A),
                instructionArabic = "تحليل ${command.symbol ?: "السوق"} ${command.timeframe?.arabicLabel ?: ""}".trim(),
                executionActionLabelArabic = "جلب الشموع وحساب الفلاتر والإشارة"
            )
            is BeastVoiceCommand.FollowUpQuestion,
            BeastVoiceCommand.ExplainWhy,
            is BeastVoiceCommand.WhyPriceLevel -> CommanderDispatchPlan(
                targetRoles = listOf(TriAgentRole.ANALYST_A),
                instructionArabic = "تفسير الأهداف والمستويات السعرية وأسباب الإشارة",
                executionActionLabelArabic = "استخراج قراءات المحلل الفني والسيولة"
            )
            BeastVoiceCommand.ShowLearningLessons,
            BeastVoiceCommand.RecallMemory,
            is BeastVoiceCommand.RecallSubconsciousMemory -> CommanderDispatchPlan(
                targetRoles = listOf(TriAgentRole.ANALYST_A, TriAgentRole.GUARDIAN_C),
                instructionArabic = "استرجاع الذاكرة والدروس المستفادة لمدة 30 يوماً",
                executionActionLabelArabic = "البحث في سجل العقل الباطن والدروس"
            )
            is BeastVoiceCommand.ToggleEagleEye,
            BeastVoiceCommand.OpenSafetyFilters,
            BeastVoiceCommand.OpenNews,
            BeastVoiceCommand.TakeCareOfEverything -> CommanderDispatchPlan(
                targetRoles = listOf(TriAgentRole.ANALYST_A, TriAgentRole.EXECUTOR_B, TriAgentRole.GUARDIAN_C),
                instructionArabic = "تنسيق القيادة العليا: فحص الأخبار والفلاتر والسيولة والتنفيذ الآمن",
                executionActionLabelArabic = "تشغيل بروتوكول الحماية والتحليل المتكامل"
            )
            BeastVoiceCommand.OpenMultiAgentBot -> CommanderDispatchPlan(
                targetRoles = listOf(TriAgentRole.EXECUTOR_B),
                instructionArabic = "فتح لوحة بوت التداول المتعدد",
                executionActionLabelArabic = "الانتقال إلى شاشة المنفّذ وDeriv"
            )
            BeastVoiceCommand.OpenScanner,
            BeastVoiceCommand.OpenLiveChart,
            BeastVoiceCommand.OpenCurrencyStrength,
            BeastVoiceCommand.OpenOracle,
            BeastVoiceCommand.OpenKineticMemory,
            BeastVoiceCommand.GoMainPage -> CommanderDispatchPlan(
                targetRoles = listOf(TriAgentRole.ANALYST_A),
                instructionArabic = "توجيه المستخدم نحو أداة التحليل والشارت المطلوبة",
                executionActionLabelArabic = "تحديث الواجهة والانتقال للشاشة المستهدفة"
            )
            BeastVoiceCommand.OpenAgentRoom,
            BeastVoiceCommand.OpenSettings,
            BeastVoiceCommand.OpenThroneRoom,
            BeastVoiceCommand.OpenSciFiHub,
            BeastVoiceCommand.OpenHolographicDesk,
            BeastVoiceCommand.OpenChat,
            BeastVoiceCommand.GoBack,
            BeastVoiceCommand.NextPage,
            BeastVoiceCommand.PreviousPage,
            is BeastVoiceCommand.GoToPage,
            BeastVoiceCommand.WhereAmI,
            BeastVoiceCommand.ScrollDown,
            BeastVoiceCommand.ScrollUp -> CommanderDispatchPlan(
                targetRoles = listOf(TriAgentRole.GUARDIAN_C),
                instructionArabic = "توجيه الملاحة داخل المنصة بأمان",
                executionActionLabelArabic = "تنفيذ الانتقال أو التمرير المطلوب"
            )
            BeastVoiceCommand.GreetRoyalKing,
            is BeastVoiceCommand.SocialCompanionVoice,
            is BeastVoiceCommand.PerformRobotTrick,
            is BeastVoiceCommand.ClarifyIntent -> CommanderDispatchPlan(
                targetRoles = listOf(TriAgentRole.ANALYST_A, TriAgentRole.EXECUTOR_B, TriAgentRole.GUARDIAN_C),
                instructionArabic = "التفاعل الاجتماعي والحركي المباشر مع الملك",
                executionActionLabelArabic = "توليد رد بيست وتفاعل الروبوتات"
            )
        }
    }

    fun buildTrace(
        rawUserCommand: String,
        source: CommandInputSource,
        plan: CommanderDispatchPlan,
        executionResultArabic: String,
        finalReplyToUserArabic: String
    ): HierarchicalCommandTrace {
        val cleanInput = rawUserCommand.trim().ifBlank { plan.instructionArabic }
        return HierarchicalCommandTrace(
            rawUserCommand = cleanInput,
            source = source,
            stage1UserToBeastArabic = "١. الملك (${source.arabicLabel}) ← بيست: «$cleanInput»",
            stage2BeastToAgentsArabic = "٢. بيست ← ${plan.targetRolesSummaryArabic}: ${plan.instructionArabic}",
            stage3AgentsExecutionArabic = "٣. الوكلاء ← التنفيذ: ${executionResultArabic.ifBlank { plan.executionActionLabelArabic }}",
            stage4BeastToUserArabic = "٤. بيست ← الملك: $finalReplyToUserArabic",
            targetRoles = plan.targetRoles
        )
    }
}
