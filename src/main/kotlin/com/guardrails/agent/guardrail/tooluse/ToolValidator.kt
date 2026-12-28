package com.guardrails.agent.guardrail.tooluse

import com.guardrails.agent.model.ActionCategory
import com.guardrails.agent.model.GuardrailViolation
import com.guardrails.agent.service.OpaPolicyEngine
import org.springframework.stereotype.Component

/**
 * Валидатор вызовов инструментов агентом.
 *
 * Делегирует проверку OPA (Open Policy Agent) — политики хранятся
 * в Rego-файлах и обновляются без пересборки.
 */
@Component
class ToolValidator(private val opaPolicyEngine: OpaPolicyEngine) {

    /**
     * Проверяет запрос на вызов инструмента через OPA.
     */
    fun validate(toolName: String, params: Map<String, Any>, category: ActionCategory?): List<GuardrailViolation> {
        return opaPolicyEngine.evaluateToolUse(toolName, params, category)
    }
}
