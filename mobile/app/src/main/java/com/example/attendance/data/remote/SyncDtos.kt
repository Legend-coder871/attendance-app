package com.example.attendance.data.remote

import kotlinx.serialization.Serializable

// JSON shapes returned by GET /api/sync. Field names match the API exactly.

@Serializable
data class SyncResponse(
    val serverTime: String,
    val centers: List<CenterDto>,
    val people: List<PersonDto>,
    val attendance: List<AttendanceDto>
)

@Serializable
data class CenterDto(
    val id: String,
    val name: String,
    val location: String? = null,
    val updatedAt: String,
    val deletedAt: String? = null
)

@Serializable
data class PersonDto(
    val id: String,
    val fullName: String,
    val centerId: String,
    val updatedAt: String,
    val deletedAt: String? = null
)

@Serializable
data class AttendanceDto(
    val id: String,
    val personId: String,
    val date: String,
    val present: Boolean,
    val updatedAt: String,
    val deletedAt: String? = null
)
