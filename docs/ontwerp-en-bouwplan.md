# LTC Bestanden: ontwerp en bouwplan

Stand: 30 december 2026. Voor in de repo: `docs/ontwerp-en-bouwplan.md`.

> **Voor wie dit uitvoert (AI):** gebruik superpowers:subagent-driven-development of superpowers:executing-plans, en Idries' skill `taken-verdelen`. Deel 1 is het ontwerp en is bindend. Deel 2 is het bouwplan voor stap 1 en 2. Stap 3 tot en met 5 krijgen elk een eigen plan, nadat Idries de vorige stap heeft beoordeeld.

---

# Deel 1. Ontwerp

## Wat het wordt
Een eigen Android-bestandsbeheerder die werkt zoals X-plore (twee panelen, mappenboom), maar rustig en simpel. Helemaal zelf gebouwd. Van GPL-apps worden alleen ideeën gebruikt, geen code.

## Harde regels
1. Geen bestand gaat verloren of staat half onder zijn echte naam, ook niet na uitval, volle opslag of een losgetrokken stick.
2. Verwijderen gaat naar een eigen prullenbak. Definitief wissen kan alleen daar, na bevestiging. Niets verdwijnt vanzelf.
3. Overschrijven gebeurt nooit zonder vraag. Het oude bestand gaat naar de prullenbak.
4. Bestaat een map al, dan worden de mappen samengevoegd. Nooit in zijn geheel vervangen.
5. De knop die kopieert of verplaatst noemt altijd de doelmap.
6. Geen internetrecht, reclame, account of tracking.
7. Alle tekst in het Nederlands.

Bij twijfel gaan regel 1 tot en met 5 voor uiterlijk en snelheid.

## Correcties op het onderzoeksrapport
Het rapport is zonder internet gemaakt. Deze punten zijn nagekeken of getest, en gaan vóór het rapport.

| Rapport zegt | Werkelijkheid | Gevolg |
|---|---|---|
| Hernoem het tijdelijke bestand "atomair" (`ATOMIC_MOVE`) naar de eindnaam. | **Getest (Java op Linux):** `ATOMIC_MOVE` en `renameTo` overschrijven een bestaand bestand zonder melding. Dat breekt regel 3. | Altijd eerst controleren of de naam vrij is (taak 7). |
| Niet genoemd. | **Getest:** `Files.move` zonder opties kopieert stil naar een andere opslag en wist de bron, zonder controle. | Verboden in de code. Alleen `ATOMIC_MOVE` na een controle (taak 7). |
| Teruglezen na `fsync` bewijst dat de bytes goed op de opslag staan. | Niet zeker: Android leest dan vaak uit het werkgeheugen. | Het blijft een nuttige controle, geen bewijs. Alleen waar het telt (zie Veilig kopiëren). |
| Vergelijk de fotomap met de lijst van de laptop ("2 afwijkingen"). | Die lijst staat in de privé-map van LTC Galerij. Een andere app kan er niet bij. | Vervalt. Alleen een waarschuwing op basis van de map. |
| Extra directe melding naar LTC Galerij, met dezelfde sleutel. | LTC Galerij luistert al naar MediaStore en werkt na 1 seconde bij. | Vervalt. MediaStore bijwerken is genoeg. |
| Room-database voor logboek, index en meer. | Niet nodig voor versie 1. Een logboek in gewone bestanden is op een computer te testen met een echt afgeschoten proces. | Geen database in versie 1. |
| 50 toestellen "niet als zeker overnemen". | Gecontroleerd bij Google: gratis, tot 50 toestellen, geen ID-bewijs. | Regelen vóór delen met vrienden (stap 5). |
| Niet genoemd. | Android maakt op gedeelde opslag geen verschil tussen `Foto.jpg` en `foto.jpg`. FAT32 kan geen bestand van 4 GB of meer aan en weigert tekens als `:` en `?`. | Vooraf controleren (taak 6 en 10). |
| SD-kaart testen. | Xiaomi noemt voor deze telefoon geen SD-kaart. | "Andere opslag" is een USB-stick. |
| Vegen tussen panelen uitzetten. | Het teruggebaar werkt alleen aan de schermrand. | Vaste A/B-knoppen, en vegen mag ook. |

## Functies van versie 1
1. Twee panelen (A en B) met een mappenboom. Staand zie je er één, liggend allebei.
2. Bladeren, sorteren, verborgen bestanden, map maken, hernoemen, eigenschappen.
3. Kopiëren en verplaatsen, met de doelmap op de knop.
4. Naamconflict: overslaan, beide bewaren of overschrijven. Mappen samenvoegen.
5. Prullenbak met terugzetten, en na verwijderen een knop "Ongedaan maken".
6. Voortgang, doorgaan op de achtergrond en herstel na uitval.
7. Favorieten.
8. Zoeken op naam, in deze map of in de hele opslag. Live, zonder index.
9. Opslag: welke mappen de meeste ruimte innemen, met de prullenbak apart.
10. Zip openen en uitpakken.

