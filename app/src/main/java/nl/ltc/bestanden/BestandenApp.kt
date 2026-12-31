package nl.ltc.bestanden

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import nl.ltc.bestanden.motor.Motor

class BestandenApp : Application(), SingletonImageLoader.Factory {
    val opslagen by lazy { AndroidOpslagen(this) }
    val motor by lazy { Motor(this, opslagen) }

    override fun newImageLoader(context: Context): ImageLoader = maakImageLoader(context)
}

val Context.ltc: BestandenApp get() = applicationContext as BestandenApp
