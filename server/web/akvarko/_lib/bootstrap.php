<?php
declare(strict_types=1);

// Společné jádro pro API, web i admin.

date_default_timezone_set('Europe/Prague');

const AKV_PRIVATE_CONFIG = '/var/www/akvarko-private/config.php';

function akv_config(): array
{
    static $cfg = null;
    if ($cfg === null) {
        $file = getenv('AKV_CONFIG') ?: AKV_PRIVATE_CONFIG;
        if (!is_file($file)) {
            throw new RuntimeException('Chybí konfigurace ' . $file);
        }
        $cfg = require $file;
    }
    return $cfg;
}

/** Veřejná adresa webu bez lomítka na konci (odkazy v e-mailech a z appky). */
function akv_base_url(): string
{
    $c = akv_config();
    return rtrim((string)($c['base_url'] ?? $c['public_url'] ?? 'https://opicebot.cz/akvarko'), '/');
}

function akv_db(): PDO
{
    static $pdo = null;
    if ($pdo === null) {
        $c = akv_config();
        $pdo = new PDO($c['db_dsn'], $c['db_user'], $c['db_pass'], [
            PDO::ATTR_ERRMODE            => PDO::ERRMODE_EXCEPTION,
            PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
            PDO::ATTR_EMULATE_PREPARES   => false,
        ]);
        $pdo->exec("SET time_zone = '+00:00'");
    }
    return $pdo;
}

/** Skutečná IP klienta (za HAProxy na .200). */
function akv_client_ip(): string
{
    $remote = $_SERVER['REMOTE_ADDR'] ?? '0.0.0.0';
    $trusted = akv_config()['trusted_proxies'] ?? [];
    if (in_array($remote, $trusted, true) && !empty($_SERVER['HTTP_X_FORWARDED_FOR'])) {
        $parts = array_map('trim', explode(',', $_SERVER['HTTP_X_FORWARDED_FOR']));
        $ip = end($parts);
        if (filter_var($ip, FILTER_VALIDATE_IP)) {
            return $ip;
        }
    }
    return $remote;
}

/** Přišel požadavek přes HTTPS? (TLS končí na HAProxy, ten dál posílá jen HTTPS provoz.) */
function akv_is_https(): bool
{
    if (!empty($_SERVER['HTTPS']) && $_SERVER['HTTPS'] !== 'off') {
        return true;
    }
    $remote = $_SERVER['REMOTE_ADDR'] ?? '';
    return in_array($remote, akv_config()['trusted_proxies'] ?? [], true) && $remote !== '127.0.0.1';
}

function akv_session_start(string $name): void
{
    session_name($name);
    session_set_cookie_params([
        'path'     => '/akvarko/',
        'httponly' => true,
        'samesite' => 'Lax',
        'secure'   => akv_is_https(),
    ]);
    session_start();
}

function akv_now_utc(): string
{
    return gmdate('Y-m-d H:i:s');
}

/** DATETIME z DB (UTC) -> ISO 8601. */
function akv_iso(?string $dt): ?string
{
    if ($dt === null) {
        return null;
    }
    return gmdate('Y-m-d\TH:i:s\Z', strtotime($dt . ' UTC'));
}

/** Lidský čas pro web (Praha). */
function akv_human(?string $dt): string
{
    if ($dt === null) {
        return '–';
    }
    $ts = strtotime($dt . ' UTC');
    return date('j. n. Y H:i', $ts);
}

function akv_new_token(): string
{
    return bin2hex(random_bytes(32));
}

function akv_hash_token(string $token): string
{
    return hash('sha256', $token);
}

/**
 * Rate-limit: vrátí false, pokud už subjekt v okně vyčerpal limit.
 * Úspěšné volání se rovnou započítá.
 */
function akv_rate_ok(string $bucket, string $subject, int $max, int $windowSeconds): bool
{
    $db = akv_db();
    $since = gmdate('Y-m-d H:i:s', time() - $windowSeconds);
    $st = $db->prepare('SELECT COUNT(*) FROM rate_events WHERE bucket = ? AND subject = ? AND created_at > ?');
    $st->execute([$bucket, $subject, $since]);
    if ((int)$st->fetchColumn() >= $max) {
        return false;
    }
    $db->prepare('INSERT INTO rate_events (bucket, subject, created_at) VALUES (?, ?, ?)')
       ->execute([$bucket, $subject, akv_now_utc()]);
    // úklid starých záznamů (občas)
    if (random_int(1, 50) === 1) {
        $db->prepare('DELETE FROM rate_events WHERE created_at < ?')
           ->execute([gmdate('Y-m-d H:i:s', time() - 86400 * 2)]);
    }
    return true;
}

function akv_random_name(string $lang = 'cs'): string
{
    if ($lang === 'en') {
        $adj = ['Curious', 'Speedy', 'Blue', 'Lazy', 'Happy', 'Quiet', 'Golden', 'Playful', 'Sleepy', 'Brave',
                'Rainbow', 'Hungry', 'Clever', 'Shy', 'Shiny', 'Calm', 'Striped', 'Spotted', 'Silver', 'Lucky'];
        $noun = ['Neon', 'Angel', 'Betta', 'Guppy', 'Barb', 'Rasbora', 'Tetra', 'Molly', 'Swordtail',
                 'Shrimp', 'Gourami', 'Danio', 'Goldfish', 'Loach', 'Axolotl'];
        return $adj[random_int(0, count($adj) - 1)] . $noun[random_int(0, count($noun) - 1)] . random_int(1000, 9999);
    }
    $adj = ['Zvědavá', 'Rychlá', 'Modrá', 'Líná', 'Veselá', 'Tichá', 'Zlatá', 'Hravá', 'Ospalá', 'Odvážná',
            'Duhová', 'Mlsná', 'Bystrá', 'Plachá', 'Třpytivá', 'Hladová', 'Klidná', 'Pruhovaná', 'Tečkovaná', 'Stříbrná'];
    $noun = ['Neonka', 'Skalára', 'Bojovnice', 'Gupka', 'Parmička', 'Razbora', 'Tetra', 'Molly', 'Mečovka',
             'Krevetka', 'Gurama', 'Danio', 'Duhovka', 'Závojnatka', 'Sekavka'];
    return $adj[random_int(0, count($adj) - 1)] . $noun[random_int(0, count($noun) - 1)] . random_int(1000, 9999);
}

const AKV_KINDS = ['napad' => 'Nápad', 'chyba' => 'Chyba', 'dotaz' => 'Dotaz', 'jine' => 'Jiné'];

function akv_clean_text(string $s, int $max): string
{
    $s = str_replace("\r\n", "\n", $s);
    $s = preg_replace('/[^\P{C}\n\t]/u', '', $s) ?? '';
    $s = trim($s);
    if (mb_strlen($s) > $max) {
        $s = mb_substr($s, 0, $max);
    }
    return $s;
}

function h(?string $s): string
{
    return htmlspecialchars((string)$s, ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8');
}

/** Aktuální verze APK (download/version.json). */
function akv_version_info(): ?array
{
    $f = dirname(__DIR__) . '/download/version.json';
    if (!is_file($f)) {
        return null;
    }
    $j = json_decode((string)file_get_contents($f), true);
    return is_array($j) ? $j : null;
}
