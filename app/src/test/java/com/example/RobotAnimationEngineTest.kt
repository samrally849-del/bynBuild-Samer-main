package com.example

import com.example.data.audio.BeastVoiceCommand
import com.example.data.audio.BeastVoiceTone
import com.example.data.audio.parseBeastVoiceCommand
import com.example.domain.RobotActionTrick
import com.example.domain.RobotAnimationEngine
import com.example.domain.RobotEmotionState
import com.example.domain.WorkspaceCommandPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RobotAnimationEngineTest {

    @Test
    fun `voice parser triggers all required video-game action tricks accurately`() {
        val goodJob = parseBeastVoiceCommand("Good job")
        assertTrue(goodJob is BeastVoiceCommand.PerformRobotTrick)
        assertEquals(RobotActionTrick.JUMP, (goodJob as BeastVoiceCommand.PerformRobotTrick).trick)

        val badTrade = parseBeastVoiceCommand("Bad trade")
        assertTrue(badTrade is BeastVoiceCommand.PerformRobotTrick)
        assertEquals(RobotActionTrick.HEAD_SHAKE, (badTrade as BeastVoiceCommand.PerformRobotTrick).trick)

        val spin = parseBeastVoiceCommand("Spin")
        assertTrue(spin is BeastVoiceCommand.PerformRobotTrick)
        assertEquals(RobotActionTrick.SPIN_360, (spin as BeastVoiceCommand.PerformRobotTrick).trick)

        val rotate = parseBeastVoiceCommand("Rotate 360")
        assertTrue(rotate is BeastVoiceCommand.PerformRobotTrick)
        assertEquals(RobotActionTrick.SPIN_360, (rotate as BeastVoiceCommand.PerformRobotTrick).trick)

        val celebrate = parseBeastVoiceCommand("Celebrate!")
        assertTrue(celebrate is BeastVoiceCommand.PerformRobotTrick)
        assertEquals(RobotActionTrick.BACKFLIP, (celebrate as BeastVoiceCommand.PerformRobotTrick).trick)

        // Arabic equivalents
        val arabicFlip = parseBeastVoiceCommand("سوي شقلبة خلفية")
        assertEquals(RobotActionTrick.BACKFLIP, (arabicFlip as BeastVoiceCommand.PerformRobotTrick).trick)

        val arabicJump = parseBeastVoiceCommand("أحسنت يا بطل")
        assertEquals(RobotActionTrick.JUMP, (arabicJump as BeastVoiceCommand.PerformRobotTrick).trick)

        // Analyze Gold continues to trigger real Gold analysis (which drives laptop typing -> turn & speak)
        assertEquals(
            BeastVoiceCommand.AnalyzePair("XAU/USD", null),
            parseBeastVoiceCommand("Analyze Gold")
        )
    }

    @Test
    fun `trick outcomes map emotions and tones cleanly`() {
        val profitJump = RobotAnimationEngine.buildTrickOutcome(RobotActionTrick.JUMP, isArabic = true)
        assertEquals(RobotEmotionState.HAPPY_GREEN, profitJump.emotionOverride)
        assertEquals(BeastVoiceTone.CHEERFUL, profitJump.voiceTone)

        val badShake = RobotAnimationEngine.buildTrickOutcome(RobotActionTrick.HEAD_SHAKE, isArabic = true)
        assertEquals(RobotEmotionState.ANGRY_RED, badShake.emotionOverride)
        assertEquals(BeastVoiceTone.FIRM_SERIOUS, badShake.voiceTone)

        val backflip = RobotAnimationEngine.buildTrickOutcome(RobotActionTrick.BACKFLIP, isArabic = false)
        assertEquals(RobotEmotionState.HAPPY_GREEN, backflip.emotionOverride)
    }

    @Test
    fun `workspace command phase transitions smoothly from idle watching to laptop typing to turning and speaking`() {
        assertEquals(
            WorkspaceCommandPhase.IDLE_WATCHING_SCREENS,
            RobotAnimationEngine.resolveWorkspacePhase(
                isAnalyzingSignal = false,
                isSpeakingNow = false,
                isTypingHoldActive = false
            )
        )
        assertEquals(
            WorkspaceCommandPhase.ANALYZING_TYPING,
            RobotAnimationEngine.resolveWorkspacePhase(
                isAnalyzingSignal = false,
                isSpeakingNow = true,
                isTypingHoldActive = true
            )
        )
        assertEquals(
            WorkspaceCommandPhase.ANALYZING_TYPING,
            RobotAnimationEngine.resolveWorkspacePhase(
                isAnalyzingSignal = true,
                isSpeakingNow = false,
                isTypingHoldActive = false
            )
        )
        assertEquals(
            WorkspaceCommandPhase.TURNING_TO_USER_SPEAKING,
            RobotAnimationEngine.resolveWorkspacePhase(
                isAnalyzingSignal = false,
                isSpeakingNow = true,
                isTypingHoldActive = false
            )
        )
    }

    @Test
    fun `analyze the market and visual gif state sequence map accurately`() {
        val analyzeMarketEn = parseBeastVoiceCommand("Analyze the market")
        assertTrue(analyzeMarketEn is BeastVoiceCommand.AnalyzePair)

        val analyzeMarketAr = parseBeastVoiceCommand("حلل السوق يا بيست")
        assertTrue(analyzeMarketAr is BeastVoiceCommand.AnalyzePair)

        // 1. Idle -> Sitting GIF
        assertEquals(
            com.example.domain.RobotVisualGifState.IDLE_SITTING,
            RobotAnimationEngine.resolveVisualGifState(
                phase = WorkspaceCommandPhase.IDLE_WATCHING_SCREENS,
                emotion = RobotEmotionState.CALM_BLUE,
                activeTrick = RobotActionTrick.NONE,
                isSpeakingNow = false
            )
        )
        // 2. Analyzing -> Typing on Laptop GIF
        assertEquals(
            com.example.domain.RobotVisualGifState.ANALYZING_TYPING,
            RobotAnimationEngine.resolveVisualGifState(
                phase = WorkspaceCommandPhase.ANALYZING_TYPING,
                emotion = RobotEmotionState.CALM_BLUE,
                activeTrick = RobotActionTrick.NONE,
                isSpeakingNow = false
            )
        )
        // 3. Speaking -> Waving GIF
        assertEquals(
            com.example.domain.RobotVisualGifState.SPEAKING_WAVING,
            RobotAnimationEngine.resolveVisualGifState(
                phase = WorkspaceCommandPhase.TURNING_TO_USER_SPEAKING,
                emotion = RobotEmotionState.CALM_BLUE,
                activeTrick = RobotActionTrick.NONE,
                isSpeakingNow = true
            )
        )
        // 4a. Good Market / Profit -> Celebrating GIF
        assertEquals(
            com.example.domain.RobotVisualGifState.HAPPY_CELEBRATING,
            RobotAnimationEngine.resolveVisualGifState(
                phase = WorkspaceCommandPhase.IDLE_WATCHING_SCREENS,
                emotion = RobotEmotionState.HAPPY_GREEN,
                activeTrick = RobotActionTrick.JUMP,
                isSpeakingNow = true
            )
        )
        // 4b. Choppy / Bad Market -> Angry Shaking/Spin GIF
        assertEquals(
            com.example.domain.RobotVisualGifState.ANGRY_SHAKING_OR_SPIN,
            RobotAnimationEngine.resolveVisualGifState(
                phase = WorkspaceCommandPhase.IDLE_WATCHING_SCREENS,
                emotion = RobotEmotionState.ANGRY_RED,
                activeTrick = RobotActionTrick.HEAD_SHAKE,
                isSpeakingNow = true
            )
        )

        // Verify GIF magic header detector preserves animated GIFs
        assertTrue(
            com.example.ui.media.RobotAvatarProcessor.isGifHeader("GIF89a...".toByteArray())
        )
    }
}
