<?php
declare(strict_types=1);

/*
 * Čeština / angličtina pro web i API.
 * Pořadí: ?lang= (ruční volba, uloží se do cookie) > cookie akv_lang > hlavička X-Akv-Lang (appka)
 *         > země podle IP (CZ a SK = čeština) > jazyk prohlížeče > angličtina.
 * Texty se píšou rovnou v kódu: t('Česky', 'English').
 */
require_once __DIR__ . '/geoip.php';

const AKV_LANGS = ['cs', 'en'];

function akv_lang(): string
{
    return akv_lang_state()[0];
}

/** Odkud se jazyk vzal: manual | cookie | app | geo | browser. */
function akv_lang_source(): string
{
    return akv_lang_state()[1];
}

/** @return array{0: string, 1: string} */
function akv_lang_state(): array
{
    static $state = null;
    if ($state === null) {
        $state = akv_detect_lang();
    }
    return $state;
}

/** @return array{0: string, 1: string} jazyk a zdroj */
function akv_detect_lang(): array
{
    $q = $_GET['lang'] ?? null;
    if (is_string($q) && in_array($q, AKV_LANGS, true)) {
        akv_remember_lang($q);
        return [$q, 'manual'];
    }
    $c = $_COOKIE['akv_lang'] ?? null;
    if (is_string($c) && in_array($c, AKV_LANGS, true)) {
        return [$c, 'cookie'];
    }
    $h = strtolower(trim((string)($_SERVER['HTTP_X_AKV_LANG'] ?? '')));
    if (in_array($h, AKV_LANGS, true)) {
        return [$h, 'app'];
    }
    $cc = akv_geo_country(akv_client_ip());
    if ($cc !== null) {
        return [in_array($cc, ['CZ', 'SK'], true) ? 'cs' : 'en', 'geo'];
    }
    return [akv_lang_from_accept((string)($_SERVER['HTTP_ACCEPT_LANGUAGE'] ?? '')), 'browser'];
}

/** cs nebo sk kdekoli v Accept-Language před angličtinou = čeština. */
function akv_lang_from_accept(string $accept): string
{
    foreach (explode(',', strtolower($accept)) as $part) {
        $code = substr(trim(explode(';', $part)[0]), 0, 2);
        if ($code === 'cs' || $code === 'sk') {
            return 'cs';
        }
        if ($code === 'en') {
            return 'en';
        }
    }
    return 'en';
}

/** Ruční volba jazyka – jediná „funkční“ cookie webu (nezbytná, bez souhlasu). */
function akv_remember_lang(string $lang): void
{
    if (headers_sent()) {
        return;
    }
    setcookie('akv_lang', $lang, [
        'expires'  => time() + 365 * 86400,
        'path'     => '/akvarko/',
        'secure'   => akv_is_https(),
        'httponly' => true,
        'samesite' => 'Lax',
    ]);
}

/** Text podle jazyka. */
function t(string $cs, string $en): string
{
    return akv_lang() === 'en' ? $en : $cs;
}

/** Ikona Font Awesome (dekorativní). */
function fa(string $name, string $style = 'solid', string $extra = ''): string
{
    return '<i class="fa-' . $style . ' fa-' . $name . ($extra !== '' ? ' ' . $extra : '') . '" aria-hidden="true"></i>';
}

/** České skloňování podle počtu (1 / 2–4 / 5+), anglicky jednotné/množné. */
function akv_plural(int $n, string $one, string $few, string $many, string $enOne, string $enMany): string
{
    if (akv_lang() === 'en') {
        return $n === 1 ? $enOne : $enMany;
    }
    return $n === 1 ? $one : (($n >= 2 && $n <= 4) ? $few : $many);
}

/** Číslo s desetinnou čárkou/tečkou podle jazyka. */
function akv_num(float|int $n): string
{
    $s = rtrim(rtrim(number_format((float)$n, 1, '.', ''), '0'), '.');
    return akv_lang() === 'en' ? $s : str_replace('.', ',', $s);
}

/** Datum pro lidi (Praha). */
function akv_date_h(?string $dt, bool $time = true): string
{
    if ($dt === null) {
        return '–';
    }
    $ts = strtotime($dt . ' UTC');
    if (akv_lang() === 'en') {
        return date($time ? 'j M Y, H:i' : 'j M Y', $ts);
    }
    return date($time ? 'j. n. Y H:i' : 'j. n. Y', $ts);
}

/** Název skupiny druhů v aktuálním jazyce. */
function akv_group_name(string $cz): string
{
    static $en = [
        'Živorodky' => 'Livebearers',
        'Tetry' => 'Tetras',
        'Kaprovité' => 'Barbs, danios & rasboras',
        'Labyrintky' => 'Labyrinth fish',
        'Cichlidy' => 'Cichlids',
        'Sumci a dno' => 'Catfish & bottom dwellers',
        'Studenovodní a ostatní' => 'Coldwater & others',
        'Bezobratlí' => 'Invertebrates',
        'Mořské ryby' => 'Marine fish',
        'Mořští bezobratlí' => 'Marine invertebrates',
    ];
    return akv_lang() === 'en' ? ($en[$cz] ?? $cz) : $cz;
}

/** Jméno druhu v aktuálním jazyce (komunitní druhy nemusí mít anglický název). */
function akv_species_name(array $s): string
{
    $cz = (string)($s['cz'] ?? $s['id'] ?? '');
    $en = trim((string)($s['en'] ?? ''));
    return akv_lang() === 'en' && $en !== '' ? $en : $cz;
}

/** Odkaz na stejnou stránku v jiném jazyce. */
function akv_lang_url(string $lang): string
{
    $path = strtok((string)($_SERVER['REQUEST_URI'] ?? '/akvarko/'), '?') ?: '/akvarko/';
    $q = $_GET;
    $q['lang'] = $lang;
    return $path . '?' . http_build_query($q);
}

/** Relativní čas („před 5 min“ / „5 min ago“). */
function akv_ago(string $dt): string
{
    $d = time() - strtotime($dt . ' UTC');
    return match (true) {
        $d < 3600    => t('před ' . max(1, intdiv($d, 60)) . ' min', max(1, intdiv($d, 60)) . ' min ago'),
        $d < 86400   => t('před ' . intdiv($d, 3600) . ' h', intdiv($d, 3600) . ' h ago'),
        $d < 172800  => t('včera', 'yesterday'),
        $d < 2592000 => t('před ' . intdiv($d, 86400) . ' dny', intdiv($d, 86400) . ' days ago'),
        default      => akv_date_h($dt, false),
    };
}
