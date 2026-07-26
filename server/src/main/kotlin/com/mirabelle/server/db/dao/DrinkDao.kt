package com.mirabelle.server.db.dao

import com.mirabelle.server.db.tables.DrinksTable
import com.mirabelle.server.images.ImageStorage
import com.mirabelle.shared.dto.DrinkDto
import com.mirabelle.shared.dto.DrinkMutationDto
import java.util.UUID
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

class DrinkDao(private val imageStorage: ImageStorage) {
    private val media = MediaResolver(imageStorage)

    fun getAll(sort: String? = null): List<DrinkDto> = transaction {
        val query = DrinksTable.selectAll()
        when (sort) {
            "rating" ->
                query.orderBy(
                    DrinksTable.rating to SortOrder.DESC,
                    DrinksTable.name to SortOrder.ASC,
                )
            "origin" ->
                query.orderBy(
                    DrinksTable.origin to SortOrder.ASC,
                    DrinksTable.name to SortOrder.ASC,
                )
            else ->
                query.orderBy(
                    DrinksTable.category to SortOrder.ASC,
                    DrinksTable.name to SortOrder.ASC,
                )
        }
        query.map(::rowToDto)
    }

    fun getById(id: String): DrinkDto? = transaction {
        DrinksTable.selectAll().where { DrinksTable.id eq id }.firstOrNull()?.let(::rowToDto)
    }

    fun insert(dto: DrinkMutationDto): DrinkDto = transaction {
        val newId = UUID.randomUUID().toString()
        insertWithIdInCurrentTransaction(newId, dto)
    }

    fun upsert(id: String, dto: DrinkMutationDto): DrinkDto = transaction {
        val exists = DrinksTable.selectAll().where { DrinksTable.id eq id }.any()
        if (exists) {
            updateInCurrentTransaction(id, dto) ?: error("Drink not found: $id")
        } else {
            insertWithIdInCurrentTransaction(id, dto)
        }
    }

    private fun insertWithIdInCurrentTransaction(id: String, dto: DrinkMutationDto): DrinkDto {
        val imageId = media.resolve(dto.image)

        DrinksTable.insert {
            it[DrinksTable.id] = id
            it[name] = dto.name
            it[producer] = dto.producer
            it[category] = dto.category
            it[origin] = dto.origin
            it[abv] = dto.abv
            it[rating] = dto.rating
            it[pairings] = dto.pairings
            it[notes] = dto.notes
            it[DrinksTable.imageId] = imageId
        }

        return getByIdInCurrentTransaction(id)!!
    }

    fun update(id: String, dto: DrinkMutationDto): DrinkDto? = transaction {
        updateInCurrentTransaction(id, dto)
    }

    private fun updateInCurrentTransaction(id: String, dto: DrinkMutationDto): DrinkDto? {
        val current =
            DrinksTable.selectAll().where { DrinksTable.id eq id }.firstOrNull() ?: return null
        val oldImageId = current[DrinksTable.imageId]
        val newImageId = media.resolve(dto.image)

        val updated =
            DrinksTable.update({ DrinksTable.id eq id }) {
                it[name] = dto.name
                it[producer] = dto.producer
                it[category] = dto.category
                it[origin] = dto.origin
                it[abv] = dto.abv
                it[rating] = dto.rating
                it[pairings] = dto.pairings
                it[notes] = dto.notes
                it[imageId] = newImageId
            }
        if (updated == 0) return null
        if (oldImageId != null && oldImageId != newImageId) media.delete(oldImageId)

        return getByIdInCurrentTransaction(id)
    }

    fun delete(id: String): Boolean = transaction {
        val imageId =
            DrinksTable.selectAll()
                .where { DrinksTable.id eq id }
                .firstOrNull()
                ?.get(DrinksTable.imageId)
        val deleted = DrinksTable.deleteWhere { DrinksTable.id eq id } > 0
        if (deleted && imageId != null) media.delete(imageId)
        deleted
    }

    private fun getByIdInCurrentTransaction(id: String): DrinkDto? =
        DrinksTable.selectAll().where { DrinksTable.id eq id }.firstOrNull()?.let(::rowToDto)

    private fun rowToDto(row: ResultRow): DrinkDto =
        DrinkDto(
            id = row[DrinksTable.id],
            name = row[DrinksTable.name],
            producer = row[DrinksTable.producer],
            category = row[DrinksTable.category],
            origin = row[DrinksTable.origin],
            abv = row[DrinksTable.abv],
            rating = row[DrinksTable.rating],
            pairings = row[DrinksTable.pairings],
            notes = row[DrinksTable.notes],
            image = row[DrinksTable.imageId]?.let(media::toDto),
        )
}
