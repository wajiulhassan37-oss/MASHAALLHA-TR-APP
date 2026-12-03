package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.Employee
import com.example.domain.PayrollCalculator
import com.example.domain.StaffSubmission
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusChip
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusAbsentBg
import com.example.ui.theme.StatusAbsentFg
import com.example.ui.theme.StatusPaidLeaveBg
import com.example.ui.theme.StatusPaidLeaveFg
import com.example.ui.theme.StatusPresentBg
import com.example.ui.theme.StatusPresentFg

private enum class EmployeeFilter { ACTIVE, INACTIVE, ALL }

@Composable
fun EmployeesScreen(
    employees: List<Employee>,
    isBusy: Boolean,
    isManagerMode: Boolean = false,
    staffSubmissions: List<StaffSubmission> = emptyList(),
    isSyncing: Boolean = false,
    onSyncNow: () -> Unit = {},
    onAddEmployee: (name: String, mobile: String, salary: Double, joiningDate: String, onDone: () -> Unit) -> Unit,
    onUpdateEmployee: (id: String, name: String, mobile: String, salary: Double, joiningDate: String, active: Boolean, onDone: () -> Unit) -> Unit,
    onToggleActive: (Employee) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(EmployeeFilter.ACTIVE) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingEmployee by remember { mutableStateOf<Employee?>(null) }
    var confirmingToggleEmployee by remember { mutableStateOf<Employee?>(null) }

    val filteredEmployees = remember(employees, searchQuery, filter) {
        employees.filter { emp ->
            val matchesFilter = when (filter) {
                EmployeeFilter.ACTIVE -> emp.active
                EmployeeFilter.INACTIVE -> !emp.active
                EmployeeFilter.ALL -> true
            }
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                emp.name.lowercase().contains(q) ||
                emp.employeeCode.lowercase().contains(q) ||
                emp.mobile.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    val pendingSubmissions = remember(staffSubmissions) {
        staffSubmissions.filter { it.status == "PENDING" }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isManagerMode || pendingSubmissions.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        )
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CloudSync,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = if (isManagerMode) {
                                            "Manager Staff Sync"
                                        } else {
                                            "Pending Sync from Manager (${pendingSubmissions.size})"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                OutlinedButton(
                                    enabled = !isSyncing,
                                    onClick = onSyncNow,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("staff_sync_now_button")
                                ) {
                                    if (isSyncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(if (isSyncing) "Syncing..." else "Sync Now")
                                }
                            }
                            Text(
                                text = if (isManagerMode) {
                                    "New staff added here uploads to cloud and automatically syncs into Main Admin's staff list when Admin is online."
                                } else {
                                    "${pendingSubmissions.size} staff submitted by Manager. Tap Sync Now to import immediately."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (pendingSubmissions.isNotEmpty()) {
                items(pendingSubmissions, key = { "pending_${it.id}" }) { sub ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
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
                                    text = sub.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Joined: ${sub.joiningDate}" +
                                        if (sub.mobile.isNotBlank()) " · ${sub.mobile}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Added by ${sub.submittedByName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            StatusChip(
                                text = "Pending Sync",
                                bg = StatusPaidLeaveBg,
                                fg = StatusPaidLeaveFg
                            )
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search by name, ID (MT-001), or mobile") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("employee_search_input")
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val activeCount = employees.count { it.active }
                    val inactiveCount = employees.count { !it.active }
                    FilterChip(
                        selected = filter == EmployeeFilter.ACTIVE,
                        onClick = { filter = EmployeeFilter.ACTIVE },
                        label = { Text("Active ($activeCount)") }
                    )
                    FilterChip(
                        selected = filter == EmployeeFilter.INACTIVE,
                        onClick = { filter = EmployeeFilter.INACTIVE },
                        label = { Text("Inactive ($inactiveCount)") }
                    )
                    FilterChip(
                        selected = filter == EmployeeFilter.ALL,
                        onClick = { filter = EmployeeFilter.ALL },
                        label = { Text("All (${employees.size})") }
                    )
                }
            }

            if (filteredEmployees.isEmpty() && pendingSubmissions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Groups,
                        title = if (employees.isEmpty()) "No Staff Added Yet" else "No Matching Staff",
                        subtitle = if (employees.isEmpty()) {
                            if (isManagerMode) {
                                "Tap + to add a new staff member and sync to Main Admin, or tap Sync Now."
                            } else {
                                "Add your MashaAllah Traders staff with their monthly basic salary in PKR to begin marking daily attendance."
                            }
                        } else {
                            "Try adjusting your search or filter."
                        },
                        action = if (employees.isEmpty()) {
                            {
                                Button(onClick = { showAddDialog = true }) {
                                    Icon(Icons.Filled.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(if (isManagerMode) "Add New Staff" else "Add First Employee")
                                }
                            }
                        } else null
                    )
                }
            } else {
                items(filteredEmployees, key = { it.id }) { emp ->
                    EmployeeCard(
                        employee = emp,
                        showSalaryAndAdminActions = !isManagerMode,
                        onEdit = { editingEmployee = emp },
                        onToggleActive = { confirmingToggleEmployee = emp }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_employee_fab"),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Add Staff")
        }
    }

    if (showAddDialog) {
        EmployeeFormDialog(
            title = if (isManagerMode) "Add New Staff (Sync to Admin)" else "Add New Employee",
            initialEmployee = null,
            isManagerMode = isManagerMode,
            isBusy = isBusy,
            onDismiss = { showAddDialog = false },
            onSave = { name, mobile, salary, joining ->
                onAddEmployee(name, mobile, salary, joining) {
                    showAddDialog = false
                }
            }
        )
    }

    val toEdit = editingEmployee
    if (toEdit != null && !isManagerMode) {
        EmployeeFormDialog(
            title = "Edit ${toEdit.employeeCode}",
            initialEmployee = toEdit,
            isManagerMode = false,
            isBusy = isBusy,
            onDismiss = { editingEmployee = null },
            onSave = { name, mobile, salary, joining ->
                onUpdateEmployee(toEdit.id, name, mobile, salary, joining, toEdit.active) {
                    editingEmployee = null
                }
            }
        )
    }

    val toToggle = confirmingToggleEmployee
    if (toToggle != null) {
        AlertDialog(
            onDismissRequest = { confirmingToggleEmployee = null },
            title = {
                Text(if (toToggle.active) "Deactivate ${toToggle.name}?" else "Reactivate ${toToggle.name}?")
            },
            text = {
                Text(
                    if (toToggle.active) {
                        "Inactive employees will be hidden from new daily attendance lists, while all previous attendance and finalized salary records remain permanently preserved."
                    } else {
                        "This will restore ${toToggle.name} (${toToggle.employeeCode}) to active daily attendance lists."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onToggleActive(toToggle)
                        confirmingToggleEmployee = null
                    }
                ) {
                    Text(if (toToggle.active) "Deactivate" else "Reactivate")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingToggleEmployee = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun EmployeeCard(
    employee: Employee,
    showSalaryAndAdminActions: Boolean,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = employee.employeeCode,
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = employee.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                StatusChip(
                    text = if (employee.active) "Active" else "Inactive",
                    bg = if (employee.active) StatusPresentBg else StatusAbsentBg,
                    fg = if (employee.active) StatusPresentFg else StatusAbsentFg
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (showSalaryAndAdminActions) {
                        Text(
                            text = "Basic Salary: ${PayrollCalculator.formatPkr(employee.basicSalaryPkr)}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "Joined: ${employee.joiningDate}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (employee.mobile.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Phone,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = employee.mobile,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (showSalaryAndAdminActions) {
                    Row {
                        IconButton(onClick = onEdit) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit ${employee.name}"
                            )
                        }
                        IconButton(onClick = onToggleActive) {
                            Icon(
                                imageVector = if (employee.active) Icons.Filled.PersonOff else Icons.Filled.PersonOutline,
                                contentDescription = if (employee.active) "Deactivate ${employee.name}" else "Reactivate ${employee.name}"
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EmployeeFormDialog(
    title: String,
    initialEmployee: Employee?,
    isManagerMode: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, mobile: String, salary: Double, joiningDate: String) -> Unit
) {
    var name by remember { mutableStateOf(initialEmployee?.name.orEmpty()) }
    var mobile by remember { mutableStateOf(initialEmployee?.mobile.orEmpty()) }
    var salaryText by remember {
        mutableStateOf(
            if (initialEmployee != null) {
                val v = initialEmployee.basicSalaryPkr
                if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()
            } else ""
        )
    }
    var joiningDate by remember {
        mutableStateOf(
            initialEmployee?.joiningDate?.takeIf { it.isNotBlank() }
                ?: PayrollCalculator.isoToDisplayDate(PayrollCalculator.todayIso())
        )
    }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (initialEmployee == null) {
                    Text(
                        text = if (isManagerMode) {
                            "This staff member will be sent over the internet to Main Admin, where Employee ID (MT-00X) & salary are finalized."
                        } else {
                            "Employee ID (e.g. MT-001) will be generated automatically."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; validationError = null },
                    label = { Text("Employee Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("emp_name_input")
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = { Text("Mobile Number (optional)") },
                    placeholder = { Text("0300-1234567") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("emp_mobile_input")
                )
                OutlinedTextField(
                    value = salaryText,
                    onValueChange = { salaryText = it; validationError = null },
                    label = {
                        Text(
                            if (isManagerMode) "Proposed Salary PKR (optional)"
                            else "Monthly Basic Salary (PKR) *"
                        )
                    },
                    placeholder = { Text(if (isManagerMode) "0" else "30000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("emp_salary_input")
                )
                OutlinedTextField(
                    value = joiningDate,
                    onValueChange = { joiningDate = it; validationError = null },
                    label = { Text("Joining Date (DD-MM-YYYY) *") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { showDatePicker = true }) {
                            Icon(Icons.Filled.CalendarToday, contentDescription = "Pick joining date")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("emp_joining_input")
                )

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    val cleanName = name.trim()
                    val parsedSalary = if (isManagerMode && salaryText.isBlank()) {
                        0.0
                    } else {
                        salaryText.trim().toDoubleOrNull()
                    }
                    val cleanJoining = joiningDate.trim()
                    when {
                        cleanName.isEmpty() -> validationError = "Please enter employee name."
                        parsedSalary == null || (if (isManagerMode) parsedSalary < 0.0 else parsedSalary <= 0.0) ->
                            validationError = "Enter a valid PKR salary."
                        !PayrollCalculator.isValidDisplayDate(cleanJoining) ->
                            validationError = "Use DD-MM-YYYY format."
                        else -> onSave(cleanName, mobile.trim(), parsedSalary, cleanJoining)
                    }
                },
                modifier = Modifier.testTag("save_employee_button")
            ) {
                Text(if (isBusy) "Saving..." else if (isManagerMode) "Save & Sync" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            joiningDate = PayrollCalculator.isoToDisplayDate(
                                PayrollCalculator.todayIso(millis)
                            )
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
