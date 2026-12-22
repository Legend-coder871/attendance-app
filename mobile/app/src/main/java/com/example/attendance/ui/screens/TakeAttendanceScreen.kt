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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Checkbox
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.attendance.data.remote.AttendanceRecordInput
import com.example.attendance.ui.viewmodel.TakeAttendanceViewModel
import com.example.attendance.util.adminErrorMessage
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.launch

// Admin-only screen for marking one center's attendance on one date.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TakeAttendanceScreen(
    viewModel: TakeAttendanceViewModel,
    snackbarHostState: SnackbarHostState,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier
) {
    val centers by viewModel.centers.collectAsState()
    val selectedCenterId by viewModel.selectedCenterId.collectAsState()
    val date by viewModel.date.collectAsState()
    val people by viewModel.people.collectAsState()
    val existing by viewModel.records.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val scope = rememberCoroutineScope()

    val selectedCenterName = centers.find { it.id == selectedCenterId }?.name
    var centerMenuOpen by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    // Checkbox values: defaults from the records saved for this date, plus
    // whatever the user has changed on screen.
    val defaults = remember(people, existing) {
        people.associate { person ->
            person.id to (existing.find { it.personId == person.id }?.present ?: false)
        }
    }
    var overrides by remember { mutableStateOf(emptyMap<String, Boolean>()) }
    // A new center or date starts the form over.
    LaunchedEffect(selectedCenterId, date) { overrides = emptyMap() }

    fun isChecked(personId: String): Boolean =
        overrides[personId] ?: defaults[personId] ?: false

    Column(modifier = modifier.fillMaxSize()) {
        // Center dropdown + date picker, side by side.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box {
                OutlinedButton(
                    onClick = { centerMenuOpen = true },
                    enabled = !busy
                ) {
                    Text(text = selectedCenterName ?: "Select center")
                }
                DropdownMenu(
                    expanded = centerMenuOpen,
                    onDismissRequest = { centerMenuOpen = false }
                ) {
                    centers.forEach { center ->
                        DropdownMenuItem(
                            text = { Text(center.name) },
                            onClick = {
                                viewModel.selectCenter(center.id)
                                centerMenuOpen = false
                            }
                        )
                    }
                }
            }
            OutlinedButton(
                onClick = { showDatePicker = true },
                enabled = !busy
            ) {
                Text(text = date)
            }
        }

        // "Mark all present" only makes sense once there are people.
        if (people.isNotEmpty()) {
            OutlinedButton(
                onClick = { overrides = people.associate { it.id to true } },
                enabled = !busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Text(text = "Mark all present")
            }
        }

        // The people of the picked center, one checkbox each.
        when {
            selectedCenterId == null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(text = "Select a center to mark attendance.")
                }
            }
            people.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(text = "No people in this center yet.")
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(people, key = { it.id }) { person ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (!busy) {
                                        overrides = overrides +
                                            (person.id to !isChecked(person.id))
                                    }
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isChecked(person.id),
                                onCheckedChange = { checked ->
                                    overrides = overrides + (person.id to checked)
                                },
                                enabled = !busy
                            )
                            Text(
                                text = person.fullName,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            }
        }

        // Save sends ALL of the center's people for that date in one request.
        Button(
            onClick = {
                scope.launch {
                    val records = people.map { person ->
                        AttendanceRecordInput(person.id, isChecked(person.id))
                    }
                    viewModel.saveAttendance(date, records).fold(
                        onSuccess = {
                            snackbarHostState.showSnackbar("Attendance saved")
                            onSaved()
                        },
                        onFailure = { error ->
                            snackbarHostState.showSnackbar(adminErrorMessage(error))
                        }
                    )
                }
            },
            enabled = !busy && selectedCenterId != null && people.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            if (busy) {
                CircularProgressIndicator(
                    modifier = Modifier.padding(end = 8.dp),
                    strokeWidth = 2.dp
                )
            }
            Text(text = "Save")
        }
    }

    // Material 3 date picker (defaults to the currently picked date).
    if (showDatePicker) {
        val initialMillis = remember(date) {
            LocalDate.parse(date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    // The picker works in UTC, so read the date as UTC.
                    datePickerState.selectedDateMillis?.let { millis ->
                        val picked = Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                        viewModel.selectDate(picked.toString())
                    }
                    showDatePicker = false
                }) {
                    Text(text = "OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(text = "Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
