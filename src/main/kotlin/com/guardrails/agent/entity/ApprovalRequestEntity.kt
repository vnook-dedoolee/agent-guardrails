package com.guardrails.agent.entity

import com.guardrails.agent.model.ActionCategory
import com.guardrails.agent.service.ApprovalStatus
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
 * Сущность запроса на подтверждение человеком.
 */
@Entity
@Table(name = "approval_requests", indexes = [
    Index(name = "idx_approval_requests_status", columnList = "status"),
    Index(name = "idx_approval_requests_created", columnList = "createdAt")
])
data class ApprovalRequestEntity(
    @Id @Column(name = "request_id") val requestId: UUID = UUID.randomUUID(),
    @Column(name = "agent_id", nullable = false) val agentId: String,
    @Column(name = "user_id", nullable = false) val userId: String,
    @Column(nullable = false, columnDefinition = "TEXT") val action: String,
    @Enumerated(EnumType.STRING) @Column(name = "category", nullable = false) val category: ActionCategory,
    @Column(columnDefinition = "TEXT") val details: String? = null,
    @Enumerated(EnumType.STRING) @Column(name = "status", nullable = false, length = 20) val status: ApprovalStatus = ApprovalStatus.PENDING,
    @Column(name = "created_at", nullable = false) val createdAt: Instant = Instant.now()
)
