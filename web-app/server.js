'use strict';

const http = require('node:http');
const fs = require('node:fs');
const path = require('node:path');

const {
  INSTRUMENTS,
  TIMEFRAMES,
  InstrumentCategory,
  findInstrumentBySymbol,
  findTimeframe,
  formatPrice
} = require('./server/instruments');
const {
  syncWithBrokerPrice,
  calculateRecommendedLotSize,
  computeMarketSentiment
} = require('./server/indicatorEngine');
const {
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
} = require('./server/marketDataService');
const {
  detectDarkPoolLiquidityZones,
  buildOracleScenario,
  buildRoyalDecree,
  buildMultiDimensionalPrediction,
  captureHistoricalKineticSnapshot,
  findKineticMemoryMatch,
  calculateSmartMoneyPulse
} = require('./server/sciFiEngine');
const { createBotDatabase } = require('./server/botDatabase');
const { createMultiAgentBotManager } = require('./server/multiAgentBot');

function loadEnvFile(envPath) {
  try {
    if (!fs.existsSync(envPath)) return;
    const raw = fs.readFileSync(envPath, 'utf8');
    for (const line of raw.split(/\r?\n/)) {
      const trimmed = line.trim();
      if (!trimmed || trimmed.startsWith('#')) continue;
      const eq = trimmed.indexOf('=');
      if (eq <= 0) continue;
      const key = trimmed.slice(0, eq).trim();
      let val = trimmed.slice(eq + 1).trim();
      if ((val.startsWith('"') && val.endsWith('"')) || (val.startsWith("'") && val.endsWith("'"))) {
        val = val.slice(1, -1);
      }
      if (process.env[key] === undefined) {
        process.env[key] = val;
      }
    }
  } catch (_) {
    // Ignore optional .env read errors
  }
}

loadEnvFile(path.join(__dirname, '.env'));

const PUBLIC_DIR = path.join(__dirname, 'public');
const MIME_TYPES = {
  '.html': 'text/html; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.js': 'application/javascript; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.ico': 'image/x-icon'
};

function sendJson(res, statusCode, payload) {
  const body = JSON.stringify(payload);
  res.writeHead(statusCode, {
    'Content-Type': 'application/json; charset=utf-8',
    'Cache-Control': 'no-store',
    'X-Content-Type-Options': 'nosniff'
  });
  res.end(body);
}

function readJsonBody(req, maxBytes = 256 * 1024) {
  return new Promise((resolve, reject) => {
    let total = 0;
    const chunks = [];
    req.on('data', (chunk) => {
      total += chunk.length;
      if (total > maxBytes) {
        reject(new Error('حجم الطلب يتجاوز الحد المسموح به.'));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on('end', () => {
      try {
        const raw = Buffer.concat(chunks).toString('utf8').trim();
        resolve(raw ? JSON.parse(raw) : {});
      } catch (_) {
        reject(new Error('صيغة JSON غير صالحة.'));
      }
    });
    req.on('error', () => reject(new Error('تعذر قراءة بيانات الطلب.')));
  });
}

function serveStaticAsset(res, reqPathname) {
  const safePath = path.normalize(reqPathname === '/' ? '/index.html' : reqPathname).replace(/^(\.\.(\/|\\|$))+/, '');
  let targetFile = path.join(PUBLIC_DIR, safePath);
  if (!targetFile.startsWith(PUBLIC_DIR)) {
    sendJson(res, 403, { ok: false, error: 'Forbidden' });
    return;
  }
  if (!fs.existsSync(targetFile) || fs.statSync(targetFile).isDirectory()) {
    targetFile = path.join(PUBLIC_DIR, 'index.html');
  }
  const ext = path.extname(targetFile).toLowerCase();
  const contentType = MIME_TYPES[ext] || 'application/octet-stream';
  const data = fs.readFileSync(targetFile);
  res.writeHead(200, {
    'Content-Type': contentType,
    'X-Content-Type-Options': 'nosniff',
    'X-Frame-Options': 'SAMEORIGIN'
  });
  res.end(data);
}

function createAppServer(options = {}) {
  const botDb = createBotDatabase(options.dbPath);
  const botManager = createMultiAgentBotManager(botDb);

  const server = http.createServer(async (req, res) => {
    const reqUrl = new URL(req.url || '/', `http://${req.headers.host || 'localhost'}`);
    const pathname = reqUrl.pathname;

    // Basic CORS headers for Chrome & cross-origin local testing
    res.setHeader('Access-Control-Allow-Origin', '*');
    res.setHeader('Access-Control-Allow-Methods', 'GET, POST, OPTIONS');
    res.setHeader('Access-Control-Allow-Headers', 'Content-Type');
    if (req.method === 'OPTIONS') {
      res.writeHead(204);
      res.end();
      return;
    }

    try {
      if (pathname === '/api/health' && req.method === 'GET') {
        return sendJson(res, 200, {
          ok: true,
          app: 'Samer AI Signal Radar',
          timestamp: new Date().toISOString()
        });
      }

      if (pathname === '/api/catalog' && req.method === 'GET') {
        return sendJson(res, 200, {
          ok: true,
          instruments: INSTRUMENTS,
          timeframes: TIMEFRAMES,
          categories: Object.values(InstrumentCategory)
        });
      }

      if (pathname === '/api/signal/live' && req.method === 'POST') {
        const body = await readJsonBody(req);
        const analysis = await analyzeLiveSignal(body);
        const lotSize = calculateRecommendedLotSize({
          accountBalanceUsd: Number(body.accountBalanceUsd ?? 200),
          riskPercent: Number(body.riskPercent ?? 1.0),
          entryPrice: analysis.signal.entryPrice,
          stopLoss: analysis.signal.stopLoss,
          instrument: analysis.signal.instrument
        });
        return sendJson(res, 200, {
          ok: true,
          signal: analysis.signal,
          candles: analysis.candles,
          recommendedLotSize: lotSize,
          sentiment: analysis.sentiment,
          darkPoolZones: detectDarkPoolLiquidityZones(analysis.candles, analysis.signal.currentPrice),
          oracleScenario: buildOracleScenario(analysis.signal),
          royalDecree: buildRoyalDecree(analysis.signal),
          multiDimPrediction: buildMultiDimensionalPrediction(analysis.signal, analysis.candles),
          kineticMemoryMatch: findKineticMemoryMatch(analysis.candles, analysis.signal.instrument, body.storedPatterns || []),
          kineticSnapshot: captureHistoricalKineticSnapshot(analysis.candles, analysis.signal.instrument, analysis.signal.timeframe.shortLabel),
          smartMoneyPulse: calculateSmartMoneyPulse(analysis.signal, analysis.candles),
          brokerReferencePrice: analysis.brokerReferencePrice ?? null
        });
      }

      if (pathname === '/api/signal/manual' && req.method === 'POST') {
        const body = await readJsonBody(req, 1024 * 1024);
        const analysis = await analyzeManualSignal(body);
        const lotSize = calculateRecommendedLotSize({
          accountBalanceUsd: Number(body.accountBalanceUsd ?? 200),
          riskPercent: Number(body.riskPercent ?? 1.0),
          entryPrice: analysis.signal.entryPrice,
          stopLoss: analysis.signal.stopLoss,
          instrument: analysis.signal.instrument
        });
        return sendJson(res, 200, {
          ok: true,
          signal: analysis.signal,
          candles: analysis.candles,
          recommendedLotSize: lotSize,
          sentiment: analysis.sentiment,
          darkPoolZones: detectDarkPoolLiquidityZones(analysis.candles, analysis.signal.currentPrice),
          oracleScenario: buildOracleScenario(analysis.signal),
          royalDecree: buildRoyalDecree(analysis.signal),
          multiDimPrediction: buildMultiDimensionalPrediction(analysis.signal, analysis.candles),
          kineticMemoryMatch: findKineticMemoryMatch(analysis.candles, analysis.signal.instrument, body.storedPatterns || []),
          kineticSnapshot: captureHistoricalKineticSnapshot(analysis.candles, analysis.signal.instrument, analysis.signal.timeframe.shortLabel),
          smartMoneyPulse: calculateSmartMoneyPulse(analysis.signal, analysis.candles)
        });
      }

      if (pathname === '/api/signal/sync-mt5' && req.method === 'POST') {
        const body = await readJsonBody(req, 512 * 1024);
        const synced = syncWithBrokerPrice(body.signal, Number(body.brokerPrice));
        const lotSize = calculateRecommendedLotSize({
          accountBalanceUsd: Number(body.accountBalanceUsd ?? 200),
          riskPercent: Number(body.riskPercent ?? 1.0),
          entryPrice: synced.entryPrice,
          stopLoss: synced.stopLoss,
          instrument: synced.instrument
        });
        return sendJson(res, 200, {
          ok: true,
          signal: synced,
          recommendedLotSize: lotSize,
          sentiment: computeMarketSentiment(synced)
        });
      }

      if (pathname === '/api/currency-strength' && req.method === 'GET') {
        const dashboard = await fetchCurrencyStrengthDashboard();
        return sendJson(res, 200, { ok: true, dashboard });
      }

      if (pathname === '/api/news-impact' && req.method === 'POST') {
        const body = await readJsonBody(req, 1024 * 1024);
        const newsState = await evaluateNewsAndImpact(body);
        return sendJson(res, 200, { ok: true, newsState });
      }

      if (pathname === '/api/settings/test-provider' && req.method === 'POST') {
        const body = await readJsonBody(req);
        const message = await testProviderConnection(body);
        return sendJson(res, 200, { ok: true, message });
      }

      if (pathname === '/api/telegram/test' && req.method === 'POST') {
        const body = await readJsonBody(req);
        const message = await sendTelegramMessage(
          body.botToken,
          body.chatId,
          '✅ تم ربط رادار الإشارات (Samer AI Web) بنجاح مع حسابك على Telegram.'
        );
        return sendJson(res, 200, { ok: true, message });
      }

      if (pathname === '/api/telegram/send' && req.method === 'POST') {
        const body = await readJsonBody(req, 512 * 1024);
        const sig = body.signal;
        if (!sig) throw new Error('لا توجد إشارة لإرسالها.');
        const passedFiltersCount = Array.isArray(sig.safetyFilters)
          ? sig.safetyFilters.filter((f) => f.passed).length
          : sig.safetyPassedCount;
        if (
          sig.isBlockedByGatekeepers ||
          sig.gatekeeperStatus === 'BLOCKED' ||
          (typeof passedFiltersCount === 'number' && passedFiltersCount <= 2)
        ) {
          throw new Error('⏸️ الفلاتر غير مكتملة (يلزم 3/5 على الأقل)');
        }
        const dec = sig.instrument?.decimals ?? 2;
        const dirEmoji =
          sig.direction === 'BULLISH'
            ? '🟢 صاعد (شراء)'
            : sig.direction === 'BEARISH'
            ? '🔴 هابط (بيع)'
            : '🟡 محايد';
        const text = [
          '⚡ إشارة جديدة — رادار الإشارات (Web)',
          `📌 الزوج: ${sig.instrument.symbol} (${sig.timeframe.shortLabel})`,
          `📊 الاتجاه: ${dirEmoji} • الثقة: ${sig.confidencePercent}%`,
          '━━━━━━━━━━━━━━',
          `🎯 الدخول: ${formatPrice(sig.entryPrice, dec)}`,
          `🛑 وقف الخسارة: ${formatPrice(sig.stopLoss, dec)}`,
          `💰 الهدف: ${formatPrice(sig.takeProfit, dec)}`,
          `⚖️ العائد / المخاطرة: 1:${Number(sig.riskRewardRatio).toFixed(1)}`,
          `📦 حجم اللوت المقترح: ${Number(body.recommendedLotSize || 0.01).toFixed(2)}`,
          '━━━━━━━━━━━━━━',
          sig.strongForecastArabic,
          sig.invalidationArabic
        ].join('\n');

        const message = await sendTelegramMessage(body.botToken, body.chatId, text);
        return sendJson(res, 200, { ok: true, message });
      }

      if (pathname === '/api/trade/outcome' && req.method === 'POST') {
        const body = await readJsonBody(req);
        const inst = findInstrumentBySymbol(body.symbol);
        const state = recordTradeOutcome(inst.symbol, Boolean(body.isWin));
        return sendJson(res, 200, { ok: true, weightState: state });
      }

      if (pathname === '/api/chart/analyze' && req.method === 'POST') {
        const body = await readJsonBody(req, 10 * 1024 * 1024);
        const report = await analyzeChartScreenshot(body);
        return sendJson(res, 200, { ok: true, report });
      }

      if (pathname === '/api/scifi/heatmap' && req.method === 'POST') {
        const body = await readJsonBody(req);
        const data = await fetchMarketHeatmap(body);
        return sendJson(res, 200, { ok: true, ...data });
      }

      if (pathname === '/api/scifi/trading-floor' && req.method === 'POST') {
        const body = await readJsonBody(req);
        const data = await fetchTradingFloorFeeds(body);
        return sendJson(res, 200, { ok: true, ...data });
      }

      if (pathname === '/api/scifi/news-hunter' && req.method === 'POST') {
        const body = await readJsonBody(req);
        const data = await scanNewsHunterEvents(body);
        return sendJson(res, 200, { ok: true, ...data });
      }

      if (pathname === '/api/tts/speak' && req.method === 'POST') {
        const body = await readJsonBody(req);
        const text = String(body.text || '').trim();
        const apiKey = String(body.apiKey || '').trim();
        const provider = String(body.provider || 'AUTO').toUpperCase();
        const locale = body.locale === 'ar-EG' ? 'ar-EG' : 'ar-SA';
        if (!text) throw new Error('النص فارغ.');
        if (!apiKey) throw new Error('لم يتم إدخال مفتاح TTS الخارجي.');

        const resolved =
          provider === 'GOOGLE_CLOUD' || (provider === 'AUTO' && apiKey.startsWith('AIza'))
            ? 'GOOGLE_CLOUD'
            : 'ELEVENLABS';

        if (resolved === 'GOOGLE_CLOUD') {
          const resp = await fetch(
            `https://texttospeech.googleapis.com/v1/text:synthesize?key=${encodeURIComponent(apiKey)}`,
            {
              method: 'POST',
              headers: { 'Content-Type': 'application/json' },
              body: JSON.stringify({
                input: { text },
                voice: { languageCode: 'ar-XA', name: 'ar-XA-Wavenet-B', ssmlGender: 'MALE' },
                audioConfig: { audioEncoding: 'MP3', speakingRate: 0.9, pitch: 0.0 }
              })
            }
          );
          const json = await resp.json().catch(() => ({}));
          if (!resp.ok || !json.audioContent) {
            throw new Error(json?.error?.message || `Google TTS HTTP ${resp.status}`);
          }
          return sendJson(res, 200, {
            ok: true,
            providerUsed: `Google Cloud WaveNet (${locale})`,
            mimeType: 'audio/mpeg',
            audioBase64: json.audioContent
          });
        } else {
          const voiceId = 'onwK4e9ZLuTAKqWW03F9';
          const resp = await fetch(`https://api.elevenlabs.io/v1/text-to-speech/${voiceId}`, {
            method: 'POST',
            headers: {
              'xi-api-key': apiKey,
              'Content-Type': 'application/json',
              Accept: 'audio/mpeg'
            },
            body: JSON.stringify({
              text,
              model_id: 'eleven_multilingual_v2',
              language_code: 'ar',
              voice_settings: {
                stability: 0.55,
                similarity_boost: 0.8,
                style: 0.35,
                use_speaker_boost: true
              }
            })
          });
          if (!resp.ok) {
            const errTxt = await resp.text().catch(() => '');
            throw new Error(`ElevenLabs HTTP ${resp.status}${errTxt ? `: ${errTxt.slice(0, 120)}` : ''}`);
          }
          const buf = Buffer.from(await resp.arrayBuffer());
          return sendJson(res, 200, {
            ok: true,
            providerUsed: 'ElevenLabs Multilingual v2',
            mimeType: 'audio/mpeg',
            audioBase64: buf.toString('base64')
          });
        }
      }

      if (pathname === '/api/bot/state' && req.method === 'GET') {
        return sendJson(res, 200, { ok: true, ...botManager.getSnapshot() });
      }

      if (pathname === '/api/bot/settings' && req.method === 'POST') {
        const body = await readJsonBody(req);
        const saved = botDb.saveBotSettings(body);
        return sendJson(res, 200, { ok: true, settings: saved, ...botManager.getSnapshot() });
      }

      if (pathname === '/api/bot/verify' && req.method === 'POST') {
        const body = await readJsonBody(req);
        if (body && (body.derivAppId !== undefined || body.derivApiToken !== undefined)) {
          botDb.saveBotSettings(body);
        }
        const accountInfo = await botManager.verifyAccount();
        return sendJson(res, 200, { ok: true, accountInfo, ...botManager.getSnapshot() });
      }

      if (pathname === '/api/bot/start' && req.method === 'POST') {
        const body = await readJsonBody(req);
        const target = String(body.agent || 'BOTH').toUpperCase();
        botManager.startAgent(target);
        return sendJson(res, 200, { ok: true, ...botManager.getSnapshot() });
      }

      if (pathname === '/api/bot/stop' && req.method === 'POST') {
        const body = await readJsonBody(req);
        const target = String(body.agent || 'BOTH').toUpperCase();
        botManager.stopAgent(target);
        return sendJson(res, 200, { ok: true, ...botManager.getSnapshot() });
      }

      if (pathname === '/api/bot/autonomous' && req.method === 'POST') {
        const body = await readJsonBody(req);
        const enabled = Boolean(body.enabled);
        const forceDemoFirst = body.forceDemoFirst !== false;
        botManager.setAutonomousMode(enabled, forceDemoFirst);
        return sendJson(res, 200, { ok: true, ...botManager.getSnapshot() });
      }

      if (pathname === '/api/bot/autonomous/unlock' && req.method === 'POST') {
        botManager.unlockDailyLossGuard();
        return sendJson(res, 200, { ok: true, ...botManager.getSnapshot() });
      }

      if (pathname === '/api/bot/lessons' && req.method === 'GET') {
        return sendJson(res, 200, { ok: true, lessons: botDb.listLessons(30) });
      }

      if (pathname === '/api/bot/lessons/clear' && req.method === 'POST') {
        botDb.clearLessons();
        return sendJson(res, 200, { ok: true, ...botManager.getSnapshot() });
      }

      if (pathname === '/api/ai/explain-level' && req.method === 'POST') {
        const body = await readJsonBody(req, 512 * 1024);
        const { parsePriceWhyQuery, explainPriceLevel } = require('./server/autonomousAgent');
        const qPrice =
          Number.isFinite(Number(body.price)) && Number(body.price) > 0
            ? Number(body.price)
            : parsePriceWhyQuery(body.query || '');
        if (!qPrice) throw new Error('يرجى تحديد رقم المستوى السعري (مثال: لماذا 3800؟).');
        const explanation = explainPriceLevel(qPrice, body.signal || null, body.darkPoolZones || []);
        return sendJson(res, 200, { ok: true, price: qPrice, explanation });
      }

      if (pathname === '/api/bot/scan-once' && req.method === 'POST') {
        const body = await readJsonBody(req);
        const target = String(body.agent || 'SCALPER').toUpperCase();
        const resolved = target === 'SWING' ? 'SWING' : target === 'AUTONOMOUS' ? 'AUTONOMOUS' : 'SCALPER';
        await botManager.runCycle(resolved);
        return sendJson(res, 200, { ok: true, ...botManager.getSnapshot() });
      }

      if (pathname === '/api/bot/trades/clear' && req.method === 'POST') {
        botDb.clearTrades();
        return sendJson(res, 200, { ok: true, ...botManager.getSnapshot() });
      }

      if (pathname.startsWith('/api/')) {
        return sendJson(res, 404, { ok: false, error: 'نقطة النهاية غير موجودة.' });
      }

      if (req.method === 'GET' || req.method === 'HEAD') {
        return serveStaticAsset(res, pathname);
      }

      return sendJson(res, 405, { ok: false, error: 'Method Not Allowed' });
    } catch (err) {
      return sendJson(res, 400, {
        ok: false,
        error: err?.message || 'حدث خطأ أثناء معالجة الطلب.'
      });
    }
  });

  server.on('close', () => {
    try {
      botManager.stopAgent('BOTH');
      botDb.close();
    } catch (_) {}
  });

  return server;
}

if (require.main === module) {
  const port = Number(process.env.PORT || 3000);
  const host = process.env.HOST || '0.0.0.0';
  const server = createAppServer();
  server.listen(port, host, () => {
    console.log(`Samer AI Signal Radar Web Server running at http://localhost:${port}`);
  });
}

module.exports = { createAppServer, findInstrumentBySymbol, findTimeframe };
