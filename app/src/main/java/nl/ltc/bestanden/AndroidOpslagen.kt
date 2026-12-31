package nl.ltc.bestanden

import android.content.Context
import android.os.Environment
import android.os.storage.StorageManager
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import nl.ltc.bestanden.kern.Opslag
import nl.ltc.bestanden.kern.Opslagen

/** Het geheugen van de telefoon en alles wat eraan hangt. */
class AndroidOpslagen(context: Context) : Opslagen {
    private val beheer = context.getSystemService(StorageManager::class.java)
    private val _lijst = MutableStateFlow(lees())
    val lijst: StateFlow<List<Opslag>> = _lijst.asStateFlow()

    override fun alle(): List<Opslag> = _lijst.value

    /** Android meldt een USB-stick niet altijd, daarom vraagt de app dit zelf af en toe. */
    fun ververs() {
        _lijst.value = lees()
    }

    private fun lees(): List<Opslag> = beheer.storageVolumes.mapNotNull { volume ->
        val wortel = volume.directory ?: return@mapNotNull null
        if (volume.isPrimary) return@mapNotNull Opslag("telefoon", "Telefoon", wortel)
        if (volume.state != Environment.MEDIA_MOUNTED) return@mapNotNull null
        val naam = volume.mediaStoreVolumeName ?: wortel.name
        Opslag(
            id = naam,
            naam = beheerNaam(volume.uuid, wortel),
            wortel = wortel,
            isFat = true, // exFAT en FAT32 weigeren dezelfde tekens
            verwijderbaar = true,
        )
    }.sortedBy { it.verwijderbaar }

    private fun beheerNaam(uuid: String?, wortel: File) = if (uuid == null) wortel.name else "USB-stick $uuid"
}

/** De fotomap die de LTC-app op de laptop bijhoudt. */
val FOTOBIBLIOTHEEK: String = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Fotobibliotheek").path
