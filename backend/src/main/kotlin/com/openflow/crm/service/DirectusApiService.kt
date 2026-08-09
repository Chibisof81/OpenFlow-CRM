package com.openflow.crm.service

import com.fasterxml.jackson.databind.ObjectMapper
import com.openflow.crm.model.dto.DirectusErrorResponse
import com.openflow.crm.model.dto.DirectusException
import mu.KotlinLogging
import org.springframework.stereotype.Service
import org.springframework.web.reactive.function.client.WebClient
import org.springframework.web.reactive.function.client.WebClientResponseException
import org.springframework.web.reactive.function.client.bodyToMono
import reactor.util.retry.Retry
import java.io.IOException
import java.time.Duration

private val logger = KotlinLogging.logger {}

@Service
class DirectusApiService(
    private val directusClient: WebClient,
    private val mapper: ObjectMapper
) {
    fun <T> list(collection: String, type: Class<T>, limit: Int = 100, offset: Int = 0, sort: String? = null, search: String? = null): List<T> {
        val json = directusClient.get()
            .uri { builder ->
                var uri = builder.path("/items/$collection")
                    .queryParam("limit", limit)
                    .queryParam("offset", offset)
                if (sort != null) uri = uri.queryParam("sort", sort)
                if (search != null) uri = uri.queryParam("search", search)
                uri.build()
            }
            .retrieve()
            .bodyToMono<String>()
            .retryWhen(retrySpec("GET /items/$collection"))
            .block() ?: return emptyList()

        val tree = mapper.readTree(json)
        val data = tree.get("data")
        if (data == null || !data.isArray) return emptyList()
        return data.map { mapper.treeToValue(it, type) }
    }

    fun <T> getById(collection: String, id: String, type: Class<T>): T? {
        val json = directusClient.get()
            .uri("/items/$collection/$id")
            .retrieve()
            .bodyToMono<String>()
            .retryWhen(retrySpec("GET /items/$collection/$id"))
            .block() ?: return null

        val tree = mapper.readTree(json)
        val data = tree.get("data") ?: return null
        return mapper.treeToValue(data, type)
    }

    fun create(collection: String, request: Any): Map<String, Any> {
        val body = mapper.valueToTree<com.fasterxml.jackson.databind.node.ObjectNode>(request)
        val json = directusClient.post()
            .uri("/items/$collection")
            .bodyValue(body)
            .retrieve()
            .bodyToMono<String>()
            .retryWhen(retrySpec("POST /items/$collection"))
            .block() ?: throw DirectusException("Empty response from Directus")

        return parseData(json)
    }

    fun update(collection: String, id: String, request: Any): Map<String, Any> {
        val body = mapper.valueToTree<com.fasterxml.jackson.databind.node.ObjectNode>(request)
        val json = directusClient.patch()
            .uri("/items/$collection/$id")
            .bodyValue(body)
            .retrieve()
            .bodyToMono<String>()
            .retryWhen(retrySpec("PATCH /items/$collection/$id"))
            .block() ?: throw DirectusException("Empty response from Directus")

        return parseData(json)
    }

    fun delete(collection: String, id: String) {
        directusClient.delete()
            .uri("/items/$collection/$id")
            .retrieve()
            .bodyToMono<String>()
            .retryWhen(retrySpec("DELETE /items/$collection/$id"))
            .block()
    }

    private fun retrySpec(operation: String): Retry {
        return Retry.backoff(3, Duration.ofMillis(500))
            .maxBackoff(Duration.ofSeconds(5))
            .jitter(0.5)
            .filter { it is IOException || (it is WebClientResponseException && it.statusCode.is5xxServerError) }
            .onRetryExhaustedThrow { _, retrySpec ->
                val cause = retrySpec.failure()
                logger.error(cause) { "Retry exhausted for $operation" }
                throw cause ?: DirectusException("Directus API call failed after retries: $operation")
            }
    }

    private fun parseData(json: String): Map<String, Any> {
        val tree = mapper.readTree(json)
        val errors = tree.get("errors")
        if (errors != null && errors.isArray && errors.size() > 0) {
            val errorResponse = mapper.treeToValue(tree, DirectusErrorResponse::class.java)
            val message = errorResponse.errors?.firstOrNull()?.message ?: "Unknown Directus error"
            throw DirectusException(message)
        }
        val data = tree.get("data") ?: throw DirectusException("Directus response missing 'data' field")
        @Suppress("UNCHECKED_CAST")
        return mapper.treeToValue(data, Map::class.java) as Map<String, Any>
    }
}
