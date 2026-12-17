'use strict';

const tls = require('node:tls');
const crypto = require('node:crypto');

/**
 * Minimal zero-dependency RFC 6455 WebSocket request/response helper over TLS
 * so Deriv WebSocket v3 works on both Node 18/20 (tls fallback) and Node 22+ (global WebSocket).
 */
function openDerivSocketSession(urlString, onOpenSendFn, onMessageFn, timeoutMs = 18000) {
  return new Promise((resolve, reject) => {
    let settled = false;
    const finishResolve = (val) => {
      if (!settled) {
        settled = true;
        clearTimeout(timer);
        resolve(val);
      }
    };
    const finishReject = (err) => {
      if (!settled) {
        settled = true;
        clearTimeout(timer);
        reject(err);
      }
    };

    const timer = setTimeout(() => {
      finishReject(new Error('انتهت مهلة الاتصال بخادم Deriv WebSocket.'));
    }, timeoutMs);

    if (typeof globalThis.WebSocket === 'function') {
      try {
        const ws = new globalThis.WebSocket(urlString);
        ws.onopen = () => onOpenSendFn((obj) => ws.send(JSON.stringify(obj)));
        ws.onmessage = (evt) => {
          onMessageFn(
            evt.data,
            (obj) => ws.send(JSON.stringify(obj)),
            (val) => {
              try { ws.close(); } catch (_) {}
              finishResolve(val);
            },
            (err) => {
              try { ws.close(); } catch (_) {}
              finishReject(err);
            }
          );
        };
        ws.onerror = () => finishReject(new Error('تعذر الاتصال بخادم Deriv WebSocket.'));
        return;
      } catch (_) {
        // Fallback to raw TLS RFC 6455 client below
      }
    }

    const parsed = new URL(urlString);
    const socket = tls.connect(
      {
        host: parsed.hostname,
        port: Number(parsed.port || 443),
        servername: parsed.hostname
      },
      () => {
        const key = crypto.randomBytes(16).toString('base64');
        const pathWithQuery = parsed.pathname + parsed.search;
        const headers = [
          `GET ${pathWithQuery} HTTP/1.1`,
          `Host: ${parsed.host}`,
          'Upgrade: websocket',
          'Connection: Upgrade',
          `Sec-WebSocket-Key: ${key}`,
          'Sec-WebSocket-Version: 13',
          '\r\n'
        ].join('\r\n');
        socket.write(headers);
      }
    );

    let handshakeDone = false;
    let buffer = Buffer.alloc(0);

    function sendFrame(payloadObj) {
      const data = Buffer.from(JSON.stringify(payloadObj), 'utf8');
      const mask = crypto.randomBytes(4);
      let header;
      if (data.length < 126) {
        header = Buffer.alloc(6);
        header[0] = 0x81;
        header[1] = 0x80 | data.length;
        mask.copy(header, 2);
      } else if (data.length < 65536) {
        header = Buffer.alloc(8);
        header[0] = 0x81;
        header[1] = 0x80 | 126;
        header.writeUInt16BE(data.length, 2);
        mask.copy(header, 4);
      } else {
        header = Buffer.alloc(14);
        header[0] = 0x81;
        header[1] = 0x80 | 127;
        header.writeBigUInt64BE(BigInt(data.length), 2);
        mask.copy(header, 10);
      }
      const masked = Buffer.alloc(data.length);
      for (let i = 0; i < data.length; i++) {
        masked[i] = data[i] ^ mask[i % 4];
      }
      socket.write(Buffer.concat([header, masked]));
    }

    function closeSocket() {
      try { socket.end(); socket.destroy(); } catch (_) {}
    }

    socket.on('data', (chunk) => {
      buffer = Buffer.concat([buffer, chunk]);
      if (!handshakeDone) {
        const sep = buffer.indexOf('\r\n\r\n');
        if (sep === -1) return;
        const head = buffer.slice(0, sep).toString('utf8');
        if (!head.includes('101')) {
          closeSocket();
          finishReject(new Error('فشل مصادقة WebSocket مع خادم Deriv.'));
          return;
        }
        handshakeDone = true;
        buffer = buffer.slice(sep + 4);
        onOpenSendFn(sendFrame);
      }

      while (buffer.length >= 2) {
        const byte0 = buffer[0];
        const byte1 = buffer[1];
        const opcode = byte0 & 0x0f;
        const isMasked = (byte1 & 0x80) !== 0;
        let len = byte1 & 0x7f;
        let offset = 2;
        if (len === 126) {
          if (buffer.length < 4) return;
          len = buffer.readUInt16BE(2);
          offset = 4;
        } else if (len === 127) {
          if (buffer.length < 10) return;
          len = Number(buffer.readBigUInt64BE(2));
          offset = 10;
        }
        if (isMasked) offset += 4;
        if (buffer.length < offset + len) return;

        let payload = buffer.slice(offset, offset + len);
        buffer = buffer.slice(offset + len);

        if (opcode === 0x8) {
          closeSocket();
          return;
        }
        if (opcode === 0x9) {
          // Ping -> reply Pong
          const pong = Buffer.from([0x8a, 0x80, 0, 0, 0, 0]);
          socket.write(pong);
          continue;
        }
        if (opcode === 0x1 || opcode === 0x0) {
          onMessageFn(
            payload.toString('utf8'),
            sendFrame,
            (val) => {
              closeSocket();
              finishResolve(val);
            },
            (err) => {
              closeSocket();
              finishReject(err);
            }
          );
        }
      }
    });

    socket.on('error', () => {
      closeSocket();
      finishReject(new Error('تعذر الاتصال بخادم Deriv WebSocket. تحقق من الإنترنت و App ID.'));
    });
  });
}

