/* Zeptat se AI: sestaví prompt z dat na stránce a nabídne ho ke zkopírování. Žádná AI, žádné odesílání dat.
 * window.AkvAskAi = {
 *   open({ intent, intents, lang, data })   // otevře okno; intents = nabídka záměrů (výchozí [intent])
 *   build(intent, data, question, lang)     // vrátí text promptu
 *   link({ intent, intents, data, label, className }) // malé tlačítko „Zeptat se AI“ (HTMLButtonElement)
 * }
 * data: { volume, water: 'TROPICAL'|'COLD'|'MARINE', temp, stock: [{species, count}], report?, species?, issue?, topic?, feeding? }
 * záměry: tank_check, plan_tank, species_check, problem, issue_explain, guide_topic, feeding */
(() => {
  const URL_JSON = '/akvarko/media/ai_prompts.json';
  let cfgP = null;
  const load = () => (cfgP ||= fetch(URL_JSON, { credentials: 'omit' }).then(r => { if (!r.ok) throw new Error(r.status); return r.json(); }));
  const defLang = () => (document.documentElement.lang === 'en' ? 'en' : 'cs');

  const WATER = {
    TROPICAL: { cs: 'teplá sladká voda', en: 'warm freshwater' },
    COLD: { cs: 'studená sladká voda', en: 'cold freshwater' },
    MARINE: { cs: 'mořská voda', en: 'marine (saltwater)' },
  };
  const TEMPER = { P: ['mírumilovná', 'peaceful'], S: ['polo-agresivní', 'semi-aggressive'], A: ['agresivní / teritoriální', 'aggressive / territorial'] };
  const LAYER = { H: ['u hladiny', 'top'], M: ['ve středu', 'middle'], D: ['u dna', 'bottom'] };
  const SPW = { fresh: ['sladkovodní', 'freshwater'], brackish: ['brakický', 'brackish'], marine: ['mořský', 'marine'] };
  const LVL = { 0: ['hodí se', 'fine'], 1: ['opatrně', 'caution'], 2: ['nehodí se', 'not suitable'] };
  const LVLI = { 0: ['v pořádku', 'ok'], 1: ['pozor', 'caution'], 2: ['problém', 'problem'] };

  function make(lang) {
    const en = lang === 'en';
    const T = (cs, e) => (en ? e : cs);
    const n = d => { const s = Math.round(d * 10) / 10; return en ? String(s) : String(s).replace('.', ','); };
    const nm = s => s.name || (en ? s.en || s.cz : s.cz) || s.latin;   // mapa/playground mají hotové lokalizované jméno
    const stockLine = (sp, count) => {
      const parts = [
        `${T('teplota', 'temperature')} ${n(sp.tMin)}–${n(sp.tMax)} °C`, `pH ${n(sp.phMin)}–${n(sp.phMax)}`,
        `${T('dospělý max.', 'adult up to')} ${n(sp.size)} cm`, `${T('min. akvárium', 'min. tank')} ${sp.vol} l`,
        `${T('povaha', 'temperament')} ${(TEMPER[sp.temper] || TEMPER.P)[en ? 1 : 0]}`,
        sp.school > 0 ? `${T('hejno min.', 'school of at least')} ${sp.school} ${T('ks', 'pcs')}` : T('není hejnová', 'not a schooling species'),
      ];
      if ((sp.water || 'fresh') !== 'fresh') parts.push((SPW[sp.water] || SPW.fresh)[en ? 1 : 0]);
      return `- ${count}× ${nm(sp)} (${sp.latin}): ${parts.join(', ')}`;
    };
    const tankBlock = d => {
      const l = [];
      if (d.volume) l.push(`- ${T('Objem', 'Volume')}: ${d.volume} l`);
      if (d.water && WATER[d.water]) l.push(`- ${T('Typ vody', 'Water type')}: ${WATER[d.water][en ? 'en' : 'cs']}`);
      if (d.temp != null && d.temp !== '') l.push(`- ${T('Teplota', 'Temperature')}: ${n(Number(d.temp))} °C`);
      return l.length ? l.join('\n') : T('- (údaje nezadány)', '- (not provided)');
    };
    const feedFreq = (sp, p) => {
      const feed = Number(sp.feed) || 2;
      const lo = Number(sp['feed' + p]) || (p === 'J' ? Math.min(feed + 1, 6) : feed);
      const hi = Math.max(lo, Number(sp['feed' + p + 'Max']) || lo);
      return `${lo === hi ? lo : lo + '–' + hi}× ${sp['feed' + p + 'Per'] === 'w' ? T('týdně', 'a week') : T('denně', 'a day')}`;
    };
    const speciesBlock = sp => {
      if (!sp) return '';
      const l = [
        `- ${T('Český název', 'Czech name')}: ${sp.cz}`, `- ${T('Anglický název', 'English name')}: ${sp.en || '–'}`, `- ${T('Latinský název', 'Latin name')}: ${sp.latin}`,
        `- ${T('Skupina', 'Group')}: ${sp.group || '–'}`, `- ${T('Druh vody', 'Water')}: ${(SPW[sp.water || 'fresh'] || SPW.fresh)[en ? 1 : 0]}`,
        `- ${T('Teplota', 'Temperature')}: ${n(sp.tMin)}–${n(sp.tMax)} °C`, `- pH: ${n(sp.phMin)}–${n(sp.phMax)}`,
        `- ${T('Velikost dospělce', 'Adult size')}: ${n(sp.size)} cm`, `- ${T('Minimální akvárium', 'Minimum tank')}: ${sp.vol} l`,
        `- ${T('Povaha', 'Temperament')}: ${(TEMPER[sp.temper] || TEMPER.P)[en ? 1 : 0]}`, `- ${T('Kde plave', 'Swims')}: ${(LAYER[sp.layer] || LAYER.M)[en ? 1 : 0]}`,
        `- ${T('Minimální hejno', 'Minimum school')}: ${sp.school > 0 ? sp.school : T('není hejnová', 'not a schooling species')}`,
        `- ${T('Krmení', 'Feeding')}: ${T('mláďata', 'juveniles')} ${feedFreq(sp, 'J')}, ${T('dospělí', 'adults')} ${feedFreq(sp, 'A')}`,
      ];
      const fl = [];
      if (sp.kind && sp.kind !== 'fish') fl.push(T('druh: ', 'type: ') + sp.kind);
      if (sp.nip) fl.push(T('okusuje ploutve', 'nips fins'));
      if (sp.longFins) fl.push(T('dlouhé ploutve', 'long fins'));
      if (sp.pred > 0) fl.push(T(`dravec (ryby menší než cca ${n(sp.size * sp.pred)} cm)`, `predator (fish smaller than about ${n(sp.size * sp.pred)} cm)`));
      if (sp.shrimp === 2) fl.push(T('loví dospělé krevetky', 'hunts adult shrimp')); else if (sp.shrimp === 1) fl.push(T('loví mladé krevetky', 'hunts baby shrimp'));
      if (sp.snails) fl.push(T('požírá šneky', 'eats snails'));
      if (sp.males) fl.push(T('samci mezi sebou agresivní', 'males aggressive to each other'));
      l.push(`- ${T('Zvláštnosti', 'Special traits')}: ${fl.length ? fl.join(', ') : '–'}`);
      const diet = en ? sp.dietEn || sp.diet : sp.diet, note = en ? sp.noteEn || sp.note : sp.note;
      l.push(`- ${T('Potrava', 'Diet')}: ${diet || '–'}`, `- ${T('Poznámka', 'Note')}: ${note || '–'}`);
      if (sp.aka && sp.aka.length) l.push(`- ${T('Další názvy', 'Other names')}: ${sp.aka.join(', ')}`);
      if (sp.community) {
        l.push(`- ${T('Zdroj karty', 'Card origin')}: ${T('komunitní druh přidaný uživatelem', 'community species added by a user')}${sp.status === 'approved' ? T(' (schváleno)', ' (approved)') : ''}`);
        l.push(`- ${T('Zdroje autora', 'Author’s sources')}: ${sp.sources || T('neuvedeny', 'not given')}`);
        l.push(`- ${T('Věrohodnost podle komunity', 'Community credibility rating')}: ${sp.ratings > 0 && sp.rating != null ? `${n(sp.rating)}/5 (${sp.ratings})` : T('zatím nehodnoceno', 'not rated yet')}`);
      }
      return l.join('\n');
    };
    return { T, n, nm, stockLine, tankBlock, speciesBlock, en };
  }

  function report(d, lang) {
    if (d.report) return d.report;
    const C = window.AkvCompat;
    if (C && d.stock && d.stock.length && d.volume) {
      try { return C.checkTank(d.volume, d.temp == null || d.temp === '' ? null : Number(d.temp), d.stock, lang, d.water || null); } catch (e) { /* pravidla jsou jen bonus */ }
    }
    return null;
  }

  function buildSync(cfg, intent, data, question, lang) {
    const it = cfg.intents[intent];
    if (!it) return '';
    const m = make(lang), d = data || {}, L = m.en ? 'en' : 'cs';
    const rep = report(d, lang);
    const stock = (d.stock || []).filter(i => i.count > 0);
    const issues = rep && rep.issues && rep.issues.length
      ? rep.issues.map(i => `- [${(LVLI[i.level] || LVLI[1])[m.en ? 1 : 0]}] ${i.title}${i.detail ? ': ' + i.detail : ''}`).join('\n')
      : m.T('- žádné', '- none');
    const vals = {
      role: cfg.common.role[L], note: cfg.common.note[L],
      tank: m.tankBlock(d),
      stock: stock.length ? stock.map(i => m.stockLine(i.species, i.count)).join('\n') : m.T('- (zatím žádné ryby)', '- (no fish yet)'),
      verdict: rep ? (LVL[rep.level] || LVL[0])[m.en ? 1 : 0] : m.T('nezjištěn', 'not available'),
      issues, species: m.speciesBlock(d.species), issue: d.issue || '', topic: d.topic || '',
      feeding: d.feeding || m.T('(není k dispozici)', '(not available)'),
      question: (question || '').trim() || cfg.noQuestion[L],
    };
    let out = it.template[L];
    // dvě průchody: nejdřív role/note, pak zbytek – dosazené texty se už dál nevyhodnocují
    out = out.replace(/\{\{(role|note)\}\}/g, (_, k) => vals[k]);
    out = out.replace(/\{\{(\w+)\}\}/g, (all, k) => (k in vals ? vals[k] : all));
    return out.replace(/\n{3,}/g, '\n\n').trim();
  }

  const el = (tag, cls, txt) => { const e = document.createElement(tag); if (cls) e.className = cls; if (txt != null) e.textContent = txt; return e; };
  const icon = nme => { const i = document.createElement('i'); i.className = 'fa-solid fa-' + nme; i.setAttribute('aria-hidden', 'true'); return i; };
  let dlg = null;

  async function open(opts) {
    const lang = (opts && opts.lang) || defLang();
    const en = lang === 'en', L = en ? 'en' : 'cs', T = (cs, e) => (en ? e : cs);
    let cfg;
    try { cfg = await load(); } catch (e) { alert(T('Šablony se nepodařilo načíst.', 'Could not load the templates.')); return; }
    const intents = (opts.intents && opts.intents.length ? opts.intents : [opts.intent]).filter(i => cfg.intents[i]);
    if (!intents.length) return;
    let cur = opts.intent && intents.includes(opts.intent) ? opts.intent : intents[0];
    const data = opts.data || {};
    if (dlg) dlg.remove();
    dlg = el('dialog', 'sheet askai');
    dlg.setAttribute('aria-label', T('Zeptat se AI', 'Ask an AI'));
    const body = el('div', 'body');
    const close = el('button', 'btn secondary close'); close.type = 'button'; close.setAttribute('aria-label', T('Zavřít', 'Close')); close.append(icon('xmark'));
    const h = el('h2'); h.style.margin = '0'; h.append(icon('wand-magic-sparkles'), ' ' + T('Zeptat se AI', 'Ask an AI'));
    const intro = el('p', 'askai-intro', T(
      'Zkopíruj dotaz, otevři ChatGPT, Claude nebo jinou AI a vlož ho tam – dostaneš podrobnou odpověď přímo k tvému akváriu.',
      'Copy the question, open ChatGPT, Claude or another AI and paste it there – you will get a detailed answer about your own aquarium.'));
    const chips = el('div', 'askai-chips'), exBox = el('div', 'askai-chips askai-ex');
    const lab = el('label', 'askai-lab'); lab.htmlFor = 'askai-q';
    const q = el('textarea'); q.id = 'askai-q'; q.rows = 3; q.maxLength = 600;
    const prev = el('textarea', 'askai-prev'); prev.readOnly = true; prev.rows = 12; prev.hidden = true; prev.setAttribute('aria-label', T('Text, který se zkopíruje', 'The text that will be copied'));
    const tog = el('button', 'link'); tog.type = 'button';
    const copy = el('button', 'btn askai-copy'); copy.type = 'button';
    const hint = el('p', 'muted askai-hint', ''); hint.setAttribute('role', 'status');
    const ai = el('p', 'muted askai-ai'); ai.append(T('Otevřít: ', 'Open: '));
    [['ChatGPT', 'https://chatgpt.com/'], ['Claude', 'https://claude.ai/new'], ['Gemini', 'https://gemini.google.com/app']].forEach(([t, u], i) => {
      if (i) ai.append(' · ');
      const a = el('a', null, t); a.href = u; a.target = '_blank'; a.rel = 'noopener noreferrer'; ai.append(a);
    });
    const note = el('p', 'muted askai-note', T('Vlož do libovolné AI – ChatGPT, Claude, Gemini… Akvárko žádnou AI nepoužívá a nic neodesílá.', 'Paste it into any AI – ChatGPT, Claude, Gemini… Aquarko does not use any AI and sends nothing.'));

    const text = () => buildSync(cfg, cur, data, q.value, lang);
    const refresh = () => { prev.value = text(); };
    const label = () => { lab.textContent = cur === 'problem' ? T('Co se děje? (příznaky, co se změnilo)', 'What is happening? (symptoms, what changed)') : T('Tvoje otázka (nepovinné)', 'Your question (optional)'); };
    const drawEx = () => {
      exBox.replaceChildren();
      (cfg.intents[cur].examples[L] || []).forEach(ex => {
        const c = el('button', 'chip', ex); c.type = 'button';
        c.addEventListener('click', () => { q.value = ex; refresh(); q.focus(); });
        exBox.append(c);
      });
    };
    const drawIntents = () => {
      chips.replaceChildren();
      if (intents.length < 2) return;
      intents.forEach(i => {
        const c = el('button', 'chip' + (i === cur ? ' on' : ''), cfg.intents[i].label[L]); c.type = 'button'; c.setAttribute('aria-pressed', String(i === cur));
        c.addEventListener('click', () => { cur = i; drawIntents(); drawEx(); label(); refresh(); });
        chips.append(c);
      });
    };
    tog.addEventListener('click', () => { prev.hidden = !prev.hidden; tog.textContent = prev.hidden ? T('Ukázat, co se zkopíruje', 'Show what will be copied') : T('Skrýt náhled', 'Hide preview'); });
    tog.textContent = T('Ukázat, co se zkopíruje', 'Show what will be copied');
    copy.append(icon('copy'), ' ' + T('Zkopírovat dotaz', 'Copy the question'));
    copy.addEventListener('click', async () => {
      refresh();
      let ok = false;
      try { await navigator.clipboard.writeText(prev.value); ok = true; } catch (e) {
        const wasHidden = prev.hidden; prev.hidden = false; prev.focus(); prev.select();
        try { ok = document.execCommand('copy'); } catch (e2) { ok = false; }
        prev.hidden = wasHidden;
      }
      hint.textContent = ok ? T('Zkopírováno – vlož to do své AI.', 'Copied – paste it into your AI.') : T('Nepodařilo se zkopírovat – rozbal náhled a zkopíruj text ručně.', 'Copy failed – open the preview and copy the text by hand.');
      if (!ok) { prev.hidden = false; tog.textContent = T('Skrýt náhled', 'Hide preview'); prev.select(); }
    });
    q.addEventListener('input', refresh);
    close.addEventListener('click', () => dlg.close());
    dlg.addEventListener('click', e => { if (e.target === dlg) dlg.close(); });
    dlg.addEventListener('close', () => { dlg.remove(); dlg = null; });
    drawIntents(); drawEx(); label(); refresh();
    const exLab = el('p', 'muted askai-exl', T('Nevíš, na co se zeptat? Klepni:', 'Not sure what to ask? Tap one:'));
    body.append(h, intro, chips, exLab, exBox, lab, q, copy, hint, ai, tog, prev, note);
    dlg.append(close, body);
    document.body.append(dlg);
    dlg.showModal();
  }

  function link(o) {
    const lang = o.lang || defLang();
    const b = el('button', o.className || 'askai-link'); b.type = 'button';
    const lb = o.label || (lang === 'en' ? 'Ask an AI' : 'Zeptat se AI');
    b.append(icon('wand-magic-sparkles'), ' ' + lb);
    b.addEventListener('click', e => { e.preventDefault(); e.stopPropagation(); open({ intent: o.intent, intents: o.intents, lang, data: typeof o.data === 'function' ? o.data() : o.data }); });
    return b;
  }

  async function build(intent, data, question, lang) { return buildSync(await load(), intent, data, question, lang || defLang()); }

  window.AkvAskAi = { open, build, link };
})();
