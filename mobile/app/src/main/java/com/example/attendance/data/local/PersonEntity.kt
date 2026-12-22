package com.example.attendance.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// One person belonging to a center (centerId is a plain string, no FK).
@Entity(indices = [Index("centerId")])
data class PersonEntity(
    @PrimaryKey val id: String,
    val fullName: String,
    val centerId: String,
    val updatedAt: String
)
