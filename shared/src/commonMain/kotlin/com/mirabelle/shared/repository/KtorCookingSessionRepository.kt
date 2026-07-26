package com.mirabelle.shared.repository

import com.mirabelle.shared.dto.CookingSessionDto
import com.mirabelle.shared.dto.CookingSessionSourceDto
import com.mirabelle.shared.dto.StartCookingSessionRequestDto
import com.mirabelle.shared.dto.UpdateCookingProgressRequestDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

class KtorCookingSessionRepository(
    private val httpClient: HttpClient,
    private val baseUrl: String,
) : CookingSessionRepository {
    override suspend fun startSession(request: StartCookingSessionRequestDto): CookingSessionDto =
        httpClient
            .post("$baseUrl/api/cooking-sessions") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
            .body()

    override suspend fun getSession(id: String): CookingSessionDto =
        httpClient.get("$baseUrl/api/cooking-sessions/$id").body()

    override suspend fun getActiveSession(source: CookingSessionSourceDto): CookingSessionDto =
        httpClient
            .get("$baseUrl/api/cooking-sessions/active") {
                parameter("sourceType", source.sourceType)
                parameter("sourceId", source.sourceId)
            }
            .body()

    override suspend fun updateSession(
        id: String,
        request: UpdateCookingProgressRequestDto,
    ): CookingSessionDto =
        httpClient
            .put("$baseUrl/api/cooking-sessions/$id") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
            .body()

    override suspend fun deleteSession(id: String) {
        httpClient.delete("$baseUrl/api/cooking-sessions/$id")
    }
}

interface CookingSessionRepository {
    suspend fun startSession(request: StartCookingSessionRequestDto): CookingSessionDto

    suspend fun getSession(id: String): CookingSessionDto

    suspend fun getActiveSession(source: CookingSessionSourceDto): CookingSessionDto

    suspend fun updateSession(
        id: String,
        request: UpdateCookingProgressRequestDto,
    ): CookingSessionDto

    suspend fun deleteSession(id: String)
}

private val CookingSessionSourceDto.sourceType: String
    get() =
        when (this) {
            is CookingSessionSourceDto.Recipe -> "recipe"
            is CookingSessionSourceDto.Dinner -> "dinner"
        }

private val CookingSessionSourceDto.sourceId: String
    get() =
        when (this) {
            is CookingSessionSourceDto.Recipe -> recipeId
            is CookingSessionSourceDto.Dinner -> dinnerId
        }
