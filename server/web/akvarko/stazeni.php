<?php
declare(strict_types=1);
require __DIR__ . '/_lib/bootstrap.php';
require __DIR__ . '/_lib/layout.php';

$v = akv_version_info();
$changelog = akv_lang() === 'en' && !empty($v['changelogEn']) ? $v['changelogEn'] : ($v['changelog'] ?? []);
akv_page_start(t('Stažení a návod k instalaci', 'Download and installation guide'), 'stazeni');
?>
<h1><?= t('Stažení a instalace', 'Download & install') ?></h1>
<p class="lead"><?= t(
    'Jeden instalační soubor pro všechny telefony a tablety s Androidem 8 a novějším.',
    'One installation file for all phones and tablets running Android 8 or newer.'
) ?></p>
<p class="android-note"><?= fa('apple', 'brands') ?> <?= t(
    'Akvárko je jen pro Android. Verzi pro iPhone a iPad (iOS) bohužel zatím nezvládáme.',
    'Aquarko is Android-only. Sadly we can’t make an iPhone/iPad (iOS) version yet.'
) ?></p>

<?php if ($v && !empty($v['apk'])): ?>
  <div class="card download-card" id="stahnout">
    <div style="display:flex;gap:18px;align-items:center;flex-wrap:wrap">
      <img src="/akvarko/assets/logo.svg" alt="" width="64" height="64" style="filter:drop-shadow(0 4px 10px #0006)">
      <div style="flex:1;min-width:200px">
        <h3 style="font-size:22px"><?= h(t('Akvárko', 'Aquarko')) ?> <?= h($v['versionName'] ?? '') ?></h3>
        <p><?= t('Vydáno', 'Released') ?> <?= h($v['date'] ?? '') ?> · Android 8.0+<?= !empty($v['sizeMb']) ? ' · ' . h(akv_num((float)$v['sizeMb'])) . ' MB' : '' ?></p>
      </div>
      <a class="btn big" href="<?= h($v['apk']) ?>" download><?= fa('download') ?> <?= t('Stáhnout akvarko.apk', 'Download akvarko.apk') ?></a>
    </div>
    <?php if (!empty($changelog) && is_array($changelog)): ?>
      <h3 style="margin-top:20px"><?= t('Co je nového', 'What’s new') ?></h3>
      <ul style="margin:6px 0 0;color:#d3e6ec"><?php foreach ($changelog as $line): ?><li><?= h((string)$line) ?></li><?php endforeach; ?></ul>
    <?php endif; ?>
    <?php if (!empty($v['sha256'])): ?>
      <p class="muted" style="margin-top:14px;font-size:12px;word-break:break-all"><?= t('Kontrolní součet', 'Checksum') ?> SHA-256: <?= h($v['sha256']) ?></p>
    <?php endif; ?>
  </div>
<?php else: ?>
  <div class="note"><?= t('Instalační soubor se právě připravuje. Zkus to prosím za chvíli.', 'The installation file is being prepared. Please try again in a moment.') ?></div>
<?php endif; ?>

<h2><?= t('Půjde mi to?', 'Will it work on my phone?') ?></h2>
<div class="facts">
  <div class="card"><b>Android 8+</b><span class="muted"><?= t('vydaný 2017 a novější', 'released 2017 or later') ?></span></div>
  <div class="card"><b>≈ 97 %</b><span class="muted"><?= t('používaných Android zařízení', 'of Android devices in use') ?></span></div>
  <div class="card"><b><?= t('Všechny procesory', 'All processors') ?></b><span class="muted"><?= t('ARM 64/32 bit i x86 v jednom souboru', 'ARM 64/32-bit and x86 in one file') ?></span></div>
  <div class="card"><b><?= t('Bez Google služeb', 'No Google services needed') ?></b><span class="muted"><?= t('funguje i na Huawei a Honor', 'works on Huawei and Honor too') ?></span></div>
</div>

