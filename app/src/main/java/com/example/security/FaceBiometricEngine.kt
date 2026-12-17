package com.example.security

import android.content.Context
import android.graphics.PointF
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.camera.core.ImageProxy
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceLandmark
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sqrt

data class FaceMatchResult(
    val isMatch: Boolean,
    val cosineSimilarity: Double,
    val euclideanDistance: Double,
    val reasonArabic: String
)

sealed interface FaceFrameAnalysis {
    data object NoFace : FaceFrameAnalysis
    data class LowLight(val luma: Double) : FaceFrameAnalysis
    data class AdjustPose(val hintArabic: String) : FaceFrameAnalysis
    data class ValidSample(
        val template: FaceLandmarks3DTemplate,
        val boundingBoxNormalized: List<Float>, // [left, top, right, bottom] 0..1
        val landmarkPointsNormalized: List<Pair<Float, Float>>,
        val luma: Double
    ) : FaceFrameAnalysis
}

object FaceBiometricEngine {

    const val MIN_SAFE_LUMA = 36.0
    const val MATCH_COSINE_THRESHOLD = 0.965
    const val MATCH_DISTANCE_THRESHOLD = 0.28

    fun computeAverageLuma(imageProxy: ImageProxy): Double {
        return runCatching {
            val yPlane = imageProxy.planes.firstOrNull() ?: return 128.0
            val buffer = yPlane.buffer
            buffer.rewind()
            val total = buffer.remaining()
            if (total <= 0) return 128.0
            val step = (total / 1200).coerceAtLeast(1)
            var sum = 0L
            var count = 0
            var idx = 0
            while (idx < total) {
                sum += (buffer.get(idx).toInt() and 0xFF)
                count++
                idx += step
            }
            if (count == 0) 128.0 else sum.toDouble() / count.toDouble()
        }.getOrDefault(128.0)
    }

