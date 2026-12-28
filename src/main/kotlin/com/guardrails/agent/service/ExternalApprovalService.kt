package com.guardrails.agent.service

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.stereotype.Service
import org.springframework.web.client.RestTemplate

/**
 * Сервис внешних подтверждений — уведомления через Slack/email.
 */
@Service
class ExternalApprovalService {

    companion object {
        private val log = LoggerFactory.getLogger(ExternalApprovalService::class.java)
    }

    @Value("\${guardrails.approval.slack.webhook-url:}") private var slackWebhookUrl: String = ""
    @Value("\${guardrails.approval.slack.channel:}") private var slackChannel: String = ""
    @Value("\${guardrails.approval.email.enabled:false}") private var emailEnabled: Boolean = false
    @Value("\${guardrails.approval.email.recipients:}") private var emailRecipients: String = ""

    private val restTemplate = RestTemplate()

    /**
     * Отправляет запрос на подтверждение.
     */
    fun notifyApprovalRequired(request: ApprovalRequest) {
        if (slackWebhookUrl.isNotBlank()) sendSlackNotification(request)
        else if (emailEnabled && emailRecipients.isNotBlank()) sendEmailNotification(request)
        else log.warn("Нет настроенного канала для уведомления: agentId={}, action={}, category={}",
            request.agentId, request.action, request.category.name)
    }

    private fun sendSlackNotification(request: ApprovalRequest) {
        val payload = mapOf(
            "channel" to slackChannel,
            "text" to buildSlackMessage(request),
            "blocks" to listOf(
                mapOf("type" to "section", "text" to mapOf("type" to "mrkdwn", "text" to buildSlackMessage(request))),
                mapOf("type" to "actions", "elements" to listOf(
                    mapOf("type" to "button", "text" to mapOf("type" to "plain_text", "text" to "✅ Подтвердить"), "value" to "approve:${request.requestId}", "action_id" to "approve"),
                    mapOf("type" to "button", "text" to mapOf("type" to "plain_text", "text" to "❌ Отклонить"), "value" to "reject:${request.requestId}", "action_id" to "reject")
                ))
            )
        )

        try {
            val headers = HttpHeaders().apply { contentType = MediaType.APPLICATION_JSON }
            restTemplate.exchange(slackWebhookUrl, HttpMethod.POST, HttpEntity(payload, headers), Map::class.java)
            log.info("Отправлено уведомление в Slack: requestId={}", request.requestId)
        } catch (e: Exception) {
            log.error("Ошибка отправки уведомления в Slack: requestId={}", request.requestId, e)
        }
    }

    private fun buildSlackMessage(r: ApprovalRequest) = """
        *🛡️ Запрос подтверждения guardrails*
        *Агент:* ${r.agentId} | *Пользователь:* ${r.userId} | *Действие:* ${r.action}
        *Категория:* ${r.category.name} | *Время:* ${r.timestamp}
    """.trimIndent()

    private fun sendEmailNotification(request: ApprovalRequest) {
        log.info("Отправка email-уведомления: subject={}, recipients={}, requestId={}",
            "🛡️ Запрос подтверждения: ${request.action}", emailRecipients, request.requestId)
    }
}
