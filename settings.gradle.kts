pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "ltc-bestanden"
include(":kern")
// Zonder Android-SDK kun je de kern nog steeds bouwen en testen
if (System.getenv("ANDROID_HOME") != null) include(":app")
