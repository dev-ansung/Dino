package dev.ansung.dino.data.local.dao

import androidx.room.*
import dev.ansung.dino.data.local.entities.FollowUpEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FollowUpDao {
    @Query("SELECT * FROM follow_ups WHERE fossilId = :fossilId ORDER BY timestamp ASC")
    fun getFollowUpsForFossil(fossilId: Long): Flow<List<FollowUpEntity>>

    @Insert
    suspend fun insertFollowUp(followUp: FollowUpEntity): Long

    @Query("UPDATE follow_ups SET answer = :answer WHERE id = :id")
    suspend fun updateAnswer(id: Long, answer: String)

    @Query("UPDATE follow_ups SET truncated = :truncated WHERE id = :id")
    suspend fun updateTruncated(id: Long, truncated: Boolean)

    @Query("DELETE FROM follow_ups WHERE fossilId = :fossilId")
    suspend fun deleteFollowUpsForFossil(fossilId: Long)
}
