'use strict';

const { MarketDataProvider, findInstrumentBySymbol, findTimeframe, formatPrice } = require('./instruments');
const { openDerivSocketSession } = require('./derivClient');
const {
  GatekeeperStatus,
  isUtcWeekendNow,
  analyzeCandles,
  analyzeManualPrice,
  computeMarketSentiment
} = require('./indicatorEngine');
const { buildHeatmapTile, buildWhaleLiquidityNodes, scanNewsForDanger } = require('./sciFiEngine');

const USER_AGENT = 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/126.0.0.0 Safari/537.36';
const CONTEXT_CACHE_TTL_MS = 45_000;
const NEWS_CACHE_TTL_MS = 30 * 60 * 1000;

const multiTfCache = new Map();
const botWeights = new Map();
let cachedNewsEvents = [];
let lastNewsFetchMs = 0;

function getBotWeightState(symbol) {
  return botWeights.get(symbol) || { weight: 1.0, wins: 0, losses: 0 };
}

function recordTradeOutcome(symbol, isWin) {
  const cur = getBotWeightState(symbol);
  const next = isWin
    ? { weight: Math.min(2.0, cur.weight + 0.1), wins: cur.wins + 1, losses: cur.losses }
    : { weight: Math.max(0.3, cur.weight - 0.2), wins: cur.wins, losses: cur.losses + 1 };
  botWeights.set(symbol, next);
  return next;
}

function formatCandleTimeLabel(epochSeconds, timeframeKey) {
  const dt = new Date(epochSeconds * 1000);
  if (timeframeKey === 'D1' || timeframeKey === 'W1' || timeframeKey === 'MN1') {
    return dt.toISOString().slice(0, 10);
  }
  const hh = String(dt.getUTCHours()).padStart(2, '0');
  const mm = String(dt.getUTCMinutes()).padStart(2, '0');
  return `${hh}:${mm}`;
}

function resampleCandles(rawCandles, factor) {
  if (factor <= 1) return rawCandles;
  const out = [];
  for (let i = 0; i < rawCandles.length; i += factor) {
    const group = rawCandles.slice(i, i + factor);
    if (group.length === 0) continue;
    let high = -Infinity;
    let low = Infinity;
    let vol = 0;
    for (const bar of group) {
      if (bar.high > high) high = bar.high;
      if (bar.low < low) low = bar.low;
      vol += bar.volume || 0;
    }
    out.push({
      datetime: group[group.length - 1].datetime,
      open: group[0].open,
      high,
      low,
      close: group[group.length - 1].close,
      volume: vol
    });
  }
  return out;
}

async function fetchYahooCandles(instrument, timeframe) {
  const mapping = {
    M1: ['1m', '1d', 1],
    M5: ['5m', '5d', 1],
    M15: ['15m', '5d', 1],
    M30: ['30m', '1mo', 1],
    M45: ['15m', '1mo', 3],
    H1: ['1h', '1mo', 1],
    H2: ['1h', '2mo', 2],
    H4: ['1h', '3mo', 4],
    H8: ['1h', '6mo', 8],
    D1: ['1d', '1y', 1],
    W1: ['1wk', '5y', 1],
    MN1: ['1mo', 'max', 1]
  };
  const [interval, range, factor] = mapping[timeframe.key] || ['1h', '1mo', 1];
  const url = `https://query1.finance.yahoo.com/v8/finance/chart/${encodeURIComponent(instrument.yahooSymbol)}?interval=${encodeURIComponent(interval)}&range=${encodeURIComponent(range)}&includePrePost=true`;

  const resp = await fetch(url, {
    headers: { 'User-Agent': USER_AGENT }
  });
  if (!resp.ok) {
    throw new Error(`تعذر جلب البيانات الحية (${resp.status}). أعد المحاولة أو استخدم مفتاح TwelveData.`);
  }
  const data = await resp.json();
  const result = data?.chart?.result?.[0];
  if (!result) {
    throw new Error(data?.chart?.error?.description || `تعذر جلب البيانات المباشرة لرمز ${instrument.symbol}.`);
  }

  const timestamps = result.timestamp || [];
  const quote = result.indicators?.quote?.[0] || {};
  const opens = quote.open || [];
  const highs = quote.high || [];
  const lows = quote.low || [];
  const closes = quote.close || [];
  const volumes = quote.volume || [];

  const raw = [];
  for (let i = 0; i < timestamps.length; i++) {
    const o = opens[i];
    const h = highs[i];
    const l = lows[i];
    const c = closes[i];
    if (o == null || h == null || l == null || c == null) continue;
    raw.push({
      datetime: formatCandleTimeLabel(timestamps[i], timeframe.key),
      open: Number(o),
      high: Number(h),
      low: Number(l),
      close: Number(c),
      volume: Number(volumes[i] || 0)
    });
  }

  const candles = resampleCandles(raw, factor).slice(-200);
  if (candles.length < 30) {
    throw new Error(`عدد الشموع المتاحة لهذا الفريم (${candles.length}) غير كافٍ للتحليل.`);
  }
  return { candles, sourceBadge: 'بيانات مباشرة' };
}

