<?php
declare(strict_types=1);
require __DIR__ . '/_lib/bootstrap.php';
require __DIR__ . '/_lib/layout.php';
require __DIR__ . '/_lib/ideas.php';
require __DIR__ . '/_lib/community.php';

header('Cache-Control: no-store');
header('X-Frame-Options: DENY');

try {
    $db = akv_db();
} catch (Throwable $e) {
    error_log('[akvarko ucet] ' . $e->getMessage());
    akv_page_start(t('Můj účet', 'My account'), 'ucet');
    echo '<h1>' . t('Můj účet', 'My account') . '</h1><div class="note">' . t('Účty se právě připravují, zkus to prosím za chvíli.', 'Accounts are being prepared, please try again shortly.') . '</div>';
    akv_page_end();
    exit;
}

// jednorázový odkaz z appky
if (isset($_GET['t'])) {
    akv_lang(); // případné ?lang= z appky se uloží do cookie ještě před přesměrováním
    $ok = akv_use_login_link($db, (string)$_GET['t']);
    header('Location: /akvarko/ucet' . ($ok ? '' : '?link=bad'), true, 303);
    exit;
}

$method = $_SERVER['REQUEST_METHOD'] ?? 'GET';
$action = (string)($_POST['action'] ?? '');

// stránka se ptá, jestli už appka kód potvrdila
if ($method === 'POST' && $action === 'poll') {
    header('Content-Type: application/json; charset=utf-8');
    echo json_encode(['state' => akv_poll_login_code($db)]);
    exit;
}
if ($method === 'POST' && $action === 'check') {
    $state = akv_poll_login_code($db);
    header('Location: /akvarko/ucet' . ($state === 'ok' ? '' : '?wait=1'), true, 303);
    exit;
}
if ($method === 'POST' && in_array($action, ['logout', 'logout_all'], true)) {
    if (akv_web_csrf_ok()) {
        akv_web_logout($db, $action === 'logout_all');
        header('Location: /akvarko/ucet?bye=1', true, 303);
    } else {
        header('Location: /akvarko/ucet', true, 303);
    }
    exit;
}

$user = akv_web_user();

// ---------------------------------------------------------------- nepřihlášený: kód pro appku
if (!$user) {
    $code = null;
    if (akv_rate_ok('web_code', akv_client_ip(), 40, 3600)) {
        $code = akv_new_login_code($db);
    }
    akv_page_start(t('Přihlášení přes appku', 'Sign in with the app'), 'ucet', true, ['ucet.js']);
    ?>
<h1><?= fa('right-to-bracket') ?> <?= t('Přihlášení přes appku', 'Sign in with the app') ?></h1>
<?php if (isset($_GET['bye'])): ?><div class="flash ok"><?= t('Odhlášeno. Měj se!', 'Signed out. See you!') ?></div><?php endif; ?>
<?php if (isset($_GET['link'])): ?><div class="flash err"><?= t('Odkaz z appky už neplatí (platí 5 minut a jen jednou). Přihlas se kódem níže.', 'The link from the app has expired (valid for 5 minutes, once). Sign in with the code below.') ?></div><?php endif; ?>
<p class="lead"><?= t(
    'Na webu používáš stejný účet jako v appce – bez hesla a bez e-mailu. Uvidíš tu přehled svých akvárií, nápadů a příspěvků do komunitní mapy.',
    'On the web you use the same account as in the app – no password, no e-mail. You’ll see an overview of your aquariums, ideas and community map contributions.'
) ?></p>

<?php if ($code): ?>
<div class="card login-card" data-expires="<?= (int)$code['expires'] ?>">
  <div class="login-code" aria-label="<?= h(t('Přihlašovací kód', 'Sign-in code')) ?>"><?= h(substr($code['code'], 0, 4)) ?><span></span><?= h(substr($code['code'], 4)) ?></div>
  <ol class="steps compact">
    <li><?= t('Otevři v telefonu <b>Akvárko</b>.', 'Open <b>Akvárko</b> on your phone.') ?></li>
    <li><?= t('Jdi do <b>Nastavení → Komunitní mapa a web → Zadat kód</b>.', 'Go to <b>Settings → Community map &amp; web → Enter code</b>.') ?></li>
    <li><?= t('Zadej kód a potvrď. Tahle stránka se přihlásí sama.', 'Enter the code and confirm. This page signs in by itself.') ?></li>
  </ol>
  <p class="login-wait" aria-live="polite"><span class="spinner" aria-hidden="true"></span> <span data-wait-text><?= t('Čekám na potvrzení v appce…', 'Waiting for confirmation in the app…') ?></span> <span class="muted" data-countdown></span></p>
  <form method="post" class="nojs-check">
    <input type="hidden" name="action" value="check">
    <button class="btn small secondary" type="submit"><?= fa('rotate') ?> <?= t('Už jsem kód potvrdil(a)', 'I’ve confirmed the code') ?></button>
  </form>
  <p class="muted" style="font-size:13px;margin-top:14px"><?= fa('shield-halved') ?> <?= t(
      'Kód platí 10 minut a jen pro tenhle prohlížeč. Nikomu ho nediktuj – kdo by ho potvrdil ve své appce, přihlásil by tenhle prohlížeč do svého účtu.',
      'The code is valid for 10 minutes and only for this browser. Don’t read it out to anyone – whoever confirms it in their app signs this browser into their account.'
  ) ?></p>
</div>
<?php else: ?>
<div class="flash err"><?= t('Moc pokusů o přihlášení z téhle sítě. Zkus to prosím za hodinu.', 'Too many sign-in attempts from this network. Please try again in an hour.') ?></div>
<?php endif; ?>

<div class="grid">
  <div class="card"><h3><?= fa('mobile-screen') ?> <?= t('Jsi na telefonu?', 'On your phone?') ?></h3><p><?= t(
      'V appce v <b>Nastavení</b> klepni na <b>Otevřít můj přehled</b> – prohlížeč se přihlásí sám, bez kódu.',
      'In the app’s <b>Settings</b> tap <b>Open my overview</b> – the browser signs in by itself, no code needed.'
  ) ?></p></div>
  <div class="card"><h3><?= fa('download') ?> <?= t('Ještě nemáš appku?', 'Don’t have the app yet?') ?></h3><p><?= t(
      'Účet se vytvoří sám při prvním spuštění appky. <a href="/akvarko/stazeni">Stáhnout pro Android</a>',
      'The account is created automatically when you first open the app. <a href="/akvarko/stazeni">Download for Android</a>'
  ) ?></p></div>
</div>
<?php
    akv_page_end();
    exit;
}

