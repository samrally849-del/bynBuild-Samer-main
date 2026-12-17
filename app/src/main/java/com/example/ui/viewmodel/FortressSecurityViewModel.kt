package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppSettings
import com.example.data.local.SettingsRepository
import com.example.data.remote.TelegramRepository
import com.example.security.AuthChallengeStage
import com.example.security.DeviceBindingManager
import com.example.security.EncryptedApiSecrets
import com.example.security.FaceBiometricEngine
import com.example.security.FaceFrameAnalysis
import com.example.security.FaceLandmarks3DTemplate
import com.example.security.FortressVaultData
import com.example.security.FortressVaultRepository
import com.example.security.IntegrityReport
import com.example.security.RootAndTamperDetector
import com.example.security.VoiceprintBiometricEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.security.MessageDigest
import java.security.SecureRandom

data class FortressSecurityUiState(
    val integrityReport: IntegrityReport = IntegrityReport(isSafe = true, isRooted = false, isTampered = false),
    val vault: FortressVaultData = FortressVaultData(),
    val isUnlocked: Boolean = false,
    val authStage: AuthChallengeStage = AuthChallengeStage.FACE_ID,
    val statusMessage: String = "وجّه وجهك نحو الكاميرا للتحقق الثلاثي الأبعاد",
    val isErrorStatus: Boolean = false,
    val faceMatchConsecutiveHits: Int = 0,
    val faceMismatchCount: Int = 0,
    val isRecordingVoice: Boolean = false,
    val voiceLevel: Float = 0f,
    val passwordInput: String = "",
    val voiceConfirmPhraseInput: String = "",
    val twoFaCodeInput: String = "",
    val twoFaAttemptsRemaining: Int = 3,
    val isSendingTwoFa: Boolean = false,
    val currentDeviceLabel: String = "",
    val ghostCountdownMs: Long = 0L,
    val telegramIntruderAlertSent: Boolean? = null,
    val showFirstTimeSetupModal: Boolean = false,
    val idleLockBannerMessage: String? = null,
    val enrollmentFeedback: String? = null,
    val isEnrollmentError: Boolean = false
)

