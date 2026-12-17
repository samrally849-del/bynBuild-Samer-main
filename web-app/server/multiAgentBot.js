'use strict';

const {
  calculateEmaSeries,
  computeBotRsi,
  calculateMacd,
  computeBotAtr,
  computeBotAdx
} = require('./indicatorEngine');
const {
  authorizeDerivAccount,
  fetchDerivCandlesRaw,
  placeDerivBinaryTrade,
  fetchDerivOpenContract,
  sellDerivContract
} = require('./derivClient');
const { sendTelegramMessage, evaluateNewsAndImpact } = require('./marketDataService');

const BOT_SYMBOLS = [
  { derivSymbol: 'R_100', displayName: 'Volatility 100', arabicSubtitle: 'مؤشر التقلب 100 (24/7)', decimals: 2 },
  { derivSymbol: 'R_75', displayName: 'Volatility 75', arabicSubtitle: 'مؤشر التقلب 75 (24/7)', decimals: 4 },
  { derivSymbol: 'R_50', displayName: 'Volatility 50', arabicSubtitle: 'مؤشر التقلب 50 (24/7)', decimals: 4 },
  { derivSymbol: '1HZ100V', displayName: 'Volatility 100 (1s)', arabicSubtitle: 'التقلب السريع 100 (1s)', decimals: 2 },
  { derivSymbol: 'frxEURUSD', displayName: 'EUR/USD', arabicSubtitle: 'اليورو / الدولار', decimals: 5 },
  { derivSymbol: 'frxGBPUSD', displayName: 'GBP/USD', arabicSubtitle: 'الباوند / الدولار', decimals: 5 },
  { derivSymbol: 'frxXAUUSD', displayName: 'XAU/USD', arabicSubtitle: 'الذهب / الدولار', decimals: 2 },
  { derivSymbol: 'cryBTCUSD', displayName: 'BTC/USD', arabicSubtitle: 'بيتكوين / دولار (24/7)', decimals: 2 }
];

function findBotSymbol(derivSymbol) {
  const clean = String(derivSymbol || '').trim().toLowerCase();
  return BOT_SYMBOLS.find((s) => s.derivSymbol.toLowerCase() === clean) || BOT_SYMBOLS[0];
}

/**
 * Agent 1 (The Scalper - 5m):
 * 1. Fast Momentum (EMA9 vs EMA21 + MACD histogram + RSI)
 * 2. Strong Candle (directional body >= 42% of range)
 * 3. Fake-Out Filter (holds above EMA20 / 3-bar low for CALL, below for PUT)
 */
