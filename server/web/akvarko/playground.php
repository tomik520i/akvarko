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
      <p class="pg-own-row"><button type="button" class="btn small secondary" id="pg-new"><?= fa('pen-to-square') ?> <?= t('Vlastní druh', 'Custom species') ?></button></p>
      <p class="muted pg-hint"><?= fa('circle-info') ?> <?= t('Tečka u druhu ukazuje, jak by se k současné osádce hodil.', 'The dot next to a species shows how it would fit your current stock.') ?></p>
      <ul class="pg-results" id="pg-results" aria-label="<?= h(t('Druhy', 'Species')) ?>"></ul>
      <p class="muted" id="pg-none" hidden><?= t('Nic nenalezeno. Zkus jiný název – český, latinský nebo lidový.', 'Nothing found. Try another name – English, Czech or Latin.') ?> <button type="button" class="btn small secondary" id="pg-none-new" hidden></button></p>
      <div id="pg-mine" class="pg-mine" hidden></div>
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
      <p class="muted" style="margin-bottom:10px"><?= t('Složení je uložené v odkazu – kdo ho otevře, uvidí stejné akvárko.', 'The composition is stored in the link – whoever opens it sees the same tank.') ?> <?= t('Vlastní druhy se pošlou v odkazu.', 'Custom species travel in the link.') ?></p>
      <button type="button" class="btn small" id="pg-copy"><?= fa('link') ?> <span><?= t('Zkopírovat odkaz', 'Copy link') ?></span></button>
    </div>
  </div>
</div>

<button type="button" class="pg-bar-m" id="pg-bar" hidden aria-live="polite"></button>