**Later:** zip maken, 7z en rar, tekst en pdf in de app, een zoekindex (alleen als live zoeken over de hele opslag op de telefoon langer dan 5 seconden duurt), wifi en cloud.
**Nooit:** root, app-beheer, opschoonfuncties, automatisch wissen.

Tekst, pdf en andere bestanden openen in de app die Android ervoor heeft.

## Schermen
- **Onderin vier vaste knoppen:** Mappen, Favorieten, Zoeken, Opslag. Bij een selectie staat op dezelfde plek, met dezelfde hoogte: Kopieer, Verplaats, Verwijder, Meer.
- **Bovenin Mappen:** knop A en knop B met hun mapnaam, Prullenbak en Instellingen. Je wisselt van paneel met de knop of door te vegen.
- **Tikken** op een map klapt hem open in de boom, op een bestand opent het. **Lang drukken** of tikken op het vakje selecteert. Slepen van bestanden bestaat niet.
- **Terug:** eerst een open venster dicht, dan de selectie weg, dan de laatst geopende map dicht, dan de app uit.
- **Doelmap:** Kopieer en Verplaats openen een scherm met bron, doel (standaard de map van het andere paneel), vrije ruimte, "Andere map" en een knop zoals "Verplaats naar Download".
- **Fotomap:** in `Pictures/Fotobibliotheek` (aan te passen in Instellingen) staat een vaste regel "Beheerd door je laptop". Bij verwijderen, hernoemen, verplaatsen of overschrijven volgt één vraag: "De laptop kan dit terugzetten. Toch doen?" Na "Toch doen" vraagt de app het niet meer tot hij opnieuw start.
- **Herstel:** alleen als er een opdracht is afgebroken, staat bovenaan Mappen een vaste regel met een knop "Bekijken".
- **Uiterlijk:** zwart `#000000`, vlakken `#121214` en `#1A1A1D`, lijn `#2C2C30`, accent `#E8925A`, tekst `#EDEDED`, bijtekst `#9E9EA3`. Letters minstens gewicht 500, bestandsnamen 600. Geen wit met oranje in één icoon. Geen schuivende animaties.

## Opbouw
Twee modules:
- **`kern`**: gewone Kotlin zonder Android. Lezen, plannen, kopiëren, prullenbak, logboek en herstel. Volledig te testen op een computer.
- **`app`**: schermen, rechten, achtergronddienst, miniaturen en openen in andere apps. Raakt zelf nooit een bestand van de gebruiker aan; dat gaat altijd via `kern`.

Er loopt altijd hooguit één opdracht die bestanden wijzigt. De rest wacht.

## Veilig kopiëren en verplaatsen
**Kopiëren van één bestand**
1. Schrijf naar `.ltc-tmp-<opdracht>-<nummer>` in de doelmap.
2. `fsync`, sluiten en de grootte vergelijken.
3. Is het doel een andere opslag, lees dan terug en vergelijk SHA-256 met wat uit de bron is gelezen.
4. Controleer of grootte en datum van de bron nog gelijk zijn aan het begin. Zo niet: mislukt.
5. Zet de datum van de bron op de kopie. Lukt dat niet, dan is dat geen fout.
6. Bij overschrijven: het oude bestand naar de prullenbak.
7. Controleer dat de eindnaam vrij is en hernoem. Mislukt dat na stap 6, zet dan het oude bestand terug.

**Verplaatsen op dezelfde opslag:** controleren dat de naam vrij is, dan hernoemen. Een hele map gaat in één keer, tenzij de doelmap al bestaat; dan wordt er per bestand samengevoegd.

**Verplaatsen naar een andere opslag:** eerst kopiëren zoals hierboven, dan `fsync` op de doelmap, dan in het logboek "kopie klaar", dan pas de bron weg. Lukt de `fsync` op de doelmap niet, dan blijft de bron staan en meldt de app dat. De bron gaat niet naar de prullenbak, want het gecontroleerde bestand staat al op de nieuwe plek. Bronmappen worden alleen weggehaald als ze leeg zijn.

**Mislukt of overgeslagen:** de bron blijft staan en de opdracht gaat door met het volgende bestand. Bij volle opslag of een verdwenen opslag stopt de hele opdracht. Aan het eind staat er een lijst van wat niet is gelukt.

**Bekende grens:** maakt een andere app in de fractie tussen controle en hernoemen precies dezelfde bestandsnaam aan, dan kan Android dat niet tegenhouden. Dat wordt aanvaard.

## Prullenbak
- Op elke opslag een map `.LTC-Prullenbak` met `.nomedia`. Per item een map `items/<uuid>/` met `meta.json` en `inhoud` (het bestand of de hele map).
- Eerst `meta.json`, dan het item erheen hernoemen. Nooit kopiëren.
- Bij de-installeren blijft de prullenbak staan. Na opnieuw installeren leest de app hem weer in.
- Terugzetten: ontbreekt de oude map, dan wordt die gemaakt. Is de naam bezet, dan geldt dezelfde vraag als bij een naamconflict.
- Is verwijderen naar de prullenbak niet mogelijk, dan gebeurt er niets en meldt de app waarom.

