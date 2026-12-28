package com.guardrails.agent

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

/**
 * Точка входа Spring Boot приложения.
 *
 * Agent Guardrails — слой контроля безопасности для конвейеров
 * ИИ-агентов. Валидирует входы, выходы и действия агентов.
 */
@SpringBootApplication
open class AgentGuardrailsApplication

fun main(args: Array<String>) {
    runApplication<AgentGuardrailsApplication>(*args)
}