function resolveTwelveDataSymbol(symbol) {
  const upper = String(symbol || '').toUpperCase();
  if (upper === 'US30') return 'DJI';
  if (upper === 'NAS100') return 'IXIC';
  if (upper === 'SPX500') return 'SPX';
  return symbol;
}

async function fetchTwelveDataCandles(instrument, timeframe, apiKey) {
  const key = String(apiKey || '').trim();
  if (!key) return fetchYahooCandles(instrument, timeframe);

  const tdSymbol = resolveTwelveDataSymbol(instrument.symbol);
  const url = `https://api.twelvedata.com/time_series?symbol=${encodeURIComponent(tdSymbol)}&interval=${encodeURIComponent(timeframe.twelveDataInterval)}&outputsize=200&order=asc&apikey=${encodeURIComponent(key)}`;
  const resp = await fetch(url, { headers: { 'User-Agent': USER_AGENT } });
  const data = await resp.json();
  if (!resp.ok || data.status === 'error' || !Array.isArray(data.values) || data.values.length === 0) {
    const msg = data?.message || `لم يرجع TwelveData بيانات (${resp.status})`;
    throw new Error(`TwelveData: ${msg}`);
  }
  const candles = data.values
    .map((d) => ({
      datetime: String(d.datetime || ''),
      open: Number(d.open),
      high: Number(d.high),
      low: Number(d.low),
      close: Number(d.close),
      volume: Number(d.volume || 0)
    }))
    .filter((c) => Number.isFinite(c.open) && Number.isFinite(c.high) && Number.isFinite(c.low) && Number.isFinite(c.close));

  if (candles.length < 30) {
    throw new Error(`بيانات الشموع المتاحة (${candles.length}) غير كافية للتحليل.`);
  }
  return { candles, sourceBadge: 'Live Price from: TwelveData' };
}

function mapDerivGranularity(timeframeKey) {
  switch (timeframeKey) {
    case 'M1': return [60, 1];
    case 'M5': return [300, 1];
    case 'M15': return [900, 1];
    case 'M30': return [1800, 1];
    case 'M45': return [900, 3];
    case 'H1': return [3600, 1];
    case 'H2': return [7200, 1];
    case 'H4': return [14400, 1];
    case 'H8': return [28800, 1];
    case 'D1': return [86400, 1];
    case 'W1': return [86400, 5];
    case 'MN1': return [86400, 20];
    default: return [3600, 1];
  }
}

async function fetchDerivCandles(instrument, timeframe, appId, apiToken) {
  const cleanAppId = String(appId || '').trim() || '1089';
  const cleanToken = String(apiToken || '').trim();
  const [granularity, factor] = mapDerivGranularity(timeframe.key);
  const count = Math.min(1000, 200 * factor);
  const url = `wss://ws.derivws.com/websockets/v3?app_id=${encodeURIComponent(cleanAppId)}`;

  return openDerivSocketSession(
    url,
    (send) => {
      if (cleanToken) {
        send({ authorize: cleanToken });
      } else {
        send({
          ticks_history: instrument.derivSymbol,
          style: 'candles',
          granularity,
          end: 'latest',
          count,
          adjust_start_time: 1
        });
      }
    },
    (rawText, send, resolve, reject) => {
      try {
        const json = JSON.parse(rawText);
        if (json.error) {
          reject(new Error(`Deriv: ${json.error.message || 'خطأ من الخادم'}`));
          return;
        }
        if (json.msg_type === 'authorize') {
          send({
            ticks_history: instrument.derivSymbol,
            style: 'candles',
            granularity,
            end: 'latest',
            count,
            adjust_start_time: 1
          });
        } else if (json.msg_type === 'candles') {
          const arr = json.candles || [];
          const raw = arr
            .map((item) => ({
              datetime: formatCandleTimeLabel(Number(item.epoch || 0), timeframe.key),
              open: Number(item.open),
              high: Number(item.high),
              low: Number(item.low),
              close: Number(item.close),
              volume: 0
            }))
            .filter((c) => Number.isFinite(c.open) && Number.isFinite(c.high) && Number.isFinite(c.low) && Number.isFinite(c.close));

          const candles = resampleCandles(raw, factor).slice(-200);
          if (candles.length < 30) {
            reject(new Error(`عدد شموع Deriv (${candles.length}) غير كافٍ للتحليل.`));
          } else {
            resolve({ candles, sourceBadge: 'Live Price from: Deriv' });
          }
        }
      } catch (err) {
        reject(new Error(`تعذر قراءة بيانات Deriv: ${err.message}`));
      }
    }
  );
}

