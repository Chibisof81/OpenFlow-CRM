package com.openflow.crm.controller

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import com.openflow.crm.dsl.WorkflowDefinition
import com.openflow.crm.service.DirectusSchemaService
import com.openflow.crm.service.NotificationService
import com.openflow.crm.service.WorkflowDefinitionStore
import com.openflow.crm.service.WorkflowRegistrationService
import mu.KotlinLogging
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

private val logger = KotlinLogging.logger {}

@RestController
@RequestMapping("/api/ai")
class LangflowWebhookController(
    private val workflowRegistrationService: WorkflowRegistrationService,
    private val directusSchemaService: DirectusSchemaService,
    private val workflowDefinitionStore: WorkflowDefinitionStore,
    private val notificationService: NotificationService
) {
    private val mapper = jacksonObjectMapper()

    @PostMapping("/webhook")
    fun handleWebhook(@RequestBody payload: Map<String, Any>): ResponseEntity<Map<String, Any>> {
        logger.info { "Received Langflow webhook payload" }

        return try {
            val jsonRaw = extractJson(payload)
            val definition: WorkflowDefinition = mapper.readValue(jsonRaw)

            validate(definition)

            val collection = definition.directusSchema?.collection

            if (definition.directusSchema != null) {
                val result = directusSchemaService.createCollection(definition.directusSchema)
                if (result.isFailure) {
                    return ResponseEntity.badRequest().body(mapOf(
                        "status" to "error",
                        "message" to "Failed to create Directus schema: ${result.exceptionOrNull()?.message}"
                    ))
                }
            }

            workflowRegistrationService.registerFromDsl(definition)

            notificationService.notifyWorkflowCreated(definition.name, collection)

            ResponseEntity.ok(mapOf(
                "status" to "ok",
                "workflow" to definition.name,
                "collection" to (collection ?: ""),
                "message" to "Workflow '${definition.name}' registered. Form created in Directus."
            ))
        } catch (e: Exception) {
            logger.error(e) { "Failed to process Langflow webhook" }
            ResponseEntity.badRequest().body(mapOf(
                "status" to "error",
                "message" to (e.message ?: "Unknown error")
            ))
        }
    }

    @PostMapping("/validate")
    fun validateDsl(@RequestBody payload: Map<String, Any>): ResponseEntity<Map<String, Any>> {
        return try {
            val jsonRaw = extractJson(payload)
            val definition: WorkflowDefinition = mapper.readValue(jsonRaw)
            validate(definition)
            ResponseEntity.ok(mapOf(
                "valid" to true,
                "workflow" to definition.name,
                "steps" to definition.steps.size
            ))
        } catch (e: Exception) {
            ResponseEntity.badRequest().body(mapOf(
                "valid" to false,
                "error" to (e.message ?: "Unknown error")
            ))
        }
    }

    private fun extractJson(payload: Map<String, Any>): String {
        return if (payload.containsKey("json")) {
            payload["json"] as String
        } else if (payload.containsKey("definition")) {
            mapper.writeValueAsString(payload["definition"])
        } else if (payload.containsKey("text")) {
            payload["text"] as String
        } else {
            mapper.writeValueAsString(payload)
        }
    }

    private fun validate(definition: WorkflowDefinition) {
        require(definition.name.isNotBlank()) { "Workflow name is required" }
        require(definition.steps.isNotEmpty()) { "At least one step is required" }
        definition.steps.forEach { step ->
            require(step.name.isNotBlank()) { "Each step must have a name" }
        }
    }
}
