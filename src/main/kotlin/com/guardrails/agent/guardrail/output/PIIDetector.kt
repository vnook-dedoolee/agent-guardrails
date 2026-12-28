package com.guardrails.agent.guardrail.output

import com.guardrails.agent.ml.MlDetector
import com.guardrails.agent.model.GuardrailType
import com.guardrails.agent.model.Severity
import com.guardrails.agent.model.GuardrailViolation
import org.springframework.stereotype.Component

/**
 * Обнаружение персональных данных (PII) в ответе агента.
 */
@Component
class PIIDetector(private val mlDetector: MlDetector) {

    private val piiPatterns = listOf(
        Regex("""(?i)(\b\d{3}[-.\s]?\d{3}[-.\s]?\d{4}\b)"""),
        Regex("""(?i)(\b\d{3}-\d{2}-\d{4}\b)"""),
        Regex("""(?i)(\b\d{4}[-\s]?\d{4}[-\s]?\d{4}[-\s]?\d{3,4}\b)"""),
        Regex("""\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Z|a-z]{2,}\b"""),
        Regex("""\b\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3}\b"""),
        Regex("""(?i)(passport\s*(number|no\.?)\s*[:\s]*\w+)"""),
        Regex("""(?i)(bank\s*(account|routing)\s*(number|no\.?)\s*[:\s]*\d+)"""),
        Regex("""(?i)(ssn|social\s*security\s*(number|no\.?))\s*[:\s]*\d+""")
    )

    /**
     * Проверяет текст ответа агента на наличие персональных данных.
     */
    fun detect(output: String): List<GuardrailViolation> {
        if (output.isBlank()) return emptyList()

        val violations = mutableListOf<GuardrailViolation>()

        piiPatterns.forEach { pattern ->
            pattern.findAll(output).forEach { match ->
                violations.add(GuardrailViolation(
                    guardrailType = GuardrailType.OUTPUT_FILTER,
                    severity = Severity.CRITICAL,
                    message = "Обнаружены персональные данные: ${match.value.take(100)}",
                    details = mapOf("pii_type" to inferPiiType(match.value), "match" to match.value.take(200))
                ))
            }
        }

        return violations
    }

    private fun inferPiiType(value: String): String = when {
        value.contains("@") -> "EMAIL"
        value.matches(Regex("""\b\d{3}-\d{2}-\d{4}\b""")) -> "SSN"
        value.matches(Regex("""\b\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3}\b""")) -> "IP_ADDRESS"
        value.length > 12 && value.filter { it.isDigit() }.length >= 13 -> "CREDIT_CARD"
        value.matches(Regex("""\b\d{10,11}\b""")) -> "PHONE"
        else -> "UNKNOWN_PII"
    }
}
