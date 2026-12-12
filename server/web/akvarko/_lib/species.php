<?php
declare(strict_types=1);

/*
 * Knihovna ryb = vestavěné druhy + komunita.
 *  - vestavěné: media/species.json (stejný soubor jako v appce) + schválené opravy (species_overrides),
 *  - komunitní: community_species – přidávají ověření uživatelé, hned jsou veřejné, admin je může schválit nebo skrýt,
 *  - věrohodnost údajů komunitního druhu 1–5 hvězdiček (species_votes),
 *  - poznámky chovatelů (species_notes) a návrhy oprav (species_changes) – k jakémukoli druhu, s jazykem cs/en.
 * Data se během požadavku načtou jednou (akv_species_state); po zápisu zavolej akv_species_refresh().
 * Funkce tady nevolají out()/fail() – knihovnu používá API (_lib/species_routes.php) i web (druhy.php).
 */

require_once __DIR__ . '/i18n.php';

/**
 * Pravidla editovatelných polí (vše kromě id), v pořadí jako species.json.
 * line = jednořádkový text, text = víceřádkový text (min, max znaků), num/int (min, max), enum (možnosti…), bool.
 */
const AKV_SPECIES_RULES = [
    'latin'    => ['latin'],
    'cz'       => ['line', 2, 60],
    'en'       => ['line', 0, 60],
    'aka'      => ['aka'],
    'group'    => ['line', 2, 40],
    'kind'     => ['enum', 'fish', 'shrimp', 'snail', 'amphibian'],
    'water'    => ['enum', 'fresh', 'brackish', 'marine'],
    'tMin'     => ['num', 5, 35],
    'tMax'     => ['num', 5, 38],
    'phMin'    => ['num', 4, 9.5],
    'phMax'    => ['num', 4, 9.5],
    'size'     => ['num', 0.5, 100],
    'vol'      => ['int', 5, 5000],
    'temper'   => ['enum', 'P', 'S', 'A'],
    'school'   => ['int', 0, 100],
    'layer'    => ['enum', 'H', 'M', 'D'],
    'nip'      => ['bool'],
    'longFins' => ['bool'],
    'pred'     => ['num', 0, 2],
    'shrimp'   => ['int', 0, 2],
    'snails'   => ['bool'],
    'males'    => ['bool'],
    'feed'     => ['int', 0, 6],
    'feedJ'    => ['int', 1, 6],
    'feedJMax' => ['int', 1, 6],
    'feedJPer' => ['enum', 'd', 'w'],
    'feedA'    => ['int', 1, 6],
    'feedAMax' => ['int', 1, 6],
    'feedAPer' => ['enum', 'd', 'w'],
    'feedJNote'   => ['text', 0, 160],
    'feedJNoteEn' => ['text', 0, 160],
    'feedANote'   => ['text', 0, 160],
    'feedANoteEn' => ['text', 0, 160],
    'diet'     => ['text', 0, 300],
    'dietEn'   => ['text', 0, 300],
    'note'     => ['text', 0, 600],
    'noteEn'   => ['text', 0, 600],
];

/** Výchozí hodnoty nepovinných polí (stejné jako data/Species.kt v appce). Povinná: latin, cz, group, tMin, tMax, phMin, phMax, size, vol. */
const AKV_SPECIES_DEFAULTS = [
    'en' => '', 'aka' => [], 'kind' => 'fish', 'water' => 'fresh', 'temper' => 'P', 'school' => 0, 'layer' => 'M',
    'nip' => false, 'longFins' => false, 'pred' => 0, 'shrimp' => 0, 'snails' => false, 'males' => false,
    'feed' => 2, 'diet' => '', 'dietEn' => '', 'note' => '', 'noteEn' => '',
    'feedJ' => 3, 'feedJMax' => 3, 'feedJPer' => 'd', 'feedA' => 2, 'feedAMax' => 2, 'feedAPer' => 'd',
    'feedJNote' => '', 'feedJNoteEn' => '', 'feedANote' => '', 'feedANoteEn' => '',
];

/** Výchozí hodnota pole krmení podle (starého) pole feed = dospělci za den: feedJ = feed + 1 (max 6). */
function akv_species_feed_default(string $f, mixed $feed): mixed
{
    $feed = is_numeric($feed) ? max(1, min(6, (int)$feed)) : 2;
    $j = min($feed + 1, 6);
    return match ($f) {
        'feedJ', 'feedJMax' => $j,
        'feedA', 'feedAMax' => $feed,
        default => AKV_SPECIES_DEFAULTS[$f] ?? null,
    };
}

const AKV_SPECIES_SOURCES_MIN = 5;
const AKV_SPECIES_SOURCES_MAX = 500;
const AKV_SPECIES_NOTE_MIN = 3;
const AKV_SPECIES_NOTE_MAX = 600;
const AKV_SPECIES_REASON_MIN = 5;
const AKV_SPECIES_REASON_MAX = 600;

