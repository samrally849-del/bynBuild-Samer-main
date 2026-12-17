'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');

const { createAppServer, findInstrumentBySymbol, findTimeframe } = require('../server');
const {
  SignalDirection,
  GatekeeperStatus,
  MarketSentimentLevel,
  MAX_BROKER_DIFF_PERCENT,
  PRICE_MISMATCH_WARNING_ARABIC,
  evaluatePriceAccuracy,
  analyzeCandles,
  analyzeManualPrice,
  syncWithBrokerPrice,
  calculateRecommendedLotSize,
  computeMarketSentiment
} = require('../server/indicatorEngine');

function generateCandles({ count = 120, startPrice = 3000, step = 1.8, spikeLast = 0 }) {
  const out = [];
  let price = startPrice;
  for (let i = 0; i < count; i++) {
    const isSpike = spikeLast !== 0 && i === count - 1;
    const delta = isSpike ? spikeLast : step + ((i % 3) - 1) * 0.25;
    const open = price;
    const close = open + delta;
    const wick = isSpike ? Math.abs(spikeLast) * 0.15 : 0.9;
    const high = Math.max(open, close) + wick;
    const low = Math.min(open, close) - wick;
    out.push({
      datetime: `2026-12-06 ${String(Math.floor(i / 4) % 24).padStart(2, '0')}:${String((i % 4) * 15).padStart(2, '0')}:00`,
      open,
      high,
      low,
      close,
      volume: isSpike ? 9500 : 1200 + i * 5
    });
    price = close;
  }
  return out;
}

test('analyzeCandles returns 5 core relaxed filters and enforces 5/5 CLEAN_PASS, 4/5 WARNING, 3/5 MEDIUM_RISK, <=2/5 BLOCKED, and 24/7 weekends', () => {
  const gold = findInstrumentBySymbol('XAU/USD');
  const h1 = findTimeframe('1h');
  const m15 = findTimeframe('15m');

  const bullCandles = generateCandles({ count: 120, startPrice: 3000, step: 2.2 });
  const bullRes = analyzeCandles({
    instrument: gold,
    timeframe: m15,
    candles: bullCandles,
    utcHourOverride: 13,
    isWeekendOverride: false
  });
  assert.equal(bullRes.safetyFilters.length, 5);
  assert.equal(bullRes.safetyPassedCount, 5);
  assert.equal(bullRes.gatekeeperStatus, GatekeeperStatus.CLEAN_PASS);
  assert.equal(bullRes.isBlockedByGatekeepers, false);
  assert.equal(bullRes.direction, SignalDirection.BULLISH);
  assert.equal(bullRes.indicators.isM15Ema50Aligned, true);
  assert.ok(bullRes.confidencePercent >= 50);
  assert.ok(bullRes.takeProfit > bullRes.entryPrice);
  assert.ok(bullRes.stopLoss < bullRes.entryPrice);

  // 4/5 -> WARNING (allowed with warning)
  const warnRes = analyzeCandles({
    instrument: gold,
    timeframe: h1,
    candles: bullCandles,
    utcHourOverride: 3, // Fails session filter (#4)
    isWeekendOverride: false
  });
  assert.equal(warnRes.safetyPassedCount, 4);
  assert.equal(warnRes.gatekeeperStatus, GatekeeperStatus.WARNING);
  assert.equal(warnRes.isBlockedByGatekeepers, false);
  assert.match(warnRes.summaryArabic, /4\/5/);

  // 3/5 -> MEDIUM_RISK (allowed with Medium Risk label)
  const medRes = analyzeCandles({
    instrument: gold,
    timeframe: h1,
    candles: bullCandles,
    targetRiskReward: 1.2, // Fails R:R (#5)
    utcHourOverride: 3,    // Fails session (#4)
    isWeekendOverride: false
  });
  assert.equal(medRes.safetyPassedCount, 3);
  assert.equal(medRes.gatekeeperStatus, GatekeeperStatus.MEDIUM_RISK);
  assert.equal(medRes.isBlockedByGatekeepers, false);
  assert.match(medRes.summaryArabic, /مخاطرة متوسطة/);

  // 2/5 -> BLOCKED (off-session + R:R < 1.5 + bearish counter-candle -> fails #3, #4, #5)
  const lastBull = bullCandles[bullCandles.length - 1];
  const counterLast = {
    ...lastBull,
    open: lastBull.close + 0.1,
    close: lastBull.close - 0.2,
    high: lastBull.close + 0.3,
    low: lastBull.close - 0.3
  };
  const blockedRes = analyzeCandles({
    instrument: gold,
    timeframe: h1,
    candles: [...bullCandles.slice(0, -1), counterLast],
    targetRiskReward: 1.2,
    utcHourOverride: 3,
    isWeekendOverride: false
  });
  assert.equal(blockedRes.safetyPassedCount, 2);
  assert.equal(blockedRes.gatekeeperStatus, GatekeeperStatus.BLOCKED);
  assert.equal(blockedRes.isBlockedByGatekeepers, true);
  assert.match(blockedRes.summaryArabic, /الفلاتر غير مكتملة/);

  // Weekend Filter REMOVED: Saturday/Sunday Crypto & Forex stay ACTIVE 24/7
  const btc = findInstrumentBySymbol('BTC/USD');
  const weekendRes = analyzeCandles({
    instrument: btc,
    timeframe: h1,
    candles: bullCandles,
    utcHourOverride: 13,
    isWeekendOverride: true
  });
  assert.equal(weekendRes.isWeekendClosed, false);
  assert.equal(weekendRes.safetyPassedCount, 5);
  assert.equal(weekendRes.gatekeeperStatus, GatekeeperStatus.CLEAN_PASS);
  assert.equal(weekendRes.isBlockedByGatekeepers, false);

  // Relaxed Candle filter: tiny non-engulfing bullish candle after a bearish candle passes Filter #3
  const oscBullCandles = [];
  let obp = 3000;
  for (let i = 0; i < 60; i++) {
    const delta = i % 2 === 0 ? 2.2 : -1.3;
    const open = obp;
    const close = open + delta;
    oscBullCandles.push({
      datetime: `2026-12-06 ${String(Math.floor(i / 4) % 24).padStart(2, '0')}:${String((i % 4) * 15).padStart(2, '0')}:00`,
      open,
      high: Math.max(open, close) + 0.5,
      low: Math.min(open, close) - 0.5,
      close,
      volume: 1300
    });
    obp = close;
  }
  const lastOsc = oscBullCandles[oscBullCandles.length - 1];
  const smallBullCandles = [
    ...oscBullCandles,
    {
      datetime: '2026-12-06 15:00:00',
      open: lastOsc.close - 0.15,
      high: lastOsc.close + 0.2,
      low: lastOsc.close - 0.25,
      close: lastOsc.close + 0.05,
      volume: 1300
    }
  ];
  const relaxedCandleRes = analyzeCandles({
    instrument: gold,
    timeframe: m15,
    candles: smallBullCandles,
    utcHourOverride: 13
  });
  assert.equal(relaxedCandleRes.direction, SignalDirection.BULLISH);
  assert.equal(relaxedCandleRes.safetyFilters.find((f) => f.id === 3).passed, true);

  const bearCandles = [];
  let bp = 3250;
  for (let i = 0; i < 120; i++) {
    const delta = i % 5 === 1 ? 2.4 : -1.5;
    const open = bp;
    const close = open + delta;
    bearCandles.push({
      datetime: `2026-12-06 ${String(Math.floor(i / 4) % 24).padStart(2, '0')}:${String((i % 4) * 15).padStart(2, '0')}:00`,
      open,
      high: Math.max(open, close) + 0.6,
      low: Math.min(open, close) - 0.6,
      close,
      volume: 1400
    });
    bp = close;
  }
  const bearRes = analyzeCandles({
    instrument: gold,
    timeframe: h1,
    candles: bearCandles,
    utcHourOverride: 13,
    isWeekendOverride: false
  });
  assert.equal(bearRes.safetyFilters.length, 5);
  assert.equal(bearRes.direction, SignalDirection.BEARISH);
  assert.ok(bearRes.takeProfit < bearRes.entryPrice);
  assert.ok(bearRes.stopLoss > bearRes.entryPrice);
});

