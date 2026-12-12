<?php
declare(strict_types=1);
require __DIR__ . '/_lib/bootstrap.php';
require __DIR__ . '/_lib/layout.php';
require __DIR__ . '/_lib/accounts.php';
require __DIR__ . '/_lib/ideas.php';
require __DIR__ . '/_lib/community.php';

header('Cache-Control: no-store');
header('X-Frame-Options: DENY');
header('Referrer-Policy: no-referrer'); // odkazy z e-mailů nesou token v adrese

/** Přesměrování po POSTu (PRG). */
function ucet_go(string $url): never
{
    header('Location: ' . $url, true, 303);
    exit;
}

/** Adresa účtu se zachovaným ?next=admin. */
function ucet_url(string $path = '', array $q = []): string
{
    if (akv_web_next() === 'admin') {
        $q['next'] = 'admin';
    }
    return '/akvarko/ucet' . $path . ($q ? '?' . http_build_query($q) : '');
}

function ucet_next_field(): string
{
    return akv_web_next() === 'admin' ? '<input type="hidden" name="next" value="admin">' : '';
}

try {
    $db = akv_db();
} catch (Throwable $e) {
    error_log('[akvarko ucet] ' . $e->getMessage());
    akv_page_start(t('Můj účet', 'My account'), 'ucet');
    echo '<h1>' . t('Můj účet', 'My account') . '</h1><div class="note">' . t('Účty se právě připravují, zkus to prosím za chvíli.', 'Accounts are being prepared, please try again shortly.') . '</div>';
    akv_page_end();
    exit;
}

$view = (string)($_GET['view'] ?? '');
if (!in_array($view, ['overit', 'heslo', 'zapomenute'], true)) {
    $view = '';
}

// jednorázový odkaz z appky
if ($view === '' && isset($_GET['t'])) {
    akv_lang(); // případné ?lang= z appky se uloží do cookie ještě před přesměrováním
    $ok = akv_use_login_link($db, (string)$_GET['t']);
    ucet_go('/akvarko/ucet' . ($ok ? '' : '?link=bad'));
}

$method = $_SERVER['REQUEST_METHOD'] ?? 'GET';
$action = (string)($_POST['action'] ?? '');

// stránka se ptá, jestli už appka kód potvrdila
if ($method === 'POST' && $action === 'poll') {
    header('Content-Type: application/json; charset=utf-8');
    echo json_encode(['state' => akv_poll_login_code($db)]);
    exit;
}
if ($method === 'POST' && $action === 'check') {
    $state = akv_poll_login_code($db);
    ucet_go($state === 'ok' ? akv_web_after_login_url() : ucet_url('', ['wait' => 1]));
}
if ($method === 'POST' && in_array($action, ['logout', 'logout_all'], true)) {
    if (akv_web_csrf_ok()) {
        akv_web_logout($db, $action === 'logout_all');
        ucet_go('/akvarko/ucet?bye=1');
    }
    ucet_go('/akvarko/ucet');
}

if ($method === 'POST' && $action === 'delete_account') {
    $du = akv_web_user();
    if ($du && akv_web_csrf_ok() && !empty($_POST['confirm'])) {
        akv_delete_account($db, $du);
        akv_web_logout($db, true);
        ucet_go('/akvarko/ucet?bye=1');
    }
    ucet_go('/akvarko/ucet?m=delete_unconfirmed#smazat');
}

$user = akv_web_user();
$csrf = akv_web_csrf(); // před výpisem: nepřihlášenému může nastavit cookie
$flash = null;          // [ok|err, text]
$old = [];              // vyplněné hodnoty formuláře po chybě
$post = $method === 'POST';
$csrfBad = t('Formulář vypršel, zkus to prosím znovu.', 'The form has expired, please try again.');
$pwMismatch = t('Hesla se neshodují.', 'The passwords don’t match.');
$tooMany = t('Moc pokusů, zkus to prosím za chvíli.', 'Too many attempts, please try again in a while.');

// ---------------------------------------------------------------- odkaz z e-mailu: ověření adresy
if ($view === 'overit') {
    $verified = akv_verify_email($db, (string)($_GET['t'] ?? ''));
    akv_page_start(t('Potvrzení e-mailu', 'E-mail confirmation'), 'ucet');
    ?>
<h1><?= fa('envelope-circle-check') ?> <?= t('Potvrzení e-mailu', 'E-mail confirmation') ?></h1>
<?php if ($verified): ?>
  <div class="flash ok"><?= t('Hotovo, e-mail je potvrzený. Teď můžeš přispívat do komunity – hodnotit, přidávat nápady i druhy ryb a sdílet akvária.', 'Done, your e-mail is confirmed. You can now contribute to the community – rate, post ideas and species and share aquariums.') ?></div>
  <?php if ((int)($verified['is_admin'] ?? 0) === 1): ?>
    <div class="flash ok"><?= fa('crown') ?> <?= t('Tenhle účet má práva správce. Administraci najdeš po přihlášení v hlavičce webu.', 'This account has admin rights. After signing in you’ll find the admin area in the site header.') ?></div>
  <?php endif; ?>
  <p><?php if ($user && (int)$user['id'] === (int)$verified['id']): ?>
    <a class="btn" href="/akvarko/ucet"><?= fa('circle-user') ?> <?= t('Můj účet', 'My account') ?></a>
  <?php else: ?>
    <a class="btn" href="/akvarko/ucet"><?= fa('right-to-bracket') ?> <?= t('Přihlásit se', 'Sign in') ?></a>
  <?php endif; ?></p>
  <p class="muted"><?= t('V appce stačí otevřít Nastavení – ověření se tam projeví samo.', 'In the app just open Settings – the confirmation shows up there by itself.') ?></p>
<?php else: ?>
  <div class="flash err"><?= t('Tenhle odkaz už neplatí (platí 24 hodin a jen jednou), nebo adresu mezitím ověřil jiný účet.', 'This link is no longer valid (it works for 24 hours, once), or another account has confirmed the address in the meantime.') ?></div>
  <p><?= t('Nový odkaz si necháš poslat v účtu (e-mail čekající na potvrzení → <b>Poslat znovu</b>), nebo v appce v Nastavení.', 'You can request a new link in your account (pending e-mail → <b>Send again</b>) or in the app’s Settings.') ?></p>
  <p><a class="btn secondary" href="/akvarko/ucet"><?= fa('circle-user') ?> <?= t('Přejít do účtu', 'Go to my account') ?></a></p>
<?php endif;
    akv_page_end();
    exit;
}

