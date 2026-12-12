> Let op: dit rapport (fase 2) is bij het kopiëren afgekapt halverwege sectie 5 (HyperOS-batterij-instellingen).

1. Capture time en time zones
Hoe foto's tijd opslaan en wat Xiaomi schrijft
EXIF-tijdstempels zijn van oorsprong lokale tijden zonder tijdzone. Voor betrouwbare chronologie zijn drie tag-groepen relevant:
 * Lokale opnametijd: EXIF:DateTimeOriginal (bijv. 2026:04:03 13:32:25), aangevuld met SubSecTimeOriginal voor milliseconden.
 * Tijdzone-offset (EXIF 2.31+): OffsetTimeOriginal (bijv. +08:00 of +02:00) hoort specifiek bij DateTimeOriginal. OffsetTimeDigitized hoort bij CreateDate en OffsetTime bij ModifyDate (bewerkingsdatum).
 * GPS-tijd: GPSDateStamp en GPSTimeStamp staan altijd in UTC. Ontbreekt OffsetTimeOriginal, dan kun je de offset berekenen uit het verschil tussen DateTimeOriginal en de UTC GPS-tijd (afgerond op kwartieren).
Wat Xiaomi's camera schrijft: Recente Xiaomi/Redmi-camera's schrijven bij standaard JPEG-opnames DateTimeOriginal, CreateDate, ModifyDate, subseconden (SubSecTimeOriginal) én alle drie de offset-tags (OffsetTimeOriginal, OffsetTimeDigitized, OffsetTime) weg, naast een eigen EXIF-tag XiaomiSettings (0x9999).
 * Niet geverifieerd voor jouw specifieke toestel: de exacte EXIF-output van de Redmi Note 15 Pro 5G zelf is niet getest. Op Xiaomi/Redmi-toestellen in Pro/RAW-modus komt het wel voor dat .dng-bestanden EXIF-velden zoals GPS missen die wel in de bijbehorende .jpg staan. Controleer dus even een eigen testfoto met exiftool -a -G1 -s foto.jpg.
Hoe video's tijd opslaan en waarom ze vaak verschoven staan
Volgens de ISO 14496-12 (MP4/QuickTime) standaard moeten creation_time (QuickTime CreateDate, MediaCreateDate, TrackCreateDate) verplicht in UTC worden opgeslagen, zonder standaard offset-veld.
Daardoor gaat het bij galerijen op twee manieren mis:
 * Geen offset opgeslagen: Zodra je reist (bijv. Taiwan UTC+8 naar Nederland UTC+1), weet een galerij wel het exacte UTC-moment van de video, maar niet welke lokale tijdzone op de opnamelocatie gold. De galerij converteert de UTC-tijd dan naar je huidige apparaattijdzone, waardoor video's uren verschuiven ten opzichte van foto's die in lokale tijd worden getoond.
 * Inconsistente vendor-tags: Apple schrijft com.apple.quicktime.creationdate (inclusief offset) en Samsung gebruikt com.samsung.android.utc_offset, maar de meeste Android-video's hebben alleen UTC creation_time en eventueel een ISO 6709 location-tag (bijv. +25.0330+121.5654/).
Xiaomi-specifieke videometadata: Xiaomi schrijft eigen container-tags voor features zoals slow-motion (xiaomi.slow_moment). Niet geverifieerd: of HyperOS op de Redmi Note 15 Pro 5G een eigen vendor-offset-tag in MP4-bestanden schrijft. Inspecteer een testvideo met exiftool -a -G1 -s video.mp4.
Android MediaStore DATE_TAKEN en waar het fout gaat
De Android MediaProvider vult MediaStore.MediaColumns.DATE_TAKEN (milliseconden sinds Unix epoch) voor foto's op basis van ExifInterface (DateTimeOriginal) en voor video's via MediaMetadataRetriever. De zwakke plekken:
 * DATE_TAKEN kan null zijn: Bij bestanden zonder EXIF (WhatsApp/LINE-downloads, oudere screenshots), bepaalde file-inserts of corrupte headers blijft DATE_TAKEN leeg. Apps vallen dan terug op DATE_MODIFIED (filesystem mtime), die verspringt zodra je bestanden verplaatst of kopieert.
 * Geen opgeslagen tijdzone-ID: DATE_TAKEN is slechts één 64-bits UTC epoch-getal. Ontbreekt OffsetTimeOriginal, dan interpreteert Android de lokale EXIF-tijd in de huidige apparaattijdzone. En bij een tijdzone-wissel op reis verandert hoe een puur epoch-getal in lokale tijd wordt weergegeven.
