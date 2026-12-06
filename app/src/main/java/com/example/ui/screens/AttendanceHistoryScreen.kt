package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.AttendanceRecord
import com.example.domain.DayCloseDoc
import com.example.domain.Employee
import com.example.domain.EmployeeMonthlyPayrollSummary
import com.example.domain.MonthCalendarInfo
import com.example.domain.PayrollCalculator
import com.example.ui.components.AttendanceStatusBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FridayHolidayBadge
import com.example.ui.components.MonthSelectorBar
import com.example.ui.theme.MonoFontFamily

private enum class HistoryMode { BY_MONTH, BY_DATE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceHistoryScreen(
    monthInfo: MonthCalendarInfo,
    isMonthLocked: Boolean,
    selectedDateIso: String,
    employees: List<Employee>,
    monthAttendance: List<AttendanceRecord>,
    summaries: List<EmployeeMonthlyPayrollSummary>,
    monthDayCloses: Map<String, DayCloseDoc> = emptyMap(),
    isAdmin: Boolean = true,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDateIso: (String) -> Unit,
    onEditDateInDailyRegister: (String) -> Unit
) {
    var mode by remember { mutableStateOf(HistoryMode.BY_MONTH) }
    var showDatePicker by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = mode == HistoryMode.BY_MONTH,
                    onClick = { mode = HistoryMode.BY_MONTH },
                    label = { Text("By Month") }
                )
                FilterChip(
                    selected = mode == HistoryMode.BY_DATE,
                    onClick = { mode = HistoryMode.BY_DATE },
                    label = { Text("By Date") }
                )
            }
        }

        if (mode == HistoryMode.BY_MONTH) {
            item {
                MonthSelectorBar(
                    monthInfo = monthInfo,
                    isLocked = isMonthLocked,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth
                )
            }

            if (summaries.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.History,
                        title = "No Attendance Records",
                        subtitle = "No active employees or attendance records found for ${monthInfo.displayTitle}."
                    )
                }
            } else {
                items(summaries, key = { it.employee.id }) { s ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${s.employee.employeeCode} · ${s.employee.name}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                FridayHolidayBadge()
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                HistoryCountBadge("Working", s.monthInfo.totalWorkingDays)
                                HistoryCountBadge("Present", s.presentDays)
                                HistoryCountBadge("Absent", s.absentDays)
                                HistoryCountBadge("Paid L.", s.paidLeaves)
                                HistoryCountBadge("Unpaid L.", s.unpaidLeaves)
                            }
                        }
                    }
                }
            }
        } else {
            item {
                val displayDate = PayrollCalculator.isoToDisplayDate(selectedDateIso)
                val isFri = PayrollCalculator.isFriday(selectedDateIso)
                val dayClose = monthDayCloses[selectedDateIso]
                val isDayClosed = dayClose?.closed == true
                val isPastDate = selectedDateIso < PayrollCalculator.todayIso()
                val canEditSelectedDate = isAdmin || (!isDayClosed && !isPastDate && !isMonthLocked)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayDate,
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when {
                                    isDayClosed && !isAdmin -> "Day Closed · Admin Only"
                                    isDayClosed -> "Day Closed (Admin Editable)"
                                    isPastDate && !isAdmin -> "Past Day Locked · Admin Only"
                                    isFri -> "Friday Paid Weekly Holiday"
                                    else -> "Working Day"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isDayClosed || (isPastDate && !isAdmin)) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { showDatePicker = true }) {
                                Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("Date")
                            }
                            if (canEditSelectedDate) {
                                OutlinedButton(onClick = { onEditDateInDailyRegister(selectedDateIso) }) {
                                    Icon(Icons.Filled.EditCalendar, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Edit")
                                }
                            } else {
                                OutlinedButton(
                                    enabled = false,
                                    onClick = {}
                                ) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Locked")
                                }
                            }
                        }
                    }
                }
            }

            val isFri = PayrollCalculator.isFriday(selectedDateIso)
            val recordsForDate = monthAttendance.filter { it.dateIso == selectedDateIso }
                .associateBy { it.employeeId }
            val relevantEmployees = employees.filter { it.active || recordsForDate.containsKey(it.id) }

            if (relevantEmployees.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.History,
                        title = "No Staff Found",
                        subtitle = "Add employees to track attendance history."
                    )
                }
            } else {
                items(relevantEmployees, key = { it.id }) { emp ->
                    val rec = recordsForDate[emp.id]
                    val remark = rec?.note?.trim().orEmpty()
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = emp.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = emp.employeeCode,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isFri) {
                                    FridayHolidayBadge()
                                } else if (rec != null) {
                                    AttendanceStatusBadge(rec.attendanceStatus())
                                } else {
                                    Text(
                                        text = "Not Marked",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (!isFri && remark.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Notes,
                                        contentDescription = "Remarks",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Remarks: $remark",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            onSelectDateIso(PayrollCalculator.todayIso(millis))
                        }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun HistoryCountBadge(label: String, count: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "$count",
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
