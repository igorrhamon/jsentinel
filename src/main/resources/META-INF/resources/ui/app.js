const REFRESH_INTERVAL = 15000;
let intervalId;
let lastBudgetSnapshot = null;
let activeTab = 'health';

function formatRatio(v) {
  if (v === null || v === undefined) return 'n/a';
  if (typeof v !== 'number') return String(v);
  // mostragem em % quando for ratio < 1
  if (Math.abs(v) < 1) return (v * 100).toFixed(2) + '%';
  return v.toFixed(4);
}

async function fetchHealth() {
  const servicesEl = document.getElementById('servicesList');
  try {
    servicesEl.textContent = 'Carregando...';
    const [healthRes, budgetRes] = await Promise.all([fetch('/api/v1/health'), fetch('/api/v1/error-budget')]);
    if (!healthRes.ok) throw new Error('HTTP ' + healthRes.status);
    const data = await healthRes.json();
    const budget = budgetRes.ok ? await budgetRes.json() : null;
    lastBudgetSnapshot = budget;
    updateUI(data, budget);
    if (activeTab === 'budget') renderErrorBudgetPage();
  } catch (e) {
    servicesEl.textContent = 'Erro ao carregar: ' + e.message;
    const gs = document.getElementById('globalStatus');
    gs.textContent = 'ERROR';
    gs.className = 'status unknown';
  }
}

