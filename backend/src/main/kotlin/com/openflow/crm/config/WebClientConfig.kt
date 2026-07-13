package com.openflow.crm.config

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.reactive.function.client.WebClient

@Configuration
class WebClientConfig {

    @Value("\${directus.url:http://directus:8055}")
    lateinit var directusUrl: String

    @Value("\${directus.token:}")
    lateinit var directusToken: String

    @Value("\${telegram.api-url:}")
    lateinit var telegramApiUrl: String

    @Bean
    fun directusClient(): WebClient {
        val builder = WebClient.builder()
            .baseUrl(directusUrl)
        return if (directusToken.isNotBlank()) {
            builder.defaultHeader("Authorization", "Bearer $directusToken").build()
        } else {
            builder.build()
        }
    }

    @Bean
    fun telegramClient(): WebClient {
        return WebClient.builder()
            .baseUrl(telegramApiUrl.ifBlank { "http://telegram-bot:8081" })
            .build()
    }
}
