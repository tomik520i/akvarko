<?php
declare(strict_types=1);

// Trasy API komunitní knihovny ryb – vkládá se z api/index.php uvnitř try bloku
// (k dispozici jsou $db, $path, $method a funkce out/fail/body_json/current_user/...).

require_once __DIR__ . '/species.php';

if (!function_exists('akv_sr_invalid')) {
    /** 422 species_invalid + fields. */
    function akv_sr_invalid(array $fields): never
    {
        out([
            'ok'      => false,
            'error'   => 'species_invalid',
            'message' => t('Některé údaje nejsou v pořádku.', 'Some of the values are not valid.'),
            'fields'  => (object)$fields,
        ], 422);
    }

    /** Rate limit na uživatele. */
    function akv_sr_limit(string $bucket, array $u, int $max): void
    {
        if (!akv_rate_ok($bucket, 'u' . $u['id'], $max, 86400)) {
            rate_fail();
        }
    }

    function akv_sr_is_admin(?array $u): bool
    {
        return $u !== null && (int)($u['is_admin'] ?? 0) === 1;
    }

    /** Druh pro výstup (s mine / my_rating pro uživatele $u). */
    function akv_sr_out(PDO $db, string $id, ?array $u): array
    {
        $uid = $u ? (int)$u['id'] : null;
        $s = akv_species_current($db, $id) ?? [];
        $mine = $uid !== null ? akv_species_my_ratings($db, $uid, $id) : [];
        return akv_species_for_user($s, akv_species_author_id($id), $uid, $mine);
    }

    /** Veřejný tvar do katalogu (bez poznámky admina). */
    function akv_sr_public(array $s): array
    {
        unset($s['admin_note']);
        return $s;
    }

    /** Text z těla požadavku. */
    function akv_sr_str(array $b, string $key): string
    {
        return isset($b[$key]) && is_string($b[$key]) ? akv_species_text($b[$key]) : '';
    }
}

// ---- katalog (veřejné)
if ($path === 'species/catalog' && $method === 'GET') {
    $overrides = akv_species_overrides();
    out([
        'ok'        => true,
        'version'   => akv_species_version_iso(),
        'species'   => array_map('akv_sr_public', akv_species_community()),
        'overrides' => (object)$overrides,
    ]);
}

// ---- nový komunitní druh
if ($path === 'species' && $method === 'POST') {
    $u = current_user();
    require_verified($u);
    [$data, $err] = akv_species_validate(body_json(), null, 'required');
    if ($err) {
        akv_sr_invalid($err);
    }
    $id = akv_species_slug((string)$data['latin']);
    if (strlen($id) < 2) {
        akv_sr_invalid(['latin' => t('Z názvu nejde vytvořit identifikátor.', 'An identifier cannot be made from this name.')]);
    }
    if (($other = akv_species_conflict($db, $id, (string)$data['latin'])) !== null) {
        out([
            'ok'      => false,
            'error'   => 'species_exists',
            'message' => t('Tenhle druh už v knihovně je.', 'This species is already in the library.'),
            'id'      => $other,
        ], 409);
    }
    akv_sr_limit('species_new', $u, 5);
    akv_species_insert($db, $id, (int)$u['id'], $data);
    out(['ok' => true, 'species' => akv_sr_out($db, $id, $u)], 201);
}

// ---- smazání poznámky (před obecnými trasami druhu)
if (preg_match('#^species/notes/(\d+)/delete$#', $path, $m) && $method === 'POST') {
    $u = current_user();
    $n = akv_species_note_get($db, (int)$m[1]);
    if (!$n) {
        fail('not_found', 404, t('Poznámka neexistuje.', 'Note not found.'));
    }
    if ((int)$n['user_id'] !== (int)$u['id'] && !akv_sr_is_admin($u)) {
        fail('forbidden', 403, t('Cizí poznámku smazat nejde.', 'You cannot delete someone else’s note.'));
    }
    $db->prepare('DELETE FROM species_notes WHERE id = ?')->execute([(int)$n['id']]);
    out(['ok' => true]);
}

