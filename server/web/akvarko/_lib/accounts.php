<?php
declare(strict_types=1);

/*
 * Účty: volitelný e-mail + heslo k anonymnímu účtu z appky, registrace na webu, ověření e-mailu,
 * obnova hesla, přezdívky a admin (= běžný účet s users.is_admin). Společné pro API i web.
 *
 * Ověřený účet = users.email IS NOT NULL AND users.email_verified_at IS NOT NULL.
 * Čekající (neověřená) adresa je v users.email_pending, users.email drží jen ověřenou adresu.
 * Odkazy z e-mailů: {base_url}/ucet/overit?t=TOKEN (24 h), {base_url}/ucet/heslo?t=TOKEN (1 h), v DB jen otisk.
 */

require_once __DIR__ . '/i18n.php';
require_once __DIR__ . '/mailer.php';

const AKV_VERIFY_HOURS = 24;
const AKV_RESET_MINUTES = 60;
const AKV_NAME_MIN = 3;
const AKV_NAME_MAX = 24;
const AKV_PASSWORD_MIN = 8;
const AKV_PASSWORD_MAX = 200;
const AKV_RESERVED_NAMES = ['admin', 'administrator', 'moderator', 'akvarko', 'opicebot', 'system'];

// ---------------------------------------------------------------- pomocné

/** Má účet ověřený e-mail? (stejné jako akv_user_verified() v API) */
function akv_account_verified(array $u): bool
{
    return !empty($u['email']) && !empty($u['email_verified_at']);
}

/** Jen účtová pole pro výstup (API i web) – e-mail vidí jen majitel účtu. */
function akv_user_out_account(array $u): array
{
    $verified = akv_account_verified($u);
    return [
        'email'         => $verified ? (string)$u['email'] : null,
        'email_pending' => !empty($u['email_pending']) ? (string)$u['email_pending'] : null,
        'verified'      => $verified,
        'has_password'  => !empty($u['password_hash']),
        'is_admin'      => (int)($u['is_admin'] ?? 0) === 1,
    ];
}

function akv_user_by_id(PDO $db, int $id): ?array
{
    $st = $db->prepare('SELECT * FROM users WHERE id = ?');
    $st->execute([$id]);
    return $st->fetch() ?: null;
}

function akv_is_duplicate(Throwable $e): bool
{
    return $e instanceof PDOException && (int)($e->errorInfo[1] ?? 0) === 1062;
}

/** trim + lowercase, validní adresa → string, jinak null. */
function akv_norm_email(string $e): ?string
{
    $e = strtolower(trim($e));
    if ($e === '' || strlen($e) > 190 || preg_match('/[\s<>"\'\\\\,;]/', $e)) {
        return null;
    }
    if (filter_var($e, FILTER_VALIDATE_EMAIL) === false) {
        return null;
    }
    $domain = substr($e, strrpos($e, '@') + 1);
    if (!str_contains($domain, '.') || str_ends_with($domain, '.')) {
        return null;
    }
    return $e;
}

/** null = heslo je v pořádku, jinak lokalizovaná hláška. */
function akv_password_problem(string $p): ?string
{
    $len = mb_strlen($p);
    if ($len < AKV_PASSWORD_MIN) {
        return t('Heslo musí mít aspoň 8 znaků.', 'The password must have at least 8 characters.');
    }
    if ($len > AKV_PASSWORD_MAX) {
        return t('Heslo je moc dlouhé (nejvýš 200 znaků).', 'The password is too long (200 characters max).');
    }
    if (trim($p) === '' || str_contains($p, "\0")) {
        return t('Heslo nemůže být jen z mezer.', 'The password can’t be just spaces.');
    }
    return null;
}

