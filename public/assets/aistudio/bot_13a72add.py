# ============================================================
# القسم 1: الاستيرادات والإعدادات وقاعدة البيانات
# ============================================================
import logging
import asyncio
import json
import os
import sqlite3
import random
import io
import urllib.request
from datetime import datetime
from telegram import Update, InlineKeyboardButton, InlineKeyboardMarkup
from telegram.constants import ParseMode
from telegram.ext import ApplicationBuilder, CommandHandler, CallbackQueryHandler, MessageHandler, filters, ContextTypes

try:
    import numpy as np
    from sklearn.ensemble import RandomForestRegressor, IsolationForest
    ML_OK = True
except: ML_OK = False

try:
    from gtts import gTTS
    VOICE_OK = True
except: VOICE_OK = False

BOT_TOKEN = "8687006221:AAF5hAjMn-25_7CsJ97XmgvtTqYHS7v9V-w"
logging.basicConfig(format='%(asctime)s - %(name)s - %(levelname)s - %(message)s', level=logging.INFO)

MIN_CONFIDENCE = 85
SHORT_TIMEFRAMES = ["1m", "5m", "15m", "30m"]
SCAN_SYMBOLS = [("XAUUSD", "1h"), ("EURUSD", "1h"), ("BTCUSD", "4h")]

scan_state = {"enabled": True, "subscribers": set(), "last_signals": {}, "task": None}
user_settings = {"balance": 1000.0, "risk_percent": 1.0}
HIGH_IMPACT_NEWS = [{"time": "14:30", "name": "تقرير الوظائف"}, {"time": "20:00", "name": "قرار الفائدة"}]

DB_FILE = "beast_data.db"
def init_db():
    conn = sqlite3.connect(DB_FILE); c = conn.cursor()
    c.execute('''CREATE TABLE IF NOT EXISTS signals (id INTEGER PRIMARY KEY, symbol TEXT, signal TEXT, entry REAL, time TEXT, result TEXT)''')
    c.execute('''CREATE TABLE IF NOT EXISTS shadow_trades (id INTEGER PRIMARY KEY, symbol TEXT, signal TEXT, entry REAL, sl REAL, tp REAL, time TEXT, result TEXT)''')
    c.execute('''CREATE TABLE IF NOT EXISTS user_feedback (id INTEGER PRIMARY KEY, symbol TEXT, signal TEXT, result TEXT, time TEXT)''')
    c.execute('''CREATE TABLE IF NOT EXISTS bot_weights (id INTEGER PRIMARY KEY, symbol TEXT UNIQUE, weight REAL DEFAULT 1.0, wins INTEGER DEFAULT 0, losses INTEGER DEFAULT 0)''')
    c.execute('''CREATE TABLE IF NOT EXISTS trader_dna (id INTEGER PRIMARY KEY, symbol TEXT, interval TEXT, result TEXT, time TEXT, entry_time TEXT, exit_early INTEGER DEFAULT 0)''')
    c.execute('''CREATE TABLE IF NOT EXISTS active_trades (id INTEGER PRIMARY KEY, symbol TEXT, interval TEXT, order_type TEXT, entry_price REAL, chat_id INTEGER, time TEXT)''')
    conn.commit(); conn.close()
init_db()

try:
    from biquote import Biquote
    bq = Biquote()
    BIQUOTE_OK = True
except: BIQUOTE_OK = False

def is_market_closed(symbol=""):
    if symbol in {"BTCUSD", "ETHUSD"}: return False, ""
    if datetime.now().weekday() in (5, 6): return True, "عطلة نهاية الأسبوع"
    return False, ""

def get_ohlc(symbol, interval, limit=250):
    if not BIQUOTE_OK: raise RuntimeError("biquote غير مثبت")
    if interval in SHORT_TIMEFRAMES: limit = 400
    return bq.ohlc(symbol, interval=interval, limit=limit)

def ema(values, period):
    k = 2 / (period + 1); e = values[0]; out = [e]
    for v in values[1:]:
        e = v * k + e * (1 - k); out.append(e)
    return out# ============================================================
# القسم 2: المؤشرات والذكاء الاصطناعي
# ============================================================
def compute_rsi(closes, period=14):
    gains, losses = [], []
    for i in range(1, len(closes)):
        d = closes[i] - closes[i - 1]; gains.append(max(d, 0)); losses.append(max(-d, 0))
    if len(gains) < period: return 50.0
    ag, al = sum(gains[-period:]) / period, sum(losses[-period:]) / period
    return 100.0 if al == 0 else 100 - (100 / (1 + ag / al))

def compute_macd(closes):
    ef, es = ema(closes, 12), ema(closes, 26)
    macd_line = [f - s for f, s in zip(ef, es)]
    sig_line = ema(macd_line, 9)
    return {"macd": macd_line[-1], "signal": sig_line[-1], "hist": macd_line[-1] - sig_line[-1]}

def compute_atr(bars, period=14):
    trs = [max(float(bars[i]["high"]) - float(bars[i]["low"]), abs(float(bars[i]["high"]) - float(bars[i-1]["close"])), abs(float(bars[i]["low"]) - float(bars[i-1]["close"]))) for i in range(1, len(bars))]
    return sum(trs[-period:]) / period if len(trs) >= period else 0.0

def compute_adx(bars, period=14):
    if len(bars) < period + 1: return 0.0
    plus_dm, minus_dm, trs = [], [], []
    for i in range(1, len(bars)):
        high, low = float(bars[i]["high"]), float(bars[i]["low"])
        prev_high, prev_low, prev_close = float(bars[i-1]["high"]), float(bars[i-1]["low"]), float(bars[i-1]["close"])
        up_move, down_move = high - prev_high, prev_low - low
        plus_dm.append(up_move if up_move > down_move and up_move > 0 else 0)
        minus_dm.append(down_move if down_move > up_move and down_move > 0 else 0)
        trs.append(max(high - low, abs(high - prev_close), abs(low - prev_close)))
    if len(trs) < period: return 0.0
    atr = sum(trs[-period:]) / period
    if atr == 0: return 0.0
    plus_di = (sum(plus_dm[-period:]) / period) / atr * 100
    minus_di = (sum(minus_dm[-period:]) / period) / atr * 100
    return abs(plus_di - minus_di) / (plus_di + minus_di) * 100 if (plus_di + minus_di) > 0 else 0.0

