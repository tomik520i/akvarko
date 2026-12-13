/* Zkušební akvárko / Playground: sestav si akvárium na zkoušku a hned uvidíš kompatibilitu (pravidla z compat.js). */
(() => {
  const data = JSON.parse(document.getElementById('pg-data')?.textContent || '{}');
  const lang = data.lang === 'en' ? 'en' : 'cs';
  const en = lang === 'en';
  const T = (cs, eng) => (en ? eng : cs);
  const serverSpecies = data.species || [];
  let species = serverSpecies.slice(); // vlastní druhy napřed, pak serverové (viz rebuild)
  const byId = Object.fromEntries(species.map(s => [s.id, s]));
  const C = window.AkvCompat;
  if (!C || !serverSpecies.length) return;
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

  // ---------------------------------------------------------------- vlastní druhy (localStorage + odkaz)
  const LS_KEY = 'akv_custom_species_v1';
  const OWN_IMG = '/akvarko/assets/logo.svg';
  const OWN_GROUP = T('Moje vlastní', 'My custom');
  const KINDS = ['fish', 'shrimp', 'snail', 'amphibian'], WATERS = ['fresh', 'brackish', 'marine'];
  let customs = []; // uložené v prohlížeči
  let temps = []; // z odkazu, zatím neuložené
  const fm = n => String(Math.round(n * 100) / 100).replace('.', en ? '.' : ',');
  const cl = (v, lo, hi, d) => { if (v == null || v === '') return d; v = Number(v); return Number.isFinite(v) ? Math.min(hi, Math.max(lo, v)) : d; };
  const slug = s => fold(s).replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, '');
  const pick = (v, list, d) => (list.includes(v) ? v : d);
  // ořízne/opraví libovolný objekt na platný vlastní druh (null = nelze použít)
  function sanitize(o) {
    if (!o || typeof o !== 'object') return null;
    const id = String(o.id || '');
    const name = String(o.name == null ? '' : o.name).trim().slice(0, 60);
    if (!/^my-[a-z0-9-]{1,60}$/.test(id) || name.length < 2) return null;
    const tMin = cl(o.tMin, 0, 40, 22), phMin = cl(o.phMin, 3, 10, 6.5);
    return {
      id, name, latin: String(o.latin == null ? '' : o.latin).trim().slice(0, 80),
      kind: pick(o.kind, KINDS, 'fish'), water: pick(o.water, WATERS, 'fresh'),
      tMin, tMax: Math.max(tMin, cl(o.tMax, 0, 40, 26)), phMin, phMax: Math.max(phMin, cl(o.phMax, 3, 10, 7.5)),
      size: cl(o.size, 0.3, 150, 5), vol: Math.round(cl(o.vol, 1, 10000, 60)), temper: pick(o.temper, ['P', 'S', 'A'], 'P'),
      school: Math.round(cl(o.school, 0, 100, 0)), layer: pick(o.layer, ['H', 'M', 'D'], 'M'),
      nip: !!o.nip, longFins: !!o.longFins, pred: cl(o.pred, 0, 2, 0), shrimp: pick(Number(o.shrimp), [0, 1, 2], 0),
      snails: !!o.snails, males: !!o.males, note: String(o.note == null ? '' : o.note).slice(0, 600),
    };
  }
  function loadCustoms() {
    try {
      const a = JSON.parse(localStorage.getItem(LS_KEY) || '[]');
      customs = (Array.isArray(a) ? a : []).map(sanitize).filter(Boolean).filter((c, i, l) => l.findIndex(x => x.id === c.id) === i);
    } catch { customs = []; }
  }
  function saveCustoms() { try { localStorage.setItem(LS_KEY, JSON.stringify(customs)); } catch { /* soukromý režim: funguje jen pro tuto relaci */ } }
  function rebuild() {
    const mk = (c, temp) => ({ ...c, custom: true, temp, img: OWN_IMG, group: OWN_GROUP, q: (c.name + ' ' + (c.latin || '') + ' ' + OWN_GROUP).toLowerCase() });
    species = [...customs.map(c => mk(c, false)), ...temps.map(c => mk(c, true)), ...serverSpecies];
    for (const k of Object.keys(byId)) delete byId[k];
    for (const s of species) byId[s.id] = s;
  }
  const HASH_KEYS = ['id', 'name', 'latin', 'kind', 'water', 'tMin', 'tMax', 'phMin', 'phMax', 'size', 'vol', 'temper', 'school', 'layer', 'nip', 'longFins', 'pred', 'shrimp', 'snails', 'males'];
  const hashRow = s => [s.id, s.name, s.latin || '', s.kind, s.water, s.tMin, s.tMax, s.phMin, s.phMax, s.size, s.vol, s.temper, s.school, s.layer, s.nip ? 1 : 0, s.longFins ? 1 : 0, s.pred, s.shrimp, s.snails ? 1 : 0, s.males ? 1 : 0];
  function readHashCustoms(raw) {
    try {
      const arr = JSON.parse(raw);
      if (!Array.isArray(arr)) return;
      for (const row of arr.slice(0, 10)) {
        if (!Array.isArray(row)) continue;
        const o = {}; HASH_KEYS.forEach((k, i) => { o[k] = row[i]; });
        const c = sanitize(o);
        if (!c || customs.some(x => x.id === c.id)) continue; // uložená místní verze má přednost
        temps = temps.filter(x => x.id !== c.id); temps.push(c);
      }
    } catch { /* poškozený odkaz – druhy z něj prostě přeskočíme */ }
    rebuild();
  }
  loadCustoms();
  rebuild();

  // ---------------------------------------------------------------- URL hash
  function toHash() {
    const p = [`v=${state.vol}`, `w=${state.water}`];
    if (state.temp != null) p.push(`t=${state.temp}`);
    if (state.stock.length) p.push('s=' + state.stock.map(i => `${i.id}:${i.count}`).join(','));
    const own = state.stock.map(i => byId[i.id]).filter(s => s && s.custom).slice(0, 10);
    if (own.length) p.push('c=' + encodeURIComponent(JSON.stringify(own.map(hashRow))));
    return '#' + p.join('&');
  }
  function fromHash() {
    const h = location.hash.slice(1);
    if (!h || !h.includes('=')) return false;
    const q = {};
    for (const part of h.split('&')) { const i = part.indexOf('='); if (i > 0) { try { q[part.slice(0, i)] = decodeURIComponent(part.slice(i + 1)); } catch { /* špatné kódování přeskočíme */ } } }
    if (q.c) readHashCustoms(q.c);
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
  const ownBadge = s => (s.custom ? `<small class="pg-badge-own">${esc(s.temp ? T('z odkazu', 'from link') : T('vlastní', 'custom'))}</small>` : '');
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
        <div class="pg-name"><b>${esc(s.name)}</b>${s.latin ? `<i>${esc(s.latin)}</i>` : ''}${ownBadge(s)}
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
        <span class="pg-name"><b>${esc(s.name)}</b>${ownBadge(s)}<em class="pg-why">${esc(reason)}</em><small class="muted">${esc(detail)}</small></span>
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
    const nn = $('pg-none-new'), raw = $('pg-q').value.trim();
    nn.hidden = list.length > 0 || raw.length < 2;
    if (!nn.hidden) nn.textContent = T('Vytvořit vlastní druh „', 'Create custom species “') + raw.slice(0, 60) + T('“', '”');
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
        <span class="pg-name"><b>${esc(s.name)}</b>${s.latin ? `<i>${esc(s.latin)}</i>` : ''}${ownBadge(s)}</span>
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
    renderMine();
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

  // ---------------------------------------------------------------- moje vlastní druhy: seznam
  const mine = $('pg-mine');
  let delArm = null, delTimer = 0;
  const summary = s => `${fm(s.tMin)}–${fm(s.tMax)} °C · ${fm(s.size)} cm · ${T('od', 'from')} ${s.vol} l`;
  function renderMine() {
    const all = [...customs, ...temps];
    mine.hidden = !all.length;
    const btn = (act, id, icon, label, extra = '') => `<button type="button" class="btn small secondary${extra}" data-mact="${act}" data-id="${esc(id)}" aria-label="${esc(label)}" title="${esc(label)}">${fa(icon)}</button>`;
    const html = !all.length ? '' : `<h3>${fa('pen-to-square')} ${T('Moje vlastní druhy · jen v tomto prohlížeči', 'My custom species · this browser only')}</h3>` + all.map(c => {
      const temp = temps.includes(c);
      const armed = delArm === c.id;
      return `<div class="pg-mine-row"><span class="pg-mine-name"><b>${esc(c.name)}</b>${temp ? ` <small class="pg-badge-own">${esc(T('z odkazu', 'from link'))}</small>` : ''}<small class="muted">${esc(summary(c))}</small></span><span class="pg-mine-btns">`
        + btn('add', c.id, 'plus', T('Přidat ', 'Add ') + c.name)
        + (temp ? btn('save', c.id, 'floppy-disk', T('Uložit k sobě: ', 'Save: ') + c.name) : btn('edit', c.id, 'pen', T('Upravit ', 'Edit ') + c.name))
        + (armed ? `<button type="button" class="btn small danger" data-mact="del" data-id="${esc(c.id)}">${fa('trash')} ${T('Smazat?', 'Delete?')}</button>` : btn('del', c.id, 'trash', T('Smazat ', 'Delete ') + c.name))
        + '</span></div>';
    }).join('');
    if (mine.dataset.h !== html) { mine.dataset.h = html; mine.innerHTML = html; }
  }
  mine.addEventListener('click', e => {
    const b = e.target.closest('[data-mact]');
    if (!b) return;
    const id = b.dataset.id, act = b.dataset.mact;
    const c = customs.find(x => x.id === id) || temps.find(x => x.id === id);
    if (!c) return;
    if (act === 'add') add(id);
    else if (act === 'edit') openForm({ edit: c });
    else if (act === 'save') {
      customs.unshift(c); temps = temps.filter(x => x.id !== id);
      saveCustoms(); rebuild(); update();
    } else if (act === 'del') {
      if (delArm !== id) {
        delArm = id; clearTimeout(delTimer);
        delTimer = setTimeout(() => { delArm = null; renderMine(); }, 3000);
        renderMine();
        mine.querySelector(`[data-mact="del"][data-id="${CSS.escape(id)}"]`)?.focus({ preventScroll: true });
        return;
      }
      delArm = null; clearTimeout(delTimer);
      customs = customs.filter(x => x.id !== id); temps = temps.filter(x => x.id !== id);
      saveCustoms();
      state.stock = state.stock.filter(i => i.id !== id);
      rebuild(); update();
    }
  });

  // ---------------------------------------------------------------- formulář vlastního druhu
  const dlg = $('pg-custom'), pcForm = $('pc-form');
  let editId = null;
  const F = id => $('pc-' + id);
  const NUMF = ['tMin', 'tMax', 'phMin', 'phMax', 'size', 'vol', 'school', 'pred'];
  const CHK = ['nip', 'longFins', 'snails', 'males'];
  const segBox = g => dlg.querySelector(`[data-seg="${g}"]`);
  function setSeg(g, v) { for (const b of segBox(g).querySelectorAll('[data-v]')) { const on = b.dataset.v === String(v); b.classList.toggle('on', on); b.setAttribute('aria-pressed', String(on)); } }
  const getSeg = g => segBox(g).querySelector('.on')?.dataset.v;
  dlg.addEventListener('click', e => {
    if (e.target === dlg || e.target.closest('[data-pc-close]')) { dlg.close(); return; }
    const b = e.target.closest('[data-seg] [data-v]');
    if (b) setSeg(b.parentElement.dataset.seg, b.dataset.v);
  });
  const defaults = marine => (marine
    ? { water: 'marine', tMin: 24, tMax: 27, phMin: 8, phMax: 8.4, size: 8, vol: 200 }
    : { water: 'fresh', tMin: 22, tMax: 26, phMin: 6.5, phMax: 7.5, size: 5, vol: 60 });
  function clearErrors() {
    for (const p of dlg.querySelectorAll('.pg-err')) { p.hidden = true; p.textContent = ''; }
    for (const i of dlg.querySelectorAll('[aria-invalid]')) i.removeAttribute('aria-invalid');
  }
  // src: hotová data (úprava / kopie existujícího druhu) nebo jen { name }
  function openForm({ edit = null, from = null, name = '' } = {}) {
    editId = edit ? edit.id : null;
    const d = { ...defaults(state.water === 'M'), school: 0, temper: 'P', layer: 'M', shrimp: 0, pred: 0, kind: 'fish', latin: '', note: '', nip: false, longFins: false, snails: false, males: false };
    const src = edit || from;
    if (src) {
      const c = { ...src };
      Object.assign(d, {
        kind: pick(c.kind, KINDS, 'fish'), water: pick(c.water, WATERS, 'fresh'), latin: c.latin || '', note: edit ? c.note || '' : '',
        tMin: cl(c.tMin, 0, 40, d.tMin), tMax: cl(c.tMax, 0, 40, d.tMax), phMin: cl(c.phMin, 3, 10, d.phMin), phMax: cl(c.phMax, 3, 10, d.phMax),
        size: cl(c.size, 0.3, 150, d.size), vol: Math.round(cl(c.vol, 1, 10000, d.vol)), school: Math.round(cl(c.school, 0, 100, 0)), pred: cl(c.pred, 0, 2, 0),
        temper: pick(c.temper, ['P', 'S', 'A'], 'P'), layer: pick(c.layer, ['H', 'M', 'D'], 'M'), shrimp: pick(Number(c.shrimp), [0, 1, 2], 0),
        nip: !!c.nip, longFins: !!c.longFins, snails: !!c.snails, males: !!c.males,
      });
    }
    F('name').value = edit ? edit.name : from ? from.name : name;
    F('latin').value = d.latin; F('note').value = d.note;
    for (const k of NUMF) F(k).value = fm(d[k]);
    for (const k of CHK) F(k).checked = d[k];
    for (const g of ['kind', 'water', 'temper', 'layer', 'shrimp']) setSeg(g, d[g]);
    clearErrors();
    const t = $('pc-title'); t.textContent = edit ? t.dataset.edit : t.dataset.new;
    $('pc-more').open = !!(d.latin || d.note || d.nip || d.longFins || d.snails || d.males || d.pred || d.shrimp || d.layer !== 'M');
    if (!dlg.open) dlg.showModal();
    dlg.scrollTop = 0;
    F('name').focus();
  }
  const pnum = v => { const t = String(v).trim().replace(',', '.'); return /^-?\d+(\.\d+)?$/.test(t) ? Number(t) : NaN; };
  function validate() {
    const err = {}, v = {};
    v.name = F('name').value.trim();
    if (v.name.length < 2 || v.name.length > 60) err.name = T('Název musí mít 2–60 znaků.', 'The name must be 2–60 characters.');
    v.latin = F('latin').value.trim();
    if (v.latin.length > 80) err.latin = T('Nejvýš 80 znaků.', 'At most 80 characters.');
    v.note = F('note').value.trim();
    if (v.note.length > 600) err.note = T('Nejvýš 600 znaků.', 'At most 600 characters.');
    for (const k of NUMF) v[k] = pnum(F(k).value);
    const rng = (k, lo, hi, intOnly) => !(v[k] >= lo && v[k] <= hi) || (intOnly && !Number.isInteger(v[k]));
    if (rng('tMin', 0, 40) || rng('tMax', 0, 40)) err.t = T('Teplota musí být 0–40 °C.', 'Temperature must be 0–40 °C.');
    else if (v.tMax < v.tMin) err.t = T('Horní teplota nesmí být nižší než dolní.', 'The upper temperature can’t be lower than the lower one.');
    if (rng('phMin', 3, 10) || rng('phMax', 3, 10)) err.ph = T('pH musí být 3–10.', 'pH must be 3–10.');
    else if (v.phMax < v.phMin) err.ph = T('Horní pH nesmí být nižší než dolní.', 'The upper pH can’t be lower than the lower one.');
    if (rng('size', 0.3, 150)) err.size = T('Velikost 0,3–150 cm.', 'Size 0.3–150 cm.');
    if (rng('vol', 1, 10000, true)) err.vol = T('Objem 1–10 000 l, celé číslo.', 'Volume 1–10,000 l, whole number.');
    if (rng('school', 0, 100, true)) err.school = T('Hejno 0–100 ks, celé číslo.', 'Group 0–100, whole number.');
    if (rng('pred', 0, 2)) err.pred = T('Dravost 0–2.', 'Predation 0–2.');
    return { err, v };
  }
  const errTarget = { t: 'tMin', ph: 'phMin' };
  pcForm.addEventListener('submit', e => {
    e.preventDefault();
    clearErrors();
    const { err, v } = validate();
    const keys = Object.keys(err);
    if (keys.length) {
      for (const k of keys) {
        const p = $(`pc-${k}-e`); p.textContent = err[k]; p.hidden = false;
        const inp = F(errTarget[k] || k); inp.setAttribute('aria-invalid', 'true');
      }
      if (keys.some(k => ['latin', 'pred', 'note'].includes(k))) $('pc-more').open = true;
      const first = ['name', 't', 'ph', 'size', 'vol', 'school', 'latin', 'pred', 'note'].find(k => err[k]);
      F(errTarget[first] || first).focus();
      return;
    }
    const base = {
      id: editId || 'my-' + (slug(v.name).slice(0, 40) || 'druh') + '-' + Array.from({ length: 4 }, () => 'abcdefghijklmnopqrstuvwxyz0123456789'[Math.floor(Math.random() * 36)]).join(''),
      name: v.name, latin: v.latin, kind: getSeg('kind'), water: getSeg('water'),
      tMin: v.tMin, tMax: v.tMax, phMin: v.phMin, phMax: v.phMax, size: v.size, vol: v.vol, temper: getSeg('temper'), school: v.school,
      layer: getSeg('layer'), nip: F('nip').checked, longFins: F('longFins').checked, pred: v.pred, shrimp: Number(getSeg('shrimp')),
      snails: F('snails').checked, males: F('males').checked, note: v.note,
    };
    const c = sanitize(base);
    if (!c) return;
    const i = customs.findIndex(x => x.id === c.id);
    if (i >= 0) customs[i] = c;
    else { while (customs.some(x => x.id === c.id)) c.id += 'x'; customs.unshift(c); }
    saveCustoms(); rebuild();
    const wasEdit = !!editId;
    dlg.close();
    if (wasEdit) update(); else add(c.id);
  });
  $('pg-new').addEventListener('click', () => openForm());
  $('pg-none-new').addEventListener('click', () => openForm({ name: $('pg-q').value.trim().slice(0, 60) }));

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

  // ?vlastni=<id>: z databáze druhů – otevři formulář s předvyplněným druhem a parametr z adresy odstraň
  const wantOwn = new URLSearchParams(location.search).get('vlastni');
  if (wantOwn) {
    history.replaceState(null, '', location.pathname + location.hash);
    const src = byId[wantOwn];
    if (src) openForm({ from: { ...src, name: (src.name + T(' – vlastní', ' – custom')).slice(0, 60) } });
  }
})();
