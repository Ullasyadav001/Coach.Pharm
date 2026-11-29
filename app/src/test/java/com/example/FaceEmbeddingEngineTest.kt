package com.example

import com.example.biometric.FaceEmbeddingEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FaceEmbeddingEngineTest {

  @Test
  fun `cosineSimilarity returns 1 for identical normalized vectors`() {
    val v1 = FaceEmbeddingEngine.averageAndNormalize(
      listOf(listOf(0.3, 0.4, 0.5, 0.2, 0.1, 0.6, 0.2, 0.1, 0.3, 0.4, 0.5, 0.2, 0.1, 0.6, 0.2, 0.1))
    )
    val score = FaceEmbeddingEngine.cosineSimilarity(v1, v1)
    assertEquals(1.0, score, 0.01)
  }

  @Test
  fun `generateQrMatrix creates square matrix with dark modules`() {
    val matrix = FaceEmbeddingEngine.generateQrMatrix("COACHPHARM|rxpass_1234abcd|rx_1|RXPASS_1234ABCD")
    assertTrue(matrix.isNotEmpty())
    assertEquals(matrix.size, matrix[0].size)
    assertTrue(matrix.any { row -> row.any { it } })
  }
}
