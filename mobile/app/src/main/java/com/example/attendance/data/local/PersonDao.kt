package com.example.attendance.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface PersonDao {

    @Upsert
    suspend fun upsert(people: List<PersonEntity>)

    @Query("DELETE FROM PersonEntity WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM PersonEntity")
    suspend fun deleteAll()

    // All people, sorted by full name.
    @Query("SELECT * FROM PersonEntity ORDER BY fullName")
    fun observeAll(): Flow<List<PersonEntity>>

    // People of one center, sorted by full name.
    @Query("SELECT * FROM PersonEntity WHERE centerId = :centerId ORDER BY fullName")
    fun observeByCenterId(centerId: String): Flow<List<PersonEntity>>
}
