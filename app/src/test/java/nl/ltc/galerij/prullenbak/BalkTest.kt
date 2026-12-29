package nl.ltc.galerij.prullenbak

import nl.ltc.galerij.index.MediaItem
import org.junit.Assert.assertEquals
import org.junit.Test

class BalkTest {
    private fun item(id: Long) = MediaItem(id, "/m", "$id.jpg", "image/jpeg", false, 0L, 1L, 1, 1, null, 1L)

    @Test
    fun allesVanDaarnetSamen() {
        val balk = Balk().met(listOf(item(1)), false).met(listOf(item(2)), false).met(listOf(item(2)), false)
        assertEquals(listOf(1L, 2L), balk.items.map { it.id })
    }

    @Test
    fun wachtendEnGedaanNooitDoorElkaar() {
        val balk = Balk().met(listOf(item(1)), false).met(listOf(item(2)), true)
        assertEquals(Balk(listOf(item(2)), true), balk)
    }
}
