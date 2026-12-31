package nl.ltc.bestanden.ui

import androidx.annotation.DrawableRes
import nl.ltc.bestanden.R

enum class Tab(val label: String, @DrawableRes val icoon: Int, @DrawableRes val icoonVol: Int) {
    MAPPEN("Mappen", R.drawable.ic_map, R.drawable.ic_map_vol),
    FAVORIETEN("Favorieten", R.drawable.ic_ster, R.drawable.ic_ster_vol),
    ZOEKEN("Zoeken", R.drawable.ic_zoeken, R.drawable.ic_zoeken_vol),
    OPSLAG("Opslag", R.drawable.ic_opslag, R.drawable.ic_opslag_vol),
}