function authorizeDerivAccount(appId, apiToken) {
  const cleanAppId = String(appId || '1089').trim() || '1089';
  const cleanToken = String(apiToken || '').trim();
  if (!cleanToken) {
    return Promise.reject(new Error('يرجى إدخال Deriv API Token أولاً.'));
  }
  const url = `wss://ws.derivws.com/websockets/v3?app_id=${encodeURIComponent(cleanAppId)}`;
  return openDerivSocketSession(
    url,
    (send) => send({ authorize: cleanToken }),
    (raw, _send, done, fail) => {
      try {
        const msg = JSON.parse(raw);
        if (msg.error) return fail(new Error(`Deriv: ${msg.error.message}`));
        if (msg.msg_type === 'authorize') {
          const auth = msg.authorize || {};
          return done({
            loginId: auth.loginid || '',
            isVirtual: Number(auth.is_virtual ?? 1) === 1,
            currency: auth.currency || 'USD',
            balance: Number(auth.balance || 0),
            email: auth.email || ''
          });
        }
      } catch (e) {
        return fail(e);
      }
    }
  );
}

function fetchDerivCandlesRaw({ derivSymbol, granularitySec, count = 200, appId = '1089', apiToken = '' }) {
  const cleanAppId = String(appId || '1089').trim() || '1089';
  const cleanToken = String(apiToken || '').trim();
  const url = `wss://ws.derivws.com/websockets/v3?app_id=${encodeURIComponent(cleanAppId)}`;
  const reqCandles = {
    ticks_history: derivSymbol,
    style: 'candles',
    granularity: granularitySec,
    end: 'latest',
    count,
    adjust_start_time: 1
  };
  return openDerivSocketSession(
    url,
    (send) => {
      if (cleanToken) send({ authorize: cleanToken });
      else send(reqCandles);
    },
    (raw, send, done, fail) => {
      try {
        const msg = JSON.parse(raw);
        if (msg.error) return fail(new Error(`Deriv: ${msg.error.message}`));
        if (msg.msg_type === 'authorize') {
          send(reqCandles);
        } else if (msg.msg_type === 'candles') {
          const arr = Array.isArray(msg.candles) ? msg.candles : [];
          const candles = arr
            .map((c) => ({
              datetime: new Date(Number(c.epoch) * 1000).toISOString().slice(11, 16),
              open: Number(c.open),
              high: Number(c.high),
              low: Number(c.low),
              close: Number(c.close),
              volume: 0
            }))
            .filter((c) => Number.isFinite(c.open) && Number.isFinite(c.close));
          if (candles.length < 30) {
            return fail(new Error(`عدد شموع Deriv غير كافٍ (${candles.length}).`));
          }
          return done(candles);
        }
      } catch (e) {
        return fail(e);
      }
    }
  );
}

function placeDerivBinaryTrade({
  appId,
  apiToken,
  expectedDemoMode = true,
  derivSymbol,
  contractType,
  stakeUsd,
  durationMinutes
}) {
  const cleanAppId = String(appId || '1089').trim() || '1089';
  const cleanToken = String(apiToken || '').trim();
  if (!cleanToken) {
    return Promise.reject(new Error('يرجى إدخال Deriv API Token لتنفيذ الصفقات تلقائياً.'));
  }
  const normalizedType = String(contractType).toUpperCase() === 'PUT' ? 'PUT' : 'CALL';
  const cleanStake = Math.round(Math.max(0.35, Number(stakeUsd) || 1.0) * 100) / 100;
  const url = `wss://ws.derivws.com/websockets/v3?app_id=${encodeURIComponent(cleanAppId)}`;

  let authInfo = { loginId: '', isVirtual: true, currency: 'USD' };
  let proposalMeta = { payout: cleanStake * 1.9, spot: 0 };

  return openDerivSocketSession(
    url,
    (send) => send({ authorize: cleanToken }),
    (raw, send, done, fail) => {
      try {
        const msg = JSON.parse(raw);
        if (msg.error) return fail(new Error(`Deriv: ${msg.error.message}`));

        if (msg.msg_type === 'authorize') {
          const auth = msg.authorize || {};
          authInfo = {
            loginId: auth.loginid || '',
            isVirtual: Number(auth.is_virtual ?? 1) === 1,
            currency: auth.currency || 'USD'
          };
          if (expectedDemoMode && !authInfo.isVirtual) {
            return fail(
              new Error(`تنبيه أمان: التوكن لحساب حقيقي (${authInfo.loginId}) بينما الوضع المحدد Demo.`)
            );
          }
          if (!expectedDemoMode && authInfo.isVirtual) {
            return fail(
              new Error(`تنبيه أمان: التوكن لحساب تجريبي (${authInfo.loginId}) بينما الوضع المحدد Live.`)
            );
          }
          send({
            proposal: 1,
            amount: cleanStake,
            basis: 'stake',
            contract_type: normalizedType,
            currency: authInfo.currency,
            duration: Number(durationMinutes || 5),
            duration_unit: 'm',
            symbol: derivSymbol
          });
        } else if (msg.msg_type === 'proposal') {
          const p = msg.proposal;
          if (!p) return fail(new Error('لم يرجع Deriv تسعيرة العقد.'));
          proposalMeta = {
            payout: Number(p.payout || cleanStake * 1.9),
            spot: Number(p.spot || 0)
          };
          send({
            buy: p.id,
            price: Number(p.ask_price || cleanStake)
          });
        } else if (msg.msg_type === 'buy') {
          const b = msg.buy;
          if (!b) return fail(new Error('فشل تنفيذ الصفقة على Deriv.'));
          return done({
            contractId: String(b.contract_id || ''),
            buyPrice: Number(b.buy_price || cleanStake),
            payout: Number(b.payout || proposalMeta.payout),
            entrySpot: proposalMeta.spot,
            currency: authInfo.currency,
            loginId: authInfo.loginId,
            isVirtual: authInfo.isVirtual,
            longcode: b.longcode || ''
          });
        }
      } catch (e) {
        return fail(e);
      }
    }
  );
}

