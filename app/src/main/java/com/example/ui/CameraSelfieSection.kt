package com.example.ui

import android.graphics.Bitmap
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
fun CameraSelfieSection(
  hasCameraPermission: Boolean,
  isPaused: Boolean,
  capturedBitmap: Bitmap?,
  photoSizeKb: Int?,
  cameraError: String?,
  onPhotoCaptured: (Bitmap, Int, Boolean) -> Unit,
  onRetakePhoto: () -> Unit,
  onCameraError: (String?) -> Unit,
  onRequestCameraPermission: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
  var isUsingFrontCamera by remember { mutableStateOf(true) }
  var retryTrigger by remember { mutableIntStateOf(0) }
  var isCapturing by remember { mutableStateOf(false) }

  val previewView = remember {
    PreviewView(context).apply {
      implementationMode = PreviewView.ImplementationMode.COMPATIBLE
      scaleType = PreviewView.ScaleType.FILL_CENTER
    }
  }

  DisposableEffect(hasCameraPermission, isPaused, capturedBitmap, retryTrigger, lifecycleOwner) {
    var providerRef: ProcessCameraProvider? = null
    if (hasCameraPermission && !isPaused && capturedBitmap == null) {
      val future = ProcessCameraProvider.getInstance(context)
      future.addListener(
        {
          try {
            val provider = future.get()
            providerRef = provider
            val useFront = provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
            val selector =
              if (useFront) CameraSelector.DEFAULT_FRONT_CAMERA
              else CameraSelector.DEFAULT_BACK_CAMERA
            isUsingFrontCamera = useFront

            val preview =
              Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
              }
            val capture =
              ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()

            provider.unbindAll()
            provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
            imageCapture = capture
            onCameraError(null)
          } catch (_: Exception) {
            onCameraError("Tidak dapat mengaktifkan kamera. Pastikan kamera tidak dipakai aplikasi lain.")
          }
        },
        ContextCompat.getMainExecutor(context),
      )
    }

    onDispose {
      runCatching { providerRef?.unbindAll() }
    }
  }

  Card(
    modifier = modifier.fillMaxWidth(),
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
              imageVector = Icons.Rounded.CameraAlt,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Text(
            text = "Kamera Selfie Live",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
        }

        Surface(
          shape = CircleShape,
          color =
            if (capturedBitmap != null) Color(0xFFD1FAE5)
            else MaterialTheme.colorScheme.surfaceVariant,
        ) {
          Text(
            text =
              if (capturedBitmap != null && photoSizeKb != null) "Foto Siap ($photoSizeKb KB)"
              else "Belum Diambil",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color =
              if (capturedBitmap != null) Color(0xFF047857)
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .aspectRatio(4f / 3f)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF0F172A))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
      ) {
        when {
          !hasCameraPermission -> {
            Column(
              modifier = Modifier.padding(20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Icon(
                imageVector = Icons.Rounded.VideocamOff,
                contentDescription = null,
                tint = Color(0xFFF43F5E),
                modifier = Modifier.size(36.dp),
              )
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = "Izin kamera belum diberikan. Aktifkan izin kamera untuk mengambil foto selfie.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFCBD5E1),
                textAlign = TextAlign.Center,
              )
              Spacer(modifier = Modifier.height(12.dp))
              Button(
                onClick = onRequestCameraPermission,
                modifier = Modifier.testTag("camera_permission_retry_button"),
              ) {
                Text("Aktifkan Kamera")
              }
            }
          }

          capturedBitmap != null -> {
            Image(
              bitmap = capturedBitmap.asImageBitmap(),
              contentDescription = "Preview Foto Selfie",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize().testTag("selfie_preview_image"),
            )
          }

          cameraError != null -> {
            Column(
              modifier = Modifier.padding(20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Icon(
                imageVector = Icons.Rounded.VideocamOff,
                contentDescription = null,
                tint = Color(0xFFF43F5E),
                modifier = Modifier.size(36.dp),
              )
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = cameraError,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFCBD5E1),
                textAlign = TextAlign.Center,
              )
              Spacer(modifier = Modifier.height(12.dp))
              Button(
                onClick = { retryTrigger++ },
                modifier = Modifier.testTag("camera_retry_button"),
              ) {
                Text("Coba Lagi")
              }
            }
          }

          else -> {
            AndroidView(
              factory = { previewView },
              modifier = Modifier.fillMaxSize().testTag("camera_preview_view"),
            )

            // Live overlay & oval face guide
            Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Surface(
                  color = Color.Black.copy(alpha = 0.55f),
                  shape = CircleShape,
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Box(
                      modifier =
                        Modifier
                          .size(8.dp)
                          .clip(CircleShape)
                          .background(Color(0xFFF43F5E))
                    )
                    Text(
                      text = "LIVE",
                      style = MaterialTheme.typography.labelSmall,
                      color = Color.White,
                      fontWeight = FontWeight.SemiBold,
                    )
                  }
                }

                Surface(
                  color = Color.Black.copy(alpha = 0.55f),
                  shape = CircleShape,
                ) {
                  Text(
                    text = if (isUsingFrontCamera) "Kamera Depan" else "Kamera Belakang",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFE2E8F0),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  )
                }
              }

              Canvas(modifier = Modifier.align(Alignment.Center).size(width = 112.dp, height = 144.dp)) {
                drawOval(
                  color = Color.White.copy(alpha = 0.55f),
                  topLeft = Offset.Zero,
                  size = size,
                  style =
                    Stroke(
                      width = 2.dp.toPx(),
                      pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f),
                    ),
                )
              }

              Surface(
                color = Color.Black.copy(alpha = 0.55f),
                shape = CircleShape,
                modifier = Modifier.align(Alignment.BottomCenter),
              ) {
                Text(
                  text = "Posisikan wajah di dalam bingkai",
                  style = MaterialTheme.typography.labelSmall,
                  color = Color.White,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      if (capturedBitmap == null) {
        Button(
          onClick = {
            val capture = imageCapture ?: return@Button
            if (isCapturing) return@Button
            isCapturing = true
            capture.takePicture(
              ContextCompat.getMainExecutor(context),
              object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                  isCapturing = false
                  try {
                    val bitmap = image.toBitmap()
                    val rotation = image.imageInfo.rotationDegrees
                    onPhotoCaptured(bitmap, rotation, isUsingFrontCamera)
                  } finally {
                    image.close()
                  }
                }

                override fun onError(exception: ImageCaptureException) {
                  isCapturing = false
                  onCameraError("Gagal mengambil foto (${exception.message ?: "Error"}). Coba lagi.")
                }
              },
            )
          },
          enabled = hasCameraPermission && cameraError == null && imageCapture != null && !isCapturing,
          modifier =
            Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("capture_photo_button"),
          shape = RoundedCornerShape(14.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = Color(0xFF0F172A),
              contentColor = Color.White,
            ),
        ) {
          Icon(
            imageVector = Icons.Rounded.CameraAlt,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = if (isCapturing) "Memproses..." else "Ambil Foto",
            fontWeight = FontWeight.SemiBold,
          )
        }
      } else {
        OutlinedButton(
          onClick = onRetakePhoto,
          modifier =
            Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("retake_photo_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Ulangi Foto",
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }
  }
}
