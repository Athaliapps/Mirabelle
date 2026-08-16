plugins {
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidKmpLibrary) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.ktor) apply false
    alias(libs.plugins.kotlinSerialization) apply false
    alias(libs.plugins.spotless)
    id("nl.littlerobots.version-catalog-update") version "1.1.0"
}

spotless {
    kotlin {
        target("**/*.kt", "**/*.kts")
        targetExclude(
            "**/build/**",
            "**/.gradle/**",
            "**/.gradle-ci/**",
            "**/.kotlin/**",
            "kotlin-js-store/**",
        )
        ktfmt().kotlinlangStyle()
    }
}
