package com.example.attendance.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

// A location where people attend. No foreign keys - ids are plain strings.
@Entity
data class CenterEntity(
    @PrimaryKey val id: String,
    val name: String,
    val location: String?,
    // ISO-8601 timestamp of the last change (used for syncing).
    val updatedAt: String
)