def detect_advanced_structure(bars):
    if len(bars) < 30: return "neutral", "لا يوجد هيكل"
    try:
        highs = [float(b["high"]) for b in bars[-30:]]
        lows = [float(b["low"]) for b in bars[-30:]]
        hh = highs[-1] > highs[-10] > highs[-20]
        hl = lows[-1] > lows[-10] > lows[-20]
        lh = highs[-1] < highs[-10] < highs[-20]
        ll = lows[-1] < lows[-10] < lows[-20]
        if hh and hl: return "strong_up", "📈 قمم أعلى + قيعان أعلى"
        if lh and ll: return "strong_down", "📉 قمم أدنى + قيعان أدنى"
        if hh and not hl: return "up", "📈 قمم أعلى (ضعيف)"
        if ll and not lh: return "down", "📉 قيعان أدنى (ضعيف)"
        return "neutral", "➡️ هيكل مختلط"
    except: return "neutral", "خطأ"

def detect_candlestick_patterns(bars):
    if len(bars) < 3: return None
    try:
        last = bars[-1]; prev = bars[-2]
        o, h, l, c = float(last["open"]), float(last["high"]), float(last["low"]), float(last["close"])
        po, pc = float(prev["open"]), float(prev["close"])
        body = abs(c - o); full = h - l
        upper = h - max(o, c); lower = min(o, c) - l
        patterns = []
        if lower > body * 2 and upper < body * 0.5 and c > o: patterns.append("🔨 مطرقة (شراء)")
        if upper > body * 2 and lower < body * 0.5 and c < o: patterns.append("⭐ شهاب (بيع)")
        if c > o and po > pc and c > po and o < pc: patterns.append("📈 ابتلاع صاعد")
        if c < o and pc > po and c < po and o > pc: patterns.append("📉 ابتلاع هابط")
        if body < full * 0.1 and full > 0: patterns.append("➖ دوجي (تردد)")
        return " | ".join(patterns) if patterns else "لا يوجد نمط"
    except: return "خطأ"

def get_whale_daily_bias(symbol):
    try:
        bars = get_ohlc(symbol, "1d", 30)
        if not bars or len(bars) < 5: return "neutral"
        closes = [float(b["close"]) for b in list(reversed(bars))]
        rsi = compute_rsi(closes); e20 = ema(closes, 20)[-1] if len(closes) >= 20 else closes[-1]
        if closes[-1] > e20 and rsi > 50: return "bullish_bias"
        if closes[-1] < e20 and rsi < 50: return "bearish_bias"
        return "neutral"
    except: return "neutral"

def calculate_lot_size(entry, sl, symbol):
    ra = user_settings["balance"] * (user_settings["risk_percent"] / 100)
    sd = abs(entry - sl)
    if sd == 0: return 0.01
    pv = 1 if symbol in ["XAUUSD", "XAGUSD", "BTCUSD"] else 10
    return round(max(0.01, min(100.0, ra / (sd * pv))), 2)

def generate_voice(text):
    if not VOICE_OK: return None
    try:
        tts = gTTS(text=text, lang='ar')
        audio = io.BytesIO()
        tts.write_to_fp(audio)
        audio.seek(0)
        return audio
    except: return None

def detect_kill_candle(bars):
    if len(bars) < 3: return False, ""
    last = bars[-1]
    size = float(last["high"]) - float(last["low"])
    sizes = [float(b["high"]) - float(b["low"]) for b in bars[-10:-1]]
    avg_size = sum(sizes) / len(sizes) if sizes else 0
    if avg_size > 0 and size > avg_size * 3:
        if float(last["close"]) > float(last["open"]): return True, "🔪 شمعة قاتلة صاعدة"
        else: return True, "🔪 شمعة قاتلة هابطة"
    return False, ""# ============================================================
# القسم 3: الحواس + التعلم + التحذير المبكر
# ============================================================
def detect_market_cycle(bars):
    if len(bars) < 100: return "neutral", "بيانات غير كافية"
    try:
        closes = [float(b["close"]) for b in bars[-100:]]
        highs = [float(b["high"]) for b in bars[-100:]]
        lows = [float(b["low"]) for b in bars[-100:]]
        recent_high = max(highs[-20:]); recent_low = min(lows[-20:])
        prev_high = max(highs[-60:-20]); prev_low = min(lows[-60:-20])
        current = closes[-1]
        if abs(recent_low - prev_low) / prev_low < 0.02 and current > recent_low:
            return "accumulation", "🏦 مرحلة التجميع (الحيتان تشتري)"
        if recent_high > prev_high and current > prev_high:
            return "markup", "🚀 مرحلة الصعود (القطيع يشتري)"
        if abs(recent_high - prev_high) / prev_high < 0.02 and current < recent_high:
            return "distribution", "🏦 مرحلة التصريف (الحيتان تبيع)"
        if recent_low < prev_low and current < prev_low:
            return "markdown", "📉 مرحلة الهبوط (القطيع يبيع)"
        return "neutral", "⚖️ مرحلة محايدة"
    except: return "neutral", "خطأ"

def get_best_time_score(symbol):
    try:
        best_hours = {
            "XAUUSD": {"best": [14, 15, 16], "worst": [0, 1, 2, 3]},
            "EURUSD": {"best": [9, 10, 14, 15], "worst": [0, 1, 2, 3]},
            "BTCUSD": {"best": [14, 15, 20, 21], "worst": [3, 4, 5]},
        }
        current_hour = datetime.now().hour
        if symbol in best_hours:
            if current_hour in best_hours[symbol]["best"]: return 20, "⏰ أفضل وقت"
            if current_hour in best_hours[symbol]["worst"]: return -10, "⏰ أسوأ وقت"
        return 5, "⏰ وقت عادي"
    except: return 0, "خطأ"

