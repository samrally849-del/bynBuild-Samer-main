'use strict';

const { formatPrice } = require('./instruments');

const SignalDirection = Object.freeze({
  BULLISH: 'BULLISH',
  BEARISH: 'BEARISH',
  NEUTRAL: 'NEUTRAL'
});

const GatekeeperStatus = Object.freeze({
  CLEAN_PASS: 'CLEAN_PASS',
  WARNING: 'WARNING',
  MEDIUM_RISK: 'MEDIUM_RISK',
  BLOCKED: 'BLOCKED'
});

function isUtcWeekendNow() {
  return false;
}

const SignalQuality = Object.freeze({
  HIGH_PROBABILITY: { key: 'HIGH_PROBABILITY', arabicLabel: 'صفقة عالية الاحتمال' },
  MODERATE: { key: 'MODERATE', arabicLabel: 'فرصة متوسطة' },
  WAIT_RANGE: { key: 'WAIT_RANGE', arabicLabel: 'تريث — زخم غير حاسم' }
});

const MarketSentimentLevel = Object.freeze({
  CALM: { key: 'CALM', messageArabic: 'السوق نائم... أنا أراقب' },
  CHOPPY: { key: 'CHOPPY', messageArabic: 'السوق مرتبك... لا تتداول' },
  EXPLOSIVE: { key: 'EXPLOSIVE', messageArabic: 'السوق في حالة جنون... استعد' }
});

function clamp(val, minVal, maxVal) {
  return Math.max(minVal, Math.min(maxVal, val));
}

function calculateEmaSeries(values, period) {
  if (!values || values.length === 0) return [];
  const p = Math.max(1, period);
  const k = 2.0 / (p + 1.0);
  const result = new Array(values.length);
  let ema = values[0];
  result[0] = ema;
  for (let i = 1; i < values.length; i++) {
    ema = values[i] * k + ema * (1.0 - k);
    result[i] = ema;
  }
  return result;
}

function computeBotRsi(closes, period = 14) {
  if (!closes || closes.length <= period) return 50.0;
  const gains = [];
  const losses = [];
  for (let i = 1; i < closes.length; i++) {
    const d = closes[i] - closes[i - 1];
    gains.push(Math.max(d, 0.0));
    losses.push(Math.max(-d, 0.0));
  }
  if (gains.length < period) return 50.0;
  const ag = gains.slice(-period).reduce((a, b) => a + b, 0) / period;
  const al = losses.slice(-period).reduce((a, b) => a + b, 0) / period;
  if (al === 0.0) return 100.0;
  return 100.0 - 100.0 / (1.0 + ag / al);
}

function calculateMacd(closes) {
  const ema12 = calculateEmaSeries(closes, 12);
  const ema26 = calculateEmaSeries(closes, 26);
  const macdLineSeries = ema12.map((v, i) => v - ema26[i]);
  const signalSeries = calculateEmaSeries(macdLineSeries, 9);
  const histSeries = macdLineSeries.map((v, i) => v - signalSeries[i]);
  const lastHist = histSeries[histSeries.length - 1] || 0;
  const prevHist = histSeries.length >= 2 ? histSeries[histSeries.length - 2] : lastHist;
  return {
    line: macdLineSeries[macdLineSeries.length - 1] || 0,
    signal: signalSeries[signalSeries.length - 1] || 0,
    histogram: lastHist,
    histogramRising: lastHist > prevHist
  };
}

function computeBotAtr(candles, period = 14) {
  if (!candles || candles.length < 2) return 0.0;
  const trs = [];
  for (let i = 1; i < candles.length; i++) {
    const cur = candles[i];
    const prevClose = candles[i - 1].close;
    const tr = Math.max(
      cur.high - cur.low,
      Math.max(Math.abs(cur.high - prevClose), Math.abs(cur.low - prevClose))
    );
    trs.push(tr);
  }
  if (trs.length < period) return 0.0;
  return trs.slice(-period).reduce((a, b) => a + b, 0) / period;
}

function computeBotAdx(candles, period = 14) {
  if (!candles || candles.length < period + 1) {
    return { adx: 0.0, plusDi: 0.0, minusDi: 0.0 };
  }
  const plusDm = [];
  const minusDm = [];
  const trs = [];
  for (let i = 1; i < candles.length; i++) {
    const cur = candles[i];
    const prev = candles[i - 1];
    const upMove = cur.high - prev.high;
    const downMove = prev.low - cur.low;
    plusDm.push(upMove > downMove && upMove > 0.0 ? upMove : 0.0);
    minusDm.push(downMove > upMove && downMove > 0.0 ? downMove : 0.0);
    trs.push(
      Math.max(
        cur.high - cur.low,
        Math.max(Math.abs(cur.high - prev.close), Math.abs(cur.low - prev.close))
      )
    );
  }
  if (trs.length < period) return { adx: 0.0, plusDi: 0.0, minusDi: 0.0 };
  const atr = trs.slice(-period).reduce((a, b) => a + b, 0) / period;
  if (atr === 0.0) return { adx: 0.0, plusDi: 0.0, minusDi: 0.0 };
  const plusDi = (plusDm.slice(-period).reduce((a, b) => a + b, 0) / period / atr) * 100.0;
  const minusDi = (minusDm.slice(-period).reduce((a, b) => a + b, 0) / period / atr) * 100.0;
  const diSum = plusDi + minusDi;
  const adx = diSum > 0.0 ? (Math.abs(plusDi - minusDi) / diSum) * 100.0 : 0.0;
  return {
    adx: clamp(adx, 0.0, 100.0),
    plusDi: clamp(plusDi, 0.0, 100.0),
    minusDi: clamp(minusDi, 0.0, 100.0)
  };
}

