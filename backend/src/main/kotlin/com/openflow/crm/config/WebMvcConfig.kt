package com.openflow.crm.config

import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

/**
 * Маппинг путей-папок на index.html статики.
 * Без этого /admin/ отдаёт 500 (NoResourceFoundException),
 * хотя static/admin/index.html существует.
 */
@Configuration
class WebMvcConfig : WebMvcConfigurer {
    override fun addViewControllers(registry: ViewControllerRegistry) {
        registry.addRedirectViewController("/admin", "/admin/")
        registry.addViewController("/admin/").setViewName("forward:/admin/index.html")
    }
}