async function fetchDerivSpotQuote(instrument, appId = '1089', apiToken = '') {
  try {
    const cleanAppId = String(appId || '').trim() || '1089';
    const cleanToken = String(apiToken || '').trim();
    const url = `wss://ws.derivws.com/websockets/v3?app_id=${encodeURIComponent(cleanAppId)}`;
    return await openDerivSocketSession(
      url,
      (send) => {
        if (cleanToken) send({ authorize: cleanToken });
        else {
          send({
            ticks_history: instrument.derivSymbol,
            style: 'candles',
            granularity: 60,
            end: 'latest',
            count: 2,
            adjust_start_time: 1
          });
        }
      },
      (rawText, send, resolve) => {
        try {
          const json = JSON.parse(rawText);
          if (json.error) return resolve(null);
          if (json.msg_type === 'authorize') {
            send({
              ticks_history: instrument.derivSymbol,
              style: 'candles',
              granularity: 60,
              end: 'latest',
              count: 2,
              adjust_start_time: 1
            });
          } else if (json.msg_type === 'candles') {
            const arr = json.candles || [];
            const last = Number(arr[arr.length - 1]?.close);
            resolve(Number.isFinite(last) && last > 0 ? last : null);
          }
        } catch (_) {
          resolve(null);
        }
      },
      5000
    );
  } catch (_) {
    return null;
  }
}

async function fetchCandles({ instrument, timeframe, provider, twelveDataApiKey, derivAppId, derivApiToken, preferFreeFeed }) {
  const effectiveTwelve = twelveDataApiKey || process.env.TWELVEDATA_API_KEY || '';
  const effectiveDerivAppId = (derivAppId || process.env.DERIV_APP_ID || '').trim() || '1089';
  const effectiveDerivToken = derivApiToken || process.env.DERIV_API_TOKEN || '';

  if (preferFreeFeed) {
    return fetchYahooCandles(instrument, timeframe);
  }

  // 1. Always try Deriv first (closest spot pricing to MT5)
  try {
    return await fetchDerivCandles(instrument, timeframe, effectiveDerivAppId, effectiveDerivToken);
  } catch (derivErr) {
    // 2. If Deriv fails, try TwelveData next if API key is provided
    if (effectiveTwelve.trim()) {
      try {
        return await fetchTwelveDataCandles(instrument, timeframe, effectiveTwelve);
      } catch (tdErr) {
        if (provider === MarketDataProvider.TWELVEDATA) throw tdErr;
      }
    }
    // 3. Fallback to free live feed with optional Deriv spot reference price
    const yahooPayload = await fetchYahooCandles(instrument, timeframe);
    const spotRef = await fetchDerivSpotQuote(instrument, effectiveDerivAppId, effectiveDerivToken);
    return {
      ...yahooPayload,
      brokerReferencePrice: spotRef
    };
  }
}

async function fetchMultiTimeframeContextSafely({ instrument, primaryTimeframe, primaryCandles, provider, derivAppId, derivApiToken }) {
  const targetKeys = ['M5', 'M15', 'H1', 'H4', 'D1'];
  const now = Date.now();
  const resultMap = {};
  const missing = [];

  for (const tfKey of targetKeys) {
    if (tfKey === primaryTimeframe.key) {
      resultMap[tfKey] = primaryCandles;
    } else {
      const cached = multiTfCache.get(`${instrument.symbol}_${tfKey}`);
      if (cached && now - cached.fetchedAtMs < CONTEXT_CACHE_TTL_MS) {
        resultMap[tfKey] = cached.candles;
      } else {
        missing.push(tfKey);
      }
    }
  }

  if (missing.length === 0) return resultMap;

  const useFree = provider === MarketDataProvider.FREE_LIVE;
  const tasks = missing.map(async (tfKey) => {
    try {
      const tf = findTimeframe(tfKey);
      const payload = await Promise.race([
        fetchCandles({
          instrument,
          timeframe: tf,
          provider,
          twelveDataApiKey: '',
          derivAppId,
          derivApiToken,
          preferFreeFeed: useFree
        }),
        new Promise((_, rej) => setTimeout(() => rej(new Error('timeout')), 3500))
      ]);
      if (payload?.candles?.length) {
        multiTfCache.set(`${instrument.symbol}_${tfKey}`, {
          fetchedAtMs: Date.now(),
          candles: payload.candles
        });
        resultMap[tfKey] = payload.candles;
      }
    } catch (_) {
      // Optional MTF enrichment degrades gracefully
    }
  });

  await Promise.allSettled(tasks);
  return resultMap;
}

async function analyzeLiveSignal(params) {
  const instrument = findInstrumentBySymbol(params.symbol);
  const timeframe = findTimeframe(params.timeframe);
  const provider = params.provider || MarketDataProvider.DERIV;

  const payload = await fetchCandles({
    instrument,
    timeframe,
    provider,
    twelveDataApiKey: params.twelveDataApiKey,
    derivAppId: params.derivAppId,
    derivApiToken: params.derivApiToken,
    preferFreeFeed: Boolean(params.preferFreeLiveFeed)
  });

  multiTfCache.set(`${instrument.symbol}_${timeframe.key}`, {
    fetchedAtMs: Date.now(),
    candles: payload.candles
  });

  const multiTfMap = await fetchMultiTimeframeContextSafely({
    instrument,
    primaryTimeframe: timeframe,
    primaryCandles: payload.candles,
    provider,
    derivAppId: params.derivAppId,
    derivApiToken: params.derivApiToken
  });

  const ws = getBotWeightState(instrument.symbol);
  const isPunished = ws.weight < 0.5 || (ws.losses >= 3 && ws.wins === 0);

  const signal = analyzeCandles({
    instrument,
    timeframe,
    candles: payload.candles,
    sourceBadge: payload.sourceBadge,
    targetRiskReward: Number(params.targetRiskReward || 2.4),
    atrStopMultiplier: Number(params.atrStopMultiplier || 1.5),
    botContext: {
      dailyCandles: multiTfMap.D1 || [],
      multiTimeframeCandles: multiTfMap,
      botWeight: ws.weight,
      isBotPunished: isPunished
    }
  });

  return {
    signal,
    candles: payload.candles,
    sentiment: computeMarketSentiment(signal),
    brokerReferencePrice: payload.brokerReferencePrice ?? null
  };
}

