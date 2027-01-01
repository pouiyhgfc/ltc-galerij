package nl.ltc.galerij.ui.viewer

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState
import nl.ltc.galerij.R
import nl.ltc.galerij.bewerk.isBewerkbaarMime
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.index.effectiefMomentUtc
import nl.ltc.galerij.index.opnameZone
import nl.ltc.galerij.index.uri
import nl.ltc.galerij.miniatuur.Miniatuur
import nl.ltc.galerij.prullenbak.Wachtrij
import nl.ltc.galerij.prullenbak.magDirect
import nl.ltc.galerij.prullenbak.mediaBeherenScherm
import nl.ltc.galerij.prullenbak.prullenbakVraag
import nl.ltc.galerij.regels.Voorkeuren
import nl.ltc.galerij.ui.alles.dagTekst
import nl.ltc.galerij.ui.alles.klokTekst
import nl.ltc.galerij.ui.theme.LtcKleuren
import java.time.LocalDate
import androidx.media3.common.MediaItem as ExoMediaItem

@OptIn(UnstableApi::class)
@Composable
fun ViewerScherm(
    kopie: Long?,
    onKopieGetoond: () -> Unit,
    onTerug: () -> Unit,
    onBewerk: (Long) -> Unit,
    onVergelijkbaar: (Long) -> Unit,
    onToonOpKaart: ((lat: Double, lon: Double) -> Unit)? = null,
    onBekeken: (id: Long, nummer: Int) -> Unit = { _, _ -> },
    onTerugzetten: () -> Unit = {},
) {
    val viewModel: ViewerViewModel = viewModel()
    val ids by viewModel.ids.collectAsState()
    val lijst = ids

    if (lijst.isNullOrEmpty()) {
        // de laatste foto verwijderd: dan is hier niets meer te zien
        if (lijst != null) LaunchedEffect(Unit) { onTerug() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LtcKleuren.vlak0),
        )
        return
    }

    val startIndex = remember(lijst) {
        lijst.indexOf(viewModel.startId).coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = startIndex, pageCount = { lijst.size })
    val context = LocalContext.current
    val player = remember(context) { maakSpeler(context) }

    /** de video die in de speler zit; het eerste beeld staat dan al klaar */
    var gestarteVideoId by remember { mutableStateOf<Long?>(null) }
    var videoFout by remember { mutableStateOf<String?>(null) }
    // waar elke video gebleven was, ook na terugvegen of het draaien van de telefoon
    val posities = rememberSaveable { HashMap<Long, Long>() }
    var verderMet by rememberSaveable { mutableStateOf<Long?>(null) }
    var speeltAf by remember { mutableStateOf(false) }
    var sleeptOpVideoBalk by remember { mutableStateOf(false) }
    var toonInfo by remember { mutableStateOf(false) }
    var balkenZichtbaar by rememberSaveable { mutableStateOf(true) }

    val scope = rememberCoroutineScope()
    val wachtrij = remember(context) { Wachtrij.van(context) }
    val balk by wachtrij.balk.collectAsState()
    LaunchedEffect(viewModel) {
        viewModel.naarPlek.collect { plek ->
            // eerst moet de lijst met de teruggezette foto getekend zijn
            withFrameNanos { }
            pagerState.scrollToPage(plek)
        }
    }
    // hoe je ook teruggaat, het overzicht weet waar je gebleven was
    LaunchedEffect(pagerState.currentPage, lijst) {
        lijst.getOrNull(pagerState.currentPage)?.let { onBekeken(it, pagerState.currentPage) }
    }
    val omlaag = rememberOmlaagSluiten()
    val ingezoomd = remember { HashSet<Long>() }
    val verwijder = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { antwoord ->
        viewModel.vraagKlaar(antwoord.resultCode == Activity.RESULT_OK)?.let { item ->
            viewModel.haalWeg(item)
            wachtrij.legWeg(listOf(item), gedaan = true)
        }
    }
    val gooiWeg: (MediaItem) -> Unit = { item ->
        player.pause()
        if (magDirect(context)) {
            viewModel.haalWeg(item)
            wachtrij.legWeg(listOf(item), gedaan = false)
        } else if (viewModel.begintVraag(item)) {
            verwijder.launch(prullenbakVraag(context, listOf(item), erin = true))
        }
    }
    // de foto waarvoor de uitleg over 'Media beheren' openstaat
    var uitlegVoor by rememberSaveable { mutableStateOf<Long?>(null) }
    val mediaBeheren = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val id = uitlegVoor
        uitlegVoor = null
        // hij had al op Verwijderen getikt; met het recht aan gaat dat nu door
        if (id != null && magDirect(context)) scope.launch { viewModel.laadItem(id)?.let(gooiWeg) }
    }
    var toonUitleg by rememberSaveable { mutableStateOf(false) }
    // terug uit de editor: het resultaat laten zien, het origineel staat er direct naast
    LaunchedEffect(kopie) {
        if (kopie != null) {
            viewModel.toonKopie(kopie, lijst.getOrNull(pagerState.currentPage))?.let { plek ->
                withFrameNanos { }
                pagerState.scrollToPage(plek)
            }
            onKopieGetoond()
        }
    }

    val origineleViewConfig = LocalViewConfiguration.current
    val pagerViewConfig = remember(origineleViewConfig) {
        object : ViewConfiguration by origineleViewConfig {
            override val touchSlop: Float get() = origineleViewConfig.touchSlop * 2f
        }
    }
    val flingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        pagerSnapDistance = PagerSnapDistance.atMost(1),
        snapPositionalThreshold = 0.35f,
    )

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                speeltAf = isPlaying
            }

            override fun onPlayerError(error: PlaybackException) {
                videoFout = player.foutTekst()
                balkenZichtbaar = true
            }

            override fun onTracksChanged(tracks: Tracks) {
                videoFout = player.foutTekst()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    player.pause()
                    player.seekTo(0)
                    speeltAf = false
                    balkenZichtbaar = true
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    fun onthoudPositie() {
        gestarteVideoId?.let { posities[it] = player.currentPosition }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        onthoudPositie()
        // telefoon gedraaid: dan speelt de video straks gewoon door
        verderMet = gestarteVideoId.takeIf { player.playWhenReady && context.findActivity()?.isChangingConfigurations == true }
        player.pause()
    }

    SchermAan(speeltAf)

    // tijdens het kijken gaan de balken vanzelf weg
    LaunchedEffect(speeltAf, balkenZichtbaar, sleeptOpVideoBalk) {
        if (speeltAf && balkenZichtbaar && !sleeptOpVideoBalk) {
            delay(BALKEN_WEG_MS)
            balkenZichtbaar = false
        }
    }

    LaunchedEffect(pagerState.currentPage, pagerState.settledPage, lijst) {
        val actieveId = gestarteVideoId
        if (actieveId != null) {
            if (lijst.getOrNull(pagerState.currentPage) != actieveId) {
                player.pause()
            }
            if (lijst.getOrNull(pagerState.settledPage) != actieveId) {
                onthoudPositie()
                balkenZichtbaar = true
                player.pause()
                player.stop()
                player.clearMediaItems()
                gestarteVideoId = null
                speeltAf = false
                sleeptOpVideoBalk = false
                videoFout = null
            }
        }
        // alvast klaarzetten: dan begint hij meteen als je tikt
        val id = lijst.getOrNull(pagerState.settledPage)
        if (id != null && gestarteVideoId != id && pagerState.currentPage == pagerState.settledPage) {
            val video = viewModel.laadItem(id)
            if (video?.isVideo == true) {
                player.setMediaItem(ExoMediaItem.fromUri(video.uri), posities[id] ?: 0L)
                player.playWhenReady = verderMet == id
                verderMet = null
                player.prepare()
                gestarteVideoId = id
            }
        }
    }

    val huidigId = lijst.getOrNull(pagerState.currentPage)
    val huidigItem by produceState<MediaItem?>(initialValue = null, key1 = huidigId) {
        value = if (huidigId != null) viewModel.laadItem(huidigId) else null
    }

    val actueelId by rememberUpdatedState(huidigId)
    val actueleOnTerug by rememberUpdatedState(onTerug)

    // een stilstaande video heeft altijd zijn knoppen in beeld
    val toonBalken = balkenZichtbaar || (huidigItem?.isVideo == true && !speeltAf)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LtcKleuren.vlak0),
    ) {
        CompositionLocalProvider(LocalViewConfiguration provides pagerViewConfig) {
            HorizontalPager(
                state = pagerState,
                key = { lijst[it] },
                flingBehavior = flingBehavior,
                userScrollEnabled = !sleeptOpVideoBalk,
                // de buren alvast laden, zodat vegen meteen de foto toont
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        remember(omlaag) {
                            omlaag.modifier(
                                aan = {
                                    val kijktVideo = speeltAf && gestarteVideoId != null
                                    !kijktVideo && !sleeptOpVideoBalk && actueelId !in ingezoomd
                                },
                                onSluit = { actueleOnTerug() },
                            )
                        },
                    ),
            ) { pagina ->
                CompositionLocalProvider(LocalViewConfiguration provides origineleViewConfig) {
                    val id = lijst[pagina]
                    val item by produceState<MediaItem?>(initialValue = null, key1 = id) {
                        value = viewModel.laadItem(id)
                    }
                    val geladen = item
                    if (geladen == null) {
                        Box(modifier = Modifier.fillMaxSize())
                    } else if (!geladen.isVideo) {
                        FotoPagina(
                            item = geladen,
                            onTik = { balkenZichtbaar = !balkenZichtbaar },
                            onIngezoomd = { ja -> if (ja) ingezoomd += geladen.id else ingezoomd -= geladen.id },
                        )
                    } else {
                        val isActieveVideo = pagina == pagerState.settledPage && gestarteVideoId == geladen.id
                        VideoPagina(
                            item = geladen,
                            player = player,
                            isActieveVideo = isActieveVideo,
                            speeltAf = isActieveVideo && speeltAf,
                            balkZichtbaar = toonBalken,
                            fout = videoFout.takeIf { isActieveVideo },
                            onSlepenVeranderd = { sleeptOpVideoBalk = it },
                            onAfspelenPauze = {
                                if (isActieveVideo) {
                                    if (player.isPlaying) {
                                        player.pause()
                                        balkenZichtbaar = true
                                    } else {
                                        // na een fout opnieuw proberen
                                        if (player.playbackState == Player.STATE_IDLE) player.prepare()
                                        videoFout = player.foutTekst()
                                        player.play()
                                    }
                                }
                            },
                            onTikBeeld = { balkenZichtbaar = !balkenZichtbaar },
                        )
                    }
                }
            }
        }

        val item = huidigItem
        // de balken gaan weg zodra je de foto omlaag trekt
        val mee = remember(omlaag) { Modifier.graphicsLayer { alpha = omlaag.balkDoorzicht(100.dp.toPx()) } }
        if (toonBalken) {
            BovenBalk(item = item, onTerug = onTerug, modifier = Modifier.align(Alignment.TopCenter).then(mee))
            if (item != null) {
                ActieBalk(
                    onDelen = {
                        val deelIntent = Intent(Intent.ACTION_SEND).apply {
                            type = item.mime
                            putExtra(Intent.EXTRA_STREAM, item.uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        try {
                            context.startActivity(Intent.createChooser(deelIntent, null))
                        } catch (_: ActivityNotFoundException) {
                        }
                    },
                    onBewerk = if (item.isVideo || isBewerkbaarMime(item.mime)) {
                        { onBewerk(item.id) }
                    } else {
                        null
                    },
                    onVergelijkbaar = { onVergelijkbaar(item.id) },
                    onInfo = { toonInfo = true },
                    onVerwijder = {
                        // tijdens het vegen kan dit nog even de vorige foto zijn
                        if (item.id == huidigId) {
                            if (magDirect(context) || Voorkeuren.van(context).androidVraagt) {
                                gooiWeg(item)
                            } else {
                                uitlegVoor = item.id
                                toonUitleg = true
                            }
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter).then(mee),
                )
            }
        }

        if (balk.items.isNotEmpty()) {
            TerugzetBalk(
                aantal = balk.items.size,
                onTerugzetten = onTerugzetten,
                // boven de knoppen, en bij een video ook boven de tijdbalk
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = ACTIEBALK_HOOGTE + if (item?.isVideo == true) 68.dp else 12.dp),
            )
        }

        if (toonUitleg) {
            VerwijderUitleg(
                onAanzetten = {
                    toonUitleg = false
                    try {
                        mediaBeheren.launch(mediaBeherenScherm(context))
                    } catch (_: ActivityNotFoundException) {
                        // dit toestel kent het scherm niet: dan vraagt Android het zelf
                        Voorkeuren.van(context).androidVraagt = true
                        uitlegVoor = null
                        huidigItem?.let(gooiWeg)
                    }
                },
                onNietNu = {
                    toonUitleg = false
                    uitlegVoor = null
                    Voorkeuren.van(context).androidVraagt = true
                    huidigItem?.let(gooiWeg)
                },
                onSluit = {
                    toonUitleg = false
                    uitlegVoor = null
                },
            )
        }

        val infoItem = huidigItem
        if (toonInfo && infoItem != null) {
            InfoPaneel(
                item = infoItem,
                onSluit = { toonInfo = false },
                onToonOpKaart = onToonOpKaart,
            )
        }
    }
}

