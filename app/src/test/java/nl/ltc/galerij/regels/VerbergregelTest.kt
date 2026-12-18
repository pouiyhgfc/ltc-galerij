package nl.ltc.galerij.regels

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VerbergregelTest {
    private val r = "/storage/emulated/0"

    @Test
    fun verbergtAppMappenBuitenBibliotheek() {
        listOf(
            "$r/Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images",
            "$r/Pictures/WhatsApp Images",
            "$r/Pictures/whatsapp",
            "$r/DCIM/LINE",
            "$r/Pictures/LINE_MOVIE",
            "$r/Android/media/jp.naver.line.android/files",
            "$r/Pictures/Telegram",
            "$r/Pictures/Telegram Images",
            "$r/Android/media/org.telegram.messenger/Telegram/Telegram Video",
            "$r/Pictures/FotobibliotheekBackup/WhatsApp",
        ).forEach { assertTrue("Moet verborgen zijn: $it", Verbergregel.isVerborgen(it)) }
    }

    @Test
    fun houdtBibliotheekEnGewoneMappenZichtbaar() {
        listOf(
            null,
            "",
            "$r/DCIM/Camera",
            "$r/Pictures/Skyline",
            "$r/Pictures/Online",
            "$r/Pictures/Coastline",
            "$r/Pictures/Fotobibliotheek",
            "$r/Pictures/Fotobibliotheek/2026/WhatsApp",
            "$r/Pictures/Fotobibliotheek/2026/Maleisie/Gedeeld via WhatsApp",
            "$r/Pictures/Fotobibliotheek/2026/LINE",
            "$r/Pictures/Fotobibliotheek/2026/Telegram",
            "$r/pictures/fotobibliotheek/2026/WhatsApp",
        ).forEach { assertFalse("Moet zichtbaar blijven: $it", Verbergregel.isVerborgen(it)) }
    }
}
