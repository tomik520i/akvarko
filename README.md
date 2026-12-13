# Aquarko

*(Czech and Slovak name: **Akvárko**)*

**English** · [Čeština (also for Slovakia)](README.cs.md)

**A digital mirror of your aquarium.** An Android app that keeps track of feeding, tells you whether your fish get along and shows your aquarium live – with the very fish that swim in it. Free, no ads, no tracking.

**Website & download:** https://opicebot.cz/akvarko/?lang=en · [Download the APK + install guide](https://opicebot.cz/akvarko/stazeni?lang=en) · [Species database](https://opicebot.cz/akvarko/druhy?lang=en) · [Community map](https://opicebot.cz/akvarko/mapa?lang=en)

**Like the project? [Support it here](https://opicebot.cz/?public=prdelniopice&donation2=prdelniopice)** – it helps pay for the server and further development.

<p>
  <img src="server/web/akvarko/assets/shots/home.webp" width="190" alt="Aquarium overview">
  <img src="server/web/akvarko/assets/shots/detail.webp" width="190" alt="Live aquarium and feeding">
  <img src="server/web/akvarko/assets/shots/compat.webp" width="190" alt="Compatibility check">
  <img src="server/web/akvarko/assets/shots/species-detail.webp" width="190" alt="Species detail">
</p>

> **Android only.** Beta 0.3 – not on Google Play yet, it installs as a file (APK) from the website.
> There is no iPhone / iOS version: we are a tiny project and sadly can’t manage Apple development.

## Features

- **Aquarium mirror** – tanks, volume, temperature and fish, shrimp and snails with counts.
- **Live aquarium** – your fish swim in their own water layer (top / middle / bottom); the *Fed* button drops food in.
- **Feeding reminders** – heads-up notifications with **Fed** and **Snooze**; dismiss it and it comes back later. Custom times, weekdays, quiet hours. Feeding **every N days** too (e.g. every 3 days – counted from the last feeding). The app offers the recommended feeding for your stock by itself – switch **Adults / Juveniles** for each fish (juveniles eat more often, an adult axolotl every 3 days).
- **Family mode** – share an aquarium with your household via a one-time invite code (valid 7 days, up to 10 people); everyone sees the same fish and feeding times, and when anyone feeds them, the others’ reminder disappears and they get a notification. Needs a verified e-mail.
- **Compatibility** – temperature, pH, predators and prey, fin nippers, schools, tank size and load. Warns you before you add a fish.
- **Playground** – assemble a test tank without saving anything: the verdict updates live, *Best matches* suggests species that fit, and one tap turns it into a real aquarium. Also on the web at `/akvarko/playground`.
- **Freshwater and marine** – three water types (warm freshwater, cold freshwater, marine); the rules keep freshwater and marine species apart.
- **Getting started guide** – tank types compared, 12 practical beginner tips and proven beginner combinations you can open in the playground (app and `/akvarko/zaciname`).
- **Ask an AI** – a ready-made, structured question about your tank, a warning, a species or a guide topic; copy it in one tap and paste it into any AI chat. Aquarko itself uses no AI and sends nothing.
- **67 species with photos** (incl. 10 marine) – parameters, care, what to watch out for. Photos from Wikimedia Commons under free licences.
- **Custom species** – anything missing from the database (or kept your own way) can be saved as a custom species on your phone only: no account, no approval, just a name and conditions. It works in compatibility checks, feeding and family sharing, and you can publish it to the library later. The web playground keeps custom species in the browser and includes them in the shared tank link.
- **Community map** (in the app and on the web, works offline from the rules) – anonymous totals from other keepers: how many people keep a similar mix, what they add, which species are calm or aggressive and which pairs worked well or badly. Opt-in, no names, counts below 3 people are never shown.
- **Optional e-mail and password** – add an e-mail and password to your anonymous account (confirm by e-mail, reset the password any time) to sign in on another phone or on the website; you can also register directly on the web.
- **Community only for verified accounts** – map sharing, ratings, ideas and the fish library need a confirmed e-mail; reading stays public.
- **Community fish library** – any verified user can add a species with all its parameters and sources; others rate how credible the data is (1–5 stars), keepers add notes, and correction proposals are approved by the admin.
- **CZ / EN posts don’t mix** – community posts are split by language (default: no mixing); switch it in Settings.
- **Ideas forum** – suggest features, like and comment; the most liked ideas come first.
- **Message the admin** – bugs and questions straight from the app, replies arrive as notifications.
- **Play with the background** – a mode that shows only the live aquarium, with tips on what to do.
- **Playful background** – the app and website background is an aquarium: tap to scare the fish, hold to feed them, and now and then a **golden fish** swims by – can you catch it?
- **Czech & English** – the app follows your phone’s language and country (Czech for Czechia and Slovakia), the website follows your location; both can be switched manually.
- **No sign-up needed** – an anonymous account with a random name; your aquariums stay on your phone unless you turn on sharing.

## Design: “liquid glass”

Cards, buttons and the floating bar are made of liquid glass that refracts the underwater scene below.

- **App:** [Backdrop](https://github.com/Kyant0/AndroidLiquidGlass) by Kyant0 (Apache-2.0) – full refraction on Android 13+, blur on Android 12, simplified frosted glass on Android 8–11.
- **Web:** [liquid-glass-canvas](https://github.com/Whynotmetoo/liquid-glass-canvas) 0.1.0 (MIT) – WebGL lenses under the cards, CSS glass without WebGL.
- Icons: Material icons in the app, [Font Awesome Free](https://fontawesome.com) on the web.
- Animations run only while the app / page is visible, redraw ~30× a second and respect the system “reduce motion” setting.

## Compatibility

Android **8.0 and newer** (≈ 97 % of devices), phones and tablets, one APK for all CPUs (ARM 64/32-bit, x86, x86_64). No Google services needed – works on Huawei and Honor too. **No iOS version.**

## Privacy

- Aquariums live on the phone. Nothing about them is uploaded unless you turn on *Contribute to the community map* or *Show my tanks on the web* in Settings; turning both off deletes the uploaded data.
- The community map only shows totals of at least 3 people.
- Your e-mail is stored only for sign-in, confirmation and password reset; the password is stored only as a hash. For now, e-mails are sent from the shared address shop@opicebot.cz.
- The website stores a language cookie and, after you log in, a session cookie. No analytics, no ads. Details: [privacy policy](https://opicebot.cz/akvarko/soukromi?lang=en).

## Project structure

```
NAVRH.md                 feature proposals and plan (Czech)
android/                 the app – Kotlin, Jetpack Compose, Material 3, Room, DataStore, WorkManager
  app/src/main/assets/   species.json (species database, CZ + EN) + species_img/ (photos + credits.json)
  …/i18n/I18n.kt         app language (auto / Czech / English)
server/
  sql/schema.sql         MariaDB schema (users, messages, ideas, community map, web login…)
  web/akvarko/           website + API in plain PHP 8 (no framework)
    api/index.php        REST API /akvarko/api/v1/…
    _lib/                shared code – i18n, GeoIP, community map, web login
    mapa.php, ucet.php   community map, web account
    admin/               web admin for messages
    assets/              styles, liquid glass, playful background, Font Awesome
  deploy.sh              deploys the website to the server
  release.sh             publishes a new APK for download
```

## Building the app

You need JDK 17+ and the Android SDK (path in `android/local.properties`, `sdk.dir=…`).

```bash
cd android
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
```

Release builds are signed with the key from `android/keystore.properties` (not in git):

```properties
storeFile=akvarko-release.jks
storePassword=…
keyAlias=akvarko
keyPassword=…
```

## Server and website

- Apache + PHP 8.3 + MariaDB; the config (DB access, trusted proxies) lives outside the web root in `/var/www/akvarko-private/config.php`.
- Deploy: put `AKV_HOST=user@server` into `server/.deploy.env` (not in git) and run `bash server/deploy.sh` – it also runs the DB migrations from `server/sql/schema.sql`.
- New app version: bump `versionCode`/`versionName` in `android/app/build.gradle.kts`, write the release notes to `server/release-notes.txt` (Czech) and `server/release-notes.en.txt` (English) and run `bash server/release.sh`.
- Admin: an account whose verified e-mail is listed in `admin_emails` in the private config – or, on the server, `php _lib/cli/make_admin.php <email|#id> [--remove]`.
- E-mails (confirmation, password reset) go out via SMTP configured in the private config (`mail` key; the password lives in a separate file, never in git).
- Language by location uses the free **DB-IP Lite** country database (CC BY 4.0), copied on deploy; it is not part of the repository.

## Third-party sources and licences

- **Fish photos:** [Wikimedia Commons](https://commons.wikimedia.org/) – public domain, CC0, CC BY and CC BY-SA. Author, licence and link for every photo are in `android/app/src/main/assets/species_img/credits.json` and shown in the app and on the website.
- **Backdrop** (Kyant0) – Apache License 2.0.
- **liquid-glass-canvas** 0.1.0 (Whynotmetoo) – MIT, see `server/web/akvarko/assets/vendor/`.
- **Font Awesome Free** – icons CC BY 4.0, fonts SIL OFL 1.1, code MIT, see `server/web/akvarko/assets/fa/LICENSE.txt`.
- **IP geolocation by [DB-IP](https://db-ip.com)** – CC BY 4.0.
- Fish data is indicative, based on common fishkeeping recommendations.

## Support

Aquarko is free. If you enjoy it, you can **[support the project with any amount](https://opicebot.cz/?public=prdelniopice&donation2=prdelniopice)** – or post an idea or a bug right in the app under **Community**.
