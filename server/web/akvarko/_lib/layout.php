<?php
declare(strict_types=1);

require_once __DIR__ . '/i18n.php';
require_once __DIR__ . '/web_auth.php';

const AKV_SUPPORT_URL = 'https://opicebot.cz/?public=prdelniopice&donation2=prdelniopice';
const AKV_GITHUB_URL = 'https://github.com/tomik520i/akvarko';
const AKV_ASSET_V = '12';

/**
 * @param string[] $scripts další skripty z /akvarko/assets/ (načtou se s defer)
 */
function akv_page_start(string $title, string $active = '', bool $narrow = true, array $scripts = []): void
{
    $lang = akv_lang();
    $nav = [
        'druhy'   => ['fish', t('Ryby', 'Fish')],
        'mapa'    => ['diagram-project', t('Mapa', 'Map')],
        'napady'  => ['lightbulb', t('Nápady', 'Ideas')],
        'stazeni' => ['download', t('Stažení', 'Download')],
    ];
    $v = AKV_ASSET_V;
    $self = 'https://opicebot.cz' . (strtok((string)($_SERVER['REQUEST_URI'] ?? '/akvarko/'), '?') ?: '/akvarko/');
    $user = akv_web_user();
    ?><!DOCTYPE html>
<html lang="<?= $lang ?>">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<title><?= h($title) ?> · Akvárko</title>
<meta name="description" content="<?= h(t(
    'Akvárko – digitální zrcadlo tvého akvária. Připomínky krmení, kompatibilita ryb, komunitní mapa soužití a databáze druhů s fotkami. Zdarma pro Android.',
    'Akvárko – a digital mirror of your aquarium. Feeding reminders, fish compatibility, a community map of tank mates and a species database with photos. Free for Android.'
)) ?>">
<meta name="theme-color" content="#0d5670">
<meta property="og:title" content="<?= h(t('Akvárko – tvoje akvárium v telefonu', 'Akvárko – your aquarium in your phone')) ?>">
<meta property="og:description" content="<?= h(t('Připomínky krmení, kontrola kompatibility ryb a databáze druhů. Zdarma pro Android.', 'Feeding reminders, fish compatibility checks and a species database. Free for Android.')) ?>">
<meta property="og:image" content="https://opicebot.cz/akvarko/assets/shots/detail.webp">
<link rel="alternate" hreflang="cs" href="<?= h($self) ?>?lang=cs">
<link rel="alternate" hreflang="en" href="<?= h($self) ?>?lang=en">
<link rel="alternate" hreflang="x-default" href="<?= h($self) ?>">
<link rel="icon" href="/akvarko/assets/logo.svg" type="image/svg+xml">
<link rel="preload" href="/akvarko/assets/ocean-scene.svg" as="image" type="image/svg+xml">
<link rel="stylesheet" href="/akvarko/assets/fa/css/all.min.css?v=642">
<link rel="stylesheet" href="/akvarko/assets/style.css?v=<?= $v ?>">
<script type="module" src="/akvarko/assets/glass.js?v=<?= $v ?>"></script>
<script defer src="/akvarko/assets/ocean-life.js?v=<?= $v ?>"></script>
<script defer src="/akvarko/assets/site.js?v=<?= $v ?>"></script>
<?php foreach ($scripts as $s): ?>
<script defer src="/akvarko/assets/<?= h($s) ?>?v=<?= $v ?>"></script>
<?php endforeach; ?>
</head>
<body data-lang="<?= $lang ?>">
<a class="skip" href="#main"><?= t('Přeskočit na obsah', 'Skip to content') ?></a>
<header class="top">
  <a class="brand" href="/akvarko/"><img src="/akvarko/assets/logo.svg" alt="" width="34" height="34"> Akvárko</a>
  <nav aria-label="<?= h(t('Hlavní menu', 'Main menu')) ?>">
    <?php foreach ($nav as $slug => [$icon, $label]): ?>
      <a href="/akvarko/<?= h($slug) ?>"<?= $slug === $active ? ' class="on" aria-current="page"' : '' ?>><?= fa($icon) ?> <?= h($label) ?></a>
    <?php endforeach; ?>
  </nav>
  <div class="tools">
    <div class="lang-switch" role="group" aria-label="<?= h(t('Jazyk', 'Language')) ?>">
      <a href="<?= h(akv_lang_url('cs')) ?>" hreflang="cs" lang="cs"<?= $lang === 'cs' ? ' class="on" aria-current="true"' : '' ?>>CZ</a>
      <a href="<?= h(akv_lang_url('en')) ?>" hreflang="en" lang="en"<?= $lang === 'en' ? ' class="on" aria-current="true"' : '' ?>>EN</a>
    </div>
    <a class="account<?= $active === 'ucet' ? ' on' : '' ?>" href="/akvarko/ucet" title="<?= h($user ? t('Můj účet', 'My account') : t('Přihlásit přes appku', 'Sign in with the app')) ?>">
      <?= fa($user ? 'circle-user' : 'right-to-bracket') ?><span class="sr"><?= h($user ? t('Můj účet', 'My account') : t('Přihlásit', 'Sign in')) ?></span>
    </a>
  </div>
