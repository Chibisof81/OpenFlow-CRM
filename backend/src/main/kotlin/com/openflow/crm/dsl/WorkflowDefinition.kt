package com.openflow.crm.dsl

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonSubTypes
import com.fasterxml.jackson.annotation.JsonTypeInfo

@JsonTypeInfo(
    use = JsonTypeInfo.Id.NAME,
    include = JsonTypeInfo.As.PROPERTY,
    property = "type"
)
@JsonSubTypes(
    JsonSubTypes.Type(value = HumanTask::class, name = "human_task"),
    JsonSubTypes.Type(value = Condition::class, name = "condition"),
    JsonSubTypes.Type(value = Timer::class, name = "timer"),
    JsonSubTypes.Type(value = Action::class, name = "action"),
    JsonSubTypes.Type(value = Parallel::class, name = "parallel")
)
sealed interface Step {
    val name: String
}

data class HumanTask(
    override val name: String,
    val assignee: String,
    val form: String,
    val timeout: String? = null,
    @get:JsonProperty("on_timeout")
    val onTimeout: String? = null,
    @get:JsonProperty("on_approve")
    val onApprove: List<Step>? = null,
    @get:JsonProperty("on_reject")
    val onReject: List<Step>? = null
) : Step

data class Condition(
    override val name: String,
    val expression: String,
    @get:JsonProperty("then")
    val thenSteps: List<Step>,
    @get:JsonProperty("else")
    val elseSteps: List<Step>? = null
) : Step

data class Timer(
    override val name: String,
    val duration: String,
    @get:JsonProperty("on_fire")
    val onFire: List<Step>
) : Step

data class Action(
    override val name: String,
    val api: String,
    val endpoint: String? = null,
    val method: String? = null,
    val body: Map<String, Any>? = null,
    val message: String? = null
) : Step

data class Parallel(
    override val name: String,
    val branches: List<List<Step>>
) : Step

data class FieldSchema(
    val field: String,
    val type: String,
    val label: String? = null,
    val required: Boolean = false,
    val options: List<String>? = null
)

data class DirectusSchema(
    val collection: String,
    val fields: List<FieldSchema>
)

data class WorkflowDefinition(
    val name: String,
    val description: String = "",
    val version: Int = 1,
    @get:JsonProperty("directus_schema")
    val directusSchema: DirectusSchema? = null,
    val steps: List<Step>
)
