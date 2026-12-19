package nl.ltc.galerij.ui.kaart

import android.graphics.RectF
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import nl.ltc.galerij.index.Indexeerder
import nl.ltc.galerij.ui.alles.MiniatuurCel
import nl.ltc.galerij.ui.theme.LtcKleuren
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.textAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.PropertyFactory.textFont
import org.maplibre.android.style.layers.PropertyFactory.textIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.textSize
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Point

private const val TAG = "LtcKaart"
private const val SOURCE_ID = "ltc-fotos"
private const val LAYER_CLUSTERS = "ltc-clusters"
private const val LAYER_CLUSTER_TELLING = "ltc-cluster-telling"
private const val LAYER_PUNTEN = "ltc-punten"
private const val LEEG_GEOJSON = """{"type":"FeatureCollection","features":[]}"""

data class KaartDoel(
    val lat: Double,
    val lon: Double,
    val volgnummer: Int,
)

@Composable
fun KaartScherm(
    doel: KaartDoel?,
    onDoelVerwerkt: () -> Unit,
    onOpen: (ids: List<Long>, id: Long) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val viewModel: KaartViewModel = viewModel()
    val indexeerder = remember(context) { Indexeerder.van(context) }

    val punten by viewModel.punten.collectAsState()
    val geoJson by viewModel.geoJson.collectAsState()
    val metadataBezig by indexeerder.metadataBezig.collectAsState()
    val geselecteerdeItems by viewModel.geselecteerdeItems.collectAsState()
    val totaalInGroep by viewModel.totaalInGroep.collectAsState()

    val actueleOnOpen by rememberUpdatedState(onOpen)
    val actueleOnDoelVerwerkt by rememberUpdatedState(onDoelVerwerkt)
    val actueleGeoJson by rememberUpdatedState(geoJson)
    val actueleDoel by rememberUpdatedState(doel)
    val actuelePunten by rememberUpdatedState(punten)

    var actieveKaart by remember { mutableStateOf<MapLibreMap?>(null) }
    var actieveStijl by remember { mutableStateOf<Style?>(null) }
    var laatstGezetteJson by remember { mutableStateOf<String?>(null) }
    var cameraGezet by remember { mutableStateOf(false) }
    var laadFout by remember { mutableStateOf(false) }

    val accentArgb = LtcKleuren.accent.toArgb()
    val vlak0Argb = LtcKleuren.vlak0.toArgb()
    val tekstArgb = LtcKleuren.tekst.toArgb()

    val mapView = remember(context) {
        MapLibre.getInstance(context.applicationContext)
        val opties = MapLibreMapOptions.createFromAttributes(context).apply {
            textureMode(true)
        }
        MapView(context, opties)
    }

    fun laadStijl(map: MapLibreMap) {
        laadFout = false
        map.setStyle(Style.Builder().fromUri(KAART_STIJL_URL)) { style ->
            val initJson = actueleGeoJson ?: LEEG_GEOJSON
            val options = GeoJsonOptions()
                .withCluster(true)
                .withClusterMaxZoom(14)
                .withClusterRadius(48)
            style.addSource(GeoJsonSource(SOURCE_ID, initJson, options))
            style.addLayer(
                CircleLayer(LAYER_CLUSTERS, SOURCE_ID)
                    .withFilter(Expression.has("point_count"))
                    .withProperties(
                        circleColor(accentArgb),
                        circleStrokeColor(vlak0Argb),
                        circleStrokeWidth(2f),
                        circleRadius(
                            Expression.step(
                                Expression.get("point_count"),
                                Expression.literal(16f),
                                Expression.stop(10, 20f),
                                Expression.stop(100, 24f),
                                Expression.stop(1000, 29f),
                            ),
                        ),
                    ),
            )
            style.addLayer(
                SymbolLayer(LAYER_CLUSTER_TELLING, SOURCE_ID)
                    .withFilter(Expression.has("point_count"))
                    .withProperties(
                        textField(Expression.get("point_count_abbreviated")),
                        textFont(arrayOf("Noto Sans Regular")),
                        textSize(12f),
                        textColor(vlak0Argb),
                        textIgnorePlacement(true),
                        textAllowOverlap(true),
                    ),
            )
            style.addLayer(
                CircleLayer(LAYER_PUNTEN, SOURCE_ID)
                    .withFilter(Expression.not(Expression.has("point_count")))
                    .withProperties(
                        circleColor(accentArgb),
                        circleRadius(8f),
                        circleStrokeColor(tekstArgb),
                        circleStrokeWidth(2f),
                    ),
            )
            laatstGezetteJson = initJson
            actieveStijl = style
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        var aangemaakt = false
        var vernietigd = false

        val foutListener = MapView.OnDidFailLoadingMapListener { foutmelding ->
            Log.w(TAG, "kaart laden mislukt: $foutmelding")
            laadFout = true
        }
        mapView.addOnDidFailLoadingMapListener(foutListener)

        val observer = LifecycleEventObserver { _, event ->
            if (vernietigd) return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_CREATE -> if (!aangemaakt) {
                    mapView.onCreate(null)
                    aangemaakt = true
                }
                Lifecycle.Event.ON_START -> {
                    if (!aangemaakt) {
                        mapView.onCreate(null)
                        aangemaakt = true
                    }
                    mapView.onStart()
                }
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        if (!aangemaakt && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.CREATED)) {
            mapView.onCreate(null)
            aangemaakt = true
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                mapView.onStart()
            }
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                mapView.onResume()
            }
        }

        mapView.getMapAsync { map ->
            if (vernietigd) return@getMapAsync
            actieveKaart = map
            map.addOnCameraIdleListener {
                val doelPos = map.cameraPosition.target ?: return@addOnCameraIdleListener
                viewModel.laatsteCamera = StartCamera(
                    lat = doelPos.latitude,
                    lon = doelPos.longitude,
                    zoom = map.cameraPosition.zoom,
                )
            }
            map.addOnMapClickListener { klikPunt ->
                val stijl = actieveStijl ?: return@addOnMapClickListener false
                val bron = stijl.getSourceAs<GeoJsonSource>(SOURCE_ID)
                    ?: return@addOnMapClickListener false
                val schermPunt = map.projection.toScreenLocation(klikPunt)
                val hitbox = RectF(
                    schermPunt.x - 28f,
                    schermPunt.y - 28f,
                    schermPunt.x + 28f,
                    schermPunt.y + 28f,
                )
                val geraakt = map.queryRenderedFeatures(hitbox, LAYER_CLUSTERS, LAYER_PUNTEN)
                if (geraakt.isEmpty()) {
                    viewModel.sluitGroep()
                    return@addOnMapClickListener false
                }

                val cluster = geraakt.firstOrNull { it.hasProperty("point_count") }
                if (cluster != null) {
                    val aantal = cluster.getNumberProperty("point_count")?.toInt() ?: 0
                    val expansieZoom = try {
                        bron.getClusterExpansionZoom(cluster)
                    } catch (fout: Exception) {
                        Log.w(TAG, "cluster-zoom mislukt", fout)
                        return@addOnMapClickListener true
                    }
                    if (moetGroepOpenen(aantal, map.cameraPosition.zoom, expansieZoom)) {
                        val ids = try {
                            bron.getClusterLeaves(cluster, MAX_GROEP_ITEMS.toLong(), 0L)
                                .features()
                                ?.mapNotNull { it.getNumberProperty("id")?.toLong() }
                                .orEmpty()
                        } catch (fout: Exception) {
                            Log.w(TAG, "cluster-items ophalen mislukt", fout)
                            emptyList()
                        }
                        viewModel.selecteerGroep(ids, aantal)
                    } else {
                        val doelLatLng = (cluster.geometry() as? Point)
                            ?.let { LatLng(it.latitude(), it.longitude()) }
                            ?: klikPunt
                        map.moveCamera(
                            CameraUpdateFactory.newLatLngZoom(
                                doelLatLng,
                                (expansieZoom + 0.5).coerceAtMost(17.0),
                            ),
                        )
                    }
                    return@addOnMapClickListener true
                }

                val ids = geraakt.mapNotNull { it.getNumberProperty("id")?.toLong() }.distinct()
                when {
                    ids.size == 1 -> actueleOnOpen(ids, ids.first())
                    ids.size > 1 -> viewModel.selecteerGroep(ids, ids.size)
                }
                true
            }
            val startDoel = actueleDoel
            val bewaard = viewModel.laatsteCamera
            if (startDoel != null) {
                map.moveCamera(
                    CameraUpdateFactory.newLatLngZoom(
                        LatLng(startDoel.lat, startDoel.lon),
                        FOCUS_ZOOM_NIVEAU,
                    ),
                )
                cameraGezet = true
                viewModel.sluitGroep()
                actueleOnDoelVerwerkt()
            } else if (bewaard != null) {
                map.moveCamera(
                    CameraUpdateFactory.newLatLngZoom(
                        LatLng(bewaard.lat, bewaard.lon),
                        bewaard.zoom,
                    ),
                )
                cameraGezet = true
            } else {
                actuelePunten?.let { lijst ->
                    val start = berekenStartCamera(lijst)
                    map.moveCamera(
                        CameraUpdateFactory.newLatLngZoom(
                            LatLng(start.lat, start.lon),
                            start.zoom,
                        ),
                    )
                    cameraGezet = true
                }
            }
            laadStijl(map)
        }

        onDispose {
            vernietigd = true
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.removeOnDidFailLoadingMapListener(foutListener)
            actieveStijl = null
            actieveKaart = null
            if (aangemaakt) {
                mapView.onPause()
                mapView.onStop()
                mapView.onDestroy()
            }
        }
    }

    LaunchedEffect(geoJson, actieveStijl) {
        val stijl = actieveStijl ?: return@LaunchedEffect
        val nieuweJson = geoJson ?: return@LaunchedEffect
        if (nieuweJson == laatstGezetteJson) return@LaunchedEffect
        stijl.getSourceAs<GeoJsonSource>(SOURCE_ID)?.setGeoJson(nieuweJson)
        laatstGezetteJson = nieuweJson
    }

    LaunchedEffect(doel, actieveKaart) {
        val map = actieveKaart ?: return@LaunchedEffect
        val nieuwDoel = doel ?: return@LaunchedEffect
        map.moveCamera(
            CameraUpdateFactory.newLatLngZoom(
                LatLng(nieuwDoel.lat, nieuwDoel.lon),
                FOCUS_ZOOM_NIVEAU,
            ),
        )
        cameraGezet = true
        viewModel.sluitGroep()
        actueleOnDoelVerwerkt()
    }

    LaunchedEffect(punten, actieveKaart) {
        val map = actieveKaart ?: return@LaunchedEffect
        if (cameraGezet || doel != null) return@LaunchedEffect
        val lijst = punten ?: return@LaunchedEffect
        val start = berekenStartCamera(lijst)
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(start.lat, start.lon), start.zoom))
        cameraGezet = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LtcKleuren.vlak0),
    ) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize(),
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
        ) {
            val tellerTekst = when {
                punten == null -> null
                punten.orEmpty().isEmpty() && metadataBezig -> "Locaties worden nog gelezen…"
                punten.orEmpty().isEmpty() -> "Nog geen foto's met locatie gevonden"
                else -> formatteerKaartTeller(punten.orEmpty().size, metadataBezig)
            }
            if (tellerTekst != null) {
                Text(
                    text = tellerTekst,
                    style = MaterialTheme.typography.labelMedium,
                    color = LtcKleuren.tekst,
                    modifier = Modifier
                        .background(LtcKleuren.vlak1.copy(alpha = 0.88f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            if (laadFout) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .background(LtcKleuren.vlak2, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "Kaarttegels konden niet worden geladen",
                        style = MaterialTheme.typography.bodySmall,
                        color = LtcKleuren.tekst,
                    )
                    OutlinedButton(
                        onClick = { actieveKaart?.let(::laadStijl) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = LtcKleuren.accent),
                    ) {
                        Text("Opnieuw")
                    }
                }
            }
        }

        if (geselecteerdeItems.isNotEmpty()) {
            val groepIds = remember(geselecteerdeItems) { geselecteerdeItems.map { it.id } }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(LtcKleuren.vlak1),
            ) {
                HorizontalDivider(color = LtcKleuren.lijn)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = formatteerGroepTitel(geselecteerdeItems.size, totaalInGroep),
                        style = MaterialTheme.typography.titleSmall,
                        color = LtcKleuren.tekst,
                    )
                    Text(
                        text = "Sluiten",
                        style = MaterialTheme.typography.labelLarge,
                        color = LtcKleuren.accent,
                        modifier = Modifier.clickable { viewModel.sluitGroep() },
                    )
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                ) {
                    items(
                        items = geselecteerdeItems,
                        key = { "k${it.id}" },
                    ) { item ->
                        MiniatuurCel(
                            item = item,
                            onClick = { onOpen(groepIds, item.id) },
                        )
                    }
                }
            }
        }
    }
}
