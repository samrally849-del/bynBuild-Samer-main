'use strict';

window.SamerEffects = (function () {
  let muted = false;
  let audioCtx = null;
  let humMasterGain = null;
  let humOscillators = [];
  let humActive = false;

  let matrixRafId = null;
  let matrixCanvas = null;

  let voiceConfig = {
    externalTtsProvider: 'AUTO',
    externalTtsApiKey: '',
    voiceLocale: 'ar-SA'
  };
  let activeExternalAudio = null;
  let lastTtsError = '';

  const POST_SPEECH_COOLDOWN_MS = 2000;
  const ECHO_MEMORY_WINDOW_MS = 20000;
  let isAppSpeaking = false;
  let micPausedForSpeech = false;
  let micCooldownUntilMs = 0;
  let resumeMicTimer = null;
  let speechWatchdogTimer = null;
  let recentSpokenList = [];
  let activeBeastCallbacks = null;
  let bootRecognizerFn = null;

  function cleanArabicSpeechText(raw) {
    if (!raw) return '';
    return String(raw)
      .replace(/XAU\/USD/g, 'الذهب')
      .replace(/XAG\/USD/g, 'الفضة')
      .replace(/EUR\/USD/g, 'اليورو دولار')
      .replace(/GBP\/USD/g, 'الباوند دولار')
      .replace(/USD\/JPY/g, 'الدولار ين')
      .replace(/BTC\/USD/g, 'البيتكوين')
      .replace(/ETH\/USD/g, 'الإيثيريوم')
      .replace(/US30/g, 'الداو جونز')
      .replace(/NAS100/g, 'الناسداك')
      .replace(/\bBUY\b/g, 'شراء')
      .replace(/\bSELL\b/g, 'بيع')
      .replace(/[•—|:]/g, '، ')
      .replace(/[\u{1F300}-\u{1FAFF}\u{2600}-\u{27BF}\uFE0F\u200D]/gu, '')
      .replace(/\s+/g, ' ')
      .replace(/(،\s*){2,}/g, '، ')
      .trim();
  }

  function isNeuralVoiceName(name) {
    const n = String(name || '').toLowerCase();
    return (
      n.includes('neural') ||
      n.includes('natural') ||
      n.includes('wavenet') ||
      n.includes('online') ||
      n.includes('studio') ||
      n.includes('google') ||
      n.includes('microsoft')
    );
  }

  function scoreWebArabicVoice(voice, preferredLocale = 'ar-SA') {
    const lang = String(voice?.lang || '').toLowerCase();
    if (!lang.startsWith('ar')) return -Infinity;
    const pref = String(preferredLocale || 'ar-SA').toLowerCase();
    const name = String(voice?.name || '').toLowerCase();
    let score = 100;
    if (lang === pref) score += 140;
    else if (lang === 'ar-sa' || lang === 'ar-eg') score += 90;
    else score += 50;

    if (name.includes('neural') || name.includes('natural')) score += 240;
    else if (name.includes('wavenet') || name.includes('online') || name.includes('studio')) score += 190;
    else if (name.includes('google') || name.includes('microsoft')) score += 120;

    if (voice?.localService === false) score += 25;
    if (name.includes('espeak') || name.includes('robot')) score -= 200;
    return score;
  }

  function selectBestWebArabicVoice(voices, preferredLocale = 'ar-SA') {
    const list = Array.isArray(voices) ? voices : [];
    const arabic = list.filter((v) => String(v?.lang || '').toLowerCase().startsWith('ar'));
    if (!arabic.length) return null;
    return arabic
      .slice()
      .sort((a, b) => scoreWebArabicVoice(b, preferredLocale) - scoreWebArabicVoice(a, preferredLocale))[0];
  }

  function stopAllSpeech() {
    if (speechWatchdogTimer) {
      clearTimeout(speechWatchdogTimer);
      speechWatchdogTimer = null;
    }
    if (activeExternalAudio) {
      try {
        activeExternalAudio.onended = null;
        activeExternalAudio.onerror = null;
        activeExternalAudio.pause();
        activeExternalAudio.currentTime = 0;
      } catch (_) {}
      activeExternalAudio = null;
    }
    if ('speechSynthesis' in window) {
      try { window.speechSynthesis.cancel(); } catch (_) {}
    }
    if (isAppSpeaking) {
      endAppSpeech();
    }
  }

  function setMuted(isMuted) {
    muted = Boolean(isMuted);
    if (muted) {
      stopAllSpeech();
      if (humMasterGain && audioCtx) {
        humMasterGain.gain.setTargetAtTime(0, audioCtx.currentTime, 0.08);
      }
    } else if (humActive && humMasterGain && audioCtx) {
      humMasterGain.gain.setTargetAtTime(0.035, audioCtx.currentTime, 0.15);
    }
  }

  function isMuted() {
    return muted;
  }

  function configureVoice(opts = {}) {
    voiceConfig = {
      externalTtsProvider: String(opts.externalTtsProvider || 'AUTO').toUpperCase(),
      externalTtsApiKey: String(opts.externalTtsApiKey || '').trim(),
      voiceLocale: opts.voiceLocale === 'ar-EG' ? 'ar-EG' : 'ar-SA'
    };
    lastTtsError = '';
  }

  function getVoiceStatus() {
    const key = voiceConfig.externalTtsApiKey;
    if (key) {
      const resolved =
        voiceConfig.externalTtsProvider === 'GOOGLE_CLOUD' ||
        (voiceConfig.externalTtsProvider === 'AUTO' && key.startsWith('AIza'))
          ? 'Google Cloud WaveNet'
          : 'ElevenLabs Multilingual v2';
      return {
        engineLabel: `${resolved} (${voiceConfig.voiceLocale})`,
        voiceName: resolved === 'ElevenLabs Multilingual v2' ? 'Daniel Multilingual v2' : 'ar-XA-Wavenet-B',
        isNeural: true,
        isExternal: true,
        rate: 0.9,
        pitch: 1.0,
        locale: voiceConfig.voiceLocale,
        lastError: lastTtsError
      };
    }

    const voices =
      'speechSynthesis' in window && window.speechSynthesis.getVoices
        ? window.speechSynthesis.getVoices()
        : [];
    const best = selectBestWebArabicVoice(voices, voiceConfig.voiceLocale);
    const neural = best ? isNeuralVoiceName(best.name) : false;
    return {
      engineLabel: neural
        ? `صوت المتصفح العصبي/الطبيعي (${voiceConfig.voiceLocale})`
        : `صوت المتصفح العربي (${voiceConfig.voiceLocale})`,
      voiceName: best ? `${best.name} (${best.lang})` : `افتراضي (${voiceConfig.voiceLocale})`,
      isNeural: neural,
      isExternal: false,
      rate: 0.9,
      pitch: 1.0,
      locale: voiceConfig.voiceLocale,
      lastError: lastTtsError
    };
  }

  function isLikelyEchoTranscript(transcript, nowMs = Date.now()) {
    const heardNorm = normalizeArabicVoice(transcript);
    if (!heardNorm || heardNorm.length < 4) return false;
    const heardWords = heardNorm.split(' ').filter((w) => w.length >= 2);
    if (!heardWords.length) return false;

    for (const entry of recentSpokenList) {
      if (nowMs - entry.at > ECHO_MEMORY_WINDOW_MS) continue;
      const spokenNorm = entry.norm;
      if (!spokenNorm) continue;
      if (spokenNorm.includes(heardNorm) || heardNorm.includes(spokenNorm)) {
        return true;
      }
      const spokenSet = new Set(spokenNorm.split(' '));
      const overlap = heardWords.filter((w) => spokenSet.has(w)).length;
      if (heardWords.length >= 2 && overlap / heardWords.length >= 0.65) {
        return true;
      }
    }
    return false;
  }

  function beginAppSpeech(cleanedText) {
    if (resumeMicTimer) {
      if (typeof clearTimeout === 'function') clearTimeout(resumeMicTimer);
      resumeMicTimer = null;
    }
    if (speechWatchdogTimer) {
      if (typeof clearTimeout === 'function') clearTimeout(speechWatchdogTimer);
      speechWatchdogTimer = null;
    }
    const norm = normalizeArabicVoice(cleanedText);
    const now = Date.now();
    if (norm) {
      recentSpokenList.push({ norm, at: now });
      if (recentSpokenList.length > 12) recentSpokenList.shift();
    }
    isAppSpeaking = true;

    // Immediately mute/close continuous microphone & chat dictation while speaking
    if (keepBeastListening) {
      micPausedForSpeech = true;
      if (recognition) {
        try {
          recognition.onend = null;
          if (typeof recognition.abort === 'function') recognition.abort();
          else recognition.stop();
        } catch (_) {}
        recognition = null;
      }
      activeBeastCallbacks?.onListeningChange?.(false);
    }
    if (singleRecognition) {
      try { singleRecognition.abort(); } catch (_) {}
      singleRecognition = null;
    }
    activeBeastCallbacks?.onSpeakingChange?.(true);

    if (typeof setTimeout === 'function') {
      const watchdogMs = Math.max(8000, Math.min(45000, cleanedText.length * 115));
      speechWatchdogTimer = setTimeout(() => {
        endAppSpeech();
      }, watchdogMs);
      speechWatchdogTimer.unref?.();
    }
  }

  function endAppSpeech() {
    if (speechWatchdogTimer) {
      if (typeof clearTimeout === 'function') clearTimeout(speechWatchdogTimer);
      speechWatchdogTimer = null;
    }
    if (!isAppSpeaking) return;
    isAppSpeaking = false;
    micCooldownUntilMs = Date.now() + POST_SPEECH_COOLDOWN_MS;
    activeBeastCallbacks?.onSpeakingChange?.(false);

    if (keepBeastListening && micPausedForSpeech) {
      if (resumeMicTimer && typeof clearTimeout === 'function') clearTimeout(resumeMicTimer);
      if (typeof setTimeout === 'function') {
        resumeMicTimer = setTimeout(() => {
          resumeMicTimer = null;
          micPausedForSpeech = false;
          if (keepBeastListening && !isAppSpeaking && typeof bootRecognizerFn === 'function') {
            bootRecognizerFn();
          }
        }, POST_SPEECH_COOLDOWN_MS);
        resumeMicTimer.unref?.();
      } else {
        resumeMicTimer = null;
        micPausedForSpeech = false;
      }
    }
  }

  function speakViaWebSpeech(cleanedText) {
    if (muted || !cleanedText || !('speechSynthesis' in window)) {
      endAppSpeech();
      return;
    }
    try {
      window.speechSynthesis.cancel();
      const utter = new SpeechSynthesisUtterance(cleanedText);
      const voices = window.speechSynthesis.getVoices ? window.speechSynthesis.getVoices() : [];
      const bestVoice = selectBestWebArabicVoice(voices, voiceConfig.voiceLocale);
      utter.lang = bestVoice?.lang || voiceConfig.voiceLocale || 'ar-SA';
      utter.rate = 0.9;
      utter.pitch = 1.0;
      if (bestVoice) utter.voice = bestVoice;
      utter.onstart = () => {
        isAppSpeaking = true;
      };
      utter.onend = () => {
        endAppSpeech();
      };
      utter.onerror = () => {
        endAppSpeech();
      };
      window.speechSynthesis.speak(utter);
    } catch (_) {
      endAppSpeech();
    }
  }

  async function speakArabic(text) {
    if (muted || !text) return;
    const cleaned = cleanArabicSpeechText(text);
    if (!cleaned) return;

    stopAllSpeech();
    beginAppSpeech(cleaned);

    const apiKey = voiceConfig.externalTtsApiKey;
    if (apiKey) {
      try {
        const resp = await fetch('/api/tts/speak', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            text: cleaned,
            provider: voiceConfig.externalTtsProvider,
            apiKey,
            locale: voiceConfig.voiceLocale
          })
        });
        const data = await resp.json().catch(() => ({}));
        if (!resp.ok || !data.ok || !data.audioBase64) {
          throw new Error(data.error || `HTTP ${resp.status}`);
        }
        if (muted) {
          endAppSpeech();
          return;
        }
        lastTtsError = '';
        const audio = new Audio(`data:${data.mimeType || 'audio/mpeg'};base64,${data.audioBase64}`);
        if (
          voiceConfig.externalTtsProvider === 'ELEVENLABS' ||
          (voiceConfig.externalTtsProvider === 'AUTO' && !apiKey.startsWith('AIza'))
        ) {
          audio.playbackRate = 0.9;
        }
        audio.onended = () => {
          if (activeExternalAudio === audio) activeExternalAudio = null;
          endAppSpeech();
        };
        audio.onerror = () => {
          if (activeExternalAudio === audio) activeExternalAudio = null;
          endAppSpeech();
        };
        activeExternalAudio = audio;
        await audio.play();
        return;
      } catch (err) {
        lastTtsError = err?.message || 'تعذر استخدام الصوت الخارجي';
      }
    }

    speakViaWebSpeech(cleaned);
  }

  if (typeof window !== 'undefined' && 'speechSynthesis' in window && window.speechSynthesis) {
    try {
      window.speechSynthesis.getVoices?.();
      window.speechSynthesis.addEventListener?.('voiceschanged', () => {
        window.speechSynthesis.getVoices?.();
      });
    } catch (_) {}
  }

  function ensureAudioContext() {
    const Ctx = window.AudioContext || window.webkitAudioContext;
    if (!Ctx) return null;
    if (!audioCtx) {
      audioCtx = new Ctx();
    }
    if (audioCtx.state === 'suspended') {
      audioCtx.resume().catch(() => {});
    }
    return audioCtx;
  }

  function startAmbientHum() {
    if (humActive) return;
    const ctx = ensureAudioContext();
    if (!ctx) return;
    try {
      humActive = true;
      humMasterGain = ctx.createGain();
      const filter = ctx.createBiquadFilter();
      filter.type = 'lowpass';
      filter.frequency.value = 210;

      humMasterGain.gain.setValueAtTime(muted ? 0 : 0.035, ctx.currentTime);
      filter.connect(humMasterGain);
      humMasterGain.connect(ctx.destination);

      humOscillators = [64, 96, 128].map((freq, idx) => {
        const osc = ctx.createOscillator();
        const oscGain = ctx.createGain();
        osc.type = idx === 0 ? 'sine' : 'triangle';
        osc.frequency.value = freq;
        oscGain.gain.value = idx === 0 ? 0.65 : idx === 1 ? 0.25 : 0.1;
        osc.connect(oscGain);
        oscGain.connect(filter);
        osc.start();
        return osc;
      });
    } catch (_) {
      humActive = false;
    }
  }

  function stopAmbientHum() {
    humActive = false;
    humOscillators.forEach((osc) => {
      try { osc.stop(); osc.disconnect(); } catch (_) {}
    });
    humOscillators = [];
    if (humMasterGain) {
      try { humMasterGain.disconnect(); } catch (_) {}
      humMasterGain = null;
    }
  }

  function triggerShockEffect() {
    const wrapper = document.getElementById('shock-wrapper');
    const overlay = document.getElementById('glitch-overlay');
    if (!wrapper || !overlay) return;
    wrapper.classList.remove('shaking');
    overlay.classList.add('hidden');
    void wrapper.offsetWidth; // restart CSS animation cleanly
    wrapper.classList.add('shaking');
    overlay.classList.remove('hidden');
    setTimeout(() => {
      wrapper.classList.remove('shaking');
      overlay.classList.add('hidden');
    }, 1020);
  }

  function startMatrixRain() {
    if (matrixRafId) return;
    if (!matrixCanvas) {
      matrixCanvas = document.createElement('canvas');
      matrixCanvas.id = 'matrix-rain-canvas';
    }
    const wrapper = document.getElementById('shock-wrapper');
    if (wrapper && !wrapper.style.zIndex) wrapper.style.zIndex = '1';
    if (!matrixCanvas.parentNode) {
      document.body.prepend(matrixCanvas);
    }

    const drops = Array.from({ length: 24 }, (_, idx) => ({
      xFrac: (idx + 0.5) / 24,
      y: ((idx * 47) % 500),
      speed: 1.6 + ((idx * 13) % 7) * 0.35
    }));

    function frame() {
      if (!document.getElementById('view-ai_command_center')?.classList.contains('active')) {
        stopMatrixRain();
        return;
      }
      const dpr = window.devicePixelRatio || 1;
      const w = window.innerWidth;
      const h = window.innerHeight;
      if (matrixCanvas.width !== Math.floor(w * dpr) || matrixCanvas.height !== Math.floor(h * dpr)) {
        matrixCanvas.width = Math.floor(w * dpr);
        matrixCanvas.height = Math.floor(h * dpr);
      }
      const ctx = matrixCanvas.getContext('2d');
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      ctx.clearRect(0, 0, w, h);

      const glyphs = '01アイウエオカキクケコ∑∆Ω';
      ctx.font = 'bold 13px monospace';

      for (const drop of drops) {
        const x = drop.xFrac * w;
        drop.y = (drop.y + drop.speed) % (h + 180);
        for (let step = 0; step < 10; step++) {
          const gy = drop.y - step * 16;
          if (gy < -16 || gy > h) continue;
          const fade = Math.max(0, 1 - step / 10);
          ctx.fillStyle = step === 0 ? 'rgba(255,255,255,0.24)' : `rgba(34,245,168,${(0.16 * fade).toFixed(3)})`;
          const ch = glyphs[(Math.floor(drop.y / 14) + step) % glyphs.length];
          ctx.fillText(ch, x, gy);
        }
      }
      matrixRafId = requestAnimationFrame(frame);
    }
    matrixRafId = requestAnimationFrame(frame);
  }

  function stopMatrixRain() {
    if (matrixRafId) {
      cancelAnimationFrame(matrixRafId);
      matrixRafId = null;
    }
    if (matrixCanvas && matrixCanvas.parentNode) {
      matrixCanvas.parentNode.removeChild(matrixCanvas);
    }
  }

  const BEAST_GREETING_ARABIC = 'أهلاً بك! أنا بيست، مساعدك الذكي. كيف أقدر أساعدك اليوم؟';
  const STARK_DESK_GREETING_ARABIC = 'مكتب ستارك الهولوغرافي جاهز. تحدث معي الآن لطلب تحليل أي زوج وفريم، مثل: اعطيني تحليل الذهب 15 دقيقة.';
  const SENTIMENT_MIRROR_CALM_ARABIC = 'يبدو عليك التوتر، خذ نفساً عميقاً. السوق لن يهرب.';
  const SENTIMENT_MIRROR_CALM_ENGLISH = 'You sound nervous, take a deep breath. The market is not running away.';

  let recognition = null;
  let keepBeastListening = false;
  let lastCommandTime = 0;
  let lastExecutedNormTranscript = '';
  let utteranceExecuted = false;
  let utteranceRmsSamples = [];
  let micStream = null;
  let micRmsTimer = null;

  function analyzeVocalStressSamples(rmsSamples = [], transcript = '') {
    if (!Array.isArray(rmsSamples) || rmsSamples.length < 4) {
      return {
        isStressed: false,
        stressScore: 15,
        meanRmsDb: 0,
        peakRmsDb: 0,
        varianceRms: 0,
        guidanceArabic: '',
        guidanceEnglish: '',
        message: ''
      };
    }
    const nums = rmsSamples.map(Number).filter(Number.isFinite);
    if (nums.length < 4) {
      return {
        isStressed: false,
        stressScore: 15,
        meanRmsDb: 0,
        peakRmsDb: 0,
        varianceRms: 0,
        guidanceArabic: '',
        guidanceEnglish: '',
        message: ''
      };
    }
    const mean = nums.reduce((s, v) => s + v, 0) / nums.length;
    const peak = Math.max(...nums);
    const variance = nums.reduce((s, v) => s + (v - mean) * (v - mean), 0) / nums.length;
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
    const hasArabic = /[\u0600-\u06FF]/.test(transcript || '');
    const hasLatin = /[a-zA-Z]/.test(transcript || '');
    const guidanceArabic = isStressed ? SENTIMENT_MIRROR_CALM_ARABIC : '';
    const guidanceEnglish = isStressed ? SENTIMENT_MIRROR_CALM_ENGLISH : '';
    const message = !isStressed ? '' : (!hasArabic && hasLatin ? guidanceEnglish : guidanceArabic);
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

  function startMicRmsMonitor() {
    stopMicRmsMonitor();
    if (typeof navigator === 'undefined' || !navigator.mediaDevices?.getUserMedia) return;
    navigator.mediaDevices
      .getUserMedia({ audio: true })
      .then((stream) => {
        if (!keepBeastListening || isAppSpeaking) {
          stream.getTracks().forEach((t) => t.stop());
          return;
        }
        micStream = stream;
        const ctx = ensureAudioContext();
        if (!ctx) return;
        const src = ctx.createMediaStreamSource(stream);
        const analyser = ctx.createAnalyser();
        analyser.fftSize = 256;
        src.connect(analyser);
        const buf = new Uint8Array(analyser.frequencyBinCount);
        micRmsTimer = setInterval(() => {
          if (!keepBeastListening || isAppSpeaking) return;
          analyser.getByteTimeDomainData(buf);
          let sumSq = 0;
          for (let i = 0; i < buf.length; i++) {
            const norm = (buf[i] - 128) / 128;
            sumSq += norm * norm;
          }
          const rms = Math.sqrt(sumSq / buf.length);
          const pseudoDb = Math.max(0, Math.min(12, rms * 35));
          utteranceRmsSamples.push(pseudoDb);
          if (utteranceRmsSamples.length > 36) utteranceRmsSamples.shift();
        }, 120);
      })
      .catch(() => {});
  }

  function stopMicRmsMonitor() {
    if (micRmsTimer) {
      clearInterval(micRmsTimer);
      micRmsTimer = null;
    }
    if (micStream) {
      try {
        micStream.getTracks().forEach((t) => t.stop());
      } catch (_) {}
      micStream = null;
    }
  }

  function parsePriceWhyQuery(rawText) {
    const norm = normalizeArabicVoice(rawText);
    const asksReason =
      norm.includes('why') ||
      norm.includes('explain') ||
      norm.includes('reason') ||
      norm.includes('what is') ||
      norm.includes('لماذا') ||
      norm.includes('ليش') ||
      norm.includes('ليه') ||
      norm.includes('سبب') ||
      norm.includes('مستوي') ||
      norm.includes('عند');
    if (!asksReason) return null;
    const m = norm.match(/\b(\d+(?:[.,]\d+)?)\b/);
    if (!m) return null;
    const parsed = Number(m[1].replace(',', '.'));
    return Number.isFinite(parsed) && parsed > 0 ? parsed : null;
  }

  function explainPriceLevelLocal(queryPrice, signal, darkPoolZones = []) {
    if (!signal) {
      return `المستوى ${queryPrice} يمثل منطقة سيكولوجية وسعرية مهمة؛ انتظر اكتمال التحليل الحي لربطه بالسيولة والمقاومات.`;
    }
    const d = signal.instrument?.decimals ?? 2;
    const fmt = (v) => Number(v).toFixed(d);
    const ind = signal.indicators || {};
    const pivots = ind.pivots || {};
    const atr = ind.atr14 || signal.currentPrice * 0.002;
    const tol = Math.max(atr * 0.75, signal.currentPrice * 0.0025);
    const reasons = [];

    if (Array.isArray(darkPoolZones) && darkPoolZones.length > 0) {
      const zone = darkPoolZones
        .slice()
        .sort((a, b) => Math.abs(a.centerPrice - queryPrice) - Math.abs(b.centerPrice - queryPrice))[0];
      if (
        zone &&
        ((queryPrice >= zone.priceLow && queryPrice <= zone.priceHigh) ||
          Math.abs(zone.centerPrice - queryPrice) <= tol * 1.5)
      ) {
        const zName = zone.isBullishSupport
          ? 'منطقة سيولة مؤسسية داعمة (Dark Pool Support)'
          : 'منطقة سيولة مؤسسية مقاومة (Dark Pool Liquidity Zone)';
        reasons.push(`يتطابق مع ${zName} بين ${fmt(zone.priceLow)} و ${fmt(zone.priceHigh)}`);
      }
    }

    const candidates = [
      ['مقاومة ثانية R2', pivots.r2],
      ['مقاومة أولى R1', pivots.r1],
      ['نقطة الارتكاز Pivot', pivots.pivot],
      ['دعم أول S1', pivots.s1],
      ['دعم ثانٍ S2', pivots.s2],
      ['سعر الدخول المقترح', signal.entryPrice],
      ['الهدف المستهدف TP', signal.takeProfit],
      ['وقف الخسارة SL', signal.stopLoss],
      ['متوسط EMA 50 (15m)', ind.ema50M15],
      ['متوسط EMA 20', ind.ema20]
    ].filter(([, val]) => Number.isFinite(Number(val)));

    candidates
      .map(([name, val]) => ({ name, val: Number(val), diff: Math.abs(Number(val) - queryPrice) }))
      .filter((item) => item.diff <= tol * 2.0)
      .sort((a, b) => a.diff - b.diff)
      .slice(0, 2)
      .forEach((m) => reasons.push(`قريب جداً من ${m.name} (${fmt(m.val)})`));

    const structuralRole =
      queryPrice > signal.currentPrice * 1.0005
        ? `يمثل مستوى مقاومة وتصريف سيولة محتمل أعلى السعر الحالي (${fmt(signal.currentPrice)})`
        : queryPrice < signal.currentPrice * 0.9995
        ? `يمثل مستوى دعم وتجميع سيولة مؤسسية أسفل السعر الحالي (${fmt(signal.currentPrice)})`
        : 'يمثل منطقة تمركز السعر الحالي ونقطة التوازن الفوري';

    const nearest = candidates
      .map(([name, val]) => ({ name, val: Number(val), diff: Math.abs(Number(val) - queryPrice) }))
      .sort((a, b) => a.diff - b.diff)[0];

    const detail =
      reasons.length > 0
        ? reasons.join('، و')
        : nearest
        ? `أقرب مستوى فني مسجل له هو ${nearest.name} عند ${fmt(nearest.val)}`
        : `مبني على توازن العرض والطلب حسب ATR (${fmt(atr)})`;

    return `سبب أهمية المستوى ${fmt(queryPrice)} على ${signal.instrument?.symbol || ''}: ${structuralRole}، كما أنه ${detail}.`;
  }

  function normalizeArabicVoice(raw) {
    return String(raw || '')
      .trim()
      .toLowerCase()
      .replace(/[٠-٩]/g, (d) => String('٠١٢٣٤٥٦٧٨٩'.indexOf(d)))
      .replace(/[أإآ]/g, 'ا')
      .replace(/ى/g, 'ي')
      .replace(/ة/g, 'ه')
      .replace(/[\u064B-\u065F\u0670]/g, '')
      .replace(/[؟?!.,،;:"'()[\]]/g, ' ')
      .replace(/\s+/g, ' ')
      .trim();
  }

  function parseVoiceTimeframe(norm) {
    if (/\b45\b|45\s*(د|m|min)|خمسه واربعين/.test(norm)) return '45m';
    if (/\b30\b|30\s*(د|m|min)|نصف ساعه|نص ساعه|ثلاثين دقيقه/.test(norm)) return '30m';
    if (/\b15\b|15\s*(د|m|min)|ربع ساعه|خمستاشر/.test(norm)) return '15m';
    if (/\b5\b|5\s*(د|m|min)|خمس دق|خمس دقايق|five min/.test(norm)) return '5m';
    if (/\b1\s*(د|دقيقه|m|min)\b|فريم دقيقه|دقيقه واحده|\bدقيقه\b|one minute/.test(norm)) return '1m';
    if (/\b8\s*(ساعات|ساعه|h|hr|hour)\b|ثمان ساعات|8h/.test(norm)) return '8h';
    if (/\b4\s*(ساعات|ساعه|h|hr|hour)\b|اربع ساعات|4h|four hour/.test(norm)) return '4h';
    if (/\b2\s*(ساعات|ساعه|h|hr|hour)\b|ساعتين|2h|two hour/.test(norm)) return '2h';
    if (/\b1\s*(ساعه|h|hr|hour)\b|فريم ساعه|ساعه واحده|\bالساعه\b|\bساعه\b|1h|one hour/.test(norm)) return '1h';
    if (/يومي|يوم واحد|1d|daily/.test(norm)) return '1d';
    if (/اسبوعي|اسبوع|1w|weekly/.test(norm)) return '1w';
    if (/شهري|شهر|monthly/.test(norm)) return '1M';
    return null;
  }

  function parseVoicePairSymbol(norm) {
    const hasEuro = norm.includes('يورو') || /\beur\b|euro/.test(norm);
    const hasPound =
      norm.includes('باوند') ||
      norm.includes('جنيه') ||
      norm.includes('استرليني') ||
      /\bgbp\b|pound/.test(norm);
    const hasJpy = /\bالين\b|\bين\b|\bjpy\b|\byen\b/.test(norm);
    const hasAud = norm.includes('استرالي') || /\baud\b/.test(norm);
    const hasChf = norm.includes('فرنك') || /\bchf\b/.test(norm);
    const hasCad = norm.includes('كندي') || /\bcad\b/.test(norm);
    const hasNzd = norm.includes('نيوزيلندي') || /\bnzd\b/.test(norm);

    if (hasEuro && hasJpy) return 'EUR/JPY';
    if (hasPound && hasJpy) return 'GBP/JPY';
    if (hasEuro && hasPound) return 'EUR/GBP';
    if (hasAud && hasJpy) return 'AUD/JPY';
    if (hasChf && hasJpy) return 'CHF/JPY';
    if (hasEuro && hasAud) return 'EUR/AUD';
    if (hasEuro && hasChf) return 'EUR/CHF';
    if (hasPound && hasAud) return 'GBP/AUD';
    if (hasPound && hasCad) return 'GBP/CAD';
    if (hasNzd && hasJpy) return 'NZD/JPY';
    if (hasCad && hasJpy) return 'CAD/JPY';

    if (norm.includes('ذهب') || /\bxau\b|\bgold\b/.test(norm)) return 'XAU/USD';
    if (norm.includes('فضه') || /\bxag\b|\bsilver\b/.test(norm)) return 'XAG/USD';
    if (norm.includes('بلاتين') || /\bxpt\b|platinum/.test(norm)) return 'XPT/USD';
    if (hasEuro) return 'EUR/USD';
    if (hasPound) return 'GBP/USD';
    if (hasJpy) return 'USD/JPY';
    if (hasChf) return 'USD/CHF';
    if (hasCad) return 'USD/CAD';
    if (hasAud) return 'AUD/USD';
    if (hasNzd) return 'NZD/USD';

    if (norm.includes('بيتكوين') || norm.includes('بتكوين') || /\bbtc\b|bitcoin/.test(norm)) return 'BTC/USD';
    if (norm.includes('ايثيريوم') || norm.includes('ايثريوم') || /\beth\b|ethereum/.test(norm)) return 'ETH/USD';
    if (norm.includes('بينانس') || /\bbnb\b/.test(norm)) return 'BNB/USD';
    if (norm.includes('سولانا') || /\bsol\b|solana/.test(norm)) return 'SOL/USD';
    if (norm.includes('ريبل') || /\bxrp\b|ripple/.test(norm)) return 'XRP/USD';
    if (norm.includes('دوج') || /\bdoge\b|dogecoin/.test(norm)) return 'DOGE/USD';
    if (norm.includes('كاردانو') || /\bada\b|cardano/.test(norm)) return 'ADA/USD';

    if (norm.includes('داو') || norm.includes('us30') || /\bdow\b|dow jones/.test(norm)) return 'US30';
    if (norm.includes('ناسداك') || norm.includes('nas100') || norm.includes('nasdaq')) return 'NAS100';
    if (norm.includes('ستاندرد') || /\bspx\b|sp500/.test(norm)) return 'SPX500';
    return null;
  }

  function parsePageNumberIntent(norm) {
    const hasPageNoun =
      norm.includes('page') ||
      norm.includes('tab') ||
      norm.includes('screen') ||
      norm.includes('صفحه') ||
      norm.includes('تبويب') ||
      norm.includes('شاشه');
    if (!hasPageNoun) return null;

    const numMatch = norm.match(/\b(\d+)\b/);
    if (numMatch) {
      const n = Number(numMatch[1]);
      if (n >= 1 && n <= 20) return n;
    }
    if (norm.includes('first') || norm.includes('one') || norm.includes('الاولي') || norm.includes('الاول') || norm.includes('واحد')) return 1;
    if (norm.includes('second') || norm.includes('two') || norm.includes('الثانيه') || norm.includes('الثاني') || norm.includes('ثاني') || norm.includes('اثنين')) return 2;
    if (norm.includes('third') || norm.includes('three') || norm.includes('الثالثه') || norm.includes('الثالث') || norm.includes('ثالث') || norm.includes('ثلاثه')) return 3;
    if (norm.includes('fourth') || norm.includes('four') || norm.includes('الرابعه') || norm.includes('الرابع') || norm.includes('رابع') || norm.includes('اربعه')) return 4;
    if (norm.includes('fifth') || norm.includes('five') || norm.includes('الخامسه') || norm.includes('الخامس') || norm.includes('خامس') || norm.includes('خمسه')) return 5;
    if (norm.includes('sixth') || norm.includes('six') || norm.includes('السادسه') || norm.includes('السادس')) return 6;
    if (norm.includes('seventh') || norm.includes('seven') || norm.includes('السابعه') || norm.includes('السابع')) return 7;
    if (norm.includes('eighth') || norm.includes('eight') || norm.includes('الثامنه') || norm.includes('الثامن')) return 8;
    if (norm.includes('ninth') || norm.includes('nine') || norm.includes('التاسعه') || norm.includes('التاسع')) return 9;
    if (norm.includes('tenth') || norm.includes('ten') || norm.includes('العاشره') || norm.includes('العاشر')) return 10;
    return null;
  }

  function parseFollowUpTopic(norm) {
    if (norm.includes('target') || norm.includes('take profit') || /\btp\b/.test(norm) || norm.includes('الهدف') || norm.includes('هدف')) return 'TARGET';
    if (norm.includes('stop loss') || norm.includes('stop') || /\bsl\b/.test(norm) || norm.includes('وقف الخساره') || norm.includes('الوقف') || norm.includes('ستوب')) return 'STOP_LOSS';
    if (norm.includes('entry') || norm.includes('enter') || norm.includes('سعر الدخول') || norm.includes('الدخول') || norm.includes('ادخل')) return 'ENTRY';
    if (norm.includes('confidence') || norm.includes('probability') || norm.includes('strong') || norm.includes('الثقه') || norm.includes('نسبه النجاح')) return 'CONFIDENCE';
    if (norm.includes('direction') || norm.includes('buy or sell') || norm.includes('trend') || norm.includes('الاتجاه') || norm.includes('شراء ولا بيع') || norm.includes('التوصيه')) return 'DIRECTION';
    if (norm.includes('how many filter') || norm.includes('filter status') || norm.includes('passed') || norm.includes('حاله الفلاتر') || norm.includes('كم فلتر')) return 'FILTERS';
    return null;
  }

  function getSymbolArabicLabel(symbol) {
    const map = {
      'XAU/USD': 'الذهب',
      'XAG/USD': 'الفضة',
      'EUR/USD': 'اليورو',
      'GBP/USD': 'الباوند',
      'USD/JPY': 'الدولار ين',
      'BTC/USD': 'البيتكوين',
      'ETH/USD': 'الإيثيريوم',
      US30: 'الداو جونز',
      NAS100: 'الناسداك'
    };
    return map[symbol] || symbol || 'الذهب';
  }

  function resolveMemorySymbol(context = {}) {
    if (Array.isArray(context.recentCommands)) {
      const hit = context.recentCommands.find((c) => c && c.symbol);
      if (hit) return hit.symbol;
    }
    return context.lastSymbol || null;
  }

  function resolveMemoryTimeframe(context = {}) {
    if (Array.isArray(context.recentCommands)) {
      const hit = context.recentCommands.find((c) => c && c.timeframe);
      if (hit) return hit.timeframe;
    }
    return context.lastTimeframe || null;
  }

  function buildBeastFallbackSuggestion(rawTranscript, context = {}) {
    const norm = normalizeArabicVoice(rawTranscript);
    const ctxSym = resolveMemorySymbol(context) || 'XAU/USD';
    const ctxTf = resolveMemoryTimeframe(context) || null;
    const assetArabic = getSymbolArabicLabel(ctxSym);

    if (
      norm.includes('open') ||
      norm.includes('show') ||
      norm.includes('go') ||
      norm.includes('page') ||
      norm.includes('افتح') ||
      norm.includes('وريني') ||
      norm.includes('صفحه') ||
      norm.includes('روح')
    ) {
      const opt1 = { type: 'go_main_page' };
      const opt2 = { type: 'open_oracle' };
      return {
        rawTranscript,
        optionOneLabel: 'العودة للصفحة الرئيسية (المحلل)',
        optionTwoLabel: 'فتح البصيرة (خريطة الاحتمالات)',
        optionOneCommand: opt1,
        optionTwoCommand: opt2,
        promptArabic: 'لم أفهم قصدك، هل تقصد العودة للصفحة الرئيسية أم فتح البصيرة؟'
      };
    }

    if (
      norm.includes('price') ||
      norm.includes('profit') ||
      norm.includes('trade') ||
      norm.includes('سعر') ||
      norm.includes('صفقه') ||
      norm.includes('ربح')
    ) {
      const opt1 = { type: 'analyze_pair', symbol: ctxSym, timeframe: ctxTf };
      const opt2 = { type: 'follow_up', topic: 'TARGET', symbolOverride: ctxSym };
      return {
        rawTranscript,
        optionOneLabel: `تحليل ${assetArabic}`,
        optionTwoLabel: 'معرفة الهدف ووقف الخسارة',
        optionOneCommand: opt1,
        optionTwoCommand: opt2,
        promptArabic: `لم أفهم قصدك، هل تقصد تحليل ${assetArabic} أم معرفة الهدف ووقف الخسارة؟`
      };
    }

    const opt1 = { type: 'analyze_pair', symbol: ctxSym, timeframe: ctxTf };
    const opt2 = { type: 'go_main_page' };
    return {
      rawTranscript,
      optionOneLabel: `تحليل ${assetArabic}`,
      optionTwoLabel: 'العودة للصفحة الرئيسية',
      optionOneCommand: opt1,
      optionTwoCommand: opt2,
      promptArabic: `لم أفهم قصدك، هل تقصد تحليل ${assetArabic} أم العودة للصفحة الرئيسية؟`
    };
  }

  function buildBeastFollowUpReply(topic, signal) {
    if (!signal) return 'لا توجد إشارة محللة حالياً للإجابة على سؤالك.';
    const assetName = (signal.instrument?.arabicName || signal.instrument?.symbol || '').split('/')[0].trim();
    const dec = signal.instrument?.decimals ?? 2;
    const tfName = signal.timeframe?.arabicLabel || signal.timeframe?.shortLabel || '';
    const passed = signal.safetyPassedCount ?? 0;
    const total = Array.isArray(signal.safetyFilters) && signal.safetyFilters.length ? signal.safetyFilters.length : 5;
    if (signal.isBlockedByGatekeepers || signal.gatekeeperStatus === 'BLOCKED') {
      return `بخصوص ${assetName}: الفلاتر غير مكتملة حالياً (${passed} من ${total})، يلزم 3 فلاتر على الأقل.`;
    }
    switch (topic) {
      case 'TARGET':
        return `هدف ${assetName} على فريم ${tfName} هو ${Number(signal.takeProfit).toFixed(dec)}.`;
      case 'STOP_LOSS':
        return `وقف الخسارة لـ ${assetName} هو ${Number(signal.stopLoss).toFixed(dec)}.`;
      case 'ENTRY':
        return `نقطة دخول ${assetName} المقترحة هي ${Number(signal.entryPrice).toFixed(dec)}.`;
      case 'CONFIDENCE':
        return `نسبة الثقة في إشارة ${assetName} هي ${signal.confidencePercent} بالمئة (${passed} من ${total} فلاتر).`;
      case 'DIRECTION': {
        const dirWord =
          signal.direction === 'BULLISH'
            ? 'شراء صاعد'
            : signal.direction === 'BEARISH'
            ? 'بيع هابط'
            : 'محايد بانتظار الكسر';
        return `اتجاه ${assetName} الآن ${dirWord} على فريم ${tfName}.`;
      }
      case 'FILTERS':
        return `فلاتر الأمان لـ ${assetName}: نجح ${passed} من ${total} فلاتر.`;
      default:
        return `هدف ${assetName} هو ${Number(signal.takeProfit).toFixed(dec)}.`;
    }
  }

  function parseBeastVoiceCommand(transcript, context = {}) {
    const norm = normalizeArabicVoice(transcript);
    if (!norm) return null;

    if (
      context.pendingOptionOne &&
      (norm === '1' || norm.includes('الاول') || norm.includes('first') || norm.includes('الخيار الاول'))
    ) {
      return context.pendingOptionOne;
    }
    if (
      context.pendingOptionTwo &&
      (norm === '2' || norm.includes('الثاني') || norm.includes('second') || norm.includes('الخيار الثاني'))
    ) {
      return context.pendingOptionTwo;
    }

    // 1. Spatial Awareness & No-Stuck Return-to-Main / Back
    if (
      norm.includes('main page') ||
      norm.includes('home page') ||
      norm.includes('analyzer page') ||
      norm.includes('back to main') ||
      norm.includes('back to analyzer') ||
      /\b(home|analyzer|analyser)\b/.test(norm) ||
      norm.includes('الصفحه الرئيسيه') ||
      norm.includes('الرئيسيه') ||
      norm.includes('شاشه المحلل') ||
      norm.includes('المحلل') ||
      norm.includes('رجعني للرئيسيه') ||
      norm.includes('ارجع للرئيسيه')
    ) {
      return { type: 'go_main_page' };
    }

    if (
      norm.includes('where am i') ||
      norm.includes('what page') ||
      norm.includes('which page') ||
      norm.includes('which screen') ||
      norm.includes('current page') ||
      norm.includes('وين انا') ||
      norm.includes('انا فين') ||
      norm.includes('اي صفحه') ||
      norm.includes('في اي شاشه') ||
      norm.includes('اين انا')
    ) {
      return { type: 'where_am_i' };
    }

    if (
      norm.includes('what did i ask') ||
      norm.includes('last commands') ||
      norm.includes('command history') ||
      norm.includes('ماذا طلبت') ||
      norm.includes('اخر اوامر') ||
      norm.includes('ذاكره بيست')
    ) {
      return { type: 'recall_memory' };
    }

    // 2. Relative navigation ("go to the page next to it", "the next tab", "previous page", "return")
    if (
      norm.includes('next to it') ||
      norm.includes('adjacent page') ||
      norm.includes('adjacent tab') ||
      norm.includes('next page') ||
      norm.includes('next tab') ||
      norm.includes('next screen') ||
      norm.includes('الصفحه التاليه') ||
      norm.includes('التبويب التالي') ||
      norm.includes('الصفحه اللي بعدها') ||
      norm.includes('الصفحه اللي جنبها') ||
      norm.includes('اللي جنبها') ||
      norm.includes('التبويب اللي جنبه') ||
      norm === 'التالي'
    ) {
      return { type: 'next_page' };
    }

    if (
      norm.includes('previous page') ||
      norm.includes('prev page') ||
      norm.includes('previous tab') ||
      norm.includes('page before') ||
      norm.includes('الصفحه السابقه') ||
      norm.includes('التبويب السابق') ||
      norm.includes('الصفحه اللي قبلها')
    ) {
      return { type: 'previous_page' };
    }

    if (
      norm === 'return' ||
      norm === 'back' ||
      norm.includes('go back') ||
      norm.includes('take me back') ||
      norm.includes('ارجع') ||
      norm.includes('رجوع') ||
      norm.includes('عوده') ||
      norm.includes('للخلف')
    ) {
      return { type: 'go_back' };
    }

    // 3. Institutional Features: Eagle Eye, The Oracle, Kinetic Memory
    if (
      norm.includes('eagle eye') ||
      norm.includes('eagle') ||
      norm.includes('x ray') ||
      norm.includes('xray') ||
      norm.includes('dark pool') ||
      norm.includes('darkpool') ||
      norm.includes('عين الصقر') ||
      norm.includes('الصقر') ||
      norm.includes('السيوله المخفيه')
    ) {
      const wantsOff =
        norm.includes('off') ||
        norm.includes('hide') ||
        norm.includes('close') ||
        norm.includes('disable') ||
        norm.includes('stop') ||
        norm.includes('اطف') ||
        norm.includes('اوقف') ||
        norm.includes('اخف') ||
        norm.includes('الغ') ||
        norm.includes('اغلق');
      return { type: 'toggle_eagle_eye', enable: !wantsOff };
    }

    if (
      norm.includes('oracle') ||
      norm.includes('scenario') ||
      norm.includes('heatmap') ||
      norm.includes('البصيره') ||
      norm.includes('توقعات البصيره') ||
      norm.includes('خريطه الاحتمالات')
    ) {
      return { type: 'open_oracle' };
    }

    if (
      norm.includes('kinetic') ||
      norm.includes('memory') ||
      norm.includes('similar pattern') ||
      norm.includes('الذاكره الحركيه') ||
      norm.includes('الذاكره')
    ) {
      return { type: 'open_kinetic_memory' };
    }

    // 0. Autonomous Briefing & Learning from Mistakes
    if (
      norm.includes('take care of everything') ||
      norm.includes('handle everything') ||
      norm.includes('full check') ||
      norm.includes('autopilot') ||
      norm.includes('اهتم بكل شي') ||
      norm.includes('تول كل شي') ||
      norm.includes('تولي كل شي') ||
      norm.includes('تولي الامر') ||
      norm.includes('فحص شامل')
    ) {
      return { type: 'take_care_of_everything' };
    }

    if (
      norm.includes('learning lesson') ||
      norm.includes('my mistakes') ||
      norm.includes('loss lesson') ||
      norm.includes('what did i learn') ||
      norm.includes('دروس الخسائر') ||
      norm.includes('اخطائي') ||
      norm.includes('التعلم من الاخطاء') ||
      norm.includes('ليش اخسر') ||
      norm.includes('لماذا اخسر')
    ) {
      return { type: 'show_learning_lessons' };
    }

    const whyLevelPrice = parsePriceWhyQuery(transcript);
    if (whyLevelPrice !== null) {
      return { type: 'why_price_level', price: whyLevelPrice, rawQuery: transcript };
    }

    // 4. Ordinal page navigation
    const pageNum = parsePageNumberIntent(norm);
    if (pageNum !== null) {
      return { type: 'go_to_page', pageNumber1Based: pageNum };
    }

    // 5. Context-aware follow-ups (checks last 3 commands first)
    const detectedPair = parseVoicePairSymbol(norm);
    const detectedTf = parseVoiceTimeframe(norm);
    const followUpTopic = parseFollowUpTopic(norm);
    const rememberedSymbol = resolveMemorySymbol(context);
    const rememberedTimeframe = resolveMemoryTimeframe(context);

    if (followUpTopic && !detectedTf) {
      return {
        type: 'follow_up',
        topic: followUpTopic,
        symbolOverride: detectedPair || rememberedSymbol || null
      };
    }

    // 6. Pair + Timeframe analysis (with 3-command context retention)
    const asksAnalysis =
      norm.includes('تحليل') ||
      norm.includes('حلل') ||
      norm.includes('اعطيني') ||
      norm.includes('توقع') ||
      norm.includes('اشاره') ||
      norm.includes('فريم') ||
      norm.includes('what about') ||
      norm.includes('how about') ||
      norm.includes('check') ||
      norm.includes('analyze') ||
      norm.includes('analyse') ||
      norm.includes('signal') ||
      norm.includes('شوف') ||
      norm.includes('طيب');

    const hasOpenVerb = norm.includes('افتح') || norm.includes('open');
    if (detectedPair && (asksAnalysis || detectedTf || !hasOpenVerb)) {
      return {
        type: 'analyze_pair',
        symbol: detectedPair,
        timeframe: detectedTf || rememberedTimeframe || null
      };
    }
    if (detectedTf && (asksAnalysis || rememberedSymbol)) {
      return {
        type: 'analyze_pair',
        symbol: rememberedSymbol || null,
        timeframe: detectedTf
      };
    }

    // 7. Flexible Scroll intents
    if (
      norm.includes('scroll down') ||
      norm.includes('go down') ||
      norm.includes('move down') ||
      norm.includes('page down') ||
      norm.includes('show me more') ||
      norm.includes('show more') ||
      norm.includes('see more') ||
      norm === 'down' ||
      norm.includes('more below') ||
      norm.includes('انزل') ||
      norm.includes('نزل') ||
      norm.includes('لتحت') ||
      norm.includes('تحت') ||
      norm.includes('اسفل') ||
      norm.includes('وريني اكثر') ||
      norm.includes('كمل لتحت')
    ) {
      return { type: 'scroll_down' };
    }
    if (
      norm.includes('scroll up') ||
      norm.includes('go up') ||
      norm.includes('move up') ||
      norm.includes('page up') ||
      norm.includes('back to top') ||
      norm === 'up' ||
      norm.includes('اطلع') ||
      norm.includes('طلع') ||
      norm.includes('لفوق') ||
      norm.includes('فوق') ||
      norm.includes('اعلي') ||
      norm.includes('للبدايه')
    ) {
      return { type: 'scroll_up' };
    }

    // 8. Flexible Screen Navigation & Actions
    if (norm.includes('مكتب') || norm.includes('ستارك') || norm.includes('ايرون') || norm.includes('هولوغرافي') || norm.includes('desk') || norm.includes('command center')) return { type: 'open_holographic_desk' };
    if (norm.includes('عرش') || norm.includes('قاعه العرش') || norm.includes('throne')) return { type: 'open_throne_room' };
    if (norm.includes('مستقبل') || norm.includes('خيال علمي') || norm.includes('حيتان') || norm.includes('future') || norm.includes('scifi') || norm.includes('sci fi')) return { type: 'open_scifi_hub' };
    if (norm.includes('اعداد') || norm.includes('setting') || norm.includes('preference') || norm.includes('config')) return { type: 'open_settings' };
    if (norm.includes('بوت') || norm.includes('deriv') || norm.includes('multi agent') || norm.includes('scalper') || norm.includes('trading bot')) return { type: 'open_multi_agent_bot' };
    if (norm.includes('دردش') || norm.includes('محادث') || norm.includes('شات') || norm.includes('chat')) return { type: 'open_chat' };
    if (norm.includes('ماسح') || norm.includes('اشار') || norm.includes('scanner') || norm.includes('signals') || norm.includes('signal engine')) return { type: 'open_scanner' };
    if (norm.includes('اخبار') || norm.includes('خبر') || norm.includes('news')) return { type: 'open_news' };
    if (norm.includes('قوه العمل') || norm.includes('العملات') || norm.includes('strength') || norm.includes('currenc')) return { type: 'open_strength' };
    if (norm.includes('فلاتر') || norm.includes('فلتر') || norm.includes('filter')) return { type: 'open_filters' };
    if (norm.includes('شارت') || norm.includes('رسم') || norm.includes('chart')) return { type: 'open_chart' };
    if (norm.includes('لماذا') || norm.includes('ليش') || norm.includes('اشرح') || norm.includes('السبب') || norm.includes('why') || norm.includes('explain') || norm.includes('reason')) return { type: 'explain_why' };
    if (norm.includes('محاكا') || norm.includes('حاكي') || norm.includes('صفقه') || norm.includes('simulate') || norm.includes('demo trade')) return { type: 'simulate_trade' };
    return null;
  }

  function startBeastListening({
    onCommand,
    onTranscript,
    onListeningChange,
    onSpeakingChange,
    onVocalSentimentDetected,
    onError,
    getContext
  }) {
    activeBeastCallbacks = {
      onCommand,
      onTranscript,
      onListeningChange,
      onSpeakingChange,
      onVocalSentimentDetected,
      onError,
      getContext
    };
    if (keepBeastListening) return;
    const SpeechRec = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!SpeechRec) {
      onError?.('المتصفح الحالي لا يدعم التعرف الصوتي المستمر (يرجى استخدام Google Chrome).');
      onListeningChange?.(false);
      return;
    }

    keepBeastListening = true;
    function bootRecognizer() {
      if (!keepBeastListening || isAppSpeaking || micPausedForSpeech) return;
      const remaining = micCooldownUntilMs - Date.now();
      if (remaining > 0) {
        if (resumeMicTimer) clearTimeout(resumeMicTimer);
        resumeMicTimer = setTimeout(() => {
          resumeMicTimer = null;
          bootRecognizer();
        }, remaining);
        resumeMicTimer.unref?.();
        return;
      }
      try {
        utteranceExecuted = false;
        utteranceRmsSamples = [];
        recognition = new SpeechRec();
        recognition.lang = 'ar-SA';
        recognition.continuous = true;
        recognition.interimResults = true;
        startMicRmsMonitor();

        recognition.onstart = () => {
          utteranceExecuted = false;
          utteranceRmsSamples = [];
          if (!isAppSpeaking && !micPausedForSpeech) {
            onListeningChange?.(true);
          }
        };

        recognition.onresult = (event) => {
          if (isAppSpeaking || micPausedForSpeech || Date.now() < micCooldownUntilMs) return;
          const result = event.results[event.results.length - 1];
          if (!result || !result[0]) return;
          const text = String(result[0].transcript || '').trim();
          if (!text) return;
          if (isLikelyEchoTranscript(text)) return;

          onTranscript?.(text);

          // Strict single execution: execute ONLY on final recognition result
          if (!result.isFinal || utteranceExecuted) return;

          const normText = normalizeArabicVoice(text);
          const now = Date.now();
          if (!normText) return;
          if (normText === lastExecutedNormTranscript && now - lastCommandTime < 3500) {
            return;
          }

          utteranceExecuted = true;
          lastCommandTime = now;
          lastExecutedNormTranscript = normText;

          const stressSnapshot = analyzeVocalStressSamples(utteranceRmsSamples, text);
          utteranceRmsSamples = [];
          if (stressSnapshot.isStressed) {
            activeBeastCallbacks?.onVocalSentimentDetected?.(stressSnapshot);
          }

          const ctx = typeof getContext === 'function' ? getContext() : {};
          const cmd = parseBeastVoiceCommand(text, ctx);
          if (cmd) {
            onCommand?.(cmd, text);
          } else {
            const suggestion = buildBeastFallbackSuggestion(text, ctx);
            onCommand?.({ type: 'clarify_intent', suggestion }, text);
          }
        };

        recognition.onerror = (evt) => {
          if (isAppSpeaking || micPausedForSpeech) return;
          if (evt.error === 'not-allowed' || evt.error === 'service-not-allowed') {
            keepBeastListening = false;
            stopMicRmsMonitor();
            onListeningChange?.(false);
            onError?.('يرجى السماح بصلاحية الميكروفون في Chrome لتشغيل بيست بدون كبس.');
          }
        };

        recognition.onend = () => {
          utteranceExecuted = false;
          stopMicRmsMonitor();
          if (keepBeastListening && !isAppSpeaking && !micPausedForSpeech) {
            const waitMs = Math.max(450, micCooldownUntilMs - Date.now());
            setTimeout(bootRecognizer, waitMs);
          } else {
            onListeningChange?.(false);
          }
        };

        recognition.start();
      } catch (err) {
        stopMicRmsMonitor();
        onListeningChange?.(false);
        onError?.(err?.message || 'تعذر تشغيل الميكروفون.');
      }
    }

    bootRecognizerFn = bootRecognizer;
    bootRecognizer();
  }

  function stopBeastListening() {
    keepBeastListening = false;
    micPausedForSpeech = false;
    bootRecognizerFn = null;
    stopMicRmsMonitor();
    if (resumeMicTimer) {
      clearTimeout(resumeMicTimer);
      resumeMicTimer = null;
    }
    if (recognition) {
      try {
        recognition.onend = null;
        if (typeof recognition.abort === 'function') recognition.abort();
        else recognition.stop();
      } catch (_) {}
      recognition = null;
    }
    activeBeastCallbacks?.onListeningChange?.(false);
  }

  let singleRecognition = null;

  function recognizeSingleArabicUtterance({ onResult, onPartial, onStateChange, onError }) {
    const SpeechRec = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!SpeechRec) {
      onError?.('المتصفح الحالي لا يدعم الإدخال الصوتي (استخدم Google Chrome أو اكتب الأمر مباشرة).');
      onStateChange?.(false);
      return;
    }
    stopBeastListening();
    if (singleRecognition) {
      try { singleRecognition.abort(); } catch (_) {}
      singleRecognition = null;
    }
    try {
      const rec = new SpeechRec();
      singleRecognition = rec;
      rec.lang = 'ar-SA';
      rec.continuous = false;
      rec.interimResults = true;
      rec.maxAlternatives = 1;

      rec.onstart = () => onStateChange?.(true);
      rec.onresult = (evt) => {
        const res = evt.results[evt.results.length - 1];
        if (!res || !res[0]) return;
        const txt = String(res[0].transcript || '').trim();
        if (!txt) return;
        if (res.isFinal) {
          onStateChange?.(false);
          onResult?.(txt);
        } else {
          onPartial?.(txt);
        }
      };
      rec.onerror = (evt) => {
        onStateChange?.(false);
        if (evt.error === 'not-allowed' || evt.error === 'service-not-allowed') {
          onError?.('يرجى السماح بصلاحية الميكروفون لاستخدام الإدخال الصوتي.');
        } else if (evt.error !== 'aborted') {
          onError?.('لم يتم التقاط الصوت بوضوح، حاول مرة أخرى أو اكتب الأمر.');
        }
      };
      rec.onend = () => {
        if (singleRecognition === rec) singleRecognition = null;
        onStateChange?.(false);
      };
      rec.start();
    } catch (err) {
      onStateChange?.(false);
      onError?.(err?.message || 'تعذر تشغيل الميكروفون.');
    }
  }

  function stopSingleArabicUtterance() {
    if (singleRecognition) {
      try { singleRecognition.stop(); } catch (_) {}
      singleRecognition = null;
    }
  }

  function unlockAudioOnGesture() {
    ensureAudioContext();
  }

  document.addEventListener('pointerdown', unlockAudioOnGesture, { once: true });

  return {
    BEAST_GREETING_ARABIC,
    STARK_DESK_GREETING_ARABIC,
    SENTIMENT_MIRROR_CALM_ARABIC,
    SENTIMENT_MIRROR_CALM_ENGLISH,
    POST_SPEECH_COOLDOWN_MS,
    normalizeArabicVoice,
    parseVoicePairSymbol,
    parseVoiceTimeframe,
    parsePriceWhyQuery,
    explainPriceLevelLocal,
    analyzeVocalStressSamples,
    parseBeastVoiceCommand,
    buildBeastFallbackSuggestion,
    buildBeastFollowUpReply,
    isLikelyEchoTranscript,
    isSpeaking: () => isAppSpeaking,
    getMicCooldownRemainingMs: () => Math.max(0, micCooldownUntilMs - Date.now()),
    setMuted,
    isMuted,
    configureVoice,
    getVoiceStatus,
    selectBestWebArabicVoice,
    cleanArabicSpeechText,
    speakArabic,
    stopAllSpeech,
    startAmbientHum,
    stopAmbientHum,
    triggerShockEffect,
    startMatrixRain,
    stopMatrixRain,
    startBeastListening,
    stopBeastListening,
    recognizeSingleArabicUtterance,
    stopSingleArabicUtterance
  };
})();

