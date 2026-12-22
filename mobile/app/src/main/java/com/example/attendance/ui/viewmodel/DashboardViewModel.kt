package com.example.attendance.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.attendance.data.local.AppDatabase
import com.example.attendance.data.local.CenterAttendanceStats
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

// The three date ranges offered on the dashboard.
enum class DashboardRange(val label: String) {
    ALL("All time"),
    LAST_7_DAYS("Last 7 days"),
    LAST_30_DAYS("Last 30 days")
}

// Loads per-center attendance totals for the selected date range.
@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModel(database: AppDatabase) : ViewModel() {

    private val selectedRange = MutableStateFlow(DashboardRange.LAST_7_DAYS)

    // Which range chip is selected (default: last 7 days).
    val range: StateFlow<DashboardRange> = selectedRange

    // Totals for the selected range, newest query re-runs on range change.
    val stats: StateFlow<List<CenterAttendanceStats>> =
        selectedRange.flatMapLatest { r ->
            val (from, to) = dateRange(r)
            database.centerDao().observeAttendanceStats(from, to)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun selectRange(range: DashboardRange) {
        selectedRange.value = range
    }

    // "yyyy-MM-dd" from/to for a range, counted from today on the device.
    private fun dateRange(range: DashboardRange): Pair<String, String> {
        val today = LocalDate.now()
        return when (range) {
            DashboardRange.ALL -> "0000-01-01" to "9999-12-31"
            // 7 days including today: today-6 ... today.
            DashboardRange.LAST_7_DAYS -> today.minusDays(6).toString() to today.toString()
            // 30 days including today: today-29 ... today.
            DashboardRange.LAST_30_DAYS -> today.minusDays(29).toString() to today.toString()
        }
    }
}