// ---------------------------------------------------------------- odkaz z e-mailu: nové heslo
if ($view === 'heslo') {
    $tok = (string)($_POST['t'] ?? $_GET['t'] ?? '');
    if ($post && $action === 'reset_pw') {
        if (!akv_web_csrf_ok()) {
            $flash = ['err', $csrfBad];
        } elseif (!akv_rate_ok('web_reset_ip', akv_client_ip(), 10, 900)) {
            $flash = ['err', $tooMany];
        } elseif ((string)($_POST['password'] ?? '') !== (string)($_POST['password2'] ?? '')) {
            $flash = ['err', $pwMismatch];
        } else {
            $r = akv_reset_password($db, $tok, (string)($_POST['password'] ?? ''));
            if ($r['ok']) {
                akv_web_login($db, (int)$r['user']['id'], akv_browser_info());
                ucet_go(akv_web_after_login_url() . (akv_web_next() === '' ? '?m=pw_reset' : ''));
            }
            $flash = ['err', (string)$r['message']];
        }
    }
    $ru = akv_reset_user($db, $tok);
    akv_page_start(t('Nové heslo', 'New password'), 'ucet');
    ?>
<h1><?= fa('key') ?> <?= t('Nové heslo', 'New password') ?></h1>
<?php if ($flash): ?><div class="flash <?= h($flash[0]) ?>"><?= h($flash[1]) ?></div><?php endif; ?>
<?php if ($ru): ?>
  <form method="post" class="card form-card" autocomplete="off">
    <input type="hidden" name="csrf" value="<?= h($csrf) ?>"><input type="hidden" name="action" value="reset_pw"><input type="hidden" name="t" value="<?= h($tok) ?>">
    <p class="muted"><?= t('Účet', 'Account') ?>: <b><?= h($ru['public_name']) ?></b></p>
    <label for="rp1"><?= t('Nové heslo', 'New password') ?></label>
    <input id="rp1" type="password" name="password" autocomplete="new-password" minlength="8" maxlength="200" required>
    <label for="rp2"><?= t('Nové heslo znovu', 'New password again') ?></label>
    <input id="rp2" type="password" name="password2" autocomplete="new-password" minlength="8" maxlength="200" required>
    <p class="hint"><?= t('Aspoň 8 znaků.', 'At least 8 characters.') ?></p>
    <p style="margin-top:16px"><button class="btn" type="submit"><?= fa('check') ?> <?= t('Nastavit heslo a přihlásit', 'Set password and sign in') ?></button></p>
  </form>
<?php else: ?>
  <div class="flash err"><?= t('Odkaz na obnovu hesla už neplatí (platí 1 hodinu a jen jednou).', 'This password reset link is no longer valid (it works for 1 hour, once).') ?></div>
  <p><a class="btn" href="/akvarko/ucet/zapomenute"><?= fa('paper-plane') ?> <?= t('Poslat nový odkaz', 'Send a new link') ?></a></p>
<?php endif;
    akv_page_end();
    exit;
}

// ---------------------------------------------------------------- zapomenuté heslo
if ($view === 'zapomenute') {
    if ($post && $action === 'forgot') {
        if (!akv_web_csrf_ok()) {
            $flash = ['err', $csrfBad];
        } elseif (!akv_rate_ok('web_forgot_ip', akv_client_ip(), 5, 3600)) {
            $flash = ['err', $tooMany];
        } else {
            $em = (string)($_POST['email'] ?? '');
            // limit na adresu mlčky přeskočí odeslání – odpověď je pořád stejná a nic neprozradí
            if (akv_rate_ok('web_forgot_mail', sha1(strtolower(trim($em))), 3, 3600)) {
                try {
                    akv_request_reset($db, $em);
                } catch (Throwable $e) {
                    error_log('[akvarko ucet reset] ' . $e->getMessage());
                }
            }
            ucet_go('/akvarko/ucet/zapomenute?sent=1');
        }
    }
    akv_page_start(t('Zapomenuté heslo', 'Forgot password'), 'ucet');
    ?>
<h1><?= fa('key') ?> <?= t('Zapomenuté heslo', 'Forgot password') ?></h1>
<?php if ($flash): ?><div class="flash <?= h($flash[0]) ?>"><?= h($flash[1]) ?></div><?php endif; ?>
<?php if (isset($_GET['sent'])): ?>
  <div class="flash ok"><?= t('Pokud k téhle adrese existuje potvrzený účet, poslali jsme na ni odkaz pro nastavení nového hesla (platí 1 hodinu). Zkontroluj i spam.', 'If a confirmed account exists for this address, we’ve sent a link to set a new password (valid for 1 hour). Check your spam folder too.') ?></div>
<?php endif; ?>
<form method="post" class="card form-card">
  <input type="hidden" name="csrf" value="<?= h($csrf) ?>"><input type="hidden" name="action" value="forgot">
  <label for="fe"><?= t('E-mail účtu', 'Account e-mail') ?></label>
  <input id="fe" type="email" name="email" autocomplete="email" maxlength="190" required>
  <p style="margin-top:16px"><button class="btn" type="submit"><?= fa('paper-plane') ?> <?= t('Poslat odkaz', 'Send link') ?></button></p>
  <?= akv_web_mail_note() ?>
</form>
<p><a href="/akvarko/ucet"><?= fa('arrow-left') ?> <?= t('Zpět na přihlášení', 'Back to sign in') ?></a></p>
<?php
    akv_page_end();
    exit;
}

