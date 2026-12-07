package com.aqzey.marktive.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val organization: String = "",
    val activityName: String = "",
    val officerName: String = "",
    val description: String = "",
    val logoUri: String? = null,
    val contextLocation: String = "",
    val defaultTemplateId: String = "tpl_professional_timestamp",
    val createdAtMillis: Long = System.currentTimeMillis()
)
