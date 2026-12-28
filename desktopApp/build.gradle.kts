import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

kotlin {
    jvmToolchain(27)
    compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    implementation(compose.components.resources)
}

compose.resources {
    packageOfResClass = "app.tramwatcher.desktop.resources"
}

compose.desktop {
    application {
        mainClass = "app.tramwatcher.MainKt"

        nativeDistributions {
            linux {
                iconFile.set(project.file("src/main/composeResources/drawable/tramwatcher.png"))
            }
        }
    }
}
