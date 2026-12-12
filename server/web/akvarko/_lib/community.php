<?php
declare(strict_types=1);

/*
 * Komunitní mapa – anonymní souhrny:
 *  - jaké druhy lidé chovají spolu (jen z akvárií, která uživatel v appce sám nasdílel a zapnul „přispívat do mapy“),
 *  - zkušenosti se soužitím dvojic druhů (v pohodě / občas potíže / špatná zkušenost),
 *  - jak se druh u lidí chová (klidný / občas agresivní / agresivní).
 * Počítají se různí lidé, ne akvária. Počet menší než AKV_K se neukazuje (null), aby nešlo dohledat konkrétního člověka.
 */

require_once __DIR__ . '/species.php';

const AKV_K = 3;
const AKV_TEMPERS = ['calm', 'semi', 'aggressive'];

/** Platná id druhů: vestavěné (media/species.json) + komunitní kromě skrytých – id => true. */
function akv_species_ids(): array
{
    return array_fill_keys(array_keys(akv_species_index()), true);
}

/** Existuje viditelný druh s tímhle id? (skrytý komunitní druh neplatí) */
function akv_valid_species(mixed $id): bool
{
    return is_string($id) && isset(akv_species_index()[$id]);
}

/** Číslo jen od AKV_K výš, jinak null („málo dat“). */
function akv_k(int $n): ?int
{
    return $n >= AKV_K ? $n : null;
}

/** @return array{0: string, 1: string} seřazená dvojice */
function akv_pair(string $a, string $b): array
{
    return strcmp($a, $b) < 0 ? [$a, $b] : [$b, $a];
}

/**
 * Sdílené osádky od lidí, kteří přispívají do mapy.
 * @return array<int, array{user: int, species: string[]}>
 */
function akv_shared_tanks(PDO $db, ?int $excludeUser = null): array
{
    $sql = 'SELECT a.id, a.user_id, s.species_id
              FROM user_aquariums a
              JOIN users u ON u.id = a.user_id AND u.share_stats = 1 AND u.is_banned = 0
              JOIN user_stock s ON s.aquarium_id = a.id';
    $args = [];
    if ($excludeUser !== null) {
        $sql .= ' WHERE a.user_id <> ?';
        $args[] = $excludeUser;
    }
    $st = $db->prepare($sql);
    $st->execute($args);
    $tanks = [];
    foreach ($st as $r) {
        $id = (int)$r['id'];
        $tanks[$id] ??= ['user' => (int)$r['user_id'], 'species' => []];
        $tanks[$id]['species'][] = (string)$r['species_id'];
    }
    return $tanks;
}