function computePivots(high, low, close) {
  const pivot = (high + low + close) / 3.0;
  const r1 = 2.0 * pivot - low;
  const s1 = 2.0 * pivot - high;
  const r2 = pivot + (high - low);
  const s2 = pivot - (high - low);
  return { pivot, r1, s1, r2, s2 };
}

function detectAdvancedStructure(candles) {
  if (candles.length < 30) return 'neutral';
  const last30 = candles.slice(-30);
  const highs = last30.map((c) => c.high);
  const lows = last30.map((c) => c.low);
  const hh = highs[29] > highs[20] && highs[20] > highs[10];
  const hl = lows[29] > lows[20] && lows[20] > lows[10];
  const lh = highs[29] < highs[20] && highs[20] < highs[10];
  const ll = lows[29] < lows[20] && lows[20] < lows[10];
  if (hh && hl) return 'strong_up';
  if (lh && ll) return 'strong_down';
  if (hh && !hl) return 'up';
  if (ll && !lh) return 'down';
  return 'neutral';
}

function detectCandlestickSignal(candles) {
  if (candles.length < 3) return 0;
  const last = candles[candles.length - 1];
  const prev = candles[candles.length - 2];
  const o = last.open;
  const h = last.high;
  const l = last.low;
  const c = last.close;
  const po = prev.open;
  const pc = prev.close;
  const body = Math.abs(c - o);
  const upper = h - Math.max(o, c);
  const lower = Math.min(o, c) - l;
  const hammer = lower > body * 2.0 && upper < body * 0.5 && c > o;
  const shootingStar = upper > body * 2.0 && lower < body * 0.5 && c < o;
  const bullishEngulfing = c > o && po > pc && c > po && o < pc;
  const bearishEngulfing = c < o && pc > po && c < po && o > pc;
  if (hammer || bullishEngulfing) return 1;
  if (shootingStar || bearishEngulfing) return -1;
  return 0;
}

function computeWhaleDailyBias(dailyCandles) {
  if (!dailyCandles || dailyCandles.length < 5) return 0;
  const closes = dailyCandles.map((c) => c.close);
  const rsi = computeBotRsi(closes, 14);
  const e20 = closes.length >= 20 ? calculateEmaSeries(closes, 20).slice(-1)[0] : closes[closes.length - 1];
  const lastClose = closes[closes.length - 1];
  if (lastClose > e20 && rsi > 50.0) return 1;
  if (lastClose < e20 && rsi < 50.0) return -1;
  return 0;
}

function detectMarketCycle(candles) {
  if (candles.length < 100) return 'neutral';
  const last100 = candles.slice(-100);
  const closes = last100.map((c) => c.close);
  const highs = last100.map((c) => c.high);
  const lows = last100.map((c) => c.low);
  const recentHigh = Math.max(...highs.slice(-20));
  const recentLow = Math.min(...lows.slice(-20));
  const prevHigh = Math.max(...highs.slice(40, 80));
  const prevLow = Math.min(...lows.slice(40, 80));
  const current = closes[closes.length - 1];
  if (recentHigh > prevHigh && current > prevHigh) return 'markup';
  if (recentLow < prevLow && current < prevLow) return 'markdown';
  if (prevLow > 0.0 && Math.abs(recentLow - prevLow) / prevLow < 0.02 && current > recentLow) return 'accumulation';
  if (prevHigh > 0.0 && Math.abs(recentHigh - prevHigh) / prevHigh < 0.02 && current < recentHigh) return 'distribution';
  return 'neutral';
}

function detectCrowdBehavior(candles) {
  if (candles.length < 30) return 'neutral';
  const last30 = candles.slice(-30);
  const upCount = last30.filter((c) => c.close > c.open).length;
  const downCount = last30.filter((c) => c.close < c.open).length;
  const baseClose = last30[20].close;
  if (baseClose === 0.0) return 'neutral';
  const momentum = ((last30[last30.length - 1].close - baseClose) / baseClose) * 100.0;
  if (upCount > 22 && momentum > 2.0) return 'extreme_greed';
  if (downCount > 22 && momentum < -2.0) return 'extreme_fear';
  return 'neutral';
}

function detectLiveWhale(candles) {
  if (candles.length < 20) return 0;
  const last20 = candles.slice(-20);
  const avgSize = last20.reduce((sum, c) => sum + (c.high - c.low), 0) / last20.length;
  if (avgSize <= 0.0) return 0;
  const last = candles[candles.length - 1];
  const lastSize = last.high - last.low;
  if (lastSize > avgSize * 5.0) {
    return last.close > last.open ? 1 : -1;
  }
  return 0;
}

function computeMultiDimensionalConsensus(multiTimeframeCandles) {
  if (!multiTimeframeCandles) return 0;
  const targetKeys = ['M5', 'M15', 'H1', 'H4', 'D1'];
  let buyCount = 0;
  let sellCount = 0;
  let total = 0;
  for (const key of targetKeys) {
    const tfCandles = multiTimeframeCandles[key];
    if (!tfCandles || tfCandles.length === 0) continue;
    const rsi = computeBotRsi(tfCandles.map((c) => c.close), 14);
    if (rsi < 40.0) buyCount++;
    else if (rsi > 60.0) sellCount++;
    total++;
  }
  if (total === 0) return 0;
  const buyConf = Math.floor((buyCount * 100) / total);
  const sellConf = Math.floor((sellCount * 100) / total);
  if (buyCount > sellCount && buyConf >= 60) return 1;
  if (sellCount > buyCount && sellConf >= 60) return -1;
  return 0;
}

