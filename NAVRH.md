# Akvárko – návrh aplikace (v0.1)

> Pracovní název **Akvárko** → web `opicebot.cz/akvarko`. Název jde kdykoliv změnit
> (další nápady: *Ploutvička*, *Rybárium*, *AkvaZrcadlo*).
> Tento dokument je jen „na papíře“: co appka umí, jak to bude postavené a v jakém pořadí to uděláme.

---

## 0. Shrnutí v jedné větě

Appka, ve které si vytvoříš **digitální zrcadlo svého akvária**, ona ti **hlídá krmení a údržbu notifikacemi s tlačítky**,
**kontroluje, jestli se ryby k sobě hodí**, a napojuje tě na **komunitní databázi ryb** (fotky, hvězdičky, diskuze, námitky),
kterou spravuješ přes **webový admin** na vlastním serveru.

---

## 1. Moje akvária („zrcadlo“)

### 1.1 Akvárium
- Název, fotka, objem (litry) – nebo rozměry a appka objem dopočítá.
- Typ: sladkovodní / studenovodní / brakické (mořské zatím ne – úplně jiný svět).
- Nastavená teplota, volitelně pH, GH/KH, typ filtru, osvětlení, rostliny ano/ne.
- Více akvárií na jednom účtu (obývák, dětský pokoj, odchovna…).

### 1.2 Osádka
- Přidání druhu z databáze (vyhledávání podle českého i latinského názvu, překlepy nevadí).
- U každého druhu: **počet kusů**, volitelně pohlaví (♂/♀/neurčeno), velikost (mladé/dospělé), datum přidání.
- Krevetky, šneci a rostliny jako samostatné kategorie (taky ovlivňují kompatibilitu – spousta ryb krevetky sežere).
- **Historie osádky**: přibyly / uhynuly / narodily se / dány pryč → časová osa akvária.

### 1.3 Deník akvária
- Záznamy s fotkou a poznámkou („přidal jsem kořen“, „objevil se kaprolegnie“…).
- **Měření vody**: teplota, pH, NO₂, NO₃, NH₃/NH₄, GH, KH → grafy v čase, upozornění při mimo rozsah.
- Výměny vody (kolik %, kdy) a čištění filtru.

### 1.4 Sdílení akvária s rodinou ⭐ (nápad navíc)
- Akvárium může mít víc „správců“ (pozvánka přes QR kód / odkaz).
- **Když jeden zmáčkne „Nakrmeno“, ostatním notifikace zmizí** → nikdo nekrmí dvakrát. Tohle řeší nejčastější problém
  v rodinách (překrmování) a je to dobrý důvod mít účet a cloud.

---

## 2. Krmení a notifikace (jádro appky)

### 2.1 Režimy
| Režim | Jak funguje |
|---|---|
| **Manuální** | Uživatel si nastaví časy sám (výchozí **11:00**), dny v týdnu, případně „půst“ jeden den v týdnu. |
| **Automatický** | Appka navrhne plán podle osádky (např. dospělé ryby 1–2× denně, mladé/potěr 3–4×, většina doporučí 1 den půstu týdně). Uživatel návrh potvrdí nebo upraví. |
| **Učící se** (později) | Appka sleduje, kdy reálně mačkáš „Nakrmeno“. Když 5× po sobě krmíš ve 12:40 místo 11:00, nabídne: *„Posunout krmení na 12:40?“* – to je to „automaticky naměřit“. |

### 2.2 Notifikace s tlačítky
- Vyskočí nahoře (heads-up) – kanál s vysokou důležitostí.
- Text např.: **„🐟 Obývák: čas krmení (neonky, pancéřníčci…)“**
- Tlačítka:
  - **✅ Nakrmeno** → zapíše krmení do historie, notifikace zmizí (i u ostatních členů rodiny).
  - **⏰ Odložit** → znovu za X (výchozí 2 h, nastavitelné: 15 min / 30 min / 1 h / 2 h / vlastní).
- **Smazání bez interakce (swipe)** → appka to pozná a připomene znovu za 1 h (nastavitelné).
- Pojistky, aby to neotravovalo:
  - max. počet opakování (např. 3×), pak to appka vzdá a zapíše „vynecháno“,
  - když se to odkládáním dostane až k dalšímu krmení, starou připomínku zahodí (žádné dvojité krmení),
  - „tichý režim“ v noci (např. 22:00–7:00 se nic neposílá).

