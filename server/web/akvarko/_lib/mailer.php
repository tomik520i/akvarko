<?php
declare(strict_types=1);

/*
 * Odesílání e-mailů (ověření adresy, obnova hesla) – vlastní minimální SMTP klient,
 * žádné knihovny navíc: STARTTLS (nebo SSL na portu 465) + AUTH LOGIN, čistý text v UTF-8.
 *
 * Konfigurace v akv_config()['mail']:
 *   host, port (587), user, password_file (heslo se čte ze souboru, nikdy se nevypisuje),
 *   from, from_name, volitelně helo (výchozí opicebot.cz).
 * Testovací domény (*.test, *.invalid, example.com/org/net) se neposílají – jen řádek do error_logu.
 */

const AKV_SMTP_TIMEOUT = 15;

function akv_mail(string $to, string $subject, string $text): bool
{
    $to = trim($to);
    if ($to === '' || preg_match('/[\r\n<>]/', $to) || !filter_var($to, FILTER_VALIDATE_EMAIL)) {
        error_log('[akvarko mail] invalid recipient, not sent');
        return false;
    }

    if (akv_mail_is_test_address($to)) {
        // pro testy: odkazy z textu do logu, ať jde ověření/obnovu vyzkoušet bez skutečné schránky
        preg_match_all('#https?://\S+#', $text, $m);
        error_log('[akvarko mail] test address, not sent: to=' . $to . ' subject="' . str_replace(["\r", "\n"], ' ', $subject) . '"'
            . ($m[0] ? ' links=' . implode(' ', $m[0]) : ''));
        return true;
    }

    $c = null;
    try {
        $c = akv_config()['mail'] ?? null;
    } catch (Throwable $e) {
        $c = null;
    }
    if (!is_array($c) || empty($c['host']) || empty($c['user']) || empty($c['from']) || empty($c['password_file'])) {
        error_log('[akvarko mail] mail is not configured, not sent');
        return false;
    }

    $pass = is_readable((string)$c['password_file']) ? trim((string)file_get_contents((string)$c['password_file'])) : '';
    if ($pass === '') {
        error_log('[akvarko mail] SMTP password file missing or empty, not sent');
        return false;
    }

    $from = (string)$c['from'];
    if (preg_match('/[\r\n<>]/', $from) || !filter_var($from, FILTER_VALIDATE_EMAIL)) {
        error_log('[akvarko mail] invalid sender address in config, not sent');
        return false;
    }
    $fromName = (string)($c['from_name'] ?? 'Akvárko');
    $host = (string)$c['host'];
    $port = (int)($c['port'] ?? 587);
    $helo = (string)($c['helo'] ?? 'opicebot.cz');
    $implicitTls = $port === 465 || ($c['secure'] ?? '') === 'ssl';

    $headers = [
        'Date: ' . date('r'),
        'From: ' . akv_mime_header($fromName) . ' <' . $from . '>',
        'To: <' . $to . '>',
        'Subject: ' . akv_mime_header($subject),
        'Message-ID: <' . bin2hex(random_bytes(16)) . '@opicebot.cz>',
        'MIME-Version: 1.0',
        'Content-Type: text/plain; charset=UTF-8',
        'Content-Transfer-Encoding: base64',
        'Auto-Submitted: auto-generated',
    ];
    $body = chunk_split(base64_encode(str_replace(["\r\n", "\r"], "\n", $text)), 76, "\r\n");
    $message = implode("\r\n", $headers) . "\r\n\r\n" . $body;
    // dot-stuffing (base64 tečkou nezačíná, ale pro jistotu)
    $message = preg_replace('/^\./m', '..', $message) ?? $message;

    $fp = null;
    try {
        $ctx = stream_context_create(['ssl' => [
            'peer_name'         => $host,
            'verify_peer'       => true,
            'verify_peer_name'  => true,
            'SNI_enabled'       => true,
        ]]);
        $fp = @stream_socket_client(
            ($implicitTls ? 'ssl://' : 'tcp://') . $host . ':' . $port,
            $errno,
            $errstr,
            AKV_SMTP_TIMEOUT,
            STREAM_CLIENT_CONNECT,
            $ctx
        );
        if (!$fp) {
            throw new RuntimeException("connect failed ($errno $errstr)");
        }
        stream_set_timeout($fp, AKV_SMTP_TIMEOUT);

        akv_smtp_expect($fp, 'greeting', [220]);
        akv_smtp_cmd($fp, 'EHLO ' . $helo, 'EHLO', [250]);
        if (!$implicitTls) {
            akv_smtp_cmd($fp, 'STARTTLS', 'STARTTLS', [220]);
            $crypto = STREAM_CRYPTO_METHOD_TLSv1_2_CLIENT;
            if (defined('STREAM_CRYPTO_METHOD_TLSv1_3_CLIENT')) {
                $crypto |= STREAM_CRYPTO_METHOD_TLSv1_3_CLIENT;
            }
            if (@stream_socket_enable_crypto($fp, true, $crypto) !== true) {
                throw new RuntimeException('TLS handshake failed');
            }
            akv_smtp_cmd($fp, 'EHLO ' . $helo, 'EHLO after STARTTLS', [250]);
        }
        akv_smtp_cmd($fp, 'AUTH LOGIN', 'AUTH LOGIN', [334]);
        akv_smtp_cmd($fp, base64_encode((string)$c['user']), 'AUTH user', [334]);
        akv_smtp_cmd($fp, base64_encode($pass), 'AUTH password', [235]);
        akv_smtp_cmd($fp, 'MAIL FROM:<' . $from . '>', 'MAIL FROM', [250]);
        akv_smtp_cmd($fp, 'RCPT TO:<' . $to . '>', 'RCPT TO', [250, 251]);
        akv_smtp_cmd($fp, 'DATA', 'DATA', [354]);
        akv_smtp_write($fp, $message . "\r\n.\r\n");
        akv_smtp_expect($fp, 'message body', [250]);
        try {
            akv_smtp_cmd($fp, 'QUIT', 'QUIT', [221]);
        } catch (Throwable $e) {
            // zpráva už je přijatá, na rozloučení nezáleží
        }
        fclose($fp);
        return true;
    } catch (Throwable $e) {
        if (is_resource($fp)) {
            fclose($fp);
        }
        error_log('[akvarko mail] send to ' . akv_mail_mask($to) . ' failed: ' . $e->getMessage());
        return false;
    }
}

