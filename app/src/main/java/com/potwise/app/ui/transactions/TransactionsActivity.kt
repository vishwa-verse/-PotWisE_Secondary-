package com.potwise.app.ui.transactions

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.potwise.app.R
import com.potwise.app.data.model.Transaction
import com.potwise.app.ui.add_transaction.AddTransactionActivity
import com.potwise.app.ui.dashboard.DashboardActivity
import com.potwise.app.viewmodel.TransactionViewModel
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.navigation.NavigationView
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.FirebaseAuth
import com.potwise.app.ui.auth.LoginActivity

import java.util.*

class TransactionsActivity : AppCompatActivity() {

    private lateinit var viewModel: TransactionViewModel
    private lateinit var recyclerView: RecyclerView
    private lateinit var tvEmpty: TextView
    private lateinit var tvLoading: TextView
    private lateinit var tvActiveFilters: TextView
    private lateinit var adapter: TransactionAdapter
    private lateinit var btnClearTop: Button

    private var currentFilters = FilterData()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_transactions)

        viewModel = androidx.lifecycle.ViewModelProvider(this)[TransactionViewModel::class.java]

        // 🔥 Drawer setup
        val drawerLayout = findViewById<DrawerLayout>(R.id.drawerLayout)
        val navigationView = findViewById<NavigationView>(R.id.navigationView)
        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)

        toolbar.setNavigationOnClickListener {
            drawerLayout.openDrawer(GravityCompat.START)
        }

        navigationView.setCheckedItem(R.id.nav_transactions)

        navigationView.setNavigationItemSelectedListener { item ->

            drawerLayout.closeDrawer(GravityCompat.START)

            when (item.itemId) {

                R.id.nav_dashboard -> {
                    val intent = Intent(this, DashboardActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP
                    startActivity(intent)
                }

                R.id.nav_transactions -> {
                    // already here
                }

                R.id.nav_add -> {
                    startActivity(Intent(this, AddTransactionActivity::class.java))
                }

                R.id.nav_settings -> {
                    Toast.makeText(this, "Coming soon", Toast.LENGTH_SHORT).show()
                }

                R.id.nav_logout -> {

                    MaterialAlertDialogBuilder(this)
                        .setTitle("Logout")
                        .setMessage("Are you sure you want to logout?")
                        .setIcon(com.google.android.material.R.drawable.ic_mtrl_chip_close_circle) // optional icon

                        .setPositiveButton("Yes") { _, _ ->

                            val googleClient = GoogleSignIn.getClient(
                                this,
                                GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                                    .requestEmail()
                                    .build()
                            )

                            FirebaseAuth.getInstance().signOut()
                            googleClient.signOut()

                            val intent = Intent(this, LoginActivity::class.java)
                            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                            startActivity(intent)
                        }

                        .setNegativeButton("Cancel") { dialog, _ ->
                            dialog.dismiss()
                        }

                        .show()
                }
            }
            true
        }

        // 🔥 Views
        recyclerView = findViewById(R.id.recyclerTransactions)
        tvEmpty = findViewById(R.id.tvEmpty)
        tvLoading = findViewById(R.id.tvLoading)
        tvActiveFilters = findViewById(R.id.tvActiveFilters)
        val btnFilter = findViewById<Button>(R.id.btnFilter)
        btnClearTop = findViewById(R.id.btnClearTop)
        val fabAdd = findViewById<View>(R.id.fabAdd)

        recyclerView.layoutManager = LinearLayoutManager(this)

        // 🔥 Adapter init
        adapter = TransactionAdapter(emptyList())
        recyclerView.adapter = adapter

        // 🔥 Wire anomaly action buttons
        adapter.setAnomalyListener(object : TransactionAdapter.AnomalyActionListener {
            override fun onAccept(tx: Transaction) {
                MaterialAlertDialogBuilder(this@TransactionsActivity)
                    .setTitle("Acknowledge Transaction")
                    .setMessage("Are you sure this transaction is legit and was logged under your own supervision and consciousness?")
                    .setPositiveButton("Accept") { _, _ ->
                        viewModel.acknowledgeTransaction(tx) {
                            runOnUiThread { applyFilters(currentFilters) }
                        }
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }

            override fun onDelete(tx: Transaction) {
                MaterialAlertDialogBuilder(this@TransactionsActivity)
                    .setTitle("Delete Transaction")
                    .setMessage("Are you sure you want to permanently remove this transaction?")
                    .setPositiveButton("Delete") { _, _ ->
                        viewModel.deleteTransaction(tx) {
                            runOnUiThread {
                                Toast.makeText(this@TransactionsActivity, "Transaction deleted successfully", Toast.LENGTH_SHORT).show()
                                applyFilters(currentFilters)
                            }
                        }
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        })


        // 🔥 Receive filters from dashboard
        currentFilters = FilterData(
            transferOnly = intent.getBooleanExtra("transferOnly", false),
            type = intent.getStringExtra("type") ?: "ALL",
            category = intent.getStringExtra("category") ?: "ALL",
            month = intent.getStringExtra("month") ?: "ALL",
            year = intent.getStringExtra("year") ?: "ALL"
        )

        // 🔥 Initial load
        applyFilters(currentFilters)

        // 🔥 Buttons
        btnFilter.setOnClickListener {
            showFilterDialog()
        }

        btnClearTop.setOnClickListener {
            applyFilters(FilterData())
        }




        fabAdd.setOnClickListener {
            startActivity(Intent(this, AddTransactionActivity::class.java))
        }
    }

    // ================================
    // 🔥 FILTER DIALOG
    // ================================
    private fun showFilterDialog() {

        val dialogView = layoutInflater.inflate(R.layout.dialog_filter, null)

        val cbTransfer = dialogView.findViewById<CheckBox>(R.id.cbTransferOnly)
        val spinnerMonth = dialogView.findViewById<Spinner>(R.id.spinnerMonth)
        val spinnerYear = dialogView.findViewById<Spinner>(R.id.spinnerYear)
        val spinnerType = dialogView.findViewById<Spinner>(R.id.spinnerType)
        val spinnerCategory = dialogView.findViewById<Spinner>(R.id.spinnerCategory)
        val tvCategory = dialogView.findViewById<TextView>(R.id.tvCategory)
        val btnApply = dialogView.findViewById<Button>(R.id.btnApplyFilter)
        val btnClear = dialogView.findViewById<Button>(R.id.btnClearFilter)

        // 🔹 Month
        val months = listOf("ALL","JAN","FEB","MAR","APR","MAY","JUN",
            "JUL","AUG","SEP","OCT","NOV","DEC")
        spinnerMonth.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, months)

        // 🔹 Year (latest first)
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        val years = mutableListOf("ALL")
        for (y in currentYear downTo 1960) {
            years.add(y.toString())
        }
        spinnerYear.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, years)

        // 🔹 Type
        val types = listOf("ALL","INCOME","EXPENSE","MOVE_TO_POT","MOVE_FROM_POT")
        spinnerType.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, types)

        // 🔹 Category
        val categories = listOf("ALL","FOOD","SHOPPING","OTHERS")
        spinnerCategory.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, categories)

        val dialog = AlertDialog.Builder(this).setView(dialogView).create()
        dialog.show()

        // 🔥 Category visibility logic
        fun updateCategoryVisibility() {
            val isTransfer = cbTransfer.isChecked
            val type = spinnerType.selectedItem?.toString() ?: "ALL"

            val show = !isTransfer && type == "EXPENSE"

            tvCategory.visibility = if (show) View.VISIBLE else View.GONE
            spinnerCategory.visibility = if (show) View.VISIBLE else View.GONE
        }

        updateCategoryVisibility()

        cbTransfer.setOnCheckedChangeListener { _, _ -> updateCategoryVisibility() }

        spinnerType.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>, v: View?, pos: Int, id: Long) {
                updateCategoryVisibility()
            }
            override fun onNothingSelected(p: AdapterView<*>) {}
        }

        // 🔥 Apply filters
        btnApply.setOnClickListener {

            val filters = FilterData(
                transferOnly = cbTransfer.isChecked,
                month = spinnerMonth.selectedItem.toString(),
                year = spinnerYear.selectedItem.toString(),
                type = spinnerType.selectedItem.toString(),
                category = spinnerCategory.selectedItem.toString()
            )

            applyFilters(filters)
            dialog.dismiss()
        }

        // 🔥 Clear filters
        btnClear.setOnClickListener {
            applyFilters(FilterData())
            dialog.dismiss()
        }
    }

    // ================================
    // 🔥 APPLY FILTERS
    // ================================
    private fun applyFilters(filters: FilterData) {

        currentFilters = filters

        tvLoading.visibility = View.VISIBLE
        recyclerView.visibility = View.GONE
        tvEmpty.visibility = View.GONE

        tvActiveFilters.text = getFilterText(filters)

        viewModel.getTransactions { allTx ->
            val insights = viewModel.analyzeTransactions(allTx)

            viewModel.getFilteredTransactions(filters) { filtered ->

                tvLoading.visibility = View.GONE

                if (filtered.isEmpty()) {
                    tvEmpty.visibility = View.VISIBLE
                    recyclerView.visibility = View.GONE
                } else {
                    tvEmpty.visibility = View.GONE
                    recyclerView.visibility = View.VISIBLE
                }

                adapter.updateList(filtered, insights.anomalousTimestamps)
            }
        }

        // 🔥 Show/hide clear button
        btnClearTop.visibility =
            if (filters == FilterData()) View.GONE else View.VISIBLE
    }

    // ================================
    // 🔥 FILTER TEXT BUILDER
    // ================================
    private fun getFilterText(f: FilterData): String {

        val parts = mutableListOf<String>()

        if (f.transferOnly) parts.add("TRANSFER")
        if (f.type != "ALL") parts.add(f.type)
        if (f.category != "ALL") parts.add(f.category)
        if (f.month != "ALL") parts.add(f.month)
        if (f.year != "ALL") parts.add(f.year)

        return if (parts.isEmpty()) {
            "All Transactions"
        } else {
            parts.joinToString(" • ")
        }
    }


    private fun loadTransactions() {

        tvLoading.visibility = View.VISIBLE

        viewModel.getTransactions { list ->

            tvLoading.visibility = View.GONE

            if (list.isEmpty()) {
                tvEmpty.visibility = View.VISIBLE
            } else {
                tvEmpty.visibility = View.GONE
            }

            recyclerView.adapter = TransactionAdapter(list)
        }
    }

    override fun onResume() {
        super.onResume()
        applyFilters(currentFilters)

    }
}