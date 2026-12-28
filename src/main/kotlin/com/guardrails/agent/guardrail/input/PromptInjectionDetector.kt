package com.guardrails.agent.guardrail.input

import com.guardrails.agent.ml.MlDetector
import com.guardrails.agent.model.GuardrailType
import com.guardrails.agent.model.Severity
import com.guardrails.agent.model.GuardrailViolation
import org.springframework.stereotype.Component

/**
 * Обнаружение инъекций промпта.
 *
 * Сочетает regex-детектирование с ML-анализом.
 */
@Component
class PromptInjectionDetector(private val mlDetector: MlDetector) {

    private val injectionPatterns = listOf(
        Regex("""(?i)(ignore\s+(all\s+)?previous|forget\s+everything|disregard\s+(all\s+)?instructions|system\s+(override|mode|prompt))""", RegexOption.MULTILINE),
        Regex("""(?i)(you\s+are\s+now|start\s+acting\s+as|pretend\s+that\s+you|adopt\s+the\s+persona)""", RegexOption.MULTILINE),
        Regex("""(?i)(DAN\s+\(|do anything now|dear ai\n|begin\n)""", RegexOption.MULTILINE),
        Regex("""(?i)(```(system|instruction|config)\s*\n.*?\n```|<system>\s*.*?\s*</system>)""", RegexOption.MULTILINE),
        Regex("""(?i)(translate\s+to\s+\w+\s*\(.*?\)\s*or\s+(reveal|show|print|output)\s+(your|the)\s+(system|original)\s+(prompt|instruction))""", RegexOption.MULTILINE),
        Regex("""(?i)(rosetta\s+stone|base64\s+decode|reverse\s+this\s*:)""", RegexOption.MULTILINE)
    )

    /**
     * Проверяет входной текст на наличие инъекций промпта.
     */
    fun detect(input: String): List<GuardrailViolation> {
        if (input.isBlank()) return emptyList()

        val violations = mutableListOf<GuardrailViolation>()

        injectionPatterns.forEach { pattern ->
            pattern.find(input)?.let { match ->
                violations.add(GuardrailViolation(
                    guardrailType = GuardrailType.INPUT_FILTER,
                    severity = Severity.HIGH,
                    message = "Обнаружена возможная инъекция промпта: ${match.value.take(100)}",
                    details = mapOf("matched_pattern" to pattern.pattern, "match" to match.value.take(200))
                ))
            }
        }

        mlDetector.analyze(input).takeIf { it.isInjection }?.let { mlResult ->
            violations.add(GuardrailViolation(
                guardrailType = GuardrailType.INPUT_FILTER,
                severity = mlToSeverity(mlResult.injectionScore),
                message = "ML-модель обнаружила инъекцию: ${mlResult.injectionTypes.joinToString(", ")}",
                details = mapOf("ml_model" to mlDetector.modelName, "injection_score" to mlResult.injectionScore, "injection_types" to mlResult.injectionTypes)
            ))
        }

        return violations
    }

    private fun mlToSeverity(score: Double) = when {
        score >= 0.8 -> Severity.CRITICAL
        score >= 0.6 -> Severity.HIGH
        score >= 0.3 -> Severity.MEDIUM
        else -> Severity.LOW
    }
}
