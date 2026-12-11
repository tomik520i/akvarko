/* Drobnosti pro celý web: informační lišta o (jen nezbytných) cookies.
 * Zavření se pamatuje v localStorage – žádná další cookie. */
(() => {
  const bar = document.getElementById('cookie-bar');
  if (!bar) return;
  let seen = false;
  try { seen = localStorage.getItem('akv-cookies-ok') === '1'; } catch { /* soukromý režim */ }
  if (seen) return;
  bar.hidden = false;
  bar.querySelector('[data-cookie-ok]')?.addEventListener('click', () => {
    try { localStorage.setItem('akv-cookies-ok', '1'); } catch { /* nevadí */ }
    bar.classList.add('bye');
    setTimeout(() => { bar.hidden = true; }, 260);
  });
})();
