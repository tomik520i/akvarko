<?php
declare(strict_types=1);
require __DIR__ . '/_lib/bootstrap.php';
require __DIR__ . '/_lib/layout.php';

akv_page_start(t('Zásady ochrany soukromí a cookies', 'Privacy policy & cookies'), 'soukromi');
if (akv_lang() === 'en'): ?>
<h1>Privacy policy</h1>
<p class="muted">Effective from 12 December 2026 · Aquarko / Akvárko app (beta)</p>

<h2><?= fa('mobile-screen') ?>What stays only on your phone</h2>
<p>Your aquariums, fish, feeding times and feeding history are stored <b>on your phone</b>. They are sent to the server only if you turn on one of the two optional sharing switches below.</p>

<h2><?= fa('server') ?>What is stored on the server</h2>
<ul>
  <li><b>Anonymous account</b> – a random name (e.g. <i>CuriousNeon4821</i>), a sign-in key and your app language. No name or phone number; an e-mail only if you add one (see “Account with e-mail and password”).</li>
  <li><b>Technical data</b> – phone model, Android version and app version (helps fix bugs), time of last activity and the IP address at registration.</li>
  <li><b>Messages to the admin</b> – messages you send from the app or the web form, plus a name and e-mail if you fill them in on the form.</li>
  <li><b>Ideas forum</b> – ideas, comments and likes you post. Ideas and comments are public under your nickname.</li>
  <li><b>Community map (optional)</b> – your ratings of species (calm / aggressive) and of pairs (good / bad experience). They are only ever shown as anonymous totals.</li>
  <li><b>Shared aquariums (optional, off by default)</b> – if you turn on <i>Show my aquariums on the web</i> or <i>Contribute to the community map</i> in the app’s Settings, the composition of your aquariums is uploaded: name, volume, water type, species and counts, compatibility status and feeding statistics. On the web only you see them after signing in; the community map uses only anonymous counts, and numbers below 3 people are never shown. Turning both switches off deletes the uploaded aquariums from the server.</li>
  <li><b>Web sign-in</b> – when you sign in on the web with your app, we store a sign-in record (browser type such as “Chrome · Windows” and country) for up to 30 days.</li>
</ul>
<p>We use no ads, no third-party tracking tools and no hardware identifiers. We don’t sell or pass on your data.</p>

<h2 id="ucet"><?= fa('user-lock') ?>Account with e-mail and password</h2>
<p>An e-mail and password are <b>optional</b>. Without them you use an anonymous account. With them you can sign in on another phone or on the web, and – once the e-mail is confirmed – contribute to the community.</p>
<ul>
  <li><b>E-mail</b> is used only to sign in, to confirm the address and to reset a forgotten password. It is <b>never shown to other people</b>, we send <b>no newsletters</b> and don’t pass it on.</li>
  <li><b>Password</b> is stored only as a one-way hash – we can’t read it or send it to you.</li>
  <li><b>Sending</b> – e-mails currently come from <b>shop@opicebot.cz</b>, an address shared with the opicebot shop. If the project grows, it will get its own. Messages go through the mail server of our hosting provider.</li>
  <li><b>Confirmation and reset links</b> are valid for 24 hours and 1 hour; we keep only a hash of them.</li>
</ul>

<h2 id="public"><?= fa('users') ?>What is public</h2>
<p>Community contributions are public <b>under your nickname</b>: ideas and comments, notes and proposed corrections to species, species added to the community library (with the sources you give), and your ratings of the credibility of community species. The nickname is not your real name – choose one that doesn’t identify you. Ratings of pairs and temperament on the community map are only shown as anonymous totals.</p>

<h2><?= fa('globe') ?>Language by country</h2>
<p>To pick Czech or English automatically, the website looks up the <b>country</b> of your IP address in a local database (<a href="https://db-ip.com">IP Geolocation by DB-IP</a>). The lookup runs on our server; the IP address is not stored or sent anywhere for this. Czech and Slovak visitors get Czech, everyone else English. You can always switch with the CZ / EN buttons. The app chooses its language by your phone’s language and country (SIM / network) – also only on the phone.</p>

<h2 id="cookies"><?= fa('cookie-bite') ?>Cookies</h2>
<p>The website only uses <b>essential cookies</b> – no advertising, analytics or third-party cookies – so no consent is required. The bar at the bottom of the page is just information.</p>
<div class="card table-wrap">
  <table class="compat">
    <thead><tr><th>Cookie</th><th>Purpose</th><th>Duration</th></tr></thead>
    <tbody>
      <tr><td><code>akv_lang</code></td><td>Remembers the language you picked with CZ / EN.</td><td>1 year</td></tr>
      <tr><td><code>akv_ws</code></td><td>Keeps you signed in after signing in (with the app or with e-mail and password).</td><td>30 days from your last visit</td></tr>
      <tr><td><code>akv_wl</code></td><td>Links the sign-in code to this browser and protects the sign-in, sign-up and password forms against forgery.</td><td>until the browser is closed</td></tr>
      <tr><td><code>akv_web</code></td><td>Protects the contact form against spam and forgery.</td><td>until the browser is closed</td></tr>
    </tbody>
  </table>
  <p class="muted" style="margin-top:10px;font-size:14px">The browser’s local storage also remembers that you closed the cookie bar and your golden-fish score in the background game. That never leaves your browser.</p>
