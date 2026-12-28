package com.guardrails.agent.model

import java.time.Instant

/**
 * Нарушение, обнаруженное при проверке guardrails.
 */
data class GuardrailViolation(
    val guardrailType: GuardrailType,
    val severity: Severity,
    val message: String,
    val timestamp: Instant = Instant.now(),
    val agentId: String? = null,
    val userId: String? = null,
    val details: Map<String, Any> = emptyMap()
)
