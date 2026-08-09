package com.openflow.crm.controller

import com.openflow.crm.model.dto.ApprovalDto
import com.openflow.crm.model.dto.DirectusException
import com.openflow.crm.service.ApprovalService
import com.openflow.crm.service.IdempotencyService
import mu.KotlinLogging
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

private val logger = KotlinLogging.logger {}

@RestController
@RequestMapping("/api/approvals")
class ApprovalController(
    private val approvalService: ApprovalService,
    private val idempotencyService: IdempotencyService
) {
    @GetMapping
    fun list(
        @RequestParam(defaultValue = "100") limit: Int,
        @RequestParam(defaultValue = "0") offset: Int,
        @RequestParam(required = false) status: String?
    ): ResponseEntity<List<ApprovalDto>> {
        val approvals = approvalService.list(limit, offset, status)
        return ResponseEntity.ok(approvals)
    }

    @GetMapping("/{id}")
    fun getById(@PathVariable id: String): ResponseEntity<ApprovalDto> {
        val approval = approvalService.getById(id)
        return approval?.let { ResponseEntity.ok(it) }
            ?: ResponseEntity.notFound().build()
    }

    data class ApproveRequest(val comment: String? = null)
    data class RejectRequest(val comment: String? = null)

    @PostMapping("/{id}/approve")
    fun approve(
        @PathVariable id: String,
        @RequestBody request: ApproveRequest,
        @RequestHeader("Idempotency-Key") idempotencyKey: String? = null
    ): ResponseEntity<Any> {
        return try {
            val key = idempotencyKey ?: "approve:$id"
            val (result, _) = idempotencyService.getOrCreate(key, ApprovalDto::class.java) {
                approvalService.approve(id, request.comment)
            }
            ResponseEntity.ok(result)
        } catch (e: DirectusException) {
            ResponseEntity.badRequest().body(mapOf("error" to e.message))
        }
    }

    @PostMapping("/{id}/reject")
    fun reject(
        @PathVariable id: String,
        @RequestBody request: RejectRequest,
        @RequestHeader("Idempotency-Key") idempotencyKey: String? = null
    ): ResponseEntity<Any> {
        return try {
            val key = idempotencyKey ?: "reject:$id"
            val (result, _) = idempotencyService.getOrCreate(key, ApprovalDto::class.java) {
                approvalService.reject(id, request.comment)
            }
            ResponseEntity.ok(result)
        } catch (e: DirectusException) {
            ResponseEntity.badRequest().body(mapOf("error" to e.message))
        }
    }
}