</div>

<h2><?= fa('bullseye') ?>What the data is for</h2>
<p>Only for running the app: replying to your messages, fixing bugs, the ideas forum, the community map and knowing how many people test the app.</p>

<h2><?= fa('trash-can') ?>How long we keep it and how to delete it</h2>
<p>As long as the account exists. You delete the account in the app under <b>Settings → Delete account</b> (or write to us via the <a href="/akvarko/feedback">form</a>). Deletion removes the e-mail, the password hash, your notes, ratings, ideas, messages, shared aquariums and web sign-ins. Species you added to the community library that were accepted into the library stay, without an author. Messages from the web form are deleted on request.</p>

<h2><?= fa('key') ?>App permissions</h2>
<ul>
  <li><b>Notifications</b> – feeding reminders, replies to messages and news about your ideas.</li>
  <li><b>Alarms & reminders</b> – so feeding reminders arrive on time.</li>
  <li><b>Run at startup</b> – so reminders are rescheduled after a restart.</li>
  <li><b>Internet</b> – talking to the server (account, messages, ideas, community map and library, update check).</li>
</ul>

<h2><?= fa('envelope') ?>Contact</h2>
<p>Operator: opicebot.cz · contact via the <a href="/akvarko/feedback">form</a>.</p>
<?php else: ?>
<h1>Zásady ochrany soukromí</h1>
<p class="muted">Platné od 12. 12. 2026 · testovací verze aplikace Akvárko (v zahraničí Aquarko)</p>

<h2><?= fa('mobile-screen') ?>Co zůstává jen v telefonu</h2>
<p>Tvoje akvária, ryby, časy krmení a historie krmení jsou uložené <b>v telefonu</b>. Na server se pošlou jen tehdy, když si zapneš jeden ze dvou dobrovolných přepínačů sdílení (viz níže).</p>

<h2><?= fa('server') ?>Co se ukládá na serveru</h2>
<ul>
  <li><b>Anonymní účet</b> – náhodné jméno (např. <i>ZvědaváNeonka4821</i>), přihlašovací klíč a jazyk appky. Žádné jméno ani telefonní číslo; e-mail jen pokud si ho sám(a) přidáš (viz „Účet s e-mailem a heslem“).</li>
  <li><b>Technické údaje</b> – model telefonu, verze Androidu a verze aplikace (pomáhá při řešení chyb), čas poslední aktivity a IP adresa při registraci.</li>
  <li><b>Zprávy adminovi</b> – text zpráv, které sám(a) pošleš z aplikace nebo z webového formuláře, a případně jméno a e-mail, pokud je ve formuláři vyplníš.</li>
  <li><b>Fórum nápadů</b> – nápady, komentáře a lajky. Nápady a komentáře jsou veřejné pod tvou přezdívkou.</li>
  <li><b>Komunitní mapa (dobrovolné)</b> – tvoje hodnocení druhů (klidný / agresivní) a dvojic (dobrá / špatná zkušenost). Ukazují se vždy jen jako anonymní součty.</li>
  <li><b>Sdílená akvária (dobrovolné, ve výchozím stavu vypnuté)</b> – když si v Nastavení appky zapneš <i>Zobrazovat akvária na webu</i> nebo <i>Přispívat do komunitní mapy</i>, nahraje se složení tvých akvárií: název, objem, typ vody, druhy a počty, stav kompatibility a statistiky krmení. Na webu je po přihlášení vidíš jen ty; komunitní mapa používá jen anonymní počty a počty pod 3 lidi neukazuje vůbec. Vypnutím obou přepínačů se nahraná akvária ze serveru smažou.</li>
  <li><b>Přihlášení na webu</b> – když se na webu přihlásíš appkou, uložíme záznam o přihlášení (typ prohlížeče, např. „Chrome · Windows“, a zemi) nejdéle na 30 dní.</li>
</ul>
<p>Nepoužíváme reklamy, sledovací nástroje třetích stran ani identifikátory hardwaru telefonu. Údaje neprodáváme ani nepředáváme dalším stranám.</p>

<h2 id="ucet"><?= fa('user-lock') ?>Účet s e-mailem a heslem</h2>
<p>E-mail a heslo jsou <b>dobrovolné</b>. Bez nich máš anonymní účet. S nimi se můžeš přihlásit na dalším telefonu nebo na webu a – po potvrzení e-mailu – přispívat do komunity.</p>
<ul>
  <li><b>E-mail</b> slouží jen k přihlášení, potvrzení adresy a obnově zapomenutého hesla. <b>Nikdy ho nevidí ostatní</b>, neposíláme <b>žádné newslettery</b> a nikomu ho nepředáváme.</li>
  <li><b>Heslo</b> ukládáme jen jako nevratný otisk (hash) – nemůžeme ho přečíst ani ti ho poslat.</li>
  <li><b>Odesílání</b> – e-maily zatím chodí z adresy <b>shop@opicebot.cz</b>, kterou sdílíme s opicebot shopem. Když projekt vyroste, dostane vlastní. Zprávy odesíláme přes poštovní server našeho hostingu.</li>
  <li><b>Odkazy</b> na potvrzení a obnovu hesla platí 24 hodin, resp. 1 hodinu; ukládáme z nich jen otisk.</li>
