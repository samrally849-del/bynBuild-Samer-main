'use strict';

const { formatPrice } = require('./instruments');

const DANGER_KEYWORDS = [
  'fed', 'fomc', 'powell', 'war', 'crash', 'crisis', 'panic',
  'emergency', 'strike', 'cpi', 'nfp', 'rate decision',
  'حرب', 'انهيار', 'الفيدرالي', 'أزمة', 'طوارئ'
];

function clamp(v, minVal, maxVal) {
  return Math.max(minVal, Math.min(maxVal, v));
}

function buildHeatmapTile(instrument, candles) {
  if (!candles || candles.length < 15) return null;
  const closes = candles.map((c) => c.close);
  const lastClose = closes[closes.length - 1];
  const prevClose = closes[closes.length - 2];
  const changePct = prevClose !== 0 ? ((lastClose - prevClose) / prevClose) * 100.0 : 0.0;

  const lookback = closes.slice(-14);
  let gainSum = 0;
  let lossSum = 0;
  for (let i = 1; i < lookback.length; i++) {
    const diff = lookback[i] - lookback[i - 1];
    if (diff > 0) gainSum += diff;
    else lossSum += Math.abs(diff);
  }
  const count = Math.max(1, lookback.length - 1);
  const gainAvg = gainSum / count;
  const lossAvg = lossSum / count;
  const rsi = lossAvg === 0 ? 100.0 : 100.0 - 100.0 / (1.0 + gainAvg / lossAvg);

  const sliceFast = closes.slice(-8);
  const sliceSlow = closes.slice(-21);
  const emaFast = sliceFast.reduce((a, b) => a + b, 0) / sliceFast.length;
  const emaSlow = sliceSlow.reduce((a, b) => a + b, 0) / sliceSlow.length;

  let trendScore = -20;
  if (lastClose > emaFast && emaFast > emaSlow) trendScore = 45;
  else if (lastClose < emaFast && emaFast < emaSlow) trendScore = -45;
  else if (lastClose > emaSlow) trendScore = 20;

  const rsiScore = Math.round(clamp((rsi - 50.0) * 1.1, -55, 55));
  const combined = clamp(trendScore + rsiScore, -100, 100);

  let direction = 'NEUTRAL';
  if (combined >= 18) direction = 'BULLISH';
  else if (combined <= -18) direction = 'BEARISH';

  let signalLabelArabic = 'محايد';
  if (combined >= 55) signalLabelArabic = 'شراء قوي';
  else if (combined >= 18) signalLabelArabic = 'شراء';
  else if (combined <= -55) signalLabelArabic = 'بيع قوي';
  else if (combined <= -18) signalLabelArabic = 'بيع';

  return {
    symbol: instrument.symbol,
    arabicName: instrument.arabicName,
    price: lastClose,
    decimals: instrument.decimals,
    changePct,
    direction,
    strengthScore: combined,
    signalLabelArabic
  };
}

function buildWhaleLiquidityNodes(primarySignal, candles, heatmapTiles) {
  const nodes = [];
  const sourceTiles =
    heatmapTiles && heatmapTiles.length > 0
      ? heatmapTiles.slice(0, 10)
      : primarySignal
      ? [
          {
            symbol: primarySignal.instrument.symbol,
            arabicName: primarySignal.instrument.arabicName,
            price: primarySignal.currentPrice,
            decimals: primarySignal.instrument.decimals,
            changePct: primarySignal.priceChangePercent,
            direction: primarySignal.direction,
            strengthScore:
              primarySignal.direction === 'BEARISH'
                ? -primarySignal.confidencePercent
                : primarySignal.confidencePercent,
            signalLabelArabic: primarySignal.directionArabicTitle
          }
        ]
      : [];

  sourceTiles.forEach((tile, idx) => {
    const goldenAngle = idx * 2.399963;
    const elevation = ((idx % 5) - 2) * 0.34;
    const r = 0.55 + (idx % 3) * 0.14;
    const x = clamp(r * Math.cos(goldenAngle), -0.92, 0.92);
    const z = clamp(r * Math.sin(goldenAngle), -0.92, 0.92);
    const intensity = clamp(Math.abs(tile.strengthScore) / 100.0, 0.32, 1.0);
    const isPrimaryWhale =
      primarySignal &&
      primarySignal.instrument?.symbol === tile.symbol &&
      Boolean(primarySignal.indicators?.whaleDetected);

    nodes.push({
      id: `whale_${tile.symbol}`,
      symbol: tile.symbol,
      label: `${tile.symbol} (${tile.signalLabelArabic})`,
      x,
      y: clamp(elevation, -0.85, 0.85),
      z,
      intensity: isPrimaryWhale ? 1.0 : intensity,
      volumeUsdMillions: (12.0 + intensity * 84.0) * (isPrimaryWhale ? 2.2 : 1.0),
      isBullishPool: tile.direction !== 'BEARISH'
    });
  });

  if (candles && candles.length >= 10 && primarySignal) {
    const tail20 = candles.slice(-20);
    const avgRange = Math.max(
      1e-6,
      tail20.reduce((sum, c) => sum + Math.abs(c.high - c.low), 0) / tail20.length
    );
    candles.slice(-16).forEach((c, idx) => {
      const ratio = Math.abs(c.high - c.low) / avgRange;
      if (ratio >= 1.85) {
        const angle = idx * 0.9;
        const pTxt = formatPrice(c.close, primarySignal.instrument.decimals);
        nodes.push({
          id: `candle_pool_${idx}`,
          symbol: pTxt,
          label: `كتلة سيولة @ ${pTxt}`,
          x: 0.45 * Math.cos(angle),
          y: c.close >= c.open ? 0.55 : -0.55,
          z: 0.45 * Math.sin(angle),
          intensity: clamp(ratio / 3.5, 0.4, 1.0),
          volumeUsdMillions: ratio * 35.0,
          isBullishPool: c.close >= c.open
        });
      }
    });
  }

  return nodes;
}

