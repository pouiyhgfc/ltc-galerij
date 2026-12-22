# Foto-editor: implementatieplan

> **Voor de bouwer:** voer alleen de taak uit die je krijgt. Eén taak is één branch en één PR. Claude controleert en merget; merge niet zelf.

**Doel:** vanuit de viewer een foto simpel bewerken en altijd als nieuwe kopie bewaren.

**Aanpak:** eigen Compose-scherm. Alle bewerkingen staan als getallen in één `Bewerking`; pixels veranderen pas bij het tonen of bewaren. Voorbeeld en export gebruiken dezelfde tekenfunctie, dus wat je ziet is wat je bewaart. Alleen het bijsnijkader komt uit een bibliotheek.

**Bibliotheek:** `com.vanniktech:android-image-cropper:4.7.0` (Apache-2.0). ExifInterface 1.4.2 zit al in de app. Verder niets nieuws.

## Vaste regels
- **Het origineel wordt nooit gewijzigd.** Openen mag alleen om te lezen.
- **Alleen `bewerk/KopieBewaarder.kt` mag schrijven**, en alleen een nieuw bestand in `Pictures/LTC Bewerkt/`. Nooit in `Pictures/Fotobibliotheek/`: daar is de laptop de baas en kan "Naar telefoon" extra bestanden wissen.
- Geen nieuwe permissies en geen wijziging van andere versies.
- Alleen kleuren uit `LtcKleuren`, teksten in het Nederlands, geen pop-ups en geen schuivende animaties.
- Bewerken kan alleen bij `image/jpeg`, `image/png`, `image/webp`, `image/heic` en `image/heif`.

## Afwijkingen van het onderzoek (bindend)
1. **Zoom bij rechtzetten:** `cos|θ| + max(b/h, h/b) · sin|θ|`. De formule uit het onderzoek (`b/h`) geeft zwarte hoeken bij staande foto's.
2. **Geen `BitmapRegionDecoder`:** die past de EXIF-draaiing niet toe, `ImageDecoder` wel. Gebruik voor voorbeeld en export allebei `ImageDecoder`.
3. **De bibliotheek draait en spiegelt niet.** `CropImageView` krijgt een al gedraaid en rechtgezet voorbeeld en levert alleen het kader. Zo is er één geometrie.
4. **GPS lezen via `MediaStore.setRequireOriginal(uri)`**, anders haalt Android de locatie weg en staat de kopie niet op de kaart.
5. **Foto's zonder EXIF-datum** (screenshots, WhatsApp) krijgen in de kopie de datum die de app al toont, anders staat de kopie bij vandaag.

## Risico's om op te letten
- Staande foto met EXIF-draaiing: kader en resultaat moeten overeenkomen (E-03, E-04).
- Rechtzetten van staande én liggende foto's: geen zwarte hoeken (E-01).
- 50 tot 200 MP: geen crash (E-04).
- Origineel zonder datum of zonder GPS: kopie op de juiste plek in Alles, geen verzonnen locatie (E-04).
- Bewaren mislukt halverwege: geen half bestand in de galerij (E-04).

---

### E-01 Rekenwerk (Gemini) · branch `feat/E-01-bewerking`
**Maak:** `bewerk/Bewerking.kt`, `bewerk/Geschiedenis.kt`, `bewerk/ExifTijd.kt` en tests in `app/src/test/java/nl/ltc/galerij/bewerk/`. Alles puur Kotlin, zonder Android-klassen.

