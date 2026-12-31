plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }

dependencies {
    api(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
}

// proef: tests met een tweede opslag, een volle opslag en een echt afgeschoten proces
tasks.test { filter { excludeTestsMatching("nl.ltc.bestanden.kern.proef.*") } }
tasks.register<Test>("proefTest") {
    group = "verification"
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    filter { includeTestsMatching("nl.ltc.bestanden.kern.proef.*") }
    outputs.upToDateWhen { false }
    testLogging { showStandardStreams = true }
}

// bestandsnamen met accenten, net als op Android
tasks.withType<Test>().configureEach { environment("LC_ALL", "C.UTF-8"); systemProperty("sun.jnu.encoding", "UTF-8") }
