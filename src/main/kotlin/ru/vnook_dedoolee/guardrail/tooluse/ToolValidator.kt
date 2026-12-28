package ru.vnook_dedoolee.guardrail.tooluse

import org.springframework.stereotype.Component
import ru.vnook_dedoolee.model.ActionCategory
import ru.vnook_dedoolee.model.GuardrailViolation
import ru.vnook_dedoolee.service.OpaPolicyEngine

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
