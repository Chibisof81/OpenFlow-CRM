package com.openflow.crm.service

import io.temporal.api.common.v1.WorkflowExecution
import io.temporal.api.enums.v1.WorkflowExecutionStatus
import io.temporal.api.workflow.v1.WorkflowExecutionInfo
import io.temporal.api.workflowservice.v1.DescribeWorkflowExecutionRequest
import io.temporal.api.workflowservice.v1.ListWorkflowExecutionsRequest
import io.temporal.api.workflowservice.v1.WorkflowServiceGrpc
import io.temporal.serviceclient.WorkflowServiceStubs
import mu.KotlinLogging
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service

private val logger = KotlinLogging.logger {}

@Service
class WorkflowMonitorService(
    private val workflowServiceStubs: WorkflowServiceStubs
) {
    @Value("\${temporal.namespace:default}")
    private lateinit var namespace: String

    private val stub: WorkflowServiceGrpc.WorkflowServiceBlockingStub
        get() = workflowServiceStubs.blockingStub()

    fun listExecutions(statusFilter: String? = null, limit: Int = 50): List<WorkflowExecutionInfo> {
        val query = buildString {
            append("WorkflowType = 'DynamicWorkflowExecutor'")
            if (statusFilter != null) {
                append(" AND ExecutionStatus = '$statusFilter'")
            }
            append(" ORDER BY StartTime DESC")
        }

        val request = ListWorkflowExecutionsRequest.newBuilder()
            .setNamespace(namespace)
            .setQuery(query)
            .setPageSize(limit)
            .build()

        val response = try {
            stub.listWorkflowExecutions(request)
        } catch (e: Exception) {
            logger.error(e) { "Failed to list workflow executions" }
            return emptyList()
        }

        return response.executionsList
    }

    fun describeExecution(workflowId: String, runId: String? = null): DescribeResult? {
        val execution = WorkflowExecution.newBuilder()
            .setWorkflowId(workflowId)
            .apply { runId?.let { setRunId(it) } }
            .build()

        val request = DescribeWorkflowExecutionRequest.newBuilder()
            .setNamespace(namespace)
            .setExecution(execution)
            .build()

        return try {
            val response = stub.describeWorkflowExecution(request)
            DescribeResult(response)
        } catch (e: Exception) {
            logger.error(e) { "Failed to describe workflow '$workflowId'" }
            null
        }
    }

    data class DescribeResult(
        val executionConfig: io.temporal.api.workflow.v1.WorkflowExecutionConfig,
        val workflowExecutionInfo: WorkflowExecutionInfo,
        val pendingActivities: List<io.temporal.api.workflow.v1.PendingActivityInfo>,
        val pendingChildren: List<io.temporal.api.workflow.v1.PendingChildExecutionInfo>
    ) {
        constructor(response: io.temporal.api.workflowservice.v1.DescribeWorkflowExecutionResponse) : this(
            executionConfig = response.executionConfig,
            workflowExecutionInfo = response.workflowExecutionInfo,
            pendingActivities = response.pendingActivitiesList,
            pendingChildren = response.pendingChildrenList
        )
    }
}
