import org.gradle.api.tasks.PathSensitivity
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKmpLibrary)
}

kotlin {
    android {
        namespace = "com.mirabelle.brand"
        compileSdk {
            version =
                release(libs.versions.android.compileSdk.get().toInt()) {
                    minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
                }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()
    }
    iosArm64()
    iosSimulatorArm64()
    wasmJs { browser() }
    jvm { compilerOptions { jvmTarget.set(JvmTarget.JVM_21) } }

    sourceSets {
        jvmTest.dependencies {
            implementation(libs.kotlin.testJunit)
            implementation(libs.kotlinx.serialization.json)
        }
    }
}

tasks.withType<JavaCompile>().configureEach {
    sourceCompatibility = "21"
    targetCompatibility = "21"
}

val brandVersion = providers.gradleProperty("mirabelle.brand.version")
val sourceRevision =
    providers
        .gradleProperty("mirabelle.brand.sourceRevision")
        .orElse(
            providers
                .exec {
                    workingDir(rootDir)
                    commandLine("git", "rev-parse", "HEAD")
                }
                .standardOutput
                .asText
                .map { it.trim() }
        )
val sourceDirty =
    providers
        .gradleProperty("mirabelle.brand.sourceDirty")
        .orElse(
            providers
                .exec {
                    workingDir(rootDir)
                    commandLine("git", "status", "--porcelain", "--untracked-files=normal")
                }
                .standardOutput
                .asText
                .map { it.isNotBlank().toString() }
        )
val brandArchive =
    layout.buildDirectory.file(brandVersion.map { "distributions/mirabelle-brand-$it.zip" })
val brandChecksum =
    layout.buildDirectory.file(brandVersion.map { "distributions/mirabelle-brand-$it.zip.sha256" })
val jvmCompilation = kotlin.targets.getByName("jvm").compilations.getByName("main")

tasks.register<JavaExec>("exportBrandAssets") {
    group = "distribution"
    description = "Export the versioned presentation contract without application code."
    dependsOn("jvmMainClasses")
    mainClass.set("com.mirabelle.brand.export.BrandAssetExporterKt")
    classpath(jvmCompilation.output.allOutputs, jvmCompilation.runtimeDependencyFiles)
    args(
        rootDir.absolutePath,
        brandArchive.get().asFile.absolutePath,
        brandVersion.get(),
        sourceRevision.get(),
        sourceDirty.get(),
    )
    inputs.property("brandVersion", brandVersion)
    inputs.property("sourceRevision", sourceRevision)
    inputs.property("sourceDirty", sourceDirty)
    inputs
        .dir(rootProject.file("composeApp/src/commonMain/composeResources/font"))
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs
        .files(
            rootProject.file(
                "composeApp/src/commonMain/composeResources/drawable/mirabelle_icon.png"
            ),
            rootProject.file("composeApp/src/wasmJsMain/resources/favicon.svg"),
            rootProject.file("composeApp/src/wasmJsMain/resources/favicon-16.png"),
            rootProject.file("composeApp/src/wasmJsMain/resources/favicon-32.png"),
            rootProject.file("composeApp/src/wasmJsMain/resources/apple-touch-icon.png"),
            rootProject.file("LICENSE"),
            rootProject.file("THIRD_PARTY_NOTICES.md"),
            project.file("licenses/DM-Sans-OFL.txt"),
        )
        .withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.files(brandArchive, brandChecksum)
}
