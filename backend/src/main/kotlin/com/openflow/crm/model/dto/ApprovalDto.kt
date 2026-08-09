package com.openflow.crm.model.dto

import com.fasterxml.jackson.databind.PropertyNamingStrategies
import com.fasterxml.jackson.databind.annotation.JsonNaming

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy::class)
data class ApprovalDto(
    val id: String? = null,
    val workflowId: String? = null,
    val taskName: String? = null,
    val assignee: String? = null,
    val form: String? = null,
    val context: Any? = null,
    val status: String? = null,
    val comment: String? = null
)
