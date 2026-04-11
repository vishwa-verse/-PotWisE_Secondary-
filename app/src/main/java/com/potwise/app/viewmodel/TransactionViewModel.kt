package com.potwise.app.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.potwise.app.data.model.Transaction
import com.google.firebase.firestore.Query
import java.util.Calendar
import com.potwise.app.ui.transactions.FilterData
import kotlin.math.pow
import kotlin.math.sqrt

data class InsightsResult(
    val forecastText: String,
    val anomalousTimestamps: Set<Long>
)

class TransactionViewModel : ViewModel() {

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

                val list = result.map {
                    it.toObject(Transaction::class.java)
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

            var list = result.map { it.toObject(Transaction::class.java) }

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

    fun analyzeTransactions(allTx: List<Transaction>): InsightsResult {
        // 1. Filter out only true expenses
        val expenses = allTx.filter { it.type == "EXPENSE" && !it.transfer && it.category != null }
        
        // 2. Calculate All-Time Baseline (Median) per Category
        val categoryStats = mutableMapOf<String, Double>() // category -> median
        val groupedByCategory = expenses.groupBy { it.category!! }

        for ((category, list) in groupedByCategory) {
            val n = list.size
            if (n >= 4) {
                val sorted = list.map { it.amount }.sorted()
                val mid = n / 2
                val median = if (n % 2 == 0) {
                    (sorted[mid - 1] + sorted[mid]) / 2.0
                } else {
                    sorted[mid]
                }
                categoryStats[category] = median
            }
        }

        // 3. Find current month anomalies and calculate current month total
        val currentCal = Calendar.getInstance()
        val currentMonth = currentCal.get(Calendar.MONTH)
        val currentYear = currentCal.get(Calendar.YEAR)
        val currentDay = currentCal.get(Calendar.DAY_OF_MONTH)
        val daysInMonth = currentCal.getActualMaximum(Calendar.DAY_OF_MONTH)

        val anomalousTimestamps = mutableSetOf<Long>()
        val anomalousCategoriesCurrentMonth = mutableSetOf<String>()
        var currentMonthExpense = 0.0

        for (tx in expenses) {
            val cal = Calendar.getInstance()
            cal.timeInMillis = tx.timestamp
            
            // 🔥 Check for anomaly universally (past and present)
            var isAnomaly = false
            val median = categoryStats[tx.category]
            if (median != null && median > 0) {
                if (tx.amount > (median * 3)) {
                    anomalousTimestamps.add(tx.timestamp)
                    isAnomaly = true
                }
            }
            
            // Only aggregate totals and warnings for the current month dashboard text
            if (cal.get(Calendar.MONTH) == currentMonth && cal.get(Calendar.YEAR) == currentYear) {
                currentMonthExpense += tx.amount
                if (isAnomaly) {
                    anomalousCategoriesCurrentMonth.add(tx.category!!)
                }
            }
        }

        // 4. Build Forecast Text
        var forecastText = ""
        if (currentDay <= 3) {
            forecastText = "Gathering data for this month's forecast..."
        } else {
            val dailyBurn = currentMonthExpense / currentDay
            val projected = dailyBurn * daysInMonth
            forecastText = "Expected total this month: ₹${projected.toInt()}."
            
            if (anomalousCategoriesCurrentMonth.isNotEmpty()) {
                forecastText += " We noticed unusual spending in [${anomalousCategoriesCurrentMonth.joinToString(", ")}]. Check your history."
            }
        }

        return InsightsResult(forecastText, anomalousTimestamps)
    }
}