package nl.ltc.galerij.zoek

import java.nio.ByteBuffer

/** zo lang is elke zoekvraag voor het model; korter wordt aangevuld */
const val TEKST_LENGTE = 64

private const val SPATIE = '▁'
private const val EIND = "<eos>"
private const val LEEG = "<pad>"

/**
 * Knipt een zoekvraag in de stukjes die SigLIP 2 kent (byte-pair-codering van Gemma, met alleen de stukjes die
 * in Nederlands, Engels, Arabisch, Chinees en Japans voorkomen).
 * [stukjes]: `stukjes.txt`, regel = nummer. [samen]: `samen.bin`, paren nummers op volgorde van voorrang.
 */
class Woordstukjes(stukjes: Sequence<String>, samen: ByteArray) {
    private val nummer = HashMap<String, Int>(120_000)

    /** paar nummers, oplopend om in te kunnen zoeken */
    private val paren: LongArray
    private val rang: IntArray
    private val wordt: IntArray

    init {
        val teksten = ArrayList<String>(80_000)
        for (regel in stukjes) {
            val stukje = regel.replace("\\n", "\n").replace("\\r", "\r").replace("\\\\", "\\")
            nummer.putIfAbsent(stukje, teksten.size)
            teksten += stukje
        }
        val buffer = ByteBuffer.wrap(samen)
        val ruw = LongArray(samen.size / 8) { sleutel(buffer.getInt(), buffer.getInt()) }
        val volgorde = ruw.indices.sortedBy { ruw[it] }
        paren = LongArray(ruw.size) { ruw[volgorde[it]] }
        rang = IntArray(ruw.size) { volgorde[it] }
        wordt = IntArray(ruw.size) {
            val paar = paren[it]
            nummer.getValue(teksten[(paar ushr 32).toInt()] + teksten[paar.toInt()])
        }
    }

    /** Altijd [TEKST_LENGTE] nummers: de stukjes, het eindteken en aanvulling. */
    fun codeer(tekst: String): LongArray {
        val leeg = nummer.getValue(LEEG).toLong()
        val stukjes = knip(tekst).take(TEKST_LENGTE - 1) + nummer.getValue(EIND)
        return LongArray(TEKST_LENGTE) { stukjes.getOrNull(it)?.toLong() ?: leeg }
    }

    private fun knip(tekst: String): List<Int> {
        val invoer = tekst.lowercase().replace(' ', SPATIE)
        val uit = ArrayList<Int>()
        // een teken dat het model niet kent, gaat als losse bytes; daar valt niets omheen samen te voegen
        val rij = ArrayList<Int>()
        var plek = 0
        while (plek < invoer.length) {
            val lengte = Character.charCount(invoer.codePointAt(plek))
            val teken = invoer.substring(plek, plek + lengte)
            val bekend = nummer[teken]
            if (bekend != null) {
                rij += bekend
            } else {
                uit += samengevoegd(rij)
                rij.clear()
                teken.toByteArray().forEach { uit += nummer.getValue("<0x%02X>".format(it.toInt() and 0xFF)) }
            }
            plek += lengte
        }
        uit += samengevoegd(rij)
        return uit
    }

    private fun samengevoegd(begin: List<Int>): List<Int> {
        val rij = begin.toMutableList()
        while (rij.size > 1) {
            var beste = -1
            var besteRang = Int.MAX_VALUE
            for (i in 0 until rij.lastIndex) {
                val gevonden = paren.binarySearch(sleutel(rij[i], rij[i + 1]))
                if (gevonden >= 0 && rang[gevonden] < besteRang) {
                    besteRang = rang[gevonden]
                    beste = i
                }
            }
            if (beste < 0) break
            rij[beste] = wordt[paren.binarySearch(sleutel(rij[beste], rij[beste + 1]))]
            rij.removeAt(beste + 1)
        }
        return rij
    }

    private fun sleutel(links: Int, rechts: Int): Long = (links.toLong() shl 32) or rechts.toLong()
}
