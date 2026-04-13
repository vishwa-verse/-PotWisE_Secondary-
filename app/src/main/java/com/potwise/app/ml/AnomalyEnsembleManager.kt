package com.potwise.app.ml

import android.content.Context
import android.util.Log
import com.potwise.app.data.model.Transaction
import java.text.SimpleDateFormat
import java.util.*

/**
 * FULLY AUTOMATED Anomaly Ensemble Manager
 * 
 * Strategy:
 * - Stage 0 (< 8 Days): Median Rule
 * - Stage 1 (8+ Days): K-Means (Statistics) + Autoencoder (Neural Network)
 * 
 * This system is 100% on-device and requires zero manual model generation.
 */
class AnomalyEnsembleManager(private val context: Context, private val userId: String) {

    private val kMeans = KMeansDetector()
    private val autoencoder = AutoencoderDetector(context, userId)

    companion object {
        const val ANOMALY_THRESHOLD = 0.65f // Weighted consensus threshold
    }

    /** Main entry point. Returns anomalous transaction timestamps. */
    fun detectAnomalies(expenses: List<Transaction>): Set<Long> {
        val uniqueDays = countUniqueDays(expenses)
        
        // Cold start protection
        if (uniqueDays < 8) {
            return medianRuleDetect(expenses)
        }

        // Ensemble logic: Consensus between K-Means and Neural Autoencoder
        kMeans.train(expenses)
        
        return expenses.filter { tx ->
            if (tx.acknowledged) return@filter false
            
            val s1 = kMeans.getAnomalyScore(tx)      // Cluster distance
            val s2 = autoencoder.getAnomalyScore(tx)  // Reconstruction error
            
            // Consensus: Weighted average
            val consensusScore = (0.4f * s1) + (0.6f * s2)
            
            consensusScore > ANOMALY_THRESHOLD
        }.map { it.timestamp }.toSet()
    }

    /** Update the AI brain with a new transaction (Self-Learning) */
    fun trainOnDevice(tx: Transaction) {
        if (tx.type == "EXPENSE" && !tx.transfer) {
            autoencoder.train(tx)
        }
    }

    private fun countUniqueDays(expenses: List<Transaction>): Int {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        return expenses.map { sdf.format(Date(it.timestamp)) }.toSet().size
    }

    private fun medianRuleDetect(expenses: List<Transaction>): Set<Long> {
        val medians = calculateCategoryMedians(expenses)
        return expenses.filter { tx ->
            !tx.acknowledged &&
            medians[tx.category]?.let { m -> m > 0 && tx.amount > m * 3 } == true
        }.map { it.timestamp }.toSet()
    }

    fun getAutoencoderWeights(): List<Float> {
        return autoencoder.getWeights()
    }

    fun setAutoencoderWeights(weights: List<Float>) {
        autoencoder.setWeights(weights)
    }

    fun deleteWeights() {
        autoencoder.deleteWeights()
    }

    private fun calculateCategoryMedians(expenses: List<Transaction>): Map<String, Double> {
        val stats = mutableMapOf<String, Double>()
        for ((cat, list) in expenses.groupBy { it.category ?: "OTHERS" }) {
            if (list.size >= 4) {
                val sorted = list.map { it.amount }.sorted()
                stats[cat] = if (list.size % 2 == 0)
                    (sorted[list.size / 2 - 1] + sorted[list.size / 2]) / 2.0
                else
                    sorted[list.size / 2]
            }
        }
        return stats
    }
    
    fun close() {
        // Kotlin-native models don't need explicit closing like TFLite, 
        // but we keep this for architectural consistency.
    }
}
