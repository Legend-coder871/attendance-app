package com.example.attendance.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.attendance.data.local.AppDatabase
import com.example.attendance.data.repository.AdminRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

// A center plus how many people belong to it.
data class CenterWithCount(
    val id: String,
    val name: String,
    val location: String?,
    val peopleCount: Int
)

// Loads centers from Room and keeps them in a StateFlow for the UI.
// Also runs the admin writes (add / edit / delete).
class CentersViewModel(
    database: AppDatabase,
    private val adminRepository: AdminRepository
) : ViewModel() {

    val centers: StateFlow<List<CenterWithCount>> =
        combine(
            database.centerDao().observeAll(),
            database.personDao().observeAll()
        ) { centerRows, people ->
            centerRows.map { center ->
                CenterWithCount(
                    id = center.id,
                    name = center.name,
                    location = center.location,
                    peopleCount = people.count { it.centerId == center.id }
                )
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    // True while an admin request runs - the UI disables its buttons.
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    // Each call: API first, then sync so Room catches up. Failures are
    // returned as Result.failure (IOException or HttpException).
    suspend fun createCenter(name: String, location: String): Result<Unit> =
        runAdmin { adminRepository.createCenter(name, location) }

    suspend fun updateCenter(id: String, name: String, location: String): Result<Unit> =
        runAdmin { adminRepository.updateCenter(id, name, location) }

    suspend fun deleteCenter(id: String): Result<Unit> =
        runAdmin { adminRepository.deleteCenter(id) }

    private suspend fun runAdmin(block: suspend () -> Result<Unit>): Result<Unit> {
        _busy.value = true
        try {
            return block()
        } finally {
            _busy.value = false
        }
    }
}
