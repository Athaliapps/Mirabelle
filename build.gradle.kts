import org.jetbrains.kotlin.gradle.targets.wasm.nodejs.WasmNodeJsRootExtension
import org.jetbrains.kotlin.gradle.targets.wasm.nodejs.WasmNodeJsRootPlugin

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
    alias(libs.plugins.versionCatalogUpdate)
}

// Kotlin's bundled Webpack leaves aliased import.meta in classic browser test bundles.
// Webpack 5.111 fixes that parser path; keep native and browser toolchains compatible.
plugins.withType<WasmNodeJsRootPlugin> {
    extensions.configure<WasmNodeJsRootExtension> {
        versions.webpack.version = libs.versions.webpack.get()
    }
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
        ktfmt(libs.versions.ktfmt.get()).kotlinlangStyle()
    }
}
