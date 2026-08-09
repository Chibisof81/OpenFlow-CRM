package com.openflow.crm.service

import com.fasterxml.jackson.databind.ObjectMapper
import com.openflow.crm.model.dto.ClientDto
import mu.KotlinLogging
import org.springframework.stereotype.Service

private val logger = KotlinLogging.logger {}

@Service
class ClientService(
    private val directusApi: DirectusApiService,
    private val mapper: ObjectMapper
) {
    companion object {
        private const val COLLECTION = "clients"
    }

    fun list(limit: Int = 100, offset: Int = 0, sort: String? = null, search: String? = null): List<ClientDto> {
        logger.info { "Listing clients (limit=$limit, offset=$offset)" }
        return directusApi.list(COLLECTION, ClientDto::class.java, limit, offset, sort, search)
    }

    fun getById(id: String): ClientDto? {
        logger.info { "Getting client by id: $id" }
        return directusApi.getById(COLLECTION, id, ClientDto::class.java)
    }

    fun create(request: ClientDto): ClientDto {
        logger.info { "Creating client: ${request.name}" }
        val result = directusApi.create(COLLECTION, request)
        return mapper.convertValue(result, ClientDto::class.java)
    }

    fun update(id: String, request: ClientDto): ClientDto {
        logger.info { "Updating client: $id" }
        val result = directusApi.update(COLLECTION, id, request)
        return mapper.convertValue(result, ClientDto::class.java)
    }

    fun delete(id: String) {
        logger.info { "Deleting client: $id" }
        directusApi.delete(COLLECTION, id)
    }
}
