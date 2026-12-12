<?php
declare(strict_types=1);
require __DIR__ . '/_lib/bootstrap.php';
require __DIR__ . '/_lib/layout.php';

$v = akv_version_info();
$speciesCount = count(akv_web_species()) ?: 57;
akv_page_start(t('Tvoje akvárium v telefonu', 'Your aquarium in your phone'), '', false);
?>
<section class="hero">
  <div>
    <span class="pill"><span class="dot"></span> <?= t('Testovací verze · zdarma', 'Beta · free') ?></span>
    <?php if (akv_lang() === 'en'): ?>
    <img class="hero-wordmark" src="/akvarko/assets/logo-aquarko.svg" alt="Aquarko" width="292" height="76">
    <?php endif; ?>
    <h1><?= t('Tvoje akvárium<br>v telefonu', 'Your aquarium<br>in your phone') ?></h1>
    <?php if (akv_lang() !== 'en'): ?><p class="world-name"><?= fa('earth-europe') ?> <?= t('Ve světě jako', 'Worldwide:') ?> <b class="wordmark">Aquarko</b></p><?php endif; ?>
    <p class="lead"><?= t(
        'Akvárko pohlídá krmení, poradí, jestli se k sobě ryby hodí, a ukáže ti tvoje akvárium naživo – i s rybami, které v něm plavou.',
        'Aquarko keeps track of feeding, tells you whether your fish get along and shows your aquarium live – with the very fish that swim in it.'
    ) ?></p>
    <div class="cta">
      <a class="btn big" href="/akvarko/stazeni"><?= fa('android', 'brands') ?> <?= t('Stáhnout pro Android', 'Download for Android') ?></a>
      <a class="btn secondary" href="/akvarko/druhy"><?= fa('fish') ?> <?= t('Prohlédnout ryby', 'Browse fish') ?></a>
    </div>
    <p class="muted" style="margin-top:14px;font-size:14px">
      <?= t('Android 8 a novější · registrace volitelná · bez reklam', 'Android 8 and newer · sign-up optional · no ads') ?><?php if ($v): ?> · <?= t('verze', 'version') ?> <?= h($v['versionName'] ?? '') ?><?php endif; ?>
    </p>
    <p class="android-note"><?= fa('apple', 'brands') ?> <?= t('Jen pro Android – na iPhone bohužel verzi nemáme.', 'Android only – sorry, there is no iPhone version.') ?></p>
  </div>
  <div class="phones" aria-hidden="true">
    <div class="phone"><img src="/akvarko/assets/shots/home.webp" alt="" width="432" height="962"></div>
    <div class="phone"><img src="/akvarko/assets/shots/detail.webp" alt="" width="432" height="962"></div>
  </div>
</section>

<h2><?= fa('water') ?><?= t('Celé pozadí je akvárium', 'The whole background is an aquarium') ?></h2>
<div class="card game">
  <ul class="tips">
    <li><?= fa('hand-pointer') ?> <?= t('<b>Ťukni do vody</b> – rybky se leknou a uplavou.', '<b>Tap the water</b> – the fish get startled and swim away.') ?></li>
    <li><?= fa('hand') ?> <?= t('<b>Podrž prst nebo myš</b> – nasypeš krmení a rybky připlavou.', '<b>Hold your finger or mouse</b> – food sprinkles in and the fish come over.') ?></li>
    <li><?= fa('star') ?> <?= t('<b>Občas proplave zlatá rybka</b> – chytíš ji?', '<b>Now and then a golden fish swims by</b> – can you catch it?') ?></li>
    <li><?= fa('gamepad') ?> <?= t('<b>Herní režim „jen pozadí“</b> – v appce schováš ovládání a jen si s rybkami hraješ.', '<b>“Background only” play mode</b> – in the app, hide the controls and just play with the fish.') ?></li>
  </ul>
  <div class="score" aria-live="polite">
    <div><b><?= fa('star') ?> <span data-golden>0</span></b><span><?= t('zlatých rybek', 'golden fish') ?></span></div>
    <div><b><?= fa('shrimp') ?> <span data-fed-bg>0</span>×</b><span><?= t('nakrmeno', 'fed') ?></span></div>
  </div>
</div>
<p class="muted" style="font-size:14px;margin-top:-4px"><?= t(
    'Stejně to funguje i v appce – a tam v pozadí plavou přímo ryby z tvých akvárií.',
    'It works the same in the app – where the fish from your own aquariums swim in the background.'
) ?></p>

