plugins {
    id("ivy.kotlin-android")
    id("dagger.hilt.android.plugin")
    id("com.google.devtools.ksp")
}

// Workaround for Hilt 2.61 lagging behind Kotlin 2.5.0 metadata:
// https://github.com/google/dagger/issues/5415
configurations.matching {
    it.name.startsWith("hiltAnnotationProcessor") || it.name.startsWith("ksp")
}.configureEach {
    resolutionStrategy.force("org.jetbrains.kotlin:kotlin-metadata-jvm:${catalog.version("kotlin")}")
}

dependencies {
    implementation(libs.bundles.hilt)
    ksp(catalog.library("hilt-compiler"))
}
