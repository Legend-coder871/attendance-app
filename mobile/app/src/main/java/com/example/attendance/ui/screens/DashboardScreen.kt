package com.example.attendance.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.example.attendance.data.local.CenterAttendanceStats
import com.example.attendance.ui.viewmodel.DashboardRange
import com.example.attendance.ui.viewmodel.DashboardViewModel

// Present as a whole percent, "0%" when there is nothing to count.
private fun rateText(presentCount: Int, totalCount: Int): String =
    if (totalCount == 0) "0%" else "${presentCount * 100 / totalCount}%"

// Dashboard: range chips, bar chart, comparison table.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    modifier: Modifier = Modifier
) {
    val stats by viewModel.stats.collectAsState()
    val range by viewModel.range.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        // Date range chips.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DashboardRange.entries.forEach { item ->
                FilterChip(
                    selected = range == item,
                    onClick = { viewModel.selectRange(item) },
                    label = { Text(item.label) }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (stats.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "No data yet. Sync when you're online.")
            }
        } else {
            AttendanceBarChart(
                stats = stats,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(modifier = Modifier.height(24.dp))
            StatsTable(stats = stats)
        }
    }
}

// Bar chart drawn with Compose Canvas (no chart library).
@Composable
private fun AttendanceBarChart(
    stats: List<CenterAttendanceStats>,
    modifier: Modifier = Modifier
) {
    val barColor = MaterialTheme.colorScheme.primary
    val labelColor = MaterialTheme.colorScheme.onSurface
    val valueStyle = MaterialTheme.typography.labelSmall
    val nameStyle = MaterialTheme.typography.labelSmall
    val textMeasurer = rememberTextMeasurer()

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Attendees per center",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.height(8.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
        ) {
            if (stats.isEmpty()) return@Canvas

            // Reserve strips of the canvas for the value (top) and name (bottom).
            val valueText = textMeasurer.measure(AnnotatedString("0"), valueStyle)
            val nameText = textMeasurer.measure(AnnotatedString("Ag"), nameStyle)
            val valueGap = 4.dp.toPx()
            val valueHeight = valueText.size.height + valueGap
            val nameHeight = nameText.size.height + valueGap * 2
            val chartHeight = size.height - valueHeight - nameHeight
            val baseline = valueHeight + chartHeight

            val maxPresent = stats.maxOf { it.presentCount }.coerceAtLeast(1)
            val slotWidth = size.width / stats.size
            val barWidth = slotWidth * 0.5f

            stats.forEachIndexed { index, stat ->
                // Bar height scaled to the largest value.
                val barHeight = chartHeight * (stat.presentCount.toFloat() / maxPresent)
                val left = index * slotWidth + (slotWidth - barWidth) / 2f
                val top = baseline - barHeight
                val radius = 8.dp.toPx()

                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(radius, radius)
                )

                // The number above the bar.
                val value = AnnotatedString(stat.presentCount.toString())
                val valueLayout = textMeasurer.measure(value, valueStyle)
                drawText(
                    textMeasurer = textMeasurer,
                    text = value,
                    topLeft = Offset(
                        x = left + (barWidth - valueLayout.size.width) / 2f,
                        y = (top - valueLayout.size.height - valueGap).coerceAtLeast(0f)
                    ),
                    style = valueStyle.copy(color = labelColor)
                )

                // The center name under the bar.
                val name = AnnotatedString(stat.centerName)
                val nameLayout = textMeasurer.measure(name, nameStyle)
                drawText(
                    textMeasurer = textMeasurer,
                    text = name,
                    topLeft = Offset(
                        x = (left + (barWidth - nameLayout.size.width) / 2f).coerceAtLeast(0f),
                        y = baseline + valueGap
                    ),
                    style = nameStyle.copy(color = labelColor)
                )
            }
        }
    }
}

// Comparison table sorted by presentCount, highest first.
@Composable
private fun StatsTable(stats: List<CenterAttendanceStats>) {
    val sorted = stats.sortedWith(
        compareByDescending<CenterAttendanceStats> { it.presentCount }
            .thenBy { it.centerName }
    )

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TableHeader(text = "Rank", modifier = Modifier.weight(0.7f))
            TableHeader(text = "Center", modifier = Modifier.weight(1.5f))
            TableHeader(text = "Present", modifier = Modifier.weight(1f))
            TableHeader(text = "Total", modifier = Modifier.weight(1f))
            TableHeader(text = "Rate", modifier = Modifier.weight(0.9f))
        }

        sorted.forEachIndexed { index, stat ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "${index + 1}", modifier = Modifier.weight(0.7f))
                Text(text = stat.centerName, modifier = Modifier.weight(1.5f))
                Text(text = "${stat.presentCount}", modifier = Modifier.weight(1f))
                Text(text = "${stat.totalCount}", modifier = Modifier.weight(1f))
                Text(
                    text = rateText(stat.presentCount, stat.totalCount),
                    modifier = Modifier.weight(0.9f)
                )
            }
        }
    }
}

@Composable
private fun TableHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold
    )
}
