package com.mirabelle.server.db.dao

import com.mirabelle.server.db.tables.CocktailIngredientsTable
import com.mirabelle.server.db.tables.CocktailStepsTable
import com.mirabelle.server.db.tables.CocktailsTable
import com.mirabelle.server.images.ImageStorage
import com.mirabelle.shared.dto.CocktailDto
import com.mirabelle.shared.dto.CocktailIngredientDto
import com.mirabelle.shared.dto.CocktailMutationDto
import com.mirabelle.shared.dto.CocktailStepDto
import java.util.UUID
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

class CocktailDao(private val imageStorage: ImageStorage) {
    private val media = MediaResolver(imageStorage)

    fun getAll(query: String? = null, sort: String? = null): List<CocktailDto> = transaction {
        val baseQuery = CocktailsTable.selectAll()
        val filtered =
            query
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?.let { term ->
                    val pattern = "%${term.lowercase()}%"
                    baseQuery.where {
                        CocktailsTable.name.lowerCase() like
                            pattern or
                            (CocktailsTable.description.lowerCase() like pattern)
                    }
                } ?: baseQuery

        when (sort) {
            "rating" ->
                filtered.orderBy(
                    CocktailsTable.rating to SortOrder.DESC,
                    CocktailsTable.name to SortOrder.ASC,
                )
            else -> filtered.orderBy(CocktailsTable.name to SortOrder.ASC)
        }

        filtered.map(::rowToDto)
    }

    fun getById(id: String): CocktailDto? = transaction { getByIdInCurrentTransaction(id) }

    fun insert(dto: CocktailMutationDto): CocktailDto = transaction {
        insertWithIdInCurrentTransaction(UUID.randomUUID().toString(), dto)
    }

    fun upsert(id: String, dto: CocktailMutationDto): CocktailDto = transaction {
        val exists = CocktailsTable.selectAll().where { CocktailsTable.id eq id }.any()
        if (exists) {
            updateInCurrentTransaction(id, dto) ?: error("Cocktail not found: $id")
        } else {
            insertWithIdInCurrentTransaction(id, dto)
        }
    }

    private fun insertWithIdInCurrentTransaction(
        id: String,
        dto: CocktailMutationDto,
    ): CocktailDto {
        val imageId = media.resolve(dto.image)
        CocktailsTable.insert {
            it[CocktailsTable.id] = id
            it[name] = dto.name
            it[description] = dto.description
            it[rating] = dto.rating
            it[notes] = dto.notes
            it[CocktailsTable.imageId] = imageId
        }
        replaceIngredients(id, dto.ingredients)
        replaceSteps(id, dto.steps)
        return getByIdInCurrentTransaction(id)!!
    }

    fun update(id: String, dto: CocktailMutationDto): CocktailDto? = transaction {
        updateInCurrentTransaction(id, dto)
    }

    private fun updateInCurrentTransaction(id: String, dto: CocktailMutationDto): CocktailDto? {
        val current =
            CocktailsTable.selectAll().where { CocktailsTable.id eq id }.firstOrNull()
                ?: return null
        val oldImageId = current[CocktailsTable.imageId]
        val newImageId = media.resolve(dto.image)
        val updated =
            CocktailsTable.update({ CocktailsTable.id eq id }) {
                it[name] = dto.name
                it[description] = dto.description
                it[rating] = dto.rating
                it[notes] = dto.notes
                it[imageId] = newImageId
            }
        if (updated == 0) return null
        replaceIngredients(id, dto.ingredients)
        replaceSteps(id, dto.steps)
        if (oldImageId != null && oldImageId != newImageId) media.delete(oldImageId)
        return getByIdInCurrentTransaction(id)
    }

    fun delete(id: String): Boolean = transaction {
        val imageId =
            CocktailsTable.selectAll()
                .where { CocktailsTable.id eq id }
                .firstOrNull()
                ?.get(CocktailsTable.imageId)
        CocktailStepsTable.deleteWhere { cocktailId eq id }
        CocktailIngredientsTable.deleteWhere { cocktailId eq id }
        val deleted = CocktailsTable.deleteWhere { CocktailsTable.id eq id } > 0
        if (deleted && imageId != null) media.delete(imageId)
        deleted
    }

    private fun replaceIngredients(cocktailId: String, ingredients: List<CocktailIngredientDto>) {
        CocktailIngredientsTable.deleteWhere { CocktailIngredientsTable.cocktailId eq cocktailId }
        ingredients.forEachIndexed { index, ingredient ->
            CocktailIngredientsTable.insert {
                it[CocktailIngredientsTable.cocktailId] = cocktailId
                it[sortOrder] = index
                it[name] = ingredient.name
                it[qty] = ingredient.qty
                it[unit] = ingredient.unit
            }
        }
    }

    private fun replaceSteps(cocktailId: String, steps: List<CocktailStepDto>) {
        CocktailStepsTable.deleteWhere { CocktailStepsTable.cocktailId eq cocktailId }
        steps.forEachIndexed { index, step ->
            CocktailStepsTable.insert {
                it[CocktailStepsTable.cocktailId] = cocktailId
                it[sortOrder] = index
                it[text] = step.text
            }
        }
    }

    private fun getByIdInCurrentTransaction(id: String): CocktailDto? =
        CocktailsTable.selectAll().where { CocktailsTable.id eq id }.firstOrNull()?.let(::rowToDto)

    private fun rowToDto(row: ResultRow): CocktailDto {
        val cocktailId = row[CocktailsTable.id]
        val ingredients =
            CocktailIngredientsTable.selectAll()
                .where { CocktailIngredientsTable.cocktailId eq cocktailId }
                .orderBy(CocktailIngredientsTable.sortOrder)
                .map {
                    CocktailIngredientDto(
                        name = it[CocktailIngredientsTable.name],
                        qty = it[CocktailIngredientsTable.qty],
                        unit = it[CocktailIngredientsTable.unit],
                    )
                }
        val steps =
            CocktailStepsTable.selectAll()
                .where { CocktailStepsTable.cocktailId eq cocktailId }
                .orderBy(CocktailStepsTable.sortOrder)
                .map { CocktailStepDto(text = it[CocktailStepsTable.text]) }
        return CocktailDto(
            id = cocktailId,
            name = row[CocktailsTable.name],
            description = row[CocktailsTable.description],
            rating = row[CocktailsTable.rating],
            notes = row[CocktailsTable.notes],
            image = row[CocktailsTable.imageId]?.let(media::toDto),
            ingredients = ingredients,
            steps = steps,
        )
    }
}