function updateUI(data, budgetSnapshot) {
  const gs = document.getElementById('globalStatus');
  gs.textContent = data.globalStatus || '—';
  gs.className = 'status ' + ((data.globalStatus || '').toLowerCase());

  const list = document.getElementById('servicesList');
  list.innerHTML = '';
  if (!data.services || data.services.length === 0) {
    list.textContent = 'Nenhum serviço configurado';
    return;
  }

  data.services.forEach(svc => {
    const wrapper = document.createElement('div');
    wrapper.className = 'service';

    const title = document.createElement('h3');
    title.textContent = svc.serviceName;

    const badge = document.createElement('span');
    badge.className = 'badge ' + (svc.compositeStatus || 'unknown').toLowerCase();
    badge.textContent = svc.compositeStatus || 'UNKNOWN';
    title.appendChild(badge);

    // aggregated budget from server
    const svcBudget = budgetSnapshot && Array.isArray(budgetSnapshot.services)
      ? budgetSnapshot.services.find(s => s.serviceName === svc.serviceName)
      : null;
    if (svcBudget) {
      const agg = document.createElement('span');
      agg.className = 'agg-summary';
      const pct = (svcBudget.percentUsed == null || isNaN(svcBudget.percentUsed) || !isFinite(svcBudget.percentUsed)) ? null : Math.max(0, Math.min(100, svcBudget.percentUsed));
      if (pct == null) {
        agg.textContent = 'Budget: n/a';
      } else {
        agg.innerHTML = `Budget: <strong>${pct.toFixed(1)}% used</strong>`;
      }
      title.appendChild(agg);
    }
    wrapper.appendChild(title);

    const table = document.createElement('table');
    table.className = 'sli-table';
    const headerRow = document.createElement('tr');
    ['SLI','Measured','Target','Status','Budget'].forEach(h => { const th = document.createElement('th'); th.textContent = h; headerRow.appendChild(th); });
    table.appendChild(headerRow);

    (svc.sliResults || []).forEach(sli => {
      const tr = document.createElement('tr');
      const tdId = document.createElement('td'); tdId.textContent = sli.sliId || '—'; tr.appendChild(tdId);
      const tdMeasured = document.createElement('td'); tdMeasured.textContent = sli.measuredValue == null ? 'n/a' : formatRatio(sli.measuredValue); tr.appendChild(tdMeasured);
      const tdTarget = document.createElement('td'); tdTarget.textContent = sli.targetValue == null ? 'n/a' : formatRatio(sli.targetValue); tr.appendChild(tdTarget);
      const tdStatus = document.createElement('td'); tdStatus.textContent = sli.status || 'UNKNOWN'; tdStatus.className = 'cell-status ' + (sli.status || 'unknown').toLowerCase(); tr.appendChild(tdStatus);
      // Budget column (use server-provided budgets when available)
      const serverSli = svcBudget && svcBudget.slis ? svcBudget.slis.find(x => x.sliId === sli.sliId && x.policyId === sli.policyId) : null;
      const tdBudget = document.createElement('td'); tdBudget.className = 'budget-cell';
      const bar = document.createElement('div'); bar.className = 'budget-bar';
      const inner = document.createElement('div'); inner.className = 'budget-bar-inner';
      const serverPct = serverSli && typeof serverSli.percentUsed === 'number' ? serverSli.percentUsed : NaN;
      const computed = computeErrorBudget(sli);
      const usedPct = isFinite(serverPct) ? serverPct : computed.percentUsed;
      const pct = isFinite(usedPct) ? Math.max(0, Math.min(100, usedPct)) : 100;
      inner.style.width = pct + '%';
      // color based on configured thresholds or defaults
      const infoT = serverSli ? serverSli.infoThresholdPercent : null;
      const warnT = serverSli ? serverSli.warningThresholdPercent : null;
      const critT = serverSli ? serverSli.criticalThresholdPercent : null;
      if (critT != null && isFinite(usedPct) && usedPct >= critT) inner.style.background = 'var(--danger)';
      else if (warnT != null && isFinite(usedPct) && usedPct >= warnT) inner.style.background = '#d97706';
      else if (infoT != null && isFinite(usedPct) && usedPct >= infoT) inner.style.background = 'var(--accent)';
      else if (usedPct < 50) inner.style.background = 'var(--success)';
      else inner.style.background = '#d97706';
      bar.appendChild(inner);
      tdBudget.appendChild(bar);
      const meta = document.createElement('div'); meta.className = 'budget-meta';
      const leftLabel = document.createElement('div');
      leftLabel.textContent = (serverSli && serverSli.label) ? serverSli.label : (computed.label || '—');
      const rightLabel = document.createElement('div');
      rightLabel.textContent = isFinite(usedPct) ? (usedPct*1).toFixed(1) + '% used' : 'N/A';
      meta.appendChild(leftLabel);

      // thresholds legend
      if (infoT != null || warnT != null || critT != null) {
        const legend = document.createElement('span'); legend.className = 'threshold-legend';
        const parts = [];
        if (infoT != null) parts.push('I:' + infoT);
        if (warnT != null) parts.push('W:' + warnT);
        if (critT != null) parts.push('C:' + critT);
        legend.textContent = parts.join(' ');
        meta.appendChild(legend);
      }

      meta.appendChild(rightLabel);
      // timeline button
      const timelineBtn = document.createElement('button'); timelineBtn.className = 'timeline-btn'; timelineBtn.textContent = 'Timeline';
      timelineBtn.addEventListener('click', () => toggleTimeline(tr, sli.policyId, svc.serviceName, sli.sliId, {info: infoT, warning: warnT, critical: critT}));
      meta.appendChild(timelineBtn);

      tdBudget.appendChild(meta);
      tr.appendChild(tdBudget);

      table.appendChild(tr);
    });

    wrapper.appendChild(table);
    list.appendChild(wrapper);
  });
}

