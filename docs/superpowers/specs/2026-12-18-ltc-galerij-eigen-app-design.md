# LTC Galerij — ontwerp eigen app (route B)

*18 dec 2026. Vervangt de Aves-fork (branch `my-gallery` blijft als naslag). Gemaakt met Idries in een brainstorm.*

## 1. Waarom
Idries wil een galerij op zijn telefoon die **precies zijn manier van kijken** volgt. Aves (de fork) werkt voor hem niet:
- Hij moet zoeken naar wat hij wil.
- Er zijn te veel overbodige opties.
- Laden en de kaart zijn traag, en de kaart toonde geen foto's.
- De mappenboom springt bij het doorklikken naar het algemene fotoscherm, in plaats van een eigen plek te blijven.

Die dingen zitten in de kern van Aves. Daarom bouwen we een **eigen, kleine app**, met de sterke onderdelen van andere apps en bibliotheken. Het mag langer duren, als het goed wordt.

## 2. Voor wie en in welke context
- **Eén gebruiker, één telefoon:** Xiaomi Redmi Note 15 Pro 5G, HyperOS, Android 15/16. De app wordt zelf geïnstalleerd, niet via de Play Store.
- **De bibliotheek komt van de LTC-app op de laptop.** Die is de baas: hij maakt jaarmappen en tripmappen onder `Pictures/Fotobibliotheek/` en zet alles met "Naar telefoon" op de telefoon. Sorteren, metadata en het meeste verwijderen doet Idries op de laptop. Op de telefoon verwijdert hij soms in de Xiaomi Galerij.
- **LTC Galerij is dus alleen om te bekijken.** De app verandert niets aan bestanden.

## 3. Doelen
1. Onderin **vier vaste tabs**: **Alles · Mappen · Structuur · Kaart**. Ze staan altijd op dezelfde plek, je hoeft nooit te zoeken.
2. **Structuur** is een eigen plek: je klikt door `Fotobibliotheek` heen en blijft in de tab.
3. **Snel:** het eerste scherm verschijnt meteen vanuit een eigen index. Ook bij tienduizenden bestanden scrollt het soepel.
4. **Een kaart die werkt:** alle foto's met een locatie, in groepjes, snel. Later ook offline.
5. **Juiste tijden**, ook bij video's: de lokale tijd van de plek waar de foto of video gemaakt is.
6. **Rustig uiterlijk:** zwart met zacht oranje (#E8925A) en neutrale grijstinten, zoals de LTC-app. Geen felle kleuren.

## 4. Wat het niet doet
- Bewerken alleen als nieuwe kopie (besluit 22 dec, zie `docs/superpowers/plans/2026-12-22-foto-editor.md`). Verder geen verwijderen, verplaatsen, hernoemen, tags, albums maken of metadata schrijven.
- Geen cloud, geen account, geen AI-zoeken, geen gezichten.
- Niet sorteren of trips maken: dat doet de LTC-app.

## 5. Wanneer het mislukt is (ook als het technisch werkt)
- Iets schuift of springt vanzelf, er komen pop-ups, of Idries moet zoeken naar een functie.
- Bij het doorklikken in Structuur kom je ergens anders uit.
- Een leeg of traag eerste scherm, of een kaart zonder foto's.
- De app wijzigt of wist bestanden.

## 6. Schermen (wat Idries ziet)

### Tabbalk
Onderin, altijd zichtbaar, vier tabs. Elke tab heeft een **eigen terug-geschiedenis**. Wissel je van tab en kom je terug, dan sta je nog op dezelfde plek. Rechtsboven staat één tandwiel voor de instellingen: opnieuw inlezen, versie en uitleg over de verbergregel. Verder zijn er geen menu's.

### Alles
Alle zichtbare foto's en video's in een raster, de nieuwste bovenaan, met een kopje per maand ("december 2026"). Rechts zit een sleepbalk met jaar en maand om snel te scrollen. Tik op een foto en de viewer opent binnen de lijst Alles.

### Mappen
Alle mappen op de telefoon die foto's of video's bevatten, plat onder elkaar, met de map met de nieuwste foto bovenaan. Elke rij toont een miniatuur, de naam, het aantal en het pad als grijze subtekst. Dat zijn ook mappen buiten de bibliotheek, zoals Camera, Screenshots en Download. Tik op een map en je ziet een raster met alleen die map, **binnen de tab Mappen**. Terug brengt je naar de lijst.

### Structuur
Begint in `Pictures/Fotobibliotheek`. Bovenaan een kruimelpad (`Fotobibliotheek › 2026 › Japan`): tik op een deel om daarheen te springen. Daaronder eerst de **submappen** (miniatuur, naam, totaal aantal inclusief submappen) en dan de **foto's van deze map zelf**, in een raster, op hetzelfde scherm. Tik op een submap en je gaat een niveau dieper, in deze tab. Terug gaat een niveau omhoog, tot `Fotobibliotheek`.

**Volgorde:** jaarmappen met het nieuwste jaar bovenaan. Andere mappen op de datum van hun nieuwste foto, de nieuwste bovenaan.

Bestaat `Fotobibliotheek` (nog) niet, dan staat er een rustige melding: "Nog geen Fotobibliotheek op deze telefoon — zet hem erop via de LTC-app."

```
┌─────────────────────────────┐
│ Fotobibliotheek › 2026      │
├─────────────────────────────┤
│ 📁 Japan        412         │
│ 📁 Okinawa       96         │
├─────────────────────────────┤
│ ▢ ▢ ▢ ▢   (foto's van 2026  │
│ ▢ ▢ ▢ ▢    zelf)            │
├──────┬──────┬──────┬────────┤
│Alles │Mappen│Struc.│ Kaart  │
└──────┴──────┴──────┴────────┘
```

### Kaart
Een wereldkaart met alle zichtbare foto's die een locatie hebben, gegroepeerd in bolletjes met een aantal. Tik op een bolletje en de kaart zoomt in. Is de groep klein genoeg (≤ 200 foto's) of ben je ver ingezoomd, dan opent onderin een **strook of raster met die foto's**. Tik daarop en de viewer opent. Fase 1 gebruikt online kaarttegels, fase 2 offline regio's.

