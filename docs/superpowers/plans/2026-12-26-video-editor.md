# Video-editor: implementatieplan

> **Status:** akkoord van Idries op 26-12-2026, gebouwd in branch `feat/video` (V-0 tot en met V-5 samen, plus een betere speler).
> **Afwijking:** geen aparte `VideoBewerking`; het knippen zit als `Knip` in `Bewerking`. Zo delen foto en video één scherm, één geschiedenis en één matrix (`vormMatrix`).
> Eén taak is één branch en één PR. Volgorde aanhouden: V-0 beslist of de aanpak klopt.

**Doel:** vanuit de viewer één video simpel bewerken en altijd als nieuwe kopie bewaren.

**Aanpak:** hetzelfde scherm als de foto-editor, met een extra tab Inkorten. Beeldbewerkingen hergebruiken `Bewerking`. Bewaren gaat met Media3 Transformer.

**Bibliotheken:** `media3-transformer`, `media3-effect` en `media3-muxer` (Apache-2.0), zelfde versie als de rest van Media3. Verder niets nieuws.

## Vaste regels
- Het origineel wordt nooit gewijzigd; openen mag alleen om te lezen.
- Alleen `bewerk/KopieBewaarder.kt` zet bestanden in de galerij, alleen nieuw, alleen in `Pictures/LTC Bewerkt/`. Tussenbestanden staan in de cache en gaan altijd weg.
- Geen nieuwe permissies. Bewaren loopt dus zolang de app open is; het scherm blijft dan aan.
- Alleen `LtcKleuren`, Nederlands, geen pop-ups, geen schuivende animaties.

## Wat zit erin
| Versie 1 | Later, als Idries het mist | Niet |
|---|---|---|
| inkorten; draaien, spiegelen, rechtzetten; bijsnijden; licht en kleur; geluid aan/uit; dit beeld als foto | clips samenvoegen, stuk uit het midden, snelheid, geluid zachter | muziek, tekst, overgangen, stabiliseren, foto's ertussen |

## Onderzoek van Idries: wat we volgen en wat anders gaat (bindend)
Het aangeleverde document stopte midden in fase 4; fase 5 tot en met 7 zijn hier zelf ingevuld.
1. **Media3 Transformer:** gevolgd. FFmpeg valt af (groot, GPL/LGPL, langzaam), zelf MediaCodec ook (te foutgevoelig).
2. **Media3 bijwerken:** nieuwste stabiele versie is 1.11.2 (21-12-2026), wij hebben 1.9.0. 1.11.0 verhelpt vastlopend beeld bij spoelen met effecten. Eerst bijwerken, los van de rest.
3. **Voorbeeld:** het onderzoek raadt `ExoPlayer.setVideoEffects` aan en waarschuwt zelf voor flikkeren bij schuiven. Eerst proberen: de speler op een TextureView met hetzelfde `RenderEffect` als de foto-editor. Dan is de live-weergave bestaande code. Lukt dat niet, dan alsnog `setVideoEffects`.
4. **Spoelen tijdens slepen:** de app heeft al `setScrubbingModeEnabled`; dat gebruiken in plaats van `CLOSEST_SYNC`.
5. **Filmstrook:** niet blind `OPTION_CLOSEST_SYNC`. Bij korte filmpjes geeft dat steeds hetzelfde beeld (gemeten op 23-12, zie `docs/zoeken-onderzoek.md`). Korter dan 30 s: `OPTION_CLOSEST`.
6. **Snel inkorten** (`experimentalSetTrimOptimizationEnabled`) werkt alleen bij één MP4 zonder effecten, behalve draaien per 90 graden, en alleen als de encoder van de telefoon bij het origineel past. Anders codeert Transformer vanzelf alles opnieuw. Snelheid dus niet beloven, eerst meten.
7. **Nooit `experimentalSetMp4EditListTrimEnabled`:** het weggeknipte stuk blijft dan in het bestand zitten en is terug te halen. Iemand die iets wegknipt en deelt, mag daar niet door verrast worden.
8. **Datum en plek:** de app leest de tijd uit de MP4 zelf. De kopie krijgt `Mp4TimestampData` en `Mp4LocationData` via `InAppMp4Muxer.MetadataProvider`; zonder datum in het origineel de tijd die de app al toont.
9. **HDR:** alleen bij opnieuw coderen omzetten naar SDR met OpenGL, anders wordt het beeld flets.