/** Zkušenosti: ["a|b" => ['good'=>n,'mixed'=>n,'bad'=>n]] */
function akv_pair_ratings(PDO $db, ?array $onlyPairs = null): array
{
    $st = $db->query('SELECT r.species_a, r.species_b, r.rating, COUNT(*) AS n
                        FROM pair_ratings r JOIN users u ON u.id = r.user_id AND u.is_banned = 0
                       GROUP BY r.species_a, r.species_b, r.rating');
    $out = [];
    foreach ($st as $r) {
        $key = $r['species_a'] . '|' . $r['species_b'];
        if ($onlyPairs !== null && !isset($onlyPairs[$key])) {
            continue;
        }
        $out[$key] ??= ['good' => 0, 'mixed' => 0, 'bad' => 0];
        $out[$key][match ((int)$r['rating']) { 1 => 'good', 0 => 'mixed', default => 'bad' }] += (int)$r['n'];
    }
    return $out;
}

function akv_temper_votes(PDO $db, string $species): array
{
    $st = $db->prepare('SELECT v.temper, COUNT(*) AS n FROM species_temper_votes v
                          JOIN users u ON u.id = v.user_id AND u.is_banned = 0
                         WHERE v.species_id = ? GROUP BY v.temper');
    $st->execute([$species]);
    $out = array_fill_keys(AKV_TEMPERS, 0);
    foreach ($st as $r) {
        $out[$r['temper']] = (int)$r['n'];
    }
    return $out;
}

/** Komunitní údaje o jednom druhu (pro detail v appce a mapu na webu). */
function akv_comm_species(PDO $db, string $id, ?int $uid): array
{
    $keepers = [];
    $partners = [];   // partner => [user => true]
    foreach (akv_shared_tanks($db) as $t) {
        if (!in_array($id, $t['species'], true)) {
            continue;
        }
        $keepers[$t['user']] = true;
        foreach ($t['species'] as $o) {
            if ($o !== $id) {
                $partners[$o][$t['user']] = true;
            }
        }
    }
    $ratings = [];
    foreach (akv_pair_ratings($db) as $key => $c) {
        [$a, $b] = explode('|', $key);
        if ($a === $id || $b === $id) {
            $ratings[$a === $id ? $b : $a] = $c;
        }
    }
    $list = [];
    foreach (array_unique(array_merge(array_keys($partners), array_keys($ratings))) as $o) {
        $users = akv_k(count($partners[$o] ?? []));
        $r = $ratings[$o] ?? ['good' => 0, 'mixed' => 0, 'bad' => 0];
        if ($users === null && array_sum($r) === 0) {
            continue;
        }
        $list[] = ['id' => $o, 'users' => $users] + $r;
    }
    usort($list, fn($x, $y) => (($y['users'] ?? 0) + $y['good'] + $y['mixed'] + $y['bad'])
        <=> (($x['users'] ?? 0) + $x['good'] + $x['mixed'] + $x['bad']));

    $mine = ['temper' => null, 'ratings' => (object)[]];
    if ($uid !== null) {
        $st = $db->prepare('SELECT temper FROM species_temper_votes WHERE user_id = ? AND species_id = ?');
        $st->execute([$uid, $id]);
        $mine['temper'] = $st->fetchColumn() ?: null;
        $st = $db->prepare('SELECT species_a, species_b, rating FROM pair_ratings WHERE user_id = ? AND (species_a = ? OR species_b = ?)');
        $st->execute([$uid, $id, $id]);
        $r = [];
        foreach ($st as $row) {
            $r[$row['species_a'] === $id ? $row['species_b'] : $row['species_a']] = (int)$row['rating'];
        }
        $mine['ratings'] = (object)$r;
    }
    return [
        'species'  => $id,
        'keepers'  => akv_k(count($keepers)),
        'partners' => $list,
        'temper'   => akv_temper_votes($db, $id),
        'mine'     => $mine,
    ];
}

/**
 * Kolik dalších lidí má stejnou / podobnou osádku (Jaccardova podobnost ≥ 0,5) a co k ní nejčastěji přidávají.
 * @param string[] $species
 */
function akv_comm_similar(PDO $db, array $species, ?int $excludeUser): array
{
    $set = array_values(array_unique(array_filter($species, 'akv_valid_species')));
    $exact = [];
    $similar = [];
    $additions = []; // druh => [user => true]
    if ($set) {
        foreach (akv_shared_tanks($db, $excludeUser) as $t) {
            $inter = count(array_intersect($set, $t['species']));
            $union = count(array_unique(array_merge($set, $t['species'])));
            if ($inter === count($set)) {
                $exact[$t['user']] = true;
            }
            if ($union > 0 && $inter / $union >= 0.5) {
                $similar[$t['user']] = true;
                foreach (array_diff($t['species'], $set) as $o) {
                    $additions[$o][$t['user']] = true;
                }
            }
        }
    }
    $add = [];
    foreach ($additions as $o => $users) {
        if (($n = akv_k(count($users))) !== null) {
            $add[] = ['id' => $o, 'users' => $n];
        }
    }
    usort($add, fn($a, $b) => $b['users'] <=> $a['users']);

    // zkušenosti s dvojicemi uvnitř osádky
    $want = [];
    for ($i = 0; $i < count($set); $i++) {
        for ($j = $i + 1; $j < count($set); $j++) {
            [$a, $b] = akv_pair($set[$i], $set[$j]);
            $want["$a|$b"] = true;
        }
    }
    $pairs = [];
    foreach (akv_pair_ratings($db, $want) as $key => $c) {
        [$a, $b] = explode('|', $key);
        $pairs[] = ['a' => $a, 'b' => $b] + $c;
    }
    return [
        'users_exact'   => akv_k(count($exact)),
        'users_similar' => akv_k(count($similar)),
        'additions'     => array_slice($add, 0, 6),
        'pairs'         => $pairs,
    ];
}

/** Celá mapa pro web: uzly (druhy s chovateli) a hrany (dvojice chované spolu / hodnocené). */
function akv_comm_map(PDO $db): array
{
    $keepers = [];
    $pairs = [];
    $users = [];
    $tanks = akv_shared_tanks($db);
    foreach ($tanks as $t) {
        $users[$t['user']] = true;
        $sp = array_values(array_unique($t['species']));
        foreach ($sp as $s) {
            $keepers[$s][$t['user']] = true;
        }
        for ($i = 0; $i < count($sp); $i++) {
            for ($j = $i + 1; $j < count($sp); $j++) {
                [$a, $b] = akv_pair($sp[$i], $sp[$j]);
                $pairs["$a|$b"][$t['user']] = true;
            }
        }
    }
    $ratings = akv_pair_ratings($db);
    $edges = [];
    foreach (array_unique(array_merge(array_keys($pairs), array_keys($ratings))) as $key) {
        $n = akv_k(count($pairs[$key] ?? []));
        $r = $ratings[$key] ?? ['good' => 0, 'mixed' => 0, 'bad' => 0];
        if ($n === null && array_sum($r) === 0) {
            continue;
        }
        [$a, $b] = explode('|', $key);
        $edges[] = ['a' => $a, 'b' => $b, 'users' => $n] + $r;
    }
    $nodes = [];
    foreach ($keepers as $s => $u) {
        if (($n = akv_k(count($u))) !== null) {
            $nodes[$s] = $n;
        }
    }
    $tempers = [];
    $st = $db->query('SELECT v.species_id, v.temper, COUNT(*) AS n FROM species_temper_votes v
                        JOIN users u ON u.id = v.user_id AND u.is_banned = 0 GROUP BY v.species_id, v.temper');
    foreach ($st as $r) {
        $tempers[$r['species_id']] ??= array_fill_keys(AKV_TEMPERS, 0);
        $tempers[$r['species_id']][$r['temper']] = (int)$r['n'];
    }
    $ratingCount = (int)$db->query('SELECT COUNT(*) FROM pair_ratings')->fetchColumn();
    return [
        'k'       => AKV_K,
        'totals'  => ['keepers' => akv_k(count($users)), 'tanks' => akv_k(count($tanks)), 'ratings' => $ratingCount],
        'keepers' => (object)$nodes,
        'edges'   => $edges,
        'tempers' => (object)$tempers,
    ];
}

/** Uloží nasdílená akvária uživatele (nahradí předchozí stav). */
function akv_sync_aquariums(PDO $db, int $uid, array $aquariums): int
{
    $now = akv_now_utc();
    $keep = [];
    $db->beginTransaction();
    try {
        foreach (array_slice($aquariums, 0, 30) as $a) {
            if (!is_array($a)) {
                continue;
            }
            $local = (int)($a['local_id'] ?? 0);
            if ($local <= 0) {
                continue;
            }
            $name = akv_clean_text((string)($a['name'] ?? ''), 60) ?: '?';
            $vol = max(1, min(10000, (int)($a['volume_l'] ?? 0)));
            $water = in_array($a['water_type'] ?? '', ['COLD', 'MARINE'], true) ? $a['water_type'] : 'TROPICAL';
            $temp = isset($a['target_temp']) && is_numeric($a['target_temp']) ? max(0, min(40, (float)$a['target_temp'])) : null;
            $level = in_array($a['level'] ?? null, ['OK', 'WARN', 'BAD'], true) ? $a['level'] : null;
            $streak = max(0, min(3650, (int)($a['streak_days'] ?? 0)));
            $feeds = max(0, min(500, (int)($a['feeds_30d'] ?? 0)));
            $lastFed = null;
            if (!empty($a['last_fed_at']) && ($ts = strtotime((string)$a['last_fed_at'])) !== false) {
                $lastFed = gmdate('Y-m-d H:i:s', min($ts, time()));
            }
            $db->prepare('INSERT INTO user_aquariums (user_id, local_id, name, volume_l, water_type, target_temp, level, streak_days, last_fed_at, feeds_30d, updated_at)
                          VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                          ON DUPLICATE KEY UPDATE name = VALUES(name), volume_l = VALUES(volume_l), water_type = VALUES(water_type),
                            target_temp = VALUES(target_temp), level = VALUES(level), streak_days = VALUES(streak_days),
                            last_fed_at = VALUES(last_fed_at), feeds_30d = VALUES(feeds_30d), updated_at = VALUES(updated_at)')
               ->execute([$uid, $local, $name, $vol, $water, $temp, $level, $streak, $lastFed, $feeds, $now]);
            $st = $db->prepare('SELECT id FROM user_aquariums WHERE user_id = ? AND local_id = ?');
            $st->execute([$uid, $local]);
            $aid = (int)$st->fetchColumn();
            $keep[] = $aid;
            $db->prepare('DELETE FROM user_stock WHERE aquarium_id = ?')->execute([$aid]);
            $ins = $db->prepare('INSERT INTO user_stock (aquarium_id, species_id, count) VALUES (?, ?, ?)
                                 ON DUPLICATE KEY UPDATE count = VALUES(count)');
            foreach (array_slice((array)($a['stock'] ?? []), 0, 80) as $s) {
                $sid = $s['id'] ?? null;
                $cnt = (int)($s['count'] ?? 0);
                if (akv_valid_species($sid) && $cnt > 0) {
                    $ins->execute([$aid, $sid, min(999, $cnt)]);
                }
            }
        }
        if ($keep) {
            $in = implode(',', array_fill(0, count($keep), '?'));
            $db->prepare("DELETE FROM user_aquariums WHERE user_id = ? AND id NOT IN ($in)")->execute(array_merge([$uid], $keep));
        } else {
            $db->prepare('DELETE FROM user_aquariums WHERE user_id = ?')->execute([$uid]);
        }
        $db->commit();
    } catch (Throwable $e) {
        $db->rollBack();
        throw $e;
    }
    return count($keep);
}
