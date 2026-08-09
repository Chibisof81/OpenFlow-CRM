package com.openflow.crm.service

import mu.KotlinLogging
import org.springframework.stereotype.Service
import org.springframework.web.reactive.function.client.WebClient
import org.springframework.web.reactive.function.client.bodyToMono

private val logger = KotlinLogging.logger {}

@Service
class NotificationService(
    private val telegramClient: WebClient
) {
    fun notifyWorkflowCreated(workflowName: String, collection: String?) {
        val message = buildString {
            append("✅ Процесс «").append(workflowName).append("» создан.")
            if (collection != null) {
                append(" Форма «").append(collection).append("» доступна в Directus.")
            }
            append("\n\nOpenFlow CRM — http://localhost")
        }

        logger.info { "Admin notification: $message" }

        sendTelegram(message)
    }

    private fun sendTelegram(message: String) {
        try {
            telegramClient.post()
                .uri("/sendMessage")
                .bodyValue(mapOf(
                    "chat_id" to "admin",
                    "text" to message,
                    "parse_mode" to "HTML"
                ))
                .retrieve()
                .bodyToMono<String>()
                .block()
            logger.info { "Telegram notification sent" }
        } catch (e: Exception) {
            logger.warn(e) { "Telegram notification failed — chat_id 'admin' may need configuration" }
        }
    }
}