function detectDarkPoolLiquidityZones(candles, currentPrice) {
  if (!candles || candles.length < 12) return [];
  const recent = candles.slice(-60);
  const avgRange = Math.max(
    1e-6,
    recent.reduce((sum, c) => sum + Math.abs(c.high - c.low), 0) / recent.length
  );
  const zones = [];

  for (const c of recent) {
    const range = Math.abs(c.high - c.low);
    const upperWick = Math.max(0.0, c.high - Math.max(c.open, c.close));
    const lowerWick = Math.max(0.0, Math.min(c.open, c.close) - c.low);
    const isSpike = range >= avgRange * 1.75;
    const isHeavyWick = upperWick >= avgRange * 0.9 || lowerWick >= avgRange * 0.9;
    if (isSpike || isHeavyWick) {
      const bull = c.close >= c.open || lowerWick > upperWick;
      const zLow = bull ? c.low : Math.max(c.open, c.close);
      const zHigh = bull ? Math.min(c.open, c.close) : c.high;
      const lo = Math.min(zLow, zHigh);
      const hi = Math.max(Math.max(zLow, zHigh), lo + avgRange * 0.25);
      const center = (lo + hi) / 2.0;
      const strength = clamp(range / (avgRange * 3.0), 0.45, 1.0);
      if (!zones.some((z) => Math.abs(z.centerPrice - center) < avgRange * 0.85)) {
        const bullishSupport = bull || center <= currentPrice;
        zones.push({
          priceLow: lo,
          priceHigh: hi,
          centerPrice: center,
          strength,
          isBullishSupport: bullishSupport,
          label: bullishSupport ? 'Dark Pool طلب مؤسسي' : 'Dark Pool عرض مؤسسي'
        });
      }
    }
  }
  return zones.slice(-4);
}

function scanNewsForDanger(events = [], customHeadlineInput = '') {
  const now = Date.now();
  const windowMs = 6 * 60 * 60 * 1000;

  if (customHeadlineInput && customHeadlineInput.trim()) {
    const lower = customHeadlineInput.trim().toLowerCase();
    const hit = DANGER_KEYWORDS.find((kw) => lower.includes(kw));
    if (hit) {
      return {
        hasDanger: true,
        matchedKeyword: hit.toUpperCase(),
        headline: customHeadlineInput.trim(),
        source: 'فحص صياد الأخبار المباشر',
        severityArabic: 'إنذار أحمر حرج 🔴',
        voiceWarningArabic: 'بيست يحذرك: هناك خبر خطير الآن، لا تتداول!'
      };
    }
  }

  const matching = (events || []).find((ev) => {
    const inWindow = Math.abs((ev.timestampMillis || 0) - now) <= windowMs || (ev.timestampMillis || 0) >= now;
    if (!inWindow) return false;
    const titleLower = String(ev.title || '').toLowerCase();
    return DANGER_KEYWORDS.some((kw) => titleLower.includes(kw));
  });

  if (matching) {
    const hit = DANGER_KEYWORDS.find((kw) => String(matching.title || '').toLowerCase().includes(kw));
    return {
      hasDanger: true,
      matchedKeyword: (hit || 'RISK').toUpperCase(),
      headline: `${matching.currency}: ${matching.title} (${matching.timeLabel || ''})`,
      source: 'مفكرة الأسواق العالمية',
      severityArabic: 'خطر تقلبات حاد 🔴',
      voiceWarningArabic: 'بيست يحذرك: هناك خبر خطير الآن، لا تتداول!'
    };
  }

  return {
    hasDanger: false,
    matchedKeyword: null,
    headline: 'لم يتم رصد كلمات خطرة (Fed / War / Crash) في النافذة الحالية.',
    source: 'رادار الأخبار العالمي',
    severityArabic: 'الوضع الإخباري مستقر 🟢',
    voiceWarningArabic: ''
  };
}

