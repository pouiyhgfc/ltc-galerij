package nl.ltc.galerij.index

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

private const val BLOK = 500 // ruim onder de SQLite-limiet voor parameters

data class MetadataTaak(
    val id: Long,
    val map: String,
    val naam: String,
    val grootte: Long,
    val isVideo: Boolean,
    val mime: String,
    val momentUtc: Long,
    val generatie: Long,
)

data class MetadataBijwerking(
    val id: Long,
    val generatie: Long,
    val opnameMomentUtc: Long?,
    val tijdzoneId: String?,
    val lat: Double?,
    val lon: Double?,
    /** false: de plek klopt al, maar de tijd moet een volgende keer nog */
    val klaar: Boolean = true,
)

/** Wat Android aan foto's van WhatsApp, Telegram en LINE doorgeeft. */
data class AppFotos(
    val aantal: Int,
    val nieuwsteUtc: Long?,
)

data class DagTijd(val momentUtc: Long, val tijdzoneId: String?)

/** Wat het zoeken van een item moet weten. */
data class ZoekTaakItem(
    val id: Long,
    val naam: String,
    val grootte: Long,
    val isVideo: Boolean,
    val duurMs: Long?,
) {
    /** verandert als er een andere foto onder hetzelfde nummer staat */
    val kenmerk: String get() = "$naam|$grootte"
}

/** Wat de vergelijking met de laptop nodig heeft. */
data class BibliotheekItem(
    val map: String,
    val naam: String,
    val grootte: Long,
    val plek: Boolean,
)

data class KaartPunt(
    val id: Long,
    val lat: Double,
    val lon: Double,
    val momentUtc: Long,
)

@Dao
abstract class IndexDao {
    // ---- lezen (schermen): wat in de wachtrij voor de prullenbak staat, telt niet mee ----

    /** [metApps]: ook WhatsApp, Telegram en LINE */
    @Query("SELECT * FROM media WHERE (:metApps OR verborgen = 0) AND id NOT IN (SELECT id FROM wacht) ORDER BY momentUtc DESC, id DESC")
    abstract fun alles(metApps: Boolean): PagingSource<Int, MediaItem>

    /** alleen deze map zelf, zonder submappen */
    @Query("SELECT * FROM media WHERE map = :map AND id NOT IN (SELECT id FROM wacht) ORDER BY momentUtc DESC, id DESC")
    abstract fun inMap(map: String): PagingSource<Int, MediaItem>

    /** zelfde volgorde als [alles]; voor de viewer */
    @Query("SELECT id FROM media WHERE (:metApps OR verborgen = 0) AND id NOT IN (SELECT id FROM wacht) ORDER BY momentUtc DESC, id DESC")
    abstract suspend fun idsAlles(metApps: Boolean): List<Long>

    /** zelfde volgorde als [inMap]; voor de viewer */
    @Query("SELECT id FROM media WHERE map = :map AND id NOT IN (SELECT id FROM wacht) ORDER BY momentUtc DESC, id DESC")
    abstract suspend fun idsInMap(map: String): List<Long>

    @Query("SELECT * FROM media WHERE id = :id")
    abstract suspend fun item(id: Long): MediaItem?

    @Query("SELECT id, lat, lon, momentUtc FROM media WHERE verborgen = 0 AND lat IS NOT NULL AND lon IS NOT NULL AND id NOT IN (SELECT id FROM wacht) ORDER BY momentUtc DESC, id DESC")
    abstract fun kaartPunten(): Flow<List<KaartPunt>>

    @Query("SELECT * FROM media WHERE id IN (:ids) AND id NOT IN (SELECT id FROM wacht) ORDER BY momentUtc DESC, id DESC")
    abstract suspend fun itemsOpIds(ids: List<Long>): List<MediaItem>

    @Query("SELECT * FROM media WHERE id NOT IN (SELECT id FROM wacht) ORDER BY momentUtc DESC, id DESC")
    abstract suspend fun alleItems(): List<MediaItem>

    /** Zoeken gebruikt de opnametijd als die er al is; de kalender dus ook. */
    @Query("SELECT COALESCE(opnameMomentUtc, momentUtc) AS momentUtc, tijdzoneId FROM media WHERE id NOT IN (SELECT id FROM wacht)")
    abstract suspend fun dagTijden(): List<DagTijd>

