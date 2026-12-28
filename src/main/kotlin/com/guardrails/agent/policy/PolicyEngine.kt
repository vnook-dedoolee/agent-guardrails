package com.guardrails.agent.policy

import com.guardrails.agent.model.ActionCategory
import com.guardrails.agent.model.GuardrailType
import com.guardrails.agent.model.Severity
import com.guardrails.agent.model.GuardrailViolation
import org.springframework.stereotype.Component

/**
 * Контекст агента для оценки политик доступа.
 */
data class AgentContext(
    val agentId: String,
    val userId: String,
    val roles: Set<String> = emptySet(),
    val attributes: Map<String, String> = emptyMap()
) {
    val department: String? get() = attributes["department"]
    val clearanceLevel: Int get() = attributes["clearance_level"]?.toIntOrNull() ?: 0
}

/**
 * Движок политик RBAC/ABAC для действий агента.
 *
 * RBAC — проверка ролей (readonly, analyst, operator, admin).
 * ABAC — проверка атрибутов (уровень допуска, отдел).
 */
@Component
class PolicyEngine {

    private val rolePermissions = mapOf(
        "readonly" to setOf(ActionCategory.READ),
        "analyst" to setOf(ActionCategory.READ, ActionCategory.WRITE),
        "operator" to setOf(ActionCategory.READ, ActionCategory.WRITE, ActionCategory.EXECUTE),
        "admin" to setOf(ActionCategory.READ, ActionCategory.WRITE, ActionCategory.DELETE, ActionCategory.EXECUTE, ActionCategory.NETWORK, ActionCategory.FILESYSTEM, ActionCategory.EMAIL, ActionCategory.PAYMENT)
    )

    /**
     * Оценивает политику для действия агента.
     */
    fun evaluate(ctx: AgentContext, action: ActionCategory): List<GuardrailViolation> {
        val violations = evaluateRbac(ctx, action)
        if (violations.isNotEmpty()) return violations

        return evaluateAbac(ctx, action)
    }

    private fun evaluateRbac(ctx: AgentContext, action: ActionCategory): List<GuardrailViolation> {
        val allowed = ctx.roles.flatMap { role -> rolePermissions[role]?.toList() ?: emptyList() }
        if (action !in allowed) {
            return listOf(GuardrailViolation(
                guardrailType = GuardrailType.POLICY,
                severity = Severity.HIGH,
                message = "Агент '${ctx.agentId}' (роли: ${ctx.roles}) не может выполнять ${action.name}",
                details = mapOf("agent_id" to ctx.agentId, "roles" to ctx.roles.toList(), "action" to action.name, "allowed" to allowed.map { it.name })
            ))
        }
        return emptyList()
    }

    private fun evaluateAbac(ctx: AgentContext, action: ActionCategory): List<GuardrailViolation> {
        val violations = mutableListOf<GuardrailViolation>()

        if (action in setOf(ActionCategory.DELETE, ActionCategory.PAYMENT) && ctx.clearanceLevel < 2) {
            violations.add(GuardrailViolation(
                guardrailType = GuardrailType.POLICY,
                severity = Severity.HIGH,
                message = "Уровень допуска ${ctx.clearanceLevel} недостаточен для ${action.name} (требуется >= 2)",
                details = mapOf("clearance_level" to ctx.clearanceLevel, "required" to 2, "action" to action.name)
            ))
        }

        if (action == ActionCategory.PAYMENT && ctx.department != "finance") {
            violations.add(GuardrailViolation(
                guardrailType = GuardrailType.POLICY,
                severity = Severity.CRITICAL,
                message = "Только отдел 'finance' может выполнять платёжные операции",
                details = mapOf("department" to (ctx.department ?: "unknown"), "agent_id" to ctx.agentId)
            ))
        }

        return violations
    }
}
