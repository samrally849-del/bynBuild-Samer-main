'use strict';

const MarketDataProvider = Object.freeze({
  FREE_LIVE: 'FREE_LIVE',
  TWELVEDATA: 'TWELVEDATA',
  DERIV: 'DERIV'
});

const InstrumentCategory = Object.freeze({
  ALL: { key: 'ALL', arabicLabel: 'الكل' },
  METALS: { key: 'METALS', arabicLabel: 'معادن' },
  FOREX_MAJOR: { key: 'FOREX_MAJOR', arabicLabel: 'فوركس رئيسي' },
  FOREX_CROSS: { key: 'FOREX_CROSS', arabicLabel: 'تقاطعات' },
  CRYPTO: { key: 'CRYPTO', arabicLabel: 'عملات رقمية' },
  INDICES: { key: 'INDICES', arabicLabel: 'مؤشرات' }
});

const INSTRUMENTS = [
  // المعادن الثمينة
  { symbol: 'XAU/USD', arabicName: 'الذهب / الدولار', category: 'METALS', decimals: 2, yahooSymbol: 'GC=F', derivSymbol: 'frxXAUUSD', typicalSpread: 0.22, pipSize: 0.1, contractSize: 100.0 },
  { symbol: 'XAG/USD', arabicName: 'الفضة / الدولار', category: 'METALS', decimals: 3, yahooSymbol: 'SI=F', derivSymbol: 'frxXAGUSD', typicalSpread: 0.025, pipSize: 0.01, contractSize: 5000.0 },
  { symbol: 'XPT/USD', arabicName: 'البلاتين / الدولار', category: 'METALS', decimals: 2, yahooSymbol: 'PL=F', derivSymbol: 'frxXPTUSD', typicalSpread: 0.80, pipSize: 0.1, contractSize: 100.0 },
  // الفوركس الرئيسي
  { symbol: 'EUR/USD', arabicName: 'اليورو / الدولار', category: 'FOREX_MAJOR', decimals: 5, yahooSymbol: 'EURUSD=X', derivSymbol: 'frxEURUSD', typicalSpread: 0.00012, pipSize: 0.0001, contractSize: 100000.0 },
  { symbol: 'GBP/USD', arabicName: 'الباوند / الدولار', category: 'FOREX_MAJOR', decimals: 5, yahooSymbol: 'GBPUSD=X', derivSymbol: 'frxGBPUSD', typicalSpread: 0.00016, pipSize: 0.0001, contractSize: 100000.0 },
  { symbol: 'USD/JPY', arabicName: 'الدولار / الين', category: 'FOREX_MAJOR', decimals: 3, yahooSymbol: 'USDJPY=X', derivSymbol: 'frxUSDJPY', typicalSpread: 0.015, pipSize: 0.01, contractSize: 1000.0 },
  { symbol: 'USD/CHF', arabicName: 'الدولار / الفرنك', category: 'FOREX_MAJOR', decimals: 5, yahooSymbol: 'USDCHF=X', derivSymbol: 'frxUSDCHF', typicalSpread: 0.00018, pipSize: 0.0001, contractSize: 100000.0 },
  { symbol: 'USD/CAD', arabicName: 'الدولار / الكندي', category: 'FOREX_MAJOR', decimals: 5, yahooSymbol: 'USDCAD=X', derivSymbol: 'frxUSDCAD', typicalSpread: 0.00018, pipSize: 0.0001, contractSize: 100000.0 },
  { symbol: 'AUD/USD', arabicName: 'الأسترالي / الدولار', category: 'FOREX_MAJOR', decimals: 5, yahooSymbol: 'AUDUSD=X', derivSymbol: 'frxAUDUSD', typicalSpread: 0.00016, pipSize: 0.0001, contractSize: 100000.0 },
  { symbol: 'NZD/USD', arabicName: 'النيوزيلندي / الدولار', category: 'FOREX_MAJOR', decimals: 5, yahooSymbol: 'NZDUSD=X', derivSymbol: 'frxNZDUSD', typicalSpread: 0.00020, pipSize: 0.0001, contractSize: 100000.0 },
  // التقاطعات الرئيسية
  { symbol: 'EUR/JPY', arabicName: 'اليورو / الين', category: 'FOREX_CROSS', decimals: 3, yahooSymbol: 'EURJPY=X', derivSymbol: 'frxEURJPY', typicalSpread: 0.022, pipSize: 0.01, contractSize: 1000.0 },
  { symbol: 'GBP/JPY', arabicName: 'الباوند / الين', category: 'FOREX_CROSS', decimals: 3, yahooSymbol: 'GBPJPY=X', derivSymbol: 'frxGBPJPY', typicalSpread: 0.028, pipSize: 0.01, contractSize: 1000.0 },
  { symbol: 'EUR/GBP', arabicName: 'اليورو / الباوند', category: 'FOREX_CROSS', decimals: 5, yahooSymbol: 'EURGBP=X', derivSymbol: 'frxEURGBP', typicalSpread: 0.00018, pipSize: 0.0001, contractSize: 100000.0 },
  { symbol: 'AUD/JPY', arabicName: 'الأسترالي / الين', category: 'FOREX_CROSS', decimals: 3, yahooSymbol: 'AUDJPY=X', derivSymbol: 'frxAUDJPY', typicalSpread: 0.025, pipSize: 0.01, contractSize: 1000.0 },
  { symbol: 'CHF/JPY', arabicName: 'الفرنك / الين', category: 'FOREX_CROSS', decimals: 3, yahooSymbol: 'CHFJPY=X', derivSymbol: 'frxCHFJPY', typicalSpread: 0.028, pipSize: 0.01, contractSize: 1000.0 },
  { symbol: 'EUR/AUD', arabicName: 'اليورو / الأسترالي', category: 'FOREX_CROSS', decimals: 5, yahooSymbol: 'EURAUD=X', derivSymbol: 'frxEURAUD', typicalSpread: 0.00028, pipSize: 0.0001, contractSize: 100000.0 },
  { symbol: 'EUR/CHF', arabicName: 'اليورو / الفرنك', category: 'FOREX_CROSS', decimals: 5, yahooSymbol: 'EURCHF=X', derivSymbol: 'frxEURCHF', typicalSpread: 0.00020, pipSize: 0.0001, contractSize: 100000.0 },
  { symbol: 'GBP/AUD', arabicName: 'الباوند / الأسترالي', category: 'FOREX_CROSS', decimals: 5, yahooSymbol: 'GBPAUD=X', derivSymbol: 'frxGBPAUD', typicalSpread: 0.00032, pipSize: 0.0001, contractSize: 100000.0 },
  { symbol: 'GBP/CAD', arabicName: 'الباوند / الكندي', category: 'FOREX_CROSS', decimals: 5, yahooSymbol: 'GBPCAD=X', derivSymbol: 'frxGBPCAD', typicalSpread: 0.00030, pipSize: 0.0001, contractSize: 100000.0 },
  { symbol: 'AUD/CHF', arabicName: 'الأسترالي / الفرنك', category: 'FOREX_CROSS', decimals: 5, yahooSymbol: 'AUDCHF=X', derivSymbol: 'frxAUDCHF', typicalSpread: 0.00024, pipSize: 0.0001, contractSize: 100000.0 },
  { symbol: 'NZD/JPY', arabicName: 'النيوزيلندي / الين', category: 'FOREX_CROSS', decimals: 3, yahooSymbol: 'NZDJPY=X', derivSymbol: 'frxNZDJPY', typicalSpread: 0.026, pipSize: 0.01, contractSize: 1000.0 },
  { symbol: 'CAD/JPY', arabicName: 'الكندي / الين', category: 'FOREX_CROSS', decimals: 3, yahooSymbol: 'CADJPY=X', derivSymbol: 'frxCADJPY', typicalSpread: 0.026, pipSize: 0.01, contractSize: 1000.0 },
  // العملات الرقمية
  { symbol: 'BTC/USD', arabicName: 'بيتكوين / دولار', category: 'CRYPTO', decimals: 2, yahooSymbol: 'BTC-USD', derivSymbol: 'cryBTCUSD', typicalSpread: 12.0, pipSize: 1.0, contractSize: 1.0 },
  { symbol: 'ETH/USD', arabicName: 'إيثيريوم / دولار', category: 'CRYPTO', decimals: 2, yahooSymbol: 'ETH-USD', derivSymbol: 'cryETHUSD', typicalSpread: 1.20, pipSize: 0.1, contractSize: 1.0 },
  { symbol: 'BNB/USD', arabicName: 'بينانس كوين / دولار', category: 'CRYPTO', decimals: 2, yahooSymbol: 'BNB-USD', derivSymbol: 'cryBNBUSD', typicalSpread: 0.35, pipSize: 0.1, contractSize: 1.0 },
  { symbol: 'SOL/USD', arabicName: 'سولانا / دولار', category: 'CRYPTO', decimals: 2, yahooSymbol: 'SOL-USD', derivSymbol: 'crySOLUSD', typicalSpread: 0.15, pipSize: 0.01, contractSize: 1.0 },
  { symbol: 'XRP/USD', arabicName: 'ريبل / دولار', category: 'CRYPTO', decimals: 4, yahooSymbol: 'XRP-USD', derivSymbol: 'cryXRPUSD', typicalSpread: 0.0012, pipSize: 0.0001, contractSize: 1.0 },
  { symbol: 'DOGE/USD', arabicName: 'دوجكوين / دولار', category: 'CRYPTO', decimals: 5, yahooSymbol: 'DOGE-USD', derivSymbol: 'cryDOGEUSD', typicalSpread: 0.00025, pipSize: 0.0001, contractSize: 1.0 },
  { symbol: 'ADA/USD', arabicName: 'كاردانو / دولار', category: 'CRYPTO', decimals: 4, yahooSymbol: 'ADA-USD', derivSymbol: 'cryADAUSD', typicalSpread: 0.0008, pipSize: 0.0001, contractSize: 1.0 },
  // المؤشرات العالمية
  { symbol: 'US30', arabicName: 'داو جونز 30', category: 'INDICES', decimals: 1, yahooSymbol: 'YM=F', derivSymbol: 'OTC_DJI', typicalSpread: 2.5, pipSize: 1.0, contractSize: 1.0 },
  { symbol: 'NAS100', arabicName: 'ناسداك 100', category: 'INDICES', decimals: 1, yahooSymbol: 'NQ=F', derivSymbol: 'OTC_NDX', typicalSpread: 1.8, pipSize: 1.0, contractSize: 1.0 },
  { symbol: 'SPX500', arabicName: 'ستاندرد آند بورز 500', category: 'INDICES', decimals: 1, yahooSymbol: 'ES=F', derivSymbol: 'OTC_SPC', typicalSpread: 0.6, pipSize: 1.0, contractSize: 1.0 }
];

