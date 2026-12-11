/* Liquid Glass Canvas 0.1.0 (MIT, viz vendor/): jeden GPU průchod přes statickou podmořskou scénu.
 * Čočky jen pod skleněnými panely, žádná nekonečná smyčka – kreslí se jen při scrollu/změně velikosti.
 * Respektuje omezení pohybu, průhlednosti i vysoký kontrast; bez WebGL zůstane CSS matné sklo. */
const SELECTOR = '.card, .glass, ol.steps > li, .top';
const preferences = ['(prefers-reduced-motion: reduce)', '(prefers-reduced-transparency: reduce)', '(prefers-contrast: more)'].map(q => matchMedia(q));
let cleanup = null;
let generation = 0;

async function configure() {
  const version = ++generation;
  cleanup?.(); cleanup = null;
  const panels = () => [...document.querySelectorAll(SELECTOR)].filter(p => p.offsetParent !== null || p.classList.contains('top'));
  if (!document.querySelector(SELECTOR) || preferences.some(q => q.matches)) return;
  let canvas, pass, gl, texture, image, source, ctx, observer, mutation;
  let frame = 0, resize = true, measure = true, boxes = [], stopped = false, stableW = 0, stableH = 0;

  function stop() {
    stopped = true; cancelAnimationFrame(frame); observer?.disconnect(); mutation?.disconnect();
    removeEventListener('scroll', schedule); removeEventListener('resize', onResize);
    document.removeEventListener('visibilitychange', schedule);
    canvas?.remove(); document.documentElement.classList.remove('webgl-glass');
    if (gl && !gl.isContextLost()) { pass?.destroy(); if (texture) gl.deleteTexture(texture); }
  }
  // plátno má výšku 100lvh – zasouvací lišta prohlížeče na telefonu texturu nepřepočítává
  function onResize() { if ((canvas.clientWidth || innerWidth) !== stableW || (canvas.clientHeight || innerHeight) !== stableH) resize = true; measure = true; schedule(); }
  function schedule() { if (!stopped && !frame && !document.hidden) frame = requestAnimationFrame(draw); }
  function remeasure() { measure = true; schedule(); }

  function draw() {
    frame = 0;
    if (stopped) return;
    try {
      const w = canvas.clientWidth || innerWidth;
      if (resize) {
        resize = false;
        stableW = w; stableH = canvas.clientHeight || innerHeight;
        const h = stableH;
        canvas.width = source.width = w; canvas.height = source.height = h;
        // stejné umístění jako CSS pozadí: center top / cover
        const scale = Math.max(w / 1600, h / 1100);
        ctx.filter = 'blur(0.5px)';
        ctx.drawImage(image, (w - 1600 * scale) / 2, 0, 1600 * scale, 1100 * scale);
        ctx.filter = 'none';
        const shade = ctx.createLinearGradient(0, 0, 0, h);
        shade.addColorStop(0, '#02101a33'); shade.addColorStop(1, '#02101a8c');
        ctx.fillStyle = shade; ctx.fillRect(0, 0, w, h);
        gl.bindTexture(gl.TEXTURE_2D, texture); gl.pixelStorei(gl.UNPACK_FLIP_Y_WEBGL, true);
        gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, source);
        measure = true;
      }
      const h = stableH;
      if (measure) {
        measure = false;
        boxes = panels().map(panel => {
          const r = panel.getBoundingClientRect();
          const fixed = panel.classList.contains('top');
          return { x: r.left + scrollX, y: r.top + scrollY, width: r.width, height: r.height, el: fixed ? panel : null,
            radius: Math.min(parseFloat(getComputedStyle(panel).borderTopLeftRadius) || 28, r.height / 2, r.width / 2) };
        });
      }
      const lenses = boxes
        .map(r => {
          // lepící hlavička se posouvá jinak než stránka – měřit pokaždé
          if (r.el) { const b = r.el.getBoundingClientRect(); return { ...r, x: b.left, y: b.top }; }
          return { ...r, x: r.x - scrollX, y: r.y - scrollY };
        })
        .filter(r => r.y < h && r.y + r.height > 0 && r.width > 0)
        .map(({ el, ...r }) => ({ ...r, depth: 34, feather: r.radius, curve: 1.8, chroma: 0.7, tint: [.04, .2, .26, .03], glint: .14 }));
      gl.clearColor(0, 0, 0, 0); gl.clear(gl.COLOR_BUFFER_BIT);
      pass.render({ sourceTexture: texture, resolution: [w, h], lenses });
      document.documentElement.classList.add('webgl-glass');
    } catch { stop(); }
  }

  try {
    const library = await import('./vendor/liquid-glass-canvas-0.1.0.js');
    image = new Image(); image.src = new URL('ocean-scene.svg', import.meta.url).href;
    await image.decode(); if (version !== generation) return;
    canvas = document.createElement('canvas'); canvas.className = 'glass-renderer'; canvas.setAttribute('aria-hidden', 'true');
    gl = canvas.getContext('webgl', { alpha: true, depth: false, stencil: false, antialias: false, premultipliedAlpha: true });
    if (!gl) return;
    pass = library.createLiquidGlassPass(gl); texture = gl.createTexture();
    gl.bindTexture(gl.TEXTURE_2D, texture);
    for (const axis of [gl.TEXTURE_WRAP_S, gl.TEXTURE_WRAP_T]) gl.texParameteri(gl.TEXTURE_2D, axis, gl.CLAMP_TO_EDGE);
    for (const filter of [gl.TEXTURE_MIN_FILTER, gl.TEXTURE_MAG_FILTER]) gl.texParameteri(gl.TEXTURE_2D, filter, gl.LINEAR);
    source = document.createElement('canvas'); ctx = source.getContext('2d');
    document.body.append(canvas); canvas.addEventListener('webglcontextlost', stop, { once: true });
    observer = new ResizeObserver(remeasure);
    panels().forEach(panel => observer.observe(panel)); observer.observe(document.body);
    // filtrování databáze ryb skrývá/ukazuje karty → přeměřit
    mutation = new MutationObserver(remeasure);
    mutation.observe(document.body, { subtree: true, attributes: true, attributeFilter: ['hidden', 'open', 'class'] });
    addEventListener('scroll', schedule, { passive: true }); addEventListener('resize', onResize, { passive: true });
    document.addEventListener('visibilitychange', schedule);
    // karty s hover efektem se hýbou → po animaci přeměřit
    document.addEventListener('transitionend', remeasure, { passive: true });
    cleanup = stop; schedule();
  } catch { stop(); }
}
preferences.forEach(q => q.addEventListener('change', configure));
configure();
