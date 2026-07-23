package com.openflow.crm.service

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.openflow.crm.dsl.WorkflowDefinition
import com.openflow.crm.model.WorkflowDefinitionEntity
import com.openflow.crm.repository.WorkflowDefinitionRepository
import mu.KotlinLogging
import org.springframework.stereotype.Component
import java.time.Instant

private val logger = KotlinLogging.logger {}

@Component
class WorkflowDefinitionStore(
    private val repository: WorkflowDefinitionRepository
) {
    private val mapper: ObjectMapper = jacksonObjectMapper()

    fun save(definition: WorkflowDefinition) {
        val json = mapper.writeValueAsString(definition)
        val entity = repository.findById(definition.name).map { existing ->
            existing.apply {
                collection = definition.directusSchema?.collection
                version = definition.version
                definitionJson = json
                updatedAt = Instant.now()
            }
        }.orElseGet {
            WorkflowDefinitionEntity(
                name = definition.name,
                collection = definition.directusSchema?.collection,
                version = definition.version,
                definitionJson = json
            )
        }
        repository.save(entity)
        logger.info { "Workflow definition '${definition.name}' saved to database" }
    }

    fun findByName(name: String): WorkflowDefinition? {
        return repository.findById(name).map { toDefinition(it) }.orElse(null)
    }

    fun findByCollection(collection: String): WorkflowDefinition? {
        return repository.findByCollection(collection)?.let { toDefinition(it) }
    }

    fun listAll(): List<WorkflowDefinition> {
        return repository.findAll().mapNotNull { toDefinition(it) }
    }

    fun delete(name: String) {
        repository.deleteById(name)
    }

    private fun toDefinition(entity: WorkflowDefinitionEntity): WorkflowDefinition? {
        return try {
            mapper.readValue(entity.definitionJson, WorkflowDefinition::class.java)
        } catch (e: Exception) {
            logger.error(e) { "Failed to deserialize workflow definition '${entity.name}'" }
            null
        }
    }
}
