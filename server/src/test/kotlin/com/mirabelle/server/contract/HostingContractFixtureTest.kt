package com.mirabelle.server.contract

import com.mirabelle.shared.dto.HOSTING_CONTRACT_VERSION
import com.mirabelle.shared.dto.RemoteAiWineEnrichmentRequestDto
import com.mirabelle.shared.dto.RemoteAiWineEnrichmentResponseDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class HostingContractFixtureTest {
    private val json = Json { ignoreUnknownKeys = false }

    @Test
    fun remoteAiFixturesDecodeAgainstVersionOneContract() {
        assertEquals("v1", HOSTING_CONTRACT_VERSION)

        val request =
            json.decodeFromString<RemoteAiWineEnrichmentRequestDto>(fixture("remote-ai-request"))
        val response =
            json.decodeFromString<RemoteAiWineEnrichmentResponseDto>(fixture("remote-ai-response"))

        assertEquals("Example Wine", request.input.name)
        assertEquals("018f3b3f-47ca-7f89-88aa-35f747a7a321", request.tenantId)
        assertEquals(96, response.quota.remaining)
        assertEquals("Example Wine", response.result.name)
    }

    @Test
    fun identityLifecycleAndReadinessFixturesExposeRequiredFields() {
        val claims = fixtureObject("identity-claims")
        assertTrue(
            setOf(
                    "iss",
                    "aud",
                    "sub",
                    "tenant_id",
                    "sid",
                    "jti",
                    "iat",
                    "nbf",
                    "exp",
                    "entitlement_version",
                )
                .all(claims::containsKey)
        )

        val lifecycle = fixtureObject("lifecycle-error")
        assertEquals("tenant_unavailable", lifecycle.getValue("error").jsonPrimitive.content)
        assertTrue(lifecycle.getValue("correlationId").jsonPrimitive.content.isNotBlank())

        val readiness = fixtureObject("readiness-response")
        assertEquals("ready", readiness.getValue("status").jsonPrimitive.content)
        assertEquals(
            setOf("database", "imageRoot", "auth", "ai"),
            readiness
                .getValue("checks")
                .jsonArray
                .map { it.jsonObject.getValue("name").jsonPrimitive.content }
                .toSet(),
        )
    }

    private fun fixtureObject(name: String): JsonObject =
        json.parseToJsonElement(fixture(name)).jsonObject

    private fun fixture(name: String): String =
        requireNotNull(javaClass.classLoader.getResource("hosting-contract/v1/$name.json")) {
                "Missing hosting-contract fixture: $name"
            }
            .readText()
}
