import java.net.URI
import java.util.zip.ZipFile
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
    compileSdk {
        version =
            release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
    }

    defaultConfig {
        applicationId = "com.mirabelle.app"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = mirabelleVersionCode.get()
        versionName = mirabelleVersionName.get()
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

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
        all {
            val environment =
                providers
                    .gradleProperty("mirabelle.android.environment")
                    .orElse(if (name == "debug") "staging" else "production")
                    .get()
            require(environment in setOf("development", "staging", "production", "selfhosted"))
            val origin =
                when (environment) {
                    "production" -> "https://mirabelle.cafe"
                    "staging" -> "https://staging.mirabelle.cafe"
                    "development" -> "http://10.0.2.2:8081"
                    else -> providers.gradleProperty("mirabelle.android.apiBaseUrl").get()
                }
            val parsed = URI(origin)
            require(
                parsed.host != null &&
                    parsed.userInfo == null &&
                    parsed.rawQuery == null &&
                    parsed.rawFragment == null &&
                    parsed.path in listOf("", "/")
            ) {
                "Server URL must be an origin"
            }
            require(parsed.scheme in setOf("https", "http")) {
                "Server URLs must use HTTP or HTTPS"
            }
            require(!origin.contains('"') && !origin.contains('\\'))
            if (environment != "production") applicationIdSuffix = ".$environment"
            val callbackScheme = "com.mirabelle.app.$environment"
            manifestPlaceholders["oauthCallbackScheme"] = callbackScheme
            manifestPlaceholders["appLabel"] =
                when (environment) {
                    "production" -> "Mirabelle"
                    "staging" -> "Mirabelle Staging"
                    "development" -> "Mirabelle Dev"
                    else -> "Mirabelle Self-hosted"
                }
            buildConfigField("String", "ENVIRONMENT", "\"$environment\"")
            buildConfigField("String", "API_ORIGIN", "\"${origin.trimEnd('/')}\"")
            buildConfigField("String", "IDENTITY_ORIGIN", "\"${origin.trimEnd('/')}\"")
            buildConfigField("String", "OAUTH_CLIENT_ID", "\"mirabelle-android-$environment\"")
            buildConfigField("String", "OAUTH_REDIRECT_URI", "\"$callbackScheme://oauth/callback\"")
        }
        getByName("release") {
            isMinifyEnabled = false
            isShrinkResources = false
            if (hasCompleteReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
}

// Disable unsafe release variants without preventing development/debug configuration.
androidComponents {
    beforeVariants(selector().withBuildType("release")) { variant ->
        val environment = providers.gradleProperty("mirabelle.android.environment").orNull
        if (
            environment == "development" ||
                (environment == "selfhosted" &&
                    providers
                        .gradleProperty("mirabelle.android.apiBaseUrl")
                        .orNull
                        ?.startsWith("https://") != true)
        ) {
            variant.enable = false
        }
    }
}

dependencies {
    implementation(projects.composeApp)
    implementation(projects.shared)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.json)
    implementation(libs.androidx.activity.compose)
    implementation(libs.koin.android)
}

// Catch missing Compose resources even when Kotlin compilation and APK assembly succeed.
val debugApk = layout.buildDirectory.file("outputs/apk/debug/androidApp-debug.apk")

tasks
    .matching { it.name == "assembleDebug" }
    .configureEach {
        val apkFile = debugApk
        doLast {
            ZipFile(apkFile.get().asFile).use { apk ->
                check(
                    apk.getEntry(
                        "assets/composeResources/mirabelle.composeapp.generated.resources/values/strings.commonMain.cvr"
                    ) != null
                ) {
                    "Android APK is missing Compose string resources"
                }
            }
        }
    }