// ---------------------------------------------------------------- nepřihlášený: přihlášení, registrace, kód z appky
if (!$user) {
    if ($post && $action === 'login_pw') {
        $em = (string)($_POST['email'] ?? '');
        $emKey = sha1(strtolower(trim($em)));
        if (!akv_web_csrf_ok()) {
            $flash = ['err', $csrfBad];
        } else {
            // oba limity se počítají vždy (10 / 15 min na IP, 5 / 15 min na e-mail)
            $okIp = akv_rate_ok('web_login_ip', akv_client_ip(), 10, 900);
            $okMail = akv_rate_ok('web_login_mail', $emKey, 5, 900);
            if (!$okIp || !$okMail) {
                $flash = ['err', t('Moc pokusů o přihlášení. Zkus to prosím za 15 minut.', 'Too many sign-in attempts. Please try again in 15 minutes.')];
            } else {
                $u = akv_login_password($db, $em, (string)($_POST['password'] ?? ''));
                if ($u && (int)$u['is_banned'] === 0) {
                    akv_web_login($db, (int)$u['id'], akv_browser_info());
                    ucet_go(akv_web_after_login_url());
                }
                $flash = ['err', t('Špatný e-mail nebo heslo, případně e-mail ještě není potvrzený.', 'Wrong e-mail or password, or the e-mail isn’t confirmed yet.')];
            }
        }
        $old['login_email'] = $em;
    }
    if ($post && $action === 'register') {
        $old['reg_name'] = (string)($_POST['name'] ?? '');
        $old['reg_email'] = (string)($_POST['email'] ?? '');
        if (!akv_web_csrf_ok()) {
            $flash = ['err', $csrfBad];
        } elseif (!akv_rate_ok('web_register_ip', akv_client_ip(), 5, 3600)) {
            $flash = ['err', t('Z téhle sítě se dnes zakládá moc účtů. Zkus to prosím za hodinu.', 'Too many accounts are being created from this network. Please try again in an hour.')];
        } elseif ((string)($_POST['password'] ?? '') !== (string)($_POST['password2'] ?? '')) {
            $flash = ['err', $pwMismatch];
        } else {
            $r = akv_register_web($db, $old['reg_name'], $old['reg_email'], (string)($_POST['password'] ?? ''));
            if ($r['ok']) {
                ucet_go(ucet_url('', ['reg' => !empty($r['mail_sent']) ? '1' : 'nomail']));
            }
            $flash = ['err', (string)$r['message']];
        }
        $flash[2] = 'reg';
    }

    // přihlášený admin už přes ?next=admin nesmí sem – ale tady uživatel není, takže jen vykreslíme
    $code = null;
    if (akv_rate_ok('web_code', akv_client_ip(), 40, 3600)) {
        $code = akv_new_login_code($db);
    }
    $next = akv_web_next();
    akv_page_start(t('Přihlášení', 'Sign in'), 'ucet', true, ['ucet.js']);
    ?>
<h1><?= fa('right-to-bracket') ?> <?= t('Přihlášení', 'Sign in') ?></h1>
<?php if (isset($_GET['bye'])): ?><div class="flash ok"><?= t('Odhlášeno. Měj se!', 'Signed out. See you!') ?></div><?php endif; ?>
<?php if (isset($_GET['link'])): ?><div class="flash err"><?= t('Odkaz z appky už neplatí (platí 5 minut a jen jednou). Přihlas se jinak níže.', 'The link from the app has expired (valid for 5 minutes, once). Sign in another way below.') ?></div><?php endif; ?>
<?php if (($_GET['reg'] ?? '') === '1'): ?><div class="flash ok"><?= fa('envelope-circle-check') ?> <?= t('Účet je založený. Poslali jsme ti e-mail s odkazem – po jeho potvrzení se můžeš přihlásit (zkontroluj i spam).', 'Your account is created. We’ve sent you an e-mail with a link – once you confirm it you can sign in (check your spam folder too).') ?></div><?php endif; ?>
<?php if (($_GET['reg'] ?? '') === 'nomail'): ?><div class="flash err"><?= t('Účet je založený, ale e-mail se nepodařilo odeslat. Zkus to za chvíli znovu, nebo nám napiš.', 'Your account is created, but we couldn’t send the e-mail. Please try again in a while, or write to us.') ?></div><?php endif; ?>
<?php if ($next === 'admin'): ?><div class="note"><?= fa('crown') ?> <?= t('Administrace je pro účty se správcovskými právy. Přihlas se svým účtem.', 'The admin area is for accounts with admin rights. Sign in with your account.') ?></div><?php endif; ?>
<?php if ($flash && ($flash[2] ?? '') !== 'reg'): ?><div class="flash <?= h($flash[0]) ?>"><?= h($flash[1]) ?></div><?php endif; ?>
<p class="lead"><?= t(
    'Přihlas se e-mailem a heslem, nebo kódem z appky. Na webu uvidíš přehled svých akvárií, nápadů a příspěvků do komunity.',
    'Sign in with your e-mail and password, or with a code from the app. On the web you’ll see an overview of your aquariums, ideas and community contributions.'
) ?></p>

<div class="auth-grid">
  <form method="post" class="card form-card" id="prihlaseni">
    <h3><?= fa('envelope') ?> <?= t('E-mail a heslo', 'E-mail and password') ?></h3>
    <input type="hidden" name="csrf" value="<?= h($csrf) ?>"><input type="hidden" name="action" value="login_pw"><?= ucet_next_field() ?>
    <label for="le"><?= t('E-mail', 'E-mail') ?></label>
    <input id="le" type="email" name="email" autocomplete="username" maxlength="190" value="<?= h($old['login_email'] ?? '') ?>" required>
    <label for="lp"><?= t('Heslo', 'Password') ?></label>
    <input id="lp" type="password" name="password" autocomplete="current-password" maxlength="200" required>
    <p style="margin-top:16px"><button class="btn" type="submit"><?= fa('right-to-bracket') ?> <?= t('Přihlásit', 'Sign in') ?></button></p>
    <p class="hint"><a href="/akvarko/ucet/zapomenute"><?= t('Zapomenuté heslo?', 'Forgot your password?') ?></a></p>
    <p class="hint"><?= t('Přihlásit jde jen potvrzený e-mail. Účet z appky si e-mail a heslo přidá v Nastavení appky (nebo tady po přihlášení kódem).', 'Only a confirmed e-mail can sign in. An app account adds an e-mail and password in the app’s Settings (or here after signing in with a code).') ?></p>
  </form>

  <form method="post" class="card form-card" id="registrace">
    <h3><?= fa('user-plus') ?> <?= t('Nový účet', 'Create an account') ?></h3>
    <?php if ($flash && ($flash[2] ?? '') === 'reg'): ?><div class="flash <?= h($flash[0]) ?>"><?= h($flash[1]) ?></div><?php endif; ?>
    <input type="hidden" name="csrf" value="<?= h($csrf) ?>"><input type="hidden" name="action" value="register"><?= ucet_next_field() ?>
    <label for="rn"><?= t('Přezdívka', 'Nickname') ?></label>
    <input id="rn" type="text" name="name" autocomplete="nickname" minlength="3" maxlength="24" value="<?= h($old['reg_name'] ?? '') ?>" required>
    <p class="hint"><?= t('3–24 znaků. Je veřejná u tvých příspěvků – nepiš sem skutečné jméno.', '3–24 characters. It’s public on your posts – don’t use your real name.') ?></p>
    <label for="re"><?= t('E-mail', 'E-mail') ?></label>
    <input id="re" type="email" name="email" autocomplete="email" maxlength="190" value="<?= h($old['reg_email'] ?? '') ?>" required>
    <label for="rp"><?= t('Heslo', 'Password') ?></label>
    <input id="rp" type="password" name="password" autocomplete="new-password" minlength="8" maxlength="200" required>
    <label for="rp2"><?= t('Heslo znovu', 'Password again') ?></label>
    <input id="rp2" type="password" name="password2" autocomplete="new-password" minlength="8" maxlength="200" required>
    <p class="hint"><?= t('Aspoň 8 znaků.', 'At least 8 characters.') ?></p>
    <p style="margin-top:16px"><button class="btn" type="submit"><?= fa('user-plus') ?> <?= t('Založit účet', 'Create account') ?></button></p>
    <p class="hint"><?= t('E-mail použijeme jen k přihlášení a obnově hesla, nikdy ho nikdo neuvidí. <a href="/akvarko/soukromi#ucet">Soukromí</a>', 'We use your e-mail only to sign in and reset your password; nobody else ever sees it. <a href="/akvarko/soukromi#ucet">Privacy</a>') ?></p>
    <?= akv_web_mail_note() ?>
  </form>
</div>

<h2 class="sub"><?= fa('mobile-screen') ?> <?= t('Přihlášení kódem z appky', 'Sign in with a code from the app') ?></h2>
<?php if ($code): ?>
<div class="card login-card" data-expires="<?= (int)$code['expires'] ?>" data-after="<?= h(akv_web_after_login_url()) ?>">
  <div class="login-code" aria-label="<?= h(t('Přihlašovací kód', 'Sign-in code')) ?>"><?= h(substr($code['code'], 0, 4)) ?><span></span><?= h(substr($code['code'], 4)) ?></div>
  <ol class="steps compact">
    <li><?= t('Otevři v telefonu <b>Akvárko</b>.', 'Open <b>Aquarko</b> on your phone.') ?></li>
    <li><?= t('Jdi do <b>Nastavení → Komunitní mapa a web → Zadat kód</b>.', 'Go to <b>Settings → Community map &amp; web → Enter code</b>.') ?></li>
    <li><?= t('Zadej kód a potvrď. Tahle stránka se přihlásí sama.', 'Enter the code and confirm. This page signs in by itself.') ?></li>
  </ol>
  <p class="login-wait" aria-live="polite"><span class="spinner" aria-hidden="true"></span> <span data-wait-text><?= t('Čekám na potvrzení v appce…', 'Waiting for confirmation in the app…') ?></span> <span class="muted" data-countdown></span></p>
  <form method="post" class="nojs-check">
    <input type="hidden" name="action" value="check"><?= ucet_next_field() ?>
    <button class="btn small secondary" type="submit"><?= fa('rotate') ?> <?= t('Už jsem kód potvrdil(a)', 'I’ve confirmed the code') ?></button>
  </form>
  <p class="muted" style="font-size:13px;margin-top:14px"><?= fa('shield-halved') ?> <?= t(
      'Kód platí 10 minut a jen pro tenhle prohlížeč. Nikomu ho nediktuj – kdo by ho potvrdil ve své appce, přihlásil by tenhle prohlížeč do svého účtu.',
      'The code is valid for 10 minutes and only for this browser. Don’t read it out to anyone – whoever confirms it in their app signs this browser into their account.'
  ) ?></p>
</div>
<?php else: ?>
<div class="flash err"><?= t('Moc pokusů o přihlášení z téhle sítě. Zkus to prosím za hodinu.', 'Too many sign-in attempts from this network. Please try again in an hour.') ?></div>
<?php endif; ?>

<div class="grid">
  <div class="card"><h3><?= fa('mobile-screen') ?> <?= t('Jsi na telefonu?', 'On your phone?') ?></h3><p><?= t(
      'V appce v <b>Nastavení</b> klepni na <b>Otevřít můj přehled</b> – prohlížeč se přihlásí sám, bez kódu.',
      'In the app’s <b>Settings</b> tap <b>Open my overview</b> – the browser signs in by itself, no code needed.'
  ) ?></p></div>
  <div class="card"><h3><?= fa('download') ?> <?= t('Ještě nemáš appku?', 'Don’t have the app yet?') ?></h3><p><?= t(
      'Účet z appky se vytvoří sám při prvním spuštění. <a href="/akvarko/stazeni">Stáhnout pro Android</a>',
      'The app creates an account automatically when you first open it. <a href="/akvarko/stazeni">Download for Android</a>'
  ) ?></p></div>
</div>
<?php
    akv_page_end();
    exit;
}