async function analyzeManualSignal(params) {
  const instrument = findInstrumentBySymbol(params.symbol);
  const timeframe = findTimeframe(params.timeframe);
  const ws = getBotWeightState(instrument.symbol);
  const isPunished = ws.weight < 0.5 || (ws.losses >= 3 && ws.wins === 0);

  let baseCandles = Array.isArray(params.baseCandles) ? params.baseCandles : [];
  if (baseCandles.length < 30) {
    try {
      const payload = await fetchCandles({
        instrument,
        timeframe,
        provider: params.provider || MarketDataProvider.FREE_LIVE,
        twelveDataApiKey: params.twelveDataApiKey,
        derivAppId: params.derivAppId,
        derivApiToken: params.derivApiToken,
        preferFreeFeed: true
      });
      baseCandles = payload.candles;
    } catch (_) {
      baseCandles = [];
    }
  }

  const signal = analyzeManualPrice({
    instrument,
    timeframe,
    manualPrice: Number(params.manualPrice),
    optionalHigh: params.optionalHigh != null ? Number(params.optionalHigh) : null,
    optionalLow: params.optionalLow != null ? Number(params.optionalLow) : null,
    optionalPrevClose: params.optionalPrevClose != null ? Number(params.optionalPrevClose) : null,
    baseCandles,
    targetRiskReward: Number(params.targetRiskReward || 2.4),
    atrStopMultiplier: Number(params.atrStopMultiplier || 1.5),
    botContext: {
      botWeight: ws.weight,
      isBotPunished: isPunished
    }
  });

  const displayCandles =
    baseCandles.length >= 30
      ? [...baseCandles.slice(0, -1), { ...baseCandles[baseCandles.length - 1], close: Number(params.manualPrice) }]
      : [];

  return {
    signal,
    candles: displayCandles,
    sentiment: computeMarketSentiment(signal)
  };
}

