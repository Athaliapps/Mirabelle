package com.mirabelle.server.network

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import java.security.Security

object OutboundUrlGuard {
    init {
        if (Security.getProperty("networkaddress.cache.ttl").isNullOrBlank()) {
            Security.setProperty("networkaddress.cache.ttl", "60")
        }
        if (Security.getProperty("networkaddress.cache.negative.ttl").isNullOrBlank()) {
            Security.setProperty("networkaddress.cache.negative.ttl", "10")
        }
    }

    private val allowedSchemes = setOf("http", "https")
    private val blockedHosts =
        setOf(
            "localhost",
            "localhost.localdomain",
            "169.254.169.254",
            "metadata.google.internal",
            "metadata",
        )

    fun validateHttpUrl(rawUrl: String): URI = validateHttpTarget(rawUrl).uri

    fun validateHttpTarget(rawUrl: String): ValidatedHttpTarget {
        val uri =
            runCatching { URI(rawUrl.trim()) }.getOrNull()
                ?: throw IllegalArgumentException("Enter a valid URL")
        val scheme = uri.scheme?.lowercase()
        val host = uri.host?.trim()?.trimEnd('.')
        if (scheme !in allowedSchemes || host.isNullOrBlank()) {
            throw IllegalArgumentException("Enter an http or https URL")
        }
        if (host.lowercase() in blockedHosts) {
            throw IllegalArgumentException("This URL is not allowed")
        }
        return ValidatedHttpTarget(uri = uri, resolvedAddresses = resolveAllowedAddresses(host))
    }

    internal fun resolveAllowedAddresses(host: String): Set<String> {
        val addresses =
            runCatching { InetAddress.getAllByName(host) }
                .getOrElse { throw IllegalArgumentException("Could not resolve URL host") }
        if (addresses.isEmpty() || addresses.any { it.isBlockedForServerFetch() }) {
            throw IllegalArgumentException("This URL is not allowed")
        }
        return addresses.mapTo(mutableSetOf()) { it.hostAddress }
    }

    private fun InetAddress.isBlockedForServerFetch(): Boolean {
        if (
            isAnyLocalAddress ||
                isLoopbackAddress ||
                isLinkLocalAddress ||
                isMulticastAddress ||
                isSiteLocalAddress
        ) {
            return true
        }

        return when (this) {
            is Inet4Address -> address.isBlockedIpv4()
            is Inet6Address -> address.isBlockedIpv6()
            else -> true
        }
    }

    private fun ByteArray.isBlockedIpv4(): Boolean {
        if (size != 4) return true
        val first = this[0].toInt() and 0xff
        val second = this[1].toInt() and 0xff
        return first == 0 ||
            first == 10 ||
            first == 127 ||
            first == 169 && second == 254 ||
            first == 172 && second in 16..31 ||
            first == 192 && second == 168 ||
            first == 100 && second in 64..127 ||
            first == 192 && second == 0 ||
            first == 198 && second in 18..19 ||
            first >= 224
    }

    private fun ByteArray.isBlockedIpv6(): Boolean {
        if (size != 16) return true
        val first = this[0].toInt() and 0xff
        val second = this[1].toInt() and 0xff
        return first == 0xff || first and 0xfe == 0xfc || first == 0xfe && second and 0xc0 == 0x80
    }
}

data class ValidatedHttpTarget(val uri: URI, private val resolvedAddresses: Set<String>) {
    fun ensureHostResolutionUnchanged() {
        val current = OutboundUrlGuard.resolveAllowedAddresses(uri.host)
        require(current == resolvedAddresses) { "URL host changed during fetch" }
    }
}
