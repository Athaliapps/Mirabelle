package com.mirabelle.shared.dto

import kotlinx.serialization.Serializable

@Serializable
data class VideoImportRequestDto(
    val requestId: String,
    val url: String,
    val language: String = "en",
    val pastedText: String? = null,
)

@Serializable
data class VideoImportCapabilitiesDto(
    val enabled: Boolean = false,
    val reason: String? = null,
    val maxDurationSeconds: Int = 1200,
)

@Serializable
data class VideoTranscriptSegmentDto(
    val text: String,
    val offsetMs: Long? = null,
    val kind: String = "speech",
)

@Serializable
data class VideoSourceDto(
    val url: String,
    val platform: String,
    val title: String = "",
    val author: String = "",
    val description: String = "",
    val durationSeconds: Double? = null,
    val language: String? = null,
    val segments: List<VideoTranscriptSegmentDto> = emptyList(),
    val descriptionRecipeComplete: Boolean = false,
)

@Serializable
data class VideoEvidenceDto(val field: String, val quote: String, val offsetMs: Long? = null)

@Serializable
data class VideoIngredientDto(val name: String, val qty: Double? = null, val unit: String = "")

@Serializable
data class VideoRecipeDraftDto(
    val name: String,
    val time: Int? = null,
    val servings: Int? = null,
    val ingredients: List<VideoIngredientDto> = emptyList(),
    val steps: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
    val evidence: List<VideoEvidenceDto> = emptyList(),
)

@Serializable
data class VideoExtractionDto(
    val recipes: List<VideoRecipeDraftDto> = emptyList(),
    val warnings: List<String> = emptyList(),
)

@Serializable
data class VideoImportJobDto(
    val id: String,
    val stage: String,
    val source: VideoSourceDto? = null,
    val result: VideoExtractionDto? = null,
    val error: String? = null,
)

@Serializable data class VideoImportErrorDto(val code: String)

/** Server-to-gateway contract; operation IDs are scoped to a tenant and import. */
@Serializable
data class VideoGatewayRequestDto(
    val tenantId: String,
    val requestId: String,
    val action: String,
    val url: String = "",
    val jobId: String? = null,
    val outcome: String? = null,
)

@Serializable
data class VideoTranscriptResultDto(
    val jobId: String? = null,
    val pending: Boolean = false,
    val language: String? = null,
    val segments: List<VideoTranscriptSegmentDto> = emptyList(),
)