async function fetchCurrencyStrengthDashboard() {
  const pairs = [
    ['EUR', 'EURUSD=X', true],
    ['GBP', 'GBPUSD=X', true],
    ['JPY', 'USDJPY=X', false],
    ['CHF', 'USDCHF=X', false],
    ['CAD', 'USDCAD=X', false],
    ['AUD', 'AUDUSD=X', true],
    ['NZD', 'NZDUSD=X', true]
  ];
  const arabicNames = {
    USD: 'الدولار الأمريكي',
    EUR: 'اليورو الأوروبي',
    GBP: 'الجنيه الإسترليني',
    JPY: 'الين الياباني',
    CHF: 'الفرنك السويسري',
    CAD: 'الدولار الكندي',
    AUD: 'الدولار الأسترالي',
    NZD: 'الدولار النيوزيلندي'
  };

  const results = (
    await Promise.all(
      pairs.map(async ([currency, ticker, isBase]) => {
        try {
          const url = `https://query1.finance.yahoo.com/v8/finance/chart/${encodeURIComponent(ticker)}?interval=1h&range=5d`;
          const resp = await fetch(url, { headers: { 'User-Agent': USER_AGENT } });
          const data = await resp.json();
          const closes = (data?.chart?.result?.[0]?.indicators?.quote?.[0]?.close || []).filter((v) => v != null);
          if (closes.length < 12) return null;
          const window = closes.slice(-Math.min(48, closes.length));
          const base = Math.max(window[0], 1e-8);
          const seriesPct = window.map((close) => {
            const raw = ((close - base) / base) * 100.0;
            return isBase ? raw : -raw;
          });
          return [currency, seriesPct];
        } catch (_) {
          return null;
        }
      })
    )
  ).filter(Boolean);

  if (results.length < 4) {
    throw new Error('تعذر حساب قوة العملات حالياً.');
  }

  const minLen = Math.min(...results.map((r) => r[1].length));
  const trimmed = Object.fromEntries(results.map(([ccy, s]) => [ccy, s.slice(-minLen)]));

  const usdSeries = [];
  for (let t = 0; t < minLen; t++) {
    const vals = Object.values(trimmed).map((s) => s[t]);
    const meanOther = vals.reduce((a, b) => a + b, 0) / vals.length;
    usdSeries.push(-meanOther);
  }

  const basketSeries = { USD: usdSeries };
  for (const [ccy, series] of Object.entries(trimmed)) {
    basketSeries[ccy] = series.map((v, t) => v + usdSeries[t]);
  }

  const lookback = Math.max(1, Math.min(24, minLen - 1));
  const currentScores = {};
  for (const [ccy, series] of Object.entries(basketSeries)) {
    currentScores[ccy] = series[series.length - 1] - series[series.length - 1 - lookback];
  }

  const maxAbs = Math.max(...Object.values(currentScores).map((v) => Math.abs(v)), 0.15);
  const ranking = Object.entries(currentScores)
    .sort((a, b) => b[1] - a[1])
    .map(([code, pct]) => ({
      currency: code,
      arabicName: arabicNames[code] || code,
      percentChange: pct,
      normalizedScore: Math.max(-1, Math.min(1, pct / maxAbs)),
      historySeries: basketSeries[code] || []
    }));

  const tradablePairs = new Set([
    'EUR/USD', 'GBP/USD', 'USD/JPY', 'USD/CHF', 'USD/CAD', 'AUD/USD', 'NZD/USD',
    'EUR/JPY', 'GBP/JPY', 'EUR/GBP', 'AUD/JPY', 'CHF/JPY', 'EUR/AUD', 'EUR/CHF',
    'GBP/AUD', 'GBP/CAD', 'AUD/CHF', 'NZD/JPY', 'CAD/JPY'
  ]);

  const smartPairs = [];
  const topStrong = ranking.slice(0, 3);
  const topWeak = [...ranking].reverse().slice(0, 3);
  for (const strong of topStrong) {
    for (const weak of topWeak) {
      if (strong.currency === weak.currency) continue;
      const direct = `${strong.currency}/${weak.currency}`;
      const inverse = `${weak.currency}/${strong.currency}`;
      const chosen = tradablePairs.has(direct) ? direct : tradablePairs.has(inverse) ? inverse : null;
      if (!chosen || smartPairs.some((p) => p.pairSymbol === chosen)) continue;

      const gap = Math.abs(strong.percentChange - weak.percentChange);
      const sH = strong.historySeries;
      const wH = weak.historySeries;
      const strongRising = sH.length >= 4 && sH[sH.length - 1] > sH[sH.length - 4];
      const weakFalling = wH.length >= 4 && wH[wH.length - 1] < wH[wH.length - 4];

      smartPairs.push({
        pairSymbol: chosen,
        summaryArabic: `${strong.currency} قوي / ${weak.currency} ضعيف • فارق ${gap.toFixed(2)}%`,
        gapPercent: gap,
        aiAgrees: strongRising && weakFalling && gap >= 0.25
      });
    }
  }
  smartPairs.sort((a, b) => b.gapPercent - a.gapPercent);

  return { ranking, smartPairs: smartPairs.slice(0, 4) };
}

function extractCurrencies(symbol) {
  const parts = String(symbol || '').toUpperCase().split('/');
  const set = new Set();
  if (parts.length === 2) {
    set.add(parts[0]);
    set.add(parts[1]);
    if (['XAU', 'XAG', 'XPT', 'BTC', 'ETH', 'SOL', 'BNB', 'XRP', 'DOGE', 'ADA'].includes(parts[0])) {
      set.add('USD');
    }
  } else {
    set.add('USD');
  }
  return set;
}