function evaluateMonitoredTradeReversal(trade, latestSignal) {
  if (!trade || !latestSignal) return trade;
  if (String(trade.symbol || '').toUpperCase() !== String(latestSignal.instrument?.symbol || '').toUpperCase()) {
    return trade;
  }
  const ind = latestSignal.indicators || {};
  const dec = latestSignal.instrument?.decimals ?? 2;
  const slHit =
    trade.stopLoss !== null &&
    trade.stopLoss !== undefined &&
    ((trade.direction === 'BULLISH' && latestSignal.currentPrice <= trade.stopLoss) ||
      (trade.direction === 'BEARISH' && latestSignal.currentPrice >= trade.stopLoss));

  const reversedSignal =
    (trade.direction === 'BULLISH' && latestSignal.direction === 'BEARISH' && latestSignal.confidencePercent >= 62) ||
    (trade.direction === 'BEARISH' && latestSignal.direction === 'BULLISH' && latestSignal.confidencePercent >= 62);

  const emaMomentumFlip =
    (trade.direction === 'BULLISH' && latestSignal.currentPrice < ind.ema20 && ind.macdHistogram < 0 && ind.rsi14 < 45) ||
    (trade.direction === 'BEARISH' && latestSignal.currentPrice > ind.ema20 && ind.macdHistogram > 0 && ind.rsi14 > 55);

  const danger = Boolean(slHit || reversedSignal || emaMomentumFlip);
  let reason = 'الصفقة تحت المراقبة — لا يوجد انعكاس خطر حالياً.';
  if (slHit) reason = `السعر كسر مستوى الحماية المحدد (${formatPrice(trade.stopLoss, dec)})!`;
  else if (reversedSignal) reason = `اتجاه بيست انعكس بقوة (${latestSignal.directionArabicTitle} بثقة ${latestSignal.confidencePercent}%).`;
  else if (emaMomentumFlip) reason = 'انكسر متوسط EMA20 مع تراجع MACD و RSI ضد صفقتك.';

  return {
    ...trade,
    isReversingAgainstUser: danger,
    alertReasonArabic: reason
  };
}

function buildOracleScenario(signal) {
  if (!signal) return null;
  const rawConf = clamp(signal.confidencePercent || 50, 50, 95);
  const adx = Number(signal.indicators?.adx14 ?? 22);
  let choppyProb = 14;
  if (signal.direction === 'NEUTRAL') choppyProb = 34;
  else if (adx < 16) choppyProb = 28;
  else if (adx < 22) choppyProb = 18;
  else if (rawConf >= 84) choppyProb = 10;
  choppyProb = clamp(choppyProb, 8, 40);

  const pool = 100 - choppyProb;
  let bullShare = 0.5;
  if (signal.direction === 'BULLISH') bullShare = clamp(rawConf / 100.0, 0.62, 0.88);
  else if (signal.direction === 'BEARISH') bullShare = clamp(1.0 - rawConf / 100.0, 0.12, 0.38);

  const upProb = clamp(Math.floor(pool * bullShare), 8, pool - 8);
  const downProb = pool - upProb;

  const moveSpan = Math.max((signal.indicators?.atr14 || 0) * 2.2, Math.abs(signal.takeProfit - signal.entryPrice));
  const choppyHalfWidth = Math.max((signal.indicators?.atr14 || 0) * 0.65, moveSpan * 0.28);
  const upTarget = signal.direction === 'BULLISH' ? signal.takeProfit : signal.currentPrice + moveSpan;
  const downTarget = signal.direction === 'BEARISH' ? signal.takeProfit : signal.currentPrice - moveSpan;
  const choppyLow = signal.currentPrice - choppyHalfWidth;
  const choppyHigh = signal.currentPrice + choppyHalfWidth;
  const dec = signal.instrument?.decimals ?? 2;

  return {
    upProbabilityPercent: upProb,
    upTargetPrice: upTarget,
    downProbabilityPercent: downProb,
    downTargetPrice: downTarget,
    choppyProbabilityPercent: choppyProb,
    choppyLowPrice: choppyLow,
    choppyHighPrice: choppyHigh,
    currentPrice: signal.currentPrice,
    decimals: dec,
    symbol: signal.instrument.symbol,
    summaryArabic: `البصيرة تتوقع لـ ${signal.instrument.symbol}: صعود قوي ${upProb}% (UP) نحو ${formatPrice(upTarget, dec)} • هبوط قوي ${downProb}% (DOWN) نحو ${formatPrice(downTarget, dec)} • تذبذب عرضي ${choppyProb}% (CHOPPY) بين ${formatPrice(choppyLow, dec)} و ${formatPrice(choppyHigh, dec)}.`
  };
}