function detectKillCandle(candles) {
  if (candles.length < 3) return false;
  const last = candles[candles.length - 1];
  const size = last.high - last.low;
  const prior = candles.slice(-10, -1);
  if (prior.length === 0) return false;
  const avgSize = prior.reduce((sum, c) => sum + (c.high - c.low), 0) / prior.length;
  return avgSize > 0.0 && size > avgSize * 3.0;
}

function adxStatusLabel(adx) {
  if (adx >= 40.0) return 'ترند قوي جداً';
  if (adx >= 25.0) return 'ترند واضح';
  if (adx >= 15.0) return 'بداية اتجاه (ADX ≥ 15)';
  return 'عرضي';
}

function fearGreedStatusLabel(score) {
  if (score >= 75) return 'طمع شديد';
  if (score >= 58) return 'طمع';
  if (score >= 42) return 'محايد';
  if (score >= 25) return 'خوف';
  return 'خوف شديد';
}

function evaluateFiveCoreFilters({
  direction,
  actualRR,
  indicators,
  candles,
  currentPrice,
  utcHourOverride = null
}) {
  const last = candles && candles.length > 0 ? candles[candles.length - 1] : null;
  const prev = candles && candles.length >= 2 ? candles[candles.length - 2] : null;
  const atr = Math.max(indicators.atr14, currentPrice * 0.0005);

  // 1. Fake-out Scanner
  let fakeOutPassed = direction !== SignalDirection.NEUTRAL;
  if (candles && candles.length >= 5) {
    const recent = candles.slice(-5);
    const prev3High = Math.max(...recent.slice(0, -1).map((c) => c.high));
    const prev3Low = Math.min(...recent.slice(0, -1).map((c) => c.low));
    if (direction === SignalDirection.BULLISH) fakeOutPassed = currentPrice > indicators.ema20 || currentPrice >= prev3Low;
    else if (direction === SignalDirection.BEARISH) fakeOutPassed = currentPrice < indicators.ema20 || currentPrice <= prev3High;
    else fakeOutPassed = false;
  }

  // 2. Stop Hunt / Wick Filter
  let stopHuntPassed = true;
  if (last) {
    const body = Math.max(Math.abs(last.close - last.open), atr * 0.08);
    const upperWick = Math.max(0.0, last.high - Math.max(last.open, last.close));
    const lowerWick = Math.max(0.0, Math.min(last.open, last.close) - last.low);
    const maxAllowed = Math.max(body * 2.5, atr * 0.85);
    if (direction === SignalDirection.BULLISH) stopHuntPassed = upperWick <= maxAllowed;
    else if (direction === SignalDirection.BEARISH) stopHuntPassed = lowerWick <= maxAllowed;
    else stopHuntPassed = upperWick <= maxAllowed && lowerWick <= maxAllowed;
  }

  // 3. Relaxed Candle Filter: last candle bullish/bearish (Engulfing no longer required)
  let isEngulfing = false;
  if (last && prev) {
    if (direction === SignalDirection.BULLISH) {
      isEngulfing = last.close > last.open && prev.close < prev.open && last.close >= prev.open && last.open <= prev.close;
    } else if (direction === SignalDirection.BEARISH) {
      isEngulfing = last.close < last.open && prev.close > prev.open && last.close <= prev.open && last.open >= prev.close;
    }
  }
  let candlePassed = false;
  if (direction === SignalDirection.NEUTRAL) {
    candlePassed = false;
  } else if (last) {
    candlePassed = direction === SignalDirection.BULLISH ? last.close > last.open : last.close < last.open;
  } else {
    candlePassed = direction === SignalDirection.BULLISH ? currentPrice > indicators.ema50 : currentPrice < indicators.ema50;
  }
  const candleDetail = !candlePassed
    ? 'شمعة معاكسة للاتجاه'
    : isEngulfing
    ? 'ابتلاع قوي'
    : direction === SignalDirection.BULLISH
    ? 'شمعة صاعدة'
    : 'شمعة هابطة';

  // 4. Session (London 07-15 UTC / NY 12-20 UTC)
  const utcHour = utcHourOverride !== null && utcHourOverride !== undefined ? utcHourOverride : new Date().getUTCHours();
  const londonOpen = utcHour >= 7 && utcHour <= 15;
  const nyOpen = utcHour >= 12 && utcHour <= 20;
  const sessionPassed = londonOpen || nyOpen;
  let sessionDetail = `خارج ذروة لندن/نيويورك (${utcHour} GMT)`;
  if (londonOpen && nyOpen) sessionDetail = 'تداخل لندن ونيويورك';
  else if (londonOpen) sessionDetail = 'جلسة لندن نشطة';
  else if (nyOpen) sessionDetail = 'جلسة نيويورك نشطة';

  // 5. R:R >= 1:1.5
  const rrPassed = actualRR >= 1.5;

  return [
    {
      id: 1,
      nameArabic: 'ماسح الاختراق الكاذب',
      passed: fakeOutPassed,
      detailArabic: fakeOutPassed ? 'اختراق نظيف' : 'اشتباه اختراق كاذب'
    },
    {
      id: 2,
      nameArabic: 'صائد السيولة (الذيل)',
      passed: stopHuntPassed,
      detailArabic: stopHuntPassed ? 'بدون ذيل سحب' : 'ذيل رفض حاد'
    },
    {
      id: 3,
      nameArabic: 'شمعة الاتجاه',
      passed: candlePassed,
      detailArabic: candleDetail
    },
    {
      id: 4,
      nameArabic: 'جلسة لندن / نيويورك',
      passed: sessionPassed,
      detailArabic: sessionDetail
    },
    {
      id: 5,
      nameArabic: 'العائد للمخاطرة ≥ 1:1.5',
      passed: rrPassed,
      detailArabic: `1:${actualRR.toFixed(1)}`
    }
  ];
}