## Herstel na uitval
Het logboek zegt welke opdracht open stond; de schijf zegt hoe ver hij was. Het herstel wist nooit een bestand dat de gebruiker zelf had.

| Wat er gevonden wordt | Wat de app doet |
|---|---|
| `.ltc-tmp-…` uit het logboek, en de bron bestaat nog | Tijdelijk bestand verwijderen. |
| `.ltc-tmp-…` uit het logboek, en de bron is weg | Bewaren en melden. Het kan het enige exemplaar zijn. |
| Oud bestand in de prullenbak door overschrijven, en de eindnaam is leeg | Oud bestand terugzetten. |
| "Kopie klaar" staat in het logboek en de bron bestaat nog | Bron laten staan en melden. Idries kiest: bron naar de prullenbak of beide houden. |
| Opslag is er niet (stick eruit) | Niets doen, bewaren tot hij terug is. |

De app gaat niet zelf verder met een afgebroken opdracht. De knop "Opnieuw" maakt een nieuwe opdracht met een nieuw id; wat al klaar is, komt dan als naamconflict terug. Herstel draait nooit tegelijk met een andere opdracht.

---

# Deel 2. Bouwplan

**Doel:** een app waarmee Idries veilig door zijn bestanden kan bladeren (stap 1), en een bewezen veilige bestandsmotor (stap 2) die daarna aan de app wordt gekoppeld.

**Aanpak:** eerst alleen lezen in de app. Daarna komt de motor los in `kern`, met tests die een echt proces hard afbreken. Pas als die groen zijn, mag de app iets wijzigen.

**Techniek:** gelijk aan LTC Galerij: Kotlin 2.5.0, AGP 9.5.3, Gradle 9.9.4, Compose BOM 2025.12.00, Material 3, Navigation Compose 2.10.2, Coil 3.3.0, Java 21. Extra: `kotlinx-serialization-json` en `kotlinx-coroutines` (nieuwste stabiele versie, opzoeken bij taak 1). Geen Room, geen Media3.

## Vaste afspraken
- Repo `pouiyhgfc/ltc-bestanden`, pakket en applicationId `nl.ltc.bestanden`, appnaam **LTC Bestanden**.
- minSdk 33, targetSdk 36, compileSdk 37, alleen `arm64-v8a`.
- Rechten in stap 1: alleen `MANAGE_EXTERNAL_STORAGE`. `INTERNET` en `ACCESS_NETWORK_STATE` nooit.
- In stap 1 en 2 bevat `app` geen code die bestanden schrijft, hernoemt of wist buiten de eigen app-map.
- `Files.move` zonder `ATOMIC_MOVE`, `File.renameTo`, `File.delete` en `deleteRecursively` zijn alleen toegestaan in de bestanden die dit plan daarvoor noemt.
- Kleuren alleen uit `LtcKleuren`. Alle tekst Nederlands, in `strings.xml`.
- Per taak een eigen branch en PR. Tests nooit afzwakken of overslaan om ze groen te krijgen.
- Geen persoonlijke gegevens in de repo.

## Extra aandacht
1. **Map in zichzelf kopiëren of verplaatsen** wordt geweigerd vóór er iets gebeurt (taak 10).
2. **Kopiëren naar dezelfde map** geeft "beide bewaren", nooit "overschrijven" (taak 10).
3. **Bron verandert tijdens het kopiëren** (een video die nog wordt opgenomen): mislukt, bron blijft (taak 8).
4. **Namen met alleen een ander hoofdlettertype** gelden als dezelfde naam (taak 6 en 10).
5. **Geen toegang tot een map** geeft een regel "Geen toegang", geen lege map (taak 4).

---

## Stap 1. Kijken (alleen lezen)

### Taak 1: Fundament en bouwstraat
**Bestanden:** `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `kern/build.gradle.kts`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/nl/ltc/bestanden/MainActivity.kt`, `app/src/main/java/nl/ltc/bestanden/ui/theme/{LtcKleuren,LtcTheme}.kt`, `.github/workflows/bouwen.yml`, `hulp/controleer-rechten.sh`, `AGENTS.md`, `docs/referenties.md`. Test: `app/src/test/java/nl/ltc/bestanden/ui/theme/LtcKleurenTest.kt`.

**Levert:** `object LtcKleuren` met `accent` `#E8925A`, `vlak0` `#000000`, `vlak2` `#121214`, `vlak3` `#1A1A1D`, `lijn` `#2C2C30`, `neutraal` `#9E9EA3` en `tekst` `#EDEDED`, `@Composable fun LtcTheme(content)`. Ondertekenen met dezelfde vier geheimen als LTC Galerij (`LTC_STORE_B64`, `LTC_STORE_PASSWORD`, `LTC_KEY_ALIAS`, `LTC_KEY_PASSWORD`).

