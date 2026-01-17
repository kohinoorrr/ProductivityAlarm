package com.example.productivityalarm

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class UsageEventAdapter : RecyclerView.Adapter<UsageEventAdapter.ViewHolder>() {

    private var events: List<UsageEvent> = emptyList()

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val packageNameTextView: TextView = view.findViewById(R.id.package_name_textview)
        val timestampTextView: TextView = view.findViewById(R.id.timestamp_textview)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_usage_event, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val event = events[position]
        holder.packageNameTextView.text = event.packageName
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())
        val date = Date(event.timestamp)
        holder.timestampTextView.text = sdf.format(date)
    }

    override fun getItemCount() = events.size

    fun updateData(newEvents: List<UsageEvent>) {
        this.events = newEvents
        notifyDataSetChanged()
    }
}