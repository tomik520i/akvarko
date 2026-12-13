<?php
declare(strict_types=1);
require __DIR__ . '/_lib/bootstrap.php';
require __DIR__ . '/_lib/layout.php';
require_once __DIR__ . '/_lib/species.php';

$species = akv_web_species();
$credits = json_decode((string)@file_get_contents(__DIR__ . '/media/species/credits.json'), true) ?: [];
$webUser = akv_web_user();
$csrf = akv_web_csrf();
$flash = '';

// přidání poznámky k druhu (PRG: po uložení přesměrování zpět na druh)
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $sid = (string)($_POST['species'] ?? '');
    $code = 'err';
    if (!akv_web_csrf_ok()) {
        $code = 'csrf';
    } elseif (!akv_species_can_write($webUser)) {
        $code = 'verify';
    } elseif (!akv_valid_species_web($sid)) {
        $code = 'err';
    } else {
        $body = akv_species_text((string)($_POST['body'] ?? ''));
        if (akv_species_note_problem($body) !== null) {
            $code = 'invalid';
        } elseif (!akv_rate_ok('species_note', 'u' . $webUser['id'], 20, 86400)) {
            $code = 'rate';
        } else {
            akv_species_add_note(akv_db(), (int)$webUser['id'], $sid, $body, akv_species_post_lang($_POST['lang'] ?? null));
            $code = 'ok';
        }
    }
    header('Location: ' . (strtok((string)($_SERVER['REQUEST_URI'] ?? '/akvarko/druhy'), '?') ?: '/akvarko/druhy') . '?n=' . $code . ($sid !== '' ? '#' . rawurlencode($sid) : ''), true, 303);
    exit;
}
$flashCode = (string)($_GET['n'] ?? '');
$flashMsg = [
    'ok'      => [true, t('Poznámka je uložená, díky!', 'Note saved, thanks!')],
    'csrf'    => [false, t('Formulář vypršel, zkus to prosím znovu.', 'The form expired, please try again.')],
    'verify'  => [false, t('Poznámky smí psát jen přihlášený účet s ověřeným e-mailem.', 'Only a signed-in account with a verified e-mail can write notes.')],
    'invalid' => [false, t('Poznámka musí mít ' . AKV_SPECIES_NOTE_MIN . ' až ' . AKV_SPECIES_NOTE_MAX . ' znaků.', 'A note must have ' . AKV_SPECIES_NOTE_MIN . ' to ' . AKV_SPECIES_NOTE_MAX . ' characters.')],
    'rate'    => [false, t('Dnes jsi napsal(a) hodně poznámek, zkus to zítra.', 'You have written a lot of notes today, try again tomorrow.')],
    'err'     => [false, t('Poznámku se nepodařilo uložit.', 'The note could not be saved.')],
][$flashCode] ?? null;

function akv_valid_species_web(string $id): bool
{
    return akv_species_find($id) !== null;
}

/** Hvězdičky věrohodnosti (solid ikony, nevyplněné jsou ztlumené). */
function akv_stars(?float $rating): string
{
    $n = $rating === null ? 0 : (int)round($rating);
    $o = '';
    for ($i = 1; $i <= 5; $i++) {
        $o .= '<span class="' . ($i <= $n ? 'on' : 'off') . '">' . fa('star') . '</span>';
    }
    return '<span class="stars" aria-hidden="true">' . $o . '</span>';
}

/** malá písmena bez diakritiky – pro vyhledávání */
function akv_fold(string $s): string
{
    $s = mb_strtolower($s, 'UTF-8');
    return strtr($s, ['á' => 'a', 'č' => 'c', 'ď' => 'd', 'é' => 'e', 'ě' => 'e', 'í' => 'i', 'ň' => 'n', 'ó' => 'o',
        'ř' => 'r', 'š' => 's', 'ť' => 't', 'ú' => 'u', 'ů' => 'u', 'ý' => 'y', 'ž' => 'z', 'ä' => 'a', 'ö' => 'o', 'ü' => 'u']);
}