function evaluateEightGatekeeperFilters(params) {
  return evaluateFiveCoreFilters(params);
}

function evaluateSevenSafetyFilters(params) {
  return evaluateFiveCoreFilters(params);
}

function buildSignalResult({
  instrument,
  timeframe,
  sourceBadge,
  timestampDisplay,
  currentPrice,
  changePct,
  direction,
  confidence,
  quality,
  pendingOrderTypeArabic,
  entryPrice,
  stopLoss,
  takeProfit,
  isMt5Synced,
  indicators,
  candles = [],
  utcHourOverride = null,
  existingFilters = null
}) {
  const decimals = instrument.decimals;
  const spread = instrument.typicalSpread;
  const halfSpread = spread / 2.0;
  const bidPrice = currentPrice - halfSpread;
  const askPrice = currentPrice + halfSpread;

  const actualRisk = Math.max(Math.abs(entryPrice - stopLoss), 1e-8);
  const actualReward = Math.abs(takeProfit - entryPrice);
  const actualRR = Math.round((actualReward / actualRisk) * 10.0) / 10.0;

  // Weekend filter removed completely — signals remain active 24/7
  const effectiveWeekendClosed = false;

  const safetyFilters =
    existingFilters && existingFilters.length === 5
      ? existingFilters
      : evaluateFiveCoreFilters({
          direction,
          actualRR,
          indicators,
          candles,
          currentPrice,
          utcHourOverride
        });
  const safetyPassedCount = safetyFilters.filter((f) => f.passed).length;

  let gatekeeperStatus;
  if (safetyPassedCount >= 5) {
    gatekeeperStatus = GatekeeperStatus.CLEAN_PASS;
  } else if (safetyPassedCount === 4) {
    gatekeeperStatus = GatekeeperStatus.WARNING;
  } else if (safetyPassedCount === 3) {
    gatekeeperStatus = GatekeeperStatus.MEDIUM_RISK;
  } else {
    gatekeeperStatus = GatekeeperStatus.BLOCKED;
  }
  const isBlockedByGatekeepers = gatekeeperStatus === GatekeeperStatus.BLOCKED;

  const tpText = formatPrice(takeProfit, decimals);
  const slText = formatPrice(stopLoss, decimals);

  let baseSummaryArabic;
  let strongForecastArabic;
  if (direction === SignalDirection.BULLISH) {
    baseSummaryArabic = `السوق صاعد: الزخم إيجابي أعلى المتوسطات، والهدف المتوقع ${tpText}.`;
    strongForecastArabic = `التوقع القوي: الشموع الـ 3 القادمة صاعدة إلى ${tpText}.`;
  } else if (direction === SignalDirection.BEARISH) {
    baseSummaryArabic = `السوق هابط: الزخم سلبي تحت الضغط البيعي، والهدف المتوقع ${tpText}.`;
    strongForecastArabic = `التوقع القوي: الشموع الـ 3 القادمة هابطة إلى ${tpText}.`;
  } else {
    baseSummaryArabic = 'السوق في نطاق عرضي: المؤشرات متعادلة، يفضل انتظار كسر واضح لمستويات السيولة.';
    strongForecastArabic = `التوقع القوي: تذبذب محصور قرب ${formatPrice(entryPrice, decimals)} بانتظار اختراق.`;
  }

  let summaryArabic;
  if (isBlockedByGatekeepers) {
    summaryArabic = `⏸️ الفلاتر غير مكتملة (${safetyPassedCount}/5)`;
    strongForecastArabic = `⏸️ الفلاتر غير مكتملة (${safetyPassedCount}/5)`;
  } else if (gatekeeperStatus === GatekeeperStatus.MEDIUM_RISK) {
    summaryArabic = `⚠️ مخاطرة متوسطة (Medium Risk) • ${baseSummaryArabic}`;
  } else if (gatekeeperStatus === GatekeeperStatus.WARNING) {
    summaryArabic = `⚠️ تنبيه (4/5 فلاتر ناجحة) • ${baseSummaryArabic}`;
  } else {
    summaryArabic = baseSummaryArabic;
  }

  const invalidationArabic = isBlockedByGatekeepers
    ? `⏸️ الفلاتر غير مكتملة (${safetyPassedCount}/5)`
    : `إذا كسر السعر ${slText}، فهذا التوقع ملغى.`;
  const breakevenTriggerPrice =
    direction === SignalDirection.BEARISH
      ? entryPrice - actualReward * 0.75
      : entryPrice + actualReward * 0.75;

  const directionArabicTitle =
    direction === SignalDirection.BULLISH
      ? 'صاعد'
      : direction === SignalDirection.BEARISH
      ? 'هابط'
      : 'محايد';

  return {
    instrument,
    timeframe,
    sourceBadge,
    timestampDisplay,
    currentPrice,
    bidPrice,
    askPrice,
    spreadValue: spread,
    priceChangePercent: changePct,
    direction,
    directionArabicTitle,
    confidencePercent: confidence,
    quality,
    summaryArabic,
    strongForecastArabic,
    invalidationArabic,
    pendingOrderTypeArabic,
    entryPrice,
    stopLoss,
    takeProfit,
    breakevenTriggerPrice,
    riskRewardRatio: actualRR,
    isMt5Synced,
    safetyFilters,
    safetyPassedCount,
    gatekeeperStatus,
    isWeekendClosed: effectiveWeekendClosed,
    isBlockedByGatekeepers,
    indicators
  };
}

