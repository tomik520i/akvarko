/* Databáze ryb: vyhledávání bez diakritiky a detail druhu ve skleněném okně. */
(() => {
  const data = JSON.parse(document.getElementById('species-data')?.textContent || '{}');
  const byId = Object.fromEntries((data.species || []).map(s => [s.id, s]));
  const credits = data.credits || {};
  const fold = s => s.toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '');
  const num = n => String(Math.round(n * 10) / 10).replace('.', ',');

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
  const TEMPER = { P: 'mírumilovná', S: 'polo-agresivní', A: 'agresivní' };
  const LAYER = { H: 'u hladiny', M: 've středu', D: 'u dna' };
  function open(id) {
    const s = byId[id]; if (!s) return;
    $('sheet-img').src = `/akvarko/media/species/${s.id}.webp`;
    $('sheet-img').alt = s.cz;
    $('sheet-title').textContent = s.cz;
    $('sheet-latin').textContent = s.latin;
    $('sheet-aka').textContent = s.aka?.length ? 'Také: ' + s.aka.join(', ') : '';
    const kv = [
      ['Teplota', `${num(s.tMin)}–${num(s.tMax)} °C`], ['pH', `${num(s.phMin)}–${num(s.phMax)}`],
      ['Velikost', `až ${num(s.size)} cm`], ['Akvárium', `od ${s.vol} l`],
      ['Povaha', TEMPER[s.temper] || '–'], ['Kde plave', LAYER[s.layer] || '–'],
      ['Krmení', `${s.feed}× denně`], ['Skupina', s.school > 0 ? `aspoň ${s.school} ks` : 'jednotlivě / páry'],
    ];
    $('sheet-kv').replaceChildren(...kv.map(([k, v]) => {
      const d = document.createElement('div'); const sp = document.createElement('span');
      sp.textContent = k; d.append(sp, v); return d;
    }));
    const flags = [];
    if (s.nip) flags.push('✂️ Okusuje ploutve ostatním rybám');
    if (s.longFins) flags.push('🎀 Má dlouhé ploutve – nedávat k okusovačům');
    if (s.pred > 0) flags.push(`🦈 Dravec – sežere ryby menší než cca ${num(s.size * s.pred)} cm`);
    if (s.shrimp === 2) flags.push('🦐 Loví i dospělé krevetky');
    if (s.shrimp === 1) flags.push('🦐 Loví mladé krevetky');
    if (s.snails) flags.push('🐌 Požírá šneky');
    if (s.males) flags.push('⚔️ Samci jsou mezi sebou agresivní');
    $('sheet-flags').replaceChildren(...flags.map(f => { const li = document.createElement('li'); li.textContent = f; return li; }));
    $('sheet-diet').textContent = s.diet ? 'Potrava: ' + s.diet : '';
    $('sheet-note').textContent = s.note || '';
    const c = credits[s.id], cr = $('sheet-credit');
    cr.replaceChildren();
    if (c) {
      const a = document.createElement('a'); a.href = c.page; a.target = '_blank'; a.rel = 'noopener';
      a.textContent = 'Wikimedia Commons';
      const l = document.createElement('a'); l.href = c.licenseUrl || c.page; l.target = '_blank'; l.rel = 'noopener license';
      l.textContent = c.license;
      cr.append(`Foto: ${c.author} · `, l, ' · ', a);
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