$groups = [];
foreach ($species as $s) {
    $groups[$s['group']][] = $s;
}
$en = akv_lang() === 'en';
$communityCount = count(array_filter($species, fn($s) => !empty($s['community'])));
akv_page_start(t('Databáze ryb', 'Species database'), 'druhy', false, ['askai.js', 'druhy.js']);
?>
<style>
.sp .ph { display: flex; align-items: center; justify-content: center; width: 100%; aspect-ratio: 4 / 3; border-radius: 20px; background: #ffffff14; color: var(--muted); font-size: 46px; }
.badge-c { display: inline-flex; align-items: center; gap: 6px; padding: 2px 10px; border-radius: 999px; font-size: 12px; background: #8fffdc22; border: 1px solid #8fffdc55; color: #c9fbe9; margin-top: 4px; font-style: normal; }
.stars { display: inline-flex; gap: 2px; font-size: 13px; }
.stars .on { color: #ffd36b; }
.stars .off { color: #ffffff40; }
.rating-line { display: flex; align-items: center; gap: 8px; margin: 4px 0 0; font-size: 13px; color: #cfe4ea; }
.sheet .ph-big { display: none; align-items: center; justify-content: center; aspect-ratio: 4 / 3; border-radius: 30px 30px 0 0; background: #ffffff14; color: var(--muted); font-size: 72px; }
.sheet .sources { white-space: pre-wrap; font-size: 14px; border-left: 3px solid #8fffdc55; padding: 4px 0 4px 12px; margin: 10px 0; }
.sheet .notes h3 { margin: 18px 0 6px; font-size: 17px; }
.sheet .note { background: #ffffff10; border-radius: 14px; padding: 10px 14px; margin: 8px 0; }
.sheet .note small { color: var(--muted); display: block; margin-bottom: 2px; }
.sheet .note p { margin: 0; white-space: pre-wrap; word-break: break-word; }
.sheet .seg { display: inline-flex; gap: 6px; margin: 4px 0 8px; flex-wrap: wrap; }
.sheet .seg button[aria-pressed=true] { background: #8fffdc33; border-color: #8fffdc88; }
.sheet .note-form textarea { min-height: 90px; width: 100%; box-sizing: border-box; }
.sheet .note-form .row { display: flex; gap: 10px; align-items: center; margin-top: 8px; flex-wrap: wrap; }
</style>
<h1><?= t('Databáze ryb', 'Species database') ?></h1>
<?php if ($flashMsg): ?><div class="flash <?= $flashMsg[0] ? 'ok' : 'err' ?>" role="status"><?= h($flashMsg[1]) ?></div><?php endif; ?>
<p class="lead"><?= t(
    count($species) . ' druhů ryb, krevetek, šneků a axolotl' . ($communityCount ? ' (z toho ' . $communityCount . ' od komunity)' : '') . '. Ťukni na druh a uvidíš parametry a na co si dát pozor.',
    count($species) . ' species of fish, shrimp, snails and the axolotl' . ($communityCount ? ' (' . $communityCount . ' from the community)' : '') . '. Tap a species to see its parameters and what to watch out for.'
) ?></p>

<div class="search">
  <input type="search" id="q" placeholder="<?= h(t('Hledat: neonka, gupka, Betta, axolotl…', 'Search: neon, guppy, Betta, axolotl…')) ?>" autocomplete="off" aria-label="<?= h(t('Hledat druh', 'Search species')) ?>">
</div>
<div class="tabs-row small sp-water" role="group" aria-label="<?= h(t('Typ vody', 'Water type')) ?>">
  <button type="button" class="chip on" data-wf="all" aria-pressed="true"><?= t('Vše', 'All') ?></button>
  <button type="button" class="chip" data-wf="fresh" aria-pressed="false"><?= fa('droplet') ?> <?= t('Sladkovodní', 'Freshwater') ?></button>
  <button type="button" class="chip" data-wf="marine" aria-pressed="false"><?= fa('water') ?> <?= t('Mořské', 'Marine') ?></button>
</div>
<p id="empty" class="muted" hidden><?= t(
    'Nic nenalezeno. Zkus jiný název – český, latinský nebo lidový.',
    'Nothing found. Try another name – English, Czech or Latin.'
) ?></p>

<div class="species" id="list">
<?php foreach ($groups as $g => $list): ?>
  <h2 class="group-title" data-group><?= h(akv_group_name($g)) ?></h2>
  <?php foreach ($list as $s):
      $q = akv_fold($s['cz'] . ' ' . ($s['en'] ?? '') . ' ' . $s['latin'] . ' ' . implode(' ', $s['aka'] ?? []) . ' ' . $s['group'] . ' ' . akv_group_name($s['group'])); ?>
    <button class="card sp" type="button" data-id="<?= h($s['id']) ?>" data-water="<?= ($s['water'] ?? 'fresh') === 'marine' ? 'marine' : 'fresh' ?>" data-q="<?= h($q) ?>">
      <?php if (!empty($s['community'])): ?>
        <span class="ph"><?= fa('fish') ?></span>
      <?php else: ?>
        <img src="/akvarko/media/species/<?= h($s['id']) ?>.webp" alt="" width="480" height="360" loading="lazy">
      <?php endif; ?>
      <span class="t">
        <b><?= h(akv_species_name($s)) ?></b>
        <i><?= h($s['latin']) ?></i>
        <?php if (($s['water'] ?? 'fresh') === 'marine'): ?><span class="badge-c badge-sea"><?= fa('water') ?> <?= t('mořský', 'marine') ?></span><?php endif; ?>
        <?php if (!empty($s['community'])): ?>
          <span class="badge-c"><?= fa('users') ?> <?= ($s['status'] ?? '') === 'approved' ? t('Komunitní · schváleno', 'Community · approved') : t('Komunitní', 'Community') ?></span>
          <span class="rating-line"><?= akv_stars($s['rating'] ?? null) ?> <?= ($s['ratings'] ?? 0) > 0 ? akv_num((float)$s['rating']) . ' (' . (int)$s['ratings'] . ')' : t('zatím bez hodnocení', 'not rated yet') ?></span>
        <?php endif; ?>
        <small><?= akv_num($s['tMin']) ?>–<?= akv_num($s['tMax']) ?> °C · <?= akv_num($s['size']) ?> cm · <?= t('od', 'from') ?> <?= (int)$s['vol'] ?> l<?= $s['school'] > 0 ? ' · ' . t('hejno', 'group') . ' ' . (int)$s['school'] . '+' : '' ?></small>
      </span>
    </button>
  <?php endforeach; ?>
<?php endforeach; ?>
</div>

<p class="muted" style="font-size:14px;margin-top:26px"><?= t(
    'Údaje jsou orientační – vychází z běžných chovatelských doporučení. Fotky pochází z Wikimedia Commons pod svobodnými licencemi; autor a licence jsou uvedeny u každé fotky. Jak se druhy snáší v praxi, ukazuje <a href="/akvarko/mapa">komunitní mapa</a>.',
    'The data is indicative – based on common fishkeeping recommendations. Photos come from Wikimedia Commons under free licences; author and licence are shown with each photo. How species get along in practice is shown on the <a href="/akvarko/mapa">community map</a>.'
) ?></p>

<dialog class="sheet" id="sheet" aria-labelledby="sheet-title">
  <button class="btn secondary close" type="button" data-close aria-label="<?= h(t('Zavřít', 'Close')) ?>"><?= fa('xmark') ?></button>
  <img id="sheet-img" alt="" width="480" height="360">
  <div class="ph-big" id="sheet-ph"><?= fa('fish') ?></div>
  <div class="body">
    <h2 id="sheet-title" style="margin:0"></h2>
    <p id="sheet-latin" class="muted" style="font-style:italic;margin:2px 0 0"></p>
    <p id="sheet-aka" class="muted" style="font-size:14px;margin:2px 0 0"></p>
    <p id="sheet-badge" hidden></p>
    <div class="kv" id="sheet-kv"></div>
    <ul class="flags" id="sheet-flags"></ul>
    <p id="sheet-diet"></p>
    <p id="sheet-note" class="muted"></p>
    <div id="sheet-src" hidden>
      <b><?= fa('book-open') ?> <?= t('Odkud údaje jsou', 'Where the data comes from') ?></b>
      <div class="sources" id="sheet-sources"></div>
      <p class="muted" style="font-size:13px"><?= t('Věrohodnost údajů hodnotí komunita v appce.', 'The credibility of the data is rated by the community in the app.') ?></p>
    </div>
    <p><a id="sheet-map" class="btn small secondary" href="/akvarko/mapa"><?= fa('diagram-project') ?> <?= t('Se kým se snáší – mapa', 'Who it gets along with – map') ?></a></p>
    <p class="sheet-try"><a id="sheet-try" class="btn small secondary" href="/akvarko/playground"><?= fa('flask') ?> <?= t('Vyzkoušet v zkušebním akvárku', 'Try in the playground') ?></a> <a id="sheet-own" class="btn small secondary" href="/akvarko/playground"><?= fa('pen-to-square') ?> <?= t('Udělat si vlastní verzi', 'Make my own version') ?></a></p>
    <p><button type="button" class="btn small secondary" id="sheet-ai"><?= fa('wand-magic-sparkles') ?> <?= t('Zeptat se AI', 'Ask an AI') ?></button></p>
    <p class="credit" id="sheet-credit"></p>
    <div class="notes">
      <h3><?= fa('comments') ?> <?= t('Poznámky chovatelů', 'Keepers’ notes') ?></h3>
      <div class="seg" role="group" aria-label="<?= h(t('Jazyk poznámek', 'Notes language')) ?>">
        <button type="button" class="btn small secondary" data-langs="cs"><?= t('česky', 'Czech') ?></button>
        <button type="button" class="btn small secondary" data-langs="en"><?= t('anglicky', 'English') ?></button>
        <button type="button" class="btn small secondary" data-langs="cs,en"><?= t('obojí', 'both') ?></button>
      </div>
<?php if ($flashMsg): ?>      <div class="flash <?= $flashMsg[0] ? 'ok' : 'err' ?>" role="status"><?= h($flashMsg[1]) ?></div>
<?php endif; ?>
      <div id="notes-list"></div>
      <p id="notes-empty" class="muted" hidden><?= t('Zatím žádné poznámky v tomhle jazyce.', 'No notes in this language yet.') ?></p>
<?php if (akv_species_can_write($webUser)): ?>
      <form class="note-form" method="post" action="<?= h(strtok((string)($_SERVER['REQUEST_URI'] ?? '/akvarko/druhy'), '?') ?: '/akvarko/druhy') ?>">
        <input type="hidden" name="csrf" value="<?= h($csrf) ?>">
        <input type="hidden" name="species" id="note-species" value="">
        <label for="note-body"><b><?= t('Přidat poznámku', 'Add a note') ?></b> <span class="muted">(<?= t('veřejná, ' . AKV_SPECIES_NOTE_MIN . '–' . AKV_SPECIES_NOTE_MAX . ' znaků', 'public, ' . AKV_SPECIES_NOTE_MIN . '–' . AKV_SPECIES_NOTE_MAX . ' characters') ?>)</span></label>
        <textarea id="note-body" name="body" required minlength="<?= AKV_SPECIES_NOTE_MIN ?>" maxlength="<?= AKV_SPECIES_NOTE_MAX ?>"></textarea>
        <div class="row">
          <select name="lang" aria-label="<?= h(t('Jazyk poznámky', 'Note language')) ?>">
            <option value="cs"<?= akv_lang() === 'cs' ? ' selected' : '' ?>>Česky</option>
            <option value="en"<?= akv_lang() === 'en' ? ' selected' : '' ?>>English</option>
          </select>
          <button class="btn small" type="submit"><?= fa('paper-plane') ?> <?= t('Odeslat', 'Send') ?></button>
        </div>
      </form>
<?php elseif ($webUser): ?>
      <p class="muted"><?= t('Poznámky smí psát jen účet s ověřeným e-mailem – potvrď ho v <a href="/akvarko/ucet">účtu</a>.', 'Only accounts with a verified e-mail can write notes – confirm it in your <a href="/akvarko/ucet">account</a>.') ?></p>
<?php else: ?>
      <p class="muted"><?= t('Poznámku může napsat přihlášený uživatel s ověřeným e-mailem – <a href="/akvarko/ucet">přihlásit se</a>.', 'A signed-in user with a verified e-mail can write a note – <a href="/akvarko/ucet">sign in</a>.') ?></p>
<?php endif; ?>
    </div>
  </div>
</dialog>

<script type="application/json" id="species-data"><?= json_encode([
    'species' => $species,
    'credits' => $credits,
    'lang' => akv_lang(),
    'verified' => akv_species_can_write($webUser),
    'groups' => array_combine(array_keys($groups), array_map('akv_group_name', array_keys($groups))),
], JSON_UNESCAPED_UNICODE | JSON_HEX_TAG | JSON_HEX_AMP) ?></script>
<?php
akv_page_end();