    fun analyzeMlKitFace(
        face: Face,
        frameWidth: Int,
        frameHeight: Int,
        luma: Double,
        nowMs: Long = System.currentTimeMillis()
    ): FaceFrameAnalysis {
        if (luma < MIN_SAFE_LUMA) {
            return FaceFrameAnalysis.LowLight(luma)
        }

        if (abs(face.headEulerAngleY) > 26f || abs(face.headEulerAngleX) > 22f) {
            return FaceFrameAnalysis.AdjustPose("انظر مباشرة نحو الكاميرا الأمامية")
        }

        val leftEyeOpen = face.leftEyeOpenProbability
        val rightEyeOpen = face.rightEyeOpenProbability
        if ((leftEyeOpen != null && leftEyeOpen < 0.25f) ||
            (rightEyeOpen != null && rightEyeOpen < 0.25f)
        ) {
            return FaceFrameAnalysis.AdjustPose("افتح عينيك بوضوح للتحقق الحيوي")
        }

        val leftEye = face.getLandmark(FaceLandmark.LEFT_EYE)?.position
        val rightEye = face.getLandmark(FaceLandmark.RIGHT_EYE)?.position
        val nose = face.getLandmark(FaceLandmark.NOSE_BASE)?.position
        val mouthLeft = face.getLandmark(FaceLandmark.MOUTH_LEFT)?.position
        val mouthRight = face.getLandmark(FaceLandmark.MOUTH_RIGHT)?.position
        val mouthBottom = face.getLandmark(FaceLandmark.MOUTH_BOTTOM)?.position
        val leftCheek = face.getLandmark(FaceLandmark.LEFT_CHEEK)?.position
        val rightCheek = face.getLandmark(FaceLandmark.RIGHT_CHEEK)?.position
        val leftEar = face.getLandmark(FaceLandmark.LEFT_EAR)?.position
        val rightEar = face.getLandmark(FaceLandmark.RIGHT_EAR)?.position

        if (leftEye == null || rightEye == null || nose == null) {
            return FaceFrameAnalysis.AdjustPose("قرّب وجهك قليلاً لالتقاط المعالم ثلاثية الأبعاد")
        }

        val yawScale = cos(Math.toRadians(face.headEulerAngleY.toDouble())).coerceAtLeast(0.75)
        val pitchScale = cos(Math.toRadians(face.headEulerAngleX.toDouble())).coerceAtLeast(0.75)

        val rawIod = dist(leftEye, rightEye)
        if (rawIod < 18.0) {
            return FaceFrameAnalysis.AdjustPose("اقترب قليلاً من الكاميرا")
        }
        val iod = rawIod / yawScale

        val eyeMid = PointF((leftEye.x + rightEye.x) / 2f, (leftEye.y + rightEye.y) / 2f)
        val box = face.boundingBox
        val boxWidth = (box.width().toDouble() / yawScale).coerceAtLeast(iod)
        val boxHeight = (box.height().toDouble() / pitchScale).coerceAtLeast(iod)

        val dLeftEyeNose = dist(leftEye, nose) / iod
        val dRightEyeNose = dist(rightEye, nose) / iod
        val dEyeMidNose = dist(eyeMid, nose) / (iod * pitchScale)
        val dNoseMouthBottom = if (mouthBottom != null) dist(nose, mouthBottom) / (iod * pitchScale) else 0.72
        val dMouthWidth = if (mouthLeft != null && mouthRight != null) dist(mouthLeft, mouthRight) / (iod * yawScale) else 0.78
        val dCheekWidth = if (leftCheek != null && rightCheek != null) dist(leftCheek, rightCheek) / (iod * yawScale) else 1.48
        val dLeftCheekNose = if (leftCheek != null) dist(leftCheek, nose) / iod else 0.85
        val dRightCheekNose = if (rightCheek != null) dist(rightCheek, nose) / iod else 0.85
        val dEarWidth = if (leftEar != null && rightEar != null) dist(leftEar, rightEar) / (iod * yawScale) else 2.05
        val dEyeToMouth = if (mouthBottom != null) dist(eyeMid, mouthBottom) / (iod * pitchScale) else 1.25
        val faceAspect = boxWidth / boxHeight
        val iodToFaceWidth = iod / boxWidth
        val iodToFaceHeight = iod / boxHeight
        val noseSymmetry = abs(dLeftEyeNose - dRightEyeNose) / ((dLeftEyeNose + dRightEyeNose) / 2.0)
        val cheekSymmetry = abs(dLeftCheekNose - dRightCheekNose) / ((dLeftCheekNose + dRightCheekNose) / 2.0)

        // Contour descriptors for higher-precision 3D facial geometry
        val ovalPoints = face.getContour(FaceContour.FACE)?.points
        val jawWidthRatio = if (!ovalPoints.isNullOrEmpty() && ovalPoints.size >= 24) {
            val leftJaw = ovalPoints[11]
            val rightJaw = ovalPoints[25]
            dist(leftJaw, rightJaw) / (iod * yawScale)
        } else {
            1.65
        }
        val noseBridgeLen = face.getContour(FaceContour.NOSE_BRIDGE)?.points?.let { pts ->
            if (pts.size >= 2) dist(pts.first(), pts.last()) / (iod * pitchScale) else dEyeMidNose
        } ?: dEyeMidNose

        val rawVector = listOf(
            dLeftEyeNose,
            dRightEyeNose,
            dEyeMidNose,
            dNoseMouthBottom,
            dMouthWidth,
            dCheekWidth,
            dLeftCheekNose,
            dRightCheekNose,
            dEarWidth,
            dEyeToMouth,
            faceAspect,
            iodToFaceWidth,
            iodToFaceHeight,
            1.0 - noseSymmetry.coerceIn(0.0, 1.0),
            1.0 - cheekSymmetry.coerceIn(0.0, 1.0),
            jawWidthRatio,
            noseBridgeLen
        )

        val normalizedVector = normalizeUnitVector(rawVector)
        val template = FaceLandmarks3DTemplate(
            featureVector = normalizedVector,
            interOcularDistance = iod,
            headEulerX = face.headEulerAngleX,
            headEulerY = face.headEulerAngleY,
            headEulerZ = face.headEulerAngleZ,
            sampleCount = 1,
            enrolledAtMs = nowMs
        )

        val safeW = frameWidth.coerceAtLeast(1).toFloat()
        val safeH = frameHeight.coerceAtLeast(1).toFloat()
        val boxNorm = listOf(
            (box.left / safeW).coerceIn(0f, 1f),
            (box.top / safeH).coerceIn(0f, 1f),
            (box.right / safeW).coerceIn(0f, 1f),
            (box.bottom / safeH).coerceIn(0f, 1f)
        )
        val landmarksNorm = listOfNotNull(
            leftEye, rightEye, nose, mouthLeft, mouthRight, mouthBottom, leftCheek, rightCheek
        ).map { pt ->
            (pt.x / safeW).coerceIn(0f, 1f) to (pt.y / safeH).coerceIn(0f, 1f)
        }

        return FaceFrameAnalysis.ValidSample(
            template = template,
            boundingBoxNormalized = boxNorm,
            landmarkPointsNormalized = landmarksNorm,
            luma = luma
        )
    }

