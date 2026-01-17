package com.example.productivityalarm

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.RecyclerView

class DistractingAppAdapter(
    private val onItemClick: (appInfo: AppInfo) -> Unit
) : RecyclerView.Adapter<DistractingAppAdapter.ViewHolder>() {

    private var appData: List<DistractingAppData> = emptyList()
    private var blockedApps: Set<String> = emptySet() // Hold the set of blocked apps

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val appIcon: ImageView = view.findViewById(R.id.app_icon)
        val appName: TextView = view.findViewById(R.id.app_name)
        val usageTime: TextView = view.findViewById(R.id.app_usage_time)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_distracting_app, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val data = appData[position]
        holder.appIcon.setImageDrawable(data.appInfo.icon)
        holder.appName.text = data.appInfo.name

        // Check if this app is currently blocked
        if (blockedApps.contains(data.appInfo.packageName)) {
            holder.usageTime.text = "BLOCKED"
            holder.usageTime.setTextColor(Color.RED)
            holder.itemView.alpha = 0.5f // Dim the view
        } else {
            // Not blocked, show normal time
            val minutes = (data.usageMillis / 1000) / 60
            holder.usageTime.text = "$minutes min"
            holder.usageTime.setTextColor(holder.itemView.context.getColor(android.R.color.tab_indicator_text)) // Default color
            holder.itemView.alpha = 1.0f
        }

        holder.itemView.setOnClickListener {
            // Prevent clicks if blocked
            if (blockedApps.contains(data.appInfo.packageName)) {
                Toast.makeText(holder.itemView.context, "App is currently blocked. Settings cannot be changed.", Toast.LENGTH_SHORT).show()
            } else {
                onItemClick(data.appInfo)
            }
        }
    }

    override fun getItemCount() = appData.size

    // Update data function now accepts the blocked app set
    fun updateData(newAppData: List<DistractingAppData>, newBlockedApps: Set<String>) {
        this.appData = newAppData
        this.blockedApps = newBlockedApps
        notifyDataSetChanged()
    }
}