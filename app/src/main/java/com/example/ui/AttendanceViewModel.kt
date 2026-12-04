package com.example.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.location.Location
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AttendanceConfig
import com.example.data.AttendanceRepository
import com.example.data.BarcodePayloadParser
import com.example.data.LocationTracker
import com.example.data.local.AttendanceDatabase
import com.example.data.local.AttendanceRecordEntity
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

enum class AttendanceStatus(val label: String) {
  CLOCK_IN("Clock In"),
  CLOCK_OUT("Clock Out"),
}

sealed interface AutoFillStatus {
  data object Idle : AutoFillStatus
  data object Searching : AutoFillStatus
  data class Found(val source: String) : AutoFillStatus
  data object NotFound : AutoFillStatus
}

data class NotificationBanner(
  val isSuccess: Boolean,
  val title: String,
  val message: String,
)

data class AttendanceUiState(
  val nama: String = "",
  val nik: String = "",
  val autoFillStatus: AutoFillStatus = AutoFillStatus.Idle,
  val status: AttendanceStatus = AttendanceStatus.CLOCK_IN,
  val latitude: Double? = null,
  val longitude: Double? = null,
  val accuracyMeters: Float? = null,
  val distanceMeters: Double? = null,
  val gpsError: String? = null,
  val isRefreshingGps: Boolean = false,
  val capturedBitmap: Bitmap? = null,
  val capturedImageBase64: String? = null,
  val photoSizeKb: Int? = null,
  val cameraError: String? = null,
  val gasUrlOverride: String = "",
  val isSubmitting: Boolean = false,
  val isSyncingEmployees: Boolean = false,
  val isSyncingHistory: Boolean = false,
  val historySyncMessage: String? = null,
  val notification: NotificationBanner? = null,
) {
  val isWithinRange: Boolean
    get() = distanceMeters != null && distanceMeters <= AttendanceConfig.MAX_RADIUS_METERS

  val canSubmit: Boolean
    get() = isWithinRange && capturedImageBase64 != null && !isSubmitting
}

@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceViewModel(application: Application) : AndroidViewModel(application) {

  private val prefs =
    application.getSharedPreferences("absensiku_prefs", Context.MODE_PRIVATE)
  private val locationTracker = LocationTracker(application)

  private val httpClient =
    OkHttpClient.Builder()
      .connectTimeout(20, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      .writeTimeout(30, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build()

  private val repository =
    AttendanceRepository(
      dao = AttendanceDatabase.getInstance(application).attendanceDao(),
      httpClient = httpClient,
    )

  private val _uiState =
    MutableStateFlow(
      AttendanceUiState(
        gasUrlOverride = prefs.getString(KEY_GAS_URL, "").orEmpty(),
      )
    )
  val uiState: StateFlow<AttendanceUiState> = _uiState.asStateFlow()

  private val _historyQuery = MutableStateFlow("")
  val historyQuery: StateFlow<String> = _historyQuery.asStateFlow()

  val attendanceHistory: StateFlow<List<AttendanceRecordEntity>> =
    _historyQuery
      .flatMapLatest { query -> repository.observeAttendance(query) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
      )

  val employeeCount: StateFlow<Int> =
    repository
      .observeEmployees()
      .map { it.size }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0,
      )

  private var lookupJob: Job? = null

  init {
    val initialUrl = activeGasUrl()
    if (!initialUrl.contains("YOUR_SCRIPT_ID") && initialUrl.startsWith("http")) {
      syncEmployeesFromSheet(silent = true)
    }
  }

  private fun activeGasUrl(): String =
    _uiState.value.gasUrlOverride.ifBlank { AttendanceConfig.GAS_WEB_APP_URL }

  fun updateNama(value: String) {
    _uiState.update { it.copy(nama = value) }
  }

  fun updateNik(value: String) {
    _uiState.update {
      it.copy(
        nik = value,
        autoFillStatus =
          if (value.isBlank()) AutoFillStatus.Idle else AutoFillStatus.Searching,
      )
    }
    scheduleEmployeeLookup(nik = value, debounceMillis = 350L)
  }

  fun onBarcodeScanned(rawValue: String) {
    val parsed = BarcodePayloadParser.parse(rawValue)
    if (parsed.nik.isBlank()) return

    lookupJob?.cancel()
    if (!parsed.nama.isNullOrBlank()) {
      _uiState.update {
        it.copy(
          nik = parsed.nik,
          nama = parsed.nama,
          autoFillStatus = AutoFillStatus.Found("Barcode"),
          notification =
            NotificationBanner(
              isSuccess = true,
              title = "Barcode Terbaca",
              message = "NIK ${parsed.nik} (${parsed.nama}) berhasil diisi otomatis.",
            ),
        )
      }
      viewModelScope.launch { repository.saveEmployee(parsed.nik, parsed.nama) }
    } else {
      _uiState.update {
        it.copy(
          nik = parsed.nik,
          autoFillStatus = AutoFillStatus.Searching,
        )
      }
      scheduleEmployeeLookup(nik = parsed.nik, debounceMillis = 0L)
    }
  }

  private fun scheduleEmployeeLookup(nik: String, debounceMillis: Long) {
    lookupJob?.cancel()
    val cleanNik = nik.trim()
    if (cleanNik.isEmpty()) {
      _uiState.update { it.copy(autoFillStatus = AutoFillStatus.Idle) }
      return
    }

    lookupJob =
      viewModelScope.launch {
        if (debounceMillis > 0L) delay(debounceMillis)
        val result = repository.lookupEmployeeName(cleanNik, activeGasUrl())
        if (_uiState.value.nik.trim() != cleanNik) return@launch

        if (!result.nama.isNullOrBlank()) {
          _uiState.update {
            it.copy(
              nama = result.nama,
              autoFillStatus = AutoFillStatus.Found(result.source ?: "Database"),
            )
          }
        } else {
          _uiState.update { it.copy(autoFillStatus = AutoFillStatus.NotFound) }
        }
      }
  }

  fun updateHistoryQuery(query: String) {
    _historyQuery.value = query
  }

  fun syncHistoryFromServer() {
    val filterNik = _historyQuery.value.trim().ifBlank { _uiState.value.nik.trim() }.ifBlank { null }
    _uiState.update { it.copy(isSyncingHistory = true, historySyncMessage = null) }

    viewModelScope.launch {
      val result = repository.syncAttendanceHistoryFromGas(filterNik, activeGasUrl())
      result
        .onSuccess { count ->
          _uiState.update {
            it.copy(
              isSyncingHistory = false,
              historySyncMessage =
                if (count > 0) "Berhasil menyinkronkan $count data kehadiran dari server."
                else "Data kehadiran sudah mutakhir.",
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isSyncingHistory = false,
              historySyncMessage = err.message ?: "Gagal menyinkronkan data dari server.",
            )
          }
        }
    }
  }

  fun updateStatus(status: AttendanceStatus) {
    _uiState.update { it.copy(status = status) }
  }

  fun saveGasUrlOverride(url: String) {
    val trimmed = url.trim()
    prefs.edit().putString(KEY_GAS_URL, trimmed).apply()
    _uiState.update {
      it.copy(
        gasUrlOverride = trimmed,
        notification =
          NotificationBanner(
            isSuccess = true,
            title = "Pengaturan Disimpan",
            message = "URL Google Apps Script diperbarui. Menyinkronkan Sheet Data_Karyawan...",
          ),
      )
    }
    syncEmployeesFromSheet(silent = false)
  }

  fun syncEmployeesFromSheet(silent: Boolean = false) {
    val url = activeGasUrl()
    if (url.contains("YOUR_SCRIPT_ID")) {
      if (!silent) {
        _uiState.update {
          it.copy(
            notification =
              NotificationBanner(
                isSuccess = false,
                title = "URL Backend Belum Dikonfigurasi",
                message = "Masukkan URL Google Apps Script terlebih dahulu untuk menyinkronkan Sheet Data_Karyawan.",
              )
          )
        }
      }
      return
    }

    _uiState.update { it.copy(isSyncingEmployees = true) }
    viewModelScope.launch {
      val result = repository.syncEmployeesFromDataKaryawan(url)
      result
        .onSuccess { count ->
          _uiState.update { state ->
            state.copy(
              isSyncingEmployees = false,
              notification =
                if (silent) state.notification
                else NotificationBanner(
                  isSuccess = true,
                  title = "Sinkronisasi Data_Karyawan Berhasil",
                  message = "$count data karyawan dari Sheet Data_Karyawan berhasil dimuat.",
                ),
            )
          }
        }
        .onFailure { err ->
          _uiState.update { state ->
            state.copy(
              isSyncingEmployees = false,
              notification =
                if (silent) state.notification
                else NotificationBanner(
                  isSuccess = false,
                  title = "Gagal Sinkronisasi Data_Karyawan",
                  message = err.message ?: "Pastikan script GAS mendukung action=getKaryawan&sheet=Data_Karyawan.",
                ),
            )
          }
        }
    }
  }

  fun dismissNotification() {
    _uiState.update { it.copy(notification = null) }
  }

  fun setCameraError(message: String?) {
    _uiState.update { it.copy(cameraError = message) }
  }

  fun startLocationUpdates() {
    _uiState.update { it.copy(isRefreshingGps = true, gpsError = null) }
    locationTracker.startContinuousUpdates(
      onLocation = ::handleNewLocation,
      onError = { err ->
        _uiState.update {
          it.copy(
            isRefreshingGps = false,
            gpsError = err,
            latitude = null,
            longitude = null,
            distanceMeters = null,
          )
        }
      },
    )
  }

  fun stopLocationUpdates() {
    locationTracker.stopContinuousUpdates()
  }

  fun refreshLocationOnce() {
    _uiState.update { it.copy(isRefreshingGps = true, gpsError = null) }
    locationTracker.requestSingleUpdate(
      onSuccess = ::handleNewLocation,
      onError = { err ->
        _uiState.update {
          it.copy(
            isRefreshingGps = false,
            gpsError = err,
            latitude = null,
            longitude = null,
            distanceMeters = null,
          )
        }
      },
    )
  }

  private fun handleNewLocation(location: Location) {
    val distance =
      AttendanceConfig.calculateHaversineDistanceMeters(
        lat1 = location.latitude,
        lon1 = location.longitude,
      )
    _uiState.update {
      it.copy(
        latitude = location.latitude,
        longitude = location.longitude,
        accuracyMeters = if (location.hasAccuracy()) location.accuracy else null,
        distanceMeters = distance,
        gpsError = null,
        isRefreshingGps = false,
      )
    }
  }

  fun onPhotoCaptured(rawBitmap: Bitmap, rotationDegrees: Int, mirrorHorizontally: Boolean) {
    viewModelScope.launch(Dispatchers.Default) {
      val matrix = Matrix().apply {
        if (rotationDegrees != 0) {
          postRotate(rotationDegrees.toFloat())
        }
        if (mirrorHorizontally) {
          postScale(-1f, 1f)
        }
      }

      val orientedBitmap =
        Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)

      val maxWidth = 720
      val scale = min(1f, maxWidth.toFloat() / orientedBitmap.width.toFloat())
      val finalBitmap =
        if (scale < 1f) {
          val targetW = (orientedBitmap.width * scale).roundToInt().coerceAtLeast(1)
          val targetH = (orientedBitmap.height * scale).roundToInt().coerceAtLeast(1)
          Bitmap.createScaledBitmap(orientedBitmap, targetW, targetH, true)
        } else {
          orientedBitmap
        }

      val outputStream = ByteArrayOutputStream()
      finalBitmap.compress(Bitmap.CompressFormat.JPEG, 70, outputStream)
      val jpegBytes = outputStream.toByteArray()
      val base64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
      val dataUri = "data:image/jpeg;base64,$base64"
      val approxKb = (jpegBytes.size / 1024.0).roundToInt().coerceAtLeast(1)

      _uiState.update {
        it.copy(
          capturedBitmap = finalBitmap,
          capturedImageBase64 = dataUri,
          photoSizeKb = approxKb,
          cameraError = null,
        )
      }
    }
  }

  fun retakePhoto() {
    _uiState.update {
      it.copy(
        capturedBitmap = null,
        capturedImageBase64 = null,
        photoSizeKb = null,
      )
    }
  }

  fun submitAttendance() {
    val state = _uiState.value
    val nama = state.nama.trim()
    val nik = state.nik.trim()

    if (nama.isEmpty() || nik.isEmpty()) {
      _uiState.update {
        it.copy(
          notification =
            NotificationBanner(
              isSuccess = false,
              title = "Data Belum Lengkap",
              message = "Mohon isi Nama Karyawan dan NIK sebelum mengirim absensi.",
            )
        )
      }
      return
    }

    val lat = state.latitude
    val lng = state.longitude
    val dist = state.distanceMeters
    if (lat == null || lng == null || dist == null || dist > AttendanceConfig.MAX_RADIUS_METERS) {
      _uiState.update {
        it.copy(
          notification =
            NotificationBanner(
              isSuccess = false,
              title = "Di Luar Jangkauan",
              message =
                "Jarak Anda melebihi batas maksimal ${AttendanceConfig.MAX_RADIUS_METERS.toInt()} meter dari kantor.",
            )
        )
      }
      return
    }

    val imageBase64 = state.capturedImageBase64
    if (imageBase64 == null) {
      _uiState.update {
        it.copy(
          notification =
            NotificationBanner(
              isSuccess = false,
              title = "Foto Belum Diambil",
              message = "Silakan ambil foto selfie terlebih dahulu.",
            )
        )
      }
      return
    }

    val targetUrl = activeGasUrl()
    if (targetUrl.contains("YOUR_SCRIPT_ID")) {
      _uiState.update {
        it.copy(
          notification =
            NotificationBanner(
              isSuccess = false,
              title = "URL Backend Belum Dikonfigurasi",
              message =
                "Silakan ganti GAS_WEB_APP_URL atau atur melalui ikon pengaturan di kanan atas dengan URL deployment Google Apps Script Anda.",
            )
        )
      }
      return
    }

    _uiState.update { it.copy(isSubmitting = true, notification = null) }

    viewModelScope.launch {
      val result =
        repository.submitAttendance(
          nama = nama,
          nik = nik,
          status = state.status.label,
          latitude = lat,
          longitude = lng,
          jarakMeters = dist.roundToInt(),
          imageBase64 = imageBase64,
          gasUrl = targetUrl,
        )

      result
        .onSuccess { msg ->
          _uiState.update {
            it.copy(
              isSubmitting = false,
              capturedBitmap = null,
              capturedImageBase64 = null,
              photoSizeKb = null,
              notification =
                NotificationBanner(
                  isSuccess = true,
                  title = "Absensi ${state.status.label} Berhasil",
                  message = msg,
                ),
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isSubmitting = false,
              notification =
                NotificationBanner(
                  isSuccess = false,
                  title = "Gagal Mengirim Absensi",
                  message =
                    "Terjadi kendala koneksi atau server (${err.message ?: "Network Error"}). Silakan coba lagi.",
                ),
            )
          }
        }
    }
  }

  override fun onCleared() {
    locationTracker.stopContinuousUpdates()
    super.onCleared()
  }

  private companion object {
    const val KEY_GAS_URL = "absensiku_gas_url"
  }
}