// ---------------------------------------------------------------- přihlášený: akce účtu
$uid = (int)$user['id'];
if (akv_web_next() === 'admin' && !$post) {
    if ((int)($user['is_admin'] ?? 0) === 1) {
        ucet_go('/akvarko/admin/');
    }
    $flash = ['err', t('Tenhle účet nemá práva správce.', 'This account doesn’t have admin rights.')];
}
$msgs = [
    'email_sent'   => t('Poslali jsme ti e-mail s odkazem na potvrzení. Zkontroluj i spam.', 'We’ve sent you an e-mail with a confirmation link. Check your spam folder too.'),
    'email_nomail' => t('E-mail se nepodařilo odeslat. Zkus to za chvíli znovu přes „Poslat znovu“.', 'We couldn’t send the e-mail. Try “Send again” in a while.'),
    'delete_unconfirmed' => t('Účet nebyl smazán – zaškrtni potvrzení.', 'The account was not deleted – please tick the confirmation.'),
    'resent'       => t('Odkaz jsme poslali znovu.', 'We’ve sent the link again.'),
    'pw_changed'   => t('Heslo je změněné.', 'Your password has been changed.'),
    'pw_reset'     => t('Nové heslo je nastavené a jsi přihlášen(a).', 'Your new password is set and you’re signed in.'),
];
if (isset($_GET['m'], $msgs[$_GET['m']])) {
    $flash = [$_GET['m'] === 'email_nomail' ? 'err' : 'ok', $msgs[$_GET['m']]];
}
if ($post && in_array($action, ['set_email', 'resend', 'change_pw'], true)) {
    if (!akv_web_csrf_ok()) {
        $flash = ['err', $csrfBad];
    } elseif ($action === 'set_email') {
        $pw = !empty($user['password_hash']) ? null : (string)($_POST['password'] ?? '');
        if (!akv_rate_ok('web_email_u', (string)$uid, 5, 3600)) {
            $flash = ['err', $tooMany];
        } elseif ($pw !== null && $pw !== (string)($_POST['password2'] ?? '')) {
            $flash = ['err', $pwMismatch];
        } else {
            $r = akv_set_email($db, $user, (string)($_POST['email'] ?? ''), $pw);
            if ($r['ok']) {
                ucet_go('/akvarko/ucet?m=' . (!empty($r['mail_sent']) ? 'email_sent' : 'email_nomail') . '#email');
            }
            $flash = ['err', (string)$r['message']];
        }
    } elseif ($action === 'resend') {
        if (!akv_rate_ok('web_resend_u', (string)$uid, 3, 3600)) {
            $flash = ['err', $tooMany];
        } else {
            ucet_go('/akvarko/ucet?m=' . (akv_resend_verify($db, $user) ? 'resent' : 'email_nomail') . '#email');
        }
    } else {
        if (!akv_rate_ok('web_pw_u', (string)$uid, 10, 900)) {
            $flash = ['err', $tooMany];
        } elseif ((string)($_POST['password'] ?? '') !== (string)($_POST['password2'] ?? '')) {
            $flash = ['err', $pwMismatch];
        } else {
            $err = akv_change_password($db, $user, (string)($_POST['current'] ?? ''), (string)($_POST['password'] ?? ''));
            if ($err === null) {
                ucet_go('/akvarko/ucet?m=pw_changed#email');
            }
            $flash = ['err', $err];
        }
    }
    $flash[2] = $action;
}
$acc = akv_user_out_account($user);

