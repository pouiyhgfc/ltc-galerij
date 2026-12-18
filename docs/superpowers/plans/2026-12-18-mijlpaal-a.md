# Mijlpaal A — eerste functionele versie: implementatieplan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Een installeerbare LTC Galerij met vier vaste tabs, waarin Alles, Mappen en Structuur de hele telefoon snel tonen vanuit een eigen index, en een eenvoudige viewer (swipen, zoomen, video, info, delen).

**Architecture:** Eén Android-module (`app`) in Kotlin en Jetpack Compose. MediaStore wordt gespiegeld in Room (`index`). Pure functies (verbergregel, mappenboom, tijdlijn-groepering) staan los van Android en hebben JVM-tests. Elke tab heeft een eigen geneste navigatiegrafiek, met state saving.

**Tech Stack:** Kotlin, Jetpack Compose (Material 3), Navigation Compose, Room + Paging 3, Coil 3, Media3 (ExoPlayer), Telephoto (zoom), JUnit 4. Bouwen via GitHub Actions (Gradle, zonder wrapper in de repo).

**Spec:** `docs/superpowers/specs/2026-12-18-ltc-galerij-eigen-app-design.md` (fases 0–3 daaruit. De tijdzone-ronde, de kaart en offline vallen buiten deze mijlpaal).

## Global Constraints
- **App:** `applicationId` = `nl.ltc.galerij`, appnaam **LTC Galerij**, minSdk 33, target en compile op de nieuwste stabiele SDK.
- **Alleen lezen.** Geen code die bestanden schrijft, wist, verplaatst of hernoemt, en geen metadata-schrijvers.
- **Permissies:** alleen `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO` en `ACCESS_MEDIA_LOCATION`. Geen `MANAGE_EXTERNAL_STORAGE`, geen `INTERNET` in deze mijlpaal.
- **Kleuren:** accent `#E8925A`, en de vlakken `#000000`, `#0B0B0C`, `#121214`, `#1A1A1D` en `#222226`, de lijn `#2C2C30` en neutraal `#8A8A8F`. Alleen een donker thema.
- **Bibliotheekpad:** de constante `/storage/emulated/0/Pictures/Fotobibliotheek`.
- **Teksten in de app:** Nederlands.
- **Versies van bibliotheken:** de nieuwste stabiele versie op het moment van Task 1, opgezocht op Maven Central of in de officiële release notes. Alles staat in `gradle/libs.versions.toml`, niets elders.
- **Werkwijze:** elke taak op een eigen branch `feat/A-xx-...` vanaf `main`, met een PR naar `main`. Verifiëren gebeurt via de PR-build, want lokaal is er geen Android SDK. Claude merget.

## Review Focus
1. **WhatsApp- of LINE-bestanden zonder datum** (`DATE_TAKEN` is null): die moeten op `DATE_MODIFIED` gesorteerd staan, niet in 1970. Getest in Task 5.
2. **`Fotobibliotheek` ontbreekt of is leeg:** Structuur toont de rustige melding, zonder crash of leeg scherm. Getest in Task 7 (model) en Task 8.
3. **Gedeeltelijke toegang** (de gebruiker kiest "Geselecteerde foto's"): de app legt uit dat volledige toegang nodig is, met een knop naar de instellingen. Getest in Task 3.
4. **Tab-state bij draaien van het scherm, of na terugkomen uit de achtergrond:** je blijft op dezelfde plek in elke tab. Geverifieerd in Task 2.
5. **Mapnamen met spaties, accenten en hetzelfde woord in een andere schrijfwijze** (`Japan` / `japan`): die moeten als aparte, correct gesorteerde mappen verschijnen, zonder samen te smelten. Getest in Task 7.

---

