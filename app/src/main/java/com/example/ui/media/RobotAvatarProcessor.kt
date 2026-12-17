package com.example.ui.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Build
import coil.ImageLoader
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class AgentAvatarRole(
    val storageKey: String,
    val titleArabic: String,
    val subtitleArabic: String,
    val fileName: String
) {
    ANALYST(
        storageKey = "analyst",
        titleArabic = "المحلل (Analyst)",
        subtitleArabic = "الروبوت 1 • مراقبة السوق وتوليد الإشارات",
        fileName = "agent_analyst_avatar.png"
    ),
    EXECUTOR(
        storageKey = "executor",
        titleArabic = "المنفذ (Executor)",
        subtitleArabic = "الروبوت 2 • تنفيذ الصفقات الفوري",
        fileName = "agent_executor_avatar.png"
    ),
    GUARDIAN(
        storageKey = "guardian",
        titleArabic = "الحارس (Guardian)",
        subtitleArabic = "الروبوت 3 • تأمين الأرباح وحماية الحساب",
        fileName = "agent_guardian_avatar.png"
    )
}

enum class RobotStateGifSlot(
    val storageKey: String,
    val titleArabic: String,
    val subtitleArabic: String
) {
    IDLE(
        storageKey = "state_idle",
        titleArabic = "حالة الخمول / الجلوس (Sitting GIF)",
        subtitleArabic = "يظهر عندما ينتظر الروبوت أو يراقب الشاشات"
    ),
    TYPING(
        storageKey = "state_typing",
        titleArabic = "حالة التحليل / اللابتوب (Typing GIF)",
        subtitleArabic = "يظهر عندما تطلب «حلل الذهب» أو «Analyze the Market»"
    ),
    SPEAKING(
        storageKey = "state_speaking",
        titleArabic = "حالة التحدث / التلويح (Waving GIF)",
        subtitleArabic = "يظهر عندما يلتفت لك ويتكلم بالصوت العربي"
    ),
    HAPPY(
        storageKey = "state_happy",
        titleArabic = "حالة السعادة / الاحتفال (Celebrating GIF)",
        subtitleArabic = "يظهر عند إشارة قوية، ربح، أو أمر احتفال"
    ),
    ANGRY(
        storageKey = "state_angry",
        titleArabic = "حالة الغضب / الهز والدوران (Angry/Spin GIF)",
        subtitleArabic = "يظهر عند السوق المتذبذب أو القرار الخاطئ"
    )
}

object RobotAvatarProcessor {

    private const val AVATAR_DIR = "agent_avatars"
    private const val MAX_AVATAR_DIMENSION = 640