// ---------------------------------------------------------------- přihlášený: přehled
$species = [];
foreach (akv_web_species() as $s) {
    $species[$s['id']] = $s;
}
$spName = fn(string $id) => isset($species[$id]) ? akv_species_name($species[$id]) : $id;

$st = $db->prepare('SELECT * FROM user_aquariums WHERE user_id = ? ORDER BY name');
$st->execute([$uid]);
$aquariums = $st->fetchAll();
$stock = [];
if ($aquariums) {
    $in = implode(',', array_map(fn($a) => (int)$a['id'], $aquariums));
    foreach ($db->query("SELECT * FROM user_stock WHERE aquarium_id IN ($in) ORDER BY count DESC") as $r) {
        $stock[(int)$r['aquarium_id']][] = $r;
    }
}
$st = $db->prepare('SELECT * FROM ideas WHERE user_id = ? ORDER BY created_at DESC LIMIT 50');
$st->execute([$uid]);
$ideas = $st->fetchAll();
$q = fn(string $sql) => (function () use ($db, $sql, $uid) {
    $s = $db->prepare($sql);
    $s->execute([$uid]);
    return (int)$s->fetchColumn();
})();
$votesGiven = $q('SELECT COUNT(*) FROM idea_votes WHERE user_id = ?');
$commentsGiven = $q('SELECT COUNT(*) FROM idea_comments WHERE user_id = ? AND is_hidden = 0');
$st = $db->prepare('SELECT species_id, temper FROM species_temper_votes WHERE user_id = ? ORDER BY updated_at DESC');
$st->execute([$uid]);
$tempers = $st->fetchAll();
$st = $db->prepare('SELECT species_a, species_b, rating FROM pair_ratings WHERE user_id = ? ORDER BY updated_at DESC');
$st->execute([$uid]);
$ratings = $st->fetchAll();
$st = $db->prepare('SELECT sender, body, created_at FROM messages WHERE user_id = ? ORDER BY id DESC LIMIT 4');
$st->execute([$uid]);
$messages = array_reverse($st->fetchAll());
$st = $db->prepare('SELECT browser_info, last_seen_at, id FROM web_sessions WHERE user_id = ? AND expires_at > ? ORDER BY last_seen_at DESC');
$st->execute([$uid, akv_now_utc()]);
$sessions = $st->fetchAll();

$levels = [
    'OK'   => ['ok', 'circle-check', t('V pohodě', 'All good')],
    'WARN' => ['warn', 'triangle-exclamation', t('Pozor', 'Caution')],
    'BAD'  => ['bad', 'ban', t('Problém', 'Problem')],
];
$temperLabel = ['calm' => t('klidný', 'calm'), 'semi' => t('občas agresivní', 'sometimes aggressive'), 'aggressive' => t('agresivní', 'aggressive')];
$ratingLabel = [1 => ['good', 'thumbs-up', t('v pohodě', 'fine')], 0 => ['mixed', 'scale-unbalanced', t('občas potíže', 'some trouble')], -1 => ['bad', 'thumbs-down', t('špatná zkušenost', 'bad experience')]];

