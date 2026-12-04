package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [EmployeeEntity::class, AttendanceRecordEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class AttendanceDatabase : RoomDatabase() {
  abstract fun attendanceDao(): AttendanceDao

  companion object {
    @Volatile
    private var INSTANCE: AttendanceDatabase? = null

    fun getInstance(context: Context): AttendanceDatabase {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                AttendanceDatabase::class.java,
                "absensiku_db",
              )
              .build()
              .also { INSTANCE = it }
        }
    }
  }
}
