package com.example.bodytemp3.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TemperatureRecordDao {

    @Query("SELECT * FROM temperature_records ORDER BY timestampMillis DESC")
    fun observeAllDesc(): Flow<List<TemperatureRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: TemperatureRecord): Long

    @Query("DELETE FROM temperature_records WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM temperature_records")
    suspend fun deleteAll()
}
