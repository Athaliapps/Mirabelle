package com.mirabelle.shared.repository

import com.mirabelle.shared.dto.MergeRequestDto
import com.mirabelle.shared.dto.MergedShoppingListDto
import com.mirabelle.shared.dto.SelectedCocktailDto
import com.mirabelle.shared.dto.SelectedRecipeDto
import com.mirabelle.shared.dto.SelectedWineDto
import com.mirabelle.shared.dto.ShoppingStateDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.json.Json

class KtorShoppingRepository(private val httpClient: HttpClient, private val baseUrl: String) :
    ShoppingRepository {
    private val json = Json {
        prettyPrint = true
        isLenient = true
        ignoreUnknownKeys = true
    }

    override suspend fun mergeSelections(
        recipes: List<SelectedRecipeDto>,
        cocktails: List<SelectedCocktailDto>,
        wines: List<SelectedWineDto>,
    ): MergedShoppingListDto {
        val response =
            httpClient.post("$baseUrl/api/shopping/merge") {
                contentType(ContentType.Application.Json)
                setBody(
                    json.encodeToString(
                        MergeRequestDto(recipes = recipes, cocktails = cocktails, wines = wines)
                    )
                )
            }
        val bytes: ByteArray = response.body()
        return json.decodeFromString(bytes.decodeToString())
    }

    override suspend fun getState(): ShoppingStateDto {
        val response = httpClient.get("$baseUrl/api/shopping/state")
        val bytes: ByteArray = response.body()
        return json.decodeFromString(bytes.decodeToString())
    }

    override suspend fun saveState(state: ShoppingStateDto): ShoppingStateDto {
        val response =
            httpClient.put("$baseUrl/api/shopping/state") {
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(state))
            }
        val bytes: ByteArray = response.body()
        return json.decodeFromString(bytes.decodeToString())
    }
}

interface ShoppingRepository {
    suspend fun mergeSelections(
        recipes: List<SelectedRecipeDto>,
        cocktails: List<SelectedCocktailDto> = emptyList(),
        wines: List<SelectedWineDto>,
    ): MergedShoppingListDto

    suspend fun getState(): ShoppingStateDto

    suspend fun saveState(state: ShoppingStateDto): ShoppingStateDto
}
