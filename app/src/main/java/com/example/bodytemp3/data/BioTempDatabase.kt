package com.example.bodytemp3.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [TemperatureRecord::class],
    version = 2,
    exportSchema = false
)
abstract class BioTempDatabase : RoomDatabase() {
    abstract fun temperatureRecordDao(): TemperatureRecordDao

    companion object {
        @Volatile
        private var INSTANCE: BioTempDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE temperature_records ADD COLUMN tags TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE temperature_records ADD COLUMN isBasalMorning INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): BioTempDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BioTempDatabase::class.java,
                    "biotemp_database.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
