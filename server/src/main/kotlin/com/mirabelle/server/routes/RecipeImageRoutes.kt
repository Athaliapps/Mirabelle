package com.mirabelle.server.routes

import com.mirabelle.server.images.*
import com.mirabelle.shared.dto.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.CancellationException

fun Route.recipeImageRoutes(service: RecipeImageSearchService) {
    suspend fun ApplicationCall.handle(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: ImageSearchFailure) {
            respond(HttpStatusCode.fromValue(e.status), ImageSearchErrorDto(e.code))
        } catch (e: IllegalArgumentException) {
            respond(HttpStatusCode.BadRequest, ImageSearchErrorDto("invalid_image"))
        } catch (e: Exception) {
            respond(HttpStatusCode.BadGateway, ImageSearchErrorDto("image_search_unavailable"))
        }
    }
    get("/api/recipe-images/status") { call.handle { call.respond(service.status()) } }
    post("/api/recipes/{id}/image-suggestions") {
        call.handle {
            call.respond(service.search(requireNotNull(call.parameters["id"]), call.receive()))
        }
    }
    post("/api/recipes/{id}/cover") {
        call.handle {
            val input = call.receive<ApplyRecipeImageDto>()
            call.respond(
                service.apply(
                    requireNotNull(call.parameters["id"]),
                    input.candidateId,
                    input.expectedImageId,
                )
            )
        }
    }
    post("/api/recipe-images/import-cover") {
        call.handle {
            call.respond(service.importCover(call.receive<ApplyRecipeImageDto>().candidateId))
        }
    }
    get("/api/recipe-images/candidates/{id}/preview") {
        call.handle {
            val image = service.preview(requireNotNull(call.parameters["id"]))
            call.response.header(HttpHeaders.CacheControl, "no-store")
            val type =
                when {
                    image.bytes[0] == 0x89.toByte() -> ContentType.Image.PNG
                    image.bytes[0] == 0xff.toByte() -> ContentType.Image.JPEG
                    else -> ContentType.parse("image/webp")
                }
            call.respondBytes(image.bytes, type)
        }
    }
}
