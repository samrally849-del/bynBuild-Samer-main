package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.ui.media.AgentAvatarRole
import com.example.ui.media.RobotAvatarProcessor
import com.example.ui.media.RobotStateGifSlot
import com.example.ui.theme.AnalystCyanBlue
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BullishContainer
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.CardDark
import com.example.ui.theme.EmeraldTeal
import com.example.ui.theme.EmeraldTealSoft
import com.example.ui.theme.ExecutorDeepBlue
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GuardianLightBlue
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.SettingsViewModel
import java.io.File

@Composable
fun AgentAvatarsSettingsCard(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val gifImageLoader = remember(context) { RobotAvatarProcessor.createGifImageLoader(context) }

    val analystPath by viewModel.analystAvatarPath.collectAsStateWithLifecycle()
    val executorPath by viewModel.executorAvatarPath.collectAsStateWithLifecycle()
    val guardianPath by viewModel.guardianAvatarPath.collectAsStateWithLifecycle()

    val stateIdlePath by viewModel.stateIdleGifPath.collectAsStateWithLifecycle()
    val stateTypingPath by viewModel.stateTypingGifPath.collectAsStateWithLifecycle()
    val stateSpeakingPath by viewModel.stateSpeakingGifPath.collectAsStateWithLifecycle()
    val stateHappyPath by viewModel.stateHappyGifPath.collectAsStateWithLifecycle()
    val stateAngryPath by viewModel.stateAngryGifPath.collectAsStateWithLifecycle()

    val uploadingRole by viewModel.uploadingAvatarRole.collectAsStateWithLifecycle()
    val uploadingStateSlot by viewModel.uploadingStateSlot.collectAsStateWithLifecycle()
    val avatarFeedback by viewModel.avatarFeedback.collectAsStateWithLifecycle()

    var pendingRoleForPicker by remember { mutableStateOf<AgentAvatarRole?>(null) }
    var pendingStateSlotForPicker by remember { mutableStateOf<RobotStateGifSlot?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val targetRole = pendingRoleForPicker
        val targetSlot = pendingStateSlotForPicker
        pendingRoleForPicker = null
        pendingStateSlotForPicker = null
        if (uri != null) {
            if (targetRole != null) {
                viewModel.uploadAgentAvatar(context, targetRole, uri)
            } else if (targetSlot != null) {
                viewModel.uploadStateGif(context, targetSlot, uri)
            }
        }
    }

    val slots = listOf(
        Triple(AgentAvatarRole.ANALYST, AnalystCyanBlue, R.drawable.robot_analyst_default to analystPath),
        Triple(AgentAvatarRole.EXECUTOR, ExecutorDeepBlue, R.drawable.robot_executor_default to executorPath),
        Triple(AgentAvatarRole.GUARDIAN, GuardianLightBlue, R.drawable.robot_guardian_default to guardianPath)
    )

    val stateGifEntries = listOf(
        Triple(RobotStateGifSlot.IDLE, AnalystCyanBlue, R.drawable.robot_analyst_default to stateIdlePath),
        Triple(RobotStateGifSlot.TYPING, GoldAccent, R.drawable.robot_typing_default to stateTypingPath),
        Triple(RobotStateGifSlot.SPEAKING, EmeraldTeal, R.drawable.robot_guardian_default to stateSpeakingPath),
        Triple(RobotStateGifSlot.HAPPY, BullishGreen, R.drawable.robot_guardian_default to stateHappyPath),
        Triple(RobotStateGifSlot.ANGRY, BearishRed, R.drawable.robot_executor_default to stateAngryPath)
    )

    Surface(
        modifier = modifier.testTag("agent_avatars_settings_card"),
        shape = RoundedCornerShape(22.dp),
        color = CardDark,
        border = BorderStroke(1.2.dp, EmeraldTeal.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.SmartToy,
                    contentDescription = null,
                    tint = EmeraldTeal,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "صور وملفات GIF الروبوتات في غرفة الوكلاء",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "ارفع صور GIF متحركة أو PNG/JPG؛ تُحفظ حركات GIF كما هي وتُقص خلفيات الصور تلقائياً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            slots.forEach { (role, accentColor, mediaPair) ->
                val (defaultRes, customPath) = mediaPair
                val customFile = remember(customPath) {
                    customPath.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
                }
                MediaUploadSlotRow(
                    title = role.titleArabic,
                    subtitle = if (customFile != null) {
                        if (customFile.extension.equals("gif", ignoreCase = true)) "GIF متحرك مخصص" else "صورة مخصصة شفافة"
                    } else {
                        role.subtitleArabic
                    },
                    accentColor = accentColor,
                    defaultDrawableRes = defaultRes,
                    customFile = customFile,
                    isUploading = uploadingRole == role,
                    gifImageLoader = gifImageLoader,
                    uploadButtonTag = "upload_avatar_button_${role.storageKey}",
                    resetButtonTag = "reset_avatar_button_${role.storageKey}",
                    onPickMedia = {
                        pendingStateSlotForPicker = null
                        pendingRoleForPicker = role
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onReset = { viewModel.resetAgentAvatar(role) }
                )
            }

            HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(vertical = 4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Animation,
                    contentDescription = null,
                    tint = GoldAccent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ملفات GIF حسب حالة الروبوت (5 حالات)",
                        style = MaterialTheme.typography.titleSmall,
                        color = GoldAccent,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "يتبدّل الروبوت تلقائياً بين الجلوس، الكتابة على اللابتوب، التلويح بالكلام، الاحتفال، والغضب.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            stateGifEntries.forEach { (slot, accentColor, mediaPair) ->
                val (defaultRes, customPath) = mediaPair
                val customFile = remember(customPath) {
                    customPath.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
                }
                MediaUploadSlotRow(
                    title = slot.titleArabic,
                    subtitle = if (customFile != null) {
                        if (customFile.extension.equals("gif", ignoreCase = true)) "GIF متحرك مرفوع ✅" else "صورة مرفوعة ✅"
                    } else {
                        slot.subtitleArabic
                    },
                    accentColor = accentColor,
                    defaultDrawableRes = defaultRes,
                    customFile = customFile,
                    isUploading = uploadingStateSlot == slot,
                    gifImageLoader = gifImageLoader,
                    uploadButtonTag = "upload_state_gif_${slot.storageKey}",
                    resetButtonTag = "reset_state_gif_${slot.storageKey}",
                    onPickMedia = {
                        pendingRoleForPicker = null
                        pendingStateSlotForPicker = slot
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onReset = { viewModel.resetStateGif(slot) }
                )
            }

            if (avatarFeedback != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BullishContainer,
                    border = BorderStroke(1.dp, BullishGreen)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixHigh,
                            contentDescription = null,
                            tint = BullishGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = avatarFeedback.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = viewModel::clearAvatarFeedback) {
                            Text("تم", color = EmeraldTeal)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaUploadSlotRow(
    title: String,
    subtitle: String,
    accentColor: Color,
    defaultDrawableRes: Int,
    customFile: File?,
    isUploading: Boolean,
    gifImageLoader: coil.ImageLoader,
    uploadButtonTag: String,
    resetButtonTag: String,
    onPickMedia: () -> Unit,
    onReset: () -> Unit
) {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianBg,
        border = BorderStroke(1.dp, if (customFile != null) accentColor.copy(alpha = 0.7f) else BorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CardDark,
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    if (isUploading) {
                        CircularProgressIndicator(
                            color = accentColor,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(26.dp)
                        )
                    } else if (customFile != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(customFile)
                                .crossfade(true)
                                .build(),
                            imageLoader = gifImageLoader,
                            contentDescription = title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(4.dp)
                        )
                    } else {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(defaultDrawableRes)
                                .build(),
                            imageLoader = gifImageLoader,
                            contentDescription = title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(4.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = accentColor,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onPickMedia,
                        enabled = !isUploading,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldTealSoft),
                        border = BorderStroke(1.dp, accentColor),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag(uploadButtonTag)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (customFile != null) "تغيير" else "رفع GIF/صورة",
                            color = accentColor,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (customFile != null) {
                        OutlinedButton(
                            onClick = onReset,
                            border = BorderStroke(1.dp, BorderSubtle),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(resetButtonTag)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = "استعادة الافتراضي",
                                tint = TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
