<?php
declare(strict_types=1);
require __DIR__ . '/_lib/bootstrap.php';
require __DIR__ . '/_lib/layout.php';
require __DIR__ . '/_lib/community.php';

$species = akv_web_species(); // vestavěné + komunitní druhy (akv_species_all())
$groups = [];
foreach ($species as $s) {
    $groups[$s['group'] ?? '?'][] = $s;
}
$en = akv_lang() === 'en';
akv_page_start(t('Komunitní mapa soužití', 'Community map of tank mates'), 'mapa', false, ['askai.js', 'mapa.js']);
?>
<h1><?= fa('diagram-project') ?> <?= t('Komunitní mapa soužití', 'Community map of tank mates') ?></h1>
<p class="lead"><?= t(
    'Vyber druh a uvidíš, s kým se snáší. Barevné kruhy počítají pravidla kompatibility z Akvárka, čáry ukazují, co lidé opravdu chovají spolu a jak se jim to osvědčilo.',
    'Pick a species to see who it gets along with. The coloured rings come from Akvárko’s compatibility rules, the lines show what people really keep together and how it worked out for them.'
) ?></p>

<div class="facts map-totals" id="map-totals" aria-live="polite">
  <div class="card"><b data-total="keepers">–</b><span class="muted"><?= t('chovatelů přispívá', 'keepers contribute') ?></span></div>
  <div class="card"><b data-total="tanks">–</b><span class="muted"><?= t('sdílených akvárií', 'shared aquariums') ?></span></div>
  <div class="card"><b data-total="ratings">–</b><span class="muted"><?= t('hodnocení dvojic', 'pair ratings') ?></span></div>
</div>

<div class="map-layout">
  <div class="card map-card">
    <div class="map-pick">
      <label for="map-species"><?= fa('magnifying-glass') ?> <?= t('Druh', 'Species') ?></label>
      <select id="map-species">
        <?php foreach ($groups as $g => $list): ?>
          <optgroup label="<?= h(akv_group_name($g)) ?>">
            <?php foreach ($list as $s): ?>
              <option value="<?= h($s['id']) ?>"><?= h(akv_species_name($s)) ?></option>
            <?php endforeach; ?>
          </optgroup>
        <?php endforeach; ?>
      </select>
    </div>
    <div class="map-stage">
      <svg id="map-svg" role="img" aria-labelledby="map-svg-title" viewBox="0 0 700 700"><title id="map-svg-title"><?= t('Mapa soužití', 'Tank mate map') ?></title></svg>
    </div>
    <ul class="map-legend">
      <li><span class="sw ok"></span><?= t('hodí se k sobě', 'good match') ?></li>
      <li><span class="sw warn"></span><?= t('jde to, ale opatrně', 'possible, with care') ?></li>
      <li><span class="sw bad"></span><?= t('nehodí se', 'not compatible') ?></li>
      <li><span class="ln"></span><?= t('čára = lidé to chovají spolu / hodnotili (barva podle zkušenosti)', 'line = people keep or rated them together (colour by experience)') ?></li>
    </ul>
    <p class="muted map-hint"><?= t('Ťukni na rybku v mapě a mapa se přestaví kolem ní.', 'Tap a fish on the map to re-centre the map around it.') ?></p>
  </div>

  <div class="map-side">
    <div class="card map-focus" id="map-focus"></div>
    <div class="card" id="map-community"></div>
  </div>
</div>

<h2><?= fa('list-check') ?><?= t('Podrobně', 'In detail') ?></h2>
<div class="grid map-lists" id="map-lists"></div>

<h2><?= fa('users') ?><?= t('Co lidé chovají nejčastěji', 'What people keep most') ?></h2>
<div class="grid" id="map-top"></div>

<div class="card map-privacy">
  <h3><?= fa('user-shield') ?> <?= t('Jak je to s anonymitou', 'How anonymity works') ?></h3>
  <p><?= t(
      'Do mapy přispívá jen ten, kdo si to v appce sám zapne (<b>Nastavení → Přispívat do komunitní mapy</b>). Ukládá se jen složení akvária – druhy a počty, žádné jméno, poloha ani fotky. Počty pod ' . AKV_K . ' lidi neukazujeme vůbec, aby nešlo poznat konkrétního chovatele. Hodnocení „klidný / agresivní“ a zkušenosti s dvojicemi jsou jen anonymní součty.',
      'Only people who turn it on in the app contribute (<b>Settings → Contribute to the community map</b>). Only the tank composition is stored – species and counts, no name, location or photos. Counts below ' . AKV_K . ' people are never shown, so no individual keeper can be identified. “Calm / aggressive” votes and pair experiences are anonymous totals only.'
  ) ?></p>
  <p class="muted" style="font-size:14px"><?= t(
      'Pravidla jsou orientační a vychází z běžných chovatelských doporučení – skutečné chování ryb se může lišit.',
      'The rules are indicative and based on common fishkeeping recommendations – real fish behaviour may differ.'
  ) ?></p>
</div>

<script type="application/json" id="map-data"><?= json_encode([
    'lang' => akv_lang(),
    'species' => array_map(fn($s) => [
        'id' => $s['id'], 'name' => akv_species_name($s), 'latin' => $s['latin'], 'group' => akv_group_name((string)($s['group'] ?? '')),
        'img' => akv_species_img($s),
        'kind' => $s['kind'] ?? 'fish', 'water' => $s['water'] ?? 'fresh', 'tMin' => $s['tMin'], 'tMax' => $s['tMax'], 'phMin' => $s['phMin'], 'phMax' => $s['phMax'],
        'size' => $s['size'] ?? 5, 'vol' => $s['vol'] ?? 50, 'temper' => $s['temper'] ?? 'P', 'school' => $s['school'] ?? 0,
        'nip' => !empty($s['nip']), 'longFins' => !empty($s['longFins']), 'pred' => $s['pred'] ?? 0,
        'shrimp' => $s['shrimp'] ?? 0, 'snails' => !empty($s['snails']), 'males' => !empty($s['males']),
    ], $species),
], JSON_UNESCAPED_UNICODE | JSON_HEX_TAG | JSON_HEX_AMP) ?></script>
<noscript><div class="note"><?= t('Mapa potřebuje zapnutý JavaScript.', 'The map needs JavaScript enabled.') ?></div></noscript>
<?php
akv_page_end();
