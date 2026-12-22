package com.example.attendance.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

// The single Room database for the app. Version 1, no schema files exported.
@Database(
    entities = [CenterEntity::class, PersonEntity::class, AttendanceEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun centerDao(): CenterDao
    abstract fun personDao(): PersonDao
    abstract fun attendanceDao(): AttendanceDao

    companion object {
        // Build (or reuse) the one database instance for the whole app.
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "attendance.db"
            ).build()
    }
}
