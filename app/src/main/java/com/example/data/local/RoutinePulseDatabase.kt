package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        DailyAppUsageEntity::class,
        HourlyActivityBucketEntity::class,
        RoutineBlockEntity::class,
        WhitelistedAppEntity::class,
        OptimizationLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class RoutinePulseDatabase : RoomDatabase() {
    abstract fun dailyAppUsageDao(): DailyAppUsageDao
    abstract fun hourlyActivityDao(): HourlyActivityDao
    abstract fun routineBlockDao(): RoutineBlockDao
    abstract fun whitelistedAppDao(): WhitelistedAppDao
    abstract fun optimizationLogDao(): OptimizationLogDao

    companion object {
        @Volatile
        private var instance: RoutinePulseDatabase? = null

        fun getInstance(context: Context): RoutinePulseDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    RoutinePulseDatabase::class.java,
                    "routine_pulse_local.db"
                ).build().also { instance = it }
            }
        }
    }
}