// ---------------------------------------------------------------- přihlášený: přehled
$uid = (int)$user['id'];
$species = [];
foreach (json_decode((string)@file_get_contents(__DIR__ . '/media/species.json'), true) ?: [] as $s) {
    $species[$s['id']] = $s;
}
$spName = fn(string $id) => isset($species[$id]) ? akv_species_name($species[$id]) : $id;

$st = $db->prepare('SELECT * FROM user_aquariums WHERE user_id = ? ORDER BY name');
$st->execute([$uid]);
$aquariums = $st->fetchAll();
$stock = [];
if ($aquariums) {
    $in = implode(',', array_map(fn($a) => (int)$a['id'], $aquariums));
    foreach ($db->query("SELECT * FROM user_stock WHERE aquarium_id IN ($in) ORDER BY count DESC") as $r) {
        $stock[(int)$r['aquarium_id']][] = $r;
    }
}
$st = $db->prepare('SELECT * FROM ideas WHERE user_id = ? ORDER BY created_at DESC LIMIT 50');
$st->execute([$uid]);
$ideas = $st->fetchAll();
$q = fn(string $sql) => (function () use ($db, $sql, $uid) {
    $s = $db->prepare($sql);
    $s->execute([$uid]);
    return (int)$s->fetchColumn();
})();
$votesGiven = $q('SELECT COUNT(*) FROM idea_votes WHERE user_id = ?');
$commentsGiven = $q('SELECT COUNT(*) FROM idea_comments WHERE user_id = ? AND is_hidden = 0');
$st = $db->prepare('SELECT species_id, temper FROM species_temper_votes WHERE user_id = ? ORDER BY updated_at DESC');
$st->execute([$uid]);
$tempers = $st->fetchAll();
$st = $db->prepare('SELECT species_a, species_b, rating FROM pair_ratings WHERE user_id = ? ORDER BY updated_at DESC');
$st->execute([$uid]);
$ratings = $st->fetchAll();
$st = $db->prepare('SELECT sender, body, created_at FROM messages WHERE user_id = ? ORDER BY id DESC LIMIT 4');
$st->execute([$uid]);
$messages = array_reverse($st->fetchAll());
$st = $db->prepare('SELECT browser_info, last_seen_at, id FROM web_sessions WHERE user_id = ? AND expires_at > ? ORDER BY last_seen_at DESC');
$st->execute([$uid, akv_now_utc()]);
$sessions = $st->fetchAll();

