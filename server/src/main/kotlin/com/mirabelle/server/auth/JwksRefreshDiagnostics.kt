package com.mirabelle.server.auth

import io.ktor.client.call.NoTransformationFoundException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ResponseException
import io.ktor.serialization.ContentConvertException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import org.slf4j.LoggerFactory

internal class JwksHttpFailure(val status: Int) : Exception("JWKS HTTP failure")

/** Called only under the authenticator's refresh mutex. Never logs provider-controlled text. */
internal class JwksRefreshDiagnostics(private val clock: () -> Long) {
    private val logger = LoggerFactory.getLogger(ExternalJwtAuthenticator::class.java)
    private var lastWarningAt: Long? = null
    private var recoveryPending = false
    private var suppressed = 0L

    fun failed(error: Throwable?, durationMillis: Long, cacheUsable: Boolean) {
        val now = clock()
        val previous = lastWarningAt
        if (previous != null && now >= previous && now - previous < 30) {
            suppressed++
            return
        }
        lastWarningAt = now
        recoveryPending = true
        val causes = generateSequence(error) { it.cause }.take(8).toList()
        val status =
            causes.filterIsInstance<JwksHttpFailure>().firstOrNull()?.status
                ?: causes
                    .filterIsInstance<ResponseException>()
                    .firstOrNull()
                    ?.response
                    ?.status
                    ?.value
        val category =
            when {
                error == null -> "no_usable_keys"
                status != null -> "http"
                causes.any { it is HttpRequestTimeoutException || it is SocketTimeoutException } ->
                    "timeout"
                causes.any { it is SSLException } -> "tls"
                causes.any { it is UnknownHostException } -> "dns"
                causes.any {
                    it is SerializationException ||
                        it is ContentConvertException ||
                        it is NoTransformationFoundException
                } -> "invalid_payload"
                causes.any { it is CancellationException } -> "cancelled"
                causes.any { it is IOException } -> "network"
                else -> "unexpected"
            }
        logger.warn(
            "event=jwks_refresh_failed category={} http_status={} duration_ms={} cache_usable={} suppressed={}",
            category,
            status ?: "none",
            durationMillis,
            cacheUsable,
            suppressed,
        )
        suppressed = 0
    }

    fun recovered(durationMillis: Long, keyCount: Int) {
        if (!recoveryPending) return
        logger.info(
            "event=jwks_refresh_recovered duration_ms={} key_count={} suppressed={}",
            durationMillis,
            keyCount,
            suppressed,
        )
        recoveryPending = false
        suppressed = 0
    }
}
