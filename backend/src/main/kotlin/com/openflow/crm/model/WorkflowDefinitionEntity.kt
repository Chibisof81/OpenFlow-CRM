package com.openflow.crm.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "workflow_definitions", schema = "business")
class WorkflowDefinitionEntity(
    @Id
    @Column(name = "name", nullable = false)
    var name: String = "",

    @Column(name = "collection")
    var collection: String? = null,

    @Column(name = "version", nullable = false)
    var version: Int = 1,

    @Column(name = "definition_json", nullable = false, columnDefinition = "text")
    var definitionJson: String = "",

    @Column(name = "created_at", nullable = false)
    var createdAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now()
)
