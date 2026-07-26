package com.mirabelle.server.auth

import com.mirabelle.server.config.ServerConfig
import java.net.URI

data class ServerAuthConfig(
    val mode: ServerAuthMode,
    val sessionSecret: String?,
    val sessionTtlSeconds: Long,
    val cookieSecure: Boolean,
    val publicBaseUrl: String?,
    val basic: BasicAuthConfig? = null,
    val oidc: OidcAuthConfig? = null,
) {
    companion object {
        fun load(): ServerAuthConfig {
            val rawMode = ServerConfig.optional("MIRABELLE_AUTH_MODE")?.lowercase()
            val allowDisabled =
                ServerConfig.value("MIRABELLE_AUTH_ALLOW_DISABLED", "false").equals("true", true)
            val mode =
                when (rawMode) {
                    "basic" -> ServerAuthMode.Basic
                    "oidc" -> ServerAuthMode.Oidc
                    "disabled" -> {
                        require(allowDisabled) {
                            "MIRABELLE_AUTH_MODE=disabled requires MIRABELLE_AUTH_ALLOW_DISABLED=true"
                        }
                        ServerAuthMode.Disabled
                    }
                    null -> error("MIRABELLE_AUTH_MODE is required: use basic or oidc")
                    else -> error("Unsupported MIRABELLE_AUTH_MODE: $rawMode")
                }
            val publicBaseUrl = ServerConfig.optional("MIRABELLE_PUBLIC_BASE_URL")
            val sessionSecret =
                if (mode == ServerAuthMode.Disabled) null
                else requiredSecret("MIRABELLE_AUTH_SESSION_SECRET", minLength = 32)
            val ttl =
                ServerConfig.value("MIRABELLE_AUTH_SESSION_TTL_SECONDS", "604800")
                    .toLongOrNull()
                    ?.takeIf { it > 0 }
                    ?: error("MIRABELLE_AUTH_SESSION_TTL_SECONDS must be a positive integer")
            val cookieSecure =
                ServerConfig.optional("MIRABELLE_AUTH_COOKIE_SECURE")?.toBooleanStrictOrNull()
                    ?: publicBaseUrl?.let { !it.contains("localhost") && !it.contains("127.0.0.1") }
                    ?: true

            return when (mode) {
                ServerAuthMode.Disabled ->
                    ServerAuthConfig(
                        mode = mode,
                        sessionSecret = sessionSecret,
                        sessionTtlSeconds = ttl,
                        cookieSecure = false,
                        publicBaseUrl = publicBaseUrl,
                    )
                ServerAuthMode.Basic ->
                    ServerAuthConfig(
                        mode = mode,
                        sessionSecret = sessionSecret,
                        sessionTtlSeconds = ttl,
                        cookieSecure = cookieSecure,
                        publicBaseUrl = publicBaseUrl,
                        basic =
                            BasicAuthConfig(
                                username = required("MIRABELLE_BASIC_USERNAME"),
                                password =
                                    requiredSecret("MIRABELLE_BASIC_PASSWORD", minLength = 12),
                            ),
                    )
                ServerAuthMode.Oidc -> {
                    val clientId = required("MIRABELLE_OIDC_CLIENT_ID")
                    ServerAuthConfig(
                        mode = mode,
                        sessionSecret = sessionSecret,
                        sessionTtlSeconds = ttl,
                        cookieSecure = cookieSecure,
                        publicBaseUrl =
                            publicBaseUrl
                                ?: error("MIRABELLE_PUBLIC_BASE_URL is required in oidc mode"),
                        oidc =
                            OidcAuthConfig(
                                    issuer = required("MIRABELLE_OIDC_ISSUER").trimEnd('/'),
                                    clientId = clientId,
                                    clientSecret =
                                        requiredSecret(
                                            "MIRABELLE_OIDC_CLIENT_SECRET",
                                            minLength = 12,
                                        ),
                                    redirectUriWeb =
                                        requiredHttpUrl("MIRABELLE_OIDC_REDIRECT_URI_WEB"),
                                    redirectUriNative =
                                        requiredHttpUrl("MIRABELLE_OIDC_REDIRECT_URI_NATIVE"),
                                    allowedSub =
                                        optionalDeploymentValue("MIRABELLE_OIDC_ALLOWED_SUB"),
                                    allowedEmail =
                                        optionalDeploymentValue("MIRABELLE_OIDC_ALLOWED_EMAIL")
                                            ?.lowercase(),
                                    scopes =
                                        ServerConfig.value(
                                            "MIRABELLE_OIDC_SCOPES",
                                            "openid profile email",
                                        ),
                                    jwtAllowedSubjects =
                                        parseOidcJwtAllowedSubjects(
                                            ServerConfig.optional("MIRABELLE_OIDC_JWT_ALLOWED_SUBS")
                                        ),
                                    jwtAudience =
                                        optionalDeploymentValue("MIRABELLE_OIDC_JWT_AUDIENCE")
                                            ?: clientId,
                                )
                                .also {
                                    require(
                                        !it.allowedSub.isNullOrBlank() ||
                                            !it.allowedEmail.isNullOrBlank()
                                    ) {
                                        "MIRABELLE_OIDC_ALLOWED_SUB or MIRABELLE_OIDC_ALLOWED_EMAIL is required"
                                    }
                                },
                    )
                }
            }
        }

        private fun required(name: String): String {
            val value = ServerConfig.optional(name) ?: error("$name is required")
            require(!looksLikeTemplatePlaceholder(value)) {
                "$name must be replaced with a real deployment value"
            }
            return value
        }

        private fun requiredSecret(name: String, minLength: Int): String {
            val value = required(name)
            require(value.length >= minLength) {
                "$name must be at least $minLength characters long"
            }
            return value
        }

        private fun requiredHttpUrl(name: String): String {
            val value = required(name)
            val uri =
                runCatching { URI(value) }.getOrNull()
                    ?: error("$name must be an http or https URL")
            val scheme = uri.scheme?.lowercase()
            require(scheme in setOf("http", "https") && !uri.host.isNullOrBlank()) {
                "$name must be an http or https URL"
            }
            return value
        }

        private fun optionalDeploymentValue(name: String): String? =
            ServerConfig.optional(name)?.also { value ->
                require(!looksLikeTemplatePlaceholder(value)) {
                    "$name must be replaced with a real deployment value"
                }
            }
    }
}