### 2.3 Další připomínky (stejný systém, jiné typy)
- Výměna vody (např. každých 7 dní, 25 %).
- Čištění filtru, výměna náplně, test vody.
- Léčba – kúra s dávkováním (např. 5 dní, každý den 1 dávka, pak výměna vody).
- Krmení na dovolené: **režim dovolené** – připomínky vypne a na konci ti připomene „zkontroluj akvárium“.

### 2.4 Widget na plochu (nápad navíc)
- „Obývák – nakrmeno před 3 h“ + tlačítko Nakrmeno přímo z plochy.

---

## 3. Kompatibilita („jsou ty ryby spolu cajk?“)

Každý druh v databázi má parametry:

- teplota min–max, pH min–max, tvrdost (GH) min–max,
- max. velikost dospělce (cm), minimální objem akvária,
- povaha: mírumilovná / polo-agresivní / agresivní / teritoriální,
- hejnová ryba ano/ne + minimální počet v hejnu,
- vrstva vody: hladina / střed / dno,
- „okusuje ploutve“ ano/ne, „má dlouhé ploutve“ ano/ne,
- dravost: požírá ryby menší než X % své délky, požírá krevetky ano/ne,
- vnitrodruhová agrese (např. 2 samci bojovnice = problém),
- typ vody (sladká / brakická / studenovodní).

### Pravidla (bez AI, čistá logika)
| Kontrola | Příklad výstupu |
|---|---|
| Překryv teplot | 🔴 *Závojnatka (18–22 °C) a terčovec (28–31 °C) nemají společnou teplotu.* |
| Překryv pH / GH | 🟡 *Společné pH jen 7,0–7,2 – úzké rozmezí.* |
| Dravec × kořist | 🔴 *Skalára dospělá sežere neonky.* |
| Okusovači ploutví | 🟡 *Parmička sumaterská okusuje ploutve – bojovnice/skalára ohrožena.* |
| Hejno | 🟡 *Neonky: máš 3 ks, doporučeno min. 8.* |
| Objem | 🔴 *Krunýřovec potřebuje min. 200 l, akvárium má 60 l.* |
| Vnitrodruhově | 🔴 *2 samci bojovnice v jednom akváriu.* |
| Krevetky | 🟡 *Gurama zakrslá může lovit mladé krevetky.* |
| Přerybnění | 🟡 *Odhad zatížení 130 % – zvaž větší akvárium nebo menší osádku.* |

- Výsledek: semafor 🟢/🟡/🔴 u akvária + seznam důvodů.
- Ukáže se i **ideální společná teplota** pro celou osádku → může se rovnou nastavit k akváriu.
- **„Co můžu přidat?“** – appka nabídne druhy, které s aktuální osádkou sedí (🟢). Tohle lidi milují.
- Upozornění při přidávání: „Opravdu přidat? S tvými rybami je to 🔴, protože…“

---

## 4. Databáze ryb

### 4.1 Oficiální (vestavěná) databáze – ~50 druhů
Je přímo v appce (funguje offline), aktualizuje se ze serveru. Návrh výběru (latinské názvy jsou klíč, české názvy se ještě doladí):

