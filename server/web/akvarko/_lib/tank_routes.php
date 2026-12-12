<?php
declare(strict_types=1);

// Trasy API sdílených (rodinných) akvárií – vkládá se z api/index.php uvnitř try bloku.

const AKV_TANK_MAX_MEMBERS = 10;
const AKV_TANK_MAX_PER_USER = 20;
const AKV_TANK_DATA_MAX = 65536;
const AKV_TANK_CODE_CHARS = 'ABCDEFGHJKMNPQRSTUVWXYZ23456789';

if (!function_exists('akv_tk_not_found')) {
    function akv_tk_not_found(): never
    {
        fail('not_found', 404, t('Sdílené akvárium neexistuje nebo v něm nejsi.', 'This shared aquarium doesn’t exist or you aren’t in it.'));
    }

    /** Role uživatele v akváriu, nebo null. */
    function akv_tk_role(PDO $db, int $tankId, int $userId): ?string
    {
        $st = $db->prepare('SELECT role FROM shared_tank_members WHERE tank_id = ? AND user_id = ?');
        $st->execute([$tankId, $userId]);
        $r = $st->fetchColumn();
        return $r === false ? null : (string)$r;
    }

    /** Člen -> role, jinak 404. */
    function akv_tk_member(PDO $db, int $tankId, array $u): string
    {
        $role = akv_tk_role($db, $tankId, (int)$u['id']);
        if ($role === null) {
            akv_tk_not_found();
        }
        return $role;
    }

    function akv_tk_owner(PDO $db, int $tankId, array $u): void
    {
        if (akv_tk_member($db, $tankId, $u) !== 'owner') {
            fail('forbidden', 403, t('Tohle smí jen vlastník akvária.', 'Only the owner of the aquarium can do this.'));
        }
    }

    /** Tank pro výstup: pole řádků -> [tank]. */
    function akv_tk_out_many(PDO $db, array $rows, int $meId): array
    {
        if (!$rows) {
            return [];
        }
        $ids = array_map(fn($r) => (int)$r['id'], $rows);
        $in = implode(',', $ids);
        $members = [];
        foreach ($db->query("SELECT m.tank_id, m.user_id, m.role, u.public_name FROM shared_tank_members m JOIN users u ON u.id = m.user_id
                             WHERE m.tank_id IN ($in) ORDER BY m.joined_at ASC, m.user_id ASC") as $m) {
            $members[(int)$m['tank_id']][] = [
                'user_id' => (int)$m['user_id'],
                'name'    => $m['public_name'],
                'role'    => $m['role'],
                'me'      => (int)$m['user_id'] === $meId,
            ];
        }
        $out = [];
        foreach ($rows as $r) {
            $tid = (int)$r['id'];
            $mine = null;
            foreach ($members[$tid] ?? [] as $m) {
                if ($m['me']) {
                    $mine = $m['role'];
                }
            }
            $data = json_decode((string)$r['data'], true);
            $out[] = [
                'id'         => $tid,
                'name'       => $r['name'],
                'role'       => $mine ?? 'member',
                'version'    => (int)$r['version'],
                'updated_at' => akv_iso($r['updated_at']),
                'data'       => $data ?? new stdClass(),
                'members'    => $members[$tid] ?? [],
            ];
        }
        return $out;
    }

    function akv_tk_out(PDO $db, int $tankId, int $meId): array
    {
        $st = $db->prepare('SELECT * FROM shared_tanks WHERE id = ?');
        $st->execute([$tankId]);
        $r = $st->fetch();
        if (!$r) {
            akv_tk_not_found();
        }
        return akv_tk_out_many($db, [$r], $meId)[0];
    }

    function akv_tk_count(PDO $db, int $userId): int
    {
        $st = $db->prepare('SELECT COUNT(*) FROM shared_tank_members WHERE user_id = ?');
        $st->execute([$userId]);
        return (int)$st->fetchColumn();
    }

    function akv_tk_limit_user(PDO $db, int $userId): void
    {
        if (akv_tk_count($db, $userId) >= AKV_TANK_MAX_PER_USER) {
            fail('tank_limit', 409, t('Můžeš sdílet nejvýš 20 akvárií.', 'You can share at most 20 aquariums.'));
        }
    }

    /** Snímek z těla -> JSON text (max 64 KB), jinak 422. */
    function akv_tk_data(array $b): string
    {
        $d = $b['data'] ?? null;
        if (is_string($d)) {
            $d = json_decode($d, true);
        }
        if (!is_array($d)) {
            fail('data_invalid', 422, t('Chybí data akvária.', 'Aquarium data is missing.'));
        }
        $json = json_encode($d, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
        if ($json === false || strlen($json) > AKV_TANK_DATA_MAX) {
            fail('data_too_big', 413, t('Data akvária jsou příliš velká.', 'The aquarium data is too large.'));
        }
        return $json;
    }

    function akv_tk_name(array $b, bool $required): ?string
    {
        if (!array_key_exists('name', $b)) {
            if ($required) {
                fail('name_invalid', 422, t('Pojmenuj akvárium.', 'Give the aquarium a name.'));
            }
            return null;
        }
        $name = akv_clean_text((string)$b['name'], 80);
        if ($name === '') {
            fail('name_invalid', 422, t('Pojmenuj akvárium.', 'Give the aquarium a name.'));
        }
        return $name;
    }

    function akv_tk_norm_code(string $c): string
    {
        return preg_replace('/[^A-Z0-9]/', '', strtoupper($c)) ?? '';
    }

    function akv_tk_new_code(): string
    {
        $c = '';
        $n = strlen(AKV_TANK_CODE_CHARS);
        for ($i = 0; $i < 8; $i++) {
            $c .= AKV_TANK_CODE_CHARS[random_int(0, $n - 1)];
        }
        return $c;
    }
}

if ($path === 'tanks' || str_starts_with($path, 'tanks/')) {
    $u = current_user();
    $uid = (int)$u['id'];

    // ---- moje akvária
    if ($path === 'tanks' && $method === 'GET') {
        $st = $db->prepare('SELECT t.* FROM shared_tanks t JOIN shared_tank_members m ON m.tank_id = t.id WHERE m.user_id = ? ORDER BY t.id ASC');
        $st->execute([$uid]);
        out(['ok' => true, 'tanks' => akv_tk_out_many($db, $st->fetchAll(), $uid)]);
    }

    // ---- nové sdílené akvárium
    if ($path === 'tanks' && $method === 'POST') {
        require_verified($u);
        $b = body_json();
        $name = akv_tk_name($b, true);
        $json = akv_tk_data($b);
        akv_tk_limit_user($db, $uid);
        $now = akv_now_utc();
        $db->beginTransaction();
        try {
            $db->prepare('INSERT INTO shared_tanks (owner_id, name, data, version, updated_by, created_at, updated_at) VALUES (?, ?, ?, 1, ?, ?, ?)')
               ->execute([$uid, $name, $json, $uid, $now, $now]);
            $tid = (int)$db->lastInsertId();
            $db->prepare('INSERT INTO shared_tank_members (tank_id, user_id, role, joined_at) VALUES (?, ?, "owner", ?)')->execute([$tid, $uid, $now]);
            $db->commit();
        } catch (Throwable $e) {
            $db->rollBack();
            throw $e;
        }
        out(['ok' => true, 'tank' => akv_tk_out($db, $tid, $uid)]);
    }

    // ---- připojení kódem
    if ($path === 'tanks/join' && $method === 'POST') {
        require_verified($u);
        if (!akv_rate_ok('tank_join', 'u' . $uid, 10, 900)) {
            rate_fail();
        }
        $code = akv_tk_norm_code((string)(body_json()['code'] ?? ''));
        $invalid = fn() => fail('invite_invalid', 404, t('Tenhle kód neplatí (je špatně, prošel nebo už byl použitý).', 'This code is not valid (wrong, expired or already used).'));
        if (strlen($code) !== 8) {
            $invalid();
        }
        $st = $db->prepare('SELECT * FROM shared_tank_invites WHERE code_hash = ? AND used_at IS NULL AND expires_at > ?');
        $st->execute([akv_hash_token($code), akv_now_utc()]);
        $inv = $st->fetch();
        if (!$inv) {
            $invalid();
        }
        $tid = (int)$inv['tank_id'];
        if (akv_tk_role($db, $tid, $uid) !== null) {
            out(['ok' => true, 'tank' => akv_tk_out($db, $tid, $uid)]);
        }
        $st = $db->prepare('SELECT COUNT(*) FROM shared_tank_members WHERE tank_id = ?');
        $st->execute([$tid]);
        if ((int)$st->fetchColumn() >= AKV_TANK_MAX_MEMBERS) {
            fail('tank_full', 409, t('V akváriu už je plno (nejvýš 10 lidí).', 'This aquarium is full (at most 10 people).'));
        }
        akv_tk_limit_user($db, $uid);
        $now = akv_now_utc();
        // jednorázové: kód si zabere jen ten, kdo ho první označí použitým
        $st = $db->prepare('UPDATE shared_tank_invites SET used_by = ?, used_at = ? WHERE id = ? AND used_at IS NULL');
        $st->execute([$uid, $now, $inv['id']]);
        if ($st->rowCount() !== 1) {
            $invalid();
        }
        $db->prepare('INSERT IGNORE INTO shared_tank_members (tank_id, user_id, role, joined_at) VALUES (?, ?, "member", ?)')->execute([$tid, $uid, $now]);
        out(['ok' => true, 'tank' => akv_tk_out($db, $tid, $uid)]);
    }

    // ---- události ostatních
    if ($path === 'tanks/events' && $method === 'GET') {
        out(['ok' => true] + akv_tank_events($db, $uid, max(0, (int)($_GET['after'] ?? 0))));
    }

    if (preg_match('#^tanks/(\d+)/(data|invite|feed|leave|remove|delete)$#', $path, $m) && $method === 'POST') {
        $tid = (int)$m[1];
        $action = $m[2];
        $role = akv_tk_member($db, $tid, $u);
        $b = body_json();

        if ($action === 'data') {
            $name = akv_tk_name($b, false);
            $json = akv_tk_data($b);
            $base = (int)($b['base_version'] ?? 0);
            $st = $db->prepare('UPDATE shared_tanks SET data = ?, name = COALESCE(?, name), version = version + 1, updated_by = ?, updated_at = ?
                                 WHERE id = ? AND version = ?');
            $st->execute([$json, $name, $uid, akv_now_utc(), $tid, $base]);
            if ($st->rowCount() !== 1) {
                out(['ok' => false, 'error' => 'conflict', 'message' => t('Akvárium mezitím upravil někdo jiný.', 'Someone else has edited the aquarium in the meantime.'),
                     'tank' => akv_tk_out($db, $tid, $uid)], 409);
            }
            out(['ok' => true, 'tank' => akv_tk_out($db, $tid, $uid)]);
        }

        if ($action === 'invite') {
            akv_tk_owner($db, $tid, $u);
            require_verified($u);
            if (!akv_rate_ok('tank_invite', 'u' . $uid, 20, 86400)) {
                rate_fail();
            }
            $st = $db->prepare('SELECT COUNT(*) FROM shared_tank_members WHERE tank_id = ?');
            $st->execute([$tid]);
            if ((int)$st->fetchColumn() >= AKV_TANK_MAX_MEMBERS) {
                fail('tank_full', 409, t('V akváriu už je plno (nejvýš 10 lidí).', 'This aquarium is full (at most 10 people).'));
            }
            $now = akv_now_utc();
            $exp = gmdate('Y-m-d H:i:s', time() + 7 * 86400);
            // pročistit staré pozvánky tohoto akvária
            $db->prepare('DELETE FROM shared_tank_invites WHERE tank_id = ? AND (expires_at < ? OR used_at IS NOT NULL) AND created_at < ?')
               ->execute([$tid, $now, gmdate('Y-m-d H:i:s', time() - 30 * 86400)]);
            $code = '';
            for ($try = 0; $try < 8; $try++) {
                $code = akv_tk_new_code();
                try {
                    $db->prepare('INSERT INTO shared_tank_invites (tank_id, code_hash, created_by, created_at, expires_at) VALUES (?, ?, ?, ?, ?)')
                       ->execute([$tid, akv_hash_token($code), $uid, $now, $exp]);
                    break;
                } catch (PDOException $e) {
                    if (!akv_is_duplicate($e) || $try === 7) {
                        throw $e;
                    }
                }
            }
            out(['ok' => true, 'code' => substr($code, 0, 4) . '-' . substr($code, 4), 'expires_at' => akv_iso($exp)]);
        }

        if ($action === 'feed') {
            $cid = akv_clean_text((string)($b['client_id'] ?? ''), 64);
            $kind = (string)($b['kind'] ?? '');
            if ($cid === '' || !in_array($kind, ['fed', 'skipped'], true)) {
                fail('bad_event', 422, t('Neplatná událost krmení.', 'Invalid feeding event.'));
            }
            $ts = strtotime((string)($b['at'] ?? ''));
            if ($ts === false) {
                fail('bad_event', 422, t('Neplatný čas krmení.', 'Invalid feeding time.'));
            }
            $now = time();
            $ts = min(max($ts, $now - 30 * 86400), $now + 3600);
            if (!akv_rate_ok('tank_feed', 'u' . $uid, 600, 3600)) {
                rate_fail();
            }
            $db->prepare('INSERT IGNORE INTO shared_tank_events (tank_id, user_id, kind, at, client_id, created_at) VALUES (?, ?, ?, ?, ?, ?)')
               ->execute([$tid, $uid, $kind, gmdate('Y-m-d H:i:s', $ts), $cid, akv_now_utc()]);
            $st = $db->prepare('SELECT id FROM shared_tank_events WHERE tank_id = ? AND client_id = ?');
            $st->execute([$tid, $cid]);
            out(['ok' => true, 'event_id' => (int)$st->fetchColumn()]);
        }

        if ($action === 'leave') {
            akv_tank_leave($db, $tid, $uid);
            out(['ok' => true]);
        }

        if ($action === 'remove') {
            akv_tk_owner($db, $tid, $u);
            $target = (int)($b['user_id'] ?? 0);
            if ($target === $uid) {
                fail('bad_target', 422, t('Sebe odebrat nejde – použij „Opustit sdílení“.', 'You can’t remove yourself – use “Leave”.'));
            }
            if (akv_tk_role($db, $tid, $target) === null) {
                fail('not_found', 404, t('Tenhle člen v akváriu není.', 'This person isn’t in the aquarium.'));
            }
            $db->prepare('DELETE FROM shared_tank_members WHERE tank_id = ? AND user_id = ?')->execute([$tid, $target]);
            out(['ok' => true, 'tank' => akv_tk_out($db, $tid, $uid)]);
        }

        if ($action === 'delete') {
            akv_tk_owner($db, $tid, $u);
            $db->prepare('DELETE FROM shared_tanks WHERE id = ?')->execute([$tid]);
            out(['ok' => true]);
        }
    }
}
