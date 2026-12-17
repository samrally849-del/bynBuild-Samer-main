const {
  calculateEmaSeries,
  computeBotRsi,
  computeBotAtr,
  computeBotAdx,
  calculateMacd
} = require("./indicatorEngine");
const { evaluateScalper5m, evaluateSwing15m } = require("./multiAgentBot");

const TELEGRAM_DAILY_LOSS_5_PERCENT_ALERT = "لقد أوقفت التداول لحمايتك، خسرت 5% اليوم.";
const SENTIMENT_MIRROR_CALM_ARABIC = "يبدو عليك التوتر، خذ نفساً عميقاً. السوق لن يهرب.";
const SENTIMENT_MIRROR_CALM_ENGLISH = "You sound nervous, take a deep breath. The market is not running away.";
const TWENTY_FOUR_HOURS_MS = 24 * 60 * 60 * 1000;

function utcDayKey(nowMs = Date.now()) {
  return new Date(nowMs).toISOString().slice(0, 10);
}

function startOfUtcDayMs(nowMs = Date.now()) {
  const d = new Date(nowMs);
  return Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), d.getUTCDate(), 0, 0, 0, 0);
}

/**
 * Autonomous Risk Management #1:
 * If today's realized loss >= 5% of account balance, halt trading for 24h & prepare exact Telegram alert.
 */
function evaluateDailyLossGuard(trades = [], accountBalanceUsd = 100, nowMs = Date.now(), existingHaltedUntilMs = 0) {
  const safeBalance = Math.max(Number(accountBalanceUsd) || 0, 1);
  const lossLimitUsd = safeBalance * 0.05;
  const dayKeyUtc = utcDayKey(nowMs);
  const dayStart = startOfUtcDayMs(nowMs);

  const closedToday = (trades || []).filter((t) => {
    const refTs = t.closedAtMs || t.openedAtMs || 0;
    return refTs >= dayStart && (t.status === "WIN" || t.status === "LOSS");
  });

  const dailyPnlUsd = closedToday.reduce((sum, t) => sum + (Number(t.pnlUsd) || 0), 0);
  const dailyLossUsd = dailyPnlUsd < 0 ? -dailyPnlUsd : 0;
  const lossPercentOfBalance = (dailyLossUsd / safeBalance) * 100;

  const alreadyLocked = existingHaltedUntilMs > nowMs;
  const breachedNow = dailyLossUsd >= lossLimitUsd && lossLimitUsd > 0;
  const haltedUntilMs = breachedNow && !alreadyLocked
    ? nowMs + TWENTY_FOUR_HOURS_MS
    : alreadyLocked
      ? existingHaltedUntilMs
      : 0;
  const isHalted = haltedUntilMs > nowMs;

  return {
    isHalted,
    haltedUntilMs,
    dailyPnlUsd: Number(dailyPnlUsd.toFixed(2)),
    dailyLossUsd: Number(dailyLossUsd.toFixed(2)),
    lossLimitUsd: Number(lossLimitUsd.toFixed(2)),
    lossPercentOfBalance: Number(lossPercentOfBalance.toFixed(2)),
    dayKeyUtc,
    telegramAlertText: isHalted ? TELEGRAM_DAILY_LOSS_5_PERCENT_ALERT : "",
    statusDetailArabic: isHalted
      ? TELEGRAM_DAILY_LOSS_5_PERCENT_ALERT
      : `خسارة اليوم ${lossPercentOfBalance.toFixed(1)}% من حد 5% ($${lossLimitUsd.toFixed(2)})`
  };
}

/**
 * Autonomous Risk Management #2:
 * Count trailing consecutive wins; scale stake 1.5x at 3+ wins, reset to 1.0x immediately on loss.
 */
function calculateConsecutiveWins(trades = []) {
  const settled = (trades || [])
    .filter((t) => t.status === "WIN" || t.status === "LOSS")
    .slice()
    .sort((a, b) => (b.closedAtMs || b.openedAtMs || 0) - (a.closedAtMs || a.openedAtMs || 0));

  let streak = 0;
  for (const t of settled) {
    if (t.status === "WIN") {
      streak++;
    } else {
      break;
    }
  }
  return streak;
}

function computeDynamicStake(baseStakeUsd, consecutiveWins, maxCapMultiplier = 2.0) {
  const cleanBase = Math.max(Number(baseStakeUsd) || 1.0, 0.35);
  const mult = consecutiveWins >= 3 ? 1.5 : 1.0;
  const raw = cleanBase * Math.min(mult, maxCapMultiplier);
  return Math.max(0.35, Math.round(raw * 100) / 100);
}

