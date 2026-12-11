# 🐟 Akvárko

**Digitální zrcadlo tvého akvária.** Android appka, která pohlídá krmení, poradí, jestli se k sobě ryby hodí, a ukáže ti tvoje akvárium naživo – i s rybami, které v něm plavou. Zdarma, bez reklam a bez sledování.

🌐 **Web a stažení:** https://opicebot.cz/akvarko/ · 📥 [Stáhnout APK a návod k instalaci](https://opicebot.cz/akvarko/stazeni) · 📚 [Databáze ryb](https://opicebot.cz/akvarko/druhy)

❤️ **Líbí se ti projekt? [Podpoř ho tady](https://opicebot.cz/?public=prdelniopice&donation2=prdelniopice)** – pomůže to s provozem serveru a dalším vývojem.

<p>
  <img src="server/web/akvarko/assets/shots/home.webp" width="190" alt="Přehled akvárií">
  <img src="server/web/akvarko/assets/shots/detail.webp" width="190" alt="Živé akvárium a krmení">
  <img src="server/web/akvarko/assets/shots/compat.webp" width="190" alt="Kontrola kompatibility">
  <img src="server/web/akvarko/assets/shots/species-detail.webp" width="190" alt="Detail druhu">
</p>

> Testovací verze 0.1.0 – zatím není na Google Play, instaluje se jako soubor (APK) z webu.

## Co umí

- **🏠 Zrcadlo akvária** – akvária, objem, teplota a ryby, krevetky i šneci s počty kusů.
- **🐠 Živé akvárium** – v detailu plavou tvoje ryby ve své vrstvě vody (hladina / střed / dno), tlačítkem Nakrmeno jim nasypeš krmení.
- **⏰ Připomínky krmení** – heads-up notifikace s tlačítky **Nakrmeno** a **Odložit**; když ji odmávneš, připomene se znovu. Vlastní časy, dny v týdnu, tichý režim.
- **🚦 Kompatibilita** – teplota, pH, dravci a kořist, okusovači ploutví, hejna, objem a zatížení akvária. Upozorní ještě před přidáním ryby.
- **📚 Databáze 56 druhů s fotkami** – parametry, péče, na co si dát pozor. Fotky z Wikimedia Commons pod svobodnými licencemi.
- **💬 Napiš adminovi** – nápady a chyby přímo z appky, odpověď přijde jako notifikace. Admin má v appce schránku se zprávami (upozornění jdou vypnout).
- **🎮 Hravé pozadí** – pozadí appky i webu je akvárium: ťuknutím rybky vyplašíš, podržením prstu nakrmíš a občas proplave **zlatá rybka** – chytíš ji? ⭐
- **🔒 Bez registrace** – anonymní účet s náhodným jménem, akvária zůstávají v telefonu.

## Design: „tekuté sklo“

Karty, tlačítka a plovoucí lišta jsou z tekutého skla, které láme podmořskou scénu pod sebou (styl Apple / HyperOS).

- **Appka:** [Backdrop](https://github.com/Kyant0/AndroidLiquidGlass) od Kyant0 (Apache-2.0) – Android 13+ plný lom světla, Android 12 rozmazání, Android 8–11 zjednodušené matné sklo.
- **Web:** [liquid-glass-canvas](https://github.com/Whynotmetoo/liquid-glass-canvas) 0.1.0 (MIT) – WebGL čočky pod kartami, bez WebGL zůstane CSS sklo.
- Animace běží jen když je appka / stránka vidět, překresluje se ~30× za sekundu a respektuje systémové „omezit pohyb“.

## Kompatibilita

Android **8.0 a novější** (≈ 97 % zařízení), telefony i tablety, jeden APK pro všechny procesory (ARM 64/32 bit, x86, x86_64). Nepotřebuje Google služby – funguje i na Huawei a Honor.

## Struktura projektu

```
NAVRH.md                 návrh funkcí a plán (databáze, komunita, Google Play…)
android/                 appka – Kotlin, Jetpack Compose, Material 3, Room, DataStore, WorkManager
  app/src/main/assets/   species.json (databáze druhů) + species_img/ (fotky + credits.json)
server/
  sql/schema.sql         MariaDB schéma (uživatelé, zprávy, admini, rate limit)
  web/akvarko/           web + API v čistém PHP 8 (bez frameworku)
    api/index.php        REST API /akvarko/api/v1/… (registrace, zprávy, poll, admin)
    admin/               webová administrace zpráv
    assets/              styl, liquid glass, hravé pozadí (ocean-life.js)
  deploy.sh              nasazení webu na server
  release.sh             vydání nové verze APK ke stažení
```

## Sestavení appky

Potřebuješ JDK 17+ a Android SDK (cesta v `android/local.properties`, `sdk.dir=…`).

```bash
cd android
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
```

Release verze se podepisuje klíčem z `android/keystore.properties` (není v gitu):

```properties
storeFile=akvarko-release.jks
storePassword=…
keyAlias=akvarko
keyPassword=…
```

## Server a web

- Apache + PHP 8.3 + MariaDB; konfigurace (přístup do DB, důvěryhodné proxy) leží mimo web v `/var/www/akvarko-private/config.php`.
- Nasazení: do `server/.deploy.env` (není v gitu) dej `AKV_HOST=uzivatel@server` a spusť `bash server/deploy.sh`.
- Nová verze appky: zvyš `versionCode`/`versionName` v `android/app/build.gradle.kts`, napiš novinky do `server/release-notes.txt` a spusť `bash server/release.sh`.
- Admin účet: `php _lib/cli/create_admin.php <jmeno>` na serveru.

## Zdroje a licence třetích stran

- **Fotky ryb:** [Wikimedia Commons](https://commons.wikimedia.org/) – public domain, CC0, CC BY a CC BY-SA. Autor, licence a odkaz u každé fotky jsou v `android/app/src/main/assets/species_img/credits.json` a zobrazují se v appce i na webu.
- **Backdrop** (Kyant0) – Apache License 2.0.
- **liquid-glass-canvas** 0.1.0 (Whynotmetoo) – MIT, viz `server/web/akvarko/assets/vendor/`.
- Údaje o rybách jsou orientační, vychází z běžných chovatelských doporučení.

## Podpora

Akvárko je zdarma. Pokud ti dělá radost, můžeš projekt **[podpořit libovolnou částkou](https://opicebot.cz/?public=prdelniopice&donation2=prdelniopice)** ❤️ – nebo napiš nápad či chybu přímo v appce v sekci **Zprávy**.