function calculateDreamProjection({ startingBalanceUsd = 1000, winRatePercent = 68, riskPercent = 1.5, riskReward = 2.2, tradesPerMonth = 18 }) {
  const start = Math.max(50, Number(startingBalanceUsd) || 1000);
  const wr = clamp((Number(winRatePercent) || 68) / 100.0, 0.3, 0.85);
  const riskFrac = clamp((Number(riskPercent) || 1.5) / 100.0, 0.0025, 0.05);
  const rr = clamp(Number(riskReward) || 2.2, 1.2, 4.0);

  const perTrade = wr * riskFrac * rr - (1.0 - wr) * riskFrac;
  const monthlyMult = clamp(Math.pow(1.0 + perTrade, tradesPerMonth), 0.75, 1.45);
  const monthlyGrowthPercent = (monthlyMult - 1.0) * 100.0;

  const curvePoints = [];
  for (let m = 0; m <= 12; m++) {
    curvePoints.push({
      monthIndex: m,
      label: m === 0 ? 'الآن' : `ش${m}`,
      balanceUsd: start * Math.pow(monthlyMult, m)
    });
  }
  const oneYearBalanceUsd = curvePoints[curvePoints.length - 1].balanceUsd;
  const summaryArabic =
    monthlyGrowthPercent > 0
      ? `إذا واصلت الانضباط بنفس نسبة النجاح (${Math.round(winRatePercent)}%)، قد يصل رصيدك إلى $${Math.round(oneYearBalanceUsd).toLocaleString('en-US')} خلال سنة واحدة.`
      : 'حسّن العائد للمخاطرة أو دقة الدخول لتحقيق نمو إيجابي متراكم خلال 12 شهراً.';

  return {
    startingBalanceUsd: start,
    oneYearBalanceUsd,
    winRatePercent,
    monthlyGrowthPercent,
    curvePoints,
    summaryArabic
  };
}

function buildDigitalTwinProfile({ winCount = 0, lossCount = 0, consecutiveLosses = 0, riskPercent = 1.0 }) {
  const total = winCount + lossCount;
  const riskScore = clamp(
    consecutiveLosses * 28 + (riskPercent > 2.5 ? 22 : 0) + (total >= 4 && lossCount > winCount ? 20 : 0),
    8,
    98
  );

  let stateKey = 'DISCIPLINED';
  let stateArabic = 'منضبط ومستقر 🟢';
  let warningArabic = 'توأمك الرقمي مطمئن: أسلوبك الحالي متزن وتنضبط لقواعد الفلاتر الخمسة بشكل ممتاز.';
  let coachingTipArabic = 'استمر بتوثيق أفضل صفقاتك في خزانة الأسرار لتعزيز الثبات.';

  if (consecutiveLosses >= 2 || riskScore >= 65) {
    stateKey = 'EMOTIONAL';
    stateArabic = 'تداول عاطفي خطير 🔴';
    warningArabic = `توأمك الرقمي يحذرك: لاحظت خسائر متتالية (${consecutiveLosses}) — خطر التداول الانتقامي مرتفع! خفف الحجم أو توقف الآن.`;
    coachingTipArabic = 'القاعدة الذهبية: صفقتان خاسرتان = توقف فوري ومراجعة الشارت.';
  } else if (consecutiveLosses === 1 || riskPercent > 2.0 || riskScore >= 38) {
    stateKey = 'CAUTIOUS';
    stateArabic = 'متوتر قليلاً — التزم بالخطة 🟡';
    warningArabic = `توأمك الرقمي يراقبك: التزم بنسبة مخاطرة ثابتة (${Number(riskPercent).toFixed(1)}%) ولا تطارد الشموع السريعة.`;
    coachingTipArabic = 'ركز فقط على صفقات بثقة 80%+ وتوافق 4/5 أو 5/5 فلاتر.';
  }

  return {
    stateKey,
    stateArabic,
    emotionalRiskScore: riskScore,
    winCount,
    lossCount,
    consecutiveLosses,
    warningArabic,
    coachingTipArabic
  };
}

function buildRoyalDecree(signal) {
  if (!signal) {
    return {
      isActive: false,
      headlineArabic: 'المرسوم الملكي: بانتظار رصد الحيتان أو الإشارة الذهبية...',
      subDetailArabic: 'الرادار يراقب السيولة المؤسسية الآن',
      symbol: 'XAU/USD',
      confidencePercent: 0,
      isBullish: true,
      whaleDetected: false
    };
  }
  if (signal.isBlockedByGatekeepers || signal.gatekeeperStatus === 'BLOCKED') {
    return {
      isActive: false,
      headlineArabic: '⏸️ الفلاتر غير مكتملة',
      subDetailArabic: `الفلاتر الأساسية: ${signal.safetyPassedCount ?? 0}/5 ناجح — يلزم 3/5 على الأقل لفتح الإشارة`,
      symbol: signal.instrument?.symbol || 'XAU/USD',
      confidencePercent: 0,
      isBullish: true,
      whaleDetected: false
    };
  }
  const isGolden = signal.direction !== 'NEUTRAL' && signal.confidencePercent >= 85;
  const whale = Boolean(signal.indicators?.whaleDetected);
  const active = whale || isGolden;
  const isBullish = signal.direction !== 'BEARISH';
  const headlineArabic =
    active && isBullish
      ? 'مرسوم ملكي: الحيتان تشتري الآن، استعد للهجوم'
      : active && !isBullish
      ? 'مرسوم ملكي: الحيتان تبيع بقوة الآن، استعد للهجوم'
      : 'لا يوجد هجوم حيتان حالياً — العرش يراقب بصمت';
  const triggerReason =
    whale && isGolden
      ? `نشاط حيتان + إشارة ذهبية (${signal.confidencePercent}%)`
      : whale
      ? 'رصد تدفق حيتان مفاجئ'
      : isGolden
      ? `إشارة ذهبية عالية الثقة (${signal.confidencePercent}%)`
      : `ثقة حالية ${signal.confidencePercent}%`;
  return {
    isActive: active,
    headlineArabic,
    subDetailArabic: `${signal.instrument?.symbol || 'XAU/USD'} • ${triggerReason}`,
    symbol: signal.instrument?.symbol || 'XAU/USD',
    confidencePercent: signal.confidencePercent || 0,
    isBullish,
    whaleDetected: whale
  };
}