/** @return string[] editovatelná pole druhu */
function akv_species_fields(): array
{
    return array_keys(AKV_SPECIES_RULES);
}

// ---------------------------------------------------------------- načtení dat

/** Vestavěné druhy tak, jak jsou v media/species.json (bez oprav). */
function akv_species_builtin(): array
{
    static $list = null;
    if ($list === null) {
        $list = json_decode((string)@file_get_contents(dirname(__DIR__) . '/media/species.json'), true);
        if (!is_array($list)) {
            $list = [];
        }
    }
    return $list;
}

/** Vestavěné druhy podle id (bez oprav). */
function akv_species_builtin_index(): array
{
    static $idx = null;
    if ($idx === null) {
        $idx = array_column(akv_species_builtin(), null, 'id');
    }
    return $idx;
}

function akv_species_is_builtin(string $id): bool
{
    return isset(akv_species_builtin_index()[$id]);
}

/**
 * Všechno najednou, jednou za požadavek:
 * all (vestavěné s opravami → komunitní kromě skrytých), index (id => druh), community, overrides,
 * authors (id komunitního druhu => user_id autora), version (ISO).
 */
function akv_species_state(bool $refresh = false): array
{
    static $state = null;
    if ($state !== null && !$refresh) {
        return $state;
    }
    $overrides = [];
    $community = [];
    $authors = [];
    $version = null;
    try {
        $db = akv_db();
        foreach ($db->query('SELECT species_id, data FROM species_overrides') as $r) {
            $d = json_decode((string)$r['data'], true);
            if (is_array($d) && $d && akv_species_is_builtin((string)$r['species_id'])) {
                $overrides[(string)$r['species_id']] = $d;
            }
        }
        $ratings = akv_species_ratings($db);
        $rows = $db->query("SELECT c.*, u.public_name FROM community_species c
                              LEFT JOIN users u ON u.id = c.user_id
                             WHERE c.status <> 'hidden' ORDER BY c.id")->fetchAll();
        foreach ($rows as $r) {
            $id = (string)$r['species_id'];
            if (akv_species_is_builtin($id)) {
                continue; // vestavěný druh má vždy přednost
            }
            $community[] = akv_species_row_out($r, $ratings[$id] ?? null);
            $authors[$id] = $r['user_id'] !== null ? (int)$r['user_id'] : null;
        }
        $version = akv_species_version($db);
    } catch (Throwable $e) {
        // bez databáze (nebo před migrací) aspoň vestavěné druhy
        error_log('[akvarko species] ' . $e->getMessage());
    }
    $all = [];
    foreach (akv_species_builtin() as $s) {
        $all[] = isset($overrides[$s['id']]) ? array_merge($s, $overrides[$s['id']]) : $s;
    }
    foreach ($community as $s) {
        $all[] = $s;
    }
    $state = [
        'all'       => $all,
        'index'     => array_column($all, null, 'id'),
        'community' => $community,
        'overrides' => $overrides,
        'authors'   => $authors,
        'version'   => $version ?? '2000-01-01T00:00:00Z',
    ];
    return $state;
}

/** Po zápisu do databáze – další čtení načte čerstvá data. */
function akv_species_refresh(): void
{
    akv_species_state(true);
}

/** Vestavěné druhy s opravami + komunitní kromě skrytých (v pořadí vestavěné → komunitní). */
function akv_species_all(): array
{
    return akv_species_state()['all'];
}

/** id => druh (jen viditelné druhy). */
function akv_species_index(): array
{
    return akv_species_state()['index'];
}

/** Viditelný druh podle id (vestavěný s opravami nebo neskrytý komunitní), jinak null. */
function akv_species_find(string $id): ?array
{
    return akv_species_state()['index'][$id] ?? null;
}

/** Komunitní druhy kromě skrytých (veřejný tvar). */
function akv_species_community(): array
{
    return akv_species_state()['community'];
}

/** Schválené opravy vestavěných druhů: id => {pole: hodnota}. */
function akv_species_overrides(): array
{
    return akv_species_state()['overrides'];
}

/** user_id autora viditelného komunitního druhu (null = vestavěný, neznámý nebo smazaný účet). */
function akv_species_author_id(string $id): ?int
{
    return akv_species_state()['authors'][$id] ?? null;
}

/** Verze katalogu (ISO) – poslední změna komunitních druhů nebo oprav. */
function akv_species_version_iso(): string
{
    return akv_species_state()['version'];
}

function akv_species_version(PDO $db): ?string
{
    $v = $db->query("SELECT GREATEST(
            COALESCE((SELECT MAX(updated_at) FROM community_species), '2000-01-01 00:00:00'),
            COALESCE((SELECT MAX(updated_at) FROM species_overrides), '2000-01-01 00:00:00'),
            COALESCE((SELECT MAX(changed_at) FROM species_meta), '2000-01-01 00:00:00'))")->fetchColumn();
    return $v ? akv_iso((string)$v) : null;
}

/** Zapíše čas poslední změny katalogu (pokryje i smazání). */
function akv_species_touch(PDO $db): void
{
    $db->prepare('INSERT INTO species_meta (name, changed_at) VALUES (?, ?) ON DUPLICATE KEY UPDATE changed_at = VALUES(changed_at)')
       ->execute(['catalog', akv_now_utc()]);
}

/** Řádek komunitního druhu z DB i se jménem autora (i skrytý), jinak null. */
function akv_species_community_row(PDO $db, string $id): ?array
{
    $st = $db->prepare('SELECT c.*, u.public_name FROM community_species c LEFT JOIN users u ON u.id = c.user_id WHERE c.species_id = ?');
    $st->execute([$id]);
    return $st->fetch() ?: null;
}

/** Data komunitního druhu z řádku DB (pole druhu + sources, bez id). */
function akv_species_row_data(array $row): array
{
    $d = json_decode((string)$row['data'], true);
    return is_array($d) ? $d : [];
}

/**
 * Komunitní druh ve veřejném tvaru: pole jako species.json + sources, community, status,
 * rating (průměr 1–5 na 1 desetinné místo nebo null), ratings (počet), author, admin_note, created_at, updated_at.
 */
function akv_species_row_out(array $row, ?array $rating = null): array
{
    $d = akv_species_row_data($row);
    $s = ['id' => (string)$row['species_id']];
    foreach (akv_species_fields() as $f) {
        $s[$f] = $d[$f] ?? akv_species_feed_default($f, $d['feed'] ?? 2);
    }
    if (!isset($d['feedJMax'])) {
        $s['feedJMax'] = $s['feedJ'];
    }
    if (!isset($d['feedAMax'])) {
        $s['feedAMax'] = $s['feedA'];
    }
    return $s + [
        'sources'    => (string)($d['sources'] ?? ''),
        'community'  => true,
        'status'     => (string)$row['status'],
        'rating'     => $rating['rating'] ?? null,
        'ratings'    => (int)($rating['ratings'] ?? 0),
        'author'     => $row['public_name'] ?? null,
        'admin_note' => $row['admin_note'] ?? null,
        'created_at' => akv_iso($row['created_at']),
        'updated_at' => akv_iso($row['updated_at']),
    ];
}

/**
 * Druh pro konkrétního uživatele: komunitní dostane mine + my_rating, vestavěný community:false.
 * @param array<string,int> $myRatings species_id => moje hodnocení
 */
function akv_species_for_user(array $s, ?int $authorId, ?int $uid, array $myRatings = []): array
{
    if (empty($s['community'])) {
        return $s + ['community' => false];
    }
    $s['mine'] = $uid !== null && $authorId !== null && $authorId === $uid;
    $s['my_rating'] = (int)($myRatings[$s['id']] ?? 0);
    return $s;
}

/** Aktuální údaje druhu včetně skrytého komunitního (pro admina / návrhy), jinak null. */
function akv_species_current(PDO $db, string $id): ?array
{
    $s = akv_species_find($id);
    if ($s !== null) {
        return $s;
    }
    $row = akv_species_community_row($db, $id);
    return $row ? akv_species_row_out($row, akv_species_rating_of($db, $id)) : null;
}

// ---------------------------------------------------------------- hodnocení věrohodnosti (1–5)

/** species_id => ['rating' => průměr na 1 desetinné místo, 'ratings' => počet]; hlasy zablokovaných se nepočítají. */
function akv_species_ratings(PDO $db, ?string $id = null): array
{
    $sql = 'SELECT v.species_id, AVG(v.rating) AS a, COUNT(*) AS n FROM species_votes v
              JOIN users u ON u.id = v.user_id AND u.is_banned = 0';
    $args = [];
    if ($id !== null) {
        $sql .= ' WHERE v.species_id = ?';
        $args[] = $id;
    }
    $st = $db->prepare($sql . ' GROUP BY v.species_id');
    $st->execute($args);
    $out = [];
    foreach ($st as $r) {
        $out[(string)$r['species_id']] = ['rating' => round((float)$r['a'], 1), 'ratings' => (int)$r['n']];
    }
    return $out;
}

/** @return array{rating: ?float, ratings: int} */
function akv_species_rating_of(PDO $db, string $id): array
{
    return akv_species_ratings($db, $id)[$id] ?? ['rating' => null, 'ratings' => 0];
}

/** Moje hodnocení: species_id => 1–5. */
function akv_species_my_ratings(PDO $db, int $uid, ?string $id = null): array
{
    $sql = 'SELECT species_id, rating FROM species_votes WHERE user_id = ?';
    $args = [$uid];
    if ($id !== null) {
        $sql .= ' AND species_id = ?';
        $args[] = $id;
    }
    $st = $db->prepare($sql);
    $st->execute($args);
    $out = [];
    foreach ($st as $r) {
        $out[(string)$r['species_id']] = (int)$r['rating'];
    }
    return $out;
}

/** Uloží (1–5) nebo zruší (0) hodnocení. */
function akv_species_rate(PDO $db, string $id, int $uid, int $rating): void
{
    if ($rating === 0) {
        $db->prepare('DELETE FROM species_votes WHERE species_id = ? AND user_id = ?')->execute([$id, $uid]);
        return;
    }
    $db->prepare('INSERT INTO species_votes (species_id, user_id, rating, updated_at) VALUES (?, ?, ?, ?)
                  ON DUPLICATE KEY UPDATE rating = VALUES(rating), updated_at = VALUES(updated_at)')
       ->execute([$id, $uid, $rating, akv_now_utc()]);
}

// ---------------------------------------------------------------- validace

/**
 * Společná validace pro nový druh, úpravu i návrh opravy (pravidla ze sdíleného kontraktu).
 * Chybějící pole se doplní z $base (současná data druhu), jinak z výchozích hodnot; povinná pole bez hodnoty = chyba.
 * $sources: 'required' (komunitní druh), 'optional', 'none' (vestavěný druh – sources se zahodí).
 * @return array{0: array, 1: array<string,string>} [vyčištěná data bez id, chyby pole => hláška v jazyce požadavku]
 */
function akv_species_validate(array $input, ?array $base = null, string $sources = 'none'): array
{
    $clean = [];
    $err = [];
    foreach (akv_species_fields() as $f) {
        if (array_key_exists($f, $input)) {
            $v = $input[$f];
        } elseif ($base !== null && array_key_exists($f, $base)) {
            $v = $base[$f];
        } else {
            $v = akv_species_feed_default($f, $input['feed'] ?? $base['feed'] ?? 2);
            if ($f === 'feedJMax') {
                $v = $clean['feedJ'] ?? $v;
            } elseif ($f === 'feedAMax') {
                $v = $clean['feedA'] ?? $v;
            }
        }
        [$val, $msg] = akv_species_check_field($f, $v);
        if ($msg !== null) {
            $err[$f] = $msg;
        } else {
            $clean[$f] = $val;
        }
    }
    foreach (['feedJ', 'feedA'] as $p) {
        if (isset($clean[$p], $clean[$p . 'Max']) && $clean[$p . 'Max'] < $clean[$p]) {
            $err[$p . 'Max'] = t('Horní hranice musí být aspoň jako dolní.', 'The upper bound must be at least the lower bound.');
        }
    }
    if (isset($clean['feedA'], $clean['feedAPer'])) {
        $clean['feed'] = $clean['feedAPer'] === 'd' ? $clean['feedA'] : 1; // zpětná kompatibilita se starými verzemi appky
    }
    if (isset($clean['tMin'], $clean['tMax']) && $clean['tMax'] - $clean['tMin'] < 1) {
        $err['tMax'] = t('Nejvyšší teplota musí být aspoň o 1 °C vyšší než nejnižší.', 'The maximum temperature must be at least 1 °C above the minimum.');
    }
    if (isset($clean['phMin'], $clean['phMax']) && $clean['phMax'] <= $clean['phMin']) {
        $err['phMax'] = t('Nejvyšší pH musí být vyšší než nejnižší.', 'The maximum pH must be higher than the minimum.');
    }
    if ($sources !== 'none') {
        $v = array_key_exists('sources', $input) ? $input['sources'] : ($base['sources'] ?? '');
        $s = is_string($v) ? akv_species_text($v) : '';
        if ($msg = akv_species_sources_problem($s, $sources === 'required')) {
            $err['sources'] = $msg;
        } else {
            $clean['sources'] = $s;
        }
    }
    return [$clean, $err];
}

/** null = v pořádku, jinak hláška. */
function akv_species_sources_problem(string $s, bool $required): ?string
{
    $len = mb_strlen($s);
    if (($len === 0 && !$required) || ($len >= AKV_SPECIES_SOURCES_MIN && $len <= AKV_SPECIES_SOURCES_MAX)) {
        return null;
    }
    return t(
        'Napiš, odkud údaje máš (kniha, web, vlastní chov…) – ' . AKV_SPECIES_SOURCES_MIN . ' až ' . AKV_SPECIES_SOURCES_MAX . ' znaků.',
        'Say where the information comes from (book, website, own experience…) – ' . AKV_SPECIES_SOURCES_MIN . ' to ' . AKV_SPECIES_SOURCES_MAX . ' characters.'
    );
}

/** @return array{0: mixed, 1: ?string} [vyčištěná hodnota, chybová hláška nebo null] */
function akv_species_check_field(string $f, mixed $v): array
{
    $rule = AKV_SPECIES_RULES[$f];
    $type = $rule[0];
    if ($v === null) {
        return [null, t('Tohle pole je povinné.', 'This field is required.')];
    }
    switch ($type) {
        case 'latin':
            $s = is_string($v) ? akv_species_line($v) : '';
            $len = mb_strlen($s);
            if ($len < 3 || $len > 80 || !preg_match('/^\p{Lu}[\p{L}\p{N} .\'"-]*$/u', $s) || count(explode(' ', $s)) < 2) {
                return [null, t(
                    'Latinský název: 3–80 znaků, velké první písmeno, aspoň 2 slova (např. „Paracheirodon innesi“).',
                    'Latin name: 3–80 characters, capital first letter, at least 2 words (e.g. “Paracheirodon innesi”).'
                )];
            }
            return [$s, null];

        case 'line':
        case 'text':
            if (!is_string($v) && !is_int($v) && !is_float($v)) {
                return [null, t('Neplatný text.', 'Invalid text.')];
            }
            $s = $type === 'line' ? akv_species_line((string)$v) : akv_species_text((string)$v);
            [, $min, $max] = $rule;
            $len = mb_strlen($s);
            if ($len < $min || $len > $max) {
                return [null, $min > 0
                    ? t("Napiš $min až $max znaků.", "Use $min to $max characters.")
                    : t("Nejvýš $max znaků.", "At most $max characters.")];
            }
            return [$s, null];

        case 'aka':
            $bad = [null, t('Nejvýš 6 dalších názvů, každý 2–40 znaků.', 'At most 6 other names, each 2–40 characters.')];
            if (!is_array($v)) {
                return $bad;
            }
            $out = [];
            foreach ($v as $x) {
                if (!is_string($x)) {
                    return $bad;
                }
                $s = akv_species_line($x);
                if ($s === '' || in_array(mb_strtolower($s), array_map('mb_strtolower', $out), true)) {
                    continue;
                }
                if (mb_strlen($s) < 2 || mb_strlen($s) > 40) {
                    return $bad;
                }
                $out[] = $s;
            }
            return count($out) > 6 ? $bad : [$out, null];

        case 'enum':
            $opts = array_slice($rule, 1);
            return in_array($v, $opts, true)
                ? [$v, null]
                : [null, t('Vyber jednu z možností: ', 'Pick one of: ') . implode(', ', $opts) . '.'];

        case 'num':
        case 'int':
            [, $min, $max] = $rule;
            $n = akv_species_number($v);
            if ($n === null || $n < $min || $n > $max || ($type === 'int' && floor($n) !== $n)) {
                return [null, $type === 'int'
                    ? t("Zadej celé číslo od $min do $max.", "Enter a whole number from $min to $max.")
                    : t('Zadej číslo od ' . akv_num($min) . ' do ' . akv_num($max) . '.', 'Enter a number from ' . akv_num($min) . ' to ' . akv_num($max) . '.')];
            }
            if ($type === 'int') {
                return [(int)$n, null];
            }
            $n = round($n, 2);
            return [floor($n) === $n ? (int)$n : $n, null];

        case 'bool':
            $b = akv_species_bool($v);
            return $b === null ? [null, t('Má být ano, nebo ne.', 'Must be yes or no.')] : [$b, null];
    }
    return [null, t('Neznámé pole.', 'Unknown field.')];
}

/** Jednořádkový text: bez řídicích znaků, mezery sloučené. */
function akv_species_line(string $s): string
{
    return trim(preg_replace('/\s+/u', ' ', akv_clean_text($s, 5000)) ?? '');
}

/** Víceřádkový text: bez řídicích znaků, nejvýš jeden prázdný řádek za sebou. */
function akv_species_text(string $s): string
{
    return trim(preg_replace("/\n{3,}/", "\n\n", akv_clean_text($s, 5000)) ?? '');
}

function akv_species_number(mixed $v): ?float
{
    if (is_int($v) || is_float($v)) {
        $n = (float)$v;
    } elseif (is_string($v) && is_numeric($t = str_replace(',', '.', trim($v)))) {
        $n = (float)$t;
    } else {
        return null;
    }
    return is_finite($n) ? $n : null;
}

function akv_species_bool(mixed $v): ?bool
{
    if (is_bool($v)) {
        return $v;
    }
    if ($v === 1 || $v === 0) {
        return $v === 1;
    }
    if (is_string($v) && in_array(strtolower($v), ['1', '0', 'true', 'false'], true)) {
        return in_array(strtolower($v), ['1', 'true'], true);
    }
    return null;
}

/** Id z latinského názvu: ascii malými písmeny, ostatní znaky → „-“, nejvýš 64 znaků („Ancistrus sp.“ → „ancistrus-sp“). */
function akv_species_slug(string $latin): string
{
    $s = $latin;
    if (class_exists('Normalizer')) {
        $s = (string)(Normalizer::normalize($s, Normalizer::FORM_D) ?: $s);
        $s = preg_replace('/\p{Mn}+/u', '', $s) ?? '';
    } else {
        $s = strtr($s, ['á' => 'a', 'à' => 'a', 'â' => 'a', 'ä' => 'a', 'č' => 'c', 'ç' => 'c', 'ď' => 'd', 'é' => 'e',
            'è' => 'e', 'ê' => 'e', 'ë' => 'e', 'ě' => 'e', 'í' => 'i', 'ï' => 'i', 'ň' => 'n', 'ñ' => 'n', 'ó' => 'o',
            'ô' => 'o', 'ö' => 'o', 'ř' => 'r', 'š' => 's', 'ť' => 't', 'ú' => 'u', 'ů' => 'u', 'ü' => 'u', 'ý' => 'y', 'ž' => 'z']);
    }
    $s = preg_replace('/[^a-z0-9]+/', '-', strtolower($s)) ?? '';
    return rtrim(substr(trim($s, '-'), 0, 64), '-');
}

/** Id existujícího druhu se stejným id nebo latinským názvem (i skrytého komunitního), jinak null. */
function akv_species_conflict(PDO $db, string $id, string $latin): ?string
{
    if (akv_species_is_builtin($id) || akv_species_community_row($db, $id)) {
        return $id;
    }
    $key = mb_strtolower($latin);
    foreach (akv_species_all() as $s) {
        if (mb_strtolower((string)$s['latin']) === $key) {
            return (string)$s['id'];
        }
    }
    foreach (akv_species_builtin() as $s) {
        if (mb_strtolower((string)$s['latin']) === $key) {
            return (string)$s['id'];
        }
    }
    return null;
}

/** Hodnoty polí $keys z $merged, které se liší od $current. */
function akv_species_diff(array $current, array $merged, array $keys): array
{
    $out = [];
    foreach ($keys as $f) {
        if (array_key_exists($f, $merged) && !akv_species_same($merged[$f], $current[$f] ?? null)) {
            $out[$f] = $merged[$f];
        }
    }
    return $out;
}

function akv_species_same(mixed $a, mixed $b): bool
{
    if ((is_int($a) || is_float($a)) && (is_int($b) || is_float($b))) {
        return abs($a - $b) < 1e-9;
    }
    return $a === $b;
}

// ---------------------------------------------------------------- zápis druhů

function akv_species_json(array $data): string
{
    return json_encode($data, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES | JSON_THROW_ON_ERROR);
}

/** Nový komunitní druh (data = výsledek akv_species_validate(..., 'required')). */
function akv_species_insert(PDO $db, string $id, int $uid, array $data): void
{
    $now = akv_now_utc();
    $db->prepare("INSERT INTO community_species (species_id, user_id, data, status, created_at, updated_at) VALUES (?, ?, ?, 'community', ?, ?)")
       ->execute([$id, $uid, akv_species_json($data), $now, $now]);
    akv_species_touch($db);
    akv_species_refresh();
}

/** Přepíše data komunitního druhu; $status = nový stav (null = beze změny). */
function akv_species_update_community(PDO $db, string $id, array $data, ?string $status = null): void
{
    $args = [akv_species_json($data), akv_now_utc()];
    $sql = 'UPDATE community_species SET data = ?, updated_at = ?';
    if ($status !== null) {
        $sql .= ', status = ?';
        $args[] = $status;
    }
    $args[] = $id;
    $db->prepare($sql . ' WHERE species_id = ?')->execute($args);
    akv_species_touch($db);
    akv_species_refresh();
}

/** Oprava vestavěného druhu: uloží jen pole odlišná od species.json ($data = celý sloučený druh). */
function akv_species_save_override(PDO $db, string $id, array $data): void
{
    $orig = akv_species_builtin_index()[$id] ?? null;
    if ($orig === null) {
        throw new InvalidArgumentException('Not a built-in species: ' . $id);
    }
    $diff = akv_species_diff($orig, $data, akv_species_fields());
    if ($diff) {
        $db->prepare('INSERT INTO species_overrides (species_id, data, updated_at) VALUES (?, ?, ?)
                      ON DUPLICATE KEY UPDATE data = VALUES(data), updated_at = VALUES(updated_at)')
           ->execute([$id, akv_species_json($diff), akv_now_utc()]);
    } else {
        $db->prepare('DELETE FROM species_overrides WHERE species_id = ?')->execute([$id]);
    }
    akv_species_touch($db);
    akv_species_refresh();
}

/** Zapíše sloučená data: komunitní druh → jeho data, vestavěný → overrides. */
function akv_species_apply(PDO $db, string $id, array $data): void
{
    if (akv_species_community_row($db, $id)) {
        akv_species_update_community($db, $id, $data);
    } else {
        akv_species_save_override($db, $id, $data);
    }
}

/**
 * Admin: approve | hide | unhide | delete komunitního druhu. $note = poznámka admina (null = beze změny, '' = smazat).
 * Vrací false při neznámé akci.
 */
function akv_species_moderate(PDO $db, string $id, string $action, ?string $note = null): bool
{
    $now = akv_now_utc();
    if ($action === 'delete') {
        $db->beginTransaction();
        try {
            $db->prepare('DELETE FROM species_notes WHERE species_id = ?')->execute([$id]);
            $db->prepare('DELETE FROM species_changes WHERE species_id = ?')->execute([$id]);
            $db->prepare('DELETE FROM community_species WHERE species_id = ?')->execute([$id]); // hodnocení zmizí přes FK
            $db->commit();
        } catch (Throwable $e) {
            $db->rollBack();
            throw $e;
        }
    } else {
        $set = match ($action) {
            'approve' => "status = 'approved', approved_at = ?",
            'hide'    => "status = 'hidden'",
            'unhide'  => "status = IF(approved_at IS NULL, 'community', 'approved')",
            default   => null,
        };
        if ($set === null) {
            return false;
        }
        $args = $action === 'approve' ? [$now] : [];
        $sql = "UPDATE community_species SET $set, reviewed_at = ?, updated_at = ?";
        array_push($args, $now, $now);
        if ($note !== null) {
            $sql .= ', admin_note = ?';
            $args[] = $note !== '' ? $note : null;
        }
        $args[] = $id;
        $db->prepare($sql . ' WHERE species_id = ?')->execute($args);
    }
    akv_species_touch($db);
    akv_species_refresh();
    return true;
}

// ---------------------------------------------------------------- jazyk příspěvků

/** Jazyky výpisu z parametru langs (cs | en | cs,en); chybí-li → jen jazyk požadavku. */
function akv_species_langs(mixed $param = null): array
{
    $out = [];
    if (is_string($param)) {
        foreach (explode(',', strtolower($param)) as $l) {
            $l = trim($l);
            if ($l === 'all') {
                return AKV_LANGS;
            }
            if (in_array($l, AKV_LANGS, true)) {
                $out[$l] = $l;
            }
        }
    }
    return $out ? array_values($out) : [akv_lang()];
}

/** Jazyk nového příspěvku: cs | en z požadavku, jinak jazyk požadavku. */
function akv_species_post_lang(mixed $v): string
{
    return is_string($v) && in_array($v, AKV_LANGS, true) ? $v : akv_lang();
}

/** Smí účet psát do komunity? (ověřený e-mail, nezablokovaný) – pro web, API používá require_verified(). */
function akv_species_can_write(?array $u): bool
{
    return $u !== null && !empty($u['email']) && !empty($u['email_verified_at']) && empty($u['is_banned']);
}

// ---------------------------------------------------------------- poznámky

/** null = v pořádku, jinak hláška. */
function akv_species_note_problem(string $body): ?string
{
    $len = mb_strlen($body);
    if ($len < AKV_SPECIES_NOTE_MIN || $len > AKV_SPECIES_NOTE_MAX) {
        return t(
            'Poznámka musí mít ' . AKV_SPECIES_NOTE_MIN . ' až ' . AKV_SPECIES_NOTE_MAX . ' znaků.',
            'A note must have ' . AKV_SPECIES_NOTE_MIN . ' to ' . AKV_SPECIES_NOTE_MAX . ' characters.'
        );
    }
    return null;
}

function akv_species_add_note(PDO $db, int $uid, string $id, string $body, string $lang): int
{
    $db->prepare('INSERT INTO species_notes (species_id, user_id, body, lang, created_at) VALUES (?, ?, ?, ?, ?)')
       ->execute([$id, $uid, $body, $lang, akv_now_utc()]);
    return (int)$db->lastInsertId();
}

function akv_species_note_get(PDO $db, int $nid): ?array
{
    $st = $db->prepare('SELECT n.*, u.public_name FROM species_notes n JOIN users u ON u.id = n.user_id WHERE n.id = ?');
    $st->execute([$nid]);
    return $st->fetch() ?: null;
}

/**
 * Poznámky k druhu v daných jazycích, nejnovější první.
 * Skryté (a od zablokovaných účtů) vidí jen admin a autor.
 */
function akv_species_notes(PDO $db, string $id, array $langs, ?int $uid, bool $admin, int $limit = 200): array
{
    $in = implode(',', array_fill(0, count($langs), '?'));
    $sql = "SELECT n.*, u.public_name FROM species_notes n JOIN users u ON u.id = n.user_id
             WHERE n.species_id = ? AND n.lang IN ($in)";
    $args = array_merge([$id], $langs);
    if (!$admin) {
        $sql .= ' AND ((n.is_hidden = 0 AND u.is_banned = 0) OR n.user_id = ?)';
        $args[] = $uid ?? 0;
    }
    $st = $db->prepare($sql . ' ORDER BY n.id DESC LIMIT ' . max(1, min(500, $limit)));
    $st->execute($args);
    return $st->fetchAll();
}

/** {id, species_id, author, body, lang, created_at, mine, hidden} */
function akv_species_note_out(array $r, ?int $uid): array
{
    return [
        'id'         => (int)$r['id'],
        'species_id' => (string)$r['species_id'],
        'author'     => $r['public_name'] ?? null,
        'body'       => (string)$r['body'],
        'lang'       => (string)$r['lang'],
        'created_at' => akv_iso($r['created_at']),
        'mine'       => $uid !== null && (int)$r['user_id'] === $uid,
        'hidden'     => (bool)$r['is_hidden'],
    ];
}

// ---------------------------------------------------------------- návrhy oprav

/** null = v pořádku, jinak hláška. */
function akv_species_reason_problem(string $reason): ?string
{
    $len = mb_strlen($reason);
    if ($len < AKV_SPECIES_REASON_MIN || $len > AKV_SPECIES_REASON_MAX) {
        return t(
            'Napiš, proč opravu navrhuješ – ' . AKV_SPECIES_REASON_MIN . ' až ' . AKV_SPECIES_REASON_MAX . ' znaků.',
            'Say why you suggest the change – ' . AKV_SPECIES_REASON_MIN . ' to ' . AKV_SPECIES_REASON_MAX . ' characters.'
        );
    }
    return null;
}

function akv_species_add_change(PDO $db, int $uid, string $id, array $fields, string $reason, string $sources, string $lang): int
{
    $db->prepare('INSERT INTO species_changes (species_id, user_id, fields, reason, sources, lang, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)')
       ->execute([$id, $uid, akv_species_json($fields), $reason, $sources !== '' ? $sources : null, $lang, akv_now_utc()]);
    return (int)$db->lastInsertId();
}

function akv_species_change_get(PDO $db, int $cid): ?array
{
    $st = $db->prepare('SELECT c.*, u.public_name FROM species_changes c LEFT JOIN users u ON u.id = c.user_id WHERE c.id = ?');
    $st->execute([$cid]);
    return $st->fetch() ?: null;
}

/** Návrhy k druhu v daných jazycích: všechny otevřené + posledních 10 uzavřených. */
function akv_species_changes(PDO $db, string $id, array $langs, bool $admin = false): array
{
    $in = implode(',', array_fill(0, count($langs), '?'));
    $base = "SELECT c.*, u.public_name FROM species_changes c LEFT JOIN users u ON u.id = c.user_id
              WHERE c.species_id = ? AND c.lang IN ($in)" . ($admin ? '' : ' AND (u.id IS NULL OR u.is_banned = 0)');
    $args = array_merge([$id], $langs);
    $st = $db->prepare($base . " AND c.status = 'open' ORDER BY c.id DESC LIMIT 100");
    $st->execute($args);
    $open = $st->fetchAll();
    $st = $db->prepare($base . " AND c.status <> 'open' ORDER BY c.reviewed_at DESC, c.id DESC LIMIT 10");
    $st->execute($args);
    return array_merge($open, $st->fetchAll());
}

/** Všechny otevřené návrhy (admin fronta, všechny jazyky), nejstarší první. */
function akv_species_open_changes(PDO $db): array
{
    return $db->query("SELECT c.*, u.public_name FROM species_changes c LEFT JOIN users u ON u.id = c.user_id
                        WHERE c.status = 'open' ORDER BY c.id ASC LIMIT 500")->fetchAll();
}

/** Rozhodnutí admina o návrhu; $fields = skutečně zapsané hodnoty (při přijetí). */
function akv_species_close_change(PDO $db, int $cid, string $status, ?string $note, ?int $adminId, ?array $fields = null): void
{
    $args = [$status, $note !== null && $note !== '' ? $note : null, $adminId, akv_now_utc()];
    $sql = 'UPDATE species_changes SET status = ?, admin_note = ?, reviewed_by = ?, reviewed_at = ?';
    if ($fields !== null) {
        $sql .= ', fields = ?';
        $args[] = akv_species_json($fields);
    }
    $args[] = $cid;
    $db->prepare($sql . ' WHERE id = ?')->execute($args);
}

/**
 * {id, species_id, author, fields:{pole:navrženo}, current:{pole:teď}, reason, sources, lang, status, admin_note, created_at, reviewed_at, mine}
 * @param array|null $current současné údaje druhu (null = druh už neexistuje)
 */
function akv_species_change_out(array $r, ?array $current, ?int $uid): array
{
    $fields = json_decode((string)$r['fields'], true);
    $fields = is_array($fields) ? $fields : [];
    $cur = [];
    foreach (array_keys($fields) as $f) {
        $cur[$f] = $current[$f] ?? null;
    }
    return [
        'id'          => (int)$r['id'],
        'species_id'  => (string)$r['species_id'],
        'author'      => $r['public_name'] ?? null,
        'fields'      => (object)$fields,
        'current'     => (object)$cur,
        'reason'      => (string)$r['reason'],
        'sources'     => (string)($r['sources'] ?? ''),
        'lang'        => (string)$r['lang'],
        'status'      => (string)$r['status'],
        'admin_note'  => $r['admin_note'] ?? null,
        'created_at'  => akv_iso($r['created_at']),
        'reviewed_at' => akv_iso($r['reviewed_at'] ?? null),
        'mine'        => $uid !== null && $r['user_id'] !== null && (int)$r['user_id'] === $uid,
    ];
}