<h2><?= t('Co umí', 'Features') ?></h2>
<div class="grid">
  <div class="card lift"><span class="ico"><?= fa('house') ?></span><h3><?= t('Zrcadlo akvária', 'Aquarium mirror') ?></h3><p><?= t(
      'Založ svoje akvária, objem, teplotu a ryby, které v nich plavou – i s počty kusů. Uvidíš je naživo.',
      'Add your aquariums with volume, temperature and the fish living in them – including counts. You’ll see them live.'
  ) ?></p></div>
  <div class="card lift"><span class="ico"><?= fa('bell') ?></span><h3><?= t('Připomínky krmení', 'Feeding reminders') ?></h3><p><?= t(
      'Notifikace s tlačítky <b>Nakrmeno</b> a <b>Odložit</b>. Když ji odmávneš, připomene se znovu. Výchozí čas 11:00.',
      'Notifications with <b>Fed</b> and <b>Snooze</b> buttons. Swipe one away and it comes back later. Default time 11:00.'
  ) ?></p></div>
  <div class="card lift"><span class="ico"><?= fa('house-chimney-user') ?></span><h3><?= t('Rodinný režim', 'Family mode') ?></h3><p><?= t(
      'Sdílej akvárium s domácností jednorázovým pozvánkovým kódem. Když někdo nakrmí, zapíše se to všem, ostatním zmizí připomínka a přijde jim „Petr nakrmil Obývák“. Osádka i časy krmení se synchronizují. Pro ověřené účty.',
      'Share an aquarium with your household via a one-time invite code. When anyone feeds, it is recorded for everyone, the others’ reminder disappears and they get “Petr fed Living room”. Stock and feeding times sync. For verified accounts.'
  ) ?></p></div>
  <div class="card lift"><span class="ico"><?= fa('scale-balanced') ?></span><h3><?= t('Kompatibilita', 'Compatibility') ?></h3><p><?= t(
      'Hlídá teplotu, pH, dravce a kořist, okusovače ploutví, hejna i objem. Ještě než rybu přidáš.',
      'Checks temperature, pH, predators and prey, fin nippers, schooling and tank size – before you add a fish.'
  ) ?></p></div>
  <div class="card lift"><span class="ico"><?= fa('diagram-project') ?></span><h3><?= t('Komunitní mapa', 'Community map') ?></h3><p><?= t(
      'Mapa kompatibility druhů plus anonymní zkušenosti komunity – kolik lidí chová podobnou kombinaci a jak se jim ryby snáší. V appce i na webu. <a href="/akvarko/mapa">Otevřít mapu →</a>',
      'A compatibility map of species plus anonymous community experience – how many people keep a similar mix and how well their fish get along. In the app and on the web. <a href="/akvarko/mapa">Open the map →</a>'
  ) ?></p></div>
  <div class="card lift"><span class="ico"><?= fa('book-open') ?></span><h3><?= t('Databáze s fotkami', 'Species with photos') ?></h3><p><?= t(
      $speciesCount . ' nejčastěji chovaných ryb, krevetek, šneků a axolotl – s parametry a fotkou. <a href="/akvarko/druhy">Prohlédnout →</a>',
      $speciesCount . ' popular fish, shrimp, snails and the axolotl – with parameters and a photo. <a href="/akvarko/druhy">Browse →</a>'
  ) ?></p></div>
  <div class="card lift"><span class="ico"><?= fa('book-medical') ?></span><h3><?= t('Komunitní knihovna ryb', 'Community fish library') ?></h3><p><?= t(
      'Chybí ti druh? Přidej ho se všemi parametry a zdroji, ze kterých jsi vycházel. Ostatní hodnotí důvěryhodnost (1–5 hvězd), píšou poznámky chovatelů a navrhují opravy, které schvaluje admin.',
      'Missing a species? Add it with all parameters and the sources you used. Others rate how credible the data is (1–5 stars), write keeper notes and suggest corrections that an admin approves.'
  ) ?></p></div>
  <div class="card lift"><span class="ico"><?= fa('lightbulb') ?></span><h3><?= t('Nápady komunity', 'Community ideas') ?></h3><p><?= t(
      'Co appce chybí? Přidej nápad, lajkuj a komentuj – co má nejvíc hlasů, přijde na řadu dřív. <a href="/akvarko/napady">Nápady →</a>',
      'Missing something? Post an idea, like and comment – the most liked ones get built first. <a href="/akvarko/napady">Ideas →</a>'
  ) ?></p></div>
  <div class="card lift"><span class="ico"><?= fa('language') ?></span><h3><?= t('Česky i anglicky', 'Czech and English') ?></h3><p><?= t(
      'České a anglické příspěvky se ve výchozím stavu nemíchají. Filtr najdeš v Nastavení (appka) a přímo na stránce (web).',
      'Czech and English posts don’t mix by default. Find the filter in Settings (app) or right on the page (web).'
  ) ?></p></div>
  <div class="card lift"><span class="ico"><?= fa('envelope-circle-check') ?></span><h3><?= t('Účet s e-mailem', 'Account with e-mail') ?></h3><p><?= t(
      'Volitelný e-mail a heslo, ověření e-mailu a obnova hesla. Psát do komunity mohou jen ověřené účty, číst smí každý. E-maily zatím chodí z adresy shop@opicebot.cz.',
      'Optional e-mail and password, e-mail verification and password reset. Only verified accounts can write in the community; reading is public. E-mails currently come from shop@opicebot.cz.'
  ) ?></p></div>
  <div class="card lift"><span class="ico"><?= fa('right-to-bracket') ?></span><h3><?= t('Na jiném telefonu i na webu', 'On another phone and on the web') ?></h3><p><?= t(
      'Přihlas se e-mailem a heslem nebo kódem z appky – účet, nápady i příspěvky máš i na druhém telefonu a na počítači. <a href="/akvarko/ucet">Přihlásit →</a>',
      'Sign in with e-mail and password or a code from the app – your account, ideas and contributions follow you to another phone and your computer. <a href="/akvarko/ucet">Sign in →</a>'
  ) ?></p></div>
  <div class="card lift"><span class="ico"><?= fa('shield-halved') ?></span><h3><?= t('Registrace jen když chceš', 'Sign-up only if you want') ?></h3><p><?= t(
      'Appka funguje hned, s náhodným jménem a bez e-mailu, reklam a sledování. E-mail si přidáš, až budeš chtít přispívat nebo sdílet akvárium.',
      'The app works right away, with a random name and no e-mail, ads or tracking. Add an e-mail when you want to contribute or share an aquarium.'
  ) ?></p></div>