function analyzeCandles({
  instrument,
  timeframe,
  candles,
  sourceBadge = 'بيانات مباشرة',
  targetRiskReward = 2.4,
  atrStopMultiplier = 1.5,
  utcHourOverride = null,
  isWeekendOverride = null,
  botContext = {}
}) {
  if (!candles || candles.length < 30) {
    throw new Error(`عدد الشموع المستلمة (${candles ? candles.length : 0}) غير كافٍ لحساب المؤشرات الفنية بدقة.`);
  }

  const closes = candles.map((c) => c.close);
  const highs = candles.map((c) => c.high);
  const lows = candles.map((c) => c.low);

  const ema20Series = calculateEmaSeries(closes, 20);
  const ema50Series = calculateEmaSeries(closes, 50);
  const ema200Series = calculateEmaSeries(closes, Math.min(200, closes.length));

  const currentClose = closes[closes.length - 1];
  const prevClose = closes[closes.length - 2];
  const changePct = prevClose !== 0.0 ? ((currentClose - prevClose) / prevClose) * 100.0 : 0.0;

  const ema20 = ema20Series[ema20Series.length - 1];
  const ema50 = ema50Series[ema50Series.length - 1];
  const ema200 = ema200Series[ema200Series.length - 1];

  const rsi14 = computeBotRsi(closes, 14);
  const macd = calculateMacd(closes);
  const rawAtr14 = computeBotAtr(candles, 14);
  const atr14 = rawAtr14 > 0.0 ? rawAtr14 : currentClose * 0.0005;
  const adx = computeBotAdx(candles, 14);

  const recentWindow = Math.min(20, candles.length);
  const recentHigh = Math.max(...highs.slice(-recentWindow));
  const recentLow = Math.min(...lows.slice(-recentWindow));
  const channelSpan = Math.max(recentHigh - recentLow, atr14 * 0.5);
  const channelPositionPct = clamp(((currentClose - recentLow) / channelSpan) * 100.0, 0.0, 100.0);

  const pivots = computePivots(recentHigh, recentLow, prevClose);

  // Under-the-hood bot.py expert detectors (internal backend only)
  const advStructure = detectAdvancedStructure(candles);
  const candlestickBias = detectCandlestickSignal(candles);
  const whaleDailyBias = computeWhaleDailyBias(botContext.dailyCandles || []);
  const marketCycle = detectMarketCycle(candles);
  const crowdBehavior = detectCrowdBehavior(candles);
  const liveWhale = detectLiveWhale(candles);
  const multiTfBias = computeMultiDimensionalConsensus(botContext.multiTimeframeCandles || {});
  const isShortTf = timeframe.key === 'M1' || timeframe.key === 'M5' || timeframe.key === 'M15';
  const killCandleDetected = isShortTf && detectKillCandle(candles);
  const botWeight = typeof botContext.botWeight === 'number' ? botContext.botWeight : 1.0;

  let direction;
  let confidence;
  let quality;

  if (botContext.isBotPunished || killCandleDetected) {
    direction = SignalDirection.NEUTRAL;
    confidence = 45;
    quality = SignalQuality.WAIT_RANGE;
  } else {
    let buyCount = 0.0;
    let sellCount = 0.0;

    if (rsi14 < 30.0) buyCount += 2.0;
    else if (rsi14 > 70.0) sellCount += 2.0;

    if (macd.line > macd.signal) buyCount += 2.0;
    else if (macd.line < macd.signal) sellCount += 2.0;

    if (advStructure === 'strong_up' || advStructure === 'up') buyCount += 2.0;
    else if (advStructure === 'strong_down' || advStructure === 'down') sellCount += 2.0;

    if (candlestickBias > 0) buyCount += 2.0;
    else if (candlestickBias < 0) sellCount += 2.0;

    if (whaleDailyBias > 0) buyCount += 1.0;
    else if (whaleDailyBias < 0) sellCount += 1.0;

    if (marketCycle === 'accumulation') buyCount += 2.0;
    else if (marketCycle === 'distribution') sellCount += 2.0;

    if (crowdBehavior === 'extreme_greed') sellCount += 2.0;
    else if (crowdBehavior === 'extreme_fear') buyCount += 2.0;

    if (botWeight !== 1.0) {
      buyCount *= botWeight;
      sellCount *= botWeight;
    }

    if (liveWhale > 0) buyCount += 3.0;
    else if (liveWhale < 0) sellCount += 3.0;

    if (multiTfBias > 0) buyCount += 2.0;
    else if (multiTfBias < 0) sellCount += 2.0;

    // Relaxed Trend Context: EMA 50 on 15m timeframe (tie-breaker & trend metadata)
    const m15Source =
      botContext.multiTimeframeCandles && Array.isArray(botContext.multiTimeframeCandles.M15) && botContext.multiTimeframeCandles.M15.length > 0
        ? botContext.multiTimeframeCandles.M15
        : timeframe.key === 'M15'
        ? candles
        : [];
    let m15LastClose = currentClose;
    let ema50M15 = ema50;
    if (m15Source.length >= 10) {
      const m15Closes = m15Source.map((c) => c.close);
      m15LastClose = m15Closes[m15Closes.length - 1];
      const m15EmaSeries = calculateEmaSeries(m15Closes, Math.min(50, m15Closes.length));
      ema50M15 = m15EmaSeries[m15EmaSeries.length - 1];
    }

    if (buyCount === sellCount) {
      if (m15LastClose > ema50M15) buyCount += 1.0;
      else if (m15LastClose < ema50M15) sellCount += 1.0;
    }

    if (buyCount > sellCount) {
      direction = SignalDirection.BULLISH;
      const total = buyCount + sellCount;
      confidence = Math.min(95, Math.floor((Math.max(buyCount, sellCount) / (total + 0.01)) * 100.0));
      quality = confidence >= 85 ? SignalQuality.HIGH_PROBABILITY : SignalQuality.MODERATE;
    } else if (sellCount > buyCount) {
      direction = SignalDirection.BEARISH;
      const total = buyCount + sellCount;
      confidence = Math.min(95, Math.floor((Math.max(buyCount, sellCount) / (total + 0.01)) * 100.0));
      quality = confidence >= 85 ? SignalQuality.HIGH_PROBABILITY : SignalQuality.MODERATE;
    } else {
      direction = SignalDirection.NEUTRAL;
      confidence = 50;
      quality = SignalQuality.WAIT_RANGE;
    }

    var computedEma50M15 = ema50M15;
    var computedM15Aligned =
      direction === SignalDirection.BULLISH
        ? m15LastClose > ema50M15
        : direction === SignalDirection.BEARISH
        ? m15LastClose < ema50M15
        : false;
  }

  const clampedRR = clamp(targetRiskReward, 1.2, 4.0);
  const risk = Math.max(atr14 * clamp(atrStopMultiplier, 1.0, 3.0), currentClose * 0.0005);

  const entryPrice = currentClose;
  let stopLoss;
  let takeProfit;
  let pendingOrderTypeArabic;

  if (direction === SignalDirection.BEARISH) {
    pendingOrderTypeArabic = 'أمر بيع معلق (Sell Limit)';
    stopLoss = entryPrice + risk;
    takeProfit = entryPrice - risk * clampedRR;
  } else if (direction === SignalDirection.BULLISH) {
    pendingOrderTypeArabic = 'أمر شراء معلق (Buy Limit)';
    stopLoss = entryPrice - risk;
    takeProfit = entryPrice + risk * clampedRR;
  } else {
    pendingOrderTypeArabic = 'نقطة مراقبة الاختراق';
    stopLoss = entryPrice - risk;
    takeProfit = entryPrice + risk * clampedRR;
  }

  const emaSpreadNorm = clamp((ema20 - ema50) / atr14, -3.0, 3.0);
  const emaScore = ((emaSpreadNorm + 3.0) / 6.0) * 100.0;
  const fgRaw = rsi14 * 0.45 + channelPositionPct * 0.3 + emaScore * 0.25;
  const fearGreedScore = clamp(Math.round(fgRaw), 5, 95);

  const timestampRaw = String(candles[candles.length - 1].datetime || '');
  const timestampDisplay = timestampRaw.includes(' ') ? timestampRaw.split(' ').slice(1).join(' ') : timestampRaw;

  const indicators = {
    rsi14,
    ema20,
    ema50,
    ema200,
    ema50M15: typeof computedEma50M15 === 'number' ? computedEma50M15 : ema50,
    isM15Ema50Aligned: Boolean(computedM15Aligned),
    macdLine: macd.line,
    macdSignal: macd.signal,
    macdHistogram: macd.histogram,
    atr14,
    adx14: adx.adx,
    plusDi: adx.plusDi,
    minusDi: adx.minusDi,
    adxLabelArabic: adxStatusLabel(adx.adx),
    fearGreedScore,
    fearGreedLabelArabic: fearGreedStatusLabel(fearGreedScore),
    channelPositionPercent: channelPositionPct,
    pivots,
    ema20Series,
    ema50Series,
    whaleDetected: liveWhale !== 0
  };

  return buildSignalResult({
    instrument,
    timeframe,
    sourceBadge,
    timestampDisplay,
    currentPrice: currentClose,
    changePct,
    direction,
    confidence,
    quality,
    pendingOrderTypeArabic,
    entryPrice,
    stopLoss,
    takeProfit,
    isMt5Synced: false,
    indicators,
    candles,
    utcHourOverride,
    isWeekendOverride: false
  });
}

