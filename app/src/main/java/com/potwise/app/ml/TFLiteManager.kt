package com.potwise.app.ml

import android.content.Context
import android.util.Log
import org.tensorflow.lite.Interpreter
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class TFLiteManager(private val context: Context, private val userId: String) {

    private var interpreter: Interpreter? = null
    private val modelFileName = "forecast_model.tflite"
    private val modelFile: File by lazy { File(context.filesDir, modelFileName) }
    
    // 🔥 PERSISTENT MEMORY (The 'Brain' weights) - Isolated per User
    private val weightsFile = File(context.filesDir, "forecast_weights_$userId.bin")
    private var weightsW = FloatArray(7) { 0.1f } 
    private var biasB = FloatArray(1) { 0f }
    private val SCALE_FACTOR = 1000f

    init {
        refreshModelFromAssets()
        loadWeights()
        loadModel()
    }

    private fun refreshModelFromAssets() {
        try {
            context.assets.open("base_forecast_model.tflite").use { input ->
                FileOutputStream(modelFile).use { output -> input.copyTo(output) }
            }
        } catch (e: Exception) { Log.e("ML_DEBUG", "Error refreshing model", e) }
    }

    private fun loadModel() {
        try {
            val options = Interpreter.Options()
            interpreter = Interpreter(modelFile, options)
            Log.d("ML_DEBUG", "Stateless AI Engine Loaded (v4.1 - Normalized)")
        } catch (e: Exception) { Log.e("ML_DEBUG", "Error loading model", e) }
    }

    fun predict(last7Days: FloatArray): Float {
        if (last7Days.size != 7) return 0f
        val currentInterpreter = interpreter ?: return 0f

        // Normalize inputs: [1000, 2000] -> [1.0, 2.0]
        val normalizedInputs = FloatArray(7) { last7Days[it] / SCALE_FACTOR }

        val inputs = mapOf(
            "x" to arrayOf(normalizedInputs),
            "W_in" to arrayOf(weightsW),
            "b_in" to biasB
        )
        val outputs = mutableMapOf<String, Any>()
        val resultBuffer = Array(1) { FloatArray(1) }
        outputs["result"] = resultBuffer

        return try {
            currentInterpreter.runSignature(inputs, outputs, "infer")
            val denormalizedResult = resultBuffer[0][0] * SCALE_FACTOR
            denormalizedResult
        } catch (e: Exception) {
            Log.e("ML_DEBUG", "Inference failed", e)
            0f
        }
    }

    fun train(last7Days: FloatArray, actualValue: Float): Float {
        if (last7Days.size != 7) return -1f
        val currentInterpreter = interpreter ?: return -1f

        // Normalize inputs and target
        val normalizedInputs = FloatArray(7) { last7Days[it] / SCALE_FACTOR }
        val normalizedTarget = actualValue / SCALE_FACTOR

        val inputs = mapOf(
            "x" to arrayOf(normalizedInputs),
            "y" to arrayOf(floatArrayOf(normalizedTarget)),
            "W_in" to arrayOf(weightsW),
            "b_in" to biasB
        )
        val outputs = mutableMapOf<String, Any>()
        val lossBuffer = Array(1) { FloatArray(1) }
        val newWBuffer = Array(1) { FloatArray(7) }
        val newBBuffer = FloatArray(1)
        
        outputs["loss"] = lossBuffer
        outputs["W_out"] = newWBuffer
        outputs["b_out"] = newBBuffer

        return try {
            currentInterpreter.runSignature(inputs, outputs, "train")
            
            val loss = lossBuffer[0][0]
            
            // 🛡️ SAFETY CHECK: If loss is Infinity or NaN, do NOT update weights
            if (loss.isInfinite() || loss.isNaN()) {
                Log.e("ML_DEBUG", "Training blocked: Loss is $loss. Resetting weights...")
                resetWeights()
                return -1f
            }

            // Update the Brain
            weightsW = newWBuffer[0]
            biasB[0] = newBBuffer[0]
            saveWeights()
            
            Log.d("ML_DEBUG", "Training complete. Loss: $loss")
            loss
        } catch (e: Exception) {
            Log.e("ML_DEBUG", "Training failed", e)
            -1f
        }
    }

    private fun resetWeights() {
        weightsW = FloatArray(7) { 0.1f }
        biasB[0] = 0f
        saveWeights()
    }

    private fun saveWeights() {
        try {
            val buffer = ByteBuffer.allocate(8 * 4).order(ByteOrder.nativeOrder())
            for (w in weightsW) buffer.putFloat(w)
            buffer.putFloat(biasB[0])
            weightsFile.writeBytes(buffer.array())
        } catch (e: Exception) { Log.e("ML_DEBUG", "Weight save failed", e) }
    }

    private fun loadWeights() {
        if (!weightsFile.exists()) return
        try {
            val bytes = weightsFile.readBytes()
            val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.nativeOrder())
            if (bytes.size == (8 * 4)) {
                for (i in 0..6) {
                    val w = buffer.float
                    // Recover from Infinity/NaN if they were already saved
                    weightsW[i] = if (w.isFinite()) w else 0.1f 
                }
                val b = buffer.float
                biasB[0] = if (b.isFinite()) b else 0f
                Log.d("ML_DEBUG", "Weights loaded and verified")
            }
        } catch (e: Exception) { Log.e("ML_DEBUG", "Weight load failed", e) }
    }

    fun getWeights(): List<Float> {
        val list = mutableListOf<Float>()
        weightsW.forEach { list.add(it) }
        list.add(biasB[0])
        return list
    }

    fun setWeights(weights: List<Float>) {
        if (weights.size != 8) return // 7 weights + 1 bias
        for (i in 0..6) weightsW[i] = weights[i]
        biasB[0] = weights[7]
        saveWeights()
        Log.d("ML_DEBUG", "Forecast brain HYDRATED from Cloud")
    }

    fun deleteWeights() {
        if (weightsFile.exists()) {
            weightsFile.delete()
            Log.d("ML_DEBUG", "Forecast brain wiped locally")
        }
    }

    fun close() {
        interpreter?.close()
    }
}