function evaluateScalper5m(candles) {
  if (!Array.isArray(candles) || candles.length < 30) {
    throw new Error(`عدد شموع 5 دقائق غير كافٍ (${candles ? candles.length : 0}).`);
  }
  const closes = candles.map((c) => c.close);
  const last = candles[candles.length - 1];
  const currentPrice = last.close;
  const ema9 = calculateEmaSeries(closes, 9).slice(-1)[0];
  const ema20 = calculateEmaSeries(closes, 20).slice(-1)[0];
  const ema21 = calculateEmaSeries(closes, 21).slice(-1)[0];
  const rsi14 = computeBotRsi(closes, 14);
  const macd = calculateMacd(closes);
  const atr14 = Math.max(computeBotAtr(candles, 14), currentPrice * 0.0003);

  const bullMomentum = ema9 > ema21 && macd.histogram >= 0 && rsi14 >= 45 && rsi14 <= 78;
  const bearMomentum = ema9 < ema21 && macd.histogram <= 0 && rsi14 >= 22 && rsi14 <= 55;

  let candidateType = null;
  if (bullMomentum) candidateType = 'CALL';
  else if (bearMomentum) candidateType = 'PUT';
  else if (ema9 >= ema21 && last.close > last.open) candidateType = 'CALL';
  else if (ema9 < ema21 && last.close < last.open) candidateType = 'PUT';

  const momentumPassed =
    (candidateType === 'CALL' && bullMomentum) || (candidateType === 'PUT' && bearMomentum);

  const range = Math.max(last.high - last.low, atr14 * 0.1);
  const body = Math.abs(last.close - last.open);
  const bodyRatio = body / range;
  const strongCandlePassed =
    candidateType === 'CALL'
      ? last.close > last.open && bodyRatio >= 0.42
      : candidateType === 'PUT'
      ? last.close < last.open && bodyRatio >= 0.42
      : false;

  const prior3 = candles.slice(Math.max(0, candles.length - 4), candles.length - 1);
  const prev3High = prior3.length ? Math.max(...prior3.map((c) => c.high)) : last.high;
  const prev3Low = prior3.length ? Math.min(...prior3.map((c) => c.low)) : last.low;
  const fakeOutPassed =
    candidateType === 'CALL'
      ? currentPrice > ema20 || currentPrice >= prev3Low
      : candidateType === 'PUT'
      ? currentPrice < ema20 || currentPrice <= prev3High
      : false;

  const shouldExecute = Boolean(candidateType && momentumPassed && strongCandlePassed && fakeOutPassed);
  const filters = [
    {
      nameArabic: 'الزخم السريع (Fast Momentum 5m)',
      passed: momentumPassed,
      detailArabic: `RSI ${Math.round(rsi14)} • EMA9 ${ema9 > ema21 ? '>' : '<'} EMA21`
    },
    {
      nameArabic: 'شمعة قوية (Strong Candle)',
      passed: strongCandlePassed,
      detailArabic: `جسم الشمعة ${Math.round(bodyRatio * 100)}%`
    },
    {
      nameArabic: 'مانع الاختراق الكاذب (Fake-Out)',
      passed: fakeOutPassed,
      detailArabic: fakeOutPassed ? 'اختراق نظيف' : 'اشتباه اختراق كاذب'
    }
  ];

  const passedCount = filters.filter((f) => f.passed).length;
  return {
    contractType: shouldExecute ? candidateType : null,
    shouldExecute,
    currentPrice,
    filters,
    summaryArabic: shouldExecute
      ? `إشارة ${candidateType} مؤكدة على 5m (تطابق 3/3 فلاتر السكالبر)`
      : `انتظار اكتمال فلاتر السكالبر (${passedCount}/3)`
  };
}

/**
 * Agent 2 (The Swing Trader - 15m):
 * 1. EMA 200 Trend
 * 2. ADX >= 18 + DI alignment
 * 3. Stop-Hunt Wick Filter
 */
function evaluateSwing15m(candles) {
  if (!Array.isArray(candles) || candles.length < 30) {
    throw new Error(`عدد شموع 15 دقيقة غير كافٍ (${candles ? candles.length : 0}).`);
  }
  const closes = candles.map((c) => c.close);
  const last = candles[candles.length - 1];
  const currentPrice = last.close;
  const ema200 = calculateEmaSeries(closes, Math.min(200, closes.length)).slice(-1)[0];
  const adx = computeBotAdx(candles, 14);
  const atr14 = Math.max(computeBotAtr(candles, 14), currentPrice * 0.0005);

  const candidateType = currentPrice > ema200 ? 'CALL' : currentPrice < ema200 ? 'PUT' : null;
  const ema200Passed =
    (candidateType === 'CALL' && currentPrice > ema200) ||
    (candidateType === 'PUT' && currentPrice < ema200);

  const adxPassed =
    candidateType === 'CALL'
      ? adx.adx >= 18 && adx.plusDi >= adx.minusDi
      : candidateType === 'PUT'
      ? adx.adx >= 18 && adx.minusDi >= adx.plusDi
      : false;

  const body = Math.max(Math.abs(last.close - last.open), atr14 * 0.08);
  const upperWick = Math.max(0, last.high - Math.max(last.open, last.close));
  const lowerWick = Math.max(0, Math.min(last.open, last.close) - last.low);
  const maxAllowed = Math.max(body * 2.2, atr14 * 0.85);
  const stopHuntPassed =
    candidateType === 'CALL'
      ? upperWick <= maxAllowed
      : candidateType === 'PUT'
      ? lowerWick <= maxAllowed
      : false;

  const shouldExecute = Boolean(candidateType && ema200Passed && adxPassed && stopHuntPassed);
  const filters = [
    {
      nameArabic: 'اتجاه EMA 200 (15m)',
      passed: ema200Passed,
      detailArabic: currentPrice > ema200 ? 'السعر أعلى EMA200' : 'السعر أسفل EMA200'
    },
    {
      nameArabic: 'قوة الاتجاه ADX ≥ 18',
      passed: adxPassed,
      detailArabic: `ADX ${adx.adx.toFixed(1)}`
    },
    {
      nameArabic: 'فلتر صائد السيولة (Stop-Hunt)',
      passed: stopHuntPassed,
      detailArabic: stopHuntPassed ? 'بدون ذيل رفض حاد' : 'ذيل صيد سيولة'
    }
  ];

  const passedCount = filters.filter((f) => f.passed).length;
  return {
    contractType: shouldExecute ? candidateType : null,
    shouldExecute,
    currentPrice,
    filters,
    summaryArabic: shouldExecute
      ? `إشارة ${candidateType} مؤكدة على 15m (تطابق 3/3 فلاتر السوينغ)`
      : `انتظار اكتمال فلاتر السوينغ (${passedCount}/3)`
  };
}

