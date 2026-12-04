package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "employees")
data class EmployeeEntity(
  @PrimaryKey val nik: String,
  val nama: String,
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "attendance_records",
  indices = [Index(value = ["nik"]), Index(value = ["remoteKey"], unique = true)],
)
data class AttendanceRecordEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val remoteKey: String? = null,
  val nama: String,
  val nik: String,
  val status: String,
  val latitude: Double,
  val longitude: Double,
  val jarakMeters: Int,
  val timestampMillis: Long = System.currentTimeMillis(),
  val syncedToServer: Boolean = true,
  val serverMessage: String? = null,
)
