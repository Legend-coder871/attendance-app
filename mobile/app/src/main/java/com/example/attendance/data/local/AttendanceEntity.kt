package com.example.attendance.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// One attendance mark: was this person present on this date?
@Entity(indices = [Index("personId"), Index("date")])
data class AttendanceEntity(
    @PrimaryKey val id: String,
    val personId: String,
    // "yyyy-MM-dd" as a plain string, e.g. "2026-12-21".
    val date: String,
    val present: Boolean,
    val updatedAt: String
)
