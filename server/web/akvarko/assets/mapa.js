/* Komunitní mapa soužití: pravidla kompatibility (stejná jako v appce) + anonymní data komunity. CZ/EN. */
(() => {
  const data = JSON.parse(document.getElementById('map-data')?.textContent || '{}');
  const en = data.lang === 'en';
  const T = (cs, eng) => (en ? eng : cs);
  const species = data.species || [];
  const byId = Object.fromEntries(species.map(s => [s.id, s]));
  const num = n => { const s = String(Math.round(n * 10) / 10); return en ? s : s.replace('.', ','); };
  const esc = s => String(s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const img = id => (byId[id] && byId[id].img) || `/akvarko/media/species/${encodeURIComponent(id)}.webp`;
  const fa = (n, extra = '') => `<i class="fa-solid fa-${n}${extra ? ' ' + extra : ''}" aria-hidden="true"></i>`;
  const isFish = s => s.kind === 'fish';

  // ---------------------------------------------------------------- pravidla pro dvojici (viz Compatibility.kt)
  function pair(a, b) {
    const out = [];
    const add = (lvl, txt) => out.push([lvl, txt]);
    const ma = a.water === 'marine', mb = b.water === 'marine';
    if (ma !== mb) add(2, T(`${(ma ? b : a).name} je sladkovodní, ${(ma ? a : b).name} mořský`, `${(ma ? b : a).name} is freshwater, ${(ma ? a : b).name} is marine`));
    const lo = Math.max(a.tMin, b.tMin), hi = Math.min(a.tMax, b.tMax);
    if (lo > hi) add(2, T(`Nesedí teplota (${num(a.tMin)}–${num(a.tMax)} vs. ${num(b.tMin)}–${num(b.tMax)} °C)`, `Temperature mismatch (${num(a.tMin)}–${num(a.tMax)} vs. ${num(b.tMin)}–${num(b.tMax)} °C)`));
    else if (hi - lo < 1) add(1, T(`Úzké společné teploty: ${num(lo)}–${num(hi)} °C`, `Narrow shared temperature: ${num(lo)}–${num(hi)} °C`));
    const pLo = Math.max(a.phMin, b.phMin), pHi = Math.min(a.phMax, b.phMax);
    if (pLo > pHi) add(pLo - pHi > 0.5 ? 2 : 1, T('Nesedí pH', 'pH mismatch'));
    for (const [p, prey] of [[a, b], [b, a]]) {
      if (p.pred > 0 && prey.kind !== 'snail' && prey.size < p.size * p.pred) add(2, T(`${p.name} může sežrat: ${prey.name}`, `${p.name} may eat: ${prey.name}`));
    }
    for (const [f, sh] of [[a, b], [b, a]]) {
      if (sh.kind === 'shrimp' && isFish(f) && f.shrimp > 0 && !f.pred) {
        add(f.shrimp >= 2 ? 2 : 1, f.shrimp >= 2 ? T(`${f.name} loví krevetky`, `${f.name} hunts shrimp`) : T(`${f.name} loví mladé krevetky`, `${f.name} hunts baby shrimp`));
      }
      if (sh.kind === 'snail' && f.snails) add(1, T(`${f.name} požírá šneky`, `${f.name} eats snails`));
      if (f.kind === 'amphibian' && isFish(sh)) add(2, T('Axolotl patří do akvária bez ryb', 'Axolotls belong in a tank without fish'));
      if (f.nip && sh.longFins) add(1, T(`${f.name} okusuje ploutve`, `${f.name} nips fins`));
      if (f.temper === 'A' && isFish(sh) && sh.temper === 'P' && sh.size <= f.size && !(sh.size < f.size * f.pred)) {
        add(1, T(`${f.name} může šikanovat: ${sh.name}`, `${f.name} may bully: ${sh.name}`));
      }
    }
    const seen = new Set();
    const reasons = out.filter(([, t]) => !seen.has(t) && seen.add(t)).sort((x, y) => y[0] - x[0]);
    return { level: reasons.reduce((m, [l]) => Math.max(m, l), 0), reasons: reasons.map(([, t]) => t) };
  }

  // ---------------------------------------------------------------- komunita
  let comm = null;
  let commError = false;
  const key = (a, b) => (a < b ? `${a}|${b}` : `${b}|${a}`);
  let edges = new Map();
  function edge(a, b) { return edges.get(key(a, b)) || null; }
  function expClass(e) {
    if (!e) return '';
    const total = e.good + e.mixed + e.bad;
    if (!total) return 'e-keep';
    const score = (e.good - e.bad) / total;
    return score > 0.3 ? 'e-good' : score < -0.3 ? 'e-bad' : 'e-mixed';
  }
  function expBadge(e) {
    if (!e) return '';
    const parts = [];
    if (e.users) parts.push(`<span class="b keep" title="${esc(T('lidí to chová spolu', 'people keep them together'))}">${fa('users')} ${e.users}</span>`);
    if (e.good) parts.push(`<span class="b good" title="${esc(T('v pohodě', 'fine'))}">${fa('thumbs-up')} ${e.good}</span>`);
    if (e.mixed) parts.push(`<span class="b mixed" title="${esc(T('občas potíže', 'some trouble'))}">${fa('scale-unbalanced')} ${e.mixed}</span>`);
    if (e.bad) parts.push(`<span class="b bad" title="${esc(T('špatná zkušenost', 'bad experience'))}">${fa('thumbs-down')} ${e.bad}</span>`);
    return parts.join('');
  }

  // ---------------------------------------------------------------- SVG mapa
  const NS = 'http://www.w3.org/2000/svg';
  const svg = document.getElementById('map-svg');
  const el = (tag, attrs = {}, parent) => {
    const n = document.createElementNS(NS, tag);
    for (const [k, v] of Object.entries(attrs)) n.setAttribute(k, v);
    if (parent) parent.appendChild(n);
    return n;
  };
  const defs = el('defs', {}, svg);
  const clip = el('clipPath', { id: 'clip-node' }, defs); el('circle', { r: 13 }, clip);
  const gRings = el('g', { class: 'rings' }, svg);
  const gEdges = el('g', { class: 'edges' }, svg);
  const gNodes = el('g', { class: 'nodes' }, svg);
  const nodes = new Map();
  for (const s of species) {
    const g = el('g', { class: 'node', tabindex: '0', role: 'button', 'data-id': s.id }, gNodes);
    el('circle', { r: 15, class: 'halo' }, g);
    const im = el('image', { href: img(s.id), x: -13, y: -13, width: 26, height: 26, 'clip-path': 'url(#clip-node)', preserveAspectRatio: 'xMidYMid slice' }, g);
    im.setAttribute('decoding', 'async');
    const title = el('title', {}, g); title.textContent = s.name;
    g.addEventListener('click', () => select(s.id, true));
    g.addEventListener('keydown', e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); select(s.id, true); } });
    nodes.set(s.id, g);
  }

  let current = null;
  let lastRel = [];
  function layout(center) {
    const rel = species.filter(s => s.id !== center.id).map(s => ({ s, v: pair(center, s), e: edge(center.id, s.id) }));
    const bands = [[], [], []];
    rel.forEach(o => bands[o.v.level].push(o));
    for (const b of bands) b.sort((x, y) => x.s.group.localeCompare(y.s.group) || x.s.name.localeCompare(y.s.name));
    const pos = new Map();
    const rings = [];
    let next = 92;
    bands.forEach((band, lvl) => {
      const n = band.length;
      if (!n) return;
      const r = Math.max(next, (n * 17.5) / (2 * Math.PI));
      const off = -Math.PI / 2 + lvl * 0.35;
      band.forEach((o, i) => {
        const a = off + (i / n) * Math.PI * 2;
        const rr = n > 14 ? r + (i % 2) * 27 : r + 13;
        pos.set(o.s.id, [Math.cos(a) * rr, Math.sin(a) * rr]);
      });
      rings.push({ lvl, r: r + 13, n });
      next = r + 27 + 46;
    });
    const maxR = rings.length ? rings[rings.length - 1].r + 34 : 120;
    return { rel, bands, pos, rings, maxR };
  }

  function render(id) {
    const center = byId[id];
    if (!center) return;
    current = id;
    const L = layout(center);
    lastRel = L.rel;
    const size = Math.ceil(L.maxR * 2 + 10);
    svg.setAttribute('viewBox', `${-size / 2} ${-size / 2} ${size} ${size}`);
    gRings.replaceChildren();
    for (const ring of L.rings) el('circle', { r: ring.r, class: `band lvl-${ring.lvl}`, 'stroke-width': ring.lvl >= 0 ? 60 : 0 }, gRings);
    gEdges.replaceChildren();
    for (const o of L.rel) {
      if (!o.e) continue;
      const [x, y] = L.pos.get(o.s.id);
      const w = 1.5 + Math.min(5, Math.log2(1 + (o.e.users || 0) + o.e.good + o.e.mixed + o.e.bad));
      el('line', { x1: 0, y1: 0, x2: x, y2: y, class: `edge ${expClass(o.e)}`, 'stroke-width': w.toFixed(1) }, gEdges);
    }
    for (const [sid, g] of nodes) {
      const isC = sid === id;
      const [x, y] = isC ? [0, 0] : L.pos.get(sid);
      const o = isC ? null : L.rel.find(r => r.s.id === sid);
      g.style.transform = `translate(${x.toFixed(1)}px, ${y.toFixed(1)}px) scale(${isC ? 3.2 : 1})`;
      g.setAttribute('class', `node ${isC ? 'center' : 'lvl-' + o.v.level} ${o?.e ? 'has-e' : ''}`);
      const name = byId[sid].name;
      g.setAttribute('aria-label', isC ? name : `${name}: ${[T('hodí se', 'good match'), T('opatrně', 'with care'), T('nehodí se', 'not compatible')][o.v.level]}`);
      g.querySelector('title').textContent = isC ? name : [name, ...o.v.reasons].join('\n');
    }
    // střed vždy navrch
    gNodes.appendChild(nodes.get(id));
    renderSide(center, L);
    renderLists(L);
  }

  // ---------------------------------------------------------------- boční panel a seznamy
  const TEMPER = { P: T('mírumilovná', 'peaceful'), S: T('polo-agresivní', 'semi-aggressive'), A: T('agresivní', 'aggressive') };
  function renderSide(c, L) {
    const counts = L.bands.map(b => b.length);
    document.getElementById('map-focus').innerHTML = `
      <div class="focus-head">
        <img src="${img(c.id)}" alt="" width="96" height="72">
        <div><h3>${esc(c.name)}</h3><i class="muted">${esc(c.latin)}</i><div class="muted" style="font-size:13px">${esc(c.group)}</div></div>
      </div>
      <div class="kv mini">
        <div><span>${T('Teplota', 'Temperature')}</span>${num(c.tMin)}–${num(c.tMax)} °C</div>
        <div><span>pH</span>${num(c.phMin)}–${num(c.phMax)}</div>
        <div><span>${T('Velikost', 'Size')}</span>${T('až', 'up to')} ${num(c.size)} cm</div>
        <div><span>${T('Povaha', 'Temperament')}</span>${TEMPER[c.temper] || '–'}</div>
      </div>
      <div class="focus-count">
        <span class="pill-ok">${fa('circle-check')} ${counts[0]} ${T('hodí se', 'good')}</span>
        <span class="pill-warn">${fa('triangle-exclamation')} ${counts[1]} ${T('opatrně', 'care')}</span>
        <span class="pill-bad">${fa('ban')} ${counts[2]} ${T('nehodí se', 'no')}</span>
      </div>
      <p style="margin:10px 0 0"><a href="/akvarko/druhy#${encodeURIComponent(c.id)}">${fa('book-open')} ${T('Detail druhu', 'Species details')}</a></p>`;

    const box = document.getElementById('map-community');
    if (!comm) {
      box.innerHTML = `<h3>${fa('users')} ${T('Komunita', 'Community')}</h3><p class="muted">${commError ? T('Data komunity se teď nepodařilo načíst.', 'Community data could not be loaded right now.') : T('Načítám…', 'Loading…')}</p>`;
      return;
    }
    const keepers = comm.keepers[c.id] || null;
    const tv = comm.tempers[c.id] || { calm: 0, semi: 0, aggressive: 0 };
    const tvTotal = tv.calm + tv.semi + tv.aggressive;
    const bar = (label, n, cls) => `<div class="tbar ${cls}"><span>${label}</span><b style="--w:${tvTotal ? Math.round((n / tvTotal) * 100) : 0}%"></b><em>${n}</em></div>`;
    const partners = L.rel.filter(o => o.e && o.e.users).sort((x, y) => y.e.users - x.e.users).slice(0, 6);
    const rated = L.rel.filter(o => o.e && o.e.good + o.e.mixed + o.e.bad > 0).sort((x, y) => (y.e.good + y.e.mixed + y.e.bad) - (x.e.good + x.e.mixed + x.e.bad)).slice(0, 8);
    box.innerHTML = `
      <h3>${fa('users')} ${T('Co říká komunita', 'What the community says')}</h3>
      <p>${keepers ? T(`Chová ho <b>${keepers}</b> lidí v Akvárku.`, `<b>${keepers}</b> Akvárko users keep it.`) : T(`Zatím ho chová méně než ${comm.k} lidé, kteří přispívají do mapy.`, `Fewer than ${comm.k} contributing keepers have it so far.`)}</p>
      <h4>${T('Jak se u lidí chová', 'How it behaves for people')}</h4>
      ${tvTotal ? bar(T('klidná', 'calm'), tv.calm, 'calm') + bar(T('občas agresivní', 'sometimes aggressive'), tv.semi, 'semi') + bar(T('agresivní', 'aggressive'), tv.aggressive, 'aggr')
        : `<p class="muted">${T('Zatím nikdo nehodnotil. Povahu můžeš ohodnotit v appce v detailu druhu.', 'No votes yet. You can rate its temperament in the app, on the species detail.')}</p>`}
      ${partners.length ? `<h4>${T('Nejčastěji chovaná spolu s', 'Most often kept with')}</h4><div class="chips">${partners.map(o => chip(o.s, `${fa('users')} ${o.e.users}`)).join('')}</div>` : ''}
      ${rated.length ? `<h4>${T('Zkušenosti lidí', 'People’s experience')}</h4><ul class="exp">${rated.map(o => `<li><button type="button" class="link" data-pick="${esc(o.s.id)}">${esc(o.s.name)}</button> ${expBadge({ ...o.e, users: null })}</li>`).join('')}</ul>` : ''}`;
  }

  function chip(s, extra = '') {
    return `<button type="button" class="sp-chip" data-pick="${esc(s.id)}"><img src="${img(s.id)}" alt="" width="28" height="28" loading="lazy">${esc(s.name)}${extra ? `<small>${extra}</small>` : ''}</button>`;
  }

  function renderLists(L) {
    const meta = [
      ['ok', 'circle-check', T('Hodí se k sobě', 'Good matches')],
      ['warn', 'triangle-exclamation', T('Jde to, ale opatrně', 'Possible, with care')],
      ['bad', 'ban', T('Nehodí se', 'Not compatible')],
    ];
    document.getElementById('map-lists').innerHTML = L.bands.map((band, lvl) => `
      <div class="card map-list ${meta[lvl][0]}">
        <h3>${fa(meta[lvl][1])} ${meta[lvl][2]} <span class="muted">(${band.length})</span></h3>
        ${band.length ? `<ul>${band.map(o => `<li>
            <button type="button" class="sp-row" data-pick="${esc(o.s.id)}"><img src="${img(o.s.id)}" alt="" width="40" height="30" loading="lazy"><b>${esc(o.s.name)}</b></button>
            ${expBadge(o.e) ? `<span class="badges">${expBadge(o.e)}</span>` : ''}
            ${o.v.reasons.length ? `<small>${o.v.reasons.map(esc).join(' · ')}</small>` : ''}
            ${o.v.reasons.length && window.AkvAskAi ? `<button type="button" class="askai-link" data-ask="${esc(o.s.id)}">${fa('wand-magic-sparkles')} ${T('Zeptat se AI', 'Ask an AI')}</button>` : ''}
          </li>`).join('')}</ul>` : `<p class="muted">${T('Žádný druh.', 'None.')}</p>`}
      </div>`).join('');
  }

  function renderTop() {
    const box = document.getElementById('map-top');
    if (!comm) { box.innerHTML = ''; return; }
    const tot = comm.totals || {};
    for (const k of ['keepers', 'tanks', 'ratings']) {
      const b = document.querySelector(`[data-total="${k}"]`);
      if (b) { b.textContent = tot[k] == null ? `< ${comm.k}` : tot[k]; }
    }
    const kept = Object.entries(comm.keepers).filter(([id]) => byId[id]).sort((a, b) => b[1] - a[1]).slice(0, 10);
    const pairs = comm.edges.filter(e => e.users && byId[e.a] && byId[e.b]).sort((a, b) => b.users - a.users).slice(0, 10);
    if (!kept.length && !pairs.length) {
      box.innerHTML = `<div class="card map-empty" style="grid-column:1/-1">
        <h3>${fa('seedling')} ${T('Mapa se teprve plní', 'The map is just filling up')}</h3>
        <p>${T(`Jakmile bude aspoň ${comm.k} lidí sdílet podobné akvárium, objeví se tu nejčastější druhy a kombinace. Přidej se – v appce zapni <b>Nastavení → Přispívat do komunitní mapy</b> a u druhů hodnoť, jak se ti snáší.`,
          `As soon as at least ${comm.k} people share similar tanks, the most common species and combinations show up here. Join in – in the app turn on <b>Settings → Contribute to the community map</b> and rate how your species get along.`)}</p>
        <a class="btn small" href="/akvarko/stazeni">${fa('download')} ${T('Stáhnout appku', 'Get the app')}</a></div>`;
      return;
    }
    box.innerHTML = `
      <div class="card"><h3>${fa('fish')} ${T('Nejvíc chované druhy', 'Most kept species')}</h3>
        <ol class="rank">${kept.map(([id, n]) => `<li>${chip(byId[id])}<span>${n} ${T('lidí', 'people')}</span></li>`).join('')}</ol></div>
      <div class="card"><h3>${fa('link')} ${T('Nejčastější dvojice', 'Most common pairs')}</h3>
        ${pairs.length ? `<ol class="rank">${pairs.map(e => `<li><span class="pairnames"><button type="button" class="link" data-pick="${esc(e.a)}">${esc(byId[e.a].name)}</button> + <button type="button" class="link" data-pick="${esc(e.b)}">${esc(byId[e.b].name)}</button></span>${expBadge(e)}</li>`).join('')}</ol>` : `<p class="muted">${T('Zatím málo dat.', 'Not enough data yet.')}</p>`}</div>`;
  }

  // ---------------------------------------------------------------- ovládání
  const sel = document.getElementById('map-species');
  function select(id, scroll) {
    if (!byId[id] || id === current) return;
    sel.value = id;
    render(id);
    history.replaceState(null, '', '#' + id);
    if (scroll && window.innerWidth < 900) svg.scrollIntoView({ behavior: 'smooth', block: 'center' });
  }
  sel.addEventListener('change', () => select(sel.value));
  document.addEventListener('click', e => {
    const ask = e.target.closest('[data-ask]');
    if (ask && window.AkvAskAi && current && byId[ask.dataset.ask]) {
      e.preventDefault();
      const a = byId[current], b = byId[ask.dataset.ask];
      const marine = a.water === 'marine' || b.water === 'marine';
      const v = pair(a, b);
      window.AkvAskAi.open({ intent: 'issue_explain', lang: data.lang, data: {
        volume: Math.max(a.vol || 0, b.vol || 0) || 100, water: marine ? 'MARINE' : 'TROPICAL', temp: Math.round(((Math.max(a.tMin, b.tMin) + Math.min(a.tMax, b.tMax)) / 2) * 10) / 10 || a.tMin,
        stock: [{ species: a, count: 1 }, { species: b, count: 1 }], issue: `${a.name} + ${b.name}: ${v.reasons.join('; ')}` } });
      return;
    }
    const b = e.target.closest('[data-pick]');
    if (b) { e.preventDefault(); select(b.dataset.pick, true); }
  });

  const fromHash = decodeURIComponent(location.hash.slice(1));
  const start = byId[fromHash] ? fromHash : (byId['paracheirodon-innesi'] ? 'paracheirodon-innesi' : species[0]?.id);
  sel.value = start;
  render(start);
  window.addEventListener('hashchange', () => select(decodeURIComponent(location.hash.slice(1))));

  fetch('/akvarko/api/v1/community/map', { headers: { Accept: 'application/json', 'X-Akv-Lang': data.lang } })
    .then(r => r.json())
    .then(j => {
      if (!j.ok) throw new Error(j.error);
      comm = j;
      edges = new Map((j.edges || []).map(e => [key(e.a, e.b), e]));
      const c = current; current = null; render(c);
      renderTop();
    })
    .catch(() => { commError = true; const c = current; current = null; render(c); });
})();
