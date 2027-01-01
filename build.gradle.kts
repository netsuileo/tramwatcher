plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kmp.library) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.spotless)
}

val ktlintCli =
    configurations.register("ktlintCli") {
        isCanBeConsumed = false
        attributes.attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.SHADOWED))
    }

dependencies {
    add(ktlintCli.name, libs.ktlint.cli)
}

fun JavaExec.configureKtlint() {
    classpath = ktlintCli.get()
    mainClass.set("io.github.ktlint.core.Main")
    args("*/src/**/*.kt")
}

tasks.register<JavaExec>("ktlintCheck") {
    group = "verification"
    description = "Checks authored Kotlin sources with ktlint."
    configureKtlint()
}

tasks.register<JavaExec>("ktlintFormat") {
    group = "formatting"
    description = "Formats authored Kotlin sources with ktlint."
    configureKtlint()
    args("--format")
}

spotless {
    kotlinGradle {
        target("**/*.gradle.kts")
        targetExclude("**/build/**", "**/.gradle/**")
        ktlint()
    }
}
