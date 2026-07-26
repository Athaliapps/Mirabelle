package com.mirabelle.server.db.dao

import com.mirabelle.server.db.tables.CookingSessionsTable
import com.mirabelle.shared.dto.CookingRecipeSessionDto
import com.mirabelle.shared.dto.CookingSessionDto
import com.mirabelle.shared.dto.CookingSessionSourceDto
import com.mirabelle.shared.dto.CookingTimerDto
import com.mirabelle.shared.dto.CookingTimerStatusDto
import com.mirabelle.shared.dto.DinnerCourseDto
import com.mirabelle.shared.dto.StartCookingSessionRequestDto
import com.mirabelle.shared.dto.UpdateCookingProgressRequestDto
import com.mirabelle.shared.usecase.ParseCookingTimersUseCase
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

class CookingSessionDao(
    private val recipeDao: RecipeDao,
    private val dinnerDao: DinnerDao,
    private val parseCookingTimers: ParseCookingTimersUseCase = ParseCookingTimersUseCase(),
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun startOrResume(request: StartCookingSessionRequestDto): CookingSessionDto = transaction {
        val source = request.source.parts()
        val servings = resolveServings(request)
        val now = Instant.now().toString()
        val activeRow =
            CookingSessionsTable.selectAll()
                .where {
                    (CookingSessionsTable.sourceType eq source.type) and
                        (CookingSessionsTable.sourceId eq source.id) and
                        CookingSessionsTable.completedAt.isNull()
                }
                .firstOrNull()

        if (activeRow != null) {
            val id = activeRow[CookingSessionsTable.id]
            CookingSessionsTable.update({ CookingSessionsTable.id eq id }) {
                it[CookingSessionsTable.servings] = servings
                it[updatedAt] = now
            }
            return@transaction getByIdInTx(id) ?: error("Cooking session source not found")
        }

        val id = UUID.randomUUID().toString()
        CookingSessionsTable.insert {
            it[CookingSessionsTable.id] = id
            it[sourceType] = source.type
            it[sourceId] = source.id
            it[CookingSessionsTable.servings] = servings
            it[activeRecipeIndex] = 0
            it[activeStepIndex] = 0
            it[progressJson] = json.encodeToString(emptyProgress())
            it[startedAt] = now
            it[updatedAt] = now
            it[completedAt] = null
        }
        getByIdInTx(id) ?: error("Cooking session source not found")
    }

    fun getById(id: String): CookingSessionDto? = transaction { getByIdInTx(id) }

    fun getActive(sourceType: String, sourceId: String): CookingSessionDto? = transaction {
        CookingSessionsTable.selectAll()
            .where {
                (CookingSessionsTable.sourceType eq sourceType) and
                    (CookingSessionsTable.sourceId eq sourceId) and
                    CookingSessionsTable.completedAt.isNull()
            }
            .firstOrNull()
            ?.let { rowToDto(it) }
    }

    fun update(id: String, request: UpdateCookingProgressRequestDto): CookingSessionDto? =
        transaction {
            val row =
                CookingSessionsTable.selectAll()
                    .where { CookingSessionsTable.id eq id }
                    .firstOrNull() ?: return@transaction null
            val previousProgress = row.progress()
            val now = Instant.now().toString()
            val normalized = request.normalized(previousProgress, now)
            CookingSessionsTable.update({ CookingSessionsTable.id eq id }) {
                it[activeRecipeIndex] = normalized.activeRecipeIndex.coerceAtLeast(0)
                it[activeStepIndex] = normalized.activeStepIndex.coerceAtLeast(0)
                it[progressJson] = json.encodeToString(normalized)
                it[updatedAt] = now
                it[completedAt] = normalized.completedAt?.let { now }
            }
            getByIdInTx(id)
        }

    fun delete(id: String): Boolean = transaction {
        CookingSessionsTable.deleteWhere { CookingSessionsTable.id eq id } > 0
    }

    fun deleteForRecipe(recipeId: String) {
        transaction {
            CookingSessionsTable.deleteWhere {
                (sourceType eq SourceType.Recipe.value) and (sourceId eq recipeId)
            }
        }
    }

    fun deleteForDinner(dinnerId: String) {
        transaction {
            CookingSessionsTable.deleteWhere {
                (sourceType eq SourceType.Dinner.value) and (sourceId eq dinnerId)
            }
        }
    }

    private fun getByIdInTx(id: String): CookingSessionDto? =
        CookingSessionsTable.selectAll()
            .where { CookingSessionsTable.id eq id }
            .firstOrNull()
            ?.let { rowToDto(it) }

    private fun rowToDto(row: ResultRow): CookingSessionDto? {
        val sourceType = row[CookingSessionsTable.sourceType]
        val sourceId = row[CookingSessionsTable.sourceId]
        val source =
            when (sourceType) {
                SourceType.Recipe.value -> CookingSessionSourceDto.Recipe(sourceId)
                SourceType.Dinner.value -> CookingSessionSourceDto.Dinner(sourceId)
                else -> return null
            }
        val progress = row.progress()
        val recipeSessions =
            buildRecipeSessions(source, row[CookingSessionsTable.servings], progress)
        val activeRecipeIndex =
            row[CookingSessionsTable.activeRecipeIndex].coerceInIndex(recipeSessions.size)
        val activeStepIndex =
            row[CookingSessionsTable.activeStepIndex].coerceInIndex(
                recipeSessions.getOrNull(activeRecipeIndex)?.let { session ->
                    recipeDao.getById(session.recipeId)?.steps?.size
                } ?: 0
            )
        return CookingSessionDto(
            id = row[CookingSessionsTable.id],
            source = source,
            servings = row[CookingSessionsTable.servings],
            recipeSessions = recipeSessions,
            activeRecipeIndex = activeRecipeIndex,
            activeStepIndex = activeStepIndex,
            startedAt = row[CookingSessionsTable.startedAt],
            updatedAt = row[CookingSessionsTable.updatedAt],
            completedAt = row[CookingSessionsTable.completedAt],
        )
    }

    private fun buildRecipeSessions(
        source: CookingSessionSourceDto,
        servings: Int,
        progress: UpdateCookingProgressRequestDto,
    ): List<CookingRecipeSessionDto> =
        when (source) {
            is CookingSessionSourceDto.Recipe -> {
                val recipe = recipeDao.getById(source.recipeId)
                if (recipe == null) {
                    emptyList()
                } else {
                    listOf(recipe.toCookingSession(servings, course = null, progress = progress))
                }
            }
            is CookingSessionSourceDto.Dinner -> {
                val dinner = dinnerDao.getById(source.dinnerId)
                if (dinner == null) {
                    emptyList()
                } else {
                    dinner.courses
                        .sortedBy { it.position }
                        .map { course ->
                            course.recipe.toCookingSession(
                                servings = servings,
                                course = course,
                                progress = progress,
                            )
                        }
                }
            }
        }

    private fun com.mirabelle.shared.dto.RecipeDto.toCookingSession(
        servings: Int,
        course: DinnerCourseDto?,
        progress: UpdateCookingProgressRequestDto,
    ): CookingRecipeSessionDto {
        val baseTimers = parseCookingTimers(id, steps.map { it.text })
        val savedTimers = progress.timers.filter { it.recipeId == id }.associateBy { it.id }
        return CookingRecipeSessionDto(
            recipeId = id,
            recipeName = name,
            coursePosition = course?.position,
            servings = servings,
            checkedIngredients = progress.checkedIngredients[id].orEmpty(),
            completedSteps = progress.completedSteps[id].orEmpty(),
            timers = baseTimers.map { timer -> savedTimers[timer.id]?.mergeWith(timer) ?: timer },
            pairedWineIds =
                course
                    ?.let { (it.wines + listOfNotNull(it.wine)).map { wine -> wine.id }.distinct() }
                    .orEmpty(),
            pairedDrinkIds = course?.drinks?.map { it.id }.orEmpty(),
        )
    }

    private fun CookingTimerDto.mergeWith(base: CookingTimerDto): CookingTimerDto =
        copy(
                recipeId = base.recipeId,
                stepIndex = base.stepIndex,
                label = base.label,
                durationSeconds = base.durationSeconds,
            )
            .withElapsed()

    private fun CookingTimerDto.withElapsed(): CookingTimerDto {
        if (status != CookingTimerStatusDto.Running || updatedAt.isNullOrBlank()) return this
        val updated = runCatching { Instant.parse(updatedAt) }.getOrNull() ?: return this
        val elapsed = Duration.between(updated, Instant.now()).seconds.toInt().coerceAtLeast(0)
        val remaining = (remainingSeconds - elapsed).coerceAtLeast(0)
        return if (remaining == 0) {
            copy(remainingSeconds = 0, status = CookingTimerStatusDto.Completed)
        } else {
            copy(remainingSeconds = remaining)
        }
    }

    private fun UpdateCookingProgressRequestDto.normalized(
        previous: UpdateCookingProgressRequestDto,
        now: String,
    ): UpdateCookingProgressRequestDto {
        val previousTimers = previous.timers.associateBy { it.id }
        return copy(
            timers =
                timers.map { timer ->
                    val previousTimer = previousTimers[timer.id]
                    when (timer.status) {
                        CookingTimerStatusDto.Pending ->
                            timer.copy(
                                remainingSeconds = timer.durationSeconds,
                                startedAt = null,
                                updatedAt = now,
                            )
                        CookingTimerStatusDto.Running ->
                            timer.copy(
                                startedAt = timer.startedAt ?: previousTimer?.startedAt ?: now,
                                updatedAt = now,
                            )
                        CookingTimerStatusDto.Paused ->
                            timer.copy(
                                startedAt = timer.startedAt ?: previousTimer?.startedAt,
                                updatedAt = now,
                            )
                        CookingTimerStatusDto.Completed ->
                            timer.copy(
                                remainingSeconds = 0,
                                startedAt = timer.startedAt ?: previousTimer?.startedAt,
                                updatedAt = now,
                            )
                    }
                }
        )
    }

    private fun resolveServings(request: StartCookingSessionRequestDto): Int =
        when (val source = request.source) {
            is CookingSessionSourceDto.Recipe -> {
                recipeDao.getById(source.recipeId)
                    ?: throw IllegalArgumentException("Recipe not found: ${source.recipeId}")
                request.servings.coerceAtLeast(1)
            }
            is CookingSessionSourceDto.Dinner -> {
                val dinner =
                    dinnerDao.getById(source.dinnerId)
                        ?: throw IllegalArgumentException("Dinner not found: ${source.dinnerId}")
                dinner.servings.coerceAtLeast(1)
            }
        }

    private fun ResultRow.progress(): UpdateCookingProgressRequestDto =
        runCatching {
                json.decodeFromString<UpdateCookingProgressRequestDto>(
                    this[CookingSessionsTable.progressJson]
                )
            }
            .getOrElse { emptyProgress() }

    private fun CookingSessionSourceDto.parts(): SourceParts =
        when (this) {
            is CookingSessionSourceDto.Recipe -> SourceParts(SourceType.Recipe.value, recipeId)
            is CookingSessionSourceDto.Dinner -> SourceParts(SourceType.Dinner.value, dinnerId)
        }

    private fun Int.coerceInIndex(size: Int): Int = if (size <= 0) 0 else coerceIn(0, size - 1)

    private fun emptyProgress(): UpdateCookingProgressRequestDto =
        UpdateCookingProgressRequestDto(activeRecipeIndex = 0, activeStepIndex = 0)

    private data class SourceParts(val type: String, val id: String)

    private enum class SourceType(val value: String) {
        Recipe("recipe"),
        Dinner("dinner"),
    }
}
