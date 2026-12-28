package ru.vnook_dedoolee.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import ru.vnook_dedoolee.entity.AuditLogEntity
import java.util.UUID

interface AuditLogRepository : JpaRepository<AuditLogEntity, UUID> {

    @Query("SELECT a FROM AuditLogEntity a WHERE a.agentId = :agentId ORDER BY a.createdAt DESC LIMIT :limit")
    fun findByAgentIdOrderByCreatedAtDesc(
        @Param("agentId") agentId: String,
        @Param("limit") limit: Int
    ): List<AuditLogEntity>

    @Query("SELECT a FROM AuditLogEntity a WHERE a.riskScore >= :threshold ORDER BY a.createdAt DESC LIMIT :limit")
    fun findByRiskScoreGreaterThanEqualOrderByCreatedAtDesc(
        @Param("threshold") threshold: Double,
        @Param("limit") limit: Int
    ): List<AuditLogEntity>

    override fun count(): Long
}
