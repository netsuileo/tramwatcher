pluginManagement {
    repositories {
        maven("https://maven-central-eu.storage-download.googleapis.com/maven2/")
        maven("https://cache-redirector.jetbrains.com/dl.google.com/dl/android/maven2/")
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        maven("https://maven-central-eu.storage-download.googleapis.com/maven2/")
        maven("https://cache-redirector.jetbrains.com/dl.google.com/dl/android/maven2/")
    }
}

rootProject.name = "tramwatcher"
include(":shared", ":androidApp", ":desktopApp")
