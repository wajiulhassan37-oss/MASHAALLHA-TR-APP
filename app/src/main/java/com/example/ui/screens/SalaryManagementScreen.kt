package com.example.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.AttendanceRecord
import com.example.domain.AttendanceStatus
import com.example.domain.Employee
import com.example.domain.EmployeeMonthlyPayrollSummary
import com.example.domain.MonthCalendarInfo
import com.example.domain.PaymentStatus
import com.example.domain.PaymentTransaction
import com.example.domain.PaymentTransactionType
import com.example.domain.PayrollCalculator
import com.example.domain.PayrollEntry
import com.example.ui.components.DeleteTransactionConfirmDialog
import com.example.ui.components.EditBasicSalaryDialog
import com.example.ui.components.EditCategoryTotalDialog
import com.example.ui.components.EditEmployeeAttendanceMonthDialog
import com.example.ui.components.EditPaymentTransactionDialog
import com.example.ui.components.EditTotalDeductionsDialog
import com.example.ui.components.EmployeeTransactionsEditorDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KeyValueRow
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.components.ResetCategoryConfirmDialog
import com.example.ui.components.TransactionCorrectionRow
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusAbsentFg
import com.example.ui.theme.StatusPresentFg

private enum class SalaryTab { PAYROLL, PAYMENT_HISTORY }

