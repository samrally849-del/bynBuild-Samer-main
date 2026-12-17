package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.style.TextAlign
import com.example.model.AdvancedNewsImpact
import com.example.model.Candle
import com.example.model.CurrencyStrengthDashboard
import com.example.model.CurrencyStrengthItem
import com.example.model.NewsImpact
import com.example.model.NewsShieldState
import com.example.model.NewsShieldStatus
import com.example.model.SmartPairOpportunity
import com.example.model.TradingSessionInfo
import com.example.ui.theme.BearishContainer
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BullishContainer
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.CardDark
import com.example.ui.theme.CardElevated
import com.example.ui.theme.EmeraldTeal
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NeutralAmber
import com.example.ui.theme.NeutralContainer
import com.example.ui.theme.NumericTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.CurrencyStrengthState
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

@Composable
fun NewsShieldBanner(
    state: NewsShieldState,
    onOpenNewsModal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (bgColor, borderColor, accentColor, icon) = when (state.status) {
        NewsShieldStatus.SAFE -> Quad(
            CardDark,
            BullishGreen.copy(alpha = 0.8f),
            BullishGreen,
            Icons.Rounded.VerifiedUser
        )
        NewsShieldStatus.WARNING_UPCOMING -> Quad(
            CardDark,
            NeutralAmber.copy(alpha = 0.85f),
            NeutralAmber,
            Icons.Rounded.WarningAmber
        )
        NewsShieldStatus.LOCKED_IMMINENT -> Quad(
            BearishContainer,
            BearishRed,
            BearishRed,
            Icons.Rounded.Shield
        )
        NewsShieldStatus.UNAVAILABLE -> Quad(
            CardDark,
            BorderSubtle,
            TextSecondary,
            Icons.Rounded.Public
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("news_shield_banner"),
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(1.2.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accentColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
                    ) {
                        Box(
                            modifier = Modifier.size(38.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = state.headlineArabic,
                                tint = accentColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = state.headlineArabic,
                            style = MaterialTheme.typography.titleSmall,
                            color = accentColor,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = state.detailArabic,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onOpenNewsModal,
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .testTag("open_news_filter_button")
                ) {
                    Text(
                        text = "فتح فلتر الأخبار",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldTeal,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun ManualSyncModalDialog(
    currentPriceHint: String,
    onDismiss: () -> Unit,
    onConfirmSync: (String) -> Unit
) {
    var inputText by remember { mutableStateOf(currentPriceHint) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = CardDark,
            border = BorderStroke(1.3.dp, EmeraldTeal.copy(alpha = 0.65f))
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "مزامنة السعر يدوياً",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "إغلاق",
                            tint = TextSecondary
                        )
                    }
                }
                Text(
                    text = "اكتب السعر الحقيقي من وسيطك لتثبيت الإشارة القادمة عليه.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "السعر الحالي",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_sync_modal_input"),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    placeholder = { Text("مثال 3874.06") },
                    textStyle = NumericTextStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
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
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        border = BorderStroke(1.2.dp, BorderSubtle),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(0.4f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("إلغاء", color = TextSecondary)
                    }
                    Button(
                        onClick = { onConfirmSync(inputText) },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(0.6f)
                            .heightIn(min = 48.dp)
                            .testTag("manual_sync_modal_confirm")
                    ) {
                        Text(
                            text = "تثبيت وتوليد",
                            color = ObsidianBg,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EconomicCalendarDialog(
    newsState: NewsShieldState,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 560.dp),
            shape = RoundedCornerShape(22.dp),
            color = CardDark,
            border = BorderStroke(1.3.dp, EmeraldTeal.copy(alpha = 0.6f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "المفكرة الاقتصادية المباشرة",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Row {
                        IconButton(onClick = onRefresh, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "تحديث", tint = EmeraldTeal)
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = TextSecondary)
                        }
                    }
                }
                Text(
                    text = newsState.detailArabic,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (newsState.upcomingEvents.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "لا توجد أحداث اقتصادية قادمة متاحة حالياً.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(newsState.upcomingEvents) { ev ->
                            val impactColor = when (ev.impact) {
                                NewsImpact.HIGH -> BearishRed
                                NewsImpact.MEDIUM -> NeutralAmber
                                NewsImpact.LOW -> BullishGreen
                            }
                            val impactArabic = when (ev.impact) {
                                NewsImpact.HIGH -> "قوي"
                                NewsImpact.MEDIUM -> "متوسط"
                                NewsImpact.LOW -> "منخفض"
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ObsidianBg,
                                border = BorderStroke(1.dp, BorderSubtle)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = CardElevated
                                            ) {
                                                Text(
                                                    text = ev.currency,
                                                    style = NumericTextStyle.copy(
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = GoldAccent,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = ev.timeLabel,
                                                style = NumericTextStyle.copy(fontSize = 12.sp),
                                                color = TextSecondary
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = impactColor.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = "تأثير $impactArabic",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = impactColor,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = ev.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "المتوقع: ${ev.forecast}   •   السابق: ${ev.previous}",
                                        style = NumericTextStyle.copy(fontSize = 12.sp),
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CurrencyStrengthDialog(
    state: CurrencyStrengthState,
    onRefresh: () -> Unit,
    onSelectPair: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 640.dp),
            shape = RoundedCornerShape(22.dp),
            color = CardDark,
            border = BorderStroke(1.3.dp, EmeraldTeal.copy(alpha = 0.6f))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "قوة العملات والأزواج الذكية",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "ترتيب 8 عملات رئيسية + تدفق القوة 48 ساعة",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Row {
                        IconButton(onClick = onRefresh, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "تحديث", tint = EmeraldTeal)
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = TextSecondary)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        CurrencyStrengthAndFlowContent(
                            state = state,
                            onRefresh = onRefresh,
                            onSelectPair = { sym ->
                                onSelectPair(sym)
                                onDismiss()
                            }
                        )
                    }
                }
            }
        }
    }
}

private val currencyFlowPalette = mapOf(
    "JPY" to Color(0xFFFF5E73),
    "CHF" to Color(0xFFE2E8F0),
    "CAD" to Color(0xFFFF9248),
    "USD" to Color(0xFF38BDF8),
    "GBP" to Color(0xFFC084FC),
    "EUR" to Color(0xFF60A5FA),
    "NZD" to Color(0xFF1CF0A3),
    "AUD" to Color(0xFFFACC15)
)

@Composable
fun AdvancedNewsImpactCard(
    newsState: NewsShieldState,
    onRefresh: () -> Unit,
    onOpenCalendar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val impact = newsState.advancedImpact
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("advanced_news_impact_card"),
        shape = RoundedCornerShape(20.dp),
        color = CardDark,
        border = BorderStroke(1.2.dp, BorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.BarChart,
                        contentDescription = null,
                        tint = GoldAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "تأثير الأخبار المتقدم",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "الحركة المتوقعة وسجل ردود الفعل",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onRefresh, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "تحديث", tint = EmeraldTeal)
                    }
                    TextButton(onClick = onOpenCalendar) {
                        Text("المفكرة", color = EmeraldTeal, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Upcoming Featured News Event Box
            val featured = impact?.featuredEvent
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianBg,
                border = BorderStroke(
                    1.dp,
                    when (featured?.impact) {
                        NewsImpact.HIGH -> BearishRed.copy(alpha = 0.65f)
                        NewsImpact.MEDIUM -> NeutralAmber.copy(alpha = 0.65f)
                        else -> BorderSubtle
                    }
                )
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    if (featured != null) {
                        val badgeColor = when (featured.impact) {
                            NewsImpact.HIGH -> BearishRed
                            NewsImpact.MEDIUM -> NeutralAmber
                            NewsImpact.LOW -> BullishGreen
                        }
                        val impactLabel = when (featured.impact) {
                            NewsImpact.HIGH -> "تأثير قوي"
                            NewsImpact.MEDIUM -> "تأثير متوسط"
                            NewsImpact.LOW -> "تأثير منخفض"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = CardElevated
                                ) {
                                    Text(
                                        text = featured.currency,
                                        style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                        color = GoldAccent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = featured.timeLabel,
                                    style = NumericTextStyle.copy(fontSize = 12.sp),
                                    color = TextSecondary
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = badgeColor.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = impactLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeColor,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = featured.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "المتوقع: ${featured.forecast}   •   السابق: ${featured.previous}",
                            style = NumericTextStyle.copy(fontSize = 12.sp),
                            color = TextMuted
                        )
                    } else {
                        Text(
                            text = newsState.detailArabic,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            // Expected Move per Key Pair
            if (impact != null && impact.expectedMoves.isNotEmpty()) {
                Text(
                    text = "الحركة المتوقعة للأزواج (مبنية على ATR الفعلي)",
                    style = MaterialTheme.typography.labelLarge,
                    color = EmeraldTeal,
                    fontWeight = FontWeight.Bold
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    impact.expectedMoves.forEach { move ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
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
                                Text(
                                    text = move.symbol,
                                    style = NumericTextStyle.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                                    color = GoldAccent
                                )
                                Text(
                                    text = "${move.minMoveText} - ${move.maxMoveText}",
                                    style = NumericTextStyle.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Interactive Reaction History Bar Chart (Green Up / Red Down)
            if (impact != null && impact.reactionHistory.isNotEmpty()) {
                var selectedReactionIndex by remember(impact.reactionHistory) { mutableStateOf<Int?>(null) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "سجل ردود الفعل السعرية (المس عموداً للتفاصيل)",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary
                    )
                }
                val selectedBar = selectedReactionIndex
                    ?.takeIf { it in impact.reactionHistory.indices }
                    ?.let { impact.reactionHistory[it] }
                if (selectedBar != null) {
                    val dirColor = if (selectedBar.isPositive) BullishGreen else BearishRed
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "التوقيت: ${selectedBar.label}",
                                style = NumericTextStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                color = GoldAccent
                            )
                            Text(
                                text = "${if (selectedBar.isPositive) "صعود" else "هبوط"}: ${selectedBar.formattedValue}",
                                style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                color = dirColor
                            )
                        }
                    }
                }
                val maxMag = max(impact.reactionHistory.maxOfOrNull { it.moveMagnitude } ?: 1.0, 1e-6)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, BorderSubtle)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(112.dp)
                                .pointerInput(impact.reactionHistory.size) {
                                    detectTapGestures { offset ->
                                        val count = impact.reactionHistory.size.coerceAtLeast(1)
                                        val idx = ((offset.x / size.width) * count)
                                            .toInt()
                                            .coerceIn(0, count - 1)
                                        selectedReactionIndex = if (selectedReactionIndex == idx) null else idx
                                    }
                                }
                        ) {
                            val midY = size.height / 2f
                            drawLine(
                                color = BorderSubtle,
                                start = Offset(0f, midY),
                                end = Offset(size.width, midY),
                                strokeWidth = 1.2.dp.toPx()
                            )
                            val count = impact.reactionHistory.size
                            val slotW = size.width / count.toFloat()
                            val barW = slotW * 0.56f
                            val maxHalfH = (size.height / 2f) - 6.dp.toPx()
                            impact.reactionHistory.forEachIndexed { idx, bar ->
                                val ratio = (bar.moveMagnitude / maxMag).toFloat().coerceIn(0.15f, 1f)
                                val bh = maxHalfH * ratio
                                val x = idx * slotW + (slotW - barW) / 2f
                                val topY = if (bar.isPositive) midY - bh else midY
                                val barColor = if (bar.isPositive) BullishGreen else BearishRed
                                val isSel = selectedReactionIndex == idx
                                if (isSel) {
                                    drawLine(
                                        color = GoldAccent.copy(alpha = 0.65f),
                                        start = Offset(x + barW / 2f, 0f),
                                        end = Offset(x + barW / 2f, size.height),
                                        strokeWidth = 1.2.dp.toPx()
                                    )
                                }
                                drawRect(
                                    color = barColor,
                                    topLeft = Offset(x, topY),
                                    size = Size(barW, bh)
                                )
                                if (isSel) {
                                    drawRect(
                                        color = GoldAccent,
                                        topLeft = Offset(x, topY),
                                        size = Size(barW, bh),
                                        style = Stroke(width = 1.8.dp.toPx())
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            impact.reactionHistory.forEachIndexed { idx, bar ->
                                val isSel = selectedReactionIndex == idx
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            selectedReactionIndex = if (isSel) null else idx
                                        }
                                        .padding(vertical = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = bar.formattedValue,
                                        style = NumericTextStyle.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                                        color = if (bar.isPositive) BullishGreen else BearishRed,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = bar.label,
                                        style = NumericTextStyle.copy(fontSize = 9.sp),
                                        color = if (isSel) GoldAccent else TextMuted,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CurrencyStrengthAndFlowCard(
    state: CurrencyStrengthState,
    onRefresh: () -> Unit,
    onSelectPair: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("currency_strength_dashboard_card"),
        shape = RoundedCornerShape(20.dp),
        color = CardDark,
        border = BorderStroke(1.2.dp, BorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AutoGraph,
                        contentDescription = null,
                        tint = EmeraldTeal,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "قوة العملات والأزواج الذكية",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "ترتيب 8 عملات + تدفق القوة 48 ساعة",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
                IconButton(onClick = onRefresh, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "تحديث", tint = EmeraldTeal)
                }
            }

            CurrencyStrengthAndFlowContent(
                state = state,
                onRefresh = onRefresh,
                onSelectPair = onSelectPair
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CurrencyStrengthAndFlowContent(
    state: CurrencyStrengthState,
    onRefresh: () -> Unit,
    onSelectPair: (String) -> Unit
) {
    when (state) {
        CurrencyStrengthState.Idle, CurrencyStrengthState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = EmeraldTeal)
            }
        }
        is CurrencyStrengthState.Error -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = BearishRed,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = onRefresh) {
                    Text("إعادة المحاولة", color = EmeraldTeal)
                }
            }
        }
        is CurrencyStrengthState.Ready -> {
            val dashboard = state.dashboard
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // 1. Ranking (8 Currencies strongest -> weakest)
                Text(
                    text = "الترتيب المباشر للعملات الثماني (الأقوى أعلى)",
                    style = MaterialTheme.typography.labelLarge,
                    color = EmeraldTeal,
                    fontWeight = FontWeight.Bold
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    dashboard.ranking.forEach { item ->
                        val positive = item.percentChange >= 0.0
                        val barColor = if (positive) BullishGreen else BearishRed
                        val chipColor = currencyFlowPalette[item.currency] ?: barColor
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ObsidianBg,
                            border = BorderStroke(1.dp, BorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = chipColor.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, chipColor.copy(alpha = 0.6f))
                                ) {
                                    Text(
                                        text = item.currency,
                                        style = NumericTextStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                                        color = chipColor,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(9.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(CardElevated)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(abs(item.normalizedScore).toFloat().coerceIn(0.08f, 1f))
                                            .height(9.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(barColor)
                                    )
                                }
                                Text(
                                    text = String.format(Locale.US, "%+.2f%%", item.percentChange),
                                    style = NumericTextStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                                    color = barColor
                                )
                            }
                        }
                    }
                }

                // 2. Interactive Strength Flow 48H Line Chart
                val allPoints = dashboard.ranking.flatMap { it.historySeries }
                if (allPoints.isNotEmpty()) {
                    val maxLen = dashboard.ranking.maxOfOrNull { it.historySeries.size } ?: 0
                    var scrubbedHourIndex by remember(dashboard) { mutableStateOf<Int?>(null) }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "تدفق القوة (48 ساعة • اسحب على الرسم)",
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldTeal,
                            fontWeight = FontWeight.Bold
                        )
                        if (scrubbedHourIndex != null) {
                            Text(
                                text = "مسح التحديد",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldAccent,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { scrubbedHourIndex = null }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, BorderSubtle)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            val minVal = allPoints.minOrNull() ?: -1.0
                            val maxVal = allPoints.maxOrNull() ?: 1.0
                            val span = max(maxVal - minVal, 0.25)

                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(155.dp)
                                    .pointerInput(maxLen) {
                                        if (maxLen >= 2) {
                                            detectTapGestures { offset ->
                                                val idx = ((offset.x / size.width) * (maxLen - 1))
                                                    .toInt()
                                                    .coerceIn(0, maxLen - 1)
                                                scrubbedHourIndex = idx
                                            }
                                        }
                                    }
                                    .pointerInput(maxLen) {
                                        if (maxLen >= 2) {
                                            detectHorizontalDragGestures { change, _ ->
                                                val idx = ((change.position.x / size.width) * (maxLen - 1))
                                                    .toInt()
                                                    .coerceIn(0, maxLen - 1)
                                                scrubbedHourIndex = idx
                                            }
                                        }
                                    }
                            ) {
                                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                                val zeroRatio = ((0.0 - minVal) / span).toFloat().coerceIn(0f, 1f)
                                val zeroY = size.height - (zeroRatio * size.height)
                                drawLine(
                                    color = TextMuted.copy(alpha = 0.5f),
                                    start = Offset(0f, zeroY),
                                    end = Offset(size.width, zeroY),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = dash
                                )

                                dashboard.ranking.forEachIndexed { rankIdx, item ->
                                    val series = item.historySeries
                                    if (series.size >= 2) {
                                        val lineColor = currencyFlowPalette[item.currency] ?: EmeraldTeal
                                        val path = Path()
                                        val stepX = size.width / (series.size - 1).toFloat()
                                        series.forEachIndexed { idx, value ->
                                            val x = idx * stepX
                                            val y = size.height - (((value - minVal) / span).toFloat() * size.height)
                                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                        }
                                        val isHighlight = rankIdx == 0 || rankIdx == dashboard.ranking.lastIndex
                                        drawPath(
                                            path = path,
                                            color = lineColor,
                                            style = Stroke(
                                                width = if (isHighlight) 2.5.dp.toPx() else 1.5.dp.toPx(),
                                                cap = StrokeCap.Round
                                            )
                                        )
                                    }
                                }

                                val sIdx = scrubbedHourIndex
                                if (sIdx != null && maxLen >= 2) {
                                    val stepX = size.width / (maxLen - 1).toFloat()
                                    val sx = sIdx * stepX
                                    drawLine(
                                        color = EmeraldTeal.copy(alpha = 0.8f),
                                        start = Offset(sx, 0f),
                                        end = Offset(sx, size.height),
                                        strokeWidth = 1.3.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
                                    )
                                    dashboard.ranking.forEach { item ->
                                        val series = item.historySeries
                                        if (sIdx in series.indices) {
                                            val lineColor = currencyFlowPalette[item.currency] ?: EmeraldTeal
                                            val py = size.height - (((series[sIdx] - minVal) / span).toFloat() * size.height)
                                            drawCircle(
                                                color = lineColor,
                                                radius = 3.8.dp.toPx(),
                                                center = Offset(sx, py)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            val sIdx = scrubbedHourIndex
                            if (sIdx != null && maxLen >= 2) {
                                val hoursAgo = (maxLen - 1 - sIdx).coerceAtLeast(0)
                                Text(
                                    text = if (hoursAgo == 0) "القراءة الحالية (الآن):" else "قراءة قبل $hoursAgo ساعة:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldTeal,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                dashboard.ranking.forEach { item ->
                                    val c = currencyFlowPalette[item.currency] ?: EmeraldTeal
                                    val valueAtIdx = sIdx?.let { idx -> item.historySeries.getOrNull(idx) }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(c)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (valueAtIdx != null) {
                                                "${item.currency} ${String.format(Locale.US, "%+.2f%%", valueAtIdx)}"
                                            } else {
                                                item.currency
                                            },
                                            style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                            color = if (valueAtIdx != null) c else TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Smart Pairs (Strongest vs Weakest)
                if (dashboard.smartPairs.isNotEmpty()) {
                    Text(
                        text = "الأزواج الذكية (الأقوى × الأضعف)",
                        style = MaterialTheme.typography.labelLarge,
                        color = GoldAccent,
                        fontWeight = FontWeight.Bold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        dashboard.smartPairs.forEach { smart ->
                            val agreeColor = if (smart.aiAgrees) BullishGreen else NeutralAmber
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectPair(smart.pairSymbol) },
                                shape = RoundedCornerShape(12.dp),
                                color = ObsidianBg,
                                border = BorderStroke(1.dp, agreeColor.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = smart.pairSymbol,
                                            style = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                            color = GoldAccent
                                        )
                                        Text(
                                            text = smart.summaryArabic,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = agreeColor.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = if (smart.aiAgrees) "توافق المحرك" else "فحص فني",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = agreeColor,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SessionsClockDialog(
    utcHour: Int,
    sessions: List<TradingSessionInfo>,
    hourlyProfile: List<Pair<String, Double>>,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 580.dp),
            shape = RoundedCornerShape(22.dp),
            color = CardDark,
            border = BorderStroke(1.3.dp, EmeraldTeal.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "جلسات التداول والسيولة (GMT)",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "الساعة العالمية الآن: ${String.format(Locale.US, "%02d:00 GMT", utcHour)}",
                            style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                            color = EmeraldTeal
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = TextSecondary)
                    }
                }

                // 24-Hour Session Concentric Ring Clock Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(185.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(175.dp)) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f

                        val sessionColors = listOf(
                            Color(0xFF18E6C1), // Sydney 21..06
                            Color(0xFFFF5263), // Tokyo 00..09
                            Color(0xFF6488FF), // London 07..16
                            Color(0xFF1CF0A3)  // NY 12..21
                        )
                        val spans = listOf(
                            21f to 9f,
                            0f to 9f,
                            7f to 9f,
                            12f to 9f
                        )

                        spans.forEachIndexed { idx, (startHr, durHr) ->
                            val r = (size.minDimension / 2f) - (idx * 15.dp.toPx()) - 10.dp.toPx()
                            val topLeft = Offset(cx - r, cy - r)
                            val arcSize = Size(r * 2, r * 2)
                            drawCircle(
                                color = CardElevated,
                                radius = r,
                                center = Offset(cx, cy),
                                style = Stroke(width = 7.dp.toPx())
                            )
                            val startAngle = -90f + (startHr / 24f) * 360f
                            val sweepAngle = (durHr / 24f) * 360f
                            drawArc(
                                color = sessionColors[idx],
                                startAngle = startAngle,
                                sweepAngle = sweepAngle,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }

                        // Live UTC Needle
                        val needleAngleRad = (-90.0 + (utcHour / 24.0) * 360.0) * PI / 180.0
                        val outerR = size.minDimension / 2f - 4.dp.toPx()
                        val nx = cx + (outerR * cos(needleAngleRad)).toFloat()
                        val ny = cy + (outerR * sin(needleAngleRad)).toFloat()
                        drawLine(
                            color = EmeraldTeal,
                            start = Offset(cx, cy),
                            end = Offset(nx, ny),
                            strokeWidth = 2.dp.toPx()
                        )
                        drawCircle(color = EmeraldTeal, radius = 4.dp.toPx(), center = Offset(nx, ny))
                    }

                    Text(
                        text = String.format(Locale.US, "%02d:00\nGMT", utcHour),
                        style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                }

                // Session Status Badges
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    sessions.forEach { s ->
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            color = if (s.isOpenNow) BullishContainer else ObsidianBg,
                            border = BorderStroke(
                                1.dp,
                                if (s.isOpenNow) BullishGreen else BorderSubtle
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = s.nameArabic,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (s.isOpenNow) BullishGreen else TextSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (s.isOpenNow) "مفتوحة" else "مغلقة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (s.isOpenNow) BullishGreen else TextMuted
                                )
                            }
                        }
                    }
                }

                // Hourly Candle Range Volatility Bars from Live Candles
                if (hourlyProfile.isNotEmpty()) {
                    Text(
                        text = "مدى الحركة (السيولة) لآخر ${hourlyProfile.size} شمعة",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary
                    )
                    val maxRange = max(hourlyProfile.maxOfOrNull { it.second } ?: 1.0, 1e-6)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(78.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianBg)
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        val barW = (size.width / hourlyProfile.size.toFloat()) * 0.68f
                        val step = size.width / hourlyProfile.size.toFloat()
                        hourlyProfile.forEachIndexed { idx, (_, rangeVal) ->
                            val ratio = (rangeVal / maxRange).toFloat().coerceIn(0.08f, 1f)
                            val bh = size.height * ratio
                            drawRect(
                                color = if (ratio > 0.7f) EmeraldTeal else Color(0xFF2B6F85),
                                topLeft = Offset(idx * step + (step - barW) / 2f, size.height - bh),
                                size = Size(barW, bh)
                            )
                        }
                    }
                }
            }
        }
    }
}
