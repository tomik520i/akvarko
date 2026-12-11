<?php
declare(strict_types=1);
require __DIR__ . '/_lib/bootstrap.php';
require __DIR__ . '/_lib/layout.php';

$species = json_decode((string)@file_get_contents(__DIR__ . '/media/species.json'), true) ?: [];
$credits = json_decode((string)@file_get_contents(__DIR__ . '/media/species/credits.json'), true) ?: [];

/** malá písmena bez diakritiky – pro vyhledávání */
function akv_fold(string $s): string
{
    $s = mb_strtolower($s, 'UTF-8');
    return strtr($s, ['á' => 'a', 'č' => 'c', 'ď' => 'd', 'é' => 'e', 'ě' => 'e', 'í' => 'i', 'ň' => 'n', 'ó' => 'o',
        'ř' => 'r', 'š' => 's', 'ť' => 't', 'ú' => 'u', 'ů' => 'u', 'ý' => 'y', 'ž' => 'z', 'ä' => 'a', 'ö' => 'o', 'ü' => 'u']);
}
function akv_num(float|int $n): string
{
    return rtrim(rtrim(number_format((float)$n, 1, ',', ''), '0'), ',');
}

$groups = [];
foreach ($species as $s) {
    $groups[$s['group']][] = $s;
}
akv_page_start('Databáze ryb', 'druhy', false, ['druhy.js']);
?>
<h1>Databáze ryb</h1>
<p class="lead"><?= count($species) ?> nejčastěji chovaných ryb, krevetek a šneků. Ťukni na druh a uvidíš parametry a na co si dát pozor.</p>

<div class="search">
  <input type="search" id="q" placeholder="Hledat: neonka, gupka, Betta, krevetka…" autocomplete="off" aria-label="Hledat druh">
</div>
<p id="empty" class="muted" hidden>Nic nenalezeno. Zkus jiný název – český, latinský nebo lidový.</p>

<div class="species" id="list">
<?php foreach ($groups as $g => $list): ?>
  <h2 class="group-title" data-group><?= h($g) ?></h2>
  <?php foreach ($list as $s):
      $q = akv_fold($s['cz'] . ' ' . $s['latin'] . ' ' . implode(' ', $s['aka'] ?? []) . ' ' . $s['group']); ?>
    <button class="card sp" type="button" data-id="<?= h($s['id']) ?>" data-q="<?= h($q) ?>">
      <img src="/akvarko/media/species/<?= h($s['id']) ?>.webp" alt="" width="480" height="360" loading="lazy">
      <span class="t">
        <b><?= h($s['cz']) ?></b>
        <i><?= h($s['latin']) ?></i>
        <small><?= akv_num($s['tMin']) ?>–<?= akv_num($s['tMax']) ?> °C · <?= akv_num($s['size']) ?> cm · od <?= (int)$s['vol'] ?> l<?= $s['school'] > 0 ? ' · hejno ' . (int)$s['school'] . '+' : '' ?></small>
      </span>
    </button>
  <?php endforeach; ?>
<?php endforeach; ?>
</div>

<p class="muted" style="font-size:14px;margin-top:26px">
  Údaje jsou orientační – vychází z běžných chovatelských doporučení. Fotky pochází z Wikimedia Commons pod svobodnými licencemi;
  autor a licence jsou uvedeny u každé fotky. Komunitní databáze, kam půjde přidávat další druhy a fotky, se připravuje.
</p>

<dialog class="sheet" id="sheet" aria-labelledby="sheet-title">
  <button class="btn secondary close" type="button" data-close aria-label="Zavřít">✕</button>
  <img id="sheet-img" alt="" width="480" height="360">
  <div class="body">
    <h2 id="sheet-title" style="margin:0"></h2>
    <p id="sheet-latin" class="muted" style="font-style:italic;margin:2px 0 0"></p>
    <p id="sheet-aka" class="muted" style="font-size:14px;margin:2px 0 0"></p>
    <div class="kv" id="sheet-kv"></div>
    <ul class="flags" id="sheet-flags"></ul>
    <p id="sheet-diet"></p>
    <p id="sheet-note" class="muted"></p>
    <p class="credit" id="sheet-credit"></p>
  </div>
</dialog>

<script type="application/json" id="species-data"><?= json_encode(['species' => $species, 'credits' => $credits], JSON_UNESCAPED_UNICODE | JSON_HEX_TAG | JSON_HEX_AMP) ?></script>
<?php
akv_page_end();