</div>

<div class="card pg-cta-home">
  <h3><?= fa('flask') ?> <?= t('Zkus si sestavit akvárko – bez instalace', 'Try building a tank – no install needed') ?></h3>
  <p><?= t(
      'Zkušební akvárko najdeš v appce i na webu. Poskládej si osádku a hned uvidíš, jestli se ryby k sobě hodí.',
      'The playground is in the app and on the web. Put a stock together and see right away whether the fish suit each other.'
  ) ?></p>
  <p style="margin-top:12px"><a class="btn" href="/akvarko/playground"><?= fa('flask') ?> <?= t('Otevřít zkušební akvárko', 'Open the playground') ?></a> <a class="btn secondary" href="/akvarko/zaciname"><?= fa('seedling') ?> <?= t('Začínáme s akváriem', 'Getting started') ?></a></p>
</div>

<h2><?= t('Jak to vypadá', 'Screenshots') ?></h2>
<div class="shots" tabindex="0" aria-label="<?= h(t('Snímky obrazovky aplikace', 'App screenshots')) ?>">
  <?php foreach ([
      'home' => t('Přehled akvárií', 'Your aquariums'),
      'detail' => t('Živé akvárium a krmení', 'Live aquarium and feeding'),
      'compat' => t('Kontrola kompatibility', 'Compatibility check'),
      'species' => t('Databáze ryb', 'Species database'),
      'species-detail' => t('Detail druhu', 'Species detail'),
      'settings' => t('Nastavení připomínek', 'Reminder settings'),
      'dark' => t('Tmavý režim', 'Dark mode'),
  ] as $file => $label): ?>
    <figure>
      <div class="phone"><img src="/akvarko/assets/shots/<?= h($file) ?>.webp" alt="<?= h($label) ?>" width="432" height="962" loading="lazy"></div>
      <figcaption><?= h($label) ?></figcaption>
    </figure>
  <?php endforeach; ?>
</div>
<?php if (akv_lang() === 'en'): ?>
<p class="muted" style="font-size:14px">The screenshots show the Czech version – on an English phone the app switches to English automatically (or change it in Settings).</p>
<?php endif; ?>

<div class="card support-card" style="margin-top:34px;display:flex;flex-wrap:wrap;gap:18px;align-items:center;justify-content:space-between">
  <div>
    <h3><?= fa('heart') ?> <?= t('Líbí se ti Akvárko?', 'Do you like Aquarko?') ?></h3>
    <p><?= t(
        'Appka je zdarma, bez reklam a bez sledování. Pokud ti dělá radost, můžeš projekt podpořit libovolnou částkou – pomůže to s provozem serveru a dalším vývojem. Zdrojový kód je na <a href="' . h(AKV_GITHUB_URL) . '" target="_blank" rel="noopener">GitHubu</a>.',
        'The app is free, with no ads and no tracking. If it makes you happy, you can support the project with any amount – it helps pay for the server and further development. The source code is on <a href="' . h(AKV_GITHUB_URL) . '" target="_blank" rel="noopener">GitHub</a>.'
    ) ?></p>
  </div>
  <a class="btn support" href="<?= h(AKV_SUPPORT_URL) ?>" target="_blank" rel="noopener"><?= fa('heart') ?> <?= t('Podpořit projekt', 'Support the project') ?></a>
</div>

<div class="card" style="display:flex;flex-wrap:wrap;gap:18px;align-items:center;justify-content:space-between">
  <div>
    <h3><?= t('Testovací verze', 'Beta version') ?></h3>
    <p><?= t(
        'Appka zatím není na Google Play – stáhneš ji jako soubor přímo odsud. Instalace zabere asi 2 minuty. Narazíš-li na chybu, <a href="/akvarko/feedback">napiš nám</a> nebo použij v appce záložku <b>Komunita</b>.',
        'The app is not on Google Play yet – you download the file right here. Installing takes about 2 minutes. Found a bug? <a href="/akvarko/feedback">Write to us</a> or use the <b>Community</b> tab in the app.'
    ) ?></p>
  </div>
  <a class="btn" href="/akvarko/stazeni"><?= t('Stažení a návod', 'Download & guide') ?> <?= fa('arrow-right') ?></a>
</div>
<?php
akv_page_end();
