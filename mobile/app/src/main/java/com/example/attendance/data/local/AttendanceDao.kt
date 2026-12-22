package com.example.attendance.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

// One line of the attendance list: person + center + present flag.
data class AttendanceRow(
    val personId: String,
    val fullName: String,
    val centerId: String,
    val centerName: String,
    val present: Boolean
)

@Dao
interface AttendanceDao {

    @Upsert
    suspend fun upsert(records: List<AttendanceEntity>)

    @Query("DELETE FROM AttendanceEntity WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM AttendanceEntity")
    suspend fun deleteAll()

    // All attendance records, oldest date first.
    @Query("SELECT * FROM AttendanceEntity ORDER BY date, personId")
    fun observeAll(): Flow<List<AttendanceEntity>>

    // Records of a single day ("yyyy-MM-dd"), sorted by person.
    @Query("SELECT * FROM AttendanceEntity WHERE date = :date ORDER BY personId")
    fun observeByDate(date: String): Flow<List<AttendanceEntity>>

    // Every date that has at least one record, newest first.
    @Query("SELECT DISTINCT date FROM AttendanceEntity ORDER BY date DESC")
    fun observeDistinctDates(): Flow<List<String>>

    // For one date: person name, center name and present flag, joined across tables.
    @Query(
        "SELECT a.personId AS personId, p.fullName AS fullName, p.centerId AS centerId, " +
            "c.name AS centerName, a.present AS present " +
            "FROM AttendanceEntity AS a " +
            "INNER JOIN PersonEntity AS p ON p.id = a.personId " +
            "INNER JOIN CenterEntity AS c ON c.id = p.centerId " +
            "WHERE a.date = :date " +
            "ORDER BY p.fullName ASC"
    )
    fun observeByDateWithPerson(date: String): Flow<List<AttendanceRow>>
}
