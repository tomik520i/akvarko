<?php
declare(strict_types=1);
require __DIR__ . '/_lib/bootstrap.php';
require __DIR__ . '/_lib/ideas.php';
require __DIR__ . '/_lib/layout.php';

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
        $ideas = akv_ideas_list($db, $sort, $status, '', false, 100);
    }
} catch (Throwable $e) {
    error_log('[akvarko napady] ' . $e->getMessage());
    $dbError = true;
}

function akv_idea_url(array $q): string
{
    $q = array_filter($q, fn($v) => $v !== '' && $v !== 'top' && $v !== 'open');
    return '/akvarko/napady' . ($q ? '?' . http_build_query($q) : '');
}

function akv_status_pill(string $status): string
{
    return '<span class="st st-' . h($status) . '">' . h(akv_idea_status_label($status)) . '</span>';
}

function akv_ago(string $dt): string
{
    $d = time() - strtotime($dt . ' UTC');
    return match (true) {
        $d < 3600   => 'před ' . max(1, intdiv($d, 60)) . ' min',
        $d < 86400  => 'před ' . intdiv($d, 3600) . ' h',
        $d < 172800 => 'včera',
        $d < 2592000 => 'před ' . intdiv($d, 86400) . ' dny',
        default     => date('j. n. Y', strtotime($dt . ' UTC')),
    };
}

akv_page_start($idea ? $idea['title'] . ' · Nápady' : 'Nápady na vylepšení', 'napady', true);

if ($dbError): ?>
<h1>Nápady na vylepšení 💡</h1>
<div class="card">
  <h3>Fórum se právě připravuje 🛠️</h3>
  <p>Za chvilku tu budou nápady komunity. Zatím můžeš <a href="/akvarko/feedback">napsat přímo nám</a>.</p>
</div>
<?php elseif ($id > 0 && !$idea): ?>
<h1>Nápad nenalezen</h1>
<div class="card"><p>Tenhle nápad neexistuje nebo byl skrytý. <a href="/akvarko/napady">Zpět na všechny nápady</a></p></div>
<?php elseif ($idea): ?>
<p><a href="/akvarko/napady">← Všechny nápady</a></p>
<article class="card idea-detail">
  <div class="idea-head">
    <div class="vote big" title="Počet lajků"><span>❤️</span><?= (int)$idea['votes'] ?></div>
    <div>
      <h1><?= h($idea['title']) ?></h1>
      <?= akv_status_pill($idea['status']) ?>
      <div class="meta"><?= h($idea['public_name']) ?> · <?= h(akv_ago($idea['created_at'])) ?></div>
    </div>
  </div>
  <?php if (trim($idea['body']) !== ''): ?><p class="idea-body"><?= nl2br(h($idea['body'])) ?></p><?php endif; ?>
  <?php if ($idea['admin_note']): ?>
    <div class="admin-note"><b>👑 Poznámka admina:</b> <?= nl2br(h($idea['admin_note'])) ?></div>
  <?php endif; ?>
</article>

<h2 class="sub">💬 Komentáře (<?= (int)$idea['comments'] ?>)</h2>
<div class="comments">
  <?php if (!$comments): ?><p class="muted">Zatím bez komentářů.</p><?php endif; ?>
  <?php foreach ($comments as $c): ?>
    <?php if ($c['is_system']): ?>
      <div class="comment system">— <?= h($c['body']) ?> · <?= h(akv_ago($c['created_at'])) ?> —</div>
    <?php else: ?>
      <div class="card comment<?= $c['user_id'] === null ? ' admin' : '' ?>">
        <div class="meta"><b><?= $c['user_id'] === null ? '👑 Admin' : h($c['public_name'] ?? '?') ?></b> · <?= h(akv_ago($c['created_at'])) ?></div>
        <p><?= nl2br(h($c['body'])) ?></p>
      </div>
    <?php endif; ?>
  <?php endforeach; ?>
</div>
<div class="card cta-app">
  <p>❤️ Lajknout nebo přidat komentář můžeš v appce Akvárko, v záložce <b>Komunita</b>.</p>
  <a class="btn" href="/akvarko/stazeni">⬇ Stáhnout appku</a>
</div>
<?php else: ?>
<h1>Nápady na vylepšení 💡</h1>
<p class="lead">Co by Akvárko mělo umět? Komunita tady přidává nápady, lajkuje a diskutuje – a co má nejvíc ❤️, to dělám přednostně.
Přidat nápad nebo lajk můžeš v appce v záložce <b>Komunita</b>.</p>

<nav class="tabs-row" aria-label="Řazení">
  <?php foreach (AKV_IDEA_SORTS as $k => $label): ?>
    <a class="chip<?= $k === $sort ? ' on' : '' ?>" href="<?= h(akv_idea_url(['sort' => $k, 'status' => $status])) ?>"><?= h($label) ?></a>
  <?php endforeach; ?>
</nav>
<nav class="tabs-row small" aria-label="Stav">
  <?php foreach (['open' => '💡 Otevřené', 'all' => 'Všechny'] + array_map(fn($s) => $s[1] . ' ' . $s[0], AKV_IDEA_STATUS) as $k => $label): ?>
    <a class="chip<?= $k === $status ? ' on' : '' ?>" href="<?= h(akv_idea_url(['sort' => $sort, 'status' => $k])) ?>"><?= h($label) ?></a>
  <?php endforeach; ?>
</nav>

<div class="ideas">
  <?php if (!$ideas): ?>
    <div class="card"><p>Zatím tu nic není – buď první, kdo přidá nápad! 🐟 Stačí <a href="/akvarko/stazeni">stáhnout appku</a>.</p></div>
  <?php endif; ?>
  <?php foreach ($ideas as $i): ?>
    <a class="card idea lift" href="/akvarko/napady/<?= (int)$i['id'] ?>">
      <div class="vote" title="Počet lajků"><span>❤️</span><?= (int)$i['votes'] ?></div>
      <div>
        <h3><?= h($i['title']) ?></h3>
        <?php if (trim($i['body']) !== ''): ?><p><?= h($i['body']) ?></p><?php endif; ?>
        <div class="meta"><?= akv_status_pill($i['status']) ?> · 💬 <?= (int)$i['comments'] ?> · <?= h($i['public_name']) ?> · <?= h(akv_ago($i['created_at'])) ?></div>
      </div>
    </a>
  <?php endforeach; ?>
</div>
<?php endif;
akv_page_end();