</ul>

<h2 id="public"><?= fa('users') ?>Co je veřejné</h2>
<p>Příspěvky do komunity jsou veřejné <b>pod tvou přezdívkou</b>: nápady a komentáře, poznámky a návrhy oprav u druhů, druhy přidané do komunitní knihovny (se zdroji, které uvedeš) a tvoje hodnocení věrohodnosti komunitních druhů. Přezdívka není tvé skutečné jméno – vol takovou, podle které tě nikdo nepozná. Hodnocení dvojic a povahy v komunitní mapě se ukazují jen jako anonymní součty.</p>

<h2><?= fa('globe') ?>Jazyk podle země</h2>
<p>Aby web sám zvolil češtinu nebo angličtinu, zjistí podle IP adresy <b>zemi</b> v lokální databázi (<a href="https://db-ip.com">IP Geolocation by DB-IP</a>). Vyhledání probíhá na našem serveru; IP adresa se kvůli tomu nikam neukládá ani neposílá. Návštěvníci z Česka a Slovenska dostanou češtinu, ostatní angličtinu. Jazyk můžeš kdykoli přepnout tlačítky CZ / EN. Appka volí jazyk podle jazyka a země telefonu (SIM / síť) – také jen v telefonu.</p>

<h2 id="cookies"><?= fa('cookie-bite') ?>Cookies</h2>
<p>Web používá <b>jen nezbytné cookies</b> – žádné reklamní, analytické ani cookies třetích stran – a proto nepotřebuje souhlas. Lišta dole na stránce je jen informační.</p>
<div class="card table-wrap">
  <table class="compat">
    <thead><tr><th>Cookie</th><th>K čemu slouží</th><th>Platnost</th></tr></thead>
    <tbody>
      <tr><td><code>akv_lang</code></td><td>Pamatuje si jazyk, který jsi zvolil(a) tlačítkem CZ / EN.</td><td>1 rok</td></tr>
      <tr><td><code>akv_ws</code></td><td>Drží tě přihlášeného po přihlášení (přes appku nebo e-mailem a heslem).</td><td>30 dní od poslední návštěvy</td></tr>
      <tr><td><code>akv_wl</code></td><td>Spojí přihlašovací kód s tímhle prohlížečem a chrání formuláře přihlášení, registrace a hesla proti podvržení.</td><td>do zavření prohlížeče</td></tr>
      <tr><td><code>akv_web</code></td><td>Chrání formulář „Napiš nám“ proti spamu a podvržení.</td><td>do zavření prohlížeče</td></tr>
    </tbody>
  </table>
  <p class="muted" style="margin-top:10px;font-size:14px">Místní úložiště prohlížeče si navíc pamatuje, že jsi lištu o cookies zavřel(a), a skóre zlatých rybek ze hry v pozadí. Z prohlížeče se to nikam neposílá.</p>
</div>

<h2><?= fa('bullseye') ?>K čemu údaje slouží</h2>
<p>Jen k provozu aplikace: abychom ti mohli odpovědět na zprávu, opravit chyby, provozovat fórum nápadů a komunitní mapu a poznat, kolik lidí aplikaci testuje.</p>

<h2><?= fa('trash-can') ?>Jak dlouho je uchováváme a jak je smazat</h2>
<p>Dokud účet existuje. Účet smažeš v aplikaci v <b>Nastavení → Smazat účet</b> (nebo nám napiš přes <a href="/akvarko/feedback">formulář</a>). Smazáním zmizí e-mail, otisk hesla, tvoje poznámky, hodnocení, nápady, zprávy, sdílená akvária i přihlášení na webu. Druhy, které jsi přidal(a) do komunitní knihovny a které byly přijaty do knihovny, zůstanou – bez autora.
Zprávy z webového formuláře smažeme na požádání.</p>

<h2><?= fa('key') ?>Oprávnění aplikace</h2>
<ul>
  <li><b>Notifikace</b> – připomínky krmení, odpovědi na zprávy a novinky u tvých nápadů.</li>
  <li><b>Budíky a připomenutí</b> – aby připomínky krmení přišly včas.</li>
  <li><b>Spuštění po restartu</b> – aby se připomínky po restartu telefonu znovu naplánovaly.</li>
  <li><b>Internet</b> – komunikace se serverem (účet, zprávy, nápady, komunitní mapa a knihovna, kontrola nové verze).</li>
</ul>

<h2><?= fa('envelope') ?>Kontakt</h2>
<p>Provozovatel: opicebot.cz · kontakt přes <a href="/akvarko/feedback">formulář</a>.</p>
<?php endif;
akv_page_end();
