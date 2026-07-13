package com.openflow.crm.controller

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import com.openflow.crm.dsl.WorkflowDefinition
import com.openflow.crm.service.WorkflowDefinitionStore
import com.openflow.crm.service.WorkflowRegistrationService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/workflow")
class WorkflowController(
    private val workflowRegistrationService: WorkflowRegistrationService,
    private val workflowDefinitionStore: WorkflowDefinitionStore
) {
    private val mapper = jacksonObjectMapper()

    @PostMapping("/register")
    fun registerWorkflow(@RequestBody definition: WorkflowDefinition): ResponseEntity<Map<String, Any>> {
        val name = workflowRegistrationService.registerFromDsl(definition)
        return ResponseEntity.ok(mapOf(
            "status" to "ok",
            "name" to name
        ))
    }

    @PostMapping("/start/{name}")
    fun startWorkflow(
        @PathVariable name: String,
        @RequestBody input: Map<String, Any>
    ): ResponseEntity<Map<String, Any>> {
        val workflowId = workflowRegistrationService.startWorkflow(name, input)
        return ResponseEntity.ok(mapOf(
            "status" to "ok",
            "workflowId" to workflowId
        ))
    }

    @PostMapping("/trigger/{collection}")
    fun triggerFromCollection(
        @PathVariable collection: String,
        @RequestBody payload: Map<String, Any>
    ): ResponseEntity<Map<String, Any>> {
        val workflowId = workflowRegistrationService.triggerFromCollection(collection, payload)
        return if (workflowId != null) {
            ResponseEntity.ok(mapOf("status" to "ok", "workflowId" to workflowId))
        } else {
            ResponseEntity.badRequest().body(mapOf(
                "status" to "error",
                "message" to "No workflow registered for collection '$collection'"
            ))
        }
    }

    @GetMapping("/list")
    fun listWorkflows(): ResponseEntity<List<String>> {
        return ResponseEntity.ok(workflowRegistrationService.listRegisteredWorkflows())
    }

    @GetMapping("/{name}")
    fun getWorkflow(@PathVariable name: String): ResponseEntity<Any> {
        val definition = workflowDefinitionStore.findByName(name)
        return if (definition != null) {
            ResponseEntity.ok(definition)
        } else {
            ResponseEntity.notFound().build()
        }
    }
}
