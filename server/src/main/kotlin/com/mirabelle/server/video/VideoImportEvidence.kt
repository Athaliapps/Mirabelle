package com.mirabelle.server.video

import com.mirabelle.shared.dto.VideoImportRequestDto
import com.mirabelle.shared.repository.withoutIsolatedMeasurements

class VideoImportFailure(val code: String) : RuntimeException(code)

internal fun VideoImportRequestDto.validated(maxDurationSeconds: Int): VideoImportRequestDto {
    require(requestId.matches(Regex("[A-Za-z0-9_-]{8,80}"))) { "invalid_request_id" }
    require(language.matches(Regex("[a-zA-Z-]{2,16}"))) { "invalid_language" }
    require(url.length <= 2048) { "invalid_url" }
    val link = if (url.isBlank()) "" else VideoUrls.normalize(url)
    if (
        segments.size > 2000 ||
            pastedText.orEmpty().length + segments.sumOf { it.text.length.toLong() } > 100_000
    )
        throw VideoImportFailure("source_too_large")
    val duration = durationSeconds
    if (segments.isNotEmpty() || duration != null) {
        if (duration == null || !duration.isFinite() || duration <= 0)
            throw VideoImportFailure("duration_unavailable")
        if (duration > maxDurationSeconds) throw VideoImportFailure("video_too_long")
        for (segment in segments) {
            val offset = segment.offsetMs
            if (
                segment.text.isBlank() ||
                    (segment.kind != "speech" && segment.kind != "visual") ||
                    (offset != null && (offset < 0 || offset / 1000.0 > duration))
            )
                throw VideoImportFailure("invalid_segment")
        }
    }
    return copy(url = link, segments = segments.withoutIsolatedMeasurements())
}

internal fun VideoImportRequestDto.requireEvidence() {
    if (pastedText.isNullOrBlank() && segments.isEmpty())
        throw VideoImportFailure("source_required")
}