- [ ] Test: `LtcKleuren.accent == Color(0xFFE8925A)` en `vlak0 == Color.Black`.
- [ ] `kern` is een `kotlin("jvm")`-module zonder Android. `app` hangt af van `kern`.
- [ ] Workflow naar het voorbeeld van `ltc-app.yml` uit LTC Galerij, zonder de stap "Zoekbestanden ophalen". PR: `gradle test lint assembleDebug`. Push naar `main`: ondertekende release met de vaste naam `LTC-Bestanden.apk`.
- [ ] `hulp/controleer-rechten.sh <manifest>` geeft foutcode 1 als `INTERNET` of `ACCESS_NETWORK_STATE` in het samengevoegde manifest staat. Draait in elke build. Controleer één keer met een manifest waarin `INTERNET` staat dat hij echt faalt.
- [ ] Klaar: build groen en de APK staat als release klaar.

### Taak 2: Vier vaste knoppen
**Bestanden:** `ui/LtcApp.kt`, `ui/Tab.kt`, en per tab een leeg scherm in `ui/{mappen,favorieten,zoeken,opslag}/`. Test: `ui/TabTest.kt`.

**Levert:** `enum class Tab(val route: String, @StringRes val titel: Int) { MAPPEN, FAVORIETEN, ZOEKEN, OPSLAG }`.

- [ ] Test: de volgorde is Mappen, Favorieten, Zoeken, Opslag en alle routes zijn verschillend.
- [ ] De balk staat vast, zonder animatie. Elke tab onthoudt zijn plek bij wisselen en draaien. Zoeken en Opslag tonen "Komt in stap 4".

### Taak 3: Toegang vragen
**Bestanden:** `toegang/Toegang.kt`, `ui/toegang/ToegangScherm.kt`.

**Levert:** `class Toegang(context) { fun heeft(): Boolean; fun openInstellingen() }`, met `Environment.isExternalStorageManager()` en `ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION`.

- [ ] Zonder toegang toont de app één scherm met uitleg en een knop. Bij terugkomst (`onResume`) controleert hij opnieuw en gaat zonder extra tik door.
- [ ] Trekt de gebruiker het recht later in, dan komt dit scherm terug en crasht er niets.

### Taak 4: Opslag en mappen lezen
**Bestanden:** `kern/.../Opslag.kt`, `kern/.../MapLezer.kt`, `app/.../opslag/AndroidOpslagen.kt`. Test: `kern/.../MapLezerTest.kt`.

**Levert:**
```kotlin
data class Opslag(val id: String, val naam: String, val wortel: File, val isFat: Boolean, val verwijderbaar: Boolean)
interface Opslagen { fun alle(): List<Opslag>; fun van(bestand: File): Opslag? }
data class Item(val bestand: File, val naam: String, val isMap: Boolean, val grootte: Long, val gewijzigd: Long, val verborgen: Boolean)
enum class Sortering { NAAM, DATUM, GROOTTE }
sealed interface MapInhoud { data class Goed(val items: List<Item>) : MapInhoud; data object GeenToegang : MapInhoud; data object Weg : MapInhoud }
class MapLezer { fun lees(map: File, sortering: Sortering, oplopend: Boolean, metVerborgen: Boolean): MapInhoud }
```
- [ ] Tests: mappen staan altijd vóór bestanden; `foto2` komt vóór `foto10`; verborgen bestanden ontbreken als `metVerborgen` onwaar is; `.LTC-Prullenbak` en `.ltc-tmp-*` ontbreken altijd; een niet bestaande map geeft `Weg`; een map zonder leesrecht geeft `GeenToegang` (als root uitvoeren maakt deze test ongeldig, dus draai hem als gewone gebruiker).
- [ ] Test met 10.000 bestanden: alle 10.000 gevonden, in de juiste volgorde.
- [ ] `AndroidOpslagen` gebruikt `StorageManager.storageVolumes`. `isFat` is waar voor elke opslag die verwijderbaar is, behalve als het bestandssysteem aantoonbaar exFAT is. `van()` kiest de langste passende wortel.

### Taak 5: Boom en panelen
**Bestanden:** `kern/.../Boom.kt`, `ui/mappen/{MappenScherm,Paneel,PaneelViewModel,BestandRij}.kt`. Test: `kern/.../BoomTest.kt`.

**Levert:**
```kotlin
data class BoomRij(val item: Item, val diepte: Int, val open: Boolean, val status: MapInhoud?)
data class Weergave(val sortering: Sortering, val oplopend: Boolean, val metVerborgen: Boolean)
class Boom(private val lezer: MapLezer, val wortel: File, weergave: Weergave) {
  val rijen: StateFlow<List<BoomRij>>
  val huidigeMap: StateFlow<File>   // de laatst geopende map; de wortel als er niets open is
  suspend fun klapOpen(map: File); fun klapDicht(map: File)
  suspend fun ververs(map: File); suspend fun zetWeergave(weergave: Weergave)
}
```
- [ ] Tests: openen voegt kinderen direct onder de map toe met `diepte + 1`; dichtklappen haalt ook geopende submappen weg; na `ververs` blijven geopende mappen open; is de huidige map intussen verwijderd, dan wordt `huidigeMap` de dichtstbijzijnde map die nog bestaat.
- [ ] Lezen gebeurt buiten de UI-draad. Een geannuleerde `klapOpen` laat de boom zoals hij was.
- [ ] Is er meer dan één opslag, dan toont het paneel bovenaan een vaste keuze tussen de opslagen. Elke opslag heeft zijn eigen `Boom`.
- [ ] Staand: `HorizontalPager` met twee pagina's en de knoppen A en B. Liggend: twee kolommen. Elk paneel onthoudt zijn map en scrollplek, ook na opnieuw starten.
- [ ] `FileObserver` alleen op de huidige map van elk paneel, met 500 ms rust. Bij terugkomst in de app worden beide panelen ververst.
- [ ] Miniaturen met Coil, alleen voor zichtbare rijen.

