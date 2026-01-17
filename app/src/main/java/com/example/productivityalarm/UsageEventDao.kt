package com.example.productivityalarm

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UsageEventDao {
    @Insert
    suspend fun insert(event: UsageEvent)

    @Query("SELECT * FROM usage_events ORDER BY timestamp DESC")
    fun getAllEvents(): Flow<List<UsageEvent>>

    @Query("SELECT COUNT(*) FROM usage_events WHERE packageName IN (:packageNames) AND timestamp >= :sinceTimestamp")
    suspend fun getEventCountForPackagesSince(packageNames: List<String>, sinceTimestamp: Long): Int

    // This gets usage data for specific apps (for the list)
    @Query("SELECT packageName, COUNT(*) as eventCount FROM usage_events WHERE packageName IN (:packageNames) AND timestamp >= :sinceTimestamp GROUP BY packageName")
    fun getUsageCountsForPackages(packageNames: List<String>, sinceTimestamp: Long): Flow<List<PackageUsageCount>>

    // This gets ALL app usage data (for the pie chart)
    @Query("SELECT packageName, COUNT(*) as eventCount FROM usage_events WHERE timestamp >= :sinceTimestamp GROUP BY packageName")
    fun getAllUsageCounts(sinceTimestamp: Long): Flow<List<PackageUsageCount>>
}