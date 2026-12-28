package ru.vnook_dedoolee.controller

import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import ru.vnook_dedoolee.entity.AuditLogEntity
import ru.vnook_dedoolee.model.ActionCategory
import ru.vnook_dedoolee.model.GuardrailViolation
import ru.vnook_dedoolee.model.Severity
import ru.vnook_dedoolee.policy.AgentContext
import ru.vnook_dedoolee.service.ApprovalRequest
import ru.vnook_dedoolee.service.ApprovalService
import ru.vnook_dedoolee.service.AuditService
import ru.vnook_dedoolee.service.GuardrailEngine
import ru.vnook_dedoolee.service.RateLimiter

/**
 * REST API для сервиса guardrails агентов.
 */
@RestController
@RequestMapping("/api/v1")
class GuardrailController(
    private val guardrailEngine: GuardrailEngine,
    private val approvalService: ApprovalService,
    private val auditService: AuditService,
    private val rateLimiter: RateLimiter
) {

    @PostMapping("/validate/input")
    fun validateInput(@RequestBody request: InputValidationRequest): ResponseEntity<ValidationResponse> {
        val result = guardrailEngine.validateInput(request.input, request.agentId, request.userId)
        return ResponseEntity.ok(ValidationResponse(
            isBlocked = result.isBlocked,
            violations = result.violations,
            approvalRequests = result.approvalRequests.map { it.toDto() }
        ))
    }

    @PostMapping("/validate/output")
    fun validateOutput(@RequestBody request: OutputValidationRequest): ResponseEntity<ValidationResponse> {
        val result = guardrailEngine.validateOutput(request.output, request.agentId, request.userId)
        return ResponseEntity.ok(ValidationResponse(
            isBlocked = result.isBlocked,
            violations = result.violations,
            approvalRequests = result.approvalRequests.map { it.toDto() }
        ))
    }

    @PostMapping("/validate/tool")
    fun validateTool(@RequestBody request: ToolValidationRequest): ResponseEntity<ValidationResponse> {
        val ctx = AgentContext(request.agentId, request.userId, request.roles.toSet(), request.attributes)
        val category = request.category?.let { ActionCategory.valueOf(it) }
        val result = guardrailEngine.validateToolUse(request.toolName, request.params, category, ctx)
        return ResponseEntity.ok(ValidationResponse(
            isBlocked = result.isBlocked,
            violations = result.violations,
            approvalRequests = result.approvalRequests.map { it.toDto() }
        ))
    }

    @PostMapping("/evaluate/policy")
    fun evaluatePolicy(@RequestBody request: PolicyEvaluationRequest): ResponseEntity<ValidationResponse> {
        val ctx = AgentContext(request.agentId, request.userId, request.roles.toSet(), request.attributes)
        val result = guardrailEngine.evaluatePolicy(ctx, ActionCategory.valueOf(request.action))
        return ResponseEntity.ok(ValidationResponse(
            isBlocked = result.isBlocked,
            violations = result.violations,
            approvalRequests = result.approvalRequests.map { it.toDto() }
        ))
    }

    @GetMapping("/approvals/pending")
    fun getPendingApprovals(): ResponseEntity<List<ApprovalRequestDto>> {
        return ResponseEntity.ok(approvalService.getPending().map { it.toDto() })
    }

    @PostMapping("/approvals/{requestId}/approve")
    fun approveRequest(@PathVariable requestId: String): ResponseEntity<Map<String, Any>> {
        val request = approvalService.approve(requestId)
        return if (request != null) ResponseEntity.ok(mapOf("approved" to true, "request" to request.toDto()))
        else ResponseEntity.notFound().build()
    }

    @PostMapping("/approvals/{requestId}/reject")
    fun rejectRequest(@PathVariable requestId: String): ResponseEntity<Map<String, Any>> {
        val request = approvalService.reject(requestId)
        return if (request != null) ResponseEntity.ok(mapOf("rejected" to true, "request" to request.toDto()))
        else ResponseEntity.notFound().build()
    }

    @GetMapping("/audit/logs")
    fun getAuditLogs(@RequestParam(defaultValue = "100") limit: Int): ResponseEntity<List<AuditLogDto>> {
        return ResponseEntity.ok(auditService.getLogs(limit).map { it.toDto() })
    }

    @GetMapping("/audit/logs/agent/{agentId}")
    fun getAgentLogs(
        @PathVariable agentId: String,
        @RequestParam(defaultValue = "100") limit: Int
    ): ResponseEntity<List<AuditLogDto>> {
        return ResponseEntity.ok(auditService.getLogsByAgent(agentId, limit).map { it.toDto() })
    }

    @GetMapping("/audit/logs/critical")
    fun getCriticalLogs(@RequestParam(defaultValue = "100") limit: Int): ResponseEntity<List<AuditLogDto>> {
        return ResponseEntity.ok(auditService.getLogsBySeverity(Severity.CRITICAL, limit).map { it.toDto() })
    }

    @GetMapping("/audit/logs/summary")
    fun getAuditSummary(): ResponseEntity<Map<String, Any>> {
        return ResponseEntity.ok(mapOf("total_logs" to auditService.getLogCount()))
    }

    @GetMapping("/health")
    fun health(): ResponseEntity<Map<String, Any>> {
        return ResponseEntity.ok(mapOf("status" to "UP", "service" to "agent-guardrails", "version" to "0.1.0"))
    }

    @GetMapping("/config/rate-limit")
    fun getRateLimitConfig(): ResponseEntity<Map<String, Any>> {
        return ResponseEntity.ok(rateLimiter.getConfig())
    }
}

// ==================== DTO ====================

data class InputValidationRequest(val input: String, val agentId: String, val userId: String)
data class OutputValidationRequest(val output: String, val agentId: String, val userId: String)
data class ToolValidationRequest(
    val toolName: String, val params: Map<String, Any> = emptyMap(), val category: String? = null,
    val agentId: String, val userId: String, val roles: List<String> = emptyList(),
    val attributes: Map<String, String> = emptyMap()
)

data class PolicyEvaluationRequest(
    val agentId: String, val userId: String, val action: String,
    val roles: List<String> = emptyList(), val attributes: Map<String, String> = emptyMap()
)

data class ValidationResponse(
    val isBlocked: Boolean,
    val violations: List<GuardrailViolation>,
    val approvalRequests: List<ApprovalRequestDto>
)

data class ApprovalRequestDto(
    val requestId: String,
    val agentId: String,
    val userId: String,
    val action: String,
    val category: String,
    val details: String,
    val timestamp: java.time.Instant,
    val status: String
)

data class AuditLogDto(
    val id: String,
    val agentId: String,
    val userId: String,
    val action: String,
    val category: String,
    val timestamp: java.time.Instant,
    val details: Map<String, Any>,
    val riskScore: Double
)

// ==================== Расширения ====================

fun ApprovalRequest.toDto() = ApprovalRequestDto(
    requestId, agentId, userId, action, category.name, details, timestamp, status.name
)

fun AuditLogEntity.toDto() = AuditLogDto(
    id = id.toString(), agentId, userId, action, category.name, createdAt,
    details = details?.let { parseDetails(it) } ?: emptyMap(), riskScore
)

private fun parseDetails(json: String): Map<String, Any> {
    return try {
        val mapper = ObjectMapper()
        mapper.readValue(json, Map::class.java) as Map<String, Any>
    } catch (_: Exception) {
        emptyMap()
    }
}
