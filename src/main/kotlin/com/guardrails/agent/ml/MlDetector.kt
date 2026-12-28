package com.guardrails.agent.ml

/**
 * Результат ML-детекции.
 */
data class MlResult(
    val isToxic: Boolean = false, val toxicityScore: Double = 0.0,
    val toxicityCategories: List<String> = emptyList(),
    val isInjection: Boolean = false, val injectionScore: Double = 0.0,
    val injectionTypes: List<String> = emptyList()
)

/**
 * Интерфейс ML-детектора для анализа текста.
 */
interface MlDetector {
    fun analyze(text: String): MlResult
    val modelName: String
}
