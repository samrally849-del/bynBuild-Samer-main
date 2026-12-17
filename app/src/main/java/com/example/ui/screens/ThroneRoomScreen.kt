package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.audio.CommandCenterAudioEngine
import com.example.model.MarketSentimentLevel
import com.example.model.RoyalDecreeState
import com.example.model.SignalDirection
import com.example.model.SignalResult
import com.example.model.ThroneWisdom
import com.example.model.TradingSessionInfo
import com.example.model.formatPrice
import com.example.ui.components.AirplaneFlyoverEffect
import com.example.ui.components.CompactDeepPowerSummaryStrip
import com.example.ui.components.MatrixDigitalRainBackground
import com.example.ui.theme.BearishContainer
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BullishContainer
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.CardDark
import com.example.ui.theme.CardElevated
import com.example.ui.theme.EmeraldTeal
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NeutralAmber
import com.example.ui.theme.NumericTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.SciFiViewModel
import com.example.ui.viewmodel.SignalEngineViewModel
import com.example.ui.viewmodel.SignalUiState
import java.util.Locale

private val CrownCalmBlue = Color(0xFF38BDF8)
private val CrownChoppyPurple = Color(0xFFA855F7)
private val CrownExplosiveRed = Color(0xFFFF3B5C)

@Composable
fun ThroneRoomScreen(
    signalViewModel: SignalEngineViewModel,
    sciFiViewModel: SciFiViewModel,
    audioEngine: CommandCenterAudioEngine? = null,
    onOpenSignalEngine: () -> Unit,
    onOpenBeastAssistant: () -> Unit,
    onOpenSciFiHub: () -> Unit,
    onOpenSafetyFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    val signalState by signalViewModel.signalState.collectAsStateWithLifecycle()
    val marketSentiment by signalViewModel.marketSentiment.collectAsStateWithLifecycle()
    val isSoundEnabled by signalViewModel.isSoundEnabled.collectAsStateWithLifecycle()
    val persisted by sciFiViewModel.persistedState.collectAsStateWithLifecycle()
    val royalDecree by sciFiViewModel.royalDecree.collectAsStateWithLifecycle()
    val throneWisdom by sciFiViewModel.throneWisdom.collectAsStateWithLifecycle()
    val multiDimPrediction by sciFiViewModel.multiDimPrediction.collectAsStateWithLifecycle()
    val kineticMatch by sciFiViewModel.kineticMemoryMatch.collectAsStateWithLifecycle()
    val smartMoneyPulse by sciFiViewModel.smartMoneyPulse.collectAsStateWithLifecycle()
    val nowMillis by sciFiViewModel.nowMillis.collectAsStateWithLifecycle()

    var airplaneTrigger by remember { mutableIntStateOf(1) }

    val (utcHour, sessions) = remember(nowMillis / 60_000L) {
        signalViewModel.getCurrentTradingSessions()
    }
    val activeSignal = (signalState as? SignalUiState.Success)?.signal

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("throne_room_screen")
    ) {
        // Subtle green digital Matrix rain background preserved across command screens
        MatrixDigitalRainBackground(modifier = Modifier.fillMaxSize())

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 920.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Royal Decree Banner (Glowing when whale alert or golden signal occurs)
            item {
                RoyalDecreeBanner(
                    decree = royalDecree,
                    onActOnDecree = onOpenSignalEngine,
                    onReplayAirplane = { airplaneTrigger++ }
                )
            }

            // 2. The Throne (Centerpiece BEAST ANALYZER + Market Sentiment Crown & Aura)
            item {
                TheRoyalThroneCenterpiece(
                    sentiment = marketSentiment,
                    activeSignal = activeSignal,
                    onOpenSignalEngine = onOpenSignalEngine,
                    onOpenBeastAssistant = onOpenBeastAssistant,
                    onOpenSciFiHub = onOpenSciFiHub
                )
            }

            // 3. World Map showing active trading sessions (London, NY, Tokyo) as glowing dots
            item {
                WorldSessionsCommandMapCard(
                    utcHour = utcHour,
                    sessions = sessions
                )
            }

            // 4. Throne of Wisdom (Today's personalized advice by BEAST)
            item {
                ThroneOfWisdomCard(
                    wisdom = throneWisdom,
                    winCount = persisted.winCount,
                    lossCount = persisted.lossCount,
                    streakLosses = persisted.timeLockState.consecutiveLosses,
                    isSoundEnabled = isSoundEnabled,
                    onSpeakWisdom = {
                        if (isSoundEnabled) {
                            audioEngine?.speakArabic("${throneWisdom.titleArabic}: ${throneWisdom.adviceArabic}")
                        }
                    }
                )
            }

            // 4B. Deep Market Power Summary (Pulse Meter, Multi-Dim ETA & Pullback %, Kinetic Memory)
            item {
                CompactDeepPowerSummaryStrip(
                    prediction = multiDimPrediction,
                    kineticMatch = kineticMatch,
                    pulse = smartMoneyPulse,
                    onOpenSignalEngine = onOpenSignalEngine
                )
            }

            // 5. Preserved Seven Safety Filters Royal Shield Readout
            item {
                RoyalSevenFiltersStrip(
                    signal = activeSignal,
                    onOpenSafetyFilters = onOpenSafetyFilters
                )
            }
        }

        // Preserved Animated Airplane Flyover across the command center when Throne Room opens
        AirplaneFlyoverEffect(
            trigger = airplaneTrigger,
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
                .align(Alignment.TopCenter)
        )
    }
}

