package nl.ltc.galerij.ui.kaart

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import nl.ltc.galerij.ui.theme.LtcKleuren
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.BackgroundLayer
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource

internal const val BRON_FOTOS = "ltc-fotos"
internal const val LAAG_FOTOS = "ltc-foto"
internal const val LAAG_AANTAL_VLAK = "ltc-aantal-vlak"
private const val LAAG_AANTAL = "ltc-aantal"

private const val AANTAL = "point_count"
private const val OMSLAG = "omslag"

// de kaart zelf: land iets lichter dan het water, zodat je kusten en landen ziet
private val LAND = Color(0xFF1D1E22).toArgb()
private val WATER = Color(0xFF0A0B0E).toArgb()
private val GROEN = Color(0xFF1F2422).toArgb()
private val BEBOUWD = Color(0xFF24252A).toArgb()
private val WEG = Color(0xFF34353B).toArgb()
private val GRENS = Color(0xFF5A5B63).toArgb()
private val PLAATS = Color(0xFFB4B4BA).toArgb()
private val LANDNAAM = Color(0xFFE2E2E6).toArgb()

/** Nederlandse naam, anders de naam in ons schrift, anders zoals hij daar heet. */
private val NEDERLANDSE_NAAM: Expression = Expression.coalesce(
    Expression.get("name:nl"),
    Expression.get("name:latin"),
    Expression.get("name"),
)

/** De donkere OpenFreeMap-stijl is bijna helemaal zwart; dit maakt hem leesbaar. */
internal fun kleurKaart(stijl: Style) {
    for (laag in stijl.layers) {
        val id = laag.id
        when (laag) {
            is BackgroundLayer -> laag.setProperties(PropertyFactory.backgroundColor(LAND))
            is FillLayer -> when {
                id == "water" -> laag.setProperties(PropertyFactory.fillColor(WATER))
                id == "landcover_wood" || id == "landuse_park" -> laag.setProperties(PropertyFactory.fillColor(GROEN))
                id == "landuse_residential" || id == "building" -> laag.setProperties(PropertyFactory.fillColor(BEBOUWD))
            }
            is LineLayer -> when {
                id == "waterway" -> laag.setProperties(PropertyFactory.lineColor(WATER))
                id == "boundary_state" -> laag.setProperties(PropertyFactory.visibility(Property.NONE))
                id.startsWith("boundary") -> laag.setProperties(PropertyFactory.lineColor(GRENS))
                id.startsWith("highway") && !id.endsWith("casing") -> laag.setProperties(PropertyFactory.lineColor(WEG))
            }
            is SymbolLayer -> when {
                id == "place_state" -> laag.setProperties(PropertyFactory.visibility(Property.NONE))
                id.startsWith("place") -> laag.setProperties(
                    PropertyFactory.textField(NEDERLANDSE_NAAM),
                    PropertyFactory.textColor(if (id.startsWith("place_country")) LANDNAAM else PLAATS),
                    PropertyFactory.textHaloColor(LAND),
                )
                id.startsWith("highway_name") ->
                    laag.setProperties(PropertyFactory.textColor(PLAATS), PropertyFactory.textHaloColor(LAND))
            }
        }
    }
}

/** Foto's op de kaart; dicht bij elkaar worden ze één foto met het aantal erbij. */
internal fun voegFotosToe(stijl: Style, geoJson: String) {
    val opties = GeoJsonOptions()
        .withCluster(true)
        .withClusterMaxZoom(16)
        .withClusterRadius(58)
        // het hoogste nummer is de foto die het laatst op de telefoon kwam: die staat op de kaart
        .withClusterProperty(
            OMSLAG,
            Expression.max(Expression.accumulated(), Expression.get(OMSLAG)),
            Expression.get("id"),
        )
    stijl.addSource(GeoJsonSource(BRON_FOTOS, geoJson, opties))

    val isGroep = Expression.has(AANTAL)
    stijl.addLayer(
        SymbolLayer(LAAG_FOTOS, BRON_FOTOS).withProperties(
            PropertyFactory.iconImage(
                Expression.concat(
                    Expression.literal(FOTO_ICOON),
                    Expression.toString(Expression.coalesce(Expression.get(OMSLAG), Expression.get("id"))),
                ),
            ),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
        ),
    )
    val hoek = arrayOf(22f, -22f)
    stijl.addLayer(
        CircleLayer(LAAG_AANTAL_VLAK, BRON_FOTOS).withFilter(isGroep).withProperties(
            PropertyFactory.circleColor(LtcKleuren.accent.toArgb()),
            PropertyFactory.circleStrokeColor(LtcKleuren.vlak0.toArgb()),
            PropertyFactory.circleStrokeWidth(2f),
            PropertyFactory.circleRadius(
                Expression.step(
                    Expression.get(AANTAL),
                    Expression.literal(10f),
                    Expression.stop(100, 13f),
                    Expression.stop(1000, 15f),
                ),
            ),
            PropertyFactory.circleTranslate(hoek),
        ),
    )
    stijl.addLayer(
        SymbolLayer(LAAG_AANTAL, BRON_FOTOS).withFilter(isGroep).withProperties(
            PropertyFactory.textField(Expression.get("point_count_abbreviated")),
            PropertyFactory.textFont(arrayOf("Noto Sans Bold")),
            PropertyFactory.textSize(11f),
            PropertyFactory.textColor(LtcKleuren.vlak0.toArgb()),
            PropertyFactory.textTranslate(hoek),
            PropertyFactory.textIgnorePlacement(true),
            PropertyFactory.textAllowOverlap(true),
        ),
    )
}