function computeErrorBudget(sli) {
  const result = { percentUsed: NaN, label: '—' };
  const measured = (sli.measuredValue == null) ? NaN : Number(sli.measuredValue);
  const target = (sli.targetValue == null) ? NaN : Number(sli.targetValue);
  const type = (sli.sliType || '').toUpperCase();
  // try to compute window duration
  let windowSec = NaN;
  try {
    if (sli.windowStart && sli.windowEnd) {
      const s = Date.parse(sli.windowStart);
      const e = Date.parse(sli.windowEnd);
      if (!isNaN(s) && !isNaN(e)) windowSec = Math.max(1, (e - s) / 1000);
    }
  } catch (e) {
    windowSec = NaN;
  }

  if (type === 'AVAILABILITY') {
    if (isFinite(measured) && isFinite(target) && isFinite(windowSec)) {
      const allowed = (1 - target) * windowSec; // seconds allowed to be down
      const actual = (1 - measured) * windowSec; // seconds actually down
      if (allowed <= 0) {
        result.percentUsed = actual > 0 ? Infinity : 0;
        result.label = (actual/60).toFixed(2) + ' min down';
      } else {
        result.percentUsed = (actual / allowed) * 100;
        result.label = Math.max(0, (allowed - actual) / 60).toFixed(2) + ' min left';
      }
    }
  } else {
    // default: assume ratio-like SLI (error rate). percentUsed = measured/target
    if (isFinite(measured) && isFinite(target) && target > 0) {
      result.percentUsed = (measured / target) * 100;
      result.label = (Math.max(0, (1 - (measured / target)) * 100)).toFixed(1) + '% left';
    }
  }
  return result;
}

function toggleTimeline(tr, policyId, serviceName, sliId, thresholds) {
  // if next row is timeline, remove it
  const next = tr.nextSibling;
  if (next && next.classList && next.classList.contains('timeline-row')) {
    next.remove();
    return;
  }

  const row = document.createElement('tr');
  row.className = 'timeline-row';
  const td = document.createElement('td'); td.colSpan = 5;
  const canvas = document.createElement('canvas');
  canvas.className = 'timeline-canvas';
  // set canvas pixel size for crispness
  const width = Math.min(900, Math.max(320, document.getElementById('app').clientWidth - 80));
  const height = 120;
  canvas.width = width * 2; canvas.height = height * 2; canvas.style.width = width + 'px'; canvas.style.height = height + 'px';
  td.appendChild(canvas);
  const info = document.createElement('div'); info.style.marginTop = '6px'; info.style.fontSize = '12px'; info.style.color = 'var(--muted)';
  info.textContent = 'carregando histórico ...';
  td.appendChild(info);
  row.appendChild(td);
  tr.parentNode.insertBefore(row, tr.nextSibling);

  fetch(`/api/v1/error-budget/history?policyId=${encodeURIComponent(policyId)}&serviceName=${encodeURIComponent(serviceName)}&sliId=${encodeURIComponent(sliId)}&samples=120`)
    .then(res => res.ok ? res.json() : Promise.reject(new Error('HTTP ' + res.status)))
    .then(samples => {
      info.textContent = '';
      drawTimeline(canvas, samples, thresholds);
    }).catch(err => {
      info.textContent = 'Erro ao carregar histórico: ' + err.message;
    });
}

