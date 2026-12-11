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

$groups = [];
foreach ($species as $s) {
    $groups[$s['group']][] = $s;
}
$en = akv_lang() === 'en';
akv_page_start(t('Databáze ryb', 'Species database'), 'druhy', false, ['druhy.js']);
?>
<h1><?= t('Databáze ryb', 'Species database') ?></h1>
<p class="lead"><?= t(
    count($species) . ' nejčastěji chovaných ryb, krevetek, šneků a axolotl. Ťukni na druh a uvidíš parametry a na co si dát pozor.',
    count($species) . ' of the most popular fish, shrimp, snails and the axolotl. Tap a species to see its parameters and what to watch out for.'
) ?></p>

<div class="search">
  <input type="search" id="q" placeholder="<?= h(t('Hledat: neonka, gupka, Betta, axolotl…', 'Search: neon, guppy, Betta, axolotl…')) ?>" autocomplete="off" aria-label="<?= h(t('Hledat druh', 'Search species')) ?>">
</div>
<p id="empty" class="muted" hidden><?= t(
    'Nic nenalezeno. Zkus jiný název – český, latinský nebo lidový.',
    'Nothing found. Try another name – English, Czech or Latin.'
) ?></p>

<div class="species" id="list">
<?php foreach ($groups as $g => $list): ?>
  <h2 class="group-title" data-group><?= h(akv_group_name($g)) ?></h2>
  <?php foreach ($list as $s):
      $q = akv_fold($s['cz'] . ' ' . ($s['en'] ?? '') . ' ' . $s['latin'] . ' ' . implode(' ', $s['aka'] ?? []) . ' ' . $s['group'] . ' ' . akv_group_name($s['group'])); ?>
    <button class="card sp" type="button" data-id="<?= h($s['id']) ?>" data-q="<?= h($q) ?>">
      <img src="/akvarko/media/species/<?= h($s['id']) ?>.webp" alt="" width="480" height="360" loading="lazy">
      <span class="t">
        <b><?= h(akv_species_name($s)) ?></b>
        <i><?= h($s['latin']) ?></i>
        <small><?= akv_num($s['tMin']) ?>–<?= akv_num($s['tMax']) ?> °C · <?= akv_num($s['size']) ?> cm · <?= t('od', 'from') ?> <?= (int)$s['vol'] ?> l<?= $s['school'] > 0 ? ' · ' . t('hejno', 'group') . ' ' . (int)$s['school'] . '+' : '' ?></small>
      </span>
    </button>
  <?php endforeach; ?>
<?php endforeach; ?>
</div>

<p class="muted" style="font-size:14px;margin-top:26px"><?= t(
    'Údaje jsou orientační – vychází z běžných chovatelských doporučení. Fotky pochází z Wikimedia Commons pod svobodnými licencemi; autor a licence jsou uvedeny u každé fotky. Jak se druhy snáší v praxi, ukazuje <a href="/akvarko/mapa">komunitní mapa</a>.',
    'The data is indicative – based on common fishkeeping recommendations. Photos come from Wikimedia Commons under free licences; author and licence are shown with each photo. How species get along in practice is shown on the <a href="/akvarko/mapa">community map</a>.'
) ?></p>

<dialog class="sheet" id="sheet" aria-labelledby="sheet-title">
  <button class="btn secondary close" type="button" data-close aria-label="<?= h(t('Zavřít', 'Close')) ?>"><?= fa('xmark') ?></button>
  <img id="sheet-img" alt="" width="480" height="360">
  <div class="body">
    <h2 id="sheet-title" style="margin:0"></h2>
    <p id="sheet-latin" class="muted" style="font-style:italic;margin:2px 0 0"></p>
    <p id="sheet-aka" class="muted" style="font-size:14px;margin:2px 0 0"></p>
    <div class="kv" id="sheet-kv"></div>
    <ul class="flags" id="sheet-flags"></ul>
    <p id="sheet-diet"></p>
    <p id="sheet-note" class="muted"></p>
    <p><a id="sheet-map" class="btn small secondary" href="/akvarko/mapa"><?= fa('diagram-project') ?> <?= t('Se kým se snáší – mapa', 'Who it gets along with – map') ?></a></p>
    <p class="credit" id="sheet-credit"></p>
  </div>
</dialog>

<script type="application/json" id="species-data"><?= json_encode([
    'species' => $species,
    'credits' => $credits,
    'lang' => akv_lang(),
    'groups' => array_combine(array_keys($groups), array_map('akv_group_name', array_keys($groups))),
], JSON_UNESCAPED_UNICODE | JSON_HEX_TAG | JSON_HEX_AMP) ?></script>
<?php
akv_page_end();