$levels = [
    'OK'   => ['ok', 'circle-check', t('V pohodě', 'All good')],
    'WARN' => ['warn', 'triangle-exclamation', t('Pozor', 'Caution')],
    'BAD'  => ['bad', 'ban', t('Problém', 'Problem')],
];
$temperLabel = ['calm' => t('klidný', 'calm'), 'semi' => t('občas agresivní', 'sometimes aggressive'), 'aggressive' => t('agresivní', 'aggressive')];
$ratingLabel = [1 => ['good', 'thumbs-up', t('v pohodě', 'fine')], 0 => ['mixed', 'scale-unbalanced', t('občas potíže', 'some trouble')], -1 => ['bad', 'thumbs-down', t('špatná zkušenost', 'bad experience')]];
$csrf = akv_web_csrf();

akv_page_start(t('Můj účet', 'My account'), 'ucet', false);
?>
<section class="acc-head card">
  <span class="ico big"><?= fa('circle-user') ?></span>
  <div class="acc-who">
    <h1><?= h($user['public_name']) ?></h1>
    <p class="muted"><?= t('Účet z appky od', 'App account since') ?> <?= h(akv_date_h($user['created_at'], false)) ?><?= $user['app_version'] ? ' · Akvárko ' . h($user['app_version']) : '' ?></p>
  </div>
  <form method="post" class="acc-out">
    <input type="hidden" name="csrf" value="<?= h($csrf) ?>">
    <button class="btn small secondary" name="action" value="logout" type="submit"><?= fa('right-from-bracket') ?> <?= t('Odhlásit', 'Sign out') ?></button>
  </form>
</section>

<div class="facts acc-stats">
  <div class="card"><b><?= count($aquariums) ?></b><span class="muted"><?= akv_plural(count($aquariums), 'akvárium na webu', 'akvária na webu', 'akvárií na webu', 'aquarium on the web', 'aquariums on the web') ?></span></div>
  <div class="card"><b><?= count($ideas) ?></b><span class="muted"><?= akv_plural(count($ideas), 'nápad', 'nápady', 'nápadů', 'idea', 'ideas') ?></span></div>
  <div class="card"><b><?= $votesGiven ?></b><span class="muted"><?= akv_plural($votesGiven, 'lajk', 'lajky', 'lajků', 'like given', 'likes given') ?></span></div>
  <div class="card"><b><?= count($tempers) + count($ratings) ?></b><span class="muted"><?= t('hodnocení v mapě', 'map ratings') ?></span></div>
</div>

<h2><?= fa('fish') ?><?= t('Moje akvária', 'My aquariums') ?></h2>
<?php if (!$user['web_sync'] && !$aquariums): ?>
  <div class="card">
    <p><?= t(
        'Akvária máš uložená jen v telefonu. Jestli je chceš vidět i tady, zapni v appce <b>Nastavení → Zobrazovat akvária na webu</b>. Appka je pak při každé změně nahraje – a vypnutím je zase smažeš.',
        'Your aquariums are stored only on your phone. To see them here too, turn on <b>Settings → Show my tanks on the web</b> in the app. The app then uploads them after every change – and turning it off deletes them again.'
    ) ?></p>
  </div>
<?php elseif (!$aquariums): ?>
  <div class="card"><p><?= t('Zatím žádná nahraná akvária – otevři appku, ať se synchronizují.', 'No uploaded aquariums yet – open the app so they sync.') ?></p></div>