def detect_crowd_behavior(bars):
    if len(bars) < 30: return "neutral", 0
    try:
        closes = [float(b["close"]) for b in bars[-30:]]
        opens = [float(b["open"]) for b in bars[-30:]]
        up_count = sum(1 for i in range(len(closes)) if closes[i] > opens[i])
        down_count = sum(1 for i in range(len(closes)) if closes[i] < opens[i])
        momentum = (closes[-1] - closes[-10]) / closes[-10] * 100
        if up_count > 22 and momentum > 2.0: return "extreme_greed", 1
        if down_count > 22 and momentum < -2.0: return "extreme_fear", 1
        return "neutral", 0
    except: return "neutral", 0

def get_self_awareness(symbol):
    try:
        conn = sqlite3.connect(DB_FILE); c = conn.cursor()
        c.execute("SELECT result FROM signals WHERE symbol=? ORDER BY id DESC LIMIT 30", (symbol,))
        rows = c.fetchall(); conn.close()
        if len(rows) < 5: return "new", "🆕 لا توجد بيانات كافية"
        wins = sum(1 for r in rows if r[0] == "win")
        rate = (wins / len(rows)) * 100
        if rate >= 70: return "excellent", f"🌟 البوت متفوق ({rate:.0f}%)"
        if rate >= 50: return "good", f"✅ البوت جيد ({rate:.0f}%)"
        if rate < 40: return "weak", f"⚠️ البوت ضعيف ({rate:.0f}%)"
        return "average", f"😐 البوت متوسط ({rate:.0f}%)"
    except: return "unknown", "خطأ"

def detect_live_whale(bars):
    if len(bars) < 20: return None
    try:
        sizes = [float(b["high"]) - float(b["low"]) for b in bars[-20:]]
        avg_size = sum(sizes) / len(sizes) if sizes else 0
        if avg_size == 0: return None
        last_size = float(bars[-1]["high"]) - float(bars[-1]["low"])
        if last_size > avg_size * 5:
            if float(bars[-1]["close"]) > float(bars[-1]["open"]): return "🐋 حوت يشتري (5x)"
            else: return "🐋 حوت يبيع (5x)"
        return None
    except: return None

def multi_dimensional_confidence(symbol):
    timeframes = ["5m", "15m", "1h", "4h", "1d"]
    buy_count, sell_count = 0, 0; total = 0
    for tf in timeframes:
        try:
            bars = get_ohlc(symbol, tf, 100)
            if not bars: continue
            closes = [float(b["close"]) for b in list(reversed(bars))]
            rsi = compute_rsi(closes)
            if rsi < 40: buy_count += 1
            elif rsi > 60: sell_count += 1
            total += 1
        except: pass
    if total == 0: return "neutral", 0, ""
    if buy_count > sell_count: return "buy", int((buy_count/total)*100), f"🟢 {buy_count}/{total}"
    elif sell_count > buy_count: return "sell", int((sell_count/total)*100), f"🔴 {sell_count}/{total}"
    return "neutral", 0, "⏸️ متضارب"

def learn_from_user(symbol, signal, result):
    try:
        conn = sqlite3.connect(DB_FILE); c = conn.cursor()
        c.execute("INSERT INTO user_feedback (symbol, signal, result, time) VALUES (?, ?, ?, ?)",
                  (symbol, signal, result, datetime.now().strftime("%Y-%m-%d %H:%M:%S")))
        c.execute("INSERT INTO signals (symbol, signal, entry, time, result) VALUES (?, ?, ?, ?, ?)",
                  (symbol, signal, 0, datetime.now().strftime("%Y-%m-%d %H:%M:%S"), result))
        c.execute("SELECT weight, wins, losses FROM bot_weights WHERE symbol=?", (symbol,))
        row = c.fetchone()
        if row:
            weight, wins, losses = row
            if result == "win": weight = min(2.0, weight + 0.1); wins += 1
            else: weight = max(0.3, weight - 0.2); losses += 1
            c.execute("UPDATE bot_weights SET weight=?, wins=?, losses=? WHERE symbol=?", (weight, wins, losses, symbol))
        else:
            weight = 1.1 if result == "win" else 0.8
            wins = 1 if result == "win" else 0
            losses = 1 if result == "loss" else 0
            c.execute("INSERT INTO bot_weights (symbol, weight, wins, losses) VALUES (?, ?, ?, ?)", (symbol, weight, wins, losses))
        conn.commit(); conn.close()
        return True, weight
    except: return False, 0

def get_bot_weight(symbol):
    try:
        conn = sqlite3.connect(DB_FILE); c = conn.cursor()
        c.execute("SELECT weight, wins, losses FROM bot_weights WHERE symbol=?", (symbol,))
        row = c.fetchone(); conn.close()
        if row:
            weight, wins, losses = row
            total = wins + losses
            accuracy = (wins / total * 100) if total > 0 else 0
            return weight, wins, losses, accuracy
        return 1.0, 0, 0, 0
    except: return 1.0, 0, 0, 0

def is_bot_punished(symbol):
    weight, wins, losses, accuracy = get_bot_weight(symbol)
    if weight < 0.5: return True, f"🚫 البوت معاقب في {symbol}"
    if losses >= 3 and wins == 0: return True, f"🚫 البوت خسر 3 مرات"
    return False, ""

def save_trader_dna(symbol, interval, result, entry_time, exit_early=0):
    try:
        conn = sqlite3.connect(DB_FILE); c = conn.cursor()
        c.execute("INSERT INTO trader_dna (symbol, interval, result, time, entry_time, exit_early) VALUES (?, ?, ?, ?, ?, ?)",
                  (symbol, interval, result, datetime.now().strftime("%Y-%m-%d %H:%M:%S"), entry_time, exit_early))
        conn.commit(); conn.close()
    except: pass