<dialog class="sheet pg-custom" id="pg-custom" aria-labelledby="pc-title">
  <button class="btn secondary close" type="button" data-pc-close aria-label="<?= h(t('Zavřít', 'Close')) ?>"><?= fa('xmark') ?></button>
  <form class="body" id="pc-form" novalidate>
    <h2 id="pc-title" data-new="<?= h(t('Vlastní druh', 'Custom species')) ?>" data-edit="<?= h(t('Upravit vlastní druh', 'Edit custom species')) ?>" style="margin:0 40px 8px 0"></h2>
    <p class="muted pg-lock"><?= fa('lock') ?> <?= t(
        'Uloží se jen v tomhle prohlížeči – nikam se neposílá a nic se neschvaluje. Když pošleš odkaz na akvárko, druh se pošle s ním.',
        'Saved in this browser only – never sent anywhere and needs no approval. If you share the tank link, the species goes with it.'
    ) ?></p>
    <div class="pg-grid">
        <div class="pg-f pg-wide" data-f="name"><label for="pc-name"><?= t('Název', 'Name') ?></label><input type="text" id="pc-name" maxlength="60" autocomplete="off"><p class="pg-err" id="pc-name-e" role="alert" hidden></p></div>
        <div class="pg-f pg-wide" data-f="kind"><span class="pg-fl" id="pc-kind-l"><?= t('Typ', 'Type') ?></span><div class="pg-seg" role="group" aria-labelledby="pc-kind-l" data-seg="kind"><button type="button" class="chip" data-v="fish" aria-pressed="false"><?= t('Ryba', 'Fish') ?></button><button type="button" class="chip" data-v="shrimp" aria-pressed="false"><?= t('Krevetka', 'Shrimp') ?></button><button type="button" class="chip" data-v="snail" aria-pressed="false"><?= t('Šnek', 'Snail') ?></button><button type="button" class="chip" data-v="amphibian" aria-pressed="false"><?= t('Obojživelník', 'Amphibian') ?></button></div></div>
        <div class="pg-f pg-wide" data-f="water"><span class="pg-fl" id="pc-water-l"><?= t('Voda', 'Water') ?></span><div class="pg-seg" role="group" aria-labelledby="pc-water-l" data-seg="water"><button type="button" class="chip" data-v="fresh" aria-pressed="false"><?= t('Sladká', 'Fresh') ?></button><button type="button" class="chip" data-v="brackish" aria-pressed="false"><?= t('Brakická', 'Brackish') ?></button><button type="button" class="chip" data-v="marine" aria-pressed="false"><?= t('Mořská', 'Marine') ?></button></div></div>
        <div class="pg-f pg-pair" data-f="t"><span class="pg-fl" id="pc-t-l"><?= t('Teplota °C', 'Temperature °C') ?></span><div class="pg-two" role="group" aria-labelledby="pc-t-l"><input type="text" id="pc-tMin" inputmode="decimal" autocomplete="off" aria-label="<?= h(t('od', 'from')) ?>"><span aria-hidden="true">–</span><input type="text" id="pc-tMax" inputmode="decimal" autocomplete="off" aria-label="<?= h(t('do', 'to')) ?>"></div><p class="pg-err" id="pc-t-e" role="alert" hidden></p></div>
        <div class="pg-f pg-pair" data-f="ph"><span class="pg-fl" id="pc-ph-l"><?= t('pH', 'pH') ?></span><div class="pg-two" role="group" aria-labelledby="pc-ph-l"><input type="text" id="pc-phMin" inputmode="decimal" autocomplete="off" aria-label="<?= h(t('od', 'from')) ?>"><span aria-hidden="true">–</span><input type="text" id="pc-phMax" inputmode="decimal" autocomplete="off" aria-label="<?= h(t('do', 'to')) ?>"></div><p class="pg-err" id="pc-ph-e" role="alert" hidden></p></div>
        <div class="pg-f" data-f="size"><label for="pc-size"><?= t('Velikost (cm)', 'Size (cm)') ?></label><input type="text" id="pc-size" inputmode="decimal" autocomplete="off"><p class="pg-err" id="pc-size-e" role="alert" hidden></p></div>
        <div class="pg-f" data-f="vol"><label for="pc-vol"><?= t('Min. objem (l)', 'Min. volume (l)') ?></label><input type="text" id="pc-vol" inputmode="decimal" autocomplete="off"><p class="pg-err" id="pc-vol-e" role="alert" hidden></p></div>
        <div class="pg-f" data-f="school"><label for="pc-school"><?= t('Min. hejno (ks)', 'Min. group (pcs)') ?></label><input type="text" id="pc-school" inputmode="decimal" autocomplete="off"><small class="muted"><?= t('0 = bez hejna', '0 = no group') ?></small><p class="pg-err" id="pc-school-e" role="alert" hidden></p></div>
        <div class="pg-f pg-wide" data-f="temper"><span class="pg-fl" id="pc-temper-l"><?= t('Povaha', 'Temperament') ?></span><div class="pg-seg" role="group" aria-labelledby="pc-temper-l" data-seg="temper"><button type="button" class="chip" data-v="P" aria-pressed="false"><?= t('Mírumilovná', 'Peaceful') ?></button><button type="button" class="chip" data-v="S" aria-pressed="false"><?= t('Polo-agresivní', 'Semi-aggressive') ?></button><button type="button" class="chip" data-v="A" aria-pressed="false"><?= t('Agresivní', 'Aggressive') ?></button></div></div>
    </div>
    <details class="pg-more" id="pc-more">
      <summary><?= t('Více podrobností', 'More details') ?></summary>
      <div class="pg-grid">
        <div class="pg-f pg-wide" data-f="latin"><label for="pc-latin"><?= t('Latinský název', 'Latin name') ?></label><input type="text" id="pc-latin" maxlength="80" autocomplete="off"><p class="pg-err" id="pc-latin-e" role="alert" hidden></p></div>
        <div class="pg-f pg-wide" data-f="layer"><span class="pg-fl" id="pc-layer-l"><?= t('Kde plave', 'Swims in') ?></span><div class="pg-seg" role="group" aria-labelledby="pc-layer-l" data-seg="layer"><button type="button" class="chip" data-v="H" aria-pressed="false"><?= t('Hladina', 'Top') ?></button><button type="button" class="chip" data-v="M" aria-pressed="false"><?= t('Střed', 'Middle') ?></button><button type="button" class="chip" data-v="D" aria-pressed="false"><?= t('Dno', 'Bottom') ?></button></div></div>
        <div class="pg-f pg-wide" data-f="shrimp"><span class="pg-fl" id="pc-shrimp-l"><?= t('Krevetky', 'Shrimp') ?></span><div class="pg-seg" role="group" aria-labelledby="pc-shrimp-l" data-seg="shrimp"><button type="button" class="chip" data-v="0" aria-pressed="false"><?= t('neublíží', 'harmless') ?></button><button type="button" class="chip" data-v="1" aria-pressed="false"><?= t('mladé', 'baby ones') ?></button><button type="button" class="chip" data-v="2" aria-pressed="false"><?= t('i dospělé', 'adults too') ?></button></div></div>
        <div class="pg-f pg-wide pg-checks"><label class="pg-chk"><input type="checkbox" id="pc-nip"> <span><?= t('Okusuje ploutve', 'Nips fins') ?></span></label><label class="pg-chk"><input type="checkbox" id="pc-longFins"> <span><?= t('Má dlouhé ploutve', 'Has long fins') ?></span></label><label class="pg-chk"><input type="checkbox" id="pc-snails"> <span><?= t('Požírá šneky', 'Eats snails') ?></span></label><label class="pg-chk"><input type="checkbox" id="pc-males"> <span><?= t('Samci agresivní', 'Males aggressive') ?></span></label></div>
        <div class="pg-f pg-wide" data-f="pred"><label for="pc-pred"><?= t('Dravost (0–2)', 'Predation (0–2)') ?></label><input type="text" id="pc-pred" inputmode="decimal" autocomplete="off"><small class="muted"><?= t('0 = nežere ryby; 0,5 = ryby menší než půlka její délky; 1 = menší než její délka; 2 = i ryby větší než ona', '0 = eats no fish; 0.5 = fish smaller than half its length; 1 = smaller than its length; 2 = even fish larger than it') ?></small><p class="pg-err" id="pc-pred-e" role="alert" hidden></p></div>
        <div class="pg-f pg-wide" data-f="note"><label for="pc-note"><?= t('Poznámka', 'Note') ?></label><textarea id="pc-note" rows="3" maxlength="600"></textarea><p class="pg-err" id="pc-note-e" role="alert" hidden></p></div>
      </div>
    </details>
    <div class="pg-actions">
      <button type="submit" class="btn" id="pc-save"><?= fa('floppy-disk') ?> <?= t('Uložit vlastní druh', 'Save custom species') ?></button>
      <button type="button" class="btn secondary" data-pc-close><?= t('Zrušit', 'Cancel') ?></button>
    </div>
  </form>
</dialog>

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
        'layer' => $s['layer'] ?? 'M', 'shrimp' => $s['shrimp'] ?? 0, 'snails' => !empty($s['snails']), 'males' => !empty($s['males']),
    ], $species),
], JSON_UNESCAPED_UNICODE | JSON_HEX_TAG | JSON_HEX_AMP) ?></script>
<noscript><div class="note"><?= t('Zkušební akvárko potřebuje zapnutý JavaScript.', 'The playground needs JavaScript enabled.') ?></div></noscript>
<?php
akv_page_end();
