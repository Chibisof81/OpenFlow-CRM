package com.openflow.crm.model

import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "idempotency_keys", schema = "business")
class IdempotencyEntity(
    @Id
    val key: String = "",
    val responseStatus: Int = 200,
    val responseBody: String = "",
    val createdAt: Instant = Instant.now(),
    val expiresAt: Instant = Instant.now()
) {
    constructor() : this("", 200, "", Instant.now(), Instant.now())
}
