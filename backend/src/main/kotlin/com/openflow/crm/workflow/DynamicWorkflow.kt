package com.openflow.crm.workflow

import io.temporal.workflow.SignalMethod
import io.temporal.workflow.WorkflowInterface
import io.temporal.workflow.WorkflowMethod

@WorkflowInterface
interface DynamicWorkflowExecutor {

    @WorkflowMethod(name = "executeWorkflow")
    fun execute(definitionJson: String, inputJson: String)

    @SignalMethod
    fun submitTaskResult(taskName: String, result: String, comment: String?)
}
