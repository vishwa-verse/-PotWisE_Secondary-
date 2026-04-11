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
import java.text.SimpleDateFormat
import java.util.Locale

data class InsightsResult(
    val forecastText: String,
    val anomalousTimestamps: Set<Long>
)

class TransactionViewModel(application: Application) : AndroidViewModel(application) {

    private val tfliteManager = TFLiteManager(application)

    private val db = FirebaseFirestore.getInstance()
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
            .addOnSuccessListener { onDone() }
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
        
        // 3. Simple Anomaly Detection Baseline (Median)
        val categoryStats = calculateCategoryStats(expenses)
        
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

        // 5. Find anomalies
        val anomalousTimestamps = mutableSetOf<Long>()
        val anomalousCategoriesCurrentMonth = mutableSetOf<String>()
        val currentMonth = Calendar.getInstance().get(Calendar.MONTH)
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)

        for (tx in expenses) {
            if (tx.acknowledged) continue // 🔥 User accepted this - AI ignores it
            val cal = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
            val median = categoryStats[tx.category]
            var isAnomaly = false

            if (median != null && median > 0 && tx.amount > (median * 3)) {
                anomalousTimestamps.add(tx.timestamp)
                isAnomaly = true
            }

            if (cal.get(Calendar.MONTH) == currentMonth && cal.get(Calendar.YEAR) == currentYear && isAnomaly) {
                anomalousCategoriesCurrentMonth.add(tx.category!!)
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

    private fun calculateCategoryStats(expenses: List<Transaction>): Map<String, Double> {
        val stats = mutableMapOf<String, Double>()
        val grouped = expenses.groupBy { it.category!! }
        for ((cat, list) in grouped) {
            if (list.size >= 4) {
                val sorted = list.map { it.amount }.sorted()
                val median = if (list.size % 2 == 0) (sorted[list.size/2 - 1] + sorted[list.size/2]) / 2.0 else sorted[list.size/2]
                stats[cat] = median
            }
        }
        return stats
    }

    override fun onCleared() {
        super.onCleared()
        tfliteManager.close()
    }
}