function analyzeManualPrice({
  instrument,
  timeframe,
  manualPrice,
  optionalHigh = null,
  optionalLow = null,
  optionalPrevClose = null,
  baseCandles = [],
  targetRiskReward = 2.4,
  atrStopMultiplier = 1.5,
  utcHourOverride = null,
  isWeekendOverride = null,
  botContext = {}
}) {
  if (!Number.isFinite(manualPrice) || manualPrice <= 0.0) {
    throw new Error('يجب أن يكون السعر المدخل أكبر من صفر.');
  }

  if (baseCandles && baseCandles.length >= 30) {
    const last = baseCandles[baseCandles.length - 1];
    const updatedLast = {
      ...last,
      datetime: 'سعر يدوي',
      high: Math.max(last.high, manualPrice, optionalHigh ?? manualPrice),
      low: Math.min(last.low, manualPrice, optionalLow ?? manualPrice),
      close: manualPrice
    };
    const combined = [...baseCandles.slice(0, -1), updatedLast];
    return analyzeCandles({
      instrument,
      timeframe,
      candles: combined,
      sourceBadge: 'سعر يدوي + السوق',
      targetRiskReward,
      atrStopMultiplier,
      utcHourOverride,
      isWeekendOverride,
      botContext
    });
  }

  let defaultVol = 0.003;
  if (instrument.symbol === 'XAU/USD') defaultVol = 0.0045;
  else if (instrument.symbol === 'XAG/USD') defaultVol = 0.007;
  else if (instrument.symbol === 'XPT/USD') defaultVol = 0.0055;
  else if (['BTC/USD', 'ETH/USD', 'SOL/USD', 'BNB/USD'].includes(instrument.symbol)) defaultVol = 0.014;

  const estimatedSpan = manualPrice * defaultVol;
  const high = Math.max(manualPrice, optionalHigh ?? manualPrice + estimatedSpan);
  const low = Math.min(manualPrice, optionalLow ?? manualPrice - estimatedSpan);
  const span = Math.max(high - low, manualPrice * 0.0008);
  const prevClose = optionalPrevClose ?? (high + low) / 2.0;

  const pivots = computePivots(high, low, prevClose);
  const channelPos = clamp(((manualPrice - low) / span) * 100.0, 0.0, 100.0);
  const changePct = prevClose !== 0.0 ? ((manualPrice - prevClose) / prevClose) * 100.0 : 0.0;

  const whaleDailyBias = computeWhaleDailyBias(botContext.dailyCandles || []);
  const multiTfBias = computeMultiDimensionalConsensus(botContext.multiTimeframeCandles || {});
  const botWeight = typeof botContext.botWeight === 'number' ? botContext.botWeight : 1.0;

  let buyCount = 0.0;
  let sellCount = 0.0;
  if (manualPrice > pivots.pivot) buyCount += 2.0;
  else if (manualPrice < pivots.pivot) sellCount += 2.0;
  if (manualPrice > prevClose) buyCount += 2.0;
  else if (manualPrice < prevClose) sellCount += 2.0;

  if (channelPos >= 65.0) buyCount += 2.0;
  else if (channelPos <= 35.0) sellCount += 2.0;
  else if (channelPos >= 54.0) buyCount += 1.0;
  else if (channelPos <= 46.0) sellCount += 1.0;

  if (whaleDailyBias > 0) buyCount += 1.0;
  else if (whaleDailyBias < 0) sellCount += 1.0;

  if (botWeight !== 1.0) {
    buyCount *= botWeight;
    sellCount *= botWeight;
  }

  if (multiTfBias > 0) buyCount += 2.0;
  else if (multiTfBias < 0) sellCount += 2.0;

  let direction;
  let confidence;
  let quality;
  if (botContext.isBotPunished || buyCount === sellCount) {
    direction = SignalDirection.NEUTRAL;
    confidence = botContext.isBotPunished ? 45 : 50;
    quality = SignalQuality.WAIT_RANGE;
  } else {
    direction = buyCount > sellCount ? SignalDirection.BULLISH : SignalDirection.BEARISH;
    const total = buyCount + sellCount;
    confidence = Math.min(95, Math.floor((Math.max(buyCount, sellCount) / (total + 0.01)) * 100.0));
    quality = confidence >= 85 ? SignalQuality.HIGH_PROBABILITY : SignalQuality.MODERATE;
  }

  const netBiasRatio = buyCount + sellCount > 0.0 ? (buyCount - sellCount) / (buyCount + sellCount) : 0.0;
  const score = netBiasRatio * 78.0;
  const absScore = Math.abs(score);

  const atrApprox = span * 0.65;
  const stopDist = atrApprox * clamp(atrStopMultiplier, 1.0, 3.0);
  const clampedRR = clamp(targetRiskReward, 1.2, 4.0);

  let entryPrice;
  let stopLoss;
  let takeProfit;
  let orderType;
  if (direction === SignalDirection.BULLISH) {
    orderType = 'أمر شراء معلق (Buy Limit)';
    entryPrice = (manualPrice + pivots.pivot) / 2.0;
    stopLoss = Math.min(entryPrice - stopDist, low - atrApprox * 0.2);
    const risk = Math.max(entryPrice - stopLoss, atrApprox * 0.5);
    takeProfit = entryPrice + risk * clampedRR;
  } else if (direction === SignalDirection.BEARISH) {
    orderType = 'أمر بيع معلق (Sell Limit)';
    entryPrice = (manualPrice + pivots.pivot) / 2.0;
    stopLoss = Math.max(entryPrice + stopDist, high + atrApprox * 0.2);
    const risk = Math.max(stopLoss - entryPrice, atrApprox * 0.5);
    takeProfit = entryPrice - risk * clampedRR;
  } else {
    orderType = 'نقطة مراقبة الاختراق';
    entryPrice = manualPrice;
    stopLoss = manualPrice - stopDist;
    takeProfit = manualPrice + stopDist * clampedRR;
  }

  const syntheticRsi = clamp(50.0 + (score / 78.0) * 24.0, 20.0, 80.0);
  const syntheticAdx = clamp(16.0 + (absScore / 78.0) * 24.0, 14.0, 42.0);
  const fearGreedScore = clamp(Math.round(syntheticRsi * 0.6 + channelPos * 0.4), 10, 90);

  const m15ManualCandles = (botContext.multiTimeframeCandles && botContext.multiTimeframeCandles.M15) || [];
  let m15ManualClose = manualPrice;
  let ema50M15Manual = prevClose;
  if (m15ManualCandles.length >= 10) {
    const m15Closes = m15ManualCandles.map((c) => c.close);
    m15ManualClose = m15Closes[m15Closes.length - 1];
    const m15EmaSeries = calculateEmaSeries(m15Closes, Math.min(50, m15Closes.length));
    ema50M15Manual = m15EmaSeries[m15EmaSeries.length - 1];
  }
  const m15ManualAligned =
    direction === SignalDirection.BULLISH
      ? m15ManualClose > ema50M15Manual
      : direction === SignalDirection.BEARISH
      ? m15ManualClose < ema50M15Manual
      : false;

  return buildSignalResult({
    instrument,
    timeframe,
    sourceBadge: 'سعر يدوي',
    timestampDisplay: 'حساب فوري',
    currentPrice: manualPrice,
    changePct,
    direction,
    confidence,
    quality,
    pendingOrderTypeArabic: orderType,
    entryPrice,
    stopLoss,
    takeProfit,
    isMt5Synced: false,
    utcHourOverride,
    isWeekendOverride: false,
    indicators: {
      rsi14: syntheticRsi,
      ema20: pivots.pivot,
      ema50: prevClose,
      ema200: (high + low) / 2.0,
      ema50M15: ema50M15Manual,
      isM15Ema50Aligned: m15ManualAligned,
      macdLine: manualPrice - pivots.pivot,
      macdSignal: 0.0,
      macdHistogram: manualPrice - prevClose,
      atr14: atrApprox,
      adx14: syntheticAdx,
      plusDi: direction === SignalDirection.BULLISH ? 28.0 : 16.0,
      minusDi: direction === SignalDirection.BEARISH ? 28.0 : 16.0,
      adxLabelArabic: adxStatusLabel(syntheticAdx),
      fearGreedScore,
      fearGreedLabelArabic: fearGreedStatusLabel(fearGreedScore),
      channelPositionPercent: channelPos,
      pivots,
      ema20Series: [],
      ema50Series: [],
      whaleDetected: false
    }
  });
}