function evaluateWinStreakScaling(trades = [], baseScalperStakeUsd = 1.0, baseSwingStakeUsd = 2.0) {
  const consecutiveWins = calculateConsecutiveWins(trades);
  const isBoostActive = consecutiveWins >= 3;
  const multiplier = isBoostActive ? 1.5 : 1.0;
  const effectiveScalperStakeUsd = computeDynamicStake(baseScalperStakeUsd, consecutiveWins);
  const effectiveSwingStakeUsd = computeDynamicStake(baseSwingStakeUsd, consecutiveWins);
  const summaryArabic = isBoostActive
    ? `سلسلة ${consecutiveWins} انتصارات متتالية 🔥 — رفع حجم الصفقة تلقائياً 1.5x`
    : `الربح المتتالي الحالي: ${consecutiveWins}/3 (المضاعفة عند 3 انتصارات)`;
  return {
    consecutiveWins,
    multiplier,
    isBoostActive,
    effectiveScalperStakeUsd,
    effectiveSwingStakeUsd,
    summaryArabic
  };
}

/**
 * Autonomous Active Trade Management:
 * Move SL to Break-Even at >= 50% progress toward target; close early on opposing reversal.
 */
function evaluateOpenTradeManagement({
  contractType,
  entryPrice,
  currentSpot,
  latestCandles = [],
  alreadyMovedToBreakEven = false,
  targetDistanceOverride = null
}) {
  if (!entryPrice || !currentSpot || !Array.isArray(latestCandles) || latestCandles.length < 6) {
    return {
      shouldMoveToBreakEven: false,
      breakEvenStopPrice: null,
      shouldCloseEarly: false,
      reversalReasonArabic: "",
      progressToTargetRatio: 0
    };
  }
  const closes = latestCandles.map((c) => c.close);
  const atr14 = Math.max(computeBotAtr(latestCandles, 14), entryPrice * 0.0004);
  const ema9Series = calculateEmaSeries(closes, 9);
  const ema21Series = calculateEmaSeries(closes, 21);
  const ema9 = ema9Series[ema9Series.length - 1];
  const ema21 = ema21Series[ema21Series.length - 1];
  const last = latestCandles[latestCandles.length - 1];
  const prev = latestCandles[latestCandles.length - 2];
  const isCall = String(contractType).toUpperCase() === "CALL";

  const targetDist = Math.max(targetDistanceOverride || atr14 * 1.2, entryPrice * 0.0003);
  const favorableMove = isCall ? currentSpot - entryPrice : entryPrice - currentSpot;
  const progressRatio = Math.max(-1, Math.min(2, favorableMove / targetDist));
  const shouldMoveToBreakEven = !alreadyMovedToBreakEven && progressRatio >= 0.5;

  const opposingMomentum = isCall
    ? (ema9 < ema21 && last.close < last.open && prev.close < prev.open && currentSpot < entryPrice - atr14 * 0.35) ||
      (alreadyMovedToBreakEven && currentSpot <= entryPrice - atr14 * 0.12)
    : (ema9 > ema21 && last.close > last.open && prev.close > prev.open && currentSpot > entryPrice + atr14 * 0.35) ||
      (alreadyMovedToBreakEven && currentSpot >= entryPrice + atr14 * 0.12);

  const reversalReasonArabic = opposingMomentum
    ? alreadyMovedToBreakEven
      ? "ارتداد السعر لنقطة التعادل (Break-Even) — إغلاق مبكر لحماية الأرباح"
      : `رصد انعكاس زخم مضاد لصفقة ${contractType} — إغلاق مبكر لحماية الحساب`
    : "";

  return {
    shouldMoveToBreakEven,
    breakEvenStopPrice: shouldMoveToBreakEven ? entryPrice : null,
    shouldCloseEarly: opposingMomentum,
    reversalReasonArabic,
    progressToTargetRatio: Number(progressRatio.toFixed(2))
  };
}

/**
 * 8-Check Autonomous Confluence for 24/7 Demo-First Execution
 */
