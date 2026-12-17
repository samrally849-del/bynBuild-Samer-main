package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

interface FortressKeyProvider {
    fun getOrCreateAes256Key(): SecretKey
    val storageDescription: String
}

class AndroidKeyStoreKeyProvider(
    private val keyAlias: String = DEFAULT_KEY_ALIAS
) : FortressKeyProvider {

    override val storageDescription: String = "Android Keystore (AES-256-GCM)"

    override fun getOrCreateAes256Key(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = (keyStore.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry)?.secretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val DEFAULT_KEY_ALIAS = "SignalRadarFortressAes256Key"
    }
}

/**
 * Military-grade AES-256-GCM encryption + PBKDF2-HMAC-SHA256 password hashing.
 * Encryption key is generated and held non-exportably inside Android Keystore.
 */
class MilitaryCryptoManager(
    private val keyProvider: FortressKeyProvider = AndroidKeyStoreKeyProvider()
) {
    private val secureRandom = SecureRandom()

    val keyStorageLabel: String
        get() = keyProvider.storageDescription

    fun encrypt(plaintext: ByteArray): ByteArray {
        val key = keyProvider.getOrCreateAes256Key()
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        require(iv.size == GCM_IV_LENGTH) { "Unexpected GCM IV length: ${iv.size}" }
        val ciphertext = cipher.doFinal(plaintext)
        return ByteArray(1 + iv.size + ciphertext.size).apply {
            this[0] = FORMAT_VERSION
            System.arraycopy(iv, 0, this, 1, iv.size)
            System.arraycopy(ciphertext, 0, this, 1 + iv.size, ciphertext.size)
        }
    }

    fun decrypt(payload: ByteArray): ByteArray {
        require(payload.size > 1 + GCM_IV_LENGTH) { "Corrupted encrypted payload" }
        require(payload[0] == FORMAT_VERSION) { "Unsupported vault version" }
        val iv = payload.copyOfRange(1, 1 + GCM_IV_LENGTH)
        val ciphertext = payload.copyOfRange(1 + GCM_IV_LENGTH, payload.size)
        val key = keyProvider.getOrCreateAes256Key()
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    fun encryptString(text: String): ByteArray = encrypt(text.toByteArray(Charsets.UTF_8))

    fun decryptToString(payload: ByteArray): String = decrypt(payload).toString(Charsets.UTF_8)

    fun createSaltBytes(): ByteArray = ByteArray(SALT_LENGTH_BYTES).also { secureRandom.nextBytes(it) }

    fun hashPassword(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun hashPasswordBase64(password: String): Pair<String, String> {
        val salt = createSaltBytes()
        val hash = hashPassword(password, salt)
        return encodeBase64(hash) to encodeBase64(salt)
    }

    fun verifyPassword(
        candidatePassword: String,
        storedHashBase64: String,
        storedSaltBase64: String
    ): Boolean {
        if (candidatePassword.isBlank() || storedHashBase64.isBlank() || storedSaltBase64.isBlank()) {
            return false
        }
        val expectedHash = decodeBase64(storedHashBase64)
        val salt = decodeBase64(storedSaltBase64)
        if (expectedHash.isEmpty() || salt.isEmpty()) return false
        val actualHash = hashPassword(candidatePassword, salt)
        return MessageDigest.isEqual(expectedHash, actualHash)
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val FORMAT_VERSION: Byte = 1
        private const val GCM_IV_LENGTH = 12
        private const val GCM_TAG_LENGTH_BITS = 128
        private const val SALT_LENGTH_BYTES = 16
        private const val PBKDF2_ITERATIONS = 120_000
        private const val PBKDF2_KEY_BITS = 256
        private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
        private const val BASE64_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

        fun encodeBase64(bytes: ByteArray): String {
            if (bytes.isEmpty()) return ""
            val out = StringBuilder(((bytes.size + 2) / 3) * 4)
            var i = 0
            while (i < bytes.size) {
                val b0 = bytes[i].toInt() and 0xFF
                val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else 0
                val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else 0
                val block = (b0 shl 16) or (b1 shl 8) or b2
                out.append(BASE64_ALPHABET[(block ushr 18) and 0x3F])
                out.append(BASE64_ALPHABET[(block ushr 12) and 0x3F])
                out.append(if (i + 1 < bytes.size) BASE64_ALPHABET[(block ushr 6) and 0x3F] else '=')
                out.append(if (i + 2 < bytes.size) BASE64_ALPHABET[block and 0x3F] else '=')
                i += 3
            }
            return out.toString()
        }

        fun decodeBase64(text: String): ByteArray {
            val clean = text.trim()
            if (clean.isEmpty() || clean.length % 4 != 0) return ByteArray(0)
            val rev = IntArray(128) { -1 }.apply {
                for (idx in BASE64_ALPHABET.indices) {
                    this[BASE64_ALPHABET[idx].code] = idx
                }
            }
            val pad = clean.count { it == '=' }
            val out = ByteArray((clean.length / 4) * 3 - pad)
            var outIdx = 0
            var i = 0
            while (i < clean.length) {
                val c0 = clean[i].code
                val c1 = clean[i + 1].code
                val c2 = clean[i + 2]
                val c3 = clean[i + 3]
                if (c0 >= 128 || c1 >= 128 || rev[c0] < 0 || rev[c1] < 0) return ByteArray(0)
                val v0 = rev[c0]
                val v1 = rev[c1]
                val v2 = if (c2 == '=') 0 else if (c2.code < 128 && rev[c2.code] >= 0) rev[c2.code] else return ByteArray(0)
                val v3 = if (c3 == '=') 0 else if (c3.code < 128 && rev[c3.code] >= 0) rev[c3.code] else return ByteArray(0)
                val block = (v0 shl 18) or (v1 shl 12) or (v2 shl 6) or v3
                if (outIdx < out.size) out[outIdx++] = ((block ushr 16) and 0xFF).toByte()
                if (c2 != '=' && outIdx < out.size) out[outIdx++] = ((block ushr 8) and 0xFF).toByte()
                if (c3 != '=' && outIdx < out.size) out[outIdx++] = (block and 0xFF).toByte()
                i += 4
            }
            return out
        }
    }
}