```kotlin
/** Fracties 0..1 van het gedraaide, gespiegelde en rechtgezette beeld. */
data class Uitsnede(val links: Float = 0f, val boven: Float = 0f, val rechts: Float = 1f, val onder: Float = 1f)

/** Volgorde: kwartslagen → spiegelen → rechtzetten (met zoom) → uitsnede → kleur. */
data class Bewerking(
    val kwartslagen: Int = 0,        // 0..3, met de klok mee
    val gespiegeld: Boolean = false, // links-rechts
    val hoek: Float = 0f,            // -45..45 graden
    val uitsnede: Uitsnede = Uitsnede(),
    val licht: Float = 0f, val contrast: Float = 0f, val kleur: Float = 0f, val warmte: Float = 0f, // -1..1
)
fun Bewerking.draaiRechts(): Bewerking
fun Bewerking.spiegel(): Bewerking
fun zoomVoorHoek(breedte: Int, hoogte: Int, hoek: Float): Float
fun Bewerking.kleurMatrix(): FloatArray               // 4x5, indeling van Android ColorMatrix
fun doelmaat(breedte: Int, hoogte: Int, maxZijde: Int): Pair<Int, Int> // nooit vergroten
data class Geschiedenis(val huidig: Bewerking = Bewerking(), val vorige: List<Bewerking> = emptyList())
fun Geschiedenis.doe(nieuw: Bewerking): Geschiedenis  // gelijk aan huidig: niets doen
fun Geschiedenis.ongedaan(): Geschiedenis             // leeg: niets doen
data class ExifTijd(val datum: String, val offset: String, val subSec: String)
fun exifTijd(momentUtc: Long, zone: ZoneId): ExifTijd // "2026:12:22 16:38:00", "+08:00", "000"
```

- `draaiRechts`: kwartslagen +1, maar −1 als `gespiegeld` (modulo 4); uitsnede wordt `(1-onder, links, 1-boven, rechts)`; hoek blijft.
- `spiegel`: wisselt `gespiegeld`, `hoek` wordt `-hoek`, uitsnede wordt `(1-rechts, boven, 1-links, onder)`.
- `kleurMatrix`, na elkaar: verzadiging `1+kleur`; warmte rood `×(1+0.2w)`, blauw `×(1-0.2w)`; licht `×(1+0.5·licht)`; contrast `×(1+0.5·contrast)` rond 127,5.

- [ ] **Tests eerst:**
  - 4× `draaiRechts` geeft het begin terug, ook als `gespiegeld = true`; 2× `spiegel` ook. Neem steeds een niet-gecentreerde uitsnede (vergelijk met marge 1e-5).
  - `zoomVoorHoek(3000, 4000, 10f)` en `(4000, 3000, 10f)` zijn allebei 1,216 (±0,001); hoek 0 geeft 1; −10 is gelijk aan 10.
  - Bij alles op 0 is `kleurMatrix` de eenheidsmatrix; bij `kleur = -1` zijn de rijen R, G en B gelijk; bij alleen contrast blijft 127,5 gelijk.
  - `doelmaat(16320, 12240, 6000) == 6000 to 4500`; `doelmaat(800, 600, 2048) == 800 to 600`.
  - `ongedaan` op een lege geschiedenis verandert niets; `doe` met dezelfde waarde voegt geen stap toe.
  - `exifTijd` in `Asia/Taipei` geeft offset `+08:00` en de lokale tijd.
- [ ] Bouwen, tests groen, pushen.

### E-02 Editorscherm met licht en kleur (Gemini) · branch `feat/E-02-editorscherm`
**Maak:** `bewerk/FotoTekenaar.kt`, `ui/bewerk/BewerkScherm.kt`, `ui/bewerk/BewerkViewModel.kt`, `res/drawable/ic_bewerken.xml`, `ic_ongedaan.xml`. **Wijzig:** `ViewerScherm.kt`, `LtcApp.kt`.

```kotlin
suspend fun laadFoto(resolver: ContentResolver, uri: Uri, maxZijde: Int): Bitmap // Dispatchers.IO
fun teken(bron: Bitmap, bewerking: Bewerking): Bitmap // geometrie + uitsnede + kleur, houdt colorSpace van bron
```
- `laadFoto`: `ImageDecoder` met `ALLOCATOR_SOFTWARE` en `setTargetSize` volgens `doelmaat(info.size…)`.
- Viewer: knop "Bewerken" links van Info, alleen bij de toegestane soorten. `ViewerScherm` krijgt `onBewerk: (Long) -> Unit`.
- Route per tab: `"<tab>/bewerken?id={id}"`, zodat terug weer in dezelfde viewer uitkomt. Verberg daar ook de boven- en tabbalk.
- Scherm: boven Terug · Ongedaan maken · Bewaren (nog uitgeschakeld). Midden het voorbeeld (max 2048 px). Onder vier schuiven Licht, Contrast, Kleur, Warmte.
- Tijdens slepen alleen het `ColorFilter` van het voorbeeld aanpassen, geen nieuwe bitmap. Eén sleepbeweging is één stap in `Geschiedenis`, vastgelegd bij loslaten.
- Foto ingedrukt houden toont het origineel.
- Terug met niet-bewaarde wijzigingen: regel "Niet bewaard. Tik nog eens op Terug om te sluiten." Dit geldt ook voor het terug-gebaar.
- `Bewerking` en geschiedenis blijven in de ViewModel, dus schermdraaien kost niets.

