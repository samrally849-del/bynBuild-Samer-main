package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.background.BeastNotificationHelper
import com.example.ui.theme.BearishContainer
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BullishContainer
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.CardDark
import com.example.ui.theme.EmeraldTeal
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.viewmodel.ActionFeedbackState
import com.example.ui.viewmodel.SettingsViewModel

@Composable
fun BackgroundSentinelSettingsCard(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bgMonitor by viewModel.backgroundMonitorEnabled.collectAsStateWithLifecycle()
    val pushEnabled by viewModel.pushNotificationsEnabled.collectAsStateWithLifecycle()
    val bgTelegram by viewModel.backgroundTelegramAlertsEnabled.collectAsStateWithLifecycle()
    val sentinel24x7 by viewModel.sentinel24x7ServiceEnabled.collectAsStateWithLifecycle()
    val testStatus by viewModel.backgroundTestStatus.collectAsStateWithLifecycle()

    var hasNotifPermission by remember {
        mutableStateOf(BeastNotificationHelper.hasNotificationPermission(context))
    }
    var pendingActionAfterPermission by remember { mutableStateOf<(() -> Unit)?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (granted) {
            pendingActionAfterPermission?.invoke()
        }
        pendingActionAfterPermission = null
    }

    fun ensureNotificationPermissionThen(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !BeastNotificationHelper.hasNotificationPermission(context)
        ) {
            pendingActionAfterPermission = action
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            hasNotifPermission = true
            action()
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = CardDark,
        border = BorderStroke(1.2.dp, if (sentinel24x7) EmeraldTeal else BorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = EmeraldTeal,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "المراقب الليلي 24/7 وإشعارات الهاتف",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "إشعارات شاشة القفل + تنبيهات تيليجرام الفورية حتى عند إغلاق التطبيق",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }

            if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = GoldAccent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, GoldAccent)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "اسمح بالإشعارات لتظهر على شاشة القفل.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            },
                            border = BorderStroke(1.dp, GoldAccent),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("request_notifications_permission_button")
                        ) {
                            Text("تفعيل", color = GoldAccent, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            SentinelToggleRow(
                icon = Icons.Rounded.Radar,
                title = "المراقبة التلقائية بالخلفية",
                subtitle = "فحص دوري بالخلفية عبر WorkManager حتى لو أُغلق التطبيق",
                checked = bgMonitor,
                onCheckedChange = viewModel::onBackgroundMonitorChanged,
                testTag = "bg_monitor_switch"
            )

            SentinelToggleRow(
                icon = Icons.Rounded.NotificationsNone,
                title = "إشعارات شاشة القفل (Push)",
                subtitle = "عرض «إشارة جديدة على الذهب» و«حوت اشترى الآن» على الهاتف",
                checked = pushEnabled,
                onCheckedChange = { enabled ->
                    if (enabled) {
                        ensureNotificationPermissionThen { viewModel.onPushNotificationsChanged(true) }
                    } else {
                        viewModel.onPushNotificationsChanged(false)
                    }
                },
                testTag = "push_notifications_switch"
            )

            SentinelToggleRow(
                icon = Icons.Rounded.Send,
                title = "تنبيهات تيليجرام في الخلفية",
                subtitle = "إرسال رسالة لبوت تيليجرام فور رصد إشارة أو حوت",
                checked = bgTelegram,
                onCheckedChange = viewModel::onBackgroundTelegramAlertsChanged,
                testTag = "bg_telegram_switch"
            )

            SentinelToggleRow(
                icon = Icons.Rounded.Shield,
                title = "حارس 24/7 الفوري (كل 60 ثانية)",
                subtitle = "خدمة مراقبة حية مستمرة تبقى نشطة عند قفل الشاشة",
                checked = sentinel24x7,
                onCheckedChange = { enabled ->
                    if (enabled) {
                        ensureNotificationPermissionThen {
                            viewModel.onSentinel24x7ServiceChanged(context, true)
                        }
                    } else {
                        viewModel.onSentinel24x7ServiceChanged(context, false)
                    }
                },
                testTag = "sentinel_24x7_switch"
            )

            Spacer(modifier = Modifier.height(2.dp))

            Button(
                onClick = {
                    ensureNotificationPermissionThen {
                        viewModel.sendInstantTestAlert(context)
                    }
                },
                enabled = testStatus !is ActionFeedbackState.Loading,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("test_push_and_telegram_button")
            ) {
                if (testStatus is ActionFeedbackState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = ObsidianBg
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = "تجربة إشعار الهاتف + تيليجرام الآن",
                    color = ObsidianBg,
                    fontWeight = FontWeight.Bold
                )
            }

            when (val status = testStatus) {
                is ActionFeedbackState.Success -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BullishContainer,
                        border = BorderStroke(1.dp, BullishGreen)
                    ) {
                        Text(
                            text = status.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = BullishGreen,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp)
                        )
                    }
                }
                is ActionFeedbackState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BearishContainer,
                        border = BorderStroke(1.dp, BearishRed)
                    ) {
                        Text(
                            text = status.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp)
                        )
                    }
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun SentinelToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianBg,
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (checked) EmeraldTeal else TextMuted,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ObsidianBg,
                    checkedTrackColor = EmeraldTeal
                ),
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}