/** Terug met de dag, de tijd en de map, en rechts bij een foto de knop om hem te kopiëren. */
@Composable
private fun BovenBalk(item: MediaItem?, onTerug: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .background(LtcKleuren.vlak0.copy(alpha = 0.6f))
            .statusBarsPadding()
            .height(64.dp)
            .padding(horizontal = 6.dp),
    ) {
        IconButton(onClick = onTerug) {
            Icon(
                painter = painterResource(R.drawable.ic_terug),
                contentDescription = "Terug",
                tint = LtcKleuren.tekst,
            )
        }
        if (item != null) {
            val zone = item.opnameZone()
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp),
            ) {
                Text(
                    text = dagTekst(item.effectiefMomentUtc, zone, LocalDate.now().year),
                    style = MaterialTheme.typography.titleMedium,
                    color = LtcKleuren.tekst,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${klokTekst(item.effectiefMomentUtc, zone)}, ${item.map.substringAfterLast('/')}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LtcKleuren.neutraal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!item.isVideo) KopieerKnop(item)
        }
    }
}

private val ACTIEBALK_HOOGTE = 72.dp
private const val BALKEN_WEG_MS = 2_500L

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Knoppen onderin, bij de duim. [onBewerk] is null als bewerken niet kan. */
@Composable
private fun ActieBalk(
    onDelen: () -> Unit,
    onBewerk: (() -> Unit)?,
    onVergelijkbaar: () -> Unit,
    onInfo: () -> Unit,
    onVerwijder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(LtcKleuren.vlak0.copy(alpha = 0.6f))
            .navigationBarsPadding()
            .height(ACTIEBALK_HOOGTE)
            .padding(horizontal = 8.dp),
    ) {
        ActieKnop("Delen", R.drawable.ic_delen, onDelen)
        if (onBewerk != null) ActieKnop("Bewerken", R.drawable.ic_bewerken, onBewerk)
        ActieKnop("Vergelijkbaar", R.drawable.ic_vergelijkbaar, onVergelijkbaar)
        ActieKnop("Info", R.drawable.ic_info, onInfo)
        ActieKnop("Verwijderen", R.drawable.ic_verwijderen, onVerwijder)
    }
}