function evaluateAutonomousConfluence(candles5m, candles15m, { newsDanger = false } = {}) {
  const m5 = evaluateScalper5m(candles5m);
  const m15 = evaluateSwing15m(candles15m);
  const closes15 = candles15m.map((c) => c.close);
  const last15 = candles15m[candles15m.length - 1];
  const currentPrice = last15.close;
  const ema50Arr = calculateEmaSeries(closes15, Math.min(50, closes15.length));
  const ema50 = ema50Arr[ema50Arr.length - 1];
  const atr14 = Math.max(computeBotAtr(candles15m, 14), currentPrice * 0.0005);
  const swingWindow = candles15m.slice(-20);
  const recentHigh = Math.max(...swingWindow.map((c) => c.high));
  const recentLow = Math.min(...swingWindow.map((c) => c.low));

  let candidateType = null;
  if (m5.contractType && m5.contractType === m15.contractType) {
    candidateType = m5.contractType;
  } else if (m15.contractType && m5.filters.filter((f) => f.passed).length >= 2) {
    candidateType = m15.contractType;
  }

  const ema50Aligned = candidateType === "CALL"
    ? currentPrice >= ema50
    : candidateType === "PUT"
      ? currentPrice <= ema50
      : false;

  const rrRoomPassed = candidateType === "CALL"
    ? (recentHigh - currentPrice >= atr14 * 0.4 || currentPrice >= recentHigh * 0.999)
    : candidateType === "PUT"
      ? (currentPrice - recentLow >= atr14 * 0.4 || currentPrice <= recentLow * 1.001)
      : false;

  const newsSafe = !newsDanger;
  const filters = [
    ...m5.filters,
    ...m15.filters,
    {
      nameArabic: "توافق الاتجاه EMA 50 (15m)",
      passed: ema50Aligned,
      detailArabic: ema50Aligned ? "متوافق" : "غير متوافق"
    },
    {
      nameArabic: "درع الأخبار والسيولة (R:R ≥ 1.5)",
      passed: newsSafe && rrRoomPassed,
      detailArabic: newsSafe && rrRoomPassed ? "آمن" : !newsSafe ? "خبر خطير وشيك" : "نطاق ضيق"
    }
  ];
  const passedChecks = filters.filter((f) => f.passed).length;
  const shouldExecute = Boolean(candidateType && passedChecks === filters.length);

  return {
    contractType: shouldExecute ? candidateType : null,
    shouldExecute,
    passedChecks,
    totalChecks: filters.length,
    currentPrice,
    filters,
    summaryArabic: shouldExecute
      ? `اكتمال الفلاتر الـ ${filters.length}/${filters.length} — فتح صفقة ${candidateType} تلقائياً`
      : `مراقبة الوكيل المستقل: اكتمل ${passedChecks}/${filters.length} شروط`
  };
}

/**
 * Learning from Mistakes: analyzes losing trade context into an actionable lesson.
 */
function analyzeLossLesson({
  symbol,
  contractType,
  pnlUsd = 0,
  entryPrice = 0,
  candles = [],
  nearNews = false,
  filterSummary = "",
  timestampMs = Date.now()
}) {
  let adxVal = 20;
  let againstEma50 = false;
  let hasStopHuntWick = false;

  if (Array.isArray(candles) && candles.length >= 20) {
    const closes = candles.map((c) => c.close);
    const ema50Arr = calculateEmaSeries(closes, Math.min(50, closes.length));
    const ema50 = ema50Arr[ema50Arr.length - 1];
    const adx = computeBotAdx(candles, 14);
    adxVal = adx.adx;
    const last = candles[candles.length - 1];
    const atr = Math.max(computeBotAtr(candles, 14), Math.max(entryPrice, last.close) * 0.0005);
    const body = Math.max(Math.abs(last.close - last.open), atr * 0.08);
    const upperWick = Math.max(0, last.high - Math.max(last.open, last.close));
    const lowerWick = Math.max(0, Math.min(last.open, last.close) - last.low);
    const isCall = String(contractType).toUpperCase() === "CALL";
    againstEma50 = isCall ? last.close < ema50 : last.close > ema50;
    hasStopHuntWick = isCall
      ? upperWick > Math.max(body * 2.0, atr * 0.8)
      : lowerWick > Math.max(body * 2.0, atr * 0.8);
  }

  let category = "RISK_EXECUTION";
  let lessonArabic = `تقلص الزخم بعد الدخول على ${symbol} (${Number(pnlUsd).toFixed(2)}$)؛ فعّل نقل الوقف للتعادل مبكراً.`;
  let lessonEnglish = `Momentum faded after entry on ${symbol}; rely on early Break-Even stop protection.`;

  if (nearNews) {
    category = "NEWS_TIMING";
    lessonArabic = `أنت تخسر عند التداول قبل الأخبار (${symbol})، تجنب ذلك في المرة القادمة.`;
    lessonEnglish = `You lose when trading before news (${symbol}), avoid this next time.`;
  } else if (hasStopHuntWick) {
    category = "STOP_HUNT";
    lessonArabic = `رصد ذيل سحب سيولة (Stop-Hunt) على ${symbol}؛ انتظر إغلاق شمعة التأكيد قبل الدخول.`;
    lessonEnglish = `Stop-hunt liquidity sweep detected on ${symbol}; wait for confirmation candle close.`;
  } else if (againstEma50) {
    category = "COUNTER_TREND";
    lessonArabic = `الصفقة على ${symbol} كانت عكس اتجاه EMA 50؛ التزم بالاتجاه الرئيسي لتقليل الخسائر.`;
    lessonEnglish = `Trade on ${symbol} went counter to EMA 50 trend; stay aligned with primary trend.`;
  } else if (adxVal < 16) {
    category = "CHOPPY_MARKET";
    lessonArabic = `السوق كان عرضياً ضعيف الزخم (ADX ${adxVal.toFixed(1)}) على ${symbol}؛ تجنب التداول وقت التذبذب.`;
    lessonEnglish = `Choppy low-ADX market (${adxVal.toFixed(1)}) on ${symbol}; avoid ranging chop.`;
  } else if (String(filterSummary).includes("❌")) {
    category = "PARTIAL_FILTERS";
    lessonArabic = `دخلت على ${symbol} مع فلاتر غير مكتملة؛ انتظر تطابق كامل الفلاتر في المرة القادمة.`;
    lessonEnglish = `Entered ${symbol} without full filter alignment; wait for stronger confluence next time.`;
  }

  return {
    id: timestampMs,
    symbol,
    contractType,
    pnlUsd: Number(pnlUsd) || 0,
    category,
    lessonArabic,
    lessonEnglish,
    timestampLabel: new Date(timestampMs).toISOString().slice(11, 16)
  };
}