function drawTimeline(canvas, samples, thresholds) {
  const ctx = canvas.getContext('2d');
  // device pixel ratio: canvas is often created with width/height multiplied
  // by DPR for crisp rendering. Compute logical (CSS) width/height and
  // draw using those coordinates so mapping is consistent.
  const DPR = window.devicePixelRatio || 1;
  const Wpx = canvas.width / DPR; const Hpx = canvas.height / DPR;
  ctx.setTransform(1,0,0,1,0,0); // reset any previous transform
  ctx.clearRect(0,0,canvas.width,canvas.height);
  ctx.scale(DPR, DPR);
  if (!samples || samples.length === 0) {
    ctx.fillStyle = '#6b7280'; ctx.font = (14*DPR)+'px sans-serif'; ctx.fillText('Sem dados', 10*DPR, 20*DPR); return;
  }

  const vals = samples.map(s => (typeof s.percentUsed === 'number' && isFinite(s.percentUsed)) ? s.percentUsed : NaN);
  const n = vals.length;
  const padL = 40, padR = 12, padT = 12, padB = 24;
  // compute maxY
  let maxVal = 100;
  for (let v of vals) if (isFinite(v) && v > maxVal) maxVal = v;
  ['info','warning','critical'].forEach(k => { const t = thresholds && thresholds[k]; if (typeof t === 'number' && isFinite(t) && t > maxVal) maxVal = t; });

  const plotW = Wpx - padL - padR; const plotH = Hpx - padT - padB;
  // helper to map value to y
  const mapX = i => padL + (i / Math.max(1, n-1)) * plotW;
  const mapY = v => padT + (1 - (v / Math.max(1, maxVal))) * plotH;

  // draw grid lines
  ctx.strokeStyle = '#e6edf3'; ctx.lineWidth = 1;
  ctx.beginPath();
  for (let g=0; g<=4; g++) {
    const y = padT + (g/4)*plotH; ctx.moveTo(padL, y); ctx.lineTo(padL+plotW, y);
  }
  ctx.stroke();

  // draw thresholds
  function drawThresh(val, color, label) {
    if (!(typeof val === 'number' && isFinite(val))) return;
    const y = mapY(val);
    ctx.strokeStyle = color; ctx.setLineDash([6,4]); ctx.lineWidth = 1;
    ctx.beginPath(); ctx.moveTo(padL, y); ctx.lineTo(padL+plotW, y); ctx.stroke(); ctx.setLineDash([]);
    ctx.fillStyle = color; ctx.font = (11) + 'px sans-serif'; ctx.fillText(label + ':' + val, padL + 6, y - 6);
  }
  drawThresh(thresholds && thresholds.info, 'rgba(11,95,255,0.8)', 'I');
  drawThresh(thresholds && thresholds.warning, 'rgba(217,119,6,0.9)', 'W');
  drawThresh(thresholds && thresholds.critical, 'rgba(220,38,38,0.95)', 'C');

  // draw area under curve
  ctx.beginPath();
  let started = false;
  for (let i=0;i<n;i++) {
    const v = vals[i];
    if (!isFinite(v)) { started = false; continue; }
    const x = mapX(i); const y = mapY(v);
    if (!started) { ctx.moveTo(x, y); started = true; } else { ctx.lineTo(x, y); }
  }
  ctx.lineTo(padL+plotW, padT+plotH); ctx.lineTo(padL, padT+plotH); ctx.closePath();
  ctx.fillStyle = 'rgba(11,95,255,0.12)'; ctx.fill();
  // stroke line
  ctx.beginPath(); started = false;
  for (let i=0;i<n;i++) {
    const v = vals[i]; if (!isFinite(v)) { started = false; continue; }
    const x = mapX(i); const y = mapY(v);
    if (!started) { ctx.moveTo(x,y); started = true; } else { ctx.lineTo(x,y); }
  }
  ctx.strokeStyle = 'rgba(11,95,255,0.9)'; ctx.lineWidth = 2; ctx.stroke();

  // left axis labels (max and 0)
  ctx.fillStyle = '#6b7280'; ctx.font = (12) + 'px sans-serif'; ctx.fillText(maxVal.toFixed(0) + '%', 6, padT + 12);
  ctx.fillText('0%', 6, padT + plotH);

  // --- simple prediction & stability detection ---
  // compute linear regression (slope) and stddev to forecast next point
  const finiteVals = vals.map((v,i) => ({v,i})).filter(x => isFinite(x.v));
  if (finiteVals.length >= 2) {
    const m = finiteVals.length;
    const meanX = finiteVals.reduce((s,x)=>s+x.i,0)/m;
    const meanY = finiteVals.reduce((s,x)=>s+x.v,0)/m;
    let num=0, den=0, sumSq=0;
    for (const p of finiteVals) { num += (p.i-meanX)*(p.v-meanY); den += (p.i-meanX)*(p.i-meanX); sumSq += (p.v-meanY)*(p.v-meanY); }
    const slope = den === 0 ? 0 : num/den;
    const intercept = meanY - slope*meanX;
    const forecastX = finiteVals[finiteVals.length-1].i + 1;
    const forecastY = intercept + slope*forecastX;
    // stddev
    const variance = m>1 ? sumSq/(m-1) : 0;
    const stddev = Math.sqrt(Math.max(0, variance));

    // draw forecast point
    const fx = mapX(forecastX);
    const fy = mapY(forecastY);
    ctx.fillStyle = '#0b5fff'; ctx.beginPath(); ctx.arc(fx, fy, 4, 0, Math.PI*2); ctx.fill();
    ctx.fillStyle = '#0b1220'; ctx.font = '11px sans-serif';
    ctx.fillText('next: ' + (isFinite(forecastY)? forecastY.toFixed(1) + '%' : 'n/a'), fx + 6, Math.max(12, fy - 6));

    // stability detection: if stddev small relative to mean
    if (stddev < Math.max(0.1, Math.abs(meanY)*0.005)) {
      ctx.fillStyle = 'rgba(0,0,0,0.6)'; ctx.font = '11px sans-serif'; ctx.fillText('valores estáveis (baixo desvio)', padL + 6, padT + plotH - 6);
    }

    // warn if forecast close to any threshold
    ['info','warning','critical'].forEach(k => {
      const t = thresholds && thresholds[k];
      if (typeof t === 'number' && isFinite(forecastY)) {
        const diff = Math.abs(forecastY - t);
        if (diff <= Math.max(1, t*0.05)) {
          // draw marker line and label
          const ty = mapY(t);
          ctx.strokeStyle = 'rgba(220,38,38,0.9)'; ctx.setLineDash([4,3]); ctx.lineWidth = 1; ctx.beginPath(); ctx.moveTo(fx, ty); ctx.lineTo(fx, ty+10); ctx.stroke(); ctx.setLineDash([]);
          ctx.fillStyle = 'rgba(220,38,38,0.95)'; ctx.fillText('próx. ' + k + ' ('+t+')', fx + 8, ty - 4);
        }
      }
    });
  }
}

