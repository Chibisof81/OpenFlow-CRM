package com.openflow.crm.model.dto

import com.fasterxml.jackson.databind.PropertyNamingStrategies
import com.fasterxml.jackson.databind.annotation.JsonNaming

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy::class)
data class ClientDto(
    val id: String? = null,
    val status: String? = null,
    val name: String? = null,
    val inn: String? = null,
    val kpp: String? = null,
    val ogrn: String? = null,
    val address: String? = null,
    val phone: String? = null,
    val email: String? = null,
    val website: String? = null,
    val manager: String? = null
)
