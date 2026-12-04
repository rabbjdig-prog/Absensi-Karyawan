package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.AttendanceRecordEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AttendanceHistoryScreen(
  records: List<AttendanceRecordEntity>,
  query: String,
  currentNik: String,
  isSyncing: Boolean,
  syncMessage: String?,
  onQueryChange: (String) -> Unit,
  onSyncClick: () -> Unit,
  onScanBarcodeFilter: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val indonesianLocale = remember { Locale("id", "ID") }
  val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy, HH:mm:ss", indonesianLocale) }

  val clockInCount = remember(records) { records.count { it.status == "Clock In" } }
  val clockOutCount = remember(records) { records.count { it.status == "Clock Out" } }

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
          .fillMaxSize(),
    ) {
      // Header
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .background(
              Brush.linearGradient(
                colors = listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF064E3B))
              )
            )
            .padding(horizontal = 20.dp, vertical = 18.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Koperasi Rakyat Bersama Bangun Bangsa",
              style = MaterialTheme.typography.labelSmall,
              color = Color(0xFFA7F3D0),
            )
            Text(
              text = "Data Kehadiran",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = Color.White,
            )
            Text(
              text = "Riwayat Clock In & Clock Out karyawan",
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFFCBD5E1),
            )
          }

          FilledTonalButton(
            onClick = onSyncClick,
            enabled = !isSyncing,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.height(42.dp).testTag("sync_history_button"),
          ) {
            if (isSyncing) {
              CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.CloudSync,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = if (isSyncing) "Sinkronisasi..." else "Sinkronkan",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }

      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Search & Filter Controls
        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = query,
              onValueChange = onQueryChange,
              label = { Text("Cari berdasarkan NIK atau Nama") },
              placeholder = { Text("Masukkan NIK atau nama karyawan") },
              singleLine = true,
              leadingIcon = {
                Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
              },
              trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  if (query.isNotEmpty()) {
                    IconButton(
                      onClick = { onQueryChange("") },
                      modifier = Modifier.testTag("clear_history_filter_button"),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Clear,
                        contentDescription = "Hapus pencarian",
                      )
                    }
                  }
                  IconButton(
                    onClick = onScanBarcodeFilter,
                    modifier = Modifier.testTag("scan_history_barcode_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.QrCodeScanner,
                      contentDescription = "Scan barcode NIK",
                    )
                  }
                }
              },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().testTag("history_search_input"),
            )

            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              FilterChip(
                selected = query.isBlank(),
                onClick = { onQueryChange("") },
                label = { Text("Semua") },
                modifier = Modifier.testTag("filter_all_chip"),
              )
              if (currentNik.isNotBlank()) {
                FilterChip(
                  selected = query.trim() == currentNik.trim(),
                  onClick = { onQueryChange(currentNik.trim()) },
                  label = { Text("NIK: ${currentNik.trim()}") },
                  modifier = Modifier.testTag("filter_current_nik_chip"),
                )
              }
            }

            if (!syncMessage.isNullOrBlank()) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = syncMessage,
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
              }
            }
          }
        }

        // Summary Stats Row
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            SummaryMetricCard(
              title = "Total",
              value = records.size.toString(),
              accent = MaterialTheme.colorScheme.primary,
              modifier = Modifier.weight(1f),
            )
            SummaryMetricCard(
              title = "Clock In",
              value = clockInCount.toString(),
              accent = Color(0xFF059669),
              modifier = Modifier.weight(1f),
            )
            SummaryMetricCard(
              title = "Clock Out",
              value = clockOutCount.toString(),
              accent = Color(0xFF334155),
              modifier = Modifier.weight(1f),
            )
          }
        }

        if (records.isEmpty()) {
          item {
            Card(
              modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
              shape = RoundedCornerShape(20.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Box(
                  modifier =
                    Modifier
                      .size(60.dp)
                      .clip(CircleShape)
                      .background(MaterialTheme.colorScheme.primaryContainer),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(30.dp),
                  )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                  text = "Belum Ada Data Kehadiran",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text =
                    "Data absensi yang dikirim atau disinkronkan dari server Google Apps Script akan tampil di sini.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center,
                )
              }
            }
          }
        } else {
          items(items = records, key = { it.id }) { record ->
            AttendanceHistoryCard(
              record = record,
              formattedTime = dateFormatter.format(Date(record.timestampMillis)),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SummaryMetricCard(
  title: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier,
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.ExtraBold,
        color = accent,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun AttendanceHistoryCard(
  record: AttendanceRecordEntity,
  formattedTime: String,
) {
  val isClockIn = record.status == "Clock In"
  val badgeBg = if (isClockIn) Color(0xFFD1FAE5) else Color(0xFFE2E8F0)
  val badgeFg = if (isClockIn) Color(0xFF065F46) else Color(0xFF1E293B)

  Card(
    modifier = Modifier.fillMaxWidth().testTag("attendance_history_card_${record.id}"),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = record.nama,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "NIK: ${record.nik}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Surface(shape = CircleShape, color = badgeBg) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector =
                if (isClockIn) Icons.AutoMirrored.Rounded.Login
                else Icons.AutoMirrored.Rounded.Logout,
              contentDescription = null,
              tint = badgeFg,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = record.status,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = badgeFg,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.LocationOn,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(15.dp),
          )
          Text(
            text = "${record.jarakMeters} m dari kantor",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Text(
          text = formattedTime,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.CheckCircle,
          contentDescription = null,
          tint = Color(0xFF059669),
          modifier = Modifier.size(14.dp),
        )
        Text(
          text =
            String.format(
              Locale.US,
              "Tercatat • %.5f, %.5f",
              record.latitude,
              record.longitude,
            ),
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFF047857),
        )
      }
    }
  }
}
