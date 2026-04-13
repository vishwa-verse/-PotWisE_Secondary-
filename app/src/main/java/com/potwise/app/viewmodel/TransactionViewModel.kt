package com.potwise.app.viewmodel

import android.util.Log
import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.potwise.app.data.model.Transaction
import com.potwise.app.ui.transactions.FilterData
import java.util.Calendar
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.potwise.app.ml.TFLiteManager
import com.potwise.app.ml.AnomalyEnsembleManager
import java.text.SimpleDateFormat
import java.lang.Exception
import java.util.Date
import java.util.Locale

data class InsightsResult(
    val forecastText: String,
    val anomalousTimestamps: Set<Long>
)

class TransactionViewModel(application: Application) : AndroidViewModel(application) {

    private val currentUid = FirebaseAuth.getInstance().currentUser?.uid ?: "guest"
    private val tfliteManager = TFLiteManager(application, currentUid)
    private val ensembleManager = AnomalyEnsembleManager(application, currentUid)

    private val db = FirebaseFirestore.getInstance()

    init {
        hydrateAiWeightsFromCloud()
    }

    private fun hydrateAiWeightsFromCloud() {
        if (currentUid == "guest") return
        db.collection("users").document(currentUid)
            .collection("ai_state").document("current")
            .get()
            .addOnSuccessListener { doc ->
                if (doc.exists()) {
                    val fWeights = doc.get("forecast_weights") as? List<Double>
                    val multiverse = doc.get("multiverse_weights") as? Map<String, List<Double>>
                    
                    fWeights?.let { weights ->
                        tfliteManager.setWeights(weights.map { it.toFloat() })
                    }
                    multiverse?.let { mv ->
                        val floatMultiverse = mv.mapValues { entry -> 
                            entry.value.map { it.toFloat() } 
                        }
                        ensembleManager.setAllWeights(floatMultiverse)
                    }
                    Log.d("AI_SYNC", "AI Multiverse hydrated successfully from Cloud")
                } else {
                    Log.d("AI_SYNC", "Cloud brain empty. Performing proactive first-run backup.")
                    syncAiWeightsToCloud()
                }
            }
    }

    private fun syncAiWeightsToCloud() {
        if (currentUid == "guest") return
        val state = hashMapOf(
            "forecast_weights" to tfliteManager.getWeights(),
            "multiverse_weights" to ensembleManager.getAllWeights(),
            "last_sync" to System.currentTimeMillis()
        )
        
        db.collection("users").document(currentUid)
            .collection("ai_state").document("current")
            .set(state)
            .addOnFailureListener { Log.e("AI_SYNC", "Failed to sync AI Multiverse to Cloud", it) }
    }

    private fun getUserId(): String? {
        return FirebaseAuth.getInstance().currentUser?.uid
    }

    fun saveTransaction(
        transaction: Transaction,
        onSuccess: () -> Unit,
        onFailure: () -> Unit
    ) {
        // 🔥 DEBUG: print what is being sent
        Log.d("SAVE_DEBUG", "Saving transaction: $transaction")

        val uid = getUserId() ?: return

        db.collection("users")
            .document(uid)
            .collection("transactions")
            .add(transaction)
            .addOnSuccessListener { docRef ->
                Log.d("SAVE_DEBUG", "Saved successfully with ID: ${docRef.id}")
                // 🔥 Self-Learning: Train the AI on this new data point
                ensembleManager.trainOnDevice(transaction)
                syncAiWeightsToCloud() // 🛰️ Backup brain to cloud
                onSuccess()
            }
            .addOnFailureListener { e ->
                Log.e("SAVE_DEBUG", "Error saving transaction", e)
                onFailure()
            }
    }
    fun getTransactions(
        onResult: (List<Transaction>) -> Unit
    ) {
        val uid = getUserId() ?: return

        db.collection("users")
            .document(uid)
            .collection("transactions")
            .get()
            .addOnSuccessListener { result ->

                val list = result.documents.map { doc ->
                    doc.toObject(Transaction::class.java)!!.also { it.documentId = doc.id }
                }

                // 🔥 SORT BY LATEST FIRST
                val sortedList = list.sortedByDescending { it.timestamp }

                onResult(sortedList)
            }
    }
    fun getFilteredTransactions(
        filters: FilterData,
        onResult: (List<Transaction>) -> Unit
    ) {

        val uid = getUserId() ?: return

        var query: Query = db.collection("users")
            .document(uid)
            .collection("transactions")

        // 🔹 Type
        if (filters.type != "ALL") {
            query = query.whereEqualTo("type", filters.type)
        }

        // 🔹 Category (ONLY when valid)
        if (!filters.transferOnly &&
            filters.type == "EXPENSE" &&
            filters.category != "ALL"
        ) {
            query = query.whereEqualTo("category", filters.category)
        }

        // 🔹 SORT
        query = query.orderBy("timestamp", Query.Direction.DESCENDING)

        query.get().addOnSuccessListener { result ->

            var list = result.documents.map { doc ->
                doc.toObject(Transaction::class.java)!!.also { it.documentId = doc.id }
            }

            // 🔥 TRANSFER FILTER (LOCAL)
            if (filters.transferOnly) {
                list = list.filter { it.transfer }
            }

            // 🔥 MONTH & YEAR FILTER (LOCAL)
            list = list.filter { t ->

                val cal = Calendar.getInstance()
                cal.timeInMillis = t.timestamp

                val month = cal.get(Calendar.MONTH) + 1
                val year = cal.get(Calendar.YEAR)

                val monthMap = mapOf(
                    "JAN" to 1,"FEB" to 2,"MAR" to 3,"APR" to 4,"MAY" to 5,"JUN" to 6,
                    "JUL" to 7,"AUG" to 8,"SEP" to 9,"OCT" to 10,"NOV" to 11,"DEC" to 12
                )

                val monthMatch = if (filters.month == "ALL") true else month == monthMap[filters.month]
                val yearMatch = if (filters.year == "ALL") true else year == filters.year.toInt()

                monthMatch && yearMatch
            }

            onResult(list)
        }
    }