def get_trader_dna(symbol=None):
    try:
        conn = sqlite3.connect(DB_FILE); c = conn.cursor()
        if symbol:
            c.execute("SELECT symbol, interval, result FROM trader_dna WHERE symbol=? ORDER BY id DESC LIMIT 50", (symbol,))
        else:
            c.execute("SELECT symbol, interval, result FROM trader_dna ORDER BY id DESC LIMIT 100")
        rows = c.fetchall(); conn.close()
        if len(rows) < 5: return None
        symbol_stats = {}
        for sym, inter, result in rows:
            if sym not in symbol_stats: symbol_stats[sym] = {"wins": 0, "losses": 0}
            if result == "win": symbol_stats[sym]["wins"] += 1
            else: symbol_stats[sym]["losses"] += 1
        return symbol_stats
    except: return None

def is_symbol_good_for_trader(symbol):
    stats = get_trader_dna(symbol)
    if not stats or symbol not in stats: return True, ""
    s = stats[symbol]
    total = s["wins"] + s["losses"]
    if total < 3: return True, ""
    rate = (s["wins"] / total) * 100
    if rate >= 70: return True, f"🧬 أنت متفوق في {symbol} ({rate:.0f}%)"
    if rate < 40: return False, f"⚠️ أنت تخسر في {symbol} ({rate:.0f}%) - تجنب"
    return True, ""

def get_patience_index(symbol=None):
    try:
        conn = sqlite3.connect(DB_FILE); c = conn.cursor()
        if symbol:
            c.execute("SELECT exit_early FROM trader_dna WHERE symbol=? ORDER BY id DESC LIMIT 20", (symbol,))
        else:
            c.execute("SELECT exit_early FROM trader_dna ORDER BY id DESC LIMIT 20")
        rows = c.fetchall(); conn.close()
        if len(rows) < 5: return None, 50
        early_exits = sum(1 for r in rows if r[0] == 1)
        patience = 100 - ((early_exits / len(rows)) * 100)
        return early_exits, patience
    except: return None, 50

# ✅ التحذير المبكر (Early Warning System)
def check_reversal_warning(symbol, interval, entry_price, order_type):
    try:
        bars = get_ohlc(symbol, interval, 50)
        if not bars or len(bars) < 10: return 0, []
        bars = list(reversed(bars))
        closes = [float(b["close"]) for b in bars]
        price = closes[-1]
        warnings = []

        last = bars[-1]; prev = bars[-2]
        last_body = abs(float(last["close"]) - float(last["open"]))
        prev_body = abs(float(prev["close"]) - float(prev["open"]))
        is_bullish = float(last["close"]) > float(last["open"])

        if order_type == "BUY" and not is_bullish and last_body > prev_body * 2:
            warnings.append("🕯️ شمعة عكسية قوية هابطة")
        if order_type == "SELL" and is_bullish and last_body > prev_body * 2:
            warnings.append("🕯️ شمعة عكسية قوية صاعدة")

        recent_lows = [float(b["low"]) for b in bars[-20:]]
        recent_highs = [float(b["high"]) for b in bars[-20:]]
        support = min(recent_lows[:-1]); resistance = max(recent_highs[:-1])

        if order_type == "BUY" and price < support * 0.999:
            warnings.append(f"🚧 كسر الدعم ({support:.2f})")
        if order_type == "SELL" and price > resistance * 1.001:
            warnings.append(f"🚧 كسر المقاومة ({resistance:.2f})")

        rsi = compute_rsi(closes)
        if order_type == "BUY" and rsi > 55: warnings.append(f"📊 RSI ضعف ({rsi:.1f})")
        if order_type == "SELL" and rsi < 45: warnings.append(f"📊 RSI ضعف ({rsi:.1f})")

        md = compute_macd(closes)
        if order_type == "BUY" and md["macd"] < md["signal"]: warnings.append("📉 MACD انقلب هابط")
        if order_type == "SELL" and md["macd"] > md["signal"]: warnings.append("📈 MACD انقلب صاعد")

        kill, kill_msg = detect_kill_candle(bars)
        if kill:
            if order_type == "BUY" and "هابطة" in kill_msg: warnings.append(kill_msg)
            if order_type == "SELL" and "صاعدة" in kill_msg: warnings.append(kill_msg)

        return len(warnings), warnings
    except: return 0, []# ============================================================
