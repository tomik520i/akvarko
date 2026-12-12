<?php
declare(strict_types=1);

// Nastaví / zruší admina u účtu:
//   php make_admin.php <email|#id> [--remove]
if (PHP_SAPI !== 'cli') {
    exit(1);
}
require dirname(__DIR__) . '/bootstrap.php';
require_once dirname(__DIR__) . '/accounts.php';

$args = array_slice($argv, 1);
$remove = in_array('--remove', $args, true);
$args = array_values(array_filter($args, fn($a) => $a !== '--remove'));
$who = trim($args[0] ?? '');
if ($who === '') {
    fwrite(STDERR, "Použití: php make_admin.php <email|#id> [--remove]\n");
    exit(1);
}

$db = akv_db();
if ($who[0] === '#' && ctype_digit(substr($who, 1))) {
    $st = $db->prepare('SELECT * FROM users WHERE id = ?');
    $st->execute([(int)substr($who, 1)]);
} else {
    $email = akv_norm_email($who);
    if ($email === null) {
        fwrite(STDERR, "Neplatný e-mail ani #id.\n");
        exit(1);
    }
    $st = $db->prepare('SELECT * FROM users WHERE email = ?');
    $st->execute([$email]);
}
$u = $st->fetch();
if (!$u) {
    fwrite(STDERR, "Účet nenalezen (e-mail musí být ověřený).\n");
    exit(1);
}

if ($remove) {
    $db->prepare('UPDATE users SET is_admin = 0 WHERE id = ?')->execute([$u['id']]);
    echo "Účet #{$u['id']} ({$u['public_name']}) už není admin.\n";
} else {
    $db->prepare('UPDATE users SET is_admin = 1 WHERE id = ?')->execute([$u['id']]);
    $u['is_admin'] = 1;
    akv_admin_row($db, $u);
    echo "Účet #{$u['id']} ({$u['public_name']}) je admin.\n";
}
