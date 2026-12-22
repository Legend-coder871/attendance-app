package com.example.attendance.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

// Per-center attendance totals for the dashboard table/chart.
data class CenterAttendanceStats(
    val centerName: String,
    val presentCount: Int,
    val totalCount: Int
)

@Dao
interface CenterDao {

    // Insert new rows or update existing ones (matched by primary key).
    @Upsert
    suspend fun upsert(centers: List<CenterEntity>)

    @Query("DELETE FROM CenterEntity WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM CenterEntity")
    suspend fun deleteAll()

    // All centers, sorted by name. Emits again whenever the table changes.
    @Query("SELECT * FROM CenterEntity ORDER BY name")
    fun observeAll(): Flow<List<CenterEntity>>

    // Per-center present/total counts for a date range ("yyyy-MM-dd", inclusive).
    // Starts from the center and LEFT JOINs down, so centers with no matching
    // records still appear with 0 counts. A record only counts when its person
    // exists AND that person's center exists (both joins must match).
    @Query(
        "SELECT c.name AS centerName, " +
            "COALESCE(SUM(CASE WHEN a.present = 1 THEN 1 ELSE 0 END), 0) AS presentCount, " +
            "COUNT(a.id) AS totalCount " +
            "FROM CenterEntity AS c " +
            "LEFT JOIN PersonEntity AS p ON p.centerId = c.id " +
            "LEFT JOIN AttendanceEntity AS a ON a.personId = p.id AND a.date BETWEEN :from AND :to " +
            "GROUP BY c.id, c.name " +
            "ORDER BY presentCount DESC, c.name ASC"
    )
    fun observeAttendanceStats(from: String, to: String): Flow<List<CenterAttendanceStats>>
}
