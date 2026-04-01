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
import com.google.android.material.card.MaterialCardView
import com.potwise.app.ui.add_transaction.AddTransactionActivity




class DashboardActivity : AppCompatActivity() {

    private lateinit var viewModel: TransactionViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dashboard)

        viewModel = TransactionViewModel()

        // 🔹 UI
        val tvPot = findViewById<TextView>(R.id.tvPot)
        val tvBalance = findViewById<TextView>(R.id.tvBalance)
        val tvIncome = findViewById<TextView>(R.id.tvIncome)
        val tvExpense = findViewById<TextView>(R.id.tvExpense)

        val btnFood = findViewById<Button>(R.id.btnFood)
        val btnShopping = findViewById<Button>(R.id.btnShopping)
        val btnOthers = findViewById<Button>(R.id.btnOthers)

        val recyclerRecent = findViewById<RecyclerView>(R.id.recyclerRecent)
        val tvSeeAll = findViewById<TextView>(R.id.tvSeeAll)

        val cardIncome = findViewById<MaterialCardView>(R.id.cardIncome)
        val cardExpense = findViewById<MaterialCardView>(R.id.cardExpense)

        recyclerRecent.layoutManager = LinearLayoutManager(this)

        // 🔥 FETCH DATA
        viewModel.getTransactions { list ->

            calculateAndBind(list,
                tvPot,
                tvBalance,
                tvIncome,
                tvExpense,
                btnFood,
                btnShopping,
                btnOthers,
                recyclerRecent
            )
        }

        // 🔥 CLICK LISTENERS

        // Income click
        cardIncome.setOnClickListener {
            val intent = Intent(this, TransactionsActivity::class.java)
            intent.putExtra("type", "INCOME")
            startActivity(intent)
        }

        // Expense click
        cardExpense.setOnClickListener {
            val intent = Intent(this, TransactionsActivity::class.java)
            intent.putExtra("type", "EXPENSE")
            startActivity(intent)
        }

        // Category clicks
        btnFood.setOnClickListener {
            val intent = Intent(this, TransactionsActivity::class.java)
            intent.putExtra("type", "EXPENSE")
            intent.putExtra("category", "FOOD")
            startActivity(intent)
        }

        btnShopping.setOnClickListener {
            val intent = Intent(this, TransactionsActivity::class.java)
            intent.putExtra("type", "EXPENSE")
            intent.putExtra("category", "SHOPPING")
            startActivity(intent)
        }

        btnOthers.setOnClickListener {
            val intent = Intent(this, TransactionsActivity::class.java)
            intent.putExtra("type", "EXPENSE")
            intent.putExtra("category", "OTHERS")
            startActivity(intent)
        }

        // See all
        tvSeeAll.setOnClickListener {
            startActivity(Intent(this, TransactionsActivity::class.java))
        }


        val drawerLayout = findViewById<DrawerLayout>(R.id.drawerLayout)
        val navigationView = findViewById<NavigationView>(R.id.navigationView)
        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)

// 🔥 Open drawer on click
        toolbar.setNavigationOnClickListener {
            drawerLayout.openDrawer(GravityCompat.START)
        }

// 🔥 Highlight current screen
        navigationView.setCheckedItem(R.id.nav_dashboard)

// 🔥 Handle navigation clicks
        navigationView.setNavigationItemSelectedListener { item ->

            drawerLayout.closeDrawer(GravityCompat.START)

            when (item.itemId) {

                R.id.nav_dashboard -> {
                    // Already here
                }

                R.id.nav_transactions -> {
                    val intent = Intent(this, TransactionsActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP
                    startActivity(intent)
                }

                R.id.nav_add -> {
                    startActivity(Intent(this, AddTransactionActivity::class.java))
                }

                R.id.nav_settings -> {
                    Toast.makeText(this, "Coming soon", Toast.LENGTH_SHORT).show()
                }
            }

            true
        }
    }

    private fun openFiltered(type: String, category: String) {
        val intent = Intent(this, TransactionsActivity::class.java)
        intent.putExtra("filter_type", type)
        intent.putExtra("filter_category", category)
        startActivity(intent)
    }

    // 🔥 CORE LOGIC FUNCTION
    private fun calculateAndBind(
        list: List<Transaction>,
        tvPot: TextView,
        tvBalance: TextView,
        tvIncome: TextView,
        tvExpense: TextView,
        btnFood: Button,
        btnShopping: Button,
        btnOthers: Button,
        recyclerRecent: RecyclerView
    ) {

        var income = 0.0
        var expense = 0.0
        var toPot = 0.0
        var fromPot = 0.0

        var food = 0.0
        var shopping = 0.0
        var others = 0.0

        // 🔁 LOOP
        for (t in list) {

            when (t.type) {
                "INCOME" -> income += t.amount
                "EXPENSE" -> {
                    expense += t.amount

                    // category only if not transfer
                    if (!t.transfer) {
                        when (t.category) {
                            "FOOD" -> food += t.amount
                            "SHOPPING" -> shopping += t.amount
                            else -> others += t.amount
                        }
                    }
                }
                "MOVE_TO_POT" -> toPot += t.amount
                "MOVE_FROM_POT" -> fromPot += t.amount
            }
        }

        // 🧮 CALCULATIONS
        val pot = toPot - fromPot

        val balance = income - expense - toPot + fromPot

        // 📊 PERCENTAGES
        val totalExpense = food + shopping + others

        fun percent(value: Double): Int {
            return if (totalExpense == 0.0) 0
            else ((value / totalExpense) * 100).toInt()
        }

        // 🔹 SET VALUES
        tvPot.text = "₹ ${pot.toInt()}"
        tvBalance.text = "₹ ${balance.toInt()}"
        tvIncome.text = "₹ ${income.toInt()}"
        tvExpense.text = "₹ ${expense.toInt()}"

        btnFood.text = "FOOD - ₹${food.toInt()} (${percent(food)}%)"
        btnShopping.text = "SHOPPING - ₹${shopping.toInt()} (${percent(shopping)}%)"
        btnOthers.text = "OTHERS - ₹${others.toInt()} (${percent(others)}%)"

        // 🔄 RECENT (latest 5)
        val recent = list.sortedByDescending { it.timestamp }.take(5)
        recyclerRecent.adapter = TransactionAdapter(recent)

        // 🚨 WARNINGS
        if (balance <= 0 && pot > 0) {
            Toast.makeText(this, "Use money from Savings Pot", Toast.LENGTH_LONG).show()
        } else if (balance <= 0 && pot <= 0) {
            Toast.makeText(this, "Add income immediately!", Toast.LENGTH_LONG).show()
        }
    }
}