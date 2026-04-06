package com.potwise.app.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.potwise.app.data.model.Transaction
import com.google.firebase.firestore.Query
import java.util.Calendar
import com.potwise.app.ui.transactions.FilterData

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
}