package com.guardrails.agent.model

/**
 * Тип проверки guardrails.
 */
enum class GuardrailType {
    /** Входные фильтры — проверка промпта пользователя */
    INPUT_FILTER,

    /** Выходные фильтры — проверка ответа агента */
    OUTPUT_FILTER,

    /** Ограничение вызова инструментов (tool-use) */
    TOOL_USE,

    /** Политики доступа (RBAC/ABAC) */
    POLICY,

    /** Требование подтверждения человеком */
    HUMAN_APPROVAL,

    /** Лимиты скорости запросов */
    RATE_LIMIT
}
