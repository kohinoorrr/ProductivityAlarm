package com.example.productivityalarm

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.RecyclerView
import java.util.concurrent.TimeUnit

class AppListAdapter(
    private val onEditClick: (appInfo: AppInfo) -> Unit
) : RecyclerView.Adapter<AppListAdapter.ViewHolder>() {

    private var apps: List<AppInfo> = emptyList()
    private var classifications: Map<String, AppClassification> = emptyMap()
    private var blockedApps: Set<String> = emptySet() // Hold the set of blocked apps

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val appIcon: ImageView = view.findViewById(R.id.app_icon_imageview)
        val appName: TextView = view.findViewById(R.id.app_name_textview)
        val statusText: TextView = view.findViewById(R.id.distracting_status_textview)
        val editButton: ImageButton = view.findViewById(R.id.edit_limits_button)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val app = apps[position]
        val classification = classifications[app.packageName]

        holder.appIcon.setImageDrawable(app.icon)
        holder.appName.text = app.name

        // Check if this app is currently blocked
        if (blockedApps.contains(app.packageName)) {
            holder.statusText.text = "BLOCKED"
            holder.statusText.setTextColor(Color.RED)
            holder.editButton.isEnabled = false
            holder.itemView.alpha = 0.5f
        }
        // Not blocked, show normal status
        else if (classification?.isDistracting == true) {
            val limitMinutes = classification.dailyLimitMillis / 60000
            holder.statusText.text = "Distracting (Limit: ${formatMinutes(limitMinutes)})"
            holder.statusText.setTextColor(holder.itemView.context.getColor(R.color.purple_500))
            holder.editButton.isEnabled = true
            holder.itemView.alpha = 1.0f
        } else {
            holder.statusText.text = "Not Distracting"
            holder.statusText.setTextColor(holder.itemView.context.getColor(android.R.color.darker_gray))
            holder.editButton.isEnabled = true
            holder.itemView.alpha = 1.0f
        }

        holder.editButton.setOnClickListener {
            if (blockedApps.contains(app.packageName)) {
                Toast.makeText(holder.itemView.context, "App is currently blocked. Settings cannot be changed.", Toast.LENGTH_SHORT).show()
            } else {
                onEditClick(app)
            }
        }
    }

    override fun getItemCount() = apps.size

    fun updateList(newApps: List<AppInfo>, newClassifications: Map<String, AppClassification>, newBlockedApps: Set<String>) {
        this.apps = newApps
        this.classifications = newClassifications
        this.blockedApps = newBlockedApps
        notifyDataSetChanged()
    }

    private fun formatMinutes(totalMinutes: Long): String {
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            else -> "${minutes}m"
        }
    }
}