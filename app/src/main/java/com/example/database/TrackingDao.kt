package com.example.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackingDao {
    @Query("SELECT * FROM tracking_records ORDER BY timestamp DESC")
    fun getAllRecords(): Flow<List<TrackingRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: TrackingRecord): Long

    @Query("UPDATE tracking_records SET notes = :notes WHERE id = :id")
    suspend fun updateNotes(id: Int, notes: String)

    @Delete
    suspend fun deleteRecord(record: TrackingRecord)

    @Query("DELETE FROM tracking_records")
    suspend fun clearHistory()
}