### Viewer
Swipen tussen de foto's van de lijst waar je vandaan komt (Alles, een map of de foto's onder een kaartbolletje). Verder:
- inzoomen met knijpen of dubbeltik;
- video's afspelen;
- bewegende foto's van Xiaomi afspelen (later);
- **Info**: datum en tijd in de lokale tijd van de opname, met de tijdzone; de map; afmetingen en grootte; de coördinaten, met een knop "toon op kaart";
- **Delen**, via het Android-deelmenu.

Verder zijn er geen knoppen.

## 7. Regels
- **Verbergregel** (overgenomen uit T-04 van de fork; daar ook de Dart-versie en de tests):
  - Sinds 23 dec: verborgen betekent niet in Alles en Kaart. Onder Mappen staan deze mappen wel, in het blok "Van andere apps".
  - Een pad is verborgen als een van de segmenten `(^|[^a-z0-9])(whatsapp|telegram)` of `(^|[^a-z0-9])line([^a-z0-9]|$)` bevat, hoofdletterongevoelig.
  - **Uitzondering:** alles op of onder `/storage/emulated/0/Pictures/Fotobibliotheek` (hoofdletterongevoelig) blijft zichtbaar. `FotobibliotheekBackup` valt daar niet onder.
  - **Verborgen** moeten zijn: `Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images`, `Pictures/WhatsApp Images`, `Pictures/whatsapp`, `DCIM/LINE`, `Pictures/LINE_MOVIE`, `Android/media/jp.naver.line.android/files`, `Pictures/Telegram`, `Pictures/Telegram Images`, `Android/media/org.telegram.messenger/Telegram/Telegram Video`, `Pictures/FotobibliotheekBackup/WhatsApp`.
  - **Zichtbaar** moeten blijven: `DCIM/Camera`, `Pictures/Skyline`, `Pictures/Online`, `Pictures/Coastline`, `Pictures/Fotobibliotheek`, `…/Fotobibliotheek/2026/WhatsApp`, `…/Fotobibliotheek/2026/Maleisie/Gedeeld via WhatsApp`, `…/Fotobibliotheek/2026/LINE`, `…/Fotobibliotheek/2026/Telegram`, `/storage/emulated/0/pictures/fotobibliotheek/2026/WhatsApp`, plus `null` of een leeg pad.
  - Verborgen bestanden tellen **nergens** mee: niet in lijsten, tellingen, kaartbolletjes of de viewer.
