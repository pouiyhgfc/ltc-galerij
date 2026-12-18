package nl.ltc.galerij

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import nl.ltc.galerij.ui.LtcApp
import nl.ltc.galerij.ui.theme.LtcTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LtcTheme {
                LtcApp()
            }
        }
    }
}
