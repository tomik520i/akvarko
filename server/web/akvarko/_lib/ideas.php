<?php
declare(strict_types=1);

// Komunitní fórum „Nápady na vylepšení“ – společné funkce pro API i web.

// stav => [česky, anglicky, ikona Font Awesome]
const AKV_IDEA_STATUS = [
    'new'      => ['Nový', 'New', 'seedling'],
    'planned'  => ['Plánujeme', 'Planned', 'clipboard-list'],
    'progress' => ['Dělám na tom', 'In progress', 'screwdriver-wrench'],
    'done'     => ['Hotovo', 'Done', 'circle-check'],
    'declined' => ['Zamítnuto', 'Declined', 'ban'],
];

const AKV_IDEA_SORTS = [
    'top'    => ['Nejlajkovanější', 'Most liked', 'fire'],
    'new'    => ['Nejnovější', 'Newest', 'clock'],
    'active' => ['Živé diskuze', 'Active', 'comments'],
];

const AKV_CONTENT_LANGS = ['cs', 'en'];

/**
 * Jazyky komunitních příspěvků z parametru „langs“ („cs“, „en“, „cs,en“).
 * Chybí-li nebo je neplatný → jen jazyk požadavku (výchozí „nemíchat“).
 */
function akv_req_langs(?string $raw = null): array
{
    $raw ??= isset($_GET['langs']) && is_string($_GET['langs']) ? $_GET['langs'] : '';
    $out = [];
    foreach (explode(',', strtolower($raw)) as $l) {
        $l = trim($l);
        if (in_array($l, AKV_CONTENT_LANGS, true)) {
            $out[$l] = true;
        }
    }
    return $out ? array_keys($out) : [akv_lang()];
}

/**
 * Seznam nápadů. $status: open | all | new | planned | progress | done | declined
 * $langs: jazyky nápadů (['cs'], ['en'], ['cs','en']); prázdné pole = bez filtru (všechny jazyky).
 */
function akv_ideas_list(PDO $db, string $sort, string $status, string $q, bool $withHidden, int $limit = 50, int $offset = 0, array $langs = []): array
{
    $where = [];
    $args = [];
    $langs = array_values(array_intersect(AKV_CONTENT_LANGS, $langs));
    if ($langs && count($langs) < count(AKV_CONTENT_LANGS)) {
        $where[] = 'i.lang IN (' . implode(',', array_fill(0, count($langs), '?')) . ')';
        array_push($args, ...$langs);
    }
    if (!$withHidden) {
        $where[] = 'i.is_hidden = 0';
    }
    if ($status === 'open') {
        $where[] = "i.status IN ('new','planned','progress')";
    } elseif (isset(AKV_IDEA_STATUS[$status])) {
        $where[] = 'i.status = ?';
        $args[] = $status;
    }
    if ($q !== '') {
        // hledání po slovech (stačí shoda začátku slova, např. „výměna“ najde „výměny“);
        // utf8mb4_unicode_ci: bez ohledu na velikost písmen i diakritiku
        $words = [];
        foreach (preg_split('/[\s,.;:!?()"„“]+/u', $q) ?: [] as $w) {
            if (mb_strlen($w) >= 3) {
                $words[mb_strtolower(mb_substr($w, 0, 5))] = true;
            }
        }
        $or = [];
        foreach (array_slice(array_keys($words), 0, 6) as $w) {
            $like = '%' . addcslashes($w, '%_\\') . '%';
            $or[] = '(i.title LIKE ? OR i.body LIKE ?)';
            $args[] = $like;
            $args[] = $like;
        }
        if ($or) {
            $where[] = '(' . implode(' OR ', $or) . ')';
        }
    }
    $order = match ($sort) {
        'new'    => 'i.id DESC',
        'active' => 'i.last_activity_at DESC, i.id DESC',
        default  => 'i.votes DESC, i.id DESC',
    };
    $limit = min(100, max(1, $limit));
    $offset = max(0, $offset);
    $sql = 'SELECT i.*, u.public_name FROM ideas i JOIN users u ON u.id = i.user_id'
        . ($where ? ' WHERE ' . implode(' AND ', $where) : '')
        . " ORDER BY $order LIMIT $limit OFFSET $offset";
    $st = $db->prepare($sql);
    $st->execute($args);
    return $st->fetchAll();
}

function akv_idea_get(PDO $db, int $id): ?array
{
    $st = $db->prepare('SELECT i.*, u.public_name FROM ideas i JOIN users u ON u.id = i.user_id WHERE i.id = ?');
    $st->execute([$id]);
    return $st->fetch() ?: null;
}

function akv_idea_comments(PDO $db, int $ideaId, bool $withHidden): array
{
    $st = $db->prepare('SELECT c.*, u.public_name FROM idea_comments c LEFT JOIN users u ON u.id = c.user_id
                        WHERE c.idea_id = ?' . ($withHidden ? '' : ' AND c.is_hidden = 0') . ' ORDER BY c.id ASC LIMIT 500');
    $st->execute([$ideaId]);
    return $st->fetchAll();
}

/** Přepočítá počty lajků a komentářů (po změně nebo smazání). */
function akv_idea_recount(PDO $db, int $ideaId): void
{
    $db->prepare('UPDATE ideas SET
                    votes = (SELECT COUNT(*) FROM idea_votes WHERE idea_id = ?),
                    comments = (SELECT COUNT(*) FROM idea_comments WHERE idea_id = ? AND is_hidden = 0 AND is_system = 0)
                  WHERE id = ?')
       ->execute([$ideaId, $ideaId, $ideaId]);
}

function akv_idea_status_label(string $status): string
{
    [$cs, $en] = AKV_IDEA_STATUS[$status] ?? ['?', '?'];
    return t($cs, $en);
}

/** Systémový komentář se ukládá jako značka (např. „status:planned“) a překládá se až při zobrazení. */
function akv_idea_system_text(string $body): string
{
    if (preg_match('/^status:([a-z]+)$/', $body, $m)) {
        return t('Stav změněn na: ', 'Status changed to: ') . akv_idea_status_label($m[1]);
    }
    return $body;
}
