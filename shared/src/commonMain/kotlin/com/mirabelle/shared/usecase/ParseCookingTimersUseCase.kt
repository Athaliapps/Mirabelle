package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.CookingTimerDto

class ParseCookingTimersUseCase {
    operator fun invoke(recipeId: String, steps: List<String>): List<CookingTimerDto> =
        steps.flatMapIndexed { stepIndex, text ->
            timerPattern.findAll(text).mapIndexed { timerIndex, match ->
                val amount = match.groupValues[1].toDoubleOrNull() ?: 0.0
                val unit = match.groupValues[2].lowercase()
                val seconds = (amount * unit.secondsMultiplier()).toInt()
                CookingTimerDto(
                    id = "$recipeId-step-$stepIndex-timer-$timerIndex",
                    recipeId = recipeId,
                    stepIndex = stepIndex,
                    label = match.value.trim(),
                    durationSeconds = seconds,
                    remainingSeconds = seconds,
                )
            }
        }

    private fun String.secondsMultiplier(): Int =
        when {
            startsWith("hour") || startsWith("hr") || this == "h" -> 3600
            startsWith("sec") || this == "s" -> 1
            else -> 60
        }

    private companion object {
        val timerPattern =
            Regex(
                pattern =
                    """(?i)\b(\d+(?:\.\d+)?)\s*(hours?|hrs?|h|minutes?|mins?|min|m|seconds?|secs?|sec|s)\b"""
            )
    }
}
