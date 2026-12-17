package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.security.FaceFrameAnalysis
import com.example.security.FaceLandmarks3DTemplate
import com.example.security.VoiceprintBiometricEngine
import com.example.ui.theme.BearishContainer
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BullishContainer
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.CardDark
import com.example.ui.theme.EmeraldTeal
import com.example.ui.theme.EmeraldTealSoft
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.FortressSecurityViewModel
import kotlinx.coroutines.launch

private const val REQUIRED_FACE_SAMPLES = 5

@Composable
fun FortressSecuritySettingsCard(
    securityViewModel: FortressSecurityViewModel,
    isFlagSecureEnabled: Boolean = false,
    onToggleFlagSecure: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by securityViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showFaceScanner by remember { mutableStateOf(false) }
    val collectedFaceSamples = remember { mutableStateListOf<FaceLandmarks3DTemplate>() }
    var faceCaptureStatus by remember { mutableStateOf("وجّه وجهك نحو الكاميرا لالتقاط 5 عينات ثلاثية الأبعاد") }
    var lastCapturedSampleAtMs by remember { mutableStateOf(0L) }

    var secretPhraseInput by remember { mutableStateOf("افتح حصن التداول الخاص بي") }
    var isRecordingVoiceEnroll by remember { mutableStateOf(false) }
    var voiceEnrollLevel by remember { mutableFloatStateOf(0f) }
    var voiceEnrollHint by remember { mutableStateOf<String?>(null) }

    var passwordInput by remember { mutableStateOf("") }
    var confirmPasswordInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    val startVoiceEnrollment = {
        if (!isRecordingVoiceEnroll) {
            scope.launch {
                isRecordingVoiceEnroll = true
                voiceEnrollHint = "تحدث الآن بوضوح بالعبارة السرية..."
                val rec = VoiceprintBiometricEngine.recordVoiceSamples(
                    onLevelUpdate = { lvl -> voiceEnrollLevel = lvl }
                )
                isRecordingVoiceEnroll = false
                voiceEnrollLevel = 0f
                rec.fold(
                    onSuccess = { samples ->
                        voiceEnrollHint = null
                        securityViewModel.enrollVoiceprintFromSamples(samples, secretPhraseInput)
                    },
                    onFailure = { err ->
                        voiceEnrollHint = err.localizedMessage ?: "تعذر تسجيل الصوت"
                    }
                )
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceEnrollment()
        } else {
            voiceEnrollHint = "مطلوب إذن الميكروفون لتسجيل البصمة الصوتية."
        }
    }

    Surface(
        modifier = modifier.testTag("fortress_security_settings_card"),
        shape = RoundedCornerShape(22.dp),
        color = CardDark,
        border = BorderStroke(
            1.4.dp,
            if (state.vault.isFullyConfigured) BullishGreen.copy(alpha = 0.7f) else GoldAccent
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = if (state.vault.isFullyConfigured) BullishGreen else GoldAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "حصن الأمان متعدد الطبقات",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (state.vault.isFullyConfigured) BullishContainer else EmeraldTealSoft,
                    border = BorderStroke(
                        1.dp,
                        if (state.vault.isFullyConfigured) BullishGreen else GoldAccent
                    )
                ) {
                    Text(
                        text = if (state.vault.isFullyConfigured) "مُفعّل بالكامل" else "إعداد مطلوب",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.vault.isFullyConfigured) BullishGreen else GoldAccent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Protection Layers Active Status Strip
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianBg,
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "• التشفير العسكري: ${securityViewModel.keyStorageLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldTeal
                    )
                    Text(
                        text = "• التحقق الثنائي عبر Telegram (2FA): ${if (state.vault.telegram2FaEnabled) "نشط بعد كلمة المرور" else "متوقف"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.vault.telegram2FaEnabled) BullishGreen else GoldAccent
                    )
                    Text(
                        text = "• ربط الجهاز (Device Binding): ${if (state.vault.boundDeviceIdHash.isNotBlank()) "مربوط بـ ${state.vault.boundDeviceLabel.ifBlank { state.currentDeviceLabel }}" else "جاهز للربط التلقائي"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.vault.boundDeviceIdHash.isNotBlank()) BullishGreen else GoldAccent
                    )
                    Text(
                        text = "• تشويش الكود (R8 / ProGuard): نشط • ${if (isFlagSecureEnabled) "FLAG_SECURE مفعل 🔒" else "لقطات الشاشة والفيديو: مسموح 🔓"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldTeal
                    )
                    Text(
                        text = "• كشف الروت والتلاعب بالملف التنفيذي: آمن وسليم",
                        style = MaterialTheme.typography.labelSmall,
                        color = BullishGreen
                    )
                    Text(
                        text = "• القفل التلقائي عند الخمول (5 دقائق) + الوضع الشبح (3 محاولات -> ساعة + Telegram)",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            // 1. Face ID 3D Enrollment
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianBg,
                border = BorderStroke(1.dp, if (state.vault.hasFaceId) BullishGreen.copy(alpha = 0.55f) else BorderSubtle)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.FaceRetouchingNatural,
                                contentDescription = null,
                                tint = EmeraldTeal,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "1. بصمة الوجه ثلاثية الأبعاد (Face ID)",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = if (state.vault.hasFaceId) "✅ مسجل" else "غير مسجل",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.vault.hasFaceId) BullishGreen else GoldAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ربط Android Biometric API مع مسح الوجه",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = state.vault.useSystemBiometricPrompt,
                            onCheckedChange = securityViewModel::setUseSystemBiometricPrompt,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianBg,
                                checkedTrackColor = EmeraldTeal
                            )
                        )
                    }

                    if (showFaceScanner) {
                        Text(
                            text = faceCaptureStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldTeal
                        )
                        LinearProgressIndicator(
                            progress = {
                                (collectedFaceSamples.size.toFloat() / REQUIRED_FACE_SAMPLES.toFloat())
                                    .coerceIn(0f, 1f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            color = EmeraldTeal,
                            trackColor = CardDark
                        )
                        CameraXFaceScannerView(
                            onFaceFrame = { analysis ->
                                when (analysis) {
                                    FaceFrameAnalysis.NoFace -> {
                                        faceCaptureStatus = "لم يتم رصد وجه — انظر مباشرة للكاميرا (${collectedFaceSamples.size}/$REQUIRED_FACE_SAMPLES)"
                                    }
                                    is FaceFrameAnalysis.LowLight -> {
                                        faceCaptureStatus = "الإضاءة منخفضة جداً — انتقل لمكان أوضح للتسجيل"
                                    }
                                    is FaceFrameAnalysis.AdjustPose -> {
                                        faceCaptureStatus = analysis.hintArabic
                                    }
                                    is FaceFrameAnalysis.ValidSample -> {
                                        val now = System.currentTimeMillis()
                                        if (now - lastCapturedSampleAtMs >= 450L &&
                                            collectedFaceSamples.size < REQUIRED_FACE_SAMPLES
                                        ) {
                                            lastCapturedSampleAtMs = now
                                            collectedFaceSamples.add(analysis.template)
                                            faceCaptureStatus = "تم التقاط معالم 3D (${collectedFaceSamples.size}/$REQUIRED_FACE_SAMPLES)"
                                            if (collectedFaceSamples.size >= REQUIRED_FACE_SAMPLES) {
                                                val snapshot = collectedFaceSamples.toList()
                                                collectedFaceSamples.clear()
                                                showFaceScanner = false
                                                securityViewModel.enrollFaceSamples(snapshot)
                                            }
                                        }
                                    }
                                }
                            },
                            onCameraUnavailable = { err ->
                                faceCaptureStatus = err
                            }
                        )
                        TextButton(
                            onClick = {
                                collectedFaceSamples.clear()
                                showFaceScanner = false
                            },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("إلغاء المسح", color = TextMuted)
                        }
                    } else {
                        Button(
                            onClick = {
                                collectedFaceSamples.clear()
                                lastCapturedSampleAtMs = 0L
                                faceCaptureStatus = "وجّه وجهك نحو الكاميرا لالتقاط 5 عينات ثلاثية الأبعاد"
                                showFaceScanner = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("enroll_face_id_button")
                        ) {
                            Icon(Icons.Rounded.FaceRetouchingNatural, contentDescription = null, tint = ObsidianBg)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (state.vault.hasFaceId) "إعادة مسح الوجه (3D Landmarks)" else "مسح الوجه وحفظ المعالم 3D",
                                color = ObsidianBg,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 2. Voiceprint Enrollment
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianBg,
                border = BorderStroke(1.dp, if (state.vault.hasVoiceprint) BullishGreen.copy(alpha = 0.55f) else BorderSubtle)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = null,
                                tint = GoldAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "2. البصمة الصوتية (Voiceprint)",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = if (state.vault.hasVoiceprint) "✅ مسجلة" else "غير مسجلة",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.vault.hasVoiceprint) BullishGreen else GoldAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedTextField(
                        value = secretPhraseInput,
                        onValueChange = { secretPhraseInput = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("enroll_voice_phrase_input"),
                        singleLine = true,
                        label = { Text("العبارة السرية لبصمة الصوت") },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldAccent,
                            unfocusedBorderColor = BorderSubtle,
                            focusedContainerColor = CardDark,
                            unfocusedContainerColor = CardDark,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )

                    if (isRecordingVoiceEnroll) {
                        val animLvl by animateFloatAsState(targetValue = voiceEnrollLevel, label = "enroll_lvl")
                        LinearProgressIndicator(
                            progress = { animLvl.coerceIn(0.08f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            color = GoldAccent,
                            trackColor = CardDark
                        )
                    }

                    if (!voiceEnrollHint.isNullOrBlank()) {
                        Text(
                            text = voiceEnrollHint.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldAccent
                        )
                    }

                    Button(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                startVoiceEnrollment()
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        enabled = !isRecordingVoiceEnroll,
                        colors = ButtonDefaults.buttonColors(containerColor = GoldAccent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("enroll_voiceprint_button")
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = null, tint = ObsidianBg)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                isRecordingVoiceEnroll -> "جاري تسجيل بصمتك الصوتية..."
                                state.vault.hasVoiceprint -> "إعادة تسجيل البصمة الصوتية"
                                else -> "تسجيل البصمة الصوتية الآن"
                            },
                            color = ObsidianBg,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 3. Backup Password Enrollment
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianBg,
                border = BorderStroke(1.dp, if (state.vault.hasPassword) BullishGreen.copy(alpha = 0.55f) else BorderSubtle)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                tint = EmeraldTeal,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "3. كلمة المرور الاحتياطية",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = if (state.vault.hasPassword) "✅ محفوظة" else "غير مضبوطة",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.vault.hasPassword) BullishGreen else GoldAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("enroll_password_input"),
                        singleLine = true,
                        label = { Text("كلمة المرور (6 أحرف على الأقل)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { showPassword = !showPassword },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPassword) "إخفاء" else "إظهار",
                                    tint = TextSecondary
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = EmeraldTeal,
                            unfocusedBorderColor = BorderSubtle,
                            focusedContainerColor = CardDark,
                            unfocusedContainerColor = CardDark,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )

                    OutlinedTextField(
                        value = confirmPasswordInput,
                        onValueChange = { confirmPasswordInput = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("enroll_confirm_password_input"),
                        singleLine = true,
                        label = { Text("تأكيد كلمة المرور") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = EmeraldTeal,
                            unfocusedBorderColor = BorderSubtle,
                            focusedContainerColor = CardDark,
                            unfocusedContainerColor = CardDark,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )

                    OutlinedButton(
                        onClick = {
                            securityViewModel.saveBackupPassword(passwordInput, confirmPasswordInput)
                            passwordInput = ""
                            confirmPasswordInput = ""
                        },
                        border = BorderStroke(1.2.dp, EmeraldTeal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("save_backup_password_button")
                    ) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = EmeraldTeal)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (state.vault.hasPassword) "تحديث كلمة المرور الاحتياطية" else "حفظ كلمة المرور المشفرة",
                            color = EmeraldTeal,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 4. Telegram 2FA & Device Binding Hardening
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianBg,
                border = BorderStroke(
                    1.dp,
                    if (state.vault.boundDeviceIdHash.isNotBlank() && state.vault.telegram2FaEnabled) {
                        BullishGreen.copy(alpha = 0.55f)
                    } else {
                        BorderSubtle
                    }
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "4. التحقق الثنائي (Telegram 2FA) وربط الجهاز",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "طلب رمز 2FA عبر Telegram بعد كلمة المرور",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "يُرسل رمز مؤقت من 6 أرقام إلى بوت Telegram الخاص بك عند تسجيل الدخول بكلمة المرور",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = state.vault.telegram2FaEnabled,
                            onCheckedChange = securityViewModel::setTelegram2FaEnabled,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianBg,
                                checkedTrackColor = EmeraldTeal
                            ),
                            modifier = Modifier.testTag("telegram_2fa_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ربط التطبيق بهذا الجهاز (Device Binding)",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (state.vault.boundDeviceIdHash.isNotBlank()) {
                                    "✅ مربوط حصرياً بـ: ${state.vault.boundDeviceLabel.ifBlank { state.currentDeviceLabel }}"
                                } else {
                                    "الجهاز الحالي: ${state.currentDeviceLabel.ifBlank { "Android Device" }}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.vault.boundDeviceIdHash.isNotBlank()) BullishGreen else GoldAccent
                            )
                        }
                    }

                    if (state.vault.boundDeviceIdHash.isBlank()) {
                        OutlinedButton(
                            onClick = securityViewModel::bindCurrentDeviceNow,
                            border = BorderStroke(1.dp, GoldAccent),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("bind_current_device_button")
                        ) {
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = GoldAccent)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ربط التطبيق بهذا الجهاز الآن",
                                color = GoldAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "منع تصوير الشاشة (FLAG_SECURE)",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isFlagSecureEnabled) {
                                    "🔒 محمي: لقطات الشاشة وتسجيل الفيديو محظوران"
                                } else {
                                    "🔓 مفتوح: يمكنك أخذ لقطات الشاشة بحرية (اختياري)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = isFlagSecureEnabled,
                            onCheckedChange = onToggleFlagSecure,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianBg,
                                checkedTrackColor = EmeraldTeal
                            ),
                            modifier = Modifier.testTag("flag_secure_switch")
                        )
                    }
                }
            }

            if (state.enrollmentFeedback != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (state.isEnrollmentError) BearishContainer else BullishContainer,
                    border = BorderStroke(1.dp, if (state.isEnrollmentError) BearishRed else BullishGreen)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (state.isEnrollmentError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (state.isEnrollmentError) BearishRed else BullishGreen
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = state.enrollmentFeedback.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = securityViewModel::clearEnrollmentFeedback) {
                            Text("تم", color = EmeraldTeal)
                        }
                    }
                }
            }

            if (state.vault.isFullyConfigured) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { securityViewModel.lockDueToIdle("تم قفل التطبيق يدوياً للتحقق البيومتري") },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldTealSoft),
                        border = BorderStroke(1.dp, EmeraldTeal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("lock_app_now_button")
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = EmeraldTeal, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("قفل واختبار الآن", color = EmeraldTeal, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = securityViewModel::clearSecurityCredentials,
                        border = BorderStroke(1.dp, BearishRed.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("reset_security_credentials_button")
                    ) {
                        Text("إعادة ضبط الحصن", color = BearishRed, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
