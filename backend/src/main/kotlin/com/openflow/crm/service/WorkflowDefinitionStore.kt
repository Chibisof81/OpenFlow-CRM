package com.openflow.crm.service

import com.openflow.crm.dsl.WorkflowDefinition
import org.springframework.stereotype.Component
import java.util.concurrent.ConcurrentHashMap

@Component
class WorkflowDefinitionStore {

    private val store = ConcurrentHashMap<String, StoredDefinition>()

    fun save(definition: WorkflowDefinition) {
        store[definition.name] = StoredDefinition(
            name = definition.name,
            definition = definition,
            version = definition.version
        )
    }

    fun findByName(name: String): WorkflowDefinition? {
        return store[name]?.definition
    }

    fun findByCollection(collection: String): WorkflowDefinition? {
        return store.values
            .firstOrNull { it.definition.directusSchema?.collection == collection }
            ?.definition
    }

    fun listAll(): List<WorkflowDefinition> {
        return store.values.map { it.definition }
    }

    fun delete(name: String) {
        store.remove(name)
    }

    private data class StoredDefinition(
        val name: String,
        val definition: WorkflowDefinition,
        val version: Int,
        val createdAt: Long = System.currentTimeMillis()
    )
}
