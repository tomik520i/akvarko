<?php
declare(strict_types=1);
require __DIR__ . '/_lib/bootstrap.php';
require __DIR__ . '/_lib/layout.php';

$v = akv_version_info();
akv_page_start('Stažení a návod k instalaci', 'stazeni');
?>
<h1>Stažení a instalace</h1>
<p class="lead">Jeden instalační soubor pro všechny telefony a tablety s Androidem 8 a novějším.</p>

<?php if ($v && !empty($v['apk'])): ?>
  <div class="card download-card" id="stahnout">
    <div style="display:flex;gap:18px;align-items:center;flex-wrap:wrap">
      <img src="/akvarko/assets/logo.svg" alt="" width="64" height="64" style="filter:drop-shadow(0 4px 10px #0006)">
      <div style="flex:1;min-width:200px">
        <h3 style="font-size:22px">Akvárko <?= h($v['versionName'] ?? '') ?></h3>
        <p>Vydáno <?= h($v['date'] ?? '') ?> · Android 8.0 a novější<?= !empty($v['sizeMb']) ? ' · ' . h((string)$v['sizeMb']) . ' MB' : '' ?></p>
      </div>
      <a class="btn big" href="<?= h($v['apk']) ?>" download>⬇ Stáhnout akvarko.apk</a>
    </div>
    <?php if (!empty($v['changelog']) && is_array($v['changelog'])): ?>
      <h3 style="margin-top:20px">Co je nového</h3>
      <ul style="margin:6px 0 0;color:#d3e6ec"><?php foreach ($v['changelog'] as $line): ?><li><?= h((string)$line) ?></li><?php endforeach; ?></ul>
    <?php endif; ?>
    <?php if (!empty($v['sha256'])): ?>
      <p class="muted" style="margin-top:14px;font-size:12px;word-break:break-all">Kontrolní součet SHA-256: <?= h($v['sha256']) ?></p>
    <?php endif; ?>
  </div>
<?php else: ?>
  <div class="note">Instalační soubor se právě připravuje. Zkus to prosím za chvíli.</div>
<?php endif; ?>

<h2>Půjde mi to?</h2>
<div class="facts">
  <div class="card"><b>Android 8+</b><span class="muted">vydaný 2017 a novější</span></div>
  <div class="card"><b>≈ 97 %</b><span class="muted">používaných Android zařízení</span></div>
  <div class="card"><b>Všechny procesory</b><span class="muted">ARM 64/32 bit i x86 v jednom souboru</span></div>
  <div class="card"><b>Bez Google služeb</b><span class="muted">funguje i na Huawei a Honor</span></div>
</div>

<div class="card table-wrap">
  <table class="compat">
    <thead><tr><th>Verze Androidu</th><th>Podpora</th><th>Co uvidíš</th></tr></thead>
    <tbody>
      <tr><td><b>13, 14, 15, 16</b><br><span class="muted">2022 a novější</span></td><td><span class="lvl ok">Plně</span></td><td>Vše včetně efektu tekutého skla (lom světla, rozmazání).</td></tr>
      <tr><td><b>12, 12L</b><br><span class="muted">2021</span></td><td><span class="lvl ok">Plně</span></td><td>Vše, sklo je rozmazané, ale bez lomu světla.</td></tr>
      <tr><td><b>8.0 – 11</b><br><span class="muted">2017 – 2020</span></td><td><span class="lvl ok">Plně</span></td><td>Všechny funkce, sklo je zjednodušené (matné). Připomínky fungují stejně.</td></tr>
      <tr><td><b>7.1 a starší</b></td><td><span class="lvl bad">Ne</span></td><td>Appku nepůjde nainstalovat (Android ohlásí chybu při analýze balíčku).</td></tr>
    </tbody>
  </table>
  <p class="muted" style="margin-top:12px;font-size:14px">
    Funguje na telefonech i tabletech (Samsung, Xiaomi/Redmi/POCO, Motorola, Google Pixel, OnePlus, Huawei, Honor, Oppo, Realme, Nokia…).
    Nefunguje na hodinkách (Wear OS) ani Android TV. Verzi Androidu zjistíš v <b>Nastavení → O telefonu</b>.
  </p>
</div>

<h2>Jak appku nainstalovat</h2>
<p class="muted">Appka zatím není v Obchodě Google Play, takže se instaluje ze souboru. Zabere to asi 2 minuty.</p>
<ol class="steps">
  <li><b>Stáhni soubor</b> tlačítkem výše – ideálně přímo v telefonu (Chrome).
      Prohlížeč se může zeptat, jestli soubor opravdu stáhnout – potvrď <b>Přesto stáhnout</b>.</li>
  <li><b>Otevři stažený soubor</b> <code>akvarko.apk</code> – z oznámení o stažení nebo ze složky <i>Stažené soubory</i>.</li>
  <li><b>Povol instalaci z tohoto zdroje.</b> Android napíše, že instalace z neznámých zdrojů je zakázaná.
      Klepni na <b>Nastavení</b> a zapni <b>Povolit z tohoto zdroje</b> (u Chromu nebo Správce souborů). Pak se vrať zpět.</li>
  <li><b>Klepni na Instalovat.</b> Pokud se objeví <b>Google Play Protect</b> s varováním, že aplikaci nezná,
      zvol <b>Další podrobnosti → Přesto nainstalovat</b>. Je to proto, že appka ještě není v Obchodě Play.</li>
  <li><b>Otevři Akvárko a povol notifikace</b> – bez nich ti nepřijdou připomínky krmení.</li>
  <li><b>Vypni optimalizaci baterie pro Akvárko</b> (appka tě na to v Nastavení upozorní). Hlavně u telefonů
      Xiaomi, Huawei, Honor, Oppo a Samsung – jinak systém může připomínky „uspat“.</li>
  <li><b>Hotovo!</b> Založ si akvárium, přidej ryby a nastav časy krmení.</li>
</ol>

<h2>Tipy pro konkrétní telefony</h2>
<div class="grid">
  <div class="card"><h3>Xiaomi · Redmi · POCO</h3><p>Nastavení → Aplikace → Akvárko → zapni <b>Autostart</b> a u <b>Spořiče baterie</b> zvol <b>Bez omezení</b>.</p></div>
  <div class="card"><h3>Samsung</h3><p>Nastavení → Péče o zařízení → Baterie → <b>Limity využití na pozadí</b> → Akvárko přidej mezi <b>Nikdy neuspávané aplikace</b>.</p></div>
  <div class="card"><h3>Huawei · Honor</h3><p>Nastavení → Baterie → Spuštění aplikací → Akvárko → <b>Spravovat ručně</b> a zapni všechny tři přepínače.</p></div>
</div>

<h2>Aktualizace</h2>
<p>Appka sama pozná, že je venku nová verze, a pošle ti upozornění. Novou verzi stačí nainstalovat „přes“ starou –
akvária i nastavení zůstanou zachovaná.</p>

<h2>Odinstalace</h2>
<p>Dlouze podrž ikonu Akvárka → <b>Odinstalovat</b>. Pokud chceš smazat i data na serveru (zprávy adminovi),
použij nejdřív v appce <b>Nastavení → Smazat účet</b>.</p>

<div class="note">Něco nejde? <a href="/akvarko/feedback">Napiš nám</a> a uveď model telefonu a verzi Androidu.</div>
<?php
akv_page_end();