akv_page_start(t('Můj účet', 'My account'), 'ucet', false);
?>
<section class="acc-head card">
  <span class="ico big"><?= fa('circle-user') ?></span>
  <div class="acc-who">
    <h1><?= h($user['public_name']) ?></h1>
    <p class="muted"><?= $user['source'] === 'web' ? t('Webový účet od', 'Web account since') : t('Účet z appky od', 'App account since') ?> <?= h(akv_date_h($user['created_at'], false)) ?><?= $user['app_version'] ? ' · ' . h(t('Akvárko', 'Aquarko')) . ' ' . h($user['app_version']) : '' ?>
      <?php if ($acc['verified']): ?> · <span class="pill-ok tag"><?= fa('circle-check') ?> <?= t('ověřený e-mail', 'verified e-mail') ?></span><?php endif; ?>
      <?php if ($acc['is_admin']): ?> · <a class="tag" href="/akvarko/admin/"><?= fa('crown') ?> <?= t('Administrace', 'Admin') ?></a><?php endif; ?></p>
  </div>
  <form method="post" class="acc-out">
    <input type="hidden" name="csrf" value="<?= h($csrf) ?>">
    <button class="btn small secondary" name="action" value="logout" type="submit"><?= fa('right-from-bracket') ?> <?= t('Odhlásit', 'Sign out') ?></button>
  </form>
</section>


<section class="card acc-box" id="email">
  <h2 class="sub" style="margin-top:0"><?= fa('envelope') ?> <?= t('E-mail a heslo', 'E-mail and password') ?></h2>
  <?php if ($flash): ?><div class="flash <?= h($flash[0]) ?>"><?= h($flash[1]) ?></div><?php endif; ?>
  <?php if ($acc['verified']): ?>
    <p><?= fa('circle-check', 'solid', 'ok-ico') ?> <?= t('E-mail', 'E-mail') ?> <b><?= h((string)$acc['email']) ?></b> <?= t('je ověřený. Můžeš přispívat do komunity a přihlásit se jím i na jiném zařízení.', 'is verified. You can contribute to the community and sign in with it on another device.') ?></p>
  <?php elseif ($acc['email_pending']): ?>
    <p><?= fa('hourglass-half') ?> <?= t('E-mail', 'E-mail') ?> <b><?= h((string)$acc['email_pending']) ?></b> <?= t('čeká na potvrzení – klikni na odkaz v e-mailu, který jsme ti poslali (platí 24 hodin).', 'is waiting for confirmation – click the link in the e-mail we sent you (valid for 24 hours).') ?></p>
    <form method="post" class="inline-form">
      <input type="hidden" name="csrf" value="<?= h($csrf) ?>">
      <button class="btn small secondary" name="action" value="resend" type="submit"><?= fa('paper-plane') ?> <?= t('Poslat znovu', 'Send again') ?></button>
    </form>
  <?php else: ?>
    <p><?= fa('circle-info') ?> <?= t('Účet zatím nemá e-mail. Je to dobrovolné – ale bez ověřeného e-mailu nejde přispívat do komunity (hodnotit, přidávat nápady a druhy ryb, sdílet akvária). Čtení je pro všechny.', 'This account has no e-mail yet. It’s optional – but without a verified e-mail you can’t contribute to the community (rate, post ideas and species, share aquariums). Reading is open to everyone.') ?></p>
  <?php endif; ?>
  <?php if (!$acc['verified'] && $acc['email_pending']): ?>
    <p class="muted"><?= fa('lock') ?> <?= t('Dokud adresu nepotvrdíš, jsou komunitní funkce zamčené.', 'Community features stay locked until you confirm the address.') ?></p>
  <?php endif; ?>

  <details class="acc-details"<?= (!$acc['verified'] && !$acc['email_pending']) || ($flash && ($flash[2] ?? '') === 'set_email') ? ' open' : '' ?>>
    <summary><?= $acc['verified'] || $acc['email_pending'] ? t('Změnit e-mail', 'Change e-mail') : t('Přidat e-mail a heslo', 'Add e-mail and password') ?></summary>
    <form method="post" class="form-card">
      <input type="hidden" name="csrf" value="<?= h($csrf) ?>"><input type="hidden" name="action" value="set_email">
      <label for="ne"><?= t('E-mail', 'E-mail') ?></label>
      <input id="ne" type="email" name="email" autocomplete="email" maxlength="190" required>
      <?php if (!$acc['has_password']): ?>
        <label for="np"><?= t('Heslo', 'Password') ?></label>
        <input id="np" type="password" name="password" autocomplete="new-password" minlength="8" maxlength="200" required>
        <label for="np2"><?= t('Heslo znovu', 'Password again') ?></label>
        <input id="np2" type="password" name="password2" autocomplete="new-password" minlength="8" maxlength="200" required>
        <p class="hint"><?= t('Aspoň 8 znaků. Heslo ukládáme jen jako otisk.', 'At least 8 characters. We store only a hash of the password.') ?></p>
      <?php endif; ?>
      <p style="margin-top:14px"><button class="btn small" type="submit"><?= fa('paper-plane') ?> <?= t('Poslat potvrzení', 'Send confirmation') ?></button></p>
    </form>
  </details>
  <?= akv_web_mail_note() ?>

  <?php if ($acc['has_password']): ?>
  <details class="acc-details"<?= $flash && ($flash[2] ?? '') === 'change_pw' ? ' open' : '' ?>>
    <summary><?= t('Změnit heslo', 'Change password') ?></summary>
    <form method="post" class="form-card">
      <input type="hidden" name="csrf" value="<?= h($csrf) ?>"><input type="hidden" name="action" value="change_pw">
      <label for="cp0"><?= t('Současné heslo', 'Current password') ?></label>
      <input id="cp0" type="password" name="current" autocomplete="current-password" maxlength="200" required>
      <label for="cp1"><?= t('Nové heslo', 'New password') ?></label>
      <input id="cp1" type="password" name="password" autocomplete="new-password" minlength="8" maxlength="200" required>
      <label for="cp2"><?= t('Nové heslo znovu', 'New password again') ?></label>
      <input id="cp2" type="password" name="password2" autocomplete="new-password" minlength="8" maxlength="200" required>
      <p style="margin-top:14px"><button class="btn small" type="submit"><?= fa('key') ?> <?= t('Změnit heslo', 'Change password') ?></button></p>
    </form>
  </details>
  <?php endif; ?>
</section>

