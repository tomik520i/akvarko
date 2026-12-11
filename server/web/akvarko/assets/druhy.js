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
  function filter() {
    const words = fold(q.value.trim()).split(/\s+/).filter(Boolean);
    let shown = 0;
    for (const c of cards) {
      const ok = words.every(w => c.dataset.q.includes(w));
      c.hidden = !ok; if (ok) shown++;
    }
    // nadpisy skupin jen když se nehledá
    for (const t of titles) t.hidden = words.length > 0;
    empty.hidden = shown > 0;
  }
  q.addEventListener('input', filter);
  const pre = new URLSearchParams(location.search).get('q');
  if (pre) { q.value = pre; filter(); }

  // ---- detail
  const sheet = document.getElementById('sheet');
  const $ = id => document.getElementById(id);
  const TEMPER = { P: T('mírumilovná', 'peaceful'), S: T('polo-agresivní', 'semi-aggressive'), A: T('agresivní', 'aggressive') };
  const LAYER = { H: T('u hladiny', 'top'), M: T('ve středu', 'middle'), D: T('u dna', 'bottom') };
  const icon = n => { const i = document.createElement('i'); i.className = 'fa-solid fa-' + n; i.setAttribute('aria-hidden', 'true'); return i; };
  function open(id) {
    const s = byId[id]; if (!s) return;
    $('sheet-img').src = `/akvarko/media/species/${s.id}.webp`;
    $('sheet-img').alt = name(s);
    $('sheet-title').textContent = name(s);
    $('sheet-latin').textContent = s.latin;
    const aka = [...(en ? [s.cz] : []), ...(s.aka || [])];
    $('sheet-aka').textContent = aka.length ? T('Také: ', 'Also: ') + aka.join(', ') : '';
    const kv = [
      [T('Teplota', 'Temperature'), `${num(s.tMin)}–${num(s.tMax)} °C`], ['pH', `${num(s.phMin)}–${num(s.phMax)}`],
      [T('Velikost', 'Size'), `${T('až', 'up to')} ${num(s.size)} cm`], [T('Akvárium', 'Tank'), `${T('od', 'from')} ${s.vol} l`],
      [T('Povaha', 'Temperament'), TEMPER[s.temper] || '–'], [T('Kde plave', 'Swims'), LAYER[s.layer] || '–'],
      [T('Krmení', 'Feeding'), `${s.feed}× ${T('denně', 'a day')}`],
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
    $('sheet-map').href = '/akvarko/mapa#' + encodeURIComponent(s.id);
    const c = credits[s.id], cr = $('sheet-credit');
    cr.replaceChildren();
    if (c) {
      const a = document.createElement('a'); a.href = c.page; a.target = '_blank'; a.rel = 'noopener';
      a.textContent = 'Wikimedia Commons';
      const l = document.createElement('a'); l.href = c.licenseUrl || c.page; l.target = '_blank'; l.rel = 'noopener license';
      l.textContent = c.license;
      cr.append(`${T('Foto', 'Photo')}: ${c.author} · `, l, ' · ', a);
    }
    sheet.showModal();
    sheet.scrollTop = 0;
    history.replaceState(null, '', '#' + s.id);
  }
  list.addEventListener('click', e => { const b = e.target.closest('.sp'); if (b) open(b.dataset.id); });
  sheet.addEventListener('click', e => { if (e.target === sheet || e.target.closest('[data-close]')) sheet.close(); });
  sheet.addEventListener('close', () => history.replaceState(null, '', location.pathname + location.search));
  if (location.hash.length > 1) open(decodeURIComponent(location.hash.slice(1)));
})();