</header>
<main id="main"<?= $narrow ? ' class="narrow"' : '' ?>>
<?php
}

function akv_page_end(): void
{
    ?>
</main>
<footer class="foot">
  <a class="btn small support" href="<?= h(AKV_SUPPORT_URL) ?>" target="_blank" rel="noopener"><?= fa('heart') ?> <?= t('Podpořit projekt', 'Support the project') ?></a>
  <p class="android-only"><?= fa('android', 'brands') ?> <?= t(
      'Akvárko je jen pro Android – verzi pro iPhone (iOS) bohužel zatím nezvládáme.',
      'Akvárko is Android-only – sadly we can’t do an iPhone (iOS) version yet.'
  ) ?></p>
  <p>
    Akvárko · <?= t('testovací verze', 'beta') ?> ·
    <a href="/akvarko/stazeni"><?= t('Stažení', 'Download') ?></a> ·
    <a href="/akvarko/soukromi"><?= t('Soukromí a cookies', 'Privacy & cookies') ?></a> ·
    <a href="/akvarko/feedback"><?= t('Napiš nám', 'Contact') ?></a> ·
    <a href="<?= h(AKV_GITHUB_URL) ?>" target="_blank" rel="noopener"><?= fa('github', 'brands') ?> GitHub</a>
  </p>
  <p class="credits">
    <?= t('Fotky ryb', 'Fish photos') ?>: <a href="https://commons.wikimedia.org/">Wikimedia Commons</a> (<?= t('autoři a licence u každé fotky', 'authors and licences with each photo') ?>) ·
    <?= t('Ikony', 'Icons') ?>: <a href="https://fontawesome.com/license/free">Font Awesome Free</a> (CC BY 4.0) ·
    <?= t('Skleněný efekt', 'Glass effect') ?>: <a href="/akvarko/assets/vendor/liquid-glass-canvas.NOTICE.md">liquid-glass-canvas</a> (MIT) ·
    <?= t('Jazyk podle země', 'Language by country') ?>: <a href="https://db-ip.com">IP Geolocation by DB-IP</a> (CC BY 4.0)
  </p>
  <p class="tip"><?= fa('fish-fins') ?> <?= t(
      'Tip: pozadí je živé akvárium – ťukni do vody, podrž pro krmení a chyť zlatou rybku.',
      'Tip: the background is a live aquarium – tap the water, hold to feed and catch the golden fish.'
  ) ?></p>
</footer>
<div class="cookie-bar" id="cookie-bar" role="region" aria-label="Cookies" hidden>
  <?= fa('cookie-bite', 'solid', 'cookie-icon') ?>
  <p><?= t(
      'Používáme jen nezbytné cookies – pro zapamatování jazyka a přihlášení. Žádné reklamní ani analytické.',
      'We only use essential cookies – to remember your language and sign-in. No advertising or analytics.'
  ) ?> <a href="/akvarko/soukromi#cookies"><?= t('Podrobnosti', 'Details') ?></a></p>
  <button class="btn small" type="button" data-cookie-ok><?= t('Rozumím', 'Got it') ?></button>
</div>
</body>
</html>
<?php
}
