package com.mirabelle.server.db.dao

internal object IngredientNames {
    fun normalize(name: String): String =
        name.trim().split(Regex("\\s+")).joinToString(" ").lowercase()
}
