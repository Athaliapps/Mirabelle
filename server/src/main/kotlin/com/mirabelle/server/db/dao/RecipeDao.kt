package com.mirabelle.server.db.dao

import com.mirabelle.server.db.tables.*
import com.mirabelle.server.images.ImageStorage
import com.mirabelle.shared.dto.RecipeDto
import com.mirabelle.shared.dto.RecipeIngredientDto
import com.mirabelle.shared.dto.RecipeMutationDto
import com.mirabelle.shared.dto.RecipeStepDto
import java.util.UUID
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.jdbc.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

class RecipeDao(private val imageStorage: ImageStorage) {
    private val media = MediaResolver(imageStorage)

    fun getAll(query: String? = null): List<RecipeDto> = transaction {
        var recipesQuery = RecipesTable.selectAll()

        if (!query.isNullOrBlank()) {
            val pattern = "%${query.lowercase()}%"
            recipesQuery = recipesQuery.where { RecipesTable.name.lowerCase() like pattern }
        }

        recipesQuery.map { rowToRecipeDto(it) }
    }

    fun getById(id: String): RecipeDto? = transaction {
        RecipesTable.selectAll()
            .where { RecipesTable.id eq id }
            .firstOrNull()
            ?.let { rowToRecipeDto(it) }
    }

    fun insert(dto: RecipeMutationDto): RecipeDto = transaction {
        val newId = UUID.randomUUID().toString()
        insertWithIdInCurrentTransaction(newId, dto)
    }

    fun upsert(id: String, dto: RecipeMutationDto): RecipeDto = transaction {
        val exists = RecipesTable.selectAll().where { RecipesTable.id eq id }.any()
        if (exists) {
            updateInCurrentTransaction(id, dto) ?: error("Recipe not found: $id")
        } else {
            insertWithIdInCurrentTransaction(id, dto)
        }
    }

    private fun insertWithIdInCurrentTransaction(id: String, dto: RecipeMutationDto): RecipeDto {
        val imageId = media.resolve(dto.image)

        RecipesTable.insert {
            it[RecipesTable.id] = id
            it[name] = dto.name
            it[time] = dto.time
            it[servings] = dto.servings
            it[rating] = dto.rating
            it[RecipesTable.imageId] = imageId
            it[winePairingNotes] = dto.winePairingNotes
            it[sourceUrl] = dto.sourceUrl
            it[imageSourceUrl] = dto.imageSourceUrl
            it[imageOriginalUrl] = dto.imageOriginalUrl
        }

        replaceIngredients(recipeId = id, ingredients = dto.ingredients)
        replaceSteps(recipeId = id, steps = dto.steps)

        return getByIdInCurrentTransaction(id)!!
    }

    fun update(id: String, dto: RecipeMutationDto): RecipeDto? = transaction {
        updateInCurrentTransaction(id, dto)
    }

    private fun updateInCurrentTransaction(id: String, dto: RecipeMutationDto): RecipeDto? {
        RecipesTable.selectAll().where { RecipesTable.id eq id }.firstOrNull() ?: return null
        val oldImageIds = linkedRecipeImageIds(id)
        val newImageId = media.resolve(dto.image)

        RecipesTable.update({ RecipesTable.id eq id }) {
            it[name] = dto.name
            it[time] = dto.time
            it[servings] = dto.servings
            it[rating] = dto.rating
            it[imageId] = newImageId
            it[winePairingNotes] = dto.winePairingNotes
            it[sourceUrl] = dto.sourceUrl
            it[imageSourceUrl] = dto.imageSourceUrl
            it[imageOriginalUrl] = dto.imageOriginalUrl
        }

        RecipeIngredientsTable.deleteWhere { recipeId eq id }
        deleteSteps(recipeId = id)
        replaceIngredients(recipeId = id, ingredients = dto.ingredients)
        replaceSteps(recipeId = id, steps = dto.steps)

        val keptImageIds = linkedRecipeImageIds(id)
        media.deleteReplaced(oldImageIds, keptImageIds)
        return getByIdInCurrentTransaction(id)
    }

    fun attachMissingCover(
        id: String,
        image: com.mirabelle.shared.dto.ImageDto,
        pageUrl: String,
        originalUrl: String,
    ): Boolean = replaceCover(id, image, pageUrl, originalUrl, null)

    fun replaceCover(
        id: String,
        image: com.mirabelle.shared.dto.ImageDto,
        pageUrl: String,
        originalUrl: String,
        expectedImageId: String?,
    ): Boolean = transaction {
        RecipesTable.update({
            (RecipesTable.id eq id) and
                (if (expectedImageId == null) RecipesTable.imageId.isNull()
                else RecipesTable.imageId eq expectedImageId)
        }) {
            it[imageId] = image.id
            it[imageSourceUrl] = pageUrl
            it[imageOriginalUrl] = originalUrl
        } == 1
    }

    fun delete(id: String): Boolean = transaction {
        val imageIds = linkedRecipeImageIds(id)
        RecipeIngredientsTable.deleteWhere { recipeId eq id }
        deleteSteps(recipeId = id)
        val deletedCount = RecipesTable.deleteWhere { RecipesTable.id eq id }
        if (deletedCount > 0) media.deleteAll(imageIds)
        deletedCount > 0
    }

    private fun replaceIngredients(recipeId: String, ingredients: List<RecipeIngredientDto>) {
        ingredients.forEachIndexed { index, ing ->
            RecipeIngredientsTable.insert {
                it[id] = UUID.randomUUID().toString()
                it[RecipeIngredientsTable.recipeId] = recipeId
                it[ingredientId] = resolveIngredientId(ing)
                it[qty] = ing.qty
                it[unit] = ing.unit
                it[sortOrder] = index
            }
        }
    }

