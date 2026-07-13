package com.openflow.crm.activity

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import mu.KotlinLogging
import org.springframework.stereotype.Component
import org.springframework.web.reactive.function.client.WebClient
import org.springframework.web.reactive.function.client.bodyToMono

private val logger = KotlinLogging.logger {}

@Component
class WorkflowActivitiesImpl(
    private val directusClient: WebClient,
    private val telegramClient: WebClient
) : WorkflowActivities {

    private val mapper = jacksonObjectMapper()

    override fun createDirectusTask(
        workflowId: String,
        taskName: String,
        assignee: String,
        form: String,
        contextJson: String
    ): String {
        val body = mapOf(
            "workflow_id" to workflowId,
            "task_name" to taskName,
            "assignee" to assignee,
            "form" to form,
            "context" to contextJson,
            "status" to "pending"
        )
        logger.info { "Creating Directus task: $taskName for $assignee" }
        return directusClient.post()
            .uri("/items/workflow_tasks")
            .bodyValue(body)
            .retrieve()
            .bodyToMono<String>()
            .block() ?: ""
    }

    override fun callDirectusApi(endpoint: String, method: String, bodyJson: String?): String {
        logger.info { "Calling Directus API: $method $endpoint" }
        val body = if (bodyJson != null) mapper.readValue<Map<String, Any>>(bodyJson) else null
        return when (method.uppercase()) {
            "PATCH" -> directusClient.patch()
                .uri(endpoint)
                .bodyValue(body ?: emptyMap<String, Any>())
                .retrieve()
                .bodyToMono<String>()
                .block() ?: ""
            "POST" -> directusClient.post()
                .uri(endpoint)
                .bodyValue(body ?: emptyMap<String, Any>())
                .retrieve()
                .bodyToMono<String>()
                .block() ?: ""
            "DELETE" -> directusClient.delete()
                .uri(endpoint)
                .retrieve()
                .bodyToMono<String>()
                .block() ?: ""
            else -> directusClient.get()
                .uri(endpoint)
                .retrieve()
                .bodyToMono<String>()
                .block() ?: ""
        }
    }

    override fun sendNotification(api: String, message: String, recipient: String?): String {
        logger.info { "Sending notification via $api: $message" }
        return when (api) {
            "telegram" -> {
                telegramClient.post()
                    .uri("/sendMessage")
                    .bodyValue(mapOf("chat_id" to (recipient ?: "admin"), "text" to message))
                    .retrieve()
                    .bodyToMono<String>()
                    .block() ?: ""
            }
            "email" -> {
                // TODO: implement email via SMTP
                logger.info { "Email notification disabled: $message -> $recipient" }
                "ok"
            }
            "log" -> {
                logger.warn { "Notification: $message" }
                "ok"
            }
            else -> {
                logger.warn { "Unknown notification API: $api" }
                "unknown"
            }
        }
    }

    override fun evaluateCondition(expression: String, contextJson: String): Boolean {
        val context: Map<String, Any> = mapper.readValue(contextJson)
        logger.info { "Evaluating: $expression with context $context" }

        // Simple expression evaluator for "key operator value"
        val regex = Regex("""(.+?)\s*(==|!=|>|<|>=|<=)\s*(.+)""")
        val match = regex.find(expression.trim()) ?: return false

        val (_, leftRaw, op, rightRaw) = match.groupValues
        val left = resolveValue(leftRaw.trim(), context)
        val right = resolveValue(rightRaw.trim(), context)

        return when (op) {
            "==" -> left == right
            "!=" -> left != right
            ">" -> toNumeric(left) > toNumeric(right)
            "<" -> toNumeric(left) < toNumeric(right)
            ">=" -> toNumeric(left) >= toNumeric(right)
            "<=" -> toNumeric(left) <= toNumeric(right)
            else -> false
        }
    }

    override fun logStep(workflowName: String, stepName: String, status: String, details: String?) {
        logger.info { "[$workflowName] Step '$stepName': $status${if (details != null) " - $details" else ""}" }
    }

    private fun resolveValue(raw: String, context: Map<String, Any>): String {
        if (raw.startsWith("\${") && raw.endsWith("}")) {
            val key = raw.removeSurrounding("\${", "}")
            return context[key]?.toString() ?: raw
        }
        return raw.trim('"').trim('\'')
    }

    private fun toNumeric(value: String): Double {
        return value.toDoubleOrNull() ?: 0.0
    }
}
