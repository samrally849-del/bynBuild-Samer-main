package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.security.FaceBiometricEngine
import com.example.security.FaceFrameAnalysis
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.EmeraldTeal
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.util.concurrent.Executors

@OptIn(ExperimentalGetImage::class)
@Composable
fun CameraXFaceScannerView(
    onFaceFrame: (FaceFrameAnalysis) -> Unit,
    onCameraUnavailable: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var overlaySample by remember { mutableStateOf<FaceFrameAnalysis.ValidSample?>(null) }
    var isLowLight by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            onCameraUnavailable("تم رفض إذن الكاميرا — الانتقال للتحقق البديل")
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
    val faceDetector = remember {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .setMinFaceSize(0.22f)
            .enableTracking()
            .build()
        FaceDetection.getClient(options)
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { faceDetector.close() }
            runCatching { analyzerExecutor.shutdown() }
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(250.dp)
            .clip(RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = ObsidianBg,
        border = BorderStroke(
            width = 1.5.dp,
            color = when {
                isLowLight -> BearishRed
                overlaySample != null -> BullishGreen
                else -> BorderGlow
            }
        )
    ) {
        if (!hasCameraPermission) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = "إذن الكاميرا",
                    tint = GoldAccent,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "مطلوب إذن الكاميرا الأمامية لمسح المعالم ثلاثية الأبعاد للوجه.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("grant_camera_permission_button")
                ) {
                    Text("منح إذن الكاميرا", color = ObsidianBg, fontWeight = FontWeight.Bold)
                }
            }
        } else {
            val previewView = remember(context) {
                PreviewView(context).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
            }

            DisposableEffect(lifecycleOwner, hasCameraPermission) {
                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                var boundProvider: ProcessCameraProvider? = null
                val mainExecutor = ContextCompat.getMainExecutor(context)

                cameraProviderFuture.addListener(
                    {
                        runCatching {
                            val provider = cameraProviderFuture.get()
                            boundProvider = provider
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            val analysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()

                            analysis.setAnalyzer(analyzerExecutor) { imageProxy ->
                                val mediaImage = imageProxy.image
                                if (mediaImage == null) {
                                    imageProxy.close()
                                    return@setAnalyzer
                                }
                                val luma = FaceBiometricEngine.computeAverageLuma(imageProxy)
                                val rotation = imageProxy.imageInfo.rotationDegrees
                                val rotatedW = if (rotation == 90 || rotation == 270) imageProxy.height else imageProxy.width
                                val rotatedH = if (rotation == 90 || rotation == 270) imageProxy.width else imageProxy.height
                                val inputImage = InputImage.fromMediaImage(mediaImage, rotation)

                                faceDetector.process(inputImage)
                                    .addOnSuccessListener(mainExecutor) { faces ->
                                        val primaryFace = faces.maxByOrNull {
                                            it.boundingBox.width() * it.boundingBox.height()
                                        }
                                        val result = if (primaryFace == null) {
                                            if (luma < FaceBiometricEngine.MIN_SAFE_LUMA) {
                                                FaceFrameAnalysis.LowLight(luma)
                                            } else {
                                                FaceFrameAnalysis.NoFace
                                            }
                                        } else {
                                            FaceBiometricEngine.analyzeMlKitFace(
                                                face = primaryFace,
                                                frameWidth = rotatedW,
                                                frameHeight = rotatedH,
                                                luma = luma
                                            )
                                        }
                                        isLowLight = result is FaceFrameAnalysis.LowLight
                                        overlaySample = result as? FaceFrameAnalysis.ValidSample
                                        onFaceFrame(result)
                                    }
                                    .addOnFailureListener(mainExecutor) {
                                        onFaceFrame(FaceFrameAnalysis.NoFace)
                                    }
                                    .addOnCompleteListener {
                                        imageProxy.close()
                                    }
                            }

                            val selector = when {
                                provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) ->
                                    CameraSelector.DEFAULT_FRONT_CAMERA
                                provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) ->
                                    CameraSelector.DEFAULT_BACK_CAMERA
                                else -> throw IllegalStateException("لا توجد كاميرا متاحة على الجهاز")
                            }

                            provider.unbindAll()
                            provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                        }.onFailure { err ->
                            onCameraUnavailable(err.localizedMessage ?: "الكاميرا غير متاحة")
                        }
                    },
                    mainExecutor
                )

                onDispose {
                    runCatching { boundProvider?.unbindAll() }
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )

                // 3D Landmark & Frame Mesh Overlay
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val sample = overlaySample
                    val w = size.width
                    val h = size.height

                    // Target guide reticle
                    val reticleSize = minOf(w, h) * 0.64f
                    val rx = (w - reticleSize) / 2f
                    val ry = (h - reticleSize) / 2f
                    drawOval(
                        color = if (sample != null) BullishGreen.copy(alpha = 0.65f) else BorderSubtle,
                        topLeft = Offset(rx, ry),
                        size = Size(reticleSize, reticleSize * 1.12f),
                        style = Stroke(width = 3f)
                    )

                    if (sample != null) {
                        val pts = sample.landmarkPointsNormalized.map { (nx, ny) ->
                            // Mirror X for front camera display consistency
                            Offset((1f - nx) * w, ny * h)
                        }
                        for (i in pts.indices) {
                            for (j in i + 1 until pts.size) {
                                drawLine(
                                    color = EmeraldTeal.copy(alpha = 0.45f),
                                    start = pts[i],
                                    end = pts[j],
                                    strokeWidth = 2f
                                )
                            }
                        }
                        pts.forEach { p ->
                            drawCircle(
                                color = GoldAccent,
                                radius = 6f,
                                center = p
                            )
                        }
                    }
                }

                // Bottom HUD badge
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(10.dp)
                        .background(ObsidianBg.copy(alpha = 0.78f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = when {
                            isLowLight -> "إضاءة منخفضة — جاري التحويل لبصمة الصوت"
                            overlaySample != null -> "تم التقاط 3D Landmarks • وجه متطابق"
                            else -> "CameraX 3D Face Mesh"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
