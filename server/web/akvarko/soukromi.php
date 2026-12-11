<?php
declare(strict_types=1);
require __DIR__ . '/_lib/bootstrap.php';
require __DIR__ . '/_lib/layout.php';

akv_page_start('Zásady ochrany soukromí', 'soukromi');
?>
<h1>Zásady ochrany soukromí</h1>
<p class="muted">Platné od 11. 12. 2026 · testovací verze aplikace Akvárko</p>

<h2>Co se ukládá jen v telefonu</h2>
<p>Tvoje akvária, ryby, časy krmení a historie krmení jsou uložené <b>jen v telefonu</b>. Na server se zatím neposílají.</p>

<h2>Co se ukládá na serveru</h2>
<ul>
  <li><b>Anonymní účet</b> – náhodné jméno (např. <i>ZvědaváNeonka4821</i>) a přihlašovací klíč. Žádné jméno, e-mail ani telefonní číslo.</li>
  <li><b>Technické údaje</b> – model telefonu, verze Androidu a verze aplikace (pomáhá při řešení chyb), čas poslední aktivity a IP adresa při registraci.</li>
  <li><b>Zprávy adminovi</b> – text zpráv, které sám(a) pošleš z aplikace nebo z webového formuláře, a případně jméno a e-mail, pokud je ve formuláři vyplníš.</li>
</ul>
<p>Nepoužíváme reklamy, sledovací nástroje třetích stran ani identifikátory hardwaru telefonu. Údaje neprodáváme ani nepředáváme dalším stranám.</p>

<h2>K čemu údaje slouží</h2>
<p>Jen k provozu aplikace: abychom ti mohli odpovědět na zprávu, opravit chyby a poznat, kolik lidí aplikaci testuje.</p>

<h2>Jak dlouho je uchováváme a jak je smazat</h2>
<p>Dokud účet existuje. Účet i všechny zprávy smažeš v aplikaci v <b>Nastavení → Smazat účet</b>.
Zprávy z webového formuláře smažeme na požádání – napiš nám přes <a href="/akvarko/feedback">formulář</a>.</p>

<h2>Oprávnění aplikace</h2>
<ul>
  <li><b>Notifikace</b> – připomínky krmení a odpovědi na zprávy.</li>
  <li><b>Budíky a připomenutí</b> – aby připomínky krmení přišly včas.</li>
  <li><b>Spuštění po restartu</b> – aby se připomínky po restartu telefonu znovu naplánovaly.</li>
  <li><b>Internet</b> – komunikace se serverem (zprávy, kontrola nové verze).</li>
</ul>

<h2>Kontakt</h2>
<p>Provozovatel: opicebot.cz · kontakt přes <a href="/akvarko/feedback">formulář</a>.</p>
<?php
akv_page_end();
