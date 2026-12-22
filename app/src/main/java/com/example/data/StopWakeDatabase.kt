package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class StopWakeConverters {
    @TypeConverter
    fun fromTransitMode(value: TransitMode): String = value.name

    @TypeConverter
    fun toTransitMode(value: String): TransitMode =
        runCatching { TransitMode.valueOf(value) }.getOrDefault(TransitMode.TRAIN)

    @TypeConverter
    fun fromAlertSoundType(value: AlertSoundType): String = value.name

    @TypeConverter
    fun toAlertSoundType(value: String): AlertSoundType =
        runCatching { AlertSoundType.valueOf(value) }.getOrDefault(AlertSoundType.ALARM_URGENT)

    @TypeConverter
    fun fromVibrationPattern(value: VibrationPattern): String = value.name

    @TypeConverter
    fun toVibrationPattern(value: String): VibrationPattern =
        runCatching { VibrationPattern.valueOf(value) }.getOrDefault(VibrationPattern.RAPID_PULSE)
}

@Database(entities = [StopAlarm::class], version = 1, exportSchema = false)
@TypeConverters(StopWakeConverters::class)
abstract class StopWakeDatabase : RoomDatabase() {
    abstract fun stopAlarmDao(): StopAlarmDao

    companion object {
        @Volatile
        private var INSTANCE: StopWakeDatabase? = null

        fun getInstance(context: Context): StopWakeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StopWakeDatabase::class.java,
                    "stopwake.db",
                ).fallbackToDestructiveMigration(true).build().also { INSTANCE = it }
            }
        }
    }
}
