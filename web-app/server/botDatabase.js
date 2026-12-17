'use strict';

const fs = require('node:fs');
const path = require('node:path');
const { DatabaseSync } = require('node:sqlite');

const DEFAULT_DB_PATH = path.join(__dirname, '..', 'data', 'bot_trades.db');

function createBotDatabase(dbPath = DEFAULT_DB_PATH) {
  if (dbPath !== ':memory:') {
    fs.mkdirSync(path.dirname(dbPath), { recursive: true });
  }
  const db = new DatabaseSync(dbPath);

  db.exec(`
    CREATE TABLE IF NOT EXISTS bot_trades (
      id INTEGER PRIMARY KEY AUTOINCREMENT,
      agent_type TEXT NOT NULL,
      account_mode TEXT NOT NULL,
      symbol TEXT NOT NULL,
      deriv_symbol TEXT NOT NULL,
      timeframe TEXT NOT NULL,
      contract_type TEXT NOT NULL,
      stake_usd REAL NOT NULL,
      payout_usd REAL NOT NULL,
      entry_price REAL NOT NULL,
      exit_price REAL,
      pnl_usd REAL NOT NULL DEFAULT 0,
      status TEXT NOT NULL,
      contract_id TEXT DEFAULT '',
      filter_summary TEXT DEFAULT '',
      opened_at_ms INTEGER NOT NULL,
      closed_at_ms INTEGER
    );

    CREATE TABLE IF NOT EXISTS bot_settings (
      key TEXT PRIMARY KEY,
      value TEXT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS bot_lessons (
      id INTEGER PRIMARY KEY AUTOINCREMENT,
      symbol TEXT NOT NULL,
      contract_type TEXT NOT NULL,
      pnl_usd REAL NOT NULL DEFAULT 0,
      category TEXT NOT NULL,
      lesson_arabic TEXT NOT NULL,
      lesson_english TEXT NOT NULL,
      timestamp_label TEXT NOT NULL,
      created_at_ms INTEGER NOT NULL
    );
  `);

  const insertStmt = db.prepare(`
    INSERT INTO bot_trades (
      agent_type, account_mode, symbol, deriv_symbol, timeframe, contract_type,
      stake_usd, payout_usd, entry_price, exit_price, pnl_usd, status,
      contract_id, filter_summary, opened_at_ms, closed_at_ms
    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
  `);

  const updateOutcomeStmt = db.prepare(`
    UPDATE bot_trades
    SET status = ?, pnl_usd = ?, exit_price = ?, entry_price = COALESCE(?, entry_price), closed_at_ms = ?
    WHERE id = ?
  `);

  const listAllStmt = db.prepare(`
    SELECT * FROM bot_trades ORDER BY opened_at_ms DESC, id DESC LIMIT ?
  `);

  const clearTradesStmt = db.prepare(`DELETE FROM bot_trades`);
  const upsertSettingStmt = db.prepare(`
    INSERT INTO bot_settings (key, value) VALUES (?, ?)
    ON CONFLICT(key) DO UPDATE SET value = excluded.value
  `);
  const listSettingsStmt = db.prepare(`SELECT key, value FROM bot_settings`);

  const insertLessonStmt = db.prepare(`
    INSERT INTO bot_lessons (
      symbol, contract_type, pnl_usd, category, lesson_arabic, lesson_english, timestamp_label, created_at_ms
    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
  `);
  const listLessonsStmt = db.prepare(`
    SELECT * FROM bot_lessons ORDER BY created_at_ms DESC, id DESC LIMIT ?
  `);
  const clearLessonsStmt = db.prepare(`DELETE FROM bot_lessons`);

  function insertTrade(trade) {
    const info = insertStmt.run(
      String(trade.agentType),
      String(trade.accountMode || 'DEMO'),
      String(trade.symbol),
      String(trade.derivSymbol),
      String(trade.timeframe),
      String(trade.contractType),
      Number(trade.stakeUsd || 1),
      Number(trade.payoutUsd || 0),
      Number(trade.entryPrice || 0),
      trade.exitPrice != null ? Number(trade.exitPrice) : null,
      Number(trade.pnlUsd || 0),
      String(trade.status || 'OPEN'),
      String(trade.contractId || ''),
      String(trade.filterSummary || ''),
      Number(trade.openedAtMs || Date.now()),
      trade.closedAtMs != null ? Number(trade.closedAtMs) : null
    );
    return Number(info.lastInsertRowid);
  }

  function updateTradeOutcome({ id, status, pnlUsd, exitPrice, entryPrice = null, closedAtMs = Date.now() }) {
    updateOutcomeStmt.run(
      String(status),
      Number(pnlUsd || 0),
      exitPrice != null ? Number(exitPrice) : null,
      entryPrice != null && entryPrice > 0 ? Number(entryPrice) : null,
      Number(closedAtMs),
      Number(id)
    );
  }

  function listTrades(limit = 200) {
    return listAllStmt.all(Number(limit)).map((r) => ({
      id: r.id,
      agentType: r.agent_type,
      accountMode: r.account_mode,
      symbol: r.symbol,
      derivSymbol: r.deriv_symbol,
      timeframe: r.timeframe,
      contractType: r.contract_type,
      stakeUsd: r.stake_usd,
      payoutUsd: r.payout_usd,
      entryPrice: r.entry_price,
      exitPrice: r.exit_price,
      pnlUsd: r.pnl_usd,
      status: r.status,
      contractId: r.contract_id,
      filterSummary: r.filter_summary,
      openedAtMs: r.opened_at_ms,
      closedAtMs: r.closed_at_ms
    }));
  }

  function getAgentStats(agentType) {
    const trades = listTrades(2000).filter(
      (t) => t.agentType === agentType && t.status !== 'ERROR'
    );
    const wins = trades.filter((t) => t.status === 'WIN').length;
    const losses = trades.filter((t) => t.status === 'LOSS').length;
    const openTrades = trades.filter((t) => t.status === 'OPEN').length;
    const netPnlUsd = trades.reduce((acc, t) => acc + Number(t.pnlUsd || 0), 0);
    return {
      totalTrades: trades.length,
      wins,
      losses,
      openTrades,
      netPnlUsd: Math.round(netPnlUsd * 100) / 100
    };
  }

  function clearTrades() {
    clearTradesStmt.run();
  }

  function insertLesson(lesson) {
    const createdAtMs = Number(lesson.createdAtMs || lesson.id || Date.now());
    const info = insertLessonStmt.run(
      String(lesson.symbol || 'XAU/USD'),
      String(lesson.contractType || 'CALL'),
      Number(lesson.pnlUsd || 0),
      String(lesson.category || 'RISK_EXECUTION'),
      String(lesson.lessonArabic || ''),
      String(lesson.lessonEnglish || ''),
      String(lesson.timestampLabel || new Date(createdAtMs).toISOString().slice(11, 16)),
      createdAtMs
    );
    return Number(info.lastInsertRowid);
  }

  function listLessons(limit = 30) {
    return listLessonsStmt.all(Number(limit)).map((r) => ({
      id: r.id,
      symbol: r.symbol,
      contractType: r.contract_type,
      pnlUsd: r.pnl_usd,
      category: r.category,
      lessonArabic: r.lesson_arabic,
      lessonEnglish: r.lesson_english,
      timestampLabel: r.timestamp_label,
      createdAtMs: r.created_at_ms
    }));
  }

  function clearLessons() {
    clearLessonsStmt.run();
  }

  function getBotSettings() {
    const defaults = {
      accountMode: 'DEMO',
      derivAppId: '1089',
      derivApiToken: '',
      telegramBotToken: '',
      telegramChatId: '',
      scalperStakeUsd: 1.0,
      swingStakeUsd: 5.0,
      autonomousStakeUsd: 1.0,
      derivSymbol: 'R_100',
      autonomousModeEnabled: false,
      autonomousHaltedUntilMs: 0,
      autonomousDailyLossNotifiedDay: ''
    };
    const rows = listSettingsStmt.all();
    const out = { ...defaults };
    for (const row of rows) {
      if (row.key === 'scalperStakeUsd' || row.key === 'swingStakeUsd' || row.key === 'autonomousStakeUsd') {
        const n = Number(row.value);
        if (Number.isFinite(n) && n >= 0.35) out[row.key] = n;
      } else if (row.key === 'autonomousModeEnabled') {
        out.autonomousModeEnabled = row.value === '1' || row.value === 'true';
      } else if (row.key === 'autonomousHaltedUntilMs') {
        const n = Number(row.value);
        if (Number.isFinite(n) && n >= 0) out.autonomousHaltedUntilMs = n;
      } else if (row.key === 'accountMode') {
        out.accountMode = row.value === 'LIVE' ? 'LIVE' : 'DEMO';
      } else if (row.key in out) {
        out[row.key] = row.value;
      }
    }
    return out;
  }

  function saveBotSettings(partial = {}) {
    const current = getBotSettings();
    const merged = {
      ...current,
      ...partial,
      accountMode: partial.accountMode === 'LIVE' ? 'LIVE' : partial.accountMode === 'DEMO' ? 'DEMO' : current.accountMode,
      derivAppId: String(partial.derivAppId ?? current.derivAppId).trim() || '1089',
      derivApiToken: String(partial.derivApiToken ?? current.derivApiToken).trim(),
      telegramBotToken: String(partial.telegramBotToken ?? current.telegramBotToken).trim(),
      telegramChatId: String(partial.telegramChatId ?? current.telegramChatId).trim(),
      scalperStakeUsd: Math.max(0.35, Number(partial.scalperStakeUsd ?? current.scalperStakeUsd) || 1.0),
      swingStakeUsd: Math.max(0.35, Number(partial.swingStakeUsd ?? current.swingStakeUsd) || 5.0),
      autonomousStakeUsd: Math.max(0.35, Number(partial.autonomousStakeUsd ?? current.autonomousStakeUsd) || 1.0),
      derivSymbol: String(partial.derivSymbol ?? current.derivSymbol).trim() || 'R_100',
      autonomousModeEnabled:
        partial.autonomousModeEnabled !== undefined
          ? Boolean(partial.autonomousModeEnabled)
          : current.autonomousModeEnabled,
      autonomousHaltedUntilMs:
        partial.autonomousHaltedUntilMs !== undefined
          ? Math.max(0, Number(partial.autonomousHaltedUntilMs) || 0)
          : current.autonomousHaltedUntilMs,
      autonomousDailyLossNotifiedDay: String(
        partial.autonomousDailyLossNotifiedDay ?? current.autonomousDailyLossNotifiedDay
      )
    };
    for (const [k, v] of Object.entries(merged)) {
      const serialized = typeof v === 'boolean' ? (v ? '1' : '0') : String(v);
      upsertSettingStmt.run(k, serialized);
    }
    return merged;
  }

  function close() {
    db.close();
  }

  return {
    insertTrade,
    updateTradeOutcome,
    listTrades,
    getAgentStats,
    clearTrades,
    insertLesson,
    listLessons,
    clearLessons,
    getBotSettings,
    saveBotSettings,
    close
  };
}

module.exports = { createBotDatabase };
