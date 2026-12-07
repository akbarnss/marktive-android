package com.aqzey.marktive.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.aqzey.marktive.data.model.PhotoRecord
import kotlinx.coroutines.flow.Flow

@Dao
interface PhotoDao {
    @Query("SELECT * FROM photos ORDER BY capturedAtUtcMillis DESC")
    fun observeAll(): Flow<List<PhotoRecord>>

    @Query("SELECT * FROM photos WHERE id = :id")
    suspend fun getById(id: String): PhotoRecord?

    @Query("SELECT * FROM photos WHERE id IN (:ids) ORDER BY capturedAtUtcMillis DESC")
    suspend fun getByIds(ids: List<String>): List<PhotoRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(photo: PhotoRecord)

    @Update
    suspend fun update(photo: PhotoRecord)

    @Delete
    suspend fun delete(photo: PhotoRecord)

    @Query("DELETE FROM photos WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)
}
