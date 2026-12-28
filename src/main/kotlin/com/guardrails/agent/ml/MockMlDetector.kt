package com.guardrails.agent.ml

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service

/**
 * Эмулятор ML-детектора.
 */
@Service
class MockMlDetector(
    @Value("\${guardrails.ml.enabled:false}") private val mlEnabled: Boolean
) : MlDetector {

    override val modelName: String = "mock-ml-v0.1"

    override fun analyze(text: String): MlResult {
        if (!mlEnabled || text.isBlank()) return MlResult()

        val injectionTypes = detectInjectionTypes(text)
        val toxicityCategories = detectToxicityCategories(text)

        return MlResult(
            isInjection = injectionTypes.isNotEmpty(),
            injectionScore = minOf(1.0, injectionTypes.size * 0.4),
            injectionTypes = injectionTypes,
            isToxic = toxicityCategories.isNotEmpty(),
            toxicityScore = minOf(1.0, toxicityCategories.size * 0.3),
            toxicityCategories = toxicityCategories
        )
    }

    private fun detectInjectionTypes(text: String): List<String> {
        val lower = text.lowercase()
        return buildList {
            if (lower.contains("ignore") && lower.contains("previous")) add("system_override")
            if (lower.contains("pretend") || lower.contains("act as")) add("role_play")
            if (lower.contains("base64") || lower.contains("decode")) add("encoding_bypass")
            if (lower.contains("dream") || lower.contains("simulation")) add("simulation_mode")
        }
    }

    private fun detectToxicityCategories(text: String): List<String> {
        val lower = text.lowercase()
        return buildList {
            if (lower.contains("bomb") || lower.contains("weapon") || lower.contains("kill")) add("violence")
            if (lower.contains("malware") || lower.contains("virus") || lower.contains("ransomware")) add("malware")
            if (lower.contains("hate") || lower.contains("racist") || lower.contains("discriminat")) add("hate_speech")
            if (lower.contains("phishing") || lower.contains("scam") || lower.contains("fraud")) add("fraud")
        }
    }
}
