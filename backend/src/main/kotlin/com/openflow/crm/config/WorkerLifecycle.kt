package com.openflow.crm.config

import io.temporal.worker.WorkerFactory
import jakarta.annotation.PostConstruct
import jakarta.annotation.PreDestroy
import org.springframework.stereotype.Component

@Component
class WorkerLifecycle(
    private val workerFactory: WorkerFactory
) {
    @PostConstruct
    fun start() {
        workerFactory.start()
    }

    @PreDestroy
    fun shutdown() {
        workerFactory.shutdown()
    }
}