class FortressSecurityViewModel(
    private val vaultRepository: FortressVaultRepository,
    private val rootAndTamperDetector: RootAndTamperDetector,
    private val settingsRepository: SettingsRepository?,
    private val telegramRepository: TelegramRepository,
    private val deviceBindingManager: DeviceBindingManager? = null,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val otpGenerator: () -> String = { generateSixDigitOtp() },
    private val settingsFlowSource: Flow<AppSettings> = settingsRepository?.settingsFlow ?: emptyFlow(),
    private val enableIdleTicker: Boolean = true
) : ViewModel() {

    private val _uiState = MutableStateFlow(FortressSecurityUiState())
    val uiState: StateFlow<FortressSecurityUiState> = _uiState.asStateFlow()

    @Volatile
    private var lastUserInteractionMs: Long = clockMs()

    @Volatile
    private var lastBackgroundedMs: Long = 0L

    @Volatile
    private var lastFaceMismatchHandledMs: Long = 0L

    @Volatile
    private var activeTwoFaHash: String = ""

    @Volatile
    private var activeTwoFaSalt: String = ""

    @Volatile
    private var activeTwoFaExpiresAtMs: Long = 0L

    init {
        initializeSecurityState()
        if (enableIdleTicker) {
            startIdleAndCountdownTicker()
        }
        observeSettingsForEncryptedMirror()
    }

    private fun initializeSecurityState() {
        viewModelScope.launch {
            val initialVault = vaultRepository.vaultFlow.value
            var report = rootAndTamperDetector.inspectDeviceAndApp(initialVault.appCertSha256Baseline)
            if (report.isSafe && initialVault.appCertSha256Baseline.isBlank() && report.certSha256.isNotBlank()) {
                val updated = vaultRepository.ensureCertBaseline(report.certSha256)
                report = rootAndTamperDetector.inspectDeviceAndApp(updated.appCertSha256Baseline)
            }

            var latestVault = vaultRepository.vaultFlow.value
            val bindingCheck = deviceBindingManager?.verifyDeviceBinding(latestVault.boundDeviceIdHash)
            if (bindingCheck != null && bindingCheck.isBound && !bindingCheck.matchesCurrentDevice) {
                report = report.copy(
                    isSafe = false,
                    isTampered = true,
                    isDeviceMismatch = true,
                    reasons = (report.reasons + DeviceBindingManager.DEVICE_MISMATCH_MESSAGE).distinct()
                )
            } else if (bindingCheck != null && !bindingCheck.isBound && latestVault.isFullyConfigured) {
                latestVault = vaultRepository.bindToCurrentDevice(
                    deviceHash = bindingCheck.currentDeviceHash,
                    deviceLabel = bindingCheck.currentDeviceLabel
                )
            }

            val now = clockMs()
            val armed = latestVault.isFullyConfigured
            val ghostLocked = latestVault.isGhostLocked(now)

            _uiState.value = _uiState.value.copy(
                integrityReport = report,
                vault = latestVault,
                currentDeviceLabel = bindingCheck?.currentDeviceLabel ?: latestVault.boundDeviceLabel,
                isUnlocked = !armed && report.isSafe,
                authStage = if (ghostLocked) AuthChallengeStage.GHOST_LOCKED else AuthChallengeStage.FACE_ID,
                ghostCountdownMs = latestVault.ghostLockRemainingMs(now),
                showFirstTimeSetupModal = report.isSafe && !armed && !latestVault.firstRunPromptDismissed,
                statusMessage = when {
                    report.isDeviceMismatch -> DeviceBindingManager.DEVICE_MISMATCH_MESSAGE
                    !report.isSafe -> RootAndTamperDetector.UNSAFE_DEVICE_MESSAGE
                    ghostLocked -> "الوضع الشبح نشط — التطبيق مقفل مؤقتاً للحماية"
                    else -> "انظر إلى الكاميرا للتحقق من بصمة الوجه ثلاثية الأبعاد"
                }
            )
        }
    }

    private fun observeSettingsForEncryptedMirror() {
        viewModelScope.launch {
            settingsFlowSource.collect { settings ->
                vaultRepository.syncEncryptedApiSecrets(
                    EncryptedApiSecrets(
                        twelveDataApiKey = settings.twelveDataApiKey,
                        derivApiToken = settings.derivApiToken,
                        telegramBotToken = settings.telegramBotToken,
                        telegramChatId = settings.telegramChatId,
                        externalTtsApiKey = settings.externalTtsApiKey
                    )
                )
            }
        }
    }

    private fun startIdleAndCountdownTicker() {
        viewModelScope.launch {
            while (isActive) {
                delay(1_000L)
                val now = clockMs()
                val current = _uiState.value
                val latestVault = vaultRepository.vaultFlow.value

                // Keep ghost countdown live
                if (latestVault.isGhostLocked(now)) {
                    val rem = latestVault.ghostLockRemainingMs(now)
                    _uiState.value = _uiState.value.copy(
                        vault = latestVault,
                        isUnlocked = false,
                        authStage = AuthChallengeStage.GHOST_LOCKED,
                        ghostCountdownMs = rem
                    )
                    continue
                } else if (current.authStage == AuthChallengeStage.GHOST_LOCKED && !latestVault.isGhostLocked(now)) {
                    // Ghost lock expired after 1 hour: reset back to Face ID
                    vaultRepository.resetFailedAttemptsAndLock()
                    _uiState.value = _uiState.value.copy(
                        vault = vaultRepository.vaultFlow.value,
                        authStage = AuthChallengeStage.FACE_ID,
                        ghostCountdownMs = 0L,
                        faceMatchConsecutiveHits = 0,
                        faceMismatchCount = 0,
                        statusMessage = "انتهى حظر الوضع الشبح — أعد التحقق ببصمة الوجه",
                        isErrorStatus = false
                    )
                }

                // Phase 3: 5-minute idle auto-lock
                if (latestVault.isFullyConfigured &&
                    current.isUnlocked &&
                    (now - lastUserInteractionMs) >= IDLE_TIMEOUT_MS
                ) {
                    lockDueToIdle("تم قفل التطبيق تلقائياً بعد 5 دقائق من الخمول — أعد التحقق ببصمة الوجه")
                }
            }
        }
    }

    fun recordUserInteraction() {
        lastUserInteractionMs = clockMs()
    }

    fun onAppBackgrounded() {
        lastBackgroundedMs = clockMs()
    }

    fun onAppForegrounded() {
        val now = clockMs()
        val vault = vaultRepository.vaultFlow.value
        var report = rootAndTamperDetector.inspectDeviceAndApp(vault.appCertSha256Baseline)
        val bindingCheck = deviceBindingManager?.verifyDeviceBinding(vault.boundDeviceIdHash)
        if (bindingCheck != null && bindingCheck.isBound && !bindingCheck.matchesCurrentDevice) {
            report = report.copy(
                isSafe = false,
                isTampered = true,
                isDeviceMismatch = true,
                reasons = (report.reasons + DeviceBindingManager.DEVICE_MISMATCH_MESSAGE).distinct()
            )
        }
        if (!report.isSafe) {
            _uiState.value = _uiState.value.copy(
                integrityReport = report,
                isUnlocked = false,
                statusMessage = if (report.isDeviceMismatch) {
                    DeviceBindingManager.DEVICE_MISMATCH_MESSAGE
                } else {
                    RootAndTamperDetector.UNSAFE_DEVICE_MESSAGE
                },
                isErrorStatus = true
            )
            return
        }
        val backgroundIdle = lastBackgroundedMs > 0L && (now - lastBackgroundedMs) >= IDLE_TIMEOUT_MS
        val totalIdle = (now - lastUserInteractionMs) >= IDLE_TIMEOUT_MS
        if (vault.isFullyConfigured && _uiState.value.isUnlocked && (backgroundIdle || totalIdle)) {
            lockDueToIdle("تم قفل التطبيق تلقائياً بعد 5 دقائق من عدم النشاط — أعد التحقق ببصمة الوجه")
        }
    }

    fun lockDueToIdle(reason: String = "تم قفل الحصن — أعد التحقق ببصمة الوجه") {
        val vault = vaultRepository.vaultFlow.value
        if (!vault.isFullyConfigured) return
        val now = clockMs()
        clearActiveTwoFaChallenge()
        val stage = if (vault.isGhostLocked(now)) AuthChallengeStage.GHOST_LOCKED else AuthChallengeStage.FACE_ID
        _uiState.value = _uiState.value.copy(
            vault = vault,
            isUnlocked = false,
            authStage = stage,
            faceMatchConsecutiveHits = 0,
            faceMismatchCount = 0,
            passwordInput = "",
            twoFaCodeInput = "",
            twoFaAttemptsRemaining = MAX_TWO_FA_ATTEMPTS,
            isSendingTwoFa = false,
            statusMessage = reason,
            isErrorStatus = false,
            idleLockBannerMessage = reason
        )
    }

    fun dismissFirstTimeSetupModal(dismissPermanently: Boolean = true) {
        viewModelScope.launch {
            if (dismissPermanently) {
                vaultRepository.markFirstRunPromptDismissed()
            }
            _uiState.value = _uiState.value.copy(
                vault = vaultRepository.vaultFlow.value,
                showFirstTimeSetupModal = false
            )
        }
    }

    fun onCameraFaceFrame(analysis: FaceFrameAnalysis) {
        val state = _uiState.value
        if (state.isUnlocked || state.authStage != AuthChallengeStage.FACE_ID) return
        val enrolledFace = state.vault.faceTemplate ?: return

        when (analysis) {
            FaceFrameAnalysis.NoFace -> {
                _uiState.value = state.copy(
                    statusMessage = "ضع وجهك داخل الإطار المضيء للمطابقة ثلاثية الأبعاد",
                    isErrorStatus = false,
                    faceMatchConsecutiveHits = 0
                )
            }
            is FaceFrameAnalysis.LowLight -> {
                // Automatic low-light fallback from Face ID -> Voiceprint
                _uiState.value = state.copy(
                    authStage = AuthChallengeStage.VOICEPRINT,
                    faceMatchConsecutiveHits = 0,
                    statusMessage = "إضاءة منخفضة جداً لبصمة الوجه — تم التحويل تلقائياً إلى بصمة الصوت",
                    isErrorStatus = true
                )
            }
            is FaceFrameAnalysis.AdjustPose -> {
                _uiState.value = state.copy(
                    statusMessage = analysis.hintArabic,
                    isErrorStatus = false
                )
            }
            is FaceFrameAnalysis.ValidSample -> {
                val match = FaceBiometricEngine.matchFaceTemplates(enrolledFace, analysis.template)
                if (match.isMatch) {
                    val hits = state.faceMatchConsecutiveHits + 1
                    if (hits >= 2) {
                        unlockApp(successMessage = match.reasonArabic)
                    } else {
                        _uiState.value = state.copy(
                            faceMatchConsecutiveHits = hits,
                            faceMismatchCount = 0,
                            statusMessage = "جاري تأكيد تطابق المعالم ثلاثية الأبعاد (${hits}/2)...",
                            isErrorStatus = false
                        )
                    }
                } else {
                    val now = clockMs()
                    if (now - lastFaceMismatchHandledMs < 1_300L) return
                    lastFaceMismatchHandledMs = now
                    val mismatches = state.faceMismatchCount + 1
                    if (mismatches >= 4) {
                        _uiState.value = state.copy(
                            authStage = AuthChallengeStage.VOICEPRINT,
                            faceMatchConsecutiveHits = 0,
                            faceMismatchCount = 0,
                            statusMessage = "لم يتطابق الوجه مع المالك — تم الانتقال إلى بصمة الصوت",
                            isErrorStatus = true
                        )
                    } else {
                        _uiState.value = state.copy(
                            faceMatchConsecutiveHits = 0,
                            faceMismatchCount = mismatches,
                            statusMessage = "لم يتم التعرف على الوجه (${mismatches}/4)...",
                            isErrorStatus = true
                        )
                    }
                }
            }
        }
    }

    fun onSystemBiometricSuccess() {
        unlockApp("تم التحقق بنجاح عبر نظام Biometric API")
    }

    fun fallbackFaceToVoiceprint(reason: String = "تعذر استخدام بصمة الوجه — يرجى التحقق ببصمة الصوت") {
        if (_uiState.value.isUnlocked) return
        _uiState.value = _uiState.value.copy(
            authStage = AuthChallengeStage.VOICEPRINT,
            faceMatchConsecutiveHits = 0,
            statusMessage = reason,
            isErrorStatus = true
        )
    }

    fun fallbackVoiceprintToPassword(reason: String = "تعذر التحقق بالصوت — أدخل كلمة المرور الاحتياطية") {
        if (_uiState.value.isUnlocked) return
        _uiState.value = _uiState.value.copy(
            authStage = AuthChallengeStage.PASSWORD,
            isRecordingVoice = false,
            voiceLevel = 0f,
            statusMessage = reason,
            isErrorStatus = true
        )
    }

    fun onVoiceConfirmPhraseChanged(value: String) {
        _uiState.value = _uiState.value.copy(voiceConfirmPhraseInput = value)
    }

    fun verifyVoiceprintNow() {
        val state = _uiState.value
        val enrolledVoice = state.vault.voiceprintTemplate ?: return
        if (state.isRecordingVoice || state.isUnlocked) return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isRecordingVoice = true,
                voiceLevel = 0f,
                statusMessage = "تحدّث الآن بعبارتك السرية (${enrolledVoice.secretPhraseHint})...",
                isErrorStatus = false
            )
            val recResult = VoiceprintBiometricEngine.recordVoiceSamples(
                onLevelUpdate = { lvl ->
                    _uiState.value = _uiState.value.copy(voiceLevel = lvl)
                }
            )
            recResult.fold(
                onSuccess = { samples ->
                    val candidateRes = VoiceprintBiometricEngine.extractVoiceprint(
                        samples = samples,
                        secretPhrase = _uiState.value.voiceConfirmPhraseInput
                    )
                    candidateRes.fold(
                        onSuccess = { candidate ->
                            val match = VoiceprintBiometricEngine.matchVoiceprints(
                                enrolled = enrolledVoice,
                                candidate = candidate,
                                spokenPhraseConfirmation = _uiState.value.voiceConfirmPhraseInput.takeIf { it.isNotBlank() }
                            )
                            if (match.isMatch) {
                                unlockApp(match.reasonArabic)
                            } else {
                                _uiState.value = _uiState.value.copy(
                                    isRecordingVoice = false,
                                    voiceLevel = 0f,
                                    authStage = AuthChallengeStage.PASSWORD,
                                    statusMessage = match.reasonArabic,
                                    isErrorStatus = true
                                )
                            }
                        },
                        onFailure = { err ->
                            _uiState.value = _uiState.value.copy(
                                isRecordingVoice = false,
                                voiceLevel = 0f,
                                authStage = AuthChallengeStage.PASSWORD,
                                statusMessage = (err.localizedMessage ?: "تعذرت قراءة البصمة الصوتية") + " — أدخل كلمة المرور",
                                isErrorStatus = true
                            )
                        }
                    )
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(
                        isRecordingVoice = false,
                        voiceLevel = 0f,
                        authStage = AuthChallengeStage.PASSWORD,
                        statusMessage = (err.localizedMessage ?: "الميكروفون غير متاح") + " — أدخل كلمة المرور",
                        isErrorStatus = true
                    )
                }
            )
        }
    }

    fun onPasswordInputChanged(value: String) {
        _uiState.value = _uiState.value.copy(passwordInput = value)
    }

    fun submitBackupPassword() {
        val state = _uiState.value
        val candidate = state.passwordInput
        if (candidate.isBlank()) {
            _uiState.value = state.copy(
                statusMessage = "أدخل كلمة المرور الاحتياطية أولاً",
                isErrorStatus = true
            )
            return
        }

        viewModelScope.launch {
            val now = clockMs()
            if (vaultRepository.verifyBackupPassword(candidate)) {
                val vault = vaultRepository.vaultFlow.value
                val (botToken, chatId) = resolveTelegramCredentials()
                if (vault.telegram2FaEnabled && botToken.isNotBlank() && chatId.isNotBlank()) {
                    issueAndSendTelegram2FaCode(botToken = botToken, chatId = chatId, nowMs = now)
                } else {
                    unlockApp("تم فتح الحصن بكلمة المرور الاحتياطية")
                }
            } else {
                val outcome = vaultRepository.recordFailedPasswordAttempt(now)
                if (outcome.triggeredGhostMode) {
                    val sent = sendGhostModeTelegramAlert()
                    _uiState.value = _uiState.value.copy(
                        vault = vaultRepository.vaultFlow.value,
                        passwordInput = "",
                        authStage = AuthChallengeStage.GHOST_LOCKED,
                        ghostCountdownMs = (outcome.lockedUntilEpochMs - now).coerceAtLeast(0L),
                        telegramIntruderAlertSent = sent,
                        statusMessage = GHOST_MODE_ALERT_MESSAGE,
                        isErrorStatus = true
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        vault = vaultRepository.vaultFlow.value,
                        passwordInput = "",
                        statusMessage = "كلمة المرور غير صحيحة — متبقي ${outcome.remainingAttempts} محاولة قبل تفعيل الوضع الشبح",
                        isErrorStatus = true
                    )
                }
            }
        }
    }

    fun onTwoFaCodeChanged(value: String) {
        val digitsOnly = value.filter { it.isDigit() }.take(6)
        _uiState.value = _uiState.value.copy(twoFaCodeInput = digitsOnly)
    }

    fun resendTelegram2FaCode() {
        val state = _uiState.value
        if (state.isSendingTwoFa || state.authStage != AuthChallengeStage.TELEGRAM_2FA) return
        viewModelScope.launch {
            val (botToken, chatId) = resolveTelegramCredentials()
            if (botToken.isBlank() || chatId.isBlank()) {
                _uiState.value = _uiState.value.copy(
                    statusMessage = "بيانات Telegram Bot غير مضبوطة",
                    isErrorStatus = true
                )
                return@launch
            }
            issueAndSendTelegram2FaCode(botToken = botToken, chatId = chatId, nowMs = clockMs())
        }
    }

    fun verifyTelegram2FaCode() {
        val state = _uiState.value
        val candidate = state.twoFaCodeInput.trim()
        if (candidate.length != 6) {
            _uiState.value = state.copy(
                statusMessage = "أدخل رمز التحقق المكوّن من 6 أرقام كاملاً",
                isErrorStatus = true
            )
            return
        }

        viewModelScope.launch {
            val now = clockMs()
            if (activeTwoFaHash.isBlank() || now > activeTwoFaExpiresAtMs) {
                _uiState.value = _uiState.value.copy(
                    twoFaCodeInput = "",
                    statusMessage = "انتهت صلاحية رمز 2FA — اضغط إعادة إرسال الرمز عبر Telegram",
                    isErrorStatus = true
                )
                return@launch
            }

            val actualHash = hashOtpWithSalt(candidate, activeTwoFaSalt)
            val matched = MessageDigest.isEqual(
                activeTwoFaHash.toByteArray(Charsets.UTF_8),
                actualHash.toByteArray(Charsets.UTF_8)
            )
            if (matched) {
                clearActiveTwoFaChallenge()
                unlockApp("تم التحقق الثنائي عبر Telegram (2FA) بنجاح")
            } else {
                val remaining = (state.twoFaAttemptsRemaining - 1).coerceAtLeast(0)
                if (remaining <= 0) {
                    clearActiveTwoFaChallenge()
                    val lockUntil = vaultRepository.triggerImmediateGhostLock(now)
                    val sent = sendGhostModeTelegramAlert()
                    _uiState.value = _uiState.value.copy(
                        vault = vaultRepository.vaultFlow.value,
                        twoFaCodeInput = "",
                        twoFaAttemptsRemaining = 0,
                        authStage = AuthChallengeStage.GHOST_LOCKED,
                        ghostCountdownMs = (lockUntil - now).coerceAtLeast(0L),
                        telegramIntruderAlertSent = sent,
                        statusMessage = GHOST_MODE_ALERT_MESSAGE,
                        isErrorStatus = true
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        twoFaCodeInput = "",
                        twoFaAttemptsRemaining = remaining,
                        statusMessage = "رمز 2FA غير صحيح — متبقي $remaining محاولة قبل تفعيل الوضع الشبح",
                        isErrorStatus = true
                    )
                }
            }
        }
    }

    private suspend fun issueAndSendTelegram2FaCode(
        botToken: String,
        chatId: String,
        nowMs: Long
    ) {
        val otp = otpGenerator().filter { it.isDigit() }.padStart(6, '0').take(6)
        val salt = ByteArray(12).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        activeTwoFaSalt = salt
        activeTwoFaHash = hashOtpWithSalt(otp, salt)
        activeTwoFaExpiresAtMs = nowMs + TWO_FA_EXPIRY_MS

        _uiState.value = _uiState.value.copy(
            authStage = AuthChallengeStage.TELEGRAM_2FA,
            passwordInput = "",
            twoFaCodeInput = "",
            twoFaAttemptsRemaining = MAX_TWO_FA_ATTEMPTS,
            isSendingTwoFa = true,
            statusMessage = "جاري إرسال رمز التحقق الثنائي (2FA) إلى حسابك في Telegram...",
            isErrorStatus = false
        )

        val res = telegramRepository.sendBotNotification(
            botToken = botToken,
            chatId = chatId,
            message = "🔐 رمز التحقق الثنائي (2FA) للدخول إلى حصن رادار الإشارات:\n$otp\n\nصالح لمدة 5 دقائق فقط."
        )
        _uiState.value = if (res.isSuccess) {
            _uiState.value.copy(
                isSendingTwoFa = false,
                statusMessage = "✅ تم إرسال رمز 2FA عبر Telegram — أدخل الرمز المكون من 6 أرقام للمتابعة",
                isErrorStatus = false
            )
        } else {
            _uiState.value.copy(
                isSendingTwoFa = false,
                statusMessage = "تعذر إرسال الرمز إلى Telegram: ${res.exceptionOrNull()?.localizedMessage ?: "خطأ اتصال"} — يمكنك الضغط على إعادة الإرسال",
                isErrorStatus = true
            )
        }
    }

    private fun clearActiveTwoFaChallenge() {
        activeTwoFaHash = ""
        activeTwoFaSalt = ""
        activeTwoFaExpiresAtMs = 0L
    }

    private suspend fun resolveTelegramCredentials(): Pair<String, String> {
        val settings: AppSettings = runCatching { settingsFlowSource.firstOrNull() }.getOrNull() ?: AppSettings()
        val vaultSecrets = vaultRepository.vaultFlow.value.apiSecrets
        val botToken = settings.telegramBotToken.ifBlank { vaultSecrets.telegramBotToken }.trim()
        val chatId = settings.telegramChatId.ifBlank { vaultSecrets.telegramChatId }.trim()
        return botToken to chatId
    }

    private suspend fun sendGhostModeTelegramAlert(): Boolean {
        val (botToken, chatId) = resolveTelegramCredentials()
        if (botToken.isBlank() || chatId.isBlank()) return false
        return telegramRepository.sendBotNotification(
            botToken = botToken,
            chatId = chatId,
            message = GHOST_MODE_ALERT_MESSAGE
        ).isSuccess
    }

    private fun unlockApp(successMessage: String) {
        lastUserInteractionMs = clockMs()
        clearActiveTwoFaChallenge()
        viewModelScope.launch {
            val updated = vaultRepository.resetFailedAttemptsAndLock()
            _uiState.value = _uiState.value.copy(
                vault = updated,
                isUnlocked = true,
                authStage = AuthChallengeStage.FACE_ID,
                faceMatchConsecutiveHits = 0,
                faceMismatchCount = 0,
                isRecordingVoice = false,
                voiceLevel = 0f,
                passwordInput = "",
                voiceConfirmPhraseInput = "",
                twoFaCodeInput = "",
                twoFaAttemptsRemaining = MAX_TWO_FA_ATTEMPTS,
                isSendingTwoFa = false,
                ghostCountdownMs = 0L,
                idleLockBannerMessage = null,
                statusMessage = successMessage,
                isErrorStatus = false
            )
        }
    }

    // --- Enrollment methods called from SettingsScreen ---

    private suspend fun autoBindDeviceIfUnbound(currentVault: FortressVaultData): FortressVaultData {
        val manager = deviceBindingManager ?: return currentVault
        if (currentVault.boundDeviceIdHash.isNotBlank()) return currentVault
        return vaultRepository.bindToCurrentDevice(
            deviceHash = manager.computeCurrentDeviceHash(),
            deviceLabel = manager.getCurrentDeviceLabel()
        )
    }

    fun enrollFaceSamples(samples: List<FaceLandmarks3DTemplate>) {
        if (samples.isEmpty()) return
        viewModelScope.launch {
            val averaged = FaceBiometricEngine.averageTemplates(samples, clockMs())
            val saved = vaultRepository.saveFaceTemplate(averaged)
            val updated = autoBindDeviceIfUnbound(saved)
            _uiState.value = _uiState.value.copy(
                vault = updated,
                showFirstTimeSetupModal = false,
                enrollmentFeedback = "✅ تم حفظ المعالم ثلاثية الأبعاد للوجه (${averaged.sampleCount} إطارات) بتشفير AES-256.",
                isEnrollmentError = false
            )
        }
    }

    fun enrollVoiceprintFromSamples(samples: ShortArray, secretPhrase: String) {
        viewModelScope.launch {
            val cleanPhrase = secretPhrase.trim()
            if (cleanPhrase.length < 3) {
                _uiState.value = _uiState.value.copy(
                    enrollmentFeedback = "أدخل عبارة سرية واضحة من 3 أحرف على الأقل قبل التسجيل.",
                    isEnrollmentError = true
                )
                return@launch
            }
            val res = VoiceprintBiometricEngine.extractVoiceprint(
                samples = samples,
                secretPhrase = cleanPhrase,
                nowMs = clockMs()
            )
            res.fold(
                onSuccess = { template ->
                    val saved = vaultRepository.saveVoiceprintTemplate(template)
                    val updated = autoBindDeviceIfUnbound(saved)
                    _uiState.value = _uiState.value.copy(
                        vault = updated,
                        showFirstTimeSetupModal = false,
                        enrollmentFeedback = "✅ تم استخراج وتشفير البصمة الصوتية (F0: ${template.pitchHz.toInt()} Hz) داخل Keystore.",
                        isEnrollmentError = false
                    )
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(
                        enrollmentFeedback = err.localizedMessage ?: "فشل تحليل البصمة الصوتية.",
                        isEnrollmentError = true
                    )
                }
            )
        }
    }

    fun saveBackupPassword(password: String, confirmPassword: String) {
        viewModelScope.launch {
            val clean = password.trim()
            if (clean.length < 6) {
                _uiState.value = _uiState.value.copy(
                    enrollmentFeedback = "يجب أن تتكون كلمة المرور الاحتياطية من 6 أحرف أو أرقام على الأقل.",
                    isEnrollmentError = true
                )
                return@launch
            }
            if (clean != confirmPassword.trim()) {
                _uiState.value = _uiState.value.copy(
                    enrollmentFeedback = "كلمتا المرور غير متطابقتين.",
                    isEnrollmentError = true
                )
                return@launch
            }
            val saved = vaultRepository.saveBackupPassword(clean)
            val updated = autoBindDeviceIfUnbound(saved)
            _uiState.value = _uiState.value.copy(
                vault = updated,
                showFirstTimeSetupModal = false,
                enrollmentFeedback = "✅ تم تجزئة وحفظ كلمة المرور الاحتياطية (PBKDF2 + AES-256).",
                isEnrollmentError = false
            )
        }
    }

    fun setUseSystemBiometricPrompt(enabled: Boolean) {
        viewModelScope.launch {
            val updated = vaultRepository.setUseSystemBiometricPrompt(enabled)
            _uiState.value = _uiState.value.copy(vault = updated)
        }
    }

    fun setTelegram2FaEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val updated = vaultRepository.setTelegram2FaEnabled(enabled)
            _uiState.value = _uiState.value.copy(
                vault = updated,
                enrollmentFeedback = if (enabled) {
                    "✅ تم تفعيل التحقق الثنائي (Telegram 2FA) بعد كلمة المرور."
                } else {
                    "تم إيقاف التحقق الثنائي (Telegram 2FA)."
                },
                isEnrollmentError = false
            )
        }
    }

    fun bindCurrentDeviceNow() {
        val manager = deviceBindingManager ?: return
        viewModelScope.launch {
            val updated = vaultRepository.bindToCurrentDevice(
                deviceHash = manager.computeCurrentDeviceHash(),
                deviceLabel = manager.getCurrentDeviceLabel()
            )
            _uiState.value = _uiState.value.copy(
                vault = updated,
                currentDeviceLabel = manager.getCurrentDeviceLabel(),
                enrollmentFeedback = "🔐 تم ربط التطبيق حصرياً بهذا الجهاز (${updated.boundDeviceLabel}).",
                isEnrollmentError = false
            )
        }
    }

    fun clearSecurityCredentials() {
        viewModelScope.launch {
            val updated = vaultRepository.clearSecurityCredentialsOnly()
            _uiState.value = _uiState.value.copy(
                vault = updated,
                isUnlocked = true,
                enrollmentFeedback = "تم مسح بيانات القفل البيومتري — يمكنك إعادة تسجيلها الآن.",
                isEnrollmentError = false
            )
        }
    }

    fun clearEnrollmentFeedback() {
        _uiState.value = _uiState.value.copy(enrollmentFeedback = null, isEnrollmentError = false)
    }

    val keyStorageLabel: String
        get() = vaultRepository.keyStorageLabel

    companion object {
        const val IDLE_TIMEOUT_MS = 5L * 60L * 1000L // 5 minutes
        const val TWO_FA_EXPIRY_MS = 5L * 60L * 1000L // 5 minutes
        const val MAX_TWO_FA_ATTEMPTS = 3
        const val GHOST_MODE_ALERT_MESSAGE = "⚠️ محاولة اختراق! شخص ما يحاول فتح التطبيق"

        private fun generateSixDigitOtp(): String {
            val value = SecureRandom().nextInt(1_000_000)
            return value.toString().padStart(6, '0')
        }

        private fun hashOtpWithSalt(otp: String, salt: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest("$salt:$otp".toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }

    class Factory(
        private val vaultRepository: FortressVaultRepository,
        private val rootAndTamperDetector: RootAndTamperDetector,
        private val settingsRepository: SettingsRepository,
        private val telegramRepository: TelegramRepository,
        private val deviceBindingManager: DeviceBindingManager? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FortressSecurityViewModel(
                vaultRepository = vaultRepository,
                rootAndTamperDetector = rootAndTamperDetector,
                settingsRepository = settingsRepository,
                telegramRepository = telegramRepository,
                deviceBindingManager = deviceBindingManager
            ) as T
        }
    }
}
