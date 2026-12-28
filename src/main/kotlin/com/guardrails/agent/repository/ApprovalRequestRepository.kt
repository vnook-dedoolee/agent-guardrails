package com.guardrails.agent.repository

import com.guardrails.agent.entity.ApprovalRequestEntity
import com.guardrails.agent.service.ApprovalStatus
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface ApprovalRequestRepository : JpaRepository<ApprovalRequestEntity, UUID> {
    fun findByStatus(status: ApprovalStatus): List<ApprovalRequestEntity>
}
