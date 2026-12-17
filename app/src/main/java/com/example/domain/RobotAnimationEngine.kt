package com.example.domain

import com.example.data.audio.BeastVoiceTone
import com.example.data.audio.normalizeArabicVoiceText

enum class RobotActionTrick(val arabicLabel: String) {
    NONE("وضع الاستعداد"),
    JUMP("قفزة احتفالية"),
    HEAD_SHAKE("هز الرأس وحزن"),
    SPIN_360("دوران 360°"),
    BACKFLIP("شقلبة خلفية")
}

enum class WorkspaceCommandPhase(val arabicLabel: String) {
    IDLE_WATCHING_SCREENS("يراقب الشاشات بهدوء"),
    ANALYZING_TYPING("يكتب ويحلل البيانات على اللابتوب..."),
    TURNING_TO_USER_SPEAKING("يتجه إليك ويعرض التحليل")
}

data class RobotTrickOutcome(
    val trick: RobotActionTrick,
    val emotionOverride: RobotEmotionState?,
    val spokenReplyArabic: String,
    val voiceTone: BeastVoiceTone
)

object RobotAnimationEngine {

    /**
     * Parses game-like robot animation commands from voice or text:
     * - "Good job" / profit -> JUMP
     * - "Bad trade" / loss -> HEAD_SHAKE
     * - "Spin" / "Rotate" -> SPIN_360
     * - "Celebrate" / backflip -> BACKFLIP
     */
    fun detectRobotActionTrick(rawTranscript: String): RobotActionTrick? {
        val norm = normalizeArabicVoiceText(rawTranscript)
        if (norm.isBlank()) return null

        // Backflip / Celebrate first (more specific than jump)
        val backflipTriggers = listOf(
            "celebrate", "backflip", "back flip", "do a flip", "flip", "party",
            "احتفل", "احتفال", "شقلبه", "شقلبه خلفيه", "تشقلب", "سوي شقلبه"
        )
        if (backflipTriggers.any { norm.contains(it) }) {
            return RobotActionTrick.BACKFLIP
        }

        // 360 Spin / Rotate
        val spinTriggers = listOf(
            "spin", "rotate", "turn around", "360", "do a spin",
            "دوران", "در 360", "لف حول نفسك", "لفه كامله", "استدر", "التف"
        )
        if (spinTriggers.any { norm.contains(it) } || norm == "دور" || norm == "لف") {
            return RobotActionTrick.SPIN_360
        }

        // Jump ("Good job", profit, victory)
        val jumpTriggers = listOf(
            "good job", "great job", "nice job", "well done", "nice trade",
            "made a profit", "profit", "we won", "jump",
            "احسنت", "برافو", "كفو", "عاش", "عمل رائع", "ربح", "ربحت",
            "صفقه رابحه", "اقفز", "قفزه", "نط"
        )
        if (jumpTriggers.any { norm.contains(it) }) {
            return RobotActionTrick.JUMP
        }

        // Head shake + sad ("Bad trade", loss)
        val sadShakeTriggers = listOf(
            "bad trade", "bad decision", "terrible trade", "shake head",
            "صفقه سيئه", "صفقه خاسره", "قرار سيء", "هز الراس", "هز راسك",
            "خساره كبيره"
        )
        if (sadShakeTriggers.any { norm.contains(it) }) {
            return RobotActionTrick.HEAD_SHAKE
        }

        return null
    }

