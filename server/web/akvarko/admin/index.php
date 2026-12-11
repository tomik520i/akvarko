<?php
declare(strict_types=1);

// Webový admin Akvárka – schránka zpráv.
// /akvarko/admin/            -> seznam konverzací
// /akvarko/admin/?u=123      -> konverzace s uživatelem 123

require dirname(__DIR__) . '/_lib/bootstrap.php';

akv_session_start('akv_admin');
header('X-Frame-Options: DENY');
header('Cache-Control: no-store');
header('X-Robots-Tag: noindex');

$db = akv_db();
$flash = null;

function csrf(): string
{
    if (empty($_SESSION['csrf'])) {
        $_SESSION['csrf'] = bin2hex(random_bytes(16));
    }
    return $_SESSION['csrf'];
}

function csrf_ok(): bool
{
    return hash_equals(csrf(), (string)($_POST['csrf'] ?? ''));
}

function admin_page_start(string $title): void
{
    ?><!DOCTYPE html>
<html lang="cs"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="robots" content="noindex">
<title><?= h($title) ?> · Akvárko admin</title>
<link rel="icon" href="/akvarko/assets/logo.svg" type="image/svg+xml">
<link rel="stylesheet" href="/akvarko/assets/style.css?v=1"></head><body>
<header class="top"><a class="brand" href="/akvarko/admin/"><img src="/akvarko/assets/logo.svg" alt="" width="32" height="32"> Akvárko admin</a>
<?php if (!empty($_SESSION['admin_id'])): ?>
<nav><a href="/akvarko/admin/">Schránka</a><a href="/akvarko/" target="_blank">Web</a>
<form method="post" style="display:inline"><input type="hidden" name="csrf" value="<?= h(csrf()) ?>"><input type="hidden" name="action" value="logout">
<button class="btn small secondary" type="submit">Odhlásit (<?= h($_SESSION['admin_name'] ?? '') ?>)</button></form></nav>
<?php endif; ?>
</header><main><?php
}

function admin_page_end(): void
{
    echo '</main></body></html>';
}

$action = (string)($_POST['action'] ?? '');

// ---------------------------------------------------------------- přihlášení
if ($action === 'login') {
    if (!csrf_ok()) {
        $flash = ['err', 'Formulář vypršel, zkus to znovu.'];
    } elseif (!akv_rate_ok('admin_login', akv_client_ip(), 10, 900)) {
        $flash = ['err', 'Příliš mnoho pokusů, počkej 15 minut.'];
    } else {
        $st = $db->prepare('SELECT * FROM admins WHERE username = ?');
        $st->execute([(string)($_POST['username'] ?? '')]);
        $a = $st->fetch();
        if ($a && password_verify((string)($_POST['password'] ?? ''), $a['password_hash'])) {
            session_regenerate_id(true);
            $_SESSION['admin_id'] = (int)$a['id'];
            $_SESSION['admin_name'] = $a['username'];
            $_SESSION['csrf'] = bin2hex(random_bytes(16));
            $db->prepare('UPDATE admins SET last_login_at = ? WHERE id = ?')->execute([akv_now_utc(), $a['id']]);
            header('Location: /akvarko/admin/');
            exit;
        }
        $flash = ['err', 'Špatné jméno nebo heslo.'];
    }
}

if (empty($_SESSION['admin_id'])) {
    admin_page_start('Přihlášení');
    ?>
    <h1>Přihlášení</h1>
    <?php if ($flash): ?><div class="flash <?= h($flash[0]) ?>"><?= h($flash[1]) ?></div><?php endif; ?>
    <form method="post" class="card" style="max-width:420px">
      <input type="hidden" name="csrf" value="<?= h(csrf()) ?>"><input type="hidden" name="action" value="login">
      <label for="u">Jméno</label><input id="u" type="text" name="username" autocomplete="username" required>
      <label for="p">Heslo</label><input id="p" type="password" name="password" autocomplete="current-password" required>
      <p style="margin-top:18px"><button class="btn" type="submit">Přihlásit</button></p>
    </form>
    <?php
    admin_page_end();
    exit;
}

$adminId = (int)$_SESSION['admin_id'];