    fun averageTemplates(samples: List<FaceLandmarks3DTemplate>, nowMs: Long = System.currentTimeMillis()): FaceLandmarks3DTemplate {
        require(samples.isNotEmpty()) { "Cannot average empty face samples" }
        val dim = samples.first().featureVector.size
        val averaged = List(dim) { idx ->
            samples.mapNotNull { it.featureVector.getOrNull(idx) }.average()
        }
        return FaceLandmarks3DTemplate(
            featureVector = normalizeUnitVector(averaged),
            interOcularDistance = samples.map { it.interOcularDistance }.average(),
            headEulerX = samples.map { it.headEulerX }.average().toFloat(),
            headEulerY = samples.map { it.headEulerY }.average().toFloat(),
            headEulerZ = samples.map { it.headEulerZ }.average().toFloat(),
            sampleCount = samples.size,
            enrolledAtMs = nowMs
        )
    }

    fun matchFaceTemplates(
        enrolled: FaceLandmarks3DTemplate,
        candidate: FaceLandmarks3DTemplate
    ): FaceMatchResult {
        val v1 = enrolled.featureVector
        val v2 = candidate.featureVector
        val n = minOf(v1.size, v2.size)
        if (n == 0) {
            return FaceMatchResult(
                isMatch = false,
                cosineSimilarity = 0.0,
                euclideanDistance = 1.0,
                reasonArabic = "بيانات بصمة الوجه غير مكتملة"
            )
        }
        var dot = 0.0
        var n1 = 0.0
        var n2 = 0.0
        var sqDist = 0.0
        for (i in 0 until n) {
            val a = v1[i]
            val b = v2[i]
            dot += a * b
            n1 += a * a
            n2 += b * b
            val diff = a - b
            sqDist += diff * diff
        }
        val denom = sqrt(n1) * sqrt(n2)
        val cosine = if (denom > 1e-9) (dot / denom).coerceIn(-1.0, 1.0) else 0.0
        val distance = sqrt(sqDist)
        val matched = cosine >= MATCH_COSINE_THRESHOLD && distance <= MATCH_DISTANCE_THRESHOLD
        val reason = if (matched) {
            "تطابقت معالم الوجه ثلاثية الأبعاد بنسبة ${(cosine * 100).toInt()}%"
        } else {
            "لم تتطابق معالم الوجه مع المالك المسجل"
        }
        return FaceMatchResult(
            isMatch = matched,
            cosineSimilarity = cosine,
            euclideanDistance = distance,
            reasonArabic = reason
        )
    }

    private fun normalizeUnitVector(values: List<Double>): List<Double> {
        val norm = sqrt(values.sumOf { it * it })
        if (norm <= 1e-9) return values
        return values.map { it / norm }
    }

    private fun dist(a: PointF, b: PointF): Double =
        hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble())

    fun canUseSystemBiometrics(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        val status = manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        )
        return status == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun launchSystemBiometricPrompt(
        activity: FragmentActivity,
        title: String = "التحقق البيومتري — حصن رادار الإشارات",
        subtitle: String = "استخدم بصمة الوجه أو البصمة المسجلة في النظام",
        negativeButtonText: String = "الانتقال لبصمة الصوت",
        onAuthenticated: () -> Unit,
        onFallbackOrError: (String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onAuthenticated()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onFallbackOrError(errString.toString())
                }

                override fun onAuthenticationFailed() {
                    // System keeps dialog open until retries exhausted; ignore single scan miss
                }
            }
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText(negativeButtonText)
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK
            )
            .setConfirmationRequired(false)
            .build()
        prompt.authenticate(promptInfo)
    }
}
