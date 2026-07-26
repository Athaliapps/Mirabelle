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
}
