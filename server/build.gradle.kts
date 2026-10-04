import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import java.util.Properties
import org.gradle.api.tasks.JavaExec
import org.gradle.jvm.tasks.Jar

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.ktor)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.kotlinxKover)
    application
}

// Match the production JRE even when Gradle itself runs on a newer JDK.
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
        freeCompilerArgs.add("-Xjdk-release=21")
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

tasks.withType<JavaCompile>().configureEach { options.release.set(21) }

application { mainClass.set("com.mirabelle.server.ApplicationKt") }

version = providers.gradleProperty("mirabelle.version").get()

ktor { fatJar { archiveFileName.set("mirabelle-server.jar") } }

tasks.withType<Jar>().configureEach {
    manifest { attributes("Implementation-Version" to project.version.toString()) }
}

tasks.named<ShadowJar>("shadowJar") { mergeServiceFiles() }

tasks.named<JavaExec>("run") {
    if (configuredAuthMode().isNullOrBlank()) {
        environment("MIRABELLE_AUTH_MODE", "disabled")
        environment("MIRABELLE_AUTH_ALLOW_DISABLED", "true")
    }
}

fun configuredAuthMode(): String? =
    System.getenv("MIRABELLE_AUTH_MODE")?.takeIf { it.isNotBlank() }
        ?: localProperty("MIRABELLE_AUTH_MODE")

fun localProperty(name: String): String? =
    listOf(rootProject.file("local.properties"), project.file("local.properties"))
        .firstOrNull { it.isFile }
        ?.let { file ->
            Properties()
                .also { properties -> file.inputStream().use(properties::load) }
                .getProperty(name)
                ?.trim()
                ?.takeIf { it.isNotBlank() }
        }

dependencies {
    // Align transitive server/image libraries with the reviewed security patches.
    implementation(platform(libs.netty.bom))
    implementation(platform(libs.jackson.bom))
    implementation(projects.shared)

    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.netty)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.server.cors)
    implementation(libs.ktor.server.status.pages)
    implementation(libs.ktor.server.auth)
    implementation(libs.ktor.server.auth.jwt)
    implementation(libs.ktor.server.sessions)
    implementation(libs.ktor.serialization.json)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.client.okhttp)

    implementation(libs.exposed.core)
    implementation(libs.exposed.dao)
    implementation(libs.exposed.jdbc)
    implementation(libs.sqlite.jdbc)
    implementation(libs.scrimage.webp)
    implementation(libs.jsoup)

    implementation(libs.koin.core)
    implementation(libs.koin.ktor)
    implementation(libs.logback)

    testImplementation(libs.kotlin.testJunit)
    testImplementation(libs.ktor.serverTestHost)
    testImplementation(libs.ktor.client.mock)
}
