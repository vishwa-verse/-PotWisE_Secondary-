package com.potwise.app.ml

import com.potwise.app.data.model.Transaction
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Stage 1 Anomaly Detector: K-Means Clustering (Pure Kotlin, no model file needed)
 * Activates when: 8-50 expense transactions exist.
 * Anomaly Score: Z-score of distance from nearest cluster centroid, mapped to [0, 1].
 */
class KMeansDetector {

    private val K = 3
    private val ITERATIONS = 50
    private var centroids: Array<FloatArray> = emptyArray()
    private var meanDistance = 0f
    private var stdDistance = 1f

    val isReady: Boolean get() = centroids.isNotEmpty()

    /** Train centroids on the given expense list. Call before getAnomalyScore. */
    fun train(expenses: List<Transaction>) {
        val points = expenses.filter { !it.acknowledged }.map { toFeatures(it) }
        if (points.size < K) return

        // Initialize: pick K random distinct points as starting centroids
        centroids = points.shuffled().take(K).map { it.clone() }.toTypedArray()

        // Lloyd's algorithm
        repeat(ITERATIONS) {
            val assignments = points.map { nearestCentroidIndex(it) }
            for (k in 0 until K) {
                val cluster = points.filterIndexed { i, _ -> assignments[i] == k }
                if (cluster.isNotEmpty()) {
                    centroids[k] = FloatArray(FEATURE_SIZE) { j ->
                        cluster.map { it[j] }.average().toFloat()
                    }
                }
            }
        }

        // Compute distance statistics for Z-score normalization
        val distances = points.map { p -> euclidean(p, centroids[nearestCentroidIndex(p)]) }
        meanDistance = distances.average().toFloat()
        val variance = distances.map { (it - meanDistance).pow(2) }.average()
        stdDistance = sqrt(variance.toFloat()).coerceAtLeast(1e-6f)
    }

    /**
     * Returns an anomaly score in [0, 1].
     * Score > 0.65 is considered anomalous by the ensemble.
     */
    fun getAnomalyScore(tx: Transaction): Float {
        if (!isReady) return 0f
        val point = toFeatures(tx)
        val dist = euclidean(point, centroids[nearestCentroidIndex(point)])
        // Z-score: how many std deviations above mean distance (3-sigma = score 1.0)
        val z = (dist - meanDistance) / stdDistance
        return (z / 3f).coerceIn(0f, 1f)
    }

    private fun toFeatures(tx: Transaction): FloatArray {
        val amountNorm = (tx.amount / 5000.0).coerceIn(0.0, 1.0).toFloat()
        
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = tx.timestamp }
        val dayNorm = (cal.get(java.util.Calendar.DAY_OF_WEEK) - 1) / 6.0f
        val hourNorm = cal.get(java.util.Calendar.HOUR_OF_DAY) / 23.0f
        
        return floatArrayOf(amountNorm, dayNorm, hourNorm)
    }

    private fun nearestCentroidIndex(point: FloatArray): Int =
        centroids.indices.minByOrNull { euclidean(point, centroids[it]) } ?: 0

    private fun euclidean(a: FloatArray, b: FloatArray): Float =
        sqrt(a.indices.sumOf { (a[it] - b[it]).toDouble().pow(2) }.toFloat())

    companion object {
        private const val FEATURE_SIZE = 3
    }
}
