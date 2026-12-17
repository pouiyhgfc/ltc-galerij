# OVERDRACHT — LTC Galerij (eigen galerij-app, fork van Aves)

Lees dit eerst, en daarna `docs/PLAN.md` (werkstroom, rolverdeling, fases) en `docs/spelregels.md`.

## Doel
Een eigen galerij-app voor **alleen mijn telefoon** (Xiaomi Redmi Note 15 Pro 5G, HyperOS, Android 15/16), als vervanger van de Xiaomi Galerij. Het is een fork van **Aves** v1.15.14 (BSD-3), gebouwd en geleverd via **GitHub, zonder laptop**: GitHub Actions bouwt de APK, en ik installeer hem vanuit Releases.

## Wensen (vastgesteld)
1. De **eenvoud van Aves** houden, maar met **eigen UI/UX**: donker, zwart met zacht oranje en rustige, zacht in elkaar overlopende kleuren (dezelfde stijl als mijn LTC-app). Geen felle extra kleuren.
2. De **mappenboom (Explorer) als startscherm**, beginnend bij `Pictures/Fotobibliotheek/<jaar>/<trip>/`.
3. Alle mappen `*/WhatsApp/*`, `*/LINE/*` en `*/Telegram/*` worden met één regel verborgen.
4. **Juiste tijden, ook voor video's.** In MP4 staat de tijd in UTC. Die wordt offline via GPS omgerekend naar de tijdzone van de plek (TimeZoneMap in Kotlin).
5. Een **snelle kaart** met al mijn foto's die een locatie hebben, die ook offline werkt. In de gewone Aves was de kaart traag en stonden er geen foto's op.
6. Optioneel, als laatste: de Android-systeemprullenbak (IS_TRASHED) gebruiken in plaats van de eigen prullenbak van Aves.

## Werkregels en fases
Zie `docs/spelregels.md` en `docs/PLAN.md` (fases 0–6, met wie wat doet en wanneer).

## Locaties
- **GitHub (privé):** https://github.com/pouiyhgfc/ltc-galerij
- **Lokaal (optioneel, voor Antigravity):** `C:\Users\Idrie\project\ltc-galerij`
- **Remotes:** `origin` = mijn repo, `upstream` = https://github.com/deckerst/aves

## Git
- `my-gallery` = mijn hoofdbranch (standaardbranch op GitHub), gestart vanaf Aves-release **v1.15.14** (5 dec 2026).
- `develop` = gelijk aan `upstream/develop`, daar commit je nooit zelf op.
- Per onderdeel een eigen branch (`feat/theme`, `feat/explorer-home` en zo verder). Pas mergen als de build op de telefoon werkt.
- Updates van Aves binnenhalen hoeft maar eens per paar maanden: `git fetch upstream`, `develop` bijwerken, daarna `develop` in `my-gallery` mergen (niet rebasen).
- Nooit committen: `android/key.properties` (staat al in `android/.gitignore`) en het `.jks`-bestand.

## Open punten
- **App-naam**: **LTC Galerij** (gekozen). Icoon: nog kiezen.
- Waarom de kaart in de gewone Aves leeg bleef: komt na de checks in fase 0 vast te staan.

## Bronnen
Onderzoeksrapporten in `docs/onderzoek/`:
1. `1-vergelijking-galerijapps.pdf`: welke open-source galerij het beste past (Aves)
2. `2-functies-en-architectuur.pdf`: kaart, tijdlijn "Alle foto's", foto's zonder GPS, extra functies
3. `3-techniek-tijden-mappen-rechten.md`: tijdzones, mappenboom, rechten, Xiaomi-valkuilen (afgekapt)
4. `4-plan-aves-fork.md`: bouwen op Windows, waar alles in de code zit, stappenplan

## Stand
- Fase 0 gebouwd door Claude: workflow `.github/workflows/ltc-build.yml`, app-ID `deckers.thibault.aves.ltc`, naam "LTC Galerij", Aves-workflows en Dependabot verwijderd, issue-sjablonen `fout` en `wens`.
- Wacht op Idries: de 4 geheimen (`LTC_STORE_B64`, `LTC_STORE_PASSWORD`, `LTC_KEY_ALIAS`, `LTC_KEY_PASSWORD`) in GitHub zetten. Daarna geeft de volgende push de eerste ondertekende release.
- Volgende: fase 1 (taakkaart T-01, thema), te schrijven door Claude.
