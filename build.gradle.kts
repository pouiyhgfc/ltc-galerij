plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    // KGP op het classpath zetten, zodat de ingebouwde Kotlin van AGP 9 deze versie gebruikt (gelijk aan de Compose-plugin)
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}
