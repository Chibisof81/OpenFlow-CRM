package com.openflow.crm.service

import com.fasterxml.jackson.databind.ObjectMapper
import com.openflow.crm.model.IdempotencyEntity
import com.openflow.crm.repository.IdempotencyRepository
import mu.KotlinLogging
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.time.Instant

private val logger = KotlinLogging.logger {}

@Service
class IdempotencyService(
    private val repository: IdempotencyRepository,
    private val mapper: ObjectMapper
) {
    companion object {
        private val TTL = Duration.ofHours(24)
    }

    @Transactional
    fun <T : Any> getOrCreate(key: String, type: Class<T>, supplier: () -> T): Pair<T, Boolean> {
        val existing = repository.findById(key)
        if (existing.isPresent) {
            val cached = mapper.readValue(existing.get().responseBody, type)
            return Pair(cached, false)
        }

        val result = supplier()
        val bodyJson = mapper.writeValueAsString(result)
        repository.save(IdempotencyEntity(
            key = key,
            responseStatus = 201,
            responseBody = bodyJson,
            expiresAt = Instant.now().plus(TTL)
        ))
        return Pair(result, true)
    }

    @Scheduled(cron = "0 0 */6 * * *")
    @Transactional
    fun cleanExpired() {
        val cutoff = Instant.now()
        val deleted = repository.deleteAllByExpiresAtBefore(cutoff)
        logger.info { "Cleaned $deleted expired idempotency keys" }
    }
}
