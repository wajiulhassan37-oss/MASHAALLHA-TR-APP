package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.auth.signOutAdmin
import com.example.domain.EmployeeMonthlyPayrollSummary
import com.example.domain.MonthCalendarInfo
import com.example.domain.PaymentTransaction
import com.example.domain.PaymentTransactionType
import com.example.domain.PayrollCalculator
import com.example.domain.PayrollEntry
import com.example.export.ReportExporter
import com.example.ui.components.AdminAdvanceCorrectionDialog
import com.example.ui.components.DeleteTransactionConfirmDialog
import com.example.ui.components.EditPaymentTransactionDialog
import com.example.ui.components.KeyValueRow
import com.example.ui.components.ResetAdvanceConfirmDialog
import com.example.ui.theme.MonoFontFamily
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@Composable
fun SettingsScreen(
    companyName: String,
    monthInfo: MonthCalendarInfo,
    summaries: List<EmployeeMonthlyPayrollSummary>,
    payrollEntries: List<PayrollEntry> = emptyList(),
    transactions: List<PaymentTransaction> = emptyList(),
    managersCount: Int,
    isBusy: Boolean,
    isOnline: Boolean = true,
    isSyncing: Boolean = false,
    lastSyncText: String = "Auto-sync active (Every 30m)",
    onSyncNow: () -> Unit = {},
    isManagerMode: Boolean = false,
    managerName: String = "",
    managerMobile: String = "",
    onOpenManagers: () -> Unit,
    onUpdateCompanyName: (String) -> Unit,
    onPreviousMonth: () -> Unit = {},
    onNextMonth: () -> Unit = {},
    onResetAdvancesToZero: (EmployeeMonthlyPayrollSummary, PayrollEntry?, () -> Unit) -> Unit = { _, _, _ -> },
    onUpdateTransaction: (PaymentTransaction, PaymentTransactionType, Double, String, String, EmployeeMonthlyPayrollSummary, PayrollEntry?, () -> Unit) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onDeleteTransaction: (PaymentTransaction, EmployeeMonthlyPayrollSummary, PayrollEntry?, () -> Unit) -> Unit = { _, _, _, _ -> },
    onRequestExportJson: ((String) -> Unit) -> Unit,
    onRestoreBackupJson: (String) -> Unit,
    onBeforeSignOut: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val adminUser = Firebase.auth.currentUser

    var nameInput by remember(companyName) { mutableStateOf(companyName) }
    var pendingJsonBackup by remember { mutableStateOf<String?>(null) }
    var pendingCsvBackup by remember { mutableStateOf<String?>(null) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
    var showAdvanceEditor by remember { mutableStateOf(false) }
    var quickResetTarget by remember { mutableStateOf<EmployeeMonthlyPayrollSummary?>(null) }
    var editingTx by remember { mutableStateOf<PaymentTransaction?>(null) }
    var deletingTx by remember { mutableStateOf<PaymentTransaction?>(null) }

    val entryMap = remember(payrollEntries) { payrollEntries.associateBy { it.employeeId } }
    val summaryMap = remember(summaries) { summaries.associateBy { it.employee.id } }
    val advanceSummaries = remember(summaries) { summaries.filter { it.advancePayments > 0.0 } }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = pendingJsonBackup
        if (uri != null && json != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                onMessage("JSON backup saved successfully")
            } catch (e: Exception) {
                onMessage("Failed to save backup: ${e.localizedMessage}")
            }
        }
        pendingJsonBackup = null
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val csv = pendingCsvBackup
        if (uri != null && csv != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray(Charsets.UTF_8))
                }
                onMessage("Excel CSV export saved")
            } catch (e: Exception) {
                onMessage("Failed to save Excel CSV: ${e.localizedMessage}")
            }
        }
        pendingCsvBackup = null
    }

    val restoreOpenLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                    it.readText()
                }
                if (!content.isNullOrBlank()) {
                    pendingRestoreJson = content
                } else {
                    onMessage("Selected backup file is empty")
                }
            } catch (e: Exception) {
                onMessage("Could not read backup file: ${e.localizedMessage}")
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isManagerMode) {
                                Icons.Filled.ManageAccounts
                            } else {
                                Icons.Filled.AdminPanelSettings
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = if (isManagerMode) "Manager Account" else "Admin Account",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isManagerMode) {
                                    listOf(managerName, managerMobile).filter { it.isNotBlank() }.joinToString(" · ")
                                        .ifBlank { "Authenticated Manager" }
                                } else {
                                    adminUser?.email ?: "Authenticated Admin"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = {
                            signOutAdmin(
                                credentialManager = credentialManager,
                                scope = scope,
                                onBeforeSignOut = onBeforeSignOut
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sign_out_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = if (isManagerMode) "Logout Manager" else "Logout Admin",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudDone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "Cloud Sync & Rules",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = companyName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    KeyValueRow("Database", "Firebase Firestore (Online Sync)")
                    KeyValueRow("Weekly Paid Holiday", "Friday (Auto-Excluded)")
                    if (!isManagerMode) {
                        KeyValueRow("Currency", "Pakistani Rupees (PKR)")
                    }
                    KeyValueRow("Date Format", "DD-MM-YYYY")
                    KeyValueRow("Connection", if (isOnline) "Online" else "Offline")
                    KeyValueRow("Auto Sync", "On Internet ON & Every 30 Min")
                    KeyValueRow("Sync Status", lastSyncText)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        enabled = !isSyncing,
                        onClick = onSyncNow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_sync_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Syncing with Internet...")
                        } else {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Sync Now (Internet)")
                        }
                    }
                }
            }
        }

        if (!isManagerMode) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.ManageAccounts, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(
                                    text = "Manager Accounts ($managersCount)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Create separate Mobile + Password logins for Managers to mark attendance and view attendance reports.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(
                            onClick = onOpenManagers,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_manage_managers_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.ManageAccounts, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Manage Managers")
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Business, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Business Profile",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            label = { Text("Company Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            enabled = !isBusy && nameInput.isNotBlank(),
                            onClick = { onUpdateCompanyName(nameInput.trim()) },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Update Company Name")
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_advance_correction_card"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EditNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "Admin Advance & Entry Corrections",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Edit any Advance or Payment entry, or reset wrongly added advances to Rs. 0.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = onPreviousMonth) {
                                    Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous month")
                                }
                                Text(
                                    text = monthInfo.displayTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                IconButton(onClick = onNextMonth) {
                                    Icon(Icons.Filled.ChevronRight, contentDescription = "Next month")
                                }
                            }
                        }

                        if (advanceSummaries.isEmpty()) {
                            Text(
                                text = "No active Advances found for ${monthInfo.displayTitle}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            advanceSummaries.forEach { advSummary ->
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${advSummary.employee.employeeCode} · ${advSummary.employee.name}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Advance: ${PayrollCalculator.formatPkr(advSummary.advancePayments)}",
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                                color = MaterialTheme.colorScheme.error,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        OutlinedButton(
                                            enabled = !isBusy,
                                            onClick = { quickResetTarget = advSummary },
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                contentColor = MaterialTheme.colorScheme.error
                                            ),
                                            modifier = Modifier.testTag("settings_zero_advance_${advSummary.employee.id}")
                                        ) {
                                            Icon(
                                                Icons.Filled.RestartAlt,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.size(4.dp))
                                            Text("Set to 0")
                                        }
                                    }
                                }
                            }
                        }

                        Button(
                            enabled = !isBusy,
                            onClick = { showAdvanceEditor = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_open_advance_manager_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Edit / Manage All Entries (${transactions.size})")
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Backup & Restore",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Export your complete Firestore records as JSON or Excel-compatible CSV, or restore from a JSON backup.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            enabled = !isBusy,
                            onClick = {
                                onRequestExportJson { json ->
                                    pendingJsonBackup = json
                                    saveJsonLauncher.launch("Staff_Attendance_Backup_${PayrollCalculator.todayIso()}.json")
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Export Full JSON Backup")
                        }

                        OutlinedButton(
                            enabled = !isBusy,
                            onClick = {
                                pendingCsvBackup = ReportExporter.buildMonthlyPayrollCsv(companyName, monthInfo, summaries)
                                saveCsvLauncher.launch("Staff_Salary_Payroll_${monthInfo.monthKey}.csv")
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Export Current Month Excel (CSV)")
                        }

                        OutlinedButton(
                            enabled = !isBusy,
                            onClick = {
                                restoreOpenLauncher.launch(arrayOf("application/json", "*/*"))
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Restore from JSON Backup")
                        }
                    }
                }
            }
        }
    }

    val restoreCandidate = pendingRestoreJson
    if (restoreCandidate != null) {
        AlertDialog(
            onDismissRequest = { pendingRestoreJson = null },
            title = { Text("Restore Backup?") },
            text = {
                Text("This will write all employees, attendance records, payroll entries, and payment transactions from the selected JSON backup to your online database.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRestoreBackupJson(restoreCandidate)
                        pendingRestoreJson = null
                    }
                ) {
                    Text("Restore Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreJson = null }) { Text("Cancel") }
            }
        )
    }

    val pendingQuickReset = quickResetTarget
    if (pendingQuickReset != null) {
        ResetAdvanceConfirmDialog(
            summary = pendingQuickReset,
            isBusy = isBusy,
            onDismiss = { quickResetTarget = null },
            onConfirmReset = {
                onResetAdvancesToZero(pendingQuickReset, entryMap[pendingQuickReset.employee.id]) {
                    quickResetTarget = null
                }
            }
        )
    }

    if (showAdvanceEditor) {
        AdminAdvanceCorrectionDialog(
            monthInfo = monthInfo,
            summaries = summaries,
            payrollEntries = payrollEntries,
            transactions = transactions,
            isBusy = isBusy,
            onPreviousMonth = onPreviousMonth,
            onNextMonth = onNextMonth,
            onResetAdvancesToZero = onResetAdvancesToZero,
            onEditTransaction = { tx -> editingTx = tx },
            onDeleteTransaction = { tx -> deletingTx = tx },
            onDismiss = { showAdvanceEditor = false }
        )
    }

    val txToEdit = editingTx
    if (txToEdit != null) {
        val targetSummary = summaryMap[txToEdit.employeeId]
        if (targetSummary != null) {
            EditPaymentTransactionDialog(
                transaction = txToEdit,
                isBusy = isBusy,
                onDismiss = { editingTx = null },
                onSave = { newType, newAmount, newDate, newNote ->
                    onUpdateTransaction(
                        txToEdit,
                        newType,
                        newAmount,
                        newDate,
                        newNote,
                        targetSummary,
                        entryMap[txToEdit.employeeId]
                    ) {
                        editingTx = null
                    }
                },
                onDelete = {
                    onDeleteTransaction(
                        txToEdit,
                        targetSummary,
                        entryMap[txToEdit.employeeId]
                    ) {
                        editingTx = null
                    }
                }
            )
        }
    }

    val txToDelete = deletingTx
    if (txToDelete != null) {
        val targetSummary = summaryMap[txToDelete.employeeId]
        if (targetSummary != null) {
            DeleteTransactionConfirmDialog(
                transaction = txToDelete,
                isBusy = isBusy,
                onDismiss = { deletingTx = null },
                onConfirmDelete = {
                    onDeleteTransaction(
                        txToDelete,
                        targetSummary,
                        entryMap[txToDelete.employeeId]
                    ) {
                        deletingTx = null
                    }
                }
            )
        }
    }
}