| Skupina | Druhy |
|---|---|
| Živorodky | *Poecilia reticulata* (guppy/paví očko), *P. wingei* (endler), *P. sphenops* (molly), *P. latipinna*, *Xiphophorus maculatus* (platy), *X. hellerii* (mečovka) |
| Tetry | *Paracheirodon innesi* (neonka), *P. axelrodi* (neonka červená), *Hyphessobrycon herbertaxelrodi*, *H. amandae*, *H. megalopterus*, *Hemigrammus erythrozonus*, *H. rhodostomus*, *Gymnocorymbus ternetzi*, *Thayeria boehlkei*, *Nannostomus beckfordi* |
| Kaprovité | *Danio rerio* (danio pruhované), *Danio margaritatus*, *Puntigrus tetrazona* (parmička sumaterská), *Pethia padamya*, *Trigonostigma heteromorpha* (razbora), *Boraras brigittae*, *Tanichthys albonubes*, *Epalzeorhynchos bicolor*, *Crossocheilus oblongus* |
| Labyrintky | *Betta splendens* (bojovnice), *Trichogaster lalius*, *T. chuna*, *Trichopodus trichopterus*, *T. leerii*, *Macropodus opercularis*, *Trichopsis pumila* |
| Cichlidy | *Pterophyllum scalare* (skalára), *Symphysodon* sp. (terčovec), *Mikrogeophagus ramirezi*, *Apistogramma cacatuoides*, *Pelvicachromis pulcher*, *Labidochromis caeruleus*, *Maylandia zebra*, *Amatitlania nigrofasciata*, *Astronotus ocellatus* (oskar) |
| Sumci a dno | *Corydoras aeneus*, *C. paleatus*, *C. panda*, *Ancistrus* sp., *Otocinclus* sp., *Pangio kuhlii*, *Chromobotia macracanthus* |
| Ostatní | *Carassius auratus* (závojnatka/zlatá rybka), *Melanotaenia boesemani*, *M. praecox*, *Carinotetraodon travancoricus* |
| Bezobratlí | *Neocaridina davidi* (krevetka), *Caridina* sp., *Neritina* sp. (šnek), *Planorbella* sp. |

### 4.2 Veřejná (komunitní) databáze
Každý druh má kartu: názvy (CZ + latinsky + synonyma), parametry z bodu 3, popis, fotky, hodnocení, diskuze.

**Kdo co může:**
- Kdokoliv s účtem: navrhnout nový druh, nahrát fotku, hodnotit, diskutovat, podat námitku.
- Návrh nového druhu nejde rovnou ven → **fronta ke schválení** (admin/moderátor).
- Uživatelé s dobrou reputací (viz 4.6) mají méně přísnou kontrolu.

### 4.3 Ochrana proti duplicitám („ať nevznikne jedna ryba 80×“)
1. **Unikátní klíč = latinský název** (normalizovaný: malá písmena, bez mezer navíc, bez autora a roku).
2. **Seznam synonym** – *Betta splendens* = „bojovnice pestrá“ = „siamese fighting fish“ = „betta“. Všechna synonyma se prohledávají.
3. **Hledání podobných už při psaní** – fuzzy vyhledávání (překlepy, diakritika: „neonka“ = „neónka“ = „neon tetra“).
   Uživatel uvidí: *„Nemyslíš tohle? → Neonka obecná (Paracheirodon innesi)“* a musí se vědomě rozhodnout, že jde o jiný druh.
4. **Ověření latinského názvu přes veřejnou taxonomickou databázi GBIF** (zdarma, bez AI): server zkontroluje, že druh
   existuje, a vrátí platný název – i když uživatel napíše zastaralé synonymum. Tohle levně nahradí tu lokální AI.
5. **Formy a variety** (např. guppy „Endler“, „albino“, „závoj“) se neřeší jako nový druh, ale jako *varianta* pod druhem.
6. **Admin nástroj „Sloučit“** – když duplicita přece projde, admin ji jedním klikem sloučí (fotky, hodnocení a diskuze se přesunou).

### 4.4 Fotky
- **Jeden uživatel = max. 1 fotka u jednoho druhu** (může ji vyměnit).
- Výběr fotky přes systémový *Photo Picker* → appka nepotřebuje oprávnění ke galerii (Google to má rád).
- Server: zmenší, převede do WebP, **smaže EXIF (GPS poloha!)**, vytvoří náhled.
- Fotka se zobrazí až po schválení (nebo hned u důvěryhodných uživatelů).
- **Hlavní fotka druhu** = nejlépe hodnocená schválená fotka (admin ji může „připíchnout“ ručně).

### 4.5 Hvězdičky a řazení
- Hodnotí se **fotky** (1–5 ★) a **karty druhů** (kvalita informací).
- Řazení **ne podle prostého průměru** (1 hlas 5 ★ by porazil 200 hlasů po 4,8 ★), ale podle *Bayesovského průměru*
  (malý počet hlasů se „táhne“ k průměru celé databáze).
- Výsledky vyhledávání = **shoda s dotazem** × **kvalita karty** × **popularita** (kolik lidí druh má v akváriu).
- Proti podvádění: 1 hlas na účet, nové účty mají menší váhu, limit hlasů za den.

