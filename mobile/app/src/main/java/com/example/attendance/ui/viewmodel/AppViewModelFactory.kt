package com.example.attendance.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.attendance.data.AppContainer

// Creates the ViewModels the app needs, using the shared AppContainer.
// centerId is only needed for PeopleViewModel.
class AppViewModelFactory(
    private val container: AppContainer,
    private val centerId: String? = null
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(CentersViewModel::class.java) ->
            CentersViewModel(container.database, container.adminRepository) as T

        modelClass.isAssignableFrom(PeopleViewModel::class.java) ->
            PeopleViewModel(
                container.database,
                requireNotNull(centerId),
                container.adminRepository
            ) as T

        modelClass.isAssignableFrom(AttendanceViewModel::class.java) ->
            AttendanceViewModel(container.database) as T

        modelClass.isAssignableFrom(DashboardViewModel::class.java) ->
            DashboardViewModel(container.database) as T

        modelClass.isAssignableFrom(SyncViewModel::class.java) ->
            SyncViewModel(
                container.syncRepository,
                container.syncPreferences,
                container.connectivityManager
            ) as T

        modelClass.isAssignableFrom(LoginViewModel::class.java) ->
            LoginViewModel(container.sessionManager) as T

        modelClass.isAssignableFrom(TakeAttendanceViewModel::class.java) ->
            TakeAttendanceViewModel(container.database, container.adminRepository) as T

        else -> throw IllegalArgumentException("Unknown ViewModel class: $modelClass")
    }
}
