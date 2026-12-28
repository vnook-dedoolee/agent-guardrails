package com.guardrails.agent.service

import com.guardrails.agent.entity.ApprovalRequestEntity
import com.guardrails.agent.model.ActionCategory
import com.guardrails.agent.model.GuardrailType
import com.guardrails.agent.model.GuardrailViolation
import com.guardrails.agent.repository.ApprovalRequestRepository
import org.springframework.stereotype.Service
import java.time.Instant
import java.util.UUID

/**
 * Запрос на подтверждение действия человеком.
 */
data class ApprovalRequest(
    val requestId: String = UUID.randomUUID().toString(),
    val agentId: String,
    val userId: String,
    val action: String,
    val category: ActionCategory,
    val details: String,
    val timestamp: Instant = Instant.now(),
    val status: ApprovalStatus = ApprovalStatus.PENDING
)

/**
 * Статус запроса на подтверждение.
 */
enum class ApprovalStatus { PENDING, APPROVED, REJECTED }

/**
 * Сервис human-in-the-loop — управление запросами подтверждения.
 */
@Service
class ApprovalService(
    private val approvalRequestRepository: ApprovalRequestRepository,
    private val externalApprovalService: ExternalApprovalService
) {

    /**
     * Подтверждает запрос.
     */
    fun approve(requestId: String): ApprovalRequest? {
        return approvalRequestRepository.findById(UUID.fromString(requestId)).map { entity ->
            val updated = entity.copy(status = ApprovalStatus.APPROVED)
            approvalRequestRepository.save(updated)
            toDomain(updated)
        }.orElse(null)
    }

    /**
     * Отклоняет запрос.
     */
    fun reject(requestId: String): ApprovalRequest? {
        return approvalRequestRepository.findById(UUID.fromString(requestId)).map { entity ->
            val updated = entity.copy(status = ApprovalStatus.REJECTED)
            approvalRequestRepository.save(updated)
            toDomain(updated)
        }.orElse(null)
    }

    /**
     * Возвращает список ожидающих запросов.
     */
    fun getPending(): List<ApprovalRequest> =
        approvalRequestRepository.findByStatus(ApprovalStatus.PENDING).map { toDomain(it) }

    /**
     * Создаёт запросы подтверждения из нарушений, требующих human approval.
     */
    fun checkApprovalRequired(violations: List<GuardrailViolation>): List<ApprovalRequest> {
        val requests = mutableListOf<ApprovalRequest>()
        violations.filter { it.guardrailType == GuardrailType.HUMAN_APPROVAL }.forEach { violation ->
            ActionCategory.entries.find { it.name == violation.details["category"] as? String }
                ?.let { category ->
                    val entity = ApprovalRequestEntity(
                        agentId = violation.agentId ?: "unknown",
                        userId = violation.userId ?: "unknown",
                        action = violation.message,
                        category = category,
                        details = violation.details.toString()
                    )
                    val saved = approvalRequestRepository.save(entity)
                    val domain = toDomain(saved)
                    requests.add(domain)
                    externalApprovalService.notifyApprovalRequired(domain)
                }
        }
        return requests
    }

    private fun toDomain(entity: ApprovalRequestEntity) = ApprovalRequest(
        requestId = entity.requestId.toString(),
        agentId = entity.agentId,
        userId = entity.userId,
        action = entity.action,
        category = entity.category,
        details = entity.details ?: "",
        timestamp = entity.createdAt,
        status = entity.status
    )
}
