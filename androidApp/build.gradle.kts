import org.gradle.api.GradleException

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

val mirabelleVersionName = providers.gradleProperty("mirabelle.version")
val mirabelleVersionCode =
    providers
        .environmentVariable("MIRABELLE_ANDROID_VERSION_CODE")
        .orElse(providers.gradleProperty("mirabelle.android.versionCode"))
        .orElse("1")
        .map { it.toInt() }

fun releaseSetting(envName: String, propertyName: String) =
    providers.environmentVariable(envName).orElse(providers.gradleProperty(propertyName))

val releaseStoreFile =
    releaseSetting("MIRABELLE_ANDROID_KEYSTORE", "mirabelle.android.signing.storeFile")
val releaseStorePassword =
    releaseSetting("MIRABELLE_ANDROID_KEYSTORE_PASSWORD", "mirabelle.android.signing.storePassword")
val releaseKeyAlias =
    releaseSetting("MIRABELLE_ANDROID_KEY_ALIAS", "mirabelle.android.signing.keyAlias")
val releaseKeyPassword =
    releaseSetting("MIRABELLE_ANDROID_KEY_PASSWORD", "mirabelle.android.signing.keyPassword")
val releaseSigningValues =
    listOf(releaseStoreFile, releaseStorePassword, releaseKeyAlias, releaseKeyPassword)
val hasAnyReleaseSigning = releaseSigningValues.any { it.orNull != null }
val hasCompleteReleaseSigning = releaseSigningValues.all { it.orNull != null }

if (hasAnyReleaseSigning && !hasCompleteReleaseSigning) {
    throw GradleException(
        "Android release signing is partially configured. Set keystore, store password, key alias, and key password."
    )
}

android {
    namespace = "com.mirabelle.app"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.mirabelle.app"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = mirabelleVersionCode.get()
        versionName = mirabelleVersionName.get()
    }

    buildFeatures { compose = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21) } }

    if (hasCompleteReleaseSigning) {
        signingConfigs {
            create("release") {
                storeFile = file(releaseStoreFile.get())
                storePassword = releaseStorePassword.get()
                keyAlias = releaseKeyAlias.get()
                keyPassword = releaseKeyPassword.get()
            }
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            isShrinkResources = false
            if (hasCompleteReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
}

dependencies {
    implementation(projects.composeApp)
    implementation(libs.androidx.activity.compose)
    implementation(libs.koin.android)
}
