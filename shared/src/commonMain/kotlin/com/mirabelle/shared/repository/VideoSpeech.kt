package com.mirabelle.shared.repository

import com.mirabelle.shared.dto.VideoTranscriptSegmentDto

private val isolatedMeasure =
    Regex(
        """[\s.,\d¼½¾/]+(?:kgs?|g|gr|grams?|grammes?|mg|oz|lbs?|ml|cl|l|cups?|tsp|tbsp|minutes?|min|°[cf]?)[.!?\s]*""",
        RegexOption.IGNORE_CASE,
    )

// A lone weight without speech context can come from ambient kitchen sounds.
fun List<VideoTranscriptSegmentDto>.withoutIsolatedMeasurements(): List<VideoTranscriptSegmentDto> {
    if (any { it.kind == "speech" && it.text.isNotBlank() && !isolatedMeasure.matches(it.text) })
        return this
    return filterNot { it.kind == "speech" && isolatedMeasure.matches(it.text) }
}
