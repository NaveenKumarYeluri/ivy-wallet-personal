import dev.detekt.gradle.Detekt
import dev.detekt.gradle.extensions.DetektExtension

plugins {
    id("dev.detekt")
}

configure<DetektExtension> {
    source.setFrom(projectDir)
    config.setFrom("$rootDir/config/detekt/config.yml")
    baseline.set(file("$rootDir/config/detekt/baseline.yml"))
}

tasks.register<Detekt>("detektFormat") {
    autoCorrect.set(true)
}

tasks.withType<Detekt> {
    // Disable task caching
    outputs.upToDateWhen { false }

    val filesToCheck: List<String>? = System.getProperty("detekt.filesToCheck")
        ?.split(",")
        ?.filter { it.isNotBlank() }
    setSource(filesToCheck ?: projectDir)

    reports {
        html.required.set(true)
        sarif.required.set(false)
        markdown.required.set(false)
        checkstyle.required.set(false)
    }

    include("**/*.kt", "**/*.kts")
    exclude("**/resources/**", "**/build/**")

    parallel.set(true)

    buildUponDefaultConfig.set(true)

    allRules.set(true)

    // Target version of the generated JVM bytecode. It is used for type resolution.
    jvmTarget.set(catalog.version("jvm-target"))
}

dependencies {
    detektPlugins(libs.detekt.ruleset.compiler)
    detektPlugins(libs.detekt.ruleset.ktlint)
    detektPlugins(libs.detekt.ruleset.compose)
    detektPlugins(libs.detekt.ruleset.ivy.explicit)
}
