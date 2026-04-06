package com.potwise.app

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.firestore.FirebaseFirestore
import android.content.Intent
import com.google.firebase.auth.FirebaseAuth

//add_transactions
import com.potwise.app.ui.add_transaction.AddTransactionActivity
import com.potwise.app.ui.auth.LoginActivity

//transactions
import com.potwise.app.ui.transactions.TransactionsActivity

//dashboard
import com.potwise.app.ui.dashboard.DashboardActivity



class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)


        //test_firebase
//        val db = FirebaseFirestore.getInstance()
//
//        val testData = hashMapOf(
//            "status" to "PotWise Connected"
//        )
//
//        db.collection("test")
//            .add(testData)


        //add_transactions
        //startActivity(Intent(this, AddTransactionActivity::class.java))

        //transactions
        //startActivity(Intent(this, TransactionsActivity::class.java))

        //Dashboard
        //startActivity(Intent(this, DashboardActivity::class.java))

        //login
        val user = FirebaseAuth.getInstance().currentUser

        if (user != null) {
            startActivity(Intent(this, DashboardActivity::class.java))
        } else {
            startActivity(Intent(this, LoginActivity::class.java))
        }
        finish()
    }
}