async function evaluateNewsAndImpact({ symbol, shieldEnabled = true, candles = [], atr14 = 0 }) {
  const instrument = findInstrumentBySymbol(symbol);
  const now = Date.now();
  let events = cachedNewsEvents;

  if (events.length === 0 || now - lastNewsFetchMs >= NEWS_CACHE_TTL_MS) {
    try {
      const resp = await fetch('https://nfs.faireconomy.media/ff_calendar_thisweek.json', {
        headers: { 'User-Agent': USER_AGENT }
      });
      const rawText = (await resp.text()).trim();
      if (resp.ok && rawText.startsWith('[')) {
        const arr = JSON.parse(rawText);
        events = arr
          .map((obj) => {
            const ts = Date.parse(obj.date || '');
            if (!Number.isFinite(ts)) return null;
            const impRaw = String(obj.impact || '').toLowerCase();
            const impact = impRaw === 'high' ? 'HIGH' : impRaw === 'medium' ? 'MEDIUM' : 'LOW';
            return {
              title: String(obj.title || '').trim(),
              currency: String(obj.country || '').trim().toUpperCase(),
              impact,
              timeLabel: new Date(ts).toLocaleTimeString('ar-EG', { weekday: 'short', hour: '2-digit', minute: '2-digit' }),
              timestampMillis: ts,
              forecast: String(obj.forecast || '').trim() || '—',
              previous: String(obj.previous || '').trim() || '—'
            };
          })
          .filter(Boolean);
        cachedNewsEvents = events;
        lastNewsFetchMs = now;
      }
    } catch (_) {
      // Fall back gracefully if blocked/offline
    }
  }

  const affected = extractCurrencies(instrument.symbol);
  const upcomingAll = events
    .filter((e) => e.timestampMillis >= now - 15 * 60 * 1000)
    .sort((a, b) => a.timestampMillis - b.timestampMillis)
    .slice(0, 25);

  const relevantUpcoming = upcomingAll.filter(
    (e) => affected.has(e.currency) && e.impact === 'HIGH' && e.timestampMillis <= now + 24 * 60 * 60 * 1000
  );

  const imminent = relevantUpcoming.find((e) => Math.abs(e.timestampMillis - now) <= 15 * 60 * 1000);
  const soon = relevantUpcoming.find((e) => e.timestampMillis >= now && e.timestampMillis <= now + 90 * 60 * 1000);

  let status = 'SAFE';
  let headlineArabic = 'فلتر الأخبار آمن';
  let detailArabic = `لا توجد أخبار عالية التأثير على ${instrument.symbol} خلال الـ 24 ساعة القادمة.`;

  if (events.length === 0) {
    status = 'UNAVAILABLE';
    headlineArabic = 'فلتر الأخبار غير متاح مؤقتاً';
    detailArabic = 'تعذر الاتصال بمفكرة الأخبار الاقتصادية، يعمل المحرك بالتحليل الفني المباشر.';
  } else if (imminent && shieldEnabled) {
    status = 'LOCKED_IMMINENT';
    headlineArabic = 'درع الأخبار مُفعّل — توقف مؤقت';
    detailArabic = `خبر عالي التأثير (${imminent.currency}: ${imminent.title}) خلال ±15 دقيقة.`;
  } else if (soon) {
    const mins = Math.max(1, Math.floor((soon.timestampMillis - now) / 60000));
    status = 'WARNING_UPCOMING';
    headlineArabic = `تنبيه خبر مرتقب بعد ${mins} دقيقة`;
    detailArabic = `${soon.currency}: ${soon.title} (تأثير قوي)`;
  }

  const featuredEvent =
    upcomingAll.find((e) => affected.has(e.currency) && e.impact === 'HIGH') ||
    upcomingAll.find((e) => e.impact === 'HIGH') ||
    upcomingAll[0] ||
    null;

  const [minMult, maxMult] =
    featuredEvent?.impact === 'HIGH'
      ? [1.45, 2.55]
      : featuredEvent?.impact === 'MEDIUM'
      ? [0.95, 1.6]
      : [0.55, 1.0];

  const currentPrice = candles.length > 0 ? candles[candles.length - 1].close : 1.0;
  const effectiveAtr = Math.max(Number(atr14 || 0), currentPrice * 0.0012);
  const relVol = Math.max(0.0008, Math.min(0.025, effectiveAtr / Math.max(currentPrice, 1e-6)));
  const volScale = Math.max(0.65, Math.min(2.2, relVol / 0.0028));

  const targetSymbols = [instrument.symbol];
  for (const s of ['XAU/USD', 'XAG/USD', 'EUR/USD', 'GBP/USD', 'USD/JPY']) {
    if (!targetSymbols.includes(s)) targetSymbols.push(s);
  }

  const expectedMoves = targetSymbols.slice(0, 5).map((sym) => {
    const inst = findInstrumentBySymbol(sym);
    let baseMove = effectiveAtr;
    if (sym !== instrument.symbol) {
      if (sym === 'XAU/USD') baseMove = 6.2 * volScale;
      else if (sym === 'XAG/USD') baseMove = 0.165 * volScale;
      else if (sym === 'EUR/USD') baseMove = 0.0022 * volScale;
      else if (sym === 'GBP/USD') baseMove = 0.0028 * volScale;
      else if (sym === 'USD/JPY') baseMove = 0.34 * volScale;
      else baseMove = inst.pipSize * 18.0 * volScale;
    }
    const prefix = ['XAU/USD', 'XAG/USD', 'XPT/USD', 'BTC/USD', 'ETH/USD'].includes(sym) ? '$' : '';
    return {
      symbol: sym.replace('/', ''),
      minMoveText: `${prefix}${formatPrice(baseMove * minMult, inst.decimals)}`,
      maxMoveText: `${prefix}${formatPrice(baseMove * maxMult, inst.decimals)}`
    };
  });

  let reactionHistory = [];
  if (candles.length > 0) {
    const topIndices = candles
      .map((_, i) => i)
      .sort((a, b) => Math.abs(candles[b].close - candles[b].open) - Math.abs(candles[a].close - candles[a].open))
      .slice(0, 8)
      .sort((a, b) => a - b);

    reactionHistory = topIndices.map((idx) => {
      const c = candles[idx];
      const delta = c.close - c.open;
      const mag = Math.abs(delta);
      const rawDt = String(c.datetime || '');
      const label = (rawDt.includes(' ') ? rawDt.split(' ')[1] : rawDt).slice(0, 5);
      return {
        label,
        moveMagnitude: mag,
        formattedValue: `${delta >= 0 ? '+' : '-'}${formatPrice(mag, instrument.decimals)}`,
        isPositive: delta >= 0
      };
    });
  }

  return {
    status,
    headlineArabic,
    detailArabic,
    upcomingEvents: upcomingAll,
    affectedEvents: relevantUpcoming,
    advancedImpact: {
      featuredEvent,
      expectedMoves,
      reactionHistory
    }
  };
}

