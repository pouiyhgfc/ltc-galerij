# Technisch plan: eigen Android-galerij bouwen op basis van Aves

*Stand van zaken geverifieerd in december 2026 op `[github.com/deckerst/aves](https://github.com/deckerst/aves)` (`develop`-branch). Onderdelen die niet rechtstreeks uit ruwe bronbestanden konden worden uitgelezen, zijn expliciet gemarkeerd met **(niet live geverifieerd)** en voorzien van een direct zoekcommando voor in je lokale clone.*

---

## A. Aan de slag op Windows 11

### Actuele versies en build-keten van Aves

| Component | Actuele status in `deckerst/aves` | Opmerking |
| --- | --- | --- |
| **Aves-versie** | `v1.15.8` (`pubspec.yaml`: `1.15.8+182`) tot `v1.15.10` (build `184`, nov 2026) | Gebruik bij voorkeur de laatste release-tag of `develop` |
| **Flutter SDK** | `v3.50.2` (stable, dec 2026; kort daarvoor `v3.47.8`) | Gebundeld als Git submodule in `.flutter` via `flutter_wrapper` (`./flutterw`) |
| **Dart SDK** | `>=3.13.7 <4.0.0` | Wordt automatisch meegeleverd door `.flutter` |
| **Android Gradle Plugin (AGP)** | AGP 9.x (afgeleid van `ref: agp9` in `pubspec.yaml` en Flutter ≥ 3.44) | Exacte versie in `android/settings.gradle.kts` **(niet live geverifieerd)** |
| **Gradle / JDK / Android SDK** | Gradle 9.x, JDK 17+, `compileSdk`/`targetSdk` 36 (standaard bij Flutter ≥ 3.44) | Exacte waarden in `android/app/build.gradle.kts` en `android/gradle/wrapper/gradle-wrapper.properties` **(niet live geverifieerd)** |
| **Flavors** | `play`, `izzy`, `libre`, `huawei` | `libre` bevat geen Google Play Services, Google Maps of Firebase Crashlytics |

### Stappenplan: Aves (`libre` flavor) bouwen vanaf source op Windows 11

#### 1. Benodigde tools installeren

Installeer op Windows 11:

