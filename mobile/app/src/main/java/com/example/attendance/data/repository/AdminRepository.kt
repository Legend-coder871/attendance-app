package com.example.attendance.data.repository

import com.example.attendance.data.remote.ApiService
import com.example.attendance.data.remote.AttendanceRecordInput
import com.example.attendance.data.remote.BulkAttendanceRequest
import com.example.attendance.data.remote.CenterInput
import com.example.attendance.data.remote.PersonInput
import java.io.IOException
import retrofit2.HttpException

// Admin write operations for centers and people. Every call talks to the
// API only - Room is never written to directly. After a successful call a
// fresh sync pulls the server's answer into the local database.
class AdminRepository(
    private val api: ApiService,
    private val syncRepository: SyncRepository
) {

    suspend fun createCenter(name: String, location: String?): Result<Unit> = adminCall {
        api.createCenter(CenterInput(name.trim(), location?.trim()?.ifBlank { null }))
    }

    suspend fun updateCenter(id: String, name: String, location: String?): Result<Unit> =
        adminCall {
            api.updateCenter(id, CenterInput(name.trim(), location?.trim()?.ifBlank { null }))
        }

    suspend fun deleteCenter(id: String): Result<Unit> = adminCall {
        api.deleteCenter(id)
    }

    suspend fun createPerson(fullName: String, centerId: String): Result<Unit> = adminCall {
        api.createPerson(PersonInput(fullName.trim(), centerId))
    }

    suspend fun updatePerson(id: String, fullName: String, centerId: String): Result<Unit> =
        adminCall {
            api.updatePerson(id, PersonInput(fullName.trim(), centerId))
        }

    suspend fun deletePerson(id: String): Result<Unit> = adminCall {
        api.deletePerson(id)
    }

    // Saves a whole day's marks for many people in one bulk request.
    suspend fun saveAttendance(
        date: String,
        records: List<AttendanceRecordInput>
    ): Result<Unit> = adminCall {
        api.saveAttendance(BulkAttendanceRequest(date, records))
    }

    // One shared wrapper: run the API call, then refresh Room from the server.
    private suspend fun adminCall(call: suspend () -> Unit): Result<Unit> {
        return try {
            call()
            // Best effort: the change is already safe on the server, so a
            // failed sync just means the list catches up at the next sync.
            syncRepository.sync()
            Result.success(Unit)
        } catch (e: IOException) {
            // No connection, timeout, ...
            Result.failure(e)
        } catch (e: HttpException) {
            // Server answered 4xx/5xx (401, 409, ...).
            Result.failure(e)
        }
    }
}
