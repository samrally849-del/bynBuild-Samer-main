package com.example.security

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import java.security.MessageDigest

interface DeviceIdentityProvider {
    fun getAndroidId(): String
    fun getHardwareSummary(): String
}

class AndroidDeviceIdentityProvider(private val context: Context) : DeviceIdentityProvider {
    @SuppressLint("HardwareIds")
    override fun getAndroidId(): String {
        return runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
        }.getOrDefault("")
    }

    override fun getHardwareSummary(): String {
        return "${Build.MANUFACTURER}|${Build.MODEL}|${Build.DEVICE}|${Build.HARDWARE}"
    }
}

data class DeviceBindingCheck(
    val isBound: Boolean,
    val matchesCurrentDevice: Boolean,
    val currentDeviceHash: String,
    val boundDeviceHash: String,
    val currentDeviceLabel: String
)

class DeviceBindingManager(
    private val identityProvider: DeviceIdentityProvider
) {
    constructor(context: Context) : this(AndroidDeviceIdentityProvider(context.applicationContext))

    fun computeCurrentDeviceHash(): String {
        val androidId = identityProvider.getAndroidId().trim()
        val hw = identityProvider.getHardwareSummary().trim()
        val seed = if (androidId.isNotBlank()) {
            "$BINDING_DOMAIN:$androidId:$hw"
        } else {
            "$BINDING_DOMAIN:FALLBACK:$hw"
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun getCurrentDeviceLabel(): String {
        val hwParts = identityProvider.getHardwareSummary().split('|')
        val mfg = hwParts.getOrNull(0).orEmpty()
        val model = hwParts.getOrNull(1).orEmpty()
        val rawId = identityProvider.getAndroidId().trim()
        val shortId = if (rawId.length >= 6) "${rawId.take(3)}••${rawId.takeLast(3)}" else "BOUND"
        return "$mfg $model ($shortId)".trim()
    }

    fun verifyDeviceBinding(boundDeviceHash: String): DeviceBindingCheck {
        val currentHash = computeCurrentDeviceHash()
        val label = getCurrentDeviceLabel()
        if (boundDeviceHash.isBlank()) {
            return DeviceBindingCheck(
                isBound = false,
                matchesCurrentDevice = true,
                currentDeviceHash = currentHash,
                boundDeviceHash = "",
                currentDeviceLabel = label
            )
        }
        return DeviceBindingCheck(
            isBound = true,
            matchesCurrentDevice = boundDeviceHash.equals(currentHash, ignoreCase = true),
            currentDeviceHash = currentHash,
            boundDeviceHash = boundDeviceHash,
            currentDeviceLabel = label
        )
    }

    companion object {
        private const val BINDING_DOMAIN = "SIGNAL_RADAR_FORTRESS_BIND_V1"
        const val DEVICE_MISMATCH_MESSAGE = "⛔ هذا التطبيق مربوط بجهاز آخر ولا يمكن تشغيله على هذا الجهاز"
    }
}
