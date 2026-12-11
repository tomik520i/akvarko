<?php
declare(strict_types=1);

// Použití:  php migrate.php /cesta/k/schema.sql
if (PHP_SAPI !== 'cli') {
    exit(1);
}
require dirname(__DIR__) . '/bootstrap.php';

$file = $argv[1] ?? '';
if ($file !== '-' && !is_file($file)) {
    fwrite(STDERR, "Použití: php migrate.php schema.sql   (nebo - pro stdin)\n");
    exit(1);
}
$sql = (string)file_get_contents($file === '-' ? 'php://stdin' : $file);
$sql = preg_replace('/^\s*--.*$/m', '', $sql);
$db = akv_db();
$n = 0;
foreach (array_filter(array_map('trim', explode(';', $sql))) as $stmt) {
    $db->exec($stmt);
    $n++;
}
echo "OK – provedeno $n příkazů.\n";
foreach ($db->query('SHOW TABLES')->fetchAll(PDO::FETCH_COLUMN) as $t) {
    echo " - $t\n";
}
