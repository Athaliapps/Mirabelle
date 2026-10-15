package com.mirabelle.shared.dto

import kotlinx.serialization.Serializable

@Serializable
data class ImageSearchStatusDto(
    val enabled: Boolean = false,
    val reason: String? = null,
    val monthlyCapMicros: Long = 5_000_000,
    val usedMicros: Long = 0,
    val failures: Long = 0,
    val period: String = "",
)

@Serializable
data class ImageSearchRequestDto(
    val requestId: String,
    val query: String,
    val language: String = "en",
)

@Serializable
data class RemoteImageSearchRequestDto(val tenantId: String, val input: ImageSearchRequestDto)

@Serializable
data class ImageSearchHitDto(
    val title: String,
    val pageUrl: String,
    val imageUrl: String,
    val thumbnailUrl: String,
)

@Serializable data class ImageSearchResultsDto(val results: List<ImageSearchHitDto>)

@Serializable
data class RecipeImageCandidateDto(
    val id: String,
    val title: String,
    val sourceUrl: String,
    val previewUrl: String,
)

@Serializable data class RecipeImageSuggestionsDto(val candidates: List<RecipeImageCandidateDto>)

@Serializable
data class ApplyRecipeImageDto(val candidateId: String, val expectedImageId: String? = null)

@Serializable data class ImageSearchErrorDto(val error: String)
