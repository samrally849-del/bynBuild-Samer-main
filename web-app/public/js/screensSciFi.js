'use strict';

window.SamerScreensSciFi = (function () {
  function el(tag, className, text) {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (text !== undefined && text !== null) node.textContent = String(text);
    return node;
  }

  function formatP(val, dec) {
    if (!Number.isFinite(Number(val))) return '0.00';
    return Number(val).toFixed(dec ?? 2);
  }

  function formatDuration(ms) {
    const sec = Math.max(0, Math.floor(ms / 1000));
    const h = String(Math.floor(sec / 3600)).padStart(2, '0');
    const m = String(Math.floor((sec % 3600) / 60)).padStart(2, '0');
    const s = String(sec % 60).padStart(2, '0');
    return `${h}:${m}:${s}`;
  }

  function buildSubHeader(title, subtitle, onBack, rightBtn) {
    const hdr = el('div', 'card');
    const row = el('div', 'row-between');
    const left = el('div');
    left.style.display = 'flex';
    left.style.alignItems = 'center';
    left.style.gap = '10px';
    const backBtn = el('button', 'btn-outline', '↩️ رجوع');
    backBtn.onclick = onBack;
    const tWrap = el('div');
    tWrap.appendChild(el('div', 'section-title', title));
    tWrap.appendChild(el('div', 'muted', subtitle));
    left.append(backBtn, tWrap);
    row.appendChild(left);
    if (rightBtn) row.appendChild(rightBtn);
    hdr.appendChild(row);
    return hdr;
  }

  function getWorldSessionsUtc() {
    const h = new Date().getUTCHours();
    return {
      utcHour: h,
      sessions: [
        { id: 'TOKYO', nameArabic: 'طوكيو', isOpenNow: h >= 0 && h <= 8 },
        { id: 'LONDON', nameArabic: 'لندن', isOpenNow: h >= 7 && h <= 15 },
        { id: 'NY', nameArabic: 'نيويورك', isOpenNow: h >= 12 && h <= 20 }
      ]
    };
  }

  function computeRoyalDecreeLocal(signal) {
    if (!signal) {
      return {
        isActive: false,
        headlineArabic: 'المرسوم الملكي: بانتظار رصد الحيتان أو الإشارة الذهبية...',
        subDetailArabic: 'الرادار يراقب السيولة المؤسسية الآن',
        isBullish: true
      };
    }
    if (signal.isBlockedByGatekeepers || signal.gatekeeperStatus === 'BLOCKED') {
      return {
        isActive: false,
        headlineArabic: '⏸️ الفلاتر غير مكتملة',
        subDetailArabic: `الفلاتر الأساسية: ${signal.safetyPassedCount ?? 0}/5 ناجح — يلزم 3/5 على الأقل لفتح الإشارة`,
        isBullish: true
      };
    }
    const isGolden = signal.direction !== 'NEUTRAL' && signal.confidencePercent >= 85;
    const whale = Boolean(signal.indicators?.whaleDetected);
    const active = whale || isGolden;
    const isBullish = signal.direction !== 'BEARISH';
    return {
      isActive: active,
      headlineArabic: active && isBullish
        ? 'مرسوم ملكي: الحيتان تشتري الآن، استعد للهجوم'
        : active && !isBullish
        ? 'مرسوم ملكي: الحيتان تبيع بقوة الآن، استعد للهجوم'
        : 'لا يوجد هجوم حيتان حالياً — العرش يراقب بصمت',
      subDetailArabic: `${signal.instrument?.symbol || 'XAU/USD'} • ${whale ? 'نشاط حيتان' : `ثقة ${signal.confidencePercent}%`}`,
      isBullish
    };
  }

  function computeThroneWisdomLocal(state) {
    const sciFi = state.sciFi || {};
    const riskPercent = Number(state.settings?.riskPercent || 1.0);
    const reversing = (sciFi.monitoredTrades || []).find((t) => t.isReversingAgainstUser);
    const isLocked = (sciFi.lockedUntilMs || 0) > Date.now();
    const losses = sciFi.consecutiveLosses || 0;
    const wins = sciFi.winCount || 0;
    const lostTotal = sciFi.lossCount || 0;
    if (isLocked || losses >= 3) {
      return {
        titleArabic: 'حكمة اليوم من بيست',
        focusTagArabic: 'حماية التاج ورأس المال',
        adviceArabic: `سجلت ${losses} خسائر متتالية — الملك الحقيقي يعرف متى يغمد سيفه؛ استرح الآن ودع القفل الزمني يحمي رأس مالك.`
      };
    }
    if (reversing) {
      return {
        titleArabic: 'حكمة اليوم من بيست',
        focusTagArabic: 'إدارة الصفقة المفتوحة',
        adviceArabic: `العين الساهرة رصدت انعكاساً ضد صفقتك على ${reversing.symbol} — تأمين الأرباح أو الخروج المبكر حكمة الملوك.`
      };
    }
    if (losses === 2) {
      return {
        titleArabic: 'حكمة اليوم من بيست',
        focusTagArabic: 'كسر موجة التسرع',
        adviceArabic: 'خسارتان متتاليتان ترفعان خطر التداول الانتقامي — خفف المخاطرة لنصف المعتاد ولا تدخل إلا بتوافق 4/5 فلاتر.'
      };
    }
    if (losses === 1) {
      return {
        titleArabic: 'حكمة اليوم من بيست',
        focusTagArabic: 'انضباط وقف الخسارة',
        adviceArabic: 'بعد خسارتك الأخيرة، تذكر أن الخسارة الصغيرة درع يحمي الحساب — التزم بوقف الخسارة ولا تحركه أبداً.'
      };
    }
    if (riskPercent > 2.2) {
      return {
        titleArabic: 'حكمة اليوم من بيست',
        focusTagArabic: 'وزن المخاطرة الملكي',
        adviceArabic: `مخاطرتك الحالية (${riskPercent.toFixed(1)}%) مرتفعة نسبياً — خفضها إلى 1% يمنحك نفساً طويلاً للسيطرة على السوق.`
      };
    }
    if (wins >= 3 && wins > lostTotal) {
      return {
        titleArabic: 'حكمة اليوم من بيست',
        focusTagArabic: 'ثبات المنتصرين',
        adviceArabic: `أداؤك قوي بـ ${wins} صفقات رابحة مقابل ${lostTotal} خاسرة — احذر من الثقة المفرطة وحافظ على لوت ثابت وانضباط الفلاتر الخمسة.`
      };
    }
    if (state.signal && state.signal.safetyPassedCount <= 2) {
      return {
        titleArabic: 'حكمة اليوم من بيست',
        focusTagArabic: 'صبر القناص',
        adviceArabic: `السوق على ${state.signal.instrument?.symbol} يمرر ${state.signal.safetyPassedCount}/5 فلاتر فقط — يلزم 3/5 على الأقل لفتح الإشارة.`
      };
    }
    return {
      titleArabic: 'حكمة اليوم من بيست',
      focusTagArabic: 'القيادة المتزنة',
      adviceArabic: 'عرشك متوازن اليوم: راقب توافق EMA 50 (15m) مع ADX ≥ 15، والتزم بلوت مدروس مع الفلاتر الخمسة.'
    };
  }

  function renderThroneRoom(container, state, actions) {
    container.replaceChildren();
    const stack = el('div', 'throne-stack');

    // Preserved Airplane Flyover Effect
    if (state.airplaneKey > 0) {
      const stage = el('div', 'airplane-stage');
      stage.appendChild(el('span', 'flying-plane', '✈️'));
      stack.appendChild(stage);
    }

    // 1. Royal Decree Banner
    const decree = state.royalDecree || computeRoyalDecreeLocal(state.signal);
    const decreeClass = decree.isActive
      ? decree.isBullish
        ? 'card royal-decree-active'
        : 'card royal-decree-bear'
      : 'card';
    const decreeCard = el('div', decreeClass);
    const dRow = el('div', 'row-between');
    const dLeft = el('div');
    dLeft.appendChild(el('div', 'section-title', `👑 ${decree.headlineArabic}`));
    dLeft.appendChild(el('div', 'muted', decree.subDetailArabic));
    const dActions = el('div');
    dActions.style.display = 'flex';
    dActions.style.gap = '8px';
    const planeBtn = el('button', 'btn-outline', '✈️');
    planeBtn.title = 'إعادة تحليق الطائرة';
    planeBtn.onclick = () => actions.replayAirplane();
    dActions.appendChild(planeBtn);
    if (decree.isActive) {
      const atkBtn = el('button', 'btn-gold', '⚡ هجوم');
      atkBtn.onclick = () => actions.navigate('signal_engine');
      dActions.appendChild(atkBtn);
    }
    dRow.append(dLeft, dActions);
    decreeCard.appendChild(dRow);
    stack.appendChild(decreeCard);

    // 2. The Throne Centerpiece (BEAST ANALYZER + Sentiment Crown / Aura)
    const throneCard = el('div', 'card throne-stage');
    const crownBadge = el('span', 'badge gold', `👑 هالة التاج: ${state.sentiment?.messageArabic || 'السوق نائم... أنا أراقب'}`);
    throneCard.appendChild(crownBadge);

    const tWrap = el('div', 'throne-canvas-wrap');
    const tCanvas = el('canvas');
    const overlay = el('div', 'throne-emblem-overlay');
    overlay.appendChild(el('div', 'throne-logo', 'BEAST ANALYZER'));
    overlay.appendChild(el('div', 'muted', 'قاعة العرش • القيادة الملكية للأسواق'));
    if (state.signal) {
      const blocked = Boolean(state.signal.isBlockedByGatekeepers || state.signal.gatekeeperStatus === 'BLOCKED');
      if (blocked) {
        const sigPill = el('span', 'badge bear', `⏸️ الفلاتر غير مكتملة (${state.signal.safetyPassedCount ?? 0}/5)`);
        sigPill.style.marginTop = '8px';
        overlay.appendChild(sigPill);
      } else {
        const sigCol = state.signal.direction === 'BULLISH' ? 'bull' : state.signal.direction === 'BEARISH' ? 'bear' : 'amber';
        const sigPill = el(
          'span',
          `badge ${sigCol} num`,
          `${state.signal.instrument.symbol} • ${formatP(state.signal.currentPrice, state.signal.instrument.decimals)} • ${state.signal.directionArabicTitle} (${state.signal.confidencePercent}%)`
        );
        sigPill.style.marginTop = '8px';
        overlay.appendChild(sigPill);
      }
    }
    tWrap.append(tCanvas, overlay);
    throneCard.appendChild(tWrap);

    const ctaRow = el('div', 'grid-3');
    ctaRow.style.width = '100%';
    ctaRow.style.marginTop = '8px';
    const b1 = el('button', 'btn-primary', '📈 محرك الإشارات');
    b1.onclick = () => actions.navigate('signal_engine');
    const b2 = el('button', 'btn-gold', '🧠 بيست الصوتي');
    b2.onclick = () => actions.navigate('ai_command_center');
    const b3 = el('button', 'btn-outline', '🚀 غرفة المستقبل');
    b3.onclick = () => actions.navigate('scifi_hub');
    ctaRow.append(b1, b2, b3);
    throneCard.appendChild(ctaRow);
    stack.appendChild(throneCard);
    window.SamerCharts.drawRoyalThroneCanvas(tCanvas, state.sentiment?.key || 'CALM');

    // 3. World Map of Active Trading Sessions (London, NY, Tokyo)
    const { utcHour, sessions } = getWorldSessionsUtc();
    const mapCard = el('div', 'card glow');
    const mHdr = el('div', 'row-between');
    mHdr.appendChild(el('div', 'section-title', '🌍 خريطة البورصات العالمية الحية'));
    mHdr.appendChild(el('span', 'badge gold num', `UTC ${String(utcHour).padStart(2, '0')}:00`));
    mapCard.appendChild(mHdr);

    const mapCanvas = el('canvas');
    mapCanvas.style.width = '100%';
    mapCanvas.style.height = '195px';
    mapCanvas.style.marginTop = '10px';
    mapCanvas.style.borderRadius = '14px';
    mapCard.appendChild(mapCanvas);

    const sRow = el('div', 'session-chips-row');
    sessions.forEach((s) => {
      const chip = el('div', `session-chip ${s.isOpenNow ? 'open' : ''}`);
      chip.appendChild(el('strong', '', s.nameArabic));
      const st = el('div', 'muted', s.isOpenNow ? 'نشطة الآن 🟢' : 'مغلقة ⚪');
      st.style.color = s.isOpenNow ? '#22F5A8' : '#7D95A5';
      st.style.fontWeight = '800';
      chip.appendChild(st);
      sRow.appendChild(chip);
    });
    mapCard.appendChild(sRow);
    stack.appendChild(mapCard);
    window.SamerCharts.drawWorldSessionsMapCanvas(mapCanvas, sessions);

    // 4. Throne of Wisdom (Today's personalized BEAST advice)
    const wisdom = computeThroneWisdomLocal(state);
    const wisdomCard = el('div', 'card glow');
    const wHdr = el('div', 'row-between');
    const wLeft = el('div');
    wLeft.appendChild(el('div', 'section-title', `👑 عرش الحكمة • ${wisdom.titleArabic}`));
    wLeft.appendChild(el('span', 'badge teal', wisdom.focusTagArabic));
    const speakWBtn = el('button', 'btn-outline', '🔊 استمع للحكمة');
    speakWBtn.onclick = () => actions.speakBeastText(`${wisdom.titleArabic}: ${wisdom.adviceArabic}`);
    wHdr.append(wLeft, speakWBtn);
    wisdomCard.appendChild(wHdr);

    const wQuote = el('p', '', `«${wisdom.adviceArabic}»`);
    wQuote.style.background = 'var(--bg)';
    wQuote.style.border = '1px solid var(--border)';
    wQuote.style.borderRadius = '14px';
    wQuote.style.padding = '12px';
    wQuote.style.fontWeight = '700';
    wisdomCard.appendChild(wQuote);

    const wStats = el('div', 'grid-3');
    [
      ['صفقات رابحة', String(state.sciFi.winCount || 0)],
      ['صفقات خاسرة', String(state.sciFi.lossCount || 0)],
      ['سلسلة الخسائر', `${state.sciFi.consecutiveLosses || 0} / 3`]
    ].forEach(([l, v]) => {
      const mb = el('div', 'metric-box');
      mb.append(el('div', 'metric-label', l), el('div', 'metric-value num', v));
      wStats.appendChild(mb);
    });
    wisdomCard.appendChild(wStats);
    stack.appendChild(wisdomCard);

    // 4B. Deep Market Power Summary Strip (only when Gatekeepers pass)
    if (!state.signal?.isBlockedByGatekeepers && (state.smartMoneyPulse || state.multiDimPrediction || state.kineticMemoryMatch)) {
      const dpCard = el('div', 'card glow');
      dpCard.style.cursor = 'pointer';
      dpCard.onclick = () => actions.navigate('signal_engine');
      const dpHdr = el('div', 'row-between');
      dpHdr.appendChild(el('div', 'section-title', '⚡ قوة السوق العميقة (النبض • الزمن • الذاكرة)'));
      if (state.smartMoneyPulse) {
        const ps = state.smartMoneyPulse.pulseScore;
        dpHdr.appendChild(el('span', `badge ${ps >= 60 ? 'bull' : ps <= 40 ? 'bear' : 'amber'} num`, `نبض ${ps}/100`));
      }
      dpCard.appendChild(dpHdr);
      if (state.multiDimPrediction) {
        dpCard.appendChild(
          el(
            'div',
            '',
            `⏱️ الوصول للهدف: ${state.multiDimPrediction.etaDisplayArabic} | احتمال التصحيح: ${state.multiDimPrediction.pullbackProbabilityPercent}%`
          )
        );
      }
      if (state.kineticMemoryMatch) {
        const kmTxt = el('div', 'muted', `🧠 ${state.kineticMemoryMatch.summaryMessageArabic}`);
        kmTxt.style.color = '#FFD166';
        kmTxt.style.marginTop = '4px';
        dpCard.appendChild(kmTxt);
      }
      stack.appendChild(dpCard);
    }

    // 5. The 5 Core Filters Royal Shield Readout
    const fCard = el('div', 'card');
    const fHdr = el('div', 'row-between');
    fHdr.appendChild(el('div', 'section-title', '🛡️ درع الفلاتر الخمسة الأساسية (24/7)'));
    if (state.signal) {
      const passed = state.signal.safetyPassedCount ?? 0;
      const blocked = Boolean(state.signal.isBlockedByGatekeepers || passed <= 2);
      const isWarnOrMed = !blocked && passed < 5;
      const badgeCls = blocked ? 'bear' : isWarnOrMed ? 'amber' : 'bull';
      fHdr.appendChild(el('span', `badge ${badgeCls} num`, `${passed}/5 ناجح`));
    }
    fCard.appendChild(fHdr);
    if (state.signal?.safetyFilters?.length) {
      state.signal.safetyFilters.forEach((f) => {
        const row = el('div', 'filter-row');
        row.appendChild(el('strong', '', `${f.id}. ${f.nameArabic}`));
        row.appendChild(el('span', `badge ${f.passed ? 'bull' : 'bear'}`, f.passed ? '✅' : '❌'));
        fCard.appendChild(row);
      });
    } else {
      fCard.appendChild(el('div', 'muted', 'جاري فحص الفلاتر الخمسة على السوق المباشر...'));
    }
    stack.appendChild(fCard);

    container.appendChild(stack);
  }

  function renderSciFiHub(container, state, actions) {
    container.replaceChildren();
    const sciFi = state.sciFi;
    const resolved = sciFi.prophecies.filter((p) => p.status !== 'PENDING');
    const acc = resolved.length ? Math.round((resolved.filter((p) => p.status === 'CORRECT').length * 100) / resolved.length) : 0;
    const locked = sciFi.lockedUntilMs > Date.now();

    const hero = el('div', 'card glow');
    hero.appendChild(el('div', 'section-title', '🚀 غرفة المستقبل • منصة BEAST Sci-Fi'));
    hero.appendChild(el('p', 'muted', '12 منظومة تحليل متطورة مدعومة بالبيانات الحية وفلاتر الأمان السبعة.'));
    container.appendChild(hero);

    const grid = el('div', 'scifi-hub-grid');
    const portals = [
      { route: 'whale_map_3d', title: '🌐 خريطة الحيتان 3D', desc: 'رادار سيولة ثلاثي الأبعاد', badge: '3D' },
      { route: 'market_heatmap', title: '🟩 خريطة حرارة السوق', desc: 'شراء/بيع فوري لكل الأزواج', badge: 'LIVE' },
      { route: 'trading_floor', title: '🖥️ غرفة التداول المؤسسية', desc: 'شاشات متعددة قابلة للسحب والحجم', badge: 'DESK' },
      { route: 'prophecy_log', title: '📜 سجل النبوءات (20)', desc: 'دقة توقعات BEAST التاريخية', badge: `${acc}%` },
      { route: 'the_vault', title: '🔐 خزانة الأسرار (Vault)', desc: `محمية بكلمة سر • ${sciFi.vaultEntries.length} محفوظة`, badge: 'PIN' },
      { route: 'news_hunter', title: '🗞️ صياد الأخبار', desc: sciFi.newsHunterAlert?.hasDanger ? 'تحذير خبر خطير!' : 'مراقبة Fed / War / Crash', badge: sciFi.newsHunterAlert?.hasDanger ? 'ALERT' : 'SAFE' },
      { route: 'the_dream', title: '🚀 الحلم (النمو التراكمي)', desc: 'منحنى الرصيد لـ 12 شهراً', badge: '1Y' },
      { route: 'digital_twin', title: '🧬 التوأم الرقمي', desc: sciFi.digitalTwin?.stateArabic || 'منضبط', badge: `${sciFi.digitalTwin?.emotionalRiskScore ?? 12}%` },
      { route: 'the_oracle', title: '🔮 البصيرة (The Oracle)', desc: 'احتمالات الصعود مقابل الهبوط', badge: 'AI' },
      { route: 'time_lock', title: '⏳ القفل الزمني (24 ساعة)', desc: locked ? 'مقفل لحمايتك الآن' : `خسائر متتالية: ${sciFi.consecutiveLosses}/3`, badge: locked ? 'LOCKED' : 'GUARD' },
      { route: 'live_chart', title: '🦅 عين الصقر (X-Ray)', desc: 'سيولة Dark Pools على الشارت', badge: 'X-RAY' },
      { route: 'ai_command_center', title: '👁️ العين الساهرة (بيست)', desc: 'مراقبة صفقاتك المفتوحة والتنبيه الفوري', badge: 'EYE' }
    ];

    portals.forEach((p) => {
      const card = el('div', 'card scifi-portal-card');
      card.onclick = () => actions.navigate(p.route);
      const top = el('div', 'row-between');
      top.appendChild(el('strong', '', p.title));
      top.appendChild(el('span', 'badge teal num', p.badge));
      card.append(top, el('div', 'muted', p.desc));
      grid.appendChild(card);
    });
    container.appendChild(grid);
  }

  function renderWhaleMap3D(container, state, actions) {
    container.replaceChildren();
    const refBtn = el('button', 'btn-outline', '🔄 تحديث');
    refBtn.onclick = () => actions.refreshHeatmap();
    container.appendChild(buildSubHeader('🌐 خريطة الحيتان ثلاثية الأبعاد (3D)', 'اسحب بالماوس لتدوير الرادار الفضائي', () => actions.navigate('scifi_hub'), refBtn));

    const nodes = state.sciFi.whaleNodes || [];
    const card = el('div', 'card glow');
    const canvas = el('canvas');
    canvas.style.width = '100%';
    canvas.style.height = '310px';
    canvas.style.borderRadius = '16px';
    canvas.style.cursor = 'grab';
    card.appendChild(canvas);
    card.appendChild(el('div', 'muted', 'الأخضر: تجمعات سيولة شرائية • الأحمر: تجمعات سيولة بيعية')).style.marginTop = '8px';
    container.appendChild(card);

    window.SamerCharts.startWhaleMap3D(canvas, nodes);

    nodes.forEach((n) => {
      const row = el('div', `card ${n.isBullishPool ? 'bullish' : 'bearish'}`);
      const r = el('div', 'row-between');
      r.appendChild(el('strong', '', n.label));
      r.appendChild(el('span', `badge ${n.isBullishPool ? 'bull' : 'bear'} num`, `$${Number(n.volumeUsdMillions).toFixed(1)}M`));
      row.appendChild(r);
      container.appendChild(row);
    });
  }

  function renderMarketHeatmap(container, state, actions) {
    container.replaceChildren();
    const refBtn = el('button', 'btn-outline', '🔄 مسح السوق');
    refBtn.onclick = () => actions.refreshHeatmap();
    container.appendChild(buildSubHeader('🟩 خريطة حرارة السوق (Heatmap)', 'أخضر = شراء قوي • أحمر = بيع قوي • اضغط للتحليل', () => actions.navigate('scifi_hub'), refBtn));

    const tiles = state.sciFi.heatmapTiles || [];
    if (!tiles.length) {
      const emptyCard = el('div', 'card bearish');
      emptyCard.appendChild(el('div', 'section-title', '⏸️ الفلاتر غير مكتملة'));
      emptyCard.appendChild(el('div', 'muted', 'لا توجد أزواج مجتازة حالياً (يلزم 3/5 فلاتر على الأقل • مفتوح في العطلة 24/7).'));
      container.appendChild(emptyCard);
      return;
    }

    const grid = el('div', 'heatmap-grid');
    tiles.forEach((t) => {
      const cls = t.strengthScore >= 18 ? 'heat-bull' : t.strengthScore <= -18 ? 'heat-bear' : 'heat-neutral';
      const tileEl = el('div', `heatmap-tile ${cls}`);
      tileEl.onclick = () => {
        actions.selectInstrument(t.symbol);
        actions.navigate('signal_engine');
      };
      const top = el('div', 'row-between');
      top.appendChild(el('strong', 'num', t.symbol));
      top.appendChild(el('span', 'num', `${t.changePct >= 0 ? '+' : ''}${Number(t.changePct).toFixed(2)}%`));
      const priceEl = el('div', 'num', formatP(t.price, t.decimals));
      priceEl.style.fontSize = '19px';
      priceEl.style.fontWeight = '900';
      priceEl.style.margin = '8px 0';
      const lblEl = el('span', 'badge', `${t.signalLabelArabic} (${t.strengthScore})`);
      const cnt = t.gatekeeperPassedCount || 5;
      const gateText =
        t.gatekeeperStatus === 'WARNING' || cnt === 4
          ? `⚠️ تنبيه (${cnt}/5)`
          : t.isMediumRisk || cnt === 3
          ? `⚠️ مخاطرة متوسطة (${cnt}/5)`
          : `✅ فلاتر ${cnt}/5`;
      const gateEl = el('div', `badge ${t.isMediumRisk || cnt < 5 ? 'amber' : 'bull'} num`, gateText);
      gateEl.style.marginTop = '6px';
      tileEl.append(top, priceEl, lblEl, gateEl);
      grid.appendChild(tileEl);
    });
    container.appendChild(grid);
  }

  function renderTradingFloor(container, state, actions) {
    container.replaceChildren();
    const refBtn = el('button', 'btn-outline', '🔄 تحديث الغرفة');
    refBtn.onclick = () => actions.refreshTradingFloor();
    container.appendChild(buildSubHeader('🖥️ غرفة التداول المؤسسية', 'اسحب أي شاشة من الشريط العلوي أو غيّر حجمها من الزاوية السفلية', () => actions.navigate('scifi_hub'), refBtn));

    const stage = el('div', 'trading-floor-stage');
    const windows = state.sciFi.floorWindows;
    const feeds = state.sciFi.floorFeeds || {};
    const news = state.sciFi.floorNews || [];

    ['XAU/USD', 'EUR/USD', 'BTC/USD', 'NEWS'].forEach((key) => {
      const wState = windows[key];
      const box = el('div', 'floor-window');
      box.style.left = `${wState.x}px`;
      box.style.top = `${wState.y}px`;
      box.style.width = `${wState.w}px`;
      box.style.height = `${wState.h}px`;

      const header = el('div', 'floor-window-header');
      header.appendChild(el('strong', '', wState.title));
      header.appendChild(el('span', 'muted', '✥ سحب'));
      header.onpointerdown = (e) => {
        e.preventDefault();
        const startX = e.clientX;
        const startY = e.clientY;
        const origX = wState.x;
        const origY = wState.y;
        const onMove = (me) => {
          wState.x = Math.max(4, Math.min(stage.clientWidth - wState.w - 4, origX + (me.clientX - startX)));
          wState.y = Math.max(4, Math.min(stage.clientHeight - wState.h - 4, origY + (me.clientY - startY)));
          box.style.left = `${wState.x}px`;
          box.style.top = `${wState.y}px`;
        };
        const onUp = () => {
          window.removeEventListener('pointermove', onMove);
          window.removeEventListener('pointerup', onUp);
        };
        window.addEventListener('pointermove', onMove);
        window.addEventListener('pointerup', onUp);
      };

      const body = el('div', 'floor-window-body');
      if (key === 'NEWS') {
        if (!news.length) body.appendChild(el('div', 'muted', 'اضغط تحديث لجلب الأخبار...'));
        news.slice(0, 5).forEach((ev) => {
          const item = el('div', 'muted', `• [${ev.currency}] ${ev.title} (${ev.timeLabel})`);
          item.style.marginBottom = '6px';
          body.appendChild(item);
        });
      } else {
        const feed = feeds[key];
        if (!feed) {
          body.appendChild(el('div', 'muted', 'جاري التحميل...'));
        } else {
          const isUp = feed.changePct >= 0;
          const top = el('div', 'row-between');
          top.appendChild(el('strong', 'num', formatP(feed.price, feed.decimals)));
          top.appendChild(el('span', `badge ${isUp ? 'bull' : 'bear'} num`, `${isUp ? '+' : ''}${Number(feed.changePct).toFixed(2)}%`));
          const spCanvas = el('canvas');
          spCanvas.style.width = '100%';
          spCanvas.style.height = '70px';
          spCanvas.style.margin = '6px 0';
          body.append(top, spCanvas, el('div', 'muted', feed.trendArabic));
          setTimeout(() => window.SamerCharts.drawSparklineCanvas(spCanvas, feed.candles, isUp), 0);
        }
      }

      const resizeHandle = el('div', 'floor-resize-handle', '⤢');
      resizeHandle.onpointerdown = (e) => {
        e.preventDefault();
        e.stopPropagation();
        const startX = e.clientX;
        const startY = e.clientY;
        const origW = wState.w;
        const origH = wState.h;
        const onMove = (me) => {
          wState.w = Math.max(190, Math.min(540, origW + (me.clientX - startX)));
          wState.h = Math.max(150, Math.min(360, origH + (me.clientY - startY)));
          box.style.width = `${wState.w}px`;
          box.style.height = `${wState.h}px`;
        };
        const onUp = () => {
          window.removeEventListener('pointermove', onMove);
          window.removeEventListener('pointerup', onUp);
        };
        window.addEventListener('pointermove', onMove);
        window.addEventListener('pointerup', onUp);
      };

      box.append(header, body, resizeHandle);
      stage.appendChild(box);
    });
    container.appendChild(stage);
  }

  function renderProphecyLog(container, state, actions) {
    container.replaceChildren();
    const list = state.sciFi.prophecies || [];
    const resolved = list.filter((p) => p.status !== 'PENDING');
    const correct = resolved.filter((p) => p.status === 'CORRECT').length;
    const acc = resolved.length ? Math.round((correct * 100) / resolved.length) : 0;

    container.appendChild(buildSubHeader('📜 سجل النبوءات (Prophecy Log)', `آخر ${list.length} توقعات BEAST ومعدل النجاح الحي`, () => actions.navigate('scifi_hub')));

    const summary = el('div', 'card glow');
    const sr = el('div', 'row-between');
    const sLeft = el('div');
    sLeft.appendChild(el('div', 'section-title', `نسبة الدقة الإجمالية: ${acc}%`));
    sLeft.appendChild(el('div', 'muted', `تم تقييم ${resolved.length} نبوءة مكتملة (${correct} صحيحة) من أصل ${list.length}`));
    sr.append(sLeft, el('span', 'badge bull num', `${acc}%`));
    summary.appendChild(sr);
    container.appendChild(summary);

    if (!list.length) {
      container.appendChild(el('div', 'card', 'لم تُسجل نبوءات بعد. قم بتوليد إشارة لتسجيلها تلقائياً.'));
      return;
    }

    list.forEach((p) => {
      const cls = p.status === 'CORRECT' ? 'bullish' : p.status === 'MISSED' ? 'bearish' : '';
      const stLbl = p.status === 'CORRECT' ? 'نبوءة صحيحة ✅' : p.status === 'MISSED' ? 'لم تتحقق ❌' : 'قيد المتابعة ⏳';
      const card = el('div', `card ${cls}`);
      const top = el('div', 'row-between');
      top.appendChild(el('strong', '', `${p.symbol} (${p.timeframeLabel}) • ${p.direction} (${p.confidencePercent}%)`));
      top.appendChild(el('span', 'badge', stLbl));
      card.appendChild(top);
      card.appendChild(el('div', 'muted num', `دخول: ${formatP(p.entryPrice, p.decimals)} | هدف: ${formatP(p.takeProfit, p.decimals)} | وقف: ${formatP(p.stopLoss, p.decimals)}`));
      const bot = el('div', 'row-between');
      bot.style.marginTop = '8px';
      bot.appendChild(el('span', 'muted', p.timestampDisplay));
      const saveBtn = el('button', 'btn-outline', '🔐 حفظ في الخزانة');
      saveBtn.onclick = () => actions.saveProphecyToVault(p);
      bot.appendChild(saveBtn);
      card.appendChild(bot);
      container.appendChild(card);
    });
  }

  function renderVault(container, state, actions) {
    container.replaceChildren();
    const { hasVaultPin, vaultUnlocked, vaultError, vaultEntries } = state.sciFi;
    const lockBtn = vaultUnlocked ? (() => { const b = el('button', 'btn-outline', '🔒 قفل'); b.onclick = () => actions.lockVault(); return b; })() : null;
    container.appendChild(buildSubHeader('🔐 خزانة الأسرار (The Vault)', 'صفقاتك الذهبية المحمية بكلمة سر', () => actions.navigate('scifi_hub'), lockBtn));

    if (!vaultUnlocked) {
      const gate = el('div', 'card glow');
      gate.style.maxWidth = '420px';
      gate.style.margin = '24px auto';
      gate.appendChild(el('div', 'section-title', hasVaultPin ? 'أدخل الرمز السري لفتح الخزانة' : 'أنشئ رمزاً سرياً جديداً (4 خانات+)'));
      const pinInput = el('input', 'input-field');
      pinInput.type = 'password';
      pinInput.placeholder = 'الرمز السري (PIN / Password)';
      pinInput.style.margin = '10px 0';
      const unlockBtn = el('button', 'btn-primary', hasVaultPin ? 'فتح الخزانة' : 'حفظ الرمز وفتح الخزانة');
      unlockBtn.style.width = '100%';
      unlockBtn.onclick = () => actions.submitVaultPin(pinInput.value);
      gate.append(pinInput);
      if (vaultError) gate.appendChild(el('div', 'badge bear', vaultError));
      gate.appendChild(unlockBtn);
      container.appendChild(gate);
      return;
    }

    const formCard = el('div', 'card');
    formCard.appendChild(el('div', 'section-title', 'حفظ صفقة رابحة أو سر تداول'));
    const titleIn = el('input', 'input-field'); titleIn.placeholder = 'عنوان الصفقة (مثال: قنص ذهب لندن)';
    const symIn = el('input', 'input-field'); symIn.value = state.selectedSymbol; symIn.placeholder = 'الزوج';
    const profitIn = el('input', 'input-field'); profitIn.placeholder = 'الربح $'; profitIn.type = 'number';
    const noteIn = el('input', 'input-field'); noteIn.placeholder = 'ملاحظة أو سر نجاح الصفقة';
    [titleIn, symIn, profitIn, noteIn].forEach((i) => { i.style.marginTop = '8px'; formCard.appendChild(i); });
    const saveBtn = el('button', 'btn-gold', '💾 حفظ في خزانة الأسرار');
    saveBtn.style.width = '100%';
    saveBtn.style.marginTop = '10px';
    saveBtn.onclick = () => actions.addVaultEntry({
      title: titleIn.value,
      symbol: symIn.value,
      profitUsd: Number(profitIn.value || 0),
      note: noteIn.value
    });
    formCard.appendChild(saveBtn);
    container.appendChild(formCard);

    vaultEntries.forEach((v) => {
      const card = el('div', 'card');
      const r = el('div', 'row-between');
      const left = el('div');
      left.appendChild(el('strong', '', `${v.title} • ${v.symbol}`));
      if (v.profitUsd) left.appendChild(el('div', 'badge bull num', `+$${Number(v.profitUsd).toFixed(2)}`));
      if (v.note) left.appendChild(el('div', 'muted', v.note));
      const delBtn = el('button', 'btn-outline', '🗑️ حذف');
      delBtn.onclick = () => actions.deleteVaultEntry(v.id);
      r.append(left, delBtn);
      card.appendChild(r);
      container.appendChild(card);
    });
  }

  function renderNewsHunter(container, state, actions) {
    container.replaceChildren();
    const refBtn = el('button', 'btn-outline', '🔄 فحص الأخبار');
    refBtn.onclick = () => actions.scanNewsHunter();
    container.appendChild(buildSubHeader('🗞️ صياد الأخبار (News Hunter)', 'فحص العناوين للكلمات الخطرة (Fed / War / Crash)', () => actions.navigate('scifi_hub'), refBtn));

    const alert = state.sciFi.newsHunterAlert;
    const alertCard = el('div', `card ${alert?.hasDanger ? 'bearish' : 'bullish'}`);
    alertCard.appendChild(el('div', 'section-title', alert?.severityArabic || 'الوضع مستقر'));
    alertCard.appendChild(el('p', '', alert?.headline || ''));
    if (alert?.matchedKeyword) {
      alertCard.appendChild(el('div', 'badge bear', `الكلمة: ${alert.matchedKeyword} • ${alert.voiceWarningArabic}`));
    }
    container.appendChild(alertCard);

    const testCard = el('div', 'card');
    testCard.appendChild(el('div', 'section-title', 'فحص خبر عاجل يدوياً'));
    const inp = el('input', 'input-field');
    inp.placeholder = 'اكتب أو الصق خبر (مثال: Fed emergency rate hike / War)';
    inp.value = state.sciFi.newsHunterInput || '';
    inp.oninput = (e) => { state.sciFi.newsHunterInput = e.target.value; };
    const btn = el('button', 'btn-primary', '🔍 فحص العنوان الآن');
    btn.style.width = '100%';
    btn.style.marginTop = '8px';
    btn.onclick = () => actions.scanNewsHunter(inp.value);
    testCard.append(inp, btn);
    container.appendChild(testCard);
  }

  function renderDream(container, state, actions) {
    container.replaceChildren();
    const dream = state.sciFi.dreamProjection;
    container.appendChild(buildSubHeader('🚀 الحلم (The Dream)', 'منحنى النمو التراكمي للرصيد خلال 12 شهراً', () => actions.navigate('scifi_hub')));

    const chartCard = el('div', 'card glow');
    const hdr = el('div', 'row-between');
    const balEl = el('div', 'num', `$${Math.round(dream.oneYearBalanceUsd).toLocaleString('en-US')}`);
    balEl.style.fontSize = '26px';
    balEl.style.fontWeight = '900';
    balEl.style.color = '#FFD166';
    hdr.appendChild(el('div', 'section-title', 'الرصيد المتوقع خلال سنة'));
    hdr.appendChild(el('span', 'badge bull num', `+${Number(dream.monthlyGrowthPercent).toFixed(1)}% شهرياً`));
    chartCard.append(hdr, balEl);

    const canvas = el('canvas');
    canvas.style.width = '100%';
    canvas.style.height = '210px';
    canvas.style.marginTop = '10px';
    canvas.style.borderRadius = '12px';
    chartCard.appendChild(canvas);
    chartCard.appendChild(el('p', '', dream.summaryArabic));
    container.appendChild(chartCard);
    window.SamerCharts.drawDreamCurveCanvas(canvas, dream.curvePoints);

    const ctrlCard = el('div', 'card');
    const params = state.sciFi.dreamParams;
    [
      ['رأس المال ($)', 'balance', 100, 25000, 100, `$${params.balance}`],
      ['نسبة النجاح (%)', 'winRate', 35, 85, 1, `${params.winRate}%`],
      ['المخاطرة (%)', 'riskPct', 0.5, 4.0, 0.25, `${params.riskPct}%`],
      ['العائد للمخاطرة', 'rr', 1.2, 3.5, 0.1, `1:${params.rr}`]
    ].forEach(([lbl, key, min, max, step, valTxt]) => {
      const row = el('div', 'row-between');
      row.append(el('strong', '', lbl), el('span', 'badge gold num', valTxt));
      const slider = el('input');
      slider.type = 'range';
      slider.min = min;
      slider.max = max;
      slider.step = step;
      slider.value = params[key];
      slider.style.width = '100%';
      slider.onchange = (e) => actions.updateDreamParam(key, Number(e.target.value));
      ctrlCard.append(row, slider);
    });
    container.appendChild(ctrlCard);
  }

  function renderDigitalTwin(container, state, actions) {
    container.replaceChildren();
    const twin = state.sciFi.digitalTwin;
    container.appendChild(buildSubHeader('🧬 التوأم الرقمي (Digital Twin)', 'مرآة انضباطك النفسي وحالتك العاطفية', () => actions.navigate('scifi_hub')));

    const card = el('div', 'card glow');
    card.style.textAlign = 'center';
    const canvas = el('canvas');
    canvas.style.width = '150px';
    canvas.style.height = '150px';
    canvas.style.margin = '0 auto';
    card.appendChild(canvas);
    card.appendChild(el('div', 'section-title', twin.stateArabic));
    card.appendChild(el('p', '', twin.warningArabic));
    card.appendChild(el('p', 'muted', twin.coachingTipArabic));

    const stats = el('div', 'grid-3');
    stats.style.marginTop = '12px';
    [
      ['صفقات رابحة', String(twin.winCount)],
      ['صفقات خاسرة', String(twin.lossCount)],
      ['خطر العاطفة', `${twin.emotionalRiskScore}%`]
    ].forEach(([l, v]) => {
      const mb = el('div', 'metric-box');
      mb.append(el('div', 'metric-label', l), el('div', 'metric-value num', v));
      stats.appendChild(mb);
    });
    card.appendChild(stats);
    container.appendChild(card);
    window.SamerCharts.drawDigitalTwinCanvas(canvas, twin);
  }

  function renderOracle(container, state, actions) {
    container.replaceChildren();
    const sc = state.oracleScenario;
    container.appendChild(buildSubHeader('🔮 البصيرة (The Oracle)', 'خريطة حرارة الاحتمالات للسيناريوهات الثلاثة (صعود • تذبذب • هبوط)', () => actions.navigate('scifi_hub')));
    if (!sc) {
      container.appendChild(el('div', 'card', 'قم بتوليد إشارة أولاً لعرض خريطة احتمالات البصيرة.'));
      return;
    }

    const choppyPct = Number(sc.choppyProbabilityPercent ?? 12);
    const choppyLow = sc.choppyLowPrice ?? sc.currentPrice;
    const choppyHigh = sc.choppyHighPrice ?? sc.currentPrice;

    const card = el('div', 'card glow');
    const hdr = el('div', 'row-between');
    hdr.appendChild(el('div', 'section-title', `خريطة حرارة السيناريوهات — ${sc.symbol}`));
    hdr.appendChild(el('span', 'badge teal num', `${sc.upProbabilityPercent}% UP • ${sc.downProbabilityPercent}% DOWN • ${choppyPct}% CHOPPY`));
    card.appendChild(hdr);

    // 3-Scenario Distribution Bar
    const bar = el('div');
    bar.style.display = 'flex';
    bar.style.height = '22px';
    bar.style.borderRadius = '11px';
    bar.style.overflow = 'hidden';
    bar.style.margin = '10px 0';
    [
      { pct: sc.upProbabilityPercent, bg: '#22F5A8', fg: '#070C12' },
      { pct: choppyPct, bg: '#FFC145', fg: '#070C12' },
      { pct: sc.downProbabilityPercent, bg: '#FF596B', fg: '#FFFFFF' }
    ].forEach((seg) => {
      const s = el('div', 'num', `${seg.pct}%`);
      s.style.flex = String(Math.max(5, seg.pct));
      s.style.background = seg.bg;
      s.style.color = seg.fg;
      s.style.fontSize = '11px';
      s.style.fontWeight = '900';
      s.style.display = 'flex';
      s.style.alignItems = 'center';
      s.style.justifyContent = 'center';
      bar.appendChild(s);
    });
    card.appendChild(bar);

    // 3x3 Thermal Probability Heatmap Matrix
    const matrix = el('div');
    matrix.style.background = '#070C12';
    matrix.style.borderRadius = '12px';
    matrix.style.padding = '10px';
    matrix.style.marginBottom = '10px';
    matrix.style.display = 'grid';
    matrix.style.gridTemplateColumns = '1.35fr 1fr 1fr 1fr';
    matrix.style.gap = '6px';
    ['السيناريو', 'قريب', 'متوسط', 'اختراق'].forEach((h) => {
      const cell = el('div', 'muted', h);
      cell.style.fontSize = '11px';
      cell.style.textAlign = 'center';
      matrix.appendChild(cell);
    });
    [
      { name: 'صعود قوي UP', base: sc.upProbabilityPercent, rgb: '34, 245, 168', hex: '#22F5A8' },
      { name: 'تذبذب CHOPPY', base: choppyPct, rgb: '255, 193, 69', hex: '#FFC145' },
      { name: 'هبوط قوي DOWN', base: sc.downProbabilityPercent, rgb: '255, 89, 107', hex: '#FF596B' }
    ].forEach((row) => {
      const lbl = el('div', '', row.name);
      lbl.style.color = row.hex;
      lbl.style.fontWeight = '700';
      lbl.style.fontSize = '12px';
      lbl.style.alignSelf = 'center';
      matrix.appendChild(lbl);
      [0.85, 1.0, 1.12].forEach((m) => {
        const val = Math.max(4, Math.min(96, Math.round(row.base * m)));
        const alpha = Math.max(0.16, Math.min(0.84, 0.16 + (val / 100) * 0.68));
        const cell = el('div', 'num', `${val}%`);
        cell.style.background = `rgba(${row.rgb}, ${alpha.toFixed(2)})`;
        cell.style.border = `1px solid rgba(${row.rgb}, 0.55)`;
        cell.style.borderRadius = '8px';
        cell.style.padding = '6px 4px';
        cell.style.textAlign = 'center';
        cell.style.fontWeight = '900';
        cell.style.fontSize = '12px';
        cell.style.color = alpha > 0.55 ? '#070C12' : '#E8F0F8';
        matrix.appendChild(cell);
      });
    });
    card.appendChild(matrix);

    const canvas = el('canvas');
    canvas.style.width = '100%';
    canvas.style.height = '220px';
    canvas.style.margin = '10px 0';
    canvas.style.borderRadius = '12px';
    card.appendChild(canvas);

    const grid = el('div', 'grid-3');
    const upBox = el('div', 'card bullish');
    upBox.append(el('strong', '', `صعود قوي UP: ${sc.upProbabilityPercent}%`), el('div', 'num', `الهدف: ${formatP(sc.upTargetPrice, sc.decimals)}`));
    const choppyBox = el('div', 'card amber');
    choppyBox.append(el('strong', '', `تذبذب CHOPPY: ${choppyPct}%`), el('div', 'num', `${formatP(choppyLow, sc.decimals)} - ${formatP(choppyHigh, sc.decimals)}`));
    const dnBox = el('div', 'card bearish');
    dnBox.append(el('strong', '', `هبوط قوي DOWN: ${sc.downProbabilityPercent}%`), el('div', 'num', `الهدف: ${formatP(sc.downTargetPrice, sc.decimals)}`));
    grid.append(upBox, choppyBox, dnBox);
    card.append(grid, el('p', '', sc.summaryArabic));
    container.appendChild(card);
    window.SamerCharts.drawOracleCanvas(canvas, sc);
  }

  function renderTimeLock(container, state, actions) {
    container.replaceChildren();
    const sciFi = state.sciFi;
    const rem = Math.max(0, sciFi.lockedUntilMs - Date.now());
    const locked = rem > 0;
    container.appendChild(buildSubHeader('⏳ القفل الزمني (Time Lock)', 'حماية 24 ساعة تلقائياً عند 3 خسائر متتالية', () => actions.navigate('scifi_hub')));

    const card = el('div', `card ${locked ? 'bearish' : 'glow'}`);
    card.style.textAlign = 'center';
    card.appendChild(el('div', 'section-title', locked ? '🔒 بيست يحميك: خذ استراحة، السوق لا يهرب' : '🛡️ درع الانضباط النفسي نشط'));
    if (locked) {
      const cd = el('div', 'num', formatDuration(rem));
      cd.id = 'timelock-countdown-val';
      cd.style.fontSize = '32px';
      cd.style.fontWeight = '900';
      cd.style.color = '#FF596B';
      cd.style.margin = '12px 0';
      card.appendChild(cd);
      card.appendChild(el('p', 'muted', 'تم قفل توليد الإشارات والمحاكاة لمدة 24 ساعة بعد 3 خسائر متتالية لمنع التداول العاطفي.'));
    } else {
      card.appendChild(el('div', 'num', `الخسائر المتتالية: ${sciFi.consecutiveLosses} / 3`));
      card.appendChild(el('p', 'muted', 'إذا خسرت 3 صفقات متتالية، سيتم تفعيل القفل الزمني لمدة 24 ساعة تلقائياً.'));
    }
    container.appendChild(card);
  }

  return {
    renderThroneRoom,
    renderSciFiHub,
    renderWhaleMap3D,
    renderMarketHeatmap,
    renderTradingFloor,
    renderProphecyLog,
    renderVault,
    renderNewsHunter,
    renderDream,
    renderDigitalTwin,
    renderOracle,
    renderTimeLock
  };
})();