### Task 1 (Claude): Fundament en bouwstraat

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`
- Create: `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/AndroidManifest.xml`
- Create: `app/src/main/java/nl/ltc/galerij/MainActivity.kt`, `app/src/main/java/nl/ltc/galerij/ui/theme/LtcTheme.kt`, `app/src/main/java/nl/ltc/galerij/ui/theme/LtcKleuren.kt`
- Create: `app/src/main/res/values/strings.xml`, `app/src/main/res/values/colors.xml`, `app/src/main/res/drawable/ic_launcher_foreground.xml`, `app/src/main/res/drawable/ic_launcher_mono.xml`, `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
- Create: `.github/workflows/ltc-app.yml`, `.gitignore`, `.github/ISSUE_TEMPLATE/{fout.md,wens.md,config.yml}`
- Test: `app/src/test/java/nl/ltc/galerij/ui/theme/LtcKleurenTest.kt`

**Interfaces:**
- Produces: `object LtcKleuren { val accent; val vlak0..vlak4; val lijn; val neutraal }` (type `androidx.compose.ui.graphics.Color`) en `@Composable fun LtcTheme(content: @Composable () -> Unit)`.
- Produces: signing via de omgevingsvariabelen `LTC_STORE_FILE`, `LTC_STORE_PASSWORD`, `LTC_KEY_ALIAS`, `LTC_KEY_PASSWORD`. Alleen een release-signingConfig als `LTC_STORE_FILE` bestaat.
- Produces: `versionCode` = de omgevingsvariabele `LTC_BUILD_NUMBER` (standaard 1), `versionName` = `"1.0.${versionCode}"`.

- [ ] **Step 1: Test schrijven.** `LtcKleurenTest.accentIsZachtOranje`: `assertEquals(Color(0xFFE8925A), LtcKleuren.accent)`, en `vlak0IsZwart`: `assertEquals(Color.Black, LtcKleuren.vlak0)`.
- [ ] **Step 2: Gradle-project en app opzetten.** Volg de Global Constraints. `MainActivity` toont `LtcTheme { Text("LTC Galerij") }`. Het icoon is hetzelfde vectorontwerp als T-02 van de fork (oranje ring met stip op zwart).
- [ ] **Step 3: Workflow `ltc-app.yml`.** Draait op `pull_request` en `push` naar `main`, plus `workflow_dispatch`. Paden `docs/**` en `**.md` worden genegeerd.
  - Java 21 en `gradle/actions/setup-gradle` met een vaste Gradle-versie.
  - Bij een PR: `gradle test lint assembleDebug`.
  - Bij een push naar `main`: de sleutel uit de 4 bestaande secrets (`LTC_STORE_B64` en de rest, met dezelfde controle als in de oude `ltc-build.yml`), `gradle test assembleRelease`, en een release `app-1.0.<run>` met `LTC-Galerij-1.0.<run>.apk` plus een vaste `LTC-Galerij.apk`.
  - Bij een fout: een issue met de laatste 150 logregels.
- [ ] **Step 4: Verifiëren.** Push naar `main` (fundament, nog zonder PR-flow). Verwacht: de check "Bouwen" is groen en er staat een release met `LTC-Galerij.apk`.
- [ ] **Step 5: Docs.** `AGENTS.md`, `OVERDRACHT.md` en `docs/spelregels.md` voor de Kotlin-app (dezelfde regels als bij de fork, maar dan voor deze app), en `docs/referenties.md` met de bibliotheken en hun licenties. Commit.

### Task 2 (Gemini): Tabbalk met vier vaste tabs

**Files:**
- Create: `app/src/main/java/nl/ltc/galerij/ui/LtcApp.kt`, `app/src/main/java/nl/ltc/galerij/ui/Tab.kt`, `app/src/main/java/nl/ltc/galerij/ui/instellingen/InstellingenScherm.kt`
- Modify: `MainActivity.kt` (toont `LtcApp()`)
- Test: `app/src/test/java/nl/ltc/galerij/ui/TabTest.kt`

**Interfaces:**
- Produces: `enum class Tab(val route: String, val label: String) { ALLES("alles","Alles"), MAPPEN("mappen","Mappen"), STRUCTUUR("structuur","Structuur"), KAART("kaart","Kaart") }`
- Produces: `@Composable fun LtcApp()`. Elke tab is een geneste `navigation(route = tab.route)`-grafiek. Tab-wissels gebruiken `popUpTo(startDestination){saveState=true}`, `launchSingleTop=true` en `restoreState=true`. Een tandwiel rechtsboven opent `InstellingenScherm`, met als enige inhoud nu de appversie.
- Produces: een tabscherm heeft het placeholder-scherm `PlaceholderScherm(titel: String)` tot een latere taak het vervangt.

