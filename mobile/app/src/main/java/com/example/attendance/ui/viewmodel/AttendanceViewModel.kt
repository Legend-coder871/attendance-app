package com.example.attendance.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.attendance.data.local.AppDatabase
import com.example.attendance.data.local.AttendanceRow
import com.example.attendance.data.local.CenterEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

// Read-only attendance list: pick a date and (optionally) a center.
@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceViewModel(database: AppDatabase) : ViewModel() {

    // Every date that has records, newest first.
    val dates: StateFlow<List<String>> =
        database.attendanceDao().observeDistinctDates()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // All centers, for the center filter chips.
    val centers: StateFlow<List<CenterEntity>> =
        database.centerDao().observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // null = the user has not picked a date yet (the newest one wins).
    private val selectedDate = MutableStateFlow<String?>(null)
    // null = the "All" centers chip.
    private val selectedCenterId = MutableStateFlow<String?>(null)

    // The date actually shown: the user's choice, or the newest date.
    val date: StateFlow<String?> =
        combine(dates, selectedDate) { dates, chosen ->
            chosen?.takeIf { it in dates } ?: dates.firstOrNull()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // Rows for the shown date. Re-queried whenever the date changes.
    val rows: StateFlow<List<AttendanceRow>> =
        date.flatMapLatest { d ->
            if (d == null) flowOf(emptyList())
            else database.attendanceDao().observeByDateWithPerson(d)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Rows after applying the center filter.
    val visibleRows: StateFlow<List<AttendanceRow>> =
        combine(rows, selectedCenterId) { rows, centerId ->
            if (centerId == null) rows else rows.filter { it.centerId == centerId }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Which center chip is selected (null = "All").
    val centerFilter: StateFlow<String?> = selectedCenterId

    fun selectDate(date: String) {
        selectedDate.value = date
    }

    fun selectCenter(centerId: String?) {
        selectedCenterId.value = centerId
    }
}
