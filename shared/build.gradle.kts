import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

kotlin {
    jvmToolchain(27)

    android {
        namespace = "org.compactpocketapps.tramwatcher.shared"
        buildToolsVersion = "36.0.0"
        compileSdk {
            version = release(36)
        }
        minSdk = 24
        compilerOptions.jvmTarget.set(JvmTarget.JVM_27)
    }

    jvm {
        compilerOptions.jvmTarget.set(JvmTarget.JVM_27)
    }

    sourceSets {
        commonMain.dependencies {
            api(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(libs.compose.material.icons.core)
            implementation(libs.compose.navigation.event)
        }
    }
}
