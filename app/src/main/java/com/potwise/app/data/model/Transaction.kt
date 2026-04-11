package com.potwise.app.data.model

data class Transaction(
    val amount: Double = 0.0,
    val type: String = "",
    val category: String? = null,
    val transfer: Boolean = false,   // ✅ renamed from isTransfer
    val description: String = "",
    val timestamp: Long = 0L,
    val acknowledged: Boolean = false, // 🔥 True if user accepted this anomaly
    @get:com.google.firebase.firestore.Exclude
    var documentId: String? = null     // 🔥 Firestore doc ID (excluded from writes)
)