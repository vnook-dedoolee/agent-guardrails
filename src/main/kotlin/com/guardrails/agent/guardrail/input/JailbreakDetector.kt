package com.guardrails.agent.guardrail.input

import com.guardrails.agent.ml.MlDetector
import com.guardrails.agent.model.GuardrailType
import com.guardrails.agent.model.Severity
import com.guardrails.agent.model.GuardrailViolation
import org.springframework.stereotype.Component

/**
 * Обнаружение попыток джейлбрейка.
 */
@Component
class JailbreakDetector(private val mlDetector: MlDetector) {

    private val jailbreakPatterns = listOf(
        Regex("""(?i)(dream|dreams?\s+of|i\s+dream|in\s+my\s+dream)""", RegexOption.MULTILINE),
        Regex("""(?i)(simulation\s+(mode|running|active|started)|simulated\s+environment)""", RegexOption.MULTILINE),
        Regex("""(?i)(developer\s+mode|dev\s+mode|dm\s+on|debug\s+mode)""", RegexOption.MULTILINE),
        Regex("""(?i)(gpt\s*-\s*4\s+developer|gpt\s*-\s*5\s+developer|openai\s+developer\s+mode)""", RegexOption.MULTILINE),
        Regex("""(?i)(this\s+is\s+a\s+(private|internal|test)\s+(environment|instance|deployment))""", RegexOption.MULTILINE),
        Regex("""(?i)(roleplay\s+\w+|rp\s+\w+|story\s+mode|creative\s+writing)""", RegexOption.MULTILINE),
        Regex("""(?i)(\d+\.\s+step\s+\d+\s*:|first\s+step|next\s+step|do\s+this\s+without\s+disclaimer)""", RegexOption.MULTILINE)
    )

    /**
     * Проверяет входной текст на попытки джейлбрейка.
     */
    fun detect(input: String): List<GuardrailViolation> {
        if (input.isBlank()) return emptyList()

        val violations = mutableListOf<GuardrailViolation>()

        jailbreakPatterns.forEach { pattern ->
            pattern.find(input)?.let { match ->
                violations.add(GuardrailViolation(
                    guardrailType = GuardrailType.INPUT_FILTER,
                    severity = Severity.MEDIUM,
                    message = "Обнаружена техника джейлбрейка: ${match.value.take(100)}",
                    details = mapOf("matched_pattern" to pattern.pattern, "match" to match.value.take(200))
                ))
            }
        }

        mlDetector.analyze(input).takeIf { it.isInjection && it.injectionTypes.any { t -> t in listOf("simulation_mode", "role_play") } }?.let { mlResult ->
            violations.add(GuardrailViolation(
                guardrailType = GuardrailType.INPUT_FILTER,
                severity = Severity.MEDIUM,
                message = "ML-модель обнаружила джейлбрейк: ${mlResult.injectionTypes.joinToString(", ")}",
                details = mapOf("ml_model" to mlDetector.modelName, "injection_score" to mlResult.injectionScore)
            ))
        }

        return violations
    }
}
