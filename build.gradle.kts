// AGP 9 compiles Kotlin itself. Putting the Kotlin plugin on the classpath pins the compiler to the
// same version as the Compose and serialization plugins instead of the one AGP bundles.
buildscript {
    dependencies {
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
}
