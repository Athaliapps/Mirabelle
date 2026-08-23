package com.mirabelle.server.plugins

import com.mirabelle.server.auth.TenantPrincipal
import com.mirabelle.server.observability.LogRedaction
import com.mirabelle.server.observability.OperationalEvents
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.application.hooks.CallFailed
import io.ktor.server.application.hooks.CallSetup
import io.ktor.server.application.hooks.ResponseSent
import io.ktor.server.application.install
import io.ktor.server.auth.principal
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.util.AttributeKey
import java.util.UUID
import kotlin.math.max
import org.slf4j.LoggerFactory

private val RequestIdKey = AttributeKey<String>("MirabelleRequestId")
private val RequestStartedAtNanosKey = AttributeKey<Long>("MirabelleRequestStartedAtNanos")
private val logger = LoggerFactory.getLogger("com.mirabelle.server.observability.Http")

private val uuidSegmentPattern =
    Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")

private val MirabelleObservabilityPlugin =
    createApplicationPlugin("MirabelleObservability") {
        on(CallSetup) { call ->
            val requestId =
                call.request.headers["X-Request-ID"]?.takeIf(::isSafeRequestId)
                    ?: call.request.headers["X-Correlation-ID"]?.takeIf(::isSafeRequestId)
                    ?: UUID.randomUUID().toString()
            call.attributes.put(RequestIdKey, requestId)
            call.attributes.put(RequestStartedAtNanosKey, System.nanoTime())
            call.response.headers.append("X-Request-ID", requestId)
        }

        on(CallFailed) { call, cause ->
            logger.error(
                "event=http_request_failed requestId={} method={} route={} exception={} message={}",
                call.requestIdOrNull().orEmpty(),
                call.request.httpMethod.value,
                call.normalizedRouteForLogs(),
                cause::class.qualifiedName.orEmpty(),
                LogRedaction.redact(cause.message),
            )
        }

        on(ResponseSent) { call ->
            val startedAt = call.attributeOrNull(RequestStartedAtNanosKey) ?: System.nanoTime()
            val durationMs = max(0L, (System.nanoTime() - startedAt) / 1_000_000)
            OperationalEvents.httpRequest(
                requestId = call.requestIdOrNull().orEmpty(),
                method = call.request.httpMethod.value,
                route = call.normalizedRouteForLogs(),
                status = call.response.status()?.value ?: 0,
                durationMs = durationMs,
                tenant = call.principal<TenantPrincipal>()?.pseudonym,
            )
        }
    }

fun Application.configureObservability() {
    install(MirabelleObservabilityPlugin)
}

fun ApplicationCall.requestIdOrNull(): String? = attributeOrNull(RequestIdKey)

private fun ApplicationCall.normalizedRouteForLogs(): String =
    request
        .path()
        .split('/')
        .joinToString("/") { segment ->
            if (uuidSegmentPattern.matches(segment)) "{id}" else segment
        }
        .ifBlank { "/" }

private fun isSafeRequestId(value: String): Boolean =
    value.length in 8..96 &&
        value.all { it.isLetterOrDigit() || it == '-' || it == '_' || it == '.' }

private fun <T : Any> ApplicationCall.attributeOrNull(key: AttributeKey<T>): T? =
    runCatching { attributes[key] }.getOrNull()
