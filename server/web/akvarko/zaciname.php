<?php
declare(strict_types=1);
require __DIR__ . '/_lib/bootstrap.php';
require __DIR__ . '/_lib/layout.php';

$lang = akv_lang();
$guide = json_decode((string)@file_get_contents(__DIR__ . '/media/guide.json'), true);
if (!is_array($guide)) {
    $guide = ['types' => [], 'compare' => [], 'tips' => [], 'combos' => []];
}
$byId = [];
foreach (akv_web_species() as $s) {
    $byId[(string)$s['id']] = $s;
}
/** text z {cs,en} podle jazyka */
$L = static fn($v): string => is_array($v) ? (string)($v[akv_lang()] ?? $v['cs'] ?? '') : (string)$v;
/** Font Awesome jméno z dvojice „fa|material“ */
$faName = static fn($v): string => preg_replace('/[^a-z0-9-]/', '', explode('|', (string)$v)[0]) ?: 'circle-info';
$letter = ['TROPICAL' => 'T', 'COLD' => 'C', 'MARINE' => 'M'];
$typeName = [];
foreach ($guide['types'] as $ty) {
    $typeName[$ty['id']] = $L($ty['title']);
}
/** chip s fotkou druhu, odkaz do databáze */
$chip = static function (string $id) use ($byId): string {
    if (!isset($byId[$id])) {
        return '';
    }
    $s = $byId[$id];
    return '<a class="zc-sp" href="/akvarko/druhy#' . h($id) . '"><img src="' . h(akv_species_img($s)) . '" alt="" width="40" height="40" loading="lazy"><span>' . h(akv_species_name($s)) . '</span></a>';
};

akv_page_start(t('Začínáme s akváriem', 'Getting started with aquariums'), 'zaciname', false, ['askai.js']);
?>
<div class="zc-hero">
  <h1><?= t('Začínáme', 'Getting started') ?></h1>
  <p class="lead"><?= t(
      'První akvárium nemusí být složité. Vyber si typ vody, pochop záběh a nasazuj pomalu – zbytek je radost. Tady najdeš srovnání tří typů vody, základní tipy a osvědčené kombinace ryb, které si rovnou vyzkoušíš ve zkušebním akvárku.',
      'Your first aquarium does not have to be complicated. Pick a water type, understand cycling and stock slowly – the rest is joy. Here you will find a comparison of the three water types, basic tips and proven fish combinations you can try right away in the playground.'
  ) ?></p>
</div>

<h2><?= fa('droplet') ?> <?= t('Který typ vody si vybrat?', 'Which water type to choose?') ?></h2>
<div class="zc-types">
<?php foreach ($guide['types'] as $ty): $d = max(1, min(3, (int)($ty['difficulty'] ?? 1))); ?>
  <article class="card zc-type zc-<?= h(strtolower((string)$ty['id'])) ?>">
    <div class="zc-type-h">
      <span class="ico"><?= fa($faName($ty['icon'] ?? '')) ?></span>
      <div>
        <h3><?= h($L($ty['title'])) ?></h3>
        <p class="muted"><?= h($L($ty['sub'])) ?></p>
      </div>
    </div>
    <p class="zc-diff"><?= t('Obtížnost', 'Difficulty') ?>
      <span class="zc-dots" role="img" aria-label="<?= $d ?>/3"><?php for ($i = 1; $i <= 3; $i++): ?><i class="<?= $i <= $d ? 'on' : '' ?>"></i><?php endfor; ?></span>
      <span class="zc-temp"><?= fa('temperature-half') ?> <?= h((string)($ty['temp'] ?? '')) ?></span>
    </p>
    <dl class="zc-costs">
      <dt><?= t('Cena vybavení', 'Equipment cost') ?></dt><dd><?= h($L($ty['setupCost'])) ?></dd>
      <dt><?= t('Údržba', 'Upkeep') ?></dt><dd><?= h($L($ty['upkeep'])) ?></dd>
    </dl>
    <h4><?= t('Co potřebuješ', 'What you need') ?></h4>
    <ul class="zc-list"><?php foreach ($ty['equipment'] as $e): ?><li><?= h($L($e)) ?></li><?php endforeach; ?></ul>
    <div class="zc-pc">
      <div><h4 class="ok"><?= fa('circle-plus') ?> <?= t('Výhody', 'Pros') ?></h4>
        <ul class="zc-list ok"><?php foreach ($ty['pros'] as $e): ?><li><?= h($L($e)) ?></li><?php endforeach; ?></ul></div>
      <div><h4 class="bad"><?= fa('circle-minus') ?> <?= t('Na co si dát pozor', 'Watch out for') ?></h4>
        <ul class="zc-list bad"><?php foreach ($ty['cons'] as $e): ?><li><?= h($L($e)) ?></li><?php endforeach; ?></ul></div>
    </div>
    <h4><?= t('Příklady druhů', 'Example species') ?></h4>
    <div class="zc-chips"><?php foreach ($ty['examples'] as $id) { echo $chip((string)$id); } ?></div>
    <p class="zc-ask"><span data-ask="type" data-water="<?= h((string)$ty['id']) ?>" data-topic="<?= h($L($ty['title']) . "\n" . $L($ty['sub']) . "\n" . implode('; ', array_map($L, $ty['pros'] ?? [])) . "\n" . implode('; ', array_map($L, $ty['cons'] ?? []))) ?>"></span></p>
  </article>
<?php endforeach; ?>
</div>

