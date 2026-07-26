package com.mirabelle.server.db.dao

import com.mirabelle.server.db.tables.WinesTable
import com.mirabelle.server.images.ImageStorage
import com.mirabelle.shared.dto.OrganolepticDto
import com.mirabelle.shared.dto.WineDto
import com.mirabelle.shared.dto.WineMutationDto
import java.util.UUID
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.jdbc.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

class WineDao(private val imageStorage: ImageStorage) {
    private val media = MediaResolver(imageStorage)

    fun getAll(sort: String? = null): List<WineDto> = transaction {
        val query = WinesTable.selectAll()

        when (sort) {
            "type" ->
                query.orderBy(WinesTable.type to SortOrder.ASC, WinesTable.name to SortOrder.ASC)
            "vintage" ->
                query.orderBy(
                    WinesTable.vintage to SortOrder.DESC,
                    WinesTable.name to SortOrder.ASC,
                )
            "rating" ->
                query.orderBy(WinesTable.rating to SortOrder.DESC, WinesTable.name to SortOrder.ASC)
            else ->
                query.orderBy(WinesTable.region to SortOrder.ASC, WinesTable.name to SortOrder.ASC)
        }

        query.map { rowToWineDto(it) }
    }

    fun getById(id: String): WineDto? = transaction {
        WinesTable.selectAll().where { WinesTable.id eq id }.firstOrNull()?.let { rowToWineDto(it) }
    }

    fun insert(dto: WineMutationDto): WineDto = transaction {
        val newId = UUID.randomUUID().toString()
        insertWithIdInCurrentTransaction(newId, dto)
    }

    fun upsert(id: String, dto: WineMutationDto): WineDto = transaction {
        val exists = WinesTable.selectAll().where { WinesTable.id eq id }.any()
        if (exists) {
            updateInCurrentTransaction(id, dto) ?: error("Wine not found: $id")
        } else {
            insertWithIdInCurrentTransaction(id, dto)
        }
    }

    private fun insertWithIdInCurrentTransaction(id: String, dto: WineMutationDto): WineDto {
        val imageId = media.resolve(dto.image)

        WinesTable.insert {
            it[WinesTable.id] = id
            it[name] = dto.name
            it[producer] = dto.producer
            it[region] = dto.region
            it[country] = dto.country
            it[type] = dto.type
            it[vintage] = dto.vintage
            it[rating] = dto.rating
            it[color] = dto.color
            it[WinesTable.imageId] = imageId
            it[acidity] = dto.organo.acidity
            it[tannin] = dto.organo.tannin
            it[body] = dto.organo.body
            it[fruit] = dto.organo.fruit
            it[finish] = dto.organo.finish
            it[nose] = dto.nose
            it[palate] = dto.palate
            it[pairings] = dto.pairings
            it[notes] = dto.notes
        }

        return getByIdInCurrentTransaction(id)!!
    }

    fun update(id: String, dto: WineMutationDto): WineDto? = transaction {
        updateInCurrentTransaction(id, dto)
    }

    private fun updateInCurrentTransaction(id: String, dto: WineMutationDto): WineDto? {
        val current =
            WinesTable.selectAll().where { WinesTable.id eq id }.firstOrNull() ?: return null
        val oldImageId = current[WinesTable.imageId]
        val newImageId = media.resolve(dto.image)

        val updated =
            WinesTable.update({ WinesTable.id eq id }) {
                it[name] = dto.name
                it[producer] = dto.producer
                it[region] = dto.region
                it[country] = dto.country
                it[type] = dto.type
                it[vintage] = dto.vintage
                it[rating] = dto.rating
                it[color] = dto.color
                it[imageId] = newImageId
                it[acidity] = dto.organo.acidity
                it[tannin] = dto.organo.tannin
                it[body] = dto.organo.body
                it[fruit] = dto.organo.fruit
                it[finish] = dto.organo.finish
                it[nose] = dto.nose
                it[palate] = dto.palate
                it[pairings] = dto.pairings
                it[notes] = dto.notes
            }
        if (updated == 0) return null
        if (oldImageId != null && oldImageId != newImageId) media.delete(oldImageId)

        return getByIdInCurrentTransaction(id)
    }

    fun delete(id: String): Boolean = transaction {
        val imageId =
            WinesTable.selectAll()
                .where { WinesTable.id eq id }
                .firstOrNull()
                ?.get(WinesTable.imageId)
        val deleted = WinesTable.deleteWhere { WinesTable.id eq id } > 0
        if (deleted && imageId != null) media.delete(imageId)
        deleted
    }

    private fun getByIdInCurrentTransaction(id: String): WineDto? =
        WinesTable.selectAll().where { WinesTable.id eq id }.firstOrNull()?.let { rowToWineDto(it) }

    private fun rowToWineDto(row: ResultRow): WineDto =
        WineDto(
            id = row[WinesTable.id],
            name = row[WinesTable.name],
            producer = row[WinesTable.producer],
            region = row[WinesTable.region],
            country = row[WinesTable.country],
            type = row[WinesTable.type],
            vintage = row[WinesTable.vintage],
            rating = row[WinesTable.rating],
            color = row[WinesTable.color],
            organo =
                OrganolepticDto(
                    acidity = row[WinesTable.acidity],
                    tannin = row[WinesTable.tannin],
                    body = row[WinesTable.body],
                    fruit = row[WinesTable.fruit],
                    finish = row[WinesTable.finish],
                ),
            nose = row[WinesTable.nose],
            palate = row[WinesTable.palate],
            pairings = row[WinesTable.pairings],
            notes = row[WinesTable.notes],
            image = row[WinesTable.imageId]?.let(media::toDto),
        )
}