@Composable
private fun RoyalDecreeBanner(
    decree: RoyalDecreeState,
    onActOnDecree: () -> Unit,
    onReplayAirplane: () -> Unit
) {
    val pulse = rememberInfiniteTransition(label = "royal_decree_pulse")
    val glowAlpha by pulse.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (decree.isActive) 650 else 1500),
            repeatMode = RepeatMode.Reverse
        ),
        label = "decree_glow_alpha"
    )

    val borderColor = when {
        decree.isActive && decree.isBullish -> GoldAccent.copy(alpha = glowAlpha)
        decree.isActive && !decree.isBullish -> BearishRed.copy(alpha = glowAlpha)
        else -> BorderSubtle
    }
    val containerBrush = when {
        decree.isActive && decree.isBullish -> Brush.horizontalGradient(
            listOf(Color(0xFF2B2108), Color(0xFF0E2B22), Color(0xFF2B2108))
        )
        decree.isActive && !decree.isBullish -> Brush.horizontalGradient(
            listOf(BearishContainer, Color(0xFF2B1B0A), BearishContainer)
        )
        else -> Brush.horizontalGradient(listOf(CardDark, CardElevated))
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("royal_decree_banner"),
        shape = RoundedCornerShape(18.dp),
        color = CardDark,
        border = BorderStroke(if (decree.isActive) 1.8.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(containerBrush)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (decree.isActive) GoldAccent.copy(alpha = 0.2f) else ObsidianBg,
                    border = BorderStroke(1.dp, if (decree.isActive) GoldAccent else BorderSubtle)
                ) {
                    Icon(
                        imageVector = if (decree.isActive) Icons.Rounded.Bolt else Icons.Rounded.WorkspacePremium,
                        contentDescription = "المرسوم الملكي",
                        tint = if (decree.isActive) GoldAccent else TextMuted,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = decree.headlineArabic,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (decree.isActive) GoldAccent else TextPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = decree.subDetailArabic,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onReplayAirplane,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("throne_replay_airplane_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Flight,
                        contentDescription = "إعادة تحليق الطائرة",
                        tint = EmeraldTeal,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (decree.isActive) {
                    Button(
                        onClick = onActOnDecree,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldAccent,
                            contentColor = ObsidianBg
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .testTag("royal_decree_attack_button")
                    ) {
                        Text(
                            text = "هجوم ⚡",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TheRoyalThroneCenterpiece(
    sentiment: MarketSentimentLevel,
    activeSignal: SignalResult?,
    onOpenSignalEngine: () -> Unit,
    onOpenBeastAssistant: () -> Unit,
    onOpenSciFiHub: () -> Unit
) {
    val auraColor = when (sentiment) {
        MarketSentimentLevel.CALM -> CrownCalmBlue
        MarketSentimentLevel.CHOPPY -> CrownChoppyPurple
        MarketSentimentLevel.EXPLOSIVE -> CrownExplosiveRed
    }

    val pulse = rememberInfiniteTransition(label = "throne_aura")
    val auraPulse by pulse.animateFloat(
        initialValue = 0.6f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (sentiment == MarketSentimentLevel.EXPLOSIVE) 650 else 1500,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "throne_aura_pulse"
    )
    val crownHover by pulse.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "crown_float"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("beast_royal_throne"),
        shape = RoundedCornerShape(26.dp),
        color = CardDark.copy(alpha = 0.94f),
        border = BorderStroke(1.6.dp, GoldAccent.copy(alpha = 0.78f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            auraColor.copy(alpha = 0.24f * auraPulse),
                            GoldAccent.copy(alpha = 0.08f),
                            ObsidianBg.copy(alpha = 0.95f)
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Sentiment Crown Badge at top of Throne
                Surface(
                    shape = RoundedCornerShape(50),
                    color = auraColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.2.dp, auraColor.copy(alpha = auraPulse))
                ) {
                    Text(
                        text = "👑 هالة التاج: ${sentiment.messageArabic}",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Custom Drawn Royal Throne + Hovering Crown & Aura Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(188.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height * 0.56f
                        val r = size.minDimension * 0.44f

                        // Multi-layered Market Sentiment Aura rings behind throne
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    auraColor.copy(alpha = 0.36f * auraPulse),
                                    GoldAccent.copy(alpha = 0.14f * auraPulse),
                                    Color.Transparent
                                ),
                                center = Offset(cx, cy),
                                radius = r * 1.45f
                            ),
                            radius = r * 1.45f,
                            center = Offset(cx, cy)
                        )
                        drawCircle(
                            color = auraColor.copy(alpha = 0.55f * auraPulse),
                            radius = r * 1.05f,
                            center = Offset(cx, cy),
                            style = Stroke(
                                width = 2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f), 0f)
                            )
                        )

                        // Throne Backrest Spire & Winged Pillars
                        val throneW = r * 1.15f
                        val throneH = r * 1.25f
                        val throneTop = cy - throneH * 0.52f
                        val throneBottom = cy + throneH * 0.58f

                        val thronePath = Path().apply {
                            moveTo(cx, throneTop - 10.dp.toPx())
                            lineTo(cx + throneW * 0.36f, throneTop + throneH * 0.22f)
                            lineTo(cx + throneW * 0.52f, throneTop + throneH * 0.18f)
                            lineTo(cx + throneW * 0.45f, throneBottom)
                            lineTo(cx - throneW * 0.45f, throneBottom)
                            lineTo(cx - throneW * 0.52f, throneTop + throneH * 0.18f)
                            lineTo(cx - throneW * 0.36f, throneTop + throneH * 0.22f)
                            close()
                        }
                        drawPath(
                            path = thronePath,
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0xFF1A2533), Color(0xFF0A1018))
                            )
                        )
                        drawPath(
                            path = thronePath,
                            color = GoldAccent.copy(alpha = 0.85f),
                            style = Stroke(width = 2.2.dp.toPx())
                        )

                        // Golden Armrests & Royal Pedestal
                        drawRoundRect(
                            color = GoldAccent.copy(alpha = 0.25f),
                            topLeft = Offset(cx - throneW * 0.56f, cy + throneH * 0.22f),
                            size = Size(throneW * 1.12f, throneH * 0.24f),
                            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                        )
                        drawRoundRect(
                            color = GoldAccent,
                            topLeft = Offset(cx - throneW * 0.56f, cy + throneH * 0.22f),
                            size = Size(throneW * 1.12f, throneH * 0.24f),
                            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                            style = Stroke(width = 1.6.dp.toPx())
                        )

                        // Glowing Floating Royal Crown above Throne top
                        val crownY = throneTop - 18.dp.toPx() + crownHover.dp.toPx()
                        val cw = 48.dp.toPx()
                        val ch = 24.dp.toPx()
                        val crownPath = Path().apply {
                            moveTo(cx - cw * 0.5f, crownY + ch)
                            lineTo(cx - cw * 0.58f, crownY + ch * 0.2f)
                            lineTo(cx - cw * 0.25f, crownY + ch * 0.55f)
                            lineTo(cx, crownY)
                            lineTo(cx + cw * 0.25f, crownY + ch * 0.55f)
                            lineTo(cx + cw * 0.58f, crownY + ch * 0.2f)
                            lineTo(cx + cw * 0.5f, crownY + ch)
                            close()
                        }
                        drawPath(
                            path = crownPath,
                            brush = Brush.verticalGradient(listOf(GoldAccent, auraColor))
                        )
                        drawPath(
                            path = crownPath,
                            color = Color.White.copy(alpha = 0.85f),
                            style = Stroke(width = 1.4.dp.toPx())
                        )
                    }

                    // Centerpiece Emblem Text resting on the Throne
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(top = 26.dp)
                    ) {
                        Text(
                            text = "BEAST ANALYZER",
                            style = NumericTextStyle.copy(
                                fontSize = 23.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 2.sp
                            ),
                            color = GoldAccent
                        )
                        Text(
                            text = "قاعة العرش • القيادة الملكية للأسواق",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                            fontWeight = FontWeight.Bold
                        )
                        if (activeSignal != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            if (activeSignal.isBlockedByGatekeepers) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = ObsidianBg.copy(alpha = 0.88f),
                                    border = BorderStroke(1.dp, if (activeSignal.isWeekendClosed) BearishRed else NeutralAmber)
                                ) {
                                    Text(
                                        text = if (activeSignal.isWeekendClosed) {
                                            "🏖️ السوق مغلق (عطلة نهاية الأسبوع)"
                                        } else {
                                            "⏸️ السوق مغلق أو الفلاتر غير مكتملة"
                                        },
                                        style = NumericTextStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                        color = if (activeSignal.isWeekendClosed) BearishRed else NeutralAmber,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                            } else {
                                val dirColor = when (activeSignal.direction) {
                                    SignalDirection.BULLISH -> BullishGreen
                                    SignalDirection.BEARISH -> BearishRed
                                    SignalDirection.NEUTRAL -> NeutralAmber
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = ObsidianBg.copy(alpha = 0.88f),
                                    border = BorderStroke(1.dp, dirColor)
                                ) {
                                    Text(
                                        text = "${activeSignal.instrument.symbol}  •  ${formatPrice(activeSignal.currentPrice, activeSignal.instrument.decimals)}  •  ${activeSignal.direction.arabicTitle} (${activeSignal.confidencePercent}%)",
                                        style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                        color = dirColor,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Quick Royal Action Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onOpenSignalEngine,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldTeal,
                            contentColor = ObsidianBg
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("throne_open_scanner_button")
                    ) {
                        Icon(Icons.Rounded.AutoGraph, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("محرك الإشارات", fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onOpenBeastAssistant,
                        border = BorderStroke(1.2.dp, GoldAccent),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldAccent),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("throne_open_beast_button")
                    ) {
                        Icon(Icons.Rounded.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("بيست الصوتي", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onOpenSciFiHub,
                        border = BorderStroke(1.2.dp, BorderGlow),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = EmeraldTeal),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("throne_open_scifi_hub_button")
                    ) {
                        Icon(Icons.Rounded.Hub, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("المستقبل", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun WorldSessionsCommandMapCard(
    utcHour: Int,
    sessions: List<TradingSessionInfo>
) {
    val pulse = rememberInfiniteTransition(label = "world_map_beacons")
    val beaconScale by pulse.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "beacon_pulse"
    )

    val london = sessions.firstOrNull { it.nameArabic == "لندن" }
    val newYork = sessions.firstOrNull { it.nameArabic == "نيويورك" }
    val tokyo = sessions.firstOrNull { it.nameArabic == "طوكيو" }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("throne_world_map"),
        shape = RoundedCornerShape(22.dp),
        color = CardDark.copy(alpha = 0.94f),
        border = BorderStroke(1.2.dp, BorderGlow.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = "خريطة الجلسات العالمية",
                        tint = EmeraldTeal,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "خريطة البورصات العالمية الحية",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, BorderSubtle)
                ) {
                    Text(
                        text = String.format(Locale.US, "UTC %02d:00", utcHour),
                        style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = GoldAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // World Map Canvas with continent silhouettes & glowing NY, London, Tokyo dots
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF050A11))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Tactical latitude / longitude grid lines
                    for (i in 1..5) {
                        val y = h * (i / 6f)
                        drawLine(
                            color = BorderSubtle.copy(alpha = 0.28f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 0.8.dp.toPx()
                        )
                    }
                    for (i in 1..7) {
                        val x = w * (i / 8f)
                        drawLine(
                            color = BorderSubtle.copy(alpha = 0.25f),
                            start = Offset(x, 0f),
                            end = Offset(x, h),
                            strokeWidth = 0.8.dp.toPx()
                        )
                    }

                    // Stylized Futuristic Continents
                    val continentFill = Color(0xFF132433)
                    val continentStroke = EmeraldTeal.copy(alpha = 0.35f)
                    val continents = listOf(
                        // North America
                        listOf(0.08f to 0.20f, 0.28f to 0.16f, 0.32f to 0.34f, 0.23f to 0.48f, 0.14f to 0.42f),
                        // South America
                        listOf(0.24f to 0.54f, 0.33f to 0.58f, 0.30f to 0.84f, 0.23f to 0.82f),
                        // Europe
                        listOf(0.43f to 0.18f, 0.56f to 0.16f, 0.57f to 0.34f, 0.44f to 0.36f),
                        // Africa
                        listOf(0.44f to 0.41f, 0.57f to 0.42f, 0.59f to 0.66f, 0.50f to 0.80f, 0.43f to 0.60f),
                        // Asia
                        listOf(0.58f to 0.16f, 0.88f to 0.20f, 0.90f to 0.45f, 0.75f to 0.52f, 0.60f to 0.42f),
                        // Australia
                        listOf(0.79f to 0.64f, 0.90f to 0.66f, 0.89f to 0.82f, 0.78f to 0.78f)
                    )
                    continents.forEach { poly ->
                        val p = Path().apply {
                            poly.forEachIndexed { idx, (fx, fy) ->
                                val pt = Offset(w * fx, h * fy)
                                if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                            }
                            close()
                        }
                        drawPath(p, color = continentFill)
                        drawPath(p, color = continentStroke, style = Stroke(width = 1.dp.toPx()))
                    }

                    // Glowing NY <-> London <-> Tokyo liquidity arcs
                    val nyPt = Offset(w * 0.26f, h * 0.36f)
                    val ldnPt = Offset(w * 0.48f, h * 0.26f)
                    val tkyPt = Offset(w * 0.84f, h * 0.36f)

                    val arc1 = Path().apply {
                        moveTo(nyPt.x, nyPt.y)
                        quadraticTo((nyPt.x + ldnPt.x) / 2f, h * 0.12f, ldnPt.x, ldnPt.y)
                    }
                    val arc2 = Path().apply {
                        moveTo(ldnPt.x, ldnPt.y)
                        quadraticTo((ldnPt.x + tkyPt.x) / 2f, h * 0.12f, tkyPt.x, tkyPt.y)
                    }
                    drawPath(
                        arc1,
                        color = GoldAccent.copy(alpha = 0.45f),
                        style = Stroke(width = 1.4.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f))
                    )
                    drawPath(
                        arc2,
                        color = EmeraldTeal.copy(alpha = 0.45f),
                        style = Stroke(width = 1.4.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f))
                    )

                    // Draw pulsing glowing beacons for NY, London, Tokyo
                    val beacons = listOf(
                        Triple(nyPt, newYork?.isOpenNow == true, GoldAccent),
                        Triple(ldnPt, london?.isOpenNow == true, BullishGreen),
                        Triple(tkyPt, tokyo?.isOpenNow == true, EmeraldTeal)
                    )
                    beacons.forEach { (pt, isActive, activeCol) ->
                        val col = if (isActive) activeCol else TextMuted.copy(alpha = 0.45f)
                        if (isActive) {
                            drawCircle(
                                color = col.copy(alpha = 0.24f),
                                radius = 16.dp.toPx() * beaconScale,
                                center = pt
                            )
                            drawCircle(
                                color = col.copy(alpha = 0.5f),
                                radius = 10.dp.toPx(),
                                center = pt,
                                style = Stroke(width = 1.5.dp.toPx())
                            )
                        }
                        drawCircle(
                            color = col,
                            radius = if (isActive) 6.dp.toPx() else 4.dp.toPx(),
                            center = pt
                        )
                        if (isActive) {
                            drawCircle(
                                color = Color.White,
                                radius = 2.2.dp.toPx(),
                                center = pt
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Session Status Chips (Tokyo, London, New York)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOfNotNull(tokyo, london, newYork).forEach { s ->
                    val col = if (s.isOpenNow) BullishGreen else TextMuted
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = if (s.isOpenNow) BullishContainer.copy(alpha = 0.7f) else ObsidianBg,
                        border = BorderStroke(1.dp, if (s.isOpenNow) BullishGreen else BorderSubtle)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = s.nameArabic,
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (s.isOpenNow) "نشطة الآن 🟢" else "مغلقة ⚪",
                                style = MaterialTheme.typography.labelSmall,
                                color = col,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThroneOfWisdomCard(
    wisdom: ThroneWisdom,
    winCount: Int,
    lossCount: Int,
    streakLosses: Int,
    isSoundEnabled: Boolean,
    onSpeakWisdom: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("throne_of_wisdom_card"),
        shape = RoundedCornerShape(22.dp),
        color = CardDark.copy(alpha = 0.94f),
        border = BorderStroke(1.3.dp, GoldAccent.copy(alpha = 0.65f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WorkspacePremium,
                        contentDescription = "عرش الحكمة",
                        tint = GoldAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "عرش الحكمة • ${wisdom.titleArabic}",
                            style = MaterialTheme.typography.titleSmall,
                            color = GoldAccent,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = wisdom.focusTagArabic,
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldTeal
                        )
                    }
                }
                IconButton(
                    onClick = onSpeakWisdom,
                    enabled = isSoundEnabled,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("speak_throne_wisdom_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VolumeUp,
                        contentDescription = "استمع لحكمة اليوم",
                        tint = if (isSoundEnabled) GoldAccent else TextMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianBg,
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                Text(
                    text = "«${wisdom.adviceArabic}»",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 22.sp,
                    modifier = Modifier.padding(14.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WisdomStatBadge("صفقات رابحة", winCount.toString(), BullishGreen, Modifier.weight(1f))
                WisdomStatBadge("صفقات خاسرة", lossCount.toString(), BearishRed, Modifier.weight(1f))
                WisdomStatBadge("سلسلة الخسائر", "$streakLosses / 3", if (streakLosses >= 2) BearishRed else GoldAccent, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun WisdomStatBadge(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = ObsidianBg,
        border = BorderStroke(0.8.dp, BorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                color = color
            )
        }
    }
}

@Composable
private fun RoyalSevenFiltersStrip(
    signal: SignalResult?,
    onOpenSafetyFilters: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenSafetyFilters)
            .testTag("throne_seven_filters"),
        shape = RoundedCornerShape(20.dp),
        color = CardDark.copy(alpha = 0.94f),
        border = BorderStroke(1.2.dp, BorderSubtle)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = "فلاتر الأمان الخمسة",
                        tint = EmeraldTeal,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "درع الفلاتر الخمسة المرنة",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (signal != null) {
                    val totalFilters = signal.safetyFilters.size.coerceAtLeast(5)
                    val badgeCol = when {
                        signal.isBlockedByGatekeepers -> BearishRed
                        signal.safetyPassedCount >= totalFilters -> BullishGreen
                        else -> NeutralAmber
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = badgeCol.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, badgeCol)
                    ) {
                        Text(
                            text = "${signal.safetyPassedCount}/$totalFilters ناجح",
                            style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            color = badgeCol,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (signal != null && signal.isBlockedByGatekeepers) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "⏸️ الفلاتر غير مكتملة (${signal.safetyPassedCount}/${signal.safetyFilters.size.coerceAtLeast(5)})",
                    style = MaterialTheme.typography.labelMedium,
                    color = NeutralAmber,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (signal != null && signal.safetyFilters.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    signal.safetyFilters.forEach { f ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ObsidianBg, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${f.id}. ${f.nameArabic}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (f.passed) "✅" else "❌",
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "جاري فحص الفلاتر الخمسة الأساسية على السوق المباشر...",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }
    }
}
