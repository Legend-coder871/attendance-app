package com.example.attendance.ui.viewmodel

import android.net.ConnectivityManager
import android.net.Network
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.attendance.data.local.SyncPreferences
import com.example.attendance.data.repository.SyncRepository
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// Drives the sync button in the top bar: state for the UI, the one
// automatic sync that runs when the app starts, and a network callback
// that syncs once whenever the network becomes available again.
class SyncViewModel(
    private val syncRepository: SyncRepository,
    syncPreferences: SyncPreferences,
    private val connectivityManager: ConnectivityManager
) : ViewModel() {

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing

    // "Last synced" is kept live through DataStore: every sync writes the
    // new time there, so the label updates after all of them (button,
    // startup, network callback and the background worker alike).
    val lastSyncTime: StateFlow<String?> = syncPreferences.lastSyncTimeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // One-shot snackbar messages (latest wins if one is still on screen).
    private val _messages = MutableSharedFlow<String>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val messages: SharedFlow<String> = _messages

    // Fires whenever a network becomes available. The isSyncing guard in
    // doSync() collapses this with the startup sync if they overlap.
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            sync()
        }
    }

    init {
        // "While the app is open": registered here, removed in onCleared().
        connectivityManager.registerDefaultNetworkCallback(networkCallback)
        // One sync right at startup (kept from before).
        viewModelScope.launch { doSync() }
    }

    // No longer needed once this ViewModel is gone (app closed).
    override fun onCleared() {
        connectivityManager.unregisterNetworkCallback(networkCallback)
        super.onCleared()
    }

    // Called by the sync button in the top bar and by the network callback.
    fun sync() {
        viewModelScope.launch { doSync() }
    }

    private suspend fun doSync() {
        if (_isSyncing.value) return
        _isSyncing.value = true
        try {
            syncRepository.sync().fold(
                onSuccess = { _messages.emit("Synced") },
                onFailure = { _messages.emit("Offline – showing saved data") }
            )
        } finally {
            _isSyncing.value = false
        }
    }
}
