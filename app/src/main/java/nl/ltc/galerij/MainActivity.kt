package nl.ltc.galerij

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import coil3.compose.setSingletonImageLoaderFactory
import nl.ltc.galerij.miniatuur.maakImageLoader
import nl.ltc.galerij.ui.LtcApp
import nl.ltc.galerij.ui.theme.LtcTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // altijd lichte klok en batterij: de app is altijd zwart, ook als de telefoon op licht staat
        val donker = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = donker, navigationBarStyle = donker)
        setContent {
            setSingletonImageLoaderFactory { context -> maakImageLoader(context) }
            LtcTheme {
                LtcApp()
                intent.getStringExtra("proef")?.let { VerplaatsProef(it) }
            }
        }
    }
}
