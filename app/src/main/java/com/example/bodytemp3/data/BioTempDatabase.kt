package com.example.bodytemp3.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TemperatureRecord::class],
    version = 1,
    exportSchema = false
)
abstract class BioTempDatabase : RoomDatabase() {
    abstract fun temperatureRecordDao(): TemperatureRecordDao

    companion object {
        @Volatile
        private var INSTANCE: BioTempDatabase? = null

        fun getInstance(context: Context): BioTempDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BioTempDatabase::class.java,
                    "biotemp_database.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
