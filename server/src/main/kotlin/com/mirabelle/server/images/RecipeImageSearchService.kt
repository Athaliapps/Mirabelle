package com.mirabelle.server.images

import com.mirabelle.server.ai.RemoteAiGatewayClient
import com.mirabelle.server.db.dao.ImageDao
import com.mirabelle.server.db.dao.RecipeDao
import com.mirabelle.server.routes.downloadImageUpload
import com.mirabelle.shared.dto.*
import java.time.Clock
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class RecipeImageSearchService(
    private val recipes: RecipeDao,
    private val images: ImageDao,
    private val storage: ImageStorage,
    private val remote: RemoteAiGatewayClient? = null,
    private val local: BraveImageSearch = BraveImageSearch(rowLocks = false),
    private val clock: Clock = Clock.systemUTC(),
    private val download: suspend (String) -> UploadedImagePart = ::downloadImageUpload,
) {
    private data class Candidate(val owner: String, val hit: ImageSearchHitDto, val expires: Long)

    private val candidates = linkedMapOf<String, Candidate>()

    suspend fun status(): ImageSearchStatusDto = remote?.imageSearchStatus() ?: local.status()

    suspend fun search(id: String, input: ImageSearchRequestDto): RecipeImageSuggestionsDto {
        val recipe = recipes.getById(id) ?: throw ImageSearchFailure("recipe_deleted", 404)
        val result = remote?.searchImages(input) ?: local.search("self-hosted", input)
        return RecipeImageSuggestionsDto(result.results.map { register(id, it) })
    }

    @Synchronized
    fun register(owner: String, hit: ImageSearchHitDto): RecipeImageCandidateDto {
        candidates.entries.removeIf { it.value.expires <= clock.millis() }
        if (candidates.size >= 2000) candidates.remove(candidates.keys.first())
        val id = UUID.randomUUID().toString()
        candidates[id] = Candidate(owner, hit, clock.millis() + 1_800_000)
        return RecipeImageCandidateDto(
            id,
            hit.title,
            hit.pageUrl,
            "/api/recipe-images/candidates/$id/preview",
        )
    }

    @Synchronized
    private fun candidate(id: String): Candidate =
        candidates[id]?.takeIf { it.expires > clock.millis() }
            ?: throw ImageSearchFailure("candidate_expired", 410)

    suspend fun preview(id: String): UploadedImagePart {
        val upload = download(candidate(id).hit.thumbnailUrl)
        storage.validate(upload)
        return upload
    }

    suspend fun importCover(id: String): ImageDto {
        val candidate = candidate(id)
        if (candidate.owner != IMPORT_OWNER) throw ImageSearchFailure("invalid_candidate", 400)
        return images.insert(download(candidate.hit.imageUrl))
    }

    suspend fun apply(recipeId: String, id: String, expectedImageId: String? = null): RecipeDto =
        withContext(Dispatchers.IO) {
            val candidate = candidate(id)
            if (candidate.owner != recipeId) throw ImageSearchFailure("invalid_candidate", 400)
            val existing =
                recipes.getById(recipeId) ?: throw ImageSearchFailure("recipe_deleted", 404)
            // A retry after a lost response must not create another stored image.
            if (existing.image != null) {
                if (
                    existing.imageOriginalUrl == candidate.hit.imageUrl &&
                        existing.imageSourceUrl == candidate.hit.pageUrl
                )
                    return@withContext existing
            }
            val conflict = if (expectedImageId == null) "image_already_present" else "cover_changed"
            if (existing.image?.id != expectedImageId) throw ImageSearchFailure(conflict, 409)
            val image = images.insert(download(candidate.hit.imageUrl))
            var attached = false
            try {
                attached =
                    recipes.replaceCover(
                        recipeId,
                        image,
                        candidate.hit.pageUrl,
                        candidate.hit.imageUrl,
                        expectedImageId,
                    )
                if (!attached) throw ImageSearchFailure(conflict, 409)
            } finally {
                if (!attached) images.deleteUnattached(image.id)
            }
            expectedImageId?.let { images.deleteIfUnreferenced(it) }
            recipes.getById(recipeId) ?: throw ImageSearchFailure("recipe_deleted", 404)
        }

    companion object {
        const val IMPORT_OWNER = "import"
    }
}
