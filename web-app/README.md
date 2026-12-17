# Samer AI — Signal Radar (Standalone Web App)

Complete standalone Frontend + Node.js Backend ready for Google Chrome and any Node.js web server (`>=18.0.0`, zero external npm dependencies required).

## Quick Start (Local / Web Server)

```bash
cd web-app
cp .env.example .env   # Optional: set GEMINI_API_KEY for chart image analysis
npm start              # Runs on http://localhost:3000
```

Open **http://localhost:3000** in **Google Chrome**.

## Verification Tests

```bash
cd web-app
npm test
```

## Architecture

- **Backend (`server.js`, `server/indicatorEngine.js`, `server/marketDataService.js`, `server/instruments.js`)**
  - Live Yahoo Finance, TwelveData REST, and Deriv WebSocket v3 feeds
  - Advanced under-the-hood Bot Brain analysis (RSI, MACD, ADX, ATR, EMA20/50/200, Pivot Levels, 1D & 5x Whale Detection, Multi-Timeframe Consensus, Market Cycle, Crowd Contrarian, Kill Candle protection, Adaptive Learning Weights)
  - All 7 Safety Filters enforced on every signal
  - Live Currency Strength (8 currencies + Smart Pairs + 48H flow)
  - Live Economic News Calendar & Advanced News Impact (Expected Moves + Reaction History)
  - Telegram Bot alert delivery & connection testing
- **Frontend (`public/index.html`, `public/styles.css`, `public/js/*.js`)**
  - Dedicated screens matching the mobile app: Signal Engine, Live Chart & Indicators, Currency Strength, News Impact, 7 Safety Filters, AI Command Center, Chart Analyzer, and Settings
  - Subconscious Market Sentiment AI bar (Blue/Calm, Purple/Choppy, Red/Explosive)
  - 360° Live Radar with Red Whale detection blip, Matrix Digital Rain, Airplane Flyover, Glowing Confidence Meter, Live Trade Simulator, Glitch & Shake 90%+ shock effect, Chrome Arabic Voice Assistant (Web Speech API), and Ambient Hum (Web Audio API)
