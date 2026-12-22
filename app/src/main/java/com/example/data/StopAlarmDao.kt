package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface StopAlarmDao {
    @Query("SELECT * FROM stop_alarms ORDER BY isActive DESC, createdAt DESC")
    fun observeAllAlarms(): Flow<List<StopAlarm>>

    @Query("SELECT * FROM stop_alarms WHERE isActive = 1 ORDER BY createdAt DESC")
    fun observeActiveAlarms(): Flow<List<StopAlarm>>

    @Query("SELECT * FROM stop_alarms WHERE isActive = 1")
    suspend fun getActiveAlarms(): List<StopAlarm>

    @Query("SELECT * FROM stop_alarms WHERE id = :id LIMIT 1")
    suspend fun getAlarmById(id: Long): StopAlarm?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlarm(alarm: StopAlarm): Long

    @Update
    suspend fun updateAlarm(alarm: StopAlarm)

    @Delete
    suspend fun deleteAlarm(alarm: StopAlarm)

    @Query("DELETE FROM stop_alarms WHERE id = :id")
    suspend fun deleteAlarmById(id: Long)

    @Query("UPDATE stop_alarms SET isActive = :active, preAlertTriggered = 0 WHERE id = :id")
    suspend fun setAlarmActive(id: Long, active: Boolean)

    @Query("UPDATE stop_alarms SET preAlertTriggered = :triggered WHERE id = :id")
    suspend fun setPreAlertTriggered(id: Long, triggered: Boolean)

    @Query("UPDATE stop_alarms SET lastTriggeredAt = :timestamp, isActive = 0, preAlertTriggered = 0 WHERE id = :id")
    suspend fun markAlarmTriggered(id: Long, timestamp: Long)
}