<div class="card table-wrap">
  <table class="compat">
    <thead><tr><th><?= t('Verze Androidu', 'Android version') ?></th><th><?= t('Podpora', 'Support') ?></th><th><?= t('Co uvidíš', 'What you get') ?></th></tr></thead>
    <tbody>
      <tr><td><b>13, 14, 15, 16</b><br><span class="muted"><?= t('2022 a novější', '2022 and newer') ?></span></td><td><span class="lvl ok"><?= t('Plně', 'Full') ?></span></td><td><?= t('Vše včetně efektu tekutého skla (lom světla, rozmazání).', 'Everything, including the liquid glass effect (refraction, blur).') ?></td></tr>
      <tr><td><b>12, 12L</b><br><span class="muted">2021</span></td><td><span class="lvl ok"><?= t('Plně', 'Full') ?></span></td><td><?= t('Vše, sklo je rozmazané, ale bez lomu světla.', 'Everything; the glass is blurred but without refraction.') ?></td></tr>
      <tr><td><b>8.0 – 11</b><br><span class="muted">2017 – 2020</span></td><td><span class="lvl ok"><?= t('Plně', 'Full') ?></span></td><td><?= t('Všechny funkce, sklo je zjednodušené (matné). Připomínky fungují stejně.', 'All features; the glass is simplified (frosted). Reminders work the same.') ?></td></tr>
      <tr><td><b><?= t('7.1 a starší', '7.1 and older') ?></b></td><td><span class="lvl bad"><?= t('Ne', 'No') ?></span></td><td><?= t('Appku nepůjde nainstalovat (Android ohlásí chybu při analýze balíčku).', 'The app can’t be installed (Android reports a package parsing error).') ?></td></tr>
      <tr><td><b>iPhone / iPad</b><br><span class="muted">iOS</span></td><td><span class="lvl bad"><?= t('Ne', 'No') ?></span></td><td><?= t('Pro iOS verzi nemáme – Akvárko je jen pro Android.', 'There is no iOS version – Aquarko is Android-only.') ?></td></tr>
    </tbody>
  </table>
  <p class="muted" style="margin-top:12px;font-size:14px"><?= t(
      'Funguje na telefonech i tabletech (Samsung, Xiaomi/Redmi/POCO, Motorola, Google Pixel, OnePlus, Huawei, Honor, Oppo, Realme, Nokia…). Nefunguje na hodinkách (Wear OS) ani Android TV. Verzi Androidu zjistíš v <b>Nastavení → O telefonu</b>.',
      'Works on phones and tablets (Samsung, Xiaomi/Redmi/POCO, Motorola, Google Pixel, OnePlus, Huawei, Honor, Oppo, Realme, Nokia…). Not on watches (Wear OS) or Android TV. You’ll find your Android version in <b>Settings → About phone</b>.'
  ) ?></p>
</div>

<h2><?= t('Jak appku nainstalovat', 'How to install the app') ?></h2>
<p class="muted"><?= t(
    'Appka zatím není v Obchodě Google Play, takže se instaluje ze souboru. Zabere to asi 2 minuty.',
    'The app is not on Google Play yet, so you install it from a file. It takes about 2 minutes.'
) ?></p>
<ol class="steps">
  <li><?= t(
      '<b>Stáhni soubor</b> tlačítkem výše – ideálně přímo v telefonu (Chrome). Prohlížeč se může zeptat, jestli soubor opravdu stáhnout – potvrď <b>Přesto stáhnout</b>.',
      '<b>Download the file</b> with the button above – ideally right on your phone (Chrome). The browser may ask whether to really download it – confirm <b>Download anyway</b>.'
  ) ?></li>
  <li><?= t(
      '<b>Otevři stažený soubor</b> <code>akvarko.apk</code> – z oznámení o stažení nebo ze složky <i>Stažené soubory</i>.',
      '<b>Open the downloaded file</b> <code>akvarko.apk</code> – from the download notification or from the <i>Downloads</i> folder.'
  ) ?></li>
  <li><?= t(
      '<b>Povol instalaci z tohoto zdroje.</b> Android napíše, že instalace z neznámých zdrojů je zakázaná. Klepni na <b>Nastavení</b> a zapni <b>Povolit z tohoto zdroje</b> (u Chromu nebo Správce souborů). Pak se vrať zpět.',
      '<b>Allow installs from this source.</b> Android will say installing from unknown sources is blocked. Tap <b>Settings</b> and turn on <b>Allow from this source</b> (for Chrome or your file manager). Then go back.'
  ) ?></li>
  <li><?= t(
      '<b>Klepni na Instalovat.</b> Pokud se objeví <b>Google Play Protect</b> s varováním, že aplikaci nezná, zvol <b>Další podrobnosti → Přesto nainstalovat</b>. Je to proto, že appka ještě není v Obchodě Play.',
      '<b>Tap Install.</b> If <b>Google Play Protect</b> warns that it doesn’t know the app, choose <b>More details → Install anyway</b>. That’s only because the app isn’t on the Play Store yet.'
  ) ?></li>
  <li><?= t(
      '<b>Otevři Akvárko a povol notifikace</b> – bez nich ti nepřijdou připomínky krmení.',
      '<b>Open Aquarko and allow notifications</b> – without them you won’t get feeding reminders.'
  ) ?></li>
  <li><?= t(
      '<b>Vypni optimalizaci baterie pro Akvárko</b> (appka tě na to v Nastavení upozorní). Hlavně u telefonů Xiaomi, Huawei, Honor, Oppo a Samsung – jinak systém může připomínky „uspat“.',
      '<b>Turn off battery optimisation for Aquarko</b> (the app will remind you in Settings). Especially on Xiaomi, Huawei, Honor, Oppo and Samsung phones – otherwise the system may put reminders to sleep.'
  ) ?></li>
  <li><?= t(
      '<b>Hotovo!</b> Založ si akvárium, přidej ryby a nastav časy krmení.',
      '<b>Done!</b> Create an aquarium, add your fish and set feeding times.'
  ) ?></li>
