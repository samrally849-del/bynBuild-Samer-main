'use strict';

window.SamerCharts = (function () {
  function prepCanvas(canvas, cssWidth, cssHeight) {
    const dpr = window.devicePixelRatio || 1;
    canvas.width = Math.floor(cssWidth * dpr);
    canvas.height = Math.floor(cssHeight * dpr);
    const ctx = canvas.getContext('2d');
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    return { ctx, w: cssWidth, h: cssHeight };
  }

  function drawRadarLayer(ctx, cx, cy, radius, accentColor, whaleDetected, nowMs) {
    // Rings
    [0.42, 0.7, 0.96].forEach((factor) => {
      ctx.beginPath();
      ctx.arc(cx, cy, radius * factor, 0, Math.PI * 2);
      ctx.strokeStyle = hexWithAlpha(accentColor, 0.22);
      ctx.lineWidth = 1;
      ctx.stroke();
    });

    // Crosshairs
    ctx.beginPath();
    ctx.moveTo(cx - radius, cy);
    ctx.lineTo(cx + radius, cy);
    ctx.moveTo(cx, cy - radius);
    ctx.lineTo(cx, cy + radius);
    ctx.strokeStyle = hexWithAlpha(accentColor, 0.14);
    ctx.lineWidth = 1;
    ctx.stroke();

    // 360-degree rotating sweep cone
    const angle = ((nowMs % 2800) / 2800) * Math.PI * 2;
    const segments = 14;
    const sweepSpan = Math.PI * 0.48;
    for (let i = 0; i < segments; i++) {
      const t0 = i / segments;
      const t1 = (i + 1) / segments;
      const a0 = angle - sweepSpan * (1 - t0);
      const a1 = angle - sweepSpan * (1 - t1);
      ctx.beginPath();
      ctx.moveTo(cx, cy);
      ctx.arc(cx, cy, radius * 0.96, a0, a1);
      ctx.closePath();
      ctx.fillStyle = hexWithAlpha(accentColor, 0.03 + 0.34 * t1);
      ctx.fill();
    }

    ctx.beginPath();
    ctx.moveTo(cx, cy);
    ctx.lineTo(cx + Math.cos(angle) * radius * 0.96, cy + Math.sin(angle) * radius * 0.96);
    ctx.strokeStyle = hexWithAlpha(accentColor, 0.85);
    ctx.lineWidth = 1.8;
    ctx.stroke();

    // Pulsing Red Whale Dot when whaleDetected == true
    if (whaleDetected) {
      const pulse = 0.55 + 0.45 * Math.sin(nowMs / 180);
      const bx = cx + Math.cos(-0.9) * radius * 0.66;
      const by = cy + Math.sin(-0.9) * radius * 0.66;
      ctx.beginPath();
      ctx.arc(bx, by, 11 * (0.85 + 0.3 * pulse), 0, Math.PI * 2);
      ctx.fillStyle = `rgba(255, 59, 92, ${(0.35 * pulse).toFixed(2)})`;
      ctx.fill();

      ctx.beginPath();
      ctx.arc(bx, by, 5.5, 0, Math.PI * 2);
      ctx.fillStyle = '#FF3B5C';
      ctx.fill();

      ctx.beginPath();
      ctx.arc(bx, by, 2, 0, Math.PI * 2);
      ctx.fillStyle = '#FFFFFF';
      ctx.fill();
    }
  }

  function hexWithAlpha(hex, alpha) {
    const clean = hex.replace('#', '');
    const r = parseInt(clean.slice(0, 2), 16);
    const g = parseInt(clean.slice(2, 4), 16);
    const b = parseInt(clean.slice(4, 6), 16);
    return `rgba(${r},${g},${b},${alpha})`;
  }

  let activeRadarLoops = [];
  function clearRadarLoops() {
    activeRadarLoops.forEach((id) => cancelAnimationFrame(id));
    activeRadarLoops = [];
  }

  function startRadialGaugeWithRadar(canvas, { progressPct, accentColor, whaleDetected, outerGlow = false }) {
    if (!canvas) return;
    const size = canvas.clientWidth || 220;
    function render(nowMs) {
      if (!document.body.contains(canvas)) return;
      const { ctx, w, h } = prepCanvas(canvas, size, size);
      const cx = w / 2;
      const cy = h / 2;
      const strokeW = 10;
      const pad = 16;
      const arcR = Math.min(w, h) / 2 - pad;

      // Subtle Radar behind the circle
      drawRadarLayer(ctx, cx, cy, arcR - 10, accentColor, whaleDetected, nowMs);

      // Outer precision ticks
      for (let deg = 0; deg < 360; deg += 15) {
        const rad = (deg * Math.PI) / 180;
        const major = deg % 45 === 0;
        const rOut = Math.min(w, h) / 2 - 2;
        const rIn = rOut - (major ? 6 : 4);
        ctx.beginPath();
        ctx.moveTo(cx + rIn * Math.cos(rad), cy + rIn * Math.sin(rad));
        ctx.lineTo(cx + rOut * Math.cos(rad), cy + rOut * Math.sin(rad));
        ctx.strokeStyle = major ? 'rgba(181,203,214,0.65)' : 'rgba(43,65,80,0.7)';
        ctx.lineWidth = major ? 1.6 : 1;
        ctx.stroke();
      }

      // Track
      ctx.beginPath();
      ctx.arc(cx, cy, arcR, 0, Math.PI * 2);
      ctx.strokeStyle = '#1A2833';
      ctx.lineWidth = strokeW;
      ctx.stroke();

      // Active arc
      const sweep = Math.PI * 2 * Math.max(0, Math.min(1, progressPct / 100));
      if (outerGlow) {
        ctx.beginPath();
        ctx.arc(cx, cy, arcR, -Math.PI / 2, -Math.PI / 2 + sweep);
        ctx.strokeStyle = hexWithAlpha(accentColor, 0.28);
        ctx.lineWidth = strokeW + 8;
        ctx.lineCap = 'round';
        ctx.stroke();
      }

      ctx.beginPath();
      ctx.arc(cx, cy, arcR, -Math.PI / 2, -Math.PI / 2 + sweep);
      ctx.strokeStyle = accentColor;
      ctx.lineWidth = strokeW;
      ctx.lineCap = 'round';
      ctx.stroke();

      const id = requestAnimationFrame(render);
      activeRadarLoops.push(id);
    }
    const id = requestAnimationFrame(render);
    activeRadarLoops.push(id);
  }

  function drawSemiGauge(canvas, value, accentColor) {
    if (!canvas) return;
    const w = canvas.clientWidth || 130;
    const h = 76;
    const { ctx } = prepCanvas(canvas, w, h);
    const cx = w / 2;
    const cy = h - 10;
    const r = Math.min(w / 2 - 14, h - 18);

    ctx.beginPath();
    ctx.arc(cx, cy, r, Math.PI, Math.PI * 2);
    ctx.strokeStyle = '#1A2833';
    ctx.lineWidth = 8;
    ctx.lineCap = 'round';
    ctx.stroke();

    const pct = Math.max(0, Math.min(1, value / 100));
    ctx.beginPath();
    ctx.arc(cx, cy, r, Math.PI, Math.PI + Math.PI * pct);
    ctx.strokeStyle = accentColor;
    ctx.lineWidth = 8;
    ctx.lineCap = 'round';
    ctx.stroke();

    // Needle
    const angle = Math.PI + Math.PI * pct;
    ctx.beginPath();
    ctx.moveTo(cx, cy);
    ctx.lineTo(cx + (r - 6) * Math.cos(angle), cy + (r - 6) * Math.sin(angle));
    ctx.strokeStyle = '#FFFFFF';
    ctx.lineWidth = 2.4;
    ctx.stroke();

    ctx.beginPath();
    ctx.arc(cx, cy, 4.5, 0, Math.PI * 2);
    ctx.fillStyle = accentColor;
    ctx.fill();
  }

  function drawCandlestickChart(canvas, candles, signal, tooltipEl, options = {}) {
    if (!canvas || !candles || candles.length === 0) return;
    const w = canvas.clientWidth || 640;
    const h = canvas.clientHeight || 280;
    const visible = candles.slice(-55);
    const ema20 = (signal?.indicators?.ema20Series || []).slice(-visible.length);
    const ema50 = (signal?.indicators?.ema50Series || []).slice(-visible.length);
    const eagleEyeEnabled = Boolean(options?.eagleEyeEnabled);
    const darkPoolZones = Array.isArray(options?.darkPoolZones) ? options.darkPoolZones : [];

    let minP = Infinity;
    let maxP = -Infinity;
    for (const c of visible) {
      if (c.low < minP) minP = c.low;
      if (c.high > maxP) maxP = c.high;
    }
    if (signal) {
      [signal.entryPrice, signal.stopLoss, signal.takeProfit].forEach((lvl) => {
        if (Number.isFinite(lvl)) {
          if (lvl < minP) minP = lvl;
          if (lvl > maxP) maxP = lvl;
        }
      });
    }
    const padRange = Math.max((maxP - minP) * 0.08, 1e-6);
    minP -= padRange;
    maxP += padRange;
    const span = maxP - minP;

    function priceToY(p) {
      return 16 + ((maxP - p) / span) * (h - 36);
    }

    function paint(hoverIdx = -1) {
      const { ctx } = prepCanvas(canvas, w, h);
      ctx.fillStyle = '#070C12';
      ctx.fillRect(0, 0, w, h);

      // Subtle grid
      ctx.strokeStyle = 'rgba(43, 65, 80, 0.45)';
      ctx.lineWidth = 1;
      for (let i = 1; i <= 4; i++) {
        const y = (h * i) / 5;
        ctx.beginPath();
        ctx.moveTo(0, y);
        ctx.lineTo(w, y);
        ctx.stroke();
      }

      // Eagle Eye X-Ray: Hidden Institutional Dark Pool Liquidity Bands
      if (eagleEyeEnabled && darkPoolZones.length > 0) {
        darkPoolZones.forEach((z) => {
          const yTop = Math.max(0, Math.min(h, priceToY(z.priceHigh)));
          const yBot = Math.max(0, Math.min(h, priceToY(z.priceLow)));
          const bandH = Math.max(8, Math.abs(yBot - yTop));
          const col = z.isBullishSupport ? '#38BDF8' : '#D946EF';
          ctx.fillStyle = hexWithAlpha(col, 0.16 * (z.strength || 0.7) + 0.08);
          ctx.fillRect(0, yTop, w, bandH);
          ctx.save();
          ctx.setLineDash([7, 5]);
          ctx.strokeStyle = hexWithAlpha(col, 0.85);
          ctx.lineWidth = 1.1;
          ctx.beginPath();
          ctx.moveTo(0, yTop);
          ctx.lineTo(w, yTop);
          ctx.moveTo(0, yTop + bandH);
          ctx.lineTo(w, yTop + bandH);
          ctx.stroke();
          ctx.restore();
          ctx.fillStyle = col;
          ctx.font = 'bold 10px monospace';
          ctx.fillText(z.label || 'Dark Pool', 10, Math.max(12, yTop + 12));
        });
      }

      // TP / Entry / SL horizontal dashed lines
      if (signal) {
        [
          { price: signal.takeProfit, color: '#22F5A8', label: 'TP' },
          { price: signal.entryPrice, color: '#FFD166', label: 'Entry' },
          { price: signal.stopLoss, color: '#FF596B', label: 'SL' }
        ].forEach((lvl) => {
          const y = priceToY(lvl.price);
          ctx.save();
          ctx.setLineDash([6, 4]);
          ctx.beginPath();
          ctx.moveTo(0, y);
          ctx.lineTo(w, y);
          ctx.strokeStyle = hexWithAlpha(lvl.color, 0.72);
          ctx.lineWidth = 1.2;
          ctx.stroke();
          ctx.restore();

          ctx.fillStyle = lvl.color;
          ctx.font = 'bold 11px monospace';
          ctx.fillText(`${lvl.label}: ${Number(lvl.price).toFixed(signal.instrument.decimals)}`, 8, y - 4);
        });
      }

      const step = (w - 20) / visible.length;
      const bodyW = Math.max(3, step * 0.56);

      // Candles
      visible.forEach((c, idx) => {
        const x = 10 + idx * step + step / 2;
        const bull = c.close >= c.open;
        const color = bull ? '#22F5A8' : '#FF596B';
        const yHigh = priceToY(c.high);
        const yLow = priceToY(c.low);
        const yOpen = priceToY(c.open);
        const yClose = priceToY(c.close);

        ctx.beginPath();
        ctx.moveTo(x, yHigh);
        ctx.lineTo(x, yLow);
        ctx.strokeStyle = color;
        ctx.lineWidth = 1.4;
        ctx.stroke();

        const top = Math.min(yOpen, yClose);
        const bodyH = Math.max(2, Math.abs(yClose - yOpen));
        ctx.fillStyle = color;
        ctx.fillRect(x - bodyW / 2, top, bodyW, bodyH);
      });

      // EMA 20 & EMA 50
      [
        { series: ema20, color: '#1FF2CC' },
        { series: ema50, color: '#FFD166' }
      ].forEach(({ series, color }) => {
        if (!series || series.length < 2) return;
        ctx.beginPath();
        series.forEach((val, idx) => {
          const x = 10 + idx * step + step / 2;
          const y = priceToY(val);
          if (idx === 0) ctx.moveTo(x, y);
          else ctx.lineTo(x, y);
        });
        ctx.strokeStyle = color;
        ctx.lineWidth = 1.8;
        ctx.stroke();
      });

      if (hoverIdx >= 0 && hoverIdx < visible.length) {
        const c = visible[hoverIdx];
        const x = 10 + hoverIdx * step + step / 2;
        ctx.save();
        ctx.setLineDash([3, 3]);
        ctx.beginPath();
        ctx.moveTo(x, 0);
        ctx.lineTo(x, h);
        ctx.strokeStyle = 'rgba(255,255,255,0.5)';
        ctx.stroke();
        ctx.restore();
        if (tooltipEl) {
          const dec = signal?.instrument?.decimals ?? 2;
          tooltipEl.textContent = `${c.datetime} | O:${c.open.toFixed(dec)} H:${c.high.toFixed(dec)} L:${c.low.toFixed(dec)} C:${c.close.toFixed(dec)}`;
        }
      }
    }

    paint(-1);
    canvas.onmousemove = (evt) => {
      const rect = canvas.getBoundingClientRect();
      const relX = evt.clientX - rect.left - 10;
      const step = (w - 20) / visible.length;
      const idx = Math.max(0, Math.min(visible.length - 1, Math.floor(relX / step)));
      paint(idx);
    };
    canvas.onmouseleave = () => paint(-1);
  }

  function drawStrengthFlowChart(canvas, ranking) {
    if (!canvas || !ranking || ranking.length === 0) return;
    const w = canvas.clientWidth || 600;
    const h = 210;
    const { ctx } = prepCanvas(canvas, w, h);
    ctx.fillStyle = '#070C12';
    ctx.fillRect(0, 0, w, h);

    let minV = Infinity;
    let maxV = -Infinity;
    ranking.forEach((item) => {
      (item.historySeries || []).forEach((v) => {
        if (v < minV) minV = v;
        if (v > maxV) maxV = v;
      });
    });
    if (!Number.isFinite(minV) || !Number.isFinite(maxV) || minV === maxV) {
      minV = -1;
      maxV = 1;
    }
    const span = maxV - minV;
    const palette = ['#22F5A8', '#1FF2CC', '#38BDF8', '#FFD166', '#A855F7', '#FFC145', '#FF7B89', '#FF596B'];

    // Zero line
    const zeroY = 16 + ((maxV - 0) / span) * (h - 32);
    ctx.beginPath();
    ctx.moveTo(0, zeroY);
    ctx.lineTo(w, zeroY);
    ctx.strokeStyle = 'rgba(255,255,255,0.22)';
    ctx.lineWidth = 1;
    ctx.stroke();

    ranking.forEach((item, idx) => {
      const series = item.historySeries || [];
      if (series.length < 2) return;
      const color = palette[idx % palette.length];
      ctx.beginPath();
      series.forEach((val, i) => {
        const x = 14 + (i / (series.length - 1)) * (w - 64);
        const y = 16 + ((maxV - val) / span) * (h - 32);
        if (i === 0) ctx.moveTo(x, y);
        else ctx.lineTo(x, y);
      });
      ctx.strokeStyle = color;
      ctx.lineWidth = 2;
      ctx.stroke();

      const lastVal = series[series.length - 1];
      const ly = 16 + ((maxV - lastVal) / span) * (h - 32);
      ctx.fillStyle = color;
      ctx.font = 'bold 11px monospace';
      ctx.fillText(item.currency, w - 42, ly + 4);
    });
  }

  function drawNewsReactionChart(canvas, bars) {
    if (!canvas || !bars || bars.length === 0) return;
    const w = canvas.clientWidth || 600;
    const h = 190;
    const { ctx } = prepCanvas(canvas, w, h);
    ctx.fillStyle = '#070C12';
    ctx.fillRect(0, 0, w, h);

    const maxMag = Math.max(...bars.map((b) => b.moveMagnitude), 1e-6);
    const midY = h / 2;

    ctx.beginPath();
    ctx.moveTo(0, midY);
    ctx.lineTo(w, midY);
    ctx.strokeStyle = 'rgba(181,203,214,0.3)';
    ctx.stroke();

    const step = (w - 24) / bars.length;
    const barW = Math.max(14, step * 0.55);

    bars.forEach((bar, idx) => {
      const cx = 12 + idx * step + step / 2;
      const barH = Math.max(8, (bar.moveMagnitude / maxMag) * (midY - 28));
      const color = bar.isPositive ? '#22F5A8' : '#FF596B';
      const y = bar.isPositive ? midY - barH : midY;

      ctx.fillStyle = color;
      ctx.fillRect(cx - barW / 2, y, barW, barH);

      ctx.fillStyle = '#E1EEF5';
      ctx.font = 'bold 10px monospace';
      ctx.textAlign = 'center';
      ctx.fillText(bar.label, cx, h - 6);
    });
  }

  function startWhaleMap3D(canvas, nodes) {
    if (!canvas) return;
    const w = canvas.clientWidth || 560;
    const h = canvas.clientHeight || 300;
    let yaw = 0.4;
    let pitch = 0.25;
    let dragging = false;
    let lastX = 0;
    let lastY = 0;

    canvas.onpointerdown = (e) => {
      dragging = true;
      lastX = e.clientX;
      lastY = e.clientY;
    };
    window.addEventListener('pointerup', () => { dragging = false; });
    canvas.onpointermove = (e) => {
      if (!dragging) return;
      yaw += (e.clientX - lastX) * 0.01;
      pitch = Math.max(-1.1, Math.min(1.1, pitch + (e.clientY - lastY) * 0.008));
      lastX = e.clientX;
      lastY = e.clientY;
    };

    function render(nowMs) {
      if (!document.body.contains(canvas)) return;
      const { ctx } = prepCanvas(canvas, w, h);
      ctx.fillStyle = '#060B12';
      ctx.fillRect(0, 0, w, h);

      const cx = w / 2;
      const cy = h / 2;
      const radius = Math.min(w, h) * 0.39;
      const activeYaw = yaw + (nowMs * 0.00025);
      const glow = 0.55 + 0.45 * Math.sin(nowMs / 350);

      for (let ring = 1; ring <= 4; ring++) {
        ctx.beginPath();
        ctx.arc(cx, cy, radius * (ring / 4), 0, Math.PI * 2);
        ctx.strokeStyle = 'rgba(56, 189, 248, 0.16)';
        ctx.lineWidth = 1;
        ctx.stroke();
      }
      for (let m = 0; m < 6; m++) {
        const ang = activeYaw + (m * Math.PI) / 6;
        const rx = Math.max(8, radius * Math.abs(Math.cos(ang)));
        ctx.beginPath();
        ctx.ellipse(cx, cy, rx, radius, 0, 0, Math.PI * 2);
        ctx.strokeStyle = 'rgba(31, 242, 204, 0.14)';
        ctx.stroke();
      }
      ctx.beginPath();
      ctx.ellipse(cx, cy, radius, radius * 0.35, 0, 0, Math.PI * 2);
      ctx.strokeStyle = 'rgba(56, 189, 248, 0.32)';
      ctx.stroke();

      const projected = (nodes || []).map((n) => {
        const cosY = Math.cos(activeYaw);
        const sinY = Math.sin(activeYaw);
        const rx = n.x * cosY - n.z * sinY;
        const rz = n.x * sinY + n.z * cosY;

        const cosP = Math.cos(pitch);
        const sinP = Math.sin(pitch);
        const ry = n.y * cosP - rz * sinP;
        const fz = n.y * sinP + rz * cosP;

        const scale = Math.max(0.45, Math.min(1.45, 1.9 / (2.5 - fz)));
        return {
          n,
          sx: cx + rx * radius * scale,
          sy: cy - ry * radius * scale,
          scale,
          fz
        };
      }).sort((a, b) => a.fz - b.fz);

      projected.forEach(({ n, sx, sy, scale }) => {
        const col = n.isBullishPool ? '#22F5A8' : '#FF596B';
        const rDot = (6 + 8 * (n.intensity || 0.5)) * scale;
        ctx.beginPath();
        ctx.moveTo(cx, cy);
        ctx.lineTo(sx, sy);
        ctx.strokeStyle = hexWithAlpha(col, 0.22);
        ctx.stroke();

        ctx.beginPath();
        ctx.arc(sx, sy, rDot * 1.9, 0, Math.PI * 2);
        ctx.fillStyle = hexWithAlpha(col, 0.22 * glow);
        ctx.fill();

        ctx.beginPath();
        ctx.arc(sx, sy, rDot, 0, Math.PI * 2);
        ctx.fillStyle = col;
        ctx.fill();

        if (scale > 0.78) {
          ctx.fillStyle = '#FFFFFF';
          ctx.font = 'bold 10px monospace';
          ctx.fillText(n.symbol || '', sx + rDot + 4, sy + 3);
        }
      });

      const id = requestAnimationFrame(render);
      activeRadarLoops.push(id);
    }
    const id = requestAnimationFrame(render);
    activeRadarLoops.push(id);
  }

  function drawOracleCanvas(canvas, scenario) {
    if (!canvas || !scenario) return;
    const w = canvas.clientWidth || 600;
    const h = canvas.clientHeight || 220;
    const { ctx } = prepCanvas(canvas, w, h);
    ctx.fillStyle = '#070C12';
    ctx.fillRect(0, 0, w, h);

    const midY = h * 0.5;
    const splitX = w * 0.30;
    const upY = h * 0.14;
    const downY = h * 0.86;
    const choppyPct = Number(scenario.choppyProbabilityPercent ?? 12);

    // Choppy consolidation corridor band
    const bandHalf = h * 0.11;
    ctx.fillStyle = 'rgba(255, 193, 69, 0.13)';
    ctx.fillRect(splitX, midY - bandHalf, w - splitX, bandHalf * 2);
    ctx.save();
    ctx.setLineDash([6, 5]);
    ctx.beginPath();
    ctx.moveTo(splitX, midY);
    ctx.lineTo(w - 16, midY);
    ctx.strokeStyle = 'rgba(255, 193, 69, 0.85)';
    ctx.lineWidth = 2;
    ctx.stroke();
    ctx.restore();

    ctx.beginPath();
    ctx.moveTo(12, midY + 12);
    ctx.lineTo(splitX, midY);
    ctx.strokeStyle = '#FFD166';
    ctx.lineWidth = 2.6;
    ctx.stroke();

    ctx.beginPath();
    ctx.arc(splitX, midY, 5, 0, Math.PI * 2);
    ctx.fillStyle = '#FFD166';
    ctx.fill();

    // Upward Path
    ctx.save();
    ctx.setLineDash([8, 6]);
    ctx.beginPath();
    ctx.moveTo(splitX, midY);
    ctx.quadraticCurveTo(w * 0.66, midY - (midY - upY) * 0.72, w - 16, upY);
    ctx.strokeStyle = '#22F5A8';
    ctx.lineWidth = 3;
    ctx.stroke();
    ctx.restore();

    // Downward Path
    ctx.save();
    ctx.setLineDash([8, 6]);
    ctx.beginPath();
    ctx.moveTo(splitX, midY);
    ctx.quadraticCurveTo(w * 0.66, midY + (downY - midY) * 0.72, w - 16, downY);
    ctx.strokeStyle = '#FF596B';
    ctx.lineWidth = 3;
    ctx.stroke();
    ctx.restore();

    ctx.font = 'bold 12px monospace';
    ctx.fillStyle = '#22F5A8';
    ctx.fillText(`▲ ${scenario.upProbabilityPercent}% UP -> ${Number(scenario.upTargetPrice).toFixed(scenario.decimals)}`, splitX + 14, upY + 14);
    ctx.fillStyle = '#FFC145';
    ctx.fillText(`〰 ${choppyPct}% CHOPPY`, splitX + 14, midY - 6);
    ctx.fillStyle = '#FF596B';
    ctx.fillText(`▼ ${scenario.downProbabilityPercent}% DOWN -> ${Number(scenario.downTargetPrice).toFixed(scenario.decimals)}`, splitX + 14, downY - 8);
  }

  function drawDreamCurveCanvas(canvas, points) {
    if (!canvas || !points || points.length < 2) return;
    const w = canvas.clientWidth || 600;
    const h = canvas.clientHeight || 210;
    const { ctx } = prepCanvas(canvas, w, h);
    ctx.fillStyle = '#070C12';
    ctx.fillRect(0, 0, w, h);

    const vals = points.map((p) => p.balanceUsd);
    const minV = Math.min(...vals);
    const maxV = Math.max(...vals, minV + 1);
    const span = maxV - minV;
    const stepX = (w - 32) / (points.length - 1);

    ctx.beginPath();
    points.forEach((p, idx) => {
      const x = 16 + idx * stepX;
      const y = h - 22 - ((p.balanceUsd - minV) / span) * (h - 44);
      if (idx === 0) ctx.moveTo(x, y);
      else ctx.lineTo(x, y);
    });
    ctx.strokeStyle = '#FFD166';
    ctx.lineWidth = 3;
    ctx.stroke();

    points.forEach((p, idx) => {
      const x = 16 + idx * stepX;
      const y = h - 22 - ((p.balanceUsd - minV) / span) * (h - 44);
      ctx.beginPath();
      ctx.arc(x, y, idx === points.length - 1 ? 5.5 : 3, 0, Math.PI * 2);
      ctx.fillStyle = '#1FF2CC';
      ctx.fill();
    });
  }

  function drawDigitalTwinCanvas(canvas, twin) {
    if (!canvas || !twin) return;
    const size = 150;
    const { ctx } = prepCanvas(canvas, size, size);
    const cx = size / 2;
    const cy = size / 2;
    const col = twin.stateKey === 'EMOTIONAL' ? '#FF596B' : twin.stateKey === 'CAUTIOUS' ? '#FFC145' : '#22F5A8';

    ctx.beginPath();
    ctx.arc(cx, cy, 56, 0, Math.PI * 2);
    ctx.fillStyle = hexWithAlpha(col, 0.14);
    ctx.fill();
    ctx.strokeStyle = col;
    ctx.lineWidth = 2.5;
    ctx.stroke();

    ctx.beginPath();
    ctx.arc(cx, cy - 16, 17, 0, Math.PI * 2);
    ctx.fillStyle = col;
    ctx.fill();

    ctx.beginPath();
    ctx.arc(cx, cy + 32, 28, Math.PI * 1.1, Math.PI * 1.9);
    ctx.strokeStyle = col;
    ctx.lineWidth = 5;
    ctx.lineCap = 'round';
    ctx.stroke();
  }

  function drawSparklineCanvas(canvas, candles, isUp) {
    if (!canvas || !candles || candles.length < 2) return;
    const w = canvas.clientWidth || 200;
    const h = canvas.clientHeight || 70;
    const { ctx } = prepCanvas(canvas, w, h);
    const closes = candles.map((c) => c.close);
    const minC = Math.min(...closes);
    const maxC = Math.max(...closes, minC + 1e-6);
    const span = maxC - minC;
    const stepX = w / (closes.length - 1);
    ctx.beginPath();
    closes.forEach((v, idx) => {
      const x = idx * stepX;
      const y = h - 6 - ((v - minC) / span) * (h - 12);
      if (idx === 0) ctx.moveTo(x, y);
      else ctx.lineTo(x, y);
    });
    ctx.strokeStyle = isUp ? '#22F5A8' : '#FF596B';
    ctx.lineWidth = 2;
    ctx.stroke();
  }

  function drawRoyalThroneCanvas(canvas, sentimentKey) {
    if (!canvas) return;
    const w = canvas.clientWidth || 340;
    const h = canvas.clientHeight || 190;
    const { ctx } = prepCanvas(canvas, w, h);
    ctx.clearRect(0, 0, w, h);

    const auraColor =
      sentimentKey === 'EXPLOSIVE'
        ? '#FF3B5C'
        : sentimentKey === 'CHOPPY'
        ? '#A855F7'
        : '#38BDF8';
    const cx = w / 2;
    const cy = h * 0.57;
    const r = Math.min(w, h) * 0.43;

    // Aura glow behind throne
    const grad = ctx.createRadialGradient(cx, cy, r * 0.1, cx, cy, r * 1.45);
    grad.addColorStop(0, hexWithAlpha(auraColor, 0.36));
    grad.addColorStop(0.65, hexWithAlpha('#FFD166', 0.14));
    grad.addColorStop(1, 'transparent');
    ctx.fillStyle = grad;
    ctx.beginPath();
    ctx.arc(cx, cy, r * 1.45, 0, Math.PI * 2);
    ctx.fill();

    ctx.save();
    ctx.setLineDash([12, 7]);
    ctx.beginPath();
    ctx.arc(cx, cy, r * 1.05, 0, Math.PI * 2);
    ctx.strokeStyle = hexWithAlpha(auraColor, 0.55);
    ctx.lineWidth = 2;
    ctx.stroke();
    ctx.restore();

    // Throne Backrest Spire
    const tw = r * 1.25;
    const th = r * 1.25;
    const topY = cy - th * 0.54;
    const botY = cy + th * 0.56;
    ctx.beginPath();
    ctx.moveTo(cx, topY - 8);
    ctx.lineTo(cx + tw * 0.36, topY + th * 0.22);
    ctx.lineTo(cx + tw * 0.52, topY + th * 0.18);
    ctx.lineTo(cx + tw * 0.45, botY);
    ctx.lineTo(cx - tw * 0.45, botY);
    ctx.lineTo(cx - tw * 0.52, topY + th * 0.18);
    ctx.lineTo(cx - tw * 0.36, topY + th * 0.22);
    ctx.closePath();
    const bgGrad = ctx.createLinearGradient(0, topY, 0, botY);
    bgGrad.addColorStop(0, '#1A2533');
    bgGrad.addColorStop(1, '#090F17');
    ctx.fillStyle = bgGrad;
    ctx.fill();
    ctx.strokeStyle = '#FFD166';
    ctx.lineWidth = 2.2;
    ctx.stroke();

    // Throne Pedestal & Armrests
    ctx.fillStyle = 'rgba(255, 209, 102, 0.22)';
    ctx.strokeStyle = '#FFD166';
    ctx.lineWidth = 1.6;
    ctx.beginPath();
    ctx.roundRect(cx - tw * 0.56, cy + th * 0.22, tw * 1.12, th * 0.24, 10);
    ctx.fill();
    ctx.stroke();

    // Hovering Sentiment Crown
    const crownY = topY - 22;
    const cw = 48;
    const ch = 22;
    ctx.beginPath();
    ctx.moveTo(cx - cw * 0.5, crownY + ch);
    ctx.lineTo(cx - cw * 0.58, crownY + ch * 0.2);
    ctx.lineTo(cx - cw * 0.25, crownY + ch * 0.55);
    ctx.lineTo(cx, crownY);
    ctx.lineTo(cx + cw * 0.25, crownY + ch * 0.55);
    ctx.lineTo(cx + cw * 0.58, crownY + ch * 0.2);
    ctx.lineTo(cx + cw * 0.5, crownY + ch);
    ctx.closePath();
    const crownGrad = ctx.createLinearGradient(0, crownY, 0, crownY + ch);
    crownGrad.addColorStop(0, '#FFD166');
    crownGrad.addColorStop(1, auraColor);
    ctx.fillStyle = crownGrad;
    ctx.fill();
    ctx.strokeStyle = 'rgba(255,255,255,0.85)';
    ctx.lineWidth = 1.4;
    ctx.stroke();
  }

  function drawWorldSessionsMapCanvas(canvas, sessions) {
    if (!canvas) return;
    const w = canvas.clientWidth || 620;
    const h = 195;
    const { ctx } = prepCanvas(canvas, w, h);
    ctx.fillStyle = '#050A11';
    ctx.fillRect(0, 0, w, h);

    // Tactical grid
    ctx.strokeStyle = 'rgba(43, 65, 80, 0.35)';
    ctx.lineWidth = 0.8;
    for (let i = 1; i <= 5; i++) {
      const y = (h * i) / 6;
      ctx.beginPath();
      ctx.moveTo(0, y);
      ctx.lineTo(w, y);
      ctx.stroke();
    }
    for (let i = 1; i <= 7; i++) {
      const x = (w * i) / 8;
      ctx.beginPath();
      ctx.moveTo(x, 0);
      ctx.lineTo(x, h);
      ctx.stroke();
    }

    const continents = [
      [[0.08, 0.2], [0.28, 0.16], [0.32, 0.34], [0.23, 0.48], [0.14, 0.42]],
      [[0.24, 0.54], [0.33, 0.58], [0.3, 0.84], [0.23, 0.82]],
      [[0.43, 0.18], [0.56, 0.16], [0.57, 0.34], [0.44, 0.36]],
      [[0.44, 0.41], [0.57, 0.42], [0.59, 0.66], [0.5, 0.8], [0.43, 0.6]],
      [[0.58, 0.16], [0.88, 0.2], [0.9, 0.45], [0.75, 0.52], [0.6, 0.42]],
      [[0.79, 0.64], [0.9, 0.66], [0.89, 0.82], [0.78, 0.78]]
    ];
    continents.forEach((poly) => {
      ctx.beginPath();
      poly.forEach(([fx, fy], idx) => {
        if (idx === 0) ctx.moveTo(w * fx, h * fy);
        else ctx.lineTo(w * fx, h * fy);
      });
      ctx.closePath();
      ctx.fillStyle = '#132433';
      ctx.fill();
      ctx.strokeStyle = 'rgba(31, 242, 204, 0.35)';
      ctx.lineWidth = 1;
      ctx.stroke();
    });

    const ny = { x: w * 0.26, y: h * 0.36, lbl: 'NY', info: sessions.find((s) => s.id === 'NY'), col: '#FFD166' };
    const ldn = { x: w * 0.48, y: h * 0.26, lbl: 'LDN', info: sessions.find((s) => s.id === 'LONDON'), col: '#22F5A8' };
    const tky = { x: w * 0.84, y: h * 0.36, lbl: 'TKY', info: sessions.find((s) => s.id === 'TOKYO'), col: '#1FF2CC' };

    ctx.save();
    ctx.setLineDash([9, 6]);
    ctx.beginPath();
    ctx.moveTo(ny.x, ny.y);
    ctx.quadraticCurveTo((ny.x + ldn.x) / 2, h * 0.1, ldn.x, ldn.y);
    ctx.strokeStyle = 'rgba(255, 209, 102, 0.48)';
    ctx.lineWidth = 1.5;
    ctx.stroke();

    ctx.beginPath();
    ctx.moveTo(ldn.x, ldn.y);
    ctx.quadraticCurveTo((ldn.x + tky.x) / 2, h * 0.1, tky.x, tky.y);
    ctx.strokeStyle = 'rgba(31, 242, 204, 0.48)';
    ctx.stroke();
    ctx.restore();

    [ny, ldn, tky].forEach((b) => {
      const active = Boolean(b.info?.isOpenNow);
      const c = active ? b.col : '#7D95A5';
      if (active) {
        ctx.beginPath();
        ctx.arc(b.x, b.y, 17, 0, Math.PI * 2);
        ctx.fillStyle = hexWithAlpha(c, 0.24);
        ctx.fill();
        ctx.beginPath();
        ctx.arc(b.x, b.y, 11, 0, Math.PI * 2);
        ctx.strokeStyle = hexWithAlpha(c, 0.65);
        ctx.lineWidth = 1.4;
        ctx.stroke();
      }
      ctx.beginPath();
      ctx.arc(b.x, b.y, active ? 6 : 4, 0, Math.PI * 2);
      ctx.fillStyle = c;
      ctx.fill();
      if (active) {
        ctx.beginPath();
        ctx.arc(b.x, b.y, 2.2, 0, Math.PI * 2);
        ctx.fillStyle = '#FFFFFF';
        ctx.fill();
      }
      ctx.fillStyle = active ? '#FFFFFF' : '#94A3B8';
      ctx.font = 'bold 10px monospace';
      ctx.fillText(b.lbl, b.x + 10, b.y + 4);
    });
  }

  function drawPulseMeterCanvas(canvas, pulseScore) {
    if (!canvas) return;
    const score = Math.max(0, Math.min(100, Number(pulseScore) || 50));
    const width = canvas.clientWidth || 300;
    const height = 114;
    const { ctx, w, h } = prepCanvas(canvas, width, height);

    const cx = w / 2;
    const cy = h - 14;
    const r = Math.min(w * 0.36, h * 0.78);
    const accent = score >= 65 ? '#22F5A8' : score <= 35 ? '#FF596B' : '#FFC145';

    // Track
    ctx.beginPath();
    ctx.arc(cx, cy, r, Math.PI, Math.PI * 2);
    ctx.strokeStyle = '#070C10';
    ctx.lineWidth = 12;
    ctx.lineCap = 'round';
    ctx.stroke();

    // Bear zone & Bull zone highlights
    ctx.beginPath();
    ctx.arc(cx, cy, r, Math.PI, Math.PI + Math.PI * 0.35);
    ctx.strokeStyle = 'rgba(255, 89, 107, 0.28)';
    ctx.lineWidth = 12;
    ctx.lineCap = 'butt';
    ctx.stroke();

    ctx.beginPath();
    ctx.arc(cx, cy, r, Math.PI + Math.PI * 0.65, Math.PI * 2);
    ctx.strokeStyle = 'rgba(34, 245, 168, 0.28)';
    ctx.stroke();

    // Active sweep
    const endAngle = Math.PI + (score / 100) * Math.PI;
    ctx.beginPath();
    ctx.arc(cx, cy, r, Math.PI, endAngle);
    ctx.strokeStyle = accent;
    ctx.lineWidth = 12;
    ctx.lineCap = 'round';
    ctx.stroke();

    // Needle
    const nx = cx + Math.cos(endAngle) * (r - 10);
    const ny = cy + Math.sin(endAngle) * (r - 10);
    ctx.beginPath();
    ctx.moveTo(cx, cy);
    ctx.lineTo(nx, ny);
    ctx.strokeStyle = '#FFFFFF';
    ctx.lineWidth = 2.5;
    ctx.lineCap = 'round';
    ctx.stroke();

    ctx.beginPath();
    ctx.arc(cx, cy, 6, 0, Math.PI * 2);
    ctx.fillStyle = accent;
    ctx.fill();
  }

  return {
    clearRadarLoops,
    startRadialGaugeWithRadar,
    drawSemiGauge,
    drawCandlestickChart,
    drawStrengthFlowChart,
    drawNewsReactionChart,
    startWhaleMap3D,
    drawOracleCanvas,
    drawDreamCurveCanvas,
    drawDigitalTwinCanvas,
    drawSparklineCanvas,
    drawRoyalThroneCanvas,
    drawWorldSessionsMapCanvas,
    drawPulseMeterCanvas
  };
})();
