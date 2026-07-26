package com.mirabelle.shared.repository

import com.mirabelle.shared.dto.UpdateUserSettingsDto
import com.mirabelle.shared.dto.UserSettingsDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

interface UserSettingsRepository {
    suspend fun getSettings(): UserSettingsDto

    suspend fun updateSettings(settings: UpdateUserSettingsDto): UserSettingsDto
}

class KtorUserSettingsRepository(private val httpClient: HttpClient, private val baseUrl: String) :
    UserSettingsRepository {
    private val json = Json {
        prettyPrint = true
        isLenient = true
        ignoreUnknownKeys = true
    }

    override suspend fun getSettings(): UserSettingsDto {
        val response = httpClient.get("$baseUrl/api/user-settings")
        val bytes: ByteArray = response.body()
        return json.decodeFromString(bytes.decodeToString())
    }

    override suspend fun updateSettings(settings: UpdateUserSettingsDto): UserSettingsDto {
        val response =
            httpClient.put("$baseUrl/api/user-settings") {
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(settings))
            }
        val bytes: ByteArray = response.body()
        return json.decodeFromString(bytes.decodeToString())
    }
}
