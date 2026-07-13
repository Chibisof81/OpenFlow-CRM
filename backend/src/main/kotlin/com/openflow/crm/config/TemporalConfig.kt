package com.openflow.crm.config

import com.openflow.crm.activity.WorkflowActivitiesImpl
import com.openflow.crm.workflow.DynamicWorkflowImpl
import io.temporal.client.WorkflowClient
import io.temporal.client.WorkflowClientOptions
import io.temporal.serviceclient.WorkflowServiceStubs
import io.temporal.serviceclient.WorkflowServiceStubsOptions
import io.temporal.worker.WorkerFactory
import io.temporal.worker.WorkerFactoryOptions
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class TemporalConfig(
    private val activitiesImpl: WorkflowActivitiesImpl
) {
    @Value("\${temporal.server:localhost:7233}")
    lateinit var temporalServer: String

    @Value("\${temporal.namespace:default}")
    lateinit var namespace: String

    @Value("\${temporal.task-queue:openflow-tasks}")
    lateinit var taskQueue: String

    @Bean
    fun workflowServiceStubs(): WorkflowServiceStubs =
        WorkflowServiceStubs.newServiceStubs(
            WorkflowServiceStubsOptions.newBuilder()
                .setTarget(temporalServer)
                .build()
        )

    @Bean
    fun workflowClient(stubs: WorkflowServiceStubs): WorkflowClient =
        WorkflowClient.newInstance(
            stubs,
            WorkflowClientOptions.newBuilder()
                .setNamespace(namespace)
                .build()
        )

    @Bean
    fun workerFactory(
        stubs: WorkflowServiceStubs,
        client: WorkflowClient
    ): WorkerFactory {
        val factory = WorkerFactory.newInstance(
            client,
            WorkerFactoryOptions.newBuilder().build()
        )
        val worker = factory.newWorker(taskQueue)
        worker.registerWorkflowImplementationTypes(DynamicWorkflowImpl::class.java)
        worker.registerActivitiesImplementations(activitiesImpl)
        return factory
    }

    @Bean
    fun workflowClientWrapper(client: WorkflowClient): WorkflowClientWrapper {
        return WorkflowClientWrapper(client, taskQueue)
    }
}

class WorkflowClientWrapper(
    val client: WorkflowClient,
    val taskQueue: String
)
