package com.example.attendance.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.attendance.data.local.SessionManager
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException

// Drives the login screen: loading flag, inline error, success event.
class LoginViewModel(
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    // null = no error, otherwise the message shown under the fields.
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    // One-shot event: login worked, the screen should navigate back.
    private val _loginSucceeded = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val loginSucceeded: SharedFlow<Unit> = _loginSucceeded

    fun login(username: String, password: String) {
        if (_isLoading.value) return
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            sessionManager.login(username, password).fold(
                onSuccess = { _loginSucceeded.emit(Unit) },
                onFailure = { e ->
                    _error.value = when (e) {
                        is HttpException -> "Invalid username or password"
                        else -> "Can't reach server"
                    }
                }
            )
            _isLoading.value = false
        }
    }

    // Called when the user edits a field, so an old error disappears.
    fun clearError() {
        _error.value = null
    }
}
