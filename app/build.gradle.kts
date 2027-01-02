plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val bouwNummer = (System.getenv("LTC_BUILD_NUMBER") ?: "1").toInt()
val sleutelBestand: String? = System.getenv("LTC_STORE_FILE")

android {
    namespace = "nl.ltc.galerij"
    compileSdk = 37 // nodig voor navigation 2.10 / lifecycle 2.11

    defaultConfig {
        applicationId = "nl.ltc.galerij"
        minSdk = 33
        targetSdk = 36
        versionCode = bouwNummer
        versionName = "1.0.$bouwNummer"
        // alleen voor de proef met updates (hulp/update_proef.py)
        providers.gradleProperty("naam").orNull?.let { versionName = it }
        // hier kijkt de app naar updates; bij de proef is dat de computer zelf, zonder https
        val proefbron = providers.gradleProperty("updates").orNull
        manifestPlaceholders += mapOf("updates" to (proefbron ?: "https://github.com/pouiyhgfc/ltc-galerij/releases/"), "zonderSlot" to (proefbron != null).toString())

        ndk {
            // LTC_ABI is alleen voor de schermtest op een emulator
            abiFilters += System.getenv("LTC_ABI") ?: "arm64-v8a"
        }
    }

    signingConfigs {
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
            signingConfig = signingConfigs.getByName(if (sleutelBestand != null) "release" else "debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    androidResources {
        // het zoekmodel wordt rechtstreeks uit de app gelezen
        noCompress += "onnx"
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/LICENSE.md",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt",
                "META-INF/NOTICE.md",
                "META-INF/FastDoubleParser-*",
                "META-INF/ThirdPartyNoticeText.txt",
            )
        }
    }

    lint {
        disable += "InvalidPackage"
    }
}

dependencies {
    implementation(project(":updates"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.paging)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.paging.runtime)
    implementation(libs.androidx.paging.compose)
    implementation(libs.coil.compose)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui.compose)
    implementation(libs.androidx.media3.transformer)
    implementation(libs.androidx.media3.effect)
    implementation(libs.androidx.media3.muxer)
    implementation(libs.androidx.media3.container)
    implementation(libs.telephoto.zoomable.image.coil3)
    implementation(libs.androidx.exifinterface)
    implementation(libs.timeshape) {
        exclude(group = "com.github.luben", module = "zstd-jni")
    }
    implementation(libs.zstd.jni) {
        artifact {
            type = "aar"
        }
    }
    implementation(libs.maplibre.android)
    implementation(libs.android.image.cropper)
    implementation(libs.onnxruntime.android)
    testImplementation(libs.junit)
}
