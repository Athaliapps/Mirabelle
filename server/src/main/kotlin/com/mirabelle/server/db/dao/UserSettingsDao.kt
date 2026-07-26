package com.mirabelle.server.db.dao

import com.mirabelle.server.db.tables.UserSettingsTable
import com.mirabelle.shared.dto.UserSettingsDto
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

class UserSettingsDao {
    fun get(subject: String): UserSettingsDto = transaction {
        UserSettingsTable.selectAll()
            .where { UserSettingsTable.userSubject eq subject }
            .firstOrNull()
            ?.let { UserSettingsDto(language = coerceLanguage(it[UserSettingsTable.language])) }
            ?: UserSettingsDto(language = DEFAULT_LANGUAGE)
    }

    fun save(subject: String, language: String): UserSettingsDto = transaction {
        val normalized = normalizeLanguage(language)
        val now = System.currentTimeMillis() / 1000
        val updated =
            UserSettingsTable.update({ UserSettingsTable.userSubject eq subject }) {
                it[UserSettingsTable.language] = normalized
                it[updatedAt] = now
            }
        if (updated == 0) {
            UserSettingsTable.insert {
                it[userSubject] = subject
                it[UserSettingsTable.language] = normalized
                it[updatedAt] = now
            }
        }
        UserSettingsDto(language = normalized)
    }

    private fun normalizeLanguage(language: String): String {
        val normalized = language.toLanguageCode()
        require(normalized in SUPPORTED_LANGUAGES) { "Unsupported language: $language" }
        return normalized
    }

    private fun coerceLanguage(language: String): String =
        language.toLanguageCode().takeIf { it in SUPPORTED_LANGUAGES } ?: DEFAULT_LANGUAGE

    private fun String.toLanguageCode(): String = trim().lowercase().substringBefore("-")

    private companion object {
        const val DEFAULT_LANGUAGE = "en"
        val SUPPORTED_LANGUAGES = setOf("en", "fr", "es")
    }
}
