package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SentimentDissatisfied
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.local.AppSettings
import com.example.domain.RobotActionTrick
import com.example.domain.RobotAnimationEngine
import com.example.domain.RobotEmotionState
import com.example.domain.RobotVisualGifState
import com.example.domain.WorkspaceCommandPhase
import com.example.model.Candle
import com.example.model.SignalResult
import com.example.ui.media.RobotAvatarProcessor
import com.example.ui.theme.AnalystCyanBlue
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
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CinematicAgentWorkspace(
    appSettings: AppSettings,
    phase: WorkspaceCommandPhase,
    emotion: RobotEmotionState,
    activeTrick: RobotActionTrick,
    trickTriggerSeq: Long,
    isSpeakingNow: Boolean,
    isListeningNow: Boolean,
    speechText: String,
    activeSignal: SignalResult?,
    candles: List<Candle>,
    onAnalyzeGoldClick: () -> Unit,
    onTriggerTrick: (RobotActionTrick) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val gifImageLoader = remember(context) { RobotAvatarProcessor.createGifImageLoader(context) }
    val infinite = rememberInfiniteTransition(label = "command_center_room")

    val visualGifState = remember(phase, emotion, activeTrick, isSpeakingNow) {
        RobotAnimationEngine.resolveVisualGifState(
            phase = phase,
            emotion = emotion,
            activeTrick = activeTrick,
            isSpeakingNow = isSpeakingNow
        )
    }

    // 1. Idle Breathing & Natural Eye Blinking Focus Overlay
    val idleBreath by infinite.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "idle_breath"
    )
    val blinkClock by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "eye_blink"
    )
    val eyeOpenRatio = if (blinkClock in 0.90f..0.95f) 0.14f else 1f

    // 2. Speaking / Waving & Nodding
    val speakWaveAngle by infinite.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(320, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "speak_wave"
    )
    val speakNodDeg by infinite.animateFloat(
        initialValue = -3f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "speak_nod"
    )

    // 3. Analyzing: Screen Flicker & Scan Beam
    val screenFlicker by infinite.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(140, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "screen_flicker"
    )
    val scanLineProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scan_beam"
    )

    // 4. One-shot Game Action Choreography (Jump, Head Shake, 360 Spin, Backflip)
    val jumpY = remember { Animatable(0f) }
    val scaleStretch = remember { Animatable(1f) }
    val headShakeYaw = remember { Animatable(0f) }
    val spinYaw = remember { Animatable(0f) }
    val backflipPitch = remember { Animatable(0f) }
    val sparkBurst = remember { Animatable(0f) }

    LaunchedEffect(trickTriggerSeq, activeTrick) {
        if (trickTriggerSeq == 0L || activeTrick == RobotActionTrick.NONE) return@LaunchedEffect
        jumpY.snapTo(0f)
        scaleStretch.snapTo(1f)
        headShakeYaw.snapTo(0f)
        spinYaw.snapTo(0f)
        backflipPitch.snapTo(0f)
        sparkBurst.snapTo(0f)

        when (activeTrick) {
            RobotActionTrick.JUMP -> {
                coroutineScope {
                    launch { sparkBurst.animateTo(1f, tween(700)) }
                    launch {
                        scaleStretch.animateTo(0.90f, tween(90))
                        scaleStretch.animateTo(1.10f, tween(170))
                        scaleStretch.animateTo(1.0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                    }
                    jumpY.animateTo(-56f, tween(240, easing = FastOutSlowInEasing))
                    jumpY.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow))
                }
            }
            RobotActionTrick.HEAD_SHAKE -> {
                listOf(-22f, 20f, -16f, 12f, -8f, 4f, 0f).forEach { angle ->
                    headShakeYaw.animateTo(angle, tween(85, easing = FastOutSlowInEasing))
                }
            }
            RobotActionTrick.SPIN_360 -> {
                coroutineScope {
                    launch { sparkBurst.animateTo(1f, tween(680)) }
                    spinYaw.animateTo(360f, tween(820, easing = FastOutSlowInEasing))
                }
                spinYaw.snapTo(0f)
            }
            RobotActionTrick.BACKFLIP -> {
                coroutineScope {
                    launch { sparkBurst.animateTo(1f, tween(950)) }
                    launch {
                        jumpY.animateTo(-68f, tween(340, easing = FastOutSlowInEasing))
                        jumpY.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow))
                    }
                    backflipPitch.animateTo(-360f, tween(740, easing = FastOutSlowInEasing))
                }
                backflipPitch.snapTo(0f)
            }
            RobotActionTrick.NONE -> Unit
        }
        sparkBurst.animateTo(0f, tween(320))
    }

    // Turn robot towards desk/laptop during ANALYZING_TYPING, and smoothly turn back to user when speaking or idle!
    val targetBodyYaw = when (phase) {
        WorkspaceCommandPhase.ANALYZING_TYPING -> -24f
        WorkspaceCommandPhase.TURNING_TO_USER_SPEAKING -> 0f
        WorkspaceCommandPhase.IDLE_WATCHING_SCREENS -> 0f
    }
    val bodyYawDeg by animateFloatAsState(
        targetValue = targetBodyYaw,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "robot_turn_yaw"
    )

    val isAnalyzing = phase == WorkspaceCommandPhase.ANALYZING_TYPING
    val isChoppyOrAngry = emotion == RobotEmotionState.ANGRY_RED
    val faceEmotionColor by animateColorAsState(
        targetValue = when (emotion) {
            RobotEmotionState.ANGRY_RED -> BearishRed
            RobotEmotionState.HAPPY_GREEN -> BullishGreen
            RobotEmotionState.CALM_BLUE -> AnalystCyanBlue
        },
        animationSpec = tween(250),
        label = "face_emotion_color"
    )
    val screenThemeColor by animateColorAsState(
        targetValue = when {
            isChoppyOrAngry -> BearishRed
            isAnalyzing -> AnalystCyanBlue
            emotion == RobotEmotionState.HAPPY_GREEN -> BullishGreen
            else -> EmeraldTeal
        },
        animationSpec = tween(250),
        label = "screen_theme_color"
    )

    // Pick animated GIF or image matching the exact state (custom uploaded GIF overrides default!)
    val activeCustomFile = remember(
        visualGifState,
        appSettings.robotStateIdlePath,
        appSettings.robotStateTypingPath,
        appSettings.robotStateSpeakingPath,
        appSettings.robotStateHappyPath,
        appSettings.robotStateAngryPath,
        appSettings.analystAvatarPath
    ) {
        val candidatePath = when (visualGifState) {
            RobotVisualGifState.IDLE_SITTING ->
                appSettings.robotStateIdlePath.ifBlank { appSettings.analystAvatarPath }
            RobotVisualGifState.ANALYZING_TYPING -> appSettings.robotStateTypingPath
            RobotVisualGifState.SPEAKING_WAVING ->
                appSettings.robotStateSpeakingPath.ifBlank { appSettings.guardianAvatarPath }
            RobotVisualGifState.HAPPY_CELEBRATING ->
                appSettings.robotStateHappyPath.ifBlank { appSettings.robotStateSpeakingPath }
            RobotVisualGifState.ANGRY_SHAKING_OR_SPIN ->
                appSettings.robotStateAngryPath.ifBlank { appSettings.executorAvatarPath }
        }
        candidatePath.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
    }

    val activeDefaultDrawable = when (visualGifState) {
        RobotVisualGifState.IDLE_SITTING -> R.drawable.robot_analyst_default
        RobotVisualGifState.ANALYZING_TYPING -> R.drawable.robot_typing_default
        RobotVisualGifState.SPEAKING_WAVING -> R.drawable.robot_guardian_default
        RobotVisualGifState.HAPPY_CELEBRATING -> R.drawable.robot_guardian_default
        RobotVisualGifState.ANGRY_SHAKING_OR_SPIN -> R.drawable.robot_executor_default
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .testTag("cinematic_agent_workspace"),
        shape = RoundedCornerShape(24.dp),
        color = CardDark.copy(alpha = 0.95f),
        border = BorderStroke(
            width = 1.6.dp,
            color = when {
                isChoppyOrAngry -> BearishRed
                isAnalyzing -> AnalystCyanBlue
                isSpeakingNow -> EmeraldTeal
                else -> faceEmotionColor.copy(alpha = 0.8f)
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Phase & Emotion Status Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = screenThemeColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, screenThemeColor.copy(alpha = 0.65f)),
                    modifier = Modifier.testTag("workspace_phase_badge")
                ) {
                    Text(
                        text = when {
                            activeTrick != RobotActionTrick.NONE -> "حركة: ${activeTrick.arabicLabel}"
                            isChoppyOrAngry -> "تنبيه: السوق متذبذب — الشاشات حمراء"
                            else -> visualGifState.arabicLabel
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = screenThemeColor,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = when (emotion) {
                        RobotEmotionState.ANGRY_RED -> BearishContainer
                        RobotEmotionState.HAPPY_GREEN -> BullishContainer
                        RobotEmotionState.CALM_BLUE -> ObsidianBg
                    },
                    border = BorderStroke(1.dp, faceEmotionColor),
                    modifier = Modifier.testTag("workspace_emotion_pill")
                ) {
                    Text(
                        text = emotion.arabicLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = faceEmotionColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }

            // Speech Bubble Above the Scene
            if (speechText.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CardElevated,
                    border = BorderStroke(
                        1.2.dp,
                        if (isSpeakingNow) EmeraldTeal else faceEmotionColor.copy(alpha = 0.72f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workspace_speech_bubble")
                ) {
                    AnimatedContent(
                        targetState = speechText,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                        label = "workspace_speech_anim"
                    ) { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            // Futuristic Office Background Scene + Live Candlestick HUD + Animated GIF Robot
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(292.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(ObsidianBg)
                    .testTag("workspace_3d_stage")
            ) {
                // Static Futuristic Sci-Fi Command Office Backdrop Image
                Image(
                    painter = painterResource(id = R.drawable.img_agent_office_bg),
                    contentDescription = "خلفية مكتب الوكلاء المستقبلي",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("workspace_office_background")
                )

                // Reactive Emotion / Scanning Atmosphere Overlay over the Office Room
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    screenThemeColor.copy(
                                        alpha = when {
                                            isChoppyOrAngry -> 0.28f
                                            isAnalyzing -> 0.18f * screenFlicker
                                            else -> 0.10f
                                        }
                                    ),
                                    Color(0x88070C12),
                                    Color(0xB8060B10)
                                )
                            )
                        )
                )

                // Compact Live Candlestick Hologram Screen Overlays at Top of Office Scene
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                        .height(78.dp)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HologramMonitorOverlay(
                        title = activeSignal?.instrument?.symbol ?: "XAU/USD",
                        accentColor = screenThemeColor,
                        isAnalyzing = isAnalyzing,
                        flickerAlpha = if (isAnalyzing) screenFlicker else 0.92f,
                        scanProgress = scanLineProgress,
                        candles = candles.takeLast(16),
                        isChoppy = isChoppyOrAngry,
                        modifier = Modifier
                            .weight(1.4f)
                            .fillMaxSize()
                            .testTag("workspace_monitor_center")
                    )

                    HologramTelemetryBox(
                        title = if (isChoppyOrAngry) "CHOPPY" else "AI LIVE",
                        valueText = activeSignal?.let { "${it.confidencePercent}%" } ?: "READY",
                        subText = activeSignal?.direction?.arabicTitle ?: "مراقبة",
                        accentColor = screenThemeColor,
                        isAnalyzing = isAnalyzing,
                        flickerAlpha = screenFlicker,
                        modifier = Modifier
                            .weight(0.9f)
                            .fillMaxSize()
                            .testTag("workspace_monitor_right")
                    )
                }

                // Focus / Celebration Aura & Blinking Eye Beam Behind Animated GIF Robot
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val auraCenter = Offset(size.width * 0.5f, size.height * 0.64f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                faceEmotionColor.copy(
                                    alpha = when {
                                        isAnalyzing -> 0.34f * screenFlicker
                                        isSpeakingNow -> 0.30f
                                        else -> 0.20f
                                    }
                                ),
                                Color.Transparent
                            ),
                            center = auraCenter,
                            radius = size.minDimension * 0.48f
                        ),
                        radius = size.minDimension * 0.48f,
                        center = auraCenter
                    )

                    if (sparkBurst.value > 0.05f) {
                        for (i in 0 until 8) {
                            val angle = i * (Math.PI / 4.0)
                            val dist = 42.dp.toPx() + 56.dp.toPx() * sparkBurst.value
                            drawCircle(
                                color = GoldAccent.copy(alpha = 1f - sparkBurst.value * 0.65f),
                                radius = 3.6.dp.toPx(),
                                center = Offset(
                                    auraCenter.x + (cos(angle) * dist).toFloat(),
                                    auraCenter.y + (sin(angle) * dist).toFloat()
                                )
                            )
                        }
                    }
                }

                // State-Based Animated GIF / Robot Character Positioned at Command Desk
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                        .size(width = 188.dp, height = 188.dp)
                        .graphicsLayer {
                            cameraDistance = 14f * density
                            translationY = jumpY.value + idleBreath
                            scaleX = 2f - scaleStretch.value
                            scaleY = scaleStretch.value
                            rotationY = bodyYawDeg + spinYaw.value + headShakeYaw.value
                            rotationX = backflipPitch.value + if (isSpeakingNow) speakNodDeg else 0f
                            rotationZ = when {
                                isSpeakingNow -> speakWaveAngle * 0.6f
                                isListeningNow -> speakWaveAngle * 0.35f
                                else -> 0f
                            }
                            transformOrigin = TransformOrigin(0.5f, 0.78f)
                        }
                        .testTag("workspace_animated_robot"),
                    contentAlignment = Alignment.Center
                ) {
                    val dataModel: Any = activeCustomFile ?: activeDefaultDrawable
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(dataModel)
                            .crossfade(true)
                            .build(),
                        imageLoader = gifImageLoader,
                        contentDescription = visualGifState.arabicLabel,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("workspace_robot_gif_${visualGifState.name.lowercase()}")
                    )

                    // Subtle Blue Focus Eyes / Emotion Rim Glow Overlay on Robot
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        if (isAnalyzing || emotion != RobotEmotionState.CALM_BLUE) {
                            val eyeY = size.height * 0.34f
                            val eyeAlpha = (if (isAnalyzing) 0.55f else 0.36f) * eyeOpenRatio
                            drawCircle(
                                color = faceEmotionColor.copy(alpha = eyeAlpha),
                                radius = 6.dp.toPx() * eyeOpenRatio,
                                center = Offset(size.width * 0.44f, eyeY)
                            )
                            drawCircle(
                                color = faceEmotionColor.copy(alpha = eyeAlpha),
                                radius = 6.dp.toPx() * eyeOpenRatio,
                                center = Offset(size.width * 0.56f, eyeY)
                            )
                        }
                    }
                }
            }

            // Command Triggers Row: "Analyze Gold / Market" + Jump
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onAnalyzeGoldClick,
                    colors = ButtonDefaults.buttonColors(containerColor = GoldAccent),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1.25f)
                        .heightIn(min = 48.dp)
                        .testTag("workspace_analyze_gold_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "حلل الذهب",
                        tint = ObsidianBg,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "حلل الذهب (مباشر)",
                        color = ObsidianBg,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.5.sp,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = { onTriggerTrick(RobotActionTrick.JUMP) },
                    border = BorderStroke(1.dp, BullishGreen.copy(alpha = 0.75f)),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .heightIn(min = 48.dp)
                        .testTag("workspace_trick_jump_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TrendingUp,
                        contentDescription = "قفزة ربح",
                        tint = BullishGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("قفزة", color = BullishGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }

            // Action Trick Controls Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onTriggerTrick(RobotActionTrick.HEAD_SHAKE) },
                    border = BorderStroke(1.dp, BearishRed.copy(alpha = 0.75f)),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("workspace_trick_shake_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SentimentDissatisfied,
                        contentDescription = "هز الرأس",
                        tint = BearishRed,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("هز الرأس", color = BearishRed, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, maxLines = 1)
                }

                OutlinedButton(
                    onClick = { onTriggerTrick(RobotActionTrick.SPIN_360) },
                    border = BorderStroke(1.dp, AnalystCyanBlue.copy(alpha = 0.75f)),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("workspace_trick_spin_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "دوران 360",
                        tint = AnalystCyanBlue,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("دوران 360°", color = AnalystCyanBlue, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, maxLines = 1)
                }

                OutlinedButton(
                    onClick = { onTriggerTrick(RobotActionTrick.BACKFLIP) },
                    border = BorderStroke(1.dp, BorderGlow.copy(alpha = 0.8f)),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("workspace_trick_backflip_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Celebration,
                        contentDescription = "شقلبة خلفية",
                        tint = EmeraldTeal,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("شقلبة", color = EmeraldTeal, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun HologramMonitorOverlay(
    title: String,
    accentColor: Color,
    isAnalyzing: Boolean,
    flickerAlpha: Float,
    scanProgress: Float,
    candles: List<Candle>,
    isChoppy: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.graphicsLayer {
            alpha = if (isAnalyzing) (0.72f + 0.28f * flickerAlpha) else 0.90f
        },
        shape = RoundedCornerShape(10.dp),
        color = Color(0xCC071018),
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.78f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = accentColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(11.dp)
                )
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                drawMiniCandlesticks(candles = candles, isChoppy = isChoppy, accent = accentColor)
                if (isAnalyzing) {
                    val beamX = size.width * scanProgress
                    drawLine(
                        color = GoldAccent.copy(alpha = 0.9f),
                        start = Offset(beamX, 0f),
                        end = Offset(beamX, size.height),
                        strokeWidth = 2.dp.toPx()
                    )
                }
            }
        }
    }
}

@Composable
private fun HologramTelemetryBox(
    title: String,
    valueText: String,
    subText: String,
    accentColor: Color,
    isAnalyzing: Boolean,
    flickerAlpha: Float,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.graphicsLayer {
            alpha = if (isAnalyzing) (0.72f + 0.28f * flickerAlpha) else 0.90f
        },
        shape = RoundedCornerShape(10.dp),
        color = Color(0xCC071018),
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.78f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = title, color = accentColor, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
            Text(text = valueText, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                text = subText,
                color = TextSecondary,
                fontSize = 9.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun DrawScope.drawMiniCandlesticks(
    candles: List<Candle>,
    isChoppy: Boolean,
    accent: Color
) {
    val activeCandles = if (candles.size >= 4) {
        candles
    } else {
        List(12) { idx ->
            val base = 3040.0 + sin(idx * 0.7) * 8.0 + idx * 1.1
            Candle(
                datetime = "12:0$idx",
                open = base - 1.5,
                high = base + 4.2,
                low = base - 3.8,
                close = base + if (idx % 2 == 0) 2.2 else -1.8,
                volume = 120.0
            )
        }
    }

    val minP = activeCandles.minOf { it.low }
    val maxP = activeCandles.maxOf { it.high }
    val range = (maxP - minP).coerceAtLeast(1e-5)
    val stepX = size.width / activeCandles.size.coerceAtLeast(1)
    val bodyW = (stepX * 0.56f).coerceAtLeast(3f)

    activeCandles.forEachIndexed { idx, c ->
        val cx = idx * stepX + stepX / 2f
        val yHigh = size.height - (((c.high - minP) / range).toFloat() * size.height)
        val yLow = size.height - (((c.low - minP) / range).toFloat() * size.height)
        val yOpen = size.height - (((c.open - minP) / range).toFloat() * size.height)
        val yClose = size.height - (((c.close - minP) / range).toFloat() * size.height)

        val bullish = c.close >= c.open
        val candleColor = when {
            isChoppy -> BearishRed
            bullish -> BullishGreen
            else -> BearishRed
        }
        drawLine(
            color = candleColor.copy(alpha = 0.85f),
            start = Offset(cx, yHigh),
            end = Offset(cx, yLow),
            strokeWidth = 1.3.dp.toPx()
        )
        val top = minOf(yOpen, yClose)
        val bot = maxOf(yOpen, yClose)
        drawRect(
            color = candleColor,
            topLeft = Offset(cx - bodyW / 2f, top),
            size = Size(bodyW, (bot - top).coerceAtLeast(2.2.dp.toPx()))
        )
    }

    if (isChoppy) {
        drawRect(color = BearishRed.copy(alpha = 0.14f))
    } else {
        drawLine(
            color = accent.copy(alpha = 0.3f),
            start = Offset(0f, size.height * 0.5f),
            end = Offset(size.width, size.height * 0.5f),
            strokeWidth = 1f
        )
    }
}
