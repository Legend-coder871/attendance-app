package com.example.attendance.ui.screens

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
import com.example.attendance.data.local.PersonEntity
import com.example.attendance.ui.viewmodel.PeopleViewModel
import com.example.attendance.util.adminErrorMessage
import kotlinx.coroutines.launch

// The add/edit dialog's data: id == null means "add a new person".
private data class PersonDraft(val id: String?, val fullName: String)

// List of the people in one center. Admins also get an "Add person"
// button and edit/delete icons on each row; viewers only see the list.
// The back button and the center name as title come from the main scaffold.
@Composable
fun PeopleScreen(
    viewModel: PeopleViewModel,
    isAdmin: Boolean,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val people by viewModel.people.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val scope = rememberCoroutineScope()

    // null = the add/edit dialog is closed.
    var draft by remember { mutableStateOf<PersonDraft?>(null) }
    // The person whose delete confirmation dialog is open.
    var pendingDelete by remember { mutableStateOf<PersonEntity?>(null) }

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
        if (people.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = "No data yet. Sync when you're online.")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(people, key = { it.id }) { person ->
                    PersonRow(
                        person = person,
                        isAdmin = isAdmin,
                        busy = busy,
                        onEdit = { draft = PersonDraft(person.id, person.fullName) },
                        onDelete = { pendingDelete = person }
                    )
                }
            }
        }

        // Admins can add a person, even when the list is still empty.
        // FAB has no enabled flag, so it ignores taps while a request runs.
        if (isAdmin) {
            FloatingActionButton(
                onClick = { if (!busy) draft = PersonDraft(null, "") },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
            ) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = "Add person")
            }
        }
    }

    // Add / edit dialog (one field: the full name).
    draft?.let { current ->
        PersonEditDialog(
            draft = current,
            busy = busy,
            onSave = { fullName ->
                scope.launch {
                    val result = if (current.id == null) {
                        viewModel.createPerson(fullName)
                    } else {
                        viewModel.updatePerson(current.id, fullName)
                    }
                    showResult(result) { draft = null }
                }
            },
            onDismiss = { if (!busy) draft = null }
        )
    }

    // Delete confirmation dialog.
    pendingDelete?.let { person ->
        AlertDialog(
            onDismissRequest = { if (!busy) pendingDelete = null },
            title = { Text(text = "Delete person") },
            text = {
                Text(text = "Delete ${person.fullName} and all their attendance?")
            },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            showResult(viewModel.deletePerson(person.id)) {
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

// Dialog with the full-name field, used for both add and edit.
@Composable
private fun PersonEditDialog(
    draft: PersonDraft,
    busy: Boolean,
    onSave: (fullName: String) -> Unit,
    onDismiss: () -> Unit
) {
    // Local copy of the field; it survives recomposition while open.
    var fullName by remember(draft) { mutableStateOf(draft.fullName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = if (draft.id == null) "Add person" else "Edit person") },
        text = {
            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text("Full name") },
                singleLine = true,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                enabled = !busy && fullName.isNotBlank(),
                onClick = { onSave(fullName) }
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
private fun PersonRow(
    person: PersonEntity,
    isAdmin: Boolean,
    busy: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = person.fullName,
                modifier = Modifier
                    .weight(1f)
                    .padding(16.dp),
                style = MaterialTheme.typography.bodyLarge
            )
            if (isAdmin) {
                IconButton(onClick = onEdit, enabled = !busy) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Edit ${person.fullName}"
                    )
                }
                IconButton(onClick = onDelete, enabled = !busy) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Delete ${person.fullName}"
                    )
                }
            }
        }
    }
}
