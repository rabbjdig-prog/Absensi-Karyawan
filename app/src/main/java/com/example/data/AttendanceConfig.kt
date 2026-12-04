package com.example.data

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object AttendanceConfig {
  const val OFFICE_LAT = -6.917464
  const val OFFICE_LNG = 107.619123
  const val MAX_RADIUS_METERS = 100.0
  const val GAS_WEB_APP_URL = "https://script.google.com/macros/s/YOUR_SCRIPT_ID/exec"
  const val EMPLOYEE_SHEET_NAME = "Data_Karyawan"

  fun calculateHaversineDistanceMeters(
    lat1: Double,
    lon1: Double,
    lat2: Double = OFFICE_LAT,
    lon2: Double = OFFICE_LNG,
  ): Double {
    val earthRadiusMeters = 6_371_000.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a =
      sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(lat1)) *
          cos(Math.toRadians(lat2)) *
          sin(dLon / 2) *
          sin(dLon / 2)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    return earthRadiusMeters * c
  }
}
