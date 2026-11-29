package com.example.biometric

import android.graphics.PointF
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceLandmark
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

enum class FaceCaptureAngle(val label: String, val instruction: String) {
  FRONT("Front", "Look straight into the camera frame"),
  LEFT("Left Turn", "Turn your head gently to the left"),
  RIGHT("Right Turn", "Turn your head gently to the right"),
}

object FaceEmbeddingEngine {

  const val MATCH_THRESHOLD = 0.82
  const val MODEL_VERSION = "mlkit-geom-v1"

  fun classifyAngle(face: Face): FaceCaptureAngle? {
    val yaw = face.headEulerAngleY
    val pitch = face.headEulerAngleX
    if (abs(pitch) > 22f) return null
    return when {
      abs(yaw) <= 10f -> FaceCaptureAngle.FRONT
      yaw > 11f && yaw <= 42f -> FaceCaptureAngle.LEFT
      yaw < -11f && yaw >= -42f -> FaceCaptureAngle.RIGHT
      else -> null
    }
  }

  /**
   * Extracts a 16-dimensional L2-normalized geometric feature vector from ML Kit
   * facial landmarks. Strictly stores numerical geometric ratios — never raw images.
   */
  fun extractGeometricVector(face: Face): List<Double>? {
    val leftEye = face.getLandmark(FaceLandmark.LEFT_EYE)?.position ?: return null
    val rightEye = face.getLandmark(FaceLandmark.RIGHT_EYE)?.position ?: return null
    val noseBase = face.getLandmark(FaceLandmark.NOSE_BASE)?.position ?: return null
    val mouthLeft = face.getLandmark(FaceLandmark.MOUTH_LEFT)?.position ?: return null
    val mouthRight = face.getLandmark(FaceLandmark.MOUTH_RIGHT)?.position ?: return null
    val mouthBottom = face.getLandmark(FaceLandmark.MOUTH_BOTTOM)?.position ?: return null

    val leftCheek = face.getLandmark(FaceLandmark.LEFT_CHEEK)?.position ?: leftEye
    val rightCheek = face.getLandmark(FaceLandmark.RIGHT_CHEEK)?.position ?: rightEye
    val leftEar = face.getLandmark(FaceLandmark.LEFT_EAR)?.position ?: leftCheek
    val rightEar = face.getLandmark(FaceLandmark.RIGHT_EAR)?.position ?: rightCheek

    val iod = dist(leftEye, rightEye).coerceAtLeast(1.0)
    val eyeMid = PointF((leftEye.x + rightEye.x) / 2f, (leftEye.y + rightEye.y) / 2f)
    val mouthMid = PointF((mouthLeft.x + mouthRight.x) / 2f, (mouthLeft.y + mouthRight.y) / 2f)

    val raw = listOf(
      dist(eyeMid, noseBase) / iod,
      dist(noseBase, mouthMid) / iod,
      dist(noseBase, mouthBottom) / iod,
      dist(mouthLeft, mouthRight) / iod,
      dist(eyeMid, mouthBottom) / iod,
      dist(leftEye, noseBase) / iod,
      dist(rightEye, noseBase) / iod,
      dist(leftEye, mouthLeft) / iod,
      dist(rightEye, mouthRight) / iod,
      dist(leftCheek, rightCheek) / iod,
      dist(leftCheek, noseBase) / iod,
      dist(rightCheek, noseBase) / iod,
      dist(leftEar, rightEar) / iod,
      dist(leftEar, mouthBottom) / iod,
      dist(rightEar, mouthBottom) / iod,
      ((face.boundingBox.width().toDouble() / face.boundingBox.height().coerceAtLeast(1).toDouble())),
    )

    return l2Normalize(raw)
  }

  fun averageAndNormalize(vectors: List<List<Double>>): List<Double> {
    if (vectors.isEmpty()) return emptyList()
    val dim = vectors.first().size
    val sum = DoubleArray(dim)
    for (vec in vectors) {
      if (vec.size == dim) {
        for (i in 0 until dim) {
          sum[i] += vec[i]
        }
      }
    }
    val avg = sum.map { it / vectors.size }
    return l2Normalize(avg)
  }

  fun cosineSimilarity(a: List<Double>, b: List<Double>): Double {
    if (a.isEmpty() || a.size != b.size) return 0.0
    var dot = 0.0
    var normA = 0.0
    var normB = 0.0
    for (i in a.indices) {
      dot += a[i] * b[i]
      normA += a[i] * a[i]
      normB += b[i] * b[i]
    }
    val denom = sqrt(normA) * sqrt(normB)
    return if (denom <= 1e-9) 0.0 else (dot / denom).coerceIn(-1.0, 1.0)
  }

  private fun l2Normalize(values: List<Double>): List<Double> {
    val norm = sqrt(values.sumOf { it * it }).coerceAtLeast(1e-9)
    return values.map { (it / norm).let { v -> kotlin.math.round(v * 10000.0) / 10000.0 } }
  }

  private fun dist(a: PointF, b: PointF): Double =
    hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble())

  fun generateQrMatrix(content: String, size: Int = 41): Array<BooleanArray> {
    val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
    return Array(bitMatrix.height) { y ->
      BooleanArray(bitMatrix.width) { x -> bitMatrix.get(x, y) }
    }
  }
}
