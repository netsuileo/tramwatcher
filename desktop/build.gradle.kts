import org.jetbrains.compose.desktop.application.dsl.TargetFormat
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

        buildTypes.release.proguard {
            // Compose's default ProGuard version cannot read Java 27 bytecode.
            version.set("7.10.0")
            configurationFiles.from(project.file("proguard-rules.pro"))
        }

        nativeDistributions {
            targetFormats(TargetFormat.Deb)
            packageName = "tramwatcher"
            packageVersion = providers.gradleProperty("appVersion").get()
            description = "Public transport departures in Yekaterinburg"
            vendor = "Compact Pocket Apps"
            licenseFile.set(rootProject.file("LICENSE"))
            modules("java.instrument", "java.net.http", "jdk.crypto.ec", "jdk.unsupported")

            linux {
                shortcut = true
                iconFile.set(project.file("src/main/composeResources/drawable/tramwatcher.png"))
            }
        }
    }
}