/**
 * Multi-step numeric level query parser ("Why 3800?", "لماذا 3800؟")
 */
function parsePriceWhyQuery(rawText) {
  const norm = String(rawText || "").trim().toLowerCase()
    .replace(/[٠-٩]/g, (d) => "٠١٢٣٤٥٦٧٨٩".indexOf(d))
    .replace(/[أإآ]/g, "ا");
  const asksReason = norm.includes("why") || norm.includes("explain") || norm.includes("reason") ||
    norm.includes("what is") || norm.includes("لماذا") || norm.includes("ليش") ||
    norm.includes("ليه") || norm.includes("سبب") || norm.includes("مستوى") || norm.includes("عند");
  if (!asksReason) return null;
  const m = norm.match(/\b(\d+(?:[.,]\d+)?)\b/);
  if (!m) return null;
  const parsed = Number(m[1].replace(",", "."));
  return Number.isFinite(parsed) && parsed > 0 ? parsed : null;
}

function explainPriceLevel(queryPrice, signal, darkPoolZones = []) {
  if (!signal) {
    return `المستوى ${queryPrice} يمثل منطقة سيكولوجية وسعرية مهمة؛ انتظر اكتمال التحليل الحي لربطه بالسيولة والمقاومات.`;
  }
  const d = signal.decimals || 2;
  const fmt = (v) => Number(v).toFixed(d);
  const ind = signal.indicators || {};
  const pivots = ind.pivots || {};
  const atr = ind.atr14 || signal.currentPrice * 0.002;
  const tol = Math.max(atr * 0.75, signal.currentPrice * 0.0025);
  const reasons = [];

  if (Array.isArray(darkPoolZones) && darkPoolZones.length > 0) {
    const zone = darkPoolZones.slice().sort((a, b) => Math.abs(a.centerPrice - queryPrice) - Math.abs(b.centerPrice - queryPrice))[0];
    if (zone && ((queryPrice >= zone.priceLow && queryPrice <= zone.priceHigh) || Math.abs(zone.centerPrice - queryPrice) <= tol * 1.5)) {
      const zName = zone.isBullishSupport ? "منطقة سيولة مؤسسية داعمة (Dark Pool Support)" : "منطقة سيولة مؤسسية مقاومة (Dark Pool Liquidity Zone)";
      reasons.push(`يتطابق مع ${zName} بين ${fmt(zone.priceLow)} و ${fmt(zone.priceHigh)}`);
    }
  }

  const candidates = [
    ["مقاومة ثانية R2", pivots.r2],
    ["مقاومة أولى R1", pivots.r1],
    ["نقطة الارتكاز Pivot", pivots.pivot],
    ["دعم أول S1", pivots.s1],
    ["دعم ثانٍ S2", pivots.s2],
    ["سعر الدخول المقترح", signal.entryPrice],
    ["الهدف المستهدف TP", signal.takeProfit],
    ["وقف الخسارة SL", signal.stopLoss],
    ["متوسط EMA 50 (15m)", ind.ema50M15],
    ["متوسط EMA 20", ind.ema20]
  ].filter(([, val]) => Number.isFinite(val));

  const matched = candidates
    .map(([name, val]) => ({ name, val, diff: Math.abs(val - queryPrice) }))
    .filter((item) => item.diff <= tol * 2.0)
    .sort((a, b) => a.diff - b.diff)
    .slice(0, 2);

  matched.forEach((m) => reasons.push(`قريب جداً من ${m.name} (${fmt(m.val)})`));

  const structuralRole = queryPrice > signal.currentPrice * 1.0005
    ? `يمثل مستوى مقاومة وتصريف سيولة محتمل أعلى السعر الحالي (${fmt(signal.currentPrice)})`
    : queryPrice < signal.currentPrice * 0.9995
      ? `يمثل مستوى دعم وتجميع سيولة مؤسسية أسفل السعر الحالي (${fmt(signal.currentPrice)})`
      : "يمثل منطقة تمركز السعر الحالي ونقطة التوازن الفوري";

  const nearest = candidates
    .map(([name, val]) => ({ name, val, diff: Math.abs(val - queryPrice) }))
    .sort((a, b) => a.diff - b.diff)[0];

  const detail = reasons.length > 0
    ? reasons.join("، و")
    : nearest
      ? `أقرب مستوى فني مسجل له هو ${nearest.name} عند ${fmt(nearest.val)}`
      : `مبني على توازن العرض والطلب حسب ATR (${fmt(atr)})`;

  return `سبب أهمية المستوى ${fmt(queryPrice)} على ${signal.symbol}: ${structuralRole}، كما أنه ${detail}.`;
}