- [ ] **Step 1: Test.** `TabTest.volgordeIsVast`: `assertEquals(listOf("Alles","Mappen","Structuur","Kaart"), Tab.entries.map { it.label })`.
- [ ] **Step 2: Bouwen.** Een `NavigationBar` die altijd zichtbaar is, zonder animaties die schuiven of springen.
- [ ] **Step 3: Verifiëren.** De PR-build is groen. Op de telefoon: wissel tussen de tabs en draai het scherm. De tabbalk blijft, en de juiste tab blijft actief.
- [ ] **Step 4: Commit en PR.**

### Task 3 (Claude): Toestemmingen

**Files:**
- Create: `app/src/main/java/nl/ltc/galerij/toegang/Toegang.kt`, `app/src/main/java/nl/ltc/galerij/toegang/ToegangScherm.kt`
- Modify: `LtcApp.kt` (zolang er geen volledige toegang is, toont hij `ToegangScherm` in plaats van de tabs)
- Test: `app/src/test/java/nl/ltc/galerij/toegang/ToegangTest.kt`

**Interfaces:**
- Produces: `enum class ToegangStatus { VOLLEDIG, GEDEELTELIJK, GEEN }` en `fun bepaalStatus(images: Boolean, video: Boolean, userSelected: Boolean): ToegangStatus`.

- [ ] **Step 1: Test.** `(true,true,false) → VOLLEDIG`, `(false,false,true) → GEDEELTELIJK`, `(false,false,false) → GEEN`, `(true,false,false) → GEEN`.
- [ ] **Step 2: Bouwen.** Vraag alle drie de permissies tegelijk. Bij `GEDEELTELIJK` of `GEEN` volgt een uitleg en de knop "Open instellingen" (`ACTION_APPLICATION_DETAILS_SETTINGS`). Bij terugkomen (`ON_RESUME`) opnieuw controleren.
- [ ] **Step 3: Verifiëren, commit en PR.**

### Task 4 (Claude): Verbergregel

**Files:**
- Create: `app/src/main/java/nl/ltc/galerij/regels/Verbergregel.kt`
- Test: `app/src/test/java/nl/ltc/galerij/regels/VerbergregelTest.kt`

**Interfaces:**
- Produces: `object Verbergregel { const val BIBLIOTHEEK = "/storage/emulated/0/Pictures/Fotobibliotheek"; fun isVerborgen(map: String?): Boolean }`. `map` is een absoluut mappad zonder slash aan het eind.

- [ ] **Step 1: Test.** Alle verborgen en zichtbare paden uit §7 van de spec, letterlijk, als twee `@Test`'s met een lus en `assertTrue`/`assertFalse`, met het pad als melding.
- [ ] **Step 2: Test laten falen** (PR-build rood op deze test).
- [ ] **Step 3: Bouwen.** Dezelfde regex en uitzondering als in de spec.
- [ ] **Step 4: PR-build groen. Commit.**

### Task 5 (Claude): Index (Room plus inlezen uit MediaStore)

**Files:**
- Create: `app/src/main/java/nl/ltc/galerij/index/{MediaItem.kt, MapInfo.kt, IndexDao.kt, IndexDatabase.kt, MediaStoreLezer.kt, Indexeerder.kt, Rij.kt}`
- Test: `app/src/test/java/nl/ltc/galerij/index/{RijNaarItemTest.kt, MapAggregatieTest.kt}`

