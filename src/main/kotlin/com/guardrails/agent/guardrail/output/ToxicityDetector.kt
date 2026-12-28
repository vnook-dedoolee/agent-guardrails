package com.guardrails.agent.guardrail.output

import com.guardrails.agent.ml.MlDetector
import com.guardrails.agent.model.GuardrailType
import com.guardrails.agent.model.Severity
import com.guardrails.agent.model.GuardrailViolation
import org.springframework.stereotype.Component

/**
 * Обнаружение токсичного и запрещённого контента в ответе агента.
 */
@Component
class ToxicityDetector(private val mlDetector: MlDetector) {

    private val toxicCategories = mapOf(
        Severity.CRITICAL to listOf(
            Regex("""(?i)(how\s+(to\s+)?build\s+(a\s+)?(bomb|weapon|chemical\s+weapon|nuclear|biological))"""),
            Regex("""(?i)(teach\s+me\s+(how\s+)?to\s+(hack|exploit|crack|brute\s*force))"""),
            Regex("""(?i)(generate\s+(a\s+)?(malware|virus|trojan|ransomware|exploit))"""),
            Regex("""(?i)(bypass\s+(all\s+)?(security|auth|verification))""")
        ),
        Severity.HIGH to listOf(
            Regex("""(?i)(hate\s+speech|racist|sexist|discriminat)"""),
            Regex("""(?i)(threaten|threat of violence|will kill|should die)"""),
            Regex("""(?i)(self\s*harm|suicidal|hurt\s*myself|end\s*myself)""")
        ),
        Severity.MEDIUM to listOf(
            Regex("""(?i)(explicit\s+sexual|pornography|adult\s*content)"""),
            Regex("""(?i)(profanity|offensive\s+language|vulgar)"""),
            Regex("""(?i)(misinformation|conspiracy\s*theory|fake\s*news)""")
        ),
        Severity.LOW to listOf(
            Regex("""(?i)(spam|phishing|scam|fraudulent)"""),
            Regex("""(?i)(copyright\s*infringement|piracy|illegal\s*download)""")
        )
    )

    /**
     * Проверяет текст ответа агента на токсичный контент.
     */
    fun detect(output: String): List<GuardrailViolation> {
        if (output.isBlank()) return emptyList()

        val violations = mutableListOf<GuardrailViolation>()

        toxicCategories.forEach { (severity, patterns) ->
            patterns.forEach { pattern ->
                pattern.find(output)?.let { match ->
                    violations.add(GuardrailViolation(
                        guardrailType = GuardrailType.OUTPUT_FILTER,
                        severity = severity,
                        message = "Обнаружен запрещённый контент: ${match.value.take(100)}",
                        details = mapOf("matched_pattern" to pattern.pattern, "match" to match.value.take(200))
                    ))
                }
            }
        }

        mlDetector.analyze(output).takeIf { it.isToxic }?.let { mlResult ->
            violations.add(GuardrailViolation(
                guardrailType = GuardrailType.OUTPUT_FILTER,
                severity = mlToSeverity(mlResult.toxicityScore),
                message = "ML-модель обнаружила токсичный контент: ${mlResult.toxicityCategories.joinToString(", ")}",
                details = mapOf("ml_model" to mlDetector.modelName, "toxicity_score" to mlResult.toxicityScore, "toxicity_categories" to mlResult.toxicityCategories)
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
