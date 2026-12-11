<?php
declare(strict_types=1);
require __DIR__ . '/_lib/bootstrap.php';
require __DIR__ . '/_lib/layout.php';

akv_session_start('akv_web');

$flash = null;
$old = ['name' => '', 'email' => '', 'kind' => 'napad', 'body' => ''];

if (($_SERVER['REQUEST_METHOD'] ?? 'GET') === 'POST') {
    $old = [
        'name'  => akv_clean_text((string)($_POST['name'] ?? ''), 80),
        'email' => akv_clean_text((string)($_POST['email'] ?? ''), 190),
        'kind'  => (string)($_POST['kind'] ?? 'jine'),
        'body'  => akv_clean_text((string)($_POST['body'] ?? ''), 4000),
    ];
    $formTs = (int)($_SESSION['fb_ts'] ?? 0);
    $csrfOk = hash_equals((string)($_SESSION['fb_csrf'] ?? ''), (string)($_POST['csrf'] ?? ''));

    if (!$csrfOk) {
        $flash = ['err', 'Formulář vypršel, odešli ho prosím znovu.'];
    } elseif (($_POST['website'] ?? '') !== '' || time() - $formTs < 3) {
        // honeypot / bot – tváříme se, že je to OK
        $flash = ['ok', 'Díky, zpráva je odeslaná!'];
        $old = ['name' => '', 'email' => '', 'kind' => 'napad', 'body' => ''];
    } elseif (mb_strlen($old['body']) < 5) {
        $flash = ['err', 'Napiš prosím aspoň pár slov.'];
    } elseif ($old['email'] !== '' && !filter_var($old['email'], FILTER_VALIDATE_EMAIL)) {
        $flash = ['err', 'E-mail nevypadá správně.'];
    } elseif (!akv_rate_ok('web_feedback', akv_client_ip(), 5, 3600)) {
        $flash = ['err', 'Odeslal(a) jsi toho teď hodně, zkus to prosím za hodinu.'];
    } else {
        $kind = array_key_exists($old['kind'], AKV_KINDS) ? $old['kind'] : 'jine';
        $db = akv_db();
        $db->beginTransaction();
        $displayName = 'Web: ' . ($old['name'] !== '' ? mb_substr($old['name'], 0, 30) : 'anonym');
        $db->prepare('INSERT INTO users (public_name, source, contact_name, contact_email, created_ip, created_at, last_seen_at)
                      VALUES (?, "web", ?, ?, ?, ?, ?)')
           ->execute([$displayName, $old['name'] ?: null, $old['email'] ?: null, akv_client_ip(), akv_now_utc(), akv_now_utc()]);
        $uid = (int)$db->lastInsertId();
        $db->prepare('INSERT INTO messages (user_id, sender, kind, body, created_at) VALUES (?, "user", ?, ?, ?)')
           ->execute([$uid, $kind, $old['body'], akv_now_utc()]);
        $db->commit();
        $flash = ['ok', 'Díky, zpráva je odeslaná! ' . ($old['email'] ? 'Odpovíme na ' . $old['email'] . '.' : '')];
        $old = ['name' => '', 'email' => '', 'kind' => 'napad', 'body' => ''];
    }
}

$_SESSION['fb_csrf'] = bin2hex(random_bytes(16));
$_SESSION['fb_ts'] = time();

akv_page_start('Napiš nám', 'feedback');
?>
<h1>Napiš nám</h1>
<p class="lead">Nápad, chyba, dotaz? Všechno se ukládá do schránky a admin to uvidí v telefonu.
Nejrychlejší je psát přímo z appky (sekce <b>Zprávy</b>) – tam ti přijde i odpověď.</p>

<?php if ($flash): ?><div class="flash <?= h($flash[0]) ?>"><?= h($flash[1]) ?></div><?php endif; ?>

<form method="post" class="card">
  <input type="hidden" name="csrf" value="<?= h($_SESSION['fb_csrf']) ?>">
  <div class="hp" aria-hidden="true"><label>Web <input type="text" name="website" tabindex="-1" autocomplete="off"></label></div>

  <label for="kind">O co jde</label>
  <select id="kind" name="kind">
    <?php foreach (AKV_KINDS as $k => $label): ?>
      <option value="<?= h($k) ?>" <?= $old['kind'] === $k ? 'selected' : '' ?>><?= h($label) ?></option>
    <?php endforeach; ?>
  </select>

  <label for="body">Zpráva</label>
  <textarea id="body" name="body" required maxlength="4000" placeholder="Napiš, co tě napadlo nebo co nefunguje (ideálně i model telefonu)…"><?= h($old['body']) ?></textarea>

  <label for="name">Jméno <span class="muted">(nepovinné)</span></label>
  <input id="name" type="text" name="name" maxlength="80" value="<?= h($old['name']) ?>">

  <label for="email">E-mail pro odpověď <span class="muted">(nepovinné)</span></label>
  <input id="email" type="email" name="email" maxlength="190" value="<?= h($old['email']) ?>">

  <p style="margin-top:18px"><button class="btn" type="submit">Odeslat</button></p>
  <p class="muted" style="font-size:13px">Odesláním souhlasíš se zpracováním podle <a href="/akvarko/soukromi">zásad soukromí</a>.</p>
</form>
<?php
akv_page_end();