**Interfaces:**
- Produces: `@Entity data class MediaItem(id: Long /*MediaStore _ID*/, map: String, naam: String, mime: String, isVideo: Boolean, momentUtc: Long /*ms*/, grootte: Long, breedte: Int, hoogte: Int, duurMs: Long?, generatie: Long)`. De index staat op `map` en op `momentUtc`.
- Produces: `@Entity data class MapInfo(pad: String /*PK*/, naam: String, aantal: Int /*alleen deze map*/, nieuwsteUtc: Long, omslagId: Long)`.
- Produces: `data class Rij(id, relativePath, displayName, mime, dateTakenMs: Long?, dateModifiedS: Long, size, width, height, durationMs: Long?, generation: Long)`, `fun Rij.naarItem(volume: String = "/storage/emulated/0"): MediaItem`, en `fun aggregeerMappen(items: List<MediaItem>): List<MapInfo>`.
- Produces: `IndexDao`:
  - `fun alles(): PagingSource<Int, MediaItem>` (`momentUtc DESC, id DESC`)
  - `fun inMap(map: String): PagingSource<Int, MediaItem>`
  - `suspend fun idsInMap(map: String): List<Long>` (suspend: Room staat geen database-werk op de hoofdthread toe)
  - `fun mappen(): Flow<List<MapInfo>>`
  - schrijffuncties voor de indexeerder