## Scherm
```
 ✕                    ↶  [Bewaren]
 ┌──────────────────────────────┐
 │            video             │   tik = afspelen/pauze
 └──────────────────────────────┘
   0:03                    0:18      begin en eind
 ▐██ filmstrook met greepjes ██▌
   🔊 Geluid        ◉ Als foto
 Inkorten  Bijsnijden  Licht en kleur
```
Bijsnijden en Licht en kleur zijn precies de bediening van de foto-editor. Tijdens bewaren staat er "Bewaren… 42%" met Stoppen.

---

### V-0 Proef · branch `proef/video` (niet mergen)
Media3 naar 1.11.2, en een testscherm dat het volgende vastlegt op de emulator en daarna op de Redmi:
- [ ] TextureView met `RenderEffect` toont de kleurmatrix en `TOON_SHADER` live, ook gepauzeerd.
- [ ] MediaStore accepteert een video in `Pictures/LTC Bewerkt`. Zo niet: `Movies/LTC Bewerkt`.
- [ ] Kopie heeft dezelfde datum en plek volgens `MetadataLezer`.
- [ ] Op de Redmi: tijd en `OptimizationResult` van alleen inkorten, en tijd van 30 s 4K met kleur.
- [ ] APK-groei.

Uitslag in dit bestand noteren. Pas daarna V-1.

### V-1 Rekenwerk · `feat/V-1-videobewerking`
**Maak:** `bewerk/VideoBewerking.kt` + test. Puur Kotlin.
```kotlin
data class VideoBewerking(val beeld: Bewerking = Bewerking(), val beginMs: Long = 0, val eindMs: Long, val geluid: Boolean = true)
const val KORTSTE_MS = 500L
fun VideoBewerking.zetBegin(ms: Long): VideoBewerking              // 0..eindMs - KORTSTE_MS
fun VideoBewerking.zetEind(ms: Long, duurMs: Long): VideoBewerking // beginMs + KORTSTE_MS..duurMs
fun VideoBewerking.alleenInkorten(): Boolean                       // geen kleur, spiegelen, hoek of uitsnede
fun uitvoerMaat(breedte: Int, hoogte: Int, b: Bewerking): Pair<Int, Int> // altijd even getallen
```
`Geschiedenis` generiek maken (`Geschiedenis<T>`); de foto-editor houdt hetzelfde gedrag en dezelfde tests.

### V-2 Scherm met inkorten · `feat/V-2-inkorten`
**Maak:** `ui/bewerk/VideoBewerkScherm.kt`, `VideoBewerkViewModel.kt`, `FilmStrook.kt`; route `bewerken-video?id=`. Knop Bewerken ook bij video's.
- Greepjes van minstens 48 dp; slepen spoelt live, afspelen blijft tussen begin en eind.
- 10 plaatjes, hooguit 120 px hoog, één tegelijk ophalen, stoppen bij sluiten.
- Terugknop en sluitvraag zoals bij foto's.

### V-3 Bewaren · `feat/V-3-bewaren`
**Maak:** `bewerk/VideoMaker.kt`; breid `KopieBewaarder.kt` uit.
```kotlin
suspend fun bewaarVideoKopie(context: Context, item: MediaItem, b: VideoBewerking, voortgang: (Int) -> Unit): Uri
```
- Vooraf vrije ruimte controleren: het bestand staat even dubbel op de telefoon.
- Bitrate van het origineel aanhouden, zelfde codec.
- Stoppen, fout of app weg: tussenbestand en half item weg.
- Test: van elk soort testvideo kloppen duur, formaat, datum, plek en geluid; het origineel heeft dezelfde sha256 als ervoor.

### V-4 Beeld · `feat/V-4-beeld`
**Maak:** `bewerk/VideoEffecten.kt`: één `MatrixTransformation` met dezelfde rekenregels als `teken()`, en een GL-shader voor kleurmatrix en `TOON_SHADER`.
- Alleen per 90 graden gedraaid: `ScaleAndRotateTransformation`, dan blijft snel inkorten mogelijk.
- Test: een beeld uit de bewaarde video lijkt op `teken()` van hetzelfde beeld uit het origineel (gemiddeld verschil onder 6 van 255).

