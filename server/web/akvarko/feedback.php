<?php
declare(strict_types=1);
require __DIR__ . '/_lib/bootstrap.php';
require __DIR__ . '/_lib/layout.php';

akv_session_start('akv_web');

$flash = null;
$old = ['name' => '', 'email' => '', 'kind' => 'napad', 'body' => ''];
$kinds = [
    'napad' => t('Nápad', 'Idea'),
    'chyba' => t('Chyba', 'Bug'),
    'dotaz' => t('Dotaz', 'Question'),
    'jine'  => t('Jiné', 'Other'),
];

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
        $flash = ['err', t('Formulář vypršel, odešli ho prosím znovu.', 'The form expired, please send it again.')];
    } elseif (($_POST['website'] ?? '') !== '' || time() - $formTs < 3) {
        // honeypot / bot – tváříme se, že je to OK
        $flash = ['ok', t('Díky, zpráva je odeslaná!', 'Thanks, your message has been sent!')];
        $old = ['name' => '', 'email' => '', 'kind' => 'napad', 'body' => ''];
    } elseif (mb_strlen($old['body']) < 5) {
        $flash = ['err', t('Napiš prosím aspoň pár slov.', 'Please write at least a few words.')];
    } elseif ($old['email'] !== '' && !filter_var($old['email'], FILTER_VALIDATE_EMAIL)) {
        $flash = ['err', t('E-mail nevypadá správně.', 'That e-mail doesn’t look right.')];
    } elseif (!akv_rate_ok('web_feedback', akv_client_ip(), 5, 3600)) {
        $flash = ['err', t('Odeslal(a) jsi toho teď hodně, zkus to prosím za hodinu.', 'You’ve sent a lot just now, please try again in an hour.')];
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
        $flash = ['ok', t('Díky, zpráva je odeslaná!', 'Thanks, your message has been sent!') . ' '
            . ($old['email'] ? t('Odpovíme na ', 'We’ll reply to ') . $old['email'] . '.' : '')];
        $old = ['name' => '', 'email' => '', 'kind' => 'napad', 'body' => ''];
    }
}

$_SESSION['fb_csrf'] = bin2hex(random_bytes(16));
$_SESSION['fb_ts'] = time();

akv_page_start(t('Napiš nám', 'Contact us'), 'feedback');
?>
<h1><?= t('Napiš nám', 'Contact us') ?></h1>
<p class="lead"><?= t(
    'Chyba, dotaz, cokoli? Všechno se ukládá do schránky a admin to uvidí v telefonu. Nejrychlejší je psát přímo z appky (záložka <b>Komunita → Napiš nám</b>) – tam ti přijde i odpověď. Nápady pro ostatní k lajkování patří do <a href="/akvarko/napady">Nápadů</a>.',
    'A bug, a question, anything? Everything lands in the inbox and the admin sees it on their phone. The quickest way is writing from the app (<b>Community → Write to us</b>) – that’s where the reply arrives too. Ideas for others to like belong in <a href="/akvarko/napady">Ideas</a>.'
) ?></p>

<?php if ($flash): ?><div class="flash <?= h($flash[0]) ?>"><?= h($flash[1]) ?></div><?php endif; ?>

<form method="post" class="card">
  <input type="hidden" name="csrf" value="<?= h($_SESSION['fb_csrf']) ?>">
  <div class="hp" aria-hidden="true"><label>Web <input type="text" name="website" tabindex="-1" autocomplete="off"></label></div>

  <label for="kind"><?= t('O co jde', 'Topic') ?></label>
  <select id="kind" name="kind">
    <?php foreach ($kinds as $k => $label): ?>
      <option value="<?= h($k) ?>" <?= $old['kind'] === $k ? 'selected' : '' ?>><?= h($label) ?></option>
    <?php endforeach; ?>
  </select>

  <label for="body"><?= t('Zpráva', 'Message') ?></label>
  <textarea id="body" name="body" required maxlength="4000" placeholder="<?= h(t('Napiš, co tě napadlo nebo co nefunguje (ideálně i model telefonu)…', 'Tell us what’s on your mind or what doesn’t work (ideally with your phone model)…')) ?>"><?= h($old['body']) ?></textarea>

  <label for="name"><?= t('Jméno', 'Name') ?> <span class="muted">(<?= t('nepovinné', 'optional') ?>)</span></label>
  <input id="name" type="text" name="name" maxlength="80" value="<?= h($old['name']) ?>">

  <label for="email"><?= t('E-mail pro odpověď', 'E-mail for a reply') ?> <span class="muted">(<?= t('nepovinné', 'optional') ?>)</span></label>
  <input id="email" type="email" name="email" maxlength="190" value="<?= h($old['email']) ?>">

  <p style="margin-top:18px"><button class="btn" type="submit"><?= fa('paper-plane') ?> <?= t('Odeslat', 'Send') ?></button></p>
  <p class="muted" style="font-size:13px"><?= t(
      'Odesláním souhlasíš se zpracováním podle <a href="/akvarko/soukromi">zásad soukromí</a>.',
      'By sending you agree to the processing described in the <a href="/akvarko/soukromi">privacy policy</a>.'
  ) ?></p>
</form>
<?php
akv_page_end();
