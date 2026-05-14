package dev.ansung.dino.data.local.dao

import androidx.room.*
import dev.ansung.dino.data.local.entities.FossilEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FossilDao {
    @Query("SELECT * FROM fossils ORDER BY timestamp DESC")
    fun getAllFossils(): Flow<List<FossilEntity>>

    @Query("SELECT * FROM fossils WHERE id = :id")
    suspend fun getFossilById(id: Long): FossilEntity?

    @Query("SELECT * FROM fossils WHERE taskId = :taskId")
    suspend fun getFossilByTaskId(taskId: Long): FossilEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFossil(fossil: FossilEntity): Long

    @Query("UPDATE fossils SET responseContent = :content WHERE id = :id")
    suspend fun updateContent(id: Long, content: String)

    @Delete
    suspend fun deleteFossil(fossil: FossilEntity)
}