// ---------------------------------------------------------------- akce
if ($action !== '' && $action !== 'login') {
    if (!csrf_ok()) {
        $flash = ['err', 'Formulář vypršel, zkus to znovu.'];
    } else {
        $uid = (int)($_POST['user_id'] ?? 0);
        switch ($action) {
            case 'logout':
                $_SESSION = [];
                session_destroy();
                header('Location: /akvarko/admin/');
                exit;
            case 'reply':
                $body = akv_clean_text((string)($_POST['body'] ?? ''), 4000);
                if ($body !== '') {
                    $db->prepare('INSERT INTO messages (user_id, sender, admin_id, body, created_at) VALUES (?, "admin", ?, ?, ?)')
                       ->execute([$uid, $adminId, $body, akv_now_utc()]);
                    $db->prepare('UPDATE messages SET read_at = ? WHERE user_id = ? AND sender = "user" AND read_at IS NULL')
                       ->execute([akv_now_utc(), $uid]);
                }
                header('Location: /akvarko/admin/?u=' . $uid . '#konec');
                exit;
            case 'unread':
                $db->prepare('UPDATE messages SET read_at = NULL WHERE id = (SELECT id FROM (SELECT MAX(id) AS id FROM messages WHERE user_id = ? AND sender = "user") t)')
                   ->execute([$uid]);
                header('Location: /akvarko/admin/');
                exit;
            case 'ban':
            case 'unban':
                $db->prepare('UPDATE users SET is_banned = ? WHERE id = ?')->execute([$action === 'ban' ? 1 : 0, $uid]);
                header('Location: /akvarko/admin/?u=' . $uid);
                exit;
            case 'delete':
                $db->prepare('DELETE FROM users WHERE id = ?')->execute([$uid]);
                header('Location: /akvarko/admin/');
                exit;
        }
    }
}

// ---------------------------------------------------------------- detail konverzace
if (isset($_GET['u'])) {
    $uid = (int)$_GET['u'];
    $st = $db->prepare('SELECT * FROM users WHERE id = ?');
    $st->execute([$uid]);
    $u = $st->fetch();
    if (!$u) {
        header('Location: /akvarko/admin/');
        exit;
    }
    // otevřením se zprávy označí jako přečtené
    $db->prepare('UPDATE messages SET read_at = ? WHERE user_id = ? AND sender = "user" AND read_at IS NULL')
       ->execute([akv_now_utc(), $uid]);
    $st = $db->prepare('SELECT * FROM messages WHERE user_id = ? ORDER BY id ASC');
    $st->execute([$uid]);
    $msgs = $st->fetchAll();

    admin_page_start($u['public_name']);
    ?>
    <p><a href="/akvarko/admin/">← Schránka</a></p>
    <h1><?= h($u['public_name']) ?> <?php if ((int)$u['is_banned']): ?><span class="tag">zablokovaný</span><?php endif; ?></h1>
    <p class="muted">
      <?= $u['source'] === 'web' ? 'Z webového formuláře' : 'Z aplikace' ?>
      · účet od <?= h(akv_human($u['created_at'])) ?>
      <?php if ($u['device_model']): ?> · <?= h($u['device_model']) ?>, Android <?= h($u['android_version']) ?><?php endif; ?>
      <?php if ($u['app_version']): ?> · appka <?= h($u['app_version']) ?><?php endif; ?>
      <?php if ($u['contact_email']): ?> · <a href="mailto:<?= h($u['contact_email']) ?>"><?= h($u['contact_email']) ?></a><?php endif; ?>
    </p>

    <div class="chat card">
      <?php foreach ($msgs as $m): ?>
        <div class="bubble <?= h($m['sender']) ?>">
          <?php if ($m['kind']): ?><span class="tag"><?= h(AKV_KINDS[$m['kind']] ?? $m['kind']) ?></span><br><?php endif; ?>
          <?= h($m['body']) ?>
          <small><?= h(akv_human($m['created_at'])) ?><?= $m['sender'] === 'admin' && $m['read_at'] ? ' · přečteno' : '' ?></small>
        </div>
      <?php endforeach; ?>
      <span id="konec"></span>
    </div>

    <?php if ($u['source'] === 'app'): ?>
      <form method="post" class="card">
        <input type="hidden" name="csrf" value="<?= h(csrf()) ?>"><input type="hidden" name="action" value="reply">
        <input type="hidden" name="user_id" value="<?= (int)$uid ?>">
        <label for="b">Odpověď (přijde uživateli jako notifikace)</label>
        <textarea id="b" name="body" required maxlength="4000"></textarea>
        <p style="margin-top:12px"><button class="btn" type="submit">Odeslat</button></p>
      </form>
    <?php else: ?>
      <div class="note">Zpráva přišla z webu – odpovědět jde jen e-mailem<?= $u['contact_email'] ? '' : ' (e-mail nevyplnil)' ?>.</div>
    <?php endif; ?>

    <form method="post" style="display:flex;gap:8px;flex-wrap:wrap">
      <input type="hidden" name="csrf" value="<?= h(csrf()) ?>"><input type="hidden" name="user_id" value="<?= (int)$uid ?>">
      <button class="btn small secondary" name="action" value="unread">Označit jako nepřečtené</button>
      <?php if ((int)$u['is_banned']): ?>
        <button class="btn small secondary" name="action" value="unban">Odblokovat</button>
      <?php else: ?>
        <button class="btn small secondary" name="action" value="ban" onclick="return confirm('Zablokovat uživatele?')">Zablokovat</button>
      <?php endif; ?>
      <button class="btn small secondary" name="action" value="delete" onclick="return confirm('Smazat uživatele i všechny zprávy? Nejde vrátit.')">Smazat konverzaci</button>
    </form>
    <?php
    admin_page_end();
    exit;
}

