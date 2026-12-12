/* Pravidla kompatibility – 1:1 port z appky (android/.../compat/Compatibility.kt). Čistá logika, bez DOMu.
 * window.AkvCompat = { pair(a, b, lang), checkTank(volumeL, targetTemp, stock, lang, waterType), suggestions(..., lang, waterType) }
 *  - waterType: 'TROPICAL' | 'COLD' | 'MARINE' | null (null = podle osádky)
 *  - druh: { id, name, kind, water ('fresh' | 'brackish' | 'marine', chybí = fresh), tMin, tMax, phMin, phMax, size, vol, temper, school, nip, longFins, pred, shrimp, snails, males }
 *  - stock: [{ species, count }]
 *  - úroveň: 0 = hodí se, 1 = opatrně, 2 = nehodí se (v Kotlinu Level.OK / WARN / BAD)
 * Pravidla jsou orientační – skutečné chování ryb se může lišit. */
(() => {
  const defLang = () => (document.documentElement.lang === 'en' ? 'en' : 'cs');
  // číslo s desetinnou čárkou (cs) nebo tečkou (en), bez zbytečné nuly (jako num() v appce)
  const fmt = (d, en) => {
    const s = d % 1 === 0 ? String(Math.trunc(d)) : d.toFixed(1);
    return en ? s : s.replace('.', ',');
  };
  const isFish = s => s.kind === 'fish';
  const isShrimp = s => s.kind === 'shrimp';
  const isSnail = s => s.kind === 'snail';
  const isAmphibian = s => s.kind === 'amphibian';
  const isMarine = s => s.water === 'marine';
  const isBrackish = s => s.water === 'brackish';
  const isFresh = s => !isMarine(s) && !isBrackish(s);
  const maxBy = (arr, f) => arr.reduce((m, x) => (f(x) > f(m) ? x : m), arr[0]); // první největší jako v Kotlinu
  const minBy = (arr, f) => arr.reduce((m, x) => (f(x) < f(m) ? x : m), arr[0]);

  function checkTank(volumeL, targetTemp, stock, lang, waterType) {
    const en = (lang || defLang()) === 'en';
    const tr = (cs, eng) => (en ? eng : cs);
    const n = d => fmt(d, en);
    const items = (stock || []).filter(i => i.count > 0);
    if (!items.length) return { level: 0, issues: [], tempRange: null, phRange: null, loadPercent: 0, idealTemp: null };

    const issues = [];
    const add = (level, title, detail, ids) => issues.push({ level, title, detail, speciesIds: new Set(ids) });
    const all = items.map(i => i.species);

    // --- typ vody (sladká / brakická / mořská)
    const wt = waterType ? String(waterType).toUpperCase() : null;
    if (wt === 'MARINE') {
      for (const s of all.filter(isFresh)) {
        add(2, tr(`${s.name} je sladkovodní – do mořského akvária nepatří`, `${s.name} is a freshwater species – it doesn't belong in a marine tank`),
          tr('Ve slané vodě by sladkovodní druh dlouho nepřežil.', 'A freshwater species would not survive long in salt water.'), [s.id]);
      }
    } else if (wt) {
      for (const s of all.filter(isMarine)) {
        add(2, tr(`${s.name} je mořský druh – potřebuje slanou vodu`, `${s.name} is a marine species – it needs saltwater`),
          tr('Ve sladké vodě mořský druh nepřežije.', 'A marine species cannot survive in fresh water.'), [s.id]);
      }
    } else {
      const fresh = all.filter(isFresh), marine = all.filter(isMarine);
      if (fresh.length && marine.length) {
        add(2, tr('Sladkovodní a mořské druhy nemůžou žít spolu', "Freshwater and marine species can't live together"),
          tr('Sladkovodní druhy potřebují sladkou vodu, mořské slanou – každé patří do jiného akvária.', 'Freshwater species need fresh water and marine species need salt water – each belongs in its own tank.'),
          fresh.concat(marine).map(s => s.id));
      }
    }
    if (wt) {
      for (const s of all.filter(isBrackish)) {
        add(1, tr(`${s.name} má nejraději brakickou vodu (trochu soli)`, `${s.name} prefers brackish water (a little salt)`),
          tr('Brakický druh se ve sladké ani plně mořské vodě nebude cítit nejlépe – potřebuje vodu s trochou soli.', 'A brackish species is not at its best in fresh or full-strength sea water – it needs water with a little salt.'),
          [s.id]);
      }
    }

    // --- teplota
    const tLo = Math.max(...all.map(s => s.tMin));
    const tHi = Math.min(...all.map(s => s.tMax));
    let tempRange = null;
    if (tLo > tHi) {
      const warm = maxBy(all, s => s.tMin), cold = minBy(all, s => s.tMax);
      add(2, tr('Nesedí teplota', 'Temperature mismatch'),
        tr(`${warm.name} potřebuje aspoň ${n(warm.tMin)} °C, ale ${cold.name} snese nejvýš ${n(cold.tMax)} °C.`,
          `${warm.name} needs at least ${n(warm.tMin)} °C, but ${cold.name} tolerates at most ${n(cold.tMax)} °C.`),
        [warm.id, cold.id]);
    } else {
      tempRange = [tLo, tHi];
      if (tHi - tLo < 1.0 && all.length > 1) {
        add(1, tr('Úzké teplotní rozmezí', 'Narrow temperature range'), tr(`Všem vyhovuje jen ${n(tLo)}–${n(tHi)} °C.`, `Only ${n(tLo)}–${n(tHi)} °C suits everyone.`), all.map(s => s.id));
      }
      if (targetTemp != null && !Number.isNaN(targetTemp)) {
        for (const s of all.filter(s => targetTemp < s.tMin || targetTemp > s.tMax)) {
          add(1, tr(`${s.name}: teplota ${n(targetTemp)} °C mimo rozsah`, `${s.name}: ${n(targetTemp)} °C is out of range`),
            tr(`${s.name} se daří při ${n(s.tMin)}–${n(s.tMax)} °C. Ideální teplota pro celou osádku je ${n(tLo)}–${n(tHi)} °C.`,
              `${s.name} does well at ${n(s.tMin)}–${n(s.tMax)} °C. The ideal temperature for the whole tank is ${n(tLo)}–${n(tHi)} °C.`),
            [s.id]);
        }
      }
    }

    // --- pH
    const pLo = Math.max(...all.map(s => s.phMin));
    const pHi = Math.min(...all.map(s => s.phMax));
    let phRange = null;
    if (pLo > pHi) {
      const a = maxBy(all, s => s.phMin), b = minBy(all, s => s.phMax);
      add(pLo - pHi > 0.5 ? 2 : 1, tr('Nesedí pH', 'pH mismatch'),
        tr(`${a.name} chce pH aspoň ${n(a.phMin)}, ${b.name} nejvýš ${n(b.phMax)}.`, `${a.name} wants pH of at least ${n(a.phMin)}, ${b.name} at most ${n(b.phMax)}.`),
        [a.id, b.id]);
    } else {
      phRange = [pLo, pHi];
    }

    // --- dravci × kořist
    for (const p of all.filter(s => s.pred > 0)) {
      for (const prey of all) {
        if (prey.id === p.id || isSnail(prey)) continue;
        if (prey.size < p.size * p.pred) {
          add(2, tr(`${p.name} může sežrat: ${prey.name}`, `${p.name} may eat: ${prey.name}`),
            tr(`Dospělý jedinec (${n(p.size)} cm) loví živočichy menší než cca ${n(p.size * p.pred)} cm – ${prey.name} má ${n(prey.size)} cm.`,
              `An adult (${n(p.size)} cm) hunts animals smaller than about ${n(p.size * p.pred)} cm – ${prey.name} is ${n(prey.size)} cm.`),
            [p.id, prey.id]);
        }
      }
    }

    // --- krevetky
    const shrimps = all.filter(isShrimp);
    if (shrimps.length) {
      const names = shrimps.map(s => s.name).join(', ');
      for (const f of all.filter(s => isFish(s) && s.shrimp > 0 && !(s.pred > 0))) {
        if (f.shrimp >= 2) {
          add(2, tr(`${f.name} loví krevetky`, `${f.name} hunts shrimp`), tr(`Sežere i dospělé krevetky (${names}).`, `It eats even adult shrimp (${names}).`), [f.id, ...shrimps.map(s => s.id)]);
        } else {
          add(1, tr(`${f.name} loví mladé krevetky`, `${f.name} hunts baby shrimp`), tr('Dospělé krevetky přežijí, ale mláďata budou mizet. Pomůže hodně rostlin a mechu.', 'Adult shrimp survive, but the babies will disappear. Lots of plants and moss help.'), [f.id, ...shrimps.map(s => s.id)]);
        }
      }
    }

    // --- šneci
    const snails = all.filter(isSnail);
    if (snails.length) {
      const names = snails.map(s => s.name).join(', ');
      for (const f of all.filter(s => s.snails)) {
        add(1, tr(`${f.name} požírá šneky`, `${f.name} eats snails`), tr(`Šneci (${names}) pravděpodobně nepřežijí.`, `The snails (${names}) will probably not survive.`), [f.id, ...snails.map(s => s.id)]);
      }
    }

    // --- obojživelníci (axolotl) patří do samostatného akvária
    for (const a of all.filter(isAmphibian)) {
      const fish = all.filter(isFish);
      if (fish.length) {
        add(2, tr(`${a.name} a ryby nejdou dohromady`, `${a.name} and fish don’t mix`),
          tr('Ryby mu okusují jemné žábry a stresují ho, menší ryby naopak sám sežere. Axolotl patří do samostatného studeného akvária.',
            'Fish nibble its delicate gills and stress it, and it eats smaller fish itself. An axolotl belongs in its own cold-water tank.'),
          [a.id, ...fish.map(s => s.id)]);
      }
    }

    // --- okusovači ploutví
    for (const nip of all.filter(s => s.nip)) {
      for (const v of all.filter(s => s.longFins && s.id !== nip.id)) {
        add(1, tr(`${nip.name} okusuje ploutve`, `${nip.name} nips fins`), tr(`${v.name} má dlouhé ploutve a bude terčem.`, `${v.name} has long fins and will be a target.`), [nip.id, v.id]);
      }
    }

    // --- agresivní vs. mírumilovné
    for (const a of all.filter(s => s.temper === 'A')) {
      for (const v of all.filter(s => isFish(s) && s.temper === 'P' && s.id !== a.id && s.size <= a.size)) {
        if (!(v.size < a.size * a.pred)) {
          add(1, tr(`${a.name} může šikanovat: ${v.name}`, `${a.name} may bully: ${v.name}`),
            tr('Agresivní / teritoriální druh s mírumilovnou rybou – hodně úkrytů a prostoru.', 'An aggressive / territorial species with a peaceful fish – give lots of hiding places and space.'),
            [a.id, v.id]);
        }
      }
    }

    // --- per druh: hejno, objem, samci
    for (const item of items) {
      const s = item.species;
      if (s.school > 0 && item.count < s.school) {
        add(1, tr(`${s.name}: malá skupina`, `${s.name}: group too small`),
          isFish(s) ? tr(`Je to hejnová ryba – máš ${item.count} ks, doporučeno aspoň ${s.school}.`, `It’s a schooling fish – you have ${item.count}, at least ${s.school} recommended.`)
            : tr(`Doporučeno aspoň ${s.school} ks, máš ${item.count}.`, `At least ${s.school} recommended, you have ${item.count}.`),
          [s.id]);
      }
      if (volumeL < s.vol) {
        add(volumeL < s.vol * 0.75 ? 2 : 1, tr(`${s.name}: malé akvárium`, `${s.name}: tank too small`),
          tr(`Potřebuje aspoň ${s.vol} l, akvárium má ${volumeL} l.`, `Needs at least ${s.vol} l, the tank has ${volumeL} l.`), [s.id]);
      }
      if (s.males && item.count > 1) {
        const betta = s.id === 'betta-splendens';
        add(betta ? 2 : 1, tr(`${s.name}: samci se perou`, `${s.name}: males fight`),
          betta ? tr('Pokud je mezi nimi víc než 1 samec, budou bojovat až do smrti. Samice jen ve větší skupině a velkém akváriu.', 'With more than 1 male they will fight to the death. Females only in a larger group and a big tank.')
            : tr('Drž jen 1 samce na víc samic, nebo zajisti dost místa a úkrytů.', 'Keep only 1 male per several females, or provide plenty of space and hiding places.'),
          [s.id]);
      }
    }

    // --- zatížení (hrubý odhad: cca 1 cm ryby na 1,5 l pro malé ryby)
    const cm = items.filter(i => isFish(i.species) || isAmphibian(i.species)).reduce((sum, i) => sum + i.count * i.species.size, 0);
    const load = volumeL > 0 ? Math.round((cm / (volumeL * 1.5)) * 100) : 0;
    if (load > 150) {
      add(2, tr(`Přerybněno (odhad ${load} %)`, `Overstocked (est. ${load} %)`), tr(`Na ${volumeL} l je ryb hodně. Zvaž větší akvárium nebo menší osádku.`, `That’s a lot of fish for ${volumeL} l. Consider a bigger tank or fewer fish.`), []);
    } else if (load > 100) {
      add(1, tr(`Hodně ryb (odhad ${load} %)`, `Many fish (est. ${load} %)`), tr('Akvárium je na hraně – silnější filtr a častější výměny vody.', 'The tank is at its limit – use a stronger filter and change water more often.'), []);
    }

    const seen = new Set();
    const sorted = issues.filter(i => !seen.has(i.title) && seen.add(i.title)).sort((a, b) => b.level - a.level); // stabilní řazení
    const level = sorted.reduce((m, i) => Math.max(m, i.level), 0);
    const idealTemp = tempRange ? Math.round((tempRange[0] + tempRange[1]) / 2 * 2) / 2 : null;
    return { level, issues: sorted, tempRange, phRange, loadPercent: load, idealTemp };
  }

  /** Rychlé posouzení dvojice druhů (komunitní mapa). Stejné jako pair() v mapa.js. */
  function pair(a, b, lang) {
    const en = (lang || defLang()) === 'en';
    const tr = (cs, eng) => (en ? eng : cs);
    const n = d => fmt(d, en);
    const out = [];
    const lo = Math.max(a.tMin, b.tMin), hi = Math.min(a.tMax, b.tMax);
    if (lo > hi) out.push([2, tr(`Nesedí teplota (${n(a.tMin)}–${n(a.tMax)} vs. ${n(b.tMin)}–${n(b.tMax)} °C)`, `Temperature mismatch (${n(a.tMin)}–${n(a.tMax)} vs. ${n(b.tMin)}–${n(b.tMax)} °C)`)]);
    else if (hi - lo < 1) out.push([1, tr(`Úzké společné teploty: ${n(lo)}–${n(hi)} °C`, `Narrow shared temperature: ${n(lo)}–${n(hi)} °C`)]);
    for (const [f, m] of [[a, b], [b, a]]) {
      if (isFresh(f) && isMarine(m)) out.push([2, tr(`${f.name} je sladkovodní, ${m.name} mořský`, `${f.name} is freshwater, ${m.name} is marine`)]);
    }
    const pLo = Math.max(a.phMin, b.phMin), pHi = Math.min(a.phMax, b.phMax);
    if (pLo > pHi) out.push([pLo - pHi > 0.5 ? 2 : 1, tr('Nesedí pH', 'pH mismatch')]);
    for (const [p, prey] of [[a, b], [b, a]]) {
      if (p.pred > 0 && !isSnail(prey) && prey.size < p.size * p.pred) out.push([2, tr(`${p.name} může sežrat: ${prey.name}`, `${p.name} may eat: ${prey.name}`)]);
    }
    for (const [f, sh] of [[a, b], [b, a]]) {
      if (isShrimp(sh) && isFish(f) && f.shrimp > 0 && !(f.pred > 0)) {
        out.push(f.shrimp >= 2 ? [2, tr(`${f.name} loví krevetky`, `${f.name} hunts shrimp`)] : [1, tr(`${f.name} loví mladé krevetky`, `${f.name} hunts baby shrimp`)]);
      }
      if (isSnail(sh) && f.snails) out.push([1, tr(`${f.name} požírá šneky`, `${f.name} eats snails`)]);
      if (isAmphibian(f) && isFish(sh)) out.push([2, tr('Axolotl patří do akvária bez ryb', 'Axolotls belong in a tank without fish')]);
      if (f.nip && sh.longFins) out.push([1, tr(`${f.name} okusuje ploutve`, `${f.name} nips fins`)]);
      if (f.temper === 'A' && isFish(sh) && sh.temper === 'P' && sh.size <= f.size && !(sh.size < f.size * f.pred)) {
        out.push([1, tr(`${f.name} může šikanovat: ${sh.name}`, `${f.name} may bully: ${sh.name}`)]);
      }
    }
    const seen = new Set();
    const reasons = out.filter(([, t]) => !seen.has(t) && seen.add(t)).sort((x, y) => y[0] - x[0]);
    return { level: reasons.reduce((m, [l]) => Math.max(m, l), 0), reasons: reasons.map(([, t]) => t) };
  }

  /** Jak by se změnila osádka po přidání druhu: nové problémy (podle názvu) proti stávajícím, jako suggestions() v appce. */
  function addImpact(volumeL, targetTemp, stock, candidate, count, lang, waterType) {
    const base = new Set(checkTank(volumeL, targetTemp, stock, lang, waterType).issues.map(i => i.title));
    const next = stock.filter(i => i.species.id !== candidate.id).concat([{ species: candidate, count: Math.max(count, 1) }]);
    const fresh = checkTank(volumeL, targetTemp, next, lang, waterType).issues.filter(i => !base.has(i.title));
    return { level: fresh.reduce((m, i) => Math.max(m, i.level), 0), issues: fresh };
  }

  /** Druhy, které jde přidat bez nového problému (1:1 s Compatibility.suggestions v appce; řazení: ryby, pak podle jména). */
  function suggestions(volumeL, targetTemp, stock, candidates, limit, lang, waterType) {
    const lim = limit == null ? 20 : limit;
    const present = new Set(stock.map(i => i.species.id));
    // MARINE → jen mořské druhy, TROPICAL / COLD → jen sladkovodní (+ brakické); null = podle osádky
    const wtIn = waterType ? String(waterType).toUpperCase() : null;
    const marine = (wtIn || (stock.some(i => i.count > 0 && isMarine(i.species)) ? 'MARINE' : 'TROPICAL')) === 'MARINE';
    const wt = marine ? 'MARINE' : (wtIn || 'TROPICAL');
    const baseTitles = new Set(checkTank(volumeL, targetTemp, stock, lang, wt).issues.map(i => i.title));
    const cmp = (x, y) => (x < y ? -1 : x > y ? 1 : 0); // jako String.compareTo v Kotlinu
    return candidates
      .filter(c => !present.has(c.id))
      .filter(c => isMarine(c) === marine)
      .filter(c => checkTank(volumeL, targetTemp, stock.concat([{ species: c, count: Math.max(c.school || 0, 1) }]), lang, wt).issues.every(i => baseTitles.has(i.title)))
      .sort((a, b) => (isFish(a) ? 0 : 1) - (isFish(b) ? 0 : 1) || cmp(a.name, b.name))
      .slice(0, lim);
  }

  window.AkvCompat = { pair, checkTank, addImpact, suggestions, fmt };
})();
