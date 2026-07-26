package com.mirabelle.server.db.dao

import com.mirabelle.server.db.tables.RecipeMeasurementTokensTable
import com.mirabelle.server.importer.DefaultMeasurementTokens
import com.mirabelle.shared.dto.MeasurementTokenDto
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

class RecipeImportSettingsDao {
    fun ensureDefaultMeasurementTokens() = transaction {
        DefaultMeasurementTokens.values.forEach { token ->
            RecipeMeasurementTokensTable.insertIgnore {
                it[RecipeMeasurementTokensTable.token] = token.normalizeToken()
                it[isDefault] = true
            }
        }
    }

    fun measurementTokens(): List<MeasurementTokenDto> = transaction {
        RecipeMeasurementTokensTable.selectAll()
            .orderBy(RecipeMeasurementTokensTable.token.lowerCase())
            .map {
                MeasurementTokenDto(
                    token = it[RecipeMeasurementTokensTable.token],
                    isDefault = it[RecipeMeasurementTokensTable.isDefault],
                )
            }
    }

    fun addMeasurementToken(token: String): MeasurementTokenDto = transaction {
        val normalized = token.normalizeToken()
        require(normalized.isNotBlank()) { "Measurement token is required" }
        require(normalized.length <= 64) { "Measurement token is too long" }
        RecipeMeasurementTokensTable.insertIgnore {
            it[RecipeMeasurementTokensTable.token] = normalized
            it[isDefault] = false
        }
        MeasurementTokenDto(token = normalized, isDefault = false)
    }

    fun deleteMeasurementToken(token: String) = transaction {
        val normalized = token.normalizeToken()
        val deleted =
            RecipeMeasurementTokensTable.deleteWhere {
                (RecipeMeasurementTokensTable.token eq normalized) and
                    (RecipeMeasurementTokensTable.isDefault eq false)
            }
        require(deleted > 0) { "Custom measurement token not found" }
    }

    fun measurementTokenValues(): Set<String> = transaction {
        RecipeMeasurementTokensTable.selectAll()
            .map { it[RecipeMeasurementTokensTable.token].normalizeToken() }
            .toSet()
    }

    private fun String.normalizeToken(): String = trim().trimEnd('.', ',').lowercase()
}
