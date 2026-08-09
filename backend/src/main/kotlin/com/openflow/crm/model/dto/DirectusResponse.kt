package com.openflow.crm.model.dto

data class DirectusErrorResponse(
    val errors: List<DirectusError>? = null
)

data class DirectusError(
    val message: String,
    val extensions: Map<String, Any>? = null
)

class DirectusException(message: String) : RuntimeException(message)