### Taak 6: Openen, favorieten en naamregels
**Bestanden:** `openen/Openen.kt`, `favorieten/Favorieten.kt`, `ui/favorieten/FavorietenScherm.kt`, `kern/.../NaamRegels.kt`. Tests: `FavorietenTest.kt`, `NaamRegelsTest.kt`.

**Levert:**
```kotlin
class Favorieten(bestand: File) { fun alle(): List<File>; fun voegToe(map: File); fun haalWeg(map: File); fun verplaats(van: Int, naar: Int) }
object NaamRegels {
  fun fout(naam: String, opFat: Boolean): String?   // null = goed, anders Nederlandse uitleg
  fun gelijk(a: String, b: String): Boolean          // hoofdletters tellen niet
  fun genummerd(naam: String, isMap: Boolean, bezet: Set<String>): String
}
```
- [ ] Tests `fout`: leeg, `.`, `..`, met `/` en langer dan 255 bytes in UTF-8 zijn fout; `a:b.txt` is alleen fout met `opFat`; `foto 😀.jpg` is goed.
- [ ] Tests `genummerd`: `a.txt` met bezet `{A.TXT}` geeft `a (2).txt`; is ook `a (2).txt` bezet, dan `a (3).txt`; de map `v1.2` geeft `v1.2 (2)`.
- [ ] Openen via `FileProvider`, `ACTION_VIEW` en alleen leesrecht. Kan geen app het openen, dan volgt een melding.
- [ ] Een favoriet waarvan de map weg is, blijft staan met "Niet gevonden".

**Stop: Idries test stap 1 op zijn telefoon.** Goed is: eigen mappen openen zonder haperen, een map met 10.000 bestanden toont binnen 0,5 seconde de eerste rijen, en wisselen tussen A en B voelt goed. Smaak en indeling worden hier aangepast.

---

## Stap 2. De veilige motor (alleen `kern`)

Alle bestanden in `kern/src/main/kotlin/nl/ltc/bestanden/kern/`. De app verandert niet.

### Taak 7: Veilig hernoemen
**Bestand:** `Hernoemer.kt` (mag als enige `ATOMIC_MOVE` gebruiken). Test: `HernoemerTest.kt`.

**Levert:**
```kotlin
class BestaatAlFout(val doel: File) : IOException()
class AndereOpslagFout(val doel: File) : IOException()
object Hernoemer { fun hernoem(bron: File, doel: File) }
```
- [ ] Test: bestaat het doel, dan `BestaatAlFout`, en beide bestanden hebben nog hun eigen inhoud.
- [ ] Test: ligt het doel op een andere opslag, dan `AndereOpslagFout`, de bron bestaat nog en het doel niet.
- [ ] Test: `foto.jpg` naar `Foto.jpg` in dezelfde map lukt, ook op de FAT-proefopslag.
- [ ] Werkwijze: alleen doorgaan met `ATOMIC_MOVE` als `Files.notExists(doel, NOFOLLOW_LINKS)` waar is, of als het doel hetzelfde bestand is als de bron. In elk ander geval `BestaatAlFout`, ook als Android niet kan zeggen of het doel bestaat (`exists` en `notExists` zijn dan allebei onwaar). Zet `AtomicMoveNotSupportedException` om in `AndereOpslagFout`. Nooit terugvallen op kopiëren.

### Taak 8: Veilig kopiëren van één bestand
**Bestand:** `Kopieerder.kt`. Test: `KopieerderTest.kt`.

