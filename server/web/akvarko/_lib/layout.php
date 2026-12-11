<?php
declare(strict_types=1);

/**
 * @param string[] $scripts další skripty z /akvarko/assets/ (načtou se s defer)
 */
const AKV_SUPPORT_URL = 'https://opicebot.cz/?public=prdelniopice&donation2=prdelniopice';
const AKV_GITHUB_URL = 'https://github.com/tomik520i/akvarko';

function akv_page_start(string $title, string $active = '', bool $narrow = true, array $scripts = []): void
{
    $nav = [
        ''          => 'Úvod',
        'druhy'     => 'Ryby',
        'napady'    => 'Nápady',
        'stazeni'   => 'Stažení',
        'feedback'  => 'Napiš nám',
    ];
    $v = '9';
    ?><!DOCTYPE html>
<html lang="cs">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<title><?= h($title) ?> · Akvárko</title>
<meta name="description" content="Akvárko – digitální zrcadlo tvého akvária. Připomínky krmení, kompatibilita ryb a databáze druhů s fotkami. Zdarma pro Android.">
<meta name="theme-color" content="#0d5670">
<meta property="og:title" content="Akvárko – tvoje akvárium v telefonu">
<meta property="og:description" content="Připomínky krmení, kontrola kompatibility ryb a databáze druhů. Zdarma pro Android.">
<meta property="og:image" content="https://opicebot.cz/akvarko/assets/shots/detail.webp">
<link rel="icon" href="/akvarko/assets/logo.svg" type="image/svg+xml">
<link rel="preload" href="/akvarko/assets/ocean-scene.svg" as="image" type="image/svg+xml">
<link rel="stylesheet" href="/akvarko/assets/style.css?v=<?= $v ?>">
<script type="module" src="/akvarko/assets/glass.js?v=<?= $v ?>"></script>
<script defer src="/akvarko/assets/ocean-life.js?v=<?= $v ?>"></script>
<?php foreach ($scripts as $s): ?>
<script defer src="/akvarko/assets/<?= h($s) ?>?v=<?= $v ?>"></script>
<?php endforeach; ?>
</head>
<body>
<header class="top">
  <a class="brand" href="/akvarko/"><img src="/akvarko/assets/logo.svg" alt="" width="34" height="34"> Akvárko</a>
  <nav aria-label="Hlavní menu">
    <?php foreach ($nav as $slug => $label): ?>
      <a href="/akvarko/<?= h($slug) ?>"<?= $slug === $active ? ' class="on" aria-current="page"' : '' ?>><?= h($label) ?></a>
    <?php endforeach; ?>
  </nav>
</header>
<main<?= $narrow ? ' class="narrow"' : '' ?>>
<?php
}

function akv_page_end(): void
{
    ?>
</main>
<footer class="foot">
  <a class="btn small support" href="<?= h(AKV_SUPPORT_URL) ?>" target="_blank" rel="noopener">❤️ Podpořit projekt</a><br>
  Akvárko · testovací verze · <a href="/akvarko/stazeni">Stažení</a> · <a href="/akvarko/soukromi">Soukromí</a> · <a href="/akvarko/feedback">Kontakt</a> · <a href="<?= h(AKV_GITHUB_URL) ?>" target="_blank" rel="noopener">GitHub</a><br>
  Fotky ryb: <a href="https://commons.wikimedia.org/">Wikimedia Commons</a> (autoři a licence u každé fotky) ·
  Skleněný efekt: <a href="/akvarko/assets/vendor/liquid-glass-canvas.NOTICE.md">liquid-glass-canvas</a> (MIT)<br>
  🐟 Tip: pozadí je živé akvárium – ťukni do vody, podrž pro krmení a chyť zlatou rybku.
</footer>
</body>
</html>
<?php
}
