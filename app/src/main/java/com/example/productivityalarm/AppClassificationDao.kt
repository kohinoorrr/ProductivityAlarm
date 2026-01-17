package com.example.productivityalarm

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface AppClassificationDao {
    @Upsert
    suspend fun upsert(appClassification: AppClassification)

    @Query("SELECT * FROM app_classifications")
    fun getAllClassifications(): Flow<List<AppClassification>>

    @Query("SELECT * FROM app_classifications WHERE isDistracting = 1")
    suspend fun getDistractingApps(): List<AppClassification>

    // Add this new function
    @Query("SELECT * FROM app_classifications WHERE packageName = :packageName LIMIT 1")
    suspend fun getClassificationForApp(packageName: String): AppClassification?

    @Query("UPDATE app_classifications SET layer1NotifiedToday = 0, layer2BlockedToday = 0, layer3BlockedToday = 0")
    suspend fun resetAllNotificationFlags()
}