test('detects 5x whale spike on H1 and kill candle neutral lock on M15', () => {
  const gold = findInstrumentBySymbol('XAU/USD');
  const h1 = findTimeframe('1h');
  const m15 = findTimeframe('15m');

  const spikeCandles = generateCandles({ count: 60, startPrice: 3000, step: 0.6, spikeLast: 26.0 });
  const h1Spike = analyzeCandles({
    instrument: gold,
    timeframe: h1,
    candles: spikeCandles,
    utcHourOverride: 14
  });
  assert.equal(h1Spike.indicators.whaleDetected, true);

  const m15Kill = analyzeCandles({
    instrument: gold,
    timeframe: m15,
    candles: spikeCandles,
    utcHourOverride: 14
  });
  assert.equal(m15Kill.direction, SignalDirection.NEUTRAL);
  assert.equal(m15Kill.confidencePercent, 45);
});

test('manual price analysis, MT5 sync, lot sizing, and market sentiment states work accurately', () => {
  const gold = findInstrumentBySymbol('XAU/USD');
  const h1 = findTimeframe('1h');

  const manual = analyzeManualPrice({
    instrument: gold,
    timeframe: h1,
    manualPrice: 3120,
    optionalHigh: 3130,
    optionalLow: 3090,
    optionalPrevClose: 3100,
    utcHourOverride: 13,
    isWeekendOverride: false
  });
  assert.equal(manual.safetyFilters.length, 5);
  assert.equal(manual.direction, SignalDirection.BULLISH);

  const synced = syncWithBrokerPrice(manual, 3125);
  assert.equal(synced.isMt5Synced, true);
  assert.equal(synced.entryPrice, 3125);

  const lot = calculateRecommendedLotSize({
    accountBalanceUsd: 1000,
    riskPercent: 1.0,
    entryPrice: 3125,
    stopLoss: 3115,
    instrument: gold
  });
  assert.ok(lot >= 0.01);

  const explosive = computeMarketSentiment({
    ...manual,
    confidencePercent: 92
  });
  assert.equal(explosive.key, MarketSentimentLevel.EXPLOSIVE.key);

  const calmAdx16 = computeMarketSentiment({
    ...manual,
    confidencePercent: 72,
    safetyPassedCount: 4,
    indicators: { ...manual.indicators, atr14: 4.0, adx14: 16.5, fearGreedScore: 52, whaleDetected: false }
  });
  assert.equal(calmAdx16.key, MarketSentimentLevel.CALM.key);

  const choppy = computeMarketSentiment({
    ...manual,
    confidencePercent: 55,
    direction: SignalDirection.NEUTRAL,
    indicators: { ...manual.indicators, atr14: 8.0, adx14: 13.0, fearGreedScore: 50 }
  });
  assert.equal(choppy.key, MarketSentimentLevel.CHOPPY.key);
});

function httpRequest(port, method, reqPath, bodyObj = null) {
  return new Promise((resolve, reject) => {
    const body = bodyObj ? JSON.stringify(bodyObj) : null;
    const req = http.request(
      {
        hostname: '127.0.0.1',
        port,
        path: reqPath,
        method,
        headers: body
          ? {
              'Content-Type': 'application/json',
              'Content-Length': Buffer.byteLength(body)
            }
          : {}
      },
      (res) => {
        const chunks = [];
        res.on('data', (c) => chunks.push(c));
        res.on('end', () => {
          resolve({
            status: res.statusCode,
            headers: res.headers,
            text: Buffer.concat(chunks).toString('utf8')
          });
        });
      }
    );
    req.on('error', reject);
    if (body) req.write(body);
    req.end();
  });
}

