package com.potwise.app.data.model

data class Transaction(
    val amount: Double = 0.0,
    val type: String = "",
    val category: String? = null,
    val transfer: Boolean = false,   // ✅ renamed from isTransfer
    val description: String = "",
    val timestamp: Long = 0L
)