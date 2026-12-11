<?php
declare(strict_types=1);
require __DIR__ . '/_lib/bootstrap.php';
require __DIR__ . '/_lib/layout.php';

$v = akv_version_info();
akv_page_start('Tvoje akvárium v telefonu', '', false);
?>
<section class="hero">
  <div>
    <span class="pill"><span class="dot"></span> Testovací verze · zdarma</span>
    <h1>Tvoje akvárium<br>v telefonu 🐟</h1>
    <p class="lead">Akvárko pohlídá krmení, poradí, jestli se k sobě ryby hodí, a ukáže ti tvoje akvárium naživo – i s rybami, které v něm plavou.</p>
    <div class="cta">
      <a class="btn big" href="/akvarko/stazeni">⬇ Stáhnout pro Android</a>
      <a class="btn secondary" href="/akvarko/druhy">Prohlédnout ryby</a>
    </div>
    <p class="muted" style="margin-top:14px;font-size:14px">
      Android 8 a novější · bez registrace · bez reklam<?php if ($v): ?> · verze <?= h($v['versionName'] ?? '') ?><?php endif; ?>
    </p>
  </div>
  <div class="phones" aria-hidden="true">
    <div class="phone"><img src="/akvarko/assets/shots/home.webp" alt="" width="432" height="962"></div>
    <div class="phone"><img src="/akvarko/assets/shots/detail.webp" alt="" width="432" height="962"></div>
  </div>
</section>

<h2>Celé pozadí je akvárium 🐠</h2>
<div class="card game">
  <ul class="tips">
    <li>👆 <b>Ťukni do vody</b> – rybky se leknou a uplavou.</li>
    <li>✋ <b>Podrž prst nebo myš</b> – nasypeš krmení a rybky připlavou.</li>
    <li>⭐ <b>Občas proplave zlatá rybka</b> – chytíš ji?</li>
  </ul>
  <div class="score" aria-live="polite">
    <div><b>⭐ <span data-golden>0</span></b><span>zlatých rybek</span></div>
    <div><b>🍤 <span data-fed-bg>0</span>×</b><span>nakrmeno</span></div>
  </div>
</div>
<p class="muted" style="font-size:14px;margin-top:-4px">Stejně to funguje i v appce – a tam v pozadí plavou přímo ryby z tvých akvárií.</p>

<h2>Co umí</h2>
<div class="grid">
  <div class="card lift"><span class="emoji">🏠</span><h3>Zrcadlo akvária</h3><p>Založ svoje akvária, objem, teplotu a ryby, které v nich plavou – i s počty kusů. Uvidíš je naživo.</p></div>
  <div class="card lift"><span class="emoji">⏰</span><h3>Připomínky krmení</h3><p>Notifikace s tlačítky <b>Nakrmeno</b> a <b>Odložit</b>. Když ji odmávneš, připomene se znovu. Výchozí čas 11:00.</p></div>
  <div class="card lift"><span class="emoji">🚦</span><h3>Kompatibilita</h3><p>Hlídá teplotu, pH, dravce a kořist, okusovače ploutví, hejna i objem. Ještě než rybu přidáš.</p></div>
  <div class="card lift"><span class="emoji">📚</span><h3>Databáze s fotkami</h3><p>56 nejčastěji chovaných ryb, krevetek a šneků s parametry a fotkou. <a href="/akvarko/druhy">Prohlédnout →</a></p></div>
  <div class="card lift"><span class="emoji">💬</span><h3>Napiš adminovi</h3><p>Nápad, chyba nebo dotaz? Napiš přímo z appky a odpověď ti přijde jako notifikace.</p></div>
  <div class="card lift"><span class="emoji">🔒</span><h3>Bez registrace</h3><p>Účet se vytvoří sám s náhodným jménem. Akvária zůstávají v telefonu. Bez reklam a sledování.</p></div>
</div>

<h2>Jak to vypadá</h2>
<div class="shots" tabindex="0" aria-label="Snímky obrazovky aplikace">
  <?php foreach ([
      'home' => 'Přehled akvárií',
      'detail' => 'Živé akvárium a krmení',
      'compat' => 'Kontrola kompatibility',
      'species' => 'Databáze ryb',
      'species-detail' => 'Detail druhu',
      'settings' => 'Nastavení připomínek',
      'dark' => 'Tmavý režim',
  ] as $file => $label): ?>
    <figure>
      <div class="phone"><img src="/akvarko/assets/shots/<?= h($file) ?>.webp" alt="<?= h($label) ?>" width="432" height="962" loading="lazy"></div>
      <figcaption><?= h($label) ?></figcaption>
    </figure>
  <?php endforeach; ?>
</div>

<div class="card support-card" style="margin-top:34px;display:flex;flex-wrap:wrap;gap:18px;align-items:center;justify-content:space-between">
  <div>
    <h3>❤️ Líbí se ti Akvárko?</h3>
    <p>Appka je zdarma, bez reklam a bez sledování. Pokud ti dělá radost, můžeš projekt podpořit libovolnou částkou –
    pomůže to s provozem serveru a dalším vývojem. Zdrojový kód je na <a href="<?= h(AKV_GITHUB_URL) ?>" target="_blank" rel="noopener">GitHubu</a>.</p>
  </div>
  <a class="btn support" href="<?= h(AKV_SUPPORT_URL) ?>" target="_blank" rel="noopener">❤️ Podpořit projekt</a>
</div>

<div class="card" style="display:flex;flex-wrap:wrap;gap:18px;align-items:center;justify-content:space-between">
  <div>
    <h3>Testovací verze</h3>
    <p>Appka zatím není na Google Play – stáhneš ji jako soubor přímo odsud. Instalace zabere asi 2 minuty.
    Narazíš-li na chybu, <a href="/akvarko/feedback">napiš nám</a> nebo použij v appce sekci <b>Zprávy</b>.</p>
  </div>
  <a class="btn" href="/akvarko/stazeni">Stažení a návod →</a>
</div>
<?php
akv_page_end();
