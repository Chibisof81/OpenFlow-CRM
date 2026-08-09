package com.openflow.crm.config

import jakarta.servlet.Filter
import jakarta.servlet.FilterChain
import jakarta.servlet.ServletRequest
import jakarta.servlet.ServletResponse
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import mu.KotlinLogging
import org.springframework.core.annotation.Order
import org.springframework.stereotype.Component

private val accessLogger = KotlinLogging.logger {}
private val logger = KotlinLogging.logger {}

@Component
@Order(1)
class RequestLoggingFilter : Filter {

    override fun doFilter(request: ServletRequest, response: ServletResponse, chain: FilterChain) {
        val start = System.currentTimeMillis()
        val httpRequest = request as HttpServletRequest
        val httpResponse = response as HttpServletResponse

        try {
            chain.doFilter(request, response)
        } finally {
            val duration = System.currentTimeMillis() - start
            val status = httpResponse.status
            val method = httpRequest.method
            val path = getPath(httpRequest)
            val query = httpRequest.queryString

            val fullPath = if (query != null) "$path?$query" else path

            if (status >= 500) {
                logger.error { "$method $fullPath → $status (${duration}ms)" }
            } else if (status >= 400) {
                logger.warn { "$method $fullPath → $status (${duration}ms)" }
            } else {
                accessLogger.info { "$method $fullPath → $status (${duration}ms)" }
            }
        }
    }

    private fun getPath(request: HttpServletRequest): String {
        val uri = request.requestURI
        return uri.removePrefix(request.contextPath)
    }
}
