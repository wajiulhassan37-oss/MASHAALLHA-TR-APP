package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Weekend
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.AttendanceMarkInput
import com.example.domain.AttendanceRecord
import com.example.domain.AttendanceStatus
import com.example.domain.DayCloseDoc
import com.example.domain.Employee
import com.example.domain.PayrollCalculator
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FridayHolidayBadge
import com.example.ui.components.StatusChip
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusAbsentBg
import com.example.ui.theme.StatusAbsentFg
import com.example.ui.theme.StatusFridayBg
import com.example.ui.theme.StatusFridayFg
import com.example.ui.theme.StatusPaidLeaveBg
import com.example.ui.theme.StatusPaidLeaveFg
import com.example.ui.theme.StatusPresentBg
import com.example.ui.theme.StatusPresentFg
import com.example.ui.theme.StatusUnpaidLeaveBg
import com.example.ui.theme.StatusUnpaidLeaveFg
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DailyAttendanceScreen(
    selectedDateIso: String,
    employees: List<Employee>,
    monthAttendance: List<AttendanceRecord>,
    isMonthLocked: Boolean,
    isBusy: Boolean,
    showSalaryDetails: Boolean = true,
    dayClose: DayCloseDoc? = null,
    isAdmin: Boolean = true,
    onSelectDateIso: (String) -> Unit,
    onSaveAttendance: (dateIso: String, marks: List<AttendanceMarkInput>) -> Unit,
    onCloseDay: (dateIso: String, marks: List<AttendanceMarkInput>?) -> Unit = { _, _ -> },
    onReopenDay: (dateIso: String) -> Unit = {},
    onNavigateEmployees: () -> Unit
) {
    val activeEmployees = remember(employees) { employees.filter { it.active } }
    val isFriday = remember(selectedDateIso) { PayrollCalculator.isFriday(selectedDateIso) }
    val displayDate = remember(selectedDateIso) { PayrollCalculator.isoToDisplayDate(selectedDateIso) }
    val savedForDate = remember(monthAttendance, selectedDateIso) {
        monthAttendance.filter { it.dateIso == selectedDateIso }.associateBy { it.employeeId }
    }

    val todayIso = PayrollCalculator.todayIso()
    val isDayClosed = dayClose?.closed == true
    val isPastDate = selectedDateIso < todayIso
    val isFutureDate = selectedDateIso > todayIso
    val isBlockedForManager = !isAdmin && (isDayClosed || isPastDate)
    val canEditAttendance = !isMonthLocked && !isBlockedForManager
    val canCloseThisDay = !isMonthLocked && !isDayClosed && !isFutureDate && (isAdmin || selectedDateIso == todayIso)

    val draftStatuses = remember { mutableStateMapOf<String, AttendanceStatus>() }
    val draftNotes = remember { mutableStateMapOf<String, String>() }
    val expandedRemarkIds = remember { mutableStateMapOf<String, Boolean>() }
    var showDatePicker by remember { mutableStateOf(false) }
    var showCloseDayDialog by remember { mutableStateOf(false) }

    val quickRemarkOptions = remember {
        listOf(
            "On Leave - Sick",
            "Family Emergency",
            "Personal Work",
            "Out of City",
            "Approved Leave",
            "Without Notice"
        )
    }

    LaunchedEffect(selectedDateIso, activeEmployees, savedForDate) {
        draftStatuses.clear()
        draftNotes.clear()
        expandedRemarkIds.clear()
        for (emp in activeEmployees) {
            val saved = savedForDate[emp.id]
            draftStatuses[emp.id] = saved?.attendanceStatus() ?: AttendanceStatus.PRESENT
            draftNotes[emp.id] = saved?.note.orEmpty()
        }
    }

    fun shiftDate(deltaDays: Int) {
        val parts = selectedDateIso.split("-")
        if (parts.size == 3) {
            val cal = GregorianCalendar(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
            cal.add(Calendar.DAY_OF_MONTH, deltaDays)
            val nextIso = String.format(
                Locale.US,
                "%04d-%02d-%02d",
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
            )
            onSelectDateIso(nextIso)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Date Navigation Header
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { shiftDate(-1) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous day")
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = { showDatePicker = true }) {
                            Icon(
                                imageVector = Icons.Filled.CalendarToday,
                                contentDescription = "Select date",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = displayDate,
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isFriday) "Friday · Paid Weekly Holiday" else "Working Day",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isFriday) StatusFridayFg else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(onClick = { shiftDate(1) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next day")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isDayClosed) {
                        StatusChip(
                            text = if (isAdmin) "Day Closed · Admin Editable" else "Day Closed · Locked",
                            bg = StatusAbsentBg,
                            fg = StatusAbsentFg,
                            icon = Icons.Filled.Lock
                        )
                    } else if (isBlockedForManager) {
                        StatusChip(
                            text = "Past Day Locked · Admin Only",
                            bg = StatusAbsentBg,
                            fg = StatusAbsentFg,
                            icon = Icons.Filled.Lock
                        )
                    } else if (savedForDate.isNotEmpty() && !isFriday) {
                        StatusChip(
                            text = "Saved (${savedForDate.size} marked) · Editable",
                            bg = StatusPresentBg,
                            fg = StatusPresentFg,
                            icon = Icons.Filled.CheckCircle
                        )
                    } else if (!isFriday) {
                        StatusChip(
                            text = "Not Saved Yet",
                            bg = StatusUnpaidLeaveBg,
                            fg = StatusUnpaidLeaveFg
                        )
                    } else {
                        FridayHolidayBadge()
                    }

                    TextButton(onClick = { onSelectDateIso(PayrollCalculator.todayIso()) }) {
                        Text("Today")
                    }
                }
            }
        }

        if (isDayClosed) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        val closedBy = dayClose?.closedByName?.ifBlank { dayClose.closedByRole } ?: "Closed"
                        Text(
                            text = if (isAdmin) {
                                "Day Closed ($closedBy). Manager cannot edit — only Admin can edit or reopen."
                            } else {
                                "Day Closed ($closedBy). Manager cannot edit closed days. Only Admin can edit."
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (isAdmin && !isMonthLocked) {
                        TextButton(
                            enabled = !isBusy,
                            onClick = { onReopenDay(selectedDateIso) },
                            modifier = Modifier.testTag("reopen_day_button")
                        ) {
                            Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Reopen")
                        }
                    }
                }
            }
        } else if (isBlockedForManager) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Previous Day Locked · Next day's date has started. Only Admin can edit past days.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        if (isMonthLocked) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (showSalaryDetails) {
                            "This payroll month is finalized & locked. Unlock the month in Salary Management to edit attendance."
                        } else {
                            "This payroll month is finalized & locked by Admin."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        if (isFriday) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = StatusFridayBg)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Weekend,
                        contentDescription = null,
                        tint = StatusFridayFg,
                        modifier = Modifier.size(28.dp)
                    )
                    Column {
                        Text(
                            text = "Friday Official Weekly Holiday",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = StatusFridayFg
                        )
                        Text(
                            text = "Every Friday is automatically treated as a paid weekly holiday. Staff cannot be marked absent or unpaid leave on Fridays.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusFridayFg
                        )
                    }
                }
            }
        }

        if (activeEmployees.isEmpty()) {
            BoxFallbackEmptyEmployees(
                canManageEmployees = showSalaryDetails,
                onNavigateEmployees = onNavigateEmployees
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!isFriday && canEditAttendance) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            OutlinedButton(
                                onClick = {
                                    activeEmployees.forEach { emp ->
                                        draftStatuses[emp.id] = AttendanceStatus.PRESENT
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Mark All Present")
                            }
                        }
                    }
                }

                items(activeEmployees, key = { it.id }) { emp ->
                    val currentStatus = draftStatuses[emp.id] ?: AttendanceStatus.PRESENT
                    val currentNote = draftNotes[emp.id].orEmpty()
                    val showRemarksSection = currentStatus != AttendanceStatus.PRESENT ||
                        currentNote.isNotBlank() ||
                        (expandedRemarkIds[emp.id] == true)

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = emp.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (showSalaryDetails) {
                                            "${emp.employeeCode} · ${PayrollCalculator.formatPkr(emp.basicSalaryPkr)}/mo"
                                        } else {
                                            "${emp.employeeCode} · Active Staff"
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isFriday) {
                                    FridayHolidayBadge()
                                } else if (currentStatus == AttendanceStatus.PRESENT && currentNote.isBlank() && canEditAttendance) {
                                    TextButton(
                                        onClick = {
                                            expandedRemarkIds[emp.id] = !(expandedRemarkIds[emp.id] ?: false)
                                        },
                                        modifier = Modifier.testTag("toggle_remark_button_${emp.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Notes,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.size(4.dp))
                                        Text(if (expandedRemarkIds[emp.id] == true) "Hide Remarks" else "+ Remarks")
                                    }
                                }
                            }

                            if (!isFriday) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    AttendanceStatus.entries.forEach { statusOption ->
                                        val selected = currentStatus == statusOption
                                        val (selBg, selFg) = when (statusOption) {
                                            AttendanceStatus.PRESENT -> StatusPresentBg to StatusPresentFg
                                            AttendanceStatus.ABSENT -> StatusAbsentBg to StatusAbsentFg
                                            AttendanceStatus.PAID_LEAVE -> StatusPaidLeaveBg to StatusPaidLeaveFg
                                            AttendanceStatus.UNPAID_LEAVE -> StatusUnpaidLeaveBg to StatusUnpaidLeaveFg
                                        }
                                        FilterChip(
                                            selected = selected,
                                            enabled = canEditAttendance && !isBusy,
                                            onClick = { draftStatuses[emp.id] = statusOption },
                                            label = { Text(statusOption.label) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = selBg,
                                                selectedLabelColor = selFg
                                            )
                                        )
                                    }
                                }

                                AnimatedVisibility(visible = showRemarksSection) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (canEditAttendance && !isBusy) {
                                            if (currentStatus != AttendanceStatus.PRESENT) {
                                                Text(
                                                    text = "Quick Leave / Absence Reason",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    quickRemarkOptions.forEach { reason ->
                                                        val isSelected = currentNote.equals(reason, ignoreCase = true)
                                                        AssistChip(
                                                            onClick = {
                                                                draftNotes[emp.id] = if (isSelected) "" else reason
                                                            },
                                                            label = {
                                                                Text(
                                                                    text = reason,
                                                                    style = MaterialTheme.typography.labelSmall
                                                                )
                                                            }
                                                        )
                                                    }
                                                }
                                            }

                                            OutlinedTextField(
                                                value = currentNote,
                                                onValueChange = { draftNotes[emp.id] = it.take(200) },
                                                label = {
                                                    Text(
                                                        if (currentStatus == AttendanceStatus.PRESENT) {
                                                            "Remarks (Optional)"
                                                        } else {
                                                            "Remarks / Leave Reason"
                                                        }
                                                    )
                                                },
                                                placeholder = {
                                                    Text("e.g. On leave due to fever / urgent family work")
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.Notes,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                },
                                                trailingIcon = if (currentNote.isNotEmpty()) {
                                                    {
                                                        IconButton(onClick = { draftNotes[emp.id] = "" }) {
                                                            Icon(
                                                                imageVector = Icons.Filled.Clear,
                                                                contentDescription = "Clear remarks"
                                                            )
                                                        }
                                                    }
                                                } else null,
                                                maxLines = 2,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("attendance_remark_input_${emp.id}")
                                            )
                                        } else if (currentNote.isNotBlank()) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.Notes,
                                                        contentDescription = "Remarks",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = "Remarks: $currentNote",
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
                }
            }

            if ((!isFriday && canEditAttendance) || canCloseThisDay) {
                Surface(
                    shadowElevation = 6.dp,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!isFriday && canEditAttendance) {
                            Button(
                                enabled = !isBusy,
                                onClick = {
                                    val marks = activeEmployees.map { emp ->
                                        AttendanceMarkInput(
                                            employeeId = emp.id,
                                            employeeCode = emp.employeeCode,
                                            employeeName = emp.name,
                                            status = draftStatuses[emp.id] ?: AttendanceStatus.PRESENT,
                                            note = draftNotes[emp.id].orEmpty().trim().take(200)
                                        )
                                    }
                                    onSaveAttendance(selectedDateIso, marks)
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("save_attendance_button")
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null)
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = if (isBusy) "Saving Attendance..." else "Save Attendance ($displayDate)",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        if (canCloseThisDay) {
                            OutlinedButton(
                                enabled = !isBusy,
                                onClick = { showCloseDayDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("close_day_button")
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = "Close Day ($displayDate)",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCloseDayDialog) {
        AlertDialog(
            onDismissRequest = { showCloseDayDialog = false },
            title = { Text("Close Day ($displayDate)?") },
            text = {
                Text(
                    if (isFriday || activeEmployees.isEmpty()) {
                        "Once $displayDate is closed, Manager will NOT be able to edit records for this day. Only Admin can edit or reopen closed days."
                    } else {
                        "Current attendance will be saved and $displayDate will be closed. Once closed, Manager cannot edit this day — only Admin can edit or reopen it."
                    }
                )
            },
            confirmButton = {
                Button(
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    onClick = {
                        val marksToSave = if (!isFriday && activeEmployees.isNotEmpty() && canEditAttendance) {
                            activeEmployees.map { emp ->
                                AttendanceMarkInput(
                                    employeeId = emp.id,
                                    employeeCode = emp.employeeCode,
                                    employeeName = emp.name,
                                    status = draftStatuses[emp.id] ?: AttendanceStatus.PRESENT,
                                    note = draftNotes[emp.id].orEmpty().trim().take(200)
                                )
                            }
                        } else null
                        showCloseDayDialog = false
                        onCloseDay(selectedDateIso, marksToSave)
                    },
                    modifier = Modifier.testTag("confirm_close_day_button")
                ) {
                    Text("Close Day")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCloseDayDialog = false }) {
                    Text("Cancel")
                }
            }
        )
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
private fun BoxFallbackEmptyEmployees(
    canManageEmployees: Boolean,
    onNavigateEmployees: () -> Unit
) {
    Column(modifier = Modifier.padding(16.dp)) {
        EmptyStateCard(
            icon = Icons.Filled.Groups,
            title = "No Active Employees",
            subtitle = if (canManageEmployees) {
                "Add active employees before marking daily attendance."
            } else {
                "Ask your Admin to add active staff members before marking attendance."
            },
            action = if (canManageEmployees) {
                {
                    Button(onClick = onNavigateEmployees) {
                        Text("Go to Employees")
                    }
                }
            } else null
        )
    }
}
