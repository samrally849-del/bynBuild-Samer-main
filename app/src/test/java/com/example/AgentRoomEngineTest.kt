package com.example

import com.example.data.audio.BeastVoiceCommand
import com.example.data.audio.parseBeastVoiceCommand
import com.example.domain.AGENT_ROOM_ROYAL_GREETING_ARABIC
import com.example.domain.AgentRoomEngine
import com.example.ui.media.AgentAvatarRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentRoomEngineTest {

    @Test
    fun `royal greeting triggers wave recognition cleanly`() {
        assertTrue(AgentRoomEngine.isRoyalGreetingPhrase("أهلاً بك يا ملك"))
        assertTrue(AgentRoomEngine.isRoyalGreetingPhrase(AGENT_ROOM_ROYAL_GREETING_ARABIC))
        assertTrue(AgentRoomEngine.isRoyalGreetingPhrase("اهلا بك يا ملك في غرفة الوكلاء"))
        assertFalse(AgentRoomEngine.isRoyalGreetingPhrase("تحليل الذهب 15 دقيقة"))
    }

    @Test
    fun `resolveSpeakingAgentRole attributes speech to Analyst Executor and Guardian accurately`() {
        assertEquals(
            AgentAvatarRole.ANALYST,
            AgentRoomEngine.resolveSpeakingAgentRole("إشارة شراء على الذهب بثقة 88%")
        )
        assertEquals(
            AgentAvatarRole.EXECUTOR,
            AgentRoomEngine.resolveSpeakingAgentRole("الوكيل المنفّذ يفتح الصفقة على Deriv الآن")
        )
        assertEquals(
            AgentAvatarRole.GUARDIAN,
            AgentRoomEngine.resolveSpeakingAgentRole("الحارس يفعّل قفل الأرباح وإغلاق النصف لحمايتك")
        )
        assertEquals(
            AgentAvatarRole.GUARDIAN,
            AgentRoomEngine.resolveSpeakingAgentRole("السوق نائم، أنا أراقب من أجلك")
        )
    }

    @Test
    fun `voice parser recognizes Agent Room navigation and Royal King greeting`() {
        assertEquals(BeastVoiceCommand.OpenAgentRoom, parseBeastVoiceCommand("افتح غرفة الوكلاء"))
        assertEquals(BeastVoiceCommand.OpenAgentRoom, parseBeastVoiceCommand("open agent room"))
        assertEquals(BeastVoiceCommand.GreetRoyalKing, parseBeastVoiceCommand("أهلاً بك يا ملك"))
    }
}
