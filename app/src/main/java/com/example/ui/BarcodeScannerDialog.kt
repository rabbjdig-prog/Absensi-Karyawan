package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

@OptIn(ExperimentalGetImage::class)
@Composable
fun BarcodeScannerDialog(
  hasCameraPermission: Boolean,
  onRequestCameraPermission: () -> Unit,
  onBarcodeScanned: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  var cameraRef by remember { mutableStateOf<Camera?>(null) }
  var torchEnabled by remember { mutableStateOf(false) }
  var hasFlash by remember { mutableStateOf(false) }
  var scanError by remember { mutableStateOf<String?>(null) }
  var hasEmittedResult by remember { mutableStateOf(false) }

  val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
  val scanner = remember {
    val options =
      BarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
        .build()
    BarcodeScanning.getClient(options)
  }

  val previewView = remember {
    PreviewView(context).apply {
      implementationMode = PreviewView.ImplementationMode.COMPATIBLE
      scaleType = PreviewView.ScaleType.FILL_CENTER
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      runCatching { scanner.close() }
      runCatching { analysisExecutor.shutdown() }
    }
  }

  DisposableEffect(hasCameraPermission, lifecycleOwner) {
    var providerRef: ProcessCameraProvider? = null
    if (hasCameraPermission) {
      val future = ProcessCameraProvider.getInstance(context)
      future.addListener(
        {
          try {
            val provider = future.get()
            providerRef = provider

            val selector =
              if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                CameraSelector.DEFAULT_BACK_CAMERA
              } else {
                CameraSelector.DEFAULT_FRONT_CAMERA
              }

            val preview =
              Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
              }

            val imageAnalysis =
              ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { analysis ->
                  analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                    val mediaImage = imageProxy.image
                    if (mediaImage == null || hasEmittedResult) {
                      imageProxy.close()
                      return@setAnalyzer
                    }
                    val inputImage =
                      InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                    scanner
                      .process(inputImage)
                      .addOnSuccessListener { barcodes ->
                        if (hasEmittedResult) return@addOnSuccessListener
                        val value = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                        if (!value.isNullOrBlank()) {
                          hasEmittedResult = true
                          ContextCompat.getMainExecutor(context).execute {
                            onBarcodeScanned(value)
                          }
                        }
                      }
                      .addOnCompleteListener { imageProxy.close() }
                  }
                }

            provider.unbindAll()
            val boundCamera =
              provider.bindToLifecycle(lifecycleOwner, selector, preview, imageAnalysis)
            cameraRef = boundCamera
            hasFlash = boundCamera.cameraInfo.hasFlashUnit()
            scanError = null
          } catch (_: Exception) {
            scanError = "Gagal membuka kamera pemindai barcode."
          }
        },
        ContextCompat.getMainExecutor(context),
      )
    }

    onDispose {
      runCatching { cameraRef?.cameraControl?.enableTorch(false) }
      runCatching { providerRef?.unbindAll() }
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    BackHandler { onDismiss() }

    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(Color(0xFF020617))
          .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
      if (!hasCameraPermission) {
        Column(
          modifier = Modifier.align(Alignment.Center).padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Icon(
            imageVector = Icons.Rounded.QrCodeScanner,
            contentDescription = null,
            tint = Color(0xFF34D399),
            modifier = Modifier.size(48.dp),
          )
          Spacer(modifier = Modifier.height(12.dp))
          Text(
            text = "Izin kamera diperlukan untuk memindai barcode atau QR Code NIK karyawan.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.height(16.dp))
          Button(onClick = onRequestCameraPermission) {
            Text("Aktifkan Kamera")
          }
        }
      } else {
        AndroidView(
          factory = { previewView },
          modifier = Modifier.fillMaxSize().testTag("barcode_scanner_preview"),
        )

        // Scanner reticle frame
        Canvas(modifier = Modifier.fillMaxSize()) {
          val boxSize = size.minDimension * 0.65f
          val left = (size.width - boxSize) / 2f
          val top = (size.height - boxSize) / 2f

          drawRect(color = Color.Black.copy(alpha = 0.45f))
          drawRoundRect(
            color = Color(0xFF34D399),
            topLeft = Offset(left, top),
            size = Size(boxSize, boxSize),
            cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
            style = Stroke(width = 3.dp.toPx()),
          )
        }
      }

      // Top Controls
      Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp).align(Alignment.TopCenter),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Surface(
          shape = CircleShape,
          color = Color.Black.copy(alpha = 0.6f),
        ) {
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(48.dp).testTag("close_scanner_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Tutup pemindai",
              tint = Color.White,
            )
          }
        }

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = Color.Black.copy(alpha = 0.6f),
        ) {
          Text(
            text = "Scan Barcode / QR NIK",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
          )
        }

        if (hasFlash && hasCameraPermission) {
          Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.6f),
          ) {
            IconButton(
              onClick = {
                val next = !torchEnabled
                torchEnabled = next
                cameraRef?.cameraControl?.enableTorch(next)
              },
              modifier = Modifier.size(48.dp).testTag("toggle_torch_button"),
            ) {
              Icon(
                imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                contentDescription = "Lampu kilat",
                tint = if (torchEnabled) Color(0xFFFBBF24) else Color.White,
              )
            }
          }
        } else {
          Spacer(modifier = Modifier.size(48.dp))
        }
      }

      // Bottom guidance
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.Black.copy(alpha = 0.7f),
        modifier =
          Modifier
            .align(Alignment.BottomCenter)
            .padding(horizontal = 24.dp, vertical = 32.dp),
      ) {
        Text(
          text =
            scanError
              ?: "Arahkan kamera ke barcode atau QR Code kartu karyawan untuk mengisi NIK & nama otomatis.",
          style = MaterialTheme.typography.bodySmall,
          color = Color.White,
          textAlign = TextAlign.Center,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
      }
    }
  }
}