# القسم 4: التحليل الخبير المتكامل مع MT5
# ============================================================
def expert_analysis(symbol, interval, bars):
    bars = list(reversed(bars))
    closes = [float(b["close"]) for b in bars]
    price = closes[-1]
    if len(closes) < 30: return {"message": "❌ بيانات غير كافية.", "signal": "❌", "confidence": 0, "price": 0, "buttons": None}

    weight, wins, losses, accuracy = get_bot_weight(symbol)
    punished, punish_msg = is_bot_punished(symbol)
    if punished:
        return {
            "message": f"👨‍💼 <b>تحليل MT5:</b> {symbol} ({interval})\n💰 السعر: <code>{price:.4f}</code>\n\n{punish_msg}\n\n⏸️ <b>القرار:</b> انتظار (البوت معاقب)",
            "signal": "⏸️", "confidence": 0, "price": price, "buttons": None
        }

    rsi = compute_rsi(closes); md = compute_macd(closes); atr = compute_atr(bars); adx = compute_adx(bars)
    adv_structure, adv_structure_msg = detect_advanced_structure(bars)
    candlestick = detect_candlestick_patterns(bars)
    whale_bias = get_whale_daily_bias(symbol)
    
    is_short_tf = interval in ["1m", "5m", "15m"]
    micro_candle = "لا توجد"; liquidity_pulse = "لا توجد"; liquidity_flag = 0
    kill_candle = False; kill_candle_msg = ""
    scalping_time_score = 0; scalping_time_msg = ""
    
    if is_short_tf:
        micro_candle = detect_micro_candle_dna(bars) if 'detect_micro_candle_dna' in dir() else "لا توجد"
        liquidity_pulse, liquidity_flag = detect_liquidity_pulse(bars) if 'detect_liquidity_pulse' in dir() else ("لا توجد", 0)
        kill_candle, kill_candle_msg = detect_kill_candle(bars)
        scalping_time_score, scalping_time_msg = get_scalping_time() if 'get_scalping_time' in dir() else (0, "")

    cycle_state, cycle_msg = detect_market_cycle(bars)
    crowd_state, _ = detect_crowd_behavior(bars)
    self_aware, self_aware_msg = get_self_awareness(symbol)
    live_whale = detect_live_whale(bars)
    multi_dir, multi_conf, multi_msg = multi_dimensional_confidence(symbol)
    trader_bias_ok, trader_bias_msg = is_symbol_good_for_trader(symbol)
    patience_early, patience_score = get_patience_index(symbol)

    buy_count, sell_count = 0, 0
    if rsi < 30: buy_count += 2
    elif rsi > 70: sell_count += 2
    if md["macd"] > md["signal"]: buy_count += 2
    elif md["macd"] < md["signal"]: sell_count += 2
    if adv_structure in ["strong_up", "up"]: buy_count += 2
    elif adv_structure in ["strong_down", "down"]: sell_count += 2
    if "صاعد" in str(candlestick) or "مطرقة" in str(candlestick): buy_count += 2
    elif "هابط" in str(candlestick) or "شهاب" in str(candlestick): sell_count += 2
    if whale_bias == "bullish_bias": buy_count += 1
    elif whale_bias == "bearish_bias": sell_count += 1
    if cycle_state == "accumulation": buy_count += 2
    elif cycle_state == "distribution": sell_count += 2
    if crowd_state == "extreme_greed": sell_count += 2
    elif crowd_state == "extreme_fear": buy_count += 2
    if weight > 1.0: buy_count *= weight; sell_count *= weight
    elif weight < 1.0: buy_count *= weight; sell_count *= weight
    if live_whale:
        if "يشتري" in live_whale: buy_count += 3
        elif "يبيع" in live_whale: sell_count += 3
    if multi_dir == "buy" and multi_conf >= 60: buy_count += 2
    elif multi_dir == "sell" and multi_conf >= 60: sell_count += 2

    if kill_candle:
        return {
            "message": f"👨‍💼 <b>تحليل MT5:</b> {symbol} ({interval})\n💰 السعر: <code>{price:.4f}</code>\n\n⏸️ <b>القرار:</b> انتظار\n⚠️ <b>السبب:</b> {kill_candle_msg}",
            "signal": "⏸️", "confidence": 0, "price": price, "buttons": None
        }

    if buy_count > sell_count:
        order_type = "شراء"; sig_type = "BUY"
        sl = price - (atr * 1.5); tp1 = price + (atr * 1.5); tp2 = price + (atr * 3.0)
    elif sell_count > buy_count:
        order_type = "بيع"; sig_type = "SELL"
        sl = price + (atr * 1.5); tp1 = price - (atr * 1.5); tp2 = price - (atr * 3.0)
    else:
        return {
            "message": f"👨‍💼 <b>تحليل MT5:</b> {symbol} ({interval})\n💰 السعر: <code>{price:.4f}</code>\n\n⏸️ <b>القرار:</b> انتظار (المؤشرات متساوية)",
            "signal": "⏸️", "confidence": 0, "price": price, "buttons": None
        }

    lot_size = calculate_lot_size(price, sl, symbol)
    profit_tp1 = abs(tp1 - price) * 100 * lot_size
    profit_tp2 = abs(tp2 - price) * 100 * lot_size
    loss_sl = abs(price - sl) * 100 * lot_size
    margin_required = lot_size * 1000
    balance = user_settings["balance"]
    execution_ok = margin_required <= balance * 0.5
    execution_status = "✅ الرصيد يكفي" if execution_ok else f"❌ الرصيد لا يكفي"
    total = buy_count + sell_count
    conf = min(95, int((max(buy_count, sell_count) / (total + 0.01)) * 100))
    rr = profit_tp1 / loss_sl if loss_sl > 0 else 0
    smart_alert = "🔥 <b>إشارة ذهبية (موصى بها)</b>\n" if conf >= 85 and execution_ok and rr >= 1.5 else ""

    msg = (
        f"👨‍💼 <b>تحليل MT5:</b> {symbol} ({interval})\n"
        f"💰 <b>السعر:</b> <code>{price:.4f}</code>\n"
        f"━━━━━━━━━━━━━━\n"
        f"🎯 <b>نوع الأمر:</b> {'🟢' if 'شراء' in order_type else '🔴'} <b>{order_type}</b>\n"
        f"💪 <b>الثقة:</b> {conf}%\n"
        f"{smart_alert}"
        f"━━━━━━━━━━━━━━\n"
        f"📋 <b>تفاصيل الأمر:</b>\n"
        f"▪️ الدخول: <code>{price:.4f}</code>\n"
        f"▪️ وقف الخسارة: <code>{sl:.4f}</code>\n"
        f"▪️ الهدف 1: <code>{tp1:.4f}</code>\n"
        f"▪️ الهدف 2: <code>{tp2:.4f}</code>\n"
        f"━━━━━━━━━━━━━━\n"
        f"💼 <b>اللوت:</b> <code>{lot_size}</code>\n"
        f"💵 <b>الهامش:</b> <code>{margin_required:.2f}$</code>\n"
        f"💰 <b>رصيدك:</b> <code>{balance}$</code>\n"
        f"🔍 <b>فلتر التنفيذ:</b> {execution_status}\n"
        f"━━━━━━━━━━━━━━\n"
        f"💰 <b>الربح المتوقع:</b>\n"
        f"▪️ TP1: <b>+{profit_tp1:.2f}$</b>\n"
        f"▪️ TP2: <b>+{profit_tp2:.2f}$</b>\n"
        f"⚠️ <b>الخسارة:</b> <b>-{loss_sl:.2f}$</b>\n"
        f"⚖️ <b>R:R:</b> <code>1:{rr:.1f}</code>\n"
        f"━━━━━━━━━━━━━━\n"
        f"📊 <b>المؤشرات:</b>\n"
        f"▪️ RSI: <code>{rsi:.1f}</code> | ADX: <code>{adx:.1f}</code>\n"
        f"▪️ الهيكل: {adv_structure_msg}\n"
        f"▪️ الشموع: {candlestick}\n"
        f"▪️ الحيتان: {whale_bias}\n"
        f"━━━━━━━━━━━━━━\n"
        f"🧠 <b>الحاسة السابعة:</b>\n"
        f"▪️ دورة السوق: {cycle_msg}\n"
        f"▪️ الوعي الذاتي: {self_aware_msg}\n"
        f"▪️ القطيع: {'🚨 تطرف' if crowd_state in ['extreme_greed', 'extreme_fear'] else 'طبيعي'}\n"
        f"━━━━━━━━━━━━━━\n"
        f"🔮 <b>الحاسة المليون:</b>\n"
        f"▪️ بصمة الحيتان: {live_whale or 'لا توجد'}\n"
        f"▪️ التحليل متعدد الأبعاد: {multi_msg}\n"
        f"━━━━━━━━━━━━━━\n"
        f"🧬 <b>بصمة المتداول:</b>\n"
        f"{trader_bias_msg if trader_bias_msg else '📊 لا توجد بيانات كافية'}\n"
        f"━━━━━━━━━━━━━━\n"
        f"👨‍💻 <i>سامر</i>"
    )

    buttons = InlineKeyboardMarkup([
        [InlineKeyboardButton("✅ ربحت (أغلق الصفقة)", callback_data=f"close_win_{symbol}_{sig_type}_{price}")],
        [InlineKeyboardButton("❌ خسرت (أغلق الصفقة)", callback_data=f"close_loss_{symbol}_{sig_type}_{price}")],
        [InlineKeyboardButton("🔙 رجوع", callback_data="main_menu")],
    ])

    return {"message": msg, "signal": sig_type, "confidence": conf, "price": price, "buttons": buttons}# ============================================================