async function testProviderConnection({ provider, twelveDataApiKey, derivAppId, derivApiToken }) {
  if (provider === MarketDataProvider.DERIV) {
    const cleanAppId = String(derivAppId || '').trim() || '1089';
    const cleanToken = String(derivApiToken || '').trim();
    const url = `wss://ws.derivws.com/websockets/v3?app_id=${encodeURIComponent(cleanAppId)}`;

    const message = await openDerivSocketSession(
      url,
      (send) => {
        if (cleanToken) send({ authorize: cleanToken });
        else send({ ticks_history: 'frxXAUUSD', style: 'candles', granularity: 3600, end: 'latest', count: 3, adjust_start_time: 1 });
      },
      (raw, _send, resolve, reject) => {
        try {
          const json = JSON.parse(raw);
          if (json.error) return reject(new Error(`Deriv: ${json.error.message}`));
          if (json.msg_type === 'authorize') {
            return resolve(`تم ربط Deriv بنجاح! الحساب: ${json.authorize?.loginid || ''} (App ID: ${cleanAppId})`);
          }
          if (json.msg_type === 'candles') {
            const arr = json.candles || [];
            const last = arr[arr.length - 1]?.close;
            return resolve(`تم الاتصال بخادم Deriv (App ID: ${cleanAppId})! سعر XAU/USD: ${last}`);
          }
        } catch (_) {
          reject(new Error('تعذر التحقق من استجابة Deriv.'));
        }
      }
    );
    return message;
  }

  if (provider === MarketDataProvider.TWELVEDATA) {
    const key = String(twelveDataApiKey || '').trim();
    if (!key) throw new Error('يرجى إدخال مفتاح TwelveData API أولاً.');
    const url = `https://api.twelvedata.com/time_series?symbol=XAU/USD&interval=1h&outputsize=5&order=asc&apikey=${encodeURIComponent(key)}`;
    const resp = await fetch(url, { headers: { 'User-Agent': USER_AGENT } });
    const data = await resp.json();
    if (!resp.ok || data.status === 'error' || !Array.isArray(data.values) || data.values.length === 0) {
      throw new Error(data?.message || 'مفتاح TwelveData API غير صالح أو تم تجاوز الحد.');
    }
    const latest = data.values[data.values.length - 1].close;
    return `تم ربط TwelveData بنجاح! آخر سعر للذهب XAU/USD: ${latest}`;
  }

  const live = await fetchYahooCandles(findInstrumentBySymbol('XAU/USD'), findTimeframe('1h'));
  const latest = live.candles[live.candles.length - 1].close;
  return `الاتصال المباشر المجاني نشط! آخر سعر للذهب XAU/USD: ${latest.toFixed(2)}`;
}

async function sendTelegramMessage(botToken, chatId, text) {
  const token = String(botToken || process.env.TELEGRAM_BOT_TOKEN || '').trim();
  const chat = String(chatId || process.env.TELEGRAM_CHAT_ID || '').trim();
  if (!token || !chat) throw new Error('يرجى إدخال Bot Token و Chat ID أولاً.');

  const resp = await fetch(`https://api.telegram.org/bot${encodeURIComponent(token)}/sendMessage`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ chat_id: chat, text })
  });
  const data = await resp.json();
  if (!resp.ok || !data.ok) {
    throw new Error(data?.description ? `خطأ Telegram: ${data.description}` : `فشل الإرسال (${resp.status}).`);
  }
  return 'تم الإرسال إلى Telegram بنجاح!';
}

async function analyzeChartScreenshot({ imageBase64, mimeType }) {
  const apiKey = String(process.env.GEMINI_API_KEY || '').trim();
  if (!apiKey) {
    throw new Error('لتحليل صور الشارت تلقائياً على الخادم، أضف GEMINI_API_KEY في ملف .env على الخادم.');
  }
  const cleanB64 = String(imageBase64 || '').replace(/^data:[^;]+;base64,/, '').trim();
  if (!cleanB64) throw new Error('يرجى رفع صورة شارت صالحة أولاً.');

  const prompt = [
    'أنت محلل فني محترف للأسواق المالية. حلل صورة الشارت المرفقة وأعد JSON فقط دون أي نص إضافي بالبنية التالية:',
    '{',
    '  "direction": "BULLISH" | "BEARISH" | "NEUTRAL",',
    '  "confidencePercent": 0-99,',
    '  "detectedPairOrAsset": "string",',
    '  "detectedTimeframe": "string",',
    '  "patternName": "string (بالعربية)",',
    '  "supportLevels": "string",',
    '  "resistanceLevels": "string",',
    '  "entrySuggestion": "string",',
    '  "stopLossSuggestion": "string",',
    '  "takeProfitSuggestion": "string",',
    '  "summaryArabic": "string (ملخص فني واضح بالعربية)"',
    '}'
  ].join('\n');

  const url = `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${encodeURIComponent(apiKey)}`;
  const resp = await fetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      contents: [
        {
          parts: [
            { text: prompt },
            { inline_data: { mime_type: mimeType || 'image/jpeg', data: cleanB64 } }
          ]
        }
      ],
      generationConfig: { responseMimeType: 'application/json', temperature: 0.2 }
    })
  });
  const data = await resp.json();
  if (!resp.ok) {
    throw new Error(data?.error?.message || `فشل تحليل الصورة (${resp.status}).`);
  }
  const rawJson = data?.candidates?.[0]?.content?.parts?.[0]?.text || '{}';
  return JSON.parse(rawJson);
}

