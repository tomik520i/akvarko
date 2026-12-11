/* Hravé pozadí webu: rybky plavou za skleněnými kartami (stejné jako v appce).
 *  - klik / ťuknutí do vody → rybky se leknou a uplavou,
 *  - podržení (myš i prst) → nasype se krmení, rybky připlavou a vyskočí srdíčko,
 *  - občas proplave zlatá rybka – chyť ji a dostaneš ⭐ (počítá se v prohlížeči).
 * Kreslí se ~30× za sekundu, jen když je stránka vidět. Při „omezit pohyb“ zůstane statický obrázek. */
(() => {
  const reduce = matchMedia('(prefers-reduced-motion: reduce)').matches;
  const canvas = document.createElement('canvas');
  canvas.className = 'ocean-life';
  canvas.setAttribute('aria-hidden', 'true');
  document.body.prepend(canvas);
  const ctx = canvas.getContext('2d');

  const LOOK = {
    neon:     { body: '#cfd8dc', accent: '#e8302a', pattern: 'neon',  shape: 'normal', size: 3.5, layer: 'M' },
    cardinal: { body: '#2aa8e8', accent: '#e8201a', pattern: 'cardinal', shape: 'normal', size: 4, layer: 'M' },
    guppy:    { body: '#c8c8c0', accent: '#ff6a2a', pattern: 'veil',  shape: 'normal', size: 5, layer: 'H' },
    scalare:  { body: '#dadad2', accent: '#2a2a2a', pattern: 'bars',  shape: 'tall',   size: 15, layer: 'M' },
    ramirez:  { body: '#e8d040', accent: '#3a6fd8', pattern: 'spots', shape: 'tall',   size: 7, layer: 'D' },
    panda:    { body: '#ede6d6', accent: '#1a1a1a', pattern: 'bars',  shape: 'bottom', size: 5, layer: 'D' },
    platy:    { body: '#ff6a1a', accent: '#1a1a1a', pattern: 'tail',  shape: 'normal', size: 5, layer: 'H' },
    betta:    { body: '#d7263d', accent: '#9e1030', pattern: 'veil',  shape: 'normal', size: 7, layer: 'H' },
  };
  const GOLD = { body: '#ffd54f', accent: '#ff8f00', pattern: 'veil', shape: 'normal', size: 8, layer: 'M' };
  const STOCK = [['neon', 5], ['cardinal', 2], ['guppy', 2], ['scalare', 1], ['ramirez', 2], ['panda', 2], ['platy', 1], ['betta', 1]];
  const BAND = { H: [.12, .36], M: [.28, .66], D: [.6, .86] };
  const FAR = [46, 127, 153];

  let W = 0, H = 0, dpr = 1, t = 0, last = 0, acc = 0, raf = 0, running = false;
  let fish = [], flakes = [], fx = [], golden = null, goldenTimer = 18 + Math.random() * 25;
  const rnd = (a, b) => a + Math.random() * (b - a);
  const store = { get: k => +(localStorage.getItem(k) || 0), inc: k => { const v = store.get(k) + 1; try { localStorage.setItem(k, v); } catch {} return v; } };

  function build() {
    fish = [];
    for (const [id, n] of STOCK) for (let i = 0; i < n; i++) {
      const L = LOOK[id], band = BAND[L.layer], depth = rnd(.55, 1), sp = rnd(.025, .06) * depth;
      const v = Math.random() < .5 ? sp : -sp;
      fish.push({ L, depth, len: Math.min(70, Math.max(30, 24 + Math.sqrt(L.size) * 9)) * depth, x: rnd(.05, .95),
        base: rnd(band[0], band[1]), y: 0, vx: v, tvx: v, dir: Math.sign(v), phase: rnd(0, 6.3), fear: 0 });
    }
    fish.sort((a, b) => a.depth - b.depth);
    for (const f of fish) f.y = f.base;
  }
  function size() {
    dpr = Math.min(devicePixelRatio || 1, 1.5);
    W = canvas.clientWidth || innerWidth; H = canvas.clientHeight || innerHeight;
    canvas.width = Math.round(W * dpr); canvas.height = Math.round(H * dpr);
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  }
  const scale = () => (W < 700 ? .8 : 1.1);

  const rgb = hex => { const n = parseInt(hex.slice(1), 16); return [n >> 16, (n >> 8) & 255, n & 255]; };
  const col = (c, f = 0, far = 0) => {
    let [r, g, b] = rgb(c);
    if (far) { r += (FAR[0] - r) * far; g += (FAR[1] - g) * far; b += (FAR[2] - b) * far; }
    if (f > 0) { r += (255 - r) * f; g += (255 - g) * f; b += (255 - b) * f; } else { r *= 1 + f; g *= 1 + f; b *= 1 + f; }
    return `rgb(${r | 0},${g | 0},${b | 0})`;
  };

  function drawFish(f) {
    const L = f.L, len = f.len * scale(), far = (1 - f.depth) * .9;
    const wag = Math.sin(t * (f.fear > 0 ? 16 : 7) + f.phase);
    const bh = len * ({ tall: .78, long: .22, bottom: .38 }[L.shape] ?? .44);
    ctx.save(); ctx.translate(f.x * W, f.y * H); ctx.scale(f.dir, 1);
    if (f.gold) {
      ctx.fillStyle = 'rgba(255,224,130,.33)'; ctx.beginPath(); ctx.arc(0, 0, len * (.75 + Math.sin(t * 5) * .08), 0, 7); ctx.fill();
      for (let i = 0; i < 4; i++) { const a = t * 2 + i * 1.57; star(Math.cos(a) * len * .8, Math.sin(a) * len * .5, 4, 'rgba(255,248,225,.95)'); }
    }
    const veil = L.pattern === 'veil', tl = veil ? .5 : .24, th = veil ? bh * 1.1 : bh * .55;
    ctx.fillStyle = col((veil || L.pattern === 'tail') ? L.accent : L.body, 0, far);
    ctx.beginPath(); ctx.moveTo(-len * .38, 0); ctx.lineTo(-len * (.38 + tl), -th + wag * len * .05);
    ctx.lineTo(-len * (.34 + tl * .8), wag * len * .03); ctx.lineTo(-len * (.38 + tl), th + wag * len * .05); ctx.fill();
    ctx.fillStyle = col(L.body, -.15, far);
    if (L.shape === 'tall') {
      ctx.globalAlpha = .8;
      ctx.beginPath(); ctx.moveTo(-len * .2, -bh * .4); ctx.lineTo(-len * .05, -bh * 1.15); ctx.lineTo(len * .12, -bh * .38); ctx.fill();
      ctx.beginPath(); ctx.moveTo(-len * .2, bh * .4); ctx.lineTo(-len * .08, bh * 1.25); ctx.lineTo(len * .1, bh * .38); ctx.fill();
      ctx.globalAlpha = 1;
    } else {
      ctx.beginPath(); ctx.moveTo(-len * .1, -bh * .42); ctx.lineTo(len * .04, -bh * .85); ctx.lineTo(len * .14, -bh * .4); ctx.fill();
    }
    const g = ctx.createLinearGradient(0, -bh / 2, 0, bh / 2);
    g.addColorStop(0, col(L.body, .3, far)); g.addColorStop(.5, col(L.body, 0, far)); g.addColorStop(1, col(L.body, -.22, far));
    ctx.beginPath(); ctx.ellipse(0, 0, len * .45, bh / 2, 0, 0, Math.PI * 2); ctx.fillStyle = g; ctx.fill();
    ctx.save(); ctx.clip();
    ctx.fillStyle = col(L.accent, 0, far);
    const blue = col('#39e4ff', 0, far);
    switch (L.pattern) {
      case 'neon': ctx.fillRect(-len * .45, bh * .05, len * .9, bh * .5); ctx.fillStyle = blue; ctx.fillRect(-len * .4, -bh * .12, len * .8, bh * .16); break;
      case 'cardinal': ctx.fillRect(-len * .45, bh * .02, len * .9, bh * .5); ctx.fillStyle = blue; ctx.fillRect(-len * .45, -bh * .15, len * .9, bh * .17); break;
      case 'bars': for (let i = 0; i < 4; i++) ctx.fillRect(-len * .3 + i * len * .18, -bh / 2, len * .07, bh); break;
      case 'spots': for (let i = 0; i < 6; i++) for (let j = 0; j < 3; j++) { ctx.beginPath(); ctx.arc(-len * .32 + i * len * .12, -bh * .25 + j * bh * .25, len * .025, 0, 7); ctx.fill(); } break;
    }
    ctx.restore();
    ctx.fillStyle = '#fff'; ctx.beginPath(); ctx.arc(len * .27, -bh * .1, len * .06, 0, 7); ctx.fill();
    ctx.fillStyle = '#12303a'; ctx.beginPath(); ctx.arc(len * .285, -bh * .1, len * .035, 0, 7); ctx.fill();
    ctx.restore();
  }
  function star(x, y, r, c) {
    ctx.fillStyle = c; ctx.beginPath();
    for (let i = 0; i < 8; i++) { const a = i * .785 - 1.571, rr = i % 2 ? r * .38 : r; ctx[i ? 'lineTo' : 'moveTo'](x + Math.cos(a) * rr, y + Math.sin(a) * rr); }
    ctx.fill();
  }
  function heart(x, y, s, c) {
    ctx.fillStyle = c; ctx.beginPath(); ctx.moveTo(x, y + s * .9);
    ctx.bezierCurveTo(x - s * 1.4, y - s * .1, x - s * .6, y - s * 1.1, x, y - s * .35);
    ctx.bezierCurveTo(x + s * .6, y - s * 1.1, x + s * 1.4, y - s * .1, x, y + s * .9); ctx.fill();
  }

  function step(dt) {
    t += dt;
    const asp = H / W;
    if (!golden) {
      goldenTimer -= dt;
      if (goldenTimer <= 0) {
        const left = Math.random() < .5, v = left ? .13 : -.13;
        golden = { L: GOLD, gold: true, depth: 1, len: 52, x: left ? -.12 : 1.12, base: rnd(.2, .7), y: .4, vx: v, tvx: v, dir: Math.sign(v), phase: 0, fear: 0 };
        fish.push(golden);
      }
    }
    for (let i = flakes.length - 1; i >= 0; i--) {
      const f = flakes[i]; f.y = Math.min(.9, f.y + f.vy * dt); f.x += Math.sin(t * 2 + f.s) * .003 * dt; f.life -= dt;
      if (f.life <= 0) flakes.splice(i, 1);
    }
    for (let i = fx.length - 1; i >= 0; i--) {
      const e = fx[i]; e.x += e.vx * dt; e.y += e.vy * dt; if (!e.kind) e.x += Math.sin(t * 3 + e.r) * .01 * dt; e.life -= dt;
      if (e.life <= 0 || e.y < .01) fx.splice(i, 1);
    }
    if (Math.random() < dt * .8) fx.push({ x: rnd(.05, .95), y: .92, vx: 0, vy: -rnd(.04, .08), life: 14, max: 14, kind: 0, r: rnd(2, 6) });
    for (let i = fish.length - 1; i >= 0; i--) {
      const f = fish[i];
      if (f.gold) {
        f.x += f.vx * dt; f.y = f.base + Math.sin(t * 2.2) * .03;
        if (Math.random() < dt * 6) fx.push({ x: f.x - f.dir * .03, y: f.y, vx: 0, vy: 0, life: .6, max: .6, kind: 2, r: 3 });
        if (f.x < -.2 || f.x > 1.2) { fish.splice(i, 1); golden = null; goldenTimer = rnd(35, 75); }
        continue;
      }
      const band = BAND[f.L.layer];
      f.fear = Math.max(0, f.fear - dt);
      let food = null, best = 1e9;
      if (f.fear <= 0) for (const k of flakes) { const d = Math.hypot(k.x - f.x, (k.y - f.y) * asp); if (d < best) { best = d; food = k; } }
      if (food) {
        const dx = food.x - f.x;
        f.tvx = Math.max(-.2, Math.min(.2, dx * 1.4)) * (.6 + f.depth * .4);
        f.base = Math.min(.9, Math.max(.08, f.base + (food.y - f.base) * Math.min(1, dt * 1.4)));
        if (best < .035) { flakes.splice(flakes.indexOf(food), 1); fx.push({ x: f.x, y: f.y - .02, vx: 0, vy: -.05, life: 1.4, max: 1.4, kind: 1, r: 9 }); }
      } else {
        if (f.base < band[0]) f.base += dt * .05;
        if (f.base > band[1]) f.base -= dt * .05;
        if (f.fear <= 0 && Math.random() < dt * .22) {
          const sp = rnd(.025, .06) * f.depth;
          f.tvx = Math.random() < .35 ? -f.dir * sp : f.dir * sp;
          f.base = Math.min(band[1], Math.max(band[0], f.base + rnd(-.03, .03)));
        }
      }
      f.vx += (f.tvx - f.vx) * Math.min(1, dt * (f.fear > 0 ? .9 : 1.4));
      f.x += f.vx * dt;
      if (f.x < -.06) { f.x = -.06; f.tvx = Math.abs(f.tvx); f.vx = Math.abs(f.vx) * .5; }
      if (f.x > 1.06) { f.x = 1.06; f.tvx = -Math.abs(f.tvx); f.vx = -Math.abs(f.vx) * .5; }
      if (Math.abs(f.vx) > .002) f.dir = Math.sign(f.vx);
      f.y = f.base + Math.sin(t * 1.3 + f.phase) * .008;
    }
  }

  function render() {
    ctx.clearRect(0, 0, W, H);
    ctx.fillStyle = '#e0a85e';
    for (const k of flakes) { ctx.beginPath(); ctx.arc(k.x * W, k.y * H, 3.2, 0, 7); ctx.fill(); }
    for (const f of fish) drawFish(f);
    for (const e of fx) {
      const k = Math.max(0, Math.min(1, e.life / e.max)), x = e.x * W, y = e.y * H;
      if (e.kind === 0) { ctx.strokeStyle = `rgba(255,255,255,${.45 * Math.min(1, k * 3)})`; ctx.lineWidth = 1.2; ctx.beginPath(); ctx.arc(x, y, e.r, 0, 7); ctx.stroke(); }
      else if (e.kind === 1) heart(x, y, e.r * (1.2 - k * .2), `rgba(255,92,138,${k})`);
      else if (e.kind === 2) star(x, y, e.r, `rgba(255,224,130,${k})`);
      else { ctx.strokeStyle = `rgba(255,255,255,${.5 * k})`; ctx.lineWidth = 2; ctx.beginPath(); ctx.arc(x, y, (1 - k) * 70 + 6, 0, 7); ctx.stroke(); }
    }
  }

  function loop(now) {
    raf = 0; if (!running) return;
    const dt = last ? Math.min(.05, (now - last) / 1000) : .016; last = now;
    step(dt); acc += dt;
    if (acc >= .033) { acc = 0; render(); }
    raf = requestAnimationFrame(loop);
  }
  function start() { if (!running && !reduce && !document.hidden) { running = true; last = 0; raf = requestAnimationFrame(loop); } }
  function stop() { running = false; cancelAnimationFrame(raf); raf = 0; }

  // ---- hra
  function refresh() {
    document.querySelectorAll('[data-golden]').forEach(e => (e.textContent = store.get('akv-golden')));
    document.querySelectorAll('[data-fed-bg]').forEach(e => (e.textContent = store.get('akv-fed')));
  }
  let toastEl = null, toastTimer = 0;
  function toast(text) {
    if (!toastEl) { toastEl = document.createElement('div'); toastEl.className = 'toast'; toastEl.setAttribute('role', 'status'); document.body.append(toastEl); }
    toastEl.textContent = text; toastEl.classList.add('on');
    clearTimeout(toastTimer); toastTimer = setTimeout(() => toastEl.classList.remove('on'), 2800);
  }
  function tap(x, y) {
    const asp = H / W;
    if (golden) {
      const reach = (golden.len * scale() * .9 + 30) / W;
      if (Math.hypot(golden.x - x, (golden.y - y) * asp) < reach) {
        for (let i = 0; i < 14; i++) { const a = i / 14 * 6.283; fx.push({ x: golden.x, y: golden.y, vx: Math.cos(a) * .12, vy: Math.sin(a) * .12 / asp, life: 1.1, max: 1.1, kind: 2, r: rnd(5, 9) }); }
        fish.splice(fish.indexOf(golden), 1); golden = null; goldenTimer = rnd(35, 75);
        const n = store.inc('akv-golden'); refresh();
        toast(`⭐ Chytil(a) jsi zlatou rybku! Celkem: ${n}`);
        navigator.vibrate?.(30);
        return;
      }
    }
    fx.push({ x, y, vx: 0, vy: 0, life: .8, max: .8, kind: 3, r: 0 });
    for (let i = 0; i < 5; i++) fx.push({ x: x + rnd(-.015, .015), y, vx: 0, vy: -rnd(.06, .12), life: 2.5, max: 2.5, kind: 0, r: rnd(3, 7) });
    for (const f of fish) {
      if (f.gold) continue;
      const dx = f.x - x, dy = (f.y - y) * asp, d = Math.hypot(dx, dy);
      if (d < .38) {
        const away = dx >= 0 ? 1 : -1, p = 1 - d / .38;
        f.vx = away * (.5 + p * .7); f.tvx = away * rnd(.06, .11);
        f.base = Math.min(.86, Math.max(.1, f.base + (dy >= 0 ? 1 : -1) * .06 * p)); f.fear = 1.5;
      }
    }
  }
  function feed(x, y) {
    for (let i = 0; i < 12; i++) flakes.push({ x: Math.min(.96, Math.max(.04, x + rnd(-.07, .07))), y: Math.min(.85, Math.max(.05, y - .02 + rnd(-.02, .02))), vy: rnd(.025, .05), life: 16, s: rnd(0, 6) });
    for (const f of fish) f.fear = 0;
    store.inc('akv-fed'); refresh(); lastFeed = performance.now();
    navigator.vibrate?.(15);
  }

  // dotyky jen do „vody“ – ne na odkazy, tlačítka, formuláře ani do otevřeného okna
  const IGNORE = 'a, button, input, textarea, select, label, summary, dialog, [contenteditable], .shots';
  let press = null, lastFeed = 0;
  addEventListener('pointerdown', e => {
    if (reduce || !e.isPrimary || e.button > 0 || e.target.closest(IGNORE)) return;
    const p = { x: e.clientX, y: e.clientY, id: e.pointerId, long: false };
    p.timer = setTimeout(() => { p.long = true; feed(p.x / W, p.y / H); }, 480);
    press = p;
  }, { passive: true });
  addEventListener('pointermove', e => {
    if (press && e.pointerId === press.id && Math.hypot(e.clientX - press.x, e.clientY - press.y) > 10) { clearTimeout(press.timer); press = null; }
  }, { passive: true });
  addEventListener('pointerup', e => {
    if (!press || e.pointerId !== press.id) return;
    clearTimeout(press.timer);
    if (!press.long && !getSelection()?.toString()) tap(press.x / W, press.y / H);
    press = null;
  });
  addEventListener('pointercancel', () => { if (press) clearTimeout(press.timer); press = null; });
  // podržení na mobilu nemá otevřít kontextové menu na pozadí
  addEventListener('contextmenu', e => { if (performance.now() - lastFeed < 1500 || press?.long) e.preventDefault(); });

  addEventListener('resize', () => { size(); if (!running) render(); }, { passive: true });
  document.addEventListener('visibilitychange', () => (document.hidden ? stop() : start()));
  size(); build(); refresh(); render(); start();
})();