// ---------------------------------------------------------------- schránka
$threads = $db->query('
    SELECT u.id, u.public_name, u.source, u.contact_email, lm.body AS last_body, lm.sender AS last_sender, lm.created_at AS last_at, lm.kind,
           (SELECT COUNT(*) FROM messages x WHERE x.user_id = u.id AND x.sender = "user" AND x.read_at IS NULL) AS unread
    FROM users u
    JOIN messages lm ON lm.id = (SELECT MAX(id) FROM messages WHERE user_id = u.id)
    ORDER BY lm.id DESC LIMIT 300')->fetchAll();
$stats = $db->query('SELECT
    (SELECT COUNT(*) FROM users WHERE source = "app") AS users,
    (SELECT COUNT(*) FROM users WHERE source = "app" AND last_seen_at > UTC_TIMESTAMP() - INTERVAL 7 DAY) AS active7,
    (SELECT COUNT(*) FROM messages WHERE sender = "user" AND read_at IS NULL) AS unread')->fetch();

admin_page_start('Schránka');
?>
<h1>Schránka</h1>
<p class="muted">Instalací (účtů): <b><?= (int)$stats['users'] ?></b> · aktivních za 7 dní: <b><?= (int)$stats['active7'] ?></b>
 · nepřečtených zpráv: <b><?= (int)$stats['unread'] ?></b></p>
<?php if ($flash): ?><div class="flash <?= h($flash[0]) ?>"><?= h($flash[1]) ?></div><?php endif; ?>

<?php if (!$threads): ?>
  <div class="card"><p>Zatím žádné zprávy. 🐟</p></div>
<?php else: ?>
  <div class="card" style="padding:6px 12px">
  <table class="list">
    <?php foreach ($threads as $t): ?>
      <tr>
        <td style="width:34px"><?php if ((int)$t['unread'] > 0): ?><span class="badge"><?= (int)$t['unread'] ?></span><?php endif; ?></td>
        <td>
          <a href="/akvarko/admin/?u=<?= (int)$t['id'] ?>"><b><?= h($t['public_name']) ?></b></a>
          <?php if ($t['source'] === 'web'): ?><span class="tag">web</span><?php endif; ?>
          <?php if ($t['kind']): ?><span class="tag"><?= h(AKV_KINDS[$t['kind']] ?? '') ?></span><?php endif; ?>
          <div class="muted"><?= $t['last_sender'] === 'admin' ? 'Ty: ' : '' ?><?= h(mb_strimwidth($t['last_body'], 0, 140, '…')) ?></div>
        </td>
        <td class="muted" style="white-space:nowrap"><?= h(akv_human($t['last_at'])) ?></td>
      </tr>
    <?php endforeach; ?>
  </table>
  </div>
<?php endif; ?>
<?php
admin_page_end();
