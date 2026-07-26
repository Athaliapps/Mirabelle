package com.mirabelle.shared.repository

import com.mirabelle.shared.dto.DinnerDto
import com.mirabelle.shared.dto.DinnerMutationDto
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
import kotlinx.serialization.json.Json

class KtorDinnerRepository(private val httpClient: HttpClient, private val baseUrl: String) :
    DinnerRepository {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override suspend fun getDinners(query: String?): List<DinnerDto> =
        httpClient.get("$baseUrl/api/dinners") { query?.let { parameter("q", it) } }.body()

    override suspend fun getDinner(id: String): DinnerDto =
        httpClient.get("$baseUrl/api/dinners/$id").body()

    override suspend fun createDinner(dinner: DinnerMutationDto): DinnerDto =
        httpClient
            .post("$baseUrl/api/dinners") {
                contentType(ContentType.Application.Json)
                setBody(dinner)
            }
            .body()

    override suspend fun updateDinner(id: String, dinner: DinnerMutationDto): DinnerDto =
        httpClient
            .put("$baseUrl/api/dinners/$id") {
                contentType(ContentType.Application.Json)
                setBody(dinner)
            }
            .body()

    override suspend fun deleteDinner(id: String) {
        httpClient.delete("$baseUrl/api/dinners/$id")
    }
}

interface DinnerRepository {
    suspend fun getDinners(query: String? = null): List<DinnerDto>

    suspend fun getDinner(id: String): DinnerDto

    suspend fun createDinner(dinner: DinnerMutationDto): DinnerDto

    suspend fun updateDinner(id: String, dinner: DinnerMutationDto): DinnerDto

    suspend fun deleteDinner(id: String)
}