function buildBeastThroneWisdom({
  winCount = 0,
  lossCount = 0,
  consecutiveLosses = 0,
  isTimeLocked = false,
  riskPercent = 1.0,
  monitoredTrades = [],
  prophecies = [],
  latestSignal = null
}) {
  const reversingTrade = (monitoredTrades || []).find((t) => t.isReversingAgainstUser);
  const resolved = (prophecies || []).filter((p) => p.status !== 'PENDING');
  const prophecyAcc =
    resolved.length > 0
      ? Math.round((resolved.filter((p) => p.status === 'CORRECT').length * 100) / resolved.length)
      : -1;

  if (isTimeLocked || consecutiveLosses >= 3) {
    return {
      titleArabic: 'حكمة اليوم من بيست',
      adviceArabic: `سجلت ${consecutiveLosses} خسائر متتالية — الملك الحقيقي يعرف متى يغمد سيفه؛ استرح الآن ودع القفل الزمني يحمي رأس مالك.`,
      focusTagArabic: 'حماية التاج ورأس المال'
    };
  }
  if (reversingTrade) {
    return {
      titleArabic: 'حكمة اليوم من بيست',
      adviceArabic: `العين الساهرة رصدت انعكاساً ضد صفقتك على ${reversingTrade.symbol} — تأمين الأرباح أو الخروج المبكر حكمة الملوك.`,
      focusTagArabic: 'إدارة الصفقة المفتوحة'
    };
  }
  if (consecutiveLosses === 2) {
    return {
      titleArabic: 'حكمة اليوم من بيست',
      adviceArabic: 'خسارتان متتاليتان ترفعان خطر التداول الانتقامي — خفف المخاطرة لنصف المعتاد ولا تدخل إلا بتوافق 4/5 فلاتر.',
      focusTagArabic: 'كسر موجة التسرع'
    };
  }
  if (consecutiveLosses === 1) {
    return {
      titleArabic: 'حكمة اليوم من بيست',
      adviceArabic: 'بعد خسارتك الأخيرة، تذكر أن الخسارة الصغيرة درع يحمي الحساب — التزم بوقف الخسارة ولا تحركه أبداً.',
      focusTagArabic: 'انضباط وقف الخسارة'
    };
  }
  if (riskPercent > 2.2) {
    return {
      titleArabic: 'حكمة اليوم من بيست',
      adviceArabic: `مخاطرتك الحالية (${Number(riskPercent).toFixed(1)}%) مرتفعة نسبياً — خفضها إلى 1% يمنحك نفساً طويلاً للسيطرة على السوق.`,
      focusTagArabic: 'وزن المخاطرة الملكي'
    };
  }
  if (winCount >= 3 && winCount > lossCount) {
    return {
      titleArabic: 'حكمة اليوم من بيست',
      adviceArabic: `أداؤك قوي بـ ${winCount} صفقات رابحة مقابل ${lossCount} خاسرة — احذر من الثقة المفرطة وحافظ على لوت ثابت وانضباط الفلاتر الخمسة.`,
      focusTagArabic: 'ثبات المنتصرين'
    };
  }
  if (prophecyAcc >= 0 && prophecyAcc <= 49 && resolved.length >= 3) {
    return {
      titleArabic: 'حكمة اليوم من بيست',
      adviceArabic: `دقة النبوءات الأخيرة (${prophecyAcc}%) تدعو للتركيز على توافق EMA 50 (15m) وانتظار إشارة 5/5.`,
      focusTagArabic: 'فلترة الدخول'
    };
  }
  if (latestSignal && latestSignal.safetyPassedCount <= 2) {
    return {
      titleArabic: 'حكمة اليوم من بيست',
      adviceArabic: `السوق على ${latestSignal.instrument?.symbol} يمرر ${latestSignal.safetyPassedCount}/5 فلاتر فقط — يلزم 3/5 على الأقل لفتح الإشارة.`,
      focusTagArabic: 'صبر القناص'
    };
  }
  return {
    titleArabic: 'حكمة اليوم من بيست',
    adviceArabic: 'عرشك متوازن اليوم: راقب توافق EMA 50 (15m) مع ADX ≥ 15، والتزم بلوت مدروس مع الفلاتر الخمسة.',
    focusTagArabic: 'القيادة المتزنة'
  };
}

const PATTERN_WINDOW = 8;