async function fetchMarketHeatmap({
  provider = MarketDataProvider.FREE_LIVE,
  twelveDataApiKey = '',
  derivAppId = '',
  derivApiToken = '',
  preferFreeLiveFeed = true,
  utcHourOverride = null
} = {}) {
  const symbols = ['XAU/USD', 'XAG/USD', 'EUR/USD', 'GBP/USD', 'USD/JPY', 'USD/CHF', 'AUD/USD', 'BTC/USD', 'ETH/USD', 'US30'];
  const tf = findTimeframe('1h');
  const tiles = (
    await Promise.all(
      symbols.map(async (sym) => {
        try {
          const inst = findInstrumentBySymbol(sym);
          const payload =
            !preferFreeLiveFeed && provider === MarketDataProvider.TWELVEDATA && twelveDataApiKey
              ? await fetchTwelveDataCandles(inst, tf, twelveDataApiKey)
              : !preferFreeLiveFeed && provider === MarketDataProvider.DERIV && derivAppId
              ? await fetchDerivCandles(inst, tf, derivAppId, derivApiToken)
              : await fetchYahooCandles(inst, tf);
          const evaluated = analyzeCandles({
            instrument: inst,
            timeframe: tf,
            candles: payload.candles,
            sourceBadge: payload.sourceBadge,
            utcHourOverride,
            isWeekendOverride: false,
            botContext: { multiTimeframeCandles: { H1: payload.candles } }
          });
          if (evaluated.isBlockedByGatekeepers) return null;
          const tile = buildHeatmapTile(inst, payload.candles);
          if (!tile) return null;
          return {
            ...tile,
            gatekeeperPassedCount: evaluated.safetyPassedCount,
            gatekeeperStatus: evaluated.gatekeeperStatus,
            isMediumRisk:
              evaluated.gatekeeperStatus === GatekeeperStatus.MEDIUM_RISK ||
              evaluated.gatekeeperStatus === GatekeeperStatus.WARNING
          };
        } catch (_) {
          return null;
        }
      })
    )
  ).filter(Boolean);

  const whaleNodes = buildWhaleLiquidityNodes(null, [], tiles);
  return { tiles, whaleNodes, isWeekendClosed: false };
}

async function fetchTradingFloorFeeds({ provider = MarketDataProvider.FREE_LIVE, twelveDataApiKey = '', derivAppId = '', derivApiToken = '', preferFreeLiveFeed = true } = {}) {
  const symbols = ['XAU/USD', 'EUR/USD', 'BTC/USD'];
  const tf = findTimeframe('15m');
  const tickers = (
    await Promise.all(
      symbols.map(async (sym) => {
        try {
          const inst = findInstrumentBySymbol(sym);
          const payload =
            !preferFreeLiveFeed && provider === MarketDataProvider.TWELVEDATA && twelveDataApiKey
              ? await fetchTwelveDataCandles(inst, tf, twelveDataApiKey)
              : !preferFreeLiveFeed && provider === MarketDataProvider.DERIV && derivAppId
              ? await fetchDerivCandles(inst, tf, derivAppId, derivApiToken)
              : await fetchYahooCandles(inst, tf);
          const candles = payload.candles || [];
          if (candles.length < 2) return null;
          const last = candles[candles.length - 1].close;
          const prev = candles[candles.length - 2].close;
          const changePct = prev !== 0 ? ((last - prev) / prev) * 100.0 : 0.0;
          const tile = buildHeatmapTile(inst, candles);
          return {
            symbol: inst.symbol,
            arabicName: inst.arabicName,
            price: last,
            decimals: inst.decimals,
            changePct,
            candles: candles.slice(-28),
            trendArabic: tile?.signalLabelArabic || 'مستقر'
          };
        } catch (_) {
          return null;
        }
      })
    )
  ).filter(Boolean);

  const newsData = await evaluateNewsAndImpact({ symbol: 'XAU/USD', shieldEnabled: true });
  return {
    feeds: Object.fromEntries(tickers.map((t) => [t.symbol, t])),
    events: newsData.upcomingEvents || []
  };
}

async function scanNewsHunterEvents({ customHeadline = '' } = {}) {
  const newsData = await evaluateNewsAndImpact({ symbol: 'XAU/USD', shieldEnabled: true });
  const events = newsData.upcomingEvents || [];
  const alert = scanNewsForDanger(events, customHeadline);
  return { alert, events };
}

module.exports = {
  fetchCandles,
  fetchDerivSpotQuote,
  analyzeLiveSignal,
  analyzeManualSignal,
  fetchCurrencyStrengthDashboard,
  evaluateNewsAndImpact,
  testProviderConnection,
  sendTelegramMessage,
  analyzeChartScreenshot,
  recordTradeOutcome,
  fetchMarketHeatmap,
  fetchTradingFloorFeeds,
  scanNewsHunterEvents
};