Offline "lokale tijd op opnamelocatie" uit GPS afleiden
Als een video (of oudere foto) wel UTC-tijd en GPS-coördinaten heeft maar geen tijdzone-offset, kun je de IANA-tijdzone volledig offline afleiden uit polygon-data van timezone-boundary-builder (OpenStreetMap):
| Library | Platform / Taal | Voordelen | Aandachtspunten |
|---|---|---|---|
| us.dustinj.timezonemap:timezonemap | Java / Kotlin (Android SDK 19+) | Specifiek ontworpen voor mobiel (kleine memory footprint, snelle lookup), gebaseerd op timezone-boundary-builder. | Exclude standaard zstd-jni en gebruik de Android AAR-variant voor native decompressie; initialiseer één keer in een singleton (1–5s opstarttijd). |
| net.iakovlev:timeshape | Java / Kotlin | Zeer nauwkeurige OSM-polygonen, actief gebruikt op JVM en Android. | Zwaarder qua RAM/APK-grootte dan timezonemap. |
Zodra je de IANA-zone (bijv. Asia/Taipei) hebt, laat je java.time de juiste offset berekenen inclusief historische zomertijd (DST) op het exacte opnamemoment:
import us.dustinj.timezonemap.TimeZoneMap
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

// Eenmalig laden op een background thread (bijv. Hilt Singleton)
val tzMap: TimeZoneMap = TimeZoneMap.forEverywhere()

fun resolveCaptureLocalTime(utcEpochMillis: Long, lat: Double, lon: Double): ZonedDateTime? {
    val zoneIdString = tzMap.getOverlappingTimeZone(lat, lon)?.zoneId ?: return null
    return Instant.ofEpochMilli(utcEpochMillis).atZone(ZoneId.of(zoneIdString))
}

