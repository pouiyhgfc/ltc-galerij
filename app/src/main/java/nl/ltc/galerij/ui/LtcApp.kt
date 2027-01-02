package nl.ltc.galerij.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.painterResource
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.ltc.galerij.R
import nl.ltc.galerij.index.IndexDao
import nl.ltc.galerij.index.IndexDatabase
import nl.ltc.galerij.index.Indexeerder
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.index.uri
import nl.ltc.galerij.prullenbak.Wachtrij
import nl.ltc.galerij.prullenbak.magDirect
import nl.ltc.galerij.prullenbak.prullenbakVraag
import nl.ltc.galerij.prullenbak.rememberWachtrijLoper
import nl.ltc.galerij.regels.Verbergregel
import nl.ltc.galerij.toegang.ToegangScherm
import nl.ltc.galerij.toegang.ToegangStatus
import nl.ltc.galerij.toegang.huidigeStatus
import nl.ltc.galerij.ui.alles.AllesScherm
import nl.ltc.galerij.ui.alles.Terugkeer
import nl.ltc.galerij.ui.bewerk.BewerkScherm
import nl.ltc.galerij.ui.dubbel.DubbelScherm
import nl.ltc.galerij.ui.instellingen.InstellingenScherm
import nl.ltc.galerij.ui.kaart.KaartDoel
import nl.ltc.galerij.ui.kaart.KaartScherm
import nl.ltc.galerij.ui.mappen.MapScherm
import nl.ltc.galerij.ui.mappen.MappenScherm
import nl.ltc.galerij.ui.mappen.PrullenbakScherm
import nl.ltc.galerij.ui.structuur.StructuurScherm
import nl.ltc.galerij.ui.theme.LtcKleuren
import nl.ltc.galerij.ui.verplaats.NaarMapScherm
import nl.ltc.galerij.ui.verplaats.VerplaatsBalk
import nl.ltc.galerij.ui.viewer.Bron
import nl.ltc.galerij.ui.viewer.TerugzetBalk
import nl.ltc.galerij.ui.viewer.ViewerScherm
import nl.ltc.galerij.ui.zoek.ZoekScherm
import nl.ltc.galerij.verplaats.Koppeling
import nl.ltc.galerij.verplaats.MAX_VERPLAATSEN
import nl.ltc.galerij.verplaats.Overgeslagen
import nl.ltc.galerij.verplaats.SlaOverReden
import nl.ltc.galerij.verplaats.VerplaatsResultaat
import nl.ltc.galerij.verplaats.VerplaatstItem
import nl.ltc.galerij.verplaats.Verplaatser
import nl.ltc.galerij.verplaats.isInAndroidMedia
import nl.ltc.galerij.verplaats.isInBibliotheek
import nl.ltc.galerij.verplaats.maakVerplaatsPlan
import nl.ltc.galerij.verplaats.magVerplaatsen
import nl.ltc.galerij.verplaats.meldingOvergeslagen
import nl.ltc.galerij.verplaats.naarRelatiefPad
import nl.ltc.galerij.zoek.ZoekIndexeerder
import nl.ltc.galerij.zoek.ZoekTaak
import nl.ltc.updates.Taal
import nl.ltc.updates.UpdateRegel

private const val ROUTE_INSTELLINGEN = "instellingen"
private const val ROUTE_DUBBEL = "instellingen/dubbel"
private const val ROUTE_PRULLENBAK = "mappen/prullenbak"
private const val ROUTE_NAAR_MAP = "naar-map"

/** De editor geeft hiermee aan de viewer door welke kopie net bewaard is. */
private const val KOPIE = "kopie"

/** Zoveel foto's tegelijk vragen kan Android aan. */
private const val MEESTE_TEGELIJK = 500

private const val VERPLAATS_BALK_MS = 8_000L

private val KeuzeSaver = Saver<Keuze, LongArray>(
    save = { it.ids.toLongArray() },
    restore = { Keuze(it.toSet()) },
)