    private fun replaceSteps(
        recipeId: String,
        steps: List<com.mirabelle.shared.dto.RecipeStepMutationDto>,
    ) {
        steps.forEachIndexed { index, step ->
            val stepId = UUID.randomUUID().toString()
            StepsTable.insert {
                it[id] = stepId
                it[StepsTable.recipeId] = recipeId
                it[stepNumber] = index + 1
                it[text] = step.text
            }
            step.images.forEachIndexed { imageIndex, ref ->
                val imageId = media.resolve(ref)
                StepImagesTable.insert {
                    it[StepImagesTable.stepId] = stepId
                    it[StepImagesTable.imageId] = imageId ?: error("Step image ref resolved empty")
                    it[sortOrder] = imageIndex
                }
            }
        }
    }

    private fun deleteSteps(recipeId: String) {
        val stepIds =
            StepsTable.select(StepsTable.id)
                .where { StepsTable.recipeId eq recipeId }
                .map { it[StepsTable.id] }
        if (stepIds.isNotEmpty()) {
            StepImagesTable.deleteWhere { stepId inList stepIds }
        }
        StepsTable.deleteWhere { StepsTable.recipeId eq recipeId }
    }

    private fun linkedRecipeImageIds(recipeId: String): Set<String> {
        val cover =
            RecipesTable.selectAll()
                .where { RecipesTable.id eq recipeId }
                .firstOrNull()
                ?.get(RecipesTable.imageId)
        val stepIds =
            StepsTable.selectAll()
                .where { StepsTable.recipeId eq recipeId }
                .map { it[StepsTable.id] }
        val stepImages =
            if (stepIds.isEmpty()) {
                emptyList()
            } else {
                StepImagesTable.selectAll()
                    .where { StepImagesTable.stepId inList stepIds }
                    .map { it[StepImagesTable.imageId] }
            }
        return (listOfNotNull(cover) + stepImages).toSet()
    }

    private fun getByIdInCurrentTransaction(id: String): RecipeDto? =
        RecipesTable.selectAll()
            .where { RecipesTable.id eq id }
            .firstOrNull()
            ?.let { rowToRecipeDto(it) }

    private fun rowToRecipeDto(row: ResultRow): RecipeDto {
        val recipeId = row[RecipesTable.id]

        val ingredients =
            RecipeIngredientsTable.selectAll()
                .where { RecipeIngredientsTable.recipeId eq recipeId }
                .orderBy(RecipeIngredientsTable.sortOrder)
                .map { ingRow ->
                    val ingredientId = ingRow[RecipeIngredientsTable.ingredientId]
                    val ingredientName =
                        IngredientsTable.selectAll()
                            .where { IngredientsTable.id eq ingredientId }
                            .first()[IngredientsTable.name]

                    RecipeIngredientDto(
                        ingredientId = ingredientId,
                        qty = ingRow[RecipeIngredientsTable.qty],
                        unit = ingRow[RecipeIngredientsTable.unit],
                        name = ingredientName,
                    )
                }

        val steps =
            StepsTable.selectAll()
                .where { StepsTable.recipeId eq recipeId }
                .orderBy(StepsTable.stepNumber)
                .map { stepRow ->
                    val stepId = stepRow[StepsTable.id]
                    RecipeStepDto(
                        text = stepRow[StepsTable.text],
                        images =
                            StepImagesTable.selectAll()
                                .where { StepImagesTable.stepId eq stepId }
                                .orderBy(StepImagesTable.sortOrder)
                                .map { media.toDto(it[StepImagesTable.imageId]) },
                    )
                }

        return RecipeDto(
            id = recipeId,
            name = row[RecipesTable.name],
            time = row[RecipesTable.time],
            servings = row[RecipesTable.servings],
            rating = row[RecipesTable.rating],
            image = row[RecipesTable.imageId]?.let(media::toDto),
            winePairingNotes = row[RecipesTable.winePairingNotes],
            sourceUrl = row[RecipesTable.sourceUrl],
            imageSourceUrl = row[RecipesTable.imageSourceUrl],
            imageOriginalUrl = row[RecipesTable.imageOriginalUrl],
            ingredients = ingredients,
            steps = steps,
        )
    }

    private fun resolveIngredientId(ingredient: RecipeIngredientDto): String {
        ingredient.ingredientId
            ?.takeIf { it.isNotBlank() }
            ?.let { id ->
                val exists = IngredientsTable.selectAll().where { IngredientsTable.id eq id }.any()
                if (exists) return id
                throw IllegalArgumentException("Ingredient not found: $id")
            }

        val normalizedName = IngredientNames.normalize(ingredient.name)
        val aliasId =
            IngredientAliasesTable.selectAll()
                .where { IngredientAliasesTable.normalizedName eq normalizedName }
                .firstOrNull()
                ?.get(IngredientAliasesTable.ingredientId)

        if (aliasId != null) return aliasId

        val existingId =
            IngredientsTable.selectAll()
                .where { IngredientsTable.normalizedName eq normalizedName }
                .firstOrNull()
                ?.get(IngredientsTable.id)

        if (existingId != null) return existingId

        val newId = UUID.randomUUID().toString()
        IngredientsTable.insert {
            it[id] = newId
            it[name] = ingredient.name.trim()
            it[IngredientsTable.normalizedName] = normalizedName
        }
        return newId
    }
}
