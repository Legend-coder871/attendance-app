package com.example.attendance.data.repository

import androidx.room.withTransaction
import com.example.attendance.data.local.AppDatabase
import com.example.attendance.data.local.AttendanceEntity
import com.example.attendance.data.local.CenterEntity
import com.example.attendance.data.local.PersonEntity
import com.example.attendance.data.local.SyncPreferences
import com.example.attendance.data.remote.ApiService
import com.example.attendance.data.remote.AttendanceDto
import com.example.attendance.data.remote.CenterDto
import com.example.attendance.data.remote.PersonDto
import retrofit2.HttpException
import java.io.IOException

// What one successful sync did.
data class SyncSummary(
    val serverTime: String,
    val centers: Int,
    val people: Int,
    val attendance: Int
)

// Pulls changes from the API and applies them to the local Room database.
class SyncRepository(
    private val api: ApiService,
    private val database: AppDatabase,
    private val syncPreferences: SyncPreferences
) {

    // Runs one sync. Returns a failure (never throws) when the network is
    // down - in that case the local data is not changed at all.
    suspend fun sync(): Result<SyncSummary> {
        return try {
            // 1. Ask for changes since our last sync (null = everything).
            val since = syncPreferences.getLastSyncTime()
            val response = api.sync(since)

            // 2. Apply everything in ONE transaction: all or nothing.
            database.withTransaction {
                // Centers: delete the removed ones, upsert the live ones.
                val deletedCenterIds =
                    response.centers.filter { it.deletedAt != null }.map { it.id }
                if (deletedCenterIds.isNotEmpty()) {
                    database.centerDao().deleteByIds(deletedCenterIds)
                }
                database.centerDao().upsert(
                    response.centers.filter { it.deletedAt == null }.map { it.toEntity() }
                )

                // People: same pattern.
                val deletedPersonIds =
                    response.people.filter { it.deletedAt != null }.map { it.id }
                if (deletedPersonIds.isNotEmpty()) {
                    database.personDao().deleteByIds(deletedPersonIds)
                }
                database.personDao().upsert(
                    response.people.filter { it.deletedAt == null }.map { it.toEntity() }
                )

                // Attendance: same pattern.
                val deletedRecordIds =
                    response.attendance.filter { it.deletedAt != null }.map { it.id }
                if (deletedRecordIds.isNotEmpty()) {
                    database.attendanceDao().deleteByIds(deletedRecordIds)
                }
                database.attendanceDao().upsert(
                    response.attendance.filter { it.deletedAt == null }.map { it.toEntity() }
                )
            }

            // 3. Only after the transaction succeeded, remember the sync time.
            syncPreferences.setLastSyncTime(response.serverTime)

            Result.success(
                SyncSummary(
                    serverTime = response.serverTime,
                    centers = response.centers.count { it.deletedAt == null },
                    people = response.people.count { it.deletedAt == null },
                    attendance = response.attendance.count { it.deletedAt == null }
                )
            )
        } catch (e: IOException) {
            // No connection, timeout, DNS failure, ...
            Result.failure(e)
        } catch (e: HttpException) {
            // The server answered with 4xx/5xx.
            Result.failure(e)
        }
    }
}

// JSON -> Room row converters.
private fun CenterDto.toEntity() =
    CenterEntity(id = id, name = name, location = location, updatedAt = updatedAt)

private fun PersonDto.toEntity() =
    PersonEntity(id = id, fullName = fullName, centerId = centerId, updatedAt = updatedAt)

private fun AttendanceDto.toEntity() =
    AttendanceEntity(
        id = id,
        personId = personId,
        date = date,
        present = present,
        updatedAt = updatedAt
    )