- [ ] Bouwen, tests groen, pushen. Op de telefoon: schuiven loopt soepel, 10× ongedaan maken werkt, terug komt uit bij dezelfde foto.

### E-03 Bijsnijden, draaien, spiegelen, rechtzetten (Gemini) · branch `feat/E-03-bijsnijden`
**Maak:** `ui/bewerk/BijsnijdPaneel.kt`. **Wijzig:** `BewerkScherm.kt`, `libs.versions.toml`, `app/build.gradle.kts`, zo nodig `AndroidManifest.xml`.

- Twee knoppen onderin het scherm: **Licht en kleur** · **Bijsnijden**.
- Bijsnijden: `CropImageView` in een `AndroidView`, gevuld met `teken(voorbeeld, huidig.copy(uitsnede = Uitsnede()))`. Lees `cropRect` en deel door de bitmapmaat; dat is de `Uitsnede`. Gebruik **niet** `rotateImage`, `flipImage…` of `getCroppedImage` van de bibliotheek.
- Verhoudingen: Vrij · 1:1 · 4:3 · 3:2 · 16:9. Bij een staande foto staand (3:4, 2:3, 9:16).
- Knoppen Draaien en Spiegelen, en een schuif Rechtzetten van −45 tot 45 in stappen van 0,5.
- Tijdens het schuiven van Rechtzetten draait een gewone Compose-`Image` via `graphicsLayer` (hoek + `zoomVoorHoek`, geknipt op het kader). Het bijsnijkader komt bij loslaten terug.
- Controleer het samengevoegde manifest: de bibliotheek mag geen permissies toevoegen. Haal `CropImageActivity` en de `FileProvider` van de bibliotheek weg met `tools:node="remove"`.

- [ ] Meld in de PR de APK-grootte voor en na, en de permissies in het samengevoegde manifest.
- [ ] Op de telefoon: een staande en een liggende foto met draaien + spiegelen + 20° + 4:3 + ongedaan maken; nergens zwarte hoeken.

### E-04 Kopie bewaren (Claude) · branch `feat/E-04-bewaren`
**Maak:** `bewerk/KopieBewaarder.kt`. **Wijzig:** `BewerkViewModel.kt`, `BewerkScherm.kt`.

```kotlin
suspend fun bewaarKopie(context: Context, item: MediaItem, bewerking: Bewerking): Uri
```
1. `laadFoto(…, 6000)` → `teken` → JPEG 95 naar een tijdelijk bestand in `cacheDir`. Doorzichtig wordt wit. Bij `OutOfMemoryError` één keer opnieuw met 4000.
2. EXIF van het origineel lezen via `setRequireOriginal`. Overnemen: datum/tijd, offset en subseconden (Original en Digitized), alle GPS-tags, merk en model. Oriëntatie op normaal. Geen `DateTimeOriginal`? Dan `exifTijd(item.effectiefMomentUtc, item.opnameZone())`.
3. `insert` met `RELATIVE_PATH = "Pictures/LTC Bewerkt"`, naam `<naam>_bewerkt_<yyyyMMdd_HHmmss>.jpg` en `IS_PENDING = 1`; bytes kopiëren; `IS_PENDING = 0`.
4. Bij een fout alleen de zojuist gemaakte rij weghalen. Het tijdelijke bestand gaat altijd weg.
- Scherm: tijdens het bewaren is de knop uit en staat er "Bewaren…"; daarna "Kopie bewaard in LTC Bewerkt" en terug naar de viewer. Bij een fout blijft de bewerking staan.

- [ ] Op de telefoon: origineel heeft dezelfde grootte en wijzigingsdatum; kopie staat op dezelfde tijd in Alles en op dezelfde plek op de kaart; ook getest met HEIC, een screenshot en de hoogste camerastand.

## Bewust niet
Origineel overschrijven, HEIC of Ultra HDR bewaren (de kopie wordt gewoon JPEG), filters, tekenen, tekst, AI en video.
Foto's boven 6000 px worden in de kopie verkleind tot 6000 px aan de lange kant.
