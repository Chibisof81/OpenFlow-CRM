package com.openflow.crm.service

import com.fasterxml.jackson.databind.ObjectMapper
import com.openflow.crm.model.dto.ApprovalDto
import mu.KotlinLogging
import org.springframework.stereotype.Service

private val logger = KotlinLogging.logger {}

@Service
class ApprovalService(
    private val directusApi: DirectusApiService,
    private val mapper: ObjectMapper
) {
    companion object {
        private const val COLLECTION = "workflow_tasks"
    }

    fun list(limit: Int = 100, offset: Int = 0, status: String? = null): List<ApprovalDto> {
        logger.info { "Listing approvals (limit=$limit, offset=$offset, status=$status)" }
        return directusApi.list(COLLECTION, ApprovalDto::class.java, limit, offset, status?.let { "-date_created" }, null)
    }

    fun getById(id: String): ApprovalDto? {
        logger.info { "Getting approval by id: $id" }
        return directusApi.getById(COLLECTION, id, ApprovalDto::class.java)
    }

    fun approve(id: String, comment: String? = null): ApprovalDto {
        logger.info { "Approving task: $id" }
        val result = directusApi.update(COLLECTION, id, mapOf("status" to "approved", "comment" to comment))
        return mapper.convertValue(result, ApprovalDto::class.java)
    }

    fun reject(id: String, comment: String? = null): ApprovalDto {
        logger.info { "Rejecting task: $id" }
        val result = directusApi.update(COLLECTION, id, mapOf("status" to "rejected", "comment" to comment))
        return mapper.convertValue(result, ApprovalDto::class.java)
    }
}