function syncWithBrokerPrice(original, brokerPrice) {
  if (!Number.isFinite(brokerPrice) || brokerPrice <= 0.0) {
    throw new Error('السعر المدخل يجب أن يكون أكبر من صفر.');
  }
  const risk = Math.max(Math.abs(original.entryPrice - original.stopLoss), original.instrument.pipSize * 2);
  const reward = Math.abs(original.takeProfit - original.entryPrice);

  const newEntry = brokerPrice;
  const newSl = original.direction === SignalDirection.BEARISH ? brokerPrice + risk : brokerPrice - risk;
  const newTp = original.direction === SignalDirection.BEARISH ? brokerPrice - reward : brokerPrice + reward;

  return buildSignalResult({
    instrument: original.instrument,
    timeframe: original.timeframe,
    sourceBadge: 'MT5 مُزامَن • Live Price from: MT5',
    timestampDisplay: original.timestampDisplay,
    currentPrice: brokerPrice,
    changePct: original.priceChangePercent,
    direction: original.direction,
    confidence: original.confidencePercent,
    quality: original.quality,
    pendingOrderTypeArabic: original.pendingOrderTypeArabic,
    entryPrice: newEntry,
    stopLoss: newSl,
    takeProfit: newTp,
    isMt5Synced: true,
    indicators: original.indicators,
    isWeekendOverride: typeof original.isWeekendClosed === 'boolean' ? original.isWeekendClosed : null,
    existingFilters: original.safetyFilters
  });
}

