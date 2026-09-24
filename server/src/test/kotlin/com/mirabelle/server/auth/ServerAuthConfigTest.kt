package com.mirabelle.server.auth

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ServerAuthConfigTest {
    @Test
    fun detectsTemplatePlaceholders() {
        listOf(
                "replace-with-at-least-32-random-bytes",
                "replace-with-long-random-password",
                "change-me",
                "changeme",
                "password",
                "secret",
                "you@example.com",
                "login.example.com",
                "https://mirabelle.example.com/auth/callback",
            )
            .forEach { value -> assertTrue(looksLikeTemplatePlaceholder(value), value) }
    }

    @Test
    fun allowsRealisticDeploymentValues() {
        listOf(
                "ci-smoke-session-secret-with-at-least-32-bytes",
                "admin@example.org",
                "https://mirabelle.example.org/auth/callback",
                "basic-password-generated-2026",
            )
            .forEach { value -> assertFalse(looksLikeTemplatePlaceholder(value), value) }
    }

    @Test
    fun parsesOidcJwtAllowedSubjects() {
        assertTrue(parseOidcJwtAllowedSubjects(null).isEmpty())
        assertEquals(
            setOf("subject-one", "subject-two", "subject-three"),
            parseOidcJwtAllowedSubjects(" subject-one,subject-two ,, subject-three "),
        )
    }

    @Test
    fun rejectsTemplatePlaceholdersInOidcJwtAllowedSubjects() {
        assertFailsWith<IllegalArgumentException> {
            parseOidcJwtAllowedSubjects("service-subject, replace-with-subject")
        }
    }

    @Test
    fun oidcJwtAudienceDefaultsToClientId() {
        val config =
            OidcAuthConfig(
                issuer = "https://auth.example/application/o/shared",
                clientId = "shared-client",
                clientSecret = "client-secret",
                redirectUriWeb = "https://mirabelle.example/auth/callback",
                redirectUriNative = "https://mirabelle.example/auth/callback",
                allowedSub = "user-subject",
                allowedEmail = null,
                scopes = "openid profile email",
            )

        assertEquals("shared-client", config.jwtAudience)
    }

    @Test
    fun loadsExternalJwtWithoutLocalSessionSecret() {
        val config = ServerAuthConfig.load(externalJwtValues()::get)

        assertEquals(ServerAuthMode.ExternalJwt, config.mode)
        assertEquals(null, config.sessionSecret)
        assertEquals(TenantId, config.externalJwt?.tenantId)
        assertEquals("https://identity.hosting.test", config.externalJwt?.issuer)
        assertEquals(OriginCredential, config.externalJwt?.originCredential)
        assertTrue(config.cookieSecure)
    }

    @Test
    fun accountManagementIsOffByDefaultEvenWithAConfiguredUrl() {
        val values =
            externalJwtValues() +
                ("MIRABELLE_ACCOUNT_MANAGEMENT_URL" to "https://accounts.hosting.test/account")
        for (flag in listOf(null, "false")) {
            val config =
                ServerAuthConfig.load(
                    (values +
                        listOfNotNull(flag?.let { "MIRABELLE_ACCOUNT_MANAGEMENT_ENABLED" to it })
                            .toMap())::get
                )
            assertFalse(config.accountManagementEnabled)
            assertEquals(null, config.accountManagementUrl)
        }
    }

    @Test
    fun accountManagementRequiresAnExplicitFlagAndSecureDestination() {
        val enabled = externalJwtValues() + ("MIRABELLE_ACCOUNT_MANAGEMENT_ENABLED" to "true")
        assertFailsWith<IllegalStateException> { ServerAuthConfig.load(enabled::get) }
        val valid =
            enabled +
                ("MIRABELLE_ACCOUNT_MANAGEMENT_URL" to "https://accounts.hosting.test/account")
        val config = ServerAuthConfig.load(valid::get)
        assertTrue(config.accountManagementEnabled)
        assertEquals("https://accounts.hosting.test/account", config.accountManagementUrl)
        for (url in
            listOf(
                "javascript:alert(1)",
                "http://accounts.hosting.test/account",
                "https://user@accounts.hosting.test/account",
                "https://accounts.hosting.test/#fragment",
            )) {
            val values = enabled + ("MIRABELLE_ACCOUNT_MANAGEMENT_URL" to url)
            assertFailsWith<IllegalArgumentException> { ServerAuthConfig.load(values::get) }
        }
        val local =
            enabled + ("MIRABELLE_ACCOUNT_MANAGEMENT_URL" to "http://127.0.0.1:8084/account")
        assertEquals(
            "http://127.0.0.1:8084/account",
            ServerAuthConfig.load(local::get).accountManagementUrl,
        )
    }

    @Test
    fun accountManagementRejectsInvalidFlagsAndNonHostedAuthModes() {
        val typo = externalJwtValues() + ("MIRABELLE_ACCOUNT_MANAGEMENT_ENABLED" to "yes")
        assertFailsWith<IllegalStateException> { ServerAuthConfig.load(typo::get) }
        for (mode in listOf("basic", "oidc", "disabled")) {
            val values =
                mapOf(
                    "MIRABELLE_AUTH_MODE" to mode,
                    "MIRABELLE_AUTH_ALLOW_DISABLED" to "true",
                    "MIRABELLE_AUTH_SESSION_SECRET" to "session-secret-at-least-32-characters",
                    "MIRABELLE_ACCOUNT_MANAGEMENT_ENABLED" to "true",
                    "MIRABELLE_ACCOUNT_MANAGEMENT_URL" to "https://accounts.hosting.test/account",
                )
            val error =
                assertFailsWith<IllegalArgumentException> { ServerAuthConfig.load(values::get) }
            assertTrue(error.message.orEmpty().contains("MIRABELLE_ACCOUNT_MANAGEMENT_ENABLED"))
        }
    }

    @Test
    fun externalJwtRequiresEveryHostingValue() {
        val values =
            externalJwtValues().toMutableMap().apply { remove("MIRABELLE_EXTERNAL_JWT_TENANT_ID") }

        assertFailsWith<IllegalStateException> { ServerAuthConfig.load(values::get) }
    }

    @Test
    fun externalJwtRejectsNonLoopbackHttpUrls() {
        val values =
            externalJwtValues().toMutableMap().apply {
                this["MIRABELLE_EXTERNAL_JWT_JWKS_URL"] = "http://identity.hosting.test/jwks"
            }

        assertFailsWith<IllegalArgumentException> { ServerAuthConfig.load(values::get) }
    }

    @Test
    fun externalJwtAllowsLoopbackHttpForDisposableTests() {
        val values =
            externalJwtValues().toMutableMap().apply {
                this["MIRABELLE_PUBLIC_BASE_URL"] = "http://127.0.0.1:8081"
                this["MIRABELLE_EXTERNAL_JWT_ISSUER"] = "http://127.0.0.1:8082"
                this["MIRABELLE_EXTERNAL_JWT_JWKS_URL"] = "http://127.0.0.1:8082/jwks"
                this["MIRABELLE_AUTH_COOKIE_SECURE"] = "false"
            }

        assertFalse(ServerAuthConfig.load(values::get).cookieSecure)
    }

    @Test
    fun remoteAiGatewaySettingsMustBeConfiguredTogether() {
        val values =
            externalJwtValues().toMutableMap().apply {
                this["MIRABELLE_REMOTE_AI_GATEWAY_URL"] = "https://ai.mirabelle.test"
            }

        assertFailsWith<IllegalArgumentException> { ServerAuthConfig.load(values::get) }
    }

    @Test
    fun remoteAiGatewayRequiresExternalJwtMode() {
        val values =
            mapOf(
                "MIRABELLE_AUTH_MODE" to "basic",
                "MIRABELLE_AUTH_SESSION_SECRET" to "session-secret-at-least-32-characters",
                "MIRABELLE_BASIC_USERNAME" to "operator",
                "MIRABELLE_BASIC_PASSWORD" to "strong-password",
                "MIRABELLE_REMOTE_AI_GATEWAY_URL" to "https://ai.hosting.test",
                "MIRABELLE_REMOTE_AI_GATEWAY_AUDIENCE" to "mirabelle-remote-ai",
            )

        assertFailsWith<IllegalArgumentException> { ServerAuthConfig.load(values::get) }
    }

    private fun externalJwtValues(): Map<String, String> =
        mapOf(
            "MIRABELLE_AUTH_MODE" to "external-jwt",
            "MIRABELLE_EXTERNAL_JWT_TENANT_ID" to TenantId,
            "MIRABELLE_PUBLIC_BASE_URL" to "https://tenant.mirabelle.test",
            "MIRABELLE_EXTERNAL_JWT_ISSUER" to "https://identity.hosting.test",
            "MIRABELLE_EXTERNAL_JWT_AUDIENCE" to "mirabelle-tenant",
            "MIRABELLE_EXTERNAL_JWT_JWKS_URL" to
                "https://identity.hosting.test/.well-known/jwks.json",
            "MIRABELLE_EXTERNAL_ORIGIN_CREDENTIAL" to OriginCredential,
        )

    private companion object {
        const val TenantId = "018f3b3f-47ca-7f89-88aa-35f747a7a321"
        const val OriginCredential = "origin-credential-for-tests-32-bytes-minimum"
    }
}
