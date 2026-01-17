package com.example.productivityalarm

import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.widget.Button
import android.widget.NumberPicker
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.slider.Slider
import com.google.android.material.switchmaterial.SwitchMaterial
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class AppListActivity : AppCompatActivity() {

    private lateinit var db: AppDatabase
    private var installedApps: List<AppInfo> = emptyList()
    private var classifications: Map<String, AppClassification> = emptyMap()
    private var currentBlockedApps: Set<String> = emptySet() // Hold the current blocked state
    private lateinit var searchView: SearchView

    private val appListAdapter = AppListAdapter { appInfo ->
        showLimitSettingDialog(appInfo)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_app_list)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        db = AppDatabase.getDatabase(this)
        val recyclerView: RecyclerView = findViewById(R.id.apps_recyclerview)
        searchView = findViewById(R.id.app_search_view)

        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = appListAdapter

        lifecycleScope.launch(Dispatchers.IO) {
            installedApps = getInstalledApps()
            withContext(Dispatchers.Main) {
                setupSearch(searchView)
                observeData()
            }
        }
    }

    private fun observeData() {
        val classificationsFlow = db.appClassificationDao().getAllClassifications()
        val blockedAppsFlow = BlockStateRepository.blockedAppsFlow

        lifecycleScope.launch {
            classificationsFlow.combine(blockedAppsFlow) { classList, blockedList ->
                Pair(classList, blockedList)
            }.collectLatest { (classificationList, blockedList) ->
                classifications = classificationList.associateBy { it.packageName }
                currentBlockedApps = blockedList
                filterApps(searchView.query.toString())
            }
        }
    }

    private fun setupSearch(searchView: SearchView) {
        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean = false
            override fun onQueryTextChange(newText: String?): Boolean {
                filterApps(newText.orEmpty())
                return true
            }
        })
    }

    private fun filterApps(query: String) {
        val filteredList = if (query.isEmpty()) {
            installedApps
        } else {
            installedApps.filter { it.name.contains(query, ignoreCase = true) }
        }
        // This is the line that fixes the error
        appListAdapter.updateList(filteredList, classifications, currentBlockedApps)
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

            val dialog = AlertDialog.Builder(this@AppListActivity)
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

    private fun getInstalledApps(): List<AppInfo> {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            PackageManager.MATCH_ALL
        } else {
            PackageManager.MATCH_DEFAULT_ONLY
        }
        val resolveInfos = pm.queryIntentActivities(intent, flags)
        val apps = mutableListOf<AppInfo>()
        for (resolveInfo in resolveInfos) {
            try {
                val appName = resolveInfo.loadLabel(pm).toString()
                val packageName = resolveInfo.activityInfo.packageName
                val icon = resolveInfo.loadIcon(pm)
                apps.add(AppInfo(appName, packageName, icon))
            } catch (e: Exception) {
                Log.e("AppListActivity", "Error loading info for package: ${resolveInfo.activityInfo.packageName}", e)
            }
        }
        return apps.sortedBy { it.name.lowercase() }
    }
}