### 4.6 Mini fórum, námitky a reputace
Pod každým druhem jsou dva typy vláken:

- **💬 Diskuze** – volné povídání, zkušenosti, dotazy („Dají se chovat s krevetkami?“).
- **⚠️ Námitka** – vázaná na **konkrétní údaj** karty: *„Teplota 20–26 °C je špatně, správně 22–28 °C, zdroj: …“*
  - Ostatní hlasují 👍/👎.
  - Admin/moderátor námitku **přijme** (údaj se jedním klikem opraví a uloží do historie změn) nebo **zamítne** s odůvodněním.
  - Autor dostane notifikaci o výsledku.
- Každá karta má **historii změn** (kdo, kdy, co změnil, na základě které námitky) – jako mini Wikipedie.

**Reputace:** body za přijatý druh, přijatou námitku, dobře hodnocenou fotku; minus za zamítnutý spam.
Úrovně např. *Nováček → Akvarista → Znalec → Moderátor*. Vyšší úroveň = méně kontroly, větší váha hlasu.

**Bezpečnost obsahu (povinné pro Google Play):** tlačítko „Nahlásit“ u každé fotky/příspěvku, blokování uživatelů,
pravidla komunity, která uživatel odsouhlasí před prvním příspěvkem.

### 4.7 AI – doporučení
Na start **bez AI** – GBIF ověření + pravidla + lidská moderace pokryjí většinu. Později volitelně:
AI jen **připraví podklad pro admina** („tento druh existuje, parametry se shodují se zdroji X, Y – doporučuji schválit“),
ale nikdy nic nezveřejní sama. Lokální AI bys musel udržovat; levnější je pak jednorázové volání API jen při novém návrhu.

---

## 5. Účty a cloud

- **Při prvním spuštění** appka vytvoří anonymní účet: náhodný identifikátor instalace + tajný klíč → server vrátí
  přihlašovací token a **náhodné jméno** (např. *ZvědaváNeonka4821*).
  - ⚠️ *Neidentifikujeme podle hardwaru telefonu* (IMEI, sériové číslo…) – Google Play to zakazuje. Identita je vázaná na instalaci.
- Uživatel si později může nastavit: **přezdívku, avatar, e-mail, heslo**, případně přihlášení přes Google.
- **Cloud:** akvária, osádky, deník, historie krmení se synchronizují → nový telefon = přihlásím se a mám vše.
- Appka funguje **offline-first** (vše se ukládá v telefonu, server je „záloha + komunita“). Bez internetu krmení funguje dál.
- Po pár dnech používání appka nenásilně připomene: *„Zabezpeč si účet heslem, jinak o data přijdeš při přeinstalaci.“*
- **Smazání účtu** v appce i na webu (povinné pro Google Play) + export dat (JSON).

---

## 6. Notifikace – přehled

| Typ | Odkud | Příklad |
|---|---|---|
| Krmení | lokálně v telefonu | „Čas krmení – Obývák“ [Nakrmeno] [Odložit] |
| Údržba | lokálně | „Výměna vody – 25 %“ [Hotovo] [Odložit] |
| Léčba | lokálně | „Den 3/5 – dávka léku“ |
| Měření mimo rozsah | lokálně | „NO₂ 0,5 mg/l – nebezpečné!“ |
| Rodina | push ze serveru | „Petr nakrmil Obývák“ (a tobě zmizí připomínka) |
| Komunita | push ze serveru | odpověď v diskuzi, námitka přijata, fotka schválena, nové hodnocení |
| Systém | push | nová verze, oznámení od admina |

- Každý typ = vlastní **kanál notifikací** → uživatel si v Androidu vypne třeba jen komunitu.
- V appce: nastavení tichých hodin, délky odložení, počtu opakování.
- Push ze serveru přes **Firebase Cloud Messaging** (zdarma; jiná rozumná cesta na Androidu není).

---

## 6b. Distribuce na start: volně stažitelné APK (bez Google Play) ✅ rozhodnuto

- Appka se zatím **nevydává** – na webu `opicebot.cz/akvarko` bude ke stažení soubor `akvarko.apk`.
- Na webu bude **návod k instalaci** krok za krokem: stáhnout → povolit instalaci z neznámých zdrojů →
  potvrdit varování Play Protect → otevřít → povolit notifikace → vypnout optimalizaci baterie.
