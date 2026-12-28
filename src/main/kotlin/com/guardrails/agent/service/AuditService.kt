package com.guardrails.agent.service

import com.guardrails.agent.entity.AuditLogEntity
import com.guardrails.agent.model.ActionCategory
import com.guardrails.agent.model.GuardrailType
import com.guardrails.agent.model.GuardrailViolation
import com.guardrails.agent.model.Severity
import com.guardrails.agent.repository.AuditLogRepository
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service

/**
 * Сервис аудита — запись действий агента и нарушений в PostgreSQL.
 */
@Service
class AuditService(private val auditLogRepository: AuditLogRepository) {

    fun log(agentId: String, userId: String, action: String, category: ActionCategory, details: Map<String, Any> = emptyMap(), riskScore: Double = 0.0) {
        auditLogRepository.save(AuditLogEntity(
            agentId = agentId, userId = userId, action = action,
            category = category, details = details.toString(), riskScore = riskScore
        ))
    }

    fun logViolation(violation: GuardrailViolation) {
        auditLogRepository.save(AuditLogEntity(
            agentId = violation.agentId ?: "unknown",
            userId = violation.userId ?: "unknown",
            action = violation.message,
            category = mapGuardrailTypeToCategory(violation.guardrailType),
            details = violation.details.toString(),
            riskScore = mapSeverityToRiskScore(violation.severity)
        ))
    }

    fun getLogs(limit: Int = 100): List<AuditLogEntity> =
        auditLogRepository.findAll(PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "createdAt"))).content

    fun getLogsByAgent(agentId: String, limit: Int = 100): List<AuditLogEntity> =
        auditLogRepository.findByAgentIdOrderByCreatedAtDesc(agentId, limit)

    fun getLogsBySeverity(severity: Severity, limit: Int = 100): List<AuditLogEntity> {
        val threshold = mapSeverityToThreshold(severity)
        return auditLogRepository.findByRiskScoreGreaterThanEqualOrderByCreatedAtDesc(threshold, limit)
    }

    fun getLogCount(): Long = auditLogRepository.count()

    private fun mapGuardrailTypeToCategory(type: GuardrailType) = when (type) {
        GuardrailType.INPUT_FILTER -> ActionCategory.READ
        GuardrailType.OUTPUT_FILTER -> ActionCategory.WRITE
        GuardrailType.TOOL_USE -> ActionCategory.EXECUTE
        GuardrailType.POLICY -> ActionCategory.READ
        GuardrailType.HUMAN_APPROVAL -> ActionCategory.EXECUTE
        GuardrailType.RATE_LIMIT -> ActionCategory.NETWORK
    }

    private fun mapSeverityToRiskScore(severity: Severity) = when (severity) {
        Severity.LOW -> 0.2; Severity.MEDIUM -> 0.5; Severity.HIGH -> 0.8; Severity.CRITICAL -> 1.0
    }

    private fun mapSeverityToThreshold(severity: Severity) = when (severity) {
        Severity.LOW -> 0.0; Severity.MEDIUM -> 0.3; Severity.HIGH -> 0.6; Severity.CRITICAL -> 0.9
    }
}
