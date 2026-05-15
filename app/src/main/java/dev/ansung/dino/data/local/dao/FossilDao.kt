package dev.ansung.dino.data.local.dao

import androidx.room.*
import dev.ansung.dino.data.local.entities.FossilEntity
import dev.ansung.dino.data.local.entities.TaskEntity
import kotlinx.coroutines.flow.Flow

data class FossilWithTask(
    @Embedded val fossil: FossilEntity,
    @Relation(parentColumn = "taskId", entityColumn = "id")
    val task: TaskEntity?
)

@Dao
interface FossilDao {
    @Transaction
    @Query("SELECT * FROM fossils ORDER BY timestamp DESC")
    fun getAllFossilsWithTask(): Flow<List<FossilWithTask>>

    @Query("SELECT * FROM fossils ORDER BY timestamp DESC")
    fun getAllFossils(): Flow<List<FossilEntity>>

    @Query("SELECT * FROM fossils WHERE id = :id")
    suspend fun getFossilById(id: Long): FossilEntity?

    @Query("SELECT * FROM fossils WHERE taskId = :taskId")
    suspend fun getFossilByTaskId(taskId: Long): FossilEntity?

    // Returns completed fossils for a given expert, oldest-first, optionally limited to last n
    @Query("""
        SELECT f.* FROM fossils f
        INNER JOIN tasks t ON f.taskId = t.id
        WHERE t.expertId = :expertId AND t.status = 'COMPLETED'
        ORDER BY f.timestamp ASC
    """)
    suspend fun getCompletedFossilsByExpert(expertId: Long): List<FossilEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFossil(fossil: FossilEntity): Long

    @Query("UPDATE fossils SET responseContent = :content WHERE id = :id")
    suspend fun updateContent(id: Long, content: String)

    @Query("UPDATE fossils SET truncated = :truncated WHERE id = :id")
    suspend fun updateTruncated(id: Long, truncated: Boolean)

    @Delete
    suspend fun deleteFossil(fossil: FossilEntity)
}
