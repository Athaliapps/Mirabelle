package com.mirabelle.server.network

import java.net.URI
import kotlin.test.Test
import kotlin.test.assertFailsWith

class OutboundUrlGuardTest {
    @Test
    fun rejectsNonHttpAndMissingHosts() {
        assertFailsWith<IllegalArgumentException> {
            OutboundUrlGuard.validateHttpUrl("file:///etc/passwd")
        }
        assertFailsWith<IllegalArgumentException> {
            OutboundUrlGuard.validateHttpUrl("https:///no-host")
        }
    }

    @Test
    fun rejectsLoopbackPrivateLinkLocalAndMetadataTargets() {
        listOf(
                "http://localhost:8081/",
                "http://127.0.0.1:8081/",
                "http://10.0.0.2/",
                "http://172.16.0.1/",
                "http://192.168.1.10/",
                "http://169.254.169.254/latest/meta-data/",
                "http://[::1]/",
                "http://[fc00::1]/",
                "http://[fe80::1]/",
            )
            .forEach { url ->
                assertFailsWith<IllegalArgumentException> { OutboundUrlGuard.validateHttpUrl(url) }
            }
    }

    @Test
    fun revalidationRejectsBlockedResolutionChanges() {
        val target =
            ValidatedHttpTarget(
                uri = URI("http://localhost:8081/"),
                resolvedAddresses = setOf("8.8.8.8"),
            )

        assertFailsWith<IllegalArgumentException> { target.ensureHostResolutionUnchanged() }
    }
}
