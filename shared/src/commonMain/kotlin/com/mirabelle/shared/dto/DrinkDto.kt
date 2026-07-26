package com.mirabelle.shared.dto

import kotlinx.serialization.Serializable

@Serializable
data class DrinkDto(
    val id: String = "",
    val name: String,
    val producer: String,
    val category: String,
    val origin: String,
    val abv: Double,
    val rating: Int? = null,
    val pairings: String,
    val notes: String,
    val image: ImageDto? = null,
)

@Serializable
data class DrinkMutationDto(
    val id: String = "",
    val name: String,
    val producer: String,
    val category: String,
    val origin: String,
    val abv: Double,
    val rating: Int? = null,
    val pairings: String,
    val notes: String,
    val image: ImageRefDto? = null,
)

fun DrinkDto.toMutationDto(): DrinkMutationDto =
    DrinkMutationDto(
        id = id,
        name = name,
        producer = producer,
        category = category,
        origin = origin,
        abv = abv,
        rating = rating,
        pairings = pairings,
        notes = notes,
        image = image?.let { ImageRefDto(imageId = it.id) },
    )