/** Přezdívka pro kontrolu vyhrazených slov: malá písmena bez diakritiky, jen a-z0-9, „1“ → „i“ apod. */
function akv_name_fold(string $s): string
{
    $s = mb_strtolower($s);
    if (class_exists('Normalizer')) {
        $n = Normalizer::normalize($s, Normalizer::FORM_D);
        if (is_string($n)) {
            $s = preg_replace('/\p{Mn}+/u', '', $n) ?? $s;
        }
    } else {
        $s = strtr($s, [
            'á' => 'a', 'ä' => 'a', 'à' => 'a', 'â' => 'a', 'ã' => 'a', 'å' => 'a', 'č' => 'c', 'ç' => 'c', 'ď' => 'd',
            'é' => 'e', 'ě' => 'e', 'ë' => 'e', 'è' => 'e', 'ê' => 'e', 'í' => 'i', 'ï' => 'i', 'ì' => 'i', 'î' => 'i',
            'ľ' => 'l', 'ĺ' => 'l', 'ň' => 'n', 'ñ' => 'n', 'ó' => 'o', 'ö' => 'o', 'ô' => 'o', 'ò' => 'o', 'õ' => 'o',
            'ő' => 'o', 'ř' => 'r', 'ŕ' => 'r', 'š' => 's', 'ś' => 's', 'ť' => 't', 'ú' => 'u', 'ů' => 'u', 'ü' => 'u',
            'ù' => 'u', 'û' => 'u', 'ű' => 'u', 'ý' => 'y', 'ÿ' => 'y', 'ž' => 'z', 'ź' => 'z', 'ż' => 'z',
        ]);
    }
    $s = strtr($s, ['0' => 'o', '1' => 'i', '3' => 'e', '4' => 'a', '5' => 's', '7' => 't']);
    return preg_replace('/[^a-z0-9]+/', '', $s) ?? '';
}

/**
 * Kontrola přezdívky s kódem chyby pro API: null = OK, jinak [kód, hláška], kód name_invalid | name_taken.
 * Pravidla: 3–24 znaků po trim, písmena/číslice/mezera/_ . -, aspoň jedno písmeno, bez vyhrazených slov
 * (kromě admina), unikátní (collation utf8mb4_unicode_ci ignoruje velikost písmen i diakritiku).
 */
function akv_name_check(PDO $db, string $name, ?int $exceptUserId, bool $isAdmin = false): ?array
{
    $name = trim($name);
    $len = mb_strlen($name);
    if ($len < AKV_NAME_MIN || $len > AKV_NAME_MAX
        || !preg_match('/^[\p{L}\p{N} _.\-]+$/u', $name)
        || !preg_match('/\p{L}/u', $name)
        || str_contains($name, '  ')) {
        return ['name_invalid', t(
            'Přezdívka musí mít 3–24 znaků: písmena, číslice, mezery nebo _ . - a aspoň jedno písmeno.',
            'The nickname must have 3–24 characters: letters, digits, spaces or _ . - and at least one letter.'
        )];
    }
    if (!$isAdmin) {
        $folded = akv_name_fold($name);
        foreach (AKV_RESERVED_NAMES as $w) {
            if (str_contains($folded, $w)) {
                return ['name_invalid', t('Tahle přezdívka je vyhrazená, vyber si prosím jinou.', 'This nickname is reserved, please pick another one.')];
            }
        }
    }
    $st = $db->prepare('SELECT id FROM users WHERE public_name = ? AND id <> ? LIMIT 1');
    $st->execute([$name, $exceptUserId ?? 0]);
    if ($st->fetchColumn()) {
        return ['name_taken', t('Tuhle přezdívku už někdo má, zkus jinou.', 'This nickname is already taken, try another one.')];
    }
    return null;
}

/** null = přezdívka je v pořádku, jinak lokalizovaná hláška. */
function akv_name_problem(PDO $db, string $name, ?int $exceptUserId, bool $isAdmin = false): ?string
{
    $r = akv_name_check($db, $name, $exceptUserId, $isAdmin);
    return $r ? $r[1] : null;
}

/** Je adresa ověřená u jiného účtu? */
function akv_email_taken(PDO $db, string $email, int $exceptUserId): bool
{
    $st = $db->prepare('SELECT id FROM users WHERE email = ? AND email_verified_at IS NOT NULL AND id <> ? LIMIT 1');
    $st->execute([$email, $exceptUserId]);
    return (bool)$st->fetchColumn();
}

function akv_result(bool $ok, ?array $user = null, ?string $error = null, ?string $message = null, array $extra = []): array
{
    return ['ok' => $ok, 'user' => $user, 'error' => $error, 'message' => $message] + $extra;
}

// ---------------------------------------------------------------- e-maily

