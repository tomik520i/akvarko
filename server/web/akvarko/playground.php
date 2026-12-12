<?php
declare(strict_types=1);
require __DIR__ . '/_lib/bootstrap.php';
require __DIR__ . '/_lib/layout.php';
require __DIR__ . '/_lib/community.php';

$species = akv_web_species();
$guide = json_decode((string)@file_get_contents(__DIR__ . '/media/guide.json'), true) ?: [];
$lw = static fn($v): string => is_array($v) ? (string)($v[akv_lang()] ?? $v['cs'] ?? '') : (string)$v;
$combos = [];
$wl = ['TROPICAL' => 'T', 'COLD' => 'C', 'MARINE' => 'M'];
foreach (($guide['combos'] ?? []) as $c) {
    $combos[] = ['id' => $c['id'], 'title' => $lw($c['title']), 'vol' => (int)$c['volume'], 'water' => $wl[$c['water']] ?? 'T', 'temp' => (float)$c['temp'], 'stock' => $c['stock'], 'level' => $c['level'] ?? 'beginner'];
}
$first = (string)($species[0]['id'] ?? 'paracheirodon-innesi');
akv_page_start(t('Zkušební akvárko', 'Playground'), 'playground', false, ['compat.js', 'askai.js', 'playground.js']);
?>
<h1><?= fa('flask') ?> <?= t('Zkušební akvárko', 'Playground') ?></h1>
<p class="lead"><?= t(
    'Poskládej si akvárium na zkoušku – bez účtu a bez instalace. Hned uvidíš, jestli se ryby k sobě hodí, stejně jako v Akvárku.',
    'Put a test aquarium together – no account, no install. You’ll see right away whether the fish suit each other, just like in Aquarko.'
) ?></p>

<div class="pg-layout">
  <div class="pg-left">
    <div class="card pg-setup">
      <h2><?= fa('sliders') ?> <?= t('Akvárium', 'Aquarium') ?></h2>
      <div class="pg-row">
        <label for="pg-vol"><?= t('Objem (litry)', 'Volume (litres)') ?></label>
        <div class="pg-vol">
          <input type="range" id="pg-vol-range" min="10" max="1000" step="5" value="100" aria-label="<?= h(t('Objem – posuvník', 'Volume – slider')) ?>">
          <input type="number" id="pg-vol" min="1" max="10000" step="1" value="100" inputmode="numeric">
        </div>
      </div>
      <div class="pg-row">
        <span id="pg-water-l"><?= t('Typ vody', 'Water type') ?></span>
        <div class="pg-water" role="group" aria-labelledby="pg-water-l">
          <button type="button" class="pg-wopt on" data-water="T" aria-pressed="true"><?= fa('sun') ?><span><b><?= t('Teplá sladká voda', 'Warm freshwater') ?></b><small><?= t('s topítkem · 22–28 °C · nejvíc druhů', 'heated · 22–28 °C · most species') ?></small></span></button>
          <button type="button" class="pg-wopt" data-water="C" aria-pressed="false"><?= fa('snowflake') ?><span><b><?= t('Studená sladká voda', 'Cold freshwater') ?></b><small><?= t('bez topítka · pokojová teplota 16–22 °C', 'unheated · room temperature 16–22 °C') ?></small></span></button>
          <button type="button" class="pg-wopt" data-water="M" aria-pressed="false"><?= fa('water') ?><span><b><?= t('Mořská voda', 'Marine (saltwater)') ?></b><small><?= t('slaná · 24–27 °C · pro pokročilé', 'salt · 24–27 °C · for advanced keepers') ?></small></span></button>
        </div>
      </div>
      <div class="pg-row">
        <label for="pg-temp"><?= t('Teplota vody °C (nepovinné)', 'Water temperature °C (optional)') ?></label>
        <input type="number" id="pg-temp" min="5" max="40" step="0.5" inputmode="decimal" value="25">
      </div>
    </div>

    <div class="card pg-stock">
      <h2><?= fa('fish') ?> <?= t('Osádka', 'Stock') ?></h2>
      <ul class="pg-list" id="pg-stock" aria-live="polite"></ul>
      <p class="muted" id="pg-empty"><?= t('Zatím prázdno – přidej druh z nabídky níž nebo zkus ukázku.', 'Empty so far – add a species below or try an example.') ?></p>
      <div class="pg-presets">
        <span class="muted"><?= t('Ukázky:', 'Examples:') ?></span>
        <span class="pg-combo-chips" id="pg-combos"></span>
        <button type="button" class="chip" data-preset="bad"><?= fa('triangle-exclamation') ?> <?= t('Problémová kombinace', 'Problem mix') ?></button>
        <button type="button" class="chip" data-preset="clear"><?= fa('trash-can') ?> <?= t('Vyprázdnit', 'Clear') ?></button>
      </div>
      <p class="pg-hint-link"><a href="/akvarko/zaciname"><?= t('Osvědčené kombinace a rady pro začátečníky →', 'Proven combinations and tips for beginners →') ?></a></p>
    </div>

    <div class="card pg-picker">
      <h2><?= fa('circle-plus') ?> <?= t('Přidat druh', 'Add a species') ?></h2>
      <input type="search" id="pg-q" placeholder="<?= h(t('Hledat: neonka, gupka, Betta, axolotl…', 'Search: neon, guppy, Betta, axolotl…')) ?>" autocomplete="off" aria-label="<?= h(t('Hledat druh', 'Search species')) ?>">
      <p class="muted pg-hint"><?= fa('circle-info') ?> <?= t('Tečka u druhu ukazuje, jak by se k současné osádce hodil.', 'The dot next to a species shows how it would fit your current stock.') ?></p>
      <ul class="pg-results" id="pg-results" aria-label="<?= h(t('Druhy', 'Species')) ?>"></ul>
      <p class="muted" id="pg-none" hidden><?= t('Nic nenalezeno. Zkus jiný název – český, latinský nebo lidový.', 'Nothing found. Try another name – English, Czech or Latin.') ?></p>
    </div>
  </div>

  <div class="pg-right">
    <div class="card pg-verdict lvl-0" id="pg-verdict" role="status" aria-live="polite"></div>

    <div class="pg-askai" id="pg-askai" hidden></div>

    <div class="card" id="pg-issues-card" hidden>
      <div id="pg-issues"></div>
    </div>

    <div class="card pg-best">
      <h2><?= fa('wand-magic-sparkles') ?> <?= t('Nejlepší shody', 'Best matches') ?></h2>
      <p class="muted pg-hint" id="pg-match-hint"></p>
      <ul class="pg-results" id="pg-matches" aria-label="<?= h(t('Nejlepší shody', 'Best matches')) ?>"></ul>
      <p class="muted" id="pg-match-none" hidden><?= t('Pro tuhle nádrž a osádku nenajdu nic bez rizika. Zkus jiný objem, teplotu nebo typ vody.', 'I can’t find anything risk-free for this tank and stock. Try another volume, temperature or water type.') ?></p>
    </div>

    <div class="card pg-ranges" id="pg-ranges" hidden>
      <h3><?= fa('temperature-half') ?> <?= t('Společné hodnoty', 'Shared values') ?></h3>
      <div id="pg-bars"></div>
      <h3><?= fa('fill-drip') ?> <?= t('Zaplnění akvária', 'Tank stocking') ?></h3>
      <div id="pg-load"></div>
    </div>

    <div class="card pg-share">
      <h3><?= fa('share-nodes') ?> <?= t('Sdílet', 'Share') ?></h3>
      <p class="muted" style="margin-bottom:10px"><?= t('Složení je uložené v odkazu – kdo ho otevře, uvidí stejné akvárko.', 'The composition is stored in the link – whoever opens it sees the same tank.') ?></p>
      <button type="button" class="btn small" id="pg-copy"><?= fa('link') ?> <span><?= t('Zkopírovat odkaz', 'Copy link') ?></span></button>
    </div>
  </div>
