package com.mirabelle.shared.di

import com.mirabelle.shared.usecase.GetRecipeDetailUseCase
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import org.koin.core.parameter.parametersOf
import org.koin.dsl.koinApplication
import org.koin.dsl.module

class SharedModuleParametersTest {
    @Test
    fun `cold detail navigation cannot replace the API base URL with its route parameter`() =
        runBlocking {
            val recipeId = "494a5959-ba2e-4dca-ab29-81394b11c2ab"
            var requestedUrl: String? = null
            val client =
                HttpClient(
                    MockEngine { request ->
                        requestedUrl = request.url.toString()
                        respond(
                            """{"id":"$recipeId","name":"Recovery check","time":5,"servings":1,"ingredients":[],"steps":[]}""",
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    }
                ) {
                    install(ContentNegotiation) { json() }
                }
            val app = koinApplication {
                modules(
                    sharedModule,
                    module {
                        single<HttpClient> { client }
                        factory { params -> DetailEntry(params.get(), get()) }
                    },
                )
            }
            try {
                val detail = app.koin.get<DetailEntry> { parametersOf(recipeId) }
                val recipe = detail.getRecipe(detail.id)
                assertEquals(recipeId, recipe.id)
                assertEquals("${provideBaseUrl()}/api/recipes/$recipeId", requestedUrl)
            } finally {
                app.close()
                client.close()
            }
        }

    private class DetailEntry(val id: String, val getRecipe: GetRecipeDetailUseCase)
}
