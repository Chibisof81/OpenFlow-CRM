package com.openflow.crm.model.dto

import com.fasterxml.jackson.databind.PropertyNamingStrategies
import com.fasterxml.jackson.databind.annotation.JsonNaming

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy::class)
data class DealDto(
    val id: String? = null,
    val status: String? = null,
    val name: String? = null,
    val client: String? = null,
    val amount: Double? = null,
    val description: String? = null,
    val manager: String? = null
)
