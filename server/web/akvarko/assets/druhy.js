/* Databáze ryb: vyhledávání bez diakritiky a detail druhu ve skleněném okně (CZ/EN). */
(() => {
  const data = JSON.parse(document.getElementById('species-data')?.textContent || '{}');
  const en = data.lang === 'en';
  const T = (cs, eng) => (en ? eng : cs);
  const byId = Object.fromEntries((data.species || []).map(s => [s.id, s]));
  const credits = data.credits || {};
  const fold = s => s.toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '');
  const num = n => { const s = String(Math.round(n * 10) / 10); return en ? s : s.replace('.', ','); };
  const name = s => (en ? s.en || s.cz : s.cz);

  // ---- vyhledávání
  const q = document.getElementById('q');
  const list = document.getElementById('list');
  const empty = document.getElementById('empty');
  const cards = [...list.querySelectorAll('.sp')];
  const titles = [...list.querySelectorAll('[data-group]')];
  let wf = 'all';
  for (const b of document.querySelectorAll('[data-wf]')) b.addEventListener('click', () => {
    wf = b.dataset.wf;
    for (const o of document.querySelectorAll('[data-wf]')) { o.classList.toggle('on', o === b); o.setAttribute('aria-pressed', String(o === b)); }
    filter();
  });
  function filter() {
    const words = fold(q.value.trim()).split(/\s+/).filter(Boolean);
    let shown = 0;
    for (const c of cards) {
      const ok = (wf === 'all' || c.dataset.water === wf) && words.every(w => c.dataset.q.includes(w));
      c.hidden = !ok; if (ok) shown++;
    }
    // nadpisy skupin jen když se nehledá; při filtru typu vody jen skupiny s viditelnou kartou
    for (const t of titles) {
      let n = t.nextElementSibling, any = false;
      while (n && !n.hasAttribute('data-group')) { if (!n.hidden) { any = true; break; } n = n.nextElementSibling; }
      t.hidden = words.length > 0 || !any;
    }
    empty.hidden = shown > 0;
  }
  q.addEventListener('input', filter);
  const pre = new URLSearchParams(location.search).get('q');
  if (pre) { q.value = pre; filter(); }

  // ---- hvězdičky
  function stars(rating) {
    const w = document.createElement('span'); w.className = 'stars'; w.setAttribute('aria-hidden', 'true');
    const n = rating == null ? 0 : Math.round(rating);
    for (let i = 1; i <= 5; i++) { const sp = document.createElement('span'); sp.className = i <= n ? 'on' : 'off'; sp.append(icon('star')); w.append(sp); }
    return w;
  }

  // ---- poznámky chovatelů (jen čtení z veřejného API, psaní jde přes formulář)
  let noteLangs = data.lang === 'en' ? 'en' : 'cs';
  let noteTok = 0, curId = null;
  const seg = sheet0().querySelectorAll('[data-langs]');
  function sheet0() { return document.getElementById('sheet'); }
  function markSeg() { seg.forEach(b => b.setAttribute('aria-pressed', String(b.dataset.langs === noteLangs))); }
  seg.forEach(b => b.addEventListener('click', () => { noteLangs = b.dataset.langs; markSeg(); if (curId) loadNotes(curId); }));
  async function loadNotes(id) {
    curId = id; markSeg();
    const my = ++noteTok, box = $('notes-list'), emp = $('notes-empty');
    box.replaceChildren(); emp.hidden = true;
    try {
      const r = await fetch(`/akvarko/api/v1/species/${encodeURIComponent(id)}/social?langs=${noteLangs}`, { headers: { Accept: 'application/json' } });
      const j = await r.json();
      if (my !== noteTok || !j.ok) return;
      for (const n of j.notes) {
        const d = document.createElement('div'); d.className = 'note';
        const h = document.createElement('small');
        h.textContent = `${n.author || '–'} · ${new Date(n.created_at).toLocaleDateString(en ? 'en-GB' : 'cs-CZ')}${noteLangs.includes(',') ? ' · ' + n.lang.toUpperCase() : ''}`;
        const p = document.createElement('p'); p.textContent = n.body;
        d.append(h, p); box.append(d);
      }
      emp.hidden = j.notes.length > 0;
    } catch (e) { /* bez sítě se poznámky prostě nezobrazí */ }
  }

  // ---- detail
  const sheet = document.getElementById('sheet');
  const $ = id => document.getElementById(id);
  const TEMPER = { P: T('mírumilovná', 'peaceful'), S: T('polo-agresivní', 'semi-aggressive'), A: T('agresivní', 'aggressive') };
  const LAYER = { H: T('u hladiny', 'top'), M: T('ve středu', 'middle'), D: T('u dna', 'bottom') };
  const icon = n => { const i = document.createElement('i'); i.className = 'fa-solid fa-' + n; i.setAttribute('aria-hidden', 'true'); return i; };
  function open(id) {
    const s = byId[id]; if (!s) return;
    const comm = !!s.community;
    $('sheet-img').style.display = comm ? 'none' : 'block';
    $('sheet-ph').style.display = comm ? 'flex' : 'none';
    if (comm) $('sheet-img').removeAttribute('src'); else $('sheet-img').src = `/akvarko/media/species/${s.id}.webp`;
    $('sheet-img').alt = name(s);
    $('sheet-title').textContent = name(s);
    $('sheet-latin').textContent = s.latin;
    const aka = [...(en ? [s.cz] : []), ...(s.aka || [])];
    $('sheet-aka').textContent = aka.length ? T('Také: ', 'Also: ') + aka.join(', ') : '';
    const badge = $('sheet-badge');
    if (comm) {
      const b = document.createElement('span'); b.className = 'badge-c';
      b.append(icon('users'), ' ', s.status === 'approved' ? T('Komunitní · schváleno', 'Community · approved') : T('Komunitní', 'Community'));
      const r = document.createElement('span'); r.className = 'rating-line';
      r.append(stars(s.rating), ' ', s.ratings > 0 ? `${num(s.rating)} (${s.ratings})` : T('zatím bez hodnocení', 'not rated yet'));
      if (s.author) { const a = document.createElement('small'); a.className = 'muted'; a.textContent = ` · ${T('přidal(a)', 'added by')} ${s.author}`; r.append(a); }
      badge.replaceChildren(b, r);
    }
    badge.hidden = !comm;
    const feedLine = (sp, p) => {
      const feed = Number(sp.feed) || 2;
      const lo = Number(sp['feed' + p]) || (p === 'J' ? Math.min(feed + 1, 6) : feed);
      const hi = Math.max(lo, Number(sp['feed' + p + 'Max']) || lo);
      const per = sp['feed' + p + 'Per'] === 'w' ? T('týdně', 'a week') : T('denně', 'a day');
      const note = T(sp['feed' + p + 'Note'] || '', sp['feed' + p + 'NoteEn'] || sp['feed' + p + 'Note'] || '');
      return `${lo === hi ? lo : lo + '–' + hi}× ${per}` + (note ? ` – ${note}` : '');
    };
    const kv = [
      [T('Teplota', 'Temperature'), `${num(s.tMin)}–${num(s.tMax)} °C`], ['pH', `${num(s.phMin)}–${num(s.phMax)}`],
      [T('Velikost', 'Size'), `${T('až', 'up to')} ${num(s.size)} cm`], [T('Akvárium', 'Tank'), `${T('od', 'from')} ${s.vol} l`],
      [T('Povaha', 'Temperament'), TEMPER[s.temper] || '–'], [T('Kde plave', 'Swims'), LAYER[s.layer] || '–'],
      [T('Krmení – mláďata', 'Feeding – juveniles'), feedLine(s, 'J')],
      [T('Krmení – dospělí', 'Feeding – adults'), feedLine(s, 'A')],
      [T('Skupina', 'Group'), s.school > 0 ? `${T('aspoň', 'at least')} ${s.school} ${T('ks', 'pcs')}` : T('jednotlivě / páry', 'single / pairs')],
    ];
    $('sheet-kv').replaceChildren(...kv.map(([k, v]) => {
      const d = document.createElement('div'); const sp = document.createElement('span');
      sp.textContent = k; d.append(sp, v); return d;
    }));
    const flags = [];
    if (s.kind === 'amphibian') flags.push(['triangle-exclamation', T('Obojživelník – nepatří do akvária s rybami', 'Amphibian – not for tanks with fish')]);
    if (s.nip) flags.push(['scissors', T('Okusuje ploutve ostatním rybám', 'Nips other fish’s fins')]);
    if (s.longFins) flags.push(['wind', T('Má dlouhé ploutve – nedávat k okusovačům', 'Long fins – keep away from fin nippers')]);
    if (s.pred > 0) flags.push(['skull-crossbones', T(`Dravec – sežere živočichy menší než cca ${num(s.size * s.pred)} cm`, `Predator – eats animals smaller than about ${num(s.size * s.pred)} cm`)]);
    if (s.shrimp === 2) flags.push(['shrimp', T('Loví i dospělé krevetky', 'Hunts adult shrimp too')]);
    if (s.shrimp === 1) flags.push(['shrimp', T('Loví mladé krevetky', 'Hunts baby shrimp')]);
    if (s.snails) flags.push(['circle-exclamation', T('Požírá šneky', 'Eats snails')]);
    if (s.males) flags.push(['shield-halved', T('Samci jsou mezi sebou agresivní', 'Males are aggressive to each other')]);
    $('sheet-flags').replaceChildren(...flags.map(([ic, f]) => { const li = document.createElement('li'); li.append(icon(ic), ' ', f); return li; }));
    const diet = en ? s.dietEn || s.diet : s.diet;
    const note = en ? s.noteEn || s.note : s.note;
    $('sheet-diet').textContent = diet ? T('Potrava: ', 'Diet: ') + diet : '';
    $('sheet-note').textContent = note || '';
    $('sheet-src').hidden = !(comm && s.sources);
    $('sheet-sources').textContent = comm ? s.sources || '' : '';
    $('sheet-map').href = '/akvarko/mapa#' + encodeURIComponent(s.id);
    {
      const tMid = Math.round((Number(s.tMin) + Number(s.tMax)) / 2);
      const w = s.water === 'marine' ? 'M' : Number(s.tMax) <= 22 ? 'C' : 'T';
      $('sheet-try').href = `/akvarko/playground#v=${Math.max(1, Math.round(Number(s.vol) || 50))}&w=${w}&t=${tMid}&s=${encodeURIComponent(s.id)}:${Math.max(Number(s.school) || 0, 1)}`;
      $('sheet-own').href = '/akvarko/playground?vlastni=' + encodeURIComponent(s.id);
    }
    const c = credits[s.id], cr = $('sheet-credit');
    cr.replaceChildren();
    if (c) {
      const a = document.createElement('a'); a.href = c.page; a.target = '_blank'; a.rel = 'noopener';
      a.textContent = 'Wikimedia Commons';
      const l = document.createElement('a'); l.href = c.licenseUrl || c.page; l.target = '_blank'; l.rel = 'noopener license';
      l.textContent = c.license;
      cr.append(`${T('Foto', 'Photo')}: ${c.author} · `, l, ' · ', a);
    }
    const ai = $('sheet-ai'); if (ai) { ai.hidden = !window.AkvAskAi; ai.onclick = () => window.AkvAskAi.open({ intent: 'species_check', lang: data.lang, data: { species: s } }); }
    const ns = $('note-species'); if (ns) ns.value = s.id;
    loadNotes(s.id);
    if (!sheet.open) sheet.showModal();
    sheet.scrollTop = 0;
    history.replaceState(null, '', '#' + s.id);
  }
  list.addEventListener('click', e => { const b = e.target.closest('.sp'); if (b) open(b.dataset.id); });
  sheet.addEventListener('click', e => { if (e.target === sheet || e.target.closest('[data-close]')) sheet.close(); });
  sheet.addEventListener('close', () => history.replaceState(null, '', location.pathname + location.search));
  if (location.hash.length > 1) open(decodeURIComponent(location.hash.slice(1)));
})();
