package com.openflow.crm.config

import com.openflow.crm.model.dto.DirectusException
import mu.KotlinLogging
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException

private val logger = KotlinLogging.logger {}

@RestControllerAdvice
class RestExceptionHandler {

    @ExceptionHandler(DirectusException::class)
    fun handleDirectusError(ex: DirectusException): ResponseEntity<Map<String, Any>> {
        logger.warn(ex) { "Directus API error: ${ex.message}" }
        return ResponseEntity.badRequest().body(mapOf(
            "error" to (ex.message ?: "Directus API error"),
            "code" to "DIRECTUS_ERROR"
        ))
    }

    @ExceptionHandler(
        IllegalArgumentException::class,
        MissingServletRequestParameterException::class,
        MethodArgumentTypeMismatchException::class,
        HttpMessageNotReadableException::class
    )
    fun handleBadRequest(ex: Exception): ResponseEntity<Map<String, Any>> {
        logger.warn(ex) { "Bad request: ${ex.message}" }
        return ResponseEntity.badRequest().body(mapOf(
            "error" to (ex.message ?: "Bad request"),
            "code" to "BAD_REQUEST"
        ))
    }

    @ExceptionHandler(NoSuchElementException::class)
    fun handleNotFound(ex: NoSuchElementException): ResponseEntity<Map<String, Any>> {
        logger.info { "Resource not found: ${ex.message}" }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(mapOf(
            "error" to (ex.message ?: "Resource not found"),
            "code" to "NOT_FOUND"
        ))
    }

    @ExceptionHandler(Exception::class)
    fun handleInternal(ex: Exception): ResponseEntity<Map<String, Any>> {
        logger.error(ex) { "Internal server error: ${ex.message}" }
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(mapOf(
            "error" to "Internal server error",
            "code" to "INTERNAL_ERROR"
        ))
    }
}
