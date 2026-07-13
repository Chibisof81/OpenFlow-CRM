package com.openflow.crm.activity

import io.temporal.activity.ActivityInterface
import io.temporal.activity.ActivityMethod

@ActivityInterface
interface WorkflowActivities {

    @ActivityMethod
    fun createDirectusTask(workflowId: String, taskName: String, assignee: String, form: String, contextJson: String): String

    @ActivityMethod
    fun callDirectusApi(endpoint: String, method: String, bodyJson: String?): String

    @ActivityMethod
    fun sendNotification(api: String, message: String, recipient: String?): String

    @ActivityMethod
    fun evaluateCondition(expression: String, contextJson: String): Boolean

    @ActivityMethod
    fun logStep(workflowName: String, stepName: String, status: String, details: String?)
}
