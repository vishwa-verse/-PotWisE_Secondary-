package com.potwise.app.ui.transactions

data class FilterData(
    val transferOnly: Boolean = false,
    val type: String = "ALL",
    val category: String = "ALL",
    val month: String = "ALL",
    val year: String = "ALL"
)