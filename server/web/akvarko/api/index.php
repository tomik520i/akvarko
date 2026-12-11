<?php
declare(strict_types=1);

// Akvárko REST API  –  /akvarko/api/v1/...
// Uživatel: hlavička  Authorization: Bearer <token>
// Admin:    hlavička  X-Admin-Token: <token>

require dirname(__DIR__) . '/_lib/bootstrap.php';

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
        fail('bad_json', 400, 'Neplatný JSON.');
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
            fail('unauthorized', 401, 'Chybí přihlášení.');
        }
        return null;
    }
    $st = akv_db()->prepare('SELECT * FROM users WHERE token_hash = ?');
    $st->execute([akv_hash_token(strtolower($m[1]))]);
    $u = $st->fetch();
    if (!$u) {
        if ($required) {
            fail('unauthorized', 401, 'Neplatné přihlášení.');
        }
        return null;
    }
    if ((int)$u['is_banned'] === 1) {
        fail('banned', 403, 'Účet je zablokovaný.');
    }
    return $u;
}

function current_admin(bool $required = true): ?array
{
    $tok = trim(header_value('X-Admin-Token') ?? '');
    if (!preg_match('/^[a-f0-9]{64}$/i', $tok)) {
        if ($required) {
            fail('admin_unauthorized', 401, 'Chybí admin přihlášení.');
        }
        return null;
    }
    $db = akv_db();
    $st = $db->prepare('SELECT a.*, t.id AS token_id FROM admin_tokens t JOIN admins a ON a.id = t.admin_id WHERE t.token_hash = ?');
    $st->execute([akv_hash_token(strtolower($tok))]);
    $a = $st->fetch();
    if (!$a) {
        if ($required) {
            fail('admin_unauthorized', 401, 'Neplatné admin přihlášení.');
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
    ];
}

// ---------------------------------------------------------------- routing

$method = $_SERVER['REQUEST_METHOD'] ?? 'GET';
$route = trim((string)($_GET['r'] ?? ($_SERVER['PATH_INFO'] ?? '')), '/');
$parts = $route === '' ? [] : explode('/', $route);

if ($method === 'OPTIONS') {
    out(['ok' => true]);
}
if (($parts[0] ?? '') !== 'v1') {
    fail('not_found', 404, 'Neznámá verze API.');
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
            fail('rate_limited', 429, 'Příliš mnoho registrací, zkus to později.');
        }
        $b = body_json();
        $token = akv_new_token();
        $name = akv_random_name();
        $db->prepare('INSERT INTO users (public_name, token_hash, source, device_model, android_version, app_version, created_ip, created_at, last_seen_at)
                      VALUES (?, ?, "app", ?, ?, ?, ?, ?, ?)')
           ->execute([
               $name,
               akv_hash_token($token),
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
                fail('bad_name', 422, 'Jméno musí mít 3–30 znaků (písmena, čísla, mezera, _ . -).');
            }
            $db->prepare('UPDATE users SET public_name = ? WHERE id = ?')->execute([$name, $u['id']]);
            $u['public_name'] = $name;
        }
        $appVersion = akv_clean_text((string)($_GET['app_version'] ?? ''), 20);
        $db->prepare('UPDATE users SET last_seen_at = ?, app_version = COALESCE(NULLIF(?, ""), app_version) WHERE id = ?')
           ->execute([akv_now_utc(), $appVersion, $u['id']]);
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
            fail('empty', 422, 'Zpráva je prázdná.');
        }
        if (!akv_rate_ok('msg', 'u' . $u['id'], 15, 3600)) {
            fail('rate_limited', 429, 'Moc zpráv za hodinu, zkus to prosím později.');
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
            ];
        }
        $res['version'] = akv_version_info();
        out($res);
    }

    // ------------------------------------------------------------ admin
    if ($path === 'admin/login' && $method === 'POST') {
        $ip = akv_client_ip();
        if (!akv_rate_ok('admin_login', $ip, 10, 900)) {
            fail('rate_limited', 429, 'Příliš mnoho pokusů, počkej 15 minut.');
        }
        $b = body_json();
        $st = $db->prepare('SELECT * FROM admins WHERE username = ?');
        $st->execute([(string)($b['username'] ?? '')]);
        $a = $st->fetch();
        if (!$a || !password_verify((string)($b['password'] ?? ''), $a['password_hash'])) {
            fail('bad_login', 401, 'Špatné jméno nebo heslo.');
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
            fail('not_found', 404, 'Vlákno neexistuje.');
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
                fail('empty', 422, 'Zpráva je prázdná.');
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

    fail('not_found', 404, 'Neznámý endpoint.');
} catch (Throwable $e) {
    error_log('[akvarko api] ' . $e->getMessage() . ' @ ' . $e->getFile() . ':' . $e->getLine());
    fail('server_error', 500, 'Chyba serveru.');
}
