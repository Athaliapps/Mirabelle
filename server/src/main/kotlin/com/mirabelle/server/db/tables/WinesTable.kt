package com.mirabelle.server.db.tables

import org.jetbrains.exposed.v1.core.Table

/**
 * Stores all wine data in a single flat table.
 *
 * DESIGN DECISION: Why not separate tables for organoleptic scores? Because each wine has exactly
 * one set of 5 scores, and they're always loaded together. Normalizing them into a separate table
 * would add a JOIN for zero benefit. Keep it simple.
 *
 * The `type` column is a string rather than an enum because Exposed's enum support varies across
 * database engines. Using a string with application-level validation is more portable.
 */
object WinesTable : Table("wines") {
    // ── Identity ──
    val id = varchar("id", 36) // UUID string, same pattern as recipes

    // ── Basic info ──
    val name = varchar("name", 255) // e.g. "Riesling Grand Cru Schlossberg"
    val producer = varchar("producer", 255) // e.g. "Domaine Weinbach"
    val region = varchar("region", 100) // e.g. "Alsace"
    val country = varchar("country", 100) // e.g. "France"
    val type = varchar("type", 50) // "red", "white", "rose", or "sparkling"
    val vintage = varchar("vintage", 10) // "2019" or "NV" for non-vintage
    val rating = integer("rating").nullable() // null means the wine is still "to test"
    val color = varchar("color", 7) // hex color for the type dot, e.g. "#7a1818"
    val imageId = varchar("image_id", 36).references(ImagesTable.id).nullable()

    // ── Organoleptic profile (0–5 each) ──
    // These are the 5 axes of the pentagon radar chart
    val acidity = integer("acidity")
    val tannin = integer("tannin") // typically 0 for white wines
    val body = integer("body")
    val fruit = integer("fruit")
    val finish = integer("finish")

    // ── Tasting notes (free text) ──
    // Using text() instead of varchar() because these can be long paragraphs
    val nose = text("nose") // e.g. "Cherry, tobacco, leather"
    val palate = text("palate") // e.g. "Full-bodied, velvety tannins"
    val pairings = text("pairings") // e.g. "Grilled lamb, aged cheese"
    val notes = text("notes") // free-form tasting diary

    override val primaryKey = PrimaryKey(id)
}