1. **Git for Windows** (inclusief **Git Bash** — nodig voor Aves' `.sh`-scripts).
2. **Android Studio** (installeer via *SDK Manager* de benodigde Android SDK Platform API 35/36, *Android SDK Build-Tools*, *Android SDK Command-line Tools*, *Platform-Tools* voor `adb`, en *NDK* — check de vereiste NDK-versie in `android/app/build.gradle.kts` zodra je de repo hebt gecloned).
3. **JDK 17** (of de JDK die Android Studio meelevert onder `C:\Program Files\Android\Android Studio\jbr`).
4. **Geen losse Flutter-installatie nodig:** Aves gebruikt zijn eigen exacte Flutter-versie in de submodule `.flutter`.

#### 2. Forken en clonen (inclusief submodule)

Maak op GitHub eerst een fork van `deckerst/aves`. Clone daarna **met submodules** (in een kort pad zonder spaties, bijvoorbeeld `C:\dev\aves`):

```bash
git clone --recursive https://github.com/<jouw-gebruikersnaam>/aves.git C:/dev/aves
cd C:/dev/aves
git remote add upstream https://github.com/deckerst/aves.git

```

Vergeet je `--recursive`, haal dan de `.flutter`-submodule alsnog binnen met:

```bash
git submodule update --init --recursive

```

#### 3. Eigen keystore aanmaken en signing configureren

Aves vereist een `android/key.properties`-bestand met 5 velden, zoals vastgelegd in `android/key_template.properties`:

```properties
storeFile=
storePassword=
keyAlias=
keyPassword=
googleApiKey=

```

Genereer eerst een eigen release-keystore (bewaar dit bestand en de wachtwoorden veilig in een wachtwoordmanager, **nooit** in Git committen):

```bash
keytool -genkey -v -keystore C:\dev\aves-keys\my-gallery.jks -keyalg RSA -keysize 2048 -validity 10000 -alias mygallery

```

Maak daarna `android/key.properties` aan (gebruik dubbele backslashes of forward slashes op Windows):

```properties
storeFile=C:/dev/aves-keys/my-gallery.jks
storePassword=JOUW_STORE_WACHTWOORD
keyAlias=mygallery
keyPassword=JOUW_KEY_WACHTWOORD
googleApiKey=

```

*(Voor de `libre` flavor mag `googleApiKey` leeg blijven; controleer in `android/app/build.gradle.kts` of het bestand dit veld als lege string accepteert.)*

#### 4. `libre` flavor toepassen en APK bouwen

Omdat Flutter geen flavor-specifieke dependencies ondersteunt, past Aves `pubspec.yaml` aan via een bash-script. Voer dit uit in **Git Bash** vanuit de projectmap:

```bash
./scripts/apply_flavor_libre.sh

```

Haal daarna dependencies op en bouw een release-APK specifiek voor jouw toestel (`arm64-v8a` op de Redmi Note 15 Pro 5G; een universele APK is ruim 200 MB, een split arm64-APK is aanzienlijk kleiner):

```bash
./flutterw pub get
./flutterw build apk -t lib/main_libre.dart --flavor libre --split-per-abi --target-platform=android-arm64

```

De gebouwde APK verschijnt in `build/app/outputs/flutter-apk/app-arm64-v8a-libre-release.apk`.

#### 5. Sideloaden op je Xiaomi Redmi Note 15 Pro 5G (HyperOS)

1. Schakel op je telefoon **Ontwikkelaarsopties** in (*Over de telefoon* → 7x tikken op *OS-versie*).
2. Zet onder *Ontwikkelaarsopties* zowel **USB-foutopsporing** als **Installeren via USB** aan (op HyperOS vraagt dit soms eenmalig om een Xiaomi-account en simkaart, of gebruik anders gewoon een USB-kabel/bestandsoverdracht en tik de APK handmatig aan).
3. Installeer via `adb`:

```bash
adb install -r build/app/outputs/flutter-apk/app-arm64-v8a-libre-release.apk

```

### Veelvoorkomende build-fouten op Windows 11 en oplossingen

| Fout / symptoom | Oorzaak | Oplossing |
| --- | --- | --- |
| `./flutterw` of `apply_flavor_libre.sh` werkt niet in PowerShell | Unix shell-scripts (`.sh`) draaien niet direct in PowerShell/CMD | Draai `apply_flavor_libre.sh` in **Git Bash**. Voor Flutter-commando's kun je in Git Bash `./flutterw` draaien, of in PowerShell rechtstreeks `.flutter\bin\flutter.bat` aanroepen |
| Build-problemen onder WSL | Flutter + Windows Android SDK/ADB botst vaak over de WSL-grens (ook gemeld door een Aves-bijdrager in issue #1618) | Bouw **native op Windows 11** met Git Bash + Windows Android Studio SDK, niet vanuit WSL |
| `Inconsistent JVM-target compatibility detected for tasks 'compileDebugJavaWithJavac' (21) and 'compileDebugKotlin' (17)` | Bekende fout bij Aves-builds (Discussion #1244) wanneer de actieve JDK niet overeenkomt met Gradle/Kotlin-instellingen | Controleer `flutter doctor -v` en `java -version`, en stel `JAVA_HOME` (of `org.gradle.java.home` in `android/gradle.properties`) in op de JDK-versie die bij Aves' AGP-versie hoort (meestal JDK 17 of 21) |
| `.flutter` map is leeg | Gecloned zonder `--recursive` | Draai `git submodule update --init --recursive` |
| `OutOfMemoryError` tijdens Gradle/R8 build | Standaard JVM-heap te klein voor grote Flutter + native builds | Verhoog in `android/gradle.properties` het geheugen, bijv. `org.gradle.jvmargs=-Xmx4G` |
| Lange padnamen / symlink-fouten op Windows | Windows padlimiet (260 tekens) of geblokkeerde symlinks | Clone kort (`C:\dev\aves`), zet **Ontwikkelaarsmodus** aan in Windows-instellingen en voer `git config --global core.longpaths true` uit |
| `git status` toont gewijzigde `pubspec.yaml` na flavor-script | `apply_flavor_libre.sh` past `pubspec.yaml` direct aan | Normaal gedrag; commit dit op je eigen branch (of laat een eigen script dit bijhouden) |

### `applicationId` en app-naam wijzigen (naast originele Aves installeren)

Originele Aves gebruikt `deckers.thibault.aves` (Play/Izzy/GitHub) en `deckers.thibault.aves.libre` (F-Droid). Om jouw fork zonder conflicten naast beide versies te installeren, wijzig je drie dingen:

1. **Application ID** in `android/app/build.gradle.kts`:
* Pas in de `libre` productFlavor de `applicationIdSuffix` aan (bijv. van `".libre"` naar `".eigennaam"`, zodat het `deckers.thibault.aves.eigennaam` wordt), of geef een compleet eigen `applicationId = "nl.eigennaam.galerij"` op.
* *Tip:* een eigen `applicationIdSuffix` op een nieuwe custom flavor (of in `libre`) geeft het minste merge-conflict, omdat de Kotlin package-naam (`deckers.thibault.aves`) en `namespace` dan ongewijzigd kunnen blijven.


2. **Authorities en Manifest-conflicten controleren** *(exacte regels in `AndroidManifest.xml` niet live geverifieerd)*:
* Android staat geen twee apps toe met dezelfde `ContentProvider` / `FileProvider` authority. Controleer in `android/app/src/main/AndroidManifest.xml` en eventuele flavor-manifests onder `android/app/src/` of elke `android:authorities` gebruikmaakt van `${applicationId}` in plaats van een hardcoded `deckers.thibault.aves`. Zoek met:
```bash
rg "deckers\.thibault\.aves" android/

```




3. **App-naam en icoon** *(exacte bestandsnamen in `android/app/src/libre/res/` niet live geverifieerd)*:
* Pas `app_name` aan in `android/app/src/libre/res/values/strings.xml` (of maak dat bestand aan als het alleen in `main` bestaat; flavor-resources overschrijven `main`).
* Vervang de launcher-iconen onder `android/app/src/libre/res/mipmap-*/` (of `drawable/`) zodat je jouw versie direct herkent op je homescreen.



---

## B. Waar alles in de code leeft

Aves is opgebouwd uit Dart/Flutter (`lib/`), lokale Flutter-plugins (`plugins/`, waaronder `aves_map`, `aves_model`, `aves_ui`, `aves_utils`, `aves_video_mpv`, `aves_services`, `aves_report`), en native Android/Kotlin-code (`android/app/src/main/kotlin/deckers/thibault/aves/`, goed voor circa 18% Kotlin + 7% Java van de codebase).

> **Werkwijze met Claude Code:** Voor de hieronder met *(niet live geverifieerd)* gemarkeerde subbestanden kun je Claude Code direct het vermelde `rg`-commando laten draaien zodra de repo lokaal staat.

### 1. Thema, kleuren en hoofdnavigatie

* **Geverifieerde ankerpunten:** `lib/widgets/aves_app.dart` (hoofd-app-widget), `lib/theme/` (bevestigd via `lib/theme/format.dart` in `entry.dart`), en `plugins/aves_ui/`.
* **Waarschijnlijke bestanden (niet live geverifieerd):**
* Kleuren en `ThemeData`: `lib/theme/themes.dart`, `lib/theme/colors.dart`, `lib/theme/styles.dart`.
* Navigatie / zijmenu: `lib/widgets/navigation/drawer/app_drawer.dart`, `lib/widgets/navigation/nav_bar/nav_bar.dart`.
* Zoekcommando: `rg "ThemeData|ColorScheme|NavigationDrawer|AppDrawer" lib/`


* **Hoe moeilijk is een volledige restyle?**
* **Alleen kleurenpalet (zwart + zacht oranje, rustige overgangen): laag risico, eenvoudig.** Aves ondersteunt al een `dark` en `black` (AMOLED) thema en een accentkleur-systeem. Door een eigen `ThemeData` / `ColorScheme` te definiëren (bijv. achtergrond `#000000` / `#0E0E10`, surfaces `#161618`, zacht oranje accent zoals `#E8925A` of `#D9844E`, gedempte secundaire tinten) verander je 80–90% van de app zonder layout-code aan te raken.
* **Eigen menu en layout: gemiddeld tot hoog risico op merge-conflicten.** Aves heeft een complexe navigatiestructuur (side drawer, optionele bottom navigation bar, contextuele app-bars per filter/collectie). Als je een paar items uit het menu verbergt of de bottom-bar aanpast, is dat goed te doen. Als je complete pagina's herschrijft, breekt bijna elke grote upstream-update van Aves je wijzigingen.



### 2. Explorer-pagina als startscherm (startend op `Pictures/Fotobibliotheek/<year>/<trip>/`)

* **Bestaande functionaliteit:** Aves heeft al een ingebouwde Explorer-pagina (bereikbaar vanuit het zijmenu) die de mappenstructuur toont en recursieve padfilters kan aanmaken.
* **Waarschijnlijke bestanden (niet live geverifieerd):**
* Explorer UI: `lib/widgets/explorer/explorer_page.dart` en bijbehorende controller/widgets in `lib/widgets/explorer/`.
* Startscherm-instelling: `HomePageSetting` in `plugins/aves_model/` en routing bij opstarten in `lib/widgets/home_widget.dart` of `lib/widgets/aves_app.dart`.
* Zoekcommando: `rg "ExplorerPage|HomePageSetting|homePage" lib/ plugins/`


* **Aanpak voor jouw wens:**
1. Voeg (indien nog niet aanwezig) `explorer` toe als optie in `HomePageSetting` en stel die in als standaardwaarde in de settings-defaults.
2. Geef `ExplorerPage` een standaard startpad mee: `/storage/emulated/0/Pictures/Fotobibliotheek` (met een veilige fallback naar de root van de interne opslag als de map niet bestaat, zodat de app nooit crasht).
3. Zorg voor een simpele knop of breadcrumb-stap terug naar de root, voor het geval je ooit toch buiten `Fotobibliotheek` wilt kijken (bijv. in `DCIM/Camera`).



### 3. Opnamedatums lezen en offline GPS → tijdzone voor video's

#### Waar datums worden gelezen en opgeslagen

* **Dart-model (geverifieerd):** `lib/model/entry/entry.dart` definieert `AvesEntry` met onder meer `sourceDateTakenMillis` (uit Android MediaStore), `_catalogDateMillis` (uit de eigen metadata-cataloguing), `_catalogMetadata` (`CatalogMetadata`, met o.a. `latitude` en `longitude`), en `_bestDate` (de voorkeursdatum voor weergave en sortering).
* **Belangrijke recente update in Aves (geverifieerd):** Sinds medio 2026 (issue #2118) houdt Aves in zijn lokale SQLite-database bij of een ingelezen datum een expliciete tijdzone had of niet, zodat bij een tijdzonewissel op reis niet de hele bibliotheek opnieuw gecatalogiseerd hoeft te worden.
* **Kotlin-cataloguing (exacte bestandsnamen niet live geverifieerd):**
* Aves leest metadata in Kotlin onder `android/app/src/main/kotlin/deckers/thibault/aves/` met bibliotheken zoals `metadata-extractor` (Drew Noakes) en Android's `MediaMetadataRetriever` / `ExifInterface` (voor MP4-velden zoals `creation_time` / QuickTime `mvhd` creation time).
* Zoekcommando: `rg "METADATA_KEY_DATE|creation_time|dateMillis|CatalogMetadata" android/ lib/`



#### Het kernprobleem bij MP4-video's

Volgens de QuickTime/MP4-specificatie staat `creation_time` in de `mvhd`-atom in **UTC** (zonder tijdzone-offset). Als je in Japan (UTC+9) om 14:00 een video maakt, staat in het bestand `05:00Z`. Wanneer je thuis in Nederland (UTC+1) kijkt, converteert een standaard galerij `05:00Z` naar de huidige telefoontijdzone (`06:00`), terwijl je foto van dezelfde seconde (EXIF `DateTimeOriginal` zonder offset) gewoon `14:00` toont. De video belandt daardoor op de verkeerde plek op je tijdlijn en toont het verkeerde uur.

#### Waar je een offline GPS → tijdzone lookup toevoegt

De schoonste plek is **tijdens de Kotlin-cataloguing** (eenmalig per video wanneer de metadata wordt uitgelezen en opgeslagen in Aves' lokale SQLite-database), met een kleine aanpassing in de opslag/weergave:

1. **In Kotlin (cataloguing):**
* Zodra voor een video zowel een UTC-timestamp (`creation_time`) als GPS-coördinaten (`latitude`, `longitude`, uit het `©xyz`/ISO 6709-veld van de MP4) zijn uitgelezen:
* Bepaal offline de IANA-tijdzone (bijv. `Asia/Tokyo` of `Asia/Taipei`) via de GPS-coördinaten.
* Bereken met `java.time.Instant.ofEpochMilli(utcMillis).atZone(ZoneId.of(ianaTz))` de **exacte offset op dat historische moment** (inclusief zomertijd/DST!).


2. **Let op de Dart `DateTime`-valkuil (cruciaal!):**
* Dart's `DateTime` kent maar twee smaken: UTC of de **huidige** tijdzone van je telefoon. Als je alleen een Unix epoch-milliseconde opslaat, gaat Dart die in Nederland alsnog omrekenen naar CET/CEST!
* **Oplossing A (het simpelst en consistent met foto's in Aves):** Reken in Kotlin het lokale tijdstip uit (bijv. `2026-11-02 14:00:00`) en sla de tijdzone-offset (of "wall-clock" tijd zoals EXIF zonder offset) op, zodat `entry.bestDate` in Dart precies `14:00` weergeeft, ongeacht in welk land je telefoon op dat moment is.
* **Oplossing B (zuiverst, iets meer werk):** Sla een extra kolom `timeZoneOffsetMinutes` (of `ianaTimeZone`) op in de `CatalogMetadata`-tabel van Aves' database en gebruik die zowel voor correcte chronologische sortering als voor weergave in lokale opnametijd.


3. **Bibliotheekkeuze voor Kotlin/Android (versienummers niet live geverifieerd; check Maven Central):**
* **TimeZoneMap (`us.dustinj.timezonemap:timezonemap`)**: Zeer geschikt voor Android. Relatief klein (~1–2 MB afhankelijk van compressie), laag RAM-gebruik, snelle lookup in milliseconden, geen zware geometrie-engine nodig.
* **Timeshape (`net.iakovlev:timeshape`)**: Zeer nauwkeurig (gebaseerd op `timezone-boundary-builder`), maar aanzienlijk zwaarder in APK-grootte (~15–20 MB) en geheugengebruik bij initialisatie op een telefoon.
* **Aanbeveling:** Kies **TimeZoneMap** (of een lichtgewicht R-tree/grid-oplossing) zodat je APK-grootte en RAM-gebruik tijdens het scannen op de telefoon binnen de perken blijven.



### 4. Mappen verbergen en wildcard-regel (`*/WhatsApp/*`, `*/LINE/*`, `*/Telegram/*`)

* **Belangrijke shortcut in stock Aves (geverifieerd):**
In GitHub Discussions #1636 en #1971 legt de maker van Aves uit dat je nu al recursief mappen kunt verbergen én zelfs kunt "whitelisten" zonder één regel code:
* Wil je *alleen* `Pictures/Fotobibliotheek` zien? Ga naar Explorer → open `Fotobibliotheek` → tik onderaan op het padfilter → druk lang op de filterchip bovenaan en kies **Filter out** → druk opnieuw lang op de doorgestreepte chip en kies **Hide**. Daarmee is alles *buiten* `Fotobibliotheek` direct verborgen.


* **Waarom toch een wildcard-regel in code?**
Als je daarnaast ook foto's buiten `Fotobibliotheek` wilt kunnen zien (bijv. `DCIM/Camera`), maar **alle** WhatsApp-, LINE- en Telegram-submappen overal op de telefoon in één keer wilt uitsluiten (`Android/media/com.whatsapp/...`, `Pictures/WhatsApp Images`, `WhatsApp/Media/...`, enz.), is een pad-patroonregel handiger dan elke submap los verbergen.
* **Waar dit in de code leeft (exacte bestandsnamen niet live geverifieerd):**
* Filter-definities: `lib/model/filters/path.dart` (`PathFilter`) en `lib/model/filters/filters.dart`.
* Instellingen voor verborgen filters: `settings.hiddenFilters` in `lib/model/settings/settings.dart`.
* Toepassen van uitsluitingen op de collectie: `lib/model/source/collection_source.dart` (methode die ruwe entries filtert op basis van `hiddenFilters`).
* Zoekcommando: `rg "hiddenFilters|PathFilter" lib/`


* **Minimale, schone implementatie:**
Voeg een apart hulpbestand toe, bijv. `lib/custom/path_exclusion.dart`, met een simpele regex of case-insensitive substring/glob-check op `entry.path`:
```dart
final _excludedSegments = RegExp(
  r'/(WhatsApp|LINE|Telegram)(/|$)',
  caseSensitive: false,
);
bool isCustomExcludedPath(String? path) =>
    path != null && _excludedSegments.hasMatch(path);

```


Roep deze functie op precies één plek aan waar Aves `hiddenFilters` evalueert (of tijdens het inladen van entries in `CollectionSource`). Zo blijft je diff 3 regels groot.

### 5. De kaart: packages en waarom hij op Xiaomi/HyperOS traag of leeg is

#### Gebruikte kaart-packages in Aves (geverifieerd in `pubspec.yaml`)

* `aves_map` (`plugins/aves_map`) — Aves' eigen kaart-abstractielaag
* `flutter_map` — kaartweergave voor de `libre` flavor (in `play`/`izzy` zit daarnaast Google Maps)
* `fluster` — Dart-port van Supercluster voor marker-clustering
* `vector_map_tiles: ^9.0.0-beta` + `vector_tile_renderer` — gebruikt voor vectorlagen zoals OSM Liberty (met de notitie in `pubspec.yaml` dat v10-beta onduidelijk is qua sprites)

*(Exacte widgetbestanden onder `lib/widgets/map/` en `plugins/aves_map/lib/` zijn niet live geverifieerd; vind ze met `rg "FlutterMap|Fluster|TileLayer" lib/ plugins/`.)*

#### Bekende oorzaken waarom de kaart traag is of géén foto's toont op Xiaomi / HyperOS

Op basis van Aves GitHub-issues en Android/HyperOS-gedrag zijn er vijf concrete boosdoeners:

1. **Cataloguing op de achtergrond wordt afgekapt of is niet klaar (Issues #324, #606):**
Aves leest GPS-coördinaten pas tijdens het *cataloguing*-proces, niet uit MediaStore. Bij een grote bibliotheek verplaatst Aves dit naar een achtergrondservice. **HyperOS** staat bekend om zeer agressief achtergrondbeheer ("Batterijbesparing"): als HyperOS die service afsluit, stopt de GPS-indexering halverwege en blijft de kaart leeg. Bovendien merkten gebruikers op dat foto's soms pas op de kaart verschijnen nadat Aves eenmaal volledig is herstart.
* *Directe check op je telefoon:* Zet voor Aves onder *App-info → Batterijbesparing* de optie op **Geen beperkingen** en sta **Automatisch starten** toe.


2. **Missende `ACCESS_MEDIA_LOCATION`-permissie (Android 10–16):**
Zonder de runtime-permissie `ACCESS_MEDIA_LOCATION` (of `MANAGE_EXTERNAL_STORAGE`) stript Android uit privacyoverwegingen automatisch de GPS-tags uit EXIF wanneer een app een foto opent. De app ziet de foto's wel, maar leest geen enkele coördinaat, waardoor de kaart leeg blijft. Controleer bij *App-info → Machtigingen* of locatietoegang voor media daadwerkelijk is verleend.
3. **Gratis raster-tileservers zijn extreem traag (Issue #468):**
In `libre` leunt Aves op gratis OSM/Humanitarian/Stamen-tegelservers zonder API-key. Gebruikers meldden laadtijden van 50 tot 60 seconden per zoomstap omdat deze servers rate-limiten of overbelast zijn.
4. **Offline cache werkt niet (Issue #1791):**
Zelfs eerder bekeken kaarttegels werken offline niet en tonen een leeg raster. Bij de vectorlaag "OSM Liberty" probeert Aves elke keer eerst `[https://tile.ourmap.us/data/v3.json](https://tile.ourmap.us/data/v3.json)` op te halen; zonder internet blokkeert dat de hele kaartweergave.
5. **Performance bij grote collecties (Issue #414):**
Bij 27.000–100.000 items worden opstarten, reverse geocoding (*locating* — dat blijft herhalen voor coördinaten zonder adres) en Dart-side clustering via `fluster` merkbaar traag.

### 6. Optioneel: Android systeemprullenbak (`MediaStore.IS_TRASHED`)

* **Huidige status in Aves (geverifieerd):**
Aves gebruikt een **eigen prullenbak** in `/Android/data/<applicationId>/files/trash`, bijgehouden in Aves' interne database. Het gebruik van Android's systeemprullenbak (`MediaStore.MediaColumns.IS_TRASHED`, beschikbaar vanaf API 30) is al sinds eind 2024 een open feature request (**Issue #1315**, P3).
* **Waarom Aves dit nog niet standaard doet (en waar je op moet letten):**
* Via `MediaStore.createTrashRequest(contentResolver, uris, true)` vraagt Android bij **elke** verwijderactie om een systeem-bevestigingsdialoog ("Wil je toestaan dat [App] X items naar de prullenbak verplaatst?"), wat vervelend wordt bij snel foto's opruimen — tenzij de app `MANAGE_EXTERNAL_STORAGE` heeft (wat bij sideloaden overigens wél kan, maar dan moet je direct via `ContentResolver.update()` met `IS_TRASHED = 1` werken, wat per OEM wisselend gedrag vertoont).
* De systeemprullenbak leegt automatisch na 30 dagen zonder dat Aves de bewaartermijn kan aanpassen.
* Voordeel van systeemprullenbak: verwijderde foto's blijven zichtbaar en herstelbaar in de standaard Xiaomi Galerij en Google Foto's, en gaan niet verloren als je jouw eigen fork een keer verwijdert (bij Aves' eigen prullenbak wist Android de map `/Android/data/<applicationId>/files/trash` direct mee bij uninstall!).


* **Advies:** Parkeer dit als laatste, optionele stap. Test het uitsluitend op een dummy-map met kopieën van testfoto's.

---

## C. De kaart vervangen: `flutter_map` verbeteren vs. MapLibre

Aves heeft al een nette abstractie in `plugins/aves_map` (waardoor de app zelf niet direct vastzit aan één kaart-engine). Je hebt twee realistische routes voor een razendsnelle kaart met 30.000+ foto's die óók offline werkt.

### Optie 1: Bestaande `flutter_map` in Aves verbeteren

* **Hoe het werkt:** Je blijft binnen `flutter_map` + `vector_map_tiles` (die al in `pubspec.yaml` staan), voegt een lokale PMTiles- of MBTiles-bron toe (bijv. via `vector_map_tiles_pmtiles` / `flutter_map_pmtiles` — *actuele compatibiliteit met Flutter 3.50 en `vector_map_tiles` v9 niet live geverifieerd*), en vervangt/optimaliseert de clustering (bijv. `fluster` verplaatsen naar een Dart `Isolate` of overstappen op `flutter_map_supercluster` met een viewport-filter zodat alleen markers binnen het scherm worden gerenderd).
* **Offline:** Je kopieert een paar regionale `.pmtiles`-bestanden (bijv. Nederland/Europa, Taiwan, Japan — van Protomaps of Geofabrik/Planetiler) naar een vaste map op je telefoon, en gebruikt online OpenFreeMap/Protomaps-tiles als fallback.

### Optie 2: Overstappen op MapLibre (native GPU-engine)

* **Hoe het werkt:** Je vervangt de `flutter_map`-implementatie in `plugins/aves_map` door een Flutter-binding voor MapLibre Native (`maplibre` van Josxha — de moderne, actief onderhouden opvolger — of de oudere `maplibre_gl`; *actuele package-status op pub.dev voor Flutter 3.50 niet live geverifieerd*). Online laad je de gratis vectorstijl van **OpenFreeMap** (bijv. `[https://tiles.openfreemap.org/styles/liberty](https://tiles.openfreemap.org/styles/liberty)` of `dark`/`positron`), offline laad je regionale `.pmtiles`-bestanden.
* **Clustering met 30.000+ punten:** In MapLibre stuur je alle 30.000 foto-coördinaten één keer als een GeoJSON-bron naar de native C++/OpenGL/Vulkan-engine met `cluster: true`. De GPU rendert en clustert dit op 60–120 fps zonder Dart-jank.
* **Foto-thumbnails als pins (let op!):** Aves toont geen simpele gekleurde bolletjes, maar ronde **foto-thumbnails** met tellertjes op de kaart. In `flutter_map` zijn dat gewone Flutter-widgets (makkelijk, maar langzaam als er honderden tegelijk op het scherm staan). In MapLibre Native kun je óf:
1. Native symbol layers gebruiken (extreem snel, maar je moet thumbnails als bitmap-sprites registreren bij MapLibre), óf
2. MapLibre gebruiken voor de basiskaart + GPU-clustering van de aantallen, en alleen voor de zichtbare 10–30 clusters op het scherm Flutter-overlay-markers of dynamische bitmap-icons tekenen.



### Directe vergelijking

| Criterium | Optie 1: `flutter_map` verbeteren | Optie 2: MapLibre + OpenFreeMap / PMTiles |
| --- | --- | --- |
| **Vloeiendheid basiskaart (pan/zoom)** | Redelijk tot goed (Dart/Impeller canvas-rendering van vectortegels kost meer CPU) | Uitstekend (native GPU-rendering, 60–120 fps, soepele rotatie/tilt) |
| **Snelheid bij 30.000+ punten** | Goed mits clustering in een background `Isolate` draait én max. ~50 markers tegelijk in de widget tree staan | Uitstekend (native GeoJSON-clustering verwerkt 30.000–100.000 punten moeiteloos) |
| **Integratie met Aves' foto-pins** | Bestaande Aves-code werkt grotendeels direct door | Meer werk: je moet Aves' marker-interactie en thumbnail-pins opnieuw aansluiten op MapLibre |
| **Offline PMTiles-ondersteuning** | Rechtstreeks in Dart via `pmtiles`-reader uit lokale file (geen lokale server nodig) | MapLibre Native ondersteunt `pmtiles://` steeds beter, of anders via een piepkleine lokale HTTP-server in Dart (`dart:io HttpServer` op `127.0.0.1`) die byte-ranges uit de `.pmtiles`-file serveert |
| **Offline fonts & sprites gotcha** | Zelfde aandachtspunt: `vector_tile_renderer` heeft lokale `style.json`, sprites en fonts nodig | Grote valkuil: een `style.json` verwijst standaard naar online `glyphs` (`.pbf` fonts) en `sprite` URL's. Zonder die lokaal te bundelen in `assets/` blijft een offline kaart leeg of zonder plaatsnamen! |
| **Inspanning (beginner + Claude Code)** | **Gemiddeld** (1–2 weekenden) | **Hoog** (2–4 weekenden, vooral door native plugin + thumbnail-pins + offline style-bundling) |
| **Build-risico bij Flutter 3.50 / AGP 9** | Laag (pure Dart, `flutter_map` zit al in Aves) | Hoger (native Android/C++ plugin moet compatibel zijn met AGP 9 en Flutter 3.50) |

### Aanbeveling voor jouw situatie

1. **Eerst diagnosticeren op je huidige telefoon (0 uur coderen):** Fix de HyperOS-batterijbeperking, controleer `ACCESS_MEDIA_LOCATION`, laat cataloguing één keer volledig afronden en herstart Aves. Kijk eerst of de ontbrekende foto's daarmee direct opgelost zijn.
2. **Kies strategisch:**
* Wil je het snelst een robuuste, 100% offline kaart mét Aves' eigen mooie foto-pins en laagste build-risico op AGP 9? **Verbeter eerst `flutter_map**` (lokale `.pmtiles`-laag + custom offline `style.json` + clustering optimaliseren).
* Blijkt `flutter_map` na optimalisatie met 30.000+ punten alsnog niet vloeiend genoeg voor jou? Vervang pas dán de kaart-backend door **MapLibre** achter de `aves_map`-interface. Zo blokkeert de moeilijkste klus niet de rest van je app.



---

## D. Werken met een fork

### Git-strategie: upstream updates bijhouden zonder merge-hel

De gouden regel voor een persoonlijke fork van een actief onderhouden app: **bewerk bestaande Aves-bestanden zo min mogelijk, en plaats je eigen logica in eigen bestanden.**

#### Branch-structuur

* **`develop`** (of `upstream-develop`): 1-op-1 kopie van `upstream/develop`. Hier commit je **nooit** zelf op.
* **`my-gallery`**: jouw eigen hoofdbranch, afgetakt van een stabiele Aves-release (bijv. `v1.15.10`).
* **Feature-branches** (bijv. `feat/dark-orange-theme`, `feat/explorer-home`, `feat/video-tz`): werk per onderdeel in een losse branch en merge die pas naar `my-gallery` zodra de build werkt op je telefoon.

#### Updaten vanaf upstream (eens per paar maanden, niet elke week)

Je gebruikt de app privé; je hoeft niet elke kleine Aves-commit direct binnen te halen. Update bijvoorbeeld alleen bij grote Android/Flutter-updates of belangrijke bugfixes:

```bash
git fetch upstream
git checkout develop
git merge --ff-only upstream/develop
git checkout my-gallery
git merge develop

```

*(Waarom `merge` in plaats van `rebase` voor een beginner? Bij een `merge` los je conflicten één keer op in één commit en kun je altijd terug met `git merge --abort`. Met Claude Code kun je elk conflict rustig laten uitleggen en oplossen.)*

#### Zo houd je je wijzigingen geïsoleerd (minste conflicten)

* Maak een eigen map `lib/custom/` (bijv. `lib/custom/theme.dart`, `lib/custom/path_exclusion.dart`, `lib/custom/offline_map_provider.dart`) en een eigen Kotlin-map `android/app/src/main/kotlin/deckers/thibault/aves/custom/`.
* Houd wijzigingen in originele Aves-bestanden beperkt tot **1 tot 5 regels** (een import + een functie-aanroep naar jouw `custom/`-map), liefst gemarkeerd met een eigen commentaar zoals `// CUSTOM: ...`.
* **Wees terughoudend met grote UI-herschrijvingen:** kleuren, thema, startscherm en een paar verborgen menu-items geven nauwelijks merge-conflicten. Het volledig omgooien van widget-structuren in Aves' kernpagina's daarentegen maakt elke toekomstige upstream-merge pijnlijk.

### Licentie: wat vereist BSD-3-Clause?

Aves valt onder de **BSD-3-Clause** licentie — een van de meest permissieve open-source licenties.

* **Voor puur privégebruik op je eigen telefoon** (zonder distributie): je hoeft niets te publiceren en mag alles aanpassen wat je wilt.
* **Zodra je je fork op GitHub zet (public repo) of de APK met iemand deelt**, verplicht BSD-3-Clause je tot drie dingen:
1. **Behoud de copyrightvermelding en licentietekst:** Laat het bestaande `LICENSE`-bestand (met copyright van Thibault Deckers) en eventuele copyright-headers in de broncode intact.
2. **Vermeld de licentie bij binaire distributie (APK):** Aves heeft al een *Over / Licenties*-scherm; laat de Aves-licentie en die van gebruikte packages daar gewoon in staan.
3. **Geen endorsement-misbruik (clausule 3):** Je mag de naam van Thibault Deckers (of "Aves" als officieel keurmerk) niet gebruiken om te suggereren dat jouw fork door hem wordt ondersteund of goedgekeurd. Een eigen app-naam kiezen lost dit meteen netjes op.


* **Let op extra packages die jij toevoegt:** Controleer bij elke bibliotheek die je toevoegt (zoals TimeZoneMap, MapLibre of PMTiles-readers) of de licentie compatibel is (Apache-2.0, MIT, BSD zijn allemaal probleemloos; vermijd GPL-code alleen als je ooit gesloten zou willen distribueren, voor een persoonlijke of open fork is zelfs dat zelden een probleem).

---

## E. Stappenplan (laagste risico eerst)

De tijdsinschattingen gaan uit van een beginner met Claude Code (rekenend in geconcentreerde sessies van 1–3 uur, inclusief debuggen en testen op je telefoon).

| Fase | Onderdeel | Risico | Geschatte inspanning |
| --- | --- | --- | --- |
| **Fase 0** | **Schone build & diagnose:** Repo clonen, keystore maken, `libre` flavor bouwen, sideloaden. Testen waarom de kaart op jouw Xiaomi leeg was (batterij-instellingen + `ACCESS_MEDIA_LOCATION`). | Laag | 2–4 uur |
| **Fase 1** | **Eigen identiteit (co-existentie):** Eigen `applicationId`, eigen app-naam, eigen launcher-icoon. Naast originele Aves installeren. | Laag | 1–2 uur |
| **Fase 2** | **Donker zwart-oranje thema:** Eigen `ColorScheme` / `ThemeData` in `lib/custom/theme.dart` aansluiten (zwart + zacht oranje, rustige contrasten). | Laag | 2–4 uur |
| **Fase 3** | **Explorer als startscherm + mappen verbergen:** `ExplorerPage` als default home met startpad `Pictures/Fotobibliotheek`, én de wildcard-uitsluiting voor `*/WhatsApp/*`, `*/LINE/*`, `*/Telegram/*`. | Laag–Middel | 3–6 uur |
| **Fase 4** | **Menu & layout verfijnen:** Overbodige menu-items verbergen en navigatie naar wens inrichten zonder kernwidgets te slopen. | Middel | 3–5 uur |
| **Fase 5** | **Offline GPS → tijdzone voor MP4-video's:** TimeZoneMap toevoegen in Kotlin-cataloguing + lokale opnametijd opslaan/tonen in Dart. Testen met echte reisvideo's uit verschillende tijdzones (bijv. NL, Taiwan, Japan). | Middel–Hoog | 6–12 uur |
| **Fase 6** | **Snelle offline kaart:** Eerst `flutter_map` voorzien van lokale `.pmtiles` + offline `style.json`/fonts + snelle clustering (of indien nodig overstappen op MapLibre). | Hoog | 10–25 uur |
| **Fase 7 (optioneel)** | **Android systeemprullenbak (`IS_TRASHED`):** Alleen doen als je Aves' eigen prullenbak echt wilt vervangen; uitgebreid testen op kopie-mappen. | Hoog (datarisico) | 6–10 uur |

### Eerste mijlpaal (MVP op je telefoon)

De kleinste versie die echt de moeite waard is om dagelijks op je Redmi Note 15 Pro 5G te gebruiken, is **Fase 0 t/m Fase 3**:

* Gebouwd vanuit source met jouw eigen keystore en eigen `applicationId` (draait veilig naast originele Aves).
* Jouw eigen app-naam en icoon.
* Zwart thema met zacht oranje accenten.
* Opent direct in de Explorer op `Pictures/Fotobibliotheek`.
* Alle `*/WhatsApp/*`, `*/LINE/*` en `*/Telegram/*` mappen automatisch verborgen.

Deze mijlpaal kost grofweg **één tot twee weekenden**, raakt geen bestandsoperaties of native database-schema's aan, en geeft je direct vertrouwen in de build- en debug-cyclus met Claude Code.

### Grootste risico's en hoe je ze voorkomt

1. **Dataverlies bij het aanpassen van bestandsbeheer of prullenbak (`IS_TRASHED`):**
* *Preventie:* Raak delete/move/trash-code niet aan tot Fase 7. Maak voor elke test een aparte testmap `Pictures/TestGalerij` met kopieën van 20 foto's/video's en test nieuwe builds eerst daarop — nooit direct op je enige kopie van `Fotobibliotheek` zonder back-up op je laptop.


2. **Keystore kwijtraken:**
* *Preventie:* Android weigert een update-APK als die met een andere sleutel is gesigneerd (je moet de app dan eerst verwijderen en verliest je lokale Aves-database/instellingen). Back-up je `.jks`-bestand en wachtwoorden direct op twee veilige plekken buiten de Git-map, en controleer dat `android/key.properties` in `.gitignore` staat.


3. **Te snel de hele UI verbouwen (merge-hel):**
* *Preventie:* Begin met kleuren, typografie en het verbergen van overbodige menu-items. Schrijf pas eigen schermen als iets echt niet via configuratie of kleine hooks kan.


4. **Dubbele tijdzone-conversie bij video's:**
* *Preventie:* Sommige Android-camera's of bewerkingsapps schrijven *toch* lokale tijd in `creation_time` (niet-standaard MP4), of zetten een ISO 8601-offset in een QuickTime-tag. Log tijdens het testen voor 10 verschillende video's (eigen camera, gedownload, bewerkt, verschillende landen) eerst de ruwe `creation_time`, de gevonden GPS-tijdzone en de berekende tijd voordat je het definitief opslaat.


5. **Claude Code die verouderde Flutter/Aves-API's gokt:**
* *Preventie:* Omdat Aves op Flutter `3.50.2` en AGP 9 zit, heeft Claude Code kans om oudere Flutter/Gradle-patronen voor te stellen. Laat Claude Code altijd **eerst de bestaande bestanden in je clone lezen** (`pubspec.yaml`, `android/app/build.gradle.kts`, het relevante Dart/Kotlin-bestand) voordat het code schrijft, en test na elke kleine wijziging direct met `./flutterw analyze` en een snelle build.


6. **Offline kaart zonder gebundelde fonts/sprites:**
* *Preventie:* Test je kaart altijd in **vliegtuigmodus** nadat je de app-cache hebt gewist. Alleen dan weet je 100% zeker dat geen enkele `style.json`, font (`.pbf`) of sprite stiekem nog via internet wordt opgehaald.