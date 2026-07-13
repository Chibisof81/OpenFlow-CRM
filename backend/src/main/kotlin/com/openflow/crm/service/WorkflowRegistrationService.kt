package com.openflow.crm.service

import com.openflow.crm.config.WorkflowClientWrapper
import com.openflow.crm.dsl.WorkflowDefinition
import com.openflow.crm.workflow.DynamicWorkflowExecutor
import io.temporal.client.WorkflowClient
import io.temporal.client.WorkflowOptions
import mu.KotlinLogging
import org.springframework.stereotype.Service

private val logger = KotlinLogging.logger {}

@Service
class WorkflowRegistrationService(
    private val workflowClientWrapper: WorkflowClientWrapper,
    private val workflowDefinitionStore: WorkflowDefinitionStore
) {
    private val mapper = com.fasterxml.jackson.module.kotlin.jacksonObjectMapper()

    fun registerFromDsl(definition: WorkflowDefinition): String {
        workflowDefinitionStore.save(definition)
        logger.info { "Workflow '${definition.name}' registered (version ${definition.version})" }
        return definition.name
    }

    fun startWorkflow(workflowName: String, input: Map<String, Any>): String {
        val definition = workflowDefinitionStore.findByName(workflowName)
            ?: throw IllegalArgumentException("Workflow '$workflowName' not found")

        val definitionJson = mapper.writeValueAsString(definition)
        val inputJson = mapper.writeValueAsString(input)

        val workflowId = "${workflowName}_${System.currentTimeMillis()}"

        val workflow = workflowClientWrapper.client.newWorkflowStub(
            DynamicWorkflowExecutor::class.java,
            WorkflowOptions.newBuilder()
                .setWorkflowId(workflowId)
                .setTaskQueue(workflowClientWrapper.taskQueue)
                .build()
        )

        WorkflowClient.start(workflow::execute, definitionJson, inputJson)
        logger.info { "Workflow '$workflowName' started with ID: $workflowId" }

        return workflowId
    }

    fun triggerFromCollection(collection: String, payload: Map<String, Any>): String? {
        val definition = workflowDefinitionStore.findByCollection(collection) ?: return null
        return startWorkflow(definition.name, payload)
    }

    fun listRegisteredWorkflows(): List<String> {
        return workflowDefinitionStore.listAll().map { it.name }
    }
}