@Composable
private fun RowScope.ActieKnop(label: String, @DrawableRes icoon: Int, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
        modifier = Modifier
            // vijf knoppen passen alleen als een lang woord meer ruimte krijgt dan een kort
            .weight(label.length.coerceAtLeast(7).toFloat())
            .fillMaxHeight()
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Icon(
            painter = painterResource(icoon),
            contentDescription = null,
            tint = LtcKleuren.tekst,
            modifier = Modifier.size(26.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = LtcKleuren.tekst,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FotoPagina(item: MediaItem, onTik: () -> Unit, onIngezoomd: (Boolean) -> Unit) {
    val imageState = rememberZoomableImageState()
    // ingezoomd schuif je de foto zelf; dan sluit een veeg omlaag hem niet
    val isIngezoomd by remember(imageState) { derivedStateOf { (imageState.zoomableState.zoomFraction ?: 0f) > 0.01f } }
    DisposableEffect(isIngezoomd) {
        onIngezoomd(isIngezoomd)
        onDispose { onIngezoomd(false) }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        if (!imageState.isImageDisplayed) {
            AsyncImage(
                model = Miniatuur(item),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
        ZoomableAsyncImage(
            state = imageState,
            model = item.uri,
            contentDescription = item.naam,
            contentScale = ContentScale.Fit,
            onClick = { onTik() },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoPagina(
    item: MediaItem,
    player: ExoPlayer,
    isActieveVideo: Boolean,
    speeltAf: Boolean,
    balkZichtbaar: Boolean,
    fout: String?,
    onSlepenVeranderd: (Boolean) -> Unit,
    onAfspelenPauze: () -> Unit,
    onTikBeeld: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    var slepen by remember(item.id, isActieveVideo) { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                // stil beeld: tikken is afspelen. Tijdens het kijken: de knoppen tonen of verbergen.
                onClick = { if (speeltAf) onTikBeeld() else onAfspelenPauze() },
            ),
    ) {
        val miniatuur: @Composable () -> Unit = {
            AsyncImage(
                model = Miniatuur(item),
                contentDescription = item.naam,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (isActieveVideo) {
            ContentFrame(
                player = player,
                surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
                contentScale = ContentScale.Fit,
                // tot het eerste beeld er is blijft het plaatje staan, dus geen zwarte flits
                shutter = miniatuur,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            miniatuur()
        }

        if (fout != null) {
            Text(
                text = fout,
                style = MaterialTheme.typography.bodyMedium,
                color = LtcKleuren.tekst,
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(LtcKleuren.vlak0.copy(alpha = 0.65f), CircleShape)
                    .padding(horizontal = 16.dp, vertical = 9.dp),
            )
        } else if ((!speeltAf || balkZichtbaar) && !slepen) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(LtcKleuren.vlak0.copy(alpha = 0.65f))
                    .clickable(role = Role.Button, onClick = onAfspelenPauze),
            ) {
                Icon(
                    painter = painterResource(if (speeltAf) R.drawable.ic_pauze else R.drawable.ic_afspelen),
                    contentDescription = if (speeltAf) "Pauzeren" else "Afspelen",
                    tint = LtcKleuren.tekst,
                    modifier = Modifier.size(40.dp),
                )
            }
        }

        if (isActieveVideo && balkZichtbaar && fout == null) {
            VideoBalk(
                player = player,
                speeltAf = speeltAf,
                reserveDuurMs = item.duurMs,
                onAfspelenPauze = onAfspelenPauze,
                onSlepenVeranderd = {
                    slepen = it
                    onSlepenVeranderd(it)
                },
                // boven de knoppen Delen, Bewerken en Info
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = ACTIEBALK_HOOGTE),
            )
        }
    }
}
