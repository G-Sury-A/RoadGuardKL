package com.kerala.roadguard.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [CameraEntity::class, PassLogEntity::class],
    version = 1,
    exportSchema = true
)
abstract class RadarDatabase : RoomDatabase() {
    abstract fun cameraDao(): CameraDao
    abstract fun passLogDao(): PassLogDao

    companion object {
        private const val DB_NAME = "roadguard_kl.db"

        fun create(context: Context): RadarDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                RadarDatabase::class.java,
                DB_NAME
            ).build()
        }
    }
}
