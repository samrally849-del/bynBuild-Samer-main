package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.Monitor
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RemoveRedEye
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ProphecyStatus
import com.example.model.SignalDirection
import com.example.model.formatPrice
import com.example.ui.theme.BearishContainer
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BullishContainer
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.CardDark
import com.example.ui.theme.CardElevated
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
import com.example.ui.viewmodel.SciFiViewModel
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private val CyberCyan = Color(0xFF38BDF8)
private val NeonViolet = Color(0xFFA855F7)

private data class SciFiPortalTile(
    val route: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val accent: Color,
    val icon: ImageVector
)

@Composable
internal fun SciFiSubScreenTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    trailingAction: (@Composable () -> Unit)? = null
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CardDark,
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("scifi_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "رجوع",
                        tint = EmeraldTeal
                    )
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldTeal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (trailingAction != null) {
                trailingAction()
            }
        }
    }
}

@Composable
fun SciFiHubScreen(
    sciFiViewModel: SciFiViewModel,
    onNavigateRoute: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val persisted by sciFiViewModel.persistedState.collectAsStateWithLifecycle()
    val newsAlert by sciFiViewModel.newsHunterAlert.collectAsStateWithLifecycle()
    val twin by sciFiViewModel.digitalTwinProfile.collectAsStateWithLifecycle()
    val nowMillis by sciFiViewModel.nowMillis.collectAsStateWithLifecycle()
    val isLocked = persisted.timeLockState.isLocked(nowMillis)
    val resolvedProphecies = persisted.prophecies.filter { it.status != ProphecyStatus.PENDING }
    val accuracyPct = if (resolvedProphecies.isEmpty()) 0 else {
        (resolvedProphecies.count { it.status == ProphecyStatus.CORRECT } * 100) / resolvedProphecies.size
    }

    val portals = remember(accuracyPct, newsAlert.hasDanger, isLocked, persisted.vaultEntries.size) {
        listOf(
            SciFiPortalTile(
                route = "whale_map_3d",
                title = "خريطة الحيتان 3D",
                subtitle = "رادار سيولة ثلاثي الأبعاد",
                badge = "3D",
                accent = CyberCyan,
                icon = Icons.Rounded.Public
            ),
            SciFiPortalTile(
                route = "market_heatmap",
                title = "خريطة حرارة السوق",
                subtitle = "شراء/بيع فوري لكل الأزواج",
                badge = "LIVE",
                accent = BullishGreen,
                icon = Icons.Rounded.GridView
            ),
            SciFiPortalTile(
                route = "trading_floor",
                title = "غرفة التداول المؤسسية",
                subtitle = "شاشات متعددة قابلة للسحب والحجم",
                badge = "DESK",
                accent = GoldAccent,
                icon = Icons.Rounded.Monitor
            ),
            SciFiPortalTile(
                route = "prophecy_log",
                title = "سجل النبوءات (20)",
                subtitle = "تقييم دقة توقعات بيست",
                badge = "$accuracyPct%",
                accent = EmeraldTeal,
                icon = Icons.Rounded.HistoryEdu
            ),
            SciFiPortalTile(
                route = "the_vault",
                title = "خزانة الأسرار (Vault)",
                subtitle = "محمية بكلمة سر • ${persisted.vaultEntries.size} محفوظة",
                badge = "PIN",
                accent = NeonViolet,
                icon = Icons.Rounded.Lock
            ),
            SciFiPortalTile(
                route = "news_hunter",
                title = "صياد الأخبار",
                subtitle = if (newsAlert.hasDanger) "خبر خطير مرصود!" else "مراقبة Fed / War / Crash",
                badge = if (newsAlert.hasDanger) "ALERT" else "SAFE",
                accent = if (newsAlert.hasDanger) BearishRed else EmeraldTeal,
                icon = Icons.Rounded.Newspaper
            ),
            SciFiPortalTile(
                route = "the_dream",
                title = "الحلم (النمو التراكمي)",
                subtitle = "منحنى الرصيد المتوقع لـ 12 شهراً",
                badge = "1Y",
                accent = GoldAccent,
                icon = Icons.Rounded.RocketLaunch
            ),
            SciFiPortalTile(
                route = "digital_twin",
                title = "التوأم الرقمي",
                subtitle = twin.emotionalState.arabicLabel,
                badge = "${twin.emotionalRiskScore}%",
                accent = CyberCyan,
                icon = Icons.Rounded.Psychology
            ),
            SciFiPortalTile(
                route = "the_oracle",
                title = "البصيرة (The Oracle)",
                subtitle = "احتمالات المسار الصاعد والهابط",
                badge = "AI",
                accent = NeonViolet,
                icon = Icons.Rounded.AutoGraph
            ),
            SciFiPortalTile(
                route = "time_lock",
                title = "القفل الزمني (24 ساعة)",
                subtitle = if (isLocked) "مقفل لحمايتك الآن" else "خسائر متتالية: ${persisted.timeLockState.consecutiveLosses}/3",
                badge = if (isLocked) "LOCKED" else "GUARD",
                accent = if (isLocked) BearishRed else NeutralAmber,
                icon = Icons.Rounded.LockClock
            ),
            SciFiPortalTile(
                route = "live_chart",
                title = "عين الصقر (Eagle Eye)",
                subtitle = "الأشعة السينية لسيولة Dark Pools على الشارت",
                badge = "X-RAY",
                accent = CyberCyan,
                icon = Icons.Rounded.RemoveRedEye
            ),
            SciFiPortalTile(
                route = "ai_command_center",
                title = "العين الساهرة (بيست)",
                subtitle = "مراقبة صفقاتك المفتوحة والتنبيه الفوري",
                badge = "EYE",
                accent = BullishGreen,
                icon = Icons.Rounded.Visibility
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("scifi_hub_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CardDark,
                    border = BorderStroke(1.3.dp, BorderGlow)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "غرفة المستقبل",
                                tint = EmeraldTeal,
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = "غرفة المستقبل • منصة BEAST Sci-Fi",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Text(
                            text = "12 منظومة تحليل متقدمة مدعومة ببيانات السوق الحية وفلاتر الأمان السبعة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            items(portals.chunked(2)) { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { tile ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 122.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onNavigateRoute(tile.route) }
                                .testTag("scifi_tile_${tile.route}"),
                            shape = RoundedCornerShape(18.dp),
                            color = CardDark,
                            border = BorderStroke(1.1.dp, tile.accent.copy(alpha = 0.55f))
                        ) {
                            Column(
                                modifier = Modifier.padding(13.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = tile.accent.copy(alpha = 0.16f)
                                    ) {
                                        Box(
                                            modifier = Modifier.size(36.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = tile.icon,
                                                contentDescription = tile.title,
                                                tint = tile.accent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = tile.accent.copy(alpha = 0.15f),
                                        border = BorderStroke(1.dp, tile.accent.copy(alpha = 0.6f))
                                    ) {
                                        Text(
                                            text = tile.badge,
                                            style = NumericTextStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold),
                                            color = tile.accent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = tile.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = tile.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun WhaleMap3DScreen(
    sciFiViewModel: SciFiViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val nodes by sciFiViewModel.whaleNodes.collectAsStateWithLifecycle()

    var yawAngle by remember { mutableFloatStateOf(0.4f) }
    var pitchAngle by remember { mutableFloatStateOf(0.28f) }

    val pulse = rememberInfiniteTransition(label = "whale_3d_pulse")
    val autoSpin by pulse.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(18_000, easing = LinearEasing)),
        label = "whale_spin"
    )
    val radarGlow by pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "whale_glow"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("whale_map_3d_screen")
    ) {
        SciFiSubScreenTopBar(
            title = "خريطة الحيتان ثلاثية الأبعاد (3D)",
            subtitle = "اسحب بإصبعك لتدوير الرادار الفضائي • ${nodes.size} بؤر سيولة",
            onBack = onBack,
            trailingAction = {
                IconButton(
                    onClick = { sciFiViewModel.refreshHeatmap() },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "تحديث", tint = CyberCyan)
                }
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CardDark,
                    border = BorderStroke(1.3.dp, CyberCyan.copy(alpha = 0.65f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(310.dp)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(Color(0xFF0B2239), ObsidianBg)
                                )
                            )
                            .pointerInput(Unit) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    yawAngle += dragAmount.x * 0.008f
                                    pitchAngle = (pitchAngle + dragAmount.y * 0.006f).coerceIn(-1.1f, 1.1f)
                                }
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val radius = (minOf(size.width, size.height) * 0.40f)
                            val activeYaw = yawAngle + autoSpin * 0.35f

                            // 3D wireframe latitude/longitude ellipses
                            for (ring in 1..4) {
                                val r = radius * (ring / 4f)
                                drawCircle(
                                    color = CyberCyan.copy(alpha = 0.16f),
                                    radius = r,
                                    center = Offset(cx, cy),
                                    style = Stroke(width = 1.dp.toPx())
                                )
                            }
                            for (m in 0 until 6) {
                                val angle = activeYaw + (m * Math.PI.toFloat() / 6f)
                                val rx = radius * kotlin.math.abs(cos(angle.toDouble())).toFloat().coerceAtLeast(0.08f)
                                drawOval(
                                    color = EmeraldTeal.copy(alpha = 0.14f),
                                    topLeft = Offset(cx - rx, cy - radius),
                                    size = androidx.compose.ui.geometry.Size(rx * 2f, radius * 2f),
                                    style = Stroke(width = 1.dp.toPx())
                                )
                            }
                            // Equatorial radar plane
                            drawOval(
                                color = CyberCyan.copy(alpha = 0.28f),
                                topLeft = Offset(cx - radius, cy - radius * 0.35f),
                                size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 0.7f),
                                style = Stroke(width = 1.2.dp.toPx())
                            )

                            // Project 3D whale liquidity nodes with perspective & z-sorting
                            val projected = nodes.map { node ->
                                val cosY = cos(activeYaw.toDouble())
                                val sinY = sin(activeYaw.toDouble())
                                val rx = node.x * cosY - node.z * sinY
                                val rz = node.x * sinY + node.z * cosY

                                val cosP = cos(pitchAngle.toDouble())
                                val sinP = sin(pitchAngle.toDouble())
                                val ry = node.y * cosP - rz * sinP
                                val finalZ = node.y * sinP + rz * cosP

                                val depthScale = (1.9f / (2.5f - finalZ.toFloat())).coerceIn(0.45f, 1.45f)
                                val sx = cx + (rx.toFloat() * radius * depthScale)
                                val sy = cy - (ry.toFloat() * radius * depthScale)
                                Triple(node, Offset(sx, sy), depthScale to finalZ.toFloat())
                            }.sortedBy { it.third.second }

                            projected.forEach { (node, pos, scaleZ) ->
                                val scale = scaleZ.first
                                val nodeColor = if (node.isBullishPool) BullishGreen else BearishRed
                                val dotRadius = (7.dp.toPx() + 9.dp.toPx() * node.intensity) * scale
                                drawLine(
                                    color = nodeColor.copy(alpha = 0.22f),
                                    start = Offset(cx, cy),
                                    end = pos,
                                    strokeWidth = 1.dp.toPx()
                                )
                                drawCircle(
                                    color = nodeColor.copy(alpha = 0.24f * radarGlow),
                                    radius = dotRadius * 1.9f,
                                    center = pos
                                )
                                drawCircle(
                                    color = nodeColor,
                                    radius = dotRadius,
                                    center = pos
                                )
                            }
                        }

                        Text(
                            text = "اسحب لتدوير المجسم • الأخضر: سيولة شرائية • الأحمر: سيولة بيعية",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 10.dp)
                        )
                    }
                }
            }

            items(nodes) { node ->
                val accent = if (node.isBullishPool) BullishGreen else BearishRed
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CardDark,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = node.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (node.isBullishPool) "تجمع سيولة شرائية مؤسسية" else "تجمع سيولة بيعية / تصريف",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = accent.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "$${String.format(Locale.US, "%.1f", node.volumeUsdMillions)}M",
                                style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold),
                                color = accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MarketHeatmapScreen(
    sciFiViewModel: SciFiViewModel,
    onSelectPairForSignal: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val tiles by sciFiViewModel.heatmapTiles.collectAsStateWithLifecycle()
    val isLoading by sciFiViewModel.isHeatmapLoading.collectAsStateWithLifecycle()
    val isWeekendClosed by sciFiViewModel.isScannerWeekendClosed.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("market_heatmap_screen")
    ) {
        SciFiSubScreenTopBar(
            title = "ماسح السوق وخريطة الحرارة (5 فلاتر)",
            subtitle = "تظهر الأزواج المجتازة لـ 3/5 فلاتر على الأقل • أخضر = شراء • أحمر = بيع",
            onBack = onBack,
            trailingAction = {
                IconButton(
                    onClick = { sciFiViewModel.refreshHeatmap() },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("heatmap_refresh_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "تحديث الخريطة", tint = EmeraldTeal)
                }
            }
        )

        if (isLoading && tiles.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = EmeraldTeal)
            }
        } else if (tiles.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = CardDark,
                    border = BorderStroke(1.4.dp, NeutralAmber),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scanner_blocked_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "⏸️ الفلاتر غير مكتملة",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "لا توجد أزواج مجتازة لـ 3 من أصل 5 فلاتر حالياً. اضغط تحديث لإعادة المسح.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                contentPadding = PaddingValues(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(tiles) { tile ->
                    val bgColor = when {
                        tile.strengthScore >= 50 -> Color(0xFF0D3B2B)
                        tile.strengthScore >= 18 -> BullishContainer
                        tile.strengthScore <= -50 -> Color(0xFF47121E)
                        tile.strengthScore <= -18 -> BearishContainer
                        else -> NeutralContainer
                    }
                    val borderColor = when {
                        tile.strengthScore >= 18 -> BullishGreen
                        tile.strengthScore <= -18 -> BearishRed
                        else -> NeutralAmber
                    }
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 136.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectPairForSignal(tile.symbol) }
                            .testTag("heatmap_tile_${tile.symbol}"),
                        shape = RoundedCornerShape(16.dp),
                        color = bgColor,
                        border = BorderStroke(1.3.dp, borderColor.copy(alpha = 0.8f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tile.symbol,
                                    style = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold),
                                    color = TextPrimary
                                )
                                Text(
                                    text = "${if (tile.changePct >= 0) "+" else ""}${String.format(Locale.US, "%.2f", tile.changePct)}%",
                                    style = NumericTextStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                    color = borderColor
                                )
                            }
                            Text(
                                text = formatPrice(tile.price, tile.decimals),
                                style = NumericTextStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold),
                                color = TextPrimary
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = ObsidianBg.copy(alpha = 0.65f)
                                ) {
                                    Text(
                                        text = "${tile.signalLabelArabic} (${tile.strengthScore})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = borderColor,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = when {
                                        tile.gatekeeperPassedCount >= 5 -> "✅ ${tile.gatekeeperPassedCount}/5 فلاتر"
                                        tile.gatekeeperPassedCount == 4 -> "⚠️ تنبيه (${tile.gatekeeperPassedCount}/5)"
                                        else -> "⚠️ مخاطرة متوسطة (${tile.gatekeeperPassedCount}/5)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (tile.gatekeeperPassedCount >= 5) BullishGreen else NeutralAmber,
                                    fontWeight = FontWeight.Bold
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
fun OracleScreen(
    sciFiViewModel: SciFiViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val scenario by sciFiViewModel.oracleScenario.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("oracle_screen")
    ) {
        SciFiSubScreenTopBar(
            title = "البصيرة (The Oracle)",
            subtitle = "خريطة حرارة الاحتمالات للسيناريوهات الثلاثة (صعود • هبوط • تذبذب)",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                val active = scenario
                if (active == null) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = CardDark,
                        border = BorderStroke(1.dp, BorderSubtle)
                    ) {
                        Text(
                            text = "قم بتوليد إشارة في محرك الإشارات أو مركز القيادة أولاً لعرض خريطة احتمالات البصيرة.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = CardDark,
                        border = BorderStroke(1.3.dp, NeonViolet.copy(alpha = 0.7f))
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
                                Text(
                                    text = "خريطة حرارة السيناريوهات — ${active.symbol}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = NeonViolet.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, NeonViolet)
                                ) {
                                    Text(
                                        text = "${active.upProbabilityPercent}% UP • ${active.downProbabilityPercent}% DOWN • ${active.choppyProbabilityPercent}% CHOPPY",
                                        style = NumericTextStyle.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                                        color = NeonViolet,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            // 3-Scenario Probability Distribution Heatmap Bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(22.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(ObsidianBg)
                                    .testTag("oracle_heatmap_bar")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(active.upProbabilityPercent.coerceAtLeast(5).toFloat())
                                        .fillMaxSize()
                                        .background(BullishGreen.copy(alpha = 0.85f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${active.upProbabilityPercent}%",
                                        style = NumericTextStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Black),
                                        color = ObsidianBg
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(active.choppyProbabilityPercent.coerceAtLeast(5).toFloat())
                                        .fillMaxSize()
                                        .background(NeutralAmber.copy(alpha = 0.85f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${active.choppyProbabilityPercent}%",
                                        style = NumericTextStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Black),
                                        color = ObsidianBg
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(active.downProbabilityPercent.coerceAtLeast(5).toFloat())
                                        .fillMaxSize()
                                        .background(BearishRed.copy(alpha = 0.85f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${active.downProbabilityPercent}%",
                                        style = NumericTextStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Black),
                                        color = Color.White
                                    )
                                }
                            }

                            // 3-Scenario Thermal Heatmap Matrix (Bullish / Choppy / Bearish x Short/Mid/Breakout)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(ObsidianBg)
                                    .padding(10.dp)
                                    .testTag("oracle_heatmap_matrix"),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val rows = listOf(
                                    Triple("صعود قوي (UP)", active.upProbabilityPercent, BullishGreen),
                                    Triple("تذبذب عرضي (CHOPPY)", active.choppyProbabilityPercent, NeutralAmber),
                                    Triple("هبوط قوي (DOWN)", active.downProbabilityPercent, BearishRed)
                                )
                                val factors = listOf(0.85f, 1.0f, 1.12f)
                                val horizonNames = listOf("قريب", "متوسط", "اختراق")
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Spacer(modifier = Modifier.weight(1.3f))
                                    horizonNames.forEach { hName ->
                                        Text(
                                            text = hName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                rows.forEach { (label, basePct, accent) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1.3f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        factors.forEach { mult ->
                                            val cellPct = (basePct * mult).toInt().coerceIn(4, 96)
                                            val heatAlpha = (0.16f + (cellPct / 100f) * 0.68f).coerceIn(0.16f, 0.84f)
                                            Surface(
                                                modifier = Modifier.weight(1f),
                                                shape = RoundedCornerShape(8.dp),
                                                color = accent.copy(alpha = heatAlpha),
                                                border = BorderStroke(0.8.dp, accent.copy(alpha = 0.6f))
                                            ) {
                                                Text(
                                                    text = "$cellPct%",
                                                    style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.ExtraBold),
                                                    color = if (heatAlpha > 0.55f) ObsidianBg else TextPrimary,
                                                    textAlign = TextAlign.Center,
                                                    modifier = Modifier.padding(vertical = 7.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 3-Branch Trajectory Canvas (Strong Bullish + Choppy Band + Strong Bearish)
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(ObsidianBg)
                                    .padding(14.dp)
                            ) {
                                val midY = size.height * 0.5f
                                val splitX = size.width * 0.30f
                                val upY = size.height * 0.14f
                                val downY = size.height * 0.86f
                                val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)

                                // Choppy sideways corridor band
                                val bandHalf = size.height * 0.11f
                                drawRect(
                                    color = NeutralAmber.copy(alpha = 0.14f),
                                    topLeft = Offset(splitX, midY - bandHalf),
                                    size = androidx.compose.ui.geometry.Size(size.width - splitX, bandHalf * 2f)
                                )
                                drawLine(
                                    color = NeutralAmber.copy(alpha = 0.85f),
                                    start = Offset(splitX, midY),
                                    end = Offset(size.width, midY),
                                    strokeWidth = 2.dp.toPx(),
                                    pathEffect = dash
                                )

                                // Past baseline up to now
                                drawLine(
                                    color = GoldAccent,
                                    start = Offset(0f, midY + 12f),
                                    end = Offset(splitX, midY),
                                    strokeWidth = 2.5.dp.toPx()
                                )
                                drawCircle(
                                    color = GoldAccent,
                                    radius = 5.dp.toPx(),
                                    center = Offset(splitX, midY)
                                )

                                // Glowing Bullish Probability Path
                                val upPath = Path().apply {
                                    moveTo(splitX, midY)
                                    quadraticTo(
                                        size.width * 0.65f,
                                        midY - (midY - upY) * 0.72f,
                                        size.width,
                                        upY
                                    )
                                }
                                drawPath(
                                    path = upPath,
                                    color = BullishGreen.copy(alpha = 0.28f),
                                    style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                                )
                                drawPath(
                                    path = upPath,
                                    color = BullishGreen,
                                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, pathEffect = dash)
                                )

                                // Glowing Bearish Probability Path
                                val downPath = Path().apply {
                                    moveTo(splitX, midY)
                                    quadraticTo(
                                        size.width * 0.65f,
                                        midY + (downY - midY) * 0.72f,
                                        size.width,
                                        downY
                                    )
                                }
                                drawPath(
                                    path = downPath,
                                    color = BearishRed.copy(alpha = 0.28f),
                                    style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                                )
                                drawPath(
                                    path = downPath,
                                    color = BearishRed,
                                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, pathEffect = dash)
                                )
                            }

                            // 3 Future Scenario Cards
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                    color = BullishContainer,
                                    border = BorderStroke(1.1.dp, BullishGreen)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = "صعود قوي UP",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = BullishGreen,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = "${active.upProbabilityPercent}%",
                                            style = NumericTextStyle.copy(fontSize = 19.sp, fontWeight = FontWeight.Black),
                                            color = BullishGreen
                                        )
                                        Text(
                                            text = formatPrice(active.upTargetPrice, active.decimals),
                                            style = NumericTextStyle.copy(fontSize = 11.5.sp),
                                            color = TextPrimary
                                        )
                                    }
                                }
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                    color = NeutralContainer,
                                    border = BorderStroke(1.1.dp, NeutralAmber)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = "تذبذب CHOPPY",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = NeutralAmber,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = "${active.choppyProbabilityPercent}%",
                                            style = NumericTextStyle.copy(fontSize = 19.sp, fontWeight = FontWeight.Black),
                                            color = NeutralAmber
                                        )
                                        Text(
                                            text = "${formatPrice(active.choppyLowPrice, active.decimals)}-${formatPrice(active.choppyHighPrice, active.decimals)}",
                                            style = NumericTextStyle.copy(fontSize = 10.sp),
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                    color = BearishContainer,
                                    border = BorderStroke(1.1.dp, BearishRed)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = "هبوط قوي DOWN",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = BearishRed,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = "${active.downProbabilityPercent}%",
                                            style = NumericTextStyle.copy(fontSize = 19.sp, fontWeight = FontWeight.Black),
                                            color = BearishRed
                                        )
                                        Text(
                                            text = formatPrice(active.downTargetPrice, active.decimals),
                                            style = NumericTextStyle.copy(fontSize = 11.5.sp),
                                            color = TextPrimary
                                        )
                                    }
                                }
                            }

                            Text(
                                text = active.summaryArabic,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DreamScreen(
    sciFiViewModel: SciFiViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val projection by sciFiViewModel.dreamProjection.collectAsStateWithLifecycle()
    val balance by sciFiViewModel.dreamBalanceInput.collectAsStateWithLifecycle()
    val winRate by sciFiViewModel.dreamWinRateInput.collectAsStateWithLifecycle()
    val riskPct by sciFiViewModel.dreamRiskPercentInput.collectAsStateWithLifecycle()
    val riskReward by sciFiViewModel.dreamRiskRewardInput.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("dream_screen")
    ) {
        SciFiSubScreenTopBar(
            title = "الحلم (The Dream)",
            subtitle = "منحنى النمو التراكمي للرصيد خلال 12 شهراً بالانضباط",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CardDark,
                    border = BorderStroke(1.3.dp, GoldAccent.copy(alpha = 0.7f))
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
                                    text = "الرصيد المتوقع بعد سنة",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextMuted
                                )
                                Text(
                                    text = "$${String.format(Locale.US, "%,.0f", projection.oneYearBalanceUsd)}",
                                    style = NumericTextStyle.copy(fontSize = 26.sp, fontWeight = FontWeight.ExtraBold),
                                    color = GoldAccent
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = BullishContainer,
                                border = BorderStroke(1.dp, BullishGreen)
                            ) {
                                Text(
                                    text = "+${String.format(Locale.US, "%.1f", projection.monthlyGrowthPercent)}% شهرياً",
                                    style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                    color = BullishGreen,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        // Glowing compounding equity chart
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ObsidianBg)
                                .padding(12.dp)
                        ) {
                            val pts = projection.curvePoints
                            if (pts.size < 2) return@Canvas
                            val minVal = pts.minOf { it.balanceUsd }
                            val maxVal = max(pts.maxOf { it.balanceUsd }, minVal + 1.0)
                            val span = maxVal - minVal
                            val stepX = size.width / (pts.size - 1).toFloat()

                            val linePath = Path()
                            val fillPath = Path()
                            pts.forEachIndexed { idx, p ->
                                val x = idx * stepX
                                val norm = ((p.balanceUsd - minVal) / span).toFloat()
                                val y = size.height - norm * (size.height * 0.85f) - (size.height * 0.08f)
                                if (idx == 0) {
                                    linePath.moveTo(x, y)
                                    fillPath.moveTo(x, size.height)
                                    fillPath.lineTo(x, y)
                                } else {
                                    linePath.lineTo(x, y)
                                    fillPath.lineTo(x, y)
                                }
                                if (idx == pts.lastIndex) {
                                    fillPath.lineTo(x, size.height)
                                    fillPath.close()
                                }
                            }
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(GoldAccent.copy(alpha = 0.28f), Color.Transparent)
                                )
                            )
                            drawPath(
                                path = linePath,
                                color = GoldAccent,
                                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                            )
                            pts.forEachIndexed { idx, p ->
                                val x = idx * stepX
                                val norm = ((p.balanceUsd - minVal) / span).toFloat()
                                val y = size.height - norm * (size.height * 0.85f) - (size.height * 0.08f)
                                drawCircle(
                                    color = EmeraldTeal,
                                    radius = if (idx == pts.lastIndex) 5.5.dp.toPx() else 3.dp.toPx(),
                                    center = Offset(x, y)
                                )
                            }
                        }

                        Text(
                            text = projection.summaryArabic,
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldTeal,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = CardDark,
                    border = BorderStroke(1.dp, BorderSubtle)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DreamSliderControl(
                            label = "رأس المال الابتدائي: $${balance.toInt()}",
                            value = balance.toFloat(),
                            range = 100f..25_000f,
                            onChange = { sciFiViewModel.updateDreamBalance(it.toDouble()) }
                        )
                        DreamSliderControl(
                            label = "نسبة النجاح: ${winRate.toInt()}%",
                            value = winRate.toFloat(),
                            range = 35f..85f,
                            onChange = { sciFiViewModel.updateDreamWinRate(it.toDouble()) }
                        )
                        DreamSliderControl(
                            label = "المخاطرة لكل صفقة: ${String.format(Locale.US, "%.1f", riskPct)}%",
                            value = riskPct.toFloat(),
                            range = 0.5f..4.0f,
                            onChange = { sciFiViewModel.updateDreamRiskPercent(it.toDouble()) }
                        )
                        DreamSliderControl(
                            label = "العائد للمخاطرة: 1:${String.format(Locale.US, "%.1f", riskReward)}",
                            value = riskReward.toFloat(),
                            range = 1.2f..3.5f,
                            onChange = { sciFiViewModel.updateDreamRiskReward(it.toDouble()) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DreamSliderControl(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary,
            fontWeight = FontWeight.Bold
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = GoldAccent,
                activeTrackColor = EmeraldTeal,
                inactiveTrackColor = CardElevated
            )
        )
    }
}
