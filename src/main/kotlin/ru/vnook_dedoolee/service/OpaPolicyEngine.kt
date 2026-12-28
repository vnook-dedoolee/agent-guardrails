package ru.vnook_dedoolee.service

import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.beans.factory.annotation.Value
import org.springframework.core.io.ClassPathResource
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.stereotype.Service
import org.springframework.web.client.RestTemplate
import ru.vnook_dedoolee.model.ActionCategory
import ru.vnook_dedoolee.model.GuardrailType
import ru.vnook_dedoolee.model.GuardrailViolation
import ru.vnook_dedoolee.model.Severity

/**
 * Сервис оценки политик через OPA (Open Policy Agent).
 */
@Service
class OpaPolicyEngine(
    @Value("\${guardrails.opa.url:http://localhost:8181}") private val opaUrl: String,
    @Value("\${guardrails.opa.mode:embedded}") private val opaMode: String
) {

    private val restTemplate = RestTemplate()

    /**
     * Оценивает вызов инструмента через OPA.
     */
    fun evaluateToolUse(toolName: String, params: Map<String, Any>, category: ActionCategory?): List<GuardrailViolation> {
        return if (opaMode == "embedded") evaluateEmbedded(toolName, params, category)
        else evaluateRemote(toolName, params, category)
    }

    private fun evaluateEmbedded(toolName: String, params: Map<String, Any>, category: ActionCategory?): List<GuardrailViolation> {
        val violations = mutableListOf<GuardrailViolation>()
        val policyData = loadEmbeddedPolicyData()

        if (toolName !in policyData.tools) {
            violations.add(GuardrailViolation(
                guardrailType = GuardrailType.TOOL_USE, severity = Severity.HIGH,
                message = "Инструмент '$toolName' не в разрешённом списке",
                details = mapOf("tool_name" to toolName, "allowed_tools" to policyData.tools.keys.toList())
            ))
        }

        policyData.tools[toolName]?.let { toolCategory ->
            if (toolCategory in policyData.blockedCategories) {
                violations.add(GuardrailViolation(
                    guardrailType = GuardrailType.TOOL_USE, severity = Severity.HIGH,
                    message = "Категория действий '$toolCategory' заблокирована политикой",
                    details = mapOf("category" to toolCategory)
                ))
            }

            if (toolCategory in policyData.approvalRequired) {
                violations.add(GuardrailViolation(
                    guardrailType = GuardrailType.HUMAN_APPROVAL, severity = Severity.MEDIUM,
                    message = "Требуется подтверждение человека для категории '$toolCategory'",
                    details = mapOf("category" to toolCategory, "tool_name" to toolName)
                ))
            }
        }

        if (params.size > policyData.maxParameters) {
            violations.add(GuardrailViolation(
                guardrailType = GuardrailType.TOOL_USE, severity = Severity.MEDIUM,
                message = "Слишком много параметров (${params.size}), максимум ${policyData.maxParameters}",
                details = mapOf("param_count" to params.size, "max_params" to policyData.maxParameters)
            ))
        }

        return violations
    }

    private fun evaluateRemote(toolName: String, params: Map<String, Any>, category: ActionCategory?): List<GuardrailViolation> {
        val violations = mutableListOf<GuardrailViolation>()

        val input = mapOf("tool" to toolName, "params" to params, "category" to category?.name)

        try {
            val headers = HttpHeaders().apply { contentType = MediaType.APPLICATION_JSON }
            val response = restTemplate.postForEntity(
                "$opaUrl/v1/data/guardrails/tool/allow",
                HttpEntity(input, headers), Map::class.java
            )

            val result = response.body as? Map<*, *>
            val allowed = result?.get("result") as? Boolean ?: false

            if (!allowed) {
                violations.add(GuardrailViolation(
                    guardrailType = GuardrailType.TOOL_USE, severity = Severity.HIGH,
                    message = "OPA отклонил вызов инструмента '$toolName'",
                    details = mapOf("tool_name" to toolName, "opa_decision" to (result as? Map<String, Any> ?: result.toString()))
                ))
            }
        } catch (e: Exception) {
            violations.add(GuardrailViolation(
                guardrailType = GuardrailType.TOOL_USE, severity = Severity.HIGH,
                message = "OPA недоступен, вызов инструмента '$toolName' заблокирован",
                details = mapOf("tool_name" to toolName, "error" to (e.message ?: "unknown"))
            ))
        }

        return violations
    }

    private fun loadEmbeddedPolicyData(): PolicyData {
        return try {
            val json = ClassPathResource("opa/tool_data.json").inputStream.bufferedReader().use { it.readText() }
            ObjectMapper().readValue(json, PolicyData::class.java)
        } catch (_: Exception) {
            PolicyData(
                tools = mapOf("web_search" to "READ", "code_interpreter" to "EXECUTE", "file_reader" to "READ",
                    "email_sender" to "EMAIL", "database_query" to "READ", "file_deleter" to "DELETE",
                    "payment_processor" to "PAYMENT", "system_exec" to "EXECUTE"),
                approvalRequired = setOf("PAYMENT", "DELETE", "EXECUTE"),
                blockedCategories = emptySet(),
                maxParameters = 10
            )
        }
    }

    data class PolicyData(
        val tools: Map<String, String> = emptyMap(),
        val approvalRequired: Set<String> = emptySet(),
        val blockedCategories: Set<String> = emptySet(),
        val maxParameters: Int = 10
    )
}
