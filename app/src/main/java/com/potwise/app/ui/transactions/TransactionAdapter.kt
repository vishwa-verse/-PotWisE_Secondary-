package com.potwise.app.ui.transactions

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.potwise.app.R
import com.potwise.app.data.model.Transaction
import java.text.SimpleDateFormat
import java.util.*

class TransactionAdapter(
    private var list: List<Transaction>,
    private var anomalousTimestamps: Set<Long> = emptySet()
) : RecyclerView.Adapter<TransactionAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvAmount: TextView = view.findViewById(R.id.tvAmount)
        val tvType: TextView = view.findViewById(R.id.tvType)
        val tvCategory: TextView = view.findViewById(R.id.tvCategory)
        val tvDate: TextView = view.findViewById(R.id.tvDate)
        val tvNote: TextView = view.findViewById(R.id.tvNote)
        val tvTransfer: TextView = view.findViewById(R.id.tvTransfer)
        val ivAnomalyWarning: android.widget.ImageView = view.findViewById(R.id.ivAnomalyWarning)
        val container: View = view
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_transaction, parent, false)
        return ViewHolder(view)
    }

    override fun getItemCount() = list.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {

        val t = list[position]

        holder.tvAmount.text = "₹ ${t.amount}"
        holder.tvType.text = t.type

        if (t.type == "EXPENSE" && !t.transfer) {
            holder.tvCategory.visibility = View.VISIBLE
            holder.tvCategory.text = t.category ?: "OTHERS"
        } else {
            holder.tvCategory.visibility = View.GONE
        }

        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        holder.tvDate.text = sdf.format(Date(t.timestamp))

        if (t.description.isNotEmpty()) {
            holder.tvNote.visibility = View.VISIBLE
            holder.tvNote.text = t.description
        } else {
            holder.tvNote.visibility = View.GONE
        }

        holder.tvTransfer.visibility = if (t.transfer) View.VISIBLE else View.GONE
        
        // 🔥 ANOMALY CHECK
        if (anomalousTimestamps.contains(t.timestamp)) {
            holder.ivAnomalyWarning.visibility = View.VISIBLE
            holder.tvAmount.setTextColor(Color.RED)
        } else {
            holder.ivAnomalyWarning.visibility = View.GONE
            holder.tvAmount.setTextColor(Color.BLACK)
        }

        when (t.type) {
            "EXPENSE" -> holder.container.setBackgroundColor(Color.parseColor("#33FF0000"))
            "INCOME" -> holder.container.setBackgroundColor(Color.parseColor("#3300FF00"))
            "MOVE_TO_POT" -> holder.container.setBackgroundColor(Color.parseColor("#33FFFF00"))
            "MOVE_FROM_POT" -> holder.container.setBackgroundColor(Color.parseColor("#33CCCCCC"))
        }
    }

    // 🔥 UPDATE LIST (IMPORTANT)
    fun updateList(newList: List<Transaction>, newAnomalies: Set<Long> = emptySet()) {
        list = newList
        anomalousTimestamps = newAnomalies
        notifyDataSetChanged()
    }
}