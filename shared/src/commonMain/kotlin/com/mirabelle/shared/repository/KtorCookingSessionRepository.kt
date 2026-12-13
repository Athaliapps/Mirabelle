package com.mirabelle.shared.repository

import com.mirabelle.shared.dto.CookingSessionDto
import com.mirabelle.shared.dto.StartCookingSessionRequestDto
import com.mirabelle.shared.dto.UpdateCookingProgressRequestDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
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
}

interface CookingSessionRepository {
    suspend fun startSession(request: StartCookingSessionRequestDto): CookingSessionDto

    suspend fun updateSession(
        id: String,
        request: UpdateCookingProgressRequestDto,
    ): CookingSessionDto
}
