package com.potwise.app.ui.add_transaction

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import com.potwise.app.R
import com.potwise.app.data.model.Transaction
import com.potwise.app.viewmodel.TransactionViewModel
import java.util.Calendar
import com.google.android.material.appbar.MaterialToolbar

import androidx.drawerlayout.widget.DrawerLayout
import androidx.core.view.GravityCompat
import com.google.android.material.navigation.NavigationView
import android.content.Intent
import android.widget.Toast
import com.potwise.app.ui.dashboard.DashboardActivity
import com.potwise.app.ui.transactions.TransactionAdapter
import com.potwise.app.ui.transactions.TransactionsActivity

class AddTransactionActivity : AppCompatActivity() {

    private lateinit var viewModel: TransactionViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_transaction)

        // 🔥 ViewModel
        viewModel = ViewModelProvider(this)[TransactionViewModel::class.java]

        // UI References
        val cbTransfer = findViewById<CheckBox>(R.id.cbTransfer)
        val spinnerType = findViewById<Spinner>(R.id.spinnerType)
        val tvCategory = findViewById<TextView>(R.id.tvCategory)
        val spinnerCategory = findViewById<Spinner>(R.id.spinnerCategory)
        val etAmount = findViewById<EditText>(R.id.etAmount)
        val etDescription = findViewById<EditText>(R.id.etDescription)
        val btnSave = findViewById<Button>(R.id.btnSave)
        val btnDate = findViewById<Button>(R.id.btnDate)

        // 🔥 Selected timestamp
        var selectedTimestamp = System.currentTimeMillis()

        // 🔹 Category Setup
        val categories = listOf("FOOD", "SHOPPING", "OTHERS")
        val categoryAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, categories)
        categoryAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerCategory.adapter = categoryAdapter

        // 🔹 Update Type Options
        fun updateTypeOptions(transfer: Boolean) {
            val types = if (transfer) {
                listOf("INCOME", "EXPENSE")
            } else {
                listOf("INCOME", "EXPENSE", "MOVE_TO_POT", "MOVE_FROM_POT")
            }

            val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, types)
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            spinnerType.adapter = adapter
        }

        // 🔹 Update Category Visibility
        fun updateCategoryVisibility() {
            val transfer = cbTransfer.isChecked
            val selectedType = spinnerType.selectedItem?.toString()

            val shouldShow = !transfer && selectedType == "EXPENSE"

            if (shouldShow) {
                spinnerCategory.visibility = View.VISIBLE
                tvCategory.visibility = View.VISIBLE
            } else {
                spinnerCategory.visibility = View.GONE
                tvCategory.visibility = View.GONE
            }
        }

        // Initial setup
        updateTypeOptions(false)
        updateCategoryVisibility()

        // 🔥 Transfer Toggle Logic
        cbTransfer.setOnCheckedChangeListener { _, isChecked ->
            updateTypeOptions(isChecked)
            updateCategoryVisibility()
        }

        // 🔥 Type Change Listener
        spinnerType.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, view: View?, position: Int, id: Long) {
                updateCategoryVisibility()
            }

            override fun onNothingSelected(parent: AdapterView<*>) {}
        }

        // 🔥 Date Picker
        btnDate.setOnClickListener {

            val calendar = Calendar.getInstance()

            val year = calendar.get(Calendar.YEAR)
            val month = calendar.get(Calendar.MONTH)
            val day = calendar.get(Calendar.DAY_OF_MONTH)

            val datePicker = DatePickerDialog(
                this,
                { _, selectedYear, selectedMonth, selectedDay ->

                    val cal = Calendar.getInstance()
                    cal.set(selectedYear, selectedMonth, selectedDay)

                    selectedTimestamp = cal.timeInMillis

                    btnDate.text = "$selectedDay/${selectedMonth + 1}/$selectedYear"
                },
                year,
                month,
                day
            )

            datePicker.show()
        }

        // 🔥 Save Logic (MVVM)
        btnSave.setOnClickListener {

            val amountText = etAmount.text.toString()
            val description = etDescription.text.toString()

            // Validation
            if (amountText.isEmpty()) {
                Toast.makeText(this, "Enter amount", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val amount = amountText.toDouble()
            val type = spinnerType.selectedItem.toString()
            val transfer = cbTransfer.isChecked

            val category = if (!transfer && type == "EXPENSE") {
                spinnerCategory.selectedItem.toString()
            } else {
                null
            }

            val transaction = Transaction(
                amount = amount,
                type = type,
                category = category,
                transfer = transfer,   // ✅ FIXED
                description = description,
                timestamp = selectedTimestamp
            )

            viewModel.saveTransaction(
                transaction,
                onSuccess = {
                    Toast.makeText(this, "Saved!", Toast.LENGTH_SHORT).show()

                    // Clear fields
                    etAmount.text.clear()
                    etDescription.text.clear()
                    btnDate.text = "Select Transaction Date"
                    selectedTimestamp = System.currentTimeMillis()

                    finish()
                },
                onFailure = {
                    Toast.makeText(this, "Error saving data", Toast.LENGTH_SHORT).show()
                }
            )
        }

//        val toback = findViewById<MaterialToolbar>(R.id.toback)
//
//        toback.setNavigationOnClickListener {
//            finish() // 🔥 goes back to previous screen
//        }


        val drawerLayout = findViewById<DrawerLayout>(R.id.drawerLayout)
        val navigationView = findViewById<NavigationView>(R.id.navigationView)
        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)

// 🔥 Open drawer
        toolbar.setNavigationOnClickListener {
            drawerLayout.openDrawer(GravityCompat.START)
        }

// 🔥 Highlight current screen
        navigationView.setCheckedItem(R.id.nav_add)

// 🔥 Handle navigation
        navigationView.setNavigationItemSelectedListener { item ->

            drawerLayout.closeDrawer(GravityCompat.START)

            when (item.itemId) {

                R.id.nav_dashboard -> {
                    startActivity(Intent(this, DashboardActivity::class.java))
                }

                R.id.nav_transactions -> {
                    startActivity(Intent(this, TransactionsActivity::class.java))
                }

                R.id.nav_add -> {
                    // already here
                }

                R.id.nav_settings -> {
                    Toast.makeText(this, "Coming soon", Toast.LENGTH_SHORT).show()
                }
            }

            true
        }
    }


}