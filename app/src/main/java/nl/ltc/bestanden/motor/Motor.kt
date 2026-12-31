package nl.ltc.bestanden.motor

import android.content.Context
import android.media.MediaScannerConnection
import android.os.SystemClock
import java.io.File
import java.io.IOException
import java.util.concurrent.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.ltc.bestanden.kern.BestaatAlFout
import nl.ltc.bestanden.kern.Conflict
import nl.ltc.bestanden.kern.DubbelKeuze
import nl.ltc.bestanden.kern.Herstel
import nl.ltc.bestanden.kern.HerstelVerslag
import nl.ltc.bestanden.kern.Keuze
import nl.ltc.bestanden.kern.Klein
import nl.ltc.bestanden.kern.Logboek
import nl.ltc.bestanden.kern.NaamRegels
import nl.ltc.bestanden.kern.Opdracht
import nl.ltc.bestanden.kern.Opslagen
import nl.ltc.bestanden.kern.Plan
import nl.ltc.bestanden.kern.PlanMaker
import nl.ltc.bestanden.kern.PlanUitkomst
import nl.ltc.bestanden.kern.PrulItem
import nl.ltc.bestanden.kern.Prullenbak
import nl.ltc.bestanden.kern.Reden
import nl.ltc.bestanden.kern.Soort
import nl.ltc.bestanden.kern.Uitvoerder
import nl.ltc.bestanden.kern.Verkenning
import nl.ltc.bestanden.kern.Zip
import nl.ltc.bestanden.kern.ZipRegel

/** Wat er nu loopt. [totaal] is 0 als dat onbekend is of als het in één stap gaat. */
data class Bezig(val titel: String, val bestand: String = "", val bytes: Long = 0, val totaal: Long = 0) {
    val deel: Float get() = if (totaal > 0) (bytes.toFloat() / totaal).coerceIn(0f, 1f) else 0f
}

/** De regel onderin als er iets klaar is. */
data class Bericht(
    val tekst: String,
    val prullenbak: List<PrulItem> = emptyList(),
    val problemen: List<Pair<String, String>> = emptyList(),
    val nummer: Long = SystemClock.elapsedRealtimeNanos(),
)

/**
 * Alles wat bestanden verandert gaat hierlangs, één ding tegelijk. De schermen kijken alleen naar [bezig], [bericht] en [gewijzigd].
 */
class Motor(private val context: Context, private val opslagen: Opslagen) {
    // één tegelijk, in volgorde; loopt door als het scherm weg is
    private val werk = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val logboek = Logboek(File(context.filesDir, "logboek"))
    private val bak = Prullenbak(opslagen)
    private val planMaker = PlanMaker(opslagen)
    private val uitvoerder = Uitvoerder(logboek, bak, opslagen)
    private val herstel = Herstel(logboek, bak, opslagen)
    private val klein = Klein(opslagen)
    private val zip = Zip(logboek, opslagen)

    @Volatile private var stop = false
    private val _bezig = MutableStateFlow<Bezig?>(null)
    val bezig: StateFlow<Bezig?> = _bezig.asStateFlow()
    private val _bericht = MutableStateFlow<Bericht?>(null)
    val bericht: StateFlow<Bericht?> = _bericht.asStateFlow()
    private val _herstel = MutableStateFlow<List<HerstelVerslag>>(emptyList())

    /** Afgebroken opdrachten waar de gebruiker nog iets over moet zeggen. */
    val teHerstellen: StateFlow<List<HerstelVerslag>> = _herstel.asStateFlow()
    private val _gewijzigd = MutableSharedFlow<Set<String>>(extraBufferCapacity = 64)

    /** Mappen waarvan de inhoud veranderd is. */
    val gewijzigd: SharedFlow<Set<String>> = _gewijzigd.asSharedFlow()

    fun stop() {
        stop = true
    }

    fun berichtWeg(nummer: Long? = null) = _bericht.update { if (nummer == null || it?.nummer == nummer) null else it }

    /** Bij het openen van de app, vóór er iets anders kan beginnen. */
    fun begin() = werk.launch {
        val verslagen = herstel.voerUit()
        meld(verslagen.filter { !it.wacht }.flatMap { it.geraakt })
        _herstel.value = verslagen.filter { it.dubbel.isNotEmpty() || it.gered.isNotEmpty() }
    }

    fun rondHerstelAf(keuze: DubbelKeuze) = werk.launch {
        val open = _herstel.value
        for (verslag in open) herstel.rondAf(verslag.opdracht.id, keuze)
        _herstel.value = emptyList()
        meld(open.flatMap { v -> v.dubbel.flatMap { listOf(it.first, it.second) } })
    }

    suspend fun verken(opdracht: Opdracht): Verkenning = withContext(Dispatchers.IO) { planMaker.verken(opdracht) { !isActive } }

    /** [kant]: het plan, als dat er al ligt. */
    fun start(opdracht: Opdracht, keuzes: Map<Conflict, Keuze>, kant: Plan? = null) = werk.launch {
        stop = false
        val doel = File(opdracht.doelMap).name
        val verplaats = opdracht.soort == Soort.VERPLAATS
        _bezig.value = Bezig("${if (verplaats) "Verplaatsen" else "Kopiëren"} naar $doel")
        try {
            val plan = kant ?: when (val uitkomst = planMaker.maak(opdracht, keuzes)) {
                is PlanUitkomst.Geweigerd -> return@launch zeg(uitkomst.uitleg)
                is PlanUitkomst.Goed -> uitkomst.plan
            }
            if (plan.bytesNodig > KORT) OpdrachtDienst.start(context)
            val teller = Teller(plan.bytesNodig)
            val verslag = uitvoerder.voerUit(plan, teller::tel, { teller.bestand = it.name }, { stop })
            meld(verslag.geraakt)
            val wat = if (verplaats) "verplaatst" else "gekopieerd"
            zeg(
                verslag.gestopt?.let { "$it ${verslag.gelukt} $wat" }
                    ?: "${aantal(verslag.gelukt)} $wat naar $doel" + if (verslag.overgeslagen.isEmpty()) "" else ", ${verslag.overgeslagen.size} overgeslagen",
                problemen = verslag.mislukt.map { (bestand, uitleg) -> bestand.name to uitleg },
            )
        } catch (fout: IOException) {
            zeg("Niet gelukt: ${fout.message}")
        } finally {
            _bezig.value = null
        }
    }

    /** Naar de prullenbak. Wat al in beeld staat om terug te zetten, blijft erbij. */
    fun verwijder(paden: List<String>) = werk.launch {
        val weg = ArrayList<PrulItem>()
        val problemen = ArrayList<Pair<String, String>>()
        if (paden.size > 30) _bezig.value = Bezig("Verwijderen")
        for (pad in paden) {
            try {
                weg += bak.weg(File(pad), Reden.VERWIJDERD)
            } catch (fout: IOException) {
                problemen += File(pad).name to (fout.message ?: "Onbekende fout")
            }
        }
        _bezig.value = null
        meld(paden.map(::File))
        val eerder = _bericht.value?.prullenbak.orEmpty()
        val samen = eerder + weg
        zeg(if (samen.size == 1) "${samen.single().naam} verwijderd" else "${samen.size} verwijderd", samen, problemen)
    }

    fun zetTerug(items: List<PrulItem>) = werk.launch {
        val terug = ArrayList<File>()
        val problemen = ArrayList<Pair<String, String>>()
        for (item in items) {
            try {
                terug += zetTerugOfErnaast(item)
            } catch (fout: IOException) {
                problemen += item.naam to (fout.message ?: "Onbekende fout")
            }
        }
        meld(terug)
        zeg("${aantal(terug.size)} teruggezet", problemen = problemen)
    }

    /** Staat er intussen iets anders op de oude plek, dan komt het ernaast met een nummer. */
    private fun zetTerugOfErnaast(item: PrulItem): File = try {
        bak.zetTerug(item)
    } catch (fout: BestaatAlFout) {
        val map = fout.doel.parentFile!!
        val bezet = map.list().orEmpty().mapTo(HashSet()) { NaamRegels.sleutel(it) }
        bak.zetTerug(item, File(map, NaamRegels.genummerd(fout.doel.name, item.inhoud.isDirectory) { it in bezet }))
    }

