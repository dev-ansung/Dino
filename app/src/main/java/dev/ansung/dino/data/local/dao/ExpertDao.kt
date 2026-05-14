package dev.ansung.dino.data.local.dao

import androidx.room.*
import dev.ansung.dino.data.local.entities.ExpertEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpertDao {
    @Query("SELECT * FROM experts")
    fun getAllExperts(): Flow<List<ExpertEntity>>

    @Query("SELECT * FROM experts WHERE id = :id")
    suspend fun getExpertById(id: Long): ExpertEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpert(expert: ExpertEntity): Long

    @Update
    suspend fun updateExpert(expert: ExpertEntity)

    @Delete
    suspend fun deleteExpert(expert: ExpertEntity)
}
