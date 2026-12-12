<?php
declare(strict_types=1);

/*
 * Přihlášení na web:
 *  a) web ukáže 8místný kód, uživatel ho v appce potvrdí (Nastavení → Přihlásit na webu) a stránka se sama přihlásí,
 *  b) appka otevře jednorázový odkaz (platí 5 minut), který prohlížeč rovnou přihlásí,
 *  c) e-mail + heslo (jen ověřený e-mail; funkce v accounts.php, rate limit řeší ucet.php).
 * Přihlášení drží cookie akv_ws (náhodný token, v DB jen jeho otisk), platí 30 dní od poslední návštěvy.
 * Admin = běžný účet s users.is_admin = 1 (akv_web_admin()).
 */

const AKV_WS_COOKIE = 'akv_ws';
const AKV_WL_COOKIE = 'akv_wl';
const AKV_WS_DAYS = 30;
const AKV_CODE_MINUTES = 10;
const AKV_LINK_MINUTES = 5;

function akv_cookie_opts(int $expires): array
{
    return [
        'expires'  => $expires,
        'path'     => '/akvarko/',
        'secure'   => akv_is_https(),
        'httponly' => true,
        'samesite' => 'Lax',
    ];
}

/** Přihlášený uživatel webu, nebo null. Bez cookie se do databáze vůbec nesahá. */
function akv_web_user(): ?array
{
    static $done = false, $user = null;
    if ($done) {
        return $user;
    }
    $done = true;
    $tok = (string)($_COOKIE[AKV_WS_COOKIE] ?? '');
    if (!preg_match('/^[a-f0-9]{64}$/', $tok)) {
        return null;
    }
    try {
        $db = akv_db();
        $st = $db->prepare('SELECT u.*, s.id AS web_session_id, s.last_seen_at AS ws_seen
                              FROM web_sessions s JOIN users u ON u.id = s.user_id
                             WHERE s.token_hash = ? AND s.expires_at > ? AND u.is_banned = 0');
        $st->execute([akv_hash_token($tok), akv_now_utc()]);
        $u = $st->fetch() ?: null;
        if ($u && strtotime($u['ws_seen'] . ' UTC') < time() - 600) {
            // posuvná platnost – stačí obnovit jednou za 10 minut
            $db->prepare('UPDATE web_sessions SET last_seen_at = ?, expires_at = ? WHERE id = ?')
               ->execute([akv_now_utc(), gmdate('Y-m-d H:i:s', time() + AKV_WS_DAYS * 86400), $u['web_session_id']]);
            if (!headers_sent()) {
                setcookie(AKV_WS_COOKIE, $tok, akv_cookie_opts(time() + AKV_WS_DAYS * 86400));
            }
        }
        $user = $u;
    } catch (Throwable $e) {
        error_log('[akvarko web_auth] ' . $e->getMessage());
    }
    return $user;
}

/** Krátký popis prohlížeče pro potvrzení v appce („Chrome · Windows“). */
function akv_browser_info(): string
{
    $ua = (string)($_SERVER['HTTP_USER_AGENT'] ?? '');
    $browser = match (true) {
        str_contains($ua, 'Edg/')     => 'Edge',
        str_contains($ua, 'OPR/')     => 'Opera',
        str_contains($ua, 'SamsungBrowser') => 'Samsung Internet',
        str_contains($ua, 'Firefox/') => 'Firefox',
        str_contains($ua, 'Chrome/')  => 'Chrome',
        str_contains($ua, 'Safari/')  => 'Safari',
        default                       => t('prohlížeč', 'browser'),
    };
    $os = match (true) {
        str_contains($ua, 'Android')   => 'Android',
        str_contains($ua, 'iPhone'), str_contains($ua, 'iPad') => 'iOS',
        str_contains($ua, 'Windows')   => 'Windows',
        str_contains($ua, 'Mac OS X')  => 'macOS',
        str_contains($ua, 'Linux')     => 'Linux',
        default                        => '',
    };
    return $os !== '' ? "$browser · $os" : $browser;
}

/** Vytvoří přihlášení pro uživatele a nastaví cookie. */
function akv_web_login(PDO $db, int $uid, string $browser): void
{
    $tok = akv_new_token();
    $now = akv_now_utc();
    $db->prepare('INSERT INTO web_sessions (token_hash, user_id, browser_info, created_at, last_seen_at, expires_at) VALUES (?, ?, ?, ?, ?, ?)')
       ->execute([akv_hash_token($tok), $uid, mb_substr($browser, 0, 120), $now, $now, gmdate('Y-m-d H:i:s', time() + AKV_WS_DAYS * 86400)]);
    setcookie(AKV_WS_COOKIE, $tok, akv_cookie_opts(time() + AKV_WS_DAYS * 86400));
    // úklid starých kódů a přihlášení
    $db->prepare('DELETE FROM web_login_codes WHERE expires_at < ?')->execute([gmdate('Y-m-d H:i:s', time() - 86400)]);
    $db->prepare('DELETE FROM web_sessions WHERE expires_at < ?')->execute([$now]);
}

function akv_web_logout(PDO $db, bool $everywhere): void
{
    $u = akv_web_user();
    if ($u) {
        if ($everywhere) {
            $db->prepare('DELETE FROM web_sessions WHERE user_id = ?')->execute([$u['id']]);
        } else {
            $db->prepare('DELETE FROM web_sessions WHERE id = ?')->execute([$u['web_session_id']]);
        }
    }
    setcookie(AKV_WS_COOKIE, '', akv_cookie_opts(time() - 3600));
}

/** Tajemství tohohle prohlížeče – jen on si může vyzvednout přihlášení k „svému“ kódu. */
function akv_browser_secret(): string
{
    $s = (string)($_COOKIE[AKV_WL_COOKIE] ?? '');
    if (!preg_match('/^[a-f0-9]{64}$/', $s)) {
        $s = akv_new_token();
        setcookie(AKV_WL_COOKIE, $s, akv_cookie_opts(0));
        $_COOKIE[AKV_WL_COOKIE] = $s;
    }
    return $s;
}

/** Nový 8místný kód pro tenhle prohlížeč (starý nevyužitý kód prohlížeče se zruší). */
function akv_new_login_code(PDO $db): array
{
    $browserHash = akv_hash_token(akv_browser_secret());
    $db->prepare('DELETE FROM web_login_codes WHERE browser_hash = ? AND used_at IS NULL')->execute([$browserHash]);
    for ($i = 0; $i < 5; $i++) {
        $code = str_pad((string)random_int(0, 99999999), 8, '0', STR_PAD_LEFT);
        try {
            $db->prepare('INSERT INTO web_login_codes (code_hash, kind, browser_hash, browser_info, country, created_at, expires_at)
                          VALUES (?, "code", ?, ?, ?, ?, ?)')
               ->execute([akv_hash_token($code), $browserHash, akv_browser_info(), akv_geo_country(akv_client_ip()),
                   akv_now_utc(), gmdate('Y-m-d H:i:s', time() + AKV_CODE_MINUTES * 60)]);
            return ['code' => $code, 'expires' => time() + AKV_CODE_MINUTES * 60];
        } catch (PDOException $e) {
            // kolize kódu – zkusit jiný
        }
    }
    throw new RuntimeException('login code');
}

/** Normalizace kódu zadaného v appce („1234 5678“ → „12345678“). */
function akv_norm_code(string $code): string
{
    return preg_replace('/\D+/', '', $code) ?? '';
}

/**
 * Stav kódu tohoto prohlížeče: 'wait' | 'ok' (právě přihlášeno) | 'expired'.
 */
function akv_poll_login_code(PDO $db): string
{
    $s = (string)($_COOKIE[AKV_WL_COOKIE] ?? '');
    if (!preg_match('/^[a-f0-9]{64}$/', $s)) {
        return 'expired';
    }
    $st = $db->prepare('SELECT * FROM web_login_codes WHERE browser_hash = ? AND kind = "code" AND used_at IS NULL ORDER BY id DESC LIMIT 1');
    $st->execute([akv_hash_token($s)]);
    $c = $st->fetch();
    if (!$c || strtotime($c['expires_at'] . ' UTC') < time()) {
        return 'expired';
    }
    if ($c['user_id'] === null) {
        return 'wait';
    }
    $upd = $db->prepare('UPDATE web_login_codes SET used_at = ? WHERE id = ? AND used_at IS NULL');
    $upd->execute([akv_now_utc(), $c['id']]);
    if ($upd->rowCount() !== 1) {
        return 'expired';
    }
    akv_web_login($db, (int)$c['user_id'], (string)$c['browser_info']);
    return 'ok';
}

/** Jednorázový odkaz z appky → přihlášení. */
function akv_use_login_link(PDO $db, string $token): bool
{
    if (!preg_match('/^[a-f0-9]{64}$/', $token)) {
        return false;
    }
    $st = $db->prepare('SELECT * FROM web_login_codes WHERE code_hash = ? AND kind = "link" AND used_at IS NULL AND expires_at > ?');
    $st->execute([akv_hash_token($token), akv_now_utc()]);
    $c = $st->fetch();
    if (!$c || $c['user_id'] === null) {
        return false;
    }
    $upd = $db->prepare('UPDATE web_login_codes SET used_at = ? WHERE id = ? AND used_at IS NULL');
    $upd->execute([akv_now_utc(), $c['id']]);
    if ($upd->rowCount() !== 1) {
        return false;
    }
    akv_web_login($db, (int)$c['user_id'], akv_browser_info());
    return true;
}

/**
 * CSRF token pro formuláře webu. Přihlášený: vázaný na přihlášení.
 * Nepřihlášený (přihlášení heslem, registrace, zapomenuté heslo): vázaný na tajemství prohlížeče (cookie akv_wl),
 * proto se musí zavolat ještě před výpisem stránky (může nastavit cookie).
 */
function akv_web_csrf(): string
{
    $u = akv_web_user();
    if ($u) {
        $tok = (string)($_COOKIE[AKV_WS_COOKIE] ?? '');
        return hash_hmac('sha256', 'csrf|' . $u['web_session_id'], $tok);
    }
    if (headers_sent() && !preg_match('/^[a-f0-9]{64}$/', (string)($_COOKIE[AKV_WL_COOKIE] ?? ''))) {
        return '';
    }
    return hash_hmac('sha256', 'csrf-anon', akv_browser_secret());
}

function akv_web_csrf_ok(): bool
{
    $c = akv_web_csrf();
    return $c !== '' && hash_equals($c, (string)($_POST['csrf'] ?? ''));
}

/** Přihlášený admin webu (běžný účet s is_admin = 1), nebo null. */
function akv_web_admin(): ?array
{
    $u = akv_web_user();
    return ($u && (int)($u['is_admin'] ?? 0) === 1) ? $u : null;
}

/** Kam po přihlášení: jediná povolená hodnota ?next= je „admin“ (žádné otevřené přesměrování). */
function akv_web_next(): string
{
    $n = $_POST['next'] ?? $_GET['next'] ?? '';
    return $n === 'admin' ? 'admin' : '';
}

function akv_web_after_login_url(): string
{
    return akv_web_next() === 'admin' ? '/akvarko/admin/' : '/akvarko/ucet';
}