function severityClass(pct, infoT, warnT, critT) {
  if (!isFinite(pct)) return 'unknown';
  if (critT != null && pct >= critT) return 'critical';
  if (warnT != null && pct >= warnT) return 'warning';
  if (infoT != null && pct >= infoT) return 'info';
  if (pct >= 100) return 'critical';
  if (pct >= 75) return 'warning';
  if (pct >= 50) return 'info';
  return 'ok';
}

function barColor(cls) {
  if (cls === 'critical') return 'var(--danger)';
  if (cls === 'warning') return '#d97706';
  if (cls === 'info') return 'var(--accent)';
  return 'var(--success)';
}

function renderErrorBudgetPage() {
  const container = document.getElementById('budgetContent');
  if (!lastBudgetSnapshot || !lastBudgetSnapshot.services || lastBudgetSnapshot.services.length === 0) {
    container.textContent = 'Nenhum dado disponível. Aguarde o próximo ciclo de avaliação.';
    return;
  }
  container.innerHTML = '';

  lastBudgetSnapshot.services.forEach(svc => {
    const card = document.createElement('div');
    card.className = 'budget-service-card';

    // Header with service name + aggregate bar
    const header = document.createElement('div');
    header.className = 'budget-service-header';

    const title = document.createElement('h3');
    title.className = 'budget-service-title';
    title.textContent = svc.serviceName;
    header.appendChild(title);

    const aggPct = (svc.percentUsed != null && isFinite(svc.percentUsed)) ? Math.max(0, Math.min(100, svc.percentUsed)) : null;
    const aggBar = document.createElement('div'); aggBar.className = 'budget-agg-bar';
    const aggInner = document.createElement('div'); aggInner.className = 'budget-agg-bar-inner';
    if (aggPct != null) {
      const cls = severityClass(svc.percentUsed, null, null, null);
      aggInner.style.width = aggPct + '%';
      aggInner.style.background = barColor(cls);
    }
    aggBar.appendChild(aggInner);
    header.appendChild(aggBar);

    const aggLabel = document.createElement('span');
    aggLabel.className = 'budget-agg-label';
    aggLabel.textContent = aggPct != null ? aggPct.toFixed(1) + '% usado' : 'n/a';
    header.appendChild(aggLabel);

    card.appendChild(header);

    // Per-SLI rows
    (svc.slis || []).forEach(sli => {
      const row = document.createElement('div');
      row.className = 'budget-sli-row';

      const name = document.createElement('div');
      name.className = 'budget-sli-name';
      name.textContent = sli.sliId + (sli.policyId ? '  ·  ' + sli.policyId : '');
      row.appendChild(name);

      const meta = document.createElement('div');
      meta.className = 'budget-sli-meta';

      const usedPct = (sli.percentUsed != null && isFinite(sli.percentUsed)) ? sli.percentUsed : NaN;
      const clampedPct = isFinite(usedPct) ? Math.max(0, Math.min(100, usedPct)) : 100;
      const cls = severityClass(usedPct, sli.infoThresholdPercent, sli.warningThresholdPercent, sli.criticalThresholdPercent);

      const sliBar = document.createElement('div'); sliBar.className = 'budget-sli-bar';
      const sliInner = document.createElement('div'); sliInner.className = 'budget-sli-bar-inner';
      sliInner.style.width = clampedPct + '%';
      sliInner.style.background = barColor(cls);
      sliBar.appendChild(sliInner);
      meta.appendChild(sliBar);

      const sliLabel = document.createElement('span');
      sliLabel.className = 'budget-sli-label';
      sliLabel.textContent = (sli.label || '—') + '  ·  ' + (isFinite(usedPct) ? usedPct.toFixed(1) + '% usado' : 'n/a');
      meta.appendChild(sliLabel);

      row.appendChild(meta);

      // History chart (always visible)
      const DPR = window.devicePixelRatio || 2;
      const chartWidth = Math.min(900, Math.max(320, document.getElementById('app').clientWidth - 80));
      const chartHeight = 140;
      const canvas = document.createElement('canvas');
      canvas.className = 'budget-chart-canvas';
      canvas.width = chartWidth * DPR; canvas.height = chartHeight * DPR;
      canvas.style.width = chartWidth + 'px'; canvas.style.height = chartHeight + 'px';
      row.appendChild(canvas);

      const loadingMsg = document.createElement('div');
      loadingMsg.style.cssText = 'font-size:12px;color:var(--muted);margin-top:4px';
      loadingMsg.textContent = 'carregando histórico…';
      row.appendChild(loadingMsg);

      card.appendChild(row);

      // Fetch and draw history
      const thresholds = { info: sli.infoThresholdPercent, warning: sli.warningThresholdPercent, critical: sli.criticalThresholdPercent };
      fetch(`/api/v1/error-budget/history?policyId=${encodeURIComponent(sli.policyId)}&serviceName=${encodeURIComponent(svc.serviceName)}&sliId=${encodeURIComponent(sli.sliId)}&samples=120`)
        .then(r => r.ok ? r.json() : Promise.reject(new Error('HTTP ' + r.status)))
        .then(samples => { loadingMsg.textContent = ''; drawTimeline(canvas, samples, thresholds); })
        .catch(err => { loadingMsg.textContent = 'Erro: ' + err.message; });
    });

    container.appendChild(card);
  });
}

// Tab switching
document.querySelectorAll('.tab').forEach(btn => {
  btn.addEventListener('click', () => {
    document.querySelectorAll('.tab').forEach(t => t.classList.remove('active'));
    document.querySelectorAll('.tab-panel').forEach(p => p.classList.add('hidden'));
    btn.classList.add('active');
    activeTab = btn.dataset.tab;
    document.getElementById('tab-' + activeTab).classList.remove('hidden');
    if (activeTab === 'budget') renderErrorBudgetPage();
  });
});

document.getElementById('refreshBtn').addEventListener('click', fetchHealth);
document.getElementById('autoRefresh').addEventListener('change', (e) => {
  if (e.target.checked) startAuto(); else stopAuto();
});

function startAuto() { stopAuto(); intervalId = setInterval(fetchHealth, REFRESH_INTERVAL); }
function stopAuto() { if (intervalId) { clearInterval(intervalId); intervalId = null; } }

// inicializa
fetchHealth(); startAuto();