<?php else: ?>
<div class="grid acc-tanks">
  <?php foreach ($aquariums as $a):
      $items = $stock[(int)$a['id']] ?? [];
      $lvl = $levels[$a['level'] ?? ''] ?? null;
      $similar = $items ? akv_comm_similar($db, array_column($items, 'species_id'), $uid) : null;
      $animals = array_sum(array_map(fn($r) => (int)$r['count'], $items)); ?>
    <article class="card tank">
      <header>
        <h3><?= h($a['name']) ?></h3>
        <?php if ($lvl): ?><span class="lvl-pill <?= $lvl[0] ?>"><?= fa($lvl[1]) ?> <?= h($lvl[2]) ?></span><?php endif; ?>
      </header>
      <p class="muted tank-meta">
        <?= fa('droplet') ?> <?= (int)$a['volume_l'] ?> l ·
        <?= $a['water_type'] === 'COLD' ? t('studená voda', 'cold water') : t('tropická', 'tropical') ?>
        <?= $a['target_temp'] !== null ? ' · ' . fa('temperature-half') . ' ' . h(akv_num((float)$a['target_temp'])) . ' °C' : '' ?>
        · <?= $animals ?> <?= akv_plural($animals, 'obyvatel', 'obyvatelé', 'obyvatel', 'animal', 'animals') ?>
      </p>
      <?php if ($items): ?>
        <ul class="stock">
          <?php foreach ($items as $r): ?>
            <li><img src="/akvarko/media/species/<?= h($r['species_id']) ?>.webp" alt="" width="40" height="30" loading="lazy"><span><?= h($spName($r['species_id'])) ?></span><b>× <?= (int)$r['count'] ?></b></li>
          <?php endforeach; ?>
        </ul>
      <?php endif; ?>
      <div class="tank-feed">
        <span><?= fa('clock') ?> <?= t('Naposledy krmeno', 'Last fed') ?>: <b><?= $a['last_fed_at'] ? h(akv_ago($a['last_fed_at'])) : '–' ?></b></span>
        <span><?= fa('fire') ?> <?= t('Série', 'Streak') ?>: <b><?= (int)$a['streak_days'] ?> <?= akv_plural((int)$a['streak_days'], 'den', 'dny', 'dní', 'day', 'days') ?></b></span>
        <span><?= fa('shrimp') ?> <?= t('Za 30 dní', 'Last 30 days') ?>: <b><?= (int)$a['feeds_30d'] ?>×</b></span>
      </div>
      <?php if ($similar): ?>
        <p class="tank-comm"><?= fa('users') ?>
          <?php if ($similar['users_similar'] !== null): ?>
            <?= t(
                'Podobnou osádku má dalších <b>' . $similar['users_similar'] . '</b> lidí' . ($similar['users_exact'] ? ', stejné druhy <b>' . $similar['users_exact'] . '</b>.' : '.'),
                '<b>' . $similar['users_similar'] . '</b> other people keep a similar mix' . ($similar['users_exact'] ? ', <b>' . $similar['users_exact'] . '</b> the same species.' : '.')
            ) ?>
            <?php if ($similar['additions']): ?>
              <br><span class="muted"><?= t('Často k tomu mají', 'They often add') ?>: <?= h(implode(', ', array_map(fn($x) => $spName($x['id']), array_slice($similar['additions'], 0, 4)))) ?></span>
            <?php endif; ?>
          <?php else: ?>
            <span class="muted"><?= t('Podobnou osádku zatím nemají aspoň 3 další lidé.', 'Fewer than 3 other people keep a similar mix so far.') ?></span>
          <?php endif; ?>
        </p>
      <?php endif; ?>
      <p class="muted" style="font-size:12px;margin:8px 0 0"><?= t('Aktualizováno', 'Updated') ?> <?= h(akv_ago($a['updated_at'])) ?></p>
    </article>
  <?php endforeach; ?>
</div>
<?php endif; ?>
<p class="muted acc-share">
  <?= fa($user['web_sync'] ? 'eye' : 'eye-slash') ?> <?= $user['web_sync'] ? t('Akvária na webu: zapnuto.', 'Aquariums on the web: on.') : t('Akvária na webu: vypnuto.', 'Aquariums on the web: off.') ?>
  &nbsp;<?= fa($user['share_stats'] ? 'diagram-project' : 'user-lock') ?> <?= $user['share_stats'] ? t('Přispíváš anonymně do <a href="/akvarko/mapa">komunitní mapy</a>.', 'You contribute anonymously to the <a href="/akvarko/mapa">community map</a>.') : t('Do komunitní mapy nepřispíváš (zapneš v Nastavení appky).', 'You don’t contribute to the community map (turn it on in the app’s Settings).') ?>
</p>