# القسم 5: الأزرار والواجهة ومعالج الأزرار
# ============================================================
def main_menu_keyboard():
    return InlineKeyboardMarkup([
        [InlineKeyboardButton("🥇 الذهب XAUUSD", callback_data="menu_gold"), InlineKeyboardButton("🥈 الفضة XAGUSD", callback_data="menu_silver")],
        [InlineKeyboardButton("💱 الفوركس", callback_data="menu_fx"), InlineKeyboardButton("₿ العملات الرقمية", callback_data="menu_crypto")],
        [InlineKeyboardButton("📊 خريطة السوق", callback_data="market_heatmap")],
        [InlineKeyboardButton("▶️ تشغيل الماسح", callback_data="scan_on"), InlineKeyboardButton("⏸️ إيقاف الماسح", callback_data="scan_off")],
        [InlineKeyboardButton("🔔 اشترك", callback_data="sub_on"), InlineKeyboardButton("🔕 إلغاء", callback_data="sub_off")],
        [InlineKeyboardButton("📈 الإحصائيات", callback_data="show_stats"), InlineKeyboardButton("📡 حالة السوق", callback_data="market_status")],
        [InlineKeyboardButton("ℹ️ المساعدة", callback_data="help")],
    ])

def timeframe_keyboard(symbol):
    return InlineKeyboardMarkup([
        [InlineKeyboardButton("⏱️ 1 دقيقة", callback_data=f"tf_{symbol}_1m"), InlineKeyboardButton("⏱️ 5 دقائق", callback_data=f"tf_{symbol}_5m")],
        [InlineKeyboardButton("⏱️ 15 دقيقة", callback_data=f"tf_{symbol}_15m"), InlineKeyboardButton("⏱️ 30 دقيقة", callback_data=f"tf_{symbol}_30m")],
        [InlineKeyboardButton("🕐 1 ساعة", callback_data=f"tf_{symbol}_1h"), InlineKeyboardButton("🕓 4 ساعات", callback_data=f"tf_{symbol}_4h")],
        [InlineKeyboardButton("📅 يومي", callback_data=f"tf_{symbol}_1d")],
        [InlineKeyboardButton("👨‍💼 تحليل خبير كامل", callback_data=f"expert_{symbol}")],
        [InlineKeyboardButton("🔙 رجوع للقائمة", callback_data="main_menu")],
    ])

def fx_menu():
    return InlineKeyboardMarkup([
        [InlineKeyboardButton("EURUSD", callback_data="tf_EURUSD_1h"), InlineKeyboardButton("GBPUSD", callback_data="tf_GBPUSD_1h")],
        [InlineKeyboardButton("USDJPY", callback_data="tf_USDJPY_1h"), InlineKeyboardButton("AUDUSD", callback_data="tf_AUDUSD_1h")],
        [InlineKeyboardButton("🔙 رجوع للقائمة", callback_data="main_menu")],
    ])

def crypto_menu():
    return InlineKeyboardMarkup([
        [InlineKeyboardButton("₿ BTCUSD", callback_data="tf_BTCUSD_1h"), InlineKeyboardButton("Ξ ETHUSD", callback_data="tf_ETHUSD_1h")],
        [InlineKeyboardButton("🔙 رجوع للقائمة", callback_data="main_menu")],
    ])

def back_button():
    return InlineKeyboardMarkup([[InlineKeyboardButton("🔙 رجوع للقائمة الرئيسية", callback_data="main_menu")]])

async def start(update: Update, context: ContextTypes.DEFAULT_TYPE):
    welcome = (
        "👑 <b>مرحباً بك في الوحش الشامل!</b> 👑\n\n"
        "🤖 <i>أقوى بوت تحليل فني وتداول ذكي متكامل مع MT5</i>\n\n"
        "━━━━━━━━━━━━━━\n"
        "✨ <b>الميزات:</b>\n"
        "• 🎯 تحليل جاهز لـ MetaTrader 5\n"
        "• 🧠 ذكاء اصطناعي (Random Forest)\n"
        "• 🐋 أدوات الحيتان\n"
        "• 🎯 نظام التعلم (جائزة/عقاب)\n"
        "• ⚠️ تحذير مبكر (السوق بدأ يقلب)\n"
        "• 🔊 مساعد صوتي\n"
        "━━━━━━━━━━━━━━\n"
        "👇 <b>اختر من القائمة أدناه:</b>"
    )
    await update.message.reply_text(welcome, reply_markup=main_menu_keyboard(), parse_mode=ParseMode.HTML)

