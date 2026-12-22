package com.example.data

import kotlinx.coroutines.flow.Flow

class StopAlarmRepository(private val dao: StopAlarmDao) {
    val allAlarms: Flow<List<StopAlarm>> = dao.observeAllAlarms()
    val activeAlarms: Flow<List<StopAlarm>> = dao.observeActiveAlarms()

    suspend fun getActiveAlarms(): List<StopAlarm> = dao.getActiveAlarms()

    suspend fun getById(id: Long): StopAlarm? = dao.getAlarmById(id)

    suspend fun save(alarm: StopAlarm): Long {
        return if (alarm.id == 0L) {
            dao.insertAlarm(alarm)
        } else {
            dao.updateAlarm(alarm)
            alarm.id
        }
    }

    suspend fun delete(id: Long) = dao.deleteAlarmById(id)

    suspend fun setActive(id: Long, active: Boolean) = dao.setAlarmActive(id, active)

    suspend fun setPreAlertTriggered(id: Long, triggered: Boolean) =
        dao.setPreAlertTriggered(id, triggered)

    suspend fun markTriggered(id: Long, timestamp: Long = System.currentTimeMillis()) =
        dao.markAlarmTriggered(id, timestamp)
}