internal fun parseOidcJwtAllowedSubjects(raw: String?): Set<String> =
    raw?.split(',')
        ?.map { it.trim() }
        ?.filter { it.isNotBlank() }
        ?.onEach { subject ->
            require(!looksLikeTemplatePlaceholder(subject)) {
                "MIRABELLE_OIDC_JWT_ALLOWED_SUBS contains a template placeholder"
            }
        }
        ?.toSet()
        .orEmpty()

internal fun looksLikeTemplatePlaceholder(value: String): Boolean {
    val normalized = value.trim().lowercase()
    return normalized.startsWith("replace-with") ||
        normalized.startsWith("change-me") ||
        normalized.startsWith("changeme") ||
        normalized == "password" ||
        normalized == "secret" ||
        normalized.contains("example.com") ||
        normalized == "you@example.com"
}

enum class ServerAuthMode {
    Disabled,
    Basic,
    Oidc,
}

data class BasicAuthConfig(val username: String, val password: String)

data class OidcAuthConfig(
    val issuer: String,
    val clientId: String,
    val clientSecret: String,
    val redirectUriWeb: String,
    val redirectUriNative: String,
    val allowedSub: String?,
    val allowedEmail: String?,
    val scopes: String,
    val jwtAllowedSubjects: Set<String> = emptySet(),
    val jwtAudience: String = clientId,
)
