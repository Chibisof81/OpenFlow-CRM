package com.openflow.crm

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.scheduling.annotation.EnableScheduling

@SpringBootApplication
@EnableScheduling
class OpenFlowCrmApplication

fun main(args: Array<String>) {
    runApplication<OpenFlowCrmApplication>(*args)
}