**Levert:**
```kotlin
enum class Stap { TMP_GEMAAKT, TMP_HALF, TMP_KLAAR, GECONTROLEERD, OUD_IN_PRULLENBAK, HERNOEMD, GEMELD, BRON_WEG }
class BronVeranderdFout(val bron: File) : IOException()
class ControleFout(val bron: File) : IOException()
class Kopieerder(private val opStap: (Stap) -> Unit = {}) {
  fun tijdelijkPad(doelMap: File, opdrachtId: String, nummer: Int): File   // .ltc-tmp-<opdracht>-<nummer>
  /** Schrijft de bron naar tijdelijk en controleert. Hernoemt nog niet. */
  fun schrijf(bron: File, tijdelijk: File, leesTerug: Boolean, bytesKlaar: (Long) -> Unit, gestopt: () -> Boolean)
}
```
- [ ] Tests: inhoud en datum zijn gelijk (datum met 2 seconden speling); een leeg bestand werkt; bij `gestopt` volgt `CancellationException` en is er geen tijdelijk bestand over; bij een volle proefopslag volgt `IOException`, is er geen tijdelijk bestand over en is de bron gelijk.
- [ ] Test: groeit de bron tijdens het kopiëren, dan `BronVeranderdFout` en geen tijdelijk bestand.
- [ ] Test: wijzigt het tijdelijke bestand tussen `TMP_KLAAR` en de controle (via `opStap`), dan `ControleFout` bij `leesTerug = true`.
- [ ] Blokken van 1 MB. `TMP_HALF` wordt één keer gemeld, na het eerste blok. `fsync` vóór `TMP_KLAAR`.

### Taak 9: Prullenbak
**Bestand:** `Prullenbak.kt` (mag wissen, alleen binnen `.LTC-Prullenbak`). Test: `PrullenbakTest.kt`.

**Levert:**
```kotlin
enum class Reden { VERWIJDERD, OVERSCHREVEN }
@Serializable data class PrulMeta(val id: String, val oudPad: String, val isMap: Boolean, val grootte: Long, val verwijderdOp: Long, val reden: Reden, val opdrachtId: String?)
data class PrulItem(val meta: PrulMeta?, val map: File, val inhoud: File)
class Prullenbak(private val opslagen: Opslagen) {
  fun weg(bestand: File, reden: Reden, opdrachtId: String? = null): PrulItem
  fun alles(opslag: Opslag): List<PrulItem>
  fun zetTerug(item: PrulItem, doel: File)       // BestaatAlFout als het doel bezet is
  fun wisDefinitief(item: PrulItem)
}
```
- [ ] Tests: na `weg` en `zetTerug` is een map met submappen byte voor byte gelijk; ontbreekt de oude map, dan wordt die gemaakt; een item zonder leesbare `meta.json` staat toch in `alles` met `meta = null`; een item zonder `inhoud` staat er niet in; twee keer hetzelfde pad verwijderen geeft twee items.
- [ ] Tests: de wortel van een opslag en de prullenbak zelf kunnen niet weg; lukt het hernoemen niet, dan staat het origineel er nog.
- [ ] Test: `wisDefinitief` weigert een item buiten `.LTC-Prullenbak/items`, en volgt geen koppelingen (symlinks).
- [ ] `meta.json` wordt geschreven met tijdelijk bestand, `fsync` en `Hernoemer`. `.nomedia` wordt gemaakt als hij ontbreekt.

### Taak 10: Plannen vóór er iets gebeurt
**Bestand:** `PlanMaker.kt`. Test: `PlanMakerTest.kt`.

**Levert:**
```kotlin
enum class Soort { KOPIEER, VERPLAATS }
@Serializable data class Opdracht(val id: String, val soort: Soort, val bronnen: List<String>, val doelMap: String)
enum class Keuze { OVERSLAAN, BEIDE, OVERSCHRIJVEN }
data class Conflict(val bron: File, val doel: File, val magOverschrijven: Boolean, val standaard: Keuze)
sealed interface Verkenning { data class Goed(val conflicten: List<Conflict>) : Verkenning; data class Geweigerd(val uitleg: String) : Verkenning }
sealed interface Handeling {
  data class MaakMap(val doel: File) : Handeling
  data class HernoemGeheel(val bron: File, val doel: File) : Handeling
  /** hernoemen = verplaatsen op dezelfde opslag; vervangt = het bestaande doel gaat eerst naar de prullenbak */
  data class Bestand(val bron: File, val doel: File, val grootte: Long, val hernoemen: Boolean, val vervangt: Boolean) : Handeling
  data class RuimLegeMap(val bron: File) : Handeling
}
data class Plan(val opdracht: Opdracht, val handelingen: List<Handeling>, val overgeslagen: List<File>, val bytesNodig: Long, val andereOpslag: Boolean)
sealed interface PlanUitkomst { data class Goed(val plan: Plan) : PlanUitkomst; data class Geweigerd(val uitleg: String) : PlanUitkomst }
class PlanMaker(private val opslagen: Opslagen) {
  fun verken(opdracht: Opdracht): Verkenning                                  // eerst: wat moet er gevraagd worden
  fun maak(opdracht: Opdracht, keuzes: Map<Conflict, Keuze>): PlanUitkomst     // daarna: alle doelpaden definitief
}
```
- [ ] Geweigerd met Nederlandse uitleg: map in zichzelf of een submap; te weinig ruimte (`bytesNodig` plus 64 MB); een bestand van 4 GB of meer naar FAT; een naam die op FAT niet mag; doelmap weg of niet schrijfbaar; verplaatsen naar de map waar het al staat.
- [ ] Volgorde van regels bij een bezette naam:
  1. Kopiëren naar de eigen map, of twee bronnen met dezelfde naam: één conflict voor het hele item, `magOverschrijven = false`, `standaard = BEIDE`.
  2. Bestand tegenover map, of andersom: één conflict voor het hele item, `magOverschrijven = false`, `standaard = OVERSLAAN`.
  3. Map tegenover map: geen conflict maar samenvoegen, per bestand opnieuw deze regels.
  4. Bestand tegenover bestand: conflict met `magOverschrijven = true`, `standaard = OVERSLAAN`.