### V-5 Beeld als foto · `feat/V-5-beeld-als-foto`
Het getoonde beeld op volle grootte, met de bewerking, als JPEG via `KopieBewaarder`; datum is opnametijd plus de plek in de video.

## Testvideo's
Liggend, staand met rotatie, vierkant, zonder geluid, 60 fps, wisselende beeldsnelheid, HEVC, HDR (10-bit), 3 seconden, 30 minuten, en een WhatsApp-video zonder datum. Maken met ffmpeg in de schermtest.
Alleen op de Redmi: snelheid, warmte, slow motion van de eigen camera, HyperOS op de achtergrond.

## Grootste risico's
1. De encoder van de Dimensity 7400-Ultra past niet bij de eigen camerabestanden: inkorten werkt, maar langzamer. Blijkt uit V-0.
2. Voorbeeld en resultaat verschillen in kleur. Blijkt uit de test in V-4.
3. HyperOS stopt de app tijdens bewaren. Dan is de kopie er niet, het origineel wel.

## Uitslag op de emulator (26-12-2026)
- Voorbeeld met TextureView en `RenderEffect` werkt live, ook gepauzeerd. MediaStore accepteert video in `Pictures/LTC Bewerkt`.
- Datum en GPS komen mee; sha256 van de originelen is na alle bewerkingen gelijk.
- Alleen het eind eraf en geluid uit: gekopieerd in 0,1 s. Begin eraf: `OPTIMIZATION_FAILED_FORMAT_MISMATCH` (video van een andere encoder), dus vanzelf volledig opnieuw gecodeerd.
- **Donkerder beeld na opnieuw coderen:** helderheid gaat van limited naar full range (Y' = 1,16Y - 20) terwijl het label `tv` is. Ook zonder onze effecten, en met elke decoder; vrijwel zeker `c2.android.avc.encoder` van de emulator. **Op de Redmi controleren.**
- Filmstrook 48 dp van de rand: dichterbij wint het teruggebaar van Android.
- Meetvalkuil: ffmpeg schrijft een JPEG zonder de BT.709-matrix om te rekenen; vergelijk frames als RGB.

## Bronnen
developer.android.com/media/media3/transformer/transformations · developer.android.com/jetpack/androidx/releases/media3 · developer.android.com/reference/androidx/media3/transformer/InAppMp4Muxer.Factory · mi.com/global/product/redmi-note-15-pro-5g/specs

## Echte telefoon (26-12-2026, Redmi Note 14 4G, Helio G99, Android 16, HyperOS 3, versie 1.0.87)

- Opstarten 411, 526 en 474 ms. Scrollen in Alles: 1846 beelden, 1 hapering, 99% binnen 22 ms.
- 1080p van 10 s spiegelen en bewaren: 4,0 s. Eigen kopie alleen inkorten: 1,0 s, snel knippen lukt (uitslag 1).
- Kleur gelijk aan het origineel (gemiddeld 0,3 van 255 verschil). De donkere video's kwamen dus van de emulator.
- Inkorten klopt op het beeldje, geluid loopt gelijk, datum en locatie komen mee, originelen ongewijzigd, geen crash.
- 4K HEVC (3840x2160) werkte volgens Idries niet. Vermoeden: de chip gaat tot 2K. Nog niet vastgelegd in een log.
  De app zegt het nu zelf als een telefoon een video niet aankan (getest op de emulator met 8192x4608).
- Nog niet gemeten: Redmi Note 15 Pro, inleestempo, 4K bewaren.
- Installeren via adb wordt door Xiaomi geweigerd (USER_RESTRICTED) en tikken via adb mag niet (INJECT_EVENTS).
  Werkt wel: apk naar Download zetten en zelf openen; meten met dumpsys en logcat terwijl Idries tikt.

## Buitenstaander-test (26-12-2026)

Opgelost: tweede tik op een tab sluit zoeken; toegang weigeren geeft uitleg en na twee keer de knop naar instellingen;
"Foto's laden" tijdens de eerste keer inlezen; een land of plaats vindt ook foto's zonder locatie in een map met die naam.
Voorgelegd: na bewaren de kopie tonen, tandwiel voor Instellingen, technische regels in Instellingen weg.
