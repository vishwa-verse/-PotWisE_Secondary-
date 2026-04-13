package com.potwise.app.ui.dashboard

import android.content.Intent
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.potwise.app.R
import com.potwise.app.data.model.Transaction
import com.potwise.app.ui.transactions.TransactionAdapter
import com.potwise.app.ui.transactions.TransactionsActivity
import com.potwise.app.viewmodel.TransactionViewModel

import androidx.drawerlayout.widget.DrawerLayout
import androidx.core.view.GravityCompat
import com.google.android.material.navigation.NavigationView
import com.google.android.material.appbar.MaterialToolbar
import android.widget.Toast
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.potwise.app.ui.add_transaction.AddTransactionActivity

import com.google.firebase.auth.FirebaseAuth
import com.potwise.app.ui.auth.LoginActivity

import android.graphics.Color
import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.util.Log

class DashboardActivity : AppCompatActivity() {

    private lateinit var viewModel: TransactionViewModel

    private lateinit var tvBalance: TextView
    private lateinit var tvIncome: TextView
    private lateinit var tvExpense: TextView
    private lateinit var tvPot: TextView

    private lateinit var btnFood: Button
    private lateinit var btnShopping: Button
    private lateinit var btnOthers: Button

    private lateinit var recentRecyclerView: RecyclerView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dashboard)

        viewModel = androidx.lifecycle.ViewModelProvider(this)[TransactionViewModel::class.java]

        // 🔹 UI INIT
        tvBalance = findViewById(R.id.tvBalance)
        tvIncome = findViewById(R.id.tvIncome)
        tvExpense = findViewById(R.id.tvExpense)
        tvPot = findViewById(R.id.tvPot)

        btnFood = findViewById(R.id.btnFood)
        btnShopping = findViewById(R.id.btnShopping)
        btnOthers = findViewById(R.id.btnOthers)

        recentRecyclerView = findViewById(R.id.recyclerRecent)
        recentRecyclerView.layoutManager = LinearLayoutManager(this)

        val tvSeeAll = findViewById<TextView>(R.id.tvSeeAll)

        val cardIncome = findViewById<MaterialCardView>(R.id.cardIncome)
        val cardExpense = findViewById<MaterialCardView>(R.id.cardExpense)

        // 🔹 GREETING
        val tvGreeting = findViewById<TextView>(R.id.tvGreeting)
        val user = FirebaseAuth.getInstance().currentUser
        val name = user?.displayName ?: "User"
        tvGreeting.text = "Hey ${user?.displayName?.split(" ")?.get(0)}! 👋"

        // 🔥 CLICK LISTENERS

        val cal = java.util.Calendar.getInstance()
        val currentYear = cal.get(java.util.Calendar.YEAR).toString()
        val months = listOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC")
        val currentMonth = months[cal.get(java.util.Calendar.MONTH)]

        cardIncome.setOnClickListener {
            val intent = Intent(this, TransactionsActivity::class.java)
            intent.putExtra("type", "INCOME")
            intent.putExtra("month", currentMonth)
            intent.putExtra("year", currentYear)
            startActivity(intent)
        }

        cardExpense.setOnClickListener {
            val intent = Intent(this, TransactionsActivity::class.java)
            intent.putExtra("type", "EXPENSE")
            intent.putExtra("month", currentMonth)
            intent.putExtra("year", currentYear)
            startActivity(intent)
        }

        btnFood.setOnClickListener {
            val intent = Intent(this, TransactionsActivity::class.java)
            intent.putExtra("type", "EXPENSE")
            intent.putExtra("category", "FOOD")
            intent.putExtra("month", currentMonth)
            intent.putExtra("year", currentYear)
            startActivity(intent)
        }

        btnShopping.setOnClickListener {
            val intent = Intent(this, TransactionsActivity::class.java)
            intent.putExtra("type", "EXPENSE")
            intent.putExtra("category", "SHOPPING")
            intent.putExtra("month", currentMonth)
            intent.putExtra("year", currentYear)
            startActivity(intent)
        }

        btnOthers.setOnClickListener {
            val intent = Intent(this, TransactionsActivity::class.java)
            intent.putExtra("type", "EXPENSE")
            intent.putExtra("category", "OTHERS")
            intent.putExtra("month", currentMonth)
            intent.putExtra("year", currentYear)
            startActivity(intent)
        }

        tvSeeAll.setOnClickListener {
            startActivity(Intent(this, TransactionsActivity::class.java))
        }

        // 🔥 DRAWER SETUP
        val drawerLayout = findViewById<DrawerLayout>(R.id.drawerLayout)
        val navigationView = findViewById<NavigationView>(R.id.navigationView)
        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)

        toolbar.setNavigationOnClickListener {
            drawerLayout.openDrawer(GravityCompat.START)
        }

        navigationView.setCheckedItem(R.id.nav_dashboard)

        navigationView.setNavigationItemSelectedListener { item ->

            drawerLayout.closeDrawer(GravityCompat.START)

            when (item.itemId) {

                R.id.nav_dashboard -> {}

                R.id.nav_transactions -> {
                    startActivity(Intent(this, TransactionsActivity::class.java))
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
                        .setIcon(com.google.android.material.R.drawable.ic_mtrl_chip_close_circle)
                        .setPositiveButton("Yes") { _, _ -> performLogout() }
                        .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
                        .show()
                }

                R.id.nav_factory_reset -> {
                    // 🚨 Build the DANGER ZONE alert
                    val title = SpannableString("FACTORY RESET").apply {
                        setSpan(ForegroundColorSpan(Color.RED), 0, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                        setSpan(StyleSpan(Typeface.BOLD), 0, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }

                    MaterialAlertDialogBuilder(this)
                        .setTitle(title)
                        .setMessage("WARNING: This will permanently ERASE all your transactions, AI learning progress, and account data. You will be logged out and must sign in again as a fresh user.\n\nAre you absolutely sure?")
                        .setIcon(android.R.drawable.stat_sys_warning)
                        .setPositiveButton("YES, WIPE EVERYTHING") { _, _ ->
                            val progressDialog = MaterialAlertDialogBuilder(this)
                                .setMessage("Wiping data... please wait.")
                                .setCancelable(false)
                                .show()

                            viewModel.performFactoryReset(
                                onSuccess = {
                                    progressDialog.dismiss()
                                    performLogout()
                                },
                                onFailure = { e ->
                                    progressDialog.dismiss()
                                    Toast.makeText(this, "Reset failed: ${e.message}", Toast.LENGTH_LONG).show()
                                }
                            )
                        }
                        .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
                        .show()
                }
            }

            true
        }
    }

    private fun performLogout() {
        val googleClient = GoogleSignIn.getClient(
            this,
            GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN).requestEmail().build()
        )
        FirebaseAuth.getInstance().signOut()
        googleClient.signOut()

        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    // 🔥 MAIN DATA FUNCTION
    private fun loadDashboardData() {

        viewModel.getTransactions { list ->

            var totalIncome = 0.0
            var allTimeExpense = 0.0
            var toPot = 0.0
            var fromPot = 0.0

            var monthIncome = 0.0
            var monthExpense = 0.0
            var food = 0.0
            var shopping = 0.0
            var others = 0.0

            val currentCalendar = java.util.Calendar.getInstance()
            val currentMonth = currentCalendar.get(java.util.Calendar.MONTH)
            val currentYear = currentCalendar.get(java.util.Calendar.YEAR)

            list.forEach {
                val cal = java.util.Calendar.getInstance()
                cal.timeInMillis = it.timestamp
                val isCurrentMonth = (cal.get(java.util.Calendar.MONTH) == currentMonth) &&
                                     (cal.get(java.util.Calendar.YEAR) == currentYear)

                when (it.type) {
                    "INCOME" -> {
                        totalIncome += it.amount
                        if (isCurrentMonth) monthIncome += it.amount
                    }
                    "EXPENSE" -> {
                        allTimeExpense += it.amount
                        if (isCurrentMonth) monthExpense += it.amount

                        if (!it.transfer && isCurrentMonth) {
                            when (it.category) {
                                "FOOD" -> food += it.amount
                                "SHOPPING" -> shopping += it.amount
                                else -> others += it.amount
                            }
                        }
                    }
                    "MOVE_TO_POT" -> toPot += it.amount
                    "MOVE_FROM_POT" -> fromPot += it.amount
                }
            }

            val pot = toPot - fromPot
            val balance = totalIncome - allTimeExpense - toPot + fromPot

            tvBalance.text = "₹ ${balance.toInt()}"
            tvIncome.text = "₹ ${monthIncome.toInt()}"
            tvExpense.text = "₹ ${monthExpense.toInt()}"
            tvPot.text = "₹ ${pot.toInt()}"

            val totalExpense = food + shopping + others

            fun percent(value: Double): Int {
                return if (totalExpense == 0.0) 0
                else ((value / totalExpense) * 100).toInt()
            }

            btnFood.text = "🍜FOOD - ₹${food.toInt()} (${percent(food)}%)"
            btnShopping.text = "🛒SHOPPING - ₹${shopping.toInt()} (${percent(shopping)}%)"
            btnOthers.text = "🗒️OTHERS - ₹${others.toInt()} (${percent(others)}%)"

            // 🔥 AI INSIGHTS
            val cardAiInsights = findViewById<com.google.android.material.card.MaterialCardView>(R.id.cardAiInsights)
            val tvAiInsights = findViewById<TextView>(R.id.tvAiInsights)
            
            val insightsResult = viewModel.analyzeTransactions(list)
            
            if (insightsResult.forecastText.isNotEmpty()) {
                cardAiInsights.visibility = android.view.View.VISIBLE
                tvAiInsights.text = insightsResult.forecastText
            } else {
                cardAiInsights.visibility = android.view.View.GONE
            }

            // 🔥 RECENT TRANSACTIONS with Anomaly Management
            val recent = list.sortedByDescending { it.timestamp }.take(5)
            val recentAdapter = TransactionAdapter(recent, insightsResult.anomalousTimestamps)
            recentAdapter.setAnomalyListener(object : TransactionAdapter.AnomalyActionListener {
                override fun onAccept(tx: Transaction) {
                    MaterialAlertDialogBuilder(this@DashboardActivity)
                        .setTitle("Acknowledge Transaction")
                        .setMessage("Are you sure this transaction is legit and was logged under your own supervision and consciousness?")
                        .setPositiveButton("Accept") { _, _ ->
                            viewModel.acknowledgeTransaction(tx) {
                                runOnUiThread { loadDashboardData() }
                            }
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                }

                override fun onDelete(tx: Transaction) {
                    MaterialAlertDialogBuilder(this@DashboardActivity)
                        .setTitle("Delete Transaction")
                        .setMessage("Are you sure you want to permanently remove this transaction?")
                        .setPositiveButton("Delete") { _, _ ->
                            viewModel.deleteTransaction(tx) {
                                runOnUiThread {
                                    Toast.makeText(this@DashboardActivity, "Transaction deleted successfully", Toast.LENGTH_SHORT).show()
                                    loadDashboardData()
                                }
                            }
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                }
            })
            recentRecyclerView.adapter = recentAdapter

            // 🔥 WARNINGS
            if (balance <= 0 && pot > 0) {
                Toast.makeText(this, "Use money from Savings Pot", Toast.LENGTH_LONG).show()
            } else if (balance <= 0 && pot <= 0) {
                Toast.makeText(this, "Add income immediately!", Toast.LENGTH_LONG).show()
            }
        }
    }

    // 🔄 AUTO REFRESH
    override fun onResume() {
        super.onResume()
        loadDashboardData()
    }
}