'use strict';

(function () {
  const STORAGE_KEY = 'samer_ai_web_settings_v1';

  function loadStoredSettings() {
    const defaults = {
      dataProvider: 'DERIV',
      twelveDataApiKey: '',
      derivAppId: '1089',
      derivApiToken: '',
      derivAccountMode: 'DEMO',
      scalperStakeUsd: 1.0,
      swingStakeUsd: 5.0,
      botDerivSymbol: 'R_100',
      preferFreeLiveFeed: false,
      targetRiskReward: 2.4,
      atrStopMultiplier: 1.5,
      telegramBotToken: '',
      telegramChatId: '',
      accountBalanceUsd: 200,
      riskPercent: 1.0,
      newsShieldEnabled: true,
      externalTtsProvider: 'AUTO',
      externalTtsApiKey: '',
      voiceLocale: 'ar-SA'
    };
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (!raw) return defaults;
      return { ...defaults, ...JSON.parse(raw) };
    } catch (_) {
      return defaults;
    }
  }

  function persistSettings(settings) {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(settings));
    } catch (_) {}
  }

  const SCIFI_STORAGE_KEY = 'samer_ai_web_scifi_v1';

  function loadSciFiStorage() {
    const defaults = {
      prophecies: [],
      monitoredTrades: [],
      vaultEntries: [],
      kineticPatterns: [],
      vaultPinHash: '',
      winCount: 0,
      lossCount: 0,
      consecutiveLosses: 0,
      lockedUntilMs: 0
    };
    try {
      const raw = localStorage.getItem(SCIFI_STORAGE_KEY);
      if (!raw) return defaults;
      return { ...defaults, ...JSON.parse(raw) };
    } catch (_) {
      return defaults;
    }
  }

  function saveSciFiStorage(sciFi) {
    try {
      localStorage.setItem(
        SCIFI_STORAGE_KEY,
        JSON.stringify({
          prophecies: (sciFi.prophecies || []).slice(0, 20),
          monitoredTrades: (sciFi.monitoredTrades || []).slice(0, 15),
          vaultEntries: (sciFi.vaultEntries || []).slice(0, 40),
          kineticPatterns: (sciFi.kineticPatterns || []).slice(0, 60),
          vaultPinHash: sciFi.vaultPinHash || '',
          winCount: sciFi.winCount || 0,
          lossCount: sciFi.lossCount || 0,
          consecutiveLosses: sciFi.consecutiveLosses || 0,
          lockedUntilMs: sciFi.lockedUntilMs || 0
        })
      );
    } catch (_) {}
  }

  const CHAT_STORAGE_KEY = 'samer_ai_web_chat_v1';
  const MAX_CHAT_HISTORY = 10;

  function loadChatStorage() {
    try {
      const raw = localStorage.getItem(CHAT_STORAGE_KEY);
      if (!raw) return null;
      const parsed = JSON.parse(raw);
      return Array.isArray(parsed) ? parsed.slice(-MAX_CHAT_HISTORY) : null;
    } catch (_) {
      return null;
    }
  }

  function saveChatStorage(messages) {
    try {
      localStorage.setItem(CHAT_STORAGE_KEY, JSON.stringify((messages || []).slice(-MAX_CHAT_HISTORY)));
    } catch (_) {}
  }

  function buildInitialChatWelcome() {
    const nowTime = new Date().toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' });
    return [
      {
        id: Date.now(),
        isUser: false,
        text: [
          'أهلاً بك في شات التحليل الداخلي (BEAST Engine) 🛡️',
          'أعمل حصرياً على محرك المؤشرات الداخلي والفلاتر الخمسة المرنة (24/7) بدون أي واجهات ذكاء خارجية.',
          '',
          'جرّب كتابة أو نطق:',
          '• حلل الذهب 15 دقيقة',
          '• حلل اليورو 5 دقائق',
          '• حلل الباوند ساعة'
        ].join('\n'),
        timestampDisplay: nowTime
      }
    ];
  }

  async function sha256Hex(text) {
    const buf = new TextEncoder().encode(`BEAST_VAULT_SALT_V1:${text}`);
    const digest = await crypto.subtle.digest('SHA-256', buf);
    return Array.from(new Uint8Array(digest))
      .map((b) => b.toString(16).padStart(2, '0'))
      .join('');
  }

  function computeDreamLocal(params) {
    const start = Math.max(50, Number(params.balance) || 1000);
    const wr = Math.max(0.3, Math.min(0.85, (Number(params.winRate) || 68) / 100));
    const rf = Math.max(0.0025, Math.min(0.05, (Number(params.riskPct) || 1.5) / 100));
    const rr = Math.max(1.2, Math.min(4.0, Number(params.rr) || 2.2));
    const perTrade = wr * rf * rr - (1 - wr) * rf;
    const mult = Math.max(0.75, Math.min(1.45, Math.pow(1 + perTrade, 18)));
    const curvePoints = [];
    for (let m = 0; m <= 12; m++) {
      curvePoints.push({ monthIndex: m, label: m === 0 ? 'الآن' : `ش${m}`, balanceUsd: start * Math.pow(mult, m) });
    }
    const oneYearBalanceUsd = curvePoints[curvePoints.length - 1].balanceUsd;
    const monthlyGrowthPercent = (mult - 1) * 100;
    return {
      startingBalanceUsd: start,
      oneYearBalanceUsd,
      monthlyGrowthPercent,
      curvePoints,
      summaryArabic:
        monthlyGrowthPercent > 0
          ? `إذا واصلت الانضباط بنفس نسبة النجاح (${Math.round(params.winRate)}%)، قد يصل رصيدك إلى $${Math.round(oneYearBalanceUsd).toLocaleString('en-US')} خلال سنة واحدة.`
          : 'حسّن العائد للمخاطرة لتحقيق نمو متراكم إيجابي.'
    };
  }

  function computeTwinLocal(sciFi, riskPercent) {
    const total = (sciFi.winCount || 0) + (sciFi.lossCount || 0);
    const riskScore = Math.max(
      8,
      Math.min(
        98,
        (sciFi.consecutiveLosses || 0) * 28 + (riskPercent > 2.5 ? 22 : 0) + (total >= 4 && sciFi.lossCount > sciFi.winCount ? 20 : 0)
      )
    );
    let stateKey = 'DISCIPLINED';
    let stateArabic = 'منضبط ومستقر 🟢';
    let warningArabic = 'توأمك الرقمي مطمئن: أسلوبك الحالي متزن وتنضبط لقواعد الفلاتر الخمسة.';
    let coachingTipArabic = 'استمر بتوثيق أفضل صفقاتك في خزانة الأسرار.';
    if ((sciFi.consecutiveLosses || 0) >= 2 || riskScore >= 65) {
      stateKey = 'EMOTIONAL';
      stateArabic = 'تداول عاطفي خطير 🔴';
      warningArabic = `توأمك الرقمي يحذرك: لاحظت خسائر متتالية (${sciFi.consecutiveLosses}) — خطر التداول الانتقامي مرتفع!`;
      coachingTipArabic = 'القاعدة الذهبية: صفقتان خاسرتان = توقف فوري ومراجعة الشارت.';
    } else if ((sciFi.consecutiveLosses || 0) === 1 || riskPercent > 2.0 || riskScore >= 38) {
      stateKey = 'CAUTIOUS';
      stateArabic = 'متوتر قليلاً — التزم بالخطة 🟡';
      warningArabic = `توأمك الرقمي يراقبك: التزم بنسبة مخاطرة ثابتة (${Number(riskPercent).toFixed(1)}%).`;
      coachingTipArabic = 'ركز فقط على صفقات بثقة 80%+ وتوافق 4/5 أو 5/5 فلاتر.';
    }
    return {
      stateKey,
      stateArabic,
      emotionalRiskScore: riskScore,
      winCount: sciFi.winCount || 0,
      lossCount: sciFi.lossCount || 0,
      consecutiveLosses: sciFi.consecutiveLosses || 0,
      warningArabic,
      coachingTipArabic
    };
  }

  const storedSciFi = loadSciFiStorage();

  const state = {
    route: 'signal_engine',
    routeHistory: [],
    catalog: { instruments: [], timeframes: [], categories: [] },
    selectedSymbol: 'XAU/USD',
    selectedTimeframe: '1h',
    searchQuery: '',
    selectedCategory: 'ALL',
    inputMode: 'LIVE_MARKET',
    manualInputs: { price: '', high: '', low: '' },
    mt5PriceInput: '',
    brokerRefPrices: {},
    latestFeedBrokerRefPrice: null,
    signal: null,
    candles: [],
    recommendedLotSize: 0.01,
    darkPoolZones: [],
    oracleScenario: null,
    royalDecree: null,
    multiDimPrediction: null,
    kineticMemoryMatch: null,
    smartMoneyPulse: null,
    eagleEyeEnabled: false,
    sentiment: { key: 'CALM', messageArabic: 'السوق نائم... أنا أراقب' },
    lastSpokenSentimentKey: null,
    lastShockSignature: '',
    loadingSignal: false,
    errorMessage: null,
    newsState: null,
    currencyStrength: null,
    autoStream: true,
    candleCountdown: '00:00:00',
    thinkingStep: 5,
    isThinking: false,
    airplaneKey: 1,
    simulatedTrade: null,
    isSoundEnabled: true,
    beastListening: false,
    beastHandsFreeArmed: false,
    beastSpeaking: false,
    beastContext: {
      lastSymbol: 'XAU/USD',
      lastTimeframe: '1h',
      currentRoute: 'signal_engine',
      currentScreenLabelArabic: 'المحلل ومحرك الإشارات',
      routeHistory: [],
      recentCommands: [],
      pendingOptionOne: null,
      pendingOptionTwo: null
    },
    pendingFollowUpTopic: null,
    beastReplyBubble: window.SamerEffects.BEAST_GREETING_ARABIC,
    beastSentimentWarning: null,
    autonomousBriefingRunning: false,
    lastHeardTranscript: '',
    voiceError: null,
    showDetailedWhy: false,
    chatMessages: loadChatStorage() || buildInitialChatWelcome(),
    chatAnalyzing: false,
    chatDictating: false,
    chatDraft: '',
    chatVoiceStatus: '',
    chartAnalysis: { loading: false, error: null, report: null },
    settings: loadStoredSettings(),
    testProviderMsg: null,
    testTelegramMsg: null,
    bot: {
      settings: { accountMode: 'DEMO', scalperStakeUsd: 1.0, swingStakeUsd: 5.0, derivSymbol: 'R_100', autonomousModeEnabled: false },
      symbols: [],
      accountInfo: null,
      accountMessage: '',
      autonomousModeEnabled: false,
      dailyLossGuard: { isHalted: false, lossPercentOfBalance: 0, statusDetailArabic: 'خسارة اليوم 0.0% من حد 5%' },
      winStreakScaling: { consecutiveWins: 0, multiplier: 1.0, isBoostActive: false, summaryArabic: '' },
      lessons: [],
      tradeLogFilter: 'ALL',
      agents: { scalper: null, swing: null, autonomous: null },
      stats: { scalper: {}, swing: {}, autonomous: {} },
      trades: []
    },
    sciFi: {
      ...storedSciFi,
      hasVaultPin: Boolean(storedSciFi.vaultPinHash),
      vaultUnlocked: false,
      vaultError: '',
      heatmapTiles: [],
      isScannerWeekendClosed: false,
      whaleNodes: [],
      floorFeeds: {},
      floorNews: [],
      floorWindows: {
        'XAU/USD': { title: 'الذهب XAU/USD', x: 12, y: 12, w: 280, h: 210 },
        'EUR/USD': { title: 'اليورو EUR/USD', x: 306, y: 12, w: 280, h: 210 },
        'BTC/USD': { title: 'البيتكوين BTC/USD', x: 12, y: 236, w: 280, h: 210 },
        NEWS: { title: 'رادار الأخبار العالمي', x: 306, y: 236, w: 280, h: 210 }
      },
      newsHunterAlert: { hasDanger: false, severityArabic: 'الوضع مستقر 🟢', headline: 'جاري مسح الأخبار...' },
      newsHunterInput: '',
      dreamParams: { balance: 1000, winRate: 68, riskPct: 1.5, rr: 2.2 },
      dreamProjection: computeDreamLocal({ balance: 1000, winRate: 68, riskPct: 1.5, rr: 2.2 }),
      digitalTwin: computeTwinLocal(storedSciFi, 1.0)
    }
  };

  function showToast(msg) {
    const el = document.getElementById('toast-banner');
    if (!el) return;
    el.textContent = msg;
    el.classList.remove('hidden');
    clearTimeout(showToast._timer);
    showToast._timer = setTimeout(() => el.classList.add('hidden'), 3200);
  }

  async function apiPost(url, payload) {
    const resp = await fetch(url, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload || {})
    });
    const data = await resp.json();
    if (!resp.ok || !data.ok) {
      throw new Error(data.error || `HTTP ${resp.status}`);
    }
    return data;
  }

  async function apiGet(url) {
    const resp = await fetch(url);
    const data = await resp.json();
    if (!resp.ok || !data.ok) {
      throw new Error(data.error || `HTTP ${resp.status}`);
    }
    return data;
  }

  function updateTopSentimentBar() {
    const bar = document.getElementById('sentiment-bar');
    const txt = document.getElementById('sentiment-message');
    const btn = document.getElementById('sound-toggle-btn');
    if (bar && txt) {
      bar.classList.remove('sentiment-calm', 'sentiment-choppy', 'sentiment-explosive');
      const cls =
        state.sentiment.key === 'EXPLOSIVE'
          ? 'sentiment-explosive'
          : state.sentiment.key === 'CHOPPY'
          ? 'sentiment-choppy'
          : 'sentiment-calm';
      bar.classList.add(cls);
      txt.textContent = state.sentiment.messageArabic;
    }
    if (btn) {
      btn.textContent = state.isSoundEnabled ? '🔊' : '🔇';
    }
  }

  function evaluateSimTradePrice(newPrice, instrument) {
    const t = state.simulatedTrade;
    if (!t || t.status !== 'OPEN') return;
    if (t.symbol !== instrument.symbol) return;

    let nextStatus = 'OPEN';
    if (t.direction === 'BULLISH') {
      if (newPrice >= t.takeProfit) nextStatus = 'HIT_TARGET';
      else if (newPrice <= t.stopLoss) nextStatus = 'HIT_STOP_LOSS';
    } else if (t.direction === 'BEARISH') {
      if (newPrice <= t.takeProfit) nextStatus = 'HIT_TARGET';
      else if (newPrice >= t.stopLoss) nextStatus = 'HIT_STOP_LOSS';
    }

    const effPrice =
      nextStatus === 'HIT_TARGET' ? t.takeProfit : nextStatus === 'HIT_STOP_LOSS' ? t.stopLoss : newPrice;
    const signedDiff = t.direction === 'BEARISH' ? t.entryPrice - effPrice : effPrice - t.entryPrice;

    let pnlUsd;
    if (instrument.symbol.endsWith('/JPY')) {
      pnlUsd = (signedDiff / instrument.pipSize) * 6.8 * t.lotSize;
    } else if (instrument.category === 'CRYPTO' || instrument.category === 'INDICES') {
      pnlUsd = signedDiff * t.lotSize;
    } else {
      pnlUsd = signedDiff * instrument.contractSize * t.lotSize;
    }

    state.simulatedTrade = {
      ...t,
      currentPrice: effPrice,
      pnlUsd,
      status: nextStatus
    };

    if (nextStatus !== 'OPEN') {
      const isWin = nextStatus === 'HIT_TARGET';
      state.sciFi.winCount = (state.sciFi.winCount || 0) + (isWin ? 1 : 0);
      state.sciFi.lossCount = (state.sciFi.lossCount || 0) + (isWin ? 0 : 1);
      if (isWin) {
        state.sciFi.consecutiveLosses = 0;
      } else {
        state.sciFi.consecutiveLosses = (state.sciFi.consecutiveLosses || 0) + 1;
        if (state.sciFi.consecutiveLosses >= 3) {
          state.sciFi.lockedUntilMs = Date.now() + 24 * 60 * 60 * 1000;
          speakBeast('بيست يحميك: خذ استراحة، السوق لا يهرب');
        }
      }
      state.sciFi.digitalTwin = computeTwinLocal(state.sciFi, state.settings.riskPercent);
      saveSciFiStorage(state.sciFi);

      apiPost('/api/trade/outcome', {
        symbol: t.symbol,
        isWin
      }).catch(() => {});
    }
  }

  function evaluatePriceAccuracyLocal(appPrice, brokerPrice) {
    const a = Number(appPrice);
    const b = Number(brokerPrice);
    if (!Number.isFinite(a) || a <= 0 || !Number.isFinite(b) || b <= 0) {
      return { appPrice: a || 0, brokerPrice: null, diffPercent: 0, isBlocked: false, warningMessage: null };
    }
    const diffPercent = (Math.abs(a - b) / b) * 100.0;
    const isBlocked = diffPercent > 0.1;
    return {
      appPrice: a,
      brokerPrice: b,
      diffPercent,
      isBlocked,
      warningMessage: isBlocked ? '⚠️ فرق السعر كبير! تحقق من المزامنة' : null
    };
  }

  function isGatekeeperBlockedSignal(sig) {
    if (!sig) return false;
    return Boolean(
      sig.isBlockedByGatekeepers ||
      sig.gatekeeperStatus === 'BLOCKED' ||
      (sig.safetyPassedCount ?? 0) <= 2
    );
  }

  function applySignalPayload(data, { isSilent = false, announceVoice = false, brokerRefOverride = null } = {}) {
    state.signal = data.signal;
    if (brokerRefOverride != null) {
      state.latestFeedBrokerRefPrice = brokerRefOverride;
    } else if ('brokerReferencePrice' in data) {
      state.latestFeedBrokerRefPrice = data.brokerReferencePrice ?? null;
    }
    if (Array.isArray(data.candles) && data.candles.length > 0) {
      state.candles = data.candles;
    }
    state.recommendedLotSize = data.recommendedLotSize ?? 0.01;
    state.darkPoolZones = data.darkPoolZones || [];
    state.oracleScenario = data.oracleScenario || null;
    state.royalDecree = data.royalDecree || null;
    if (data.multiDimPrediction) state.multiDimPrediction = data.multiDimPrediction;
    if (data.kineticMemoryMatch) state.kineticMemoryMatch = data.kineticMemoryMatch;
    if (data.smartMoneyPulse) state.smartMoneyPulse = data.smartMoneyPulse;
    if (data.kineticSnapshot) {
      const existing = state.sciFi.kineticPatterns || [];
      if (!existing.some((p) => p.id === data.kineticSnapshot.id)) {
        state.sciFi.kineticPatterns = [data.kineticSnapshot, ...existing].slice(0, 60);
        saveSciFiStorage(state.sciFi);
      }
    }
    state.errorMessage = null;

    if (data.sentiment) {
      const prevKey = state.lastSpokenSentimentKey;
      state.sentiment = data.sentiment;
      if (prevKey && prevKey !== data.sentiment.key && state.isSoundEnabled) {
        window.SamerEffects.speakArabic(data.sentiment.messageArabic);
      }
      state.lastSpokenSentimentKey = data.sentiment.key;
    }

    const priceGuard = actions.getPriceAccuracyCheck(data.signal);

    // 90%+ Glitch & Shake Shock Effect (suppressed when blocked by > 0.1% mismatch OR 8 Gatekeepers)
    const sig = data.signal;
    const gateBlocked = isGatekeeperBlockedSignal(sig);
    const signature = `${sig.instrument.symbol}_${sig.timeframe.shortLabel}_${sig.direction}_${sig.confidencePercent}`;
    if (!priceGuard.isBlocked && !gateBlocked && sig.confidencePercent >= 90 && sig.direction !== 'NEUTRAL') {
      if (!isSilent || signature !== state.lastShockSignature) {
        state.lastShockSignature = signature;
        window.SamerEffects.triggerShockEffect();
      }
    } else {
      state.lastShockSignature = '';
    }

    // Prophecy Log auto-append & evaluation (only log signals passing 8 Gatekeepers)
    let propChanged = false;
    state.sciFi.prophecies = (state.sciFi.prophecies || []).map((p) => {
      if (p.status !== 'PENDING' || p.symbol !== sig.instrument.symbol) return p;
      let st = 'PENDING';
      if (p.direction === 'BULLISH') {
        if (sig.currentPrice >= p.takeProfit) st = 'CORRECT';
        else if (sig.currentPrice <= p.stopLoss) st = 'MISSED';
      } else if (p.direction === 'BEARISH') {
        if (sig.currentPrice <= p.takeProfit) st = 'CORRECT';
        else if (sig.currentPrice >= p.stopLoss) st = 'MISSED';
      }
      if (st !== p.status) propChanged = true;
      return { ...p, status: st };
    });
    if (!gateBlocked && sig.direction !== 'NEUTRAL' && signature !== state._lastPropSig) {
      state._lastPropSig = signature;
      state.sciFi.prophecies.unshift({
        id: Date.now(),
        symbol: sig.instrument.symbol,
        timeframeLabel: sig.timeframe.shortLabel,
        direction: sig.direction,
        confidencePercent: sig.confidencePercent,
        entryPrice: sig.entryPrice,
        takeProfit: sig.takeProfit,
        stopLoss: sig.stopLoss,
        decimals: sig.instrument.decimals,
        timestampDisplay: new Date().toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' }),
        status: 'PENDING'
      });
      state.sciFi.prophecies = state.sciFi.prophecies.slice(0, 20);
      propChanged = true;
    }

    // All-Seeing Eye check
    let triggeredEye = false;
    state.sciFi.monitoredTrades = (state.sciFi.monitoredTrades || []).map((tr) => {
      if (tr.symbol !== sig.instrument.symbol) return tr;
      const slHit =
        tr.stopLoss != null &&
        ((tr.direction === 'BULLISH' && sig.currentPrice <= tr.stopLoss) ||
          (tr.direction === 'BEARISH' && sig.currentPrice >= tr.stopLoss));
      const revSig =
        (tr.direction === 'BULLISH' && sig.direction === 'BEARISH' && sig.confidencePercent >= 62) ||
        (tr.direction === 'BEARISH' && sig.direction === 'BULLISH' && sig.confidencePercent >= 62);
      const danger = slHit || revSig;
      if (!tr.isReversingAgainstUser && danger) triggeredEye = true;
      return {
        ...tr,
        isReversingAgainstUser: danger,
        alertReasonArabic: danger
          ? 'بيست رصد انعكاساً خطيراً ضد صفقتك المفتوحة!'
          : 'الصفقة تحت المراقبة — لا يوجد انعكاس خطر حالياً.'
      };
    });
    if (triggeredEye) {
      speakBeast('بيست ينبهك: السوق بدأ يقلب ضدك، اخرج الآن!');
      showToast('🚨 بيست ينبهك: السوق بدأ يقلب ضدك، اخرج الآن!');
    }
    if (propChanged || state.sciFi.monitoredTrades.length) {
      saveSciFiStorage(state.sciFi);
    }

    state.beastContext = {
      ...state.beastContext,
      lastSymbol: sig.instrument.symbol,
      lastTimeframe: sig.timeframe?.shortLabel || state.selectedTimeframe
    };

    if (announceVoice && state.isSoundEnabled) {
      if (state.pendingFollowUpTopic) {
        const topic = state.pendingFollowUpTopic;
        state.pendingFollowUpTopic = null;
        speakBeast(window.SamerEffects.buildBeastFollowUpReply(topic, sig));
      } else if (priceGuard.isBlocked) {
        speakBeast(priceGuard.warningMessage);
      } else {
        speakSignal(sig);
      }
    } else if (state.pendingFollowUpTopic) {
      const topic = state.pendingFollowUpTopic;
      state.pendingFollowUpTopic = null;
      speakBeast(window.SamerEffects.buildBeastFollowUpReply(topic, sig));
    }

    if (!priceGuard.isBlocked) {
      evaluateSimTradePrice(sig.currentPrice, sig.instrument);
    }
    refreshNews(true);
  }

  function speakBeast(text) {
    state.beastReplyBubble = text;
    if (state.isSoundEnabled) {
      window.SamerEffects.speakArabic(text);
    }
  }

  function speakSignal(sig) {
    if (!sig || !state.isSoundEnabled) return;
    if (isGatekeeperBlockedSignal(sig)) {
      speakBeast(
        `الفلاتر غير مكتملة حالياً، نجح ${sig.safetyPassedCount ?? 0} من 5 فقط، ويلزم 3 فلاتر على الأقل.`
      );
      return;
    }
    const actionSpeech =
      sig.direction === 'BULLISH' ? 'إشارة شراء' : sig.direction === 'BEARISH' ? 'إشارة بيع' : 'إشارة انتظار';
    const assetName = (sig.instrument.arabicName || sig.instrument.symbol).split('/')[0].trim();
    const tfName = sig.timeframe?.arabicLabel || sig.timeframe?.shortLabel || state.selectedTimeframe;
    const dec = sig.instrument?.decimals ?? 2;
    const entry = Number(sig.entryPrice).toFixed(dec);
    const sl = Number(sig.stopLoss).toFixed(dec);
    const tp = Number(sig.takeProfit).toFixed(dec);
    const riskPrefix =
      sig.gatekeeperStatus === 'MEDIUM_RISK' || sig.safetyPassedCount === 3
        ? 'تنبيه مخاطرة متوسطة. '
        : sig.gatekeeperStatus === 'WARNING' || sig.safetyPassedCount === 4
        ? 'تنبيه فلاتر: نجح 4 من 5. '
        : '';
    speakBeast(
      `${riskPrefix}تحليل ${assetName} على فريم ${tfName}: ${actionSpeech}، الثقة ${sig.confidencePercent} بالمئة. الدخول ${entry}، الوقف ${sl}، والهدف ${tp}.`
    );
  }

  async function fetchLiveSignal(bypassShield = false, isSilent = false, announceVoice = false) {
    if (!isSilent) {
      state.loadingSignal = true;
      state.errorMessage = null;
      renderCurrentView();
    }
    try {
      if (!bypassShield && state.newsState?.status === 'LOCKED_IMMINENT' && state.settings.newsShieldEnabled) {
        if (!isSilent) {
          state.loadingSignal = false;
          state.errorMessage = `درع الأخبار مُفعّل: يوجد خبر عالي التأثير خلال ±15 دقيقة على ${state.selectedSymbol}.`;
          renderCurrentView();
        }
        return;
      }

      const data = await apiPost('/api/signal/live', {
        symbol: state.selectedSymbol,
        timeframe: state.selectedTimeframe,
        provider: state.settings.dataProvider,
        twelveDataApiKey: state.settings.twelveDataApiKey,
        derivAppId: state.settings.derivAppId,
        derivApiToken: state.settings.derivApiToken,
        preferFreeLiveFeed: state.settings.preferFreeLiveFeed,
        targetRiskReward: state.settings.targetRiskReward,
        atrStopMultiplier: state.settings.atrStopMultiplier,
        accountBalanceUsd: state.settings.accountBalanceUsd,
        riskPercent: state.settings.riskPercent,
        storedPatterns: (state.sciFi.kineticPatterns || []).slice(0, 30)
      });
      state.loadingSignal = false;
      applySignalPayload(data, { isSilent, announceVoice });
      renderCurrentView();
    } catch (err) {
      if (!isSilent) {
        state.loadingSignal = false;
        state.errorMessage = err.message;
        renderCurrentView();
      }
    }
  }

  async function refreshNews(quiet = false) {
    try {
      const data = await apiPost('/api/news-impact', {
        symbol: state.selectedSymbol,
        shieldEnabled: state.settings.newsShieldEnabled,
        candles: state.candles,
        atr14: state.signal?.indicators?.atr14 ?? 0
      });
      state.newsState = data.newsState;
      if (!quiet || state.route === 'news_impact' || state.route === 'signal_engine') {
        renderCurrentView();
      }
    } catch (_) {}
  }

  async function loadCurrencyStrength() {
    try {
      const data = await apiGet('/api/currency-strength');
      state.currencyStrength = data.dashboard;
      if (state.route === 'currency_strength') renderCurrentView();
    } catch (err) {
      showToast(err.message);
    }
  }

  const WEB_ROUTE_LABELS = {
    signal_engine: 'المحلل ومحرك الإشارات',
    multi_agent_bot: 'بوت Deriv المتعدد',
    throne_room: 'قاعة العرش',
    live_chart: 'الشارت والمؤشرات',
    currency_strength: 'قوة العملات',
    news_impact: 'تأثير الأخبار',
    safety_filters: 'لوحة الفلاتر الخمسة',
    ai_command_center: 'مركز القيادة (بيست)',
    chat: 'الدردشة الذكية',
    scifi_hub: 'غرفة المستقبل',
    chart_analyzer: 'محلل الشارت',
    settings: 'الإعدادات',
    the_oracle: 'البصيرة (خريطة الاحتمالات)',
    whale_map_3d: 'خريطة الحيتان',
    market_heatmap: 'خريطة الحرارة',
    trading_floor: 'طابق التداول',
    prophecy_log: 'سجل النبوءات',
    the_vault: 'خزانة الأسرار',
    news_hunter: 'صياد الأخبار',
    the_dream: 'منظار الحلم',
    digital_twin: 'التوأم الرقمي',
    time_lock: 'قفل الحماية الزمني'
  };

  function getRouteLabelArabic(route) {
    return WEB_ROUTE_LABELS[route] || 'المحلل ومحرك الإشارات';
  }

  function recordBeastMemory(rawTranscript, commandNameArabic, { symbol = null, timeframe = null, route = null } = {}) {
    const entry = {
      rawTranscript: String(rawTranscript || commandNameArabic || ''),
      commandNameArabic,
      symbol,
      timeframe,
      route
    };
    state.beastContext = {
      ...state.beastContext,
      lastSymbol: symbol || state.beastContext.lastSymbol,
      lastTimeframe: timeframe || state.beastContext.lastTimeframe,
      recentCommands: [entry, ...(state.beastContext.recentCommands || [])].slice(0, 3),
      pendingOptionOne: null,
      pendingOptionTwo: null
    };
  }

  const actions = {
    navigate(route, { skipHistory = false } = {}) {
      const prevRoute = state.route;
      if (!skipHistory && prevRoute && prevRoute !== route) {
        state.routeHistory = [prevRoute, ...(state.routeHistory || []).filter((r) => r !== prevRoute)].slice(0, 12);
      }
      state.route = route;
      state.beastContext = {
        ...state.beastContext,
        currentRoute: route,
        currentScreenLabelArabic: getRouteLabelArabic(route),
        routeHistory: state.routeHistory
      };
      document.querySelectorAll('.nav-pill, .rail-btn').forEach((btn) => {
        btn.classList.toggle('active', btn.dataset.route === route);
      });
      document.querySelectorAll('.view-section').forEach((sec) => {
        sec.classList.toggle('active', sec.id === `view-${route}`);
      });

      if (route === 'market_heatmap' || route === 'whale_map_3d') {
        if (!state.sciFi.heatmapTiles.length) actions.refreshHeatmap();
      } else if (route === 'trading_floor') {
        if (!Object.keys(state.sciFi.floorFeeds).length) actions.refreshTradingFloor();
      } else if (route === 'news_hunter') {
        actions.scanNewsHunter();
      }

      if (route === 'throne_room') {
        state.airplaneKey += 1;
        window.SamerEffects.startMatrixRain();
        window.SamerEffects.stopAmbientHum();
      } else if (route === 'ai_command_center') {
        state.airplaneKey += 1;
        window.SamerEffects.startMatrixRain();
        if (state.isSoundEnabled) window.SamerEffects.startAmbientHum();
        speakBeast(window.SamerEffects.BEAST_GREETING_ARABIC);
        if (!state.signal) fetchLiveSignal(true, false, false);
      } else {
        window.SamerEffects.stopMatrixRain();
        window.SamerEffects.stopAmbientHum();
      }
      renderCurrentView();
    },
    goBackSpatial() {
      const target = (state.routeHistory || [])[0] || 'signal_engine';
      state.routeHistory = (state.routeHistory || []).slice(1);
      actions.navigate(target, { skipHistory: true });
      return target;
    },
    speakBeastText(text) {
      speakBeast(text);
    },
    analyzePairVoice(symbol, timeframe, announceVoice = true) {
      if (actions.isTimeLocked()) return;
      if (symbol) state.selectedSymbol = symbol;
      if (timeframe) state.selectedTimeframe = timeframe;
      state.inputMode = 'LIVE_MARKET';
      fetchLiveSignal(true, false, announceVoice);
    },
    activateBeastHandsFree() {
      state.beastHandsFreeArmed = true;
      window.SamerEffects.startBeastListening({
        onCommand: (cmd, raw) => {
          state.lastHeardTranscript = raw;
          actions.executeBeastCommand(cmd, raw);
        },
        onTranscript: (txt) => {
          state.lastHeardTranscript = txt;
          renderCurrentView();
        },
        onListeningChange: (listening) => {
          state.beastListening = listening;
          renderCurrentView();
        },
        onSpeakingChange: (speaking) => {
          state.beastSpeaking = speaking;
          renderCurrentView();
        },
        onVocalSentimentDetected: (sentiment) => {
          if (sentiment?.isStressed && sentiment.message) {
            state.beastSentimentWarning = sentiment.message;
            speakBeast(sentiment.message);
            showToast(`🪞 ${sentiment.message}`);
            renderCurrentView();
          }
        },
        getContext: () => state.beastContext,
        onError: (err) => {
          state.voiceError = err;
          renderCurrentView();
        }
      });
      updateGlobalBeastBar();
    },
    dismissSentimentWarning() {
      state.beastSentimentWarning = null;
      renderCurrentView();
    },
    async runTakeCareOfEverything() {
      if (state.autonomousBriefingRunning) return;
      state.autonomousBriefingRunning = true;
      recordBeastMemory('اهتم بكل شيء', 'مناورة الفحص الشامل والوكيل المستقل');
      speakBeast('بيست يتولى الأمر الآن: جاري فحص الفلاتر، الأخبار، البصيرة، عين الصقر، والوكيل المستقل.');
      try {
        actions.navigate('safety_filters');
        await fetchLiveSignal(true, true, false);
        await new Promise((r) => setTimeout(r, 650));
        actions.navigate('news_impact');
        await refreshNews(true);
        await new Promise((r) => setTimeout(r, 650));
        actions.navigate('the_oracle');
        await new Promise((r) => setTimeout(r, 650));
        state.eagleEyeEnabled = true;
        actions.navigate('live_chart');
        await new Promise((r) => setTimeout(r, 650));
        actions.navigate('multi_agent_bot');
        try {
          const autoData = await apiPost('/api/bot/autonomous', { enabled: true, forceDemoFirst: true });
          applyBotSnapshot(autoData);
        } catch (_) {}
        const sig = state.signal;
        const oracle = state.oracleScenario;
        const guard = state.bot.dailyLossGuard;
        const report = [
          'اكتمل الفحص الشامل بواسطة بيست:',
          sig ? `${sig.instrument.symbol}: ${sig.safetyPassedCount}/5 فلاتر` : 'تحليل مباشر جاهز',
          oracle ? `البصيرة ${oracle.dominantLabelArabic}` : '',
          guard?.isHalted ? 'الحساب محمي بحظر 5%' : 'تم تفعيل الوكيل المستقل على حساب DEMO لحمايتك.'
        ].filter(Boolean).join('، ');
        speakBeast(report);
        showToast('✅ بيست أكمل الفحص الشامل وفعّل الحماية المستقلة');
      } finally {
        state.autonomousBriefingRunning = false;
        renderCurrentView();
      }
    },
    toggleBeastHandsFree() {
      if (state.beastHandsFreeArmed || state.beastListening) {
        state.beastHandsFreeArmed = false;
        state.beastListening = false;
        window.SamerEffects.stopBeastListening();
        renderCurrentView();
      } else {
        actions.activateBeastHandsFree();
      }
    },
    executeBeastCommand(rawCmd, rawTranscript = '') {
      const cmd = typeof rawCmd === 'string' ? { type: rawCmd } : rawCmd;
      if (!cmd) return;
      if (cmd.type !== 'clarify_intent') {
        state.beastContext = {
          ...state.beastContext,
          pendingOptionOne: null,
          pendingOptionTwo: null
        };
      }
      const MAIN_WEB_ROUTES = [
        'signal_engine',
        'multi_agent_bot',
        'throne_room',
        'live_chart',
        'currency_strength',
        'news_impact',
        'safety_filters',
        'ai_command_center',
        'chat',
        'scifi_hub',
        'chart_analyzer',
        'settings'
      ];
      const navigateSpatial = (targetRoute, labelArabic, memoryTitle) => {
        recordBeastMemory(rawTranscript, memoryTitle, { route: targetRoute });
        if (state.route === targetRoute) {
          speakBeast(`أنت بالفعل في صفحة ${labelArabic}`);
          renderCurrentView();
        } else {
          speakBeast(`بيست تحت أمرك، جاري فتح ${labelArabic}`);
          actions.navigate(targetRoute);
        }
      };

      switch (cmd.type) {
        case 'go_main_page':
          recordBeastMemory(rawTranscript, 'العودة للصفحة الرئيسية', { route: 'signal_engine' });
          if (state.route === 'signal_engine') {
            speakBeast(`أنت بالفعل في الصفحة الرئيسية (${getRouteLabelArabic('signal_engine')})`);
            renderCurrentView();
          } else {
            speakBeast('بيست يعود بك الآن إلى الصفحة الرئيسية (المحلل)');
            actions.navigate('signal_engine');
          }
          break;
        case 'go_back': {
          const target = actions.goBackSpatial();
          const label = getRouteLabelArabic(target);
          recordBeastMemory(rawTranscript, `رجوع إلى ${label}`, { route: target });
          speakBeast(`بيست يرجعك إلى ${label}`);
          renderCurrentView();
          break;
        }
        case 'where_am_i': {
          const curLabel = getRouteLabelArabic(state.route);
          const tabIdx = MAIN_WEB_ROUTES.indexOf(state.route);
          const nextInfo =
            tabIdx >= 0
              ? `والصفحة التي بجانبها هي ${getRouteLabelArabic(MAIN_WEB_ROUTES[(tabIdx + 1) % MAIN_WEB_ROUTES.length])}.`
              : 'ويمكنك قول «الصفحة الرئيسية» للعودة للمحلل.';
          recordBeastMemory(rawTranscript, `معرفة الموقع: ${curLabel}`, { route: state.route });
          speakBeast(`أنت الآن في صفحة ${curLabel}. ${nextInfo}`);
          renderCurrentView();
          break;
        }
        case 'recall_memory': {
          const mem = state.beastContext.recentCommands || [];
          if (!mem.length) {
            speakBeast('ذاكرة بيست فارغة حالياً، لم تصدر أوامر سابقة في هذه الجلسة.');
          } else {
            const listTxt = mem.map((m, i) => `${i + 1}: ${m.commandNameArabic}`).join('، ');
            speakBeast(`آخر أوامرك المحفوظة في ذاكرة بيست: ${listTxt}.`);
          }
          renderCurrentView();
          break;
        }
        case 'open_oracle':
          navigateSpatial('the_oracle', 'البصيرة (خريطة الاحتمالات الثلاثية)', 'فتح البصيرة');
          break;
        case 'open_kinetic_memory': {
          const km = state.kineticMemoryMatch?.summaryMessageArabic;
          recordBeastMemory(rawTranscript, 'فحص الذاكرة الحركية', {
            symbol: state.beastContext.lastSymbol,
            route: 'signal_engine'
          });
          speakBeast(
            km ? `الذاكرة الحركية تقول: ${km}` : 'الذاكرة الحركية تراقب الأنماط التاريخية الآن على شاشة المحلل.'
          );
          if (state.route !== 'signal_engine' && state.route !== 'ai_command_center') {
            actions.navigate('signal_engine');
          } else {
            renderCurrentView();
          }
          break;
        }
        case 'open_holographic_desk':
          navigateSpatial('signal_engine', 'محرك الإشارات', 'فتح محرك الإشارات');
          break;
        case 'open_throne_room':
          navigateSpatial('throne_room', 'قاعة العرش', 'فتح قاعة العرش');
          break;
        case 'open_scifi_hub':
          navigateSpatial('scifi_hub', 'غرفة المستقبل', 'فتح غرفة المستقبل');
          break;
        case 'open_settings':
          navigateSpatial('settings', 'الإعدادات', 'فتح الإعدادات');
          break;
        case 'open_scanner':
          navigateSpatial('signal_engine', 'الماسح ومحرك الإشارات', 'فتح الماسح');
          break;
        case 'open_news':
          navigateSpatial('news_impact', 'تأثير الأخبار', 'فتح الأخبار');
          break;
        case 'open_strength':
          navigateSpatial('currency_strength', 'قوة العملات', 'فتح قوة العملات');
          break;
        case 'open_filters':
          navigateSpatial('safety_filters', 'لوحة الفلاتر الخمسة', 'فتح الفلاتر');
          break;
        case 'open_chart':
          navigateSpatial('live_chart', 'الشارت والمؤشرات', 'فتح الشارت');
          break;
        case 'open_chat':
          navigateSpatial('chat', 'الدردشة الذكية', 'فتح الدردشة');
          break;
        case 'open_multi_agent_bot':
          navigateSpatial('multi_agent_bot', 'بوت Deriv المتعدد', 'فتح بوت Deriv');
          break;
        case 'toggle_eagle_eye': {
          const next = cmd.enable != null ? Boolean(cmd.enable) : !state.eagleEyeEnabled;
          state.eagleEyeEnabled = next;
          recordBeastMemory(rawTranscript, next ? 'تفعيل عين الصقر' : 'إيقاف عين الصقر', {
            route: next ? 'live_chart' : state.route
          });
          if (next) {
            speakBeast('بيست تحت أمرك، تم تفعيل عين الصقر وفتح السيولة المخفية والشارت');
            if (state.route !== 'live_chart') actions.navigate('live_chart');
            else renderCurrentView();
          } else {
            speakBeast('بيست تحت أمرك، تم إطفاء عين الصقر');
            renderCurrentView();
          }
          break;
        }
        case 'go_to_page': {
          const idx = (cmd.pageNumber1Based || 1) - 1;
          if (idx >= 0 && idx < MAIN_WEB_ROUTES.length) {
            const targetRoute = MAIN_WEB_ROUTES[idx];
            const label = getRouteLabelArabic(targetRoute);
            recordBeastMemory(rawTranscript, `الانتقال إلى ${label}`, { route: targetRoute });
            speakBeast(`بيست تحت أمرك، الانتقال إلى الصفحة رقم ${cmd.pageNumber1Based}: ${label}`);
            actions.navigate(targetRoute);
          } else {
            speakBeast(`رقم الصفحة ${cmd.pageNumber1Based} غير متاح حالياً`);
          }
          break;
        }
        case 'next_page': {
          const curIdx = MAIN_WEB_ROUTES.indexOf(state.route);
          const nextIdx = curIdx >= 0 ? (curIdx + 1) % MAIN_WEB_ROUTES.length : 1;
          const targetRoute = MAIN_WEB_ROUTES[nextIdx];
          const label = getRouteLabelArabic(targetRoute);
          recordBeastMemory(rawTranscript, `الصفحة التالية: ${label}`, { route: targetRoute });
          speakBeast(`بيست تحت أمرك، تم الانتقال إلى الصفحة التالية: ${label}`);
          actions.navigate(targetRoute);
          break;
        }
        case 'previous_page': {
          const curIdx = MAIN_WEB_ROUTES.indexOf(state.route);
          const prevIdx = curIdx > 0 ? curIdx - 1 : MAIN_WEB_ROUTES.length - 1;
          const targetRoute = MAIN_WEB_ROUTES[prevIdx];
          const label = getRouteLabelArabic(targetRoute);
          recordBeastMemory(rawTranscript, `الصفحة السابقة: ${label}`, { route: targetRoute });
          speakBeast(`بيست تحت أمرك، تم الرجوع إلى الصفحة السابقة: ${label}`);
          actions.navigate(targetRoute);
          break;
        }
        case 'analyze_pair': {
          const targetSym = cmd.symbol || state.beastContext.lastSymbol || state.selectedSymbol;
          const targetTf = cmd.timeframe || state.beastContext.lastTimeframe || state.selectedTimeframe;
          recordBeastMemory(rawTranscript, `تحليل ${targetSym} (${targetTf})`, {
            symbol: targetSym,
            timeframe: targetTf
          });
          speakBeast(`بيست تحت أمرك، جاري تحليل ${targetSym} على فريم ${targetTf}`);
          actions.analyzePairVoice(targetSym, targetTf, true);
          renderCurrentView();
          break;
        }
        case 'follow_up': {
          const targetSym = cmd.symbolOverride || state.beastContext.lastSymbol || state.selectedSymbol;
          recordBeastMemory(rawTranscript, `سؤال متابعة عن ${targetSym}`, { symbol: targetSym });
          if (state.signal && state.signal.instrument?.symbol === targetSym) {
            speakBeast(window.SamerEffects.buildBeastFollowUpReply(cmd.topic, state.signal));
          } else {
            state.pendingFollowUpTopic = cmd.topic;
            speakBeast('ثانية واحدة، أحضر لك الإجابة على سؤالك...');
            actions.analyzePairVoice(
              targetSym,
              state.beastContext.lastTimeframe || state.selectedTimeframe,
              true
            );
          }
          renderCurrentView();
          break;
        }
        case 'clarify_intent': {
          const s = cmd.suggestion;
          if (s) {
            state.beastContext = {
              ...state.beastContext,
              pendingOptionOne: s.optionOneCommand,
              pendingOptionTwo: s.optionTwoCommand
            };
            speakBeast(s.promptArabic);
            renderCurrentView();
          }
          break;
        }
        case 'scroll_down':
          recordBeastMemory(rawTranscript, 'نزول للأسفل', { route: state.route });
          speakBeast('بيست تحت أمرك، تم النزول للأسفل');
          window.scrollBy({ top: 420, behavior: 'smooth' });
          renderCurrentView();
          break;
        case 'scroll_up':
          recordBeastMemory(rawTranscript, 'صعود للأعلى', { route: state.route });
          speakBeast('بيست تحت أمرك، تم الصعود للأعلى');
          window.scrollBy({ top: -420, behavior: 'smooth' });
          renderCurrentView();
          break;
        case 'explain_why':
          recordBeastMemory(rawTranscript, 'شرح سبب الإشارة', { symbol: state.beastContext.lastSymbol });
          if (state.signal && isGatekeeperBlockedSignal(state.signal)) {
            state.showDetailedWhy = false;
            speakBeast('الفلاتر غير مكتملة حالياً، بيست لا يشرح إشارة بأقل من 3 فلاتر');
          } else {
            state.showDetailedWhy = true;
            if (state.signal) {
              speakBeast(window.SamerScreensSecondary.buildBeastDetailedWhyExplanation(state.signal));
            } else {
              speakBeast('بيست ينتظر اكتمال التحليل الحالي لشرح السبب');
            }
          }
          renderCurrentView();
          break;
        case 'why_price_level': {
          const levelReply = window.SamerEffects.explainPriceLevelLocal(
            cmd.price,
            state.signal,
            state.darkPoolZones
          );
          recordBeastMemory(rawTranscript, `تفسير المستوى ${cmd.price}`, { symbol: state.beastContext.lastSymbol });
          speakBeast(levelReply);
          renderCurrentView();
          break;
        }
        case 'show_learning_lessons': {
          recordBeastMemory(rawTranscript, 'عرض دروس الخسائر', { route: 'multi_agent_bot' });
          const lessons = state.bot.lessons || [];
          const msg = lessons.length
            ? `آخر درس مستفاد من خسائرك: ${lessons[0].lessonArabic}`
            : 'سجل الخسائر نظيف حتى الآن، لا توجد أخطاء مسجلة.';
          speakBeast(msg);
          actions.navigate('multi_agent_bot');
          break;
        }
        case 'take_care_of_everything':
          actions.runTakeCareOfEverything();
          break;
        case 'simulate_trade':
          recordBeastMemory(rawTranscript, 'محاكاة صفقة', { symbol: state.beastContext.lastSymbol });
          if (state.signal && isGatekeeperBlockedSignal(state.signal)) {
            speakBeast('الفلاتر غير مكتملة، المحاكاة متوقفة مؤقتاً');
          } else if (state.signal) {
            actions.openSimulatedTrade();
            speakBeast('بيست فتح لك صفقة محاكاة افتراضية الآن');
          }
          break;
      }
    },
    toggleWhyExplanation() {
      state.showDetailedWhy = !state.showDetailedWhy;
      if (state.showDetailedWhy && state.signal) {
        speakBeast(window.SamerScreensSecondary.buildBeastDetailedWhyExplanation(state.signal));
      }
      renderCurrentView();
    },
    setInputMode(mode) {
      state.inputMode = mode;
      if (mode === 'LIVE_MARKET') fetchLiveSignal(false, false, false);
      else renderCurrentView();
    },
    toggleAutoStream() {
      state.autoStream = !state.autoStream;
      renderCurrentView();
    },
    setSearchQuery(q) {
      state.searchQuery = q;
      renderCurrentView();
    },
    setCategory(cat) {
      state.selectedCategory = cat;
      renderCurrentView();
    },
    selectInstrument(sym) {
      state.selectedSymbol = sym;
      state.beastContext = { ...state.beastContext, lastSymbol: sym };
      state.latestFeedBrokerRefPrice = null;
      const savedRef = state.brokerRefPrices[sym];
      const inst = state.catalog.instruments.find((i) => i.symbol === sym);
      state.mt5PriceInput = savedRef ? Number(savedRef).toFixed(inst?.decimals ?? 2) : '';
      if (state.inputMode === 'LIVE_MARKET') fetchLiveSignal(false, false, false);
      else renderCurrentView();
    },
    selectTimeframe(tf) {
      state.selectedTimeframe = tf;
      state.beastContext = { ...state.beastContext, lastTimeframe: tf };
      if (state.inputMode === 'LIVE_MARKET') fetchLiveSignal(false, false, false);
      else renderCurrentView();
    },
    updateManualInput(field, val) {
      state.manualInputs[field] = val;
    },
    isTimeLocked() {
      if (state.sciFi.lockedUntilMs > Date.now()) {
        const msg = '🔒 بيست يحميك: خذ استراحة، السوق لا يهرب';
        showToast(msg);
        speakBeast('بيست يحميك: خذ استراحة، السوق لا يهرب');
        return true;
      }
      return false;
    },
    async analyzeManual() {
      if (actions.isTimeLocked()) return;
      const p = Number(String(state.manualInputs.price || '').replace(',', '.'));
      if (!Number.isFinite(p) || p <= 0) {
        showToast('أدخل سعراً يدوياً صحيحاً أكبر من صفر.');
        return;
      }
      state.loadingSignal = true;
      renderCurrentView();
      try {
        const data = await apiPost('/api/signal/manual', {
          symbol: state.selectedSymbol,
          timeframe: state.selectedTimeframe,
          manualPrice: p,
          optionalHigh: state.manualInputs.high ? Number(state.manualInputs.high) : null,
          optionalLow: state.manualInputs.low ? Number(state.manualInputs.low) : null,
          baseCandles: state.candles,
          provider: state.settings.dataProvider,
          derivAppId: state.settings.derivAppId,
          derivApiToken: state.settings.derivApiToken,
          targetRiskReward: state.settings.targetRiskReward,
          atrStopMultiplier: state.settings.atrStopMultiplier,
          accountBalanceUsd: state.settings.accountBalanceUsd,
          riskPercent: state.settings.riskPercent,
          storedPatterns: (state.sciFi.kineticPatterns || []).slice(0, 30)
        });
        state.loadingSignal = false;
        applySignalPayload(data, { isSilent: false, announceVoice: false });
        renderCurrentView();
      } catch (err) {
        state.loadingSignal = false;
        state.errorMessage = err.message;
        renderCurrentView();
      }
    },
    generateSignal(bypass) {
      if (actions.isTimeLocked()) return;
      fetchLiveSignal(bypass, false, false);
    },
    generateInCommandCenter() {
      if (actions.isTimeLocked()) return;
      state.isThinking = true;
      state.thinkingStep = 1;
      renderCurrentView();
      let step = 1;
      const timer = setInterval(() => {
        step += 1;
        state.thinkingStep = step;
        if (step >= 5) {
          clearInterval(timer);
          state.isThinking = false;
        }
        if (state.route === 'ai_command_center') {
          window.SamerScreensSecondary.updateThinkingTerminal(
            document.getElementById('view-ai_command_center'),
            state
          );
        }
      }, 280);
      fetchLiveSignal(true, false, true);
    },
    speakCurrentSignal() {
      speakSignal(state.signal);
    },
    replayAirplane() {
      state.airplaneKey += 1;
      renderCurrentView();
    },
    getPriceAccuracyCheck(sig) {
      if (!sig) return { isBlocked: false, diffPercent: 0, appPrice: 0, brokerPrice: null, warningMessage: null };
      const typed = Number(String(state.mt5PriceInput || '').replace(',', '.'));
      const effectiveBroker =
        Number.isFinite(typed) && typed > 0
          ? typed
          : state.brokerRefPrices[sig.instrument.symbol] || state.latestFeedBrokerRefPrice || null;
      return evaluatePriceAccuracyLocal(sig.currentPrice, effectiveBroker);
    },
    setMt5PriceInput(val) {
      const wasBlocked = Boolean(document.querySelector('[data-price-mismatch-alert="true"]'));
      state.mt5PriceInput = val;
      const nowBlocked = Boolean(state.signal && actions.getPriceAccuracyCheck(state.signal).isBlocked);
      if (wasBlocked !== nowBlocked || nowBlocked) {
        renderCurrentView();
        const inp = document.querySelector('[data-mt5-input="true"]');
        if (inp) {
          inp.focus();
          const len = inp.value.length;
          try { inp.setSelectionRange(len, len); } catch (_) {}
        }
      }
    },
    async syncMt5() {
      const bp = Number(String(state.mt5PriceInput || '').replace(',', '.'));
      if (!Number.isFinite(bp) || bp <= 0 || !state.signal) {
        showToast('أدخل سعر MT5 صحيحاً للمزامنة.');
        return;
      }
      try {
        const sym = state.signal.instrument.symbol;
        const dec = state.signal.instrument.decimals ?? 2;
        state.brokerRefPrices[sym] = bp;
        state.latestFeedBrokerRefPrice = bp;
        state.mt5PriceInput = bp.toFixed(dec);
        const data = await apiPost('/api/signal/sync-mt5', {
          signal: state.signal,
          brokerPrice: bp,
          accountBalanceUsd: state.settings.accountBalanceUsd,
          riskPercent: state.settings.riskPercent
        });
        applySignalPayload(data, { isSilent: false, brokerRefOverride: bp });
        showToast('تمت مزامنة الدخول والهدف والوقف مع سعر MT5.');
        renderCurrentView();
      } catch (err) {
        showToast(err.message);
      }
    },
    async sendTelegram() {
      if (!state.signal) return;
      if (isGatekeeperBlockedSignal(state.signal)) {
        showToast('⏸️ الفلاتر غير مكتملة (يلزم 3/5 على الأقل)');
        return;
      }
      try {
        const data = await apiPost('/api/telegram/send', {
          botToken: state.settings.telegramBotToken,
          chatId: state.settings.telegramChatId,
          signal: state.signal,
          recommendedLotSize: state.recommendedLotSize
        });
        showToast(data.message);
      } catch (err) {
        showToast(err.message);
      }
    },
    openSimulatedTrade() {
      if (actions.isTimeLocked()) return;
      const sig = state.signal;
      if (!sig) return;
      if (isGatekeeperBlockedSignal(sig)) {
        showToast('⏸️ الفلاتر غير مكتملة (يلزم 3/5 على الأقل)');
        return;
      }
      const effDir =
        sig.direction === 'NEUTRAL'
          ? sig.takeProfit >= sig.entryPrice
            ? 'BULLISH'
            : 'BEARISH'
          : sig.direction;
      const entry = sig.currentPrice;
      const risk = Math.max(Math.abs(sig.entryPrice - sig.stopLoss), sig.instrument.pipSize * 4);
      const reward = Math.max(Math.abs(sig.takeProfit - sig.entryPrice), risk * 1.5);
      const sl = effDir === 'BULLISH' ? entry - risk : entry + risk;
      const tp = effDir === 'BULLISH' ? entry + reward : entry - reward;

      state.simulatedTrade = {
        id: Date.now(),
        symbol: sig.instrument.symbol,
        decimals: sig.instrument.decimals,
        direction: effDir,
        entryPrice: entry,
        currentPrice: entry,
        stopLoss: sl,
        takeProfit: tp,
        lotSize: Math.max(0.01, state.recommendedLotSize || 0.01),
        pnlUsd: 0.0,
        status: 'OPEN'
      };
      renderCurrentView();
    },
    async refreshSimulatedTradeTick() {
      const t = state.simulatedTrade;
      if (!t || t.status !== 'OPEN') return;
      if (t.symbol === state.selectedSymbol) {
        await fetchLiveSignal(true, true, false);
        return;
      }
      try {
        const data = await apiPost('/api/signal/live', {
          symbol: t.symbol,
          timeframe: state.selectedTimeframe,
          provider: state.settings.dataProvider,
          twelveDataApiKey: state.settings.twelveDataApiKey,
          derivAppId: state.settings.derivAppId,
          derivApiToken: state.settings.derivApiToken,
          preferFreeLiveFeed: state.settings.preferFreeLiveFeed,
          targetRiskReward: state.settings.targetRiskReward,
          atrStopMultiplier: state.settings.atrStopMultiplier,
          accountBalanceUsd: state.settings.accountBalanceUsd,
          riskPercent: state.settings.riskPercent
        });
        evaluateSimTradePrice(data.signal.currentPrice, data.signal.instrument);
        renderCurrentView();
      } catch (err) {
        showToast(err.message);
      }
    },
    closeSimulatedTrade() {
      state.simulatedTrade = null;
      renderCurrentView();
    },
    loadCurrencyStrength,
    refreshNews: () => refreshNews(false),
    analyzeUploadedChart(file) {
      state.chartAnalysis = { loading: true, error: null, report: null };
      renderCurrentView();
      const reader = new FileReader();
      reader.onload = async () => {
        try {
          const data = await apiPost('/api/chart/analyze', {
            imageBase64: reader.result,
            mimeType: file.type || 'image/jpeg'
          });
          state.chartAnalysis = { loading: false, error: null, report: data.report };
        } catch (err) {
          state.chartAnalysis = { loading: false, error: err.message, report: null };
        }
        renderCurrentView();
      };
      reader.readAsDataURL(file);
    },
    updateSetting(key, val) {
      state.settings[key] = val;
      if (key === 'dataProvider') {
        state.settings.preferFreeLiveFeed = val === 'FREE_LIVE';
        persistSettings(state.settings);
        renderCurrentView();
      } else if (key === 'preferFreeLiveFeed') {
        if (val === true) state.settings.dataProvider = 'FREE_LIVE';
        else if (state.settings.dataProvider === 'FREE_LIVE') state.settings.dataProvider = 'DERIV';
        persistSettings(state.settings);
        renderCurrentView();
      } else if (key === 'derivAccountMode') {
        persistSettings(state.settings);
        actions.syncBotSettingsToServer();
        renderCurrentView();
      } else if (key === 'externalTtsProvider' || key === 'voiceLocale' || key === 'externalTtsApiKey') {
        window.SamerEffects.configureVoice(state.settings);
        persistSettings(state.settings);
        if (key !== 'externalTtsApiKey') {
          renderCurrentView();
        }
      }
    },
    async syncBotSettingsToServer() {
      try {
        const data = await apiPost('/api/bot/settings', {
          accountMode: state.settings.derivAccountMode || 'DEMO',
          derivAppId: state.settings.derivAppId || '1089',
          derivApiToken: state.settings.derivApiToken || '',
          telegramBotToken: state.settings.telegramBotToken || '',
          telegramChatId: state.settings.telegramChatId || '',
          scalperStakeUsd: state.settings.scalperStakeUsd || 1.0,
          swingStakeUsd: state.settings.swingStakeUsd || 5.0,
          derivSymbol: state.settings.botDerivSymbol || 'R_100'
        });
        applyBotSnapshot(data);
      } catch (_) {}
    },
    saveAllSettings() {
      persistSettings(state.settings);
      window.SamerEffects.configureVoice(state.settings);
      actions.syncBotSettingsToServer();
      showToast('تم حفظ جميع الإعدادات في Chrome وبوت Deriv بنجاح.');
      fetchLiveSignal(false, false, false);
    },
    testBeastVoice() {
      persistSettings(state.settings);
      window.SamerEffects.configureVoice(state.settings);
      window.SamerEffects.speakArabic(
        'أهلاً بك يا بطل، بيست يتحدث معك الآن بصوت واضح وطبيعي وجاهز لتحليل السوق.'
      );
      renderCurrentView();
    },
    async saveAndTestProvider() {
      persistSettings(state.settings);
      actions.syncBotSettingsToServer();
      state.testProviderMsg = { ok: true, text: '⏳ جاري اختبار الاتصال بالمزود...' };
      renderCurrentView();
      try {
        const data = await apiPost('/api/settings/test-provider', {
          provider: state.settings.dataProvider,
          twelveDataApiKey: state.settings.twelveDataApiKey,
          derivAppId: state.settings.derivAppId,
          derivApiToken: state.settings.derivApiToken
        });
        state.testProviderMsg = { ok: true, text: data.message };
        fetchLiveSignal(false, false, false);
      } catch (err) {
        state.testProviderMsg = { ok: false, text: err.message };
      }
      renderCurrentView();
    },
    async testTelegram() {
      persistSettings(state.settings);
      try {
        const data = await apiPost('/api/telegram/test', {
          botToken: state.settings.telegramBotToken,
          chatId: state.settings.telegramChatId
        });
        state.testTelegramMsg = { ok: true, text: data.message };
      } catch (err) {
        state.testTelegramMsg = { ok: false, text: err.message };
      }
      renderCurrentView();
    },
    toggleEagleEye() {
      state.eagleEyeEnabled = !state.eagleEyeEnabled;
      renderCurrentView();
    },
    addMonitoredTrade({ symbol, direction, entryPrice, stopLoss }) {
      if (!entryPrice || entryPrice <= 0) return;
      state.sciFi.monitoredTrades.unshift({
        id: Date.now(),
        symbol,
        direction,
        entryPrice,
        stopLoss,
        isReversingAgainstUser: false,
        alertReasonArabic: 'قيد المراقبة اللحظية بواسطة بيست...'
      });
      saveSciFiStorage(state.sciFi);
      renderCurrentView();
    },
    removeMonitoredTrade(id) {
      state.sciFi.monitoredTrades = state.sciFi.monitoredTrades.filter((t) => t.id !== id);
      saveSciFiStorage(state.sciFi);
      renderCurrentView();
    },
    async refreshHeatmap() {
      try {
        const data = await apiPost('/api/scifi/heatmap', state.settings);
        state.sciFi.heatmapTiles = data.tiles || [];
        state.sciFi.isScannerWeekendClosed = Boolean(data.isWeekendClosed);
        state.sciFi.whaleNodes = data.whaleNodes || [];
        renderCurrentView();
      } catch (err) {
        showToast(err.message);
      }
    },
    async refreshTradingFloor() {
      try {
        const data = await apiPost('/api/scifi/trading-floor', state.settings);
        state.sciFi.floorFeeds = data.feeds || {};
        state.sciFi.floorNews = data.events || [];
        renderCurrentView();
      } catch (err) {
        showToast(err.message);
      }
    },
    async scanNewsHunter(customHeadline = '') {
      try {
        const data = await apiPost('/api/scifi/news-hunter', { customHeadline });
        state.sciFi.newsHunterAlert = data.alert;
        if (data.alert?.hasDanger && data.alert?.voiceWarningArabic) {
          speakBeast(data.alert.voiceWarningArabic);
          showToast(data.alert.voiceWarningArabic);
        }
        renderCurrentView();
      } catch (err) {
        showToast(err.message);
      }
    },
    async submitVaultPin(pin) {
      const clean = String(pin || '').trim();
      if (clean.length < 4) {
        state.sciFi.vaultError = 'يرجى إدخال رمز من 4 خانات على الأقل.';
        renderCurrentView();
        return;
      }
      const hashed = await sha256Hex(clean);
      if (!state.sciFi.hasVaultPin) {
        state.sciFi.vaultPinHash = hashed;
        state.sciFi.hasVaultPin = true;
        state.sciFi.vaultUnlocked = true;
        state.sciFi.vaultError = '';
        saveSciFiStorage(state.sciFi);
      } else if (hashed === state.sciFi.vaultPinHash) {
        state.sciFi.vaultUnlocked = true;
        state.sciFi.vaultError = '';
      } else {
        state.sciFi.vaultError = 'الرمز السري غير صحيح.';
      }
      renderCurrentView();
    },
    lockVault() {
      state.sciFi.vaultUnlocked = false;
      renderCurrentView();
    },
    addVaultEntry({ title, symbol, profitUsd, note }) {
      state.sciFi.vaultEntries.unshift({
        id: Date.now(),
        title: title || 'صفقة رابحة محفوظة',
        symbol: symbol || state.selectedSymbol,
        profitUsd: Number(profitUsd || 0),
        note: note || '',
        savedDateLabel: new Date().toLocaleDateString('ar-EG')
      });
      saveSciFiStorage(state.sciFi);
      showToast('تم الحفظ في خزانة الأسرار.');
      renderCurrentView();
    },
    saveProphecyToVault(p) {
      actions.addVaultEntry({
        title: `نبوءة ${p.symbol}`,
        symbol: p.symbol,
        profitUsd: 0,
        note: `ثقة ${p.confidencePercent}% على ${p.timeframeLabel}`
      });
    },
    deleteVaultEntry(id) {
      state.sciFi.vaultEntries = state.sciFi.vaultEntries.filter((v) => v.id !== id);
      saveSciFiStorage(state.sciFi);
      renderCurrentView();
    },
    updateDreamParam(key, val) {
      state.sciFi.dreamParams[key] = val;
      state.sciFi.dreamProjection = computeDreamLocal(state.sciFi.dreamParams);
      renderCurrentView();
    },
    updateChatDraft(val) {
      state.chatDraft = val;
    },
    speakChatReply(text) {
      if (state.isSoundEnabled) {
        window.SamerEffects.speakArabic(text);
      }
    },
    clearChatHistory() {
      state.chatMessages = buildInitialChatWelcome();
      saveChatStorage(state.chatMessages);
      renderCurrentView();
    },
    dictateChatMessage() {
      if (state.chatDictating) {
        window.SamerEffects.stopSingleArabicUtterance();
        state.chatDictating = false;
        state.chatVoiceStatus = '';
        renderCurrentView();
        return;
      }
      window.SamerEffects.recognizeSingleArabicUtterance({
        onStateChange: (listening) => {
          state.chatDictating = listening;
          if (listening) {
            state.chatVoiceStatus = '🎙️ استمع الآن... انطق مثل: حلل الذهب 15 دقيقة';
          }
          if (state.route === 'chat') renderCurrentView();
        },
        onPartial: (txt) => {
          state.chatDraft = txt;
          const inp = document.querySelector('#view-chat .chat-composer .input-field');
          if (inp) inp.value = txt;
        },
        onResult: (spokenText) => {
          state.chatVoiceStatus = '';
          actions.sendChatMessage(spokenText);
        },
        onError: (err) => {
          state.chatVoiceStatus = err;
          if (state.route === 'chat') renderCurrentView();
        }
      });
    },
    async sendChatMessage(rawText) {
      const clean = String(rawText || '').trim();
      if (!clean || state.chatAnalyzing) return;
      const nowTime = new Date().toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' });
      const userMsg = {
        id: Date.now(),
        isUser: true,
        text: clean,
        timestampDisplay: nowTime
      };
      state.chatMessages = [...state.chatMessages, userMsg].slice(-MAX_CHAT_HISTORY);
      saveChatStorage(state.chatMessages);
      state.chatDraft = '';
      state.chatVoiceStatus = '';

      const intent = window.SamerScreensSecondary.parseInternalChatQuery(
        clean,
        state.selectedSymbol,
        state.selectedTimeframe || '15m'
      );

      if (intent.type === 'SHOW_HELP') {
        const welcome = buildInitialChatWelcome()[0];
        state.chatMessages = [...state.chatMessages, welcome].slice(-MAX_CHAT_HISTORY);
        saveChatStorage(state.chatMessages);
        renderCurrentView();
        return;
      }

      if (intent.type === 'WHY_PRICE_LEVEL') {
        const txt = window.SamerEffects.explainPriceLevelLocal(intent.price, state.signal, state.darkPoolZones);
        state.chatMessages = [
          ...state.chatMessages,
          { id: Date.now() + 1, isUser: false, text: txt, timestampDisplay: nowTime }
        ].slice(-MAX_CHAT_HISTORY);
        saveChatStorage(state.chatMessages);
        renderCurrentView();
        return;
      }

      if (intent.type === 'SHOW_LESSONS') {
        const lessons = state.bot.lessons || [];
        const txt = lessons.length
          ? `🎓 دروس بيست من الصفقات الخاسرة:\n${lessons.slice(0, 5).map((l, i) => `${i + 1}. (${l.symbol}) ${l.lessonArabic}`).join('\n')}`
          : '🎓 لا توجد دروس خسائر مسجلة حالياً — سجل تداولك نظيف.';
        state.chatMessages = [
          ...state.chatMessages,
          { id: Date.now() + 1, isUser: false, text: txt, timestampDisplay: nowTime }
        ].slice(-MAX_CHAT_HISTORY);
        saveChatStorage(state.chatMessages);
        renderCurrentView();
        return;
      }

      if (intent.type === 'EXPLAIN_WHY') {
        const txt = state.signal
          ? window.SamerScreensSecondary.buildBeastDetailedWhyExplanation(state.signal)
          : 'يرجى توليد إشارة أولاً لأشرح لك سبب التوصية بالتفصيل.';
        state.chatMessages = [
          ...state.chatMessages,
          { id: Date.now() + 1, isUser: false, text: txt, timestampDisplay: nowTime }
        ].slice(-MAX_CHAT_HISTORY);
        saveChatStorage(state.chatMessages);
        renderCurrentView();
        return;
      }

      if (intent.type === 'UNRECOGNIZED') {
        state.chatMessages = [
          ...state.chatMessages,
          {
            id: Date.now() + 1,
            isUser: false,
            text: intent.message,
            timestampDisplay: nowTime
          }
        ].slice(-MAX_CHAT_HISTORY);
        saveChatStorage(state.chatMessages);
        renderCurrentView();
        return;
      }

      state.chatAnalyzing = true;
      renderCurrentView();
      try {
        const data = await apiPost('/api/signal/live', {
          symbol: intent.symbol,
          timeframe: intent.timeframe,
          provider: state.settings.dataProvider,
          twelveDataApiKey: state.settings.twelveDataApiKey,
          derivAppId: state.settings.derivAppId,
          derivApiToken: state.settings.derivApiToken,
          preferFreeLiveFeed: state.settings.preferFreeLiveFeed,
          targetRiskReward: state.settings.targetRiskReward,
          atrStopMultiplier: state.settings.atrStopMultiplier,
          accountBalanceUsd: state.settings.accountBalanceUsd,
          riskPercent: state.settings.riskPercent,
          storedPatterns: (state.sciFi.kineticPatterns || []).slice(0, 30)
        });
        state.selectedSymbol = intent.symbol;
        state.selectedTimeframe = intent.timeframe;
        applySignalPayload(data, { isSilent: true, announceVoice: false });

        const replyTime = new Date().toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' });
        const replyMsg = window.SamerScreensSecondary.formatChatSignalReply(data.signal, replyTime);
        state.chatMessages = [...state.chatMessages, replyMsg].slice(-MAX_CHAT_HISTORY);
        saveChatStorage(state.chatMessages);
      } catch (err) {
        const errTime = new Date().toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' });
        state.chatMessages = [
          ...state.chatMessages,
          {
            id: Date.now() + 2,
            isUser: false,
            text: `تعذر تحليل ${intent.symbol} حالياً: ${err.message}`,
            timestampDisplay: errTime
          }
        ].slice(-MAX_CHAT_HISTORY);
        saveChatStorage(state.chatMessages);
      } finally {
        state.chatAnalyzing = false;
        renderCurrentView();
      }
    },
    setBotTradeFilter(f) {
      state.bot.tradeLogFilter = f;
      renderCurrentView();
    },
    async toggleBotDemoLive(isLive) {
      state.settings.derivAccountMode = isLive ? 'LIVE' : 'DEMO';
      persistSettings(state.settings);
      await actions.syncBotSettingsToServer();
      state.bot.accountInfo = null;
      state.bot.accountMessage = isLive ? 'تم التبديل إلى الوضع الحقيقي (LIVE)' : 'تم التبديل إلى الوضع التجريبي (DEMO)';
      renderCurrentView();
    },
    async selectBotSymbol(derivSymbol) {
      state.settings.botDerivSymbol = derivSymbol;
      persistSettings(state.settings);
      await actions.syncBotSettingsToServer();
      renderCurrentView();
    },
    async verifyBotAccount() {
      state.bot.accountMessage = '⏳ جاري التحقق من حساب Deriv...';
      renderCurrentView();
      try {
        const data = await apiPost('/api/bot/verify', {
          derivAppId: state.settings.derivAppId,
          derivApiToken: state.settings.derivApiToken
        });
        applyBotSnapshot(data);
        const info = data.accountInfo;
        if (info) {
          state.bot.accountMessage = `متصل: ${info.loginId} (${info.isVirtual ? 'DEMO' : 'LIVE'}) • الرصيد: ${Number(info.balance).toFixed(2)} ${info.currency}`;
        }
      } catch (err) {
        state.bot.accountInfo = null;
        state.bot.accountMessage = err.message;
      }
      renderCurrentView();
    },
    async startBotAgent(target) {
      try {
        await actions.syncBotSettingsToServer();
        const data = await apiPost('/api/bot/start', { agent: target });
        applyBotSnapshot(data);
        showToast(target === 'BOTH' ? 'تم تشغيل الوكيلين (5m و 15m) معاً.' : `تم تشغيل ${target}.`);
      } catch (err) {
        showToast(err.message);
      }
      renderCurrentView();
    },
    async stopBotAgent(target) {
      try {
        const data = await apiPost('/api/bot/stop', { agent: target });
        applyBotSnapshot(data);
        showToast(target === 'BOTH' ? 'تم إيقاف الوكيلين.' : `تم إيقاف ${target}.`);
      } catch (err) {
        showToast(err.message);
      }
      renderCurrentView();
    },
    async scanBotAgentOnce(agent) {
      try {
        await actions.syncBotSettingsToServer();
        const data = await apiPost('/api/bot/scan-once', { agent });
        applyBotSnapshot(data);
      } catch (err) {
        showToast(err.message);
      }
      renderCurrentView();
    },
    async clearBotTrades() {
      try {
        const data = await apiPost('/api/bot/trades/clear', {});
        applyBotSnapshot(data);
        showToast('تم مسح سجل الصفقات من قاعدة البيانات.');
      } catch (err) {
        showToast(err.message);
      }
      renderCurrentView();
    },
    async toggleAutonomousMode(enabled) {
      try {
        await actions.syncBotSettingsToServer();
        const data = await apiPost('/api/bot/autonomous', { enabled: Boolean(enabled), forceDemoFirst: true });
        applyBotSnapshot(data);
        showToast(enabled ? 'تم تفعيل الوكيل المستقل 24/7 على حساب DEMO.' : 'تم إيقاف الوكيل المستقل.');
      } catch (err) {
        showToast(err.message);
      }
      renderCurrentView();
    },
    async unlockDailyLossGuard() {
      try {
        const data = await apiPost('/api/bot/autonomous/unlock', {});
        applyBotSnapshot(data);
        showToast('تم فك قفل الحماية اليومي يدوياً.');
      } catch (err) {
        showToast(err.message);
      }
      renderCurrentView();
    },
    async clearBotLessons() {
      try {
        const data = await apiPost('/api/bot/lessons/clear', {});
        applyBotSnapshot(data);
        showToast('تم مسح سجل دروس الخسائر.');
      } catch (err) {
        showToast(err.message);
      }
      renderCurrentView();
    }
  };

  function applyBotSnapshot(data) {
    if (!data) return;
    if (data.settings) state.bot.settings = data.settings;
    if (Array.isArray(data.symbols)) state.bot.symbols = data.symbols;
    if (data.accountInfo !== undefined) state.bot.accountInfo = data.accountInfo;
    if (data.autonomousModeEnabled !== undefined) state.bot.autonomousModeEnabled = Boolean(data.autonomousModeEnabled);
    if (data.dailyLossGuard) state.bot.dailyLossGuard = data.dailyLossGuard;
    if (data.winStreakScaling) state.bot.winStreakScaling = data.winStreakScaling;
    if (Array.isArray(data.lessons)) state.bot.lessons = data.lessons;
    if (data.agents) state.bot.agents = data.agents;
    if (data.stats) state.bot.stats = data.stats;
    if (Array.isArray(data.trades)) state.bot.trades = data.trades;
  }

  async function refreshBotState() {
    try {
      const data = await apiGet('/api/bot/state');
      applyBotSnapshot(data);
      if (state.route === 'multi_agent_bot') renderCurrentView();
    } catch (_) {}
  }

  function updateTimeLockBanner() {
    const banner = document.getElementById('global-timelock-banner');
    if (!banner) return;
    const rem = state.sciFi.lockedUntilMs - Date.now();
    if (rem > 0) {
      banner.classList.remove('hidden');
      const sec = Math.floor(rem / 1000);
      const h = String(Math.floor(sec / 3600)).padStart(2, '0');
      const m = String(Math.floor((sec % 3600) / 60)).padStart(2, '0');
      const s = String(sec % 60).padStart(2, '0');
      banner.textContent = `🔒 بيست يحميك: خذ استراحة، السوق لا يهرب (${h}:${m}:${s})`;
      banner.onclick = () => actions.navigate('time_lock');
    } else {
      if (state.sciFi.lockedUntilMs > 0) {
        state.sciFi.lockedUntilMs = 0;
        state.sciFi.consecutiveLosses = 0;
        saveSciFiStorage(state.sciFi);
      }
      banner.classList.add('hidden');
    }
  }

  function updateGlobalBeastBar() {
    const bar = document.getElementById('global-beast-bar');
    if (!bar) return;
    if (state.route === 'ai_command_center') {
      bar.classList.add('hidden');
      return;
    }
    bar.classList.remove('hidden', 'listening', 'speaking');
    if (state.beastSpeaking) bar.classList.add('speaking');
    else if (state.beastListening) bar.classList.add('listening');

    bar.replaceChildren();
    const statusBtn = document.createElement('button');
    statusBtn.className = 'global-beast-status-btn';
    statusBtn.onclick = () => actions.toggleBeastHandsFree();

    const routeLbl = getRouteLabelArabic(state.route);
    const memCount = (state.beastContext.recentCommands || []).length;
    const left = document.createElement('div');
    const titleDiv = document.createElement('div');
    titleDiv.style.fontWeight = '800';
    titleDiv.style.fontSize = '13px';
    titleDiv.style.color = state.beastSpeaking ? '#FFC145' : state.beastListening ? '#22F5A8' : '#FFD166';
    titleDiv.textContent = state.beastSpeaking
      ? '🔇 بيست يتحدث الآن (حماية من الصدى 2ث)'
      : state.beastListening
      ? `🎙️ بيست متصل باستمرار • ${routeLbl}`
      : `🧠 فعّل بيست بدون كبس • ${routeLbl}`;
    const subDiv = document.createElement('div');
    subDiv.className = 'muted';
    subDiv.textContent = state.beastSentimentWarning
      ? `🪞 ${state.beastSentimentWarning}`
      : state.lastHeardTranscript
      ? `آخر أمر: «${state.lastHeardTranscript}»${memCount ? ` • الذاكرة ${memCount}/3` : ''}`
      : `الذاكرة (${memCount}/3) • قل: «اهتم بكل شيء» أو «لماذا 3800؟» أو «دروس الخسائر»`;
    if (state.beastSentimentWarning) subDiv.style.color = '#FFD166';
    left.append(titleDiv, subDiv);
    statusBtn.appendChild(left);
    bar.appendChild(statusBtn);

    const acts = document.createElement('div');
    acts.className = 'global-beast-actions';
    const autoBtn = document.createElement('button');
    autoBtn.className = 'btn-outline';
    autoBtn.textContent = state.autonomousBriefingRunning ? '⏳ ينفذ...' : '🧠 تولّ الأمر';
    autoBtn.onclick = () => actions.runTakeCareOfEverything();
    acts.appendChild(autoBtn);
    if (state.route !== 'the_oracle') {
      const oraBtn = document.createElement('button');
      oraBtn.className = 'btn-outline';
      oraBtn.textContent = '🔮 البصيرة';
      oraBtn.onclick = () => actions.navigate('the_oracle');
      acts.appendChild(oraBtn);
    }
    if (state.route !== 'signal_engine') {
      const homeBtn = document.createElement('button');
      homeBtn.className = 'btn-outline';
      homeBtn.textContent = '🏠 الرئيسية';
      homeBtn.onclick = () => actions.navigate('signal_engine');
      acts.appendChild(homeBtn);
    }
    bar.appendChild(acts);
  }

  function renderCurrentView() {
    updateTopSentimentBar();
    updateGlobalBeastBar();
    updateTimeLockBanner();
    window.SamerCharts.clearRadarLoops();
    const target = document.getElementById(`view-${state.route}`);
    if (!target) return;

    switch (state.route) {
      case 'throne_room':
        window.SamerScreensSciFi.renderThroneRoom(target, state, actions);
        break;
      case 'signal_engine':
        window.SamerScreensPrimary.renderSignalEngine(target, state, actions);
        break;
      case 'multi_agent_bot':
        window.SamerScreensBot.renderMultiAgentBot(target, state, actions);
        break;
      case 'live_chart':
        window.SamerScreensPrimary.renderLiveChart(target, state, actions);
        break;
      case 'currency_strength':
        window.SamerScreensPrimary.renderCurrencyStrength(target, state, actions);
        break;
      case 'news_impact':
        window.SamerScreensPrimary.renderNewsImpact(target, state, actions);
        break;
      case 'safety_filters':
        window.SamerScreensSecondary.renderSafetyFilters(target, state, actions);
        break;
      case 'ai_command_center':
        window.SamerScreensSecondary.renderAiCommandCenter(target, state, actions);
        break;
      case 'chat':
        window.SamerScreensSecondary.renderChatPage(target, state, actions);
        break;
      case 'chart_analyzer':
        window.SamerScreensSecondary.renderChartAnalyzer(target, state, actions);
        break;
      case 'settings':
        window.SamerScreensSecondary.renderSettings(target, state, actions);
        break;
      case 'scifi_hub':
        window.SamerScreensSciFi.renderSciFiHub(target, state, actions);
        break;
      case 'whale_map_3d':
        window.SamerScreensSciFi.renderWhaleMap3D(target, state, actions);
        break;
      case 'market_heatmap':
        window.SamerScreensSciFi.renderMarketHeatmap(target, state, actions);
        break;
      case 'trading_floor':
        window.SamerScreensSciFi.renderTradingFloor(target, state, actions);
        break;
      case 'prophecy_log':
        window.SamerScreensSciFi.renderProphecyLog(target, state, actions);
        break;
      case 'the_vault':
        window.SamerScreensSciFi.renderVault(target, state, actions);
        break;
      case 'news_hunter':
        window.SamerScreensSciFi.renderNewsHunter(target, state, actions);
        break;
      case 'the_dream':
        window.SamerScreensSciFi.renderDream(target, state, actions);
        break;
      case 'digital_twin':
        window.SamerScreensSciFi.renderDigitalTwin(target, state, actions);
        break;
      case 'the_oracle':
        window.SamerScreensSciFi.renderOracle(target, state, actions);
        break;
      case 'time_lock':
        window.SamerScreensSciFi.renderTimeLock(target, state, actions);
        break;
    }
  }

  function startCountdownAndPolling() {
    setInterval(() => {
      const tf = state.catalog.timeframes.find((t) => t.shortLabel === state.selectedTimeframe);
      const tfSec = Math.max(60, tf?.seconds || 3600);
      const nowSec = Math.floor(Date.now() / 1000);
      const rem = Math.max(1, tfSec - (nowSec % tfSec));
      const h = Math.floor(rem / 3600);
      const m = Math.floor((rem % 3600) / 60);
      const s = rem % 60;
      state.candleCountdown =
        h >= 24
          ? `${Math.floor(h / 24)}d ${String(h % 24).padStart(2, '0')}:${String(m).padStart(2, '0')}`
          : `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
      const badge = document.querySelector('#view-signal_engine .badge.teal.num');
      if (badge && badge.textContent.includes('إغلاق الشمعة')) {
        badge.textContent = `⏱ إغلاق الشمعة: ${state.candleCountdown}`;
      }
      updateTimeLockBanner();
      const tlEl = document.getElementById('timelock-countdown-val');
      if (tlEl) {
        const tlRem = Math.max(0, state.sciFi.lockedUntilMs - Date.now());
        if (tlRem > 0) {
          const tSec = Math.floor(tlRem / 1000);
          const th = String(Math.floor(tSec / 3600)).padStart(2, '0');
          const tm = String(Math.floor((tSec % 3600) / 60)).padStart(2, '0');
          const ts = String(tSec % 60).padStart(2, '0');
          tlEl.textContent = `${th}:${tm}:${ts}`;
        } else {
          renderCurrentView();
        }
      }
    }, 1000);

    setInterval(() => {
      if (state.autoStream && state.inputMode === 'LIVE_MARKET' && state.signal) {
        fetchLiveSignal(false, true, false);
      }
    }, 12000);

    setInterval(() => {
      if (state.route === 'multi_agent_bot' || state.bot.agents?.scalper?.isRunning || state.bot.agents?.swing?.isRunning) {
        refreshBotState();
      }
    }, 4000);
  }

  async function init() {
    document.querySelectorAll('.nav-pill, .rail-btn').forEach((btn) => {
      btn.addEventListener('click', () => actions.navigate(btn.dataset.route));
    });

    document.getElementById('sound-toggle-btn')?.addEventListener('click', () => {
      state.isSoundEnabled = !state.isSoundEnabled;
      window.SamerEffects.setMuted(!state.isSoundEnabled);
      if (state.isSoundEnabled && state.route === 'ai_command_center') {
        window.SamerEffects.startAmbientHum();
      } else {
        window.SamerEffects.stopAmbientHum();
      }
      updateTopSentimentBar();
    });

    document.getElementById('view-ai_command_center')?.addEventListener('pointerdown', () => {
      if (state.route === 'ai_command_center') {
        actions.activateBeastHandsFree();
      }
    });

    try {
      const cat = await apiGet('/api/catalog');
      state.catalog = {
        instruments: cat.instruments || [],
        timeframes: cat.timeframes || [],
        categories: cat.categories || []
      };
    } catch (_) {}

    window.SamerEffects.configureVoice(state.settings);
    if (state.route === 'throne_room') {
      window.SamerEffects.startMatrixRain();
    }
    renderCurrentView();
    startCountdownAndPolling();
    actions.syncBotSettingsToServer();
    await fetchLiveSignal(false, false, false);
    loadCurrencyStrength();
  }

  document.addEventListener('DOMContentLoaded', init);
})();
