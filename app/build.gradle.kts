plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val bouwNummer = (System.getenv("LTC_BUILD_NUMBER") ?: "1").toInt()
val sleutelBestand: String? = System.getenv("LTC_STORE_FILE")

android {
    namespace = "nl.ltc.bestanden"
    compileSdk = 37

    defaultConfig {
        applicationId = "nl.ltc.bestanden"
        minSdk = 33
        targetSdk = 36
        versionCode = bouwNummer
        versionName = "0.1.$bouwNummer"
    }

    signingConfigs {
        // Alleen voor proefversies, geen geheim: zo kan elke proefversie over de vorige heen
        create("proef") {
            storeFile = file("proef.p12")
            storePassword = "ltc-proef"
            keyAlias = "proef"
            keyPassword = "ltc-proef"
        }
        if (sleutelBestand != null) {
            create("release") {
                storeFile = file(sleutelBestand)
                storePassword = System.getenv("LTC_STORE_PASSWORD")
                keyAlias = System.getenv("LTC_KEY_ALIAS")
                keyPassword = System.getenv("LTC_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (sleutelBestand != null) {
                signingConfig = signingConfigs.getByName("release")
            } else {
                signingConfig = signingConfigs.getByName("proef")
                applicationIdSuffix = ".proef"
                versionNameSuffix = " proef"
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

composeCompiler {
    // de gegevens uit de kern veranderen nooit van binnen: zo tekent Compose alleen rijen opnieuw die echt anders zijn
    stabilityConfigurationFiles.add(rootProject.layout.projectDirectory.file("app/stabiel.conf"))
}

dependencies {
    implementation(project(":kern"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.coil.compose)
    implementation(libs.kotlinx.coroutines.android)
}
