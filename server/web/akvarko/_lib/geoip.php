<?php
declare(strict_types=1);

/**
 * Minimalistická čtečka MaxMind DB (.mmdb) – jen ke zjištění země z IP adresy,
 * aby web mohl nabídnout výchozí jazyk. Data: DB-IP „IP to Country Lite“ (CC BY 4.0, https://db-ip.com).
 * IP adresy nikam neodcházejí – hledá se v lokálním souboru a nic se neukládá.
 * Formát: https://maxmind.github.io/MaxMind-DB/
 */
final class AkvMmdb
{
    /** @var resource */
    private $f;
    private int $nodeCount;
    private int $recordSize;
    private int $ipVersion;
    private int $nodeBytes;
    private int $treeSize;
    private int $ipv4Start = -1;

    public function __construct(string $path)
    {
        $f = @fopen($path, 'rb');
        if ($f === false) {
            throw new RuntimeException('mmdb: nelze otevřít');
        }
        $this->f = $f;
        $size = (int)fstat($f)['size'];
        $tail = min($size, 128 * 1024);
        $buf = $this->read($size - $tail, $tail);
        $pos = strrpos($buf, "\xAB\xCD\xEFMaxMind.com");
        if ($pos === false) {
            throw new RuntimeException('mmdb: chybí metadata');
        }
        $metaStart = $size - $tail + $pos + 14;
        [$meta] = $this->decode($metaStart, $metaStart);
        $this->nodeCount = (int)$meta['node_count'];
        $this->recordSize = (int)$meta['record_size'];
        $this->ipVersion = (int)$meta['ip_version'];
        if (!in_array($this->recordSize, [24, 28, 32], true)) {
            throw new RuntimeException('mmdb: nepodporovaná velikost záznamu');
        }
        $this->nodeBytes = intdiv($this->recordSize * 2, 8);
        $this->treeSize = $this->nodeBytes * $this->nodeCount;
    }

    /** ISO kód země (např. „CZ“) nebo null. */
    public function country(string $ip): ?string
    {
        $bin = @inet_pton($ip);
        if ($bin === false) {
            return null;
        }
        if (strlen($bin) === 16 && $this->ipVersion === 4) {
            return null;
        }
        $node = (strlen($bin) === 4 && $this->ipVersion === 6) ? $this->ipv4Start() : 0;
        $bits = strlen($bin) * 8;
        for ($i = 0; $i < $bits && $node < $this->nodeCount; $i++) {
            $bit = (ord($bin[$i >> 3]) >> (7 - ($i & 7))) & 1;
            $node = $this->record($node, $bit);
        }
        if ($node <= $this->nodeCount) {
            return null; // nenalezeno
        }
        $offset = $this->treeSize + ($node - $this->nodeCount); // = začátek dat + (záznam − počet uzlů − 16)
        [$rec] = $this->decode($offset, $this->treeSize + 16);
        $cc = is_array($rec) ? ($rec['country']['iso_code'] ?? null) : null;
        return is_string($cc) && strlen($cc) === 2 ? strtoupper($cc) : null;
    }

    private function ipv4Start(): int
    {
        if ($this->ipv4Start < 0) {
            $node = 0;
            for ($i = 0; $i < 96 && $node < $this->nodeCount; $i++) {
                $node = $this->record($node, 0);
            }
            $this->ipv4Start = $node;
        }
        return $this->ipv4Start;
    }

    private function record(int $node, int $bit): int
    {
        $b = $this->read($node * $this->nodeBytes, $this->nodeBytes);
        switch ($this->recordSize) {
            case 24:
                return unpack('N', "\0" . substr($b, $bit * 3, 3))[1];
            case 28:
                return $bit === 0
                    ? ((ord($b[3]) & 0xF0) << 20) | unpack('N', "\0" . substr($b, 0, 3))[1]
                    : ((ord($b[3]) & 0x0F) << 24) | unpack('N', "\0" . substr($b, 4, 3))[1];
            default:
                return unpack('N', substr($b, $bit * 4, 4))[1];
        }
    }

