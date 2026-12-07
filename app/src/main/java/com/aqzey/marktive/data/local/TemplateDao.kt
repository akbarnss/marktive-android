package com.aqzey.marktive.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.aqzey.marktive.data.model.WatermarkTemplate
import kotlinx.coroutines.flow.Flow

@Dao
interface TemplateDao {
    @Query("SELECT * FROM watermark_templates ORDER BY isBuiltIn DESC, name ASC")
    fun observeAll(): Flow<List<WatermarkTemplate>>

    @Query("SELECT * FROM watermark_templates WHERE id = :id")
    suspend fun getById(id: String): WatermarkTemplate?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(template: WatermarkTemplate)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(templates: List<WatermarkTemplate>)

    @Delete
    suspend fun delete(template: WatermarkTemplate)
}
