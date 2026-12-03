package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.EmployeeMonthlyPayrollSummary
import com.example.domain.MonthCalendarInfo
import com.example.domain.PaymentStatus
import com.example.domain.PaymentTransaction
import com.example.domain.PaymentTransactionType
import com.example.domain.PayrollCalculator
import com.example.domain.PayrollEntry
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KeyValueRow
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.PaymentStatusBadge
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
    onFinalizeMonth: () -> Unit,
    onUnlockMonth: () -> Unit
) {
    var activeTab by remember { mutableStateOf(SalaryTab.PAYROLL) }
    var selectedForTx by remember { mutableStateOf<EmployeeMonthlyPayrollSummary?>(null) }
    var showLockConfirm by remember { mutableStateOf(false) }

    val entryMap = remember(payrollEntries) { payrollEntries.associateBy { it.employeeId } }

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
                    EmployeeSalaryCard(
                        summary = summary,
                        isBusy = isBusy,
                        onRecordTransaction = { selectedForTx = summary },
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
                            Text(
                                text = PayrollCalculator.formatPkr(tx.amountPkr),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }

    val txTarget = selectedForTx
    if (txTarget != null) {
        PaymentTransactionDialog(
            summary = txTarget,
            isBusy = isBusy,
            onDismiss = { selectedForTx = null },
            onSave = { type, amount, dateDisplay, note ->
                onRecordTransaction(
                    txTarget,
                    type,
                    amount,
                    dateDisplay,
                    note,
                    entryMap[txTarget.employee.id]
                ) {
                    selectedForTx = null
                }
            }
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
}

@Composable
private fun EmployeeSalaryCard(
    summary: EmployeeMonthlyPayrollSummary,
    isBusy: Boolean,
    onRecordTransaction: () -> Unit,
    onMarkPaid: () -> Unit,
    onMarkPending: () -> Unit
) {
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

            KeyValueRow("Monthly Basic Salary", PayrollCalculator.formatPkr(summary.monthlyBasicSalary))
            KeyValueRow("Total Calendar Days", "${summary.monthInfo.totalCalendarDays}")
            KeyValueRow("Total Fridays (Paid Holiday)", "${summary.monthInfo.totalFridays}")
            KeyValueRow("Total Working Days", "${summary.monthInfo.totalWorkingDays}")
            KeyValueRow("Present Days", "${summary.presentDays}")
            KeyValueRow("Absent Days", "${summary.absentDays}")
            KeyValueRow("Paid Leaves", "${summary.paidLeaves}")
            KeyValueRow("Unpaid Leaves", "${summary.unpaidLeaves}")
            KeyValueRow("Daily Salary Rate", PayrollCalculator.formatPkr(summary.dailySalary))
            KeyValueRow(
                "Total Deductions",
                PayrollCalculator.formatPkr(summary.totalAttendanceDeductions + summary.extraDeductions),
                valueColor = StatusAbsentFg
            )
            if (summary.extraPayments > 0.0) {
                KeyValueRow(
                    "Extra Payments / Bonus",
                    "+${PayrollCalculator.formatPkr(summary.extraPayments)}",
                    valueColor = StatusPresentFg
                )
            }
            KeyValueRow(
                "Advance Payments",
                PayrollCalculator.formatPkr(summary.advancePayments)
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            KeyValueRow(
                "Net Salary Payable",
                PayrollCalculator.formatPkr(summary.netSalaryPayable),
                bold = true
            )
            KeyValueRow(
                "Salary Paid",
                PayrollCalculator.formatPkr(summary.salaryPaid),
                valueColor = StatusPresentFg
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
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Filled.AddCard, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Pay / Advance")
                }

                if (summary.paymentStatus != PaymentStatus.PAID && summary.remainingBalance > 0.01) {
                    Button(
                        onClick = onMarkPaid,
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f),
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
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Mark Pending")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaymentTransactionDialog(
    summary: EmployeeMonthlyPayrollSummary,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (type: PaymentTransactionType, amountPkr: Double, dateDisplay: String, note: String) -> Unit
) {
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Entry · ${summary.employee.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
            }
        },
        confirmButton = {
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
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
