import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

val releaseStorePassword = providers.environmentVariable("TRAMWATCHER_STORE_PASSWORD").orNull

android {
    namespace = "org.compactpocketapps.tramwatcher"
    buildToolsVersion = "36.0.0"
    compileSdk {
        version = release(36)
    }

    defaultConfig {
        applicationId = "org.compactpocketapps.tramwatcher"
        manifestPlaceholders["appLabel"] = "Tramwatcher"
        minSdk = 24
        targetSdk = 35
        versionCode = 6
        versionName = providers.gradleProperty("appVersion").get()
    }

    // Generates the per-app language config from the app's resources (Android 13+).
    androidResources {
        generateLocaleConfig = true
    }

    val releaseSigning =
        if (!releaseStorePassword.isNullOrBlank()) {
            signingConfigs.create("release") {
                storeFile = rootProject.file(providers.environmentVariable("TRAMWATCHER_KEYSTORE").getOrElse("tramwatcher-release.jks"))
                storePassword = releaseStorePassword
                keyAlias = providers.environmentVariable("TRAMWATCHER_KEY_ALIAS").getOrElse("tramwatcher")
                keyPassword = providers.environmentVariable("TRAMWATCHER_KEY_PASSWORD").orNull ?: releaseStorePassword
            }
        } else {
            null
        }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            manifestPlaceholders["appLabel"] = "DebugTramwatcher"
        }
        release {
            signingConfig = releaseSigning
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    buildFeatures.compose = true

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_27
        targetCompatibility = JavaVersion.VERSION_27
    }
}

kotlin {
    jvmToolchain(27)
    compilerOptions.jvmTarget.set(JvmTarget.JVM_27)
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
}