/** Patička všech e-mailů (upozornění na sdílenou adresu je požadavek uživatele). */
function akv_mail_footer(): string
{
    return "\n\n-- \n" . t(
        "E-maily zatím chodí z adresy shop@opicebot.cz, kterou sdílíme s opicebot shopem. Když projekt vyroste, dostane vlastní.\n"
        . "Na tenhle e-mail prosím neodpovídej – napsat nám můžeš v appce nebo na webu: " . akv_base_url() . "/feedback",
        "E-mails currently come from shop@opicebot.cz, an address shared with the opicebot shop. If the project grows, it will get its own.\n"
        . "Please don’t reply to this e-mail – you can write to us in the app or on the web: " . akv_base_url() . "/feedback"
    );
}

function akv_mail_signature(): string
{
    return "\n\n" . t('Ryby zdraví', 'Fishy greetings') . "\nAkvárko · " . akv_base_url();
}

/** Vytvoří jednorázový odkaz (v DB jen otisk) a vrátí token. */
function akv_email_token(PDO $db, int $uid, string $kind, string $email, int $seconds): string
{
    if (random_int(1, 20) === 1) {
        $db->prepare('DELETE FROM email_tokens WHERE expires_at < ?')->execute([gmdate('Y-m-d H:i:s', time() - 7 * 86400)]);
    }
    $tok = akv_new_token();
    $db->prepare('INSERT INTO email_tokens (user_id, kind, email, token_hash, created_at, expires_at) VALUES (?, ?, ?, ?, ?, ?)')
       ->execute([$uid, $kind, $email, akv_hash_token($tok), akv_now_utc(), gmdate('Y-m-d H:i:s', time() + $seconds)]);
    return $tok;
}

/** Pošle ověřovací odkaz na adresu (starší nepoužité odkazy na jinou adresu zneplatní). */
function akv_send_verify(PDO $db, array $u, string $email): bool
{
    $db->prepare('UPDATE email_tokens SET used_at = ? WHERE user_id = ? AND kind = "verify" AND used_at IS NULL AND email <> ?')
       ->execute([akv_now_utc(), $u['id'], $email]);
    $tok = akv_email_token($db, (int)$u['id'], 'verify', $email, AKV_VERIFY_HOURS * 3600);
    $link = akv_base_url() . '/ucet/overit?t=' . $tok;
    $name = (string)$u['public_name'];
    $text = t(
        "Ahoj $name!\n\n"
        . "Díky, že si k účtu v Akvárku přidáváš e-mail. Potvrď ho prosím kliknutím na odkaz:\n\n"
        . "$link\n\n"
        . "Odkaz platí 24 hodin. Po potvrzení můžeš hodnotit, přidávat nápady a sdílet akvária s komunitou "
        . "a přihlásit se e-mailem a heslem i na dalším telefonu nebo na webu.\n\n"
        . "Pokud jsi o nic takového nežádal(a), tenhle e-mail klidně ignoruj – nic se nestane.",
        "Hi $name!\n\n"
        . "Thanks for adding an e-mail to your Akvárko account. Please confirm it by clicking the link:\n\n"
        . "$link\n\n"
        . "The link is valid for 24 hours. Once confirmed, you can rate, post ideas and share aquariums with the community, "
        . "and sign in with your e-mail and password on another phone or on the web.\n\n"
        . "If you didn’t ask for this, just ignore this e-mail – nothing will happen."
    ) . akv_mail_signature() . akv_mail_footer();
    return akv_mail($email, t('Akvárko – potvrď svůj e-mail', 'Akvárko – confirm your e-mail'), $text);
}

/** Někdo zkusil založit účet s adresou, která už k účtu patří – nic neprozradíme, jen dáme vědět majiteli adresy. */
function akv_send_account_exists(string $email): bool
{
    $url = akv_base_url() . '/ucet';
    $text = t(
        "Ahoj!\n\n"
        . "Někdo (nejspíš ty) se právě pokusil založit nový účet v Akvárku s touhle adresou. "
        . "Účet s tímhle e-mailem už ale máš – přihlas se k němu tady:\n\n"
        . "$url\n\n"
        . "Pokud si heslo nepamatuješ, na stejné stránce si můžeš nechat poslat nové.\n\n"
        . "Pokud jsi to nebyl(a) ty, tenhle e-mail klidně ignoruj – s tvým účtem se nic nestalo.",
        "Hi!\n\n"
        . "Someone (probably you) just tried to create a new Akvárko account with this address. "
        . "You already have an account with this e-mail though – sign in here:\n\n"
        . "$url\n\n"
        . "If you don’t remember your password, you can request a new one on the same page.\n\n"
        . "If it wasn’t you, just ignore this e-mail – nothing happened to your account."
    ) . akv_mail_signature() . akv_mail_footer();
    return akv_mail($email, t('Akvárko – účet s tímhle e-mailem už máš', 'Akvárko – you already have an account'), $text);
}

