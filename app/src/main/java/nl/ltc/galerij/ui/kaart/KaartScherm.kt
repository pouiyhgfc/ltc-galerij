package nl.ltc.galerij.ui.kaart

import android.graphics.RectF
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.index.Indexeerder
import nl.ltc.galerij.ui.alles.Terugkeer
import nl.ltc.galerij.ui.mappen.formatteerAantal
import nl.ltc.galerij.ui.theme.LtcKleuren
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Point

private const val TAG = "LtcKaart"
private const val KEUZE_ALLES = "alles"

/** zodat één plek niet tot op straatniveau inzoomt */
private const val RAND_GRADEN = 0.02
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
    terugkeer: Terugkeer,
    onOpen: (ids: List<Long>, id: Long) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val viewModel: KaartViewModel = viewModel()
    val indexeerder = remember(context) { Indexeerder.van(context) }

    val punten by viewModel.punten.collectAsState()
    val geoJson by viewModel.geoJson.collectAsState()
    val metadataBezig by indexeerder.metadataBezig.collectAsState()
    val dao = remember(context) { IndexDatabase.van(context).dao() }
    val items by remember(dao) { dao.aantalItems() }.collectAsState(initial = 0)
    val verrijkt by remember(dao) { dao.aantalVerrijkt() }.collectAsState(initial = 0)
    val landen by viewModel.landen.collectAsState()
    val groep by viewModel.groep.collectAsState()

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

    // landcode, KEUZE_ALLES, of null zodra je de kaart zelf verschuift
    var keuze by rememberSaveable { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()
    val fotos = remember(context) { KaartFotos(context, scope) }
    val dichtheid = LocalDensity.current

    fun toonGebied(gebieden: List<LandGroep>) {
        val map = actieveKaart ?: return
        if (gebieden.isEmpty()) return
        viewModel.sluitGroep()
        val grenzen = LatLngBounds.from(
            gebieden.maxOf { it.noord } + RAND_GRADEN,
            gebieden.maxOf { it.oost } + RAND_GRADEN,
            gebieden.minOf { it.zuid } - RAND_GRADEN,
            gebieden.minOf { it.west } - RAND_GRADEN,
        )
        val (zij, boven) = with(dichtheid) { 48.dp.roundToPx() to 92.dp.roundToPx() }
        map.moveCamera(CameraUpdateFactory.newLatLngBounds(grenzen, zij, boven, zij, zij))
    }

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
            kleurKaart(style)
            voegFotosToe(style, initJson)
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
        val beeldListener = MapView.OnStyleImageMissingListener { naam ->
            if (!vernietigd) actieveKaart?.style?.let { fotos.gevraagd(naam, it) }
        }
        mapView.addOnStyleImageMissingListener(beeldListener)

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
            map.uiSettings.apply {
                isLogoEnabled = false
                isRotateGesturesEnabled = false
                isTiltGesturesEnabled = false
                setAttributionTintColor(LtcKleuren.neutraal.toArgb())
                val marge = with(dichtheid) { 10.dp.roundToPx() }
                setAttributionMargins(marge, 0, 0, marge)
            }
            map.addOnCameraMoveStartedListener { reden ->
                if (reden == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) keuze = null
            }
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
                val bron = stijl.getSourceAs<GeoJsonSource>(BRON_FOTOS)
                    ?: return@addOnMapClickListener false
                val schermPunt = map.projection.toScreenLocation(klikPunt)
                val hitbox = RectF(
                    schermPunt.x - 28f,
                    schermPunt.y - 28f,
                    schermPunt.x + 28f,
                    schermPunt.y + 28f,
                )
                val geraakt = map.queryRenderedFeatures(hitbox, LAAG_FOTOS, LAAG_AANTAL_VLAK)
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
            mapView.removeOnStyleImageMissingListener(beeldListener)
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
        stijl.getSourceAs<GeoJsonSource>(BRON_FOTOS)?.setGeoJson(nieuweJson)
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
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(top = 4.dp),
        ) {
            val aantal = punten?.size ?: 0
            if (aantal > 0) {
                LandenRij(
                    landen = landen.orEmpty(),
                    totaal = aantal,
                    alles = keuze == KEUZE_ALLES,
                    gekozen = keuze,
                    onAlles = {
                        keuze = KEUZE_ALLES
                        toonGebied(landen.orEmpty())
                    },
                    onLand = { land ->
                        keuze = land.code
                        toonGebied(listOf(land))
                    },
                )
                // anders lijkt het alsof dit alles is
                if (metadataBezig && items > 0) {
                    Mededeling("Plekken lezen: ${formatteerAantal(verrijkt)} van ${formatteerAantal(items)}. Er komen nog foto's bij.")
                }
            } else if (punten != null) {
                Mededeling(if (metadataBezig) "Locaties worden nog gelezen…" else "Nog geen foto's met locatie gevonden")
            }
            if (laadFout) {
                Mededeling("De kaart laadt niet. Heb je internet?") {
                    Text(
                        text = "Opnieuw",
                        style = MaterialTheme.typography.labelLarge,
                        color = LtcKleuren.accent,
                        modifier = Modifier
                            .clickable(role = Role.Button) { actieveKaart?.let(::laadStijl) }
                            .padding(8.dp),
                    )
                }
            }
        }

        groep?.let { open ->
            GroepPaneel(
                groep = open,
                terugkeer = terugkeer,
                onSluit = viewModel::sluitGroep,
                onOpen = onOpen,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun Mededeling(tekst: String, actie: @Composable () -> Unit = {}) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(horizontal = 14.dp)
            .background(LtcKleuren.vlak1.copy(alpha = 0.94f), CircleShape)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(text = tekst, style = MaterialTheme.typography.bodyMedium, color = LtcKleuren.tekst)
        actie()
    }
}
