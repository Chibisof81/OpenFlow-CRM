package com.openflow.crm.controller

import com.openflow.crm.model.dto.ClientDto
import com.openflow.crm.model.dto.DirectusException
import com.openflow.crm.service.ClientService
import com.openflow.crm.service.IdempotencyService
import mu.KotlinLogging
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

private val logger = KotlinLogging.logger {}

@RestController
@RequestMapping("/api/clients")
class ClientController(
    private val clientService: ClientService,
    private val idempotencyService: IdempotencyService
) {
    @GetMapping
    fun list(
        @RequestParam(defaultValue = "100") limit: Int,
        @RequestParam(defaultValue = "0") offset: Int,
        @RequestParam(required = false) sort: String?,
        @RequestParam(required = false) search: String?
    ): ResponseEntity<List<ClientDto>> {
        val clients = clientService.list(limit, offset, sort, search)
        return ResponseEntity.ok(clients)
    }

    @GetMapping("/{id}")
    fun getById(@PathVariable id: String): ResponseEntity<ClientDto> {
        val client = clientService.getById(id)
        return client?.let { ResponseEntity.ok(it) }
            ?: ResponseEntity.notFound().build()
    }

    @PostMapping
    fun create(
        @RequestBody request: ClientDto,
        @RequestHeader("Idempotency-Key") idempotencyKey: String? = null
    ): ResponseEntity<Any> {
        return try {
            if (idempotencyKey != null) {
                val (result, isNew) = idempotencyService.getOrCreate(idempotencyKey, ClientDto::class.java) {
                    clientService.create(request)
                }
                if (isNew) ResponseEntity.status(HttpStatus.CREATED).body(result)
                else ResponseEntity.ok(result)
            } else {
                val created = clientService.create(request)
                ResponseEntity.status(HttpStatus.CREATED).body(created)
            }
        } catch (e: DirectusException) {
            ResponseEntity.badRequest().body(mapOf("error" to e.message))
        }
    }

    @PatchMapping("/{id}")
    fun update(@PathVariable id: String, @RequestBody request: ClientDto): ResponseEntity<Any> {
        return try {
            val updated = clientService.update(id, request)
            ResponseEntity.ok(updated)
        } catch (e: DirectusException) {
            ResponseEntity.badRequest().body(mapOf("error" to e.message))
        }
    }

    @DeleteMapping("/{id}")
    fun delete(@PathVariable id: String): ResponseEntity<Void> {
        clientService.delete(id)
        return ResponseEntity.noContent().build()
    }
}
