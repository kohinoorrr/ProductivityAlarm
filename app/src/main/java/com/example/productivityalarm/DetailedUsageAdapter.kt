package com.example.productivityalarm

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class DetailedUsageAdapter(private val appData: List<DistractingAppData>) : RecyclerView.Adapter<DetailedUsageAdapter.ViewHolder>() {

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
        val minutes = (data.usageMillis / 1000) / 60
        holder.usageTime.text = "$minutes min"
    }

    override fun getItemCount() = appData.size
}