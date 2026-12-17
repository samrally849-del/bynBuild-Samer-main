package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.BeastSelfAwarenessProfile
import com.example.domain.EvolutionState
import com.example.domain.IntuitionWarningState
import com.example.domain.NIGHT_VISION_WATCHMAN_ARABIC
import com.example.domain.NightVisionState
import com.example.domain.SubconsciousMemoryEntry
import com.example.ui.theme.BearishContainer
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BullishContainer
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.CardDark
import com.example.ui.theme.EmeraldTeal
import com.example.ui.theme.EmeraldTealSoft
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NeutralAmber
import com.example.ui.theme.NeutralContainer
import com.example.ui.theme.NumericTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun SovereignBeastMindCard(
    selfAwareness: BeastSelfAwarenessProfile,
    intuitionWarning: IntuitionWarningState,
    evolutionState: EvolutionState,
    nightVisionState: NightVisionState,
    subconsciousMemories: List<SubconsciousMemoryEntry>,
    subconsciousRecallReply: String,
    onSearchSubconscious: (String) -> Unit,
    onToggleNightVisionOverride: (Boolean?) -> Unit,
    modifier: Modifier = Modifier
) {
    var recallQuery by remember { mutableStateOf("") }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sovereign_beast_mind_card"),
        shape = RoundedCornerShape(22.dp),
        color = CardDark.copy(alpha = 0.96f),
        border = BorderStroke(1.3.dp, BorderGlow)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header: Self-Awareness (Beast & The King)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Psychology,
                        contentDescription = "الوعي الذاتي لبيست",
                        tint = EmeraldTeal,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "العقل السيادي • ${selfAwareness.agentArabicName} في خدمة ${selfAwareness.userTitleArabic}",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = selfAwareness.identityGreetingArabic,
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldTeal
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = EmeraldTealSoft,
                    border = BorderStroke(1.dp, EmeraldTeal)
                ) {
                    Text(
                        text = "الجيل ${evolutionState.generationLevel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldTeal,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Latest Self-Awareness Apology & Lesson Learned (if any)
            selfAwareness.latestApology?.let { apology ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NeutralContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("self_awareness_apology_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "👑 اعتذار وتعلّم ذاتي (${apology.symbol} • ${apology.timestampDisplay})",
                            style = MaterialTheme.typography.labelMedium,
                            color = GoldAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = apology.apologyArabic,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }
                }
            }

            // 5. Night Vision Watchman Mode
            val watchmanActive = nightVisionState.signalsSuppressed
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (watchmanActive) NeutralContainer.copy(alpha = 0.45f) else ObsidianBg,
                border = BorderStroke(1.dp, if (watchmanActive) GoldAccent else BorderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("night_vision_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = "الرؤية الليلية",
                            tint = if (watchmanActive) GoldAccent else EmeraldTeal,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "الرؤية الليلية • ${nightVisionState.sessionLabelArabic}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (watchmanActive) GoldAccent else TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (watchmanActive) NIGHT_VISION_WATCHMAN_ARABIC else nightVisionState.messageArabic,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (watchmanActive) TextPrimary else TextSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = {
                            onToggleNightVisionOverride(if (watchmanActive) false else true)
                        },
                        border = BorderStroke(1.dp, if (watchmanActive) GoldAccent else EmeraldTeal),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("night_vision_override_button")
                    ) {
                        Text(
                            text = if (watchmanActive) "تجاوز الحارس" else "تفعيل الحارس",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (watchmanActive) GoldAccent else EmeraldTeal,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 3. Intuition Anomaly Detector (الحدس)
            val intuitionAccent = if (intuitionWarning.hasWarning) BearishRed else BullishGreen
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (intuitionWarning.hasWarning) BearishContainer.copy(alpha = 0.5f) else ObsidianBg,
                border = BorderStroke(1.dp, intuitionAccent.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("intuition_warning_card")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sensors,
                        contentDescription = "الحدس السوقي",
                        tint = intuitionAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (intuitionWarning.hasWarning) {
                                "الحدس (${intuitionWarning.anomalyScore}%): ${intuitionWarning.messageArabic}"
                            } else {
                                "الحدس السوقي (${intuitionWarning.anomalyScore}%): لا توجد سلوكيات شاذة حالياً"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (intuitionWarning.hasWarning) BearishRed else TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        if (intuitionWarning.reasonArabic.isNotBlank()) {
                            Text(
                                text = intuitionWarning.reasonArabic,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            // 4. Evolution Telemetry (التطور التلقائي من كل صفقة)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianBg,
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("evolution_status_card")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = GoldAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "التطور الذاتي (${evolutionState.totalEvaluatedTrades} صفقات مقيمة)",
                                style = MaterialTheme.typography.labelMedium,
                                color = GoldAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "نجاح ${evolutionState.winRatePercent}%",
                            style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            color = BullishGreen
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MindMetricPill("ثقة ≥ ${evolutionState.minConfidenceThreshold}%", Modifier.weight(1f))
                        MindMetricPill(
                            "ADX ≥ ${String.format(Locale.US, "%.1f", evolutionState.minAdxThreshold)}",
                            Modifier.weight(1f)
                        )
                        MindMetricPill("مخاطرة ${evolutionState.riskMultiplier}x", Modifier.weight(1f))
                        MindMetricPill("فريم ${evolutionState.preferredTimeframeLabel}", Modifier.weight(1f))
                    }
                    Text(
                        text = evolutionState.lastAdjustmentArabic,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            // 2. Subconscious Memory (30-day Retention & Recall)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianBg,
                border = BorderStroke(1.dp, EmeraldTeal.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("subconscious_memory_card")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = "العقل الباطن",
                                tint = EmeraldTeal,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "العقل الباطن (ذاكرة 30 يوماً)",
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldTeal,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "${subconsciousMemories.size} سجل",
                            style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            color = GoldAccent
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = recallQuery,
                            onValueChange = { recallQuery = it },
                            placeholder = {
                                Text(
                                    text = "اسأل العقل الباطن (مثال: الذهب / تنبؤ / خطأ)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = EmeraldTeal,
                                unfocusedBorderColor = BorderSubtle,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("subconscious_query_input")
                        )
                        Button(
                            onClick = { onSearchSubconscious(recallQuery) },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("subconscious_recall_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "استرجاع الذاكرة",
                                tint = ObsidianBg,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (subconsciousRecallReply.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = BullishContainer.copy(alpha = 0.28f),
                            border = BorderStroke(1.dp, EmeraldTeal.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = subconsciousRecallReply,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else if (subconsciousMemories.isNotEmpty()) {
                        val latest = subconsciousMemories.first()
                        Text(
                            text = "آخر ذكرى: [${latest.type.arabicLabel} • ${latest.timestampDisplay}] ${latest.title}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    } else {
                        Text(
                            text = "يحفظ بيست جميع المحادثات والإشارات والتنبؤات والاعتذارات لمدة 30 يوماً كاملة.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MindMetricPill(label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = CardDark,
        border = BorderStroke(0.8.dp, BorderSubtle)
    ) {
        Text(
            text = label,
            style = NumericTextStyle.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
            color = TextPrimary,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
        )
    }
}
