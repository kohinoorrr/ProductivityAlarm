package com.example.productivityalarm

import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.Button
import android.widget.NumberPicker
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import com.github.mikephil.charting.highlight.Highlight
import com.github.mikephil.charting.listener.OnChartValueSelectedListener
import com.github.mikephil.charting.utils.ColorTemplate
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.slider.Slider
import com.google.android.material.switchmaterial.SwitchMaterial
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.concurrent.TimeUnit

class DashboardActivity : AppCompatActivity() {

    private lateinit var db: AppDatabase
    private lateinit var pieChart: PieChart
    private lateinit var distractingAppsRecyclerView: RecyclerView
    private var currentBlockedApps: Set<String> = emptySet() // Hold the current blocked state

    private val distractingAppAdapter = DistractingAppAdapter { appInfo ->
        showLimitSettingDialog(appInfo)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_dashboard)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        db = AppDatabase.getDatabase(this)
        pieChart = findViewById(R.id.pie_chart)
        distractingAppsRecyclerView = findViewById(R.id.distracting_apps_recyclerview)
        distractingAppsRecyclerView.layoutManager = LinearLayoutManager(this)
        distractingAppsRecyclerView.adapter = distractingAppAdapter

        setupPieChart()
        observeData()

        val manageAppsButton: FloatingActionButton = findViewById(R.id.manage_apps_button)
        manageAppsButton.setOnClickListener {
            val intent = Intent(this, AppListActivity::class.java)
            startActivity(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        observeData()
    }

    private fun setupPieChart() {
        pieChart.isDrawHoleEnabled = true
        pieChart.setUsePercentValues(false)
        pieChart.setEntryLabelTextSize(14f)
        pieChart.setEntryLabelTypeface(Typeface.DEFAULT_BOLD)
        pieChart.setEntryLabelColor(Color.WHITE)
        pieChart.description.isEnabled = false
        pieChart.legend.isEnabled = false

        pieChart.setOnChartValueSelectedListener(object : OnChartValueSelectedListener {
            override fun onValueSelected(e: Entry?, h: Highlight?) {
                if (e == null || e !is PieEntry) return
                val eventCount = e.y
                val usageMillis = (eventCount * 2000L).toLong()
                pieChart.centerText = "${e.label}\n${formatDuration(usageMillis)}"
            }

            override fun onNothingSelected() {
                updateTotalTimeInCenter()
            }
        })
    }

    private fun observeData() {
        val startOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val classificationsFlow = db.appClassificationDao().getAllClassifications()
        val usageFlow = db.usageEventDao().getAllUsageCounts(startOfDay)
        val blockedAppsFlow = BlockStateRepository.blockedAppsFlow // Get the new flow

        lifecycleScope.launch {
            // Combine all three data sources
            classificationsFlow.combine(usageFlow) { classifications, usageCounts ->
                Pair(classifications, usageCounts)
            }.combine(blockedAppsFlow) { (classifications, usageCounts), blockedApps ->
                Triple(classifications, usageCounts, blockedApps)
            }.collectLatest { (classifications, usageCounts, blockedApps) ->

                currentBlockedApps = blockedApps // Update the local state

                updatePieChart(usageCounts)

                val distractingAppPackages = classifications.filter { it.isDistracting }.map { it.packageName }
                val distractingUsageCounts = usageCounts.filter { distractingAppPackages.contains(it.packageName) }
                updateDistractingAppListUI(distractingUsageCounts)
            }
        }
    }

    private fun updateTotalTimeInCenter() {
        lifecycleScope.launch {
            val startOfDay = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
            }.timeInMillis

            db.usageEventDao().getAllUsageCounts(startOfDay).collectLatest { usageCounts ->
                val totalUsageMs = usageCounts.sumOf { it.eventCount } * 2000L
                pieChart.centerText = "Total:\n${formatDuration(totalUsageMs)}"
            }
        }
    }