- Wat in de Android-prullenbak staat (`IS_TRASHED`) of nog wordt aangemaakt (`IS_PENDING`), wordt nooit getoond.
- **Tijd per opname** (waterval uit het onderzoek, rapport 3):
  1. `OffsetTimeOriginal` met `DateTimeOriginal`
  2. bij video's: de UTC-`creation_time` met een offline tijdzone via GPS
  3. bij foto's zonder offset: het verschil met de GPS-tijd
  4. als laatste: de tijdzone van de telefoon

  Sorteren gebeurt op het echte moment (UTC). Weergeven gebeurt in de lokale tijd van de opname.
- **Niets springt vanzelf.** Tot fase 4 sorteert de app op MediaStore `DATE_TAKEN`, met `DATE_MODIFIED` als terugval. Correcties uit de achtergrondronde werken pas door in de volgorde bij de volgende start of vernieuwing van een scherm, nooit terwijl je kijkt (keuze van Claude).
- **Viewer-lijst:** de viewer swipet door precies de lijst waar je vandaan kwam, in dezelfde volgorde. In Structuur en Mappen zijn dat alleen de foto's van die map zelf, zonder de submappen (keuze van Claude).
- **Bestanden alleen lezen.** De app vraagt `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO` en `ACCESS_MEDIA_LOCATION` (anders haalt Android de GPS uit de EXIF). Geen toegang tot alle bestanden.

## 8. Aanpakken (overwogen)
| | Aanpak | Voor | Tegen |
|---|---|---|---|
| A | Aves-fork verbouwen | Alles werkt al | De kern (navigatie, laden, kaart) is precies wat stoort. Steeds merge-conflicten. Flutter plus Kotlin |
| **B** | **Eigen app (Kotlin + Jetpack Compose) uit bewezen onderdelen** | Vanaf dag 1 Idries' indeling. Klein en snel. Simpele bouwstraat (alleen Gradle) | De eerste versie duurt langer. Wat we niet bouwen, zit er niet in |
| C | ReFra forken | Moderne Kotlin, kaart met miniaturen | Geen mappenboom, opnieuw iemands indeling slopen |

**Gekozen: B** (door Idries, 18 dec).

## 9. Hoe het gebouwd wordt (keuzes van Claude)
- **Taal en UI:** Kotlin met Jetpack Compose (Material 3) en een eigen thema. minSdk 33, target de nieuwste SDK. Eén module `app`, opgedeeld in packages (`data`, `index`, `ui/alles`, `ui/mappen`, `ui/structuur`, `ui/kaart`, `ui/viewer`).
- **Omvang en doelen** (keuze van Claude):
  - ontworpen voor ±50.000 bestanden;
  - het eerste scherm binnen ~1 s vanuit de index;
  - de eerste keer inlezen (zonder EXIF-ronde) binnen ~1 minuut;
  - rasters via Room-paging (Paging 3);
  - mapgegevens (tellingen, nieuwste datum, omslag) vooraf berekend in een eigen tabel, bijgewerkt bij het inlezen.
- **Index:** de Android-fotodatabase (`MediaStore.Files`, foto's en video's) wordt gespiegeld in een eigen **Room**-database.
  - De eerste keer leest hij alles in. Daarna alleen de verschillen via `GENERATION_MODIFIED`, plus het opruimen van verdwenen ID's.
  - Het inlezen gebeurt bij het starten en bij wijzigingen (ContentObserver).
  - Bij elke start wordt de lijst ID's vergeleken met MediaStore. Verdwenen items (verwijderd op de laptop via sync, of in de Xiaomi Galerij, die naar zijn eigen prullenbak verplaatst) gaan uit de index. Er is ook een knop "Opnieuw inlezen" (keuze van Claude).
  - Een tweede achtergrondronde leest EXIF en video-metadata (GPS, tijdzone). Die vult de index stap voor stap aan, en de schermen werken intussen al.