<h2><?= fa('scale-balanced') ?> <?= t('Poctivé srovnání', 'An honest comparison') ?></h2>
<div class="card zc-cmp-wrap">
  <div class="zc-scroll">
  <table class="zc-cmp">
    <thead><tr><th></th><?php foreach ($guide['types'] as $ty): ?><th><?= h($L($ty['title'])) ?></th><?php endforeach; ?></tr></thead>
    <tbody>
    <?php foreach ($guide['compare'] as $row): ?>
      <tr>
        <th scope="row"><?= h($L($row['label'])) ?></th>
        <?php foreach ($guide['types'] as $ty): ?>
          <td data-label="<?= h($L($ty['title'])) ?>"><?= h($L($row['values'][$ty['id']] ?? '')) ?></td>
        <?php endforeach; ?>
      </tr>
    <?php endforeach; ?>
    </tbody>
  </table>
  </div>
</div>
<p class="muted zc-note"><?= t(
    'Mořské akvárium je nejkrásnější, ale také nejnáročnější. Začni raději sladkou vodou a mořské si nech na později.',
    'A marine tank is the most beautiful but also the most demanding. Start with freshwater and keep marine for later.'
) ?></p>

<h2><?= fa('lightbulb') ?> <?= t('Tipy do začátku', 'Tips for the start') ?></h2>
<div class="grid zc-tips">
<?php foreach ($guide['tips'] as $tip): ?>
  <div class="card"><span class="ico"><?= fa($faName($tip['icon'] ?? '')) ?></span><h3><?= h($L($tip['title'])) ?></h3><p><?= h($L($tip['text'])) ?></p><p class="zc-ask"><span data-ask="tip" data-topic="<?= h($L($tip['title']) . "\n" . $L($tip['text'])) ?>"></span></p></div>
<?php endforeach; ?>
</div>

<h2><?= fa('fish') ?> <?= t('Osvědčené kombinace', 'Proven combinations') ?></h2>
<p class="muted"><?= t('Každou kombinaci jsme zkontrolovali pravidly kompatibility. Můžeš si ji jedním kliknutím otevřít ve zkušebním akvárku a upravit.', 'We checked every combination with the compatibility rules. Open it in the playground with one click and tweak it.') ?></p>
<div class="zc-combos">
<?php foreach ($guide['combos'] as $c):
    $w = $letter[$c['water']] ?? 'T';
    $parts = [];
    foreach ($c['stock'] as [$sid, $n]) {
        $parts[] = $sid . ':' . (int)$n;
    }
    $href = '/akvarko/playground#v=' . (int)$c['volume'] . '&w=' . $w . '&t=' . rtrim(rtrim(number_format((float)$c['temp'], 1, '.', ''), '0'), '.') . '&s=' . implode(',', $parts);
    $lvl = (string)($c['level'] ?? 'beginner');
    $lvlLabel = ['beginner' => t('pro začátečníky', 'beginner'), 'intermediate' => t('mírně pokročilí', 'intermediate'), 'advanced' => t('pro pokročilé', 'advanced')][$lvl] ?? $lvl;
?>
  <article class="card zc-combo">
    <h3><?= h($L($c['title'])) ?></h3>
    <p class="zc-meta">
      <span class="chip"><?= fa('cube') ?> <?= (int)$c['volume'] ?> l</span>
      <span class="chip"><?= fa('temperature-half') ?> <?= h(akv_num((float)$c['temp'])) ?> °C</span>
      <span class="chip"><?= h($typeName[$c['water']] ?? $c['water']) ?></span>
      <span class="chip zc-lvl-<?= h($lvl) ?>"><?= h($lvlLabel) ?></span>
    </p>
    <ul class="zc-stock">
    <?php foreach ($c['stock'] as [$sid, $n]): if (!isset($byId[$sid])) continue; ?>
      <li><a href="/akvarko/druhy#<?= h($sid) ?>"><img src="<?= h(akv_species_img($byId[$sid])) ?>" alt="" width="56" height="56" loading="lazy"></a>
        <span><b><?= (int)$n ?>×</b> <?= h(akv_species_name($byId[$sid])) ?></span></li>
    <?php endforeach; ?>
    </ul>
    <p><b><?= t('Proč to funguje:', 'Why it works:') ?></b> <?= h($L($c['why'])) ?></p>
    <p class="zc-go"><a class="btn" href="<?= h($href) ?>"><?= fa('flask') ?> <?= t('Vyzkoušet v zkušebním akvárku', 'Try in the playground') ?></a></p>
  </article>
<?php endforeach; ?>
</div>

<div class="card pg-cta-home">
  <h3><?= fa('flask') ?> <?= t('Chceš si poskládat vlastní osádku?', 'Want to build your own stock?') ?></h3>
  <p><?= t('Zkušební akvárko hned ukáže, jestli se ryby k sobě hodí.', 'The playground shows right away whether your fish suit each other.') ?></p>
  <p style="margin-top:12px"><a class="btn" href="/akvarko/playground"><?= fa('flask') ?> <?= t('Otevřít zkušební akvárko', 'Open the playground') ?></a></p>
</div>
<script>
document.addEventListener('DOMContentLoaded', () => {
  if (!window.AkvAskAi) return;
  const lang = <?= json_encode(akv_lang()) ?>;
  for (const sp of document.querySelectorAll('[data-ask]')) {
    const topic = sp.dataset.topic;
    sp.replaceWith(window.AkvAskAi.link({ intent: 'guide_topic', lang, data: { topic } }));
  }
});
</script>
<?php akv_page_end(); ?>
