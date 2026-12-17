package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.security.AuthChallengeStage
import com.example.security.DeviceBindingManager
import com.example.security.FaceBiometricEngine
import com.example.security.FortressVaultRepository
import com.example.security.IntegrityReport
import com.example.security.RootAndTamperDetector
import com.example.ui.components.CameraXFaceScannerView
import com.example.ui.theme.BearishContainer
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.CardDark
import com.example.ui.theme.EmeraldTeal
import com.example.ui.theme.EmeraldTealSoft
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NumericTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.FortressSecurityUiState
import com.example.ui.viewmodel.FortressSecurityViewModel
import java.util.Locale

@Composable
fun UnsafeDeviceBlockScreen(
    report: IntegrityReport,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .testTag("unsafe_device_block_screen"),
            shape = RoundedCornerShape(24.dp),
            color = BearishContainer,
            border = BorderStroke(1.5.dp, BearishRed)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GppBad,
                    contentDescription = "جهاز غير آمن",
                    tint = BearishRed,
                    modifier = Modifier.size(64.dp)
                )
                Text(
                    text = if (report.isDeviceMismatch) {
                        DeviceBindingManager.DEVICE_MISMATCH_MESSAGE
                    } else {
                        RootAndTamperDetector.UNSAFE_DEVICE_MESSAGE
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (report.isDeviceMismatch) {
                        "تم تفعيل حماية ربط الجهاز (Device Binding): هذا التطبيق مقيّد بالعمل على جهاز المالك المسجّل فقط ولا يعمل على أي جهاز آخر."
                    } else {
                        "تم تفعيل حماية الحصن: يُمنع تشغيل مساعد التداول على الأجهزة التي تحتوي على صلاحيات الروت (Root) أو التلاعب بالملف التنفيذي."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
                if (report.reasons.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, BearishRed.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            report.reasons.forEach { reason ->
                                Text(
                                    text = "• $reason",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BearishRed
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FirstTimeSecuritySetupDialog(
    hasFace: Boolean,
    hasVoice: Boolean,
    hasPassword: Boolean,
    onGoToSecuritySettings: () -> Unit,
    onDismissForNow: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismissForNow,
        containerColor = CardDark,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Security,
                contentDescription = null,
                tint = EmeraldTeal,
                modifier = Modifier.size(36.dp)
            )
        },
        title = {
            Text(
                text = "تفعيل نظام الأمان متعدد الطبقات",
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "هذه هي المرة الأولى لفتح التطبيق. لحماية حسابك ومفاتيحك، انتقل إلى الإعدادات وسجّل الطبقات الثلاث:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                SecurityCheckLine("1. بصمة الوجه ثلاثية الأبعاد (Face ID 3D)", hasFace)
                SecurityCheckLine("2. البصمة الصوتية + العبارة السرية (Voiceprint)", hasVoice)
                SecurityCheckLine("3. كلمة المرور الاحتياطية (AES-256 Keystore)", hasPassword)
            }
        },
        confirmButton = {
            Button(
                onClick = onGoToSecuritySettings,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("first_time_go_settings_button")
            ) {
                Text("الانتقال إلى الإعدادات", color = ObsidianBg, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismissForNow,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("لاحقاً", color = TextMuted)
            }
        }
    )
}

@Composable
private fun SecurityCheckLine(label: String, done: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = if (done) "✅" else "⏳",
            fontSize = 14.sp
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (done) BullishGreen else TextPrimary
        )
    }
}

@Composable
fun FortressLockScreen(
    uiState: FortressSecurityUiState,
    viewModel: FortressSecurityViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val canSystemBiometric = remember(context) { FaceBiometricEngine.canUseSystemBiometrics(context) }

    var showPassword by remember { mutableStateOf(false) }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.verifyVoiceprintNow()
        } else {
            viewModel.fallbackVoiceprintToPassword("تم رفض إذن الميكروفون — أدخل كلمة المرور الاحتياطية")
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Shield
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = CardDark,
                border = BorderStroke(
                    1.2.dp,
                    if (uiState.authStage == AuthChallengeStage.GHOST_LOCKED) BearishRed else EmeraldTeal
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = if (uiState.authStage == AuthChallengeStage.GHOST_LOCKED) {
                            Icons.Rounded.WarningAmber
                        } else {
                            Icons.Rounded.Shield
                        },
                        contentDescription = "حصن الأمان",
                        tint = if (uiState.authStage == AuthChallengeStage.GHOST_LOCKED) BearishRed else EmeraldTeal,
                        modifier = Modifier.size(42.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (uiState.authStage == AuthChallengeStage.GHOST_LOCKED) {
                            "الوضع الشبح نشط — حظر مؤقت"
                        } else {
                            "حصن رادار الإشارات — تحقق المالك"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = uiState.statusMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (uiState.isErrorStatus) BearishRed else TextSecondary,
                        textAlign = TextAlign.Center
                    )

                    // 4-Stage Stepper Indicator
                    if (uiState.authStage != AuthChallengeStage.GHOST_LOCKED) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StagePill(
                                label = "1. الوجه",
                                active = uiState.authStage == AuthChallengeStage.FACE_ID,
                                modifier = Modifier.weight(1f)
                            )
                            StagePill(
                                label = "2. الصوت",
                                active = uiState.authStage == AuthChallengeStage.VOICEPRINT,
                                modifier = Modifier.weight(1f)
                            )
                            StagePill(
                                label = "3. المرور",
                                active = uiState.authStage == AuthChallengeStage.PASSWORD,
                                modifier = Modifier.weight(1f)
                            )
                            StagePill(
                                label = "4. 2FA",
                                active = uiState.authStage == AuthChallengeStage.TELEGRAM_2FA,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            when (uiState.authStage) {
                AuthChallengeStage.FACE_ID -> {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = CardDark,
                        border = BorderStroke(1.2.dp, BorderSubtle)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.FaceRetouchingNatural,
                                    contentDescription = null,
                                    tint = EmeraldTeal
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "الطبقة 1: بصمة الوجه ثلاثية الأبعاد (CameraX)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            CameraXFaceScannerView(
                                onFaceFrame = viewModel::onCameraFaceFrame,
                                onCameraUnavailable = { err ->
                                    viewModel.fallbackFaceToVoiceprint(err)
                                }
                            )

                            if (uiState.vault.useSystemBiometricPrompt && canSystemBiometric && activity != null) {
                                Button(
                                    onClick = {
                                        FaceBiometricEngine.launchSystemBiometricPrompt(
                                            activity = activity,
                                            onAuthenticated = viewModel::onSystemBiometricSuccess,
                                            onFallbackOrError = {
                                                viewModel.fallbackFaceToVoiceprint("تم التحويل إلى بصمة الصوت")
                                            }
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("launch_system_biometric_button")
                                ) {
                                    Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = ObsidianBg)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("التحقق بـ Android Biometric API", color = ObsidianBg, fontWeight = FontWeight.Bold)
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    viewModel.fallbackFaceToVoiceprint("تم اختيار بصمة الصوت كبديل للوجه")
                                },
                                border = BorderStroke(1.dp, BorderSubtle),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("fallback_to_voiceprint_button")
                            ) {
                                Text("تعذر مسح الوجه؟ الانتقال إلى بصمة الصوت", color = TextPrimary)
                            }
                        }
                    }
                }

                AuthChallengeStage.VOICEPRINT -> {
                    val animLevel by animateFloatAsState(
                        targetValue = uiState.voiceLevel,
                        label = "voice_level"
                    )
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = CardDark,
                        border = BorderStroke(1.2.dp, GoldAccent.copy(alpha = 0.65f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = GoldAccent
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "الطبقة 2: البصمة الصوتية",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Text(
                                text = "تلميح العبارة السرية: ${uiState.vault.voiceprintTemplate?.secretPhraseHint ?: "---"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = GoldAccent
                            )

                            OutlinedTextField(
                                value = uiState.voiceConfirmPhraseInput,
                                onValueChange = viewModel::onVoiceConfirmPhraseChanged,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("voice_phrase_confirm_input"),
                                singleLine = true,
                                label = { Text("العبارة السرية (اختياري للتأكيد الإضافي)") },
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = GoldAccent,
                                    unfocusedBorderColor = BorderSubtle,
                                    focusedContainerColor = ObsidianBg,
                                    unfocusedContainerColor = ObsidianBg,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary
                                )
                            )

                            if (uiState.isRecordingVoice) {
                                LinearProgressIndicator(
                                    progress = { animLevel.coerceIn(0.08f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp),
                                    color = GoldAccent,
                                    trackColor = ObsidianBg
                                )
                            }

                            Button(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        viewModel.verifyVoiceprintNow()
                                    } else {
                                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                enabled = !uiState.isRecordingVoice,
                                colors = ButtonDefaults.buttonColors(containerColor = GoldAccent),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("verify_voiceprint_button")
                            ) {
                                Icon(Icons.Rounded.Mic, contentDescription = null, tint = ObsidianBg)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (uiState.isRecordingVoice) "جاري تسجيل البصمة الصوتية..." else "ابدأ التحقق الصوتي الآن",
                                    color = ObsidianBg,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            OutlinedButton(
                                onClick = { viewModel.fallbackVoiceprintToPassword() },
                                border = BorderStroke(1.dp, BorderSubtle),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("fallback_to_password_button")
                            ) {
                                Text("الانتقال إلى كلمة المرور الاحتياطية", color = TextPrimary)
                            }
                        }
                    }
                }

                AuthChallengeStage.PASSWORD -> {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = CardDark,
                        border = BorderStroke(1.2.dp, BorderSubtle)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = null,
                                    tint = EmeraldTeal
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "الطبقة 3: كلمة المرور الاحتياطية",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            val remaining = (FortressVaultRepository.MAX_PASSWORD_ATTEMPTS - uiState.vault.failedPasswordAttempts)
                                .coerceAtLeast(0)
                            Text(
                                text = "تحذير الوضع الشبح: إدخال كلمة مرور خاطئة 3 مرات سيقفل التطبيق لمدة ساعة ويرسل تنبيهاً فورياً عبر Telegram (المتبقي: $remaining).",
                                style = MaterialTheme.typography.labelSmall,
                                color = BearishRed
                            )

                            OutlinedTextField(
                                value = uiState.passwordInput,
                                onValueChange = viewModel::onPasswordInputChanged,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("lock_password_input"),
                                singleLine = true,
                                label = { Text("كلمة المرور") },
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
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = EmeraldTeal,
                                    unfocusedBorderColor = BorderSubtle,
                                    focusedContainerColor = ObsidianBg,
                                    unfocusedContainerColor = ObsidianBg,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary
                                )
                            )

                            Button(
                                onClick = viewModel::submitBackupPassword,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("submit_lock_password_button")
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = ObsidianBg)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("فتح التطبيق", color = ObsidianBg, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                AuthChallengeStage.TELEGRAM_2FA -> {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = CardDark,
                        border = BorderStroke(1.2.dp, EmeraldTeal.copy(alpha = 0.7f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Security,
                                    contentDescription = null,
                                    tint = EmeraldTeal
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "الطبقة 4: التحقق الثنائي عبر Telegram (2FA)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Text(
                                text = "أدخل الرمز السري المؤقت المكوّن من 6 أرقام المرسل إلى بوت Telegram الخاص بك (المحاولات المتبقية: ${uiState.twoFaAttemptsRemaining}).",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )

                            if (uiState.isSendingTwoFa) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = EmeraldTeal,
                                        strokeWidth = 2.dp
                                    )
                                    Text(
                                        text = "جاري إرسال رمز التحقق عبر Telegram...",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldTeal
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = uiState.twoFaCodeInput,
                                onValueChange = viewModel::onTwoFaCodeChanged,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("lock_2fa_input"),
                                singleLine = true,
                                label = { Text("رمز التحقق (6 أرقام)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = EmeraldTeal,
                                    unfocusedBorderColor = BorderSubtle,
                                    focusedContainerColor = ObsidianBg,
                                    unfocusedContainerColor = ObsidianBg,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary
                                )
                            )

                            Button(
                                onClick = viewModel::verifyTelegram2FaCode,
                                enabled = !uiState.isSendingTwoFa,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("submit_2fa_button")
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = ObsidianBg)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("تأكيد الرمز وفتح التطبيق", color = ObsidianBg, fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = viewModel::resendTelegram2FaCode,
                                enabled = !uiState.isSendingTwoFa,
                                border = BorderStroke(1.dp, BorderSubtle),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("resend_2fa_button")
                            ) {
                                Text("إعادة إرسال الرمز إلى Telegram", color = GoldAccent)
                            }
                        }
                    }
                }

                AuthChallengeStage.GHOST_LOCKED -> {
                    val totalSec = (uiState.ghostCountdownMs / 1000L).coerceAtLeast(0L)
                    val hh = totalSec / 3600L
                    val mm = (totalSec % 3600L) / 60L
                    val ss = totalSec % 60L
                    val formatted = String.format(Locale.US, "%02d:%02d:%02d", hh, mm, ss)

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = BearishContainer,
                        border = BorderStroke(1.5.dp, BearishRed)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp)
                                .testTag("ghost_mode_lock_card"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = FortressSecurityViewModel.GHOST_MODE_ALERT_MESSAGE,
                                style = MaterialTheme.typography.titleMedium,
                                color = BearishRed,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "تم إقفال الوصول بالكامل لمدة ساعة واحدة لحماية حساب التداول والبيانات المشفرة.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = formatted,
                                style = NumericTextStyle.copy(fontSize = 32.sp, fontWeight = FontWeight.ExtraBold),
                                color = GoldAccent
                            )
                            if (uiState.telegramIntruderAlertSent == true) {
                                Text(
                                    text = "✅ تم إرسال تنبيه الاختراق إلى Telegram الخاص بك.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BullishGreen
                                )
                            } else if (uiState.telegramIntruderAlertSent == false) {
                                Text(
                                    text = "ملاحظة: تعذر إرسال تنبيه Telegram (تأكد من ضبط Token و Chat ID في الإعدادات).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StagePill(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = if (active) EmeraldTealSoft else ObsidianSurface,
        border = BorderStroke(1.dp, if (active) EmeraldTeal else BorderSubtle)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) EmeraldTeal else TextMuted,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
        )
    }
}