async def chat_handler(update: Update, context: ContextTypes.DEFAULT_TYPE):
    text = update.message.text.lower() if update.message.text else ""
    symbols_map = {"ذهب": "XAUUSD", "gold": "XAUUSD", "فضة": "XAGUSD", "يورو": "EURUSD", "بيتكوين": "BTCUSD", "btc": "BTCUSD"}
    for key, sym in symbols_map.items():
        if key in text:
            await update.message.reply_text(f"⏳ <b>جاري التحليل الخبير لـ {sym}...</b>", parse_mode=ParseMode.HTML)
            try:
                bars = get_ohlc(sym, "1h")
                res = await asyncio.to_thread(expert_analysis, sym, "1h", bars)
                if isinstance(res, dict):
                    await update.message.reply_text(res["message"], parse_mode=ParseMode.HTML, reply_markup=res.get("buttons", back_button()))
                else:
                    await update.message.reply_text(res, parse_mode=ParseMode.HTML)
            except Exception as e: await update.message.reply_text(f"❌ خطأ: {e}")
            return
    await update.message.reply_text("🤖 اكتب: (حلل لي الذهب) أو (حلل لي اليورو).")

async def button_handler(update: Update, context: ContextTypes.DEFAULT_TYPE):
    query = update.callback_query; await query.answer(); data = query.data
    back = back_button()

    # ✅ معالج إغلاق الصفقة (ربحت/خسرت)
    if data.startswith("close_"):
        parts = data.split("_")
        result_type = parts[1]
        sym = parts[2]
        sig = parts[3]
        
        success, new_weight = learn_from_user(sym, sig, result_type)
        save_trader_dna(sym, "1h", result_type, datetime.now().strftime("%H:%M"), exit_early=0)
        
        if success:
            weight, wins, losses, accuracy = get_bot_weight(sym)
            if result_type == "win":
                msg = (
                    f"✅ <b>تم إغلاق الصفقة (ربح)!</b>\n\n"
                    f"🏆 البوت حصل على جائزة\n"
                    f"📊 الوزن الجديد: <code>{weight:.2f}</code>\n"
                    f"✅ أرباح: {wins} | ❌ خسائر: {losses}\n"
                    f"🎯 نسبة النجاح: {accuracy:.0f}%"
                )
            else:
                msg = (
                    f"❌ <b>تم إغلاق الصفقة (خسارة).</b>\n\n"
                    f"⚠️ البوت حصل على عقاب\n"
                    f"📊 الوزن الجديد: <code>{weight:.2f}</code>\n"
                    f"✅ أرباح: {wins} | ❌ خسائر: {losses}\n"
                    f"🎯 نسبة النجاح: {accuracy:.0f}%"
                )
            await query.edit_message_text(msg, parse_mode=ParseMode.HTML, reply_markup=back)
        else:
            await query.edit_message_text("❌ حدث خطأ في التسجيل.", reply_markup=back)
        return

    if data == "main_menu":
        await query.edit_message_text("👑 <b>القائمة الرئيسية</b>\n\n👇 اختر ما تريد:", reply_markup=main_menu_keyboard(), parse_mode=ParseMode.HTML)
    elif data == "menu_gold":
        await query.edit_message_text("🥇 <b>الذهب (XAUUSD)</b>\n\nاختر الفريم:", reply_markup=timeframe_keyboard("XAUUSD"), parse_mode=ParseMode.HTML)
    elif data == "menu_silver":
        await query.edit_message_text("🥈 <b>الفضة (XAGUSD)</b>\n\nاختر الفريم:", reply_markup=timeframe_keyboard("XAGUSD"), parse_mode=ParseMode.HTML)
    elif data == "menu_fx":
        await query.edit_message_text("💱 <b>أزواج الفوركس</b>\n\nاختر الزوج:", reply_markup=fx_menu(), parse_mode=ParseMode.HTML)
    elif data == "menu_crypto":
        await query.edit_message_text("₿ <b>العملات الرقمية</b>\n\nاختر العملة:", reply_markup=crypto_menu(), parse_mode=ParseMode.HTML)
    elif data == "scan_on":
        scan_state["enabled"] = True
        await query.edit_message_text("✅ <b>تم تشغيل الماسح التلقائي!</b>", reply_markup=back, parse_mode=ParseMode.HTML)
    elif data == "scan_off":
        scan_state["enabled"] = False
        await query.edit_message_text("⏸️ <b>تم إيقاف الماسح التلقائي.</b>", reply_markup=back, parse_mode=ParseMode.HTML)
    elif data == "sub_on":
        scan_state["subscribers"].add(query.message.chat_id)
        await query.edit_message_text("🔔 <b>تم الاشتراك بنجاح!</b>", reply_markup=back, parse_mode=ParseMode.HTML)
    elif data == "sub_off":
        scan_state["subscribers"].discard(query.message.chat_id)
        await query.edit_message_text("🔕 <b>تم إلغاء الاشتراك.</b>", reply_markup=back, parse_mode=ParseMode.HTML)
    elif data == "show_stats":
        try:
            conn = sqlite3.connect(DB_FILE); c = conn.cursor()
            c.execute("SELECT COUNT(*) FROM signals"); total = c.fetchone()[0]
            c.execute("SELECT COUNT(*) FROM signals WHERE result='win'"); wins = c.fetchone()[0]
            conn.close()
            rate = (wins / total * 100) if total > 0 else 0
            await query.edit_message_text(f"📊 <b>الإحصائيات</b>\n\nالمجموع: <b>{total}</b>\n✅ ربح: <b>{wins}</b>\n🎯 النجاح: <b>{rate:.1f}%</b>", parse_mode=ParseMode.HTML, reply_markup=back)
        except: await query.edit_message_text("📊 لا توجد إحصائيات بعد.", reply_markup=back)
    elif data == "market_status":
        closed, reason = is_market_closed()
        msg = f"🔴 <b>السوق مغلق</b>\n📌 {reason}" if closed else "🟢 <b>السوق مفتوح الآن</b>"
        await query.edit_message_text(msg, parse_mode=ParseMode.HTML, reply_markup=back)
    elif data == "help":
        await query.edit_message_text("ℹ️ <b>المساعدة</b>\n\n• اختر العملة ثم الفريم.\n• اكتب: (حلل لي الذهب).\n• اضغط ✅/❌ لإغلاق الصفقة.\n• اشترك لتصلك الإشارات مع تحذير مبكر.", reply_markup=back, parse_mode=ParseMode.HTML)
    elif data.startswith("expert_"):
        sym = data.split("_")[1]
        await query.edit_message_text(f"👨‍💼 <b>جاري التحليل الخبير لـ {sym}...</b>", parse_mode=ParseMode.HTML)
        if BIQUOTE_OK:
            try:
                bars = get_ohlc(sym, "1h")
                res = await asyncio.to_thread(expert_analysis, sym, "1h", bars)
                if isinstance(res, dict):
                    await query.edit_message_text(res["message"], parse_mode=ParseMode.HTML, reply_markup=res.get("buttons", back))
                else:
                    await query.edit_message_text(res, parse_mode=ParseMode.HTML, reply_markup=back)
            except Exception as e: await query.edit_message_text(f"❌ خطأ: {e}", reply_markup=back)
    elif data.startswith("tf_"):
        parts = data.split("_"); sym, inter = parts[1], parts[2]
        await query.edit_message_text(f"⏳ <b>جاري التحليل الخبير لـ {sym} ({inter})...</b>", parse_mode=ParseMode.HTML)
        if BIQUOTE_OK:
            try:
                bars = get_ohlc(sym, inter)
                res = await asyncio.to_thread(expert_analysis, sym, inter, bars)
                if isinstance(res, dict):
                    await query.edit_message_text(res["message"], parse_mode=ParseMode.HTML, reply_markup=res.get("buttons", back))
                else:
                    await query.edit_message_text(res, parse_mode=ParseMode.HTML, reply_markup=back)
                if isinstance(res, dict) and ("شراء" in str(res.get("signal", "")) or "بيع" in str(res.get("signal", ""))):
                    audio = generate_voice(f"إشارة على {sym} على فريم {inter}.")
                    if audio: await query.message.reply_voice(voice=audio)
            except Exception as e: await query.edit_message_text(f"❌ خطأ: {e}", reply_markup=back)# ============================================================