@Composable
fun LtcApp() {
    val context = LocalContext.current
    var toegang by remember { mutableStateOf(huidigeStatus(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { toegang = huidigeStatus(context) }
    if (toegang != ToegangStatus.VOLLEDIG) {
        ToegangScherm(status = toegang, onGewijzigd = { toegang = huidigeStatus(context) })
        return
    }

    // index bijwerken bij elke start/terugkeer, en volgen zolang de app open is
    val indexeerder = remember { Indexeerder.van(context) }
    val scope = rememberCoroutineScope()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { scope.launch { indexeerder.bijwerken() } }
    DisposableEffect(indexeerder) {
        indexeerder.startVolgen()
        onDispose { indexeerder.stopVolgen() }
    }

    // foto's bekijken voor het zoeken: zolang de app open is, en anders op de achtergrond
    val zoekIndexeerder = remember { ZoekIndexeerder.van(context) }
    LifecycleStartEffect(zoekIndexeerder) {
        ZoekTaak.annuleer(context)
        val werk = scope.launch {
            IndexDatabase.van(context).dao().aantalItems().distinctUntilChanged().collectLatest { aantal ->
                delay(3_000)
                if (aantal > 0) zoekIndexeerder.start()
            }
        }
        onStopOrDispose {
            werk.cancel()
            zoekIndexeerder.stop()
            if (!zoekIndexeerder.voortgang.value.klaar || indexeerder.metadataBezig.value) ZoekTaak.plan(context)
        }
    }

    val dao = remember(context) { IndexDatabase.van(context).dao() }
    val wachtrij = remember { Wachtrij.van(context) }
    val balk by wachtrij.balk.collectAsState()
    val zetTerug = rememberWachtrijLoper(wachtrij)

    var keuze by rememberSaveable(stateSaver = KeuzeSaver) { mutableStateOf(Keuze.LEEG) }
    val onKies = remember { { id: Long -> keuze = keuze.tik(id) } }
    val onBeginKeuze = remember { { id: Long -> keuze = keuze.begin(id) } }
    var actieBezig by remember { mutableStateOf(false) }
    var gevraagd by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    val verwijderVraag = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { antwoord ->
        val items = gevraagd
        gevraagd = emptyList()
        if (antwoord.resultCode == Activity.RESULT_OK && items.isNotEmpty()) {
            wachtrij.legWeg(items, gedaan = true)
            keuze = keuze.verwijder(items.mapTo(HashSet()) { it.id })
        }
    }

    val verplaatser = remember(context) { Verplaatser(context) }
    var teVerplaatsen by rememberSaveable { mutableStateOf(LongArray(0)) }
    var verplaatsBalk by remember { mutableStateOf<VerplaatsBalkStaat?>(null) }
    var wachtendVerplaatsen by remember { mutableStateOf<WachtendVerplaatsen?>(null) }
    var wachtendVerplaatsPrullenbak by remember { mutableStateOf<WachtendVerplaatsPrullenbak?>(null) }

    fun sluitVerplaatsBalk(geefVrij: Boolean = true) {
        val nu = verplaatsBalk
        if (geefVrij && nu != null && !nu.weggelegdGedaan && nu.weggelegd.isNotEmpty()) {
            wachtrij.geefVrij(nu.weggelegd)
        }
        verplaatsBalk = null
    }

    DisposableEffect(Unit) {
        onDispose {
            val nu = verplaatsBalk
            if (nu != null && !nu.weggelegdGedaan && nu.weggelegd.isNotEmpty()) {
                wachtrij.geefVrij(nu.weggelegd)
            }
        }
    }

    val verplaatsPrullenbakLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { antwoord ->
        val opdracht = wachtendVerplaatsPrullenbak
        wachtendVerplaatsPrullenbak = null
        if (opdracht == null) {
            actieBezig = false
            return@rememberLauncherForActivityResult
        }
        val gelukt = antwoord.resultCode == Activity.RESULT_OK
        when (opdracht) {
            is WachtendVerplaatsPrullenbak.Erin -> {
                if (gelukt) {
                    wachtrij.legWegStil(opdracht.wegTeLeggen, gedaan = true)
                    wachtrij.sluitBalk()
                    sluitVerplaatsBalk(geefVrij = true)
                    verplaatsBalk = VerplaatsBalkStaat(
                        items = opdracht.verplaatst,
                        weggelegd = opdracht.wegTeLeggen,
                        weggelegdGedaan = true,
                        aantal = opdracht.aantalMetX,
                        mapNaam = opdracht.mapNaam,
                    )
                } else if (opdracht.verplaatst.isNotEmpty()) {
                    wachtrij.sluitBalk()
                    sluitVerplaatsBalk(geefVrij = true)
                    verplaatsBalk = VerplaatsBalkStaat(
                        items = opdracht.verplaatst,
                        mapNaam = opdracht.mapNaam,
                    )
                }
                meldingOvergeslagen(opdracht.overgeslagen, opdracht.mislukt)?.let { melding ->
                    Toast.makeText(context, melding, Toast.LENGTH_LONG).show()
                }
                actieBezig = false
            }
            is WachtendVerplaatsPrullenbak.Eruit -> {
                if (gelukt) {
                    wachtrij.haalTerug(opdracht.weggelegd)
                    scope.launch { indexeerder.bijwerken() }
                } else {
                    Toast.makeText(context, "Terugzetten lukte niet", Toast.LENGTH_LONG).show()
                }
                actieBezig = false
            }
        }
    }

    suspend fun rondVerplaatsenAf(
        resultaat: VerplaatsResultaat,
        doelMap: String,
        overgeslagen: List<Overgeslagen>,
        koppelingen: List<Koppeling>,
        directGekozenIds: Set<Long>,
    ) {
        val geluktIds = resultaat.verplaatst.mapTo(HashSet()) { it.item.id }
        val wegTeLeggen = ArrayList<MediaItem>()
        val extraOvergeslagen = ArrayList<Overgeslagen>()
        val geteldeMislukteRIds = HashSet<Long>()
        var mislukteKoppelingDoelen = 0

        for (koppeling in koppelingen) {
            val staatEr = if (koppeling.moetVerplaatsen) {
                koppeling.bibliotheek.id in geluktIds
            } else {
                verplaatser.staatInMap(koppeling.bibliotheek, doelMap)
            }
            if (staatEr) {
                wegTeLeggen += koppeling.origineel
            } else {
                extraOvergeslagen += Overgeslagen(koppeling.origineel, SlaOverReden.BIBLIOTHEEK_MISLUKT)
                if (koppeling.moetVerplaatsen &&
                    koppeling.bibliotheek.id !in directGekozenIds &&
                    geteldeMislukteRIds.add(koppeling.bibliotheek.id)
                ) {
                    mislukteKoppelingDoelen++
                }
            }
        }

        val getoondeMislukt = (resultaat.mislukt - mislukteKoppelingDoelen).coerceAtLeast(0)
        val alleOvergeslagen = overgeslagen + extraOvergeslagen
        val mapNaam = doelMap.substringAfterLast('/')
        val aantalMetX = resultaat.verplaatst.count { it.item.id in directGekozenIds } + wegTeLeggen.size

        if (wegTeLeggen.isNotEmpty()) {
            if (magDirect(context)) {
                wachtrij.legWegStil(wegTeLeggen, gedaan = false)
                wachtrij.sluitBalk()
                sluitVerplaatsBalk(geefVrij = true)
                verplaatsBalk = VerplaatsBalkStaat(
                    items = resultaat.verplaatst,
                    weggelegd = wegTeLeggen,
                    weggelegdGedaan = false,
                    aantal = aantalMetX,
                    mapNaam = mapNaam,
                )
                meldingOvergeslagen(alleOvergeslagen, getoondeMislukt)?.let { melding ->
                    Toast.makeText(context, melding, Toast.LENGTH_LONG).show()
                }
                actieBezig = false
            } else {
                wachtendVerplaatsPrullenbak = WachtendVerplaatsPrullenbak.Erin(
                    verplaatst = resultaat.verplaatst,
                    wegTeLeggen = wegTeLeggen,
                    aantalMetX = aantalMetX,
                    mapNaam = mapNaam,
                    overgeslagen = alleOvergeslagen,
                    mislukt = getoondeMislukt,
                )
                try {
                    verplaatsPrullenbakLauncher.launch(prullenbakVraag(context, wegTeLeggen, erin = true))
                } catch (fout: Exception) {
                    wachtendVerplaatsPrullenbak = null
                    if (resultaat.verplaatst.isNotEmpty()) {
                        wachtrij.sluitBalk()
                        sluitVerplaatsBalk(geefVrij = true)
                        verplaatsBalk = VerplaatsBalkStaat(
                            items = resultaat.verplaatst,
                            mapNaam = mapNaam,
                        )
                    }
                    meldingOvergeslagen(alleOvergeslagen, getoondeMislukt)?.let { melding ->
                        Toast.makeText(context, melding, Toast.LENGTH_LONG).show()
                    }
                    actieBezig = false
                }
            }
        } else {
            if (resultaat.verplaatst.isNotEmpty()) {
                wachtrij.sluitBalk()
                sluitVerplaatsBalk(geefVrij = true)
                verplaatsBalk = VerplaatsBalkStaat(
                    items = resultaat.verplaatst,
                    mapNaam = mapNaam,
                )
            }
            meldingOvergeslagen(alleOvergeslagen, getoondeMislukt)?.let { melding ->
                Toast.makeText(context, melding, Toast.LENGTH_LONG).show()
            }
            actieBezig = false
        }
    }

    val verplaatsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { antwoord ->
        val opdracht = wachtendVerplaatsen
        wachtendVerplaatsen = null
        if (antwoord.resultCode != Activity.RESULT_OK || opdracht == null) {
            actieBezig = false
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            try {
                when (opdracht) {
                    is WachtendVerplaatsen.Verplaats -> {
                        val resultaat = verplaatser.voerUit(
                            opdrachten = opdracht.items.map { it to opdracht.doelMap },
                            indexeerder = indexeerder,
                        )
                        rondVerplaatsenAf(
                            resultaat = resultaat,
                            doelMap = opdracht.doelMap,
                            overgeslagen = opdracht.overgeslagen,
                            koppelingen = opdracht.koppelingen,
                            directGekozenIds = opdracht.directGekozenIds,
                        )
                    }
                    is WachtendVerplaatsen.Terugzetten -> {
                        val resultaat = verplaatser.voerUit(
                            opdrachten = opdracht.opdrachten,
                            indexeerder = indexeerder,
                        )
                        meldingOvergeslagen(opdracht.overgeslagen, resultaat.mislukt)?.let { melding ->
                            Toast.makeText(context, melding, Toast.LENGTH_LONG).show()
                        }
                        if (opdracht.weggelegd.isNotEmpty() && opdracht.weggelegdGedaan) {
                            wachtendVerplaatsPrullenbak = WachtendVerplaatsPrullenbak.Eruit(opdracht.weggelegd)
                            try {
                                verplaatsPrullenbakLauncher.launch(prullenbakVraag(context, opdracht.weggelegd, erin = false))
                            } catch (fout: Exception) {
                                wachtendVerplaatsPrullenbak = null
                                Toast.makeText(context, "Terugzetten lukte niet", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
            } finally {
                if (wachtendVerplaatsPrullenbak == null) {
                    actieBezig = false
                }
            }
        }
    }

    LaunchedEffect(verplaatsBalk) {
        if (verplaatsBalk != null) {
            delay(VERPLAATS_BALK_MS)
            sluitVerplaatsBalk(geefVrij = true)
        }
    }
    LaunchedEffect(balk.items.isNotEmpty()) {
        if (balk.items.isNotEmpty()) sluitVerplaatsBalk(geefVrij = true)
    }

    val navController = rememberNavController()
    var kaartDoel by remember { mutableStateOf<KaartDoel?>(null) }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    var vorigePlek by rememberSaveable { mutableStateOf<String?>(null) }
    val huidigePlek = navBackStackEntry?.id
    LaunchedEffect(huidigePlek) {
        if (vorigePlek != null && vorigePlek != huidigePlek && keuze.actief) {
            keuze = keuze.stop()
        }
        vorigePlek = huidigePlek
    }
    val currentDestination = navBackStackEntry?.destination
    val isInstellingen = currentDestination?.route == ROUTE_INSTELLINGEN
    val huidigeRoute = currentDestination?.route
    val isNaarMap = huidigeRoute == ROUTE_NAAR_MAP
    val isViewer = huidigeRoute?.contains("/viewer") == true || huidigeRoute?.contains("/bewerken") == true
    val isZoeken = huidigeRoute?.contains("/zoek") == true
    val actieveTab = Tab.entries.firstOrNull { tab ->
        currentDestination?.hierarchy?.any { it.route == tab.route } == true
    }

    Scaffold(
        containerColor = LtcKleuren.vlak0,
        topBar = {
            if (!isViewer && !isZoeken && !isNaarMap) {
                val mapNaam = when {
                    huidigeRoute?.startsWith("mappen/map") == true ->
                        navBackStackEntry?.arguments?.getString("pad")?.substringAfterLast('/')
                    huidigeRoute == ROUTE_PRULLENBAK -> "Prullenbak"
                    huidigeRoute == ROUTE_DUBBEL -> "Dubbele foto's"
                    else -> null
                }
                Column {
                    SchermKop(
                        titel = when {
                            isInstellingen -> "Instellingen"
                            mapNaam != null -> mapNaam
                            else -> actieveTab?.label ?: Tab.ALLES.label
                        },
                        onTerug = if (isInstellingen || mapNaam != null) {
                            { navController.popBackStack() }
                        } else {
                            null
                        },
                        onZoek = if (isInstellingen || huidigeRoute == ROUTE_DUBBEL) {
                            null
                        } else {
                            { navController.navigate("${(actieveTab ?: Tab.ALLES).route}/zoek") { launchSingleTop = true } }
                        },
                        onInstellingen = if (isInstellingen || huidigeRoute == ROUTE_DUBBEL) {
                            null
                        } else {
                            { navController.navigate(ROUTE_INSTELLINGEN) { launchSingleTop = true } }
                        },
                    )
                    // alleen op de tabs zelf, niet in een map of bij de instellingen
                    if (huidigeRoute?.endsWith("/start") == true) UpdateRegel(Taal.NL, Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp))
                }
            }
        },
        // de viewer en de editor tekenen hem zelf of laten hem weg
        snackbarHost = {
            val huidigeVerplaatsBalk = verplaatsBalk
            if (!isViewer && !isNaarMap && balk.items.isNotEmpty()) {
                TerugzetBalk(aantal = balk.items.size, onTerugzetten = zetTerug, modifier = Modifier.padding(bottom = 12.dp))
            } else if (!isViewer && !isNaarMap && huidigeVerplaatsBalk != null) {
                val staat = huidigeVerplaatsBalk
                VerplaatsBalk(
                    aantal = staat.aantal,
                    mapNaam = staat.mapNaam,
                    onTerugzetten = {
                        sluitVerplaatsBalk(geefVrij = false)
                        if (staat.weggelegd.isNotEmpty() && !staat.weggelegdGedaan) {
                            wachtrij.haalTerug(staat.weggelegd)
                        }
                        if (!actieBezig && wachtendVerplaatsen == null && wachtendVerplaatsPrullenbak == null) {
                            if (staat.items.isEmpty()) {
                                if (staat.weggelegd.isNotEmpty() && staat.weggelegdGedaan) {
                                    actieBezig = true
                                    wachtendVerplaatsPrullenbak = WachtendVerplaatsPrullenbak.Eruit(staat.weggelegd)
                                    try {
                                        verplaatsPrullenbakLauncher.launch(prullenbakVraag(context, staat.weggelegd, erin = false))
                                    } catch (fout: Exception) {
                                        wachtendVerplaatsPrullenbak = null
                                        actieBezig = false
                                        Toast.makeText(context, "Terugzetten lukte niet", Toast.LENGTH_LONG).show()
                                    }
                                }
                            } else {
                                actieBezig = true
                                scope.launch {
                                    try {
                                        val opdrachten = ArrayList<Pair<MediaItem, String>>()
                                        val overgeslagen = ArrayList<Overgeslagen>()
                                        for ((vanMap, groep) in staat.items.groupBy { it.vanMap }) {
                                            val vanRelatief = naarRelatiefPad(vanMap) ?: continue
                                            val bestaande = verplaatser.bestaandeNamenInMap(vanRelatief)
                                            // item.map staat nog op vanMap: zet hem op naarMap voor de plancontrole
                                            val verplaatsteItems = groep.map { it.item.copy(map = it.naarMap) }
                                            val plan = maakVerplaatsPlan(verplaatsteItems, vanMap, bestaande)
                                            plan.teVerplaatsen.forEach { opdrachten += it to vanMap }
                                            overgeslagen += plan.overgeslagen
                                        }
                                        if (opdrachten.isEmpty()) {
                                            meldingOvergeslagen(overgeslagen)?.let { melding ->
                                                Toast.makeText(context, melding, Toast.LENGTH_LONG).show()
                                            }
                                            if (staat.weggelegd.isNotEmpty() && staat.weggelegdGedaan) {
                                                wachtendVerplaatsPrullenbak = WachtendVerplaatsPrullenbak.Eruit(staat.weggelegd)
                                                try {
                                                    verplaatsPrullenbakLauncher.launch(prullenbakVraag(context, staat.weggelegd, erin = false))
                                                } catch (fout: Exception) {
                                                    wachtendVerplaatsPrullenbak = null
                                                    actieBezig = false
                                                    Toast.makeText(context, "Terugzetten lukte niet", Toast.LENGTH_LONG).show()
                                                }
                                            } else {
                                                actieBezig = false
                                            }
                                        } else {
                                            wachtendVerplaatsen = WachtendVerplaatsen.Terugzetten(
                                                opdrachten = opdrachten,
                                                overgeslagen = overgeslagen,
                                                weggelegd = staat.weggelegd,
                                                weggelegdGedaan = staat.weggelegdGedaan,
                                            )
                                            try {
                                                verplaatsLauncher.launch(verplaatser.schrijfVraag(opdrachten.map { it.first }))
                                            } catch (fout: Exception) {
                                                wachtendVerplaatsen = null
                                                actieBezig = false
                                                Toast.makeText(context, "Terugzetten lukte niet", Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    } catch (fout: Exception) {
                                        wachtendVerplaatsen = null
                                        wachtendVerplaatsPrullenbak = null
                                        actieBezig = false
                                        Toast.makeText(context, "Terugzetten lukte niet", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        }
                    },
                    modifier = Modifier.padding(bottom = 12.dp),
                )
            }
        },
        bottomBar = {
            if (!isViewer && !isNaarMap && keuze.actief) {
                KeuzeBalk(
                    aantal = keuze.aantal,
                    onSluit = { keuze = keuze.stop() },
                    onNaarMap = {
                        if (!magVerplaatsen(keuze.aantal)) {
                            Toast.makeText(context, "Hooguit $MAX_VERPLAATSEN tegelijk verplaatsen", Toast.LENGTH_LONG).show()
                        } else if (!actieBezig && wachtendVerplaatsen == null && wachtendVerplaatsPrullenbak == null) {
                            teVerplaatsen = keuze.ids.toLongArray()
                            navController.navigate(ROUTE_NAAR_MAP) { launchSingleTop = true }
                        }
                    },
                    onDelen = {
                        if (!magDelen(keuze.aantal)) {
                            Toast.makeText(context, "Hooguit $MAX_DELEN tegelijk delen", Toast.LENGTH_LONG).show()
                        } else if (!actieBezig) {
                            actieBezig = true
                            scope.launch {
                                try {
                                    val items = laadGekozen(dao, keuze.ids)
                                    if (items.isEmpty()) {
                                        keuze = keuze.stop()
                                    } else {
                                        val uris = ArrayList(items.map { it.uri })
                                        val deelIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                                            type = deelMime(items.map { it.mime })
                                            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            clipData = ClipData.newRawUri(null, uris.first()).apply {
                                                for (i in 1 until uris.size) addItem(ClipData.Item(uris[i]))
                                            }
                                        }
                                        try {
                                            context.startActivity(Intent.createChooser(deelIntent, null))
                                        } catch (_: ActivityNotFoundException) {
                                        }
                                    }
                                } finally {
                                    actieBezig = false
                                }
                            }
                        }
                    },
                    onVerwijder = {
                        if (!actieBezig && gevraagd.isEmpty()) {
                            actieBezig = true
                            scope.launch {
                                try {
                                    val items = laadGekozen(dao, keuze.ids)
                                    if (items.isEmpty()) {
                                        keuze = keuze.stop()
                                    } else if (magDirect(context)) {
                                        wachtrij.legWeg(items, gedaan = false)
                                        keuze = keuze.stop()
                                    } else {
                                        val deel = items.take(MEESTE_TEGELIJK)
                                        gevraagd = deel
                                        verwijderVraag.launch(prullenbakVraag(context, deel, erin = true))
                                    }
                                } finally {
                                    actieBezig = false
                                }
                            }
                        }
                    },
                )
            } else if (!isViewer && !isNaarMap) {
                Column {
                    NavigationBar(containerColor = LtcKleuren.vlak0) {
                        Tab.entries.forEach { tab ->
                            val geselecteerd = actieveTab == tab
                            NavigationBarItem(
                                selected = geselecteerd,
                                onClick = {
                                    // nog eens op dezelfde tab: terug naar het begin, dus ook uit zoeken of een map
                                    if (geselecteerd) {
                                        navController.popBackStack("${tab.route}/start", inclusive = false)
                                        return@NavigationBarItem
                                    }
                                    // Instellingen eerst sluiten, anders wordt hij als deel van de tab bewaard en teruggezet
                                    navController.popBackStack(ROUTE_INSTELLINGEN, inclusive = true)
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    val icoonId = when (tab) {
                                        Tab.ALLES -> if (geselecteerd) R.drawable.ic_tab_alles_vol else R.drawable.ic_tab_alles
                                        Tab.MAPPEN -> if (geselecteerd) R.drawable.ic_tab_mappen_vol else R.drawable.ic_tab_mappen
                                        Tab.STRUCTUUR -> if (geselecteerd) R.drawable.ic_tab_structuur_vol else R.drawable.ic_tab_structuur
                                        Tab.KAART -> if (geselecteerd) R.drawable.ic_tab_kaart_vol else R.drawable.ic_tab_kaart
                                    }
                                    Icon(
                                        painter = painterResource(icoonId),
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                alwaysShowLabel = true,
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = LtcKleuren.accent,
                                    selectedTextColor = LtcKleuren.accent,
                                    indicatorColor = Color.Transparent,
                                    unselectedIconColor = LtcKleuren.neutraal,
                                    unselectedTextColor = LtcKleuren.neutraal,
                                ),
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Tab.ALLES.route,
            modifier = if (isViewer || isNaarMap) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            },
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None },
        ) {
            Tab.entries.forEach { tab ->
                navigation(
                    startDestination = "${tab.route}/start",
                    route = tab.route,
                ) {
                    composable("${tab.route}/start") { entry ->
                        val terugkeer = remember(entry) { Terugkeer(entry.savedStateHandle) }
                        when (tab) {
                            Tab.ALLES -> {
                                val onOpenAlles = remember(navController) {
                                    { id: Long ->
                                        navController.navigate("alles/viewer?bron=${Bron.Alles.routeWaarde()}&id=$id")
                                    }
                                }
                                AllesScherm(
                                    terugkeer = terugkeer,
                                    onOpen = onOpenAlles,
                                    keuze = keuze,
                                    onKies = onKies,
                                    onBeginKeuze = onBeginKeuze,
                                )
                            }
                            Tab.MAPPEN -> {
                                val onOpenMap = remember(navController) {
                                    { doel: String ->
                                        navController.navigate("mappen/map?pad=" + Uri.encode(doel))
                                    }
                                }
                                MappenScherm(onMap = onOpenMap, onPrullenbak = { navController.navigate(ROUTE_PRULLENBAK) })
                            }
                            Tab.STRUCTUUR -> StructuurScherm(
                                pad = Verbergregel.BIBLIOTHEEK,
                                terugkeer = terugkeer,
                                onMap = { doel ->
                                    navController.navigate("structuur/map?pad=" + Uri.encode(doel))
                                },
                                onKruimel = { },
                                onOpen = { pad, id ->
                                    navController.navigate("structuur/viewer?bron=${Bron.Map(pad).routeWaarde()}&id=$id")
                                },
                                keuze = keuze,
                                onKies = onKies,
                                onBeginKeuze = onBeginKeuze,
                            )
                            Tab.KAART -> KaartScherm(
                                doel = kaartDoel,
                                terugkeer = terugkeer,
                                onDoelVerwerkt = { kaartDoel = null },
                                onOpen = { ids, id ->
                                    navController.navigate("kaart/viewer?bron=${Bron.Lijst(ids).routeWaarde()}&id=$id")
                                },
                            )
                        }
                    }
                    if (tab == Tab.MAPPEN) {
                        composable(ROUTE_PRULLENBAK) { PrullenbakScherm() }
                        composable(
                            route = "mappen/map?pad={pad}",
                            arguments = listOf(navArgument("pad") { type = NavType.StringType }),
                        ) { entry ->
                            val huidigPad = entry.arguments?.getString("pad") ?: ""
                            val onOpenInMap = remember(navController) {
                                { pad: String, id: Long ->
                                    navController.navigate("mappen/viewer?bron=${Bron.Map(pad).routeWaarde()}&id=$id")
                                }
                            }
                            MapScherm(
                                pad = huidigPad,
                                terugkeer = remember(entry) { Terugkeer(entry.savedStateHandle) },
                                onOpen = onOpenInMap,
                                keuze = keuze,
                                onKies = onKies,
                                onBeginKeuze = onBeginKeuze,
                            )
                        }
                    }
                    if (tab == Tab.STRUCTUUR) {
                        composable(
                            route = "structuur/map?pad={pad}",
                            arguments = listOf(navArgument("pad") { type = NavType.StringType }),
                        ) { entry ->
                            val huidigPad = entry.arguments?.getString("pad") ?: Verbergregel.BIBLIOTHEEK
                            StructuurScherm(
                                pad = huidigPad,
                                terugkeer = remember(entry) { Terugkeer(entry.savedStateHandle) },
                                onMap = { doel ->
                                    navController.navigate("structuur/map?pad=" + Uri.encode(doel))
                                },
                                onKruimel = { doel ->
                                    if (doel == Verbergregel.BIBLIOTHEEK) {
                                        navController.popBackStack("structuur/start", inclusive = false)
                                    } else {
                                        val stappen = (huidigPad.count { it == '/' } - doel.count { it == '/' }).coerceAtLeast(0)
                                        repeat(stappen) { navController.popBackStack() }
                                    }
                                },
                                onOpen = { pad, id ->
                                    navController.navigate("structuur/viewer?bron=${Bron.Map(pad).routeWaarde()}&id=$id")
                                },
                                keuze = keuze,
                                onKies = onKies,
                                onBeginKeuze = onBeginKeuze,
                            )
                        }
                    }
                    composable(
                        route = "${tab.route}/viewer?bron={bron}&id={id}",
                        arguments = listOf(
                            navArgument("bron") { type = NavType.StringType },
                            navArgument("id") { type = NavType.LongType },
                        ),
                    ) { entry ->
                        val kopie by entry.savedStateHandle.getStateFlow<Long?>(KOPIE, null).collectAsState()
                        val overzicht = remember(entry) {
                            navController.previousBackStackEntry?.let { Terugkeer(it.savedStateHandle) }
                        }
                        ViewerScherm(
                            onBekeken = { id, nummer -> overzicht?.onthoud(id, nummer) },
                            onTerugzetten = zetTerug,
                            kopie = kopie,
                            onKopieGetoond = { entry.savedStateHandle[KOPIE] = null },
                            onTerug = { navController.popBackStack() },
                            onBewerk = { id ->
                                navController.navigate("${tab.route}/bewerken?id=$id") {
                                    launchSingleTop = true
                                }
                            },
                            onVergelijkbaar = { id -> navController.navigate("${tab.route}/zoek?lijkt=$id") },
                            onToonOpKaart = { lat, lon ->
                                kaartDoel = KaartDoel(lat, lon, (kaartDoel?.volgnummer ?: 0) + 1)
                                if (tab == Tab.KAART) {
                                    navController.popBackStack("kaart/start", inclusive = false)
                                } else {
                                    navController.navigate(Tab.KAART.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                    if (navController.currentDestination?.route?.startsWith("kaart/") == true &&
                                        navController.currentDestination?.route != "kaart/start"
                                    ) {
                                        navController.popBackStack("kaart/start", inclusive = false)
                                    }
                                }
                            },
                        )
                    }
                    composable(
                        route = "${tab.route}/zoek?lijkt={lijkt}",
                        arguments = listOf(
                            navArgument("lijkt") {
                                type = NavType.LongType
                                defaultValue = -1L
                            },
                        ),
                    ) { entry ->
                        ZoekScherm(
                            terugkeer = remember(entry) { Terugkeer(entry.savedStateHandle) },
                            onTerug = { navController.popBackStack() },
                            onOpen = { id -> navController.navigate("${tab.route}/viewer?bron=${Bron.Zoek.routeWaarde()}&id=$id") },
                        )
                    }
                    composable(
                        route = "${tab.route}/bewerken?id={id}",
                        arguments = listOf(
                            navArgument("id") { type = NavType.LongType },
                        ),
                    ) {
                        BewerkScherm(
                            onTerug = { navController.popBackStack() },
                            onBewaard = { kopie ->
                                navController.previousBackStackEntry?.savedStateHandle?.set(KOPIE, kopie)
                                navController.popBackStack()
                            },
                        )
                    }
                }
            }
            composable(ROUTE_INSTELLINGEN) {
                InstellingenScherm(onDubbel = { navController.navigate(ROUTE_DUBBEL) { launchSingleTop = true } })
            }
            composable(ROUTE_DUBBEL) {
                DubbelScherm(
                    onBekijk = { ids, id -> navController.navigate("alles/viewer?bron=${Bron.Lijst(ids).routeWaarde()}&id=$id") },
                )
            }
            composable(ROUTE_NAAR_MAP) {
                NaarMapScherm(
                    ids = teVerplaatsen.toList(),
                    onTerug = {
                        teVerplaatsen = LongArray(0)
                        navController.popBackStack()
                    },
                    onKiesMap = { doelMap ->
                        val ids = teVerplaatsen.toSet()
                        teVerplaatsen = LongArray(0)
                        navController.popBackStack()
                        if (ids.isEmpty() || actieBezig || wachtendVerplaatsen != null || wachtendVerplaatsPrullenbak != null) {
                            return@NaarMapScherm
                        }
                        val doelRelatief = naarRelatiefPad(doelMap) ?: return@NaarMapScherm
                        actieBezig = true
                        scope.launch {
                            try {
                                val items = laadGekozen(dao, ids)
                                if (items.isEmpty()) {
                                    actieBezig = false
                                    return@launch
                                }
                                val heeftBuitenBib = items.any { !isInBibliotheek(it.map) && !isInAndroidMedia(it.map) }
                                val vervangingen = if (heeftBuitenBib) {
                                    val bibItems = withContext(Dispatchers.IO) {
                                        dao.itemsInBibliotheek(Verbergregel.BIBLIOTHEEK, "${Verbergregel.BIBLIOTHEEK}/")
                                    }
                                    verplaatser.vindVervangingen(items, bibItems)
                                } else {
                                    emptyMap()
                                }
                                val bestaande = verplaatser.bestaandeNamenInMap(doelRelatief)
                                val plan = maakVerplaatsPlan(items, doelMap, bestaande, vervangingen = vervangingen)
                                if (plan.teVerplaatsen.isEmpty() && plan.koppelingen.isEmpty()) {
                                    meldingOvergeslagen(plan.overgeslagen)?.let { melding ->
                                        Toast.makeText(context, melding, Toast.LENGTH_LONG).show()
                                    }
                                    actieBezig = false
                                } else if (plan.teVerplaatsen.isEmpty()) {
                                    rondVerplaatsenAf(
                                        resultaat = VerplaatsResultaat(verplaatst = emptyList(), mislukt = 0),
                                        doelMap = doelMap,
                                        overgeslagen = plan.overgeslagen,
                                        koppelingen = plan.koppelingen,
                                        directGekozenIds = ids,
                                    )
                                } else {
                                    wachtendVerplaatsen = WachtendVerplaatsen.Verplaats(
                                        items = plan.teVerplaatsen,
                                        doelMap = doelMap,
                                        overgeslagen = plan.overgeslagen,
                                        koppelingen = plan.koppelingen,
                                        directGekozenIds = ids,
                                    )
                                    try {
                                        verplaatsLauncher.launch(verplaatser.schrijfVraag(plan.teVerplaatsen))
                                    } catch (fout: Exception) {
                                        wachtendVerplaatsen = null
                                        actieBezig = false
                                        Toast.makeText(context, "Verplaatsen lukte niet", Toast.LENGTH_LONG).show()
                                    }
                                }
                            } catch (fout: Exception) {
                                wachtendVerplaatsen = null
                                wachtendVerplaatsPrullenbak = null
                                actieBezig = false
                                Toast.makeText(context, "Verplaatsen lukte niet", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                )
            }
        }
        // na de NavHost, anders gaat de terugknop eerst de map uit in plaats van alleen het kiezen te stoppen
        BackHandler(enabled = keuze.actief) { keuze = keuze.stop() }
    }
}

/** Grote titel links, zoeken en instellingen rechts; met een terugknop in een map en in Instellingen. */
@Composable
private fun SchermKop(
    titel: String,
    onTerug: (() -> Unit)?,
    onZoek: (() -> Unit)?,
    onInstellingen: (() -> Unit)?,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(72.dp)
            .padding(start = if (onTerug == null) 18.dp else 6.dp, end = 8.dp),
    ) {
        if (onTerug != null) {
            IconButton(onClick = onTerug) {
                Icon(
                    painter = painterResource(R.drawable.ic_terug),
                    contentDescription = "Terug",
                    tint = LtcKleuren.tekst,
                )
            }
        }
        Text(
            text = titel,
            style = if (onTerug == null) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall,
            color = LtcKleuren.tekst,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onZoek != null) {
            IconButton(onClick = onZoek) {
                Icon(
                    painter = painterResource(R.drawable.ic_zoeken),
                    contentDescription = "Zoeken",
                    tint = LtcKleuren.tekst,
                )
            }
        }
        if (onInstellingen != null) {
            IconButton(onClick = onInstellingen) {
                Icon(
                    painter = painterResource(R.drawable.ic_instellingen),
                    contentDescription = "Instellingen",
                    tint = LtcKleuren.tekst,
                )
            }
        }
    }
}

private suspend fun laadGekozen(dao: IndexDao, ids: Set<Long>): List<MediaItem> =
    withContext(Dispatchers.IO) {
        ids.toList().chunked(500).flatMap { dao.itemsOpIds(it) }
            .sortedWith(compareByDescending<MediaItem> { it.momentUtc }.thenByDescending { it.id })
    }

private data class VerplaatsBalkStaat(
    val items: List<VerplaatstItem>,
    val weggelegd: List<MediaItem> = emptyList(),
    val weggelegdGedaan: Boolean = false,
    val aantal: Int = items.size,
    val mapNaam: String,
)

private sealed interface WachtendVerplaatsen {
    data class Verplaats(
        val items: List<MediaItem>,
        val doelMap: String,
        val overgeslagen: List<Overgeslagen>,
        val koppelingen: List<Koppeling>,
        val directGekozenIds: Set<Long>,
    ) : WachtendVerplaatsen

    data class Terugzetten(
        val opdrachten: List<Pair<MediaItem, String>>,
        val overgeslagen: List<Overgeslagen>,
        val weggelegd: List<MediaItem> = emptyList(),
        val weggelegdGedaan: Boolean = false,
    ) : WachtendVerplaatsen
}

private sealed interface WachtendVerplaatsPrullenbak {
    data class Erin(
        val verplaatst: List<VerplaatstItem>,
        val wegTeLeggen: List<MediaItem>,
        val aantalMetX: Int,
        val mapNaam: String,
        val overgeslagen: List<Overgeslagen>,
        val mislukt: Int,
    ) : WachtendVerplaatsPrullenbak

    data class Eruit(
        val weggelegd: List<MediaItem>,
    ) : WachtendVerplaatsPrullenbak
}