<div class="facts acc-stats">
  <div class="card"><b><?= count($aquariums) ?></b><span class="muted"><?= akv_plural(count($aquariums), 'akvárium na webu', 'akvária na webu', 'akvárií na webu', 'aquarium on the web', 'aquariums on the web') ?></span></div>
  <div class="card"><b><?= count($ideas) ?></b><span class="muted"><?= akv_plural(count($ideas), 'nápad', 'nápady', 'nápadů', 'idea', 'ideas') ?></span></div>
  <div class="card"><b><?= $votesGiven ?></b><span class="muted"><?= akv_plural($votesGiven, 'lajk', 'lajky', 'lajků', 'like given', 'likes given') ?></span></div>
  <div class="card"><b><?= count($tempers) + count($ratings) ?></b><span class="muted"><?= t('hodnocení v mapě', 'map ratings') ?></span></div>
</div>

<h2><?= fa('fish') ?><?= t('Moje akvária', 'My aquariums') ?></h2>
<?php if (!$user['web_sync'] && !$aquariums): ?>
  <div class="card">
    <p><?= t(
        'Akvária máš uložená jen v telefonu. Jestli je chceš vidět i tady, zapni v appce <b>Nastavení → Zobrazovat akvária na webu</b>. Appka je pak při každé změně nahraje – a vypnutím je zase smažeš.',
        'Your aquariums are stored only on your phone. To see them here too, turn on <b>Settings → Show my tanks on the web</b> in the app. The app then uploads them after every change – and turning it off deletes them again.'
    ) ?></p>
  </div>
<?php elseif (!$aquariums): ?>
  <div class="card"><p><?= t('Zatím žádná nahraná akvária – otevři appku, ať se synchronizují.', 'No uploaded aquariums yet – open the app so they sync.') ?></p></div>
<?php else: ?>
<div class="grid acc-tanks">
  <?php foreach ($aquariums as $a):
      $items = $stock[(int)$a['id']] ?? [];
      $lvl = $levels[$a['level'] ?? ''] ?? null;
      $similar = $items ? akv_comm_similar($db, array_column($items, 'species_id'), $uid) : null;
      $animals = array_sum(array_map(fn($r) => (int)$r['count'], $items)); ?>
    <article class="card tank">
      <header>
        <h3><?= h($a['name']) ?></h3>
        <?php if ($lvl): ?><span class="lvl-pill <?= $lvl[0] ?>"><?= fa($lvl[1]) ?> <?= h($lvl[2]) ?></span><?php endif; ?>
      </header>
      <p class="muted tank-meta">
        <?= fa('droplet') ?> <?= (int)$a['volume_l'] ?> l ·
        <?= $a['water_type'] === 'COLD' ? t('studená sladká', 'cold fresh') : ($a['water_type'] === 'MARINE' ? t('mořská', 'marine') : t('teplá sladká', 'warm fresh')) ?>
        <?= $a['target_temp'] !== null ? ' · ' . fa('temperature-half') . ' ' . h(akv_num((float)$a['target_temp'])) . ' °C' : '' ?>
        · <?= $animals ?> <?= akv_plural($animals, 'obyvatel', 'obyvatelé', 'obyvatel', 'animal', 'animals') ?>
      </p>
      <?php if ($items): ?>
        <ul class="stock">
          <?php foreach ($items as $r): ?>
            <li><img src="<?= h(akv_species_img($species[$r['species_id']] ?? ['id' => $r['species_id']])) ?>" alt="" width="40" height="30" loading="lazy"><span><?= h($spName($r['species_id'])) ?></span><b>× <?= (int)$r['count'] ?></b></li>
          <?php endforeach; ?>
        </ul>
      <?php endif; ?>
      <div class="tank-feed">
        <span><?= fa('clock') ?> <?= t('Naposledy krmeno', 'Last fed') ?>: <b><?= $a['last_fed_at'] ? h(akv_ago($a['last_fed_at'])) : '–' ?></b></span>
        <span><?= fa('fire') ?> <?= t('Série', 'Streak') ?>: <b><?= (int)$a['streak_days'] ?> <?= akv_plural((int)$a['streak_days'], 'den', 'dny', 'dní', 'day', 'days') ?></b></span>
        <span><?= fa('shrimp') ?> <?= t('Za 30 dní', 'Last 30 days') ?>: <b><?= (int)$a['feeds_30d'] ?>×</b></span>
      </div>
      <?php if ($similar): ?>
        <p class="tank-comm"><?= fa('users') ?>
          <?php if ($similar['users_similar'] !== null): ?>
            <?= t(
                'Podobnou osádku má dalších <b>' . $similar['users_similar'] . '</b> lidí' . ($similar['users_exact'] ? ', stejné druhy <b>' . $similar['users_exact'] . '</b>.' : '.'),
                '<b>' . $similar['users_similar'] . '</b> other people keep a similar mix' . ($similar['users_exact'] ? ', <b>' . $similar['users_exact'] . '</b> the same species.' : '.')
            ) ?>
            <?php if ($similar['additions']): ?>
              <br><span class="muted"><?= t('Často k tomu mají', 'They often add') ?>: <?= h(implode(', ', array_map(fn($x) => $spName($x['id']), array_slice($similar['additions'], 0, 4)))) ?></span>
            <?php endif; ?>
          <?php else: ?>
            <span class="muted"><?= t('Podobnou osádku zatím nemají aspoň 3 další lidé.', 'Fewer than 3 other people keep a similar mix so far.') ?></span>
          <?php endif; ?>
        </p>
      <?php endif; ?>
      <p class="muted" style="font-size:12px;margin:8px 0 0"><?= t('Aktualizováno', 'Updated') ?> <?= h(akv_ago($a['updated_at'])) ?></p>
    </article>
  <?php endforeach; ?>
</div>
<?php endif; ?>
<p class="muted acc-share">
  <?= fa($user['web_sync'] ? 'eye' : 'eye-slash') ?> <?= $user['web_sync'] ? t('Akvária na webu: zapnuto.', 'Aquariums on the web: on.') : t('Akvária na webu: vypnuto.', 'Aquariums on the web: off.') ?>
  &nbsp;<?= fa($user['share_stats'] ? 'diagram-project' : 'user-lock') ?> <?= $user['share_stats'] ? t('Přispíváš anonymně do <a href="/akvarko/mapa">komunitní mapy</a>.', 'You contribute anonymously to the <a href="/akvarko/mapa">community map</a>.') : t('Do komunitní mapy nepřispíváš (zapneš v Nastavení appky).', 'You don’t contribute to the community map (turn it on in the app’s Settings).') ?>