function calculateRecommendedLotSize({ accountBalanceUsd, riskPercent, entryPrice, stopLoss, instrument }) {
  if (accountBalanceUsd <= 0 || riskPercent <= 0) return 0.01;
  const riskUsd = accountBalanceUsd * (riskPercent / 100.0);
  const slDistance = Math.max(Math.abs(entryPrice - stopLoss), instrument.pipSize);
  let rawLot;
  if (instrument.symbol.endsWith('/JPY')) {
    const pips = slDistance / instrument.pipSize;
    rawLot = riskUsd / Math.max(pips * 6.8, 1.0);
  } else if (instrument.category === 'CRYPTO' || instrument.category === 'INDICES') {
    rawLot = riskUsd / Math.max(slDistance, 1.0);
  } else {
    rawLot = riskUsd / Math.max(slDistance * instrument.contractSize, 1.0);
  }
  return clamp(Math.round(rawLot * 100.0) / 100.0, 0.01, 50.0);
}

function computeMarketSentiment(signal) {
  const ind = signal.indicators;
  const atrRatio = signal.currentPrice > 0.0 ? ind.atr14 / signal.currentPrice : 0.0;
  if (
    ind.whaleDetected ||
    signal.confidencePercent >= 88 ||
    ind.adx14 >= 35.0 ||
    atrRatio >= 0.008 ||
    ind.fearGreedScore < 20 ||
    ind.fearGreedScore > 80
  ) {
    return MarketSentimentLevel.EXPLOSIVE;
  }
  if (signal.direction === SignalDirection.NEUTRAL || ind.adx14 < 15.0 || signal.safetyPassedCount <= 2) {
    return MarketSentimentLevel.CHOPPY;
  }
  return MarketSentimentLevel.CALM;
}

const MAX_BROKER_DIFF_PERCENT = 0.1;
const PRICE_MISMATCH_WARNING_ARABIC = '⚠️ فرق السعر كبير! تحقق من المزامنة';

function evaluatePriceAccuracy(appPrice, brokerPrice) {
  const a = Number(appPrice);
  const b = Number(brokerPrice);
  if (!Number.isFinite(a) || a <= 0 || !Number.isFinite(b) || b <= 0) {
    return {
      appPrice: Number.isFinite(a) ? a : 0,
      brokerPrice: Number.isFinite(b) && b > 0 ? b : null,
      diffPercent: 0,
      isBlocked: false,
      warningMessage: null
    };
  }
  const diffPercent = (Math.abs(a - b) / b) * 100.0;
  const isBlocked = diffPercent > MAX_BROKER_DIFF_PERCENT;
  return {
    appPrice: a,
    brokerPrice: b,
    diffPercent,
    isBlocked,
    warningMessage: isBlocked ? PRICE_MISMATCH_WARNING_ARABIC : null
  };
}

module.exports = {
  MAX_BROKER_DIFF_PERCENT,
  PRICE_MISMATCH_WARNING_ARABIC,
  evaluatePriceAccuracy,
  SignalDirection,
  SignalQuality,
  GatekeeperStatus,
  MarketSentimentLevel,
  isUtcWeekendNow,
  analyzeCandles,
  analyzeManualPrice,
  syncWithBrokerPrice,
  calculateRecommendedLotSize,
  evaluateFiveCoreFilters,
  evaluateEightGatekeeperFilters,
  evaluateSevenSafetyFilters,
  computeMarketSentiment,
  calculateEmaSeries,
  calculateMacd,
  computeBotRsi,
  computeBotAtr,
  computeBotAdx,
  detectLiveWhale,
  detectKillCandle
};
