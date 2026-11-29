package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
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
import com.example.biometric.FaceCaptureAngle
import com.example.biometric.FaceEmbeddingEngine
import com.example.ui.theme.ClinicalTealLight
import com.example.ui.theme.VerifiedEmerald
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions

@Composable
fun FaceScannerModal(
  isEnrollment: Boolean,
  targetEmbedding: List<Double>? = null,
  onDismiss: () -> Unit,
  onEnrolled: (vector: List<Double>, angles: List<String>, consentGranted: Boolean) -> Unit = { _, _, _ -> },
  onVerified: (score: Double) -> Unit = {},
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  val permissionLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission()
  ) { granted ->
    hasCameraPermission = granted
  }

  val capturedByAngle = remember { mutableStateMapOf<FaceCaptureAngle, List<Double>>() }
  var consentChecked by remember { mutableStateOf(false) }
  var liveStatusText by remember {
    mutableStateOf(
      if (isEnrollment) "Align your face straight in the reticle"
      else "Look into the camera to verify identity"
    )
  }
  var latestSimilarity by remember { mutableStateOf<Double?>(null) }
  var verificationCompleted by remember { mutableStateOf(false) }

  val targetAngles = remember {
    listOf(FaceCaptureAngle.FRONT, FaceCaptureAngle.LEFT, FaceCaptureAngle.RIGHT)
  }

  val nextAngle = targetAngles.firstOrNull { !capturedByAngle.containsKey(it) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier
        .fillMaxSize()
        .padding(16.dp),
      shape = MaterialTheme.shapes.extraLarge,
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 6.dp,
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Face, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(
              text = if (isEnrollment) "Multi-Angle Face Enrollment" else "Live Face Verification",
              style = MaterialTheme.typography.titleLarge,
            )
          }
          IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_face_modal")) {
            Icon(Icons.Default.Close, contentDescription = "Close scanner")
          }
        }

        if (!hasCameraPermission) {
          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .clip(MaterialTheme.shapes.large)
              .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              modifier = Modifier.padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                imageVector = Icons.Default.CameraAlt,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = "Camera Access Required",
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text = "Coach Pharm uses on-device ML Kit facial geometry extraction. Raw camera frames are never saved or uploaded.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Button(
                onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                modifier = Modifier.testTag("grant_camera_button"),
              ) {
                Text("Allow Camera Access")
              }
            }
          }
        } else {
          // CameraX + ML Kit Live Face Preview
          val cameraController = remember {
            LifecycleCameraController(context).apply {
              cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
            }
          }
          val faceDetector = remember {
            val options = FaceDetectorOptions.Builder()
              .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
              .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
              .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
              .build()
            FaceDetection.getClient(options)
          }

          DisposableEffect(lifecycleOwner) {
            val executor = ContextCompat.getMainExecutor(context)
            cameraController.setImageAnalysisAnalyzer(
              executor,
              MlKitAnalyzer(
                listOf(faceDetector),
                CameraController.COORDINATE_SYSTEM_VIEW_REFERENCED,
                executor,
              ) { result ->
                val faces = result.getValue(faceDetector).orEmpty()
                val face = faces.firstOrNull()
                if (face == null) {
                  liveStatusText = "No face detected — center your face in the frame"
                  return@MlKitAnalyzer
                }
                val vector = FaceEmbeddingEngine.extractGeometricVector(face)
                if (vector == null) {
                  liveStatusText = "Hold steady so all facial landmarks are clear"
                  return@MlKitAnalyzer
                }
                if (isEnrollment) {
                  val detectedAngle = FaceEmbeddingEngine.classifyAngle(face)
                  if (detectedAngle != null && !capturedByAngle.containsKey(detectedAngle)) {
                    capturedByAngle[detectedAngle] = vector
                    val remaining = targetAngles.firstOrNull { !capturedByAngle.containsKey(it) }
                    liveStatusText = remaining?.instruction
                      ?: "All 3 angles captured! Review consent below to save."
                  } else if (nextAngle != null) {
                    liveStatusText = nextAngle.instruction
                  }
                } else if (!verificationCompleted && targetEmbedding != null) {
                  val score = FaceEmbeddingEngine.cosineSimilarity(vector, targetEmbedding)
                  latestSimilarity = score
                  if (score >= FaceEmbeddingEngine.MATCH_THRESHOLD) {
                    verificationCompleted = true
                    liveStatusText = "Match confirmed (${(score * 100).toInt()}%)"
                    onVerified(score)
                  } else {
                    liveStatusText = "Similarity ${(score * 100).toInt()}% — align frontally"
                  }
                }
              },
            )
            cameraController.bindToLifecycle(lifecycleOwner)
            onDispose {
              cameraController.clearImageAnalysisAnalyzer()
              cameraController.unbind()
              faceDetector.close()
            }
          }

          val pulse by rememberInfiniteTransition(label = "reticle").animateFloat(
            initialValue = 0.94f,
            targetValue = 1.04f,
            animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
            label = "reticleScale",
          )

          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .clip(MaterialTheme.shapes.large)
              .background(Color.Black),
          ) {
            AndroidView(
              factory = { ctx ->
                PreviewView(ctx).apply {
                  controller = cameraController
                  implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                }
              },
              modifier = Modifier.fillMaxSize(),
            )

            // Reticle overlay
            Canvas(modifier = Modifier.fillMaxSize()) {
              val radius = (size.minDimension * 0.34f) * pulse
              drawCircle(
                color = if (verificationCompleted || nextAngle == null) VerifiedEmerald else ClinicalTealLight,
                radius = radius,
                center = Offset(size.width / 2f, size.height / 2f),
                style = Stroke(width = 6f),
              )
            }

            Surface(
              modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(14.dp),
              color = Color.Black.copy(alpha = 0.72f),
              shape = RoundedCornerShape(14.dp),
            ) {
              Text(
                text = liveStatusText,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
              )
            }
          }
        }

        if (isEnrollment) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            targetAngles.forEach { angle ->
              val done = capturedByAngle.containsKey(angle)
              Surface(
                modifier = Modifier.weight(1f),
                color = if (done) VerifiedEmerald.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.Center,
                ) {
                  Icon(
                    imageVector = if (done) Icons.Default.CheckCircle else Icons.Default.Face,
                    contentDescription = null,
                    tint = if (done) VerifiedEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(Modifier.width(4.dp))
                  Text(
                    text = angle.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (done) VerifiedEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Checkbox(
              checked = consentChecked,
              onCheckedChange = { consentChecked = it },
              modifier = Modifier.testTag("biometric_consent_checkbox"),
            )
            Text(
              text = "I consent to store only a 16-dimensional numerical face vector (no raw face photos are ever stored).",
              style = MaterialTheme.typography.bodyMedium,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedButton(
              onClick = { capturedByAngle.clear() },
              modifier = Modifier.weight(1f),
            ) {
              Text("Reset Angles")
            }
            Button(
              onClick = {
                val averaged = FaceEmbeddingEngine.averageAndNormalize(capturedByAngle.values.toList())
                onEnrolled(
                  averaged,
                  capturedByAngle.keys.map { it.name },
                  consentChecked,
                )
              },
              enabled = capturedByAngle.size == targetAngles.size && consentChecked,
              modifier = Modifier
                .weight(1f)
                .testTag("save_face_vector_button"),
            ) {
              Text("Save Face Vector")
            }
          }
        } else {
          latestSimilarity?.let { score ->
            Text(
              text = "Live Match Score: ${(score * 100).toInt()}% (Threshold: ${(FaceEmbeddingEngine.MATCH_THRESHOLD * 100).toInt()}%)",
              style = MaterialTheme.typography.labelLarge,
              color = if (score >= FaceEmbeddingEngine.MATCH_THRESHOLD) VerifiedEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Cancel Verification")
          }
        }
      }
    }
  }
}

