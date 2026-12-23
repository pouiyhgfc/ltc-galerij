package nl.ltc.galerij.zoek

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context

private const val TAAK_NUMMER = 1

/** Maakt het bekijken van foto's af als de telefoon aan de lader ligt en de app dicht is. */
class ZoekTaak : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        ZoekIndexeerder.van(this).start { jobFinished(params, false) }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        ZoekIndexeerder.van(this).stop()
        return true // later verder
    }

    companion object {
        fun plan(context: Context) {
            val taak = JobInfo.Builder(TAAK_NUMMER, ComponentName(context, ZoekTaak::class.java))
                .setRequiresCharging(true)
                .build()
            context.getSystemService(JobScheduler::class.java).schedule(taak)
        }

        fun annuleer(context: Context) = context.getSystemService(JobScheduler::class.java).cancel(TAAK_NUMMER)
    }
}
