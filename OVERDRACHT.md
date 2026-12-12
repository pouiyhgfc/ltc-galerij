# OVERDRACHT — LTC Galerij (eigen galerij-app, fork van Aves)

Lees dit eerst. Hier staan het doel, de besluiten en de volgende stap. Werk het bij aan het eind van elke sessie.

## Doel
Een eigen galerij-app voor **alleen mijn telefoon** (Xiaomi Redmi Note 15 Pro 5G, HyperOS, Android 15/16). Hij vervangt de Xiaomi Galerij. Hij wordt gebouwd als **fork van Aves** (github.com/deckerst/aves, Flutter + Kotlin, BSD-3) en daarna stap voor stap mijn eigen app. Ik installeer hem zelf (sideloaden), dus niet via de Play Store.

## Wensen (vastgesteld)
1. De **eenvoud van Aves** houden, maar met **eigen UI/UX**: donker, zwart met zacht oranje en rustige, zacht in elkaar overlopende kleuren (dezelfde stijl als mijn LTC-app). Geen felle extra kleuren.
2. De **mappenboom (Explorer) als startscherm**, beginnend bij `Pictures/Fotobibliotheek/<jaar>/<trip>/`.
3. Alle mappen `*/WhatsApp/*`, `*/LINE/*` en `*/Telegram/*` worden met één regel verborgen.
4. **Juiste tijden, ook voor video's.** In MP4 staat de tijd in UTC. Die wordt offline via GPS omgerekend naar de tijdzone van de plek (TimeZoneMap in Kotlin).
5. Een **snelle kaart** met al mijn foto's die een locatie hebben, die ook offline werkt. In de gewone Aves was de kaart traag en stonden er geen foto's op.
6. Optioneel, als laatste: de Android-systeemprullenbak (IS_TRASHED) gebruiken in plaats van de eigen prullenbak van Aves.

## Werkregels
- Antwoord in het Nederlands, kort en praktisch.
- **Lees eerst de bestaande bestanden in de clone** (`pubspec.yaml`, `android/app/build.gradle.kts` en het relevante Dart- of Kotlin-bestand) voordat je code schrijft. Het onderzoek noemt veel bestandsnamen die nog niet gecontroleerd zijn: zoek ze op met `rg`. Raad niet naar Flutter-, Gradle- of Aves-API's.
- **Eigen code in eigen bestanden**: `lib/custom/` en `android/app/src/main/kotlin/deckers/thibault/aves/custom/`. In de originele Aves-bestanden pas je maximaal een paar regels aan, gemarkeerd met `// CUSTOM:`. Zo blijven updates van Aves te mergen.
- Na elke kleine wijziging: `./flutterw analyze`, een build, en testen op de telefoon.
- **Raak tot fase 7 geen code aan die bestanden verwijdert, verplaatst of in de prullenbak zet.** Test nieuwe builds eerst op `Pictures/TestGalerij`, een map met kopieën van ongeveer 20 foto's en video's.
- **Keystore:** maak er één en bewaar het `.jks`-bestand en de wachtwoorden op twee veilige plekken buiten de Git-map. Zet `android/key.properties` in `.gitignore`. Zonder deze sleutel kun je geen updates meer installeren zonder dataverlies.
- Voer niets op mijn telefoon uit zonder mijn akkoord, en installeer niets op mijn laptop zonder het eerst te zeggen.

## Fases
| Fase | Wat | Klaar wanneer |
|---|---|---|
| 0 | Gereedschap installeren (Git for Windows met Git Bash, Android Studio met SDK, platform-tools en NDK, JDK 17). De repo staat al lokaal klaar (zie Locaties): haal alleen de Flutter-submodule op met `git submodule update --init --recursive`. Keystore maken (buiten de repo-map). De `libre`-flavor bouwen (`./scripts/apply_flavor_libre.sh` in Git Bash, daarna een build met `--flavor libre --split-per-abi --target-platform=android-arm64`). Installeren op de telefoon. Daarnaast de kaart in de gewone Aves checken: batterij op "Geen beperkingen", autostart aan, toegang tot de locatie van media, catalogiseren laten afmaken. | Een zelf gebouwde Aves draait op mijn telefoon |
| 1 | Eigen identiteit: een eigen `applicationIdSuffix` (zodat hij naast de originele Aves kan staan), een eigen app-naam en een eigen icoon | Hij staat naast de originele Aves |
| 2 | Thema zwart met oranje (`lib/custom/theme.dart`) | De kleuren kloppen in de hele app |
| 3 | Explorer als startscherm op `Pictures/Fotobibliotheek`, plus de verbergregel voor WhatsApp, LINE en Telegram (`lib/custom/path_exclusion.dart`) | **Eerste mijlpaal: dagelijks bruikbaar** |
| 4 | Menu en layout verfijnen (items verbergen, niets slopen) | |
| 5 | Video-tijden omrekenen via GPS naar de tijdzone. Eerst van 10 verschillende video's de ruwe `creation_time`, de gevonden tijdzone en de berekende tijd loggen, pas daarna opslaan | Japan-video's staan op hun plek naast de foto's |
| 6 | Snelle offline kaart: eerst `flutter_map` met lokale `.pmtiles`, een offline `style.json` met fonts, en snellere clustering. Alleen als dat niet genoeg is, overstappen op MapLibre. Altijd testen in vliegtuigmodus met gewiste cache | Snel, alle foto's met locatie staan erop, ook offline |
| 7 | (optioneel) Systeemprullenbak, alleen testen op kopieën | |

## Locaties
- **GitHub (privé):** https://github.com/pouiyhgfc/ltc-galerij
- **Lokaal:** `C:\Users\Idrie\project\ltc-galerij`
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
- Repo aangemaakt en lokaal klaargezet (branch `my-gallery` vanaf v1.15.14, met deze overdracht en het onderzoek). Nog niets aan de code veranderd.
- Volgende stap: **fase 0**, te doen met Claude Code op de laptop, want die kan Windows-programma's installeren, bouwen en via USB installeren.
