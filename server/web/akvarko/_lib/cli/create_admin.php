<?php
declare(strict_types=1);

// Založení admina / změna hesla:
//   php create_admin.php <jmeno>
// Heslo se zadává skrytě (2×).
if (PHP_SAPI !== 'cli') {
    exit(1);
}
require dirname(__DIR__) . '/bootstrap.php';

$user = $argv[1] ?? '';
if (!preg_match('/^[a-zA-Z0-9_.-]{3,40}$/', $user)) {
    fwrite(STDERR, "Použití: php create_admin.php <jmeno>  (3–40 znaků a-z 0-9 _ . -)\n");
    exit(1);
}

function ask_hidden(string $prompt): string
{
    echo $prompt;
    system('stty -echo');
    $v = rtrim((string)fgets(STDIN), "\r\n");
    system('stty echo');
    echo "\n";
    return $v;
}

$p1 = ask_hidden("Heslo pro '$user': ");
$p2 = ask_hidden('Heslo znovu: ');
if ($p1 !== $p2) {
    fwrite(STDERR, "Hesla se neshodují.\n");
    exit(1);
}
if (strlen($p1) < 10) {
    fwrite(STDERR, "Heslo musí mít aspoň 10 znaků.\n");
    exit(1);
}

$hash = password_hash($p1, PASSWORD_DEFAULT);
$db = akv_db();
$st = $db->prepare('SELECT id FROM admins WHERE username = ?');
$st->execute([$user]);
if ($id = $st->fetchColumn()) {
    $db->prepare('UPDATE admins SET password_hash = ? WHERE id = ?')->execute([$hash, $id]);
    $db->prepare('DELETE FROM admin_tokens WHERE admin_id = ?')->execute([$id]);
    echo "Heslo admina '$user' změněno (všechna přihlášení v appce odhlášena).\n";
} else {
    $db->prepare('INSERT INTO admins (username, password_hash, created_at) VALUES (?, ?, ?)')
       ->execute([$user, $hash, akv_now_utc()]);
    echo "Admin '$user' vytvořen.\n";
}