- **Bibliotheken** (alle open source, licenties per stuk vastgelegd in `docs/referenties.md`):
  - Coil 3 voor miniaturen
  - Media3 / ExoPlayer voor video
  - een zoom-viewer (Telephoto of iets vergelijkbaars)
  - `androidx.exifinterface`
  - MapLibre Android met clustering via een GeoJSON-bron. Tegels online van **OpenFreeMap** (geen sleutel of account nodig), offline later met regionale PMTiles (keuze van Claude)
  - TimeZoneMap of Timeshape voor de offline tijdzone (keuze bij fase 4)
- **Naslag:** voor patronen kijken we naar ReFra (Apache-2.0) en Aves (BSD-3). Overgenomen code krijgt een bronregel.
- **Repo:** dezelfde repo `pouiyhgfc/ltc-galerij`, een nieuwe branch **`main`** voor de eigen app. `my-gallery` (de Aves-fork) blijft bestaan als naslag.
- **Bouwstraat:** GitHub Actions met Gradle.
  - Een PR wordt getest en gecontroleerd met unit-tests en lint.
  - Een push naar `main` geeft een ondertekende release. Dezelfde 4 geheimen.
  - Een mislukte build zet de foutlogs in een issue.
  - De vaste downloadlink blijft hetzelfde.
- **Vast pad:** `/storage/emulated/0/Pictures/Fotobibliotheek` (interne opslag, geen SD-kaart) is een constante.
- **App-ID:** `nl.ltc.galerij` (nieuw). De oude LTC Galerij (de Aves-fork) kan van de telefoon af zodra de nieuwe bruikbaar is.

## 10. Fasering en wie wat doet
**Rollen:**
- **Claude:** het fundament, de index en databasekeuzes, logica die snelheid of juistheid bepaalt, taakkaarten schrijven, en elke PR nakijken en mergen.
- **Opus (Antigravity):** de kaarten van Claude controleren en de schermkaarten verder uitwerken.
- **Gemini (Antigravity):** de schermen en UI bouwen volgens de kaarten, plus tests voor eenvoudige functies.
- **Idries:** testen op de telefoon, issues melden ("Fout" of "Wens") en keuzes maken.

| Fase | Inhoud | Claude | Gemini (Opus checkt de kaarten) | Klaar als |
|---|---|---|---|---|
| 0 Fundament | Gradle-project, thema, vier lege tabs met eigen terug-geschiedenis, scherm voor de toestemmingen, bouwstraat | alles | – | v1.0-alpha staat op de telefoon met de 4 tabs |
| 1 Index + Alles | Room, inlezen en bijwerken, verbergregel (met tests) | index, verbergregel | raster met maandkoppen en sleepbalk | Alles toont de hele telefoon, snel |
| 2 Structuur + Mappen | mappenmodel (boom, tellingen, sortering, met tests) | mappenmodel | Structuur-scherm, Mappen-lijst en mapscherm | Doorklikken blijft in de tab |
| 3 Viewer | swipen, zoomen, video, info, delen | toezicht op geheugen en snelheid | viewer-UI, infopaneel | Bekijken voelt soepel |
| 4 Juiste tijden | EXIF/video-ronde, tijdzone via GPS, sorteren en tonen | alles | infopaneel tonen | Japan-video's staan goed |
| 5 Kaart (online) | MapLibre, clustering, strook met foto's | kaartmotor en data | strook en raster, knop "toon op kaart" | Alle foto's met GPS staan erop, snel |
| 6 Kaart offline | regionale PMTiles, stijl, fonts | alles (eerst de onderzoeksprompt) | – | Werkt in vliegtuigmodus |
| 7 Afmaken | wensen uit issues, bewegende foto's, eventueel trips uit de LTC-app | per wens | per wens | – |

## 11. Aan de bouwer overgelaten
De precieze bibliotheekversies, de package-indeling, de gridgroottes en animaties (rustig, geen opvallende bewegingen), de tekst van de meldingen, en het formaat van de index, binnen de regels hierboven.