function akv_send_reset(PDO $db, array $u): bool
{
    $email = (string)$u['email'];
    $tok = akv_email_token($db, (int)$u['id'], 'reset', $email, AKV_RESET_MINUTES * 60);
    $link = akv_base_url() . '/ucet/heslo?t=' . $tok;
    $name = (string)$u['public_name'];
    $text = t(
        "Ahoj $name!\n\n"
        . "Někdo (snad ty) požádal o nové heslo k účtu v Akvárku. Nové heslo si nastavíš tady:\n\n"
        . "$link\n\n"
        . "Odkaz platí 1 hodinu a jde použít jen jednou. Po změně hesla se odhlásíš z webu, v appce zůstaneš přihlášen(a).\n\n"
        . "Pokud jsi o nové heslo nežádal(a), tenhle e-mail klidně ignoruj – heslo zůstane stejné.",
        "Hi $name!\n\n"
        . "Someone (hopefully you) asked for a new password for an Akvárko account. You can set a new password here:\n\n"
        . "$link\n\n"
        . "The link is valid for 1 hour and works only once. After the change you’ll be signed out on the web; the app stays signed in.\n\n"
        . "If you didn’t ask for a new password, just ignore this e-mail – your password stays the same."
    ) . akv_mail_signature() . akv_mail_footer();
    return akv_mail($email, t('Akvárko – nové heslo', 'Akvárko – reset your password'), $text);
}

// ---------------------------------------------------------------- registrace a e-mail

/**
 * Nový účet z webu (users.source = 'web'), pošle ověřovací e-mail.
 * Rate-limit řeší volající. Výsledek: ['ok','user','error','message','mail_sent'].
 * Je-li adresa už ověřená u jiného účtu, účet se stejně založí (nic neprozradíme), ale místo odkazu
 * přijde majiteli adresy upozornění, že účet už má – adresa tak u nového účtu nikdy nepůjde ověřit.
 */