function formatArabicDurationFromMinutes(totalMinutes, candlesCount) {
  const candleLabel = `${candlesCount} شموع`;
  if (totalMinutes < 60) return `~${totalMinutes} دقيقة (${candleLabel})`;
  if (totalMinutes < 1440) {
    const h = Math.floor(totalMinutes / 60);
    const m = totalMinutes % 60;
    return m === 0 ? `~${h} ساعات (${candleLabel})` : `~${h} ساعة و ${m} دقيقة (${candleLabel})`;
  }
  const d = Math.floor(totalMinutes / 1440);
  const h = Math.floor((totalMinutes % 1440) / 60);
  return h === 0 ? `~${d} يوم (${candleLabel})` : `~${d} يوم و ${h} ساعة (${candleLabel})`;
}

function buildMultiDimensionalPrediction(signal, candles = []) {
  if (!signal) return null;
  const ind = signal.indicators || {};
  const pipSize = signal.instrument?.pipSize || 0.01;
  const targetDist = Math.abs((signal.takeProfit || signal.currentPrice) - signal.currentPrice);
  const atr = Math.max(ind.atr14 || 0, targetDist * 0.08, pipSize);
  const adxVelocity = clamp((ind.adx14 || 20) / 25.0, 0.72, 1.85);
  const momentumAligned =
    (signal.direction === 'BULLISH' && (ind.macdHistogram || 0) > 0) ||
    (signal.direction === 'BEARISH' && (ind.macdHistogram || 0) < 0);
  const momentumFactor = momentumAligned ? 1.15 : 0.88;

  const expectedCandles = clamp(
    Math.ceil(targetDist / (atr * 0.58 * adxVelocity * momentumFactor)),
    2,
    28
  );
  const tfSeconds = signal.timeframe?.seconds || 3600;
  const expectedMinutes = Math.max(1, Math.floor((expectedCandles * tfSeconds) / 60));
  const etaDisplayArabic = formatArabicDurationFromMinutes(expectedMinutes, expectedCandles);

  const rsi = ind.rsi14 ?? 50;
  const rsiStretch =
    signal.direction === 'BULLISH'
      ? Math.max(0, rsi - 58) * 1.35
      : signal.direction === 'BEARISH'
      ? Math.max(0, 42 - rsi) * 1.35
      : 22;

  const ema20 = ind.ema20 ?? signal.currentPrice;
  const emaDistAtr = Math.abs(signal.currentPrice - ema20) / atr;
  const emaStretchScore = clamp(emaDistAtr * 13.5, 0, 26);
  const channelPos = ind.channelPositionPercent ?? 50;
  const channelPenalty =
    (signal.direction === 'BULLISH' && channelPos > 75) ||
    (signal.direction === 'BEARISH' && channelPos < 25)
      ? 10
      : 0;
  const weakAdxPenalty = (ind.adx14 || 20) < 22 ? 13 : 0;

  const tail3 = (candles || []).slice(-3);
  let counterWickPenalty = 0;
  if (tail3.length > 0) {
    const avgRej =
      tail3.reduce((sum, c) => {
        const range = Math.max(Math.abs(c.high - c.low), atr * 0.2);
        if (signal.direction === 'BULLISH') return sum + Math.max(0, c.high - Math.max(c.open, c.close)) / range;
        if (signal.direction === 'BEARISH') return sum + Math.max(0, Math.min(c.open, c.close) - c.low) / range;
        return sum + 0.3;
      }, 0) / tail3.length;
    counterWickPenalty = clamp(avgRej * 16.0, 0, 14);
  }

  const pullbackProbabilityPercent = clamp(
    Math.round(18 + rsiStretch + emaStretchScore + channelPenalty + weakAdxPenalty + counterWickPenalty),
    12,
    89
  );
  const rawZone = signal.currentPrice * 0.62 + ema20 * 0.38;
  const pullbackZonePrice =
    signal.direction === 'BULLISH'
      ? Math.min(signal.currentPrice - atr * 0.25, Math.max(rawZone, signal.stopLoss + atr * 0.15))
      : signal.direction === 'BEARISH'
      ? Math.max(signal.currentPrice + atr * 0.25, Math.min(rawZone, signal.stopLoss - atr * 0.15))
      : ema20;

  let driver = 'اختبار السيولة القريبة';
  if (emaStretchScore >= 16) driver = 'ابتعاد السعر عن EMA20';
  else if (rsiStretch >= 14) driver = `تشبع نسبي في RSI (${Math.round(rsi)})`;
  else if (weakAdxPenalty > 0) driver = 'ضعف زخم ADX الحالي';

  const dec = signal.instrument?.decimals ?? 2;
  return {
    symbol: signal.instrument?.symbol || 'XAU/USD',
    targetPrice: signal.takeProfit,
    decimals: dec,
    expectedCandles,
    expectedMinutes,
    etaDisplayArabic,
    pullbackProbabilityPercent,
    pullbackZonePrice,
    pullbackDetailArabic: `احتمال تصحيح مؤقت ${pullbackProbabilityPercent}% نحو ${formatPrice(pullbackZonePrice, dec)} قبل بلوغ الهدف (${driver}).`
  };
}