/** Adresy, na které se nic neposílá (testy). */
function akv_mail_is_test_address(string $email): bool
{
    $domain = strtolower((string)substr((string)strrchr($email, '@'), 1));
    if ($domain === '') {
        return true;
    }
    if (str_ends_with($domain, '.test') || str_ends_with($domain, '.invalid') || $domain === 'test' || $domain === 'invalid') {
        return true;
    }
    foreach (['example.com', 'example.org', 'example.net'] as $ex) {
        if ($domain === $ex || str_ends_with($domain, '.' . $ex)) {
            return true;
        }
    }
    return false;
}

/** Adresa do logu bez prozrazení celé schránky: „j***@example.cz“. */
function akv_mail_mask(string $email): string
{
    $at = strrpos($email, '@');
    if ($at === false) {
        return '***';
    }
    return mb_substr($email, 0, 1) . '***' . substr($email, $at);
}

/** Hlavička v UTF-8 (RFC 2047, base64), rozdělená na kousky po celých znacích. */
function akv_mime_header(string $s): string
{
    $s = str_replace(["\r", "\n"], ' ', $s);
    if ($s === '') {
        return '';
    }
    $parts = [];
    $len = strlen($s);
    $pos = 0;
    while ($pos < $len) {
        $chunk = mb_strcut($s, $pos, 45, 'UTF-8');
        if ($chunk === '') {
            break;
        }
        $parts[] = '=?UTF-8?B?' . base64_encode($chunk) . '?=';
        $pos += strlen($chunk);
    }
    return implode("\r\n ", $parts);
}

/** @param resource $fp */
function akv_smtp_write($fp, string $data): void
{
    $len = strlen($data);
    $done = 0;
    while ($done < $len) {
        $n = @fwrite($fp, substr($data, $done));
        if ($n === false || $n === 0) {
            $meta = stream_get_meta_data($fp);
            throw new RuntimeException(!empty($meta['timed_out']) ? 'write timeout' : 'write failed');
        }
        $done += $n;
    }
}

/**
 * Přečte celou (i víceřádkovou) odpověď serveru: „250-…“ pokračuje, „250 …“ končí.
 * @param resource $fp
 * @return array{0: int, 1: string}
 */
function akv_smtp_read($fp): array
{
    $reply = '';
    for ($i = 0; $i < 100; $i++) {
        $line = fgets($fp, 2048);
        if ($line === false) {
            $meta = stream_get_meta_data($fp);
            throw new RuntimeException(!empty($meta['timed_out']) ? 'read timeout' : 'connection closed');
        }
        $reply .= $line;
        if (!(isset($line[3]) && $line[3] === '-')) {
            break;
        }
    }
    $code = ctype_digit(substr($reply, 0, 3)) ? (int)substr($reply, 0, 3) : 0;
    return [$code, $reply];
}

/** @param resource $fp */
function akv_smtp_expect($fp, string $step, array $codes): string
{
    [$code, $reply] = akv_smtp_read($fp);
    if (!in_array($code, $codes, true)) {
        // do logu jen krok a odpověď serveru, nikdy odeslaný příkaz (u AUTH by obsahoval přihlašovací údaje)
        $short = mb_substr(trim(preg_replace('/\s+/', ' ', $reply) ?? ''), 0, 200);
        throw new RuntimeException($step . ': unexpected reply ' . $short);
    }
    return $reply;
}

/** @param resource $fp */
function akv_smtp_cmd($fp, string $cmd, string $step, array $codes): string
{
    akv_smtp_write($fp, $cmd . "\r\n");
    return akv_smtp_expect($fp, $step, $codes);
}
