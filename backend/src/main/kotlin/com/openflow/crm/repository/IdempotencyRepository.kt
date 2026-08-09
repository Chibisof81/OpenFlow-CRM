package com.openflow.crm.repository

import com.openflow.crm.model.IdempotencyEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.time.Instant

interface IdempotencyRepository : JpaRepository<IdempotencyEntity, String> {
    fun deleteAllByExpiresAtBefore(time: Instant)
}
