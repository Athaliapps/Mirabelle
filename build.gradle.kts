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
        // Keep Xcode archive framework symlinks outside the formatter's file tree.
        target(
            fileTree(rootDir) {
                include("*.gradle.kts", "*/build.gradle.kts", "*/src/**/*.kt", "*/src/**/*.kts")
                exclude(
                    "**/build/**",
                    "**/.gradle/**",
                    "**/.gradle-ci/**",
                    "**/.kotlin/**",
                    "kotlin-js-store/**",
                )
            }
        )
        ktfmt().kotlinlangStyle()
    }
}