</ol>

<h2><?= t('Tipy pro konkrétní telefony', 'Tips for specific phones') ?></h2>
<div class="grid">
  <div class="card"><h3>Xiaomi · Redmi · POCO</h3><p><?= t(
      'Nastavení → Aplikace → Akvárko → zapni <b>Autostart</b> a u <b>Spořiče baterie</b> zvol <b>Bez omezení</b>.',
      'Settings → Apps → Aquarko → turn on <b>Autostart</b> and set <b>Battery saver</b> to <b>No restrictions</b>.'
  ) ?></p></div>
  <div class="card"><h3>Samsung</h3><p><?= t(
      'Nastavení → Péče o zařízení → Baterie → <b>Limity využití na pozadí</b> → Akvárko přidej mezi <b>Nikdy neuspávané aplikace</b>.',
      'Settings → Device care → Battery → <b>Background usage limits</b> → add Aquarko to <b>Never sleeping apps</b>.'
  ) ?></p></div>
  <div class="card"><h3>Huawei · Honor</h3><p><?= t(
      'Nastavení → Baterie → Spuštění aplikací → Akvárko → <b>Spravovat ručně</b> a zapni všechny tři přepínače.',
      'Settings → Battery → App launch → Aquarko → <b>Manage manually</b> and turn on all three switches.'
  ) ?></p></div>
</div>

<h2><?= t('Aktualizace', 'Updates') ?></h2>
<p><?= t(
    'Appka při spuštění sama zkontroluje, jestli je venku nová verze, ukáže novinky a nabídne stažení. Novou verzi stačí nainstalovat „přes“ starou – akvária i nastavení zůstanou zachovaná.',
    'On start the app checks for a new version by itself, shows what’s new and offers the download. Just install the new version over the old one – your aquariums and settings stay.'
) ?></p>

<h2><?= t('Odinstalace', 'Uninstalling') ?></h2>
<p><?= t(
    'Dlouze podrž ikonu Akvárka → <b>Odinstalovat</b>. Pokud chceš smazat i data na serveru (zprávy, nápady, sdílená akvária), použij nejdřív v appce <b>Nastavení → Smazat účet</b>.',
    'Long-press the Aquarko icon → <b>Uninstall</b>. To delete your data on the server too (messages, ideas, shared aquariums), first use <b>Settings → Delete account</b> in the app.'
) ?></p>

<div class="note"><?= t(
    'Něco nejde? <a href="/akvarko/feedback">Napiš nám</a> a uveď model telefonu a verzi Androidu.',
    'Something doesn’t work? <a href="/akvarko/feedback">Write to us</a> and include your phone model and Android version.'
) ?></div>
<?php
akv_page_end();
