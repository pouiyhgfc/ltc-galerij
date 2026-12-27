package nl.ltc.galerij.regels

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** De paar keuzes in Instellingen. Eén gedeelde instantie: [van]. */
class Voorkeuren private constructor(context: Context) {
    private val opslag = context.applicationContext.getSharedPreferences("voorkeuren", Context.MODE_PRIVATE)

    private val _appsInAlles = MutableStateFlow(opslag.getBoolean(APPS_IN_ALLES, true))

    /** foto's van WhatsApp, Telegram en LINE ook in Alles tonen */
    val appsInAlles: StateFlow<Boolean> = _appsInAlles

    fun zetAppsInAlles(aan: Boolean) {
        opslag.edit { putBoolean(APPS_IN_ALLES, aan) }
        _appsInAlles.value = aan
    }

    /** 'Media beheren' liever niet aanzetten: dan vraagt Android bij elke foto om bevestiging */
    var androidVraagt: Boolean
        get() = opslag.getBoolean(ANDROID_VRAAGT, false)
        set(aan) = opslag.edit { putBoolean(ANDROID_VRAAGT, aan) }

    companion object {
        private const val APPS_IN_ALLES = "apps_in_alles"
        private const val ANDROID_VRAAGT = "android_vraagt_bij_verwijderen"

        @Volatile private var instantie: Voorkeuren? = null

        fun van(context: Context): Voorkeuren = instantie ?: synchronized(this) {
            instantie ?: Voorkeuren(context).also { instantie = it }
        }
    }
}
