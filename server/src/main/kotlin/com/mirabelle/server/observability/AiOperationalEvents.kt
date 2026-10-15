package com.mirabelle.server.observability

import com.mirabelle.server.ai.WineEnrichmentServiceException
import io.ktor.http.HttpStatusCode

internal fun OperationalEvents.recordAiFailure(
    event: String,
    requestId: String?,
    exception: WineEnrichmentServiceException,
) {
    record(
        event = event,
        outcome =
            if (exception.status == HttpStatusCode.TooManyRequests) "rate_limit" else "failure",
        requestId = requestId,
        status = exception.status.value,
        detail = exception.message,
    )
}