function akv_register_web(PDO $db, string $name, string $email, string $password): array
{
    $name = akv_clean_text($name, 40);
    if ($chk = akv_name_check($db, $name, null, false)) {
        return akv_result(false, null, $chk[0], $chk[1]);
    }
    $norm = akv_norm_email($email);
    if ($norm === null) {
        return akv_result(false, null, 'email_invalid', t('Tohle nevypadá jako e-mailová adresa.', 'This doesn’t look like an e-mail address.'));
    }
    if ($p = akv_password_problem($password)) {
        return akv_result(false, null, 'password_weak', $p);
    }
    $now = akv_now_utc();
    try {
        $db->prepare('INSERT INTO users (public_name, token_hash, source, lang, email_pending, password_hash, created_ip, created_at, last_seen_at)
                      VALUES (?, NULL, "web", ?, ?, ?, ?, ?, ?)')
           ->execute([$name, akv_lang(), $norm, password_hash($password, PASSWORD_DEFAULT), akv_client_ip(), $now, $now]);
    } catch (PDOException $e) {
        if (akv_is_duplicate($e)) {
            return akv_result(false, null, 'name_taken', t('Tuhle přezdívku už někdo má, zkus jinou.', 'This nickname is already taken, try another one.'));
        }
        throw $e;
    }
    $u = akv_user_by_id($db, (int)$db->lastInsertId());
    $sent = akv_email_taken($db, $norm, (int)$u['id']) ? akv_send_account_exists($norm) : akv_send_verify($db, $u, $norm);
    return akv_result(true, $u, null, null, ['mail_sent' => $sent]);
}

/**
 * Nastaví (nový) e-mail k účtu jako čekající a pošle ověření. Nemá-li účet heslo, $password je povinné.
 * Ověřená adresa zůstává platná, dokud se nová nepotvrdí. Rate-limit řeší volající.
 * Chyby: email_invalid, password_weak, email_taken (ověřená u jiného účtu). Výsledek navíc 'mail_sent'.
 */
function akv_set_email(PDO $db, array $u, string $email, ?string $password): array
{
    $norm = akv_norm_email($email);
    if ($norm === null) {
        return akv_result(false, null, 'email_invalid', t('Tohle nevypadá jako e-mailová adresa.', 'This doesn’t look like an e-mail address.'));
    }
    $u = akv_user_by_id($db, (int)$u['id']) ?? $u;
    $newHash = null;
    if (empty($u['password_hash'])) {
        if ($p = akv_password_problem((string)$password)) {
            return akv_result(false, null, 'password_weak', $p);
        }
        $newHash = password_hash((string)$password, PASSWORD_DEFAULT);
    }
    if (akv_email_taken($db, $norm, (int)$u['id'])) {
        return akv_result(false, null, 'email_taken', t(
            'Tenhle e-mail už patří jinému účtu. Přihlas se k němu, nebo si nech poslat nové heslo.',
            'This e-mail already belongs to another account. Sign in to it, or request a new password.'
        ));
    }
    if ($newHash !== null) {
        $db->prepare('UPDATE users SET password_hash = ? WHERE id = ?')->execute([$newHash, $u['id']]);
    }
    if (akv_account_verified($u) && $u['email'] === $norm) {
        // tahle adresa už je ověřená – jen zrušit případnou čekající změnu
        $db->prepare('UPDATE users SET email_pending = NULL WHERE id = ?')->execute([$u['id']]);
        return akv_result(true, akv_user_by_id($db, (int)$u['id']), null, null, ['mail_sent' => false]);
    }
    $db->prepare('UPDATE users SET email_pending = ? WHERE id = ?')->execute([$norm, $u['id']]);
    $u = akv_user_by_id($db, (int)$u['id']);
    $sent = akv_send_verify($db, $u, $norm);
    return akv_result(true, $u, null, null, ['mail_sent' => $sent]);
}

/** Znovu pošle ověření na čekající adresu. Rate-limit řeší volající. */
function akv_resend_verify(PDO $db, array $u): bool
{
    $u = akv_user_by_id($db, (int)$u['id']);
    if (!$u || empty($u['email_pending'])) {
        return false;
    }
    if (akv_email_taken($db, (string)$u['email_pending'], (int)$u['id'])) {
        return false;
    }
    return akv_send_verify($db, $u, (string)$u['email_pending']);
}

/**
 * Ověří adresu podle odkazu z e-mailu (platí 24 h, jednou). Povýší na admina, je-li adresa
 * v akv_config()['admin_emails']. Vrací řádek users, nebo null (neplatný/prošlý odkaz, adresu mezitím ověřil jiný účet).
 */
function akv_verify_email(PDO $db, string $token): ?array
{
    if (!preg_match('/^[a-f0-9]{64}$/', $token)) {
        return null;
    }
    $now = akv_now_utc();
    $db->beginTransaction();
    try {
        $st = $db->prepare('SELECT * FROM email_tokens WHERE token_hash = ? AND kind = "verify" AND used_at IS NULL AND expires_at > ? FOR UPDATE');
        $st->execute([akv_hash_token($token), $now]);
        $t = $st->fetch();
        if (!$t) {
            $db->rollBack();
            return null;
        }
        $st = $db->prepare('SELECT * FROM users WHERE id = ? FOR UPDATE');
        $st->execute([$t['user_id']]);
        $u = $st->fetch();
        $useToken = $db->prepare('UPDATE email_tokens SET used_at = ? WHERE id = ?');
        if (!$u || (int)$u['is_banned'] === 1) {
            $db->rollBack();
            return null;
        }
        $email = (string)$t['email'];
        if (akv_account_verified($u) && $u['email'] === $email) {
            // už ověřeno (např. dřívějším odkazem) – jen spotřebovat odkaz
            $useToken->execute([$now, $t['id']]);
            $db->commit();
            return $u;
        }
        if ($u['email_pending'] !== $email || akv_email_taken($db, $email, (int)$u['id'])) {
            // mezitím změnil adresu, nebo ji ověřil jiný účet
            $useToken->execute([$now, $t['id']]);
            $db->commit();
            return null;
        }
        $db->prepare('UPDATE users SET email = ?, email_pending = NULL, email_verified_at = ? WHERE id = ?')
           ->execute([$email, $now, $u['id']]);
        $db->prepare('UPDATE email_tokens SET used_at = ? WHERE user_id = ? AND kind = "verify" AND used_at IS NULL')
           ->execute([$now, $u['id']]);
        $admins = array_map(fn($e) => strtolower(trim((string)$e)), (array)(akv_config()['admin_emails'] ?? []));
        $makeAdmin = in_array($email, $admins, true);
        if ($makeAdmin) {
            $db->prepare('UPDATE users SET is_admin = 1 WHERE id = ?')->execute([$u['id']]);
        }
        $db->commit();
    } catch (Throwable $e) {
        if ($db->inTransaction()) {
            $db->rollBack();
        }
        if (akv_is_duplicate($e)) {
            return null; // souběh: adresu právě ověřil jiný účet
        }
        throw $e;
    }
    $u = akv_user_by_id($db, (int)$u['id']);
    if ($makeAdmin && $u) {
        akv_admin_row($db, $u);
    }
    return $u;
}

// ---------------------------------------------------------------- hesla a přihlášení

/** Platný (nespotřebovaný, neprošlý) odkaz na obnovu hesla → řádek users, jinak null. */
function akv_reset_user(PDO $db, string $token): ?array
{
    if (!preg_match('/^[a-f0-9]{64}$/', $token)) {
        return null;
    }
    $st = $db->prepare('SELECT u.* FROM email_tokens t JOIN users u ON u.id = t.user_id
                         WHERE t.token_hash = ? AND t.kind = "reset" AND t.used_at IS NULL AND t.expires_at > ?
                           AND u.is_banned = 0 AND u.email = t.email AND u.email_verified_at IS NOT NULL');
    $st->execute([akv_hash_token($token), akv_now_utc()]);
    return $st->fetch() ?: null;
}

/**
 * Nastaví nové heslo podle odkazu z e-mailu, odkaz spotřebuje a odhlásí webové relace.
 * Výsledek: ['ok','user','error' (bad_token|password_weak),'message'].
 */
function akv_reset_password(PDO $db, string $token, string $password): array
{
    $bad = t('Odkaz na obnovu hesla už neplatí (platí 1 hodinu a jen jednou). Nech si poslat nový.',
             'This password reset link is no longer valid (it works for 1 hour, once). Request a new one.');
    $u = akv_reset_user($db, $token);
    if (!$u) {
        return akv_result(false, null, 'bad_token', $bad);
    }
    if ($p = akv_password_problem($password)) {
        return akv_result(false, null, 'password_weak', $p);
    }
    $now = akv_now_utc();
    $db->beginTransaction();
    try {
        $st = $db->prepare('UPDATE email_tokens SET used_at = ? WHERE token_hash = ? AND kind = "reset" AND used_at IS NULL');
        $st->execute([$now, akv_hash_token($token)]);
        if ($st->rowCount() !== 1) {
            $db->rollBack();
            return akv_result(false, null, 'bad_token', $bad);
        }
        $db->prepare('UPDATE users SET password_hash = ? WHERE id = ?')->execute([password_hash($password, PASSWORD_DEFAULT), $u['id']]);
        $db->prepare('UPDATE email_tokens SET used_at = ? WHERE user_id = ? AND kind = "reset" AND used_at IS NULL')->execute([$now, $u['id']]);
        $db->prepare('DELETE FROM web_sessions WHERE user_id = ?')->execute([$u['id']]);
        $db->commit();
    } catch (Throwable $e) {
        if ($db->inTransaction()) {
            $db->rollBack();
        }
        throw $e;
    }
    return akv_result(true, akv_user_by_id($db, (int)$u['id']));
}

/** Pošle odkaz na obnovu hesla, pokud k adrese existuje ověřený účet. Nic neprozradí, rate-limit řeší volající. */
function akv_request_reset(PDO $db, string $email): void
{
    $norm = akv_norm_email($email);
    if ($norm === null) {
        return;
    }
    $st = $db->prepare('SELECT * FROM users WHERE email = ? AND email_verified_at IS NOT NULL AND is_banned = 0');
    $st->execute([$norm]);
    $u = $st->fetch();
    if ($u) {
        akv_send_reset($db, $u);
    }
}

/**
 * Přihlášení e-mailem a heslem (jen ověřená adresa). Vrací řádek users, nebo null.
 * Zablokovaný účet vrací taky (rozhodne volající). Bez rate-limitu – ten řeší volající.
 */
function akv_login_password(PDO $db, string $email, string $password): ?array
{
    $password = str_replace("\0", '', $password); // bcrypt nesnese nulový bajt (takové heslo stejně nejde nastavit)
    $norm = akv_norm_email($email);
    $u = null;
    if ($norm !== null) {
        $st = $db->prepare('SELECT * FROM users WHERE email = ? AND email_verified_at IS NOT NULL');
        $st->execute([$norm]);
        $u = $st->fetch() ?: null;
    }
    if (!$u || empty($u['password_hash'])) {
        // stejně drahá práce jako u existujícího účtu, ať odezva neprozradí, jestli adresa existuje
        password_hash($password, PASSWORD_DEFAULT);
        return null;
    }
    if (!password_verify($password, (string)$u['password_hash'])) {
        return null;
    }
    if (password_needs_rehash((string)$u['password_hash'], PASSWORD_DEFAULT)) {
        $db->prepare('UPDATE users SET password_hash = ? WHERE id = ?')->execute([password_hash($password, PASSWORD_DEFAULT), $u['id']]);
    }
    return $u;
}

/**
 * Změna hesla s kódem chyby pro API: null = OK, jinak [kód, hláška], kód wrong_password | password_weak.
 * Má-li účet heslo, je $current povinné.
 */
function akv_password_change(PDO $db, array $u, ?string $current, string $new): ?array
{
    $st = $db->prepare('SELECT password_hash FROM users WHERE id = ?');
    $st->execute([$u['id']]);
    $hash = (string)($st->fetchColumn() ?: '');
    if ($hash !== '' && ($current === null || !password_verify(str_replace("\0", '', $current), $hash))) {
        return ['wrong_password', t('Současné heslo nesedí.', 'The current password is wrong.')];
    }
    if ($p = akv_password_problem($new)) {
        return ['password_weak', $p];
    }
    $db->prepare('UPDATE users SET password_hash = ? WHERE id = ?')->execute([password_hash($new, PASSWORD_DEFAULT), $u['id']]);
    return null;
}

/** null = heslo změněno, jinak lokalizovaná hláška. */
function akv_change_password(PDO $db, array $u, ?string $current, string $new): ?string
{
    $r = akv_password_change($db, $u, $current, $new);
    return $r ? $r[1] : null;
}

// ---------------------------------------------------------------- admin

/**
 * Řádek tabulky admins pro admin uživatele (users.is_admin = 1 hlídá volající). Když chybí, založí ho
 * (nebo propojí osiřelý řádek se stejným jménem); jméno drží v souladu s přezdívkou.
 * Kvůli admins.id u komentářů a odpovědí ($a['id'], $a['username']).
 */
function akv_admin_row(PDO $db, array $u): array
{
    $uid = (int)$u['id'];
    $name = mb_substr((string)$u['public_name'], 0, 40);
    $st = $db->prepare('SELECT * FROM admins WHERE user_id = ?');
    $st->execute([$uid]);
    $a = $st->fetch();
    if ($a) {
        if ($a['username'] !== $name) {
            try {
                $db->prepare('UPDATE admins SET username = ? WHERE id = ?')->execute([$name, $a['id']]);
                $a['username'] = $name;
            } catch (PDOException $e) {
                if (!akv_is_duplicate($e)) {
                    throw $e;
                }
            }
        }
        return $a;
    }
    $upd = $db->prepare('UPDATE admins SET user_id = ? WHERE username = ? AND user_id IS NULL');
    $upd->execute([$uid, $name]);
    if ($upd->rowCount() === 0) {
        foreach ([$name, mb_substr($name, 0, 30) . '#' . $uid] as $username) {
            try {
                $db->prepare('INSERT INTO admins (username, password_hash, user_id, created_at) VALUES (?, NULL, ?, ?)')
                   ->execute([$username, $uid, akv_now_utc()]);
                break;
            } catch (PDOException $e) {
                if (!akv_is_duplicate($e)) {
                    throw $e;
                }
            }
        }
    }
    $st->execute([$uid]);
    $a = $st->fetch();
    if (!$a) {
        throw new RuntimeException('admin row');
    }
    return $a;
}

/**
 * Smaže účet i s daty (GDPR). Řádek admins zůstává kvůli admin_id u starších komentářů
 * a odpovědí, jen se odpojí; zbytek smaže kaskáda cizích klíčů.
 */
/**
 * Sdílená akvária: uživatel odchází (nebo se maže). Je-li vlastník, vlastnictví přejde na nejdéle přítomného
 * člena, žádný jiný není -> akvárium se smaže. Členství odcházejícího se odstraní.
 */
function akv_tank_leave(PDO $db, int $tankId, int $userId): void
{
    $st = $db->prepare('SELECT owner_id FROM shared_tanks WHERE id = ?');
    $st->execute([$tankId]);
    $owner = $st->fetchColumn();
    if ($owner === false) {
        return;
    }
    if ((int)$owner === $userId) {
        $st = $db->prepare('SELECT user_id FROM shared_tank_members WHERE tank_id = ? AND user_id <> ? ORDER BY joined_at ASC, user_id ASC LIMIT 1');
        $st->execute([$tankId, $userId]);
        $next = $st->fetchColumn();
        if ($next === false) {
            $db->prepare('DELETE FROM shared_tanks WHERE id = ?')->execute([$tankId]);
            return;
        }
        $db->prepare('UPDATE shared_tanks SET owner_id = ? WHERE id = ?')->execute([(int)$next, $tankId]);
        $db->prepare('UPDATE shared_tank_members SET role = "owner" WHERE tank_id = ? AND user_id = ?')->execute([$tankId, (int)$next]);
    }
    $db->prepare('DELETE FROM shared_tank_members WHERE tank_id = ? AND user_id = ?')->execute([$tankId, $userId]);
}

/** Události krmení ostatních členů z mých akvárií (id > $after, max 100) + max_id. */
function akv_tank_events(PDO $db, int $userId, int $after): array
{
    $st = $db->prepare('SELECT e.id, e.tank_id, e.kind, e.at, u.public_name
                          FROM shared_tank_events e
                          JOIN shared_tank_members m ON m.tank_id = e.tank_id AND m.user_id = ?
                          LEFT JOIN users u ON u.id = e.user_id
                         WHERE e.id > ? AND (e.user_id IS NULL OR e.user_id <> ?)
                         ORDER BY e.id ASC LIMIT 100');
    $st->execute([$userId, $after, $userId]);
    $events = [];
    foreach ($st->fetchAll() as $r) {
        $events[] = [
            'id'        => (int)$r['id'],
            'tank_id'   => (int)$r['tank_id'],
            'kind'      => $r['kind'],
            'at'        => akv_iso($r['at']),
            'user_name' => $r['public_name'] ?? '?',
        ];
    }
    if (count($events) >= 100) {
        $max = end($events)['id'];
    } else {
        $st = $db->prepare('SELECT COALESCE(MAX(e.id), 0) FROM shared_tank_events e JOIN shared_tank_members m ON m.tank_id = e.tank_id AND m.user_id = ?');
        $st->execute([$userId]);
        $max = max($after, (int)$st->fetchColumn());
    }
    return ['events' => $events, 'max_id' => $max];
}

function akv_delete_account(PDO $db, array $u): void
{
    $st = $db->prepare('SELECT tank_id FROM shared_tank_members WHERE user_id = ?');
    $st->execute([$u['id']]);
    foreach ($st->fetchAll(PDO::FETCH_COLUMN) as $tid) {
        akv_tank_leave($db, (int)$tid, (int)$u['id']);
    }
    $db->prepare('UPDATE admins SET user_id = NULL WHERE user_id = ?')->execute([$u['id']]);
    $db->prepare('DELETE FROM users WHERE id = ?')->execute([$u['id']]);
}