- Appka sama kontroluje **novou verzi** (`version.json` na serveru) a nabídne stažení aktualizace.
- Google Play (kapitola 9) řešíme až později.

## 6c. Kontakt admina a schránka zpráv ✅ rozhodnuto

- V appce sekce **Zprávy → „Napsat adminovi“** (typ: nápad / chyba / dotaz / jiné). Zpráva se uloží na server.
  Uživatel vidí svou konverzaci a dostane notifikaci, když admin odpoví.
- Totéž jde poslat i **z webu** (formulář Feedback) – s volitelným e-mailem pro odpověď.
- **Admin (ty)** se v appce přihlásí do admin režimu → uvidí **schránku všech konverzací**, může odpovídat,
  označit jako přečtené. Když někdo napíše, **telefon cinkne**.
- Notifikace o nových zprávách jde v nastavení **vypnout** – zprávy se dál ukládají do schránky.
- Schránka je i ve **webovém adminu** `opicebot.cz/akvarko/admin`.
- Na start appka kontroluje nové zprávy **každých ~15 minut** (a hned při otevření) – bez Firebase.
  Okamžité push notifikace (FCM) doplníme později.

---

## 6d. Vzhled „tekuté sklo“ a hravé pozadí ✅ hotovo (verze 0.1.0)
- **Appka:** knihovna Backdrop (Kyant0, Apache-2.0) – skleněné karty, tlačítka a plovoucí lišta lámou podmořské pozadí.
  Android 13+ plný lom světla, 12 rozmazání, 8–11 zjednodušené matné sklo.
- **Web:** liquid-glass-canvas 0.1.0 (MIT, stejně jako etf-landing) – WebGL čočky pod kartami.
- **Živé pozadí = minihra** (appka i web stejně): ťuknutí do vody rybky vyplaší, podržení nasype krmení
  (rybky připlavou, vyskočí ❤️), občas proplave **zlatá rybka** – chycená = ⭐ do sbírky.
  V appce plavou v pozadí ryby z mých akvárií; vypínač „Rybky v pozadí“ v Nastavení; počítadla ⭐ a 🍤.
- **Živé akvárium v detailu:** nádrž s rybami z osádky (vrstvy hladina/střed/dno), tlačítko Nakrmeno nasype krmení.
- Šetření baterie: animace jen když je appka/stránka vidět, překreslování ~30×/s, respektuje „omezit pohyb“.

## 7. Server a web (`opicebot.cz/akvarko`)

### 7.1 Architektura
```
 Telefon (Android appka)                     Server „175“ (Apache + databáze)
 ┌───────────────────────┐   HTTPS / JSON   ┌──────────────────────────────────┐
 │ Lokální DB (offline)  │ ───────────────► │ REST API  /akvarko/api/v1/...    │
 │ Plánovač notifikací   │ ◄─────────────── │ MariaDB/MySQL                    │
 │ Sync fronta           │      push (FCM)  │ Úložiště fotek (WebP)            │
 └───────────────────────┘                  │ Web: landing, stažení, feedback  │
                                            │ Admin: /akvarko/admin            │
                                            └──────────────────────────────────┘
```

### 7.2 Web (veřejná část)
- **Úvodní stránka** – co appka umí, screenshoty.
- **Stažení** – APK pro testery (před Google Play), později odkaz na Google Play.
- **Přihláška testera** – to se bude hodit: Google u nových osobních vývojářských účtů vyžaduje uzavřený test
  s **min. 12 testery po dobu 14 dní**, než povolí veřejné vydání.
- **Feedback / hlášení chyb** – formulář (+ i přímo z appky s automaticky přiloženou verzí appky a Androidu).
- **Changelog** – co je nového.
- **Veřejný prohlížeč databáze ryb** (pomáhá i SEO – lidi najdou web přes Google).
- **Zásady ochrany soukromí**, **podmínky**, **pravidla komunity**, **smazání účtu** (vše povinné pro Play).

