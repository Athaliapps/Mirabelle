package com.mirabelle.server.db.dao

import com.mirabelle.server.db.tables.DinnerCourseDrinksTable
import com.mirabelle.server.db.tables.DinnerCourseWinesTable
import com.mirabelle.server.db.tables.DinnerCoursesTable
import com.mirabelle.server.db.tables.DinnerFreeItemsTable
import com.mirabelle.server.db.tables.DinnersTable
import com.mirabelle.shared.dto.DinnerCourseDto
import com.mirabelle.shared.dto.DinnerCourseMutationDto
import com.mirabelle.shared.dto.DinnerDto
import com.mirabelle.shared.dto.DinnerFreeItemDto
import com.mirabelle.shared.dto.DinnerFreeItemKindDto
import com.mirabelle.shared.dto.DinnerMutationDto
import java.util.UUID
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

class DinnerDao(
    private val recipeDao: RecipeDao,
    private val wineDao: WineDao,
    private val drinkDao: DrinkDao,
) {

    fun getAll(query: String? = null): List<DinnerDto> = transaction {
        var dinnersQuery = DinnersTable.selectAll()
        if (!query.isNullOrBlank()) {
            val pattern = "%${query.lowercase()}%"
            dinnersQuery = dinnersQuery.where { DinnersTable.name.lowerCase() like pattern }
        }
        dinnersQuery.orderBy(DinnersTable.name to SortOrder.ASC).map { rowToDto(it) }
    }

    fun getById(id: String): DinnerDto? = transaction {
        DinnersTable.selectAll().where { DinnersTable.id eq id }.firstOrNull()?.let { rowToDto(it) }
    }

    fun insert(dto: DinnerMutationDto): DinnerDto = transaction {
        validateReferences(dto)
        val newId = UUID.randomUUID().toString()
        insertWithIdInCurrentTransaction(newId, dto)
    }

    fun upsert(id: String, dto: DinnerMutationDto): DinnerDto = transaction {
        val exists = DinnersTable.selectAll().where { DinnersTable.id eq id }.any()
        if (exists) {
            updateInCurrentTransaction(id, dto) ?: error("Dinner not found: $id")
        } else {
            validateReferences(dto)
            insertWithIdInCurrentTransaction(id, dto)
        }
    }

    private fun insertWithIdInCurrentTransaction(id: String, dto: DinnerMutationDto): DinnerDto {
        DinnersTable.insert {
            it[DinnersTable.id] = id
            it[name] = dto.name.trim()
            it[servings] = dto.servings
            it[notes] = dto.notes?.trim()?.takeIf { value -> value.isNotEmpty() }
        }
        insertCourses(id, dto)
        insertFreeItems(id, dto)
        return getByIdInTx(id)!!
    }

    fun update(id: String, dto: DinnerMutationDto): DinnerDto? = transaction {
        updateInCurrentTransaction(id, dto)
    }

    private fun updateInCurrentTransaction(id: String, dto: DinnerMutationDto): DinnerDto? {
        DinnersTable.selectAll().where { DinnersTable.id eq id }.firstOrNull() ?: return null
        validateReferences(dto)
        DinnersTable.update({ DinnersTable.id eq id }) {
            it[name] = dto.name.trim()
            it[servings] = dto.servings
            it[notes] = dto.notes?.trim()?.takeIf { value -> value.isNotEmpty() }
        }
        deleteCoursePairingsForDinner(id)
        DinnerCoursesTable.deleteWhere { dinnerId eq id }
        DinnerFreeItemsTable.deleteWhere { dinnerId eq id }
        insertCourses(id, dto)
        insertFreeItems(id, dto)
        return getByIdInTx(id)
    }

    fun delete(id: String): Boolean = transaction {
        deleteCoursePairingsForDinner(id)
        DinnerCoursesTable.deleteWhere { dinnerId eq id }
        DinnerFreeItemsTable.deleteWhere { dinnerId eq id }
        DinnersTable.deleteWhere { DinnersTable.id eq id } > 0
    }

    fun findDinnersUsingRecipe(recipeId: String): List<String> = transaction {
        val ids =
            DinnerCoursesTable.selectAll()
                .where { DinnerCoursesTable.recipeId eq recipeId }
                .map { it[DinnerCoursesTable.dinnerId] }
                .distinct()
        if (ids.isEmpty()) return@transaction emptyList()
        DinnersTable.selectAll()
            .where { DinnersTable.id inList ids }
            .map { it[DinnersTable.name] }
            .sorted()
    }

    fun findDinnersUsingWine(wineId: String): List<String> = transaction {
        val legacyIds =
            DinnerCoursesTable.selectAll()
                .where { DinnerCoursesTable.wineId eq wineId }
                .map { it[DinnerCoursesTable.dinnerId] }
        val pairedCourseIds =
            DinnerCourseWinesTable.selectAll()
                .where { DinnerCourseWinesTable.wineId eq wineId }
                .map { it[DinnerCourseWinesTable.courseId] }
        val pairedDinnerIds =
            if (pairedCourseIds.isEmpty()) {
                emptyList()
            } else {
                DinnerCoursesTable.selectAll()
                    .where { DinnerCoursesTable.id inList pairedCourseIds }
                    .map { it[DinnerCoursesTable.dinnerId] }
            }
        val ids = (legacyIds + pairedDinnerIds).distinct()
        if (ids.isEmpty()) return@transaction emptyList()
        DinnersTable.selectAll()
            .where { DinnersTable.id inList ids }
            .map { it[DinnersTable.name] }
            .sorted()
    }

    fun findDinnersUsingDrink(drinkId: String): List<String> = transaction {
        val pairedCourseIds =
            DinnerCourseDrinksTable.selectAll()
                .where { DinnerCourseDrinksTable.drinkId eq drinkId }
                .map { it[DinnerCourseDrinksTable.courseId] }
        val ids =
            if (pairedCourseIds.isEmpty()) {
                emptyList()
            } else {
                DinnerCoursesTable.selectAll()
                    .where { DinnerCoursesTable.id inList pairedCourseIds }
                    .map { it[DinnerCoursesTable.dinnerId] }
                    .distinct()
            }
        if (ids.isEmpty()) return@transaction emptyList()
        DinnersTable.selectAll()
            .where { DinnersTable.id inList ids }
            .map { it[DinnersTable.name] }
            .sorted()
    }

    private fun validateReferences(dto: DinnerMutationDto) {
        dto.courses.forEach { course ->
            recipeDao.getById(course.recipeId)
                ?: throw IllegalArgumentException("Recipe not found: ${course.recipeId}")
            course.resolvedWineIds().forEach { wineId ->
                wineDao.getById(wineId) ?: throw IllegalArgumentException("Wine not found: $wineId")
            }
            course.drinkIds.forEach { drinkId ->
                drinkDao.getById(drinkId)
                    ?: throw IllegalArgumentException("Drink not found: $drinkId")
            }
        }
    }

    private fun insertCourses(dinnerId: String, dto: DinnerMutationDto) {
        dto.courses.forEachIndexed { index, course ->
            val courseId = UUID.randomUUID().toString()
            val wineIds = course.resolvedWineIds()
            DinnerCoursesTable.insert {
                it[id] = courseId
                it[DinnerCoursesTable.dinnerId] = dinnerId
                it[recipeId] = course.recipeId
                it[wineId] = wineIds.firstOrNull()
                it[position] = index
            }
            wineIds.forEachIndexed { wineIndex, wineId ->
                DinnerCourseWinesTable.insert {
                    it[id] = UUID.randomUUID().toString()
                    it[DinnerCourseWinesTable.courseId] = courseId
                    it[DinnerCourseWinesTable.wineId] = wineId
                    it[position] = wineIndex
                }
            }
            course.drinkIds.distinct().forEachIndexed { drinkIndex, drinkId ->
                DinnerCourseDrinksTable.insert {
                    it[id] = UUID.randomUUID().toString()
                    it[DinnerCourseDrinksTable.courseId] = courseId
                    it[DinnerCourseDrinksTable.drinkId] = drinkId
                    it[position] = drinkIndex
                }
            }
        }
    }

    private fun insertFreeItems(dinnerId: String, dto: DinnerMutationDto) {
        dto.freeItems
            .filter { it.name.isNotBlank() }
            .forEachIndexed { index, item ->
                DinnerFreeItemsTable.insert {
                    it[id] = UUID.randomUUID().toString()
                    it[DinnerFreeItemsTable.dinnerId] = dinnerId
                    it[name] = item.name.trim()
                    it[kind] = item.kind.name
                    it[position] = index
                }
            }
    }

    private fun getByIdInTx(id: String): DinnerDto? =
        DinnersTable.selectAll().where { DinnersTable.id eq id }.firstOrNull()?.let { rowToDto(it) }

    private fun deleteCoursePairingsForDinner(dinnerId: String) {
        val courseIds =
            DinnerCoursesTable.selectAll()
                .where { DinnerCoursesTable.dinnerId eq dinnerId }
                .map { it[DinnerCoursesTable.id] }
        if (courseIds.isEmpty()) return
        DinnerCourseWinesTable.deleteWhere { courseId inList courseIds }
        DinnerCourseDrinksTable.deleteWhere { courseId inList courseIds }
    }

    private fun rowToDto(row: ResultRow): DinnerDto {
        val dinnerId = row[DinnersTable.id]
        val courses =
            DinnerCoursesTable.selectAll()
                .where { DinnerCoursesTable.dinnerId eq dinnerId }
                .orderBy(DinnerCoursesTable.position)
                .mapNotNull { courseRow ->
                    val recipe =
                        recipeDao.getById(courseRow[DinnerCoursesTable.recipeId])
                            ?: return@mapNotNull null
                    val courseId = courseRow[DinnerCoursesTable.id]
                    val legacyWine =
                        courseRow[DinnerCoursesTable.wineId]?.let { wineDao.getById(it) }
                    val wines =
                        (courseWines(courseId) + listOfNotNull(legacyWine)).distinctBy { it.id }
                    val drinks = courseDrinks(courseId)
                    DinnerCourseDto(
                        recipe = recipe,
                        wine = wines.firstOrNull(),
                        wines = wines,
                        drinks = drinks,
                        position = courseRow[DinnerCoursesTable.position],
                    )
                }
        val freeItems =
            DinnerFreeItemsTable.selectAll()
                .where { DinnerFreeItemsTable.dinnerId eq dinnerId }
                .orderBy(DinnerFreeItemsTable.position)
                .mapNotNull { itemRow ->
                    val kind =
                        runCatching {
                                DinnerFreeItemKindDto.valueOf(itemRow[DinnerFreeItemsTable.kind])
                            }
                            .getOrNull() ?: return@mapNotNull null
                    DinnerFreeItemDto(
                        id = itemRow[DinnerFreeItemsTable.id],
                        name = itemRow[DinnerFreeItemsTable.name],
                        kind = kind,
                        position = itemRow[DinnerFreeItemsTable.position],
                    )
                }
        return DinnerDto(
            id = dinnerId,
            name = row[DinnersTable.name],
            servings = row[DinnersTable.servings],
            notes = row[DinnersTable.notes],
            courses = courses,
            freeItems = freeItems,
        )
    }

    private fun courseWines(courseId: String) =
        DinnerCourseWinesTable.selectAll()
            .where { DinnerCourseWinesTable.courseId eq courseId }
            .orderBy(DinnerCourseWinesTable.position)
            .mapNotNull { wineDao.getById(it[DinnerCourseWinesTable.wineId]) }

    private fun courseDrinks(courseId: String) =
        DinnerCourseDrinksTable.selectAll()
            .where { DinnerCourseDrinksTable.courseId eq courseId }
            .orderBy(DinnerCourseDrinksTable.position)
            .mapNotNull { drinkDao.getById(it[DinnerCourseDrinksTable.drinkId]) }

    private fun DinnerCourseMutationDto.resolvedWineIds(): List<String> =
        (wineIds + listOfNotNull(wineId)).filter { it.isNotBlank() }.distinct()
}