    private function read(int $offset, int $len): string
    {
        if ($len <= 0) {
            return '';
        }
        fseek($this->f, $offset);
        $s = fread($this->f, $len);
        if ($s === false || strlen($s) !== $len) {
            throw new RuntimeException('mmdb: čtení mimo soubor');
        }
        return $s;
    }

    /** @return array{0: mixed, 1: int} hodnota a pozice za ní */
    private function decode(int $off, int $base, int $depth = 0): array
    {
        if ($depth > 32) {
            throw new RuntimeException('mmdb: příliš hluboká data');
        }
        $ctrl = ord($this->read($off, 1));
        $off++;
        $type = $ctrl >> 5;
        if ($type === 1) { // ukazatel
            $ss = ($ctrl >> 3) & 3;
            $v = $ctrl & 7;
            $b = $this->read($off, $ss + 1);
            $off += $ss + 1;
            $p = match ($ss) {
                0 => ($v << 8) | ord($b[0]),
                1 => (($v << 16) | (ord($b[0]) << 8) | ord($b[1])) + 2048,
                2 => (($v << 24) | (ord($b[0]) << 16) | (ord($b[1]) << 8) | ord($b[2])) + 526336,
                default => unpack('N', $b)[1],
            };
            [$val] = $this->decode($base + $p, $base, $depth + 1);
            return [$val, $off];
        }
        if ($type === 0) { // rozšířený typ
            $type = 7 + ord($this->read($off, 1));
            $off++;
        }
        $size = $ctrl & 0x1f;
        if ($size >= 29) {
            $n = $size - 28;
            $b = $this->read($off, $n);
            $off += $n;
            $size = match ($n) {
                1 => 29 + ord($b),
                2 => 285 + unpack('n', $b)[1],
                default => 65821 + ((ord($b[0]) << 16) | (ord($b[1]) << 8) | ord($b[2])),
            };
        }
        switch ($type) {
            case 2: // UTF-8 řetězec
            case 4: // bajty
                return [$this->read($off, $size), $off + $size];
            case 3: // double
                return [unpack('E', $this->read($off, 8))[1], $off + 8];
            case 15: // float
                return [unpack('G', $this->read($off, 4))[1], $off + 4];
            case 5: case 6: case 9: case 10: case 8: // celá čísla
                $v = 0;
                $b = $this->read($off, $size);
                for ($i = 0; $i < $size; $i++) {
                    $v = ($v << 8) | ord($b[$i]);
                }
                if ($type === 8 && $size === 4 && $v >= 0x80000000) {
                    $v -= 0x100000000;
                }
                return [$v, $off + $size];
            case 7: // mapa
                $m = [];
                for ($i = 0; $i < $size; $i++) {
                    [$k, $off] = $this->decode($off, $base, $depth + 1);
                    [$val, $off] = $this->decode($off, $base, $depth + 1);
                    $m[(string)$k] = $val;
                }
                return [$m, $off];
            case 11: // pole
                $a = [];
                for ($i = 0; $i < $size; $i++) {
                    [$a[], $off] = $this->decode($off, $base, $depth + 1);
                }
                return [$a, $off];
            case 14: // bool
                return [$size !== 0, $off];
            default: // kontejner, konec dat… nepotřebujeme
                return [null, $off + $size];
        }
    }
}

/** Země podle IP (jen veřejné adresy), null když nevíme. */
function akv_geo_country(string $ip): ?string
{
    if (filter_var($ip, FILTER_VALIDATE_IP, FILTER_FLAG_NO_PRIV_RANGE | FILTER_FLAG_NO_RES_RANGE) === false) {
        return null;
    }
    static $db = false;
    try {
        if ($db === false) {
            $path = akv_config()['geoip_db'] ?? '/var/www/akvarko-private/geoip/country.mmdb';
            $db = is_file($path) ? new AkvMmdb($path) : null;
        }
        return $db?->country($ip);
    } catch (Throwable) {
        $db = null;
        return null;
    }
}
