package com.example.attendance.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.attendance.data.local.AppDatabase
import com.example.attendance.data.local.AttendanceEntity
import com.example.attendance.data.local.CenterEntity
import com.example.attendance.data.local.PersonEntity
import com.example.attendance.data.remote.AttendanceRecordInput
import com.example.attendance.data.repository.AdminRepository
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

// State behind the "Take attendance" screen: center, date, the center's
// people and the existing records for that date (to pre-fill checkboxes).
@OptIn(ExperimentalCoroutinesApi::class)
class TakeAttendanceViewModel(
    database: AppDatabase,
    private val adminRepository: AdminRepository
) : ViewModel() {

    // All centers, for the dropdown.
    val centers: StateFlow<List<CenterEntity>> =
        database.centerDao().observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // null until the user picks a center.
    private val _selectedCenterId = MutableStateFlow<String?>(null)
    val selectedCenterId: StateFlow<String?> = _selectedCenterId

    // The picked date as "yyyy-MM-dd" (today by default).
    private val _date = MutableStateFlow(LocalDate.now().toString())
    val date: StateFlow<String> = _date

    // People of the picked center (empty until a center is picked).
    val people: StateFlow<List<PersonEntity>> =
        _selectedCenterId.flatMapLatest { id ->
            if (id == null) flowOf(emptyList())
            else database.personDao().observeByCenterId(id)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Existing records for the picked date - used to pre-fill the checkboxes.
    val records: StateFlow<List<AttendanceEntity>> =
        _date.flatMapLatest { d -> database.attendanceDao().observeByDate(d) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // True while the save request runs - the UI disables its buttons.
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    fun selectCenter(id: String) {
        _selectedCenterId.value = id
    }

    fun selectDate(date: String) {
        _date.value = date
    }

    // API first, then sync so Room catches up.
    suspend fun saveAttendance(
        date: String,
        records: List<AttendanceRecordInput>
    ): Result<Unit> {
        _busy.value = true
        try {
            return adminRepository.saveAttendance(date, records)
        } finally {
            _busy.value = false
        }
    }
}
