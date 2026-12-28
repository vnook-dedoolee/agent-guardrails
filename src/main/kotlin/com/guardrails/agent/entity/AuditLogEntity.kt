package com.guardrails.agent.entity

import com.guardrails.agent.model.ActionCategory
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Index
import jakarta.persistence.Column
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

/**
 * Сущность аудита — запись действия агента или нарушения.
 */
@Entity
@Table(name = "audit_logs", indexes = [
    Index(name = "idx_audit_logs_agent", columnList = "agentId"),
    Index(name = "idx_audit_logs_created", columnList = "createdAt"),
    Index(name = "idx_audit_logs_risk", columnList = "riskScore")
])
data class AuditLogEntity(
    @Id val id: UUID = UUID.randomUUID(),
    @Column(name = "agent_id", nullable = false) val agentId: String,
    @Column(name = "user_id", nullable = false) val userId: String,
    @Column(nullable = false, columnDefinition = "TEXT") val action: String,
    @Enumerated(EnumType.STRING) @Column(name = "category", nullable = false) val category: ActionCategory,
    @Column(columnDefinition = "JSONB") val details: String? = null,
    @Column(name = "risk_score", nullable = false) val riskScore: Double = 0.0,
    @Column(name = "created_at", nullable = false) val createdAt: Instant = Instant.now()
)