function fetchDerivOpenContract({ appId, apiToken, contractId }) {
  const cleanAppId = String(appId || '1089').trim() || '1089';
  const cleanToken = String(apiToken || '').trim();
  const numericId = Number(contractId);
  if (!cleanToken || !Number.isFinite(numericId) || numericId <= 0) {
    return Promise.reject(new Error('معرف العقد غير صالح.'));
  }
  const url = `wss://ws.derivws.com/websockets/v3?app_id=${encodeURIComponent(cleanAppId)}`;
  return openDerivSocketSession(
    url,
    (send) => send({ authorize: cleanToken }),
    (raw, send, done, fail) => {
      try {
        const msg = JSON.parse(raw);
        if (msg.error) return fail(new Error(`Deriv: ${msg.error.message}`));
        if (msg.msg_type === 'authorize') {
          send({ proposal_open_contract: 1, contract_id: numericId });
        } else if (msg.msg_type === 'proposal_open_contract') {
          const poc = msg.proposal_open_contract;
          if (!poc) return fail(new Error('لا توجد بيانات للعقد.'));
          const isSold = Number(poc.is_sold || 0) === 1;
          const isValidToSell = Number(poc.is_valid_to_sell ?? 1) === 1;
          const buyPrice = Number(poc.buy_price || 0);
          const sellPrice = Number(poc.sell_price || 0);
          const profit =
            poc.profit !== undefined ? Number(poc.profit) : isSold ? sellPrice - buyPrice : 0;
          const entrySpot = Number(poc.entry_tick || 0);
          const currentSpot = Number(poc.current_spot || entrySpot || 0);
          return done({
            contractId: String(contractId),
            isSold,
            isValidToSell,
            status: poc.status || 'open',
            profit,
            buyPrice,
            sellPrice,
            entrySpot,
            currentSpot,
            exitSpot: Number(poc.exit_tick || poc.current_spot || 0)
          });
        }
      } catch (e) {
        return fail(e);
      }
    }
  );
}

function sellDerivContract({ appId, apiToken, contractId }) {
  const cleanAppId = String(appId || '1089').trim() || '1089';
  const cleanToken = String(apiToken || '').trim();
  const numericId = Number(contractId);
  if (!cleanToken || !Number.isFinite(numericId) || numericId <= 0) {
    return Promise.reject(new Error('بيانات العقد غير صالحة للبيع المبكر.'));
  }
  const url = `wss://ws.derivws.com/websockets/v3?app_id=${encodeURIComponent(cleanAppId)}`;
  return openDerivSocketSession(
    url,
    (send) => send({ authorize: cleanToken }),
    (raw, send, done, fail) => {
      try {
        const msg = JSON.parse(raw);
        if (msg.error) return fail(new Error(`Deriv: ${msg.error.message}`));
        if (msg.msg_type === 'authorize') {
          send({ sell: numericId, price: 0 });
        } else if (msg.msg_type === 'sell') {
          const sell = msg.sell;
          if (!sell) return fail(new Error('لم يرجع Deriv تأكيد الإغلاق المبكر.'));
          return done({
            contractId: String(contractId),
            soldFor: Number(sell.sold_for || 0),
            transactionId: String(sell.transaction_id || '')
          });
        }
      } catch (e) {
        return fail(e);
      }
    }
  );
}

module.exports = {
  openDerivSocketSession,
  authorizeDerivAccount,
  fetchDerivCandlesRaw,
  placeDerivBinaryTrade,
  fetchDerivOpenContract,
  sellDerivContract
};
