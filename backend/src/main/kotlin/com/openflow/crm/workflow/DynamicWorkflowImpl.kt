package com.openflow.crm.workflow

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import com.openflow.crm.activity.WorkflowActivities
import com.openflow.crm.dsl.Action
import com.openflow.crm.dsl.Condition
import com.openflow.crm.dsl.HumanTask
import com.openflow.crm.dsl.Parallel
import com.openflow.crm.dsl.Step
import com.openflow.crm.dsl.Timer
import com.openflow.crm.dsl.WorkflowDefinition
import io.temporal.activity.ActivityOptions
import io.temporal.workflow.Async
import io.temporal.workflow.Promise
import io.temporal.workflow.Workflow
import java.time.Duration

class DynamicWorkflowImpl : DynamicWorkflowExecutor {

    private val mapper = jacksonObjectMapper()
    private val taskResults = mutableMapOf<String, Pair<String, String?>>()
    private val signalReceived = mutableMapOf<String, Boolean>()

    override fun execute(definitionJson: String, inputJson: String) {
        val definition: WorkflowDefinition = mapper.readValue(definitionJson)
        val input: Map<String, Any> = mapper.readValue(inputJson)

        val activities = Workflow.newActivityStub(
            WorkflowActivities::class.java,
            ActivityOptions.newBuilder()
                .setStartToCloseTimeout(Duration.ofSeconds(30))
                .build()
        )

        activities.logStep(definition.name, "", "STARTED", null)
        executeSteps(activities, definition.steps, input, definition.name)
        activities.logStep(definition.name, "", "COMPLETED", null)
    }

    private fun executeSteps(
        activities: WorkflowActivities,
        steps: List<Step>,
        context: Map<String, Any>,
        workflowName: String
    ) {
        for (step in steps) {
            val updatedContext = when (step) {
                is HumanTask -> handleHumanTask(activities, step, context, workflowName)
                is Condition -> handleCondition(activities, step, context, workflowName)
                is Timer -> handleTimer(activities, step, workflowName)
                is Action -> handleAction(activities, step, context, workflowName)
                is Parallel -> handleParallel(activities, step, context, workflowName)
            }
            if (!updatedContext.isNullOrEmpty()) {
                // context was updated
            }
        }
    }

    private fun handleHumanTask(
        activities: WorkflowActivities,
        step: HumanTask,
        context: Map<String, Any>,
        workflowName: String
    ): Map<String, Any> {
        val contextJson = mapper.writeValueAsString(context)
        val taskId = activities.createDirectusTask(
            workflowName, step.name, step.assignee, step.form, contextJson
        )

        val timeout = parseDuration(step.timeout)
        val completed = if (timeout != null) {
            Workflow.await(timeout) { signalReceived[step.name] == true }
        } else {
            Workflow.await { signalReceived[step.name] == true }
            true
        }

        return if (completed) {
            val (result, comment) = taskResults[step.name] ?: ("approved" to null)
            activities.logStep(workflowName, step.name, result, comment)
            val updated = context + mapOf(
                "${step.name}_result" to result,
                "${step.name}_comment" to (comment ?: "")
            )
            if (result == "approved" && step.onApprove != null) {
                executeSteps(activities, step.onApprove, updated, workflowName)
            } else if (result == "rejected" && step.onReject != null) {
                executeSteps(activities, step.onReject, updated, workflowName)
            }
            updated
        } else {
            activities.logStep(workflowName, step.name, "TIMEOUT", null)
            if (step.onTimeout == "escalate") {
                activities.sendNotification("email", "Task '${step.name}' timed out", "director")
            }
            context + mapOf("${step.name}_result" to "timeout")
        }
    }

    private fun handleCondition(
        activities: WorkflowActivities,
        step: Condition,
        context: Map<String, Any>,
        workflowName: String
    ): Map<String, Any> {
        val contextJson = mapper.writeValueAsString(context)
        val result = activities.evaluateCondition(step.expression, contextJson)
        activities.logStep(workflowName, step.name, if (result) "TRUE" else "FALSE", null)
        if (result) {
            executeSteps(activities, step.thenSteps, context, workflowName)
        } else if (step.elseSteps != null) {
            executeSteps(activities, step.elseSteps, context, workflowName)
        }
        return context + mapOf("${step.name}_result" to result.toString())
    }

    private fun handleTimer(
        activities: WorkflowActivities,
        step: Timer,
        workflowName: String
    ): Map<String, Any> {
        val duration = parseDuration(step.duration)
        if (duration != null) {
            activities.logStep(workflowName, step.name, "WAITING", null)
            Workflow.sleep(duration)
        }
        activities.logStep(workflowName, step.name, "FIRED", null)
        return emptyMap()
    }

    private fun handleAction(
        activities: WorkflowActivities,
        step: Action,
        context: Map<String, Any>,
        workflowName: String
    ): Map<String, Any> {
        val resolvedEndpoint = resolveTemplate(step.endpoint ?: "", context)
        val resolvedBody = if (step.body != null) {
            mapper.writeValueAsString(resolveBody(step.body, context))
        } else null

        if (resolvedEndpoint.isNotBlank()) {
            activities.callDirectusApi(resolvedEndpoint, step.method ?: "GET", resolvedBody)
        }
        if (!step.message.isNullOrBlank()) {
            activities.sendNotification(step.api, step.message, null)
        }
        activities.logStep(workflowName, step.name, "EXECUTED", null)
        return context
    }

    private fun handleParallel(
        activities: WorkflowActivities,
        step: Parallel,
        context: Map<String, Any>,
        workflowName: String
    ): Map<String, Any> {
        val promises = step.branches.map { branch ->
            Async.procedure { executeSteps(activities, branch, context, workflowName) }
        }
        Promise.allOf(promises).get()
        return context
    }

    override fun submitTaskResult(taskName: String, result: String, comment: String?) {
        taskResults[taskName] = result to comment
        signalReceived[taskName] = true
    }

    private fun parseDuration(duration: String?): Duration? {
        if (duration.isNullOrBlank()) return null
        val regex = Regex("""(\d+)\s*([dhms])""")
        val match = regex.find(duration.trim()) ?: return null
        val amount = match.groupValues[1].toLongOrNull() ?: return null
        return when (match.groupValues[2]) {
            "d" -> Duration.ofDays(amount)
            "h" -> Duration.ofHours(amount)
            "m" -> Duration.ofMinutes(amount)
            "s" -> Duration.ofSeconds(amount)
            else -> null
        }
    }

    private fun resolveTemplate(template: String, context: Map<String, Any>): String {
        var result = template
        context.forEach { (key, value) ->
            result = result.replace("\${$key}", value.toString())
        }
        return result
    }

    private fun resolveBody(body: Map<String, Any>, context: Map<String, Any>): Map<String, Any> {
        return body.mapValues { (_, value) ->
            if (value is String && value.startsWith("\${") && value.endsWith("}")) {
                val key = value.removeSurrounding("\${", "}")
                context[key] ?: value
            } else {
                value
            }
        }
    }
}
