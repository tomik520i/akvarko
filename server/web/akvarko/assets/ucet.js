/* Přihlášení přes appku: stránka se každé 2,5 s zeptá, jestli už appka kód potvrdila. */
(() => {
  const card = document.querySelector('.login-card');
  if (!card) return;
  const en = document.body.dataset.lang === 'en';
  const expires = Number(card.dataset.expires) * 1000;
  const cd = card.querySelector('[data-countdown]');
  const waitText = card.querySelector('[data-wait-text]');
  card.querySelector('.nojs-check')?.setAttribute('hidden', '');
  let stopped = false;

  function tick() {
    const left = Math.max(0, Math.round((expires - Date.now()) / 1000));
    cd.textContent = `(${Math.floor(left / 60)}:${String(left % 60).padStart(2, '0')})`;
    if (left === 0 && !stopped) { stopped = true; location.reload(); }
  }
  tick();
  setInterval(tick, 1000);

  async function poll() {
    if (stopped) return;
    try {
      const body = new FormData();
      body.append('action', 'poll');
      const r = await fetch('/akvarko/ucet', { method: 'POST', body, credentials: 'same-origin' });
      const j = await r.json();
      if (j.state === 'ok') {
        stopped = true;
        card.classList.add('done');
        waitText.textContent = en ? 'Confirmed! Signing in…' : 'Potvrzeno! Přihlašuji…';
        location.href = card.dataset.after || '/akvarko/ucet';
        return;
      }
      if (j.state === 'expired') { stopped = true; location.reload(); return; }
    } catch (e) { /* síť – zkusíme znovu */ }
    setTimeout(poll, document.hidden ? 6000 : 2500);
  }
  setTimeout(poll, 2500);
})();