- [ ] Ontbreekt een keuze, dan geldt `standaard`. `OVERSCHRIJVEN` bij `magOverschrijven = false` geldt als `BEIDE`.
- [ ] Bij `BEIDE` voor een hele map krijgt de map een genummerde naam en wijzen alle onderliggende doelpaden daarheen. Test: map `reis` met een submap kopiëren naar zijn eigen map geeft `reis (2)` met dezelfde inhoud, en `reis` is niet veranderd.
- [ ] Bij verplaatsen met samenvoegen volgt na de bestanden `RuimLegeMap`, diepste map eerst.
- [ ] `HernoemGeheel` alleen bij verplaatsen op dezelfde opslag, als de doelnaam vrij is. Telt niet mee in `bytesNodig`, net als elk `Bestand` met `hernoemen = true`.
- [ ] Hoofdletters tellen niet mee bij het vinden van conflicten (`NaamRegels.gelijk`).

### Taak 11: Uitvoeren met logboek
**Bestanden:** `Logboek.kt`, `Uitvoerder.kt` (mag een bronbestand wissen na `GEMELD`, en een lege bronmap). Tests: `LogboekTest.kt`, `UitvoerderTest.kt`.

**Levert:**
```kotlin
class Logboek(map: File) {
  fun begin(opdracht: Opdracht)
  fun tijdelijk(id: String, bron: File, tijdelijk: File)   // vóór het tijdelijke bestand wordt gemaakt
  fun kopieKlaar(id: String, bron: File, doel: File)       // na fsync op de doelmap, vóór de bron weg mag
  fun klaar(id: String)
  fun open(): List<OpenOpdracht>
}
data class OpenOpdracht(val opdracht: Opdracht, val tijdelijk: List<Pair<File, File>>, val kopieKlaar: List<Pair<File, File>>)
data class Verslag(val gelukt: Int, val overgeslagen: List<File>, val mislukt: List<Pair<File, String>>, val gestopt: String?, val geraakt: Set<File>)
class Uitvoerder(logboek: Logboek, prullenbak: Prullenbak, opslagen: Opslagen, syncMap: (File) -> Boolean = ::syncMapOpSchijf, opStap: (Stap) -> Unit = {}) {
  fun voerUit(plan: Plan, bytesKlaar: (Long) -> Unit, gestopt: () -> Boolean): Verslag
}
```
- [ ] Logboek: één tekstbestand per opdracht, eerste regel de opdracht als JSON, daarna een regel per melding, elke regel met `fsync`. Een halve laatste regel telt niet mee. `klaar` verwijdert het bestand. `begin` weigert een id dat al bestaat.
- [ ] Kopiëren leest terug (`leesTerug`) als `plan.andereOpslag` waar is.
- [ ] Bij verplaatsen naar een andere opslag: mislukt de `fsync` op de doelmap, dan blijft de bron staan en staat het bestand in `mislukt` met uitleg. Test dit met een vervangbare functie `syncMap: (File) -> Boolean` in de constructor.
- [ ] Is er een nieuw bestand op de eindnaam verschenen nadat het plan is gemaakt, dan wordt dat ene bestand "mislukt" en blijven beide bestanden staan.
- [ ] Tests per geval: kopiëren, verplaatsen op dezelfde opslag, verplaatsen naar een andere opslag, samenvoegen met drie conflicten (elke keuze één keer), overschrijven (oude inhoud staat in de prullenbak met reden `OVERSCHREVEN`).
- [ ] Test: mislukt het hernoemen na `OUD_IN_PRULLENBAK`, dan staat het oude bestand weer op zijn plek.
- [ ] Test: bij verplaatsen naar een andere opslag wordt de bron opnieuw gecontroleerd vlak vóór het wissen. Is hij veranderd, dan blijft hij staan en staat dat in `mislukt`.
- [ ] `geraakt` bevat oude en nieuwe paden, zodat de app MediaStore kan bijwerken.

### Taak 12: Herstel, bewezen met echte uitval
**Bestanden:** `Herstel.kt` (mag alleen tijdelijke bestanden wissen die in het logboek staan), `kern/src/test/.../KindProces.kt`, `HerstelTest.kt`, `UitvalTest.kt`, en een job `uitval` in `bouwen.yml`.

