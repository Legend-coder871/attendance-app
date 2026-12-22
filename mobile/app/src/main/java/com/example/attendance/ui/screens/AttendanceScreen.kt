package com.example.attendance.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Card
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.attendance.data.local.AttendanceRow
import com.example.attendance.ui.viewmodel.AttendanceViewModel

// Colors used together with an icon and a text label (never color alone).
private val PresentGreen = Color(0xFF2E7D32)
private val AbsentRed = Color(0xFFC62828)

// Read-only attendance list: date chips, center chips, then the people.
// Admins also get a "Take attendance" button at the top.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    viewModel: AttendanceViewModel,
    isAdmin: Boolean,
    onTakeAttendance: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dates by viewModel.dates.collectAsState()
    val selectedDate by viewModel.date.collectAsState()
    val centers by viewModel.centers.collectAsState()
    val selectedCenterId by viewModel.centerFilter.collectAsState()
    val rows by viewModel.visibleRows.collectAsState()

    Column(modifier = modifier.fillMaxSize()) {
        // Admins only - viewers never see this button.
        if (isAdmin) {
            Button(
                onClick = onTakeAttendance,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(text = "Take attendance")
            }
        }

        // Date chips, newest first (newest is selected by default).
        if (dates.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                dates.forEach { date ->
                    FilterChip(
                        selected = date == selectedDate,
                        onClick = { viewModel.selectDate(date) },
                        label = { Text(date) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        // Center chips: "All" plus every center.
        if (centers.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCenterId == null,
                    onClick = { viewModel.selectCenter(null) },
                    label = { Text("All") }
                )
                centers.forEach { center ->
                    FilterChip(
                        selected = selectedCenterId == center.id,
                        onClick = { viewModel.selectCenter(center.id) },
                        label = { Text(center.name) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (rows.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = "No data yet. Sync when you're online.")
            }
        } else {
            Text(
                text = "Present ${rows.count { it.present }} / ${rows.size}",
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.titleSmall
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(rows, key = { it.personId }) { row ->
                    AttendanceRowCard(row = row)
                }
            }
        }
    }
}

@Composable
private fun AttendanceRowCard(row: AttendanceRow) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = row.fullName, style = MaterialTheme.typography.bodyLarge)
                Text(text = row.centerName, style = MaterialTheme.typography.bodySmall)
            }
            if (row.present) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Present",
                    tint = PresentGreen
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "Present", color = PresentGreen, style = MaterialTheme.typography.labelLarge)
            } else {
                Icon(
                    imageVector = Icons.Filled.Cancel,
                    contentDescription = "Absent",
                    tint = AbsentRed
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "Absent", color = AbsentRed, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
