package com.mirabelle.server.config

object ServerInfo {
    val version: String by lazy {
        ServerInfo::class.java.`package`?.implementationVersion?.takeIf { it.isNotBlank() } ?: "dev"
    }
}
