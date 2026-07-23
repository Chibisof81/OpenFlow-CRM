package com.openflow.crm.controller

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import com.openflow.crm.dsl.WorkflowDefinition
import com.openflow.crm.service.WorkflowDefinitionStore
import com.openflow.crm.service.WorkflowMonitorService
import com.openflow.crm.service.WorkflowRegistrationService
import io.temporal.api.enums.v1.WorkflowExecutionStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/workflow")
class WorkflowController(
    private val workflowRegistrationService: WorkflowRegistrationService,
    private val workflowDefinitionStore: WorkflowDefinitionStore,
    private val workflowMonitorService: WorkflowMonitorService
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

    @GetMapping("/admin/instances")
    fun listInstances(
        @RequestParam(required = false) status: String?
    ): ResponseEntity<List<Map<String, Any>>> {
        val instances: List<Map<String, Any>> = workflowMonitorService.listExecutions(status).map { info ->
            mapOf(
                "workflowId" to info.execution.workflowId,
                "runId" to info.execution.runId,
                "type" to info.type.name,
                "status" to info.status.name,
                "startTime" to (info.startTime?.seconds?.times(1000) ?: 0),
                "closeTime" to (info.closeTime?.seconds?.times(1000) ?: 0),
                "taskQueue" to info.taskQueue
            )
        }
        return ResponseEntity.ok(instances)
    }

    @GetMapping("/admin/instances/{workflowId}")
    fun getInstance(
        @PathVariable workflowId: String,
        @RequestParam(required = false) runId: String?
    ): ResponseEntity<Any> {
        val result = workflowMonitorService.describeExecution(workflowId, runId)
            ?: return ResponseEntity.notFound().build()

        val info = result.workflowExecutionInfo
        return ResponseEntity.ok(mapOf(
            "execution" to mapOf(
                "workflowId" to info.execution.workflowId,
                "runId" to info.execution.runId
            ),
            "type" to info.type.name,
            "status" to info.status.name,
            "startTime" to (info.startTime?.seconds?.times(1000) ?: 0),
            "closeTime" to (info.closeTime?.seconds?.times(1000)),
            "taskQueue" to info.taskQueue,
            "pendingActivities" to result.pendingActivities.map { activity ->
                mapOf(
                    "type" to activity.activityType.name,
                    "state" to activity.state.name,
                    "scheduledTime" to (activity.scheduledTime?.seconds?.times(1000)),
                    "lastStartedTime" to (activity.lastStartedTime?.seconds?.times(1000))
                )
            }
        ))
    }
}
