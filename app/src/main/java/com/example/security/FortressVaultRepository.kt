package com.example.security

import android.content.Context
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class FortressVaultRepository(
    private val vaultFile: File,
    private val cryptoManager: MilitaryCryptoManager = MilitaryCryptoManager()
) {
    constructor(context: Context, cryptoManager: MilitaryCryptoManager = MilitaryCryptoManager()) : this(
        vaultFile = File(context.applicationContext.filesDir, VAULT_FILE_NAME),
        cryptoManager = cryptoManager
    )

    private val ioMutex = Mutex()
    private val _vaultFlow = MutableStateFlow(loadVaultSync())
    val vaultFlow: StateFlow<FortressVaultData> = _vaultFlow.asStateFlow()

    val keyStorageLabel: String
        get() = cryptoManager.keyStorageLabel

    private fun loadVaultSync(): FortressVaultData {
        if (!vaultFile.exists()) return FortressVaultData()
        return runCatching {
            val encrypted = vaultFile.readBytes()
            if (encrypted.isEmpty()) return FortressVaultData()
            val json = cryptoManager.decryptToString(encrypted)
            decodeVaultJson(json)
        }.getOrElse {
            FortressVaultData()
        }
    }

    private suspend fun updateVault(transform: (FortressVaultData) -> FortressVaultData): FortressVaultData =
        withContext(Dispatchers.IO) {
            ioMutex.withLock {
                val current = loadVaultSync()
                val updated = transform(current)
                val encoded = encodeVaultJson(updated)
                val encrypted = cryptoManager.encryptString(encoded)
                val tmp = File(vaultFile.parentFile, "${vaultFile.name}.tmp")
                tmp.writeBytes(encrypted)
                if (!tmp.renameTo(vaultFile)) {
                    vaultFile.writeBytes(encrypted)
                    tmp.delete()
                }
                _vaultFlow.value = updated
                updated
            }
        }

    suspend fun ensureCertBaseline(certSha256: String): FortressVaultData {
        if (certSha256.isBlank()) return _vaultFlow.value
        val current = _vaultFlow.value
        if (current.appCertSha256Baseline.isNotBlank()) return current
        return updateVault { data ->
            if (data.appCertSha256Baseline.isBlank()) {
                data.copy(appCertSha256Baseline = certSha256)
            } else {
                data
            }
        }
    }

    suspend fun saveFaceTemplate(template: FaceLandmarks3DTemplate): FortressVaultData {
        return updateVault { it.copy(faceTemplate = template) }
    }

    suspend fun saveVoiceprintTemplate(template: VoiceprintTemplate): FortressVaultData {
        return updateVault { it.copy(voiceprintTemplate = template) }
    }

    suspend fun saveBackupPassword(password: String): FortressVaultData {
        val (hashB64, saltB64) = cryptoManager.hashPasswordBase64(password)
        return updateVault {
            it.copy(
                passwordHashBase64 = hashB64,
                passwordSaltBase64 = saltB64,
                failedPasswordAttempts = 0,
                ghostLockUntilEpochMs = 0L
            )
        }
    }

    fun verifyBackupPassword(candidate: String): Boolean {
        val current = _vaultFlow.value
        return cryptoManager.verifyPassword(
            candidatePassword = candidate,
            storedHashBase64 = current.passwordHashBase64,
            storedSaltBase64 = current.passwordSaltBase64
        )
    }

    suspend fun setUseSystemBiometricPrompt(enabled: Boolean): FortressVaultData {
        return updateVault { it.copy(useSystemBiometricPrompt = enabled) }
    }

    suspend fun setTelegram2FaEnabled(enabled: Boolean): FortressVaultData {
        return updateVault { it.copy(telegram2FaEnabled = enabled) }
    }

    suspend fun bindToCurrentDevice(deviceHash: String, deviceLabel: String): FortressVaultData {
        if (deviceHash.isBlank()) return _vaultFlow.value
        return updateVault { current ->
            if (current.boundDeviceIdHash.isBlank()) {
                current.copy(
                    boundDeviceIdHash = deviceHash,
                    boundDeviceLabel = deviceLabel
                )
            } else {
                current
            }
        }
    }

    suspend fun markFirstRunPromptDismissed(): FortressVaultData {
        return updateVault { it.copy(firstRunPromptDismissed = true) }
    }

    suspend fun syncEncryptedApiSecrets(secrets: EncryptedApiSecrets): FortressVaultData {
        return updateVault { it.copy(apiSecrets = secrets) }
    }

    suspend fun recordFailedPasswordAttempt(nowMs: Long = System.currentTimeMillis()): FailedAttemptOutcome {
        var outcome = FailedAttemptOutcome(
            attemptsCount = 0,
            remainingAttempts = MAX_PASSWORD_ATTEMPTS,
            triggeredGhostMode = false,
            lockedUntilEpochMs = 0L
        )
        updateVault { current ->
            val nextAttempts = current.failedPasswordAttempts + 1
            if (nextAttempts >= MAX_PASSWORD_ATTEMPTS) {
                val lockUntil = nowMs + GHOST_LOCK_DURATION_MS
                outcome = FailedAttemptOutcome(
                    attemptsCount = nextAttempts,
                    remainingAttempts = 0,
                    triggeredGhostMode = true,
                    lockedUntilEpochMs = lockUntil
                )
                current.copy(
                    failedPasswordAttempts = 0,
                    ghostLockUntilEpochMs = lockUntil,
                    lastTelegramAlertAtMs = nowMs
                )
            } else {
                outcome = FailedAttemptOutcome(
                    attemptsCount = nextAttempts,
                    remainingAttempts = MAX_PASSWORD_ATTEMPTS - nextAttempts,
                    triggeredGhostMode = false,
                    lockedUntilEpochMs = current.ghostLockUntilEpochMs
                )
                current.copy(failedPasswordAttempts = nextAttempts)
            }
        }
        return outcome
    }

    suspend fun triggerImmediateGhostLock(nowMs: Long = System.currentTimeMillis()): Long {
        val lockUntil = nowMs + GHOST_LOCK_DURATION_MS
        updateVault {
            it.copy(
                failedPasswordAttempts = 0,
                ghostLockUntilEpochMs = lockUntil,
                lastTelegramAlertAtMs = nowMs
            )
        }
        return lockUntil
    }

    suspend fun resetFailedAttemptsAndLock(): FortressVaultData {
        return updateVault {
            it.copy(
                failedPasswordAttempts = 0,
                ghostLockUntilEpochMs = 0L
            )
        }
    }

    suspend fun clearSecurityCredentialsOnly(): FortressVaultData {
        return updateVault {
            it.copy(
                faceTemplate = null,
                voiceprintTemplate = null,
                passwordHashBase64 = "",
                passwordSaltBase64 = "",
                failedPasswordAttempts = 0,
                ghostLockUntilEpochMs = 0L
            )
        }
    }

    companion object {
        const val VAULT_FILE_NAME = "fortress_vault.enc"
        const val MAX_PASSWORD_ATTEMPTS = 3
        const val GHOST_LOCK_DURATION_MS = 60L * 60L * 1000L // 1 hour

        private val moshi: Moshi = Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()

        private val vaultAdapter = moshi.adapter(FortressVaultData::class.java)

        fun encodeVaultJson(data: FortressVaultData): String = vaultAdapter.toJson(data)

        fun decodeVaultJson(raw: String): FortressVaultData =
            vaultAdapter.fromJson(raw) ?: FortressVaultData()
    }
}
