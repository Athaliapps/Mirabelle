package com.mirabelle.shared.dto

import kotlinx.serialization.Serializable

/**
 * The 5-axis organoleptic profile for the radar chart.
 *
 * "Organoleptic" means "relating to the senses" — it's how wine professionals describe what a wine
 * tastes like.
 *
 * Each value is 0–5 where:
 * - 0 = absent/negligible
 * - 1 = very low
 * - 2 = low
 * - 3 = medium
 * - 4 = high
 * - 5 = very high
 */
@Serializable
data class OrganolepticDto(
    val acidity: Int, // how sour/tart the wine tastes
    val tannin: Int, // that dry, gripping sensation (usually 0 for whites)
    val body: Int, // weight/richness in the mouth (light vs full)
    val fruit: Int, // intensity of fruit flavors
    val finish: Int, // how long the flavor lingers after swallowing
)