    @Query("SELECT id, naam, grootte, isVideo, duurMs FROM media ORDER BY momentUtc DESC, id DESC")
    abstract suspend fun zoekTaken(): List<ZoekTaakItem>

    @Query("SELECT * FROM mappen ORDER BY nieuwsteUtc DESC")
    abstract fun mappen(): Flow<List<MapInfo>>

    @Query("SELECT COUNT(*) FROM media WHERE id NOT IN (SELECT id FROM wacht)")
    abstract fun aantalItems(): Flow<Int>

    @Query("SELECT COUNT(*) AS aantal, MAX(momentUtc) AS nieuwsteUtc FROM media WHERE verborgen = 1")
    abstract fun vanApps(): Flow<AppFotos>

    @Query("SELECT COUNT(*) FROM mappen")
    abstract fun aantalMappen(): Flow<Int>

    @Query("SELECT COUNT(*) FROM media WHERE metadataGelezen = 1")
    abstract fun aantalVerrijkt(): Flow<Int>

    @Query("SELECT COUNT(*) FROM media WHERE opnameMomentUtc IS NOT NULL AND opnameMomentUtc != momentUtc")
    abstract fun aantalWachtendeTijden(): Flow<Int>

    // ---- wachtrij voor de prullenbak (alleen prullenbak/Wachtrij.kt) ----

    @Upsert abstract suspend fun zetWacht(rijen: List<Wacht>)

    @Query("DELETE FROM wacht WHERE id IN (:ids)")
    abstract suspend fun uitWacht(ids: List<Long>)

    /** weggehaald in de app, maar nog niet in de prullenbak */
    @Query("SELECT * FROM media WHERE id IN (SELECT id FROM wacht WHERE gedaan = 0)")
    abstract suspend fun wachtend(): List<MediaItem>

    // ---- schrijven (alleen de Indexeerder) ----

    @Query("DELETE FROM wacht") abstract suspend fun leegWacht()

    /** uit de index, dus ook niet meer nodig in de wachtrij */
    @Query("DELETE FROM wacht WHERE id NOT IN (SELECT id FROM media)")
    abstract suspend fun ruimWachtOp()

    /** ergens anders teruggezet */
    @Query("DELETE FROM wacht WHERE gedaan = 1 AND id IN (:ids)")
    abstract suspend fun wachtTerug(ids: List<Long>)

    @Query("SELECT COUNT(*) FROM media")
    abstract suspend fun telItems(): Int

    @Query("SELECT id FROM media")
    abstract suspend fun alleIds(): List<Long>

    @Query("SELECT * FROM media WHERE map = :map")
    abstract suspend fun itemsInMap(map: String): List<MediaItem>

    @Query("SELECT DISTINCT map FROM media WHERE id IN (:ids)")
    abstract suspend fun mappenVan(ids: List<Long>): List<String>

    @Query("SELECT * FROM media WHERE id IN (:ids)")
    abstract suspend fun bestaandeOpIds(ids: List<Long>): List<MediaItem>

    @Query("SELECT id, map, naam, grootte, isVideo, mime, momentUtc, generatie FROM media WHERE metadataGelezen = 0 ORDER BY momentUtc DESC, id DESC LIMIT :limiet")
    abstract suspend fun nogTeLezen(limiet: Int): List<MetadataTaak>

    /** Alles in [map] en daaronder; [begin] is [map] met een slash erachter. */
    @Query("SELECT map, naam, grootte, lat IS NOT NULL AS plek FROM media WHERE map = :map OR substr(map, 1, length(:begin)) = :begin")
    abstract suspend fun inBibliotheek(map: String, begin: String): List<BibliotheekItem>

    /** Alles in [map] en daaronder (zonder wachtrij); [begin] is [map] met een slash erachter. */
    @Query(
        "SELECT * FROM media " +
            "WHERE (lower(map) = lower(:map) OR substr(lower(map), 1, length(:begin)) = lower(:begin)) " +
            "AND id NOT IN (SELECT id FROM wacht)",
    )
    abstract suspend fun itemsInBibliotheek(map: String, begin: String): List<MediaItem>