    private fun updatePieChart(usageCounts: List<PackageUsageCount>) {
        if (usageCounts.isEmpty()) {
            pieChart.clear(); pieChart.centerText = "No Usage Data Yet"; pieChart.invalidate(); return
        }

        val sortedUsage = usageCounts.sortedByDescending { it.eventCount }
        val top6 = sortedUsage.take(6)
        val othersCount = sortedUsage.drop(6).sumOf { it.eventCount }
        val totalUsageMs = usageCounts.sumOf { it.eventCount } * 2000L

        val entries = ArrayList<PieEntry>()
        for (usage in top6) {
            entries.add(PieEntry(usage.eventCount.toFloat(), getAppName(usage.packageName)))
        }
        if (othersCount > 0) {
            entries.add(PieEntry(othersCount.toFloat(), "Others"))
        }

        val dataSet = PieDataSet(entries, "")
        dataSet.colors = ColorTemplate.MATERIAL_COLORS.toList()
        dataSet.sliceSpace = 3f

        val data = PieData(dataSet).apply { setDrawValues(false) }

        pieChart.data = data
        pieChart.centerText = "Total:\n${formatDuration(totalUsageMs)}"
        pieChart.invalidate()
    }

    private fun updateDistractingAppListUI(distractingUsage: List<PackageUsageCount>) {
        val appDataList = mutableListOf<DistractingAppData>()
        lifecycleScope.launch {
            for (usage in distractingUsage) {
                val appInfo = withContext(Dispatchers.IO) { getAppInfo(usage.packageName) }
                if (appInfo != null) {
                    val usageMillis = usage.eventCount * 2000L
                    appDataList.add(DistractingAppData(appInfo, usageMillis))
                }
            }
            // Pass the current blocked app list to the adapter
            distractingAppAdapter.updateData(
                appDataList.sortedByDescending { it.usageMillis },
                currentBlockedApps
            )
        }
    }

    // --- Helper Functions (No changes, but required) ---

