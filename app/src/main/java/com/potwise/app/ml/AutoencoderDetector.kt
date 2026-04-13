package com.potwise.app.ml

import com.potwise.app.data.model.Transaction
import android.content.Context
import android.util.Log
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Stage 2/3 Automated Anomaly Detector: Neural Autoencoder (Pure Kotlin)
 * 
 * Architecture:
 * - Input: [Amount, Category, DayOfWeek] (3)
 * - Hidden: Bottleneck Layer (2)
 * - Output: Reconstruction of Input (3)
 * 
 * This model trains itself on-device using Stochastic Gradient Descent (SGD).
 * No Python or TFLite files required.
 */
class AutoencoderDetector(private val context: Context, private val userId: String) {

    private val inputDim = 3
    private val hiddenDim = 2
    private val learningRate = 0.01f
    
    // Weights & Biases
    private var wEnc = Array(inputDim) { FloatArray(hiddenDim) { 0.1f } }
    private var bEnc = FloatArray(hiddenDim) { 0f }
    private var wDec = Array(hiddenDim) { FloatArray(inputDim) { 0.1f } }
    private var bDec = FloatArray(inputDim) { 0f }

    private val weightsFile = File(context.filesDir, "anomaly_weights_$userId.bin")

    init {
        loadWeights()
    }

    /**
     * Train the network on a single transaction.
     * This is called automatically every time a transaction is saved/accepted.
     */
    fun train(tx: Transaction) {
        val x = toFeatures(tx)
        
        // --- 1. Forward Pass ---
        // Hidden layer (ReLU)
        val hidden = FloatArray(hiddenDim)
        for (j in 0 until hiddenDim) {
            var sum = bEnc[j]
            for (i in 0 until inputDim) sum += x[i] * wEnc[i][j]
            hidden[j] = if (sum > 0) sum else 0f // ReLU
        }
        
        // Output layer (Linear)
        val output = FloatArray(inputDim)
        for (j in 0 until inputDim) {
            var sum = bDec[j]
            for (i in 0 until hiddenDim) sum += hidden[i] * wDec[i][j]
            output[j] = sum
        }

        // --- 2. Backward Pass (Gradients) ---
        // Loss = (x - output)^2
        var mse = 0f
        val dLossOutput = FloatArray(inputDim)
        for (i in 0 until inputDim) {
            val error = x[i] - output[i]
            mse += error.pow(2)
            dLossOutput[i] = -2f * error
        }
        mse /= inputDim
        Log.d("AI_DEBUG", "Anomaly AI Training - MSE Loss: $mse")

        // Gradient for Decoder
        for (i in 0 until hiddenDim) {
            for (j in 0 until inputDim) {
                val gradW = dLossOutput[j] * hidden[i]
                wDec[i][j] -= learningRate * gradW
            }
        }
        for (j in 0 until inputDim) {
            bDec[j] -= learningRate * dLossOutput[j]
        }

        // Gradient for Encoder
        val dLossHidden = FloatArray(hiddenDim)
        for (i in 0 until hiddenDim) {
            var sum = 0f
            for (j in 0 until inputDim) sum += dLossOutput[j] * wDec[i][j]
            dLossHidden[i] = if (hidden[i] > 0) sum else 0f // ReLU gradient
        }

        for (i in 0 until inputDim) {
            for (j in 0 until hiddenDim) {
                val gradW = dLossHidden[j] * x[i]
                wEnc[i][j] -= learningRate * gradW
            }
        }
        for (j in 0 until hiddenDim) {
            bEnc[j] -= learningRate * dLossHidden[j]
        }

        saveWeights()
    }

    /**
     * returns reconstruction error (0.0 to 1.0+)
     */
    fun getAnomalyScore(tx: Transaction): Float {
        val x = toFeatures(tx)
        
        // Forward Pass only
        val hidden = FloatArray(hiddenDim)
        for (j in 0 until hiddenDim) {
            var sum = bEnc[j]
            for (i in 0 until inputDim) sum += x[i] * wEnc[i][j]
            hidden[j] = if (sum > 0) sum else 0f
        }
        
        var mse = 0f
        for (j in 0 until inputDim) {
            var sum = bDec[j]
            for (i in 0 until hiddenDim) sum += hidden[i] * wDec[i][j]
            mse += (x[j] - sum).pow(2)
        }
        
        return (mse / inputDim).coerceIn(0f, 1.5f)
    }

    private fun toFeatures(tx: Transaction): FloatArray {
        val amountNorm = (tx.amount / 5000.0).coerceIn(0.0, 1.5).toFloat()
        val catEncoded = when (tx.category?.uppercase()) {
            "FOOD" -> 0.1f
            "SHOPPING" -> 0.5f
            "OTHERS" -> 0.9f
            else -> 0.0f
        }
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = tx.timestamp }
        val dayNorm = (cal.get(java.util.Calendar.DAY_OF_WEEK) - 1) / 6.0f
        
        return floatArrayOf(amountNorm, catEncoded, dayNorm)
    }

    fun getWeights(): List<Float> {
        val list = mutableListOf<Float>()
        wEnc.forEach { row -> row.forEach { list.add(it) } }
        bEnc.forEach { list.add(it) }
        wDec.forEach { row -> row.forEach { list.add(it) } }
        bDec.forEach { list.add(it) }
        return list
    }

    fun setWeights(weights: List<Float>) {
        val totalParams = (inputDim * hiddenDim) + hiddenDim + (hiddenDim * inputDim) + inputDim
        if (weights.size != totalParams) return
        
        var idx = 0
        for (i in 0 until inputDim) for (j in 0 until hiddenDim) wEnc[i][j] = weights[idx++]
        for (j in 0 until hiddenDim) bEnc[j] = weights[idx++]
        for (i in 0 until hiddenDim) for (j in 0 until inputDim) wDec[i][j] = weights[idx++]
        for (j in 0 until inputDim) bDec[j] = weights[idx++]
        
        saveWeights()
        Log.d("AI_DEBUG", "Autoencoder brain HYDRATED from Cloud")
    }

    private fun saveWeights() {
        try {
            val totalParams = (inputDim * hiddenDim) + hiddenDim + (hiddenDim * inputDim) + inputDim
            val buffer = ByteBuffer.allocate(totalParams * 4).order(ByteOrder.nativeOrder())
            
            wEnc.forEach { row -> row.forEach { buffer.putFloat(it) } }
            bEnc.forEach { buffer.putFloat(it) }
            wDec.forEach { row -> row.forEach { buffer.putFloat(it) } }
            bDec.forEach { buffer.putFloat(it) }
            
            weightsFile.writeBytes(buffer.array())
        } catch (e: Exception) { Log.e("AI_DEBUG", "Failed to save autoencoder weights") }
    }

    private fun loadWeights() {
        if (!weightsFile.exists()) return
        try {
            val bytes = weightsFile.readBytes()
            val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.nativeOrder())
            
            for (i in 0 until inputDim) for (j in 0 until hiddenDim) wEnc[i][j] = buffer.float
            for (j in 0 until hiddenDim) bEnc[j] = buffer.float
            for (i in 0 until hiddenDim) for (j in 0 until inputDim) wDec[i][j] = buffer.float
            for (j in 0 until inputDim) bDec[j] = buffer.float
            
            Log.d("AI_DEBUG", "Autoencoder 'Brain' loaded successfully")
        } catch (e: Exception) { Log.e("AI_DEBUG", "Failed to load autoencoder weights") }
    }

    fun deleteWeights() {
        if (weightsFile.exists()) {
            weightsFile.delete()
            Log.d("AI_DEBUG", "Autoencoder brain wiped locally")
        }
    }
}