<div class="grid acc-cols">
  <section class="card">
    <h3><?= fa('lightbulb') ?> <?= t('Moje nápady', 'My ideas') ?></h3>
    <?php if (!$ideas): ?>
      <p class="muted"><?= t('Zatím žádné. Nápad přidáš v appce v záložce <b>Komunita</b>.', 'None yet. Post an idea in the app’s <b>Community</b> tab.') ?></p>
    <?php else: ?>
      <ul class="acc-list">
        <?php foreach ($ideas as $i): ?>
          <li><a href="/akvarko/napady/<?= (int)$i['id'] ?>"><?= h($i['title']) ?></a>
            <span class="muted"><?= fa('heart') ?> <?= (int)$i['votes'] ?> · <?= fa('comment', 'regular') ?> <?= (int)$i['comments'] ?> · <?= h(akv_idea_status_label($i['status'])) ?><?= $i['is_hidden'] ? ' · ' . t('skryto', 'hidden') : '' ?></span></li>
        <?php endforeach; ?>
      </ul>
    <?php endif; ?>
    <p class="muted" style="font-size:13px"><?= t('Komentářů celkem', 'Comments in total') ?>: <?= $commentsGiven ?></p>
  </section>

  <section class="card">
    <h3><?= fa('diagram-project') ?> <?= t('Moje hodnocení v mapě', 'My map ratings') ?></h3>
    <?php if (!$tempers && !$ratings): ?>
      <p class="muted"><?= t('Zatím nic. V appce u druhu ohodnoť, jestli je u tebe klidný, a jak se snáší s ostatními.', 'Nothing yet. In the app, rate on a species page whether it’s calm for you and how it gets along with others.') ?></p>
    <?php else: ?>
      <ul class="acc-list">
        <?php foreach ($tempers as $tv): ?>
          <li><a href="/akvarko/mapa#<?= h($tv['species_id']) ?>"><?= h($spName($tv['species_id'])) ?></a> <span class="muted">– <?= h($temperLabel[$tv['temper']] ?? $tv['temper']) ?></span></li>
        <?php endforeach; ?>
        <?php foreach ($ratings as $r): $rl = $ratingLabel[(int)$r['rating']] ?? $ratingLabel[0]; ?>
          <li><a href="/akvarko/mapa#<?= h($r['species_a']) ?>"><?= h($spName($r['species_a'])) ?></a> + <a href="/akvarko/mapa#<?= h($r['species_b']) ?>"><?= h($spName($r['species_b'])) ?></a>
            <span class="exp-<?= $rl[0] ?>"><?= fa($rl[1]) ?> <?= h($rl[2]) ?></span></li>
        <?php endforeach; ?>
      </ul>
    <?php endif; ?>
    <p class="muted" style="font-size:13px"><?= t('Ostatní vidí jen anonymní součty.', 'Others only see anonymous totals.') ?></p>
  </section>

  <section class="card">
    <h3><?= fa('envelope') ?> <?= t('Zprávy s adminem', 'Messages with the admin') ?></h3>
    <?php if (!$messages): ?>
      <p class="muted"><?= t('Žádné zprávy. Napsat můžeš v appce: Komunita → Napiš nám.', 'No messages. Write in the app: Community → Write to us.') ?></p>
    <?php else: ?>
      <ul class="acc-msgs">
        <?php foreach ($messages as $m): ?>
          <li class="<?= $m['sender'] === 'admin' ? 'from-admin' : 'from-me' ?>"><b><?= $m['sender'] === 'admin' ? fa('crown') . ' Admin' : t('Ty', 'You') ?></b> <span class="muted"><?= h(akv_ago($m['created_at'])) ?></span><p><?= nl2br(h(mb_strimwidth($m['body'], 0, 300, '…'))) ?></p></li>
        <?php endforeach; ?>
      </ul>
      <p class="muted" style="font-size:13px"><?= t('Celou konverzaci a odpověď najdeš v appce.', 'The whole conversation and replying is in the app.') ?></p>
    <?php endif; ?>
  </section>

  <section class="card">
    <h3><?= fa('shield-halved') ?> <?= t('Přihlášení na webu', 'Web sign-ins') ?></h3>
    <ul class="acc-list">
      <?php foreach ($sessions as $s): ?>
        <li><?= fa('display') ?> <?= h($s['browser_info'] ?: '?') ?><?= (int)$s['id'] === (int)$user['web_session_id'] ? ' <b>(' . t('tenhle', 'this one') . ')</b>' : '' ?> <span class="muted">– <?= h(akv_ago($s['last_seen_at'])) ?></span></li>
      <?php endforeach; ?>
    </ul>
    <form method="post">
      <input type="hidden" name="csrf" value="<?= h($csrf) ?>">
      <button class="btn small secondary" name="action" value="logout_all" type="submit"><?= fa('power-off') ?> <?= t('Odhlásit všude', 'Sign out everywhere') ?></button>
    </form>
    <p class="muted" style="font-size:13px"><?= t('Účet a všechna data smažeš v appce: Nastavení → Smazat účet.', 'Delete the account and all data in the app: Settings → Delete account.') ?></p>
  </section>
</div>
<?php
akv_page_end();
