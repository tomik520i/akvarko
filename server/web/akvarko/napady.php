<?php
declare(strict_types=1);
require __DIR__ . '/_lib/bootstrap.php';
require __DIR__ . '/_lib/layout.php';
require __DIR__ . '/_lib/ideas.php';

// Komunitní fórum – veřejný náhled. Přidávat nápady, lajkovat a komentovat se dá v appce.

$sort = (string)($_GET['sort'] ?? 'top');
if (!isset(AKV_IDEA_SORTS[$sort])) {
    $sort = 'top';
}
$status = (string)($_GET['status'] ?? 'open');
if ($status !== 'open' && $status !== 'all' && !isset(AKV_IDEA_STATUS[$status])) {
    $status = 'open';
}
$id = (int)($_GET['id'] ?? 0);
// jazyk příspěvků: výchozí jen jazyk webu, ?langs=cs | en | cs,en (nebo all)
$langsRaw = strtolower(trim((string)($_GET['langs'] ?? '')));
$langs = [akv_lang()];
if ($langsRaw === 'all' || $langsRaw === 'cs,en' || $langsRaw === 'en,cs') {
    $langs = ['cs', 'en'];
} elseif ($langsRaw === 'cs' || $langsRaw === 'en') {
    $langs = [$langsRaw];
}
$langsKey = count($langs) > 1 ? 'cs,en' : $langs[0];
$langsParam = $langsKey === akv_lang() ? '' : $langsKey; // výchozí se do adresy nepíše
$both = count($langs) > 1;

$ideas = [];
$idea = null;
$comments = [];
$dbError = false;
try {
    $db = akv_db();
    if ($id > 0) {
        $idea = akv_idea_get($db, $id);
        if ($idea && !$idea['is_hidden']) {
            $comments = akv_idea_comments($db, $id, false);
        } else {
            $idea = null;
            http_response_code(404);
        }
    } else {
        $ideas = akv_ideas_list($db, $sort, $status, '', false, 100, 0, $langs);
    }
} catch (Throwable $e) {
    error_log('[akvarko napady] ' . $e->getMessage());
    $dbError = true;
}

function akv_idea_url(array $q): string
{
    global $langsParam;
    $q += ['langs' => $langsParam];
    $q = array_filter($q, fn($v) => $v !== '' && $v !== 'top' && $v !== 'open');
    return '/akvarko/napady' . ($q ? '?' . http_build_query($q) : '');
}

function akv_lang_badge(array $i): string
{
    $l = (string)($i['lang'] ?? 'cs');
    return '<span class="lang-badge" title="' . h($l === 'en' ? t('Napsáno anglicky', 'Written in English') : t('Napsáno česky', 'Written in Czech')) . '">' . ($l === 'en' ? 'EN' : 'CZ') . '</span>';
}

function akv_status_pill(string $status): string
{
    $icon = AKV_IDEA_STATUS[$status][2] ?? 'circle';
    return '<span class="st st-' . h($status) . '">' . fa($icon) . ' ' . h(akv_idea_status_label($status)) . '</span>';
}

$title = t('Nápady na vylepšení', 'Ideas for improvement');
akv_page_start($idea ? $idea['title'] . ' · ' . t('Nápady', 'Ideas') : $title, 'napady', true);

if ($dbError): ?>
<h1><?= fa('lightbulb') ?> <?= $title ?></h1>
<div class="card">
  <h3><?= t('Fórum se právě připravuje', 'The forum is getting ready') ?></h3>
  <p><?= t(
      'Za chvilku tu budou nápady komunity. Zatím můžeš <a href="/akvarko/feedback">napsat přímo nám</a>.',
      'Community ideas will be here shortly. Meanwhile you can <a href="/akvarko/feedback">write to us directly</a>.'
  ) ?></p>
</div>
<?php elseif ($id > 0 && !$idea): ?>
<h1><?= t('Nápad nenalezen', 'Idea not found') ?></h1>
<div class="card"><p><?= t(
    'Tenhle nápad neexistuje nebo byl skrytý. <a href="/akvarko/napady">Zpět na všechny nápady</a>',
    'This idea doesn’t exist or was hidden. <a href="/akvarko/napady">Back to all ideas</a>'
) ?></p></div>
<?php elseif ($idea): ?>
<p><a href="/akvarko/napady"><?= fa('arrow-left') ?> <?= t('Všechny nápady', 'All ideas') ?></a></p>
<article class="card idea-detail">
  <div class="idea-head">
    <div class="vote big" title="<?= h(t('Počet lajků', 'Likes')) ?>"><?= fa('heart') ?><?= (int)$idea['votes'] ?></div>
    <div>
      <h1><?= h($idea['title']) ?> <?= akv_lang_badge($idea) ?></h1>
      <?= akv_status_pill($idea['status']) ?>
      <div class="meta"><?= h($idea['public_name']) ?> · <?= h(akv_ago($idea['created_at'])) ?></div>
    </div>
  </div>
  <?php if (trim($idea['body']) !== ''): ?><p class="idea-body"><?= nl2br(h($idea['body'])) ?></p><?php endif; ?>
  <?php if ($idea['admin_note']): ?>
    <div class="admin-note"><b><?= fa('crown') ?> <?= t('Poznámka admina', 'Note from the admin') ?>:</b> <?= nl2br(h($idea['admin_note'])) ?></div>
  <?php endif; ?>
</article>