    fun buildTrickOutcome(
        trick: RobotActionTrick,
        isArabic: Boolean = true
    ): RobotTrickOutcome {
        return when (trick) {
            RobotActionTrick.JUMP -> RobotTrickOutcome(
                trick = RobotActionTrick.JUMP,
                emotionOverride = RobotEmotionState.HAPPY_GREEN,
                spokenReplyArabic = if (isArabic) {
                    "يسعدني سماع ذلك يا ملك! صفقة موفقة وأرباح مباركة — أنا في قمة الحماس!"
                } else {
                    "Awesome job, King! Profit secured — jumping with joy!"
                },
                voiceTone = BeastVoiceTone.CHEERFUL
            )
            RobotActionTrick.HEAD_SHAKE -> RobotTrickOutcome(
                trick = RobotActionTrick.HEAD_SHAKE,
                emotionOverride = RobotEmotionState.ANGRY_RED,
                spokenReplyArabic = if (isArabic) {
                    "أهز رأسي بأسف... صفقة غير موفقة، دعنا نراجع السبب ولا نكرر الخطأ يا ملك."
                } else {
                    "Bad trade... shaking my head. Let's pause and protect your capital."
                },
                voiceTone = BeastVoiceTone.FIRM_SERIOUS
            )
            RobotActionTrick.SPIN_360 -> RobotTrickOutcome(
                trick = RobotActionTrick.SPIN_360,
                emotionOverride = RobotEmotionState.CALM_BLUE,
                spokenReplyArabic = if (isArabic) {
                    "دوران كامل 360 درجة! جميع الشاشات والرادارات تحت السيطرة يا ملك."
                } else {
                    "360-degree scan complete! All command screens locked in."
                },
                voiceTone = BeastVoiceTone.CHEERFUL
            )
            RobotActionTrick.BACKFLIP -> RobotTrickOutcome(
                trick = RobotActionTrick.BACKFLIP,
                emotionOverride = RobotEmotionState.HAPPY_GREEN,
                spokenReplyArabic = if (isArabic) {
                    "شقلبة خلفية احتفالية للأسطورة! احتفال ملكي بالأداء القوي يا ملك!"
                } else {
                    "Celebratory backflip activated! King-level precision!"
                },
                voiceTone = BeastVoiceTone.CHEERFUL
            )
            RobotActionTrick.NONE -> RobotTrickOutcome(
                trick = RobotActionTrick.NONE,
                emotionOverride = null,
                spokenReplyArabic = "",
                voiceTone = BeastVoiceTone.CALM
            )
        }
    }

    fun resolveWorkspacePhase(
        isAnalyzingSignal: Boolean,
        isSpeakingNow: Boolean,
        isTypingHoldActive: Boolean
    ): WorkspaceCommandPhase {
        return when {
            isAnalyzingSignal || isTypingHoldActive -> WorkspaceCommandPhase.ANALYZING_TYPING
            isSpeakingNow -> WorkspaceCommandPhase.TURNING_TO_USER_SPEAKING
            else -> WorkspaceCommandPhase.IDLE_WATCHING_SCREENS
        }
    }

    fun resolveVisualGifState(
        phase: WorkspaceCommandPhase,
        emotion: RobotEmotionState,
        activeTrick: RobotActionTrick,
        isSpeakingNow: Boolean
    ): RobotVisualGifState {
        return when {
            phase == WorkspaceCommandPhase.ANALYZING_TYPING -> RobotVisualGifState.ANALYZING_TYPING
            activeTrick == RobotActionTrick.JUMP || activeTrick == RobotActionTrick.BACKFLIP ->
                RobotVisualGifState.HAPPY_CELEBRATING
            activeTrick == RobotActionTrick.HEAD_SHAKE || activeTrick == RobotActionTrick.SPIN_360 ->
                RobotVisualGifState.ANGRY_SHAKING_OR_SPIN
            isSpeakingNow || phase == WorkspaceCommandPhase.TURNING_TO_USER_SPEAKING ->
                RobotVisualGifState.SPEAKING_WAVING
            emotion == RobotEmotionState.ANGRY_RED -> RobotVisualGifState.ANGRY_SHAKING_OR_SPIN
            emotion == RobotEmotionState.HAPPY_GREEN -> RobotVisualGifState.HAPPY_CELEBRATING
            else -> RobotVisualGifState.IDLE_SITTING
        }
    }
}

enum class RobotVisualGifState(val arabicLabel: String) {
    IDLE_SITTING("جالس يراقب (Sitting)"),
    ANALYZING_TYPING("يكتب على اللابتوب (Typing)"),
    SPEAKING_WAVING("يتكلم ويلوّح (Waving)"),
    HAPPY_CELEBRATING("سعيد ويحتفل (Celebrating)"),
    ANGRY_SHAKING_OR_SPIN("غاضب / يهز رأسه (Angry)")
}
