<?php
declare(strict_types=1);

// Akvárko REST API  –  /akvarko/api/v1/...
// Uživatel: hlavička  Authorization: Bearer <token>
// Admin:    hlavička  X-Admin-Token: <token>

require dirname(__DIR__) . '/_lib/bootstrap.php';
require dirname(__DIR__) . '/_lib/i18n.php';
require dirname(__DIR__) . '/_lib/ideas.php';
require dirname(__DIR__) . '/_lib/community.php';
require dirname(__DIR__) . '/_lib/web_auth.php';

header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: no-store');

function out(array $data, int $code = 200): never
{
    http_response_code($code);
    echo json_encode($data, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

function fail(string $error, int $code = 400, string $message = ''): never
{
    out(['ok' => false, 'error' => $error, 'message' => $message], $code);
}

function body_json(): array
{
    $raw = file_get_contents('php://input') ?: '';
    if ($raw === '') {
        return [];
    }
    $j = json_decode($raw, true);
    if (!is_array($j)) {
        fail('bad_json', 400, t('Neplatný JSON.', 'Invalid JSON.'));
    }
    return $j;
}

function header_value(string $name): ?string
{
    $key = 'HTTP_' . strtoupper(str_replace('-', '_', $name));
    return $_SERVER[$key] ?? ($_SERVER['REDIRECT_' . $key] ?? null);
}

function current_user(bool $required = true): ?array
{
    $auth = header_value('Authorization') ?? '';
    if (!preg_match('/^Bearer\s+([a-f0-9]{64})$/i', trim($auth), $m)) {
        if ($required) {
            fail('unauthorized', 401, t('Chybí přihlášení.', 'Not signed in.'));
        }
        return null;
    }
    $st = akv_db()->prepare('SELECT * FROM users WHERE token_hash = ?');
    $st->execute([akv_hash_token(strtolower($m[1]))]);
    $u = $st->fetch();
    if (!$u) {
        if ($required) {
            fail('unauthorized', 401, t('Neplatné přihlášení.', 'Invalid sign-in.'));
        }
        return null;
    }
    if ((int)$u['is_banned'] === 1) {
        fail('banned', 403, t('Účet je zablokovaný.', 'This account is blocked.'));
    }
    return $u;
}

function current_admin(bool $required = true): ?array
{
    $tok = trim(header_value('X-Admin-Token') ?? '');
    if (!preg_match('/^[a-f0-9]{64}$/i', $tok)) {
        if ($required) {
            fail('admin_unauthorized', 401, t('Chybí admin přihlášení.', 'Admin sign-in missing.'));
        }
        return null;
    }
    $db = akv_db();
    $st = $db->prepare('SELECT a.*, t.id AS token_id FROM admin_tokens t JOIN admins a ON a.id = t.admin_id WHERE t.token_hash = ?');
    $st->execute([akv_hash_token(strtolower($tok))]);
    $a = $st->fetch();
    if (!$a) {
        if ($required) {
            fail('admin_unauthorized', 401, t('Neplatné admin přihlášení.', 'Invalid admin sign-in.'));
        }
        return null;
    }
    $db->prepare('UPDATE admin_tokens SET last_used_at = ? WHERE id = ?')->execute([akv_now_utc(), $a['token_id']]);
    return $a;
}

function msg_out(array $m): array
{
    return [
        'id'         => (int)$m['id'],
        'user_id'    => (int)$m['user_id'],
        'sender'     => $m['sender'],
        'kind'       => $m['kind'],
        'body'       => $m['body'],
        'created_at' => akv_iso($m['created_at']),
        'read_at'    => akv_iso($m['read_at']),
    ];
}

function user_out(array $u): array
{
    return [
        'id'          => (int)$u['id'],
        'name'        => $u['public_name'],
        'source'      => $u['source'],
        'created_at'  => akv_iso($u['created_at']),
        'share_stats' => (bool)($u['share_stats'] ?? false),
        'web_sync'    => (bool)($u['web_sync'] ?? false),
    ];
}

function idea_out(array $r, array $voted = [], ?array $u = null): array
{
    return [
        'id'               => (int)$r['id'],
        'title'            => $r['title'],
        'body'             => $r['body'],
        'status'           => $r['status'],
        'admin_note'       => $r['admin_note'],
        'votes'            => (int)$r['votes'],
        'comments'         => (int)$r['comments'],
        'author'           => $r['public_name'],
        'mine'             => $u !== null && (int)$r['user_id'] === (int)$u['id'],
        'voted'            => isset($voted[(int)$r['id']]),
        'hidden'           => (bool)$r['is_hidden'],
        'created_at'       => akv_iso($r['created_at']),
        'last_activity_at' => akv_iso($r['last_activity_at']),
    ];
}

function comment_out(array $c, ?array $u = null): array
{
    $isAdmin = $c['user_id'] === null;
    return [
        'id'         => (int)$c['id'],
        'idea_id'    => (int)$c['idea_id'],
        'body'       => $c['is_system'] ? akv_idea_system_text((string)$c['body']) : $c['body'],
        'author'     => $isAdmin ? 'Admin' : ($c['public_name'] ?? '?'),
        'is_admin'   => $isAdmin,
        'is_system'  => (bool)$c['is_system'],
        'mine'       => $u !== null && !$isAdmin && (int)$c['user_id'] === (int)$u['id'],
        'hidden'     => (bool)$c['is_hidden'],
        'created_at' => akv_iso($c['created_at']),
    ];
}

/** Na které z nápadů už uživatel dal lajk: [idea_id => true]. */
function ideas_voted(PDO $db, ?array $u, array $ids): array
{
    if ($u === null || !$ids) {
        return [];
    }
    $in = implode(',', array_map('intval', $ids));
    $st = $db->prepare("SELECT idea_id FROM idea_votes WHERE user_id = ? AND idea_id IN ($in)");
    $st->execute([$u['id']]);
    return array_fill_keys(array_map('intval', $st->fetchAll(PDO::FETCH_COLUMN)), true);
}

/** Detail nápadu i s komentáři – odpověď většiny akcí nad nápadem. */
function idea_detail(PDO $db, int $id, ?array $u, ?array $a): never
{
    $i = akv_idea_get($db, $id);
    if (!$i || ($i['is_hidden'] && !$a)) {
        fail('not_found', 404, t('Nápad neexistuje nebo byl skrytý.', 'This idea doesn’t exist or was hidden.'));
    }
    out([
        'ok'       => true,
        'idea'     => idea_out($i, ideas_voted($db, $u, [$id]), $u),
        'comments' => array_map(fn($c) => comment_out($c, $u), akv_idea_comments($db, $id, (bool)$a)),
    ]);
}

// ---------------------------------------------------------------- routing

$method = $_SERVER['REQUEST_METHOD'] ?? 'GET';
$route = trim((string)($_GET['r'] ?? ($_SERVER['PATH_INFO'] ?? '')), '/');
$parts = $route === '' ? [] : explode('/', $route);

if ($method === 'OPTIONS') {
    out(['ok' => true]);
}
if (($parts[0] ?? '') !== 'v1') {
    fail('not_found', 404, t('Neznámá verze API.', 'Unknown API version.'));
}
array_shift($parts);
$path = implode('/', $parts);

// --- veřejné, bez databáze
if ($method === 'GET' && $path === 'ping') {
    out(['ok' => true, 'time' => gmdate('c')]);
}
if ($method === 'GET' && $path === 'version') {
    out(['ok' => true, 'version' => akv_version_info()]);
}

try {
    $db = akv_db();

    // --- registrace anonymního účtu
    if ($method === 'POST' && $path === 'register') {
        $ip = akv_client_ip();
        if (!akv_rate_ok('register', $ip, 20, 3600)) {
            fail('rate_limited', 429, t('Příliš mnoho registrací, zkus to později.', 'Too many registrations, try again later.'));
        }
        $b = body_json();
        $token = akv_new_token();
        $name = akv_random_name(akv_lang());
        $db->prepare('INSERT INTO users (public_name, token_hash, source, lang, device_model, android_version, app_version, created_ip, created_at, last_seen_at)
                      VALUES (?, ?, "app", ?, ?, ?, ?, ?, ?, ?)')
           ->execute([
               $name,
               akv_hash_token($token),
               akv_lang(),
               akv_clean_text((string)($b['device_model'] ?? ''), 100) ?: null,
               akv_clean_text((string)($b['android_version'] ?? ''), 20) ?: null,
               akv_clean_text((string)($b['app_version'] ?? ''), 20) ?: null,
               $ip,
               akv_now_utc(),
               akv_now_utc(),
           ]);
        $id = (int)$db->lastInsertId();
        out(['ok' => true, 'token' => $token, 'user' => ['id' => $id, 'name' => $name, 'source' => 'app']]);
    }

    // --- můj účet
    if ($path === 'me') {
        $u = current_user();
        if ($method === 'POST') {
            $b = body_json();
            $name = akv_clean_text((string)($b['name'] ?? ''), 40);
            if (!preg_match('/^[\p{L}\p{N}_ .-]{3,30}$/u', $name)) {
                fail('bad_name', 422, t('Jméno musí mít 3–30 znaků (písmena, čísla, mezera, _ . -).', 'The name must have 3–30 characters (letters, digits, space, _ . -).'));
            }
            $db->prepare('UPDATE users SET public_name = ? WHERE id = ?')->execute([$name, $u['id']]);
            $u['public_name'] = $name;
        }
        $appVersion = akv_clean_text((string)($_GET['app_version'] ?? ''), 20);
        $db->prepare('UPDATE users SET last_seen_at = ?, app_version = COALESCE(NULLIF(?, ""), app_version), lang = ? WHERE id = ?')
           ->execute([akv_now_utc(), $appVersion, akv_lang_source() === 'app' ? akv_lang() : $u['lang'], $u['id']]);
        out(['ok' => true, 'user' => user_out($u)]);
    }

    // --- smazání účtu (i se zprávami)
    if ($method === 'POST' && $path === 'me/delete') {
        $u = current_user();
        $db->prepare('DELETE FROM users WHERE id = ?')->execute([$u['id']]);
        out(['ok' => true]);
    }

    // --- zprávy uživatele (jeho vlákno s adminem)
    if ($path === 'messages' && $method === 'GET') {
        $u = current_user();
        $after = max(0, (int)($_GET['after'] ?? 0));
        $st = $db->prepare('SELECT * FROM messages WHERE user_id = ? AND id > ? ORDER BY id ASC LIMIT 500');
        $st->execute([$u['id'], $after]);
        out(['ok' => true, 'messages' => array_map('msg_out', $st->fetchAll())]);
    }

    if ($path === 'messages' && $method === 'POST') {
        $u = current_user();
        $b = body_json();
        $body = akv_clean_text((string)($b['body'] ?? ''), 4000);
        $kind = (string)($b['kind'] ?? 'jine');
        if (!array_key_exists($kind, AKV_KINDS)) {
            $kind = 'jine';
        }
        if (mb_strlen($body) < 2) {
            fail('empty', 422, t('Zpráva je prázdná.', 'The message is empty.'));
        }
        if (!akv_rate_ok('msg', 'u' . $u['id'], 15, 3600)) {
            fail('rate_limited', 429, t('Moc zpráv za hodinu, zkus to prosím později.', 'Too many messages this hour, please try again later.'));
        }
        $appVersion = akv_clean_text((string)($b['app_version'] ?? ''), 20) ?: null;
        $db->prepare('INSERT INTO messages (user_id, sender, kind, body, app_version, created_at) VALUES (?, "user", ?, ?, ?, ?)')
           ->execute([$u['id'], $kind, $body, $appVersion, akv_now_utc()]);
        $id = (int)$db->lastInsertId();
        $st = $db->prepare('SELECT * FROM messages WHERE id = ?');
        $st->execute([$id]);
        out(['ok' => true, 'message' => msg_out($st->fetch())]);
    }

    if ($path === 'messages/read' && $method === 'POST') {
        $u = current_user();
        $b = body_json();
        $upTo = (int)($b['up_to'] ?? PHP_INT_MAX);
        $db->prepare('UPDATE messages SET read_at = ? WHERE user_id = ? AND sender = "admin" AND read_at IS NULL AND id <= ?')
           ->execute([akv_now_utc(), $u['id'], $upTo]);
        out(['ok' => true]);
    }

    // --- poll pro worker na pozadí: nové zprávy pro uživatele i admina jedním dotazem
    if ($path === 'poll' && $method === 'GET') {
        $res = ['ok' => true];
        $u = current_user(false);
        if ($u) {
            $after = max(0, (int)($_GET['user_after'] ?? 0));
            $st = $db->prepare('SELECT * FROM messages WHERE user_id = ? AND sender = "admin" AND id > ? ORDER BY id ASC LIMIT 50');
            $st->execute([$u['id'], $after]);
            $res['user'] = ['messages' => array_map('msg_out', $st->fetchAll())];
            // komentáře a změny stavu u mých nápadů (od ostatních)
            // ideas_after chybí = appka se teprve inicializuje (dostane jen ..._max)
            if (isset($_GET['ideas_after'])) {
                $ideasAfter = max(0, (int)$_GET['ideas_after']);
                $st = $db->prepare('SELECT c.*, u.public_name, i.title AS idea_title FROM idea_comments c
                                    JOIN ideas i ON i.id = c.idea_id LEFT JOIN users u ON u.id = c.user_id
                                    WHERE i.user_id = ? AND (c.user_id IS NULL OR c.user_id <> ?) AND c.is_hidden = 0 AND c.id > ?
                                    ORDER BY c.id ASC LIMIT 20');
                $st->execute([$u['id'], $u['id'], $ideasAfter]);
                $res['user']['idea_comments'] = array_map(fn($c) => comment_out($c) + ['idea_title' => $c['idea_title']], $st->fetchAll());
            }
            $res['user']['idea_comments_max'] = (int)$db->query('SELECT COALESCE(MAX(id), 0) FROM idea_comments')->fetchColumn();
            $db->prepare('UPDATE users SET last_seen_at = ? WHERE id = ?')->execute([akv_now_utc(), $u['id']]);
        }
        $a = current_admin(false);
        if ($a) {
            $after = max(0, (int)($_GET['admin_after'] ?? 0));
            $st = $db->prepare('SELECT m.*, u.public_name FROM messages m JOIN users u ON u.id = m.user_id
                                WHERE m.sender = "user" AND m.id > ? ORDER BY m.id ASC LIMIT 50');
            $st->execute([$after]);
            $rows = $st->fetchAll();
            $unread = (int)$db->query('SELECT COUNT(*) FROM messages WHERE sender = "user" AND read_at IS NULL')->fetchColumn();
            $res['admin'] = [
                'messages' => array_map(fn($m) => msg_out($m) + ['user_name' => $m['public_name']], $rows),
                'unread'   => $unread,
                'ideas_max' => (int)$db->query('SELECT COALESCE(MAX(id), 0) FROM ideas')->fetchColumn(),
            ];
            if (isset($_GET['admin_ideas_after'])) {
                $ideasAfter = max(0, (int)$_GET['admin_ideas_after']);
                $st = $db->prepare('SELECT i.*, u.public_name FROM ideas i JOIN users u ON u.id = i.user_id WHERE i.id > ? ORDER BY i.id ASC LIMIT 20');
                $st->execute([$ideasAfter]);
                $res['admin']['ideas'] = array_map(fn($r) => idea_out($r), $st->fetchAll());
            }
        }
        $res['version'] = akv_version_info();
        out($res);
    }

    // ------------------------------------------------------------ nápady (komunitní fórum)
    if ($path === 'ideas' && $method === 'GET') {
        $u = current_user(false);
        $a = current_admin(false);
        $rows = akv_ideas_list(
            $db,
            (string)($_GET['sort'] ?? 'top'),
            (string)($_GET['status'] ?? 'open'),
            akv_clean_text((string)($_GET['q'] ?? ''), 80),
            (bool)$a,
            (int)($_GET['limit'] ?? 50),
            (int)($_GET['offset'] ?? 0),
        );
        $voted = ideas_voted($db, $u, array_column($rows, 'id'));
        out(['ok' => true, 'ideas' => array_map(fn($r) => idea_out($r, $voted, $u), $rows)]);
    }

    if ($path === 'ideas' && $method === 'POST') {
        $u = current_user();
        $b = body_json();
        $title = akv_clean_text((string)($b['title'] ?? ''), 100);
        $body = akv_clean_text((string)($b['body'] ?? ''), 2000);
        if (mb_strlen($title) < 4) {
            fail('short_title', 422, t('Napiš nápad aspoň pár slovy (nadpis min. 4 znaky).', 'Describe your idea in a few words (title at least 4 characters).'));
        }
        // stejný nadpis už tu je -> raději lajk
        $st = $db->prepare('SELECT id FROM ideas WHERE title = ? AND is_hidden = 0 LIMIT 1');
        $st->execute([$title]);
        if ($dup = $st->fetchColumn()) {
            out(['ok' => false, 'error' => 'duplicate', 'message' => t('Takový nápad už tu je – dej mu lajk.', 'This idea already exists – give it a like.'), 'idea_id' => (int)$dup], 409);
        }
        if (!akv_rate_ok('idea_h', 'u' . $u['id'], 5, 3600) || !akv_rate_ok('idea_d', 'u' . $u['id'], 15, 86400)) {
            fail('rate_limited', 429, t('Dnes už jsi přidal(a) hodně nápadů, zkus to prosím později.', 'You’ve posted a lot of ideas today, please try again later.'));
        }
        $now = akv_now_utc();
        $db->prepare('INSERT INTO ideas (user_id, title, body, created_at, last_activity_at) VALUES (?, ?, ?, ?, ?)')
           ->execute([$u['id'], $title, $body, $now, $now]);
        $id = (int)$db->lastInsertId();
        // autor dává svému nápadu automaticky první lajk
        $db->prepare('INSERT INTO idea_votes (idea_id, user_id, created_at) VALUES (?, ?, ?)')->execute([$id, $u['id'], $now]);
        akv_idea_recount($db, $id);
        idea_detail($db, $id, $u, null);
    }

    if (preg_match('#^ideas/(\d+)$#', $path, $m) && $method === 'GET') {
        idea_detail($db, (int)$m[1], current_user(false), current_admin(false));
    }

    if (preg_match('#^ideas/(\d+)/vote$#', $path, $m) && $method === 'POST') {
        $u = current_user();
        $id = (int)$m[1];
        $i = akv_idea_get($db, $id);
        if (!$i || $i['is_hidden']) {
            fail('not_found', 404, t('Nápad neexistuje.', 'This idea doesn’t exist.'));
        }
        if (!akv_rate_ok('vote', 'u' . $u['id'], 300, 3600)) {
            fail('rate_limited', 429, t('Moc lajků najednou, dej si chvilku pauzu.', 'Too many likes at once, take a short break.'));
        }
        $on = (bool)(body_json()['on'] ?? true);
        if ($on) {
            $db->prepare('INSERT IGNORE INTO idea_votes (idea_id, user_id, created_at) VALUES (?, ?, ?)')->execute([$id, $u['id'], akv_now_utc()]);
        } else {
            $db->prepare('DELETE FROM idea_votes WHERE idea_id = ? AND user_id = ?')->execute([$id, $u['id']]);
        }
        akv_idea_recount($db, $id);
        $votes = (int)$db->query('SELECT votes FROM ideas WHERE id = ' . $id)->fetchColumn();
        out(['ok' => true, 'votes' => $votes, 'voted' => $on]);
    }

    if (preg_match('#^ideas/(\d+)/comments$#', $path, $m) && $method === 'POST') {
        $a = current_admin(false);
        $u = $a ? current_user(false) : current_user();
        $id = (int)$m[1];
        $i = akv_idea_get($db, $id);
        if (!$i || ($i['is_hidden'] && !$a)) {
            fail('not_found', 404, t('Nápad neexistuje.', 'This idea doesn’t exist.'));
        }
        $body = akv_clean_text((string)(body_json()['body'] ?? ''), 1500);
        if (mb_strlen($body) < 1) {
            fail('empty', 422, t('Komentář je prázdný.', 'The comment is empty.'));
        }
        if (!$a && !akv_rate_ok('comment', 'u' . $u['id'], 20, 3600)) {
            fail('rate_limited', 429, t('Moc komentářů za hodinu, zkus to prosím později.', 'Too many comments this hour, please try again later.'));
        }
        $now = akv_now_utc();
        $db->prepare('INSERT INTO idea_comments (idea_id, user_id, admin_id, body, created_at) VALUES (?, ?, ?, ?, ?)')
           ->execute([$id, $a ? null : $u['id'], $a ? $a['id'] : null, $body, $now]);
        $db->prepare('UPDATE ideas SET last_activity_at = ? WHERE id = ?')->execute([$now, $id]);
        akv_idea_recount($db, $id);
        idea_detail($db, $id, $u, $a);
    }

    if (preg_match('#^ideas/(\d+)/delete$#', $path, $m) && $method === 'POST') {
        $a = current_admin(false);
        $u = $a ? current_user(false) : current_user();
        $i = akv_idea_get($db, (int)$m[1]);
        if (!$i) {
            fail('not_found', 404, t('Nápad neexistuje.', 'This idea doesn’t exist.'));
        }
        if (!$a && (int)$i['user_id'] !== (int)$u['id']) {
            fail('forbidden', 403, t('Smazat můžeš jen svůj nápad.', 'You can only delete your own idea.'));
        }
        $db->prepare('DELETE FROM ideas WHERE id = ?')->execute([(int)$i['id']]);
        out(['ok' => true]);
    }

    if (preg_match('#^comments/(\d+)/delete$#', $path, $m) && $method === 'POST') {
        $a = current_admin(false);
        $u = $a ? current_user(false) : current_user();
        $st = $db->prepare('SELECT * FROM idea_comments WHERE id = ?');
        $st->execute([(int)$m[1]]);
        $c = $st->fetch();
        if (!$c) {
            fail('not_found', 404, t('Komentář neexistuje.', 'This comment doesn’t exist.'));
        }
        if (!$a && ($c['user_id'] === null || (int)$c['user_id'] !== (int)$u['id'])) {
            fail('forbidden', 403, t('Smazat můžeš jen svůj komentář.', 'You can only delete your own comment.'));
        }
        $db->prepare('DELETE FROM idea_comments WHERE id = ?')->execute([(int)$c['id']]);
        akv_idea_recount($db, (int)$c['idea_id']);
        idea_detail($db, (int)$c['idea_id'], $u, $a);
    }

    // admin: stav, poznámka, skrytí nápadu
    if (preg_match('#^admin/ideas/(\d+)$#', $path, $m) && $method === 'POST') {
        $a = current_admin();
        $id = (int)$m[1];
        $i = akv_idea_get($db, $id);
        if (!$i) {
            fail('not_found', 404, t('Nápad neexistuje.', 'This idea doesn’t exist.'));
        }
        $b = body_json();
        $now = akv_now_utc();
        if (isset($b['status']) && isset(AKV_IDEA_STATUS[$b['status']]) && $b['status'] !== $i['status']) {
            $db->prepare('UPDATE ideas SET status = ?, last_activity_at = ? WHERE id = ?')->execute([$b['status'], $now, $id]);
            $db->prepare('INSERT INTO idea_comments (idea_id, admin_id, body, is_system, created_at) VALUES (?, ?, ?, 1, ?)')
               ->execute([$id, $a['id'], 'status:' . (string)$b['status'], $now]);
        }
        if (array_key_exists('admin_note', $b)) {
            $note = akv_clean_text((string)$b['admin_note'], 500);
            $db->prepare('UPDATE ideas SET admin_note = ? WHERE id = ?')->execute([$note !== '' ? $note : null, $id]);
        }
        if (array_key_exists('hidden', $b)) {
            $db->prepare('UPDATE ideas SET is_hidden = ? WHERE id = ?')->execute([$b['hidden'] ? 1 : 0, $id]);
        }
        idea_detail($db, $id, current_user(false), $a);
    }

    if (preg_match('#^admin/comments/(\d+)$#', $path, $m) && $method === 'POST') {
        $a = current_admin();
        $st = $db->prepare('SELECT idea_id FROM idea_comments WHERE id = ?');
        $st->execute([(int)$m[1]]);
        $ideaId = (int)$st->fetchColumn();
        if (!$ideaId) {
            fail('not_found', 404, t('Komentář neexistuje.', 'This comment doesn’t exist.'));
        }
        $db->prepare('UPDATE idea_comments SET is_hidden = ? WHERE id = ?')->execute([(body_json()['hidden'] ?? true) ? 1 : 0, (int)$m[1]]);
        akv_idea_recount($db, $ideaId);
        idea_detail($db, $ideaId, current_user(false), $a);
    }

    // ------------------------------------------------------------ komunitní mapa (anonymní souhrny)
    if ($path === 'sync/aquariums' && $method === 'POST') {
        $u = current_user();
        if (!akv_rate_ok('sync', 'u' . $u['id'], 120, 3600)) {
            fail('rate_limited', 429, t('Moc synchronizací, zkus to později.', 'Too many syncs, try again later.'));
        }
        $b = body_json();
        $share = !empty($b['share_stats']) ? 1 : 0;
        $web = !empty($b['web_sync']) ? 1 : 0;
        $db->prepare('UPDATE users SET share_stats = ?, web_sync = ? WHERE id = ?')->execute([$share, $web, $u['id']]);
        // bez souhlasu se nic neukládá a dřív nasdílená akvária se smažou
        $n = akv_sync_aquariums($db, (int)$u['id'], ($share || $web) ? (array)($b['aquariums'] ?? []) : []);
        out(['ok' => true, 'synced' => $n, 'share_stats' => (bool)$share, 'web_sync' => (bool)$web]);
    }

    if ($path === 'community/similar' && $method === 'POST') {
        $u = current_user(false);
        if (!akv_rate_ok('comm_similar', akv_client_ip(), 600, 3600)) {
            fail('rate_limited', 429, t('Moc dotazů, zkus to za chvíli.', 'Too many requests, try again shortly.'));
        }
        $sp = array_slice(array_values(array_filter((array)(body_json()['species'] ?? []), 'is_string')), 0, 60);
        // moje hodnocení dvojic uvnitř téhle osádky ("a|b" => 1/0/-1)
        $mine = [];
        if ($u) {
            $set = array_flip($sp);
            $st = $db->prepare('SELECT species_a, species_b, rating FROM pair_ratings WHERE user_id = ?');
            $st->execute([$u['id']]);
            foreach ($st as $r) {
                if (isset($set[$r['species_a']], $set[$r['species_b']])) {
                    $mine[$r['species_a'] . '|' . $r['species_b']] = (int)$r['rating'];
                }
            }
        }
        out(['ok' => true] + akv_comm_similar($db, $sp, $u ? (int)$u['id'] : null) + ['mine' => (object)$mine]);
    }

    if (preg_match('#^community/species/([a-z0-9-]{2,64})$#', $path, $m) && $method === 'GET') {
        if (!akv_valid_species($m[1])) {
            fail('not_found', 404, t('Neznámý druh.', 'Unknown species.'));
        }
        $u = current_user(false);
        out(['ok' => true] + akv_comm_species($db, $m[1], $u ? (int)$u['id'] : null));
    }

    if ($path === 'community/map' && $method === 'GET') {
        out(['ok' => true] + akv_comm_map($db));
    }

    if ($path === 'community/rate' && $method === 'POST') {
        $u = current_user();
        if (!akv_rate_ok('comm_rate', 'u' . $u['id'], 300, 3600)) {
            fail('rate_limited', 429, t('Moc hodnocení najednou, dej si chvilku pauzu.', 'Too many ratings at once, take a short break.'));
        }
        $b = body_json();
        $sa = $b['a'] ?? null;
        $sb = $b['b'] ?? null;
        if (!akv_valid_species($sa) || !akv_valid_species($sb) || $sa === $sb) {
            fail('bad_species', 422, t('Neznámý druh.', 'Unknown species.'));
        }
        [$x, $y] = akv_pair($sa, $sb);
        $r = $b['rating'] ?? null;
        if ($r === null) {
            $db->prepare('DELETE FROM pair_ratings WHERE user_id = ? AND species_a = ? AND species_b = ?')->execute([$u['id'], $x, $y]);
        } elseif (in_array((int)$r, [-1, 0, 1], true)) {
            $db->prepare('INSERT INTO pair_ratings (user_id, species_a, species_b, rating, updated_at) VALUES (?, ?, ?, ?, ?)
                          ON DUPLICATE KEY UPDATE rating = VALUES(rating), updated_at = VALUES(updated_at)')
               ->execute([$u['id'], $x, $y, (int)$r, akv_now_utc()]);
        } else {
            fail('bad_rating', 422, t('Neplatné hodnocení.', 'Invalid rating.'));
        }
        out(['ok' => true] + akv_comm_species($db, $sa, (int)$u['id']));
    }

    if ($path === 'community/temper' && $method === 'POST') {
        $u = current_user();
        if (!akv_rate_ok('comm_rate', 'u' . $u['id'], 300, 3600)) {
            fail('rate_limited', 429, t('Moc hodnocení najednou, dej si chvilku pauzu.', 'Too many ratings at once, take a short break.'));
        }
        $b = body_json();
        $sp = $b['species'] ?? null;
        if (!akv_valid_species($sp)) {
            fail('bad_species', 422, t('Neznámý druh.', 'Unknown species.'));
        }
        $tv = $b['temper'] ?? null;
        if ($tv === null) {
            $db->prepare('DELETE FROM species_temper_votes WHERE user_id = ? AND species_id = ?')->execute([$u['id'], $sp]);
        } elseif (in_array($tv, AKV_TEMPERS, true)) {
            $db->prepare('INSERT INTO species_temper_votes (user_id, species_id, temper, updated_at) VALUES (?, ?, ?, ?)
                          ON DUPLICATE KEY UPDATE temper = VALUES(temper), updated_at = VALUES(updated_at)')
               ->execute([$u['id'], $sp, $tv, akv_now_utc()]);
        } else {
            fail('bad_temper', 422, t('Neplatná povaha.', 'Invalid temperament.'));
        }
        out(['ok' => true] + akv_comm_species($db, $sp, (int)$u['id']));
    }

    // ------------------------------------------------------------ přihlášení na web přes appku
    if ($path === 'weblogin/code' && $method === 'POST') {
        $u = current_user();
        if (!akv_rate_ok('weblogin', 'u' . $u['id'], 20, 3600)) {
            fail('rate_limited', 429, t('Moc pokusů, zkus to za hodinu.', 'Too many attempts, try again in an hour.'));
        }
        $b = body_json();
        $code = akv_norm_code((string)($b['code'] ?? ''));
        if (strlen($code) !== 8) {
            fail('bad_code', 422, t('Kód má 8 číslic.', 'The code has 8 digits.'));
        }
        $st = $db->prepare('SELECT * FROM web_login_codes WHERE code_hash = ? AND kind = "code" AND used_at IS NULL AND user_id IS NULL AND expires_at > ?');
        $st->execute([akv_hash_token($code), akv_now_utc()]);
        $c = $st->fetch();
        if (!$c) {
            fail('bad_code', 404, t('Tenhle kód neplatí. Na webu si nech ukázat nový.', 'This code is not valid. Get a new one on the website.'));
        }
        $confirm = !empty($b['confirm']);
        if ($confirm) {
            $db->prepare('UPDATE web_login_codes SET user_id = ? WHERE id = ? AND user_id IS NULL')->execute([$u['id'], $c['id']]);
        }
        out(['ok' => true, 'confirmed' => $confirm, 'browser' => $c['browser_info'], 'country' => $c['country']]);
    }

    if ($path === 'weblogin/link' && $method === 'POST') {
        $u = current_user();
        if (!akv_rate_ok('weblogin_link', 'u' . $u['id'], 20, 3600)) {
            fail('rate_limited', 429, t('Moc pokusů, zkus to za hodinu.', 'Too many attempts, try again in an hour.'));
        }
        $tok = akv_new_token();
        $db->prepare('INSERT INTO web_login_codes (code_hash, kind, user_id, created_at, expires_at) VALUES (?, "link", ?, ?, ?)')
           ->execute([akv_hash_token($tok), $u['id'], akv_now_utc(), gmdate('Y-m-d H:i:s', time() + AKV_LINK_MINUTES * 60)]);
        $base = rtrim((string)(akv_config()['public_url'] ?? 'https://opicebot.cz/akvarko'), '/');
        out(['ok' => true, 'url' => $base . '/ucet?t=' . $tok . '&lang=' . akv_lang()]);
    }

    // ------------------------------------------------------------ admin
    if ($path === 'admin/login' && $method === 'POST') {
        $ip = akv_client_ip();
        if (!akv_rate_ok('admin_login', $ip, 10, 900)) {
            fail('rate_limited', 429, t('Příliš mnoho pokusů, počkej 15 minut.', 'Too many attempts, wait 15 minutes.'));
        }
        $b = body_json();
        $st = $db->prepare('SELECT * FROM admins WHERE username = ?');
        $st->execute([(string)($b['username'] ?? '')]);
        $a = $st->fetch();
        if (!$a || !password_verify((string)($b['password'] ?? ''), $a['password_hash'])) {
            fail('bad_login', 401, t('Špatné jméno nebo heslo.', 'Wrong name or password.'));
        }
        $token = akv_new_token();
        $label = akv_clean_text((string)($b['device'] ?? 'Android'), 100);
        $db->prepare('INSERT INTO admin_tokens (admin_id, token_hash, label, created_at) VALUES (?, ?, ?, ?)')
           ->execute([$a['id'], akv_hash_token($token), $label, akv_now_utc()]);
        $db->prepare('UPDATE admins SET last_login_at = ? WHERE id = ?')->execute([akv_now_utc(), $a['id']]);
        out(['ok' => true, 'admin_token' => $token, 'admin' => ['id' => (int)$a['id'], 'username' => $a['username']]]);
    }

    if ($path === 'admin/logout' && $method === 'POST') {
        $a = current_admin();
        $db->prepare('DELETE FROM admin_tokens WHERE id = ?')->execute([$a['token_id']]);
        out(['ok' => true]);
    }

    if ($path === 'admin/threads' && $method === 'GET') {
        current_admin();
        $rows = $db->query('
            SELECT u.id AS user_id, u.public_name, u.source, u.contact_name, u.contact_email, u.device_model,
                   u.android_version, u.app_version, u.is_banned,
                   lm.id AS last_id, lm.body AS last_body, lm.sender AS last_sender, lm.created_at AS last_at,
                   (SELECT COUNT(*) FROM messages x WHERE x.user_id = u.id AND x.sender = "user" AND x.read_at IS NULL) AS unread
            FROM users u
            JOIN messages lm ON lm.id = (SELECT MAX(id) FROM messages WHERE user_id = u.id)
            ORDER BY lm.id DESC
            LIMIT 300')->fetchAll();
        out(['ok' => true, 'threads' => array_map(fn($r) => [
            'user_id'       => (int)$r['user_id'],
            'name'          => $r['public_name'],
            'source'        => $r['source'],
            'contact_name'  => $r['contact_name'],
            'contact_email' => $r['contact_email'],
            'device'        => trim(($r['device_model'] ?? '') . ' / Android ' . ($r['android_version'] ?? '?')),
            'app_version'   => $r['app_version'],
            'banned'        => (bool)$r['is_banned'],
            'last_id'       => (int)$r['last_id'],
            'last_body'     => mb_substr($r['last_body'], 0, 200),
            'last_sender'   => $r['last_sender'],
            'last_at'       => akv_iso($r['last_at']),
            'unread'        => (int)$r['unread'],
        ], $rows)]);
    }

    if (preg_match('#^admin/threads/(\d+)(/read)?$#', $path, $m)) {
        $a = current_admin();
        $uid = (int)$m[1];
        $st = $db->prepare('SELECT * FROM users WHERE id = ?');
        $st->execute([$uid]);
        $u = $st->fetch();
        if (!$u) {
            fail('not_found', 404, t('Vlákno neexistuje.', 'This thread doesn’t exist.'));
        }
        if (!empty($m[2]) && $method === 'POST') {
            $db->prepare('UPDATE messages SET read_at = ? WHERE user_id = ? AND sender = "user" AND read_at IS NULL')
               ->execute([akv_now_utc(), $uid]);
            out(['ok' => true]);
        }
        if ($method === 'POST') {
            $b = body_json();
            $body = akv_clean_text((string)($b['body'] ?? ''), 4000);
            if (mb_strlen($body) < 1) {
                fail('empty', 422, t('Zpráva je prázdná.', 'The message is empty.'));
            }
            if ($u['source'] === 'web') {
                fail('web_thread', 422, 'Zpráva přišla z webu – odpověz e-mailem: ' . ($u['contact_email'] ?: 'bez e-mailu'));
            }
            $db->prepare('INSERT INTO messages (user_id, sender, admin_id, body, created_at) VALUES (?, "admin", ?, ?, ?)')
               ->execute([$uid, $a['id'], $body, akv_now_utc()]);
            // odpověď = přečteno
            $db->prepare('UPDATE messages SET read_at = ? WHERE user_id = ? AND sender = "user" AND read_at IS NULL')
               ->execute([akv_now_utc(), $uid]);
        }
        $after = max(0, (int)($_GET['after'] ?? 0));
        $st = $db->prepare('SELECT * FROM messages WHERE user_id = ? AND id > ? ORDER BY id ASC LIMIT 1000');
        $st->execute([$uid, $after]);
        out([
            'ok'       => true,
            'user'     => user_out($u) + [
                'contact_name'  => $u['contact_name'],
                'contact_email' => $u['contact_email'],
                'device'        => $u['device_model'],
                'android'       => $u['android_version'],
                'app_version'   => $u['app_version'],
            ],
            'messages' => array_map('msg_out', $st->fetchAll()),
        ]);
    }

    fail('not_found', 404, t('Neznámý endpoint.', 'Unknown endpoint.'));
} catch (Throwable $e) {
    error_log('[akvarko api] ' . $e->getMessage() . ' @ ' . $e->getFile() . ':' . $e->getLine());
    fail('server_error', 500, t('Chyba serveru.', 'Server error.'));
}