    fun isGifHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 6) return false
        val header = String(bytes, 0, 6, Charsets.US_ASCII)
        return header == "GIF87a" || header == "GIF89a"
    }

    fun createGifImageLoader(context: Context): ImageLoader {
        val appContext = context.applicationContext
        return ImageLoader.Builder(appContext)
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
    }

    suspend fun importAndCropTransparentAvatar(
        context: Context,
        uri: Uri,
        role: AgentAvatarRole
    ): Result<String> = importMediaForKey(context, uri, role.storageKey)

    suspend fun importStateGifOrImage(
        context: Context,
        uri: Uri,
        slot: RobotStateGifSlot
    ): Result<String> = importMediaForKey(context, uri, slot.storageKey)

    private suspend fun importMediaForKey(
        context: Context,
        uri: Uri,
        storageKey: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val mime = resolver.getType(uri).orEmpty().lowercase()
            val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("تعذر قراءة الملف المختار")

            val outDir = File(context.filesDir, AVATAR_DIR).apply { mkdirs() }
            outDir.listFiles()?.filter { it.name.startsWith("${storageKey}_") }?.forEach {
                runCatching { it.delete() }
            }

            // Preserve all animated frames if user picked a GIF
            if (isGifHeader(rawBytes) || mime.contains("gif")) {
                val outGif = File(outDir, "${storageKey}_${System.currentTimeMillis()}.gif")
                FileOutputStream(outGif).use { fos ->
                    fos.write(rawBytes)
                }
                return@runCatching outGif.absolutePath
            }

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
            val sampleSize = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, MAX_AVATAR_DIMENSION)

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                ?: error("تعذر فك ترميز الصورة")

            val scaled = scaleDownIfNeeded(decoded, MAX_AVATAR_DIMENSION)
            if (scaled !== decoded) decoded.recycle()

            val transparentCropped = removeBackgroundAndCrop(scaled)
            if (transparentCropped !== scaled) scaled.recycle()

            val outFile = File(outDir, "${storageKey}_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { fos ->
                transparentCropped.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            transparentCropped.recycle()
            outFile.absolutePath
        }
    }

    fun deleteAvatarFile(path: String) {
        if (path.isBlank()) return
        runCatching {
            val f = File(path)
            if (f.exists()) f.delete()
        }
    }

    fun removeBackgroundAndCrop(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= 2 || h <= 2) return source.copy(Bitmap.Config.ARGB_8888, true)

        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        var alreadyTransparentCount = 0
        for (p in pixels) {
            if (Color.alpha(p) < 25) alreadyTransparentCount++
        }
        val alreadyHasAlpha = alreadyTransparentCount >= (pixels.size * 0.12).toInt()

        if (!alreadyHasAlpha) {
            val cornerColors = listOf(
                pixels[0],
                pixels[w - 1],
                pixels[(h - 1) * w],
                pixels[(h - 1) * w + (w - 1)]
            )
            val avgR = cornerColors.map { Color.red(it) }.average().toInt()
            val avgG = cornerColors.map { Color.green(it) }.average().toInt()
            val avgB = cornerColors.map { Color.blue(it) }.average().toInt()
            val isLightNeutralBg = avgR >= 195 && avgG >= 195 && avgB >= 195 &&
                max(abs(avgR - avgG), abs(avgG - avgB)) <= 28

            val visited = BooleanArray(w * h)
            val isBg = BooleanArray(w * h)
            val queue = IntArray(w * h)
            var head = 0
            var tail = 0

            fun matchesBackground(pixel: Int): Boolean {
                if (Color.alpha(pixel) < 25) return true
                val r = Color.red(pixel)
                val g = Color.green(pixel)
                val b = Color.blue(pixel)
                if (isLightNeutralBg) {
                    val maxCh = max(r, max(g, b))
                    val minCh = min(r, min(g, b))
                    val neutral = (maxCh - minCh) <= 26
                    if (neutral && minCh >= 205) return true
                }
                val dist = abs(r - avgR) + abs(g - avgG) + abs(b - avgB)
                return dist <= 78
            }

            fun enqueue(idx: Int) {
                if (!visited[idx] && matchesBackground(pixels[idx])) {
                    visited[idx] = true
                    isBg[idx] = true
                    queue[tail++] = idx
                }
            }

            for (x in 0 until w) {
                enqueue(x)
                enqueue((h - 1) * w + x)
            }
            for (y in 0 until h) {
                enqueue(y * w)
                enqueue(y * w + (w - 1))
            }

            while (head < tail) {
                val cur = queue[head++]
                val cx = cur % w
                val cy = cur / w
                if (cx > 0) enqueue(cur - 1)
                if (cx + 1 < w) enqueue(cur + 1)
                if (cy > 0) enqueue(cur - w)
                if (cy + 1 < h) enqueue(cur + w)
            }

            for (i in pixels.indices) {
                if (isBg[i]) {
                    pixels[i] = Color.TRANSPARENT
                }
            }

            val feathered = pixels.copyOf()
            for (y in 1 until h - 1) {
                for (x in 1 until w - 1) {
                    val idx = y * w + x
                    if (isBg[idx]) continue
                    val bgNeighbors = (if (isBg[idx - 1]) 1 else 0) +
                        (if (isBg[idx + 1]) 1 else 0) +
                        (if (isBg[idx - w]) 1 else 0) +
                        (if (isBg[idx + w]) 1 else 0)
                    if (bgNeighbors >= 2 && matchesBackground(pixels[idx])) {
                        feathered[idx] = Color.TRANSPARENT
                    } else if (bgNeighbors >= 2) {
                        val c = pixels[idx]
                        val newAlpha = (Color.alpha(c) * 0.72f).toInt().coerceIn(0, 255)
                        feathered[idx] = Color.argb(newAlpha, Color.red(c), Color.green(c), Color.blue(c))
                    }
                }
            }
            System.arraycopy(feathered, 0, pixels, 0, pixels.size)
        }

        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (Color.alpha(pixels[y * w + x]) > 20) {
                    if (x < minX) minX = x
                    if (y < minY) minY = y
                    if (x > maxX) maxX = x
                    if (y > maxY) maxY = y
                }
            }
        }

        val full = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        full.setPixels(pixels, 0, w, 0, 0, w, h)
        if (maxX <= minX || maxY <= minY) return full

        val pad = 4
        val cropX = (minX - pad).coerceAtLeast(0)
        val cropY = (minY - pad).coerceAtLeast(0)
        val cropW = (maxX - minX + 1 + pad * 2).coerceAtMost(w - cropX)
        val cropH = (maxY - minY + 1 + pad * 2).coerceAtMost(h - cropY)
        val cropped = Bitmap.createBitmap(full, cropX, cropY, cropW, cropH)
        if (cropped !== full) full.recycle()
        return cropped
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSample = 1
        while (width / inSample > maxDim * 2 || height / inSample > maxDim * 2) {
            inSample *= 2
        }
        return inSample
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