Aanbevolen fallback-volgorde voor zowel foto's als video's:
 * Expliciete offset-tag (EXIF:OffsetTimeOriginal bij foto's; com.apple.quicktime.creationdate of vendor offset bij video's).
 * Offline GPS-lookup (TimeZoneMap) toegepast op UTC-tijd (creation_time bij video's, of GPSDateStamp + GPSTimeStamp).
 * Verschil tussen DateTimeOriginal en GPS UTC-tijd (bij foto's zonder OffsetTimeOriginal).
 * Huidige apparaattijdzone (ZoneId.systemDefault()) als laatste redmiddel.
Hoe Aves, Immich en Fossify dit doen
 * Aves (deckerst/aves): Gebruikt een 2-laags model: eerst MediaStore ophalen, daarna eigen achtergrond-cataloguing die EXIF/XMP/videometadata rechtstreeks uit het bestand leest en opslaat in een lokale SQLite-DB (lib/model/entry/entry.dart → CatalogMetadata). Aves toont foto's in de lokale tijd van opname (een foto van 10:00 in Korea blijft 10:00 in Europa). In issue #2118 (2026) gaf de ontwikkelaar aan dat Aves voorheen bij elke tijdzone-wissel de volledige index opnieuw moest scannen omdat de tijdzone-herkomst niet werd opgeslagen; vanaf de release van eind 2026 slaat Aves die tijdzone-status apart op zodat alleen bestanden zonder expliciete tijdzone opnieuw worden berekend. (Exacte Kotlin-bestandsnaam voor de nieuwe 2026-tijdzone-opslag in Aves is niet geverifieerd.)
 * Immich (immich-app/immich): Parset metadata in server/src/services/metadata.service.ts met exiftool-vendored en Luxon. Immich leidt ontbrekende tijdzones af uit GPS-coördinaten en bewaart zowel het echte UTC-moment (voor sorteren) als een "lokale tijd"-representatie via Luxon (dateTimeOriginal.setZone('UTC', { keepLocalTime: true })). Een bekend aandachtspunt uit Immich issue #15639 is dat sommige parsers per ongeluk OffsetTime (van ModifyDate) gebruiken in plaats van OffsetTimeOriginal — lees dus altijd expliciet OffsetTimeOriginal bij DateTimeOriginal.
 * Fossify Gallery (FossifyOrg/Gallery): Leunt sterk op MediaStore met een eigen fixDateTaken()-functie. Issue #1213 (november 2026) legt een belangrijke JVM-valkuil bloot: java.util.TimeZone.getTimeZone("+02:00") herkent geen kale offset en valt stilletjes terug op GMT. Gebruik daarom altijd java.time.ZoneOffset.of("+02:00") (of "GMT+02:00" bij legacy API's).
2. Nested folder browsing
MediaStore vs. direct bestandssysteem scannen
Voor een collectie van tienduizenden bestanden zijn de verschillen groot:
| Eigenschap | MediaStore (ContentResolver.query) | Direct filesystem (File / Files.walk) |
|---|---|---|
| Snelheid (30k–50k bestanden) | Zeer snel (honderden ms voor één SQLite-query). Ondersteunt delta-sync via GENERATION_ADDED en GENERATION_MODIFIED (Android 11+). | Traag op koude scan door duizenden stat()-calls over Android's FUSE-laag. |
| Mappenstructuur | BUCKET_ID en BUCKET_DISPLAY_NAME zijn plat (alleen directe parent). Voor nesting moet je RELATIVE_PATH parsen. | Direct hiërarchisch via directory-structuur. |
| Actueel na USB / ADB | Kan achterlopen tot de MediaScanner draait. | Altijd 100% synchroon met de schijf. |
| Verborgen / .nomedia mappen | Standaard uitgesloten door Android. | Zichtbaar; je moet zelf .nomedia, . prefixes en trash-mappen filteren. |
| MIME-type detectie | Al geïndexeerd door Android (MIME_TYPE). | Zelf bepalen; puur op extensie checken (zoals Fossify's MediaFetcher doet met isVideoFast()) gaat fout bij verkeerd benoemde bestanden (issue #1164). |
Beste aanpak (hybride): Gebruik MediaStore (MediaStore.Files of Images + Video) als snelle primaire bron gesynchroniseerd naar je eigen Room (SQLite) database op basis van GENERATION_MODIFIED. Zo heb je direct een razendsnelle opstart én kun je je eigen rijke metadata (geparste EXIF-tijdzone, Motion Photo-offset, duur, GPS-tijdzone) permanent cachen zoals Aves doet. Gebruik directe file-I/O (via MANAGE_EXTERNAL_STORAGE) voor het lezen van ruwe EXIF/XMP-bytes en een handmatige "Force rescan"-knop.
Efficiënt een nested folder tree bouwen + thumbnails & caching
Omdat MediaStore per item RELATIVE_PATH levert (bijv. DCIM/Camera/ of Pictures/Taiwan/Maokong/), bouw je in één lineaire pass (O(N)) een boomstructuur op en propageer je direct tellingen en cover-thumbnails omhoog:
data class MediaRow(
    val id: Long,
    val relativePath: String, // bijv. "Pictures/Reizen/Japan/"
    val dateTaken: Long,
    val contentUri: Uri
)

class FolderNode(
    val fullPath: String,
    val name: String,
    val children: MutableMap<String, FolderNode> = linkedMapOf(),
    var directCount: Int = 0,
    var recursiveCount: Int = 0,
    var latestDateTaken: Long = 0L,
    var coverUri: Uri? = null
)

fun buildFolderTree(items: List<MediaRow>): FolderNode {
    val root = FolderNode(fullPath = "", name = "Internal Storage")
    for (item in items) {
        val segments = item.relativePath.trim('/').split('/').filter { it.isNotEmpty() }
        var current = root
        val pathAcc = StringBuilder()

        for (segment in segments) {
            if (pathAcc.isNotEmpty()) pathAcc.append('/')
            pathAcc.append(segment)
            val pathStr = pathAcc.toString()

            current = current.children.getOrPut(segment) {
                FolderNode(fullPath = pathStr, name = segment)
            }
            // Aggregeer recursieve tellers & meest recente cover-thumbnail
            current.recursiveCount++
            if (item.dateTaken >= current.latestDateTaken) {
                current.latestDateTaken = item.dateTaken
                current.coverUri = item.contentUri
            }
        }
        current.directCount++
    }
    return root
}

Thumbnails en caching bij 30k+ bestanden:
 * Gebruik Coil 3 (Jetpack Compose) of Glide met een ruim bemeten DiskCache (bijv. 250–500 MB) in context.cacheDir, gekoppeld aan een stabiele cache-key: "${mediaId}_${dateModified}" zodat bewerkte foto's direct een nieuwe thumbnail krijgen.
 * Voor snelle rasterweergave op Android 10+ kun je ContentResolver.loadThumbnail(uri, Size(256, 256), cancellationSignal) gebruiken (hergebruikt Android's eigen thumbnailer), of Coil's eigen decoder + coil-video (VideoFrameDecoder).
 * Beperk gelijktijdige EXIF/thumbnail-decodes tijdens cataloguing (bijv. Dispatchers.IO.limitedParallelism(4)) zodat de UI op 120Hz soepel blijft en de telefoon niet onnodig warm wordt.
3. Permissions en storage (Android 13–16)
READ_MEDIA_IMAGES/VIDEO vs. MANAGE_EXTERNAL_STORAGE
Op Android 13 (API 33+) is READ_EXTERNAL_STORAGE vervangen door granulaire permissies (READ_MEDIA_IMAGES, READ_MEDIA_VIDEO). Android 14 (API 34+) voegde daar READ_MEDIA_VISUAL_USER_SELECTED aan toe, waarmee gebruikers slechts een selectie foto's kunnen vrijgeven. Android 15 en 16 introduceren geen nieuw storage-model.
| Permissie | Beperkingen | Geschikt voor persoonlijke sideloaded gallery? |
|---|---|---|
| READ_MEDIA_IMAGES + READ_MEDIA_VIDEO + ACCESS_MEDIA_LOCATION | Zonder ACCESS_MEDIA_LOCATION verwijdert Android stilletjes GPS-tags uit EXIF. Voor het verwijderen, verplaatsen of hernoemen van bestanden van andere apps is elke keer een systeemdialoog nodig (MediaStore.createWriteRequest() / createTrashRequest()). | Alleen voldoende voor een read-only galerij of als je systeem-bevestigingsdialogen bij elke actie accepteert. |
| MANAGE_EXTERNAL_STORAGE (All files access) | Streng beperkt op Google Play (vereist Declaration Form en is daar bijna alleen toegestaan voor file managers/backup-apps). | Ja — de beste keuze voor een persoonlijke sideloaded app. Omdat je buiten de Play Store blijft, geldt de Play-policy niet. Je geeft de permissie eenmalig via Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION. Je krijgt directe lees/schrijf/verplaats-toegang tot /storage/emulated/0/ (exclusief Android/data en Android/obb) en volledige EXIF/GPS-toegang zonder pop-ups. |
Tip: Vraag naast MANAGE_EXTERNAL_STORAGE ook READ_MEDIA_IMAGES, READ_MEDIA_VIDEO en ACCESS_MEDIA_LOCATION aan als je MediaStore wilt blijven bevragen zonder onverwachte OEM-restricties op ContentResolver-queries.
Trashed files (IS_TRASHED) en uitgesloten mappen verbergen
 * Via MediaStore: Android filtert IS_TRASHED = 1 en IS_PENDING = 1 standaard weg uit queries. Wil je dit expliciet vastleggen (of juist een prullenbak-scherm bouwen), geef dan in de Bundle van contentResolver.query(uri, projection, queryArgs, null) het volgende mee:
   val queryArgs = Bundle().apply {
    putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_EXCLUDE) // of MATCH_ONLY
    putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_EXCLUDE)
}

 * Via direct bestandssysteem: Filter zelf alle paden met een .nomedia-bestand in de map (of een bovenliggende map), alle mappen die met een punt . beginnen, en bestanden met prefix .trashed- (Android-standaard) of .trashes- (Xiaomi editor-quirk).
Xiaomi/HyperOS storage- en systeemquirks
Xiaomi houdt eigen prullenbak- en cache-mappen bij buiten Android's standaard IS_TRASHED-mechanisme om (zie sectie 5). Let daarnaast op MIUI/System Optimization in Developer Options: het uitschakelen hiervan kan in HyperOS permissies van apps resetten of achtergrondgedrag veranderen.
4. Installeren zonder Play Store
APK bouwen en installeren op HyperOS
Bouw altijd een signed release APK (./gradlew assembleRelease) met een vaste eigen keystore (.jks) in plaats van een debug-APK.
 * Via ADB (adb install -r app-release.apk):
   * Zet Developer options aan (Instellingen → Over de telefoon → 7x tikken op OS-versie).
   * HyperOS vereist bovenop normale USB debugging een tweede schakelaar: Install via USB. Zonder deze schakelaar faalt adb install met INSTALL_FAILED_USER_RESTRICTED.
   * Xiaomi-quirk: Voor het aanzetten van Install via USB (en USB debugging (Security settings)) vereist HyperOS een ingelogd Mi Account, een geplaatste SIM-kaart en internetverbinding voor een eenmalige verificatie. Eenmaal ingeschakeld blijven ze doorgaans aan. Bovendien toont je scherm bij elke adb install een afteldialoog die je handmatig moet bevestigen.
 * Via een APK-bestand (zonder Install via USB):
   * Push de APK met adb push app-release.apk /sdcard/Download/ en tik het bestand aan in de bestandsbeheerder (met Install unknown apps ingeschakeld voor die app). Dit omzeilt de Install via USB-vereiste volledig.
Updaten zonder dataverlies
Zolang elke nieuwe build exact dezelfde applicationId én dezelfde signing key (.jks) gebruikt en een gelijke of hogere versionCode heeft, voert Android een in-place update uit (adb install -r of tikken op de nieuwe APK). Je lokale Room-database, instellingen en caches blijven dan 100% behouden.
 * Kritieke regel: Bewaar je .jks keystore en wachtwoorden op een veilige plek (met backup). Als je later met een andere key (of een nieuwe Android Studio debug-key) ondertekent, weigert Android de update (INSTALL_FAILED_UPDATE_INCOMPATIBLE) en moet je de app eerst verwijderen, waardoor alle app-data verloren gaat.
5. Xiaomi / HyperOS quirks voor een third-party gallery
1. Xiaomi "Motion Photos" / Dynamic Photos (video in JPEG)
 * Status: confirmed by source
 * Hoe ze werken: Xiaomi gebruikt een JPEG-bestand met een MP4-video direct achter het einde van de JPEG geplakt. Er bestaan twee XMP-varianten in omloop:
   * Xiaomi Micro Video (oudere/eigen variant): Hergebruikt de Google Camera XMP-namespace ([http://ns.google.com/photos/1.0/camera/](http://ns.google.com/photos/1.0/camera/)) met GCamera:MicroVideo="1", GCamera:MicroVideoOffset (het aantal bytes vanaf het einde van het bestand waar de MP4 begint) en GCamera:MicroVideoPresentationTimestampUs.
   * Google Motion Photo (standaard v1, nieuwere HyperOS-modellen): Gebruikt GCamera:MotionPhoto="1" met Container:Directory (Item:Mime="video/mp4", Item:Semantic="MotionPhoto", Item:Length).
 * Detectie & afspelen zonder Xiaomi SDK: Xiaomi's eigen MiLivePhotoTools SDK vereist een officiële aanvraag bij het Xiaomi Open Platform, maar je hebt die niet nodig. Lees het XMP-blok uit de JPEG (bijv. via androidx.exifinterface TAG_XMP of Adobe XMP Core) zoals Aves doet:
   // Vereenvoudigde offset-detectie (ondersteunt zowel MicroVideoOffset als Container Item:Length)
val videoLengthFromEnd: Long? = extractMicroVideoOffset(xmpXml) ?: extractMotionPhotoLength(xmpXml)
if (videoLengthFromEnd != null && videoLengthFromEnd > 0) {
    val videoStartOffset = file.length() - videoLengthFromEnd
    // Speel af met Media3 / ExoPlayer via een DataSpec(uri, videoStartOffset, videoLengthFromEnd)
}

   Controleer voor de zekerheid dat op videoStartOffset + 4 de ASCII-bytes "ftyp" staan (MP4-header). Daarna kun je de video direct zonder kopiëren afspelen met Media3 ExoPlayer door een FileDataSource met DataSpec(fileUri, videoStartOffset, videoLengthFromEnd) te gebruiken.
2. Bewerkte foto's en verborgen originelen
 * Status: reported by users, unverified (deels confirmed by source voor kopie-gedrag en .trashes--bug)
 * Gebruikers op XDA melden dat de Xiaomi Gallery Editor bij Save standaard een nieuwe kopie aanmaakt naast het origineel in plaats van het origineel te overschrijven.
 * Daarnaast documenteert Fossify Gallery issue #592 (HyperOS, 2025) dat Xiaomi's Mi Editor (die HyperOS soms automatisch als standaard editor instelt) bewerkte afbeeldingen opslaat met de bestandsnaam-prefix .trashes-xxx, waardoor ze direct uit third-party galerijen verdwijnen.
 * Ongeverifieerd: Of nieuwere HyperOS Gallery-versies bij AI/non-destructieve edits ook een verborgen back-upmap (voor "Revert to original") op interne opslag aanmaken en waar die precies staat, kon niet uit openbare bronnen worden bevestigd. Test dit eenvoudig zelf op je toestel direct na een edit via:
   adb shell find /sdcard -mmin -2

3. Camera thumbnail-knop opent altijd Xiaomi Gallery
 * Status: confirmed by source
 * Het probleem: De Xiaomi Camera-app is door Xiaomi bewust zo gebouwd dat de ronde preview-thumbnail altijd com.miui.gallery probeert te starten (o.a. voor directe post-processing), zelfs als jouw eigen app als standaard galerij staat ingesteld. Ook in Aves issue #727 bleek dat HyperOS/MIUI het doorsturen van deze camera-intent (ACTION_VIEW met content://media/...) naar third-party galerijen blokkeert.
 * Workaround: De Xiaomi Gallery uitschakelen of voor de huidige gebruiker verwijderen via ADB:
   adb shell pm uninstall -k --user 0 com.miui.gallery

   (Herstellen zonder root kan altijd met adb shell cmd package install-existing com.miui.gallery.)
 * Kanttekening (reported by users, unverified voor HyperOS Android 15/16): Op sommige Xiaomi-toestellen valt de camera-thumbnail na het verwijderen van com.miui.gallery netjes terug op je default gallery, maar op andere HyperOS-versies reageert de thumbnail-knop daarna helemaal niet meer. Alternatief zonder risico: gebruik een andere camera-app (zoals een GCam-port) of open foto's direct in je eigen galerij.
4. HyperOS battery optimisation / autostart doodt achtergrondtaken
 * Status: confirmed by source
 * HyperOS beëindigt standaard agressief achtergrondservices, WorkManager-jobs en thumbnail-indexering.
 * Instellingen op je toestel (alle drie nodig op HyperOS):
   * Instelling