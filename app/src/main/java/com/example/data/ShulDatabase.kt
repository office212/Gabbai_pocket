package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CongregantEntity::class,
        PledgeEntity::class,
        AnnouncementEntity::class,
        ScheduleOverrideEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ShulDatabase : RoomDatabase() {
    abstract fun congregantDao(): CongregantDao
    abstract fun pledgeDao(): PledgeDao
    abstract fun announcementDao(): AnnouncementDao
    abstract fun scheduleDao(): ScheduleDao

    companion object {
        @Volatile
        private var INSTANCE: ShulDatabase? = null

        fun getInstance(context: Context): ShulDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    ShulDatabase::class.java,
                    "pocket_shul_gabbai.db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
