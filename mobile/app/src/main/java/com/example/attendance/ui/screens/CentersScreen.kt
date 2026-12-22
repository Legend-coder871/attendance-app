package com.example.attendance.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.attendance.ui.viewmodel.CenterWithCount
import com.example.attendance.ui.viewmodel.CentersViewModel
import com.example.attendance.util.adminErrorMessage
import kotlinx.coroutines.launch

// The add/edit dialog's data: id == null means "add a new center".
private data class CenterDraft(val id: String?, val name: String, val location: String)

// List of centers. Admins also get an "Add center" button and edit/delete
// icons on each card; viewers only see the list.
@Composable
fun CentersScreen(
    viewModel: CentersViewModel,
    onCenterClick: (String) -> Unit,
    isAdmin: Boolean,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val centers by viewModel.centers.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val scope = rememberCoroutineScope()

    // null = the add/edit dialog is closed.
    var draft by remember { mutableStateOf<CenterDraft?>(null) }
    // The center whose delete confirmation dialog is open.
    var pendingDelete by remember { mutableStateOf<CenterWithCount?>(null) }

    // Shows the snackbar on failure, or runs onClose on success.
    suspend fun showResult(result: Result<Unit>, onClose: () -> Unit) {
        result.fold(
            onSuccess = { onClose() },
            onFailure = { error ->
                snackbarHostState.showSnackbar(adminErrorMessage(error))
            }
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (centers.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = "No data yet. Sync when you're online.")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(centers, key = { it.id }) { center ->
                    CenterCard(
                        center = center,
                        isAdmin = isAdmin,
                        busy = busy,
                        onClick = { onCenterClick(center.id) },
                        onEdit = {
                            draft = CenterDraft(center.id, center.name, center.location ?: "")
                        },
                        onDelete = { pendingDelete = center }
                    )
                }
            }
        }

        // Admins can add a center, even when the list is still empty.
        // FAB has no enabled flag, so it ignores taps while a request runs.
        if (isAdmin) {
            FloatingActionButton(
                onClick = { if (!busy) draft = CenterDraft(null, "", "") },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
            ) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = "Add center")
            }
        }
    }

    // Add / edit dialog.
    draft?.let { current ->
        CenterEditDialog(
            draft = current,
            busy = busy,
            onSave = { name, location ->
                scope.launch {
                    val result = if (current.id == null) {
                        viewModel.createCenter(name, location)
                    } else {
                        viewModel.updateCenter(current.id, name, location)
                    }
                    showResult(result) { draft = null }
                }
            },
            onDismiss = { if (!busy) draft = null }
        )
    }

    // Delete confirmation dialog.
    pendingDelete?.let { center ->
        AlertDialog(
            onDismissRequest = { if (!busy) pendingDelete = null },
            title = { Text(text = "Delete center") },
            text = {
                Text(text = "Delete ${center.name} and all its people and attendance?")
            },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            showResult(viewModel.deleteCenter(center.id)) {
                                pendingDelete = null
                            }
                        }
                    }
                ) {
                    Text(text = "Delete")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !busy,
                    onClick = { pendingDelete = null }
                ) {
                    Text(text = "Cancel")
                }
            }
        )
    }
}

// Dialog with name + location fields, used for both add and edit.
@Composable
private fun CenterEditDialog(
    draft: CenterDraft,
    busy: Boolean,
    onSave: (name: String, location: String) -> Unit,
    onDismiss: () -> Unit
) {
    // Local copies of the fields; they survive recomposition while open.
    var name by remember(draft) { mutableStateOf(draft.name) }
    var location by remember(draft) { mutableStateOf(draft.location) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = if (draft.id == null) "Add center" else "Edit center") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Location (optional)") },
                    singleLine = true,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && name.isNotBlank(),
                onClick = { onSave(name, location) }
            ) {
                Text(text = "Save")
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) {
                Text(text = "Cancel")
            }
        }
    )
}

@Composable
private fun CenterCard(
    center: CenterWithCount,
    isAdmin: Boolean,
    busy: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onClick)
                    .padding(16.dp)
            ) {
                Text(text = center.name, style = MaterialTheme.typography.titleMedium)
                if (center.location != null) {
                    Text(text = center.location, style = MaterialTheme.typography.bodyMedium)
                }
                Text(
                    text = "${center.peopleCount} people",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (isAdmin) {
                IconButton(onClick = onEdit, enabled = !busy) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Edit ${center.name}"
                    )
                }
                IconButton(onClick = onDelete, enabled = !busy) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Delete ${center.name}"
                    )
                }
            }
        }
    }
}
