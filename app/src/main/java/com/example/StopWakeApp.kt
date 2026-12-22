package com.example

import android.app.Application
import com.example.data.PreferencesRepository
import com.example.data.StopAlarmRepository
import com.example.data.StopWakeDatabase
import com.example.geofence.GeofenceManager
import com.example.geofence.NotificationHelper
import org.maplibre.android.MapLibre

class StopWakeApp : Application() {
    lateinit var database: StopWakeDatabase
        private set

    lateinit var alarmRepository: StopAlarmRepository
        private set

    lateinit var preferencesRepository: PreferencesRepository
        private set

    lateinit var geofenceManager: GeofenceManager
        private set

    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this)
        database = StopWakeDatabase.getInstance(this)
        alarmRepository = StopAlarmRepository(database.stopAlarmDao())
        preferencesRepository = PreferencesRepository(this)
        geofenceManager = GeofenceManager(this)
        NotificationHelper.createChannels(this)
    }
}
