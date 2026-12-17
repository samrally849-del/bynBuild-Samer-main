'use strict';

(function () {
  function el(tag, className, text) {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (text !== undefined && text !== null) node.textContent = text;
    return node;
  }

  function renderStatCell(label, val, color) {
    const box = el('div', 'metric-box');
    box.appendChild(el('div', 'metric-label', label));
    const v = el('div', 'metric-value num', String(val));
    if (color) v.style.color = color;
    box.appendChild(v);
    return box;
  }

  function renderAgentCard({ agent, stats, stakeUsd, accentColor, subtitle, freqLabel, actions }) {
    const card = el('div', 'card');
    card.style.borderColor = agent?.isRunning ? accentColor : '#233240';

    const top = el('div', 'row-between');
    const left = el('div');
    const title = el('div', 'section-title', `⚡ ${agent?.titleArabic || ''}`);
    title.style.color = accentColor;
    left.appendChild(title);
    left.appendChild(el('div', 'muted', subtitle));
    top.appendChild(left);

    const statusBadgeClass =
      agent?.status === 'SCANNING'
        ? 'teal'
        : agent?.status === 'IN_TRADE'
        ? 'gold'
        : agent?.status === 'ERROR'
        ? 'bear'
        : '';
    top.appendChild(el('span', `badge ${statusBadgeClass}`, agent?.statusLabelArabic || 'متوقف'));
    card.appendChild(top);

    const subRow = el('div', 'row-between');
    subRow.style.margin = '8px 0';
    subRow.appendChild(el('span', 'muted', freqLabel));
    const stakeEl = el('span', 'num', `قيمة الصفقة: $${Number(stakeUsd || 1).toFixed(2)}`);
    stakeEl.style.color = accentColor;
    stakeEl.style.fontWeight = '700';
    subRow.appendChild(stakeEl);
    card.appendChild(subRow);

    const metricsGrid = el('div', 'grid-4');
    metricsGrid.style.marginBottom = '10px';
    const netPnl = Number(stats?.netPnlUsd || 0);
    const pnlStr = `${netPnl >= 0 ? '+' : ''}$${netPnl.toFixed(2)}`;
    metricsGrid.appendChild(renderStatCell('الصفقات', stats?.totalTrades ?? 0, '#F4F7FA'));
    metricsGrid.appendChild(renderStatCell('الربح', stats?.wins ?? 0, '#22F5A8'));
    metricsGrid.appendChild(renderStatCell('الخسارة', stats?.losses ?? 0, '#FF596B'));
    metricsGrid.appendChild(renderStatCell('P/L', pnlStr, netPnl >= 0 ? '#22F5A8' : '#FF596B'));
    card.appendChild(metricsGrid);

    const filters = Array.isArray(agent?.lastFilters) ? agent.lastFilters : [];
    if (filters.length > 0) {
      const fBox = el('div', 'card');
      fBox.style.background = '#0A0F14';
      fBox.style.padding = '10px';
      fBox.style.marginBottom = '10px';
      filters.forEach((f) => {
        const r = el('div', 'row-between');
        r.style.fontSize = '12.5px';
        r.style.marginBottom = '4px';
        const nm = el('span', '', `${f.passed ? '✅' : '❌'} ${f.nameArabic}`);
        nm.style.color = f.passed ? '#F4F7FA' : '#7F93A8';
        const dt = el('span', 'num', f.detailArabic);
        dt.style.color = f.passed ? '#22F5A8' : '#7F93A8';
        r.append(nm, dt);
        fBox.appendChild(r);
      });
      card.appendChild(fBox);
    }

    const detail = el('div', 'muted', agent?.statusDetailArabic || 'جاهز للتشغيل');
    if (agent?.status === 'ERROR') detail.style.color = '#FF596B';
    detail.style.marginBottom = '10px';
    card.appendChild(detail);

    const btnRow = el('div', 'grid-2');
    if (agent?.isRunning) {
      const stopBtn = el('button', 'btn-outline', '⏹ إيقاف الوكيل');
      stopBtn.style.borderColor = '#FF596B';
      stopBtn.style.color = '#FF596B';
      stopBtn.onclick = () => actions.stopBotAgent(agent.agentType);
      btnRow.appendChild(stopBtn);
    } else {
      const startBtn = el('button', 'btn-primary', '▶ تشغيل الوكيل');
      startBtn.style.background = accentColor;
      startBtn.style.color = '#0A0F14';
      startBtn.onclick = () => actions.startBotAgent(agent.agentType);
      btnRow.appendChild(startBtn);
    }
    const scanBtn = el('button', 'btn-outline', '🔍 فحص فوري');
    scanBtn.onclick = () => actions.scanBotAgentOnce(agent.agentType);
    btnRow.appendChild(scanBtn);
    card.appendChild(btnRow);

    return card;
  }

  function renderMultiAgentBot(container, state, actions) {
    container.replaceChildren();
    const bot = state.bot || {};
    const botSettings = bot.settings || {};
    const isLive = botSettings.accountMode === 'LIVE';
    const symbols = bot.symbols || [
      { derivSymbol: 'R_100', displayName: 'Volatility 100' },
      { derivSymbol: 'R_75', displayName: 'Volatility 75' },
      { derivSymbol: 'frxEURUSD', displayName: 'EUR/USD' },
      { derivSymbol: 'frxXAUUSD', displayName: 'XAU/USD' }
    ];

    // 1. Header & Master Control Card
    const hdr = el('div', 'card');
    if (isLive) hdr.style.borderColor = '#FF596B';
    const hTop = el('div', 'row-between');
    const hTitleWrap = el('div');
    hTitleWrap.appendChild(el('div', 'section-title', '🤖 بوت التداول متعدد الوكلاء • Deriv WebSocket'));
    hTitleWrap.appendChild(
      el('div', 'muted', 'وكيلان مستقلان يعملان بالتوازي (السكالبر 5m + متداول السوينغ 15m) مع قاعدة بيانات SQLite وتيليجرام')
    );
    hTop.appendChild(hTitleWrap);
    hTop.appendChild(el('span', `badge ${isLive ? 'bear' : 'bull'}`, isLive ? 'LIVE حقيقي' : 'DEMO تجريبي'));
    hdr.appendChild(hTop);

    const ctrlGrid = el('div', 'grid-2');
    ctrlGrid.style.margin = '12px 0';

    const modeBox = el('label', 'filter-row');
    modeBox.style.borderColor = isLive ? '#FF596B' : '#233240';
    modeBox.appendChild(
      el('span', '', isLive ? 'الوضع الحالي: LIVE حقيقي (تنفيذ فعلي)' : 'الوضع الحالي: DEMO تجريبي (آمن)')
    );
    const modeChk = el('input');
    modeChk.type = 'checkbox';
    modeChk.checked = isLive;
    modeChk.onchange = (e) => actions.toggleBotDemoLive(e.target.checked);
    modeBox.appendChild(modeChk);

    const symSelect = el('select', 'select-field');
    symbols.forEach((s) => {
      const opt = el('option', '', `${s.displayName} (${s.derivSymbol})`);
      opt.value = s.derivSymbol;
      if (s.derivSymbol === (botSettings.derivSymbol || 'R_100')) opt.selected = true;
      symSelect.appendChild(opt);
    });
    symSelect.onchange = (e) => actions.selectBotSymbol(e.target.value);
    ctrlGrid.append(modeBox, symSelect);
    hdr.appendChild(ctrlGrid);

    const masterBtns = el('div', 'grid-4');
    const startBoth = el('button', 'btn-primary', '▶ تشغيل الوكيلين');
    startBoth.onclick = () => actions.startBotAgent('BOTH');

    const stopBoth = el('button', 'btn-outline', '⏹ إيقاف الكل');
    stopBoth.style.borderColor = '#FF596B';
    stopBoth.style.color = '#FF596B';
    stopBoth.onclick = () => actions.stopBotAgent('BOTH');

    const verifyBtn = el('button', 'btn-outline', '🛡️ فحص حساب Deriv');
    verifyBtn.onclick = () => actions.verifyBotAccount();

    const goSettingsBtn = el('button', 'btn-outline', '⚙️ إعدادات التوكن');
    goSettingsBtn.onclick = () => actions.navigate('settings');

    masterBtns.append(startBoth, stopBoth, verifyBtn, goSettingsBtn);
    hdr.appendChild(masterBtns);

    if (bot.accountMessage) {
      const accMsg = el('div', `card ${bot.accountInfo ? 'bullish' : 'amber'}`, bot.accountMessage);
      accMsg.style.marginTop = '10px';
      hdr.appendChild(accMsg);
    }
    container.appendChild(hdr);

    // 1B. Autonomous AI Agent Card (24/7 Demo-First + Risk Guard + Win Streak Scaling)
    const lossGuard = bot.dailyLossGuard || {};
    const streak = bot.winStreakScaling || {};
    const autoAgent = bot.agents?.autonomous || {};
    const autoCard = el('div', `card ${lossGuard.isHalted ? 'bearish' : bot.autonomousModeEnabled ? 'bullish' : 'glow'}`);
    autoCard.style.marginTop = '12px';
    const autoTop = el('div', 'row-between');
    const autoLeft = el('div');
    autoLeft.appendChild(el('div', 'section-title', '🧠 الوكيل المستقل 24/7 • Autonomous AI Manager'));
    autoLeft.appendChild(
      el(
        'div',
        'muted',
        'يراقب 8 فلاتر تلقائياً (DEMO أولاً)، ينقل الوقف للتعادل Break-Even ويغلق مبكراً عند الانعكاس.'
      )
    );
    autoTop.appendChild(autoLeft);
    autoTop.appendChild(
      el(
        'span',
        `badge ${lossGuard.isHalted ? 'bear' : bot.autonomousModeEnabled ? 'bull' : 'gold'}`,
        lossGuard.isHalted ? 'مقفول 24 ساعة 🛑' : bot.autonomousModeEnabled ? 'نشط 24/7 (DEMO أولاً)' : 'متوقف'
      )
    );
    autoCard.appendChild(autoTop);

    const autoToggleRow = el('label', 'filter-row');
    autoToggleRow.style.marginTop = '10px';
    autoToggleRow.appendChild(
      el(
        'span',
        '',
        bot.autonomousModeEnabled
          ? 'تشغيل الوكيل المستقل 24/7 (يفضّل DEMO أولاً)'
          : 'تفعيل الوكيل المستقل 24/7 (يفتح الصفقات تلقائياً على DEMO)'
      )
    );
    const autoChk = el('input');
    autoChk.type = 'checkbox';
    autoChk.checked = Boolean(bot.autonomousModeEnabled);
    autoChk.onchange = (e) => actions.toggleAutonomousMode(e.target.checked);
    autoToggleRow.appendChild(autoChk);
    autoCard.appendChild(autoToggleRow);

    const riskGrid = el('div', 'grid-2');
    riskGrid.style.marginTop = '10px';

    const guardBox = el('div', `card ${lossGuard.isHalted ? 'bearish' : ''}`);
    guardBox.style.background = '#0A0F14';
    guardBox.appendChild(el('strong', '', '🛡️ قاطع الخسارة اليومي (5%)'));
    guardBox.appendChild(
      el(
        'div',
        'muted',
        lossGuard.statusDetailArabic || 'خسارة اليوم 0.0% من حد 5%'
      )
    );
    if (lossGuard.isHalted) {
      const unlockBtn = el('button', 'btn-outline', '🔓 فك الحظر اليدوي');
      unlockBtn.style.marginTop = '8px';
      unlockBtn.style.borderColor = '#FFD166';
      unlockBtn.style.color = '#FFD166';
      unlockBtn.onclick = () => actions.unlockDailyLossGuard();
      guardBox.appendChild(unlockBtn);
    }

    const streakBox = el('div', `card ${streak.isBoostActive ? 'bullish' : ''}`);
    streakBox.style.background = '#0A0F14';
    streakBox.appendChild(
      el('strong', '', `📈 مضاعفة سلسلة الانتصارات (${streak.multiplier || 1}x)`)
    );
    streakBox.appendChild(
      el('div', 'muted', streak.summaryArabic || 'الربح المتتالي الحالي: 0/3 (المضاعفة 1.5x عند 3 انتصارات)')
    );
    riskGrid.append(guardBox, streakBox);
    autoCard.appendChild(riskGrid);

    const autoFoot = el('div', 'row-between');
    autoFoot.style.marginTop = '10px';
    autoFoot.appendChild(
      el('span', 'muted', autoAgent.statusDetailArabic || 'جاهز لفحص التطابق الـ 8 والإدارة التلقائية')
    );
    const autoScanBtn = el('button', 'btn-outline', '🔍 فحص 8 شروط الآن');
    autoScanBtn.onclick = () => actions.scanBotAgentOnce('AUTONOMOUS');
    autoFoot.appendChild(autoScanBtn);
    autoCard.appendChild(autoFoot);
    container.appendChild(autoCard);

    // 2. Two Agent Cards (Scalper 5m + Swing 15m)
    const agentsGrid = el('div', 'grid-2');
    agentsGrid.style.margin = '12px 0';
    agentsGrid.appendChild(
      renderAgentCard({
        agent: bot.agents?.scalper || { agentType: 'SCALPER', titleArabic: 'الوكيل 1 • السكالبر', timeframe: '5m' },
        stats: bot.stats?.scalper || {},
        stakeUsd: streak.effectiveScalperStakeUsd ?? botSettings.scalperStakeUsd ?? 1.0,
        accentColor: '#1FF2CC',
        subtitle: 'فريم 5m • زخم سريع + شمعة قوية + منع اختراق كاذب',
        freqLabel: 'تكرار عالٍ • مبلغ منخفض',
        actions
      })
    );
    agentsGrid.appendChild(
      renderAgentCard({
        agent: bot.agents?.swing || { agentType: 'SWING', titleArabic: 'الوكيل 2 • متداول السوينغ', timeframe: '15m' },
        stats: bot.stats?.swing || {},
        stakeUsd: streak.effectiveSwingStakeUsd ?? botSettings.swingStakeUsd ?? 5.0,
        accentColor: '#FFD166',
        subtitle: 'فريم 15m • اتجاه EMA 200 + ADX ≥ 18 + صائد السيولة',
        freqLabel: 'تكرار أقل • مبلغ أعلى',
        actions
      })
    );
    container.appendChild(agentsGrid);

    // 2B. Learning from Mistakes Card
    const lessons = Array.isArray(bot.lessons) ? bot.lessons : [];
    const lessonsCard = el('div', 'card');
    lessonsCard.style.marginBottom = '12px';
    const lTop = el('div', 'row-between');
    const lLeft = el('div');
    lLeft.appendChild(el('div', 'section-title', `🎓 التعلم من الأخطاء (${lessons.length})`));
    lLeft.appendChild(el('div', 'muted', 'يحلل بيست سياق كل صفقة خاسرة ويحفظ درساً عملياً لتفادي تكرار الخطأ.'));
    lTop.appendChild(lLeft);
    if (lessons.length > 0) {
      const clrL = el('button', 'btn-outline', '🗑️ مسح الدروس');
      clrL.onclick = () => actions.clearBotLessons();
      lTop.appendChild(clrL);
    }
    lessonsCard.appendChild(lTop);
    if (lessons.length === 0) {
      lessonsCard.appendChild(el('div', 'muted', 'لا توجد دروس خسائر مسجلة بعد — سجل نظيف حتى الآن.'));
    } else {
      lessons.slice(0, 6).forEach((ls) => {
        const lRow = el('div', 'card amber');
        lRow.style.marginTop = '8px';
        lRow.appendChild(
          el('div', 'muted num', `${ls.symbol} • ${ls.contractType} • ${ls.category} • ${ls.timestampLabel || ''}`)
        );
        lRow.appendChild(el('strong', '', ls.lessonArabic));
        lessonsCard.appendChild(lRow);
      });
    }
    container.appendChild(lessonsCard);

    // 3. Trade Log Table Card
    const logCard = el('div', 'card');
    const logTop = el('div', 'row-between');
    const allTrades = Array.isArray(bot.trades) ? bot.trades : [];
    const logLeft = el('div');
    logLeft.appendChild(el('div', 'section-title', `📜 سجل الصفقات (SQLite Database • ${allTrades.length})`));
    logLeft.appendChild(el('div', 'muted', 'يتم حفظ كل صفقة فتحاً وإغلاقاً تلقائياً مع إشعارات Telegram'));
    logTop.appendChild(logLeft);

    if (allTrades.length > 0) {
      const clearBtn = el('button', 'btn-outline', '🗑️ مسح السجل');
      clearBtn.style.borderColor = '#FF596B';
      clearBtn.style.color = '#FF596B';
      clearBtn.onclick = () => actions.clearBotTrades();
      logTop.appendChild(clearBtn);
    }
    logCard.appendChild(logTop);

    const filterBar = el('div', 'chips-scroll');
    filterBar.style.margin = '10px 0';
    const currentFilter = bot.tradeLogFilter || 'ALL';
    [
      ['ALL', 'الكل'],
      ['AUTONOMOUS', 'المستقل 24/7'],
      ['SCALPER', 'السكالبر 5m'],
      ['SWING', 'السوينغ 15m']
    ].forEach(([k, lbl]) => {
      const b = el('button', `tf-chip ${currentFilter === k ? 'active' : ''}`, lbl);
      b.onclick = () => actions.setBotTradeFilter(k);
      filterBar.appendChild(b);
    });
    logCard.appendChild(filterBar);

    const visibleTrades =
      currentFilter === 'ALL' ? allTrades : allTrades.filter((t) => t.agentType === currentFilter);

    if (visibleTrades.length === 0) {
      logCard.appendChild(
        el('div', 'muted', 'لا توجد صفقات مسجلة حتى الآن. أدخل Deriv App ID و API Token في الإعدادات ثم اضغط تشغيل الوكيلين.')
      );
    } else {
      const wrap = el('div', 'trade-table-wrap');
      const tbl = el('table', 'trade-table');
      const thead = document.createElement('thead');
      const trH = document.createElement('tr');
      ['الوقت', 'الوكيل', 'الوضع', 'الزوج', 'النوع', 'المبلغ', 'الدخول', 'الإغلاق', 'الحالة', 'P/L', 'رقم العقد'].forEach(
        (h) => trH.appendChild(el('th', '', h))
      );
      thead.appendChild(trH);
      tbl.appendChild(thead);

      const tbody = document.createElement('tbody');
      visibleTrades.forEach((tr) => {
        const row = document.createElement('tr');
        const dt = new Date(Number(tr.openedAtMs || Date.now())).toLocaleTimeString('en-GB', {
          hour: '2-digit',
          minute: '2-digit',
          second: '2-digit'
        });
        row.appendChild(el('td', 'num', dt));
        const agCell = el('td', '', tr.agentType === 'SCALPER' ? 'Scalper 5m' : 'Swing 15m');
        agCell.style.color = tr.agentType === 'SCALPER' ? '#1FF2CC' : '#FFD166';
        agCell.style.fontWeight = '700';
        row.appendChild(agCell);

        row.appendChild(el('td', '', tr.accountMode || 'DEMO'));
        row.appendChild(el('td', '', tr.symbol));

        const typeCell = el('td', '', tr.contractType);
        typeCell.style.color = tr.contractType === 'CALL' ? '#22F5A8' : '#FF596B';
        typeCell.style.fontWeight = '700';
        row.appendChild(typeCell);

        row.appendChild(el('td', 'num', `$${Number(tr.stakeUsd || 0).toFixed(2)}`));
        row.appendChild(el('td', 'num', Number(tr.entryPrice || 0).toFixed(2)));
        row.appendChild(el('td', 'num', tr.exitPrice != null ? Number(tr.exitPrice).toFixed(2) : '—'));

        const stText =
          tr.status === 'WIN' ? 'ربح ✅' : tr.status === 'LOSS' ? 'خسارة ❌' : tr.status === 'OPEN' ? 'مفتوحة' : 'خطأ';
        const stCell = el('td', '', stText);
        stCell.style.color =
          tr.status === 'WIN' ? '#22F5A8' : tr.status === 'LOSS' ? '#FF596B' : '#FFD166';
        row.appendChild(stCell);

        const pnlVal = Number(tr.pnlUsd || 0);
        const pnlCell = el(
          'td',
          'num',
          tr.status === 'OPEN' ? '—' : `${pnlVal >= 0 ? '+' : ''}$${pnlVal.toFixed(2)}`
        );
        pnlCell.style.color = tr.status === 'OPEN' ? '#7F93A8' : pnlVal >= 0 ? '#22F5A8' : '#FF596B';
        pnlCell.style.fontWeight = '700';
        row.appendChild(pnlCell);

        row.appendChild(el('td', 'num', tr.contractId || '—'));
        tbody.appendChild(row);
      });
      tbl.appendChild(tbody);
      wrap.appendChild(tbl);
      logCard.appendChild(wrap);
    }

    container.appendChild(logCard);
  }

  window.SamerScreensBot = { renderMultiAgentBot };
})();