### 7.3 Admin systém (`/akvarko/admin`)
- Přihlášení jménem + heslem + **2FA** (aplikace typu Google Authenticator).
- Role: **admin** (vše) / **moderátor** (fronty, ne nastavení a uživatelé).
- **Fronty ke schválení:** nové druhy, fotky, námitky, nahlášený obsah – s tlačítky Schválit / Zamítnout / Sloučit.
- **Editor druhů** – všechny parametry, synonyma, varianty, hlavní fotka, historie změn.
- **Uživatelé** – vyhledání, reputace, varování, ban (dočasný/trvalý).
- **Statistiky** – počet uživatelů, aktivní instalace, nejoblíbenější druhy, verze appky, nejčastější chyby.
- **Hromadná oznámení** (push všem / skupině).
- **Audit log** – kdo z adminů co udělal.

### 7.4 Technologie serveru (návrh)
- **Server .175** (Ubuntu, Apache, databáze) = API + web + admin. **Server .200** = HAProxy před ním.
- **Start: čisté PHP 8 bez frameworku** (žádný composer, jen nahrát soubory) – stačí na registraci, zprávy, verze a web.
  Až poroste komunitní databáze, zvážíme přechod na **Laravel + Filament** (hotový admin panel).
- **MariaDB/MySQL** – databáze, která na serveru už je.
- HTTPS přes Let's Encrypt, databáze **nesmí být vystavená do internetu**, limity požadavků (rate-limit) proti spamu.
- Zálohy databáze + fotek (denně).

### 7.5 Datový model (zjednodušeně)
```
users            id, public_name, email?, password_hash?, reputation, role, created_at
devices          id, user_id, install_id, fcm_token, app_version
aquariums        id, owner_id, name, volume_l, water_type, temp_target, ...
aquarium_members aquarium_id, user_id, role                       (sdílení s rodinou)
stock            id, aquarium_id, species_id, count, sex, added_at, removed_at, reason
feed_schedule    id, aquarium_id, time, days_mask, mode
feed_log         id, aquarium_id, user_id, fed_at, action (fed/snoozed/skipped)
measurements     id, aquarium_id, type, value, measured_at
species          id, latin_name (UNIQUE), status, temp_min, temp_max, ph_min, ph_max,
                 size_cm, min_volume_l, temperament, school_min, layer, fin_nipper, ...
species_names    species_id, name, lang, is_primary                 (synonyma)
species_photos   id, species_id, user_id (UNIQUE se species_id), status, rating_avg, ...
ratings          user_id, target_type, target_id, stars
threads          id, species_id, type (discussion/objection), field?, proposed_value?, status
posts            id, thread_id, user_id, text, created_at
species_history  id, species_id, field, old, new, changed_by, thread_id?
reports          id, target_type, target_id, reporter_id, reason, status
```

---

## 8. Android appka – technologie

- **Kotlin + Jetpack Compose** (nativní Android). Proč ne Flutter/React Native: appka stojí hlavně na notifikacích,
  alarmech a widgetu – to je nativně nejspolehlivější, a iPhone zatím neřešíme.
- **Room** (lokální databáze), **WorkManager** (synchronizace), **AlarmManager** (časy krmení),
  **Retrofit** (API), **Coil** (obrázky), **Glance** (widget).
- Material 3, světlý/tmavý režim, čeština (příprava na angličtinu).
- Ladění přímo na tvém telefonu přes USB (ADB) – to už máš připravené.

### Technické poznámky k notifikacím
- Android 13+ vyžaduje povolení **zobrazovat notifikace** – appka si o něj řekne při prvním nastavení krmení.
- **Přesné alarmy** (na minutu přesně) Google povoluje automaticky jen budíkům a kalendářům. Krmení proto poběží jako
  „téměř přesné“ (okno pár minut – pro ryby úplně v pohodě); kdo chce na minutu, může v nastavení povolit přesné alarmy.
- Swipe notifikace se zachytí (tzv. *delete intent*) → naplánuje se připomenutí za 1 h.
- Po restartu telefonu se alarmy znovu naplánují.
- Některé značky (Xiaomi, Huawei, Samsung…) agresivně zabíjí appky na pozadí → appka uživatele navede, jak ji vyjmout
  z optimalizace baterie.

---

## 9. Google Play – co musíme dodržet (až na to dojde)

