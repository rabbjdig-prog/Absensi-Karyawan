package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun AttendanceScreen(
  uiState: AttendanceUiState,
  employeeCount: Int,
  hasCameraPermission: Boolean,
  isScannerOpen: Boolean,
  onOpenBarcodeScanner: () -> Unit,
  onNamaChange: (String) -> Unit,
  onNikChange: (String) -> Unit,
  onStatusChange: (AttendanceStatus) -> Unit,
  onRefreshGps: () -> Unit,
  onPhotoCaptured: (android.graphics.Bitmap, Int, Boolean) -> Unit,
  onRetakePhoto: () -> Unit,
  onCameraError: (String?) -> Unit,
  onRequestPermissions: () -> Unit,
  onSaveGasUrl: (String) -> Unit,
  onSyncEmployees: () -> Unit,
  onDismissNotification: () -> Unit,
  onSubmit: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showSettings by remember { mutableStateOf(false) }
  var gasUrlDraft by remember(uiState.gasUrlOverride) { mutableStateOf(uiState.gasUrlOverride) }
  var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }

  LaunchedEffect(Unit) {
    while (true) {
      nowMillis = System.currentTimeMillis()
      delay(1000L)
    }
  }

  val indonesianLocale = remember { Locale("id", "ID") }
  val dateFormatter = remember { SimpleDateFormat("EEEE, d MMMM yyyy", indonesianLocale) }
  val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", indonesianLocale) }
  val formattedDate = remember(nowMillis) { dateFormatter.format(Date(nowMillis)) }
  val formattedTime = remember(nowMillis) { timeFormatter.format(Date(nowMillis)) }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier =
        Modifier
          .widthIn(max = 560.dp)
          .fillMaxSize()
          .verticalScroll(rememberScrollState()),
    ) {
      // Top Hero Header
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .background(
              Brush.linearGradient(
                colors = listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF064E3B))
              )
            )
            .padding(horizontal = 20.dp, vertical = 20.dp),
      ) {
        Column {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Box(
                modifier =
                  Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF10B981).copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.LocationOn,
                  contentDescription = null,
                  tint = Color(0xFF34D399),
                  modifier = Modifier.size(24.dp),
                )
              }
              Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                  text = "Koperasi Rakyat Bersama Bangun Bangsa",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = Color.White,
                )
                Text(
                  text = "Presensi Selfie, Barcode & Geofencing",
                  style = MaterialTheme.typography.bodySmall,
                  color = Color(0xFFCBD5E1),
                )
              }
            }

            IconButton(
              onClick = { showSettings = !showSettings },
              modifier = Modifier.testTag("toggle_settings_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = "Pengaturan Endpoint GAS",
                tint = Color.White,
              )
            }
          }

          Spacer(modifier = Modifier.height(16.dp))

          Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White.copy(alpha = 0.1f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column {
                Text(
                  text = formattedDate,
                  style = MaterialTheme.typography.labelMedium,
                  color = Color(0xFFA7F3D0),
                )
                Text(
                  text = formattedTime,
                  style = MaterialTheme.typography.headlineSmall,
                  fontWeight = FontWeight.ExtraBold,
                  color = Color.White,
                )
              }

              Surface(
                shape = CircleShape,
                color = Color(0xFF10B981).copy(alpha = 0.22f),
              ) {
                Text(
                  text = "Radius 100m",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = Color(0xFF6EE7B7),
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
              }
            }
          }

          AnimatedVisibility(visible = showSettings) {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = Color(0xFF020617).copy(alpha = 0.85f),
              modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            ) {
              Column(modifier = Modifier.padding(14.dp)) {
                Text(
                  text = "Google Apps Script Web App URL",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = Color.White,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  OutlinedTextField(
                    value = gasUrlDraft,
                    onValueChange = { gasUrlDraft = it },
                    placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("gas_url_input"),
                  )
                  Button(
                    onClick = {
                      onSaveGasUrl(gasUrlDraft)
                      showSettings = false
                    },
                    modifier = Modifier.height(48.dp).testTag("save_gas_url_button"),
                  ) {
                    Text("Simpan")
                  }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text(
                    text = "Cache Sheet Data_Karyawan: $employeeCount karyawan",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFCBD5E1),
                    modifier = Modifier.weight(1f),
                  )
                  FilledTonalButton(
                    onClick = onSyncEmployees,
                    enabled = !uiState.isSyncingEmployees,
                    modifier = Modifier.height(38.dp).testTag("sync_employees_button"),
                  ) {
                    Text(
                      text = if (uiState.isSyncingEmployees) "Menyinkronkan..." else "Sinkron Data_Karyawan",
                      style = MaterialTheme.typography.labelSmall,
                    )
                  }
                }
              }
            }
          }
        }
      }

      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // Notification Banner
        uiState.notification?.let { banner ->
          val bg = if (banner.isSuccess) Color(0xFFECFDF5) else Color(0xFFFFF1F2)
          val fg = if (banner.isSuccess) Color(0xFF065F46) else Color(0xFF9F1239)
          val icon = if (banner.isSuccess) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline

          Card(
            modifier = Modifier.fillMaxWidth().testTag("notification_banner"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = bg),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.Top,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(imageVector = icon, contentDescription = null, tint = fg)
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = banner.title,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = fg,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = banner.message,
                  style = MaterialTheme.typography.bodySmall,
                  color = fg,
                )
              }
              IconButton(
                onClick = onDismissNotification,
                modifier = Modifier.size(32.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Close,
                  contentDescription = "Tutup notifikasi",
                  tint = fg,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }

        // Section 1: Validasi Lokasi GPS (Geofencing)
        GpsValidationCard(
          uiState = uiState,
          onRefreshGps = onRefreshGps,
        )

        // Section 2: Identitas Karyawan (Scan Barcode NIK + Auto Nama + Pilihan Status)
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Box(
                  modifier =
                    Modifier
                      .size(30.dp)
                      .clip(RoundedCornerShape(8.dp))
                      .background(MaterialTheme.colorScheme.surfaceVariant),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Text(
                  text = "Identitas Karyawan",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                )
              }

              FilledTonalButton(
                onClick = onOpenBarcodeScanner,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(40.dp).testTag("open_barcode_scanner_chip"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.QrCodeScanner,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "Scan Barcode",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }

            OutlinedTextField(
              value = uiState.nik,
              onValueChange = onNikChange,
              label = { Text("NIK (Nomor Induk Karyawan) *") },
              placeholder = { Text("Ketik atau scan barcode NIK") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
              trailingIcon = {
                IconButton(
                  onClick = onOpenBarcodeScanner,
                  modifier = Modifier.size(48.dp).testTag("scan_nik_barcode_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.QrCodeScanner,
                    contentDescription = "Scan Barcode NIK",
                    tint = MaterialTheme.colorScheme.primary,
                  )
                }
              },
              supportingText = {
                when (val status = uiState.autoFillStatus) {
                  AutoFillStatus.Idle ->
                    Text("Isi atau scan NIK untuk memanggil nama dari Sheet Data_Karyawan.")
                  AutoFillStatus.Searching ->
                    Text("Mencari nama karyawan di Sheet Data_Karyawan...")
                  is AutoFillStatus.Found ->
                    Text(
                      text = "Nama ditemukan otomatis (${status.source})",
                      color = Color(0xFF047857),
                      fontWeight = FontWeight.Medium,
                    )
                  AutoFillStatus.NotFound ->
                    Text("NIK belum ditemukan di Sheet Data_Karyawan — isi nama manual.")
                }
              },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().testTag("nik_input"),
            )

            OutlinedTextField(
              value = uiState.nama,
              onValueChange = onNamaChange,
              label = { Text("Nama Karyawan *") },
              placeholder = { Text("Otomatis terisi dari NIK atau ketik manual") },
              singleLine = true,
              trailingIcon = {
                if (uiState.autoFillStatus is AutoFillStatus.Searching) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                  )
                } else if (uiState.autoFillStatus is AutoFillStatus.Found && uiState.nama.isNotBlank()) {
                  Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Terisi otomatis",
                    tint = Color(0xFF059669),
                  )
                }
              },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().testTag("nama_input"),
            )

            Column {
              Text(
                text = "Pilihan Status *",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Spacer(modifier = Modifier.height(8.dp))
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                AttendanceStatus.entries.forEach { statusOption ->
                  val selected = uiState.status == statusOption
                  val activeBg =
                    if (statusOption == AttendanceStatus.CLOCK_IN) Color(0xFF059669)
                    else Color(0xFF0F172A)

                  Surface(
                    modifier =
                      Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onStatusChange(statusOption) }
                        .testTag("status_${statusOption.name.lowercase()}"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) activeBg else Color.Transparent,
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.Center,
                      modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                    ) {
                      Icon(
                        imageVector =
                          if (statusOption == AttendanceStatus.CLOCK_IN)
                            Icons.AutoMirrored.Rounded.Login
                          else Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        tint =
                          if (selected) Color.White
                          else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(modifier = Modifier.width(6.dp))
                      Text(
                        text = statusOption.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color =
                          if (selected) Color.White
                          else MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                }
              }
            }
          }
        }

        // Section 3: Kamera Selfie Live (CameraX)
        CameraSelfieSection(
          hasCameraPermission = hasCameraPermission,
          isPaused = isScannerOpen,
          capturedBitmap = uiState.capturedBitmap,
          photoSizeKb = uiState.photoSizeKb,
          cameraError = uiState.cameraError,
          onPhotoCaptured = onPhotoCaptured,
          onRetakePhoto = onRetakePhoto,
          onCameraError = onCameraError,
          onRequestCameraPermission = onRequestPermissions,
        )

        // Section 4: Tombol Kirim Absensi
        Column(modifier = Modifier.fillMaxWidth()) {
          Button(
            onClick = onSubmit,
            enabled = uiState.canSubmit,
            modifier =
              Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("submit_attendance_button"),
            shape = RoundedCornerShape(16.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = Color(0xFF059669),
                contentColor = Color.White,
              ),
          ) {
            if (uiState.isSubmitting) {
              CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = Color.White,
                strokeWidth = 2.5.dp,
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = "Mengirim Absensi...",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
              )
            } else {
              Text(
                text = "Kirim Absensi",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
              )
            }
          }

          Spacer(modifier = Modifier.height(8.dp))

          val helperText =
            when {
              uiState.isSubmitting -> "Sedang mengirim data absensi ke server..."
              uiState.distanceMeters == null ->
                "Menunggu koordinat GPS untuk memvalidasi radius kantor."
              !uiState.isWithinRange ->
                "Anda berada di luar jangkauan (>${AttendanceConfig.MAX_RADIUS_METERS.toInt()} meter dari kantor)."
              uiState.capturedImageBase64 == null ->
                "Lokasi valid. Silakan ambil foto selfie terlebih dahulu."
              else -> "Lokasi & foto valid. Siap mengirim absensi."
            }
          val helperColor =
            when {
              uiState.distanceMeters != null && !uiState.isWithinRange -> Color(0xFFE11D48)
              uiState.canSubmit -> Color(0xFF047857)
              else -> MaterialTheme.colorScheme.onSurfaceVariant
            }

          Text(
            text = helperText,
            style = MaterialTheme.typography.labelMedium,
            color = helperColor,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun GpsValidationCard(
  uiState: AttendanceUiState,
  onRefreshGps: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.LocationOn,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Text(
            text = "Validasi Lokasi GPS",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
        }

        FilledTonalButton(
          onClick = onRefreshGps,
          modifier = Modifier.height(40.dp).testTag("refresh_gps_button"),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Perbarui GPS",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      val distance = uiState.distanceMeters
      val (bgColor, fgColor, dotColor, statusText, coordsText) =
        when {
          uiState.gpsError != null ->
            GpsBannerStyle(
              bg = Color(0xFFFFF1F2),
              fg = Color(0xFF9F1239),
              dot = Color(0xFFF43F5E),
              title = "Gagal Mendapatkan Lokasi GPS",
              subtitle = uiState.gpsError,
            )

          distance == null ->
            GpsBannerStyle(
              bg = Color(0xFFFFFBEB),
              fg = Color(0xFF92400E),
              dot = Color(0xFFF59E0B),
              title = "Mencari sinyal GPS presisi tinggi...",
              subtitle =
                "Titik Kantor: ${AttendanceConfig.OFFICE_LAT}, ${AttendanceConfig.OFFICE_LNG} (Maks. 100 m)",
            )

          uiState.isWithinRange ->
            GpsBannerStyle(
              bg = Color(0xFFECFDF5),
              fg = Color(0xFF065F46),
              dot = Color(0xFF10B981),
              title = "Jarak dari kantor: ${distance.roundToInt()} meter - Dalam Jangkauan",
              subtitle = formatCoords(uiState),
            )

          else ->
            GpsBannerStyle(
              bg = Color(0xFFFFF1F2),
              fg = Color(0xFF9F1239),
              dot = Color(0xFFF43F5E),
              title = "Jarak dari kantor: ${distance.roundToInt()} meter - Di Luar Jangkauan",
              subtitle = formatCoords(uiState),
            )
        }

      Surface(
        modifier = Modifier.fillMaxWidth().testTag("gps_status_banner"),
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(dotColor),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = statusText,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = fgColor,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = coordsText,
              style = MaterialTheme.typography.labelSmall,
              color = fgColor.copy(alpha = 0.85f),
            )
          }
        }
      }
    }
  }
}

private fun formatCoords(uiState: AttendanceUiState): String {
  val lat = uiState.latitude ?: return ""
  val lng = uiState.longitude ?: return ""
  val acc = uiState.accuracyMeters?.let { " • Akurasi ±${it.roundToInt()} m" }.orEmpty()
  return String.format(Locale.US, "Posisi: %.6f, %.6f%s", lat, lng, acc)
}

private data class GpsBannerStyle(
  val bg: Color,
  val fg: Color,
  val dot: Color,
  val title: String,
  val subtitle: String,
)
