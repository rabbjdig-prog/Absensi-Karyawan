package com.example.data

import com.example.data.local.AttendanceDao
import com.example.data.local.AttendanceRecordEntity
import com.example.data.local.EmployeeEntity
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class EmployeeLookupResult(
  val nama: String?,
  val source: String?,
)

class AttendanceRepository(
  private val dao: AttendanceDao,
  private val httpClient: OkHttpClient,
) {

  fun observeAttendance(query: String): Flow<List<AttendanceRecordEntity>> {
    val trimmed = query.trim()
    return if (trimmed.isEmpty()) {
      dao.observeAllAttendance()
    } else {
      dao.observeAttendanceFiltered(trimmed)
    }
  }

  fun observeEmployees(): Flow<List<EmployeeEntity>> = dao.observeEmployees()

  suspend fun saveEmployee(nik: String, nama: String) {
    val cleanNik = nik.trim()
    val cleanNama = nama.trim()
    if (cleanNik.isNotEmpty() && cleanNama.isNotEmpty()) {
      dao.upsertEmployee(EmployeeEntity(nik = cleanNik, nama = cleanNama))
    }
  }

  suspend fun lookupEmployeeName(nik: String, gasUrl: String): EmployeeLookupResult {
    val cleanNik = nik.trim()
    if (cleanNik.isEmpty()) return EmployeeLookupResult(null, null)

    // 1. Jika URL Google Apps Script sudah dikonfigurasi, prioritaskan lookup langsung dari Sheet Data_Karyawan
    if (!gasUrl.contains("YOUR_SCRIPT_ID") && gasUrl.startsWith("http")) {
      val remoteName = fetchEmployeeNameFromDataKaryawan(cleanNik, gasUrl)
      if (!remoteName.isNullOrBlank()) {
        dao.upsertEmployee(EmployeeEntity(nik = cleanNik, nama = remoteName))
        return EmployeeLookupResult(remoteName, "Sheet ${AttendanceConfig.EMPLOYEE_SHEET_NAME}")
      }
    }

    // 2. Fallback ke cache lokal Room (hasil sinkronisasi Sheet Data_Karyawan / absensi sebelumnya)
    val localEmployee = dao.findEmployeeByNik(cleanNik)
    if (localEmployee != null && localEmployee.nama.isNotBlank()) {
      return EmployeeLookupResult(
        localEmployee.nama,
        "Cache ${AttendanceConfig.EMPLOYEE_SHEET_NAME}",
      )
    }

    return EmployeeLookupResult(null, null)
  }

  suspend fun syncEmployeesFromDataKaryawan(gasUrl: String): Result<Int> {
    if (gasUrl.contains("YOUR_SCRIPT_ID") || !gasUrl.startsWith("http")) {
      return Result.failure(
        IllegalStateException("URL Google Apps Script belum dikonfigurasi.")
      )
    }

    return withContext(Dispatchers.IO) {
      runCatching {
        val separator = if (gasUrl.contains("?")) "&" else "?"
        val encodedSheet = URLEncoder.encode(AttendanceConfig.EMPLOYEE_SHEET_NAME, "UTF-8")
        val url = "${gasUrl}${separator}action=getKaryawan&sheet=$encodedSheet"
        val request = Request.Builder().url(url).get().build()

        httpClient.newCall(request).execute().use { response ->
          if (!response.isSuccessful) {
            throw IllegalStateException("HTTP ${response.code}")
          }
          val body = response.body?.string().orEmpty().trim()
          val rows = parseEmployeeRows(body)
          rows.forEach { (empNik, empNama) ->
            dao.upsertEmployee(EmployeeEntity(nik = empNik, nama = empNama))
          }
          rows.size
        }
      }
    }
  }

  private suspend fun fetchEmployeeNameFromDataKaryawan(nik: String, gasUrl: String): String? =
    withContext(Dispatchers.IO) {
      runCatching {
        val separator = if (gasUrl.contains("?")) "&" else "?"
        val encodedNik = URLEncoder.encode(nik, "UTF-8")
        val encodedSheet = URLEncoder.encode(AttendanceConfig.EMPLOYEE_SHEET_NAME, "UTF-8")
        val url = "${gasUrl}${separator}action=lookup&sheet=$encodedSheet&nik=$encodedNik"
        val request = Request.Builder().url(url).get().build()

        httpClient.newCall(request).execute().use { response ->
          if (!response.isSuccessful) return@use null
          val body = response.body?.string().orEmpty().trim()
          if (body.isEmpty()) return@use null

          if (body.startsWith("{")) {
            val json = JSONObject(body)
            val direct = extractNameFromObject(json)
            if (!direct.isNullOrBlank()) return@use direct

            val dataObj = json.optJSONObject("data")
            val nested = dataObj?.let(::extractNameFromObject)
            if (!nested.isNullOrBlank()) return@use nested
          }

          // Jika GAS mengembalikan daftar baris dari Sheet Data_Karyawan, cari yang sesuai NIK & cache semua
          val rows = parseEmployeeRows(body)
          if (rows.isNotEmpty()) {
            rows.forEach { (rowNik, rowNama) ->
              dao.upsertEmployee(EmployeeEntity(nik = rowNik, nama = rowNama))
            }
            return@use rows.firstOrNull { it.first.equals(nik, ignoreCase = true) }?.second
          }

          null
        }
      }.getOrNull()
    }

  private fun parseEmployeeRows(body: String): List<Pair<String, String>> {
    if (body.isEmpty()) return emptyList()

    val array: JSONArray =
      when {
        body.startsWith("[") -> JSONArray(body)
        body.startsWith("{") -> {
          val obj = JSONObject(body)
          if (obj.optString("status") == "error") {
            throw IllegalStateException(
              obj.optString("message").ifBlank { "Gagal membaca Sheet ${AttendanceConfig.EMPLOYEE_SHEET_NAME}." }
            )
          }
          obj.optJSONArray("data")
            ?: obj.optJSONArray("karyawan")
            ?: obj.optJSONArray("Data_Karyawan")
            ?: obj.optJSONArray("records")
            ?: obj.optJSONArray("rows")
            ?: JSONArray()
        }
        else -> JSONArray()
      }

    val result = mutableListOf<Pair<String, String>>()
    for (i in 0 until array.length()) {
      val entry = array.opt(i) ?: continue
      when (entry) {
        is JSONObject -> {
          val nik = extractNikFromObject(entry)?.trim().orEmpty()
          val nama = extractNameFromObject(entry)?.trim().orEmpty()
          if (nik.isNotEmpty() && nama.isNotEmpty() && !nik.equals("nik", ignoreCase = true)) {
            result.add(nik to nama)
          }
        }
        is JSONArray -> {
          // Mendukung format 2D array langsung dari sheet.getDataRange().getValues() -> [NIK, Nama]
          if (entry.length() >= 2) {
            val col0 = entry.opt(0)?.toString()?.trim().orEmpty()
            val col1 = entry.opt(1)?.toString()?.trim().orEmpty()
            if (
              col0.isNotEmpty() &&
                col1.isNotEmpty() &&
                !col0.equals("nik", ignoreCase = true) &&
                !col0.equals("no", ignoreCase = true)
            ) {
              result.add(col0 to col1)
            } else if (entry.length() >= 3 && col0.equals("no", ignoreCase = true).not()) {
              val col2 = entry.opt(2)?.toString()?.trim().orEmpty()
              if (col1.isNotEmpty() && col2.isNotEmpty() && !col1.equals("nik", ignoreCase = true)) {
                result.add(col1 to col2)
              }
            }
          }
        }
      }
    }
    return result
  }

  private fun extractNikFromObject(obj: JSONObject): String? {
    val keys = listOf("nik", "NIK", "Nik", "id", "ID", "no_induk", "No_Induk")
    for (key in keys) {
      val v = obj.optString(key).trim()
      if (v.isNotEmpty() && !v.equals("null", ignoreCase = true)) return v
    }
    return null
  }

  private fun extractNameFromObject(obj: JSONObject): String? {
    val keys =
      listOf(
        "nama",
        "Nama",
        "NAMA",
        "nama_karyawan",
        "Nama_Karyawan",
        "Nama Karyawan",
        "name",
        "Name",
      )
    for (key in keys) {
      val v = obj.optString(key).trim()
      if (v.isNotEmpty() && !v.equals("null", ignoreCase = true)) return v
    }
    return null
  }

  suspend fun submitAttendance(
    nama: String,
    nik: String,
    status: String,
    latitude: Double,
    longitude: Double,
    jarakMeters: Int,
    imageBase64: String,
    gasUrl: String,
  ): Result<String> {
    val cleanNama = nama.trim()
    val cleanNik = nik.trim()

    val payload =
      JSONObject()
        .put("nama", cleanNama)
        .put("nik", cleanNik)
        .put("status", status)
        .put("latitude", latitude)
        .put("longitude", longitude)
        .put("jarak", jarakMeters)
        .put("image", imageBase64)
        .toString()

    return try {
      val resultMsg =
        withContext(Dispatchers.IO) {
          val mediaType = "text/plain;charset=utf-8".toMediaType()
          val request =
            Request.Builder()
              .url(gasUrl)
              .post(payload.toRequestBody(mediaType))
              .build()

          httpClient.newCall(request).execute().use { response ->
            val bodyText = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
              throw IllegalStateException("HTTP ${response.code}")
            }
            val parsed = runCatching { JSONObject(bodyText) }.getOrNull()
            if (parsed?.optString("status") == "error") {
              throw IllegalStateException(
                parsed.optString("message").ifBlank { "Gagal memproses di server." }
              )
            }
            parsed?.optString("message")?.takeIf { it.isNotBlank() }
              ?: "Absensi $status untuk $cleanNama (NIK: $cleanNik) berhasil dicatat pada jarak $jarakMeters meter."
          }
        }

      dao.upsertEmployee(EmployeeEntity(nik = cleanNik, nama = cleanNama))
      dao.insertAttendance(
        AttendanceRecordEntity(
          nama = cleanNama,
          nik = cleanNik,
          status = status,
          latitude = latitude,
          longitude = longitude,
          jarakMeters = jarakMeters,
          timestampMillis = System.currentTimeMillis(),
          syncedToServer = true,
          serverMessage = resultMsg,
        )
      )
      Result.success(resultMsg)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun syncAttendanceHistoryFromGas(nikFilter: String?, gasUrl: String): Result<Int> {
    if (gasUrl.contains("YOUR_SCRIPT_ID") || !gasUrl.startsWith("http")) {
      return Result.failure(
        IllegalStateException("URL Google Apps Script belum dikonfigurasi.")
      )
    }

    return withContext(Dispatchers.IO) {
      runCatching {
        val separator = if (gasUrl.contains("?")) "&" else "?"
        val nikParam =
          if (!nikFilter.isNullOrBlank()) {
            "&nik=${URLEncoder.encode(nikFilter.trim(), "UTF-8")}"
          } else {
            ""
          }
        val url = "${gasUrl}${separator}action=history$nikParam"
        val request = Request.Builder().url(url).get().build()

        httpClient.newCall(request).execute().use { response ->
          if (!response.isSuccessful) {
            throw IllegalStateException("HTTP ${response.code}")
          }
          val body = response.body?.string().orEmpty().trim()
          val array: JSONArray =
            when {
              body.startsWith("[") -> JSONArray(body)
              body.startsWith("{") -> {
                val obj = JSONObject(body)
                if (obj.optString("status") == "error") {
                  throw IllegalStateException(
                    obj.optString("message").ifBlank { "Gagal mengambil riwayat." }
                  )
                }
                obj.optJSONArray("data")
                  ?: obj.optJSONArray("records")
                  ?: JSONArray()
              }
              else -> JSONArray()
            }

          var syncedCount = 0
          for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val itemNik = extractNikFromObject(item)?.trim().orEmpty()
            val itemNama = extractNameFromObject(item)?.trim().orEmpty()
            val itemStatus = item.optString("status").ifBlank { "Clock In" }.trim()
            if (itemNik.isEmpty() || itemNama.isEmpty()) continue

            val lat = item.optDouble("latitude", 0.0)
            val lng = item.optDouble("longitude", 0.0)
            val jarak = item.optInt("jarak", 0)
            val ts = parseTimestamp(item.opt("timestamp") ?: item.opt("waktu") ?: item.opt("date"))
            val remoteKey = "${itemNik}_${itemStatus}_$ts"

            if (dao.findByRemoteKey(remoteKey) == null) {
              dao.insertAttendance(
                AttendanceRecordEntity(
                  remoteKey = remoteKey,
                  nama = itemNama,
                  nik = itemNik,
                  status = itemStatus,
                  latitude = lat,
                  longitude = lng,
                  jarakMeters = jarak,
                  timestampMillis = ts,
                  syncedToServer = true,
                )
              )
            }
            dao.upsertEmployee(EmployeeEntity(nik = itemNik, nama = itemNama))
            syncedCount++
          }
          syncedCount
        }
      }
    }
  }

  private fun parseTimestamp(raw: Any?): Long {
    if (raw is Number) {
      val v = raw.toLong()
      return if (v < 1_000_000_000_000L) v * 1000L else v
    }
    val text = raw?.toString()?.trim().orEmpty()
    if (text.isEmpty()) return System.currentTimeMillis()
    text.toLongOrNull()?.let { num ->
      return if (num < 1_000_000_000_000L) num * 1000L else num
    }
    val formats =
      listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd HH:mm:ss",
        "dd/MM/yyyy HH:mm:ss",
        "yyyy-MM-dd",
      )
    for (pattern in formats) {
      val parsed =
        runCatching {
          SimpleDateFormat(pattern, Locale.US).parse(text)?.time
        }.getOrNull()
      if (parsed != null) return parsed
    }
    return System.currentTimeMillis()
  }
}