// ---- admin
if ($path === 'admin/species/queue' && $method === 'GET') {
    current_admin();
    $rows = $db->query("SELECT c.*, u.public_name FROM community_species c LEFT JOIN users u ON u.id = c.user_id
                         WHERE c.status IN ('community','hidden') ORDER BY c.id DESC LIMIT 200")->fetchAll();
    $ratings = akv_species_ratings($db);
    $new = [];
    $hidden = [];
    foreach ($rows as $r) {
        $s = akv_species_row_out($r, $ratings[(string)$r['species_id']] ?? null);
        if ($r['status'] === 'hidden') {
            $hidden[] = $s;
        } else {
            $new[] = $s;
        }
    }
    $changes = [];
    foreach (akv_species_open_changes($db) as $r) {
        $cur = akv_species_current($db, (string)$r['species_id']);
        $changes[] = akv_species_change_out($r, $cur, null) + [
            'species' => $cur ? ['id' => $cur['id'], 'latin' => $cur['latin'], 'cz' => $cur['cz'], 'en' => $cur['en'] ?? '', 'community' => !empty($cur['community'])] : null,
        ];
    }
    $st = $db->query('SELECT n.*, u.public_name FROM species_notes n JOIN users u ON u.id = n.user_id ORDER BY n.id DESC LIMIT 50');
    $notes = array_map(fn($r) => akv_species_note_out($r, null), $st->fetchAll());
    out(['ok' => true, 'new_species' => $new, 'hidden_species' => $hidden, 'changes' => $changes, 'notes' => $notes]);
}

if (preg_match('#^admin/species/changes/(\d+)$#', $path, $m) && $method === 'POST') {
    $a = current_admin();
    $b = body_json();
    $row = akv_species_change_get($db, (int)$m[1]);
    if (!$row) {
        fail('not_found', 404, t('Návrh neexistuje.', 'Suggestion not found.'));
    }
    if ($row['status'] !== 'open') {
        fail('already_decided', 409, t('O návrhu už bylo rozhodnuto.', 'This suggestion has already been decided.'));
    }
    $action = (string)($b['action'] ?? '');
    $note = isset($b['note']) && is_string($b['note']) ? mb_substr(trim($b['note']), 0, 500) : null;
    $id = (string)$row['species_id'];
    $cur = akv_species_current($db, $id);
    if ($action === 'reject') {
        akv_species_close_change($db, (int)$row['id'], 'rejected', $note, (int)$a['id']);
    } elseif ($action === 'accept') {
        if ($cur === null) {
            fail('not_found', 404, t('Druh už neexistuje.', 'The species no longer exists.'));
        }
        $fields = json_decode((string)$row['fields'], true);
        $fields = is_array($fields) ? $fields : [];
        if (isset($b['fields']) && is_array($b['fields'])) {
            $fields = $b['fields']; // admin smí návrh před přijetím upravit
        }
        $fields = array_intersect_key($fields, array_flip(akv_species_fields()));
        if (!$fields) {
            fail('no_change', 422, t('Návrh nemá žádné změny.', 'The suggestion has no changes.'));
        }
        [$clean, $err] = akv_species_validate($fields, $cur, !empty($cur['community']) ? 'optional' : 'none');
        if ($err) {
            akv_sr_invalid($err);
        }
        $applied = akv_species_diff($cur, $clean, array_keys($fields));
        akv_species_apply($db, $id, $clean);
        akv_species_close_change($db, (int)$row['id'], 'accepted', $note, (int)$a['id'], $applied);
    } else {
        fail('bad_action', 422, t('Neznámá akce.', 'Unknown action.'));
    }
    out(['ok' => true, 'change' => akv_species_change_out(akv_species_change_get($db, (int)$m[1]), akv_species_current($db, $id), null)]);
}

if (preg_match('#^admin/species/notes/(\d+)$#', $path, $m) && $method === 'POST') {
    current_admin();
    $n = akv_species_note_get($db, (int)$m[1]);
    if (!$n) {
        fail('not_found', 404, t('Poznámka neexistuje.', 'Note not found.'));
    }
    $hidden = !empty(body_json()['hidden']) ? 1 : 0;
    $db->prepare('UPDATE species_notes SET is_hidden = ? WHERE id = ?')->execute([$hidden, (int)$n['id']]);
    out(['ok' => true, 'note' => akv_species_note_out(akv_species_note_get($db, (int)$n['id']), null)]);
}

if (preg_match('#^admin/species/([a-z0-9-]{2,64})$#', $path, $m) && $method === 'POST') {
    current_admin();
    $b = body_json();
    $id = $m[1];
    if (!akv_species_community_row($db, $id)) {
        fail('not_found', 404, t('Komunitní druh neexistuje.', 'Community species not found.'));
    }
    $note = isset($b['note']) && is_string($b['note']) ? mb_substr(trim($b['note']), 0, 500) : null;
    $action = (string)($b['action'] ?? '');
    if (!akv_species_moderate($db, $id, $action, $note)) {
        fail('bad_action', 422, t('Neznámá akce.', 'Unknown action.'));
    }
    if ($action === 'delete') {
        out(['ok' => true, 'deleted' => true]);
    }
    $row = akv_species_community_row($db, $id);
    out(['ok' => true, 'species' => akv_species_row_out($row, akv_species_rating_of($db, $id))]);
}

// ---- trasy jednoho druhu
if (preg_match('#^species/([a-z0-9-]{2,64})/(edit|rate|social|notes|changes)$#', $path, $m)) {
    $id = $m[1];
    $what = $m[2];

    // veřejné čtení
    if ($what === 'social' && $method === 'GET') {
        $u = current_user(false);
        $admin = akv_sr_is_admin($u);
        $uid = $u ? (int)$u['id'] : null;
        $s = $admin ? akv_species_current($db, $id) : akv_species_find($id);
        if ($s === null) {
            fail('not_found', 404, t('Neznámý druh.', 'Unknown species.'));
        }
        $langs = akv_species_langs($_GET['langs'] ?? null);
        $community = !empty($s['community']);
        $rating = $community ? akv_species_rating_of($db, $id) : ['rating' => null, 'ratings' => 0];
        $mine = $uid !== null ? akv_species_my_ratings($db, $uid, $id) : [];
        $notes = array_map(fn($r) => akv_species_note_out($r, $uid), akv_species_notes($db, $id, $langs, $uid, $admin));
        $changes = array_map(fn($r) => akv_species_change_out($r, $s, $uid), akv_species_changes($db, $id, $langs, $admin));
        $author = akv_species_author_id($id);
        out([
            'ok'        => true,
            'notes'     => $notes,
            'changes'   => $changes,
            'rating'    => $rating['rating'],
            'ratings'   => $rating['ratings'],
            'my_rating' => (int)($mine[$id] ?? 0),
            'sources'   => (string)($s['sources'] ?? ''),
            'can_edit'  => $u !== null && ($admin || ($community && $author !== null && $author === $uid)),
            'community' => $community,
            'status'    => $community ? (string)$s['status'] : null,
        ]);
    }

    if ($method === 'POST') {
        $u = current_user();
        $admin = akv_sr_is_admin($u);
        $uid = (int)$u['id'];
        $b = body_json();

        if ($what === 'rate') {
            require_verified($u);
            $s = akv_species_find($id);
            if ($s === null || empty($s['community'])) {
                fail('not_found', 404, t('Hodnotit jde jen komunitní druhy.', 'Only community species can be rated.'));
            }
            if (akv_species_author_id($id) === $uid) {
                fail('own_species', 403, t('Vlastní druh hodnotit nejde.', 'You cannot rate your own species.'));
            }
            $r = $b['rating'] ?? null;
            if (!is_int($r) && !(is_string($r) && ctype_digit($r))) {
                fail('bad_rating', 422, t('Hodnocení je číslo 1 až 5 (0 = zrušit).', 'The rating is a number from 1 to 5 (0 = remove).'));
            }
            $r = (int)$r;
            if ($r < 0 || $r > 5) {
                fail('bad_rating', 422, t('Hodnocení je číslo 1 až 5 (0 = zrušit).', 'The rating is a number from 1 to 5 (0 = remove).'));
            }
            akv_species_rate($db, $id, $uid, $r);
            $agg = akv_species_rating_of($db, $id);
            out(['ok' => true, 'rating' => $agg['rating'], 'ratings' => $agg['ratings'], 'my_rating' => $r]);
        }

        if ($what === 'edit') {
            require_verified($u);
            $cur = $admin ? akv_species_current($db, $id) : akv_species_find($id);
            if ($cur === null) {
                fail('not_found', 404, t('Neznámý druh.', 'Unknown species.'));
            }
            $community = !empty($cur['community']);
            if (!$admin && !($community && akv_species_author_id($id) === $uid)) {
                fail('forbidden', 403, t('Upravit smí jen autor druhu nebo admin.', 'Only the author or an admin can edit this species.'));
            }
            [$data, $err] = akv_species_validate($b, $cur, $community ? 'required' : 'none');
            if ($err) {
                akv_sr_invalid($err);
            }
            if ($community && mb_strtolower((string)$data['latin']) !== mb_strtolower((string)$cur['latin'])) {
                foreach (array_merge(akv_species_all(), akv_species_builtin()) as $o) {
                    if ($o['id'] !== $id && mb_strtolower((string)$o['latin']) === mb_strtolower((string)$data['latin'])) {
                        out(['ok' => false, 'error' => 'species_exists', 'message' => t('Tenhle druh už v knihovně je.', 'This species is already in the library.'), 'id' => $o['id']], 409);
                    }
                }
            }
            akv_sr_limit('species_edit', $u, 30);
            akv_species_apply($db, $id, $data);
            out(['ok' => true, 'species' => akv_sr_out($db, $id, $u)]);
        }

        if ($what === 'notes') {
            require_verified($u);
            if (akv_species_find($id) === null) {
                fail('not_found', 404, t('Neznámý druh.', 'Unknown species.'));
            }
            $body = akv_sr_str($b, 'body');
            if ($msg = akv_species_note_problem($body)) {
                fail('note_invalid', 422, $msg);
            }
            akv_sr_limit('species_note', $u, 20);
            $nid = akv_species_add_note($db, $uid, $id, $body, akv_species_post_lang($b['lang'] ?? null));
            out(['ok' => true, 'note' => akv_species_note_out((array)akv_species_note_get($db, $nid), $uid)], 201);
        }

        if ($what === 'changes') {
            require_verified($u);
            $cur = akv_species_find($id);
            if ($cur === null) {
                fail('not_found', 404, t('Neznámý druh.', 'Unknown species.'));
            }
            $fields = $b['fields'] ?? null;
            if (!is_array($fields) || !$fields || array_is_list($fields)) {
                akv_sr_invalid(['fields' => t('Vyber aspoň jedno pole k opravě.', 'Pick at least one field to correct.')]);
            }
            $bad = array_diff(array_keys($fields), akv_species_fields());
            if ($bad) {
                akv_sr_invalid(array_fill_keys(array_map('strval', $bad), t('Tohle pole nejde upravit.', 'This field cannot be edited.')));
            }
            [$clean, $err] = akv_species_validate($fields, $cur, 'none');
            $keep = array_keys($fields);
            if (array_intersect(['tMin', 'tMax'], $keep)) {
                $keep[] = 'tMax';
            }
            if (array_intersect(['phMin', 'phMax'], $keep)) {
                $keep[] = 'phMax';
            }
            $err = array_intersect_key($err, array_flip($keep));
            if ($err) {
                akv_sr_invalid($err);
            }
            $diff = akv_species_diff($cur, $clean, array_keys($fields));
            if (!$diff) {
                fail('no_change', 422, t('Návrh nic nemění.', 'The suggestion changes nothing.'));
            }
            $reason = akv_sr_str($b, 'reason');
            if ($msg = akv_species_reason_problem($reason)) {
                akv_sr_invalid(['reason' => $msg]);
            }
            $src = akv_sr_str($b, 'sources');
            if ($msg = akv_species_sources_problem($src, false)) {
                akv_sr_invalid(['sources' => $msg]);
            }
            akv_sr_limit('species_change', $u, 20);
            $cid = akv_species_add_change($db, $uid, $id, $diff, $reason, $src, akv_species_post_lang($b['lang'] ?? null));
            out(['ok' => true, 'change' => akv_species_change_out((array)akv_species_change_get($db, $cid), $cur, $uid)], 201);
        }
    }
}