</p>

<div class="grid acc-cols">
  <section class="card">
    <h3><?= fa('lightbulb') ?> <?= t('Moje nápady', 'My ideas') ?></h3>
    <?php if (!$ideas): ?>
      <p class="muted"><?= t('Zatím žádné. Nápad přidáš v appce v záložce <b>Komunita</b>.', 'None yet. Post an idea in the app’s <b>Community</b> tab.') ?></p>
    <?php else: ?>
      <ul class="acc-list">
        <?php foreach ($ideas as $i): ?>
          <li><a href="/akvarko/napady/<?= (int)$i['id'] ?>"><?= h($i['title']) ?></a>
            <span class="muted"><?= fa('heart') ?> <?= (int)$i['votes'] ?> · <?= fa('comment', 'regular') ?> <?= (int)$i['comments'] ?> · <?= h(akv_idea_status_label($i['status'])) ?><?= $i['is_hidden'] ? ' · ' . t('skryto', 'hidden') : '' ?></span></li>
        <?php endforeach; ?>
      </ul>
    <?php endif; ?>
    <p class="muted" style="font-size:13px"><?= t('Komentářů celkem', 'Comments in total') ?>: <?= $commentsGiven ?></p>
  </section>

  <section class="card">
    <h3><?= fa('diagram-project') ?> <?= t('Moje hodnocení v mapě', 'My map ratings') ?></h3>
    <?php if (!$tempers && !$ratings): ?>
      <p class="muted"><?= t('Zatím nic. V appce u druhu ohodnoť, jestli je u tebe klidný, a jak se snáší s ostatními.', 'Nothing yet. In the app, rate on a species page whether it’s calm for you and how it gets along with others.') ?></p>
    <?php else: ?>
      <ul class="acc-list">
        <?php foreach ($tempers as $tv): ?>
          <li><a href="/akvarko/mapa#<?= h($tv['species_id']) ?>"><?= h($spName($tv['species_id'])) ?></a> <span class="muted">– <?= h($temperLabel[$tv['temper']] ?? $tv['temper']) ?></span></li>
        <?php endforeach; ?>
        <?php foreach ($ratings as $r): $rl = $ratingLabel[(int)$r['rating']] ?? $ratingLabel[0]; ?>
          <li><a href="/akvarko/mapa#<?= h($r['species_a']) ?>"><?= h($spName($r['species_a'])) ?></a> + <a href="/akvarko/mapa#<?= h($r['species_b']) ?>"><?= h($spName($r['species_b'])) ?></a>
            <span class="exp-<?= $rl[0] ?>"><?= fa($rl[1]) ?> <?= h($rl[2]) ?></span></li>
        <?php endforeach; ?>
      </ul>
    <?php endif; ?>
    <p class="muted" style="font-size:13px"><?= t('Ostatní vidí jen anonymní součty.', 'Others only see anonymous totals.') ?></p>
  </section>

  <section class="card">
    <h3><?= fa('envelope') ?> <?= t('Zprávy s adminem', 'Messages with the admin') ?></h3>
    <?php if (!$messages): ?>
      <p class="muted"><?= t('Žádné zprávy. Napsat můžeš v appce: Komunita → Napiš nám.', 'No messages. Write in the app: Community → Write to us.') ?></p>
    <?php else: ?>
      <ul class="acc-msgs">
        <?php foreach ($messages as $m): ?>
          <li class="<?= $m['sender'] === 'admin' ? 'from-admin' : 'from-me' ?>"><b><?= $m['sender'] === 'admin' ? fa('crown') . ' Admin' : t('Ty', 'You') ?></b> <span class="muted"><?= h(akv_ago($m['created_at'])) ?></span><p><?= nl2br(h(mb_strimwidth($m['body'], 0, 300, '…'))) ?></p></li>
        <?php endforeach; ?>
      </ul>
      <p class="muted" style="font-size:13px"><?= t('Celou konverzaci a odpověď najdeš v appce.', 'The whole conversation and replying is in the app.') ?></p>
    <?php endif; ?>
  </section>

  <section class="card">
    <h3><?= fa('shield-halved') ?> <?= t('Přihlášení na webu', 'Web sign-ins') ?></h3>
    <ul class="acc-list">
      <?php foreach ($sessions as $s): ?>
        <li><?= fa('display') ?> <?= h($s['browser_info'] ?: '?') ?><?= (int)$s['id'] === (int)$user['web_session_id'] ? ' <b>(' . t('tenhle', 'this one') . ')</b>' : '' ?> <span class="muted">– <?= h(akv_ago($s['last_seen_at'])) ?></span></li>
      <?php endforeach; ?>
    </ul>
    <form method="post">
      <input type="hidden" name="csrf" value="<?= h($csrf) ?>">
      <button class="btn small secondary" name="action" value="logout_all" type="submit"><?= fa('power-off') ?> <?= t('Odhlásit všude', 'Sign out everywhere') ?></button>
    </form>
  </section>

  <section class="card danger-zone" id="smazat">
    <h3><?= fa('trash-can') ?> <?= t('Smazat účet', 'Delete account') ?></h3>
    <p><?= t('Smaže se tvůj e-mail, heslo, poznámky, hodnocení, nápady, zprávy a nahraná akvária. Druhy a opravy, které už byly přijaté do knihovny, zůstanou, ale bez autora. Nejde to vrátit.', 'This deletes your e-mail, password, notes, ratings, ideas, messages and uploaded tanks. Species and corrections already accepted into the library stay, without an author. This cannot be undone.') ?></p>
    <form method="post">
      <input type="hidden" name="csrf" value="<?= h($csrf) ?>">
      <p><label><input type="checkbox" name="confirm" value="1" required> <?= t('Rozumím, že účet i data se nenávratně smažou.', 'I understand the account and data will be permanently deleted.') ?></label></p>
      <button class="btn small danger" name="action" value="delete_account" type="submit"><?= fa('trash-can') ?> <?= t('Smazat účet', 'Delete account') ?></button>
    </form>
  </section>
</div>
<?php
akv_page_end();