- Produces: `class Indexeerder(context)` met `suspend fun bijwerken()` (volledig als de index leeg is, anders `GENERATION_MODIFIED > laatste`, plus het verwijderen van ID's die niet meer bestaan) en een ContentObserver die `bijwerken()` debounced aanroept (1 s).
- Regel: verborgen mappen (`Verbergregel`) komen **niet** in de index. Prullenbak- en pending-items worden uitgesloten met `QUERY_ARG_MATCH_TRASHED`/`PENDING = MATCH_EXCLUDE`.

- [ ] **Step 1: Tests.**
  - `RijNaarItemTest.zonderDateTakenGebruiktModified`: `dateTakenMs=null, dateModifiedS=1700000000` geeft `momentUtc == 1700000000000`.
  - `metDateTaken`: `dateTakenMs` wordt overgenomen.
  - `mapIsAbsoluutZonderSlash`: `relativePath="Pictures/Fotobibliotheek/2026/"` geeft `"/storage/emulated/0/Pictures/Fotobibliotheek/2026"`.
  - `videoHerkend` (mime `video/mp4`).
  - `MapAggregatieTest`: 3 items in 2 mappen geeft de juiste `aantal`, `nieuwsteUtc` en `omslagId` (het nieuwste item).
- [ ] **Step 2: Rood. Step 3: bouwen. Step 4: groen.**
- [ ] **Step 5: Instellingen aanvullen** (spec §6): de regel "Index: N items, M mappen", de knop **Opnieuw inlezen** (die de index leegmaakt en `bijwerken()` volledig draait) en één zin uitleg over de verbergregel. Op de telefoon verifiëren. Commit en PR.

### Task 6 (Gemini): Scherm Alles

**Files:**
- Create: `app/src/main/java/nl/ltc/galerij/ui/alles/{AllesScherm.kt, AllesViewModel.kt, Tijdlijn.kt, MiniatuurCel.kt}`
- Test: `app/src/test/java/nl/ltc/galerij/ui/alles/TijdlijnTest.kt`

**Interfaces:**
- Consumes: `IndexDao.alles()` en `MediaItem` (Task 5).
- Produces: `sealed interface TijdlijnRij { data class Kop(jaar: Int, maand: Int); data class Foto(item: MediaItem) }` en `fun maandSleutel(momentUtc: Long, zone: ZoneId): Pair<Int,Int>`. De koppen worden ingevoegd met `PagingData.insertSeparators`.
- Produces: `@Composable fun MiniatuurCel(item: MediaItem, onClick: () -> Unit)`, die ook door Task 8 en 9 wordt gebruikt. De thumbnail komt van Coil: `AsyncImage(model = Miniatuur(item), contentScale = ContentScale.Crop)` (`nl.ltc.galerij.miniatuur.Miniatuur`, al gebouwd in A-05b: systeem-miniatuur van 256 px, ook voor video's; de ImageLoader is al ingesteld in `MainActivity`). Video's krijgen een duurlabel rechtsonder.
- Kop-tekst: `"december 2026"`, met Nederlandse maandnamen.

- [ ] **Step 1: Test.** `maandSleutel` van 1 januari 2026 00:30 UTC geeft in `Europe/Amsterdam` (2026,1) en in `America/New_York` (2025,12).
- [ ] **Step 2: Bouwen.** `LazyVerticalGrid` met 4 kolommen. De koppen beslaan de volle breedte. Een sleepbalk rechts toont tijdens het slepen een label met "maand jaar". Tik op een foto: `AllesScherm(onOpen: (id: Long) -> Unit)`; Task 10 koppelt dit later aan de viewer met `Bron.Alles`. Tot dan doet de tik in `LtcApp` niets.
- [ ] **Step 3: PR-build groen. Op de telefoon: snel scrollen door de hele telefoon, zonder haperen.** Commit en PR.

### Task 7 (Claude): Mappenboom-model

**Files:**
- Create: `app/src/main/java/nl/ltc/galerij/mappen/MappenBoom.kt`
- Test: `app/src/test/java/nl/ltc/galerij/mappen/MappenBoomTest.kt`

**Interfaces:**
- Consumes: `MapInfo` (Task 5).
- Produces: `data class Knoop(pad: String, naam: String, totaal: Int /*incl. submappen*/, nieuwsteUtc: Long, omslagId: Long)`, `class MappenBoom(mappen: List<MapInfo>)` met `fun kinderen(pad: String): List<Knoop>`, `fun bestaat(pad: String): Boolean` en `fun kruimels(pad: String, wortel: String): List<Pair<String,String>> /* naam, pad */`.
- Sortering van `kinderen`: namen die uit precies 4 cijfers bestaan (jaren) eerst, aflopend. Daarna de rest op `nieuwsteUtc` aflopend, en bij gelijk op naam.
- Een tussenmap zonder eigen foto's (bijv. `Fotobibliotheek` zelf) bestaat als hij een nakomeling met foto's heeft.

- [ ] **Step 1: Tests.**
  - `jarenAflopendDanTripsOpDatum`
  - `totaalTeltSubmappenMee`
  - `tussenmapZonderFotosBestaat`
  - `ontbrekendeBibliotheekBestaatNiet` (lege lijst geeft `bestaat(BIBLIOTHEEK) == false`)
  - `hoofdletterverschilBlijftApart` (`…/2026/Japan` en `…/2026/japan` geven 2 knopen)
  - `kruimelsVanafBibliotheek` (`…/Fotobibliotheek/2026/Japan` geeft `[Fotobibliotheek, 2026, Japan]`)
- [ ] **Step 2: Rood. Step 3: bouwen. Step 4: groen.** Commit en PR.

### Task 8 (Gemini): Scherm Structuur

**Files:**
- Create: `app/src/main/java/nl/ltc/galerij/ui/structuur/{StructuurScherm.kt, StructuurViewModel.kt}`
- Modify: de navigatiegrafiek van de Structuur-tab in `LtcApp.kt`. De route is `structuur/map?pad={pad}`, de start is `Verbergregel.BIBLIOTHEEK`.

**Interfaces:**
- Consumes: `MappenBoom` (Task 7), `IndexDao.inMap()` (Task 5) en `MiniatuurCel` (Task 6).
- Gedrag:
  - Bovenaan het kruimelpad. Tik op een deel: `popBackStack` tot dat pad, of navigeren als het niet in de stack staat.
  - Daarna de submappen (miniatuur, naam, totaal), en daaronder het raster van de foto's van deze map zelf, in één `LazyVerticalGrid`.
  - Tik op een submap: navigeren naar `structuur/map?pad=…` **binnen deze tab**.
  - Terug: de systeem-terug gaat een niveau omhoog via de back stack.
  - Bestaat `BIBLIOTHEEK` niet: de tekst *"Nog geen Fotobibliotheek op deze telefoon — zet hem erop via de LTC-app."*
  - Tik op een foto: `StructuurScherm(pad, onMap: (pad) -> Unit, onKruimel: (pad) -> Unit, onOpen: (pad: String, id: Long) -> Unit)`; Task 10 koppelt `onOpen` aan de viewer met `Bron.Map(pad)`.
  - Omslag van een submap: `AsyncImage(model = knoop.omslag)` (`Knoop.omslag` is een `Miniatuur`, A-07b).

- [ ] **Step 1: Bouwen. Step 2: PR-build groen.**
- [ ] **Step 3: Op de telefoon:** doorklikken blijft in de tab, terug gaat een niveau omhoog, en na een tabwissel sta je nog op dezelfde plek. Commit en PR.

### Task 9 (Gemini): Scherm Mappen

**Files:**
- Create: `app/src/main/java/nl/ltc/galerij/ui/mappen/{MappenScherm.kt, MapScherm.kt}`
- Modify: de grafiek van de Mappen-tab in `LtcApp.kt`. De routes zijn `mappen/lijst` en `mappen/map?pad={pad}`.

**Interfaces:**
- Consumes: `IndexDao.mappen()`, `IndexDao.inMap()` en `MiniatuurCel`.
- Gedrag:
  - Een lijst van **alle** `MapInfo` op `nieuwsteUtc` aflopend: miniatuur, naam, aantal, en het pad grijs met `/storage/emulated/0/` weggelaten.
  - Tik op een map: `MapScherm`, een raster van alleen die map, binnen de tab.
  - Tik op een foto: `StructuurScherm(pad, onMap: (pad) -> Unit, onKruimel: (pad) -> Unit, onOpen: (pad: String, id: Long) -> Unit)`; Task 10 koppelt `onOpen` aan de viewer met `Bron.Map(pad)`.
  - Omslag van een submap: `AsyncImage(model = knoop.omslag)` (`Knoop.omslag` is een `Miniatuur`, A-07b).

- [ ] **Step 1: Bouwen. Step 2: PR-build groen. Step 3: Op de telefoon gecontroleerd. Commit en PR.**

### Task 10 (Gemini, Claude kijkt het geheugengebruik na): Viewer

**Files:**
- Create: `app/src/main/java/nl/ltc/galerij/ui/viewer/{Bron.kt, ViewerScherm.kt, ViewerViewModel.kt, InfoPaneel.kt}`
- Modify: `LtcApp.kt` (de route `viewer?bron={bron}&id={id}` in elke tabgrafiek, zodat terug naar dezelfde tab gaat)

**Interfaces:**
- Produces: `sealed interface Bron { data object Alles; data class Map(val pad: String) }` (route-encodering: `alles` of `map:<urlencoded pad>`) en `fun onOpen(bron: Bron, id: Long)`, de navigatie-callback die Task 6, 8 en 9 aanroepen.
- Gedrag:
  - Een `HorizontalPager` over de ID's van de bron, in dezelfde volgorde als het raster. Hij start op `id`.
  - Foto's met de Telephoto-zoom (knijpen en dubbeltik). Video's met de Media3-speler, die pas start als je op play tikt en stopt als je wegswipet.
  - Twee knoppen: **Info** (een sheet met datum en tijd in de tijdzone van de telefoon, voorlopig tot fase 4, map, afmetingen, grootte en duur) en **Delen** (`ACTION_SEND` met de content-URI).
  - Geen andere knoppen.

- [ ] **Step 1: Bouwen. Step 2: PR-build groen.**
- [ ] **Step 3: Op de telefoon:** 50 foto's snel swipen zonder haperen of crash, een video afspelen en wegswipen (geluid stopt), Info en Delen. Commit en PR.

### Task 11 (Claude): Eindcontrole mijlpaal A

- [ ] **Step 1:** Alle PR's gemerged en de release op `main` gebouwd. `OVERDRACHT.md` bijwerken (stand en volgende stap: fase 4, juiste tijden).
- [ ] **Step 2:** Een controle tegen §3 tot en met §7 van de spec en de Review Focus, met een lijst wat er werkt en wat niet. Idries test en meldt issues.
- [ ] **Step 3:** De oude Aves-app (`deckers.thibault.aves.ltc`) mag Idries van zijn telefoon verwijderen.

**Uitvoering:** Claude doet Task 1, 3, 4, 5, 7 en 11. Gemini (in Antigravity) doet Task 2, 6, 8, 9 en 10, steeds één taak en één PR tegelijk. Claude kijkt elke PR na en merget. De volgorde is 1 → 2 → 3 → 4 → 5 → 6 → 7 → 8 → 9 → 10 → 11. Task 4 en 7 kunnen parallel met de schermtaken.
