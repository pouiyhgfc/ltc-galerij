package nl.ltc.galerij.zoek

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import nl.ltc.galerij.index.Indexeerder

private const val TAAK_NUMMER = 1

/**
 * Gaat verder met inlezen als de app dicht is. Android geeft hier steeds een stukje tijd voor, en aan de lader
 * vrijwel onbeperkt. Bij een bijna lege accu wacht hij.
 */
class ZoekTaak : JobService() {
    @Volatile private var gestopt = false

    override fun onStartJob(params: JobParameters): Boolean {
        gestopt = false
        // eerst de tijden en plekken: die gaan snel en zie je meteen op de kaart
        Indexeerder.van(this).leesVerder {
            if (!gestopt) ZoekIndexeerder.van(this).start { jobFinished(params, false) }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        gestopt = true
        ZoekIndexeerder.van(this).stop()
        return true // later verder
    }

    companion object {
        fun plan(context: Context) {
            val taak = JobInfo.Builder(TAAK_NUMMER, ComponentName(context, ZoekTaak::class.java))
                .setRequiresBatteryNotLow(true)
                // na een onderbreking snel weer verder, in plaats van steeds langer te wachten
                .setBackoffCriteria(60_000, JobInfo.BACKOFF_POLICY_LINEAR)
                .build()
            context.getSystemService(JobScheduler::class.java).schedule(taak)
        }

        fun annuleer(context: Context) = context.getSystemService(JobScheduler::class.java).cancel(TAAK_NUMMER)
    }
}
