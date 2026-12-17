package com.example.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.example.BuildConfig
import java.io.File
import java.security.MessageDigest

interface IntegrityProbe {
    fun fileExists(path: String): Boolean
    fun isPackageInstalled(packageName: String): Boolean
    fun readProcMounts(): String
    fun readProcSelfMaps(): String
    fun isSuOnPath(): Boolean
    fun isXposedInStackTrace(): Boolean
    fun getPackageName(): String
    fun getSigningCertSha256(): String
    fun isDebuggableFlagInRelease(): Boolean
}

class AndroidIntegrityProbe(private val context: Context) : IntegrityProbe {

    override fun fileExists(path: String): Boolean = runCatching { File(path).exists() }.getOrDefault(false)

    override fun isPackageInstalled(packageName: String): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)
    }

    override fun readProcMounts(): String =
        runCatching { File("/proc/mounts").takeIf { it.canRead() }?.readText().orEmpty() }.getOrDefault("")

    override fun readProcSelfMaps(): String =
        runCatching { File("/proc/self/maps").takeIf { it.canRead() }?.readText().orEmpty() }.getOrDefault("")

    override fun isSuOnPath(): Boolean {
        return runCatching {
            val process = ProcessBuilder("/system/bin/which", "su").start()
            val output = process.inputStream.bufferedReader().readText().trim()
            process.waitFor()
            output.isNotEmpty()
        }.getOrDefault(false)
    }

    override fun isXposedInStackTrace(): Boolean {
        val loaded = runCatching {
            Class.forName("de.robv.android.xposed.XposedBridge", false, this::class.java.classLoader)
            true
        }.getOrDefault(false)
        if (loaded) return true
        return Thread.currentThread().stackTrace.any { frame ->
            val cls = frame.className.lowercase()
            cls.contains("xposed") || cls.contains("lsposed") || cls.contains("edxposed") || cls.contains("frida")
        }
    }

    override fun getPackageName(): String = context.packageName

    @Suppress("DEPRECATION")
    override fun getSigningCertSha256(): String {
        return runCatching {
            val pm = context.packageManager
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo ?: return ""
                if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
            } else {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                info.signatures
            }
            val firstCert = signatures?.firstOrNull()?.toByteArray() ?: return ""
            val digest = MessageDigest.getInstance("SHA-256").digest(firstCert)
            digest.joinToString("") { "%02x".format(it) }
        }.getOrDefault("")
    }

    override fun isDebuggableFlagInRelease(): Boolean {
        if (BuildConfig.DEBUG) return false
        return (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    }
}

class RootAndTamperDetector(
    private val probe: IntegrityProbe,
    private val expectedApplicationId: String = BuildConfig.APPLICATION_ID
) {
    constructor(context: Context) : this(AndroidIntegrityProbe(context))

    fun inspectDeviceAndApp(baselineCertSha256: String = ""): IntegrityReport {
        val reasons = mutableListOf<String>()
        var rooted = false
        var tampered = false

        // 1. Root binary paths
        val hitRootPath = ROOT_BINARY_PATHS.firstOrNull { probe.fileExists(it) }
        if (hitRootPath != null) {
            rooted = true
            reasons += "تم رصد ملفات صلاحيات الجذر (Root): $hitRootPath"
        }

        // 2. Root management packages
        val hitRootPkg = ROOT_PACKAGES.firstOrNull { probe.isPackageInstalled(it) }
        if (hitRootPkg != null) {
            rooted = true
            reasons += "تم رصد تطبيق إدارة روت: $hitRootPkg"
        }

        // 3. SU binary in PATH
        if (probe.isSuOnPath()) {
            rooted = true
            reasons += "الأمر su متاح على النظام"
        }

        // 4. Writable /system partition
        val mounts = probe.readProcMounts()
        if (hasWritableSystemMount(mounts)) {
            rooted = true
            reasons += "قسم النظام /system قابل للكتابة (rw)"
        }

        // 5. Dynamic instrumentation / hooking frameworks (Frida, Xposed, LSPosed)
        if (FRIDA_XPOSED_PATHS.any { probe.fileExists(it) } ||
            probe.isXposedInStackTrace() ||
            hasSuspiciousMemoryMap(probe.readProcSelfMaps())
        ) {
            tampered = true
            reasons += "تم رصد أداة حقن أو تلاعب بالذاكرة (Hook/Frida/Xposed)"
        }

        // 6. Package identity verification
        if (probe.getPackageName() != expectedApplicationId) {
            tampered = true
            reasons += "تعديل معرف الحزمة الأصلي للتطبيق"
        }

        // 7. Debuggable flag injected into release build
        if (probe.isDebuggableFlagInRelease()) {
            tampered = true
            reasons += "إعادة تجميع التطبيق بوضع التصحيح"
        }

        // 8. Signing certificate verification against baseline
        val currentCert = probe.getSigningCertSha256()
        if (currentCert.isBlank()) {
            tampered = true
            reasons += "تعذر التحقق من شهادة توقيع التطبيق"
        } else if (baselineCertSha256.isNotBlank() && !baselineCertSha256.equals(currentCert, ignoreCase = true)) {
            tampered = true
            reasons += "تغيير توقيع APK — التطبيق تعرّض لإعادة التوقيع أو التعديل"
        }

        return IntegrityReport(
            isSafe = !rooted && !tampered,
            isRooted = rooted,
            isTampered = tampered,
            reasons = reasons,
            certSha256 = currentCert
        )
    }

    companion object {
        const val UNSAFE_DEVICE_MESSAGE = "⚠️ جهاز غير آمن، لا يمكن تشغيل التطبيق"

        val ROOT_BINARY_PATHS = listOf(
            "/system/app/Superuser.apk",
            "/system/priv-app/Magisk",
            "/sbin/su",
            "/system/bin/su",
            "/system/xbin/su",
            "/data/local/xbin/su",
            "/data/local/bin/su",
            "/system/sd/xbin/su",
            "/system/bin/failsafe/su",
            "/data/local/su",
            "/su/bin/su",
            "/sbin/.magisk",
            "/data/adb/magisk",
            "/cache/.disable_magisk"
        )

        val ROOT_PACKAGES = listOf(
            "com.topjohnwu.magisk",
            "io.github.vvb2060.magisk",
            "eu.chainfire.supersu",
            "com.koushikdutta.superuser",
            "com.noshufou.android.su",
            "com.thirdparty.superuser",
            "me.phh.superuser",
            "com.kingroot.kinguser"
        )

        val FRIDA_XPOSED_PATHS = listOf(
            "/data/local/tmp/frida-server",
            "/data/local/tmp/re.frida.server",
            "/system/framework/XposedBridge.jar"
        )

        fun hasWritableSystemMount(procMountsText: String): Boolean {
            if (procMountsText.isBlank()) return false
            return procMountsText.lineSequence().any { line ->
                val parts = line.trim().split(Regex("\\s+"))
                if (parts.size < 4) return@any false
                val mountPoint = parts[1]
                val options = parts[3].split(',')
                (mountPoint == "/system" || mountPoint == "/system_root") && options.contains("rw")
            }
        }

        fun hasSuspiciousMemoryMap(procMapsText: String): Boolean {
            if (procMapsText.isBlank()) return false
            val lower = procMapsText.lowercase()
            return lower.contains("frida-agent") ||
                lower.contains("frida-gadget") ||
                lower.contains("xposedbridge") ||
                lower.contains("libsubstrate")
        }
    }
}
