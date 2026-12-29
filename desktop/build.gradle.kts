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
        // The portal omits its intermediate; allow Java to fetch only the advertised issuer.
        jvmArgs +=
            listOf(
                "-Dcom.sun.security.enableAIAcaIssuers=true",
                "-Dcom.sun.security.allowedAIALocations=http://secure.globalsign.com/cacert/gsgccr46dvtlsca2025.crt",
            )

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