    fun acknowledgeTransaction(tx: Transaction, onDone: () -> Unit) {
        val uid = getUserId() ?: return
        val docId = tx.documentId ?: return
        db.collection("users").document(uid)
            .collection("transactions").document(docId)
            .update("acknowledged", true)
            .addOnSuccessListener { 
                // 🔥 Learning: This was an outlier the AI should accept as normal
                ensembleManager.trainOnDevice(tx)
                syncAiWeightsToCloud() // 🛰️ Backup the newly learned pattern
                onDone() 
            }
    }

    fun deleteTransaction(tx: Transaction, onDone: () -> Unit) {
        val uid = getUserId() ?: return
        val docId = tx.documentId ?: return
        db.collection("users").document(uid)
            .collection("transactions").document(docId)
            .delete()
            .addOnSuccessListener { onDone() }
    }

    fun analyzeTransactions(allTx: List<Transaction>): InsightsResult {
        // 1. Filter out only true expenses
        val expenses = allTx.filter { it.type == "EXPENSE" && !it.transfer && it.category != null }
        
        // 2. Data Preparation for TFLite (Daily Totals)
        val dailyTotals = getDailyTotals(expenses)
        val sortedDays = dailyTotals.keys.sorted() // sorted by date string YYYY-MM-DD
        
        
        // 4. ML Forecasting & Live Learning
        var forecastText = ""
        Log.d("ML_DEBUG", "Found ${sortedDays.size} unique days of expenses")
        
        if (sortedDays.size < 7) {
            val remaining = 7 - sortedDays.size
            forecastText = "App is learning your habits ($remaining days of data to go)..."
        } else {
            // Get last 7 days of totals for prediction
            val last7Days = sortedDays.takeLast(7).map { dailyTotals[it]!!.toFloat() }.toFloatArray()
            val prediction = tfliteManager.predict(last7Days)
            
            // 🔥 Smart Training: Only train if we have NEW data
            val prefs = getApplication<Application>().getSharedPreferences("ai_prefs", Context.MODE_PRIVATE)
            val lastTrainedTs = prefs.getLong("last_trained_ts", 0L)
            val latestTs = expenses.maxOfOrNull { it.timestamp } ?: 0L

            if (sortedDays.size >= 8 && latestTs > lastTrainedTs) {
                val trainInput = sortedDays.dropLast(1).takeLast(7).map { dailyTotals[it]!!.toFloat() }.toFloatArray()
                val trainLabel = dailyTotals[sortedDays.last()]!!.toFloat()
                
                Log.d("ML_DEBUG", "New data detected. Learning from latest transactions...")
                tfliteManager.train(trainInput, trainLabel)
                
                // Remember this timestamp so we don't train on it again
                prefs.edit().putLong("last_trained_ts", latestTs).apply()
            } else {
                Log.d("ML_DEBUG", "No new data. Skipping training to keep predictions stable.")
            }

            // Calculate accurate monthly projection
            val currentCal = Calendar.getInstance()
            val daysInMonth = currentCal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val todayDay = currentCal.get(Calendar.DAY_OF_MONTH)
            val remainingDays = daysInMonth - todayDay

            // Sum what's already been spent this month
            val thisMonth = currentCal.get(Calendar.MONTH)
            val thisYear = currentCal.get(Calendar.YEAR)
            val alreadySpentThisMonth = expenses.filter { tx ->
                val c = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
                c.get(Calendar.MONTH) == thisMonth && c.get(Calendar.YEAR) == thisYear
            }.sumOf { it.amount }

            val projectedTotal = alreadySpentThisMonth + (prediction * remainingDays)

            // Calculate current balance and this month's pot contributions from all transactions
            val totalIncome = allTx.filter { it.type == "INCOME" }.sumOf { it.amount }
            val totalExpense = allTx.filter { it.type == "EXPENSE" }.sumOf { it.amount }
            val totalToPot = allTx.filter { it.type == "MOVE_TO_POT" }.sumOf { it.amount }
            val totalFromPot = allTx.filter { it.type == "MOVE_FROM_POT" }.sumOf { it.amount }
            val currentBalance = totalIncome - totalExpense - totalToPot + totalFromPot

            val toPotThisMonth = allTx.filter { tx ->
                tx.type == "MOVE_TO_POT" &&
                Calendar.getInstance().apply { timeInMillis = tx.timestamp }.let {
                    it.get(Calendar.MONTH) == thisMonth && it.get(Calendar.YEAR) == thisYear
                }
            }.sumOf { it.amount }

            val projectedSavings = currentBalance + toPotThisMonth - projectedTotal

            forecastText = "Forecast for tomorrow's spending: ₹${prediction.toInt()}.\n\n"
            forecastText += "Spent so far this month: ₹${alreadySpentThisMonth.toInt()}.(transfers excluded)\n\n"
            forecastText += "Projected total expense this month: ₹${projectedTotal.toInt()} (${remainingDays}d remaining).\n\n"
            forecastText += "Projected savings this month: ₹${projectedSavings.toInt()}."
        }

        // 5. 🤖 Ensemble Anomaly Detection (auto-selects stage based on data maturity)
        val anomalousTimestamps = ensembleManager.detectAnomalies(expenses)
        val currentMonth = Calendar.getInstance().get(Calendar.MONTH)
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)

