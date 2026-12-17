package com.example.security

data class FaceLandmarks3DTemplate(
    val featureVector: List<Double>,
    val interOcularDistance: Double,
    val headEulerX: Float,
    val headEulerY: Float,
    val headEulerZ: Float,
    val sampleCount: Int,
    val enrolledAtMs: Long
)

data class VoiceprintTemplate(
    val spectralBands: List<Double>,
    val temporalEnvelope: List<Double>,
    val pitchHz: Double,
    val zeroCrossingRate: Double,
    val secretPhraseHash: String,
    val secretPhraseHint: String,
    val enrolledAtMs: Long
)

data class EncryptedApiSecrets(
    val twelveDataApiKey: String = "",
    val derivApiToken: String = "",
    val telegramBotToken: String = "",
    val telegramChatId: String = "",
    val externalTtsApiKey: String = ""
)

data class FortressVaultData(
    val faceTemplate: FaceLandmarks3DTemplate? = null,
    val voiceprintTemplate: VoiceprintTemplate? = null,
    val passwordHashBase64: String = "",
    val passwordSaltBase64: String = "",
    val useSystemBiometricPrompt: Boolean = true,
    val telegram2FaEnabled: Boolean = true,
    val boundDeviceIdHash: String = "",
    val boundDeviceLabel: String = "",
    val failedPasswordAttempts: Int = 0,
    val ghostLockUntilEpochMs: Long = 0L,
    val lastTelegramAlertAtMs: Long = 0L,
    val appCertSha256Baseline: String = "",
    val apiSecrets: EncryptedApiSecrets = EncryptedApiSecrets(),
    val firstRunPromptDismissed: Boolean = false
) {
    val hasFaceId: Boolean
        get() = faceTemplate != null && faceTemplate.featureVector.isNotEmpty()

    val hasVoiceprint: Boolean
        get() = voiceprintTemplate != null && voiceprintTemplate.spectralBands.isNotEmpty()

    val hasPassword: Boolean
        get() = passwordHashBase64.isNotBlank() && passwordSaltBase64.isNotBlank()

    val isFullyConfigured: Boolean
        get() = hasFaceId && hasVoiceprint && hasPassword

    fun isGhostLocked(nowMs: Long = System.currentTimeMillis()): Boolean =
        ghostLockUntilEpochMs > nowMs

    fun ghostLockRemainingMs(nowMs: Long = System.currentTimeMillis()): Long =
        (ghostLockUntilEpochMs - nowMs).coerceAtLeast(0L)
}

enum class AuthChallengeStage {
    FACE_ID,
    VOICEPRINT,
    PASSWORD,
    TELEGRAM_2FA,
    GHOST_LOCKED
}

data class IntegrityReport(
    val isSafe: Boolean,
    val isRooted: Boolean,
    val isTampered: Boolean,
    val isDeviceMismatch: Boolean = false,
    val reasons: List<String> = emptyList(),
    val certSha256: String = "",
    val checkedAtMs: Long = System.currentTimeMillis()
)

data class FailedAttemptOutcome(
    val attemptsCount: Int,
    val remainingAttempts: Int,
    val triggeredGhostMode: Boolean,
    val lockedUntilEpochMs: Long
)
