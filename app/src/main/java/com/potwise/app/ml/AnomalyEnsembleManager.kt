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

    private val categoryEnsembles = mutableMapOf<String, CategoryEnsemble>()

    companion object {
        const val ANOMALY_THRESHOLD = 0.65f
    }

    /** Inner class representing a perfectly isolated category universe */
    private inner class CategoryEnsemble(val category: String) {
        val kMeans = KMeansDetector()
        val autoencoder = AutoencoderDetector(context, userId, category)

        fun detect(expensesInCategory: List<Transaction>): Set<Long> {
            val uniqueDays = countUniqueDays(expensesInCategory)
            if (uniqueDays < 8) return medianRuleDetect(expensesInCategory)

            kMeans.train(expensesInCategory)
            return expensesInCategory.filter { tx ->
                if (tx.acknowledged) return@filter false
                val s1 = kMeans.getAnomalyScore(tx)
                val s2 = autoencoder.getAnomalyScore(tx)
                (0.4f * s1 + 0.6f * s2) > ANOMALY_THRESHOLD
            }.map { it.timestamp }.toSet()
        }

        fun train(tx: Transaction) {
            autoencoder.train(tx)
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
    }

    private fun getEnsembleFor(category: String?): CategoryEnsemble {
        val cat = (category ?: "OTHERS").uppercase()
        return categoryEnsembles.getOrPut(cat) { CategoryEnsemble(cat) }
    }

    /** Main entry point. Returns anomalous transaction timestamps. */
    fun detectAnomalies(expenses: List<Transaction>): Set<Long> {
        val allAnomalies = mutableSetOf<Long>()
        // Process each category universe independently
        expenses.groupBy { (it.category ?: "OTHERS").uppercase() }.forEach { (cat, list) ->
            allAnomalies.addAll(getEnsembleFor(cat).detect(list))
        }
        return allAnomalies
    }

    fun trainOnDevice(tx: Transaction) {
        if (tx.type == "EXPENSE" && !tx.transfer) {
            getEnsembleFor(tx.category).train(tx)
        }
    }

    /** Cloud Sync: Export every 'Brain' in the multiverse */
    fun getAllWeights(): Map<String, List<Float>> {
        return categoryEnsembles.mapValues { it.value.autoencoder.getWeights() }
    }

    /** Cloud Sync: Import every 'Brain' from the multiverse */
    fun setAllWeights(multiverseWeights: Map<String, List<Float>>) {
        multiverseWeights.forEach { (cat, weights) ->
            getEnsembleFor(cat).autoencoder.setWeights(weights)
        }
    }

    fun deleteWeights() {
        // 1. Clear memory
        categoryEnsembles.clear()
        
        // 2. Physical Disk Sweep: Find and kill all category-specific brain files for this user
        val files = context.filesDir.listFiles()
        files?.forEach { file ->
            if (file.name.startsWith("anomaly_weights_${userId}_") && file.name.endsWith(".bin")) {
                file.delete()
                Log.d("FACTORY_RESET", "Deleted local brain file: ${file.name}")
            }
        }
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
    
    fun close() {}
}
