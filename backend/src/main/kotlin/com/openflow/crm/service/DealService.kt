package com.openflow.crm.service

import com.fasterxml.jackson.databind.ObjectMapper
import com.openflow.crm.model.dto.DealDto
import mu.KotlinLogging
import org.springframework.stereotype.Service

private val logger = KotlinLogging.logger {}

@Service
class DealService(
    private val directusApi: DirectusApiService,
    private val mapper: ObjectMapper
) {
    companion object {
        private const val COLLECTION = "deals"
    }

    fun list(limit: Int = 100, offset: Int = 0, sort: String? = null, search: String? = null): List<DealDto> {
        logger.info { "Listing deals (limit=$limit, offset=$offset)" }
        return directusApi.list(COLLECTION, DealDto::class.java, limit, offset, sort, search)
    }

    fun getById(id: String): DealDto? {
        logger.info { "Getting deal by id: $id" }
        return directusApi.getById(COLLECTION, id, DealDto::class.java)
    }

    fun create(request: DealDto): DealDto {
        logger.info { "Creating deal: ${request.name}" }
        val result = directusApi.create(COLLECTION, request)
        return mapper.convertValue(result, DealDto::class.java)
    }

    fun update(id: String, request: DealDto): DealDto {
        logger.info { "Updating deal: $id" }
        val result = directusApi.update(COLLECTION, id, request)
        return mapper.convertValue(result, DealDto::class.java)
    }

    fun delete(id: String) {
        logger.info { "Deleting deal: $id" }
        directusApi.delete(COLLECTION, id)
    }
}