    fun wisDefinitief(items: List<PrulItem>) = werk.launch {
        _bezig.value = Bezig("Definitief wissen")
        val problemen = ArrayList<Pair<String, String>>()
        for (item in items) {
            try {
                bak.wisDefinitief(item)
            } catch (fout: IOException) {
                problemen += item.naam to (fout.message ?: "Onbekende fout")
            }
        }
        _bezig.value = null
        _gewijzigd.emit(emptySet())
        zeg("${aantal(items.size - problemen.size)} definitief gewist", problemen = problemen)
    }

    suspend fun prullenbak(): List<PrulItem> = withContext(Dispatchers.IO) { opslagen.alle().flatMap { bak.alles(it) }.sortedByDescending { it.meta?.verwijderdOp ?: 0 } }

    suspend fun zipInhoud(pad: String): List<ZipRegel> = withContext(Dispatchers.IO) { zip.inhoud(File(pad)) }

    fun pakUit(pad: String, totaal: Long) = werk.launch {
        stop = false
        _bezig.value = Bezig("Uitpakken", File(pad).name)
        if (totaal > KORT) OpdrachtDienst.start(context)
        try {
            val teller = Teller(totaal).apply { bestand = File(pad).name }
            val map = zip.pakUit(File(pad), bytesKlaar = teller::tel, gestopt = { stop })
            meld(listOf(map))
            zeg("Uitgepakt in ${map.name}")
        } catch (_: CancellationException) {
            zeg("Uitpakken gestopt")
        } catch (fout: IOException) {
            zeg("Niet uitgepakt: ${fout.message}")
        } finally {
            _bezig.value = null
        }
    }

    fun naamFout(map: String, naam: String): String? = klein.naamFout(File(map), naam)

    /** @return uitleg als het niet lukt */
    suspend fun maakMap(ouder: String, naam: String): String? = kleine { listOf(klein.maakMap(File(ouder), naam)) }

    suspend fun hernoem(pad: String, naam: String): String? = kleine { listOf(File(pad), klein.hernoem(File(pad), naam)) }

    private suspend fun kleine(wat: () -> List<File>): String? = withContext(werk.coroutineContext) {
        try {
            meld(wat())
            null
        } catch (fout: IOException) {
            fout.message ?: "Dat is niet gelukt"
        }
    }

    private fun zeg(tekst: String, prullenbak: List<PrulItem> = emptyList(), problemen: List<Pair<String, String>> = emptyList()) {
        _bericht.value = Bericht(tekst, prullenbak, problemen)
    }

    /** Werkt de lijsten in de app bij, en de fotolijst van Android zodat LTC Galerij en andere apps het zien. */
    private suspend fun meld(geraakt: Collection<File>) {
        if (geraakt.isEmpty()) return
        _gewijzigd.emit(geraakt.flatMapTo(HashSet()) { listOfNotNull(it.path, it.parent) })
        // van een map in de lijst neemt de scan alles mee wat erin zit
        val paden = geraakt.mapTo(HashSet()) { it.path }
        val teScannen = paden.filter { pad -> generateSequence(File(pad).parentFile) { it.parentFile }.none { it.path in paden } }
        MediaScannerConnection.scanFile(context, teScannen.toTypedArray(), null, null)
    }

    private fun aantal(n: Int) = if (n == 1) "1 item" else "$n items"

    /** Geeft de voortgang hooguit een paar keer per seconde door, anders kost het tekenen meer dan het kopiëren. */
    private inner class Teller(private val totaal: Long) {
        @Volatile var bestand = ""
        private var bytes = 0L
        private var laatst = 0L

        fun tel(erbij: Long) {
            bytes += erbij
            val nu = SystemClock.elapsedRealtime()
            if (nu - laatst < 250) return
            laatst = nu
            _bezig.update { it?.copy(bestand = bestand, bytes = bytes, totaal = totaal) }
        }
    }

    private companion object {
        /** Tot hier is het klaar voordat je naar een andere app bent. */
        const val KORT = 20L shl 20
    }
}