@Composable
fun QrScannerModal(
  onDismiss: () -> Unit,
  onQrScanned: (String) -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  val permissionLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission()
  ) { granted ->
    hasCameraPermission = granted
  }
  var scannedOnce by remember { mutableStateOf(false) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier
        .fillMaxSize()
        .padding(16.dp),
      shape = MaterialTheme.shapes.extraLarge,
      color = MaterialTheme.colorScheme.surface,
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Scan Pharmacy Pickup QR", style = MaterialTheme.typography.titleLarge)
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, contentDescription = "Close QR scanner")
          }
        }

        if (!hasCameraPermission) {
          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .clip(MaterialTheme.shapes.large)
              .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(44.dp))
              Text("Allow camera permission to scan patient QR passes.", style = MaterialTheme.typography.bodyMedium)
              Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                Text("Grant Camera Permission")
              }
            }
          }
        } else {
          val cameraController = remember {
            LifecycleCameraController(context).apply {
              cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            }
          }
          val barcodeScanner = remember {
            BarcodeScanning.getClient(
              BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build()
            )
          }

          DisposableEffect(lifecycleOwner) {
            val executor = ContextCompat.getMainExecutor(context)
            cameraController.setImageAnalysisAnalyzer(
              executor,
              MlKitAnalyzer(
                listOf(barcodeScanner),
                CameraController.COORDINATE_SYSTEM_VIEW_REFERENCED,
                executor,
              ) { result ->
                if (scannedOnce) return@MlKitAnalyzer
                val value = result.getValue(barcodeScanner)?.firstOrNull()?.rawValue
                if (!value.isNullOrBlank()) {
                  scannedOnce = true
                  onQrScanned(value)
                }
              },
            )
            cameraController.bindToLifecycle(lifecycleOwner)
            onDispose {
              cameraController.clearImageAnalysisAnalyzer()
              cameraController.unbind()
              barcodeScanner.close()
            }
          }

          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .clip(MaterialTheme.shapes.large)
              .background(Color.Black),
          ) {
            AndroidView(
              factory = { ctx ->
                PreviewView(ctx).apply {
                  controller = cameraController
                  implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                }
              },
              modifier = Modifier.fillMaxSize(),
            )
            Box(
              modifier = Modifier
                .align(Alignment.Center)
                .size(210.dp)
                .background(Color.Transparent)
                .clip(RoundedCornerShape(16.dp)),
            ) {
              Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                  color = ClinicalTealLight,
                  style = Stroke(width = 6f),
                )
              }
            }
            Surface(
              modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(14.dp),
              color = Color.Black.copy(alpha = 0.72f),
              shape = CircleShape,
            ) {
              Text(
                text = "Point rear camera at patient's Coach Pharm QR pass",
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
              )
            }
          }
        }

        OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
          Text("Enter Pass Code Manually Instead")
        }
      }
    }
  }
}
