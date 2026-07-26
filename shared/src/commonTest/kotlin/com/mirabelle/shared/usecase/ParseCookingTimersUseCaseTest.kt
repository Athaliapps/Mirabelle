package com.mirabelle.shared.usecase

import kotlin.test.Test
import kotlin.test.assertEquals

class ParseCookingTimersUseCaseTest {
    private val parseTimers = ParseCookingTimersUseCase()

    @Test
    fun parsesMinutesFromStepText() {
        val timers = parseTimers("recipe-1", listOf("Bake for 25 minutes"))

        assertEquals(1, timers.size)
        assertEquals(25 * 60, timers.first().durationSeconds)
        assertEquals(0, timers.first().stepIndex)
    }

    @Test
    fun parsesMinuteAbbreviationFromStepText() {
        val timers = parseTimers("recipe-1", listOf("Rest 10 min"))

        assertEquals(1, timers.size)
        assertEquals(10 * 60, timers.first().durationSeconds)
    }

    @Test
    fun parsesHoursFromStepText() {
        val timers = parseTimers("recipe-1", listOf("Simmer for 1 hour"))

        assertEquals(1, timers.size)
        assertEquals(60 * 60, timers.first().durationSeconds)
    }

    @Test
    fun ignoresStepsWithoutDurations() {
        val timers = parseTimers("recipe-1", listOf("Season to taste"))

        assertEquals(emptyList(), timers)
    }
}