**Levert:**
```kotlin
data class HerstelVerslag(val opdracht: Opdracht, val teruggezet: List<File>, val dubbel: List<Pair<File, File>>, val enigExemplaar: List<File>, val wachtOpOpslag: Boolean)
enum class DubbelKeuze { BRON_NAAR_PRULLENBAK, BEIDE_HOUDEN }
class Herstel(logboek: Logboek, prullenbak: Prullenbak, opslagen: Opslagen) {
  fun voerUit(): List<HerstelVerslag>
  fun rondAf(opdrachtId: String, keuze: DubbelKeuze)
}
```
- [ ] Een tijdelijk bestand wordt alleen gewist als zijn bron uit het logboek nog bestaat. Anders blijft het staan en komt het in `enigExemplaar`. Aparte test voor beide gevallen.
- [ ] Zijn `dubbel` en `enigExemplaar` leeg en is de opslag er, dan sluit `voerUit` het logboek. Anders gebeurt dat na `rondAf`. `BRON_NAAR_PRULLENBAK` mag alleen als het doel er nog is met dezelfde inhoud.
- [ ] `KindProces` is een apart Java-proces dat een echte opdracht uitvoert. Bij de gevraagde `Stap` schrijft het `STAP <naam>` en wacht. De test breekt het dan af met `destroyForcibly()` (SIGKILL).
- [ ] `UitvalTest` doet dat bij deze stappen. Kopiëren: `TMP_GEMAAKT`, `TMP_HALF`, `TMP_KLAAR`, `GECONTROLEERD`, `HERNOEMD`. Verplaatsen naar een andere opslag: dezelfde plus `GEMELD` en `BRON_WEG`. Overschrijven: dezelfde als kopiëren plus `OUD_IN_PRULLENBAK`. Wordt een stap niet bereikt, dan faalt de test. Daarna nog 50 keer op een willekeurig moment met 200 bestanden van 1 byte tot 5 MB. Het startgetal van de willekeur staat in de testuitvoer.
- [ ] Na elke uitval én na het herstel geldt: de inhoud (SHA-256) van elk oorspronkelijk bestand, ook van overschreven bestanden, bestaat nog op de bronplek, de doelplek of in de prullenbak; en geen bestand onder een echte naam heeft een inhoud die niet bij het begin al bestond. Het logboek en `meta.json` tellen hierbij niet mee.
- [ ] Na het herstel is er geen `.ltc-tmp-*` over behalve wat in `enigExemplaar` staat, en een tweede keer herstellen verandert niets.
- [ ] Is de doelopslag weg, dan is `wachtOpOpslag` waar, wijzigt er niets en blijft de opdracht in het logboek.
- [ ] De job `uitval` maakt een FAT-opslag van 48 MB (`mkfs.vfat`, `mount -o loop,uid=$(id -u)`) en geeft het pad door als `LTC_PROEFOPSLAG`. Alle tests die een tweede opslag, FAT of een volle opslag nodig hebben (ook uit taak 7, 8 en 11) staan in het pakket `proef` en draaien alleen met `gradle :kern:proefTest`. Ontbreekt de variabele daar, dan **falen** ze. De gewone `gradle test` sluit dit pakket uit.
- [ ] Een afgeschoten proces is geen stroomuitval: wat al geschreven is, blijft dan bewaard. Schrijf in het verslag dat stroomuitval en een losgetrokken stick hier niet mee bewezen zijn. De stick wordt in stap 3 op de telefoon getest, ook of `fsync` op een map daar werkt.
- [ ] Controle op de test zelf: verander `Uitvoerder` tijdelijk zo dat hij meteen onder de echte naam schrijft. `UitvalTest` moet dan falen. Zet het terug en noem het resultaat in de PR.

**Stop: het sterkste model beoordeelt stap 2 in zijn geheel** voordat stap 3 begint. Idries krijgt een kort verslag: hoeveel keer afgebroken en hoeveel bestanden kwijt (moet 0 zijn).

---

## Daarna (eigen plan per stap)
- **Stap 3. Echt gebruiken.** Motor aan de app koppelen: doelmap, naamconflict, voortgang, prullenbak, ongedaan maken, herstel, map maken en hernoemen, fotomap-waarschuwing. Achtergronddienst (`dataSync`, met nette stop bij de limiet van 6 uur). MediaStore bijwerken. Eerst alleen in een proefmap `LTC-Proef`; na Idries' akkoord overal. Tests op zijn telefoon: 5 tot 10 GB kopiëren met het scherm uit, en een USB-stick lostrekken tijdens verplaatsen, met kopieën van bestanden.
- **Stap 4. Vinden.** Zoeken, Opslag, en foto's openen in LTC Galerij. Daarvoor krijgt LTC Galerij een klein eigen plan, want andere apps kunnen hem nu nog niet openen.
- **Stap 5. Zip en delen.** Zip openen en uitpakken via dezelfde motor, met controle op paden buiten de doelmap. Vaste downloadlink, update-knop die de browser opent, en Google's gratis account voor maximaal 50 toestellen.

## Nodig van Idries vóór taak 1
1. Akkoord op dit plan en op een openbare repo `ltc-bestanden`.
2. De vier geheimen van LTC Galerij ook in de nieuwe repo zetten (GitHub, Settings, Secrets and variables, Actions). Dat moet hij zelf doen.
