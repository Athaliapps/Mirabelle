package com.mirabelle.shared.dto

import kotlinx.serialization.Serializable

/**
 * Represents a wine in JSON communication between server and client.
 *
 * This class is used by BOTH the Ktor server (when serializing responses) and the Compose app (when
 * deserializing responses). That's the beauty of having it in the :shared module — one definition,
 * zero drift.
 */
@Serializable
data class WineDto(
    val id: String = "", // empty when creating (server generates it)
    val name: String,
    val producer: String,
    val region: String,
    val country: String,
    val type: String, // "red", "white", "rose", or "sparkling"
    val vintage: String, // "2019" or "NV" for non-vintage
    val rating: Int? = null, // null means the wine is still "to test"
    val color: String, // hex color for the type dot, e.g. "#7a1818"
    val organo: OrganolepticDto,
    val nose: String,
    val palate: String,
    val pairings: String,
    val notes: String,
    val image: ImageDto? = null,
)

@Serializable
data class WineMutationDto(
    val id: String = "",
    val name: String,
    val producer: String,
    val region: String,
    val country: String,
    val type: String,
    val vintage: String,
    val rating: Int? = null,
    val color: String,
    val organo: OrganolepticDto,
    val nose: String,
    val palate: String,
    val pairings: String,
    val notes: String,
    val image: ImageRefDto? = null,
)

fun WineDto.toMutationDto(): WineMutationDto =
    WineMutationDto(
        id = id,
        name = name,
        producer = producer,
        region = region,
        country = country,
        type = type,
        vintage = vintage,
        rating = rating,
        color = color,
        organo = organo,
        nose = nose,
        palate = palate,
        pairings = pairings,
        notes = notes,
        image = image?.let { ImageRefDto(imageId = it.id) },
    )
