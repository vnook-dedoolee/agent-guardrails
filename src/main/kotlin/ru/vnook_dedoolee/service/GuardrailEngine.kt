package ru.vnook_dedoolee.service

import org.springframework.stereotype.Service
import ru.vnook_dedoolee.guardrail.input.JailbreakDetector
import ru.vnook_dedoolee.guardrail.input.PromptInjectionDetector
import ru.vnook_dedoolee.guardrail.output.PIIDetector
import ru.vnook_dedoolee.guardrail.output.ToxicityDetector
import ru.vnook_dedoolee.guardrail.tooluse.ToolValidator
import ru.vnook_dedoolee.model.ActionCategory
import ru.vnook_dedoolee.model.GuardrailType
import ru.vnook_dedoolee.model.GuardrailViolation
import ru.vnook_dedoolee.model.Severity
import ru.vnook_dedoolee.policy.AgentContext
import ru.vnook_dedoolee.policy.PolicyEngine

/**
 * Центральный оркестратор guardrails.
 */
@Service
class GuardrailEngine(
    private val promptInjectionDetector: PromptInjectionDetector,
    private val jailbreakDetector: JailbreakDetector,
    private val piiDetector: PIIDetector,
    private val toxicityDetector: ToxicityDetector,
    private val toolValidator: ToolValidator,
    private val policyEngine: PolicyEngine,
    private val approvalService: ApprovalService,
    private val auditService: AuditService,
    private val rateLimiter: RateLimiter
) {

    /**
     * Проверка входных данных: rate limit, инъекции, джейлбрейк.
     */
    fun validateInput(input: String, agentId: String, userId: String): ValidationResult {
        val violations = mutableListOf<GuardrailViolation>()

        if (!rateLimiter.tryAcquire(agentId)) {
            violations.add(GuardrailViolation(
                guardrailType = GuardrailType.RATE_LIMIT, severity = Severity.MEDIUM,
                message = "Превышен лимит запросов для агента '$agentId'", agentId = agentId, userId = userId
            ))
        }

        violations.addAll(promptInjectionDetector.detect(input))
        violations.addAll(jailbreakDetector.detect(input))
        violations.forEach { auditService.logViolation(it) }

        return ValidationResult(isBlocked = violations.isNotEmpty(), violations = violations, approvalRequests = emptyList())
    }

    /**
     * Проверка выходных данных: PII, токсичность.
     */
    fun validateOutput(output: String, agentId: String, userId: String): ValidationResult {
        val violations = mutableListOf<GuardrailViolation>()
        violations.addAll(piiDetector.detect(output))
        violations.addAll(toxicityDetector.detect(output))
        violations.forEach { auditService.logViolation(it) }

        return ValidationResult(isBlocked = violations.isNotEmpty(), violations = violations, approvalRequests = emptyList())
    }

    /**
     * Проверка вызова инструмента: политика, RBAC/ABAC, утверждение.
     */
    fun validateToolUse(toolName: String, params: Map<String, Any>, category: ActionCategory?, ctx: AgentContext): ValidationResult {
        val violations = mutableListOf<GuardrailViolation>()

        if (category != null) violations.addAll(policyEngine.evaluate(ctx, category))
        violations.addAll(toolValidator.validate(toolName, params, category))

        violations.forEach { v ->
            auditService.logViolation(v.copy(agentId = v.agentId ?: ctx.agentId, userId = v.userId ?: ctx.userId))
        }

        val approvalRequests = approvalService.checkApprovalRequired(violations)
        return ValidationResult(isBlocked = violations.isNotEmpty(), violations = violations, approvalRequests = approvalRequests)
    }

    /**
     * Оценка политики доступа для действия агента.
     */
    fun evaluatePolicy(ctx: AgentContext, action: ActionCategory): ValidationResult {
        val violations = policyEngine.evaluate(ctx, action)
        violations.forEach { auditService.logViolation(it) }

        return ValidationResult(isBlocked = violations.isNotEmpty(), violations = violations, approvalRequests = emptyList())
    }

    /**
     * Результат оценки guardrails.
     */
    data class ValidationResult(
        val isBlocked: Boolean,
        val violations: List<GuardrailViolation>,
        val approvalRequests: List<ApprovalRequest>
    ) {
        val hasViolations: Boolean = violations.isNotEmpty()
        val maxSeverity: Severity? = violations.maxOfOrNull { it.severity }
    }
}
