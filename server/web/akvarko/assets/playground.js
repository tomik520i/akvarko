/* Zkušební akvárko / Playground: sestav si akvárium na zkoušku a hned uvidíš kompatibilitu (pravidla z compat.js). */
(() => {
  const data = JSON.parse(document.getElementById('pg-data')?.textContent || '{}');
  const lang = data.lang === 'en' ? 'en' : 'cs';
  const en = lang === 'en';
  const T = (cs, eng) => (en ? eng : cs);
  const species = data.species || [];
  const byId = Object.fromEntries(species.map(s => [s.id, s]));
  const C = window.AkvCompat;
  if (!C || !species.length) return;
  const $ = id => document.getElementById(id);
  const esc = s => String(s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const fa = (n, extra = '') => `<i class="fa-solid fa-${n}${extra ? ' ' + extra : ''}" aria-hidden="true"></i>`;
  const num = d => C.fmt(d, en);
  const fold = s => String(s).toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '');
  const LV = ['ok', 'warn', 'bad'];
  const LV_ICON = ['circle-check', 'triangle-exclamation', 'ban'];

  const DEF_TEMP = { T: 25, C: 18, M: 25 };
  const WT = { T: 'TROPICAL', C: 'COLD', M: 'MARINE' };
  const state = { vol: 100, water: 'T', temp: 25, stock: [] }; // stock: [{ id, count }]
  const clampCount = n => Math.max(1, Math.min(999, n | 0));
  const stockItems = () => state.stock.filter(i => byId[i.id]).map(i => ({ species: byId[i.id], count: i.count }));
  const defCount = s => Math.max(s.school || 0, 1);

  // ---------------------------------------------------------------- URL hash
  function toHash() {
    const p = [`v=${state.vol}`, `w=${state.water}`];
    if (state.temp != null) p.push(`t=${state.temp}`);
    if (state.stock.length) p.push('s=' + state.stock.map(i => `${i.id}:${i.count}`).join(','));
    return '#' + p.join('&');
  }
  function fromHash() {
    const h = location.hash.slice(1);
    if (!h || !h.includes('=')) return false;
    const q = {};
    for (const part of h.split('&')) { const i = part.indexOf('='); if (i > 0) q[part.slice(0, i)] = decodeURIComponent(part.slice(i + 1)); }
    const v = parseInt(q.v, 10);
    state.vol = v >= 1 && v <= 10000 ? v : 100;
    state.water = q.w === 'C' || q.w === 'M' ? q.w : 'T';
    if (q.t === undefined) state.temp = null;
    else { const t = parseFloat(q.t); state.temp = t >= 5 && t <= 40 ? t : DEF_TEMP[state.water]; }
    state.stock = [];
    for (const part of (q.s || '').split(',')) {
      const [id, c] = part.split(':');
      if (byId[id] && !state.stock.some(i => i.id === id)) state.stock.push({ id, count: clampCount(parseInt(c, 10) || defCount(byId[id])) });
    }
    return true;
  }

  // ---------------------------------------------------------------- vykreslení
  const stockUl = $('pg-stock');
  function renderControls() {
    $('pg-vol').value = state.vol;
    $('pg-vol-range').value = Math.min(1000, Math.max(10, state.vol));
    $('pg-vol-range').style.setProperty('--pct', ((Math.min(1000, Math.max(10, state.vol)) - 10) / 990 * 100) + '%');
    for (const b of document.querySelectorAll('[data-water]')) {
      const on = b.dataset.water === state.water;
      b.classList.toggle('on', on); b.setAttribute('aria-pressed', on);
    }
    const t = $('pg-temp');
    if (document.activeElement !== t) t.value = state.temp == null ? '' : state.temp;
  }

  function renderStock(rep) {
    const worst = {};
    for (const is of rep.issues) for (const id of is.speciesIds) worst[id] = Math.max(worst[id] ?? 0, is.level);
    $('pg-empty').hidden = state.stock.length > 0;
    const focused = document.activeElement?.closest?.('[data-row]')?.dataset.row;
    const focusedAct = document.activeElement?.dataset?.act;
    stockUl.innerHTML = state.stock.map(i => {
      const s = byId[i.id];
      const lv = worst[i.id] ?? 0;
      const sch = s.school > 0 && i.count < s.school;
      return `<li class="pg-item lvl-${lv}" data-row="${esc(s.id)}">
        <img src="${esc(s.img)}" alt="" width="56" height="42" loading="lazy">
        <div class="pg-name"><b>${esc(s.name)}</b><i>${esc(s.latin)}</i>
          ${s.school > 0 ? `<small class="${sch ? 'pg-low' : ''}">${fa('users')} ${T('hejno od', 'group of')} ${s.school}+</small>` : ''}</div>
        <div class="pg-count" role="group" aria-label="${esc(T('Počet: ', 'Count: ') + s.name)}">
          <button type="button" class="btn small secondary" data-act="minus" aria-label="${esc(T('Méně', 'Fewer'))}"${i.count <= 1 ? ' disabled' : ''}>${fa('minus')}</button>
          <input type="number" min="1" max="999" value="${i.count}" data-act="num" aria-label="${esc(T('Počet kusů', 'Number of animals'))}">
          <button type="button" class="btn small secondary" data-act="plus" aria-label="${esc(T('Více', 'More'))}">${fa('plus')}</button>
        </div>
        <span class="pg-lvl lvl ${LV[lv]}" title="${esc([T('v pohodě', 'fine'), T('opatrně', 'with care'), T('problém', 'problem')][lv])}">${fa(LV_ICON[lv])}</span>
        <button type="button" class="btn small secondary" data-act="remove" aria-label="${esc(T('Odebrat ', 'Remove ') + s.name)}">${fa('xmark')}</button>
      </li>`;
    }).join('');
    if (focused) stockUl.querySelector(`[data-row="${CSS.escape(focused)}"] [data-act="${focusedAct}"]`)?.focus({ preventScroll: true });
  }

  function bar(min, max, lo, hi, mark, fmtv, label, icon) {
    const pct = v => Math.max(0, Math.min(100, ((v - min) / (max - min)) * 100));
    return `<div class="pg-bar"><div class="pg-bar-h">${fa(icon)} <b>${label}</b> <span>${lo == null ? `<span class="lvl bad">${T('nesedí', 'no overlap')}</span>` : `${fmtv(lo)}–${fmtv(hi)}`}</span></div>
      <div class="pg-track" aria-hidden="true">${lo == null ? '' : `<i class="seg" style="left:${pct(lo)}%;width:${Math.max(1.5, pct(hi) - pct(lo))}%"></i>`}${mark == null ? '' : `<i class="mark" style="left:${pct(mark)}%"></i>`}</div>
      <div class="pg-scale"><span>${fmtv(min)}</span><span>${fmtv(max)}</span></div></div>`;
  }

  const aiData = () => ({ volume: state.vol, water: WT[state.water], temp: state.temp ?? DEF_TEMP[state.water], stock: state.stock.filter(i => byId[i.id]).map(i => ({ species: byId[i.id], count: i.count })) });
  function renderAsk(empty) {
    const box = $('pg-askai');
    if (!window.AkvAskAi) { box.hidden = true; return; }
    box.hidden = false;
    if (!box.firstChild) {
      const b = document.createElement('button'); b.type = 'button'; b.className = 'btn pg-askai-btn';
      b.innerHTML = fa('wand-magic-sparkles') + ' <span></span>';
      b.querySelector('span').textContent = T('Zeptat se AI', 'Ask an AI');
      b.addEventListener('click', () => window.AkvAskAi.open({ intent: 'plan_tank', lang, data: aiData() }));
      box.appendChild(b);
      const p = document.createElement('p'); p.className = 'muted';
      p.textContent = T('Sestaví dotaz k tvému akváriu, který si zkopíruješ do libovolné AI.', 'Builds a question about your tank that you can copy into any AI.');
      box.appendChild(p);
    }
  }

  function renderResult(rep) {
    const v = $('pg-verdict');
    const items = stockItems();
    const empty = !items.length;
    renderAsk(empty);
    const lv = rep.level;
    v.className = `card pg-verdict lvl-${empty ? 'none' : lv}`;
    if (empty) {
      v.innerHTML = `<div class="pg-v-ico">${fa('fish')}</div><div><h2>${T('Zatím nic k posouzení', 'Nothing to assess yet')}</h2><p>${T('Přidej první druh a hned uvidíš, jak to vypadá.', 'Add the first species and the result shows up right away.')}</p></div>`;
    } else {
      const title = [T('Hodí se k sobě', 'Good match'), T('Jde to, ale opatrně', 'Possible, with care'), T('Nehodí se', 'Not suitable')][lv];
      const nb = rep.issues.filter(i => i.level === 2).length, nw = rep.issues.filter(i => i.level === 1).length;
      const sub = !rep.issues.length ? T('Žádný problém nenalezen – osádka se k sobě hodí.', 'No problems found – the stock suits each other.')
        : [nb ? `${nb} ${T(nb === 1 ? 'problém' : nb < 5 ? 'problémy' : 'problémů', nb === 1 ? 'problem' : 'problems')}` : '', nw ? `${nw} ${T(nw === 1 ? 'upozornění' : nw < 5 ? 'upozornění' : 'upozornění', nw === 1 ? 'warning' : 'warnings')}` : ''].filter(Boolean).join(' · ');
      v.innerHTML = `<div class="pg-v-ico">${fa(LV_ICON[lv])}</div><div><h2>${title}</h2><p>${sub}</p></div>`;
    }

    // problémy podle závažnosti
    const box = $('pg-issues-card');
    box.hidden = !rep.issues.length;
    if (rep.issues.length) {
      const groups = [[2, T('Nehodí se', 'Problems')], [1, T('Pozor na', 'Watch out for')]];
      $('pg-issues').innerHTML = groups.map(([l, name]) => {
        const list = rep.issues.filter(i => i.level === l);
        if (!list.length) return '';
        return `<h3 class="pg-ih lvl ${LV[l]}">${fa(LV_ICON[l])} ${name} (${list.length})</h3><ul class="pg-issues">${list.map(i =>
          `<li class="lvl-${l}"><b>${esc(i.title)}</b><span>${esc(i.detail)}</span></li>`).join('')}</ul>`;
      }).join('');
      if (window.AkvAskAi) {
        const flat = [...rep.issues.filter(i => i.level === 2), ...rep.issues.filter(i => i.level === 1)];
        $('pg-issues').querySelectorAll('.pg-issues li').forEach((li, n) => {
          const is = flat[n]; if (!is) return;
          li.appendChild(window.AkvAskAi.link({ intent: 'issue_explain', lang, data: () => ({ ...aiData(), issue: is.title + ': ' + is.detail }) }));
        });
      }
    }

    // společná teplota / pH / zatížení
    const r = $('pg-ranges');
    r.hidden = empty;
    if (empty) return;
    $('pg-bars').innerHTML =
      bar(5, 40, rep.tempRange?.[0], rep.tempRange?.[1], state.temp, d => `${num(d)} °C`, T('Teplota', 'Temperature'), 'temperature-half') +
      bar(4, 9.5, rep.phRange?.[0], rep.phRange?.[1], null, d => num(d), 'pH', 'droplet');
    const load = rep.loadPercent;
    const lc = load > 150 ? 2 : load > 100 ? 1 : 0;
    $('pg-load').innerHTML = `<div class="pg-bar"><div class="pg-bar-h"><b>${load} %</b> <span class="muted">${T('odhad: 1 cm ryby na 1,5 l', 'estimate: 1 cm of fish per 1.5 l')}</span></div>
      <div class="pg-track load" role="img" aria-label="${load} %"><i class="fill lvl-${lc}" style="width:${Math.min(100, (load / 150) * 100)}%"></i><i class="tick" style="left:${(100 / 150) * 100}%"></i></div>
      <div class="pg-scale"><span>0 %</span><span>100 %</span><span>150 %+</span></div></div>
      <p class="muted" style="font-size:13px;margin-top:8px">${T('Rybí délka se počítá z dospělé velikosti. Do zatížení se nepočítají krevetky a šneci.', 'Fish length uses the adult size. Shrimp and snails don’t count towards the load.')}</p>`;
  }

  // ---------------------------------------------------------------- nejlepší shody
  // Stejně jako v appce: druhy ze suggestions() (nepřidají nový problém) pro daný typ vody, seřazené: ryby, mírumilovné,
  // s rezervou v objemu, vrstva, kterou ještě nikdo neobývá, odolnější (širší teplota a pH).
  // typ vody: rozsah druhu musí zahrnout zadanou teplotu, jinak typickou (studená 18 °C, tropická 25 °C)
  const waterOk = s => {
    const t = state.temp ?? DEF_TEMP[state.water];
    const marine = s.water === 'marine';
    if (marine !== (state.water === 'M')) return false; // mořské jen do mořské, sladké a brakické jen do sladké
    return s.tMin <= t && t <= s.tMax;
  };
  const joinList = (a, and) => (a.length <= 1 ? (a[0] || '') : a.slice(0, -1).join(', ') + ' ' + and + ' ' + a[a.length - 1]);
  function bestMatches(items, limit = 8) {
    const ok = C.suggestions(state.vol, state.temp, items, species.filter(waterOk), 1e9, lang, WT[state.water]);
    const layers = new Set(items.map(i => i.species.layer));
    const key = s => [s.kind === 'fish' ? 0 : 1, s.temper === 'P' ? 0 : 1, s.vol * 2 <= state.vol ? 0 : 1, layers.has(s.layer) ? 1 : 0, -((s.tMax - s.tMin) + (s.phMax - s.phMin))];
    ok.sort((a, b) => { const ka = key(a), kb = key(b); for (let i = 0; i < ka.length; i++) if (ka[i] !== kb[i]) return ka[i] - kb[i]; return a.name < b.name ? -1 : a.name > b.name ? 1 : 0; });
    return ok.slice(0, limit).map(s => {
      // uvádíme jen to, co kontrola u tohoto druhu opravdu ověřila
      const cs = [], eng = [];
      if (items.length || state.temp != null) { cs.push('teplotou'); eng.push('temperature'); }
      if (items.length) { cs.push('pH'); eng.push('pH'); }
      cs.push('objemem'); eng.push('volume');
      if (s.temper === 'P') { cs.push('povahou'); eng.push('temperament'); }
      const detail = [`${num(s.tMin)}–${num(s.tMax)} °C`, `pH ${num(s.phMin)}–${num(s.phMax)}`, s.school > 1 ? `${T('hejno od', 'group of')} ${s.school}${en ? '+' : ' ks'}` : ''].filter(Boolean).join(' · ');
      return { s, reason: T('Sedí ', 'Fits ') + joinList(en ? eng : cs, T('i', 'and')), detail };
    });
  }

  function renderMatches(rep) {
    const items = stockItems();
    const list = bestMatches(items);
    const bad = items.length > 0 && rep.level === 2;
    $('pg-match-hint').textContent = bad ? T('Nejdřív vyřeš problémy výš – tyhle druhy k nim aspoň nepřidají další.', 'Fix the problems above first – at least these species won’t add new ones.')
      : items.length ? T('Druhy, které se k tvé osádce hodí. Klepni na + a přidej.', 'Species that suit your current stock. Tap + to add.')
      : T('Dobré druhy pro začátek, které se do téhle nádrže vejdou. Klepni na + a přidej.', 'Good starter species that fit this tank. Tap + to add.');
    $('pg-match-none').hidden = list.length > 0;
    $('pg-matches').innerHTML = list.map(({ s, reason, detail }) => `<li><button type="button" class="pg-res pg-match" data-add="${esc(s.id)}" aria-label="${esc(T('Přidat ', 'Add ') + s.name)}">
        <img src="${esc(s.img)}" alt="" width="64" height="48" loading="lazy">
        <span class="pg-name"><b>${esc(s.name)}</b><em class="pg-why">${esc(reason)}</em><small class="muted">${esc(detail)}</small></span>
        <span class="pg-plus">${fa('plus')}</span></button></li>`).join('');
  }

  // ---------------------------------------------------------------- výběr druhů
  const results = $('pg-results');
  function renderResults() {
    const keep = document.activeElement?.dataset?.add; // klávesnice: zůstaň na položce
    const q = fold($('pg-q').value.trim());
    const items = stockItems();
    const hasStock = items.length > 0;
    let list = species;
    if (q) list = species.filter(s => fold(s.q + ' ' + s.name).includes(q));
    $('pg-none').hidden = list.length > 0;
    let lastGroup = null;
    const html = [];
    for (const s of list) {
      if (!q && s.group !== lastGroup) { html.push(`<li class="pg-grp" role="presentation">${esc(s.group)}</li>`); lastGroup = s.group; }
      let dot = '';
      const have = state.stock.find(i => i.id === s.id);
      if (hasStock && !have) {
        const imp = C.addImpact(state.vol, state.temp, items, s, defCount(s), lang, WT[state.water]);
        const tip = imp.issues.length ? imp.issues.map(i => i.title).join('; ') : T('S tvou osádkou se snese.', 'Gets along with your fish.');
        dot = `<span class="pg-dot lvl ${LV[imp.level]}" title="${esc(tip)}">${fa(LV_ICON[imp.level])}<span class="sr">${esc(tip)}</span></span>`;
      }
      html.push(`<li><button type="button" class="pg-res" data-add="${esc(s.id)}">
        <img src="${esc(s.img)}" alt="" width="48" height="36" loading="lazy">
        <span class="pg-name"><b>${esc(s.name)}</b><i>${esc(s.latin)}</i></span>
        ${have ? `<small class="muted">${T('máš', 'have')} ${have.count}</small>` : ''}${dot}
        <span class="pg-plus">${fa('plus')}</span></button></li>`);
    }
    results.innerHTML = html.join('');
    if (keep) results.querySelector(`[data-add="${CSS.escape(keep)}"]`)?.focus({ preventScroll: true });
  }

  let resultsTimer = 0;
  function update(skipResults) {
    renderControls();
    const rep = C.checkTank(state.vol, state.temp, stockItems(), lang, WT[state.water]);
    renderStock(rep);
    renderResult(rep);
    renderMatches(rep);
    if (!skipResults) { clearTimeout(resultsTimer); resultsTimer = setTimeout(renderResults, 0); }
    history.replaceState(null, '', location.pathname + location.search + toHash());
  }

  // ---------------------------------------------------------------- ovládání
  function add(id) {
    const have = state.stock.find(i => i.id === id);
    if (have) have.count = clampCount(have.count + 1);
    else state.stock.push({ id, count: clampCount(defCount(byId[id])) });
    update();
  }
  for (const list of [results, $('pg-matches')]) list.addEventListener('click', e => {
    const b = e.target.closest('[data-add]');
    if (!b) return;
    add(b.dataset.add);
  });
  stockUl.addEventListener('click', e => {
    const b = e.target.closest('[data-act]');
    if (!b || b.tagName !== 'BUTTON') return;
    const id = b.closest('[data-row]').dataset.row;
    const it = state.stock.find(i => i.id === id);
    if (!it) return;
    if (b.dataset.act === 'plus') it.count = clampCount(it.count + 1);
    else if (b.dataset.act === 'minus') it.count = clampCount(it.count - 1);
    else if (b.dataset.act === 'remove') {
      const next = b.closest('li').nextElementSibling || b.closest('li').previousElementSibling;
      state.stock = state.stock.filter(i => i.id !== id);
      update();
      (next ? stockUl.querySelector(`[data-row="${CSS.escape(next.dataset.row)}"] [data-act="remove"]`) : $('pg-q'))?.focus({ preventScroll: true });
      return;
    }
    update();
  });
  stockUl.addEventListener('input', e => {
    if (e.target.dataset.act !== 'num') return;
    const v = parseInt(e.target.value, 10);
    if (!(v >= 1)) return;
    const it = state.stock.find(i => i.id === e.target.closest('[data-row]').dataset.row);
    if (it) { it.count = clampCount(v); updateKeepFocus(); }
  });
  function updateKeepFocus() { // při psaní počtu nepřekreslovat řádek (ztratil by se kurzor)
    const rep = C.checkTank(state.vol, state.temp, stockItems(), lang, WT[state.water]);
    renderResult(rep);
    renderMatches(rep);
    clearTimeout(resultsTimer); resultsTimer = setTimeout(renderResults, 150);
    history.replaceState(null, '', location.pathname + location.search + toHash());
  }
  stockUl.addEventListener('change', e => { if (e.target.dataset.act === 'num') update(); });

  $('pg-vol').addEventListener('input', e => {
    const v = parseInt(e.target.value, 10);
    if (v >= 1 && v <= 10000) { state.vol = v; $('pg-vol-range').value = Math.min(1000, Math.max(10, v)); update(); }
  });
  $('pg-vol').addEventListener('change', renderControls);
  $('pg-vol-range').addEventListener('input', e => { state.vol = parseInt(e.target.value, 10); update(); });
  $('pg-temp').addEventListener('input', e => {
    const t = parseFloat(String(e.target.value).replace(',', '.'));
    if (e.target.value === '') state.temp = null;
    else if (t >= 5 && t <= 40) state.temp = t;
    else return;
    update();
  });
  for (const b of document.querySelectorAll('[data-water]')) b.addEventListener('click', () => {
    const w = b.dataset.water;
    if (w === state.water) return;
    // teplotu přenastavíme jen když zůstala na výchozí hodnotě původního typu (nebo je prázdná)
    if (state.temp == null || state.temp === DEF_TEMP[state.water]) state.temp = DEF_TEMP[w];
    state.water = w;
    update();
  });
  $('pg-q').addEventListener('input', renderResults);

  // ---------------------------------------------------------------- ukázky
  const PRESETS = {
    bad: { vol: 60, water: 'T', temp: 26, stock: [['astronotus-ocellatus', 1], ['paracheirodon-innesi', 5], ['betta-splendens', 2], ['neocaridina-davidi', 5], ['ambystoma-mexicanum', 1]] },
    clear: { vol: 100, water: 'T', temp: 25, stock: [] },
  };
  const combosBox = $('pg-combos');
  for (const c of data.combos || []) {
    PRESETS['combo:' + c.id] = { vol: c.vol, water: c.water, temp: c.temp, stock: c.stock };
    const b = document.createElement('button'); b.type = 'button'; b.className = 'chip'; b.dataset.preset = 'combo:' + c.id;
    b.innerHTML = fa(c.water === 'M' ? 'water' : c.water === 'C' ? 'snowflake' : 'leaf') + ' ';
    b.append(`${c.title} (${c.vol} l)`);
    combosBox.appendChild(b);
  }
  for (const b of document.querySelectorAll('[data-preset]')) b.addEventListener('click', () => {
    const p = PRESETS[b.dataset.preset];
    if (!p) return;
    Object.assign(state, { vol: p.vol, water: p.water, temp: p.temp, stock: p.stock.filter(([id]) => byId[id]).map(([id, count]) => ({ id, count })) });
    update();
  });

  // ---------------------------------------------------------------- sdílení
  $('pg-copy').addEventListener('click', async () => {
    const url = location.origin + location.pathname + toHash();
    const label = $('pg-copy').querySelector('span');
    const old = label.textContent;
    let ok = false;
    try { await navigator.clipboard.writeText(url); ok = true; } catch {
      const ta = document.createElement('textarea'); ta.value = url; ta.style.position = 'fixed'; ta.style.opacity = '0';
      document.body.appendChild(ta); ta.select();
      try { ok = document.execCommand('copy'); } catch {}
      ta.remove();
    }
    label.textContent = ok ? T('Zkopírováno!', 'Copied!') : T('Zkopíruj z adresního řádku', 'Copy it from the address bar');
    setTimeout(() => { label.textContent = old; }, 2200);
  });

  // ---------------------------------------------------------------- layout: výška hlavičky + spodní lišta na mobilu
  const hdrEl = document.querySelector('header.top') || document.querySelector('header');
  const setHdr = () => {
    const h = hdrEl ? Math.ceil(hdrEl.getBoundingClientRect().height) + 12 : 70;
    document.documentElement.style.setProperty('--hdr-h', h + 'px');
  };
  setHdr();
  window.addEventListener('resize', setHdr);
  if (window.ResizeObserver && hdrEl) new ResizeObserver(setHdr).observe(hdrEl);

  const mbar = $('pg-bar'), vcard = $('pg-verdict');
  function renderBar() {
    const items = stockItems();
    if (!items.length) { mbar.dataset.empty = '1'; mbar.hidden = true; return; }
    delete mbar.dataset.empty;
    const lv = +(/lvl-(\d)/.exec(vcard.className) || [0, 0])[1];
    const title = vcard.querySelector('h2')?.textContent || '';
    const sub = vcard.querySelector('p')?.textContent || '';
    const nProb = /^\d/.test(sub) ? sub.split(' · ')[0] : '';
    const load = document.querySelector('#pg-load [data-load]')?.dataset.load;
    const pct = load || (/(\d+)\s*%/.exec($('pg-load')?.textContent || '') || [])[1];
    const tail = lv === 0 ? (pct ? pct + ' %' : '') : nProb || (pct ? pct + ' %' : '');
    mbar.className = `pg-bar-m lvl-${lv}`;
    mbar.innerHTML = `${fa(LV_ICON[lv])}<b>${esc(title)}</b>${tail ? `<span>· ${esc(tail)}${lv !== 0 && nProb && pct ? ' · ' + pct + ' %' : ''}</span>` : ''}${fa('chevron-up', 'pg-bar-go')}`;
    mbar.setAttribute('aria-label', T('Zobrazit výsledek: ', 'Show result: ') + title);
    syncBar();
  }
  let inView = false;
  function syncBar() { mbar.hidden = !!mbar.dataset.empty || inView || matchMedia('(min-width: 900px)').matches; }
  if (window.IntersectionObserver) new IntersectionObserver(es => { inView = es[0].isIntersecting; syncBar(); }, { rootMargin: '-80px 0px 0px 0px' }).observe(vcard);
  matchMedia('(min-width: 900px)').addEventListener?.('change', syncBar);
  mbar.addEventListener('click', () => vcard.scrollIntoView({ behavior: matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth', block: 'start' }));
  new MutationObserver(renderBar).observe($('pg-load'), { childList: true, subtree: true });
  new MutationObserver(renderBar).observe(vcard, { childList: true, attributes: true, attributeFilter: ['class'] });
  renderBar();

  window.addEventListener('hashchange', () => { if (location.hash !== toHash() && fromHash()) update(); });

  if (!fromHash()) state.temp = DEF_TEMP.T;
  update();
})();