</div>

<button type="button" class="pg-bar-m" id="pg-bar" hidden aria-live="polite"></button>

<div class="card pg-cta">
  <h2><?= fa('mobile-screen') ?> <?= t('Líbí se ti? Založ si ho doopravdy v appce', 'Like it? Set it up for real in the app') ?></h2>
  <p><?= t(
      'V appce si zkušební akvárko poskládáš taky – a jedním klepnutím ho založíš doopravdy, s připomínkami krmení a hlídáním kompatibility.',
      'You can build a playground tank in the app too – and with one tap turn it into a real aquarium, with feeding reminders and compatibility checks.'
  ) ?></p>
  <p class="pg-cta-btns">
    <a class="btn" href="/akvarko/stazeni"><?= fa('download') ?> <?= t('Stáhnout Akvárko', 'Get Aquarko') ?></a>
    <a class="btn secondary" href="/akvarko/mapa#<?= h(rawurlencode($first)) ?>"><?= fa('diagram-project') ?> <?= t('Komunitní mapa soužití', 'Community map of tank mates') ?></a>
  </p>
</div>

<p class="muted" style="font-size:14px;margin-top:26px"><?= t(
    'Pravidla jsou orientační a vychází z běžných chovatelských doporučení – skutečné chování ryb se může lišit.',
    'The rules are indicative and based on common fishkeeping recommendations – real fish behaviour may differ.'
) ?></p>

<script type="application/json" id="pg-data"><?= json_encode([
    'lang' => akv_lang(),
    'combos' => $combos,
    'species' => array_map(fn($s) => [
        'id' => $s['id'], 'name' => akv_species_name($s), 'latin' => $s['latin'], 'group' => akv_group_name((string)($s['group'] ?? '')),
        'img' => akv_species_img($s),
        'q' => mb_strtolower(implode(' ', array_filter([(string)($s['cz'] ?? ''), (string)($s['en'] ?? ''), (string)$s['latin'], implode(' ', (array)($s['aka'] ?? [])), akv_group_name((string)($s['group'] ?? ''))])), 'UTF-8'),
        'kind' => $s['kind'] ?? 'fish', 'water' => $s['water'] ?? 'fresh', 'tMin' => $s['tMin'], 'tMax' => $s['tMax'], 'phMin' => $s['phMin'], 'phMax' => $s['phMax'],
        'size' => $s['size'] ?? 5, 'vol' => $s['vol'] ?? 50, 'temper' => $s['temper'] ?? 'P', 'school' => $s['school'] ?? 0,
        'nip' => !empty($s['nip']), 'longFins' => !empty($s['longFins']), 'pred' => $s['pred'] ?? 0,
        'shrimp' => $s['shrimp'] ?? 0, 'snails' => !empty($s['snails']), 'males' => !empty($s['males']),
    ], $species),
], JSON_UNESCAPED_UNICODE | JSON_HEX_TAG | JSON_HEX_AMP) ?></script>
<noscript><div class="note"><?= t('Zkušební akvárko potřebuje zapnutý JavaScript.', 'The playground needs JavaScript enabled.') ?></div></noscript>
<?php
akv_page_end();