        // Derive which categories are anomalous THIS month for the WARNING message
        val anomalousCategoriesCurrentMonth = mutableSetOf<String>()
        expenses.filter { it.timestamp in anomalousTimestamps }.forEach { tx ->
            val cal = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
            if (cal.get(Calendar.MONTH) == currentMonth && cal.get(Calendar.YEAR) == currentYear) {
                tx.category?.let { anomalousCategoriesCurrentMonth.add(it) }
            }
        }

        if (anomalousCategoriesCurrentMonth.isNotEmpty()) {
            forecastText += "\nWARNING: Unusual spending detected in [${anomalousCategoriesCurrentMonth.joinToString(", ")}]."
        }

        return InsightsResult(forecastText, anomalousTimestamps)
    }

    private fun getDailyTotals(expenses: List<Transaction>): Map<String, Double> {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        return expenses.groupBy { sdf.format(it.timestamp) }
            .mapValues { entry -> entry.value.sumOf { it.amount } }
    }



    fun performFactoryReset(onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {
        if (currentUid == "guest") return
        
        val userDocRef = db.collection("users").document(currentUid)
        
        // 1. Fetch all transactions for deletion
        userDocRef.collection("transactions").get()
            .addOnSuccessListener { querySnapshot ->
                val batch = db.batch()
                
                // Add each transaction deletion to the batch
                for (doc in querySnapshot) {
                    batch.delete(doc.reference)
                }
                
                // 2. Add AI state document for deletion
                val aiStateRef = userDocRef.collection("ai_state").document("current")
                batch.delete(aiStateRef)
                
                // 3. Add User Root document for deletion
                batch.delete(userDocRef)
                
                // 4. Commit all deletions
                batch.commit()
                    .addOnSuccessListener {
                        // 5. Finally, wipe local AI brain files from the phone
                        tfliteManager.deleteWeights()
                        ensembleManager.deleteWeights()
                        
                        Log.d("FACTORY_RESET", "Total sync and local wipe successful for user: $currentUid")
                        onSuccess()
                    }
                    .addOnFailureListener { onFailure(it) }
            }
            .addOnFailureListener { onFailure(it) }
    }

    override fun onCleared() {
        super.onCleared()
        tfliteManager.close()
        ensembleManager.close()
    }
}