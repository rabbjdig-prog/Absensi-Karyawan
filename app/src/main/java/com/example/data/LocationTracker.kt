package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource

class LocationTracker(private val context: Context) {

  private val fusedClient = LocationServices.getFusedLocationProviderClient(context)
  private val locationManager =
    context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

  private var fusedCallback: LocationCallback? = null
  private var legacyListener: LocationListener? = null

  fun hasLocationPermission(): Boolean {
    val fine =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val coarse =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    return fine || coarse
  }

  private fun isPlayServicesAvailable(): Boolean {
    return try {
      GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) ==
        ConnectionResult.SUCCESS
    } catch (_: Exception) {
      false
    }
  }

  @SuppressLint("MissingPermission")
  fun requestSingleUpdate(onSuccess: (Location) -> Unit, onError: (String) -> Unit) {
    if (!hasLocationPermission()) {
      onError("Izin lokasi GPS belum diberikan.")
      return
    }

    if (isPlayServicesAvailable()) {
      val cts = CancellationTokenSource()
      fusedClient
        .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
        .addOnSuccessListener { location ->
          if (location != null) {
            onSuccess(location)
          } else {
            fetchLastKnownOrFallback(onSuccess, onError)
          }
        }
        .addOnFailureListener { fetchLastKnownOrFallback(onSuccess, onError) }
    } else {
      fetchLastKnownOrFallback(onSuccess, onError)
    }
  }

  @SuppressLint("MissingPermission")
  private fun fetchLastKnownOrFallback(
    onSuccess: (Location) -> Unit,
    onError: (String) -> Unit,
  ) {
    val mgr = locationManager
    if (mgr == null) {
      onError("Layanan lokasi tidak tersedia di perangkat ini.")
      return
    }

    val gpsLast =
      runCatching { mgr.getLastKnownLocation(LocationManager.GPS_PROVIDER) }.getOrNull()
    val netLast =
      runCatching { mgr.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) }.getOrNull()
    val best = listOfNotNull(gpsLast, netLast).minByOrNull { it.accuracy }
    if (best != null) {
      onSuccess(best)
      return
    }

    val enabledProviders =
      listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).filter { provider ->
        runCatching { mgr.isProviderEnabled(provider) }.getOrDefault(false)
      }

    if (enabledProviders.isEmpty()) {
      onError("GPS perangkat tidak aktif. Aktifkan Lokasi untuk memvalidasi jarak.")
      return
    }

    val oneShotListener =
      object : LocationListener {
        override fun onLocationChanged(location: Location) {
          runCatching { mgr.removeUpdates(this) }
          onSuccess(location)
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
      }

    try {
      enabledProviders.forEach { provider ->
        mgr.requestLocationUpdates(provider, 1000L, 0f, oneShotListener, Looper.getMainLooper())
      }
    } catch (e: Exception) {
      onError(e.message ?: "Gagal membaca koordinat GPS.")
    }
  }

  @SuppressLint("MissingPermission")
  fun startContinuousUpdates(onLocation: (Location) -> Unit, onError: (String) -> Unit) {
    stopContinuousUpdates()
    if (!hasLocationPermission()) {
      onError("Izin lokasi GPS belum diberikan.")
      return
    }

    if (isPlayServicesAvailable()) {
      val request =
        LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 8000L)
          .setMinUpdateIntervalMillis(4000L)
          .build()

      val callback =
        object : LocationCallback() {
          override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let(onLocation)
          }
        }
      fusedCallback = callback
      fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
      requestSingleUpdate(onLocation, onError)
    } else {
      val mgr = locationManager ?: return
      val listener =
        object : LocationListener {
          override fun onLocationChanged(location: Location) {
            onLocation(location)
          }

          @Deprecated("Deprecated in Java")
          override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        }
      legacyListener = listener
      listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).forEach { provider ->
        if (runCatching { mgr.isProviderEnabled(provider) }.getOrDefault(false)) {
          runCatching {
            mgr.requestLocationUpdates(provider, 8000L, 1f, listener, Looper.getMainLooper())
          }
        }
      }
      requestSingleUpdate(onLocation, onError)
    }
  }

  fun stopContinuousUpdates() {
    fusedCallback?.let { runCatching { fusedClient.removeLocationUpdates(it) } }
    fusedCallback = null
    legacyListener?.let { listener ->
      runCatching { locationManager?.removeUpdates(listener) }
    }
    legacyListener = null
  }
}