# القسم 6: الماسح التلقائي (مع التحذير المبكر) والتشغيل
# ============================================================
async def auto_scanner(app):
    await asyncio.sleep(10)
    active_trades = []
    while scan_state["enabled"]:
        try:
            # ✅ 1. فحص الصفقات النشطة (التحذير المبكر)
            for trade in list(active_trades):
                try:
                    warnings_count, warnings = await asyncio.to_thread(
                        check_reversal_warning, trade["symbol"], trade["interval"],
                        trade["entry_price"], trade["order_type"]
                    )
                    if warnings_count >= 3:
                        warnings_text = "\n".join("• " + w for w in warnings)
                        msg = (
                            f"⚠️ <b>تحذير مبكر!</b>\n"
                            f"━━━━━━━━━━━━━━\n"
                            f"🚨 <b>السوق بدأ يقلب ضد صفقتك على {trade['symbol']}!</b>\n\n"
                            f"📊 <b>العلامات:</b>\n{warnings_text}\n\n"
                            f"💡 <b>القرار:</b> اخرج من الصفقة الآن!"
                        )
                        for chat_id in list(scan_state["subscribers"]):
                            try:
                                await app.bot.send_message(chat_id, msg, parse_mode=ParseMode.HTML)
                                audio = generate_voice(f"تحذير! السوق بدأ يقلب ضد صفقتك على {trade['symbol']}. اخرج الآن.")
                                if audio: await app.bot.send_voice(chat_id, voice=audio)
                            except: pass
                        active_trades.remove(trade)
                except: pass

            # ✅ 2. فحص السوق للإشارات الجديدة
            for symbol, interval in SCAN_SYMBOLS:
                if not scan_state["enabled"]: break
                if BIQUOTE_OK:
                    try:
                        bars = get_ohlc(symbol, interval)
                        res = await asyncio.to_thread(expert_analysis, symbol, interval, bars)
                        
                        if isinstance(res, dict) and ("BUY" in str(res.get("signal", "")) or "SELL" in str(res.get("signal", ""))):
                            conf = res.get("confidence", 0)
                            if conf >= MIN_CONFIDENCE:
                                key = f"{symbol}_{interval}"
                                if key not in scan_state["last_signals"]:
                                    active_trades.append({
                                        "symbol": symbol, "interval": interval,
                                        "entry_price": res["price"], "order_type": res["signal"]
                                    })
                                    for chat_id in list(scan_state["subscribers"]):
                                        await app.bot.send_message(
                                            chat_id, res["message"], parse_mode=ParseMode.HTML,
                                            reply_markup=res.get("buttons", None)
                                        )
                                        try:
                                            signal_type = "شراء" if "BUY" in str(res.get("signal", "")) else "بيع"
                                            audio = generate_voice(f"إشارة {signal_type} على {symbol}. الثقة {conf} بالمئة.")
                                            if audio: await app.bot.send_voice(chat_id, voice=audio)
                                        except: pass
                                    scan_state["last_signals"][key] = datetime.now()
                        await asyncio.sleep(2)
                    except Exception as e: 
                        print(f"خطأ في {symbol}: {e}")

            for _ in range(60):
                if not scan_state["enabled"]: break
                await asyncio.sleep(1)
        except Exception as e: 
            print(f"خطأ الماسح: {e}")
            await asyncio.sleep(60)

def main():
    app = ApplicationBuilder().token(BOT_TOKEN).build()
    app.add_handler(CommandHandler("start", start))
    app.add_handler(CallbackQueryHandler(button_handler))
    app.add_handler(MessageHandler(filters.TEXT & ~filters.COMMAND, chat_handler))
    
    async def _startup(application):
        scan_state["task"] = asyncio.create_task(auto_scanner(application))
    
    app.post_init = _startup
    print("👑 الوحش الشامل يعمل الآن...")
    app.run_polling(drop_pending_updates=True)

if __name__ == "__main__":
    main()