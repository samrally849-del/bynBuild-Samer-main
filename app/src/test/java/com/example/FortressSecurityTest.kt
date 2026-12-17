package com.example

import com.example.data.local.AppSettings
import com.example.data.remote.TelegramRepository
import com.example.security.AuthChallengeStage
import com.example.security.DeviceBindingManager
import com.example.security.DeviceIdentityProvider
import com.example.security.EncryptedApiSecrets
import com.example.security.FaceBiometricEngine
import com.example.security.FaceLandmarks3DTemplate
import com.example.security.FortressKeyProvider
import com.example.security.FortressVaultRepository
import com.example.security.IntegrityProbe
import com.example.security.MilitaryCryptoManager
import com.example.security.RootAndTamperDetector
import com.example.security.VoiceprintBiometricEngine
import com.example.ui.viewmodel.FortressSecurityViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import javax.crypto.AEADBadTagException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import kotlin.math.PI
import kotlin.math.sin

class FortressSecurityTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class InMemoryAes256KeyProvider : FortressKeyProvider {
        private val secretKey: SecretKey = KeyGenerator.getInstance("AES").apply {
            init(256)
        }.generateKey()

        override fun getOrCreateAes256Key(): SecretKey = secretKey
        override val storageDescription: String = "Test In-Memory AES-256"
    }

    private class FakeIntegrityProbe(
        val existingPaths: Set<String> = emptySet(),
        val installedPackages: Set<String> = emptySet(),
        val procMounts: String = "/dev/block/dm-0 /system ext4 ro,seclabel 0 0",
        val procMaps: String = "7f88123000-7f88124000 r-xp /system/lib64/libc.so",
        val suOnPath: Boolean = false,
        val xposedStack: Boolean = false,
        val pkgName: String = "com.aistudio.signaleradar.qmvxkp",
        val certSha256: String = "abc123def456",
        val debugInRelease: Boolean = false
    ) : IntegrityProbe {
        override fun fileExists(path: String): Boolean = existingPaths.contains(path)
        override fun isPackageInstalled(packageName: String): Boolean = installedPackages.contains(packageName)
        override fun readProcMounts(): String = procMounts
        override fun readProcSelfMaps(): String = procMaps
        override fun isSuOnPath(): Boolean = suOnPath
        override fun isXposedInStackTrace(): Boolean = xposedStack
        override fun getPackageName(): String = pkgName
        override fun getSigningCertSha256(): String = certSha256
        override fun isDebuggableFlagInRelease(): Boolean = debugInRelease
    }

    @Test
    fun aes256GcmEncryptsAndDetectsCiphertextTampering() {
        val crypto = MilitaryCryptoManager(InMemoryAes256KeyProvider())
        val secret = "DERIV_TOKEN_ULTRA_SECRET_999"
        val encrypted = crypto.encryptString(secret)

        assertNotEquals(secret, String(encrypted, Charsets.UTF_8))
        assertEquals(secret, crypto.decryptToString(encrypted))

        // Corrupt one byte of ciphertext -> GCM tag check must fail
        val tampered = encrypted.copyOf()
        tampered[tampered.lastIndex] = (tampered.last().toInt() xor 0xFF).toByte()
        var threw = false
        try {
            crypto.decryptToString(tampered)
        } catch (_: AEADBadTagException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun vaultEncryptsDataOnDiskAndTriggersGhostModeOn3WrongPasswords() = runTest {
        val crypto = MilitaryCryptoManager(InMemoryAes256KeyProvider())
        val vaultFile = tempFolder.newFile("fortress_vault.enc").apply { delete() }
        val repo = FortressVaultRepository(vaultFile, crypto)

        repo.saveBackupPassword("MyFortress#2026")
        repo.syncEncryptedApiSecrets(
            EncryptedApiSecrets(
                twelveDataApiKey = "TD_LIVE_KEY_SECRET",
                derivApiToken = "DERIV_SECRET_TOKEN",
                telegramBotToken = "TG_BOT_TOKEN"
            )
        )
        repo.saveFaceTemplate(
            FaceLandmarks3DTemplate(
                featureVector = listOf(0.4, 0.5, 0.6, 0.3),
                interOcularDistance = 82.0,
                headEulerX = 0f,
                headEulerY = 0f,
                headEulerZ = 0f,
                sampleCount = 5,
                enrolledAtMs = 1_000L
            )
        )

        // Disk file must be encrypted (no plaintext secrets readable)
        val rawDisk = String(vaultFile.readBytes(), Charsets.UTF_8)
        assertFalse(rawDisk.contains("TD_LIVE_KEY_SECRET"))
        assertFalse(rawDisk.contains("DERIV_SECRET_TOKEN"))
        assertFalse(rawDisk.contains("MyFortress#2026"))

        // Reloading with same key recovers secrets and verifies password
        val reloaded = FortressVaultRepository(vaultFile, crypto)
        assertTrue(reloaded.verifyBackupPassword("MyFortress#2026"))
        assertFalse(reloaded.verifyBackupPassword("WrongPass1"))
        assertEquals("DERIV_SECRET_TOKEN", reloaded.vaultFlow.value.apiSecrets.derivApiToken)

        // 3 wrong attempts trigger 1-hour Ghost Mode lock
        val now = 1_700_000_000_000L
        val a1 = reloaded.recordFailedPasswordAttempt(now)
        assertFalse(a1.triggeredGhostMode)
        assertEquals(2, a1.remainingAttempts)

        val a2 = reloaded.recordFailedPasswordAttempt(now + 1000)
        assertFalse(a2.triggeredGhostMode)
        assertEquals(1, a2.remainingAttempts)

        val a3 = reloaded.recordFailedPasswordAttempt(now + 2000)
        assertTrue(a3.triggeredGhostMode)
        assertEquals(0, a3.remainingAttempts)
        assertEquals(now + 2000 + FortressVaultRepository.GHOST_LOCK_DURATION_MS, a3.lockedUntilEpochMs)
        assertTrue(reloaded.vaultFlow.value.isGhostLocked(now + 60_000))
    }

    @Test
    fun rootAndTamperDetectorFlagsRootAndCertificateMismatch() {
        val cleanDetector = RootAndTamperDetector(
            probe = FakeIntegrityProbe(),
            expectedApplicationId = "com.aistudio.signaleradar.qmvxkp"
        )
        val cleanReport = cleanDetector.inspectDeviceAndApp("abc123def456")
        assertTrue(cleanReport.isSafe)

        val rootedDetector = RootAndTamperDetector(
            probe = FakeIntegrityProbe(existingPaths = setOf("/system/bin/su")),
            expectedApplicationId = "com.aistudio.signaleradar.qmvxkp"
        )
        val rootedReport = rootedDetector.inspectDeviceAndApp("abc123def456")
        assertFalse(rootedReport.isSafe)
        assertTrue(rootedReport.isRooted)

        val tamperedCertDetector = RootAndTamperDetector(
            probe = FakeIntegrityProbe(certSha256 = "attacker_resigned_cert_999"),
            expectedApplicationId = "com.aistudio.signaleradar.qmvxkp"
        )
        val tamperedReport = tamperedCertDetector.inspectDeviceAndApp("abc123def456")
        assertFalse(tamperedReport.isSafe)
        assertTrue(tamperedReport.isTampered)
    }

    @Test
    fun faceAndVoiceprintBiometricMatchersDistinguishOwnerFromImpostor() {
        val ownerFace = FaceLandmarks3DTemplate(
            featureVector = listOf(0.50, 0.50, 0.45, 0.30, 0.35, 0.25),
            interOcularDistance = 80.0,
            headEulerX = 1f,
            headEulerY = -1f,
            headEulerZ = 0f,
            sampleCount = 5,
            enrolledAtMs = 1L
        )
        val ownerAttempt = ownerFace.copy(featureVector = listOf(0.51, 0.49, 0.44, 0.31, 0.34, 0.25))
        val strangerAttempt = ownerFace.copy(featureVector = listOf(0.10, 0.85, 0.12, 0.70, 0.15, 0.90))

        assertTrue(FaceBiometricEngine.matchFaceTemplates(ownerFace, ownerAttempt).isMatch)
        assertFalse(FaceBiometricEngine.matchFaceTemplates(ownerFace, strangerAttempt).isMatch)

        val ownerPcm = synthVoicePcm(f0 = 135.0, harmonic2 = 270.0, harmonic3 = 810.0)
        val strangerPcm = synthVoicePcm(f0 = 260.0, harmonic2 = 520.0, harmonic3 = 2400.0)

        val enrolledVoice = VoiceprintBiometricEngine.extractVoiceprint(ownerPcm, "افتح الحصن").getOrThrow()
        val ownerCheck = VoiceprintBiometricEngine.extractVoiceprint(ownerPcm, "افتح الحصن").getOrThrow()
        val strangerCheck = VoiceprintBiometricEngine.extractVoiceprint(strangerPcm, "افتح الحصن").getOrThrow()

        assertTrue(VoiceprintBiometricEngine.matchVoiceprints(enrolledVoice, ownerCheck, "افتح الحصن").isMatch)
        assertFalse(VoiceprintBiometricEngine.matchVoiceprints(enrolledVoice, strangerCheck, "افتح الحصن").isMatch)
        assertFalse(VoiceprintBiometricEngine.matchVoiceprints(enrolledVoice, ownerCheck, "عبارة خاطئة").isMatch)
    }

    private fun synthVoicePcm(f0: Double, harmonic2: Double, harmonic3: Double): ShortArray {
        val sampleRate = VoiceprintBiometricEngine.SAMPLE_RATE
        val n = sampleRate // 1 second
        return ShortArray(n) { idx ->
            val t = idx.toDouble() / sampleRate
            val env = 0.6 + 0.4 * sin(2.0 * PI * 3.0 * t)
            val s = (0.55 * sin(2.0 * PI * f0 * t) +
                0.30 * sin(2.0 * PI * harmonic2 * t) +
                0.20 * sin(2.0 * PI * harmonic3 * t)) * env
            (s * 12000.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private class FakeDeviceIdentityProvider(
        private val androidId: String,
        private val hwSummary: String = "Google|Pixel 9|tokay|tensor"
    ) : DeviceIdentityProvider {
        override fun getAndroidId(): String = androidId
        override fun getHardwareSummary(): String = hwSummary
    }

    @Test
    fun deviceBindingAllowsOwnerDeviceAndBlocksDifferentDevice() = runTest {
        val crypto = MilitaryCryptoManager(InMemoryAes256KeyProvider())
        val vaultFile = tempFolder.newFile("binding_vault.enc").apply { delete() }
        val repo = FortressVaultRepository(vaultFile, crypto)

        val ownerBinding = DeviceBindingManager(FakeDeviceIdentityProvider(androidId = "OWNER_ANDROID_ID_001"))
        val otherDeviceBinding = DeviceBindingManager(FakeDeviceIdentityProvider(androidId = "THIEF_ANDROID_ID_999"))

        val ownerHash = ownerBinding.computeCurrentDeviceHash()
        repo.bindToCurrentDevice(ownerHash, ownerBinding.getCurrentDeviceLabel())

        val reloaded = FortressVaultRepository(vaultFile, crypto)
        val ownerCheck = ownerBinding.verifyDeviceBinding(reloaded.vaultFlow.value.boundDeviceIdHash)
        assertTrue(ownerCheck.isBound)
        assertTrue(ownerCheck.matchesCurrentDevice)

        val thiefCheck = otherDeviceBinding.verifyDeviceBinding(reloaded.vaultFlow.value.boundDeviceIdHash)
        assertTrue(thiefCheck.isBound)
        assertFalse(thiefCheck.matchesCurrentDevice)
        assertEquals(DeviceBindingManager.DEVICE_MISMATCH_MESSAGE, "⛔ هذا التطبيق مربوط بجهاز آخر ولا يمكن تشغيله على هذا الجهاز")
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun telegram2FaEnforcesSixDigitOtpAfterPasswordAndLocksOnThreeWrongCodes() = runBlocking {
        val dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        try {
            val crypto = MilitaryCryptoManager(InMemoryAes256KeyProvider())
            val vaultFile = tempFolder.newFile("twofa_vault.enc").apply { delete() }
            val repo = FortressVaultRepository(vaultFile, crypto)

            repo.saveBackupPassword("Fortress#2026")
            repo.saveFaceTemplate(
                FaceLandmarks3DTemplate(
                    featureVector = listOf(0.4, 0.5, 0.6, 0.3),
                    interOcularDistance = 80.0,
                    headEulerX = 0f,
                    headEulerY = 0f,
                    headEulerZ = 0f,
                    sampleCount = 5,
                    enrolledAtMs = 1_000L
                )
            )
            val voicePcm = synthVoicePcm(f0 = 135.0, harmonic2 = 270.0, harmonic3 = 810.0)
            val voiceTemplate = VoiceprintBiometricEngine.extractVoiceprint(voicePcm, "افتح الحصن").getOrThrow()
            repo.saveVoiceprintTemplate(voiceTemplate)
            repo.setTelegram2FaEnabled(true)

            var sentTelegramText = ""
            val fakeTelegramHttp = OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val req = chain.request()
                    sentTelegramText = req.body?.let { body ->
                        val buffer = okio.Buffer()
                        body.writeTo(buffer)
                        java.net.URLDecoder.decode(buffer.readUtf8(), "UTF-8")
                    }.orEmpty()
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body("""{"ok":true}""".toResponseBody("application/json".toMediaType()))
                        .build()
                }
                .build()

            val fakeDetector = RootAndTamperDetector(
                probe = FakeIntegrityProbe(),
                expectedApplicationId = "com.aistudio.signaleradar.qmvxkp"
            )
            val ownerBinding = DeviceBindingManager(FakeDeviceIdentityProvider("OWNER_DEVICE_2FA"))

            val vm = FortressSecurityViewModel(
                vaultRepository = repo,
                rootAndTamperDetector = fakeDetector,
                settingsRepository = null,
                telegramRepository = TelegramRepository(fakeTelegramHttp),
                deviceBindingManager = ownerBinding,
                clockMs = { 1_700_000_000_000L },
                otpGenerator = { "482913" },
                settingsFlowSource = flowOf(
                    AppSettings(
                        telegramBotToken = "BOT_TEST_TOKEN",
                        telegramChatId = "123456789"
                    )
                ),
                enableIdleTicker = false
            )

            assertFalse(vm.uiState.value.isUnlocked)
            vm.fallbackFaceToVoiceprint()
            vm.fallbackVoiceprintToPassword()
            vm.onPasswordInputChanged("Fortress#2026")
            vm.submitBackupPassword()

            kotlinx.coroutines.withTimeout(2_000L) {
                while (vm.uiState.value.authStage != AuthChallengeStage.TELEGRAM_2FA || vm.uiState.value.isSendingTwoFa) {
                    kotlinx.coroutines.delay(15L)
                }
            }

            assertEquals(AuthChallengeStage.TELEGRAM_2FA, vm.uiState.value.authStage)
            assertFalse(vm.uiState.value.isUnlocked)
            assertTrue(sentTelegramText.contains("482913"))

            // Wrong OTP rejected
            vm.onTwoFaCodeChanged("111111")
            vm.verifyTelegram2FaCode()
            kotlinx.coroutines.delay(50L)
            assertFalse(vm.uiState.value.isUnlocked)
            assertEquals(2, vm.uiState.value.twoFaAttemptsRemaining)

            // Correct OTP unlocks
            vm.onTwoFaCodeChanged("482913")
            vm.verifyTelegram2FaCode()
            kotlinx.coroutines.withTimeout(2_000L) {
                while (!vm.uiState.value.isUnlocked) {
                    kotlinx.coroutines.delay(15L)
                }
            }
            assertTrue(vm.uiState.value.isUnlocked)

            // Now lock again and test 3 wrong 2FA codes -> Ghost Mode
            vm.lockDueToIdle("lock")
            vm.fallbackFaceToVoiceprint()
            vm.fallbackVoiceprintToPassword()
            vm.onPasswordInputChanged("Fortress#2026")
            vm.submitBackupPassword()
            kotlinx.coroutines.withTimeout(2_000L) {
                while (vm.uiState.value.authStage != AuthChallengeStage.TELEGRAM_2FA || vm.uiState.value.isSendingTwoFa) {
                    kotlinx.coroutines.delay(15L)
                }
            }
            assertEquals(AuthChallengeStage.TELEGRAM_2FA, vm.uiState.value.authStage)

            repeat(3) {
                vm.onTwoFaCodeChanged("000000")
                vm.verifyTelegram2FaCode()
                kotlinx.coroutines.delay(40L)
            }
            kotlinx.coroutines.withTimeout(2_000L) {
                while (vm.uiState.value.authStage != AuthChallengeStage.GHOST_LOCKED) {
                    kotlinx.coroutines.delay(15L)
                }
            }
            assertEquals(AuthChallengeStage.GHOST_LOCKED, vm.uiState.value.authStage)
            assertFalse(vm.uiState.value.isUnlocked)
        } finally {
            Dispatchers.resetMain()
        }
    }
}
