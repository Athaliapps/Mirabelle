package com.mirabelle.server.auth

import com.mirabelle.server.config.ServerConfig
import java.net.URI
import java.util.UUID

data class ServerAuthConfig(
    val mode: ServerAuthMode,
    val sessionSecret: String?,
    val sessionTtlSeconds: Long,
    val cookieSecure: Boolean,
    val publicBaseUrl: String?,
    val basic: BasicAuthConfig? = null,
    val oidc: OidcAuthConfig? = null,
    val externalJwt: ExternalJwtAuthConfig? = null,
    val remoteAiGateway: RemoteAiGatewayConfig? = null,
    val accountManagementEnabled: Boolean = false,
    val accountManagementUrl: String? = null,
) {
    companion object {
        fun load(): ServerAuthConfig = load(ServerConfig::optional)

        internal fun load(value: (String) -> String?): ServerAuthConfig {
            fun optional(name: String): String? = value(name)?.trim()?.takeIf { it.isNotBlank() }
            fun configured(name: String, default: String): String = optional(name) ?: default

            val rawMode = optional("MIRABELLE_AUTH_MODE")?.lowercase()
            val allowDisabled =
                configured("MIRABELLE_AUTH_ALLOW_DISABLED", "false").equals("true", true)
            val mode =
                when (rawMode) {
                    "basic" -> ServerAuthMode.Basic
                    "oidc" -> ServerAuthMode.Oidc
                    "external-jwt" -> ServerAuthMode.ExternalJwt
                    "disabled" -> {
                        require(allowDisabled) {
                            "MIRABELLE_AUTH_MODE=disabled requires MIRABELLE_AUTH_ALLOW_DISABLED=true"
                        }
                        ServerAuthMode.Disabled
                    }
                    null ->
                        error("MIRABELLE_AUTH_MODE is required: use basic, oidc, or external-jwt")
                    else -> error("Unsupported MIRABELLE_AUTH_MODE: $rawMode")
                }
            val publicBaseUrl = optional("MIRABELLE_PUBLIC_BASE_URL")
            val sessionSecret =
                if (mode == ServerAuthMode.Basic || mode == ServerAuthMode.Oidc) {
                    requiredSecret("MIRABELLE_AUTH_SESSION_SECRET", minLength = 32, ::optional)
                } else {
                    null
                }
            val ttl =
                configured("MIRABELLE_AUTH_SESSION_TTL_SECONDS", "604800").toLongOrNull()?.takeIf {
                    it > 0
                } ?: error("MIRABELLE_AUTH_SESSION_TTL_SECONDS must be a positive integer")
            val rawCookieSecure = optional("MIRABELLE_AUTH_COOKIE_SECURE")
            val cookieSecure =
                if (rawCookieSecure != null) {
                    rawCookieSecure.toBooleanStrictOrNull()
                        ?: error("MIRABELLE_AUTH_COOKIE_SECURE must be true or false")
                } else {
                    publicBaseUrl?.let { !it.contains("localhost") && !it.contains("127.0.0.1") }
                        ?: true
                }
            val remoteAiGateway = loadRemoteAiGateway(::optional)
            require(remoteAiGateway == null || mode == ServerAuthMode.ExternalJwt) {
                "MIRABELLE_REMOTE_AI_GATEWAY_* requires MIRABELLE_AUTH_MODE=external-jwt"
            }
            val accountManagementEnabled =
                configured("MIRABELLE_ACCOUNT_MANAGEMENT_ENABLED", "false").toBooleanStrictOrNull()
                    ?: error("MIRABELLE_ACCOUNT_MANAGEMENT_ENABLED must be true or false")
            require(!accountManagementEnabled || mode == ServerAuthMode.ExternalJwt) {
                "MIRABELLE_ACCOUNT_MANAGEMENT_ENABLED requires MIRABELLE_AUTH_MODE=external-jwt"
            }

            return when (mode) {
                ServerAuthMode.Disabled ->
                    ServerAuthConfig(
                        mode = mode,
                        sessionSecret = sessionSecret,
                        sessionTtlSeconds = ttl,
                        cookieSecure = false,
                        publicBaseUrl = publicBaseUrl,
                        remoteAiGateway = remoteAiGateway,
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
                                username = required("MIRABELLE_BASIC_USERNAME", ::optional),
                                password =
                                    requiredSecret(
                                        "MIRABELLE_BASIC_PASSWORD",
                                        minLength = 12,
                                        ::optional,
                                    ),
                            ),
                        remoteAiGateway = remoteAiGateway,
                    )
                ServerAuthMode.Oidc -> {
                    val clientId = required("MIRABELLE_OIDC_CLIENT_ID", ::optional)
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
                                    issuer =
                                        required("MIRABELLE_OIDC_ISSUER", ::optional).trimEnd('/'),
                                    clientId = clientId,
                                    clientSecret =
                                        requiredSecret(
                                            "MIRABELLE_OIDC_CLIENT_SECRET",
                                            minLength = 12,
                                            ::optional,
                                        ),
                                    redirectUriWeb =
                                        requiredHttpUrl(
                                            "MIRABELLE_OIDC_REDIRECT_URI_WEB",
                                            ::optional,
                                        ),
                                    redirectUriNative =
                                        requiredHttpUrl(
                                            "MIRABELLE_OIDC_REDIRECT_URI_NATIVE",
                                            ::optional,
                                        ),
                                    allowedSub =
                                        optionalDeploymentValue(
                                            "MIRABELLE_OIDC_ALLOWED_SUB",
                                            ::optional,
                                        ),
                                    allowedEmail =
                                        optionalDeploymentValue(
                                                "MIRABELLE_OIDC_ALLOWED_EMAIL",
                                                ::optional,
                                            )
                                            ?.lowercase(),
                                    scopes =
                                        configured("MIRABELLE_OIDC_SCOPES", "openid profile email"),
                                    jwtAllowedSubjects =
                                        parseOidcJwtAllowedSubjects(
                                            optional("MIRABELLE_OIDC_JWT_ALLOWED_SUBS")
                                        ),
                                    jwtAudience =
                                        optionalDeploymentValue(
                                            "MIRABELLE_OIDC_JWT_AUDIENCE",
                                            ::optional,
                                        ) ?: clientId,
                                )
                                .also {
                                    require(
                                        !it.allowedSub.isNullOrBlank() ||
                                            !it.allowedEmail.isNullOrBlank()
                                    ) {
                                        "MIRABELLE_OIDC_ALLOWED_SUB or MIRABELLE_OIDC_ALLOWED_EMAIL is required"
                                    }
                                },
                        remoteAiGateway = remoteAiGateway,
                    )
                }
                ServerAuthMode.ExternalJwt -> {
                    val tenantId = required("MIRABELLE_EXTERNAL_JWT_TENANT_ID", ::optional)
                    require(runCatching { UUID.fromString(tenantId) }.isSuccess) {
                        "MIRABELLE_EXTERNAL_JWT_TENANT_ID must be a UUID"
                    }
                    val baseUrl = requiredSecureHttpUrl("MIRABELLE_PUBLIC_BASE_URL", ::optional)
                    val baseUri = URI(baseUrl)
                    require(
                        (baseUri.path.isNullOrBlank() || baseUri.path == "/") &&
                            baseUri.query == null
                    ) {
                        "MIRABELLE_PUBLIC_BASE_URL must be an origin without a path or query"
                    }
                    require(cookieSecure || isLoopbackHttpUrl(baseUrl)) {
                        "MIRABELLE_AUTH_COOKIE_SECURE must be true in external-jwt mode"
                    }
                    ServerAuthConfig(
                        mode = mode,
                        sessionSecret = null,
                        sessionTtlSeconds = ttl,
                        cookieSecure = cookieSecure,
                        publicBaseUrl = baseUrl,
                        accountManagementEnabled = accountManagementEnabled,
                        accountManagementUrl =
                            if (accountManagementEnabled) {
                                requiredSecureHttpUrl(
                                    "MIRABELLE_ACCOUNT_MANAGEMENT_URL",
                                    ::optional,
                                )
                            } else null,
                        externalJwt =
                            ExternalJwtAuthConfig(
                                tenantId = tenantId,
                                issuer =
                                    requiredSecureHttpUrl(
                                        "MIRABELLE_EXTERNAL_JWT_ISSUER",
                                        ::optional,
                                    ),
                                audience = required("MIRABELLE_EXTERNAL_JWT_AUDIENCE", ::optional),
                                jwksUrl =
                                    requiredSecureHttpUrl(
                                        "MIRABELLE_EXTERNAL_JWT_JWKS_URL",
                                        ::optional,
                                    ),
                                originCredential =
                                    requiredSecret(
                                        "MIRABELLE_EXTERNAL_ORIGIN_CREDENTIAL",
                                        minLength = 32,
                                        ::optional,
                                    ),
                            ),
                        remoteAiGateway = remoteAiGateway,
                    )
                }
            }
        }

        private fun required(name: String, optional: (String) -> String?): String {
            val value = optional(name) ?: error("$name is required")
            require(!looksLikeTemplatePlaceholder(value)) {
                "$name must be replaced with a real deployment value"
            }
            return value
        }

        private fun requiredSecret(
            name: String,
            minLength: Int,
            optional: (String) -> String?,
        ): String {
            val value = required(name, optional)
            require(value.length >= minLength) {
                "$name must be at least $minLength characters long"
            }
            return value
        }

        private fun requiredHttpUrl(name: String, optional: (String) -> String?): String {
            val value = required(name, optional)
            val uri =
                runCatching { URI(value) }.getOrNull()
                    ?: error("$name must be an http or https URL")
            val scheme = uri.scheme?.lowercase()
            require(scheme in setOf("http", "https") && !uri.host.isNullOrBlank()) {
                "$name must be an http or https URL"
            }
            return value
        }

        private fun requiredSecureHttpUrl(name: String, optional: (String) -> String?): String {
            val value = requiredHttpUrl(name, optional)
            val uri = URI(value)
            require(uri.scheme.equals("https", true) || isLoopbackHttpUrl(value)) {
                "$name must use https (http is allowed only for loopback testing)"
            }
            require(uri.userInfo == null && uri.fragment == null) {
                "$name must not contain user info or a fragment"
            }
            return value.trimEnd('/')
        }

        private fun optionalDeploymentValue(name: String, optional: (String) -> String?): String? =
            optional(name)?.also { value ->
                require(!looksLikeTemplatePlaceholder(value)) {
                    "$name must be replaced with a real deployment value"
                }
            }

        private fun loadRemoteAiGateway(optional: (String) -> String?): RemoteAiGatewayConfig? {
            val url = optional("MIRABELLE_REMOTE_AI_GATEWAY_URL")
            val audience = optional("MIRABELLE_REMOTE_AI_GATEWAY_AUDIENCE")
            require((url == null) == (audience == null)) {
                "MIRABELLE_REMOTE_AI_GATEWAY_URL and MIRABELLE_REMOTE_AI_GATEWAY_AUDIENCE must be configured together"
            }
            return url?.let {
                RemoteAiGatewayConfig(
                    url = requiredSecureHttpUrl("MIRABELLE_REMOTE_AI_GATEWAY_URL", optional),
                    audience = required("MIRABELLE_REMOTE_AI_GATEWAY_AUDIENCE", optional),
                )
            }
        }

        private fun isLoopbackHttpUrl(value: String): Boolean {
            val uri = runCatching { URI(value) }.getOrNull() ?: return false
            return uri.scheme.equals("http", true) &&
                (uri.host.equals("localhost", true) || uri.host == "127.0.0.1" || uri.host == "::1")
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
    ExternalJwt,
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

data class ExternalJwtAuthConfig(
    val tenantId: String,
    val issuer: String,
    val audience: String,
    val jwksUrl: String,
    val originCredential: String,
)

data class RemoteAiGatewayConfig(val url: String, val audience: String)
