package ru.vnook_dedoolee.repository

import org.springframework.data.jpa.repository.JpaRepository
import ru.vnook_dedoolee.entity.ApprovalRequestEntity
import ru.vnook_dedoolee.service.ApprovalStatus
import java.util.UUID

interface ApprovalRequestRepository : JpaRepository<ApprovalRequestEntity, UUID> {
    fun findByStatus(status: ApprovalStatus): List<ApprovalRequestEntity>
}
