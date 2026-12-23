package nl.ltc.galerij.ui.viewer

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import coil3.compose.AsyncImage
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState
import nl.ltc.galerij.R
import nl.ltc.galerij.bewerk.isBewerkbaarMime
import nl.ltc.galerij.index.MediaItem
import nl.ltc.galerij.index.effectiefMomentUtc
import nl.ltc.galerij.index.opnameZone
import nl.ltc.galerij.index.uri
import nl.ltc.galerij.miniatuur.Miniatuur
import nl.ltc.galerij.ui.alles.dagTekst
import nl.ltc.galerij.ui.alles.klokTekst
import nl.ltc.galerij.ui.theme.LtcKleuren
import java.time.LocalDate
import androidx.media3.common.MediaItem as ExoMediaItem

@OptIn(UnstableApi::class)
@Composable
fun ViewerScherm(
    onTerug: () -> Unit,
    onBewerk: (Long) -> Unit,
    onVergelijkbaar: (Long) -> Unit,
    onToonOpKaart: ((lat: Double, lon: Double) -> Unit)? = null,
) {
    val viewModel: ViewerViewModel = viewModel()
    val ids by viewModel.ids.collectAsState()
    val lijst = ids

    if (lijst.isNullOrEmpty()) {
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
    val player = remember(context) { ExoPlayer.Builder(context).build() }

    var gestarteVideoId by remember { mutableStateOf<Long?>(null) }
    var speeltAf by remember { mutableStateOf(false) }
    var sleeptOpVideoBalk by remember { mutableStateOf(false) }
    var toonInfo by remember { mutableStateOf(false) }
    var balkenZichtbaar by rememberSaveable { mutableStateOf(true) }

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

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    player.pause()
                    player.seekTo(0)
                    speeltAf = false
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        player.pause()
    }

    LaunchedEffect(pagerState.currentPage, pagerState.settledPage) {
        val actieveId = gestarteVideoId
        if (actieveId != null) {
            if (lijst.getOrNull(pagerState.currentPage) != actieveId) {
                player.pause()
            }
            if (lijst.getOrNull(pagerState.settledPage) != actieveId) {
                player.pause()
                player.stop()
                player.clearMediaItems()
                gestarteVideoId = null
                speeltAf = false
                sleeptOpVideoBalk = false
            }
        }
    }

    val huidigId = lijst.getOrNull(pagerState.currentPage)
    val huidigItem by produceState<MediaItem?>(initialValue = null, key1 = huidigId) {
        value = if (huidigId != null) viewModel.laadItem(huidigId) else null
    }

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
                modifier = Modifier.fillMaxSize(),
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
                        FotoPagina(item = geladen, onTik = { balkenZichtbaar = !balkenZichtbaar })
                    } else {
                        val isActieveVideo = pagina == pagerState.settledPage && gestarteVideoId == geladen.id
                        VideoPagina(
                            item = geladen,
                            player = player,
                            isActieveVideo = isActieveVideo,
                            speeltAf = isActieveVideo && speeltAf,
                            onSlepenVeranderd = { sleeptOpVideoBalk = it },
                            onTik = {
                                if (pagina == pagerState.settledPage) {
                                    if (gestarteVideoId != geladen.id) {
                                        player.setMediaItem(ExoMediaItem.fromUri(geladen.uri))
                                        player.prepare()
                                        player.playWhenReady = true
                                        gestarteVideoId = geladen.id
                                    } else if (player.isPlaying) {
                                        player.pause()
                                    } else {
                                        player.play()
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }

        val item = huidigItem
        if (balkenZichtbaar || item?.isVideo == true) {
            BovenBalk(item = item, onTerug = onTerug, modifier = Modifier.align(Alignment.TopCenter))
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
                    onBewerk = if (!item.isVideo && isBewerkbaarMime(item.mime)) {
                        { onBewerk(item.id) }
                    } else {
                        null
                    },
                    onVergelijkbaar = { onVergelijkbaar(item.id) },
                    onInfo = { toonInfo = true },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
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

/** Terug met de dag, de tijd en de map. */
@Composable
private fun BovenBalk(item: MediaItem?, onTerug: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .background(LtcKleuren.vlak0.copy(alpha = 0.6f))
            .statusBarsPadding()
            .height(64.dp)
            .padding(start = 6.dp, end = 16.dp),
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
            Column(modifier = Modifier.padding(start = 6.dp)) {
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
        }
    }
}

private val ACTIEBALK_HOOGTE = 72.dp

/** Knoppen onderin, bij de duim. [onBewerk] is null als bewerken niet kan. */
@Composable
private fun ActieBalk(
    onDelen: () -> Unit,
    onBewerk: (() -> Unit)?,
    onVergelijkbaar: () -> Unit,
    onInfo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(LtcKleuren.vlak0.copy(alpha = 0.6f))
            .navigationBarsPadding()
            .height(ACTIEBALK_HOOGTE)
            .padding(horizontal = 14.dp),
    ) {
        ActieKnop("Delen", R.drawable.ic_delen, onDelen, Modifier.weight(1f))
        if (onBewerk != null) ActieKnop("Bewerken", R.drawable.ic_bewerken, onBewerk, Modifier.weight(1f))
        ActieKnop("Vergelijkbaar", R.drawable.ic_vergelijkbaar, onVergelijkbaar, Modifier.weight(1f))
        ActieKnop("Info", R.drawable.ic_info, onInfo, Modifier.weight(1f))
    }
}

@Composable
private fun ActieKnop(label: String, @DrawableRes icoon: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
        modifier = modifier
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
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = LtcKleuren.tekst)
    }
}

@Composable
private fun FotoPagina(item: MediaItem, onTik: () -> Unit) {
    val imageState = rememberZoomableImageState()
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
    onSlepenVeranderd: (Boolean) -> Unit,
    onTik: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    var slepen by remember(item.id, isActieveVideo) { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onTik,
            ),
    ) {
        if (isActieveVideo) {
            ContentFrame(
                player = player,
                surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            AsyncImage(
                model = Miniatuur(item),
                contentDescription = item.naam,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (!speeltAf && !slepen) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(56.dp)
                    .background(LtcKleuren.vlak0.copy(alpha = 0.65f), CircleShape),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_afspelen),
                    contentDescription = "Afspelen",
                    tint = LtcKleuren.tekst,
                    modifier = Modifier.size(32.dp),
                )
            }
        }

        if (isActieveVideo) {
            VideoBalk(
                player = player,
                speeltAf = speeltAf,
                reserveDuurMs = item.duurMs,
                onAfspelenPauze = onTik,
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
