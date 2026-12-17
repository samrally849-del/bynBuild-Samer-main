package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.central.CentralDecision
import com.example.data.local.BotAgentType
import com.example.data.local.BotTradeEntity
import com.example.data.local.BotTradeStatus
import com.example.domain.BotSymbolCatalog
import com.example.ui.theme.BearishContainer
import com.example.ui.theme.BearishRed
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
import com.example.ui.viewmodel.AgentRuntimeState
import com.example.ui.viewmodel.AgentStats
import com.example.ui.viewmodel.AgentStatus
import com.example.ui.viewmodel.MultiAgentBotViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MultiAgentBotScreen(
    viewModel: MultiAgentBotViewModel,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settingsFlow.collectAsStateWithLifecycle()
    val scalperState by viewModel.scalperState.collectAsStateWithLifecycle()
    val swingState by viewModel.swingState.collectAsStateWithLifecycle()
    val scalperStats by viewModel.scalperStats.collectAsStateWithLifecycle()
    val swingStats by viewModel.swingStats.collectAsStateWithLifecycle()
    val trades by viewModel.allTrades.collectAsStateWithLifecycle()
    val accountInfo by viewModel.accountInfo.collectAsStateWithLifecycle()
    val accountMessage by viewModel.accountMessage.collectAsStateWithLifecycle()
    val autonomousEnabled by viewModel.autonomousEnabled.collectAsStateWithLifecycle()
    val autonomousStatusArabic by viewModel.autonomousStatusArabic.collectAsStateWithLifecycle()
    val autonomousFilters by viewModel.autonomousFilters.collectAsStateWithLifecycle()
    val dailyLossGuard by viewModel.dailyLossGuard.collectAsStateWithLifecycle()
    val winStreakScaling by viewModel.winStreakScaling.collectAsStateWithLifecycle()
    val tradingLessons by viewModel.tradingLessons.collectAsStateWithLifecycle()
    val managedTradeNote by viewModel.managedTradeNote.collectAsStateWithLifecycle()
    val analystAgentState by viewModel.analystAgentState.collectAsStateWithLifecycle()
    val executorAgentState by viewModel.executorAgentState.collectAsStateWithLifecycle()
    val guardianAgentState by viewModel.guardianAgentState.collectAsStateWithLifecycle()
    val predictiveForecast by viewModel.predictiveForecast.collectAsStateWithLifecycle()
    val negotiationProposal by viewModel.negotiationProposal.collectAsStateWithLifecycle()
    val waitingFor85Plus by viewModel.waitingFor85Plus.collectAsStateWithLifecycle()
    val negotiationStatusMessage by viewModel.negotiationStatusMessage.collectAsStateWithLifecycle()
    val nightVisionState by viewModel.nightVisionState.collectAsStateWithLifecycle()
    val evolutionState by viewModel.evolutionState.collectAsStateWithLifecycle()
    val pendingProfitLockHalfTrade by viewModel.pendingProfitLockHalfTrade.collectAsStateWithLifecycle()
    val profitLockNote by viewModel.profitLockNote.collectAsStateWithLifecycle()
    val centralSnapshot by viewModel.centralEngineSnapshot?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(null) }

    var symbolMenuOpen by remember { mutableStateOf(false) }
    var selectedLogFilter by remember { mutableStateOf("ALL") }

    val selectedSymbolOption = remember(settings.botDerivSymbol) {
        BotSymbolCatalog.find(settings.botDerivSymbol)
    }
    val isLiveMode = settings.derivAccountMode == "LIVE"
    val filteredTrades = remember(trades, selectedLogFilter) {
        when (selectedLogFilter) {
            BotAgentType.SCALPER.name -> trades.filter { it.agentType == BotAgentType.SCALPER.name }
            BotAgentType.SWING.name -> trades.filter { it.agentType == BotAgentType.SWING.name }
            else -> trades
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 960.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Master Control & Deriv WebSocket Header Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CardDark,
                    border = BorderStroke(1.2.dp, if (isLiveMode) BearishRed.copy(alpha = 0.65f) else BorderSubtle)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = Icons.Rounded.SmartToy,
                                    contentDescription = "بوت التداول متعدد الوكلاء",
                                    tint = EmeraldTeal,
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "بوت التداول متعدد الوكلاء • Deriv",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "وكيلان مستقلان يعملان معاً عبر WebSocket API",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isLiveMode) BearishContainer else BullishContainer,
                                border = BorderStroke(1.dp, if (isLiveMode) BearishRed else BullishGreen)
                            ) {
                                Text(
                                    text = if (isLiveMode) "LIVE حقيقي" else "DEMO تجريبي",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isLiveMode) BearishRed else BullishGreen,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        // Demo/Live Switch + Symbol Picker Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ObsidianBg,
                                border = BorderStroke(1.dp, BorderSubtle),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "وضع الحساب",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted
                                        )
                                        Text(
                                            text = if (isLiveMode) "حساب حقيقي (Live)" else "حساب تجريبي (Demo)",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isLiveMode) BearishRed else BullishGreen
                                        )
                                    }
                                    Switch(
                                        checked = isLiveMode,
                                        onCheckedChange = viewModel::toggleDemoLiveMode,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = ObsidianBg,
                                            checkedTrackColor = BearishRed,
                                            uncheckedThumbColor = ObsidianBg,
                                            uncheckedTrackColor = BullishGreen
                                        ),
                                        modifier = Modifier.testTag("bot_demo_live_switch")
                                    )
                                }
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { symbolMenuOpen = true },
                                    border = BorderStroke(1.dp, BorderSubtle),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 54.dp)
                                        .testTag("bot_symbol_picker")
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("أصل التداول (Deriv)", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                        Text(
                                            text = "${selectedSymbolOption.displayName} (${selectedSymbolOption.derivSymbol})",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = GoldAccent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(Icons.Rounded.ExpandMore, contentDescription = "اختيار الرمز", tint = TextSecondary)
                                }
                                DropdownMenu(
                                    expanded = symbolMenuOpen,
                                    onDismissRequest = { symbolMenuOpen = false }
                                ) {
                                    BotSymbolCatalog.options.forEach { opt ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text("${opt.displayName} (${opt.derivSymbol})", fontWeight = FontWeight.Bold)
                                                    Text(opt.arabicSubtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                                }
                                            },
                                            onClick = {
                                                viewModel.selectBotSymbol(opt.derivSymbol)
                                                symbolMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Master Controls: Start Both / Stop Both / Verify Deriv / Settings
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = viewModel::startBothAgents,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldTeal),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("start_both_agents_btn")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = ObsidianBg)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تشغيل الوكيلين", color = ObsidianBg, fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = viewModel::stopBothAgents,
                                border = BorderStroke(1.2.dp, BearishRed),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("stop_both_agents_btn")
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null, tint = BearishRed)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("إيقاف الكل", color = BearishRed, fontWeight = FontWeight.Bold)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = viewModel::verifyDerivAccount,
                                border = BorderStroke(1.dp, BorderSubtle),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("verify_deriv_account_btn")
                            ) {
                                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("فحص حساب Deriv", color = TextPrimary)
                            }

                            OutlinedButton(
                                onClick = onNavigateToSettings,
                                border = BorderStroke(1.dp, BorderSubtle),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("bot_open_settings_btn")
                            ) {
                                Icon(Icons.Rounded.Settings, contentDescription = null, tint = EmeraldTeal, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("إعدادات التوكن وتيليجرام", color = EmeraldTeal)
                            }
                        }

                        if (!accountMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (accountInfo != null) BullishContainer else NeutralContainer,
                                border = BorderStroke(1.dp, if (accountInfo != null) BullishGreen else NeutralAmber)
                            ) {
                                Text(
                                    text = accountMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        centralSnapshot?.hiveMindReport?.let { hive ->
                            val hiveColor = when (hive.decision) {
                                CentralDecision.BUY -> BullishGreen
                                CentralDecision.SELL -> BearishRed
                                CentralDecision.WAIT -> GoldAccent
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ObsidianBg,
                                border = BorderStroke(1.dp, hiveColor.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bot_hive_mind_banner")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "🧠 العقل الجمعي (مصدر القرار الوحيد): ${hive.decision.name} • ${hive.agreeingCount}/10 (${hive.confidencePercent}%) • الشمعة ${hive.candleScore}/100",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = hiveColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = hive.decisionReasonArabic,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 1B. Autonomous AI Agent & Risk Protection Card (24/7 Demo-First)
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CardDark,
                    border = BorderStroke(
                        1.3.dp,
                        when {
                            dailyLossGuard.isHalted -> BearishRed
                            autonomousEnabled -> EmeraldTeal
                            else -> BorderSubtle
                        }
                    ),
                    modifier = Modifier.testTag("autonomous_manager_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "🤖 الوكيل المستقل (BEAST Autonomous 24/7)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldTeal
                                )
                                Text(
                                    text = "تداول تلقائي (Demo أولاً) + Break-Even + إغلاق عكس الاتجاه",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Switch(
                                checked = autonomousEnabled,
                                onCheckedChange = { enabled -> viewModel.toggleAutonomousMode(enabled, forceDemoFirst = true) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianBg,
                                    checkedTrackColor = EmeraldTeal,
                                    uncheckedThumbColor = ObsidianBg,
                                    uncheckedTrackColor = TextMuted
                                ),
                                modifier = Modifier.testTag("autonomous_mode_switch")
                            )
                        }

                        // 5% Daily Loss Circuit Breaker + 3-Win-Streak Stake Scaling Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (dailyLossGuard.isHalted) BearishContainer else ObsidianBg,
                                border = BorderStroke(1.dp, if (dailyLossGuard.isHalted) BearishRed else BorderSubtle),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("daily_loss_guard_card")
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = if (dailyLossGuard.isHalted) "🛑 قفل الحماية (5%)" else "🛡️ حد الخسارة اليومي 5%",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (dailyLossGuard.isHalted) BearishRed else GoldAccent
                                    )
                                    Text(
                                        text = dailyLossGuard.statusDetailArabic,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                    if (dailyLossGuard.isHalted) {
                                        OutlinedButton(
                                            onClick = viewModel::clearAutonomousLossHalt,
                                            border = BorderStroke(1.dp, BearishRed),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("clear_loss_halt_btn")
                                        ) {
                                            Text("فك القفل يدوياً", color = BearishRed, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (winStreakScaling.isBoostActive) BullishContainer else ObsidianBg,
                                border = BorderStroke(1.dp, if (winStreakScaling.isBoostActive) BullishGreen else BorderSubtle),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("win_streak_scaling_card")
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "📈 مضاعفة الفوز المتتالي (${winStreakScaling.multiplier}x)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (winStreakScaling.isBoostActive) BullishGreen else EmeraldTeal
                                    )
                                    Text(
                                        text = winStreakScaling.summaryArabic,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                    Text(
                                        text = "السكالبر: $${String.format(Locale.US, "%.2f", winStreakScaling.effectiveScalperStakeUsd)} • السوينغ: $${String.format(Locale.US, "%.2f", winStreakScaling.effectiveSwingStakeUsd)}",
                                        style = NumericTextStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                        color = TextPrimary
                                    )
                                }
                            }
                        }

                        Text(
                            text = managedTradeNote ?: autonomousStatusArabic,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (dailyLossGuard.isHalted) BearishRed else EmeraldTeal,
                            fontWeight = FontWeight.Medium
                        )

                        if (autonomousFilters.isNotEmpty()) {
                            Text(
                                text = "فلاتر التوافق المستقل (${autonomousFilters.count { it.passed }}/${autonomousFilters.size}): " +
                                    autonomousFilters.joinToString(" • ") { if (it.passed) "✅" else "❌" },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                    }
                }
            }

            // 1B-2. Night Vision Watchman + Evolution + Profit Lock Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = CardDark,
                    border = BorderStroke(
                        1.2.dp,
                        if (nightVisionState.signalsSuppressed || pendingProfitLockHalfTrade != null) GoldAccent else BorderSubtle
                    ),
                    modifier = Modifier.testTag("bot_sovereign_status_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "🌙 الرؤية الليلية • التطور الذاتي (الجيل ${evolutionState.generationLevel})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = GoldAccent,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (nightVisionState.signalsSuppressed) {
                                        "${com.example.domain.NIGHT_VISION_WATCHMAN_ARABIC} (${nightVisionState.sessionLabelArabic})"
                                    } else {
                                        "ثقة ≥ ${evolutionState.minConfidenceThreshold}% • ADX ≥ ${String.format(Locale.US, "%.1f", evolutionState.minAdxThreshold)} • مخاطرة ${evolutionState.riskMultiplier}x"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.setNightVisionOverride(!nightVisionState.signalsSuppressed)
                                },
                                border = BorderStroke(1.dp, GoldAccent),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("bot_night_vision_toggle_btn")
                            ) {
                                Text(
                                    text = if (nightVisionState.signalsSuppressed) "تجاوز الحارس" else "تفعيل الحارس",
                                    color = GoldAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (pendingProfitLockHalfTrade != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = GoldAccent.copy(alpha = 0.14f),
                                border = BorderStroke(1.2.dp, GoldAccent)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "🔒 قفل الأرباح (50%+): ${com.example.domain.PROFIT_LOCK_ASK_HALF_ARABIC}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = GoldAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = viewModel::confirmDerivHalfClose,
                                            colors = ButtonDefaults.buttonColors(containerColor = BullishGreen),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("bot_profit_lock_confirm_btn")
                                        ) {
                                            Text("تأمين الأرباح الآن", color = ObsidianBg, fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(
                                            onClick = viewModel::dismissDerivHalfClose,
                                            border = BorderStroke(1.dp, GoldAccent),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("bot_profit_lock_keep_btn")
                                        ) {
                                            Text("انتظار 80%", color = GoldAccent, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        } else if (!profitLockNote.isNullOrBlank()) {
                            Text(
                                text = profitLockNote.orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                color = BullishGreen,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 1C. Multi-Agent Tri-Architecture (Agent A Analyst • Agent B Executor • Agent C Guardian)
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CardDark,
                    border = BorderStroke(1.2.dp, EmeraldTeal.copy(alpha = 0.55f)),
                    modifier = Modifier.testTag("tri_agent_system_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "🧠 نظام الوكلاء الثلاثة المستقلين (A • B • C)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "المحلل (A) يولّد الإشارة • المنفّذ (B) يفتح الصفقة • الحارس (C) يحميها",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            OutlinedButton(
                                onClick = viewModel::scanTriAgentsOnce,
                                border = BorderStroke(1.dp, EmeraldTeal),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("tri_agent_scan_now_btn")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = EmeraldTeal, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("فحص الآن", color = EmeraldTeal, fontWeight = FontWeight.Bold)
                            }
                        }

                        TriAgentRoleRow(
                            snapshot = analystAgentState,
                            accentColor = EmeraldTeal,
                            modifier = Modifier.testTag("tri_agent_a_card")
                        )
                        TriAgentRoleRow(
                            snapshot = executorAgentState,
                            accentColor = GoldAccent,
                            modifier = Modifier.testTag("tri_agent_b_card")
                        )
                        TriAgentRoleRow(
                            snapshot = guardianAgentState,
                            accentColor = BullishGreen,
                            modifier = Modifier.testTag("tri_agent_c_card")
                        )
                    }
                }
            }

            // 1D. Negotiating Agent Card (الوكيل التفاوضي)
            item {
                val activeProposal = negotiationProposal
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = if (activeProposal != null) NeutralContainer else CardDark,
                    border = BorderStroke(
                        1.3.dp,
                        when {
                            activeProposal != null -> GoldAccent
                            waitingFor85Plus -> EmeraldTeal
                            else -> BorderSubtle
                        }
                    ),
                    modifier = Modifier.testTag("negotiating_agent_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "🤝 الوكيل التفاوضي (Negotiating Agent)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = GoldAccent,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (waitingFor85Plus) EmeraldTealSoft else ObsidianBg,
                                border = BorderStroke(1.dp, if (waitingFor85Plus) EmeraldTeal else BorderSubtle)
                            ) {
                                Text(
                                    text = if (waitingFor85Plus) "الحد: 85%+" else "الحد: تفاوض 70%+",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (waitingFor85Plus) EmeraldTeal else TextSecondary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (activeProposal != null) {
                            Text(
                                text = activeProposal.promptArabic,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Text(
                                text = "${activeProposal.promptEnglish} • ${activeProposal.symbol} (${activeProposal.contractType})",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldAccent
                            )
                            if (activeProposal.predictionSummaryArabic.isNotBlank()) {
                                Text(
                                    text = "التنبؤ المرافق: ${activeProposal.predictionSummaryArabic}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = viewModel::replyNegotiationProceed,
                                    colors = ButtonDefaults.buttonColors(containerColor = BullishGreen),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("negotiation_yes_button")
                                ) {
                                    Text("نعم — نفّذ الآن (Yes)", color = ObsidianBg, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = viewModel::replyNegotiationWait,
                                    border = BorderStroke(1.2.dp, GoldAccent),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("negotiation_wait_button")
                                ) {
                                    Text("انتظار 85%+ (Wait)", color = GoldAccent, fontWeight = FontWeight.Bold)
                                }
                            }
                        } else {
                            Text(
                                text = negotiationStatusMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            if (waitingFor85Plus) {
                                OutlinedButton(
                                    onClick = viewModel::resetNegotiationThreshold,
                                    border = BorderStroke(1.dp, EmeraldTeal),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("reset_negotiation_threshold_btn")
                                ) {
                                    Text("العودة للتفاوض عند 70%–84%", color = EmeraldTeal, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // 1E. Predictive Agent Card (الوكيل التنبؤي)
            item {
                val forecast = predictiveForecast
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CardDark,
                    border = BorderStroke(1.2.dp, if (forecast != null) GoldAccent.copy(alpha = 0.6f) else BorderSubtle),
                    modifier = Modifier.testTag("predictive_agent_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "🔮 الوكيل التنبؤي (Predictive Agent)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldTeal,
                                modifier = Modifier.weight(1f)
                            )
                            if (forecast != null) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (forecast.isReversal) BearishContainer else BullishContainer,
                                    border = BorderStroke(1.dp, if (forecast.isReversal) BearishRed else BullishGreen)
                                ) {
                                    Text(
                                        text = "${forecast.probabilityPercent}%",
                                        style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                        color = if (forecast.isReversal) BearishRed else BullishGreen,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        if (forecast != null) {
                            Text(
                                text = forecast.headlineArabic,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Text(
                                text = forecast.headlineEnglish,
                                style = MaterialTheme.typography.labelMedium,
                                color = GoldAccent
                            )
                            Text(
                                text = forecast.detailArabic,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        } else {
                            Text(
                                text = "اضغط \"فحص الآن\" أعلاه ليقرأ الوكيل التنبؤي الأنماط التاريخية ويحسب احتمال الانعكاس عند أقرب مقاومة أو دعم.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                    }
                }
            }

            // 2. Two Agent Cards (Scalper 5m + Swing Trader 15m)
            item {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val sideBySide = maxWidth >= 680.dp
                    if (sideBySide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AgentDashboardCard(
                                agentState = scalperState,
                                stats = scalperStats,
                                stakeUsd = settings.scalperStakeUsd.toDouble(),
                                accentColor = EmeraldTeal,
                                subtitleArabic = "فريم 5m • زخم سريع + شمعة قوية + منع اختراق كاذب",
                                frequencyBadge = "تكرار عالٍ • مبلغ منخفض",
                                onStart = { viewModel.startAgent(BotAgentType.SCALPER) },
                                onStop = { viewModel.stopAgent(BotAgentType.SCALPER) },
                                onScanOnce = { viewModel.scanAgentOnce(BotAgentType.SCALPER) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("agent_card_scalper")
                            )
                            AgentDashboardCard(
                                agentState = swingState,
                                stats = swingStats,
                                stakeUsd = settings.swingStakeUsd.toDouble(),
                                accentColor = GoldAccent,
                                subtitleArabic = "فريم 15m • اتجاه EMA 200 + ADX + صائد السيولة",
                                frequencyBadge = "تكرار أقل • مبلغ أعلى",
                                onStart = { viewModel.startAgent(BotAgentType.SWING) },
                                onStop = { viewModel.stopAgent(BotAgentType.SWING) },
                                onScanOnce = { viewModel.scanAgentOnce(BotAgentType.SWING) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("agent_card_swing")
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            AgentDashboardCard(
                                agentState = scalperState,
                                stats = scalperStats,
                                stakeUsd = settings.scalperStakeUsd.toDouble(),
                                accentColor = EmeraldTeal,
                                subtitleArabic = "فريم 5m • زخم سريع + شمعة قوية + منع اختراق كاذب",
                                frequencyBadge = "تكرار عالٍ • مبلغ منخفض",
                                onStart = { viewModel.startAgent(BotAgentType.SCALPER) },
                                onStop = { viewModel.stopAgent(BotAgentType.SCALPER) },
                                onScanOnce = { viewModel.scanAgentOnce(BotAgentType.SCALPER) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("agent_card_scalper")
                            )
                            AgentDashboardCard(
                                agentState = swingState,
                                stats = swingStats,
                                stakeUsd = settings.swingStakeUsd.toDouble(),
                                accentColor = GoldAccent,
                                subtitleArabic = "فريم 15m • اتجاه EMA 200 + ADX + صائد السيولة",
                                frequencyBadge = "تكرار أقل • مبلغ أعلى",
                                onStart = { viewModel.startAgent(BotAgentType.SWING) },
                                onStop = { viewModel.stopAgent(BotAgentType.SWING) },
                                onScanOnce = { viewModel.scanAgentOnce(BotAgentType.SWING) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("agent_card_swing")
                            )
                        }
                    }
                }
            }

            // 2B. Learning from Mistakes (دروس بيست من الخسائر)
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = CardDark,
                    border = BorderStroke(1.2.dp, BorderSubtle),
                    modifier = Modifier.testTag("learning_lessons_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "🎓 التعلم من الأخطاء (Beast Lessons)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = GoldAccent
                                )
                                Text(
                                    text = "تحليل تلقائي لسبب كل صفقة خاسرة لتجنبه مستقبلاً",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            if (tradingLessons.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = viewModel::clearTradingLessons,
                                    border = BorderStroke(1.dp, BorderSubtle),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("مسح", color = TextSecondary)
                                }
                            }
                        }
                        if (tradingLessons.isEmpty()) {
                            Text(
                                text = "لا توجد خسائر محلّلة بعد — في حال خسارة أي صفقة سيشرح بيست السبب هنا (أخبار، تذبذب ADX، أو عكس الاتجاه).",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        } else {
                            tradingLessons.take(5).forEach { lesson ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = ObsidianBg,
                                    border = BorderStroke(1.dp, NeutralAmber.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = "${lesson.symbol} (${lesson.contractType}) • ${lesson.timestampLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = GoldAccent,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = lesson.lessonArabic,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Trade Log Header & Filter Bar
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = CardDark,
                    border = BorderStroke(1.2.dp, BorderSubtle),
                    modifier = Modifier.testTag("trade_log_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "سجل الصفقات (Trade Log)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "محفوظ تلقائياً في قاعدة البيانات المحلية (${trades.size} صفقة)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }

                            if (trades.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = viewModel::clearTradeHistory,
                                    border = BorderStroke(1.dp, BorderSubtle),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "مسح السجل", tint = BearishRed, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("مسح", color = BearishRed)
                                }
                            }
                        }

                        // Filter Chips
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "ALL" to "الكل",
                                BotAgentType.SCALPER.name to "السكالبر 5m",
                                BotAgentType.SWING.name to "السوينغ 15m"
                            ).forEach { (key, label) ->
                                val selected = selectedLogFilter == key
                                Surface(
                                    onClick = { selectedLogFilter = key },
                                    shape = RoundedCornerShape(50),
                                    color = if (selected) EmeraldTealSoft else ObsidianBg,
                                    border = BorderStroke(1.dp, if (selected) EmeraldTeal else BorderSubtle),
                                    modifier = Modifier.heightIn(min = 40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) EmeraldTeal else TextSecondary
                                        )
                                    }
                                }
                            }
                        }

                        if (filteredTrades.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ObsidianBg,
                                border = BorderStroke(1.dp, BorderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.Rounded.Timeline, contentDescription = null, tint = TextMuted, modifier = Modifier.size(32.dp))
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "لا توجد صفقات مسجلة بعد",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "شغّل الوكيلين بعد إدخال Deriv App ID و Token لتنفيذ صفقات CALL/PUT تلقائياً وحفظها هنا.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                }
                            }
                        } else {
                            TradeLogTableHeader()
                        }
                    }
                }
            }

            if (filteredTrades.isNotEmpty()) {
                items(filteredTrades, key = { it.id }) { trade ->
                    TradeLogRowCard(trade = trade)
                }
            }
        }
    }
}

@Composable
private fun AgentDashboardCard(
    agentState: AgentRuntimeState,
    stats: AgentStats,
    stakeUsd: Double,
    accentColor: Color,
    subtitleArabic: String,
    frequencyBadge: String,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onScanOnce: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColor = when (agentState.status) {
        AgentStatus.SCANNING -> EmeraldTeal
        AgentStatus.IN_TRADE -> GoldAccent
        AgentStatus.ERROR -> BearishRed
        AgentStatus.STOPPED -> TextMuted
    }
    val pnlColor = if (stats.netPnlUsd >= 0.0) BullishGreen else BearishRed
    val pnlFormatted = "${if (stats.netPnlUsd >= 0.0) "+" else ""}$${String.format(Locale.US, "%.2f", stats.netPnlUsd)}"

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = CardDark,
        border = BorderStroke(1.3.dp, if (agentState.isRunning) accentColor.copy(alpha = 0.7f) else BorderSubtle),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = agentState.agentType.arabicTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = subtitleArabic,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, statusColor)
                ) {
                    Text(
                        text = agentState.status.arabicLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Stake + Frequency Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = frequencyBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                Text(
                    text = "قيمة الصفقة: $${String.format(Locale.US, "%.2f", stakeUsd)}",
                    style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    color = accentColor
                )
            }

            // 4 Core Metrics: Total Trades, Wins, Losses, P/L
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatCell("الصفقات", stats.totalTrades.toString(), TextPrimary, Modifier.weight(1f))
                StatCell("الربح", stats.wins.toString(), BullishGreen, Modifier.weight(1f))
                StatCell("الخسارة", stats.losses.toString(), BearishRed, Modifier.weight(1f))
                StatCell("P/L", pnlFormatted, pnlColor, Modifier.weight(1.2f))
            }

            // Live 3 Filters Status
            if (agentState.lastFilters.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, BorderSubtle)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        agentState.lastFilters.forEach { f ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = if (f.passed) BullishGreen else BearishRed,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = f.nameArabic,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = f.detailArabic,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (f.passed) BullishGreen else TextMuted
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = agentState.statusDetailArabic,
                style = MaterialTheme.typography.bodySmall,
                color = if (agentState.status == AgentStatus.ERROR) BearishRed else TextSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (agentState.isRunning) {
                    OutlinedButton(
                        onClick = onStop,
                        border = BorderStroke(1.2.dp, BearishRed),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, tint = BearishRed, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("إيقاف", color = BearishRed, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = onStart,
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = ObsidianBg, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تشغيل", color = ObsidianBg, fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = onScanOnce,
                    border = BorderStroke(1.dp, BorderSubtle),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("فحص الآن", color = TextPrimary)
                }
            }
        }
    }
}

@Composable
private fun StatCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CardElevated,
        border = BorderStroke(0.8.dp, BorderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                color = valueColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TradeLogTableHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("الوقت", modifier = Modifier.width(68.dp), style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text("الوكيل", modifier = Modifier.width(86.dp), style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text("الزوج", modifier = Modifier.width(96.dp), style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text("النوع", modifier = Modifier.width(56.dp), style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text("المبلغ", modifier = Modifier.width(64.dp), style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text("الدخول", modifier = Modifier.width(76.dp), style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text("الحالة", modifier = Modifier.width(76.dp), style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text("P/L", modifier = Modifier.width(76.dp), style = MaterialTheme.typography.labelSmall, color = TextMuted)
    }
}

@Composable
private fun TradeLogRowCard(trade: BotTradeEntity) {
    val sdf = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
    val timeText = sdf.format(Date(trade.openedAtMillis))
    val isScalper = trade.agentType == BotAgentType.SCALPER.name
    val isCall = trade.contractType == "CALL"
    val statusEnum = runCatching { BotTradeStatus.valueOf(trade.status) }.getOrNull() ?: BotTradeStatus.OPEN
    val statusColor = when (statusEnum) {
        BotTradeStatus.WIN -> BullishGreen
        BotTradeStatus.LOSS -> BearishRed
        BotTradeStatus.OPEN -> GoldAccent
        BotTradeStatus.ERROR -> TextMuted
    }
    val pnlStr = "${if (trade.pnlUsd >= 0) "+" else ""}$${String.format(Locale.US, "%.2f", trade.pnlUsd)}"

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardDark,
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(timeText, modifier = Modifier.width(68.dp), style = NumericTextStyle.copy(fontSize = 12.sp), color = TextSecondary)
                Text(
                    text = if (isScalper) "Scalper 5m" else "Swing 15m",
                    modifier = Modifier.width(86.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isScalper) EmeraldTeal else GoldAccent
                )
                Text(
                    text = "${trade.symbol} (${trade.accountMode})",
                    modifier = Modifier.width(96.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = trade.contractType,
                    modifier = Modifier.width(56.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isCall) BullishGreen else BearishRed
                )
                Text(
                    text = "$${String.format(Locale.US, "%.2f", trade.stakeUsd)}",
                    modifier = Modifier.width(64.dp),
                    style = NumericTextStyle.copy(fontSize = 12.sp),
                    color = TextPrimary
                )
                Text(
                    text = String.format(Locale.US, "%.2f", trade.entryPrice),
                    modifier = Modifier.width(76.dp),
                    style = NumericTextStyle.copy(fontSize = 12.sp),
                    color = TextSecondary
                )
                Text(
                    text = statusEnum.arabicLabel,
                    modifier = Modifier.width(76.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = statusColor
                )
                Text(
                    text = if (statusEnum == BotTradeStatus.OPEN) "—" else pnlStr,
                    modifier = Modifier.width(76.dp),
                    style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    color = if (statusEnum == BotTradeStatus.OPEN) TextMuted else if (trade.pnlUsd >= 0) BullishGreen else BearishRed
                )
            }
            if (trade.contractId.isNotBlank()) {
                HorizontalDivider(color = BorderSubtle.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "Contract #${trade.contractId} • ${trade.filterSummary}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TriAgentRoleRow(
    snapshot: com.example.domain.TriAgentStatusSnapshot,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianBg,
        border = BorderStroke(1.dp, if (snapshot.isActive) accentColor.copy(alpha = 0.65f) else BorderSubtle),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = snapshot.role.titleArabic,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                    Text(
                        text = snapshot.role.descriptionArabic,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accentColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, accentColor)
                ) {
                    Text(
                        text = if (snapshot.confidencePercent > 0) {
                            "${snapshot.statusLabelArabic} • ${snapshot.confidencePercent}%"
                        } else {
                            snapshot.statusLabelArabic
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = snapshot.detailArabic,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

