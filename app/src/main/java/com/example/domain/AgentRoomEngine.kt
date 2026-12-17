package com.example.domain

import com.example.data.audio.normalizeArabicVoiceText
import com.example.ui.media.AgentAvatarRole

const val AGENT_ROOM_ROYAL_GREETING_ARABIC =
    "أهلاً بك يا ملك! أنا بيست، والوكلاء الثلاثة المحلل والمنفذ والحارس في خدمتك الآن."

object AgentRoomEngine {

    fun isRoyalGreetingPhrase(text: String): Boolean {
        if (text.isBlank()) return false
        val norm = normalizeArabicVoiceText(text)
        return norm.contains("اهلا بك يا ملك") ||
            norm.contains("اهلا يا ملك") ||
            norm.contains("مرحبا يا ملك") ||
            norm.contains("تحية الملك") ||
            norm.contains("welcome king")
    }

    fun resolveSpeakingAgentRole(
        spokenText: String,
        preferredRole: AgentAvatarRole? = null
    ): AgentAvatarRole {
        if (spokenText.isBlank()) return preferredRole ?: AgentAvatarRole.ANALYST
        val norm = normalizeArabicVoiceText(spokenText)

        // Guardian (protection, profit lock, vocal stress, news danger, night vision)
        if (norm.contains("الحارس") ||
            norm.contains("حماي") ||
            norm.contains("تامين") ||
            norm.contains("قفل الارباح") ||
            norm.contains("اغلاق النصف") ||
            norm.contains("متوتر") ||
            norm.contains("خطير") ||
            norm.contains("السوق نائم") ||
            norm.contains("خسرت 5") ||
            norm.contains("guardian") ||
            norm.contains("protect")
        ) {
            return AgentAvatarRole.GUARDIAN
        }

        // Executor (trades, entries, Deriv bot execution)
        if (norm.contains("المنفذ") ||
            norm.contains("تنفيذ") ||
            norm.contains("صفق") ||
            norm.contains("بوت") ||
            norm.contains("deriv") ||
            norm.contains("يفتح") ||
            norm.contains("محاكاه") ||
            norm.contains("executor")
        ) {
            return AgentAvatarRole.EXECUTOR
        }

        // Analyst (signals, market analysis, indicators, oracle, dark pool)
        if (norm.contains("المحلل") ||
            norm.contains("تحليل") ||
            norm.contains("اشار") ||
            norm.contains("الذهب") ||
            norm.contains("اليورو") ||
            norm.contains("البيتكوين") ||
            norm.contains("ثقه") ||
            norm.contains("البصيره") ||
            norm.contains("عين الصقر") ||
            norm.contains("analyst")
        ) {
            return AgentAvatarRole.ANALYST
        }

        return preferredRole ?: AgentAvatarRole.ANALYST
    }
}
