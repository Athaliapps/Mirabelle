package com.mirabelle.server.config

import java.io.File
import java.util.Properties

object ServerConfig {
    private val localProperties: Properties by lazy {
        Properties().also { properties ->
            findLocalPropertiesFile()?.inputStream()?.use(properties::load)
        }
    }

    fun optional(name: String): String? =
        System.getenv(name)?.trim()?.takeIf { it.isNotBlank() }
            ?: localProperties.getProperty(name)?.trim()?.takeIf { it.isNotBlank() }

    fun value(name: String, default: String): String = optional(name) ?: default

    private fun findLocalPropertiesFile(): File? =
        listOf(File("local.properties"), File("../local.properties")).firstOrNull { it.isFile }
}
