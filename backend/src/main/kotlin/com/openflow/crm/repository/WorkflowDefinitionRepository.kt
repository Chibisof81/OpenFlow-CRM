package com.openflow.crm.repository

import com.openflow.crm.model.WorkflowDefinitionEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface WorkflowDefinitionRepository : JpaRepository<WorkflowDefinitionEntity, String> {
    fun findByCollection(collection: String): WorkflowDefinitionEntity?
}
