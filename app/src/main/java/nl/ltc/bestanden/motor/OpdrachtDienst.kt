package nl.ltc.bestanden.motor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import nl.ltc.bestanden.MainActivity
import nl.ltc.bestanden.R
import nl.ltc.bestanden.ltc

/** Houdt de app wakker zolang een grote opdracht loopt. Het werk zelf doet de [Motor]. */
class OpdrachtDienst : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var wakker: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) {
            ltc.motor.stop()
            return START_NOT_STICKY
        }
        ServiceCompat.startForeground(this, NUMMER, melding(ltc.motor.bezig.value), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        if (wakker != null) return START_NOT_STICKY
        wakker = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ltc:opdracht").apply { acquire(TimeUnit.HOURS.toMillis(6)) }
        scope.launch {
            ltc.motor.bezig.collect { bezig ->
                if (bezig == null) klaar() else getSystemService(NotificationManager::class.java).notify(NUMMER, melding(bezig))
            }
        }
        return START_NOT_STICKY
    }

    /** Android geeft dit soort werk 6 uur per dag. Dan netjes stoppen: het bestand waar hij mee bezig is wordt opgeruimd. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        ltc.motor.stop()
        klaar()
    }

    override fun onDestroy() {
        scope.cancel()
        wakker?.let { if (it.isHeld) it.release() }
    }

    private fun klaar() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun melding(bezig: Bezig?): Notification {
        val openen = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stoppen = PendingIntent.getService(this, 1, Intent(this, OpdrachtDienst::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, KANAAL)
            .setSmallIcon(R.drawable.ic_kopie)
            .setContentTitle(bezig?.titel ?: "Bezig")
            .setContentText(bezig?.bestand)
            .setProgress(100, ((bezig?.deel ?: 0f) * 100).toInt(), bezig == null || bezig.totaal == 0L)
            .setContentIntent(openen)
            .addAction(0, "Stoppen", stoppen)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    companion object {
        private const val KANAAL = "opdracht"
        private const val NUMMER = 1
        private const val STOP = "stop"

        fun start(context: Context) {
            context.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(KANAAL, "Kopiëren en verplaatsen", NotificationManager.IMPORTANCE_LOW))
            // staat de app net op de achtergrond, dan mag dit niet; de opdracht gaat dan gewoon door zonder dienst
            try {
                ContextCompat.startForegroundService(context, Intent(context, OpdrachtDienst::class.java))
            } catch (fout: IllegalStateException) {
                Log.w("LTC", "geen dienst", fout)
            }
        }
    }
}