    /** Al gelezen, maar zonder plek: misschien weet de laptop hem. */
    @Query(
        "SELECT id, map, naam, grootte, isVideo, mime, momentUtc, generatie FROM media " +
            "WHERE metadataGelezen = 1 AND lat IS NULL AND (map = :map OR substr(map, 1, length(:begin)) = :begin)",
    )
    abstract suspend fun gelezenZonderPlek(map: String, begin: String): List<MetadataTaak>

    /** Na een verbetering in het lezen: alles zonder plek nog eens bekijken. */
    @Query("UPDATE media SET metadataGelezen = 0 WHERE lat IS NULL")
    abstract suspend fun leesZonderPlekOpnieuw()

    /** [generatie]: is het bestand tijdens het lezen veranderd, dan telt dit niet en komt het nog een keer aan de beurt. */
    @Query(
        "UPDATE media SET opnameMomentUtc = :opnameMomentUtc, tijdzoneId = :tijdzoneId, " +
            "lat = :lat, lon = :lon, metadataGelezen = :klaar WHERE id = :id AND generatie = :generatie",
    )
    abstract suspend fun zetMetadata(
        id: Long,
        generatie: Long,
        opnameMomentUtc: Long?,
        tijdzoneId: String?,
        lat: Double?,
        lon: Double?,
        klaar: Boolean,
    )

    @Transaction
    open suspend fun zetMetadataBlok(bijwerkingen: List<MetadataBijwerking>) {
        for (b in bijwerkingen) {
            zetMetadata(b.id, b.generatie, b.opnameMomentUtc, b.tijdzoneId, b.lat, b.lon, b.klaar)
        }
    }

    @Query("SELECT DISTINCT map FROM media WHERE opnameMomentUtc IS NOT NULL AND opnameMomentUtc != momentUtc")
    abstract suspend fun mappenMetWachtendeTijden(): List<String>

    @Query(
        "UPDATE media SET momentUtc = COALESCE(opnameMomentUtc, momentUtc), opnameMomentUtc = NULL " +
            "WHERE opnameMomentUtc IS NOT NULL AND opnameMomentUtc != momentUtc",
    )
    abstract suspend fun schrijfOpnameTijden()

    @Transaction
    open suspend fun pasOpnameTijdenToe(): Int {
        val mappen = mappenMetWachtendeTijden()
        if (mappen.isEmpty()) return 0
        schrijfOpnameTijden()
        for (pad in mappen) {
            val info = aggregeerMappen(itemsInMap(pad)).firstOrNull()
            if (info == null) verwijderMap(pad) else zetMappen(listOf(info))
        }
        return mappen.size
    }

    @Upsert abstract suspend fun zetItems(items: List<MediaItem>)
    @Upsert abstract suspend fun zetMappen(mappen: List<MapInfo>)

    @Query("DELETE FROM media WHERE id IN (:ids)")
    abstract suspend fun verwijderItems(ids: List<Long>)

    @Query("DELETE FROM mappen WHERE pad = :pad")
    abstract suspend fun verwijderMap(pad: String)

    @Query("DELETE FROM media") abstract suspend fun leegItems()
    @Query("DELETE FROM mappen") abstract suspend fun leegMappen()

    @Transaction
    open suspend fun vervangAlles(items: List<MediaItem>) {
        leegItems()
        leegMappen()
        // de nummers kunnen nu van andere foto's zijn
        leegWacht()
        items.chunked(BLOK).forEach { zetItems(it) }
        aggregeerMappen(items).chunked(BLOK).forEach { zetMappen(it) }
    }

    @Transaction
    open suspend fun werkBij(nieuw: List<MediaItem>, weg: List<Long>, geraakteMappen: Set<String>) {
        weg.chunked(BLOK).forEach { verwijderItems(it) }
        ruimWachtOp()
        nieuw.chunked(BLOK).forEach { blok ->
            zetItems(blok)
            wachtTerug(blok.map { it.id })
        }
        for (pad in geraakteMappen) {
            val info = aggregeerMappen(itemsInMap(pad)).firstOrNull()
            if (info == null) verwijderMap(pad) else zetMappen(listOf(info))
        }
    }
}
