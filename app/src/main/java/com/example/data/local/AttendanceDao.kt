package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AttendanceDao {

  @Query("SELECT * FROM employees WHERE nik = :nik LIMIT 1")
  suspend fun findEmployeeByNik(nik: String): EmployeeEntity?

  @Query("SELECT * FROM employees ORDER BY updatedAt DESC")
  fun observeEmployees(): Flow<List<EmployeeEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertEmployee(employee: EmployeeEntity)

  @Query("SELECT * FROM attendance_records ORDER BY timestampMillis DESC")
  fun observeAllAttendance(): Flow<List<AttendanceRecordEntity>>

  @Query("SELECT * FROM attendance_records WHERE nik LIKE '%' || :nikQuery || '%' OR nama LIKE '%' || :nikQuery || '%' ORDER BY timestampMillis DESC")
  fun observeAttendanceFiltered(nikQuery: String): Flow<List<AttendanceRecordEntity>>

  @Query("SELECT * FROM attendance_records WHERE remoteKey = :remoteKey LIMIT 1")
  suspend fun findByRemoteKey(remoteKey: String): AttendanceRecordEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAttendance(record: AttendanceRecordEntity)
}