    private fun showLimitSettingDialog(appInfo: AppInfo) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_set_limits, null)
        lifecycleScope.launch {
            val currentClassification = withContext(Dispatchers.IO) {
                db.appClassificationDao().getClassificationForApp(appInfo.packageName)
            } ?: AppClassification(appInfo.packageName, false)

            // Find all the views
            val appNameText: TextView = dialogView.findViewById(R.id.dialog_app_name)
            val distractingSwitch: SwitchMaterial = dialogView.findViewById(R.id.dialog_distracting_switch)

            val dailyHoursPicker: NumberPicker = dialogView.findViewById(R.id.picker_daily_limit_hours)
            val dailyMinutesPicker: NumberPicker = dialogView.findViewById(R.id.picker_daily_limit_minutes)

            val layer2HoursPicker: NumberPicker = dialogView.findViewById(R.id.picker_layer2_block_hours)
            val layer2MinutesPicker: NumberPicker = dialogView.findViewById(R.id.picker_layer2_block_minutes)

            val layer3ThresholdSlider: Slider = dialogView.findViewById(R.id.slider_layer3_threshold)
            val layer3ThresholdValueText: TextView = dialogView.findViewById(R.id.tv_layer3_threshold_value)

            val layer3HoursPicker: NumberPicker = dialogView.findViewById(R.id.picker_layer3_block_hours)
            val layer3MinutesPicker: NumberPicker = dialogView.findViewById(R.id.picker_layer3_block_minutes)

            val btnCancel: Button = dialogView.findViewById(R.id.btn_cancel)
            val btnSave: Button = dialogView.findViewById(R.id.btn_save)

            appNameText.text = appInfo.name
            distractingSwitch.isChecked = currentClassification.isDistracting

            // --- Configure Pickers ---
            setupTimePicker(dailyHoursPicker, dailyMinutesPicker, currentClassification.dailyLimitMillis)
            setupTimePicker(layer2HoursPicker, layer2MinutesPicker, currentClassification.layer2BlockMillis, 0, 59, 1, 59) // Layer 2 (min 1 min)
            setupTimePicker(layer3HoursPicker, layer3MinutesPicker, currentClassification.layer3BlockMillis, 0, 59, 5, 59) // Layer 3 (min 5 min)

            // --- Configure Slider ---
            layer3ThresholdSlider.value = currentClassification.layer3ThresholdMultiplier
            layer3ThresholdValueText.text = String.format("%.1fx Daily Limit", currentClassification.layer3ThresholdMultiplier)
            layer3ThresholdSlider.addOnChangeListener { _, value, _ ->
                layer3ThresholdValueText.text = String.format("%.1fx Daily Limit", value)
            }

            val dialog = AlertDialog.Builder(this@DashboardActivity)
                .setView(dialogView)
                .create()

            btnCancel.setOnClickListener { dialog.dismiss() }
            btnSave.setOnClickListener {
                // Read values from pickers
                val dailyLimitMillis = TimeUnit.HOURS.toMillis(dailyHoursPicker.value.toLong()) +
                        TimeUnit.MINUTES.toMillis(dailyMinutesPicker.value.toLong())

                val layer2BlockMillis = TimeUnit.HOURS.toMillis(layer2HoursPicker.value.toLong()) +
                        TimeUnit.MINUTES.toMillis(layer2MinutesPicker.value.toLong())

                val layer3BlockMillis = TimeUnit.HOURS.toMillis(layer3HoursPicker.value.toLong()) +
                        TimeUnit.MINUTES.toMillis(layer3MinutesPicker.value.toLong())

                val newClassification = currentClassification.copy(
                    isDistracting = distractingSwitch.isChecked,
                    dailyLimitMillis = dailyLimitMillis,
                    layer2BlockMillis = layer2BlockMillis.coerceAtLeast(60000L), // Ensure min 1 min
                    layer3ThresholdMultiplier = layer3ThresholdSlider.value,
                    layer3BlockMillis = layer3BlockMillis.coerceAtLeast(300000L) // Ensure min 5 min
                )
                saveClassification(newClassification)
                dialog.dismiss()
            }
            dialog.show()
        }
    }

    private fun setupTimePicker(
        hoursPicker: NumberPicker,
        minutesPicker: NumberPicker,
        millis: Long,
        minMinutes: Int = 0,
        maxMinutes: Int = 59,
        defaultMinutes: Int = 0,
        maxHours: Int = 23
    ) {
        hoursPicker.minValue = 0
        hoursPicker.maxValue = maxHours
        minutesPicker.minValue = minMinutes
        minutesPicker.maxValue = maxMinutes

        val totalMinutes = (millis / 60000).coerceAtLeast(defaultMinutes.toLong())
        val hours = (totalMinutes / 60).toInt()
        val minutes = (totalMinutes % 60).toInt()

        hoursPicker.value = hours
        minutesPicker.value = minutes
    }

    private fun saveClassification(classification: AppClassification) {
        lifecycleScope.launch(Dispatchers.IO) {
            db.appClassificationDao().upsert(classification)
        }
    }

    private fun formatDuration(millis: Long): String {
        val hours = TimeUnit.MILLISECONDS.toHours(millis)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(millis) % 60
        return if (hours > 0) String.format("%dh %dm", hours, minutes) else String.format("%d min", minutes)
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

    private fun getAppName(packageName: String): String {
        return try {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            packageName
        }
    }

    private fun getAppInfo(packageName: String): AppInfo? {
        return try {
            val pm = packageManager
            val appInfo = pm.getApplicationInfo(packageName, 0)
            AppInfo(
                name = pm.getApplicationLabel(appInfo).toString(),
                packageName = packageName,
                icon = pm.getApplicationIcon(packageName)
            )
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
    }
    // --- Helper Functions END ---
}