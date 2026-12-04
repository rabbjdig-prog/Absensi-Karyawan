package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BarcodePayloadParser
import com.example.ui.AttendanceHistoryScreen
import com.example.ui.AttendanceScreen
import com.example.ui.AttendanceViewModel
import com.example.ui.BarcodeScannerDialog
import com.example.ui.PermissionGateScreen
import com.example.ui.theme.AbsensiKuTheme

private enum class MainTab {
  ABSENSI,
  KEHADIRAN,
}

private enum class ScannerTarget {
  FORM_NIK,
  HISTORY_FILTER,
}

class MainActivity : ComponentActivity() {
  private val viewModel: AttendanceViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      AbsensiKuTheme {
        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val historyRecords by viewModel.attendanceHistory.collectAsStateWithLifecycle()
        val historyQuery by viewModel.historyQuery.collectAsStateWithLifecycle()
        val employeeCount by viewModel.employeeCount.collectAsStateWithLifecycle()

        fun checkCamera(): Boolean =
          ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

        fun checkLocation(): Boolean =
          ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
              context,
              Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED

        var hasCamera by remember { mutableStateOf(checkCamera()) }
        var hasLocation by remember { mutableStateOf(checkLocation()) }
        var hasRequestedOnce by remember { mutableStateOf(false) }
        var bypassedGate by remember { mutableStateOf(false) }

        var selectedTab by remember { mutableStateOf(MainTab.ABSENSI) }
        var scannerTarget by remember { mutableStateOf<ScannerTarget?>(null) }

        val permissionLauncher =
          rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
          ) { results ->
            hasRequestedOnce = true
            hasCamera = results[Manifest.permission.CAMERA] == true || checkCamera()
            hasLocation =
              results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                results[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
                checkLocation()
          }

        DisposableEffect(lifecycleOwner) {
          val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
              hasCamera = checkCamera()
              hasLocation = checkLocation()
              if (hasLocation) {
                viewModel.startLocationUpdates()
              }
            } else if (event == Lifecycle.Event.ON_PAUSE) {
              viewModel.stopLocationUpdates()
            }
          }
          lifecycleOwner.lifecycle.addObserver(observer)
          onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        LaunchedEffect(hasLocation) {
          if (hasLocation) {
            viewModel.startLocationUpdates()
          }
        }

        val launchPermissionRequest = {
          permissionLauncher.launch(
            arrayOf(
              Manifest.permission.CAMERA,
              Manifest.permission.ACCESS_FINE_LOCATION,
              Manifest.permission.ACCESS_COARSE_LOCATION,
            )
          )
        }

        val openAppSettings = {
          val intent =
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
              data = Uri.fromParts("package", context.packageName, null)
            }
          context.startActivity(intent)
        }

        val showMainContent = (hasCamera && hasLocation) || bypassedGate

        if (showMainContent && selectedTab == MainTab.KEHADIRAN) {
          BackHandler { selectedTab = MainTab.ABSENSI }
        }

        Scaffold(
          modifier = Modifier.fillMaxSize(),
          contentWindowInsets = WindowInsets.safeDrawing,
          bottomBar = {
            if (showMainContent) {
              NavigationBar(windowInsets = WindowInsets.navigationBars) {
                NavigationBarItem(
                  selected = selectedTab == MainTab.ABSENSI,
                  onClick = { selectedTab = MainTab.ABSENSI },
                  icon = {
                    Icon(
                      imageVector =
                        if (selectedTab == MainTab.ABSENSI) Icons.Rounded.CameraAlt
                        else Icons.Outlined.CameraAlt,
                      contentDescription = "Absensi",
                    )
                  },
                  label = { Text("Absensi") },
                  modifier = Modifier.testTag("nav_tab_absensi"),
                )
                NavigationBarItem(
                  selected = selectedTab == MainTab.KEHADIRAN,
                  onClick = { selectedTab = MainTab.KEHADIRAN },
                  icon = {
                    Icon(
                      imageVector =
                        if (selectedTab == MainTab.KEHADIRAN) Icons.Rounded.History
                        else Icons.Outlined.History,
                      contentDescription = "Data Kehadiran",
                    )
                  },
                  label = { Text("Kehadiran") },
                  modifier = Modifier.testTag("nav_tab_kehadiran"),
                )
              }
            }
          },
        ) { innerPadding ->
          if (showMainContent) {
            when (selectedTab) {
              MainTab.ABSENSI ->
                AttendanceScreen(
                  uiState = uiState,
                  employeeCount = employeeCount,
                  hasCameraPermission = hasCamera,
                  isScannerOpen = scannerTarget != null,
                  onOpenBarcodeScanner = { scannerTarget = ScannerTarget.FORM_NIK },
                  onNamaChange = viewModel::updateNama,
                  onNikChange = viewModel::updateNik,
                  onStatusChange = viewModel::updateStatus,
                  onRefreshGps = viewModel::refreshLocationOnce,
                  onPhotoCaptured = viewModel::onPhotoCaptured,
                  onRetakePhoto = viewModel::retakePhoto,
                  onCameraError = viewModel::setCameraError,
                  onRequestPermissions = launchPermissionRequest,
                  onSaveGasUrl = viewModel::saveGasUrlOverride,
                  onSyncEmployees = { viewModel.syncEmployeesFromSheet(silent = false) },
                  onDismissNotification = viewModel::dismissNotification,
                  onSubmit = viewModel::submitAttendance,
                  modifier = Modifier.padding(innerPadding),
                )

              MainTab.KEHADIRAN ->
                AttendanceHistoryScreen(
                  records = historyRecords,
                  query = historyQuery,
                  currentNik = uiState.nik,
                  isSyncing = uiState.isSyncingHistory,
                  syncMessage = uiState.historySyncMessage,
                  onQueryChange = viewModel::updateHistoryQuery,
                  onSyncClick = viewModel::syncHistoryFromServer,
                  onScanBarcodeFilter = { scannerTarget = ScannerTarget.HISTORY_FILTER },
                  modifier = Modifier.padding(innerPadding),
                )
            }
          } else {
            PermissionGateScreen(
              hasCameraPermission = hasCamera,
              hasLocationPermission = hasLocation,
              hasRequestedOnce = hasRequestedOnce,
              onRequestPermissions = launchPermissionRequest,
              onOpenSettings = openAppSettings,
              onContinueAnyway = { bypassedGate = true },
              modifier = Modifier.padding(innerPadding),
            )
          }
        }

        val activeScannerTarget = scannerTarget
        if (activeScannerTarget != null) {
          BarcodeScannerDialog(
            hasCameraPermission = hasCamera,
            onRequestCameraPermission = launchPermissionRequest,
            onBarcodeScanned = { rawValue ->
              when (activeScannerTarget) {
                ScannerTarget.FORM_NIK -> viewModel.onBarcodeScanned(rawValue)
                ScannerTarget.HISTORY_FILTER -> {
                  val parsed = BarcodePayloadParser.parse(rawValue)
                  viewModel.updateHistoryQuery(parsed.nik)
                }
              }
              scannerTarget = null
            },
            onDismiss = { scannerTarget = null },
          )
        }
      }
    }
  }
}
