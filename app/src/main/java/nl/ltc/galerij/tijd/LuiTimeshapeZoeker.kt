package nl.ltc.galerij.tijd

import android.util.Log
import net.iakovlev.timeshape.TimeZoneEngine
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * Laadt Timeshape pas bij het eerste item met GPS en houdt tijdens één ronde resultaten in geheugen.
 */
class LuiTimeshapeZoeker : TijdzoneZoeker {
    private val initLock = Any()
    private val cache = ConcurrentHashMap<Long, String>()

    @Volatile private var geladen = false
    @Volatile private var engine: TimeZoneEngine? = null

    /** De tijdzones passen niet in het geheugen van deze telefoon. Dan doet hij het deze ronde zonder. */
    @Volatile var teZwaar = false
        private set

    fun laatLos() {
        teZwaar = true
        geladen = true
        engine = null
    }

    override fun zoek(lat: Double, lon: Double): String? {
        val geldig = geldigeCoordinaten(lat, lon) ?: return null
        val sleutel = cacheSleutel(geldig.first, geldig.second)
        cache[sleutel]?.let { cached -> return cached.ifEmpty { null } }

        val actieveEngine = zorgVoorEngine() ?: return null
        val gevonden = try {
            actieveEngine.query(geldig.first, geldig.second).map { it.id }.orElse(null)
        } catch (fout: OutOfMemoryError) {
            Log.w(TAG, "geheugen vol, verder zonder tijdzones", fout)
            laatLos()
            return null
        } catch (fout: Throwable) {
            Log.w(TAG, "tijdzone-lookup mislukt", fout)
            null
        }
        cache[sleutel] = gevonden ?: ""
        return gevonden
    }

    private fun zorgVoorEngine(): TimeZoneEngine? {
        if (geladen) return engine
        synchronized(initLock) {
            if (geladen) return engine
            engine = try {
                TimeZoneEngine.initialize()
            } catch (fout: OutOfMemoryError) {
                Log.w(TAG, "te weinig geheugen voor de tijdzones", fout)
                teZwaar = true
                null
            } catch (fout: Throwable) {
                Log.w(TAG, "Timeshape initialiseren mislukt", fout)
                null
            }
            geladen = true
            return engine
        }
    }

    private fun cacheSleutel(lat: Double, lon: Double): Long {
        val latAfgerond = (lat * 1000.0).roundToInt().toLong()
        val lonAfgerond = (lon * 1000.0).roundToInt().toLong()
        return (latAfgerond shl 32) or (lonAfgerond and 0xFFFF_FFFFL)
    }

    companion object {
        private const val TAG = "LtcTijdzone"
    }
}
