package com.mirabelle.server.observability

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import org.slf4j.LoggerFactory

object OperationalEvents {
    private val logger = LoggerFactory.getLogger(OperationalEvents::class.java)
    private val counters = ConcurrentHashMap<String, AtomicLong>()

    fun httpRequest(
        requestId: String,
        method: String,
        route: String,
        status: Int,
        durationMs: Long,
        tenant: String? = null,
    ) {
        val count = increment("http_request", "$route:$status")
        logger.info(
            "event=http_request requestId={} tenant={} method={} route={} status={} durationMs={} count={}",
            requestId,
            tenant.orEmpty(),
            method,
            route,
            status,
            durationMs,
            count,
        )
    }

    fun record(
        event: String,
        outcome: String,
        requestId: String? = null,
        status: Int? = null,
        detail: String? = null,
    ) {
        val count = increment(event, outcome)
        val safeDetail = LogRedaction.redact(detail).takeIf { it.isNotBlank() }
        val message = "event={} outcome={} requestId={} status={} count={} detail={}"
        if (outcome == "failure" || outcome == "rate_limit") {
            logger.warn(
                message,
                event,
                outcome,
                requestId.orEmpty(),
                status ?: 0,
                count,
                safeDetail.orEmpty(),
            )
        } else {
            logger.info(
                message,
                event,
                outcome,
                requestId.orEmpty(),
                status ?: 0,
                count,
                safeDetail.orEmpty(),
            )
        }
    }

    fun snapshot(): Map<String, Long> = counters.mapValues { it.value.get() }

    private fun increment(event: String, outcome: String): Long =
        counters.computeIfAbsent("$event.$outcome") { AtomicLong(0) }.incrementAndGet()
}
