package com.example.attendance.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.attendance.data.local.AppDatabase
import com.example.attendance.data.local.PersonEntity
import com.example.attendance.data.repository.AdminRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

// Loads the people of one center from Room.
// Also runs the admin writes (add / edit / delete).
class PeopleViewModel(
    database: AppDatabase,
    private val centerId: String,
    private val adminRepository: AdminRepository
) : ViewModel() {

    val people: StateFlow<List<PersonEntity>> =
        database.personDao().observeByCenterId(centerId)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    // True while an admin request runs - the UI disables its buttons.
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    // Each call: API first, then sync so Room catches up. Failures are
    // returned as Result.failure (IOException or HttpException).
    suspend fun createPerson(fullName: String): Result<Unit> =
        runAdmin { adminRepository.createPerson(fullName, centerId) }

    suspend fun updatePerson(id: String, fullName: String): Result<Unit> =
        runAdmin { adminRepository.updatePerson(id, fullName, centerId) }

    suspend fun deletePerson(id: String): Result<Unit> =
        runAdmin { adminRepository.deletePerson(id) }

    private suspend fun runAdmin(block: suspend () -> Result<Unit>): Result<Unit> {
        _busy.value = true
        try {
            return block()
        } finally {
            _busy.value = false
        }
    }
}