<h2 class="sub"><?= fa('comments') ?><?= t('Komentáře', 'Comments') ?> (<?= (int)$idea['comments'] ?>)</h2>
<div class="comments">
  <?php if (!$comments): ?><p class="muted"><?= t('Zatím bez komentářů.', 'No comments yet.') ?></p><?php endif; ?>
  <?php foreach ($comments as $c): ?>
    <?php if ($c['is_system']): ?>
      <div class="comment system">— <?= h(akv_idea_system_text((string)$c['body'])) ?> · <?= h(akv_ago($c['created_at'])) ?> —</div>
    <?php else: ?>
      <div class="card comment<?= $c['user_id'] === null ? ' admin' : '' ?>">
        <div class="meta"><b><?= $c['user_id'] === null ? fa('crown') . ' Admin' : h($c['public_name'] ?? '?') ?></b> · <?= h(akv_ago($c['created_at'])) ?></div>
        <p><?= nl2br(h($c['body'])) ?></p>
      </div>
    <?php endif; ?>
  <?php endforeach; ?>
</div>
<div class="card cta-app">
  <p><?= fa('heart') ?> <?= t(
      'Lajknout nebo přidat komentář můžeš v appce Akvárko, v záložce <b>Komunita</b>. Přispívat může jen účet s ověřeným e-mailem.',
      'You can like or comment in the Aquarko app, in the <b>Community</b> tab. Only accounts with a verified e-mail can contribute.'
  ) ?></p>
  <a class="btn" href="/akvarko/stazeni"><?= fa('download') ?> <?= t('Stáhnout appku', 'Get the app') ?></a>
</div>
<?php else: ?>
<h1><?= fa('lightbulb') ?> <?= $title ?></h1>
<p class="lead"><?= t(
    'Co by Akvárko mělo umět? Komunita tady přidává nápady, lajkuje a diskutuje – a co má nejvíc lajků, to dělám přednostně. Přidat nápad nebo lajk můžeš v appce v záložce <b>Komunita</b>.',
    'What should Aquarko be able to do? The community posts ideas, likes and discusses them here – the most liked ones get done first. You can post an idea or a like in the app’s <b>Community</b> tab.'
) ?></p>

<nav class="tabs-row" aria-label="<?= h(t('Řazení', 'Sort')) ?>">
  <?php foreach (AKV_IDEA_SORTS as $k => [$cs, $en, $icon]): ?>
    <a class="chip<?= $k === $sort ? ' on' : '' ?>" href="<?= h(akv_idea_url(['sort' => $k, 'status' => $status])) ?>"><?= fa($icon) ?> <?= h(t($cs, $en)) ?></a>
  <?php endforeach; ?>
</nav>
<nav class="tabs-row small" aria-label="<?= h(t('Jazyk příspěvků', 'Post language')) ?>">
  <span class="muted tabs-label"><?= fa('language') ?> <?= t('Zobrazit', 'Show') ?>:</span>
  <?php foreach (['cs' => t('česky', 'Czech'), 'en' => t('anglicky', 'English'), 'cs,en' => t('obojí', 'both')] as $k => $label): ?>
    <a class="chip<?= $k === $langsKey ? ' on' : '' ?>" href="<?= h(akv_idea_url(['sort' => $sort, 'status' => $status, 'langs' => $k === akv_lang() ? '' : $k])) ?>"><?= h($label) ?></a>
  <?php endforeach; ?>
</nav>
<nav class="tabs-row small" aria-label="<?= h(t('Stav', 'Status')) ?>">
  <?php
  $filters = ['open' => ['lightbulb', t('Otevřené', 'Open')], 'all' => ['layer-group', t('Všechny', 'All')]];
  foreach (AKV_IDEA_STATUS as $k => [$cs, $en, $icon]) {
      $filters[$k] = [$icon, t($cs, $en)];
  }
  foreach ($filters as $k => [$icon, $label]): ?>
    <a class="chip<?= $k === $status ? ' on' : '' ?>" href="<?= h(akv_idea_url(['sort' => $sort, 'status' => $k])) ?>"><?= fa($icon) ?> <?= h($label) ?></a>
  <?php endforeach; ?>
</nav>

<div class="ideas">
  <?php if (!$ideas): ?>
    <div class="card"><p><?= t(
        'Zatím tu nic není – buď první, kdo přidá nápad! Stačí <a href="/akvarko/stazeni">stáhnout appku</a>.',
        'Nothing here yet – be the first to post an idea! Just <a href="/akvarko/stazeni">get the app</a>.'
    ) ?></p></div>
  <?php endif; ?>
  <?php foreach ($ideas as $i): ?>
    <a class="card idea lift" href="/akvarko/napady/<?= (int)$i['id'] ?>">
      <div class="vote" title="<?= h(t('Počet lajků', 'Likes')) ?>"><?= fa('heart') ?><?= (int)$i['votes'] ?></div>
      <div>
        <h3><?= h($i['title']) ?><?= $both ? ' ' . akv_lang_badge($i) : '' ?></h3>
        <?php if (trim($i['body']) !== ''): ?><p><?= h($i['body']) ?></p><?php endif; ?>
        <div class="meta"><?= akv_status_pill($i['status']) ?> · <?= fa('comment', 'regular') ?> <?= (int)$i['comments'] ?> · <?= h($i['public_name']) ?> · <?= h(akv_ago($i['created_at'])) ?></div>
      </div>
    </a>
  <?php endforeach; ?>
</div>
<?php endif;
akv_page_end();
