package com.example.attendance.data.remote

import kotlinx.serialization.Serializable

// POST /api/centers and PUT /api/centers/{id} request body.
// location is omitted from the JSON when null (see ApiConfig.json).
@Serializable
data class CenterInput(
    val name: String,
    val location: String? = null
)

// POST /api/people and PUT /api/people/{id} request body.
@Serializable
data class PersonInput(
    val fullName: String,
    val centerId: String
)

// DELETE answers with { "success": true }.
@Serializable
data class SuccessResponse(
    val success: Boolean
)

// POST /api/attendance/bulk request body: one day's marks for many people.
@Serializable
data class BulkAttendanceRequest(
    val date: String,
    val records: List<AttendanceRecordInput>
)

@Serializable
data class AttendanceRecordInput(
    val personId: String,
    val present: Boolean
)

// POST /api/attendance/bulk answers with { date, saved }.
@Serializable
data class BulkAttendanceResponse(
    val date: String,
    val saved: Int
)

// Every API error body looks like { "error": "message" }.
@Serializable
data class ErrorDto(
    val error: String
)
