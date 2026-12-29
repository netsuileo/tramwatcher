import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

kotlin {
    jvmToolchain(27)
    compilerOptions.jvmTarget.set(JvmTarget.JVM_27)
}

java {
    sourceCompatibility = JavaVersion.VERSION_27
    targetCompatibility = JavaVersion.VERSION_27
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    implementation(compose.components.resources)
}

compose.resources {
    packageOfResClass = "org.compactpocketapps.tramwatcher.desktop.resources"
}

compose.desktop {
    application {
        mainClass = "org.compactpocketapps.tramwatcher.MainKt"

        nativeDistributions {
            linux {
                iconFile.set(project.file("src/main/composeResources/drawable/tramwatcher.png"))
            }
        }
    }
}