function extractPatternVector(candles = []) {
  if (!candles || candles.length < PATTERN_WINDOW) return [];
  const win = candles.slice(-PATTERN_WINDOW);
  const avgRange = Math.max(
    1e-9,
    win.reduce((s, c) => s + Math.abs(c.high - c.low), 0) / win.length
  );
  const raw = [];
  for (let i = 0; i < win.length; i++) {
    const c = win[i];
    const prevClose = i === 0 ? c.open : win[i - 1].close;
    raw.push((c.close - c.open) / avgRange);
    raw.push(Math.max(0, c.high - Math.max(c.open, c.close)) / avgRange);
    raw.push(Math.max(0, Math.min(c.open, c.close) - c.low) / avgRange);
    raw.push((c.close - prevClose) / avgRange);
  }
  const norm = Math.max(1e-9, Math.sqrt(raw.reduce((s, x) => s + x * x, 0)));
  return raw.map((x) => x / norm);
}

function cosineSimilarity(a, b) {
  if (!a || !b || a.length !== b.length || a.length === 0) return 0;
  let dot = 0;
  for (let i = 0; i < a.length; i++) dot += a[i] * b[i];
  return dot;
}

function captureHistoricalKineticSnapshot(candles = [], instrument, timeframeLabel = '1h') {
  const horizon = 6;
  if (!candles || candles.length < PATTERN_WINDOW + horizon + 2) return null;
  const endIdx = candles.length - horizon;
  const slice = candles.slice(endIdx - PATTERN_WINDOW, endIdx);
  const vec = extractPatternVector(slice);
  if (!vec.length) return null;

  const anchor = slice[slice.length - 1];
  const future = candles.slice(endIdx);
  const delta = future[future.length - 1].close - anchor.close;
  const excursion =
    delta >= 0
      ? Math.max(...future.map((c) => c.high)) - anchor.close
      : anchor.close - Math.min(...future.map((c) => c.low));
  const pipSize = Math.max(1e-6, instrument?.pipSize || 0.01);
  const pipMove = Math.max(1, Math.round(Math.max(Math.abs(delta), excursion) / pipSize));
  const dateLabel = anchor.datetime || 'جلسة سابقة';

  return {
    id: `${instrument?.symbol || 'PAIR'}_${timeframeLabel}_${dateLabel}`,
    symbol: instrument?.symbol || 'XAU/USD',
    timeframeLabel,
    dateLabel,
    signatureVector: vec,
    pipMove,
    isBullishMove: delta >= 0
  };
}

function findKineticMemoryMatch(candles = [], instrument, storedPatterns = []) {
  const currentVec = extractPatternVector(candles);
  const pipSize = Math.max(1e-6, instrument?.pipSize || 0.01);
  const sym = String(instrument?.symbol || 'XAU/USD').toUpperCase();

  if (!currentVec.length) {
    return {
      matchedDate: 'بيانات أولية',
      similarityPercent: 70,
      pipMove: 25,
      isBullishMove: true,
      summaryMessageArabic: 'هذا النمط مشابه لتاريخ بيانات أولية، والذي أدى إلى حركة بمقدار 25 نقطة (pip).',
      isFromStoredMemory: false
    };
  }

  let bestCos = -2.0;
  let bestDate = 'جلسة تاريخية';
  let bestPips = 0;
  let bestBullish = true;
  let fromStored = false;

  (storedPatterns || [])
    .filter((r) => String(r.symbol || '').toUpperCase() === sym && Array.isArray(r.signatureVector) && r.signatureVector.length === currentVec.length)
    .forEach((rec) => {
      const cos = cosineSimilarity(currentVec, rec.signatureVector);
      if (cos > bestCos) {
        bestCos = cos;
        bestDate = rec.dateLabel || 'أرشيف محفوظ';
        bestPips = Math.max(1, Number(rec.pipMove) || 1);
        bestBullish = Boolean(rec.isBullishMove);
        fromStored = true;
      }
    });

  const horizon = 6;
  if (candles.length >= PATTERN_WINDOW + horizon + 4) {
    const maxStart = candles.length - PATTERN_WINDOW - horizon - 2;
    for (let start = 0; start <= maxStart; start++) {
      const win = candles.slice(start, start + PATTERN_WINDOW);
      const histVec = extractPatternVector(win);
      if (histVec.length !== currentVec.length) continue;
      const cos = cosineSimilarity(currentVec, histVec);
      if (cos > bestCos) {
        const endIdx = start + PATTERN_WINDOW;
        const anchorClose = win[win.length - 1].close;
        const future = candles.slice(endIdx, Math.min(candles.length, endIdx + horizon));
        const delta = future[future.length - 1].close - anchorClose;
        const excursion =
          delta >= 0
            ? Math.max(...future.map((c) => c.high)) - anchorClose
            : anchorClose - Math.min(...future.map((c) => c.low));
        bestCos = cos;
        bestDate = win[win.length - 1].datetime || `شمعة #${endIdx}`;
        bestPips = Math.max(1, Math.round(Math.max(Math.abs(delta), excursion) / pipSize));
        bestBullish = delta >= 0;
        fromStored = false;
      }
    }
  }

  if (bestPips === 0) {
    const tailMove = Math.abs(candles[candles.length - 1].close - candles[0].close) / pipSize;
    bestPips = Math.max(12, Math.round(tailMove));
    bestBullish = candles[candles.length - 1].close >= candles[0].close;
    bestDate = candles[0].datetime || 'الأرشيف السابق';
    bestCos = 0.68;
  }

  const similarityPercent = clamp(Math.round(((clamp(bestCos, -1, 1) + 1) / 2) * 100), 54, 98);
  return {
    matchedDate: bestDate,
    similarityPercent,
    pipMove: bestPips,
    isBullishMove: bestBullish,
    summaryMessageArabic: `هذا النمط مشابه لتاريخ ${bestDate}، والذي أدى إلى حركة بمقدار ${bestPips} نقطة (pip).`,
    isFromStoredMemory: fromStored
  };
}