function createMultiAgentBotManager(db) {
  const autonomous = require('./autonomousAgent');

  const agents = {
    SCALPER: {
      agentType: 'SCALPER',
      titleArabic: 'الوكيل 1 • السكالبر',
      timeframe: '5m',
      granularitySec: 300,
      durationMinutes: 5,
      intervalMs: 12000,
      isRunning: false,
      status: 'STOPPED',
      statusLabelArabic: 'متوقف',
      statusDetailArabic: 'جاهز للتشغيل على Deriv WebSocket',
      lastPrice: null,
      lastFilters: [],
      lastCandles: [],
      movedToBreakEven: false,
      activeContractId: null,
      timer: null
    },
    SWING: {
      agentType: 'SWING',
      titleArabic: 'الوكيل 2 • متداول السوينغ',
      timeframe: '15m',
      granularitySec: 900,
      durationMinutes: 15,
      intervalMs: 25000,
      isRunning: false,
      status: 'STOPPED',
      statusLabelArabic: 'متوقف',
      statusDetailArabic: 'جاهز للتشغيل على Deriv WebSocket',
      lastPrice: null,
      lastFilters: [],
      lastCandles: [],
      movedToBreakEven: false,
      activeContractId: null,
      timer: null
    },
    AUTONOMOUS: {
      agentType: 'AUTONOMOUS',
      titleArabic: 'الوكيل المستقل 24/7 • BEAST AI',
      timeframe: '5m/15m',
      granularitySec: 300,
      durationMinutes: 5,
      intervalMs: 15000,
      isRunning: false,
      status: 'STOPPED',
      statusLabelArabic: 'متوقف',
      statusDetailArabic: 'الوضع المستقل جاهز (DEMO أولاً لحماية الحساب)',
      lastPrice: null,
      lastFilters: [],
      lastCandles: [],
      movedToBreakEven: false,
      activeContractId: null,
      timer: null
    }
  };

  let lastAccountInfo = null;
  const monitorTimers = new Map();

  async function notifyTelegram(text) {
    const cfg = db.getBotSettings();
    if (!cfg.telegramBotToken || !cfg.telegramChatId) return;
    try {
      await sendTelegramMessage(cfg.telegramBotToken, cfg.telegramChatId, text);
    } catch (_) {
      // Do not crash trade execution on Telegram network errors
    }
  }

  function evaluateAndPersistRiskState({ triggerTelegramIfTripped = true } = {}) {
    const cfg = db.getBotSettings();
    const trades = db.listTrades(500);
    const balanceUsd = lastAccountInfo && Number(lastAccountInfo.balance) > 0 ? Number(lastAccountInfo.balance) : 100;
    const dailyLossGuard = autonomous.evaluateDailyLossGuard(
      trades,
      balanceUsd,
      Date.now(),
      cfg.autonomousHaltedUntilMs || 0
    );
    const winStreakScaling = autonomous.evaluateWinStreakScaling(
      trades,
      cfg.scalperStakeUsd,
      cfg.swingStakeUsd
    );

    if (dailyLossGuard.isHalted) {
      const updates = {};
      if (dailyLossGuard.haltedUntilMs > (cfg.autonomousHaltedUntilMs || 0)) {
        updates.autonomousHaltedUntilMs = dailyLossGuard.haltedUntilMs;
      }
      if (cfg.autonomousModeEnabled) {
        updates.autonomousModeEnabled = false;
      }
      const shouldSendAlert =
        triggerTelegramIfTripped && cfg.autonomousDailyLossNotifiedDay !== dailyLossGuard.dayKeyUtc;
      if (shouldSendAlert) {
        updates.autonomousDailyLossNotifiedDay = dailyLossGuard.dayKeyUtc;
      }
      if (Object.keys(updates).length > 0) {
        db.saveBotSettings(updates);
      }

      ['SCALPER', 'SWING', 'AUTONOMOUS'].forEach((k) => {
        const ag = agents[k];
        if (!ag) return;
        ag.isRunning = false;
        if (ag.timer) {
          clearInterval(ag.timer);
          ag.timer = null;
        }
        ag.status = 'STOPPED';
        ag.statusLabelArabic = 'متوقف (حماية 5%)';
        ag.statusDetailArabic = dailyLossGuard.telegramAlertText;
      });

      if (shouldSendAlert) {
        notifyTelegram(autonomous.TELEGRAM_DAILY_LOSS_5_PERCENT_ALERT);
      }
    }

    return { cfg: db.getBotSettings(), dailyLossGuard, winStreakScaling, balanceUsd };
  }

  function startMonitor(tradeId, contractId, agentKey) {
    if (monitorTimers.has(tradeId)) {
      clearInterval(monitorTimers.get(tradeId));
    }
    const agent = agents[agentKey];
    agent.movedToBreakEven = false;
    let movedToBreakEven = false;
    let earlyCloseRequested = false;
    let attempts = 0;
    const maxAttempts = agent.durationMinutes * 12 + 24;

    const handle = setInterval(async () => {
      attempts++;
      if (attempts > maxAttempts) {
        clearInterval(handle);
        monitorTimers.delete(tradeId);
        agent.activeContractId = null;
        if (agent.isRunning) {
          agent.status = 'SCANNING';
          agent.statusLabelArabic = 'يفحص السوق...';
        }
        return;
      }

      try {
        const cfg = db.getBotSettings();
        const outcome = await fetchDerivOpenContract({
          appId: cfg.derivAppId,
          apiToken: cfg.derivApiToken,
          contractId
        });

        if (!outcome.isSold) {
          const trade = db.listTrades(60).find((t) => t.id === tradeId);
          if (
            trade &&
            Array.isArray(agent.lastCandles) &&
            agent.lastCandles.length >= 6 &&
            outcome.currentSpot > 0 &&
            outcome.entrySpot > 0
          ) {
            const mgmt = autonomous.evaluateOpenTradeManagement({
              contractType: trade.contractType,
              entryPrice: outcome.entrySpot,
              currentSpot: outcome.currentSpot,
              latestCandles: agent.lastCandles,
              alreadyMovedToBreakEven: movedToBreakEven
            });
            if (mgmt.shouldMoveToBreakEven) {
              movedToBreakEven = true;
              agent.movedToBreakEven = true;
              agent.statusDetailArabic = `🛡️ نقل الوقف لنقطة التعادل (Break-Even @ ${outcome.entrySpot})`;
            }
            if (mgmt.shouldCloseEarly && !earlyCloseRequested && outcome.isValidToSell) {
              earlyCloseRequested = true;
              agent.statusDetailArabic = mgmt.reversalReasonArabic;
              try {
                await sellDerivContract({
                  appId: cfg.derivAppId,
                  apiToken: cfg.derivApiToken,
                  contractId
                });
                await notifyTelegram(
                  `🛡️ الوكيل المستقل (BEAST): ${mgmt.reversalReasonArabic}\n📌 العقد: ${contractId}`
                );
              } catch (_) {
                earlyCloseRequested = false;
              }
            }
          }
          return;
        }

        clearInterval(handle);
        monitorTimers.delete(tradeId);
        const isWin = outcome.status === 'won' || outcome.profit >= 0;
        const status = isWin ? 'WIN' : 'LOSS';
        db.updateTradeOutcome({
          id: tradeId,
          status,
          pnlUsd: outcome.profit,
          exitPrice: outcome.exitSpot,
          entryPrice: outcome.entrySpot
        });
        agent.activeContractId = null;
        agent.movedToBreakEven = false;
        agent.status = agent.isRunning ? 'SCANNING' : 'STOPPED';
        agent.statusLabelArabic = agent.isRunning ? 'يفحص السوق...' : 'متوقف';
        agent.statusDetailArabic = isWin
          ? `أغلقت الصفقة بربح +$${outcome.profit.toFixed(2)}`
          : `أغلقت الصفقة بخسارة $${outcome.profit.toFixed(2)}`;

        const trade = db.listTrades(60).find((t) => t.id === tradeId);
        if (!isWin) {
          let nearNews = false;
          try {
            const newsEval = await evaluateNewsAndImpact({
              symbol: trade?.symbol || cfg.derivSymbol,
              shieldEnabled: true,
              candles: agent.lastCandles || []
            });
            nearNews = newsEval?.status === 'LOCKED_IMMINENT';
          } catch (_) {}
          const lesson = autonomous.analyzeLossLesson({
            symbol: trade?.symbol || cfg.derivSymbol,
            contractType: trade?.contractType || 'CALL',
            pnlUsd: outcome.profit,
            entryPrice: outcome.entrySpot || trade?.entryPrice || 0,
            candles: agent.lastCandles || [],
            nearNews,
            filterSummary: trade?.filterSummary || ''
          });
          db.insertLesson(lesson);
        }

        const pnlTxt = `${outcome.profit >= 0 ? '+' : ''}$${outcome.profit.toFixed(2)}`;
        await notifyTelegram(
          [
            `${isWin ? '✅ إغلاق صفقة رابحة!' : '❌ إغلاق صفقة خاسرة'} — بوت Deriv`,
            `⚡ الوكيل: ${agent.titleArabic} (${agent.timeframe})`,
            `📌 الزوج: ${trade?.symbol || cfg.derivSymbol} • النوع: ${trade?.contractType || ''} (${trade?.accountMode || cfg.accountMode})`,
            `💰 صافي الربح/الخسارة (P/L): ${pnlTxt}`,
            `🏁 سعر الإغلاق: ${outcome.exitSpot}`,
            `🆔 رقم العقد: ${contractId}`
          ].join('\n')
        );

        evaluateAndPersistRiskState({ triggerTelegramIfTripped: true });
      } catch (_) {
        // Retry on next poll tick
      }
    }, 5000);

    monitorTimers.set(tradeId, handle);
  }

  async function runAutonomousCycle() {
    const agent = agents.AUTONOMOUS;
    if (!agent) return;
    const { cfg, dailyLossGuard, winStreakScaling } = evaluateAndPersistRiskState({
      triggerTelegramIfTripped: true
    });
    if (dailyLossGuard.isHalted) {
      return;
    }
    if (agent.activeContractId) {
      agent.status = 'IN_TRADE';
      agent.statusLabelArabic = 'يدير صفقة مستقلة ⚡';
      return;
    }

    const sym = findBotSymbol(cfg.derivSymbol);
    agent.status = 'SCANNING';
    agent.statusLabelArabic = 'مراقبة 24/7...';
    agent.statusDetailArabic = `يفحص تطابق 8 شروط على ${sym.displayName} (${cfg.accountMode})...`;

    try {
      const [candles5m, candles15m] = await Promise.all([
        fetchDerivCandlesRaw({
          derivSymbol: sym.derivSymbol,
          granularitySec: 300,
          count: 120,
          appId: cfg.derivAppId,
          apiToken: cfg.derivApiToken
        }),
        fetchDerivCandlesRaw({
          derivSymbol: sym.derivSymbol,
          granularitySec: 900,
          count: 220,
          appId: cfg.derivAppId,
          apiToken: cfg.derivApiToken
        })
      ]);

      let newsDanger = false;
      try {
        const newsEval = await evaluateNewsAndImpact({
          symbol: sym.displayName,
          shieldEnabled: true,
          candles: candles15m
        });
        newsDanger = newsEval?.status === 'LOCKED_IMMINENT';
      } catch (_) {}

      const decision = autonomous.evaluateAutonomousConfluence(candles5m, candles15m, { newsDanger });
      agent.lastCandles = candles5m;
      agent.lastPrice = decision.currentPrice;
      agent.lastFilters = decision.filters;
      agent.statusDetailArabic = decision.summaryArabic;

      if (decision.shouldExecute && decision.contractType) {
        if (!cfg.derivApiToken) {
          agent.status = 'ERROR';
          agent.statusLabelArabic = 'بانتظار التوكن';
          agent.statusDetailArabic = `تم رصد ${decision.passedChecks}/${decision.totalChecks} شروط (${decision.contractType}) — أدخل Deriv API Token للتنفيذ التلقائي.`;
          return;
        }
        const stake = autonomous.computeDynamicStake(
          cfg.autonomousStakeUsd || cfg.scalperStakeUsd || 1.0,
          winStreakScaling.consecutiveWins
        );
        const opened = await placeDerivBinaryTrade({
          appId: cfg.derivAppId,
          apiToken: cfg.derivApiToken,
          expectedDemoMode: cfg.accountMode !== 'LIVE',
          derivSymbol: sym.derivSymbol,
          contractType: decision.contractType,
          stakeUsd: stake,
          durationMinutes: agent.durationMinutes
        });

        const accountMode = opened.isVirtual ? 'DEMO' : 'LIVE';
        const entryPrice = opened.entrySpot > 0 ? opened.entrySpot : decision.currentPrice;
        const filterSummary = decision.filters.map((f) => `${f.nameArabic}: ${f.passed ? '✅' : '❌'}`).join(' | ');
        const tradeId = db.insertTrade({
          agentType: 'AUTONOMOUS',
          accountMode,
          symbol: sym.displayName,
          derivSymbol: sym.derivSymbol,
          timeframe: agent.timeframe,
          contractType: decision.contractType,
          stakeUsd: opened.buyPrice,
          payoutUsd: opened.payout,
          entryPrice,
          status: 'OPEN',
          contractId: opened.contractId,
          filterSummary,
          openedAtMs: Date.now()
        });

        agent.activeContractId = opened.contractId;
        agent.status = 'IN_TRADE';
        agent.statusLabelArabic = 'صفقة مستقلة مفتوحة ⚡';
        agent.statusDetailArabic = `فتح تلقائي ${decision.contractType} ($${opened.buyPrice.toFixed(2)}) • ${winStreakScaling.summaryArabic}`;

        await notifyTelegram(
          [
            '🧠 الوكيل المستقل (BEAST AI) فتح صفقة تلقائياً!',
            `📌 الزوج: ${sym.displayName} • الوضع: ${accountMode}`,
            `📊 النوع: ${decision.contractType === 'CALL' ? '🟢 CALL (صعود)' : '🔴 PUT (هبوط)'}`,
            `💵 الحجم الديناميكي: $${opened.buyPrice.toFixed(2)} (مضاعفة ${winStreakScaling.multiplier}x)`,
            `🎯 الدخول: ${entryPrice} • عقد ${opened.contractId}`
          ].join('\n')
        );

        startMonitor(tradeId, opened.contractId, 'AUTONOMOUS');
      }
    } catch (err) {
      agent.status = 'ERROR';
      agent.statusLabelArabic = 'تنبيه / خطأ';
      agent.statusDetailArabic = err?.message || 'تعذر الاتصال بخادم Deriv';
    }
  }

  async function runCycle(agentKey) {
    if (agentKey === 'AUTONOMOUS') {
      return runAutonomousCycle();
    }
    const agent = agents[agentKey];
    if (!agent) return;
    const { cfg, dailyLossGuard, winStreakScaling } = evaluateAndPersistRiskState({
      triggerTelegramIfTripped: true
    });
    if (dailyLossGuard.isHalted) {
      return;
    }
    if (agent.activeContractId) {
      agent.status = 'IN_TRADE';
      agent.statusLabelArabic = 'صفقة مفتوحة ⚡';
      return;
    }

    const sym = findBotSymbol(cfg.derivSymbol);
    agent.status = 'SCANNING';
    agent.statusLabelArabic = 'يفحص السوق...';
    agent.statusDetailArabic = `جلب شموع ${sym.displayName} (${agent.timeframe}) من Deriv...`;

    try {
      const candles = await fetchDerivCandlesRaw({
        derivSymbol: sym.derivSymbol,
        granularitySec: agent.granularitySec,
        count: 220,
        appId: cfg.derivAppId,
        apiToken: cfg.derivApiToken
      });
      const decision = agentKey === 'SCALPER' ? evaluateScalper5m(candles) : evaluateSwing15m(candles);
      agent.lastCandles = candles;
      agent.lastPrice = decision.currentPrice;
      agent.lastFilters = decision.filters;
      agent.statusDetailArabic = decision.summaryArabic;

      if (decision.shouldExecute && decision.contractType) {
        if (!cfg.derivApiToken) {
          agent.status = 'ERROR';
          agent.statusLabelArabic = 'تنبيه / خطأ';
          agent.statusDetailArabic = `إشارة ${decision.contractType} جاهزة، يرجى إدخال Deriv API Token في الإعدادات.`;
          return;
        }
        const stake =
          agentKey === 'SCALPER'
            ? winStreakScaling.effectiveScalperStakeUsd
            : winStreakScaling.effectiveSwingStakeUsd;
        const opened = await placeDerivBinaryTrade({
          appId: cfg.derivAppId,
          apiToken: cfg.derivApiToken,
          expectedDemoMode: cfg.accountMode !== 'LIVE',
          derivSymbol: sym.derivSymbol,
          contractType: decision.contractType,
          stakeUsd: stake,
          durationMinutes: agent.durationMinutes
        });

        const accountMode = opened.isVirtual ? 'DEMO' : 'LIVE';
        const entryPrice = opened.entrySpot > 0 ? opened.entrySpot : decision.currentPrice;
        const filterSummary = decision.filters.map((f) => `${f.nameArabic}: ${f.passed ? '✅' : '❌'}`).join(' | ');
        const tradeId = db.insertTrade({
          agentType: agentKey,
          accountMode,
          symbol: sym.displayName,
          derivSymbol: sym.derivSymbol,
          timeframe: agent.timeframe,
          contractType: decision.contractType,
          stakeUsd: opened.buyPrice,
          payoutUsd: opened.payout,
          entryPrice,
          status: 'OPEN',
          contractId: opened.contractId,
          filterSummary,
          openedAtMs: Date.now()
        });

        agent.activeContractId = opened.contractId;
        agent.status = 'IN_TRADE';
        agent.statusLabelArabic = 'صفقة مفتوحة ⚡';
        agent.statusDetailArabic = `تم فتح ${decision.contractType} ($${opened.buyPrice.toFixed(2)}) • عقد ${opened.contractId}`;

        await notifyTelegram(
          [
            '🤖 فتح صفقة جديدة — بوت Deriv',
            `⚡ الوكيل: ${agent.titleArabic} (${agent.timeframe})`,
            `📌 الزوج: ${sym.displayName} • الوضع: ${accountMode}`,
            `📊 النوع: ${decision.contractType === 'CALL' ? '🟢 CALL (صعود)' : '🔴 PUT (هبوط)'}`,
            `💵 المبلغ: $${opened.buyPrice.toFixed(2)} • العائد المتوقع: $${opened.payout.toFixed(2)}`,
            `🎯 سعر الدخول: ${entryPrice}`,
            `🆔 رقم العقد: ${opened.contractId}`
          ].join('\n')
        );

        startMonitor(tradeId, opened.contractId, agentKey);
      }
    } catch (err) {
      agent.status = 'ERROR';
      agent.statusLabelArabic = 'تنبيه / خطأ';
      agent.statusDetailArabic = err?.message || 'تعذر الاتصال بخادم Deriv';
    }
  }

  function startAgent(target) {
    const { dailyLossGuard } = evaluateAndPersistRiskState({ triggerTelegramIfTripped: false });
    if (dailyLossGuard.isHalted) {
      throw new Error(dailyLossGuard.telegramAlertText);
    }
    const keys = target === 'BOTH' ? ['SCALPER', 'SWING'] : [target];
    for (const k of keys) {
      const ag = agents[k];
      if (!ag) continue;
      if (ag.isRunning) continue;
      ag.isRunning = true;
      ag.status = 'SCANNING';
      ag.statusLabelArabic = 'يفحص السوق...';
      runCycle(k);
      ag.timer = setInterval(() => runCycle(k), ag.intervalMs);
    }
  }

  function stopAgent(target) {
    const keys = target === 'BOTH' ? ['SCALPER', 'SWING', 'AUTONOMOUS'] : [target];
    for (const k of keys) {
      const ag = agents[k];
      if (!ag) continue;
      ag.isRunning = false;
      if (ag.timer) {
        clearInterval(ag.timer);
        ag.timer = null;
      }
      ag.status = 'STOPPED';
      ag.statusLabelArabic = 'متوقف';
      ag.statusDetailArabic = 'تم إيقاف الوكيل يدوياً';
    }
  }

  function setAutonomousMode(enabled, forceDemoFirst = true) {
    const { cfg, dailyLossGuard } = evaluateAndPersistRiskState({ triggerTelegramIfTripped: false });
    if (enabled && dailyLossGuard.isHalted) {
      throw new Error(dailyLossGuard.telegramAlertText);
    }
    const updates = { autonomousModeEnabled: Boolean(enabled) };
    if (enabled && forceDemoFirst && cfg.accountMode !== 'DEMO') {
      updates.accountMode = 'DEMO';
    }
    db.saveBotSettings(updates);
    if (enabled) {
      startAgent('AUTONOMOUS');
    } else {
      stopAgent('AUTONOMOUS');
    }
  }

  function unlockDailyLossGuard() {
    db.saveBotSettings({ autonomousHaltedUntilMs: 0, autonomousDailyLossNotifiedDay: '' });
    ['SCALPER', 'SWING', 'AUTONOMOUS'].forEach((k) => {
      const ag = agents[k];
      if (ag && !ag.isRunning) {
        ag.statusDetailArabic = 'تم فك قفل الحماية يدوياً — جاهز للتشغيل';
      }
    });
  }

  async function verifyAccount() {
    const cfg = db.getBotSettings();
    const info = await authorizeDerivAccount(cfg.derivAppId, cfg.derivApiToken);
    lastAccountInfo = info;
    return info;
  }

  function serializeAgent(ag) {
    return {
      agentType: ag.agentType,
      titleArabic: ag.titleArabic,
      timeframe: ag.timeframe,
      durationMinutes: ag.durationMinutes,
      isRunning: ag.isRunning,
      status: ag.status,
      statusLabelArabic: ag.statusLabelArabic,
      statusDetailArabic: ag.statusDetailArabic,
      lastPrice: ag.lastPrice,
      lastFilters: ag.lastFilters,
      movedToBreakEven: Boolean(ag.movedToBreakEven),
      activeContractId: ag.activeContractId
    };
  }

  function getSnapshot() {
    const { cfg, dailyLossGuard, winStreakScaling } = evaluateAndPersistRiskState({
      triggerTelegramIfTripped: false
    });
    return {
      settings: cfg,
      symbols: BOT_SYMBOLS,
      accountInfo: lastAccountInfo,
      autonomousModeEnabled: Boolean(cfg.autonomousModeEnabled),
      dailyLossGuard,
      winStreakScaling,
      lessons: db.listLessons(30),
      agents: {
        scalper: serializeAgent(agents.SCALPER),
        swing: serializeAgent(agents.SWING),
        autonomous: serializeAgent(agents.AUTONOMOUS)
      },
      stats: {
        scalper: db.getAgentStats('SCALPER'),
        swing: db.getAgentStats('SWING'),
        autonomous: db.getAgentStats('AUTONOMOUS')
      },
      trades: db.listTrades(200)
    };
  }

  return {
    startAgent,
    stopAgent,
    setAutonomousMode,
    unlockDailyLossGuard,
    runCycle,
    verifyAccount,
    getSnapshot
  };
}

module.exports = {
  BOT_SYMBOLS,
  findBotSymbol,
  evaluateScalper5m,
  evaluateSwing15m,
  createMultiAgentBotManager
};