/**
 * Sentiment Mirror: pure RMS stress analyzer (real audio energy & vocal jitter).
 */
function analyzeVocalStressSamples(rmsSamples = [], transcript = "") {
  if (!Array.isArray(rmsSamples) || rmsSamples.length < 4) {
    return {
      isStressed: false,
      stressScore: 15,
      meanRmsDb: 0,
      peakRmsDb: 0,
      varianceRms: 0,
      guidanceArabic: "",
      guidanceEnglish: "",
      message: ""
    };
  }
  const nums = rmsSamples.map(Number).filter(Number.isFinite);
  const mean = nums.reduce((s, v) => s + v, 0) / nums.length;
  const peak = Math.max(...nums);
  const variance = nums.reduce((s, v) => s + (v - mean) ** 2, 0) / nums.length;
  const stdDev = Math.sqrt(variance);

  let jumps = 0;
  for (let i = 1; i < nums.length; i++) {
    if (Math.abs(nums[i] - nums[i - 1]) >= 2.2) jumps++;
  }
  const jumpRatio = jumps / (nums.length - 1);

  const highIntensity = peak >= 8.2 || mean >= 6.4;
  const highJitter = stdDev >= 2.3 || jumpRatio >= 0.38;
  const stressScore = Math.max(0, Math.min(100, Math.round(Math.max(0, mean) * 6.5 + stdDev * 14 + jumpRatio * 35)));
  const isStressed = (highIntensity && highJitter) || stressScore >= 68;

  const hasArabic = /[\u0600-\u06FF]/.test(transcript || "");
  const hasLatin = /[a-zA-Z]/.test(transcript || "");
  const guidanceArabic = isStressed ? SENTIMENT_MIRROR_CALM_ARABIC : "";
  const guidanceEnglish = isStressed ? SENTIMENT_MIRROR_CALM_ENGLISH : "";
  const message = !isStressed ? "" : (!hasArabic && hasLatin ? guidanceEnglish : guidanceArabic);

  return {
    isStressed,
    stressScore,
    meanRmsDb: Number(mean.toFixed(2)),
    peakRmsDb: Number(peak.toFixed(2)),
    varianceRms: Number(variance.toFixed(2)),
    guidanceArabic,
    guidanceEnglish,
    message
  };
}

module.exports = {
  TELEGRAM_DAILY_LOSS_5_PERCENT_ALERT,
  SENTIMENT_MIRROR_CALM_ARABIC,
  SENTIMENT_MIRROR_CALM_ENGLISH,
  TWENTY_FOUR_HOURS_MS,
  utcDayKey,
  evaluateDailyLossGuard,
  calculateConsecutiveWins,
  computeDynamicStake,
  evaluateWinStreakScaling,
  evaluateOpenTradeManagement,
  evaluateAutonomousConfluence,
  analyzeLossLesson,
  parsePriceWhyQuery,
  explainPriceLevel,
  analyzeVocalStressSamples
};