function calculateSmartMoneyPulse(signal, candles = []) {
  if (!candles || candles.length < 6) {
    const base = signal?.direction === 'BULLISH' ? 68 : signal?.direction === 'BEARISH' ? 32 : 50;
    return {
      pulseScore: base,
      buyingPressurePercent: base,
      sellingPressurePercent: 100 - base,
      labelArabic: base >= 60 ? 'شراء حيتان نشط' : base <= 40 ? 'بيع حيتان نشط' : 'توازن سيولة',
      detailArabic: 'قياس أولي بناءً على اتجاه السيولة الحالي.'
    };
  }

  const recent = candles.slice(-20);
  const avgVol = recent.reduce((s, c) => s + Math.max(0, c.volume || 0), 0) / recent.length;
  const avgRange = Math.max(
    1e-9,
    recent.reduce((s, c) => s + Math.abs(c.high - c.low), 0) / recent.length
  );
  const useVol = avgVol > 0;

  const focus = recent.slice(-8);
  let weighted = 0;
  let wTotal = 0;

  focus.forEach((c, idx) => {
    const range = Math.max(1e-9, Math.abs(c.high - c.low));
    const clv = (c.close - c.low - (c.high - c.close)) / range;
    const upperWick = Math.max(0, c.high - Math.max(c.open, c.close));
    const lowerWick = Math.max(0, Math.min(c.open, c.close) - c.low);
    const absorption = clamp((lowerWick - upperWick) / range, -0.8, 0.8);
    const activity = useVol ? clamp((c.volume || 0) / avgVol, 0.4, 3.8) : clamp(range / avgRange, 0.4, 3.8);
    const w = activity * (1 + idx * 0.25);
    const bias = clamp(clv * 0.72 + absorption * 0.28, -1, 1);
    weighted += bias * w;
    wTotal += w;
  });

  const normalizedFlow = wTotal > 0 ? weighted / wTotal : 0;
  const ind = signal?.indicators || {};
  let trendShift = 0;
  if ((ind.ema20 || 0) > (ind.ema50 || 0) && (ind.macdHistogram || 0) > 0) trendShift = 8;
  else if ((ind.ema20 || 0) < (ind.ema50 || 0) && (ind.macdHistogram || 0) < 0) trendShift = -8;

  const whaleBoost = ind.whaleDetected ? (normalizedFlow >= 0 ? 10 : -10) : 0;
  const pulseScore = clamp(Math.round(50 + normalizedFlow * 38 + trendShift + whaleBoost), 4, 97);

  let labelArabic = 'توازن وحرب سيولة ⚖️';
  if (pulseScore >= 75) labelArabic = 'شراء حيتان كاسح 🐋🟢';
  else if (pulseScore >= 60) labelArabic = 'تجميع أموال ذكية صاعد 📈';
  else if (pulseScore <= 25) labelArabic = 'بيع حيتان عنيف 🐋🔴';
  else if (pulseScore <= 40) labelArabic = 'تصريف أموال ذكية هابط 📉';

  let detailArabic = `السيولة المؤسسية متقاربة (${pulseScore}/100) بانتظار كسر حجم تداول حاسم.`;
  if (pulseScore >= 65) detailArabic = `نبض الأموال الذكية (${pulseScore}/100) يكشف تجميعاً مؤسسياً قوياً وامتصاصاً للسيولة السفلية.`;
  else if (pulseScore <= 35) detailArabic = `نبض الأموال الذكية (${pulseScore}/100) يُظهر ضغط تصريف حيتان وتفريغاً قوياً عند القمم.`;

  return {
    pulseScore,
    buyingPressurePercent: pulseScore,
    sellingPressurePercent: 100 - pulseScore,
    labelArabic,
    detailArabic
  };
}

module.exports = {
  DANGER_KEYWORDS,
  buildHeatmapTile,
  buildWhaleLiquidityNodes,
  detectDarkPoolLiquidityZones,
  scanNewsForDanger,
  evaluateMonitoredTradeReversal,
  buildOracleScenario,
  calculateDreamProjection,
  buildDigitalTwinProfile,
  buildRoyalDecree,
  buildBeastThroneWisdom,
  buildMultiDimensionalPrediction,
  extractPatternVector,
  captureHistoricalKineticSnapshot,
  findKineticMemoryMatch,
  calculateSmartMoneyPulse
};