const TIMEFRAMES = [
  { key: 'M1', shortLabel: '1m', twelveDataInterval: '1min', arabicLabel: 'دقيقة', timerDisplay: '00:01:00', seconds: 60 },
  { key: 'M5', shortLabel: '5m', twelveDataInterval: '5min', arabicLabel: '5 دقائق', timerDisplay: '00:05:00', seconds: 300 },
  { key: 'M15', shortLabel: '15m', twelveDataInterval: '15min', arabicLabel: '15 دقيقة', timerDisplay: '00:15:00', seconds: 900 },
  { key: 'M30', shortLabel: '30m', twelveDataInterval: '30min', arabicLabel: '30 دقيقة', timerDisplay: '00:30:00', seconds: 1800 },
  { key: 'M45', shortLabel: '45m', twelveDataInterval: '45min', arabicLabel: '45 دقيقة', timerDisplay: '00:45:00', seconds: 2700 },
  { key: 'H1', shortLabel: '1h', twelveDataInterval: '1h', arabicLabel: 'ساعة', timerDisplay: '01:00:00', seconds: 3600 },
  { key: 'H2', shortLabel: '2h', twelveDataInterval: '2h', arabicLabel: 'ساعتان', timerDisplay: '02:00:00', seconds: 7200 },
  { key: 'H4', shortLabel: '4h', twelveDataInterval: '4h', arabicLabel: '4 ساعات', timerDisplay: '04:00:00', seconds: 14400 },
  { key: 'H8', shortLabel: '8h', twelveDataInterval: '8h', arabicLabel: '8 ساعات', timerDisplay: '08:00:00', seconds: 28800 },
  { key: 'D1', shortLabel: '1d', twelveDataInterval: '1day', arabicLabel: 'يومي', timerDisplay: '24:00:00', seconds: 86400 },
  { key: 'W1', shortLabel: '1w', twelveDataInterval: '1week', arabicLabel: 'أسبوعي', timerDisplay: '7D', seconds: 604800 },
  { key: 'MN1', shortLabel: '1M', twelveDataInterval: '1month', arabicLabel: 'شهري', timerDisplay: '1M', seconds: 2592000 }
];

function findInstrumentBySymbol(symbol) {
  const clean = String(symbol || '').trim().toLowerCase();
  const cleanNoSlash = clean.replace(/\//g, '');
  return (
    INSTRUMENTS.find(
      (i) => i.symbol.toLowerCase() === clean || i.symbol.replace(/\//g, '').toLowerCase() === cleanNoSlash
    ) || INSTRUMENTS[0]
  );
}

function findTimeframe(labelOrKey) {
  const clean = String(labelOrKey || '').trim().toLowerCase();
  return (
    TIMEFRAMES.find(
      (t) => t.shortLabel.toLowerCase() === clean || t.key.toLowerCase() === clean
    ) || TIMEFRAMES[5]
  );
}

function formatPrice(value, decimals) {
  if (!Number.isFinite(value)) return '0.00';
  return Number(value).toFixed(decimals);
}

module.exports = {
  MarketDataProvider,
  InstrumentCategory,
  INSTRUMENTS,
  TIMEFRAMES,
  findInstrumentBySymbol,
  findTimeframe,
  formatPrice
};
