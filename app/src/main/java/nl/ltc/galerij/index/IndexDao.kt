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
    val isVideo: Boolean,
    val mime: String,
    val momentUtc: Long,
)

data class MetadataBijwerking(
    val id: Long,
    val opnameMomentUtc: Long?,
    val tijdzoneId: String?,
    val lat: Double?,
    val lon: Double?,
)

/** Wat Android aan foto's van WhatsApp, Telegram en LINE doorgeeft. */
data class AppFotos(
    val aantal: Int,
    val nieuwsteUtc: Long?,
)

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

data class KaartPunt(
    val id: Long,
    val lat: Double,
    val lon: Double,
    val momentUtc: Long,
)

@Dao
abstract class IndexDao {
    // ---- lezen (schermen) ----

    /** [metApps]: ook WhatsApp, Telegram en LINE */
    @Query("SELECT * FROM media WHERE (:metApps OR verborgen = 0) ORDER BY momentUtc DESC, id DESC")
    abstract fun alles(metApps: Boolean): PagingSource<Int, MediaItem>

    /** alleen deze map zelf, zonder submappen */
    @Query("SELECT * FROM media WHERE map = :map ORDER BY momentUtc DESC, id DESC")
    abstract fun inMap(map: String): PagingSource<Int, MediaItem>

    /** zelfde volgorde als [alles]; voor de viewer */
    @Query("SELECT id FROM media WHERE (:metApps OR verborgen = 0) ORDER BY momentUtc DESC, id DESC")
    abstract suspend fun idsAlles(metApps: Boolean): List<Long>

    /** zelfde volgorde als [inMap]; voor de viewer */
    @Query("SELECT id FROM media WHERE map = :map ORDER BY momentUtc DESC, id DESC")
    abstract suspend fun idsInMap(map: String): List<Long>

    @Query("SELECT * FROM media WHERE id = :id")
    abstract suspend fun item(id: Long): MediaItem?

    @Query("SELECT id, lat, lon, momentUtc FROM media WHERE verborgen = 0 AND lat IS NOT NULL AND lon IS NOT NULL ORDER BY momentUtc DESC, id DESC")
    abstract fun kaartPunten(): Flow<List<KaartPunt>>

    @Query("SELECT * FROM media WHERE id IN (:ids) ORDER BY momentUtc DESC, id DESC")
    abstract suspend fun itemsOpIds(ids: List<Long>): List<MediaItem>

    @Query("SELECT * FROM media ORDER BY momentUtc DESC, id DESC")
    abstract suspend fun alleItems(): List<MediaItem>

    @Query("SELECT id, naam, grootte, isVideo, duurMs FROM media ORDER BY momentUtc DESC, id DESC")
    abstract suspend fun zoekTaken(): List<ZoekTaakItem>

    @Query("SELECT * FROM mappen ORDER BY nieuwsteUtc DESC")
    abstract fun mappen(): Flow<List<MapInfo>>

    @Query("SELECT COUNT(*) FROM media")
    abstract fun aantalItems(): Flow<Int>

    @Query("SELECT COUNT(*) AS aantal, MAX(momentUtc) AS nieuwsteUtc FROM media WHERE verborgen = 1")
    abstract fun vanApps(): Flow<AppFotos>

    @Query("SELECT COUNT(*) FROM mappen")
    abstract fun aantalMappen(): Flow<Int>

    @Query("SELECT COUNT(*) FROM media WHERE metadataGelezen = 1")
    abstract fun aantalVerrijkt(): Flow<Int>

    @Query("SELECT COUNT(*) FROM media WHERE opnameMomentUtc IS NOT NULL AND opnameMomentUtc != momentUtc")
    abstract fun aantalWachtendeTijden(): Flow<Int>

    // ---- schrijven (alleen de Indexeerder) ----

    @Query("SELECT COUNT(*) FROM media")
    abstract suspend fun telItems(): Int

    @Query("SELECT id FROM media")
    abstract suspend fun alleIds(): List<Long>

    @Query("SELECT * FROM media WHERE map = :map")
    abstract suspend fun itemsInMap(map: String): List<MediaItem>

    @Query("SELECT DISTINCT map FROM media WHERE id IN (:ids)")
    abstract suspend fun mappenVan(ids: List<Long>): List<String>

    @Query("SELECT id, isVideo, mime, momentUtc FROM media WHERE metadataGelezen = 0 ORDER BY momentUtc DESC, id DESC LIMIT :limiet")
    abstract suspend fun nogTeLezen(limiet: Int): List<MetadataTaak>

    @Query(
        "UPDATE media SET opnameMomentUtc = :opnameMomentUtc, tijdzoneId = :tijdzoneId, " +
            "lat = :lat, lon = :lon, metadataGelezen = 1 WHERE id = :id",
    )
    abstract suspend fun zetMetadata(
        id: Long,
        opnameMomentUtc: Long?,
        tijdzoneId: String?,
        lat: Double?,
        lon: Double?,
    )

    @Transaction
    open suspend fun zetMetadataBlok(bijwerkingen: List<MetadataBijwerking>) {
        for (b in bijwerkingen) {
            zetMetadata(b.id, b.opnameMomentUtc, b.tijdzoneId, b.lat, b.lon)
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
        items.chunked(BLOK).forEach { zetItems(it) }
        aggregeerMappen(items).chunked(BLOK).forEach { zetMappen(it) }
    }

    @Transaction
    open suspend fun werkBij(nieuw: List<MediaItem>, weg: List<Long>, geraakteMappen: Set<String>) {
        weg.chunked(BLOK).forEach { verwijderItems(it) }
        nieuw.chunked(BLOK).forEach { zetItems(it) }
        for (pad in geraakteMappen) {
            val info = aggregeerMappen(itemsInMap(pad)).firstOrNull()
            if (info == null) verwijderMap(pad) else zetMappen(listOf(info))
        }
    }
}