test('HTTP server serves Chrome UI and REST endpoints cleanly', async () => {
  const server = createAppServer({ dbPath: ':memory:' });
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const { port } = server.address();

  try {
    const health = await httpRequest(port, 'GET', '/api/health');
    assert.equal(health.status, 200);
    const healthJson = JSON.parse(health.text);
    assert.equal(healthJson.ok, true);

    const catalog = await httpRequest(port, 'GET', '/api/catalog');
    assert.equal(catalog.status, 200);
    const catalogJson = JSON.parse(catalog.text);
    assert.ok(catalogJson.instruments.length >= 25);
    assert.equal(catalogJson.timeframes.length, 12);

    const html = await httpRequest(port, 'GET', '/');
    assert.equal(html.status, 200);
    assert.match(html.text, /BEAST ANALYZER/);
    assert.match(html.text, /id="view-signal_engine"/);
    assert.match(html.text, /id="view-chat"/);
    assert.match(html.text, /الدردشة الذكية/);
    assert.match(html.text, /قاعة العرش/);
    assert.match(html.text, /id="sentiment-bar"/);
    assert.doesNotMatch(html.text, /Orbitron/);
    assert.doesNotMatch(html.text, /id="holo-grid-bg"/);
    assert.doesNotMatch(html.text, /id="holo-scanline"/);
    assert.doesNotMatch(html.text, /id="view-holographic_desk"/);

    const manualResp = await httpRequest(port, 'POST', '/api/signal/manual', {
      symbol: 'XAU/USD',
      timeframe: '1h',
      manualPrice: 3115,
      optionalHigh: 3125,
      optionalLow: 3090,
      accountBalanceUsd: 500,
      riskPercent: 1.0
    });
    assert.equal(manualResp.status, 200);
    const manualJson = JSON.parse(manualResp.text);
    assert.equal(manualJson.ok, true);
    assert.equal(manualJson.signal.safetyFilters.length, 5);
    assert.ok(manualJson.sentiment?.key);
    assert.ok(manualJson.royalDecree && typeof manualJson.royalDecree.headlineArabic === 'string');

    const tgBlockedResp = await httpRequest(port, 'POST', '/api/telegram/send', {
      botToken: 'dummy-token',
      chatId: '12345',
      signal: {
        ...manualJson.signal,
        safetyPassedCount: 2,
        isBlockedByGatekeepers: true,
        isWeekendClosed: false,
        gatekeeperStatus: GatekeeperStatus.BLOCKED
      },
      recommendedLotSize: 0.01
    });
    assert.equal(tgBlockedResp.status, 400);
    const tgBlockedJson = JSON.parse(tgBlockedResp.text);
    assert.equal(tgBlockedJson.ok, false);
    assert.match(tgBlockedJson.error, /الفلاتر غير مكتملة/);

    const syncResp = await httpRequest(port, 'POST', '/api/signal/sync-mt5', {
      signal: manualJson.signal,
      brokerPrice: 3118.5,
      accountBalanceUsd: 500,
      riskPercent: 1.0
    });
    assert.equal(syncResp.status, 200);
    const syncJson = JSON.parse(syncResp.text);
    assert.equal(syncJson.signal.entryPrice, 3118.5);
    assert.equal(syncJson.signal.isMt5Synced, true);
    assert.ok(Array.isArray(manualJson.darkPoolZones));
    assert.ok(
      manualJson.oracleScenario &&
        manualJson.oracleScenario.upProbabilityPercent +
          manualJson.oracleScenario.downProbabilityPercent +
          manualJson.oracleScenario.choppyProbabilityPercent === 100
    );
    assert.ok(manualJson.multiDimPrediction && manualJson.multiDimPrediction.expectedCandles >= 2 && manualJson.multiDimPrediction.pullbackProbabilityPercent >= 12);
    assert.ok(manualJson.kineticMemoryMatch && manualJson.kineticMemoryMatch.summaryMessageArabic.includes('هذا النمط مشابه لتاريخ'));
    assert.ok(manualJson.smartMoneyPulse && manualJson.smartMoneyPulse.pulseScore >= 0 && manualJson.smartMoneyPulse.pulseScore <= 100);

    const hunterResp = await httpRequest(port, 'POST', '/api/scifi/news-hunter', {
      customHeadline: 'Urgent Fed emergency decision during War escalation'
    });
    assert.equal(hunterResp.status, 200);
    const hunterJson = JSON.parse(hunterResp.text);
    assert.equal(hunterJson.alert.hasDanger, true);
    assert.equal(hunterJson.alert.voiceWarningArabic, 'بيست يحذرك: هناك خبر خطير الآن، لا تتداول!');
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

const {
  buildHeatmapTile,
  detectDarkPoolLiquidityZones,
  scanNewsForDanger,
  evaluateMonitoredTradeReversal,
  buildOracleScenario,
  calculateDreamProjection,
  buildDigitalTwinProfile,
  buildRoyalDecree,
  buildBeastThroneWisdom,
  buildMultiDimensionalPrediction,
  captureHistoricalKineticSnapshot,
  findKineticMemoryMatch,
  calculateSmartMoneyPulse
} = require('../server/sciFiEngine');

test('sciFiEngine computes heatmap, dark pools, news hunter, twin, oracle, throne decree, and dream math', () => {
  const gold = findInstrumentBySymbol('XAU/USD');
  const h1 = findTimeframe('1h');
  const candles = generateCandles({ count: 50, startPrice: 3000, step: 1.9, spikeLast: 18.0 });

  const tile = buildHeatmapTile(gold, candles);
  assert.equal(tile.direction, SignalDirection.BULLISH);
  assert.ok(tile.strengthScore > 20);

  const pools = detectDarkPoolLiquidityZones(candles, 3120);
  assert.ok(pools.length >= 1);

  const newsAlert = scanNewsForDanger([], 'Market Crash warning after Fed speech');
  assert.equal(newsAlert.hasDanger, true);

  const bullSignal = analyzeCandles({ instrument: gold, timeframe: h1, candles, utcHourOverride: 13, isWeekendOverride: false });
  const oracle = buildOracleScenario(bullSignal);
  assert.equal(oracle.upProbabilityPercent + oracle.downProbabilityPercent + oracle.choppyProbabilityPercent, 100);
  assert.ok(oracle.choppyProbabilityPercent > 0);

  const decree = buildRoyalDecree({ ...bullSignal, confidencePercent: 90, direction: 'BULLISH' });
  assert.equal(decree.isActive, true);
  assert.equal(decree.headlineArabic, 'مرسوم ملكي: الحيتان تشتري الآن، استعد للهجوم');

  const blockedDecree = buildRoyalDecree({ ...bullSignal, safetyPassedCount: 2, isBlockedByGatekeepers: true, isWeekendClosed: false });
  assert.equal(blockedDecree.isActive, false);
  assert.match(blockedDecree.headlineArabic, /الفلاتر غير مكتملة/);

  const wisdom = buildBeastThroneWisdom({ winCount: 4, lossCount: 1, consecutiveLosses: 0, riskPercent: 1.0 });
  assert.ok(wisdom.adviceArabic.includes('4 صفقات رابحة'));

  const flagged = evaluateMonitoredTradeReversal(
    { symbol: 'XAU/USD', direction: 'BEARISH', entryPrice: 3090, stopLoss: 3095 },
    bullSignal
  );
  assert.equal(flagged.isReversingAgainstUser, true);

  const dream = calculateDreamProjection({ startingBalanceUsd: 1000, winRatePercent: 68, riskPercent: 1.5, riskReward: 2.2 });
  assert.equal(dream.curvePoints.length, 13);
  assert.ok(dream.oneYearBalanceUsd > 1000);

  const twin = buildDigitalTwinProfile({ winCount: 2, lossCount: 4, consecutiveLosses: 2, riskPercent: 2.0 });
  assert.equal(twin.stateKey, 'EMOTIONAL');

  const multiDim = buildMultiDimensionalPrediction(bullSignal, candles);
  assert.ok(multiDim.expectedCandles >= 2 && multiDim.expectedCandles <= 28);
  assert.ok(multiDim.pullbackProbabilityPercent >= 12 && multiDim.pullbackProbabilityPercent <= 89);

  const snap = captureHistoricalKineticSnapshot(candles, gold, '1h');
  assert.ok(snap && snap.pipMove >= 1);
  const kMatch = findKineticMemoryMatch(candles, gold, [snap]);
  assert.ok(kMatch.summaryMessageArabic.includes('هذا النمط مشابه لتاريخ'));

  const pulse = calculateSmartMoneyPulse(bullSignal, candles);
  assert.ok(pulse.pulseScore >= 55 && pulse.pulseScore <= 97);
  assert.equal(pulse.buyingPressurePercent + pulse.sellingPressurePercent, 100);
});

test('price accuracy guard blocks >0.1% broker diff (3806.60 vs 3781.65) and MT5 sync clears it', () => {
  assert.equal(MAX_BROKER_DIFF_PERCENT, 0.1);
  assert.equal(PRICE_MISMATCH_WARNING_ARABIC, '⚠️ فرق السعر كبير! تحقق من المزامنة');

  const blocked = evaluatePriceAccuracy(3806.60, 3781.65);
  assert.equal(blocked.isBlocked, true);
  assert.ok(blocked.diffPercent > 0.1);
  assert.equal(blocked.warningMessage, '⚠️ فرق السعر كبير! تحقق من المزامنة');

  const allowed = evaluatePriceAccuracy(3781.80, 3781.65);
  assert.equal(allowed.isBlocked, false);
  assert.ok(allowed.diffPercent <= 0.1);
  assert.equal(allowed.warningMessage, null);

  const gold = findInstrumentBySymbol('XAU/USD');
  const m15 = findTimeframe('15m');
  const candles = generateCandles({ count: 60, startPrice: 3740, step: 1.1 });
  const sig = analyzeCandles({ instrument: gold, timeframe: m15, candles, sourceBadge: 'Live Price from: Deriv' });
  assert.equal(sig.sourceBadge, 'Live Price from: Deriv');

  const slDist = Math.abs(sig.entryPrice - sig.stopLoss);
  const tpDist = Math.abs(sig.takeProfit - sig.entryPrice);
  const synced = syncWithBrokerPrice(sig, 3781.65);
  assert.equal(synced.currentPrice, 3781.65);
  assert.equal(synced.entryPrice, 3781.65);
  assert.ok(Math.abs(Math.abs(synced.entryPrice - synced.stopLoss) - slDist) < 0.05);
  assert.ok(Math.abs(Math.abs(synced.takeProfit - synced.entryPrice) - tpDist) < 0.05);
  assert.equal(synced.sourceBadge, 'MT5 مُزامَن • Live Price from: MT5');

  const postSyncCheck = evaluatePriceAccuracy(synced.currentPrice, 3781.65);
  assert.equal(postSyncCheck.isBlocked, false);
  assert.equal(postSyncCheck.diffPercent, 0);
});

test('Beast Voice engine validates /api/tts/speak and selects Neural Arabic voice at rate 0.9 / pitch 1.0', async () => {
  const vm = require('node:vm');
  const fs = require('node:fs');
  const path = require('node:path');

  const code = fs.readFileSync(path.join(__dirname, '../public/js/audioAndEffects.js'), 'utf8');
  const listeners = {};
  const spoken = [];
  const sandbox = {
    window: {
      speechSynthesis: {
        getVoices: () => [
          { name: 'English Neural', lang: 'en-US', localService: false },
          { name: 'Arabic Standard', lang: 'ar-SA', localService: true },
          { name: 'Microsoft Hamed Online (Natural) - Arabic (Saudi Arabia)', lang: 'ar-SA', localService: false },
          { name: 'Microsoft Salma Online (Natural) - Arabic (Egypt)', lang: 'ar-EG', localService: false }
        ],
        cancel() {},
        speak(u) { spoken.push(u); },
        addEventListener() {}
      }
    },
    document: {
      addEventListener(evt, fn) { listeners[evt] = fn; }
    },
    SpeechSynthesisUtterance: function (text) {
      this.text = text;
      this.lang = '';
      this.rate = 1;
      this.pitch = 1;
      this.voice = null;
    }
  };
  vm.runInNewContext(code, sandbox);

  const fx = sandbox.window.SamerEffects;
  fx.configureVoice({ externalTtsProvider: 'AUTO', externalTtsApiKey: '', voiceLocale: 'ar-SA' });
  const statusSa = fx.getVoiceStatus();
  assert.equal(statusSa.isNeural, true);
  assert.equal(statusSa.rate, 0.9);
  assert.equal(statusSa.pitch, 1.0);
  assert.match(statusSa.voiceName, /Microsoft Hamed Online \(Natural\)/);

  await fx.speakArabic('🚀 تحليل BUY على XAU/USD');
  assert.equal(spoken.length, 1);
  assert.equal(spoken[0].rate, 0.9);
  assert.equal(spoken[0].pitch, 1.0);
  assert.equal(spoken[0].lang, 'ar-SA');
  assert.ok(spoken[0].text.includes('الذهب'));
  assert.ok(!spoken[0].text.includes('🚀'));

  fx.configureVoice({ externalTtsProvider: 'AUTO', externalTtsApiKey: '', voiceLocale: 'ar-EG' });
  assert.match(fx.getVoiceStatus().voiceName, /Microsoft Salma Online \(Natural\)/);

  const server = createAppServer({ dbPath: ':memory:' });
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const { port } = server.address();
  try {
    const missingKeyResp = await httpRequest(port, 'POST', '/api/tts/speak', {
      text: 'مرحبا بك',
      apiKey: ''
    });
    assert.equal(missingKeyResp.status, 400);
    const missingJson = JSON.parse(missingKeyResp.text);
    assert.equal(missingJson.ok, false);
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

const { createBotDatabase } = require('../server/botDatabase');
const { evaluateScalper5m, evaluateSwing15m, BOT_SYMBOLS } = require('../server/multiAgentBot');

function buildImpulseSeries({ count = 50, startPrice = 1000, bullish = true }) {
  const out = [];
  let p = startPrice;
  const dir = bullish ? 1 : -1;
  for (let i = 0; i < count; i++) {
    const delta = i >= count - 2 ? dir * 1.2 : i % 2 === 1 ? -dir * 0.85 : dir * 1.25;
    const open = p;
    const close = open + delta;
    out.push({
      datetime: `2026-12-10 10:${String(i % 60).padStart(2, '0')}:00`,
      open,
      high: Math.max(open, close) + 0.35,
      low: Math.min(open, close) - 0.35,
      close,
      volume: 1200 + i * 10
    });
    p = close;
  }
  return out;
}

test('Multi-Agent Deriv Bot evaluates 5m Scalper and 15m Swing Trader filters accurately', () => {
  assert.ok(BOT_SYMBOLS.some((s) => s.derivSymbol === 'R_100'));

  const bull5m = buildImpulseSeries({ count: 50, startPrice: 1000, bullish: true });
  const scalperCall = evaluateScalper5m(bull5m);
  assert.equal(scalperCall.shouldExecute, true);
  assert.equal(scalperCall.contractType, 'CALL');
  assert.equal(scalperCall.filters.length, 3);
  assert.equal(scalperCall.filters.every((f) => f.passed), true);

  const last = bull5m[bull5m.length - 1];
  const weakDoji = {
    ...last,
    open: last.close - 0.05,
    close: last.close + 0.02,
    high: last.close + 4.5,
    low: last.close - 4.5
  };
  const scalperBlocked = evaluateScalper5m([...bull5m.slice(0, -1), weakDoji]);
  assert.equal(scalperBlocked.shouldExecute, false);
  assert.equal(scalperBlocked.contractType, null);
  assert.equal(scalperBlocked.filters[1].passed, false);

  const bear5m = buildImpulseSeries({ count: 50, startPrice: 1200, bullish: false });
  const scalperPut = evaluateScalper5m(bear5m);
  assert.equal(scalperPut.shouldExecute, true);
  assert.equal(scalperPut.contractType, 'PUT');

  const bull15m = Array.from({ length: 60 }, (_, i) => {
    const open = 2000 + i * 2.0;
    const close = open + 1.6;
    return {
      datetime: `2026-12-10 12:${String(i % 60).padStart(2, '0')}:00`,
      open,
      high: close + 0.4,
      low: open - 0.4,
      close,
      volume: 1400
    };
  });
  const swingCall = evaluateSwing15m(bull15m);
  assert.equal(swingCall.shouldExecute, true);
  assert.equal(swingCall.contractType, 'CALL');
  assert.equal(swingCall.filters.every((f) => f.passed), true);

  const stopHuntWick = { ...bull15m[bull15m.length - 1], high: bull15m[bull15m.length - 1].close + 25.0 };
  const swingBlocked = evaluateSwing15m([...bull15m.slice(0, -1), stopHuntWick]);
  assert.equal(swingBlocked.shouldExecute, false);
  assert.equal(swingBlocked.filters[2].passed, false);
});

test('botDatabase SQLite persistence and /api/bot/* HTTP routes manage trades, stats, and settings', async () => {
  const db = createBotDatabase(':memory:');
  try {
    const saved = db.saveBotSettings({
      accountMode: 'LIVE',
      derivAppId: '99112',
      derivApiToken: 'tok-abc',
      telegramBotToken: 'tg-tok',
      telegramChatId: '778899',
      scalperStakeUsd: 2.5,
      swingStakeUsd: 10.0,
      derivSymbol: 'frxXAUUSD'
    });
    assert.equal(saved.accountMode, 'LIVE');
    assert.equal(saved.scalperStakeUsd, 2.5);
    assert.equal(saved.swingStakeUsd, 10.0);

    const id1 = db.insertTrade({
      agentType: 'SCALPER',
      accountMode: 'DEMO',
      symbol: 'Volatility 100',
      derivSymbol: 'R_100',
      timeframe: '5m',
      contractType: 'CALL',
      stakeUsd: 1.0,
      payoutUsd: 1.95,
      entryPrice: 1500.2,
      status: 'OPEN',
      contractId: 'c-1',
      openedAtMs: 1000
    });
    db.updateTradeOutcome({ id: id1, status: 'WIN', pnlUsd: 0.95, exitPrice: 1503.0 });

    const id2 = db.insertTrade({
      agentType: 'SCALPER',
      accountMode: 'DEMO',
      symbol: 'Volatility 100',
      derivSymbol: 'R_100',
      timeframe: '5m',
      contractType: 'PUT',
      stakeUsd: 1.0,
      payoutUsd: 1.95,
      entryPrice: 1504.0,
      status: 'OPEN',
      contractId: 'c-2',
      openedAtMs: 2000
    });
    db.updateTradeOutcome({ id: id2, status: 'LOSS', pnlUsd: -1.0, exitPrice: 1506.0 });

    const stats = db.getAgentStats('SCALPER');
    assert.equal(stats.totalTrades, 2);
    assert.equal(stats.wins, 1);
    assert.equal(stats.losses, 1);
    assert.equal(stats.netPnlUsd, -0.05);

    db.clearTrades();
    assert.equal(db.listTrades().length, 0);
  } finally {
    db.close();
  }

  const server = createAppServer({ dbPath: ':memory:' });
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const { port } = server.address();
  try {
    const stateResp = await httpRequest(port, 'GET', '/api/bot/state');
    assert.equal(stateResp.status, 200);
    const stateJson = JSON.parse(stateResp.text);
    assert.equal(stateJson.ok, true);
    assert.equal(stateJson.agents.scalper.timeframe, '5m');
    assert.equal(stateJson.agents.swing.timeframe, '15m');

    const saveResp = await httpRequest(port, 'POST', '/api/bot/settings', {
      accountMode: 'DEMO',
      derivAppId: '1089',
      derivSymbol: 'R_75',
      scalperStakeUsd: 1.5,
      swingStakeUsd: 6.0
    });
    assert.equal(saveResp.status, 200);
    const saveJson = JSON.parse(saveResp.text);
    assert.equal(saveJson.settings.derivSymbol, 'R_75');
    assert.equal(saveJson.settings.scalperStakeUsd, 1.5);

    const clearResp = await httpRequest(port, 'POST', '/api/bot/trades/clear', {});
    assert.equal(clearResp.status, 200);
    assert.equal(JSON.parse(clearResp.text).trades.length, 0);
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test('Beast NLU understands natural English/Arabic intents, context follow-ups, clarification fallback, and enforces anti-echo mute + 2s delay + single execution', async () => {
  const vm = require('node:vm');
  const fs = require('node:fs');
  const path = require('node:path');

  const code = fs.readFileSync(path.join(__dirname, '../public/js/audioAndEffects.js'), 'utf8');
  const spokenUtterances = [];
  const recInstances = [];

  function MockSpeechRec() {
    this.aborted = false;
    this.stopped = false;
    this.started = false;
    recInstances.push(this);
  }
  MockSpeechRec.prototype.start = function () {
    this.started = true;
    this.onstart?.();
  };
  MockSpeechRec.prototype.abort = function () {
    this.aborted = true;
  };
  MockSpeechRec.prototype.stop = function () {
    this.stopped = true;
  };

  const sandbox = {
    Date,
    setTimeout,
    clearTimeout,
    window: {
      SpeechRecognition: MockSpeechRec,
      speechSynthesis: {
        getVoices: () => [{ name: 'Arabic Natural', lang: 'ar-SA', localService: false }],
        cancel() {},
        speak(u) {
          spokenUtterances.push(u);
          u.onstart?.();
        },
        addEventListener() {}
      }
    },
    document: { addEventListener() {} },
    SpeechSynthesisUtterance: function (text) {
      this.text = text;
      this.lang = '';
      this.rate = 1;
      this.pitch = 1;
      this.voice = null;
    }
  };
  vm.runInNewContext(code, sandbox);
  const fx = sandbox.window.SamerEffects;

  // 1. NLU tests (clone across VM realm so prototypes match host assert.deepEqual)
  const clone = (v) => JSON.parse(JSON.stringify(v));
  assert.deepEqual(clone(fx.parseBeastVoiceCommand('I want to see the eagle eye')), { type: 'toggle_eagle_eye', enable: true });
  assert.deepEqual(clone(fx.parseBeastVoiceCommand('turn off eagle eye')), { type: 'toggle_eagle_eye', enable: false });
  assert.deepEqual(clone(fx.parseBeastVoiceCommand('go down')), { type: 'scroll_down' });
  assert.deepEqual(clone(fx.parseBeastVoiceCommand('show me more')), { type: 'scroll_down' });
  assert.deepEqual(clone(fx.parseBeastVoiceCommand('take me to the second page')), { type: 'go_to_page', pageNumber1Based: 2 });
  assert.deepEqual(clone(fx.parseBeastVoiceCommand('next tab')), { type: 'next_page' });

  const ctx = { lastSymbol: 'XAU/USD', lastTimeframe: '15m' };
  assert.deepEqual(clone(fx.parseBeastVoiceCommand('what about the target?', ctx)), {
    type: 'follow_up',
    topic: 'TARGET',
    symbolOverride: 'XAU/USD'
  });
  assert.deepEqual(clone(fx.parseBeastVoiceCommand('what about 1 hour', ctx)), {
    type: 'analyze_pair',
    symbol: 'XAU/USD',
    timeframe: '1h'
  });

  const suggestion = fx.buildBeastFallbackSuggestion('open mystery view', ctx);
  assert.ok(suggestion.promptArabic.startsWith('لم أفهم قصدك، هل تقصد'));
  assert.deepEqual(
    clone(
      fx.parseBeastVoiceCommand('الأول', {
        ...ctx,
        pendingOptionOne: suggestion.optionOneCommand,
        pendingOptionTwo: suggestion.optionTwoCommand
      })
    ),
    clone(suggestion.optionOneCommand)
  );

  assert.deepEqual(clone(fx.parseBeastVoiceCommand('take me back to the main page')), { type: 'go_main_page' });
  assert.deepEqual(clone(fx.parseBeastVoiceCommand('return')), { type: 'go_back' });
  assert.deepEqual(clone(fx.parseBeastVoiceCommand('where am I?')), { type: 'where_am_i' });
  assert.deepEqual(clone(fx.parseBeastVoiceCommand('what did I ask?')), { type: 'recall_memory' });
  assert.deepEqual(clone(fx.parseBeastVoiceCommand('go to the page next to it')), { type: 'next_page' });
  assert.deepEqual(clone(fx.parseBeastVoiceCommand('go to the previous page')), { type: 'previous_page' });
  assert.deepEqual(clone(fx.parseBeastVoiceCommand('take me to settings')), { type: 'open_settings' });
  assert.deepEqual(clone(fx.parseBeastVoiceCommand('open the oracle heatmap')), { type: 'open_oracle' });
  assert.deepEqual(clone(fx.parseBeastVoiceCommand('check kinetic memory')), { type: 'open_kinetic_memory' });

  const memCtx = {
    recentCommands: [
      { rawTranscript: 'open oracle', route: 'the_oracle' },
      { rawTranscript: 'analyze gold 15m', symbol: 'XAU/USD', timeframe: '15m' }
    ]
  };
  assert.deepEqual(clone(fx.parseBeastVoiceCommand('what about the target?', memCtx)), {
    type: 'follow_up',
    topic: 'TARGET',
    symbolOverride: 'XAU/USD'
  });

  // 2. Anti-echo mute-while-speaking, 2s cooldown, and single final-only execution
  assert.equal(fx.POST_SPEECH_COOLDOWN_MS, 2000);
  const commands = [];
  const listeningStates = [];
  const speakingStates = [];
  fx.startBeastListening({
    onCommand: (cmd) => commands.push(cmd),
    onListeningChange: (val) => listeningStates.push(val),
    onSpeakingChange: (val) => speakingStates.push(val),
    getContext: () => ctx
  });

  assert.equal(recInstances.length, 1);
  const rec1 = recInstances[0];
  assert.equal(rec1.started, true);

  // Interim result must NOT execute
  const interimResult = [{ transcript: 'go down' }];
  interimResult.isFinal = false;
  rec1.onresult({ results: [interimResult] });
  assert.equal(commands.length, 0);

  // Final result executes strictly ONCE even if fired twice on the same utterance
  const finalResult = [{ transcript: 'go down' }];
  finalResult.isFinal = true;
  rec1.onresult({ results: [finalResult] });
  rec1.onresult({ results: [finalResult] });
  assert.equal(commands.length, 1);
  assert.deepEqual(clone(commands[0]), { type: 'scroll_down' });

  // App starts speaking -> mic must immediately mute/abort and not listen
  await fx.speakArabic('بيست تحت أمرك، تم النزول للأسفل');
  assert.equal(rec1.aborted, true);
  assert.equal(fx.isSpeaking(), true);
  assert.equal(speakingStates[speakingStates.length - 1], true);
  assert.equal(fx.isLikelyEchoTranscript('تم النزول للأسفل'), true);

  // Finish speech -> cooldown must keep mic off for ~2000ms before resuming
  spokenUtterances[0].onend();
  assert.equal(fx.isSpeaking(), false);
  assert.ok(fx.getMicCooldownRemainingMs() > 1500);
  assert.equal(recInstances.length, 1);

  await new Promise((r) => setTimeout(r, 2150));
  assert.equal(recInstances.length, 2);
  fx.stopBeastListening();

  // 3. Deep AI NLU & Vocal Sentiment Mirror
  assert.deepEqual(clone(fx.parseBeastVoiceCommand('Beast, take care of everything')), { type: 'take_care_of_everything' });
  assert.deepEqual(clone(fx.parseBeastVoiceCommand('بيست اهتم بكل شيء')), { type: 'take_care_of_everything' });
  assert.deepEqual(clone(fx.parseBeastVoiceCommand('Why 3800?')), { type: 'why_price_level', price: 3800, rawQuery: 'Why 3800?' });
  assert.deepEqual(clone(fx.parseBeastVoiceCommand('لماذا 3800؟')), { type: 'why_price_level', price: 3800, rawQuery: 'لماذا 3800؟' });
  assert.deepEqual(clone(fx.parseBeastVoiceCommand('دروس الخسائر')), { type: 'show_learning_lessons' });

  const calmVoice = fx.analyzeVocalStressSamples([3.1, 3.4, 3.2, 3.6, 3.5], 'حلل الذهب');
  assert.equal(calmVoice.isStressed, false);
  const nervousAr = fx.analyzeVocalStressSamples([4.0, 9.7, 5.0, 10.2, 4.8, 9.5], 'افتح صفقة بسرعة');
  assert.equal(nervousAr.isStressed, true);
  assert.equal(nervousAr.message, 'يبدو عليك التوتر، خذ نفساً عميقاً. السوق لن يهرب.');
  const nervousEn = fx.analyzeVocalStressSamples([4.0, 9.7, 5.0, 10.2, 4.8, 9.5], 'open trade now');
  assert.equal(nervousEn.isStressed, true);
  assert.equal(nervousEn.message, 'You sound nervous, take a deep breath. The market is not running away.');
});

const {
  TELEGRAM_DAILY_LOSS_5_PERCENT_ALERT,
  TWENTY_FOUR_HOURS_MS,
  evaluateDailyLossGuard,
  evaluateWinStreakScaling,
  evaluateOpenTradeManagement,
  analyzeLossLesson,
  explainPriceLevel
} = require('../server/autonomousAgent');

test('Autonomous AI Agent enforces 5% daily loss 24h halt, 3-win 1.5x scaling, break-even/early reversal, loss lessons, and HTTP endpoints', async () => {
  const now = Date.now();
  const lossTrades = [
    { status: 'LOSS', pnlUsd: -3.0, closedAtMs: now - 2000 },
    { status: 'LOSS', pnlUsd: -2.5, closedAtMs: now - 1000 }
  ];
  const guard = evaluateDailyLossGuard(lossTrades, 100, now, 0);
  assert.equal(guard.isHalted, true);
  assert.equal(guard.haltedUntilMs, now + TWENTY_FOUR_HOURS_MS);
  assert.equal(guard.telegramAlertText, TELEGRAM_DAILY_LOSS_5_PERCENT_ALERT);
  assert.equal(guard.telegramAlertText, 'لقد أوقفت التداول لحمايتك، خسرت 5% اليوم.');

  const winStreak = evaluateWinStreakScaling(
    [
      { status: 'WIN', pnlUsd: 1, closedAtMs: now - 3000 },
      { status: 'WIN', pnlUsd: 1, closedAtMs: now - 2000 },
      { status: 'WIN', pnlUsd: 1, closedAtMs: now - 1000 }
    ],
    2.0,
    4.0
  );
  assert.equal(winStreak.consecutiveWins, 3);
  assert.equal(winStreak.multiplier, 1.5);
  assert.equal(winStreak.effectiveScalperStakeUsd, 3.0);
  assert.equal(winStreak.effectiveSwingStakeUsd, 6.0);

  const resetStreak = evaluateWinStreakScaling(
    [
      { status: 'WIN', pnlUsd: 1, closedAtMs: now - 3000 },
      { status: 'WIN', pnlUsd: 1, closedAtMs: now - 2000 },
      { status: 'WIN', pnlUsd: 1, closedAtMs: now - 1000 },
      { status: 'LOSS', pnlUsd: -1, closedAtMs: now }
    ],
    2.0,
    4.0
  );
  assert.equal(resetStreak.consecutiveWins, 0);
  assert.equal(resetStreak.multiplier, 1.0);

  const trend = generateCandles({ count: 35, startPrice: 3750, step: 1.0 });
  const beCheck = evaluateOpenTradeManagement({
    contractType: 'CALL',
    entryPrice: 3790,
    currentSpot: 3796,
    latestCandles: trend,
    alreadyMovedToBreakEven: false,
    targetDistanceOverride: 10
  });
  assert.equal(beCheck.shouldMoveToBreakEven, true);
  assert.equal(beCheck.breakEvenStopPrice, 3790);

  const bearTrend = generateCandles({ count: 35, startPrice: 3820, step: -1.8 });
  const revCheck = evaluateOpenTradeManagement({
    contractType: 'CALL',
    entryPrice: 3790,
    currentSpot: 3780,
    latestCandles: bearTrend,
    alreadyMovedToBreakEven: true,
    targetDistanceOverride: 10
  });
  assert.equal(revCheck.shouldCloseEarly, true);

  const newsLesson = analyzeLossLesson({
    symbol: 'XAU/USD',
    contractType: 'CALL',
    pnlUsd: -2.0,
    entryPrice: 3800,
    candles: trend,
    nearNews: true
  });
  assert.equal(newsLesson.category, 'NEWS_TIMING');
  assert.match(newsLesson.lessonArabic, /قبل الأخبار/);

  const explanation = explainPriceLevel(
    3800,
    {
      symbol: 'XAU/USD',
      decimals: 2,
      currentPrice: 3785,
      entryPrice: 3785,
      stopLoss: 3772,
      takeProfit: 3800,
      indicators: { atr14: 6, ema20: 3780, ema50M15: 3776, pivots: { r1: 3799.5, r2: 3812, pivot: 3780, s1: 3765, s2: 3750 } }
    },
    [{ priceLow: 3798, priceHigh: 3802, centerPrice: 3800, isBullishSupport: false }]
  );
  assert.match(explanation, /3800\.00/);
  assert.match(explanation, /Dark Pool/);

  // Test SQLite lessons + HTTP autonomous endpoints
  const server = createAppServer({ dbPath: ':memory:' });
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const { port } = server.address();
  try {
    const autoOn = await httpRequest(port, 'POST', '/api/bot/autonomous', { enabled: true, forceDemoFirst: true });
    assert.equal(autoOn.status, 200);
    const autoJson = JSON.parse(autoOn.text);
    assert.equal(autoJson.autonomousModeEnabled, true);
    assert.equal(autoJson.settings.accountMode, 'DEMO');

    const autoOff = await httpRequest(port, 'POST', '/api/bot/autonomous', { enabled: false });
    assert.equal(autoOff.status, 200);
    assert.equal(JSON.parse(autoOff.text).autonomousModeEnabled, false);

    const explainResp = await httpRequest(port, 'POST', '/api/ai/explain-level', { query: 'Why 3800?' });
    assert.equal(explainResp.status, 200);
    assert.equal(JSON.parse(explainResp.text).price, 3800);

    const lessonsResp = await httpRequest(port, 'GET', '/api/bot/lessons');
    assert.equal(lessonsResp.status, 200);
    assert.ok(Array.isArray(JSON.parse(lessonsResp.text).lessons));
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});




