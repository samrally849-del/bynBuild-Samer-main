'use strict';

window.SamerScreensPrimary = (function () {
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

  function renderSignalEngine(container, state, actions) {
    container.replaceChildren();
    const {
      catalog,
      selectedSymbol,
      selectedTimeframe,
      searchQuery,
      selectedCategory,
      inputMode,
      signal,
      candles,
      recommendedLotSize,
      loadingSignal,
      errorMessage,
      newsState,
      candleCountdown,
      autoStream,
      manualInputs,
      mt5PriceInput
    } = state;

    const currentInst = catalog.instruments.find((i) => i.symbol === selectedSymbol) || catalog.instruments[0];
    const dec = currentInst?.decimals ?? 2;

    // 1. News Shield Summary Banner
    const shieldCard = el('div', `card ${newsState?.status === 'LOCKED_IMMINENT' ? 'bearish' : newsState?.status === 'WARNING_UPCOMING' ? 'amber' : 'bullish'}`);
    const shieldTop = el('div', 'row-between');
    const shieldText = el('div');
    shieldText.appendChild(el('div', 'section-title', newsState?.headlineArabic || 'فلتر الأخبار آمن'));
    shieldText.appendChild(el('div', 'muted', newsState?.detailArabic || 'جاري فحص المفكرة الاقتصادية المباشرة...'));
    const openNewsBtn = el('button', 'btn-outline', 'فتح تأثير الأخبار');
    openNewsBtn.onclick = () => actions.navigate('news_impact');
    shieldTop.append(shieldText, openNewsBtn);
    shieldCard.appendChild(shieldTop);
    container.appendChild(shieldCard);

    // 2. Live Market vs Manual Mode Toggle + Instrument & Timeframe Picker
    const pickerCard = el('div', 'card');
    const modeRow = el('div', 'row-between');
    modeRow.style.marginBottom = '10px';
    const modeBtns = el('div');
    modeBtns.style.display = 'flex';
    modeBtns.style.gap = '8px';
    const liveBtn = el('button', `btn-outline ${inputMode === 'LIVE_MARKET' ? 'active' : ''}`, '📡 السوق المباشر');
    liveBtn.onclick = () => actions.setInputMode('LIVE_MARKET');
    const manualBtn = el('button', `btn-outline ${inputMode === 'MANUAL_PRICE' ? 'active' : ''}`, '✏️ إدخال السعر يدوياً');
    manualBtn.onclick = () => actions.setInputMode('MANUAL_PRICE');
    modeBtns.append(liveBtn, manualBtn);

    const streamBtn = el('button', `btn-outline ${autoStream ? 'active' : ''}`, autoStream ? '🟢 بث تلقائي نشط' : '⏸️ بث متوقف');
    streamBtn.onclick = () => actions.toggleAutoStream();
    modeRow.append(modeBtns, streamBtn);
    pickerCard.appendChild(modeRow);

    // Search + Category pills
    const searchInput = el('input', 'input-field');
    searchInput.type = 'search';
    searchInput.placeholder = 'ابحث عن زوج أو أصل (مثال: XAU, EUR, BTC)...';
    searchInput.value = searchQuery;
    searchInput.oninput = (e) => actions.setSearchQuery(e.target.value);
    pickerCard.appendChild(searchInput);

    const catRow = el('div', 'chips-scroll');
    catRow.style.marginTop = '8px';
    (catalog.categories || []).forEach((cat) => {
      const b = el('button', `tf-chip ${selectedCategory === cat.key ? 'active' : ''}`, cat.arabicLabel);
      b.onclick = () => actions.setCategory(cat.key);
      catRow.appendChild(b);
    });
    pickerCard.appendChild(catRow);

    // Filtered instruments
    const q = searchQuery.trim().toLowerCase();
    const filteredInst = catalog.instruments.filter((item) => {
      const catOk = selectedCategory === 'ALL' || item.category === selectedCategory;
      const qOk = !q || item.symbol.toLowerCase().includes(q) || item.arabicName.toLowerCase().includes(q);
      return catOk && qOk;
    });

    const instRow = el('div', 'chips-scroll');
    instRow.style.marginTop = '8px';
    filteredInst.forEach((inst) => {
      const chip = el('div', `instrument-chip ${inst.symbol === selectedSymbol ? 'active' : ''}`);
      chip.appendChild(el('div', 'num', inst.symbol));
      chip.appendChild(el('div', 'muted', inst.arabicName));
      chip.onclick = () => actions.selectInstrument(inst.symbol);
      instRow.appendChild(chip);
    });
    pickerCard.appendChild(instRow);

    // 12 Timeframes
    const tfRow = el('div', 'chips-scroll');
    tfRow.style.marginTop = '8px';
    catalog.timeframes.forEach((tf) => {
      const chip = el('button', `tf-chip ${tf.shortLabel === selectedTimeframe ? 'active' : ''}`, tf.shortLabel);
      chip.title = tf.arabicLabel;
      chip.onclick = () => actions.selectTimeframe(tf.shortLabel);
      tfRow.appendChild(chip);
    });
    pickerCard.appendChild(tfRow);

    // Manual price box when MANUAL_PRICE
    if (inputMode === 'MANUAL_PRICE') {
      const manGrid = el('div', 'grid-2');
      manGrid.style.marginTop = '12px';
      const pInput = el('input', 'input-field num');
      pInput.placeholder = 'السعر الحالي (مطلوب)';
      pInput.value = manualInputs.price;
      pInput.oninput = (e) => actions.updateManualInput('price', e.target.value);

      const hInput = el('input', 'input-field num');
      hInput.placeholder = 'أعلى سعر (اختياري)';
      hInput.value = manualInputs.high;
      hInput.oninput = (e) => actions.updateManualInput('high', e.target.value);

      const lInput = el('input', 'input-field num');
      lInput.placeholder = 'أدنى سعر (اختياري)';
      lInput.value = manualInputs.low;
      lInput.oninput = (e) => actions.updateManualInput('low', e.target.value);

      const calcBtn = el('button', 'btn-primary', '⚡ تحليل السعر المدخل');
      calcBtn.onclick = () => actions.analyzeManual();

      manGrid.append(pInput, hInput, lInput, calcBtn);
      pickerCard.appendChild(manGrid);
    }

    container.appendChild(pickerCard);

    if (errorMessage) {
      const errCard = el('div', 'card bearish');
      errCard.appendChild(el('div', 'section-title', '⚠️ تنبيه'));
      errCard.appendChild(el('div', '', errorMessage));
      const bypassBtn = el('button', 'btn-outline', 'تجاوز الدرع وإعادة المحاولة');
      bypassBtn.style.marginTop = '10px';
      bypassBtn.onclick = () => actions.generateSignal(true);
      errCard.appendChild(bypassBtn);
      container.appendChild(errCard);
    }

    if (loadingSignal && !signal) {
      const loadCard = el('div', 'card');
      loadCard.textContent = '📡 جاري قراءة الشموع وحساب المؤشرات السبعة...';
      container.appendChild(loadCard);
      return;
    }

    if (!signal) return;

    const priceAcc = actions.getPriceAccuracyCheck
      ? actions.getPriceAccuracyCheck(signal)
      : { isBlocked: false, diffPercent: 0, appPrice: signal.currentPrice, brokerPrice: null, warningMessage: null };
    const isPriceBlocked = Boolean(priceAcc.isBlocked);
    const passedCount = signal.safetyPassedCount ?? 0;
    const isBlockedByGatekeepers = Boolean(
      signal.isBlockedByGatekeepers ||
      signal.gatekeeperStatus === 'BLOCKED' ||
      passedCount <= 2
    );
    const isWarning = !isBlockedByGatekeepers && (signal.gatekeeperStatus === 'WARNING' || passedCount === 4);
    const isMediumRisk = !isBlockedByGatekeepers && (signal.gatekeeperStatus === 'MEDIUM_RISK' || passedCount === 3);

    // 3. Signal Hero Card (blocked only if mismatch > 0.1% OR <= 2/5 filters pass)
    const dirClass =
      isPriceBlocked || isBlockedByGatekeepers
        ? 'bearish'
        : isWarning || isMediumRisk
        ? 'amber'
        : signal.direction === 'BULLISH'
        ? 'bullish'
        : signal.direction === 'BEARISH'
        ? 'bearish'
        : 'amber';
    const accentHex =
      isPriceBlocked || isBlockedByGatekeepers
        ? '#FF596B'
        : signal.direction === 'BULLISH'
        ? '#22F5A8'
        : signal.direction === 'BEARISH'
        ? '#FF596B'
        : '#FFC145';
    const heroCard = el('div', `card ${dirClass}`);

    const heroHeader = el('div', 'row-between');
    heroHeader.appendChild(el('div', 'section-title', `بث حي • أحدث إشارة (${signal.instrument.symbol})`));
    const heroMetaRight = el('div', 'row-between');
    heroMetaRight.appendChild(el('span', 'badge teal', signal.sourceBadge));
    heroMetaRight.appendChild(el('span', 'badge teal num', `⏱ إغلاق الشمعة: ${candleCountdown}`));
    const refreshBtn = el('button', 'btn-outline', loadingSignal ? '⏳' : '🔄 تحديث');
    refreshBtn.onclick = () => actions.generateSignal(false);
    heroMetaRight.appendChild(refreshBtn);
    heroHeader.appendChild(heroMetaRight);
    heroCard.appendChild(heroHeader);

    if (isPriceBlocked) {
      const warnBox = el('div', 'card bearish');
      warnBox.dataset.priceMismatchAlert = 'true';
      warnBox.style.margin = '12px 0';
      warnBox.style.textAlign = 'center';
      const wt = el('div', 'section-title', priceAcc.warningMessage || '⚠️ فرق السعر كبير! تحقق من المزامنة');
      wt.style.color = '#FF596B';
      const wd = el(
        'div',
        'num',
        `سعر التطبيق: ${formatP(priceAcc.appPrice, dec)} | سعر البروكر/MT5: ${formatP(priceAcc.brokerPrice, dec)} | الفرق: ${Number(priceAcc.diffPercent).toFixed(2)}%`
      );
      wd.style.marginTop = '6px';
      const wh = el('div', 'muted', 'لن يتم عرض الإشارة عند فرق يتجاوز 0.1%. أدخل سعر MT5 واضغط مزامنة السعر بالأسفل.');
      wh.style.marginTop = '4px';
      warnBox.append(wt, wd, wh);
      heroCard.appendChild(warnBox);
    } else if (isBlockedByGatekeepers) {
      const blockBox = el('div', 'card bearish');
      blockBox.dataset.gatekeeperBlocked = 'true';
      blockBox.style.margin = '12px 0';
      blockBox.style.textAlign = 'center';
      const bt = el('div', 'section-title', '⏸️ الفلاتر غير مكتملة');
      bt.style.color = '#FF596B';
      blockBox.appendChild(bt);
      const bd = el(
        'div',
        'muted',
        `تم حجب السهم والتحليل وإشعارات تيليجرام (${passedCount}/5 فلاتر ناجحة — يلزم 3/5 على الأقل).`
      );
      bd.style.marginTop = '6px';
      blockBox.appendChild(bd);
      const recheckBtn = el('button', 'btn-outline', '🔄 إعادة فحص الفلاتر الخمسة');
      recheckBtn.style.marginTop = '10px';
      recheckBtn.onclick = () => actions.generateSignal(true);
      blockBox.appendChild(recheckBtn);
      heroCard.appendChild(blockBox);
    } else {
      if (isWarning || isMediumRisk) {
        const medWarn = el('div', 'card amber');
        medWarn.style.margin = '10px 0';
        medWarn.style.textAlign = 'center';
        const warnText = isWarning
          ? '⚠️ تنبيه: 4/5 فلاتر ناجحة — راقب الشرط المتبقي'
          : '⚠️ مخاطرة متوسطة (Medium Risk) — نجح 3/5 فلاتر';
        const mwTitle = el('strong', '', warnText);
        mwTitle.style.color = isWarning ? '#FACC15' : '#FFC145';
        medWarn.appendChild(mwTitle);
        heroCard.appendChild(medWarn);
      }

      // Radial circle + 360 Radar Canvas
      const circleWrap = el('div', 'hero-circle-wrap');
      const radarCanvas = el('canvas');
      circleWrap.appendChild(radarCanvas);
      const centerOverlay = el('div', 'hero-circle-center');
      const arrowChar = signal.direction === 'BULLISH' ? '↑' : signal.direction === 'BEARISH' ? '↓' : '—';
      const arrowEl = el('div', 'hero-arrow', arrowChar);
      arrowEl.style.color = accentHex;
      centerOverlay.appendChild(arrowEl);
      centerOverlay.appendChild(el('div', 'hero-dir', signal.directionArabicTitle));
      centerOverlay.appendChild(el('div', 'hero-conf num', `${signal.confidencePercent}% نسبة الثقة`));
      if (signal.indicators?.whaleDetected) {
        const whaleTag = el('div', 'badge bear', '🐋 حوت مرصود 🔴');
        whaleTag.style.marginTop = '4px';
        centerOverlay.appendChild(whaleTag);
      }
      circleWrap.appendChild(centerOverlay);
      heroCard.appendChild(circleWrap);

      window.SamerCharts.startRadialGaugeWithRadar(radarCanvas, {
        progressPct: signal.confidencePercent,
        accentColor: accentHex,
        whaleDetected: Boolean(signal.indicators?.whaleDetected),
        outerGlow: false
      });

      // Metadata badges
      const metaBadges = el('div', 'row-between');
      metaBadges.style.justifyContent = 'center';
      metaBadges.style.margin = '8px 0';
      metaBadges.appendChild(el('span', 'badge teal', signal.sourceBadge));
      metaBadges.appendChild(el('span', 'badge gold num', `${signal.instrument.symbol} · ${signal.timeframe.shortLabel} · ${formatP(signal.currentPrice, dec)}`));
      metaBadges.appendChild(el('span', `badge ${signal.quality.key === 'HIGH_PROBABILITY' ? 'bull' : 'amber'}`, signal.quality.arabicLabel));
      heroCard.appendChild(metaBadges);

      const summaryP = el('p', '', signal.summaryArabic);
      summaryP.style.textAlign = 'center';
      summaryP.style.fontWeight = '700';
      heroCard.appendChild(summaryP);

      // Pending Order & Strong Forecast
      const orderGrid = el('div', 'grid-2');
      const orderBox = el('div', 'metric-box');
      orderBox.style.textAlign = 'right';
      orderBox.appendChild(el('div', 'section-title', signal.pendingOrderTypeArabic));
      orderBox.appendChild(
        el(
          'div',
          'num',
          `الدخول: ${formatP(signal.entryPrice, dec)} | الوقف: ${formatP(signal.stopLoss, dec)} | الهدف: ${formatP(signal.takeProfit, dec)}`
        )
      );
      orderBox.appendChild(el('div', 'badge teal num', `العائد / المخاطرة: 1:${signal.riskRewardRatio.toFixed(1)}`));

      const forecastBox = el('div', 'metric-box');
      forecastBox.style.textAlign = 'right';
      forecastBox.appendChild(el('div', 'section-title', '🎯 التوقع القوي'));
      forecastBox.appendChild(el('div', '', signal.strongForecastArabic));
      forecastBox.appendChild(el('div', 'muted', `🛡️ ${signal.invalidationArabic}`));
      orderGrid.append(orderBox, forecastBox);
      heroCard.appendChild(orderGrid);

      const genBtn = el('button', 'btn-primary', loadingSignal ? '⏳ جاري التوليد...' : '⚡ توليد إشارة جديدة');
      genBtn.style.width = '100%';
      genBtn.style.marginTop = '12px';
      genBtn.onclick = () => actions.generateSignal(true);
      heroCard.appendChild(genBtn);
    }
    container.appendChild(heroCard);

    // 3B. Live 8 Gatekeepers Filter Board directly on Main Screen
    container.appendChild(renderLiveEightGatekeepersBoard(signal));

    // 4. Execution Desk + MT5 Sync + Telegram Send (levels/Telegram blocked if Gatekeepers fail)
    const execCard = el('div', 'card');
    if (!isPriceBlocked && !isBlockedByGatekeepers) {
      execCard.appendChild(el('div', 'section-title', `🕒 نفذ الآن • لوت مقترح ${Number(recommendedLotSize).toFixed(2)}`));
      execCard.appendChild(el('div', 'muted', `Bid: ${formatP(signal.bidPrice, dec)} | Ask: ${formatP(signal.askPrice, dec)} | Spread: ${formatP(signal.spreadValue, dec)}`));

      const levelsGrid = el('div', 'grid-3');
      levelsGrid.style.margin = '10px 0';
      [
        ['الدخول • BID', formatP(signal.entryPrice, dec), '#1FF2CC'],
        ['وقف الخسارة', formatP(signal.stopLoss, dec), '#FF596B'],
        ['الهدف', formatP(signal.takeProfit, dec), '#22F5A8']
      ].forEach(([lbl, val, col]) => {
        const mb = el('div', 'metric-box');
        mb.appendChild(el('div', 'metric-label', lbl));
        const vEl = el('div', 'metric-value num', val);
        vEl.style.color = col;
        mb.appendChild(vEl);
        levelsGrid.appendChild(mb);
      });
      execCard.appendChild(levelsGrid);
    } else {
      const bNotice = el(
        'div',
        'section-title',
        isPriceBlocked ? (priceAcc.warningMessage || '⚠️ فرق السعر كبير! تحقق من المزامنة') : '⏸️ الفلاتر غير مكتملة (يلزم 3/5 على الأقل)'
      );
      bNotice.style.color = '#FF596B';
      bNotice.style.marginBottom = '10px';
      execCard.appendChild(bNotice);
    }

    const mt5Row = el('div', 'row-between');
    const mt5Input = el('input', 'input-field num');
    mt5Input.dataset.mt5Input = 'true';
    mt5Input.style.flex = '1';
    mt5Input.placeholder = `سعر MT5 (${formatP(signal.currentPrice, dec)})`;
    mt5Input.value = mt5PriceInput;
    mt5Input.oninput = (e) => actions.setMt5PriceInput(e.target.value);
    const mt5Btn = el('button', isPriceBlocked ? 'btn-danger' : 'btn-primary', 'مزامنة السعر');
    mt5Btn.onclick = () => actions.syncMt5();
    mt5Row.append(mt5Input, mt5Btn);
    if (!isPriceBlocked && !isBlockedByGatekeepers) {
      const tgBtn = el('button', 'btn-outline', '✈️ إرسال لتيليجرام');
      tgBtn.onclick = () => actions.sendTelegram();
      mt5Row.appendChild(tgBtn);
    }
    execCard.appendChild(mt5Row);
    container.appendChild(execCard);

    // 5. Compact Dual Gauges & Deep Market Power Cards (hidden when Gatekeepers block)
    if (!isPriceBlocked && !isBlockedByGatekeepers) {
      const gaugesGrid = el('div', 'grid-2');
      const ind = signal.indicators;

      const adxCard = el('div', 'card');
      adxCard.appendChild(el('div', 'row-between')).append(el('span', 'badge teal', 'ADX'), el('span', 'section-title', 'قوة الترند'));
      const adxCanvas = el('canvas');
      adxCanvas.style.width = '100%';
      adxCanvas.style.height = '76px';
      adxCard.appendChild(adxCanvas);
      adxCard.appendChild(el('div', 'metric-value num', `${Math.round(ind.adx14)} — ${ind.adxLabelArabic}`)).style.textAlign = 'center';

      const fgCard = el('div', 'card');
      fgCard.appendChild(el('div', 'row-between')).append(el('span', 'badge gold', 'F&G'), el('span', 'section-title', 'الخوف والطمع'));
      const fgCanvas = el('canvas');
      fgCanvas.style.width = '100%';
      fgCanvas.style.height = '76px';
      fgCard.appendChild(fgCanvas);
      fgCard.appendChild(el('div', 'metric-value num', `${ind.fearGreedScore} — ${ind.fearGreedLabelArabic}`)).style.textAlign = 'center';

      gaugesGrid.append(adxCard, fgCard);
      container.appendChild(gaugesGrid);

      const adxCol = ind.adx14 >= 35 ? '#22F5A8' : ind.adx14 >= 22 ? '#1FF2CC' : '#FFC145';
      const fgCol = ind.fearGreedScore >= 65 ? '#22F5A8' : ind.fearGreedScore >= 42 ? '#FFC145' : '#FF596B';
      window.SamerCharts.drawSemiGauge(adxCanvas, ind.adx14, adxCol);
      window.SamerCharts.drawSemiGauge(fgCanvas, ind.fearGreedScore, fgCol);

      // 5B. Deep Market Power Features (Pulse Meter, Multi-Dimensional Prediction, Kinetic Memory)
      renderDeepMarketPowerCards(container, state);
    }

    // 6. Quick Preview Candlestick Chart
    if (candles && candles.length > 0) {
      const chartCard = el('div', 'card');
      const chartHdr = el('div', 'row-between');
      chartHdr.appendChild(el('div', 'section-title', '🕯️ حركة السعر والمتوسطات (EMA20 / EMA50)'));
      const fullChartBtn = el('button', 'btn-outline', 'فتح شارت كامل');
      fullChartBtn.onclick = () => actions.navigate('live_chart');
      chartHdr.appendChild(fullChartBtn);
      chartCard.appendChild(chartHdr);

      const tip = el('div', 'muted num', 'مرر المؤشر على الشموع لقراءة التفاصيل');
      tip.style.margin = '6px 0';
      const cCanvas = el('canvas');
      cCanvas.style.width = '100%';
      cCanvas.style.height = '240px';
      cCanvas.style.borderRadius = '12px';
      chartCard.append(tip, cCanvas);
      container.appendChild(chartCard);
      window.SamerCharts.drawCandlestickChart(cCanvas, candles, signal, tip);
    }
  }

  function renderLiveChart(container, state, actions) {
    container.replaceChildren();
    const { signal, candles, eagleEyeEnabled, darkPoolZones } = state;
    if (!signal) {
      container.appendChild(el('div', 'card', 'قم بتوليد إشارة لعرض الشارت التفاعلي والمؤشرات.'));
      return;
    }
    const dec = signal.instrument.decimals;
    const ind = signal.indicators;

    const chartCard = el('div', 'card glow');
    const hdr = el('div', 'row-between');
    hdr.appendChild(el('div', 'section-title', `🕯️ الشارت الحي: ${signal.instrument.symbol} (${signal.timeframe.shortLabel})`));
    const eyeBtn = el('button', `btn-outline ${eagleEyeEnabled ? 'active' : ''}`, eagleEyeEnabled ? '🦅 عين الصقر X-Ray (مُفعّل)' : '🦅 عين الصقر (X-Ray)');
    eyeBtn.onclick = () => actions.toggleEagleEye();
    hdr.appendChild(eyeBtn);
    chartCard.appendChild(hdr);

    if (eagleEyeEnabled) {
      const zones = darkPoolZones || [];
      const banner = el('div', 'card');
      banner.style.margin = '8px 0';
      banner.style.borderColor = '#38BDF8';
      banner.style.background = '#0E1932';
      banner.appendChild(
        el(
          'div',
          'badge',
          `🦅 الأشعة السينية: ${zones.length} جيوب سيولة Dark Pools (${zones.map((z) => formatP(z.centerPrice, dec)).join(' • ') || 'قيد المسح'})`
        )
      );
      chartCard.appendChild(banner);
    }

    const tip = el('div', 'muted num', 'حرك الماوس فوق الشموع لعرض الافتتاح والإغلاق والأعلى والأدنى');
    tip.style.margin = '8px 0';
    const canvas = el('canvas');
    canvas.style.width = '100%';
    canvas.style.height = '340px';
    canvas.style.borderRadius = '14px';
    chartCard.append(tip, canvas);
    container.appendChild(chartCard);
    window.SamerCharts.drawCandlestickChart(canvas, candles, signal, tip, {
      eagleEyeEnabled,
      darkPoolZones: darkPoolZones || []
    });

    const metricsCard = el('div', 'card');
    metricsCard.appendChild(el('div', 'section-title', 'المؤشرات الفنية ومستويات الارتكاز'));
    const g = el('div', 'grid-4');
    g.style.marginTop = '10px';
    [
      ['RSI (14)', ind.rsi14.toFixed(1)],
      ['MACD', ind.macdLine.toFixed(4)],
      ['ADX (14)', ind.adx14.toFixed(1)],
      ['ATR (14)', formatP(ind.atr14, dec)],
      ['EMA 20', formatP(ind.ema20, dec)],
      ['EMA 50', formatP(ind.ema50, dec)],
      ['EMA 200', formatP(ind.ema200, dec)],
      ['Pivot PP', formatP(ind.pivots.pivot, dec)],
      ['مقاومة R1', formatP(ind.pivots.r1, dec)],
      ['دعم S1', formatP(ind.pivots.s1, dec)],
      ['مقاومة R2', formatP(ind.pivots.r2, dec)],
      ['دعم S2', formatP(ind.pivots.s2, dec)]
    ].forEach(([lbl, val]) => {
      const mb = el('div', 'metric-box');
      mb.appendChild(el('div', 'metric-label', lbl));
      mb.appendChild(el('div', 'metric-value num', val));
      g.appendChild(mb);
    });
    metricsCard.appendChild(g);
    container.appendChild(metricsCard);

    // Active Trading Sessions
    const utcH = new Date().getUTCHours();
    const sessions = [
      ['سيدني', utcH >= 21 || utcH < 6, '21:00 - 06:00 UTC'],
      ['طوكيو', utcH >= 0 && utcH < 9, '00:00 - 09:00 UTC'],
      ['لندن', utcH >= 7 && utcH < 16, '07:00 - 16:00 UTC'],
      ['نيويورك', utcH >= 12 && utcH < 21, '12:00 - 21:00 UTC']
    ];
    const sessCard = el('div', 'card');
    sessCard.appendChild(el('div', 'section-title', `🕒 جلسات التداول العالمية (${utcH}:00 GMT)`));
    const sg = el('div', 'grid-4');
    sg.style.marginTop = '10px';
    sessions.forEach(([name, open, hrs]) => {
      const box = el('div', 'metric-box');
      box.appendChild(el('div', 'section-title', name));
      box.appendChild(el('div', `badge ${open ? 'bull' : ''}`, open ? 'مفتوحة الآن' : 'مغلقة'));
      box.appendChild(el('div', 'muted num', hrs));
      sg.appendChild(box);
    });
    sessCard.appendChild(sg);
    container.appendChild(sessCard);
  }

  function renderCurrencyStrength(container, state, actions) {
    container.replaceChildren();
    const { currencyStrength } = state;

    const topCard = el('div', 'card glow');
    const hdr = el('div', 'row-between');
    hdr.appendChild(el('div', 'section-title', '💱 لوحة قوة العملات الـ 8 والأزواج الذكية'));
    const refBtn = el('button', 'btn-outline', '🔄 تحديث القوة');
    refBtn.onclick = () => actions.loadCurrencyStrength();
    hdr.appendChild(refBtn);
    topCard.appendChild(hdr);
    container.appendChild(topCard);

    if (!currencyStrength) {
      container.appendChild(el('div', 'card', '📡 جاري حساب قوة العملات الثماني خلال 48 ساعة...'));
      return;
    }

    // 8 Ranked Currencies with colored bars
    const rankCard = el('div', 'card');
    rankCard.appendChild(el('div', 'section-title', 'ترتيب العملات من الأقوى إلى الأضعف'));
    const listWrap = el('div');
    listWrap.style.marginTop = '10px';
    currencyStrength.ranking.forEach((item) => {
      const row = el('div', 'filter-row');
      const left = el('div');
      left.style.width = '130px';
      left.appendChild(el('strong', 'num', `${item.currency} `));
      left.appendChild(el('span', 'muted', item.arabicName));

      const barTrack = el('div', 'progress-track');
      barTrack.style.flex = '1';
      barTrack.style.margin = '0 12px';
      const fill = el('div', 'progress-fill');
      const pctW = Math.max(8, Math.round(((item.normalizedScore + 1) / 2) * 100));
      fill.style.width = `${pctW}%`;
      fill.style.background = item.percentChange >= 0 ? '#22F5A8' : '#FF596B';
      barTrack.appendChild(fill);

      const right = el('span', 'num', `${item.percentChange >= 0 ? '+' : ''}${item.percentChange.toFixed(2)}%`);
      right.style.color = item.percentChange >= 0 ? '#22F5A8' : '#FF596B';
      right.style.fontWeight = '800';
      row.append(left, barTrack, right);
      listWrap.appendChild(row);
    });
    rankCard.appendChild(listWrap);
    container.appendChild(rankCard);

    // Smart Pairs
    const smartCard = el('div', 'card');
    smartCard.appendChild(el('div', 'section-title', '✨ الأزواج الذكية المقترحة (Smart Pairs)'));
    const spGrid = el('div', 'grid-2');
    spGrid.style.marginTop = '10px';
    currencyStrength.smartPairs.forEach((sp) => {
      const box = el('div', 'metric-box');
      box.style.cursor = 'pointer';
      box.onclick = () => {
        actions.selectInstrument(sp.pairSymbol);
        actions.navigate('signal_engine');
      };
      box.appendChild(el('div', 'section-title num', sp.pairSymbol));
      box.appendChild(el('div', 'muted', sp.summaryArabic));
      box.appendChild(el('span', `badge ${sp.aiAgrees ? 'bull' : 'gold'}`, sp.aiAgrees ? 'توافق AI مؤكد' : 'فرصة تباين'));
      spGrid.appendChild(box);
    });
    smartCard.appendChild(spGrid);
    container.appendChild(smartCard);

    // Strength Flow 48H Line Chart
    const flowCard = el('div', 'card');
    flowCard.appendChild(el('div', 'section-title', '📈 تدفق قوة العملات (Strength Flow 48H)'));
    const canvas = el('canvas');
    canvas.style.width = '100%';
    canvas.style.height = '210px';
    canvas.style.marginTop = '10px';
    canvas.style.borderRadius = '12px';
    flowCard.appendChild(canvas);
    container.appendChild(flowCard);
    window.SamerCharts.drawStrengthFlowChart(canvas, currencyStrength.ranking);
  }

  function renderNewsImpact(container, state, actions) {
    container.replaceChildren();
    const { newsState } = state;

    const hdrCard = el('div', 'card glow');
    const hdr = el('div', 'row-between');
    hdr.appendChild(el('div', 'section-title', '📰 تأثير الأخبار المتقدم والمفكرة الاقتصادية'));
    const refBtn = el('button', 'btn-outline', '🔄 فحص الأخبار');
    refBtn.onclick = () => actions.refreshNews();
    hdr.appendChild(refBtn);
    hdrCard.appendChild(hdr);
    if (newsState) {
      hdrCard.appendChild(el('p', '', `${newsState.headlineArabic} — ${newsState.detailArabic}`));
    }
    container.appendChild(hdrCard);

    const adv = newsState?.advancedImpact;
    if (adv) {
      if (adv.featuredEvent) {
        const featCard = el('div', 'card amber');
        featCard.appendChild(el('div', 'section-title', `الخبر الأبرز: ${adv.featuredEvent.currency} — ${adv.featuredEvent.title}`));
        featCard.appendChild(
          el('div', 'muted num', `الموعد: ${adv.featuredEvent.timeLabel} | المتوقع: ${adv.featuredEvent.forecast} | السابق: ${adv.featuredEvent.previous}`)
        );
        container.appendChild(featCard);
      }

      // Expected moves per pair
      const moveCard = el('div', 'card');
      moveCard.appendChild(el('div', 'section-title', 'الحركة المتوقعة للأزواج وقت الخبر'));
      const mg = el('div', 'grid-3');
      mg.style.marginTop = '10px';
      (adv.expectedMoves || []).forEach((m) => {
        const mb = el('div', 'metric-box');
        mb.appendChild(el('div', 'metric-label num', m.symbol));
        mb.appendChild(el('div', 'metric-value num', `${m.minMoveText} - ${m.maxMoveText}`));
        mg.appendChild(mb);
      });
      moveCard.appendChild(mg);
      container.appendChild(moveCard);

      // Reaction history bar chart
      if (adv.reactionHistory && adv.reactionHistory.length > 0) {
        const reactCard = el('div', 'card');
        reactCard.appendChild(el('div', 'section-title', 'سجل ردة فعل السعر التاريخية (Reaction History)'));
        const canvas = el('canvas');
        canvas.style.width = '100%';
        canvas.style.height = '190px';
        canvas.style.marginTop = '10px';
        canvas.style.borderRadius = '12px';
        reactCard.appendChild(canvas);
        container.appendChild(reactCard);
        window.SamerCharts.drawNewsReactionChart(canvas, adv.reactionHistory);
      }
    }

    if (newsState?.upcomingEvents?.length) {
      const calCard = el('div', 'card');
      calCard.appendChild(el('div', 'section-title', 'أجندة الأسبوع الاقتصادية'));
      const list = el('div');
      list.style.marginTop = '10px';
      newsState.upcomingEvents.slice(0, 12).forEach((ev) => {
        const row = el('div', 'filter-row');
        const info = el('div');
        info.appendChild(el('strong', '', `${ev.currency}: ${ev.title}`));
        info.appendChild(el('div', 'muted num', `${ev.timeLabel} • متوقع ${ev.forecast}`));
        const badge = el('span', `badge ${ev.impact === 'HIGH' ? 'bear' : ev.impact === 'MEDIUM' ? 'amber' : ''}`, ev.impact);
        row.append(info, badge);
        list.appendChild(row);
      });
      calCard.appendChild(list);
      container.appendChild(calCard);
    }
  }

  function renderDeepMarketPowerCards(container, state) {
    const { smartMoneyPulse, multiDimPrediction, kineticMemoryMatch, sciFi } = state;
    if (!smartMoneyPulse && !multiDimPrediction && !kineticMemoryMatch) return;

    // 1. The Pulse Meter (0-100)
    if (smartMoneyPulse) {
      const pScore = smartMoneyPulse.pulseScore;
      const pAccent = pScore >= 65 ? '#22F5A8' : pScore <= 35 ? '#FF596B' : '#FFC145';
      const pCard = el('div', 'card');
      pCard.style.borderColor = pAccent;
      const pHdr = el('div', 'row-between');
      const pLeft = el('div');
      pLeft.appendChild(el('div', 'section-title', '⚡ مقياس نبض الأموال الذكية (The Pulse Meter)'));
      pLeft.appendChild(el('div', 'muted', smartMoneyPulse.labelArabic));
      pHdr.appendChild(pLeft);
      pHdr.appendChild(el('span', `badge ${pScore >= 65 ? 'bull' : pScore <= 35 ? 'bear' : 'amber'} num`, `${pScore} / 100`));
      pCard.appendChild(pHdr);

      const pulseCanvas = el('canvas');
      pulseCanvas.style.width = '100%';
      pulseCanvas.style.height = '114px';
      pCard.appendChild(pulseCanvas);

      const pSplits = el('div', 'grid-2');
      const buyBox = el('div', 'metric-box');
      buyBox.append(el('div', 'metric-label', 'ضغط شراء الحيتان'), el('div', 'metric-value num', `${smartMoneyPulse.buyingPressurePercent}%`));
      buyBox.querySelector('.metric-value').style.color = '#22F5A8';
      const sellBox = el('div', 'metric-box');
      sellBox.append(el('div', 'metric-label', 'ضغط بيع الحيتان'), el('div', 'metric-value num', `${smartMoneyPulse.sellingPressurePercent}%`));
      sellBox.querySelector('.metric-value').style.color = '#FF596B';
      pSplits.append(buyBox, sellBox);
      pCard.appendChild(pSplits);

      const pDetail = el('div', 'muted', smartMoneyPulse.detailArabic);
      pDetail.style.marginTop = '8px';
      pCard.appendChild(pDetail);
      container.appendChild(pCard);

      window.SamerCharts.drawPulseMeterCanvas(pulseCanvas, pScore);
    }

    // 2. Multi-Dimensional Prediction
    if (multiDimPrediction) {
      const md = multiDimPrediction;
      const mdCard = el('div', 'card glow');
      const mdHdr = el('div', 'row-between');
      mdHdr.appendChild(el('div', 'section-title', '🧭 التنبؤ متعدد الأبعاد (Multi-Dimensional)'));
      mdHdr.appendChild(el('span', 'badge gold num', md.symbol));
      mdCard.appendChild(mdHdr);

      const mdGrid = el('div', 'grid-2');
      mdGrid.style.marginTop = '8px';
      const targetBox = el('div', 'metric-box');
      targetBox.append(
        el('div', 'metric-label', 'السعر المستهدف'),
        el('div', 'metric-value num', formatP(md.targetPrice, md.decimals))
      );
      targetBox.querySelector('.metric-value').style.color = '#22F5A8';

      const etaBox = el('div', 'metric-box');
      etaBox.append(
        el('div', 'metric-label', 'الزمن المتوقع للوصول'),
        el('div', 'metric-value', md.etaDisplayArabic)
      );
      etaBox.querySelector('.metric-value').style.color = '#1FF2CC';
      mdGrid.append(targetBox, etaBox);
      mdCard.appendChild(mdGrid);

      const pbBox = el('div', 'metric-box');
      pbBox.style.marginTop = '8px';
      pbBox.style.textAlign = 'right';
      const pbCol = md.pullbackProbabilityPercent >= 62 ? '#FF596B' : md.pullbackProbabilityPercent >= 40 ? '#FFC145' : '#22F5A8';
      const pbTop = el('div', 'row-between');
      pbTop.appendChild(el('strong', '', 'احتمال التصحيح قبل بلوغ الهدف'));
      const pbPct = el('strong', 'num', `${md.pullbackProbabilityPercent}%`);
      pbPct.style.color = pbCol;
      pbTop.appendChild(pbPct);
      pbBox.append(pbTop, el('div', 'muted', md.pullbackDetailArabic));
      mdCard.appendChild(pbBox);
      container.appendChild(mdCard);
    }

    // 3. Kinetic Memory
    if (kineticMemoryMatch) {
      const km = kineticMemoryMatch;
      const kmCard = el('div', 'card');
      kmCard.style.borderColor = '#FFD166';
      const kmHdr = el('div', 'row-between');
      const kmLeft = el('div');
      kmLeft.appendChild(el('div', 'section-title', '🧠 الذاكرة الحركية للأنماط (Kinetic Memory)'));
      kmLeft.appendChild(el('div', 'muted', `مقارنة مع ${(sciFi?.kineticPatterns || []).length} أنماط محفوظة + الشارت`));
      kmHdr.appendChild(kmLeft);
      kmHdr.appendChild(el('span', 'badge gold num', `تطابق ${km.similarityPercent}%`));
      kmCard.appendChild(kmHdr);

      const kmBox = el('div', 'metric-box');
      kmBox.style.marginTop = '8px';
      kmBox.style.textAlign = 'right';
      kmBox.style.borderColor = km.isBullishMove ? '#22F5A8' : '#FF596B';
      kmBox.appendChild(el('strong', '', km.summaryMessageArabic));
      const kmSub = el('div', 'muted', `${km.isBullishMove ? '📈 اتجاه تاريخي صاعد' : '📉 اتجاه تاريخي هابط'} • ${km.isFromStoredMemory ? 'من الذاكرة الدائمة' : 'من تاريخ الشارت'}`);
      kmSub.style.marginTop = '4px';
      kmBox.appendChild(kmSub);
      kmCard.appendChild(kmBox);
      container.appendChild(kmCard);
    }
  }

  function renderLiveEightGatekeepersBoard(signal) {
    const passed = signal?.safetyPassedCount ?? 0;
    const total = signal?.safetyFilters?.length || 5;
    const isBlocked = Boolean(signal?.isBlockedByGatekeepers || signal?.gatekeeperStatus === 'BLOCKED' || passed <= 2);
    const isWarning = !isBlocked && (signal?.gatekeeperStatus === 'WARNING' || passed === 4);
    const isMediumRisk = !isBlocked && (signal?.gatekeeperStatus === 'MEDIUM_RISK' || passed === 3);

    const card = el('div', `card ${isBlocked ? 'bearish' : isWarning || isMediumRisk ? 'amber' : 'glow'}`);
    card.dataset.liveFilterBoard = 'true';
    const hdr = el('div', 'row-between');
    hdr.appendChild(el('div', 'section-title', '🛡️ لوحة الفلاتر الحية • 5 فلاتر أساسية (24/7)'));
    const statusLabel = isBlocked
      ? `${passed}/${total} محجوب`
      : isWarning
      ? `${passed}/${total} تنبيه`
      : isMediumRisk
      ? `${passed}/${total} مخاطرة متوسطة`
      : `${passed}/${total} نظيف`;
    hdr.appendChild(el('span', `badge ${isBlocked ? 'bear' : isWarning || isMediumRisk ? 'amber' : 'bull'} num`, statusLabel));
    card.appendChild(hdr);
    card.appendChild(
      el(
        'p',
        'muted',
        '5/5 = إشارة نظيفة • 4/5 = تنبيه • 3/5 = مخاطرة متوسطة (Medium Risk) • 2/5 أو أقل = حجب • مفتوح في العطلة 24/7.'
      )
    );

    if (signal?.safetyFilters?.length) {
      signal.safetyFilters.forEach((f) => {
        const row = el('div', 'filter-row');
        const left = el('div');
        left.appendChild(el('strong', '', `${f.id}. ${f.nameArabic}`));
        const right = el('span', `badge ${f.passed ? 'bull' : 'bear'}`, `${f.passed ? '✅' : '❌'} ${f.detailArabic}`);
        row.append(left, right);
        card.appendChild(row);
      });
    } else {
      card.appendChild(el('div', 'muted', 'جاري فحص الفلاتر الأساسية الخمسة...'));
    }
    return card;
  }

  return {
    renderSignalEngine,
    renderLiveChart,
    renderCurrencyStrength,
    renderNewsImpact,
    renderDeepMarketPowerCards,
    renderLiveEightGatekeepersBoard
  };
})();