- **Cílová verze Androidu** podle aktuálního požadavku Google (v roce 2026 Android 15/16 – ověříme před vydáním).
- **Formát AAB**, podepisování přes Play App Signing.
- **Zásady ochrany soukromí** (URL na webu) + vyplněný formulář **Data safety** (co sbíráme a proč).
- **Smazání účtu** v appce i přes web.
- **Obsah od uživatelů (UGC):** pravidla komunity, nahlašování, blokování, moderace – viz 4.6.
- **Žádné hardwarové identifikátory**, minimum oprávnění (Photo Picker místo přístupu ke galerii).
- **Hodnocení obsahu** (IARC dotazník), cílová skupina (ne primárně děti – jinak přísnější pravidla).
- **Uzavřený test: 12 testerů × 14 dní** u nového osobního účtu vývojáře (registrace 25 USD jednorázově).
- Pozor na budoucnost: Google zavádí **ověřování vývojářů i pro appky instalované mimo Play (APK z webu)** –
  postupně podle zemí od 2026/2027. S registrovaným Play účtem to ale vyřešíme zároveň.

---

## 10. Nápady navíc (bod 5)

- 🧮 **Kalkulačky:** objem akvária, množství substrátu, dávkování hnojiv/léků, míchání teploty vody při výměně.
- 🛒 **Nákupní seznam** – „dochází krmivo“ (appka odhadne podle počtu krmení), filtrační náplň, testy.
- 📈 **Statistiky:** jak pravidelně krmíš, kolik ryb přežívá, graf parametrů vody, „streak“ pravidelné údržby.
- 🐣 **Odchov:** sledování potěru, dny od výtěru, jiný režim krmení.
- 🔁 **Záloha/export** akvária do souboru, sdílení akvária přes QR („podívej, co mám doma“).
- 🧑‍🤝‍🧑 **Veřejný profil akvária** (volitelně) – ostatní ho můžou hodnotit, inspirace.
- 🌡️ **Chytrý teploměr / IoT** (daleká budoucnost) – ESP32 s čidlem posílá teplotu na server → alarm při přehřátí.
- 🔔 **Upozornění na sezónu:** „Přichází léto – hlídej teplotu“, „Topení v zimě – zkontroluj topítko“.
- 🌍 **Angličtina** → víc uživatelů, víc obsahu v databázi.

---

## 11. Postup (fáze)

| Fáze | Obsah | Výsledek |
|---|---|---|
| **1 – MVP offline** | Akvária, osádka, vestavěných ~50 druhů, krmení s notifikacemi (Nakrmeno/Odložit/swipe), základní kompatibilita | Funkční appka na tvém telefonu, bez serveru |
| **2 – Server a účty** | API na serveru 175, anonymní účty, cloud synchronizace, web (landing + stažení APK + feedback) | Testeři si můžou stáhnout appku z webu |
| **3 – Komunitní databáze** | Návrhy druhů, anti-duplicita + GBIF, fotky, hvězdičky, admin panel | Veřejná databáze se správou |
| **4 – Komunita a push** | Diskuze, námitky, reputace, nahlašování, push notifikace, sdílení akvária s rodinou | Plná komunitní verze |
| **5 – Google Play** | Splnění požadavků, privacy policy, Data safety, uzavřený test 12×14 dní, vydání | Appka na Google Play |
| **6 – Bonusy** | Deník, měření vody s grafy, widget, učící se krmení, kalkulačky… | Postupně podle chuti |

---

## 12. Otevřené otázky na tebe

1. **Server 175** – je to `192.168.x.175` v lokální síti? Míří na něj `opicebot.cz` z internetu? Jaký OS, verze PHP, MySQL nebo MariaDB, je tam HTTPS?
2. **Název appky** – líbí se *Akvárko*, nebo něco jiného?
3. **Jen sladkovodní** akvária, nebo časem i mořská?
4. **Jazyk** – jen čeština, nebo rovnou i angličtina?
5. **Telefon** – jaká značka a verze Androidu? (kvůli testování notifikací a optimalizaci baterie)
6. **Google Play účet** – máš už vývojářský účet, nebo se bude zakládat?
7. **Peníze** – zdarma bez reklam / dobrovolný příspěvek / reklamy? (ovlivňuje Data safety a pravidla)