@Composable
fun SalaryManagementScreen(
    monthInfo: MonthCalendarInfo,
    isMonthLocked: Boolean,
    summaries: List<EmployeeMonthlyPayrollSummary>,
    payrollEntries: List<PayrollEntry>,
    transactions: List<PaymentTransaction>,
    monthAttendance: List<AttendanceRecord> = emptyList(),
    isBusy: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onRecordTransaction: (
        summary: EmployeeMonthlyPayrollSummary,
        type: PaymentTransactionType,
        amountPkr: Double,
        dateDisplay: String,
        note: String,
        existingEntry: PayrollEntry?,
        onDone: () -> Unit
    ) -> Unit,
    onMarkStatus: (
        summary: EmployeeMonthlyPayrollSummary,
        status: PaymentStatus,
        existingEntry: PayrollEntry?
    ) -> Unit,
    onResetAdvancesToZero: (
        summary: EmployeeMonthlyPayrollSummary,
        existingEntry: PayrollEntry?,
        onDone: () -> Unit
    ) -> Unit = { _, _, _ -> },
    onResetTypeToZero: (
        summary: EmployeeMonthlyPayrollSummary,
        type: PaymentTransactionType,
        existingEntry: PayrollEntry?,
        onDone: () -> Unit
    ) -> Unit = { _, _, _, _ -> },
    onUpdateBasicSalary: (
        summary: EmployeeMonthlyPayrollSummary,
        newBasicSalaryPkr: Double,
        existingEntry: PayrollEntry?,
        onDone: () -> Unit
    ) -> Unit = { _, _, _, _ -> },
    onSetTotalDeductions: (
        summary: EmployeeMonthlyPayrollSummary,
        newTotalDeductionsPkr: Double,
        existingEntry: PayrollEntry?,
        onDone: () -> Unit
    ) -> Unit = { _, _, _, _ -> },
    onSetCategoryTotal: (
        summary: EmployeeMonthlyPayrollSummary,
        type: PaymentTransactionType,
        newTotalPkr: Double,
        existingEntry: PayrollEntry?,
        onDone: () -> Unit
    ) -> Unit = { _, _, _, _, _ -> },
    onUpdateAttendanceDay: (
        employee: Employee,
        dateIso: String,
        newStatus: AttendanceStatus,
        newNote: String,
        onDone: () -> Unit
    ) -> Unit = { _, _, _, _, _ -> },
    onUpdateTransaction: (
        transaction: PaymentTransaction,
        newType: PaymentTransactionType,
        newAmountPkr: Double,
        newDateDisplay: String,
        newNote: String,
        summary: EmployeeMonthlyPayrollSummary,
        existingEntry: PayrollEntry?,
        onDone: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onDeleteTransaction: (
        transaction: PaymentTransaction,
        summary: EmployeeMonthlyPayrollSummary,
        existingEntry: PayrollEntry?,
        onDone: () -> Unit
    ) -> Unit = { _, _, _, _ -> },
    onFinalizeMonth: () -> Unit,
    onUnlockMonth: () -> Unit
) {
    var activeTab by remember { mutableStateOf(SalaryTab.PAYROLL) }
    var selectedForTx by remember { mutableStateOf<EmployeeMonthlyPayrollSummary?>(null) }
    var editingEmployeeEntriesFor by remember { mutableStateOf<EmployeeMonthlyPayrollSummary?>(null) }
    var editingBasicSalaryFor by remember { mutableStateOf<EmployeeMonthlyPayrollSummary?>(null) }
    var editingDeductionsFor by remember { mutableStateOf<EmployeeMonthlyPayrollSummary?>(null) }
    var editingAttendanceFor by remember { mutableStateOf<EmployeeMonthlyPayrollSummary?>(null) }
    var editingCategoryTotalFor by remember {
        mutableStateOf<Pair<EmployeeMonthlyPayrollSummary, PaymentTransactionType>?>(null)
    }
    var resetCategoryTarget by remember {
        mutableStateOf<Pair<EmployeeMonthlyPayrollSummary, PaymentTransactionType>?>(null)
    }
    var editingTx by remember { mutableStateOf<PaymentTransaction?>(null) }
    var deletingTx by remember { mutableStateOf<PaymentTransaction?>(null) }
    var showLockConfirm by remember { mutableStateOf(false) }

    val entryMap = remember(payrollEntries) { payrollEntries.associateBy { it.employeeId } }
    val summaryMap = remember(summaries) { summaries.associateBy { it.employee.id } }
    val transactionsByEmployee = remember(transactions) { transactions.groupBy { it.employeeId } }
    val attendanceByEmployee = remember(monthAttendance) { monthAttendance.groupBy { it.employeeId } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            MonthSelectorBar(
                monthInfo = monthInfo,
                isLocked = isMonthLocked,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = activeTab == SalaryTab.PAYROLL,
                    onClick = { activeTab = SalaryTab.PAYROLL },
                    label = { Text("Monthly Payroll (${summaries.size})") }
                )
                FilterChip(
                    selected = activeTab == SalaryTab.PAYMENT_HISTORY,
                    onClick = { activeTab = SalaryTab.PAYMENT_HISTORY },
                    label = { Text("Payment History (${transactions.size})") }
                )
            }
        }

        if (activeTab == SalaryTab.PAYROLL) {
            item {
                val totalNet = summaries.sumOf { it.netSalaryPayable }
                val totalPaid = summaries.sumOf { it.salaryPaid }
                val totalRemaining = summaries.sumOf { it.remainingBalance }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        KeyValueRow(
                            label = "Total Net Payable",
                            value = PayrollCalculator.formatPkr(totalNet),
                            bold = true
                        )
                        KeyValueRow(
                            label = "Total Paid",
                            value = PayrollCalculator.formatPkr(totalPaid),
                            valueColor = StatusPresentFg
                        )
                        KeyValueRow(
                            label = "Total Remaining Balance",
                            value = PayrollCalculator.formatPkr(totalRemaining),
                            valueColor = if (totalRemaining > 0.0) StatusAbsentFg else StatusPresentFg,
                            bold = true
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = { showLockConfirm = true },
                            enabled = !isBusy && summaries.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isMonthLocked) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("finalize_unlock_month_button")
                        ) {
                            Icon(
                                imageVector = if (isMonthLocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                if (isMonthLocked) "Unlock Month for Corrections"
                                else "Finalize & Lock ${monthInfo.displayTitle}"
                            )
                        }
                    }
                }
            }

            if (summaries.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Payments,
                        title = "No Payroll Entries",
                        subtitle = "Add employees to calculate salaries for ${monthInfo.displayTitle}."
                    )
                }
            } else {
                items(summaries, key = { it.employee.id }) { summary ->
                    val empTxs = transactionsByEmployee[summary.employee.id].orEmpty()
                    EmployeeSalaryCard(
                        summary = summary,
                        employeeTransactionCount = empTxs.size,
                        isBusy = isBusy,
                        onRecordTransaction = { selectedForTx = summary },
                        onOpenEditEntries = { editingEmployeeEntriesFor = summary },
                        onEditBasicSalary = { editingBasicSalaryFor = summary },
                        onEditTotalDeductions = { editingDeductionsFor = summary },
                        onEditAttendance = { editingAttendanceFor = summary },
                        onEditCategory = { targetType ->
                            editingCategoryTotalFor = summary to targetType
                        },
                        onResetCategoryZero = { targetType ->
                            resetCategoryTarget = summary to targetType
                        },
                        onMarkPaid = {
                            onMarkStatus(summary, PaymentStatus.PAID, entryMap[summary.employee.id])
                        },
                        onMarkPending = {
                            onMarkStatus(summary, PaymentStatus.PENDING, entryMap[summary.employee.id])
                        }
                    )
                }
            }
        } else {
            if (transactions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.History,
                        title = "No Payments Recorded",
                        subtitle = "Salary payments, advances, bonuses, and extra deductions for ${monthInfo.displayTitle} will appear here."
                    )
                }
            } else {
                items(transactions, key = { it.id }) { tx ->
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
                                    text = "${tx.employeeCode} · ${tx.employeeName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${tx.transactionType().label} · ${tx.dateDisplay}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (tx.note.isNotBlank()) {
                                    Text(
                                        text = tx.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = PayrollCalculator.formatPkr(tx.amountPkr),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        enabled = !isBusy,
                                        onClick = { editingTx = tx }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "Edit amount",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        enabled = !isBusy,
                                        onClick = { deletingTx = tx }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "Delete entry",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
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

    val txTarget = selectedForTx
    if (txTarget != null) {
        val liveSummary = summaryMap[txTarget.employee.id] ?: txTarget
        val empTxs = transactionsByEmployee[txTarget.employee.id].orEmpty()
        PaymentTransactionDialog(
            summary = liveSummary,
            employeeTransactions = empTxs,
            isBusy = isBusy,
            onDismiss = { selectedForTx = null },
            onSave = { type, amount, dateDisplay, note ->
                onRecordTransaction(
                    liveSummary,
                    type,
                    amount,
                    dateDisplay,
                    note,
                    entryMap[liveSummary.employee.id]
                ) {
                    selectedForTx = null
                }
            },
            onEditBasicSalary = { editingBasicSalaryFor = liveSummary },
            onEditTotalDeductions = { editingDeductionsFor = liveSummary },
            onResetCategoryToZero = { targetType ->
                resetCategoryTarget = liveSummary to targetType
            },
            onEditTransaction = { tx -> editingTx = tx },
            onDeleteTransaction = { tx -> deletingTx = tx }
        )
    }

    val editEntriesTarget = editingEmployeeEntriesFor
    if (editEntriesTarget != null) {
        val liveSummary = summaryMap[editEntriesTarget.employee.id] ?: editEntriesTarget
        val empTxs = transactionsByEmployee[editEntriesTarget.employee.id].orEmpty()
        EmployeeTransactionsEditorDialog(
            summary = liveSummary,
            employeeTransactions = empTxs,
            isBusy = isBusy,
            onAddNewEntry = {
                editingEmployeeEntriesFor = null
                selectedForTx = liveSummary
            },
            onEditBasicSalary = { editingBasicSalaryFor = liveSummary },
            onEditTotalDeductions = { editingDeductionsFor = liveSummary },
            onEditAttendance = { editingAttendanceFor = liveSummary },
            onEditCategory = { targetType ->
                editingCategoryTotalFor = liveSummary to targetType
            },
            onResetCategoryToZero = { targetType ->
                if (targetType == PaymentTransactionType.ADVANCE) {
                    onResetAdvancesToZero(liveSummary, entryMap[liveSummary.employee.id]) {}
                } else {
                    onResetTypeToZero(liveSummary, targetType, entryMap[liveSummary.employee.id]) {}
                }
            },
            onEditTransaction = { tx -> editingTx = tx },
            onDeleteTransaction = { tx -> deletingTx = tx },
            onDismiss = { editingEmployeeEntriesFor = null }
        )
    }

    val basicSalaryTarget = editingBasicSalaryFor
    if (basicSalaryTarget != null) {
        val liveSummary = summaryMap[basicSalaryTarget.employee.id] ?: basicSalaryTarget
        EditBasicSalaryDialog(
            summary = liveSummary,
            isBusy = isBusy,
            onSave = { newBasic ->
                onUpdateBasicSalary(liveSummary, newBasic, entryMap[liveSummary.employee.id]) {
                    editingBasicSalaryFor = null
                }
            },
            onDismiss = { editingBasicSalaryFor = null }
        )
    }

    val deductionsTarget = editingDeductionsFor
    if (deductionsTarget != null) {
        val liveSummary = summaryMap[deductionsTarget.employee.id] ?: deductionsTarget
        val empAtt = attendanceByEmployee[deductionsTarget.employee.id].orEmpty()
        EditTotalDeductionsDialog(
            summary = liveSummary,
            employeeAttendance = empAtt,
            isBusy = isBusy,
            onSaveTotalDeductions = { newDeductions ->
                onSetTotalDeductions(liveSummary, newDeductions, entryMap[liveSummary.employee.id]) {
                    editingDeductionsFor = null
                }
            },
            onChangeAttendanceStatus = { record, newStatus ->
                onUpdateAttendanceDay(
                    liveSummary.employee,
                    record.dateIso,
                    newStatus,
                    record.note.ifBlank { "Deduction adjusted by Admin" }
                ) {}
            },
            onDismiss = { editingDeductionsFor = null }
        )
    }

    val attendanceTarget = editingAttendanceFor
    if (attendanceTarget != null) {
        val liveSummary = summaryMap[attendanceTarget.employee.id] ?: attendanceTarget
        val empAtt = attendanceByEmployee[attendanceTarget.employee.id].orEmpty()
        EditEmployeeAttendanceMonthDialog(
            summary = liveSummary,
            employeeAttendance = empAtt,
            isBusy = isBusy,
            onUpdateDay = { dateIso, newStatus, note ->
                onUpdateAttendanceDay(liveSummary.employee, dateIso, newStatus, note) {}
            },
            onDismiss = { editingAttendanceFor = null }
        )
    }

    val categoryEditTarget = editingCategoryTotalFor
    if (categoryEditTarget != null) {
        val (targetSummary, targetType) = categoryEditTarget
        val liveSummary = summaryMap[targetSummary.employee.id] ?: targetSummary
        val currentTotal = when (targetType) {
            PaymentTransactionType.ADVANCE -> liveSummary.advancePayments
            PaymentTransactionType.EXTRA_DEDUCTION -> liveSummary.extraDeductions
            PaymentTransactionType.EXTRA_PAYMENT -> liveSummary.extraPayments
            PaymentTransactionType.SALARY_PAYMENT -> liveSummary.salaryPaid
        }
        val catTxs = transactionsByEmployee[liveSummary.employee.id]
            .orEmpty()
            .filter { it.transactionType() == targetType }
        EditCategoryTotalDialog(
            summary = liveSummary,
            targetType = targetType,
            currentTotalPkr = currentTotal,
            categoryTransactions = catTxs,
            isBusy = isBusy,
            onSaveTotal = { newTotal ->
                onSetCategoryTotal(liveSummary, targetType, newTotal, entryMap[liveSummary.employee.id]) {
                    editingCategoryTotalFor = null
                }
            },
            onEditTransaction = { tx -> editingTx = tx },
            onDeleteTransaction = { tx -> deletingTx = tx },
            onDismiss = { editingCategoryTotalFor = null }
        )
    }

    if (showLockConfirm) {
        AlertDialog(
            onDismissRequest = { showLockConfirm = false },
            title = {
                Text(
                    if (isMonthLocked) "Unlock ${monthInfo.displayTitle}?"
                    else "Finalize & Lock ${monthInfo.displayTitle}?"
                )
            },
            text = {
                Text(
                    if (isMonthLocked) {
                        "Unlocking allows attendance and salary adjustments to be recalculated for corrections."
                    } else {
                        "Finalizing freezes every employee's basic salary, working days, deductions, and net salary snapshot for ${monthInfo.displayTitle}. Future salary edits will not alter this locked payroll."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isMonthLocked) onUnlockMonth() else onFinalizeMonth()
                        showLockConfirm = false
                    }
                ) {
                    Text(if (isMonthLocked) "Unlock" else "Finalize & Lock")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLockConfirm = false }) { Text("Cancel") }
            }
        )
    }

    val pendingCategoryReset = resetCategoryTarget
    if (pendingCategoryReset != null) {
        val (targetSummary, targetType) = pendingCategoryReset
        val liveSummary = summaryMap[targetSummary.employee.id] ?: targetSummary
        val currentTotal = when (targetType) {
            PaymentTransactionType.ADVANCE -> liveSummary.advancePayments
            PaymentTransactionType.EXTRA_DEDUCTION -> liveSummary.extraDeductions
            PaymentTransactionType.EXTRA_PAYMENT -> liveSummary.extraPayments
            PaymentTransactionType.SALARY_PAYMENT -> liveSummary.salaryPaid
        }
        ResetCategoryConfirmDialog(
            summary = liveSummary,
            targetType = targetType,
            currentTotalPkr = currentTotal,
            isBusy = isBusy,
            onDismiss = { resetCategoryTarget = null },
            onConfirmReset = {
                if (targetType == PaymentTransactionType.ADVANCE) {
                    onResetAdvancesToZero(liveSummary, entryMap[liveSummary.employee.id]) {
                        resetCategoryTarget = null
                    }
                } else {
                    onResetTypeToZero(liveSummary, targetType, entryMap[liveSummary.employee.id]) {
                        resetCategoryTarget = null
                    }
                }
            }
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

@Composable
private fun EmployeeSalaryCard(
    summary: EmployeeMonthlyPayrollSummary,
    employeeTransactionCount: Int,
    isBusy: Boolean,
    onRecordTransaction: () -> Unit,
    onOpenEditEntries: () -> Unit,
    onEditBasicSalary: () -> Unit,
    onEditTotalDeductions: () -> Unit,
    onEditAttendance: () -> Unit,
    onEditCategory: (PaymentTransactionType) -> Unit,
    onResetCategoryZero: (PaymentTransactionType) -> Unit,
    onMarkPaid: () -> Unit,
    onMarkPending: () -> Unit
) {
    val totalDeductions = PayrollCalculator.round2(summary.totalAttendanceDeductions + summary.extraDeductions)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${summary.employee.employeeCode} · ${summary.employee.name}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (summary.finalized) {
                        Text(
                            text = "Finalized Snapshot (Locked)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                PaymentStatusBadge(summary.paymentStatus)
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            EditableSalaryAmountRow(
                label = "Monthly Basic Salary",
                amountText = PayrollCalculator.formatPkr(summary.monthlyBasicSalary),
                amountColor = MaterialTheme.colorScheme.onSurface,
                actionLabel = "Edit",
                actionColor = MaterialTheme.colorScheme.primary,
                isBusy = isBusy,
                testTag = "salary_edit_basic_${summary.employee.id}",
                onAction = onEditBasicSalary
            )
            KeyValueRow("Total Calendar Days", "${summary.monthInfo.totalCalendarDays}")
            KeyValueRow("Total Fridays (Paid Holiday)", "${summary.monthInfo.totalFridays}")
            KeyValueRow("Total Working Days", "${summary.monthInfo.totalWorkingDays}")
            KeyValueRow("Present Days", "${summary.presentDays}")
            EditableSalaryAmountRow(
                label = "Absent Days",
                amountText = "${summary.absentDays}",
                amountColor = if (summary.absentDays > 0) StatusAbsentFg else MaterialTheme.colorScheme.onSurface,
                actionLabel = "Edit",
                actionColor = MaterialTheme.colorScheme.primary,
                isBusy = isBusy,
                testTag = "salary_edit_absent_${summary.employee.id}",
                onAction = onEditAttendance
            )
            KeyValueRow("Paid Leaves", "${summary.paidLeaves}")
            EditableSalaryAmountRow(
                label = "Unpaid Leaves",
                amountText = "${summary.unpaidLeaves}",
                amountColor = if (summary.unpaidLeaves > 0) StatusAbsentFg else MaterialTheme.colorScheme.onSurface,
                actionLabel = "Edit",
                actionColor = MaterialTheme.colorScheme.primary,
                isBusy = isBusy,
                testTag = "salary_edit_unpaid_${summary.employee.id}",
                onAction = onEditAttendance
            )
            KeyValueRow("Daily Salary Rate", PayrollCalculator.formatPkr(summary.dailySalary))
            EditableSalaryAmountRow(
                label = "Total Deductions",
                amountText = PayrollCalculator.formatPkr(totalDeductions),
                amountColor = StatusAbsentFg,
                actionLabel = if (totalDeductions > 0.0) "Edit / 0" else "Edit",
                actionColor = if (totalDeductions > 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                isBusy = isBusy,
                testTag = "salary_edit_deductions_${summary.employee.id}",
                onAction = onEditTotalDeductions
            )
            EditableSalaryAmountRow(
                label = "Extra Payments / Bonus",
                amountText = if (summary.extraPayments > 0.0) "+${PayrollCalculator.formatPkr(summary.extraPayments)}" else PayrollCalculator.formatPkr(0.0),
                amountColor = if (summary.extraPayments > 0.0) StatusPresentFg else MaterialTheme.colorScheme.onSurface,
                actionLabel = if (summary.extraPayments > 0.0) "Edit / 0" else "Edit",
                actionColor = MaterialTheme.colorScheme.primary,
                isBusy = isBusy,
                testTag = "salary_edit_bonus_${summary.employee.id}",
                onAction = { onEditCategory(PaymentTransactionType.EXTRA_PAYMENT) }
            )
            EditableSalaryAmountRow(
                label = "Advance Payments",
                amountText = PayrollCalculator.formatPkr(summary.advancePayments),
                amountColor = MaterialTheme.colorScheme.onSurface,
                actionLabel = if (summary.advancePayments > 0.0) "Edit / 0" else "Edit",
                actionColor = if (summary.advancePayments > 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                isBusy = isBusy,
                showResetIcon = summary.advancePayments > 0.0,
                testTag = "salary_reset_advance_${summary.employee.id}",
                onAction = { onEditCategory(PaymentTransactionType.ADVANCE) }
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            KeyValueRow(
                "Net Salary Payable",
                PayrollCalculator.formatPkr(summary.netSalaryPayable),
                bold = true
            )
            EditableSalaryAmountRow(
                label = "Salary Paid",
                amountText = PayrollCalculator.formatPkr(summary.salaryPaid),
                amountColor = StatusPresentFg,
                actionLabel = if (summary.salaryPaid > 0.0) "Edit / 0" else "Edit",
                actionColor = MaterialTheme.colorScheme.primary,
                isBusy = isBusy,
                testTag = "salary_edit_paid_${summary.employee.id}",
                onAction = { onEditCategory(PaymentTransactionType.SALARY_PAYMENT) }
            )
            KeyValueRow(
                "Remaining Balance",
                PayrollCalculator.formatPkr(summary.remainingBalance),
                valueColor = if (summary.remainingBalance > 0.0) StatusAbsentFg else StatusPresentFg,
                bold = true
            )

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onRecordTransaction,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("salary_pay_advance_${summary.employee.id}"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Filled.AddCard, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Pay / Advance")
                }

                OutlinedButton(
                    onClick = onOpenEditEntries,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("salary_edit_entries_${summary.employee.id}"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.secondary
                    )
                ) {
                    Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(
                        if (employeeTransactionCount > 0) "Edit / 0 ($employeeTransactionCount)"
                        else "Edit / Zero"
                    )
                }
            }

            if (summary.paymentStatus != PaymentStatus.PAID && summary.remainingBalance > 0.01) {
                Button(
                    onClick = onMarkPaid,
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Mark Paid")
                }
            } else if (summary.paymentStatus == PaymentStatus.PAID && summary.salaryPaid <= 0.0) {
                OutlinedButton(
                    onClick = onMarkPending,
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Mark Pending")
                }
            }
        }
    }
}

@Composable
private fun EditableSalaryAmountRow(
    label: String,
    amountText: String,
    amountColor: Color,
    actionLabel: String?,
    actionColor: Color,
    isBusy: Boolean,
    showResetIcon: Boolean = false,
    testTag: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (actionLabel != null) {
                TextButton(
                    enabled = !isBusy,
                    onClick = onAction,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.testTag(testTag)
                ) {
                    Icon(
                        imageVector = if (showResetIcon) Icons.Filled.RestartAlt else Icons.Filled.Edit,
                        contentDescription = null,
                        tint = actionColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.size(3.dp))
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = actionColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Text(
                text = amountText,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                color = amountColor,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private enum class EntryDialogTab { ADD_NEW, EDIT_ZERO }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaymentTransactionDialog(
    summary: EmployeeMonthlyPayrollSummary,
    employeeTransactions: List<PaymentTransaction>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (type: PaymentTransactionType, amountPkr: Double, dateDisplay: String, note: String) -> Unit,
    onEditBasicSalary: () -> Unit = {},
    onEditTotalDeductions: () -> Unit = {},
    onResetCategoryToZero: (PaymentTransactionType) -> Unit,
    onEditTransaction: (PaymentTransaction) -> Unit,
    onDeleteTransaction: (PaymentTransaction) -> Unit
) {
    var activeTab by remember { mutableStateOf(EntryDialogTab.ADD_NEW) }
    var selectedType by remember { mutableStateOf(PaymentTransactionType.SALARY_PAYMENT) }
    var amountText by remember {
        mutableStateOf(
            if (summary.remainingBalance > 0.0) {
                summary.remainingBalance.toString()
            } else ""
        )
    }
    var dateDisplay by remember {
        mutableStateOf(PayrollCalculator.isoToDisplayDate(PayrollCalculator.todayIso()))
    }
    var note by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val availableTypes = if (summary.finalized) {
        listOf(PaymentTransactionType.SALARY_PAYMENT)
    } else {
        PaymentTransactionType.entries
    }

    val currentSelectedTotal = when (selectedType) {
        PaymentTransactionType.ADVANCE -> summary.advancePayments
        PaymentTransactionType.EXTRA_DEDUCTION -> summary.extraDeductions
        PaymentTransactionType.EXTRA_PAYMENT -> summary.extraPayments
        PaymentTransactionType.SALARY_PAYMENT -> summary.salaryPaid
    }

    val nonZeroCategories = listOf(
        PaymentTransactionType.ADVANCE to summary.advancePayments,
        PaymentTransactionType.EXTRA_DEDUCTION to summary.extraDeductions,
        PaymentTransactionType.EXTRA_PAYMENT to summary.extraPayments,
        PaymentTransactionType.SALARY_PAYMENT to summary.salaryPaid
    ).filter { it.second > 0.0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Entry · ${summary.employee.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = activeTab == EntryDialogTab.ADD_NEW,
                        onClick = { activeTab = EntryDialogTab.ADD_NEW },
                        label = { Text("Add New") }
                    )
                    FilterChip(
                        selected = activeTab == EntryDialogTab.EDIT_ZERO,
                        onClick = { activeTab = EntryDialogTab.EDIT_ZERO },
                        label = { Text("Edit / Zero (${employeeTransactions.size})") },
                        modifier = Modifier.testTag("record_dialog_edit_zero_tab")
                    )
                }

                if (activeTab == EntryDialogTab.ADD_NEW) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        availableTypes.forEach { t ->
                            FilterChip(
                                selected = selectedType == t,
                                onClick = {
                                    selectedType = t
                                    if (t != PaymentTransactionType.SALARY_PAYMENT && amountText == summary.remainingBalance.toString()) {
                                        amountText = ""
                                    }
                                },
                                label = { Text(t.label) }
                            )
                        }
                    }

                    if (currentSelectedTotal > 0.0 || employeeTransactions.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Current ${selectedType.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = PayrollCalculator.formatPkr(currentSelectedTotal),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                                        fontWeight = FontWeight.Bold,
                                        color = if (currentSelectedTotal > 0.0) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (currentSelectedTotal > 0.0) {
                                        TextButton(
                                            enabled = !isBusy,
                                            onClick = { onResetCategoryToZero(selectedType) },
                                            contentPadding = PaddingValues(horizontal = 6.dp),
                                            modifier = Modifier.testTag("record_dialog_quick_zero_button")
                                        ) {
                                            Text(
                                                text = "Set to 0",
                                                color = MaterialTheme.colorScheme.error,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                    if (employeeTransactions.isNotEmpty()) {
                                        TextButton(
                                            enabled = !isBusy,
                                            onClick = { activeTab = EntryDialogTab.EDIT_ZERO },
                                            contentPadding = PaddingValues(horizontal = 6.dp)
                                        ) {
                                            Text(
                                                text = "Edit (${employeeTransactions.size})",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it; errorMsg = null },
                        label = { Text("Amount (PKR) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = dateDisplay,
                        onValueChange = { dateDisplay = it; errorMsg = null },
                        label = { Text("Date (DD-MM-YYYY) *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (errorMsg != null) {
                        Text(
                            text = errorMsg!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            val totalDed = PayrollCalculator.round2(summary.totalAttendanceDeductions + summary.extraDeductions)
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Basic Salary: ${PayrollCalculator.formatPkr(summary.monthlyBasicSalary)}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                            fontWeight = FontWeight.Bold
                                        )
                                        TextButton(
                                            enabled = !isBusy,
                                            onClick = onEditBasicSalary,
                                            contentPadding = PaddingValues(horizontal = 6.dp)
                                        ) {
                                            Text("Edit", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Total Deductions: ${PayrollCalculator.formatPkr(totalDed)}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                        TextButton(
                                            enabled = !isBusy,
                                            onClick = onEditTotalDeductions,
                                            contentPadding = PaddingValues(horizontal = 6.dp)
                                        ) {
                                            Text("Edit / 0", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        if (nonZeroCategories.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Quick Set Category to Rs. 0",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            items(nonZeroCategories, key = { "dlg_cat_${it.first.name}" }) { (type, total) ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = type.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = PayrollCalculator.formatPkr(total),
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                                color = MaterialTheme.colorScheme.error,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        OutlinedButton(
                                            enabled = !isBusy,
                                            onClick = { onResetCategoryToZero(type) },
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                contentColor = MaterialTheme.colorScheme.error
                                            )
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

                        if (summary.totalAttendanceDeductions > 0.0) {
                            item {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "Attendance Deduction (${PayrollCalculator.formatPkr(summary.totalAttendanceDeductions)}) comes from ${summary.absentDays} Absent & ${summary.unpaidLeaves} Unpaid Leave days in Daily Attendance.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }

                        item {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                            Text(
                                text = "Saved Entries (${employeeTransactions.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (employeeTransactions.isEmpty()) {
                            item {
                                Text(
                                    text = "No Advance, Extra Deduction, Extra Payment, or Salary entries saved yet for ${summary.employee.name} this month.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 6.dp)
                                )
                            }
                        } else {
                            items(employeeTransactions, key = { "dlg_tx_${it.id}" }) { tx ->
                                TransactionCorrectionRow(
                                    tx = tx,
                                    isBusy = isBusy,
                                    onEdit = { onEditTransaction(tx) },
                                    onDelete = { onDeleteTransaction(tx) }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (activeTab == EntryDialogTab.ADD_NEW) {
                Button(
                    enabled = !isBusy,
                    onClick = {
                        val amount = amountText.trim().toDoubleOrNull()
                        when {
                            amount == null || amount <= 0.0 -> errorMsg = "Enter an amount greater than 0."
                            !PayrollCalculator.isValidDisplayDate(dateDisplay.trim()) -> errorMsg = "Use DD-MM-YYYY date format."
                            else -> onSave(selectedType, amount, dateDisplay.trim(), note.trim())
                        }
                    }
                ) {
                    Text(if (isBusy) "Saving..." else "Save Entry")
                }
            } else {
                Button(onClick = { activeTab = EntryDialogTab.ADD_NEW }) {
                    Text("Add New Entry")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (activeTab == EntryDialogTab.ADD_NEW) "Cancel" else "Close")
            }
        }
    )
}
