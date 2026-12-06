package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.AttendanceRecord
import com.example.domain.AttendanceStatus
import com.example.domain.EmployeeMonthlyPayrollSummary
import com.example.domain.MonthCalendarInfo
import com.example.domain.PaymentTransaction
import com.example.domain.PaymentTransactionType
import com.example.domain.PayrollCalculator
import com.example.domain.PayrollEntry
import com.example.ui.theme.MonoFontFamily

@Composable
fun ResetAdvanceConfirmDialog(
    summary: EmployeeMonthlyPayrollSummary,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmReset: () -> Unit
) = ResetCategoryConfirmDialog(
    summary = summary,
    targetType = PaymentTransactionType.ADVANCE,
    currentTotalPkr = summary.advancePayments,
    isBusy = isBusy,
    onDismiss = onDismiss,
    onConfirmReset = onConfirmReset
)

@Composable
fun ResetCategoryConfirmDialog(
    summary: EmployeeMonthlyPayrollSummary,
    targetType: PaymentTransactionType,
    currentTotalPkr: Double,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmReset: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reset ${targetType.label} to Rs. 0?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${summary.employee.employeeCode} · ${summary.employee.name} (${summary.monthInfo.displayTitle})",
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Current ${targetType.label}: ${PayrollCalculator.formatPkr(currentTotalPkr)}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "This will remove all ${targetType.label} entries for this employee in ${summary.monthInfo.displayTitle} and reset it to Rs. 0.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = onConfirmReset,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("confirm_reset_advance_zero_button")
            ) {
                Text(if (isBusy) "Resetting..." else "Set to Rs. 0")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditPaymentTransactionDialog(
    transaction: PaymentTransaction,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (newType: PaymentTransactionType, newAmountPkr: Double, newDateDisplay: String, newNote: String) -> Unit,
    onDelete: () -> Unit
) {
    var selectedType by remember(transaction.id) { mutableStateOf(transaction.transactionType()) }
    var amountText by remember(transaction.id) {
        val clean = if (transaction.amountPkr % 1.0 == 0.0) {
            transaction.amountPkr.toLong().toString()
        } else {
            transaction.amountPkr.toString()
        }
        mutableStateOf(clean)
    }
    var dateDisplay by remember(transaction.id) { mutableStateOf(transaction.dateDisplay) }
    var note by remember(transaction.id) { mutableStateOf(transaction.note) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Edit ${selectedType.label}",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${transaction.employeeCode} · ${transaction.employeeName}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PaymentTransactionType.entries.forEach { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = { selectedType = t },
                            label = { Text(t.label) }
                        )
                    }
                }
                Text(
                    text = "Enter 0 to remove this entry and set it to Rs. 0.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorMsg = null },
                    label = { Text("Amount (PKR) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_tx_amount_input")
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
                OutlinedButton(
                    enabled = !isBusy,
                    onClick = { amountText = "0"; errorMsg = null },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_tx_set_zero_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Set Amount to Rs. 0 (Remove)")
                }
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
                    val parsed = amountText.trim().toDoubleOrNull()
                    when {
                        parsed == null || parsed < 0.0 -> errorMsg = "Enter 0 or a valid positive amount."
                        parsed > 10_000_000.0 -> errorMsg = "Amount cannot exceed 10,000,000 PKR."
                        parsed > 0.0 && !PayrollCalculator.isValidDisplayDate(dateDisplay.trim()) ->
                            errorMsg = "Use DD-MM-YYYY date format."
                        parsed == 0.0 -> onDelete()
                        else -> onSave(selectedType, parsed, dateDisplay.trim(), note.trim())
                    }
                },
                modifier = Modifier.testTag("save_edited_tx_button")
            ) {
                Text(if (isBusy) "Saving..." else "Save Change")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun DeleteTransactionConfirmDialog(
    transaction: PaymentTransaction,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete ${transaction.transactionType().label}?") },
        text = {
            Text(
                "Remove ${PayrollCalculator.formatPkr(transaction.amountPkr)} (${transaction.dateDisplay}) for ${transaction.employeeName}? Their salary balance will automatically recalculate."
            )
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("confirm_delete_tx_button")
            ) {
                Text(if (isBusy) "Removing..." else "Delete & Recalculate")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private enum class CorrectionFilterTab { ADVANCES, ALL_ENTRIES }

@Composable
fun AdminAdvanceCorrectionDialog(
    monthInfo: MonthCalendarInfo,
    summaries: List<EmployeeMonthlyPayrollSummary>,
    payrollEntries: List<PayrollEntry>,
    transactions: List<PaymentTransaction>,
    isBusy: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onResetAdvancesToZero: (EmployeeMonthlyPayrollSummary, PayrollEntry?, () -> Unit) -> Unit,
    onEditTransaction: (PaymentTransaction) -> Unit,
    onDeleteTransaction: (PaymentTransaction) -> Unit,
    onDismiss: () -> Unit
) {
    var activeTab by remember { mutableStateOf(CorrectionFilterTab.ADVANCES) }
    var resetTarget by remember { mutableStateOf<EmployeeMonthlyPayrollSummary?>(null) }

    val entryMap = remember(payrollEntries) { payrollEntries.associateBy { it.employeeId } }
    val advanceSummaries = remember(summaries) { summaries.filter { it.advancePayments > 0.0 } }
    val advanceTransactions = remember(transactions) {
        transactions.filter { it.transactionType() == PaymentTransactionType.ADVANCE }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Admin Advance & Entry Editor", fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onPreviousMonth) {
                        Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous month")
                    }
                    Text(
                        text = monthInfo.displayTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(onClick = onNextMonth) {
                        Icon(Icons.Filled.ChevronRight, contentDescription = "Next month")
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = activeTab == CorrectionFilterTab.ADVANCES,
                        onClick = { activeTab = CorrectionFilterTab.ADVANCES },
                        label = { Text("Advances (${advanceSummaries.size})") }
                    )
                    FilterChip(
                        selected = activeTab == CorrectionFilterTab.ALL_ENTRIES,
                        onClick = { activeTab = CorrectionFilterTab.ALL_ENTRIES },
                        label = { Text("All Entries (${transactions.size})") }
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activeTab == CorrectionFilterTab.ADVANCES) {
                        if (advanceSummaries.isEmpty() && advanceTransactions.isEmpty()) {
                            item {
                                Text(
                                    text = "No Advances recorded for ${monthInfo.displayTitle}. Use arrows above to check another month.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )
                            }
                        } else {
                            items(advanceSummaries, key = { "adv_sum_${it.employee.id}" }) { summary ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${summary.employee.employeeCode} · ${summary.employee.name}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Total Advance: ${PayrollCalculator.formatPkr(summary.advancePayments)}",
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                                color = MaterialTheme.colorScheme.error,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        OutlinedButton(
                                            enabled = !isBusy,
                                            onClick = { resetTarget = summary },
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                contentColor = MaterialTheme.colorScheme.error
                                            )
                                        ) {
                                            Text("Reset to 0")
                                        }
                                    }
                                }
                            }
                            if (advanceTransactions.isNotEmpty()) {
                                item {
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                    Text(
                                        text = "Individual Advance Entries",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                items(advanceTransactions, key = { "adv_tx_${it.id}" }) { tx ->
                                    TransactionCorrectionRow(
                                        tx = tx,
                                        isBusy = isBusy,
                                        onEdit = { onEditTransaction(tx) },
                                        onDelete = { onDeleteTransaction(tx) }
                                    )
                                }
                            }
                        }
                    } else {
                        if (transactions.isEmpty()) {
                            item {
                                Text(
                                    text = "No payment or advance transactions for ${monthInfo.displayTitle}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )
                            }
                        } else {
                            items(transactions, key = { "all_tx_${it.id}" }) { tx ->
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
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )

    val pendingReset = resetTarget
    if (pendingReset != null) {
        ResetAdvanceConfirmDialog(
            summary = pendingReset,
            isBusy = isBusy,
            onDismiss = { resetTarget = null },
            onConfirmReset = {
                onResetAdvancesToZero(pendingReset, entryMap[pendingReset.employee.id]) {
                    resetTarget = null
                }
            }
        )
    }
}

@Composable
fun TransactionCorrectionRow(
    tx: PaymentTransaction,
    isBusy: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${tx.employeeCode} · ${tx.employeeName}",
                    style = MaterialTheme.typography.labelLarge,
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
                Text(
                    text = PayrollCalculator.formatPkr(tx.amountPkr),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(enabled = !isBusy, onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Edit amount",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(enabled = !isBusy, onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete entry",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
fun EmployeeTransactionsEditorDialog(
    summary: EmployeeMonthlyPayrollSummary,
    employeeTransactions: List<PaymentTransaction>,
    isBusy: Boolean,
    onAddNewEntry: () -> Unit,
    onEditBasicSalary: () -> Unit = {},
    onEditTotalDeductions: () -> Unit = {},
    onEditAttendance: () -> Unit = {},
    onEditCategory: (PaymentTransactionType) -> Unit = {},
    onResetCategoryToZero: (PaymentTransactionType) -> Unit,
    onEditTransaction: (PaymentTransaction) -> Unit,
    onDeleteTransaction: (PaymentTransaction) -> Unit,
    onDismiss: () -> Unit
) {
    var pendingCategoryReset by remember { mutableStateOf<Pair<PaymentTransactionType, Double>?>(null) }

    val totalDeductions = PayrollCalculator.round2(summary.totalAttendanceDeductions + summary.extraDeductions)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Edit / Zero · ${summary.employee.name}",
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${summary.employee.employeeCode} · ${summary.monthInfo.displayTitle}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(
                        text = "Edit Salary, Deductions & Payments",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                item {
                    QuickEditFieldRow(
                        label = "Monthly Basic Salary",
                        valueText = PayrollCalculator.formatPkr(summary.monthlyBasicSalary),
                        isBusy = isBusy,
                        showZero = false,
                        onEdit = onEditBasicSalary
                    )
                }
                item {
                    QuickEditFieldRow(
                        label = "Total Deductions (Att + Extra)",
                        valueText = PayrollCalculator.formatPkr(totalDeductions),
                        isBusy = isBusy,
                        showZero = false,
                        onEdit = onEditTotalDeductions
                    )
                }
                item {
                    QuickEditFieldRow(
                        label = "Attendance (P:${summary.presentDays} A:${summary.absentDays} PL:${summary.paidLeaves} UL:${summary.unpaidLeaves})",
                        valueText = "${summary.absentDays + summary.unpaidLeaves} unpaid",
                        isBusy = isBusy,
                        showZero = false,
                        onEdit = onEditAttendance
                    )
                }
                item {
                    QuickEditFieldRow(
                        label = "Advance Payments",
                        valueText = PayrollCalculator.formatPkr(summary.advancePayments),
                        isBusy = isBusy,
                        showZero = summary.advancePayments > 0.0,
                        onEdit = { onEditCategory(PaymentTransactionType.ADVANCE) },
                        onZero = { pendingCategoryReset = PaymentTransactionType.ADVANCE to summary.advancePayments }
                    )
                }
                item {
                    QuickEditFieldRow(
                        label = "Extra Payments / Bonus",
                        valueText = PayrollCalculator.formatPkr(summary.extraPayments),
                        isBusy = isBusy,
                        showZero = summary.extraPayments > 0.0,
                        onEdit = { onEditCategory(PaymentTransactionType.EXTRA_PAYMENT) },
                        onZero = { pendingCategoryReset = PaymentTransactionType.EXTRA_PAYMENT to summary.extraPayments }
                    )
                }
                item {
                    QuickEditFieldRow(
                        label = "Salary Paid",
                        valueText = PayrollCalculator.formatPkr(summary.salaryPaid),
                        isBusy = isBusy,
                        showZero = summary.salaryPaid > 0.0,
                        onEdit = { onEditCategory(PaymentTransactionType.SALARY_PAYMENT) },
                        onZero = { pendingCategoryReset = PaymentTransactionType.SALARY_PAYMENT to summary.salaryPaid }
                    )
                }

                item {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    Text(
                        text = "Saved Payment / Advance Entries (${employeeTransactions.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (employeeTransactions.isEmpty()) {
                    item {
                        Text(
                            text = "No individual transaction entries saved yet for ${summary.employee.name} in ${summary.monthInfo.displayTitle}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                } else {
                    items(employeeTransactions, key = { "emp_tx_${it.id}" }) { tx ->
                        TransactionCorrectionRow(
                            tx = tx,
                            isBusy = isBusy,
                            onEdit = { onEditTransaction(tx) },
                            onDelete = { onDeleteTransaction(tx) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onAddNewEntry,
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Filled.AddCard, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("Add New")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )

    val resetCandidate = pendingCategoryReset
    if (resetCandidate != null) {
        ResetCategoryConfirmDialog(
            summary = summary,
            targetType = resetCandidate.first,
            currentTotalPkr = resetCandidate.second,
            isBusy = isBusy,
            onDismiss = { pendingCategoryReset = null },
            onConfirmReset = {
                onResetCategoryToZero(resetCandidate.first)
                pendingCategoryReset = null
            }
        )
    }
}

@Composable
private fun QuickEditFieldRow(
    label: String,
    valueText: String,
    isBusy: Boolean,
    showZero: Boolean,
    onEdit: () -> Unit,
    onZero: () -> Unit = {}
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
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
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showZero) {
                    TextButton(enabled = !isBusy, onClick = onZero) {
                        Text(
                            text = "Set 0",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                OutlinedButton(
                    enabled = !isBusy,
                    onClick = onEdit,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("Edit", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
fun EditBasicSalaryDialog(
    summary: EmployeeMonthlyPayrollSummary,
    isBusy: Boolean,
    onSave: (newBasicSalaryPkr: Double) -> Unit,
    onDismiss: () -> Unit
) {
    val initial = remember(summary.employee.id, summary.monthlyBasicSalary) {
        if (summary.monthlyBasicSalary % 1.0 == 0.0) {
            summary.monthlyBasicSalary.toLong().toString()
        } else {
            summary.monthlyBasicSalary.toString()
        }
    }
    var salaryText by remember(initial) { mutableStateOf(initial) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val previewAmount = salaryText.trim().toDoubleOrNull()
    val previewDaily = if (previewAmount != null && previewAmount >= 0.0) {
        PayrollCalculator.calculateDailySalary(previewAmount, summary.monthInfo.totalWorkingDays)
    } else null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Basic Salary · ${summary.employee.name}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${summary.employee.employeeCode} · ${summary.monthInfo.displayTitle}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = salaryText,
                    onValueChange = { salaryText = it; errorMsg = null },
                    label = { Text("Monthly Basic Salary (PKR) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_basic_salary_input")
                )
                if (previewDaily != null) {
                    Text(
                        text = "New Daily Rate (${summary.monthInfo.totalWorkingDays} working days): ${PayrollCalculator.formatPkr(previewDaily)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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
                    val parsed = salaryText.trim().toDoubleOrNull()
                    when {
                        parsed == null || parsed < 0.0 -> errorMsg = "Enter 0 or a valid positive salary."
                        parsed > 10_000_000.0 -> errorMsg = "Salary cannot exceed 10,000,000 PKR."
                        else -> onSave(parsed)
                    }
                },
                modifier = Modifier.testTag("save_basic_salary_button")
            ) {
                Text(if (isBusy) "Saving..." else "Save Salary")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun EditTotalDeductionsDialog(
    summary: EmployeeMonthlyPayrollSummary,
    employeeAttendance: List<AttendanceRecord>,
    isBusy: Boolean,
    onSaveTotalDeductions: (newTotalDeductionsPkr: Double) -> Unit,
    onChangeAttendanceStatus: (record: AttendanceRecord, newStatus: AttendanceStatus) -> Unit,
    onDismiss: () -> Unit
) {
    val currentTotal = remember(summary.totalAttendanceDeductions, summary.extraDeductions) {
        PayrollCalculator.round2(summary.totalAttendanceDeductions + summary.extraDeductions)
    }
    var amountText by remember(summary.employee.id, currentTotal) {
        mutableStateOf(
            if (currentTotal % 1.0 == 0.0) currentTotal.toLong().toString() else currentTotal.toString()
        )
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val deductibleRecords = remember(employeeAttendance) {
        employeeAttendance
            .filter {
                !PayrollCalculator.isFriday(it.dateIso) &&
                    (it.attendanceStatus() == AttendanceStatus.ABSENT ||
                        it.attendanceStatus() == AttendanceStatus.UNPAID_LEAVE)
            }
            .sortedByDescending { it.dateIso }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Total Deductions · ${summary.employee.name}", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Deduction Breakdown",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Attendance (${summary.absentDays} Absent, ${summary.unpaidLeaves} Unpaid Leave): ${PayrollCalculator.formatPkr(summary.totalAttendanceDeductions)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Extra Deductions: ${PayrollCalculator.formatPkr(summary.extraDeductions)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Current Total: ${PayrollCalculator.formatPkr(currentTotal)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it; errorMsg = null },
                        label = { Text("Total Deductions Amount (PKR) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_total_deductions_input")
                    )
                }

                item {
                    OutlinedButton(
                        enabled = !isBusy,
                        onClick = { onSaveTotalDeductions(0.0) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("zero_total_deductions_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Set Total Deductions to Rs. 0")
                    }
                }

                if (errorMsg != null) {
                    item {
                        Text(
                            text = errorMsg!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                if (!summary.finalized && deductibleRecords.isNotEmpty()) {
                    item {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        Text(
                            text = "Absent / Unpaid Leave Dates (${deductibleRecords.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    items(deductibleRecords, key = { "ded_rec_${it.id}" }) { rec ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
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
                                        text = "${PayrollCalculator.isoToDisplayDate(rec.dateIso)} · ${rec.attendanceStatus().label}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "-${PayrollCalculator.formatPkr(summary.dailySalary)}/day",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                TextButton(
                                    enabled = !isBusy,
                                    onClick = { onChangeAttendanceStatus(rec, AttendanceStatus.PAID_LEAVE) }
                                ) {
                                    Text("Make Paid Leave", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    val parsed = amountText.trim().toDoubleOrNull()
                    when {
                        parsed == null || parsed < 0.0 -> errorMsg = "Enter 0 or a valid positive amount."
                        parsed > 10_000_000.0 -> errorMsg = "Amount cannot exceed 10,000,000 PKR."
                        else -> onSaveTotalDeductions(parsed)
                    }
                },
                modifier = Modifier.testTag("save_total_deductions_button")
            ) {
                Text(if (isBusy) "Saving..." else "Save Deductions")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun EditCategoryTotalDialog(
    summary: EmployeeMonthlyPayrollSummary,
    targetType: PaymentTransactionType,
    currentTotalPkr: Double,
    categoryTransactions: List<PaymentTransaction>,
    isBusy: Boolean,
    onSaveTotal: (Double) -> Unit,
    onEditTransaction: (PaymentTransaction) -> Unit,
    onDeleteTransaction: (PaymentTransaction) -> Unit,
    onDismiss: () -> Unit
) {
    var amountText by remember(summary.employee.id, targetType, currentTotalPkr) {
        mutableStateOf(
            if (currentTotalPkr % 1.0 == 0.0) currentTotalPkr.toLong().toString() else currentTotalPkr.toString()
        )
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit ${targetType.label} · ${summary.employee.name}", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(
                        text = "Current ${targetType.label}: ${PayrollCalculator.formatPkr(currentTotalPkr)}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                item {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it; errorMsg = null },
                        label = { Text("New ${targetType.label} Total (PKR) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_category_total_input")
                    )
                }
                if (currentTotalPkr > 0.0) {
                    item {
                        OutlinedButton(
                            enabled = !isBusy,
                            onClick = { onSaveTotal(0.0) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("zero_category_total_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Set ${targetType.label} to Rs. 0")
                        }
                    }
                }
                if (errorMsg != null) {
                    item {
                        Text(
                            text = errorMsg!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                if (categoryTransactions.isNotEmpty()) {
                    item {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        Text(
                            text = "Individual ${targetType.label} Entries (${categoryTransactions.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    items(categoryTransactions, key = { "cat_tx_${it.id}" }) { tx ->
                        TransactionCorrectionRow(
                            tx = tx,
                            isBusy = isBusy,
                            onEdit = { onEditTransaction(tx) },
                            onDelete = { onDeleteTransaction(tx) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    val parsed = amountText.trim().toDoubleOrNull()
                    when {
                        parsed == null || parsed < 0.0 -> errorMsg = "Enter 0 or a valid positive amount."
                        parsed > 10_000_000.0 -> errorMsg = "Amount cannot exceed 10,000,000 PKR."
                        else -> onSaveTotal(parsed)
                    }
                },
                modifier = Modifier.testTag("save_category_total_button")
            ) {
                Text(if (isBusy) "Saving..." else "Save Amount")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditEmployeeAttendanceMonthDialog(
    summary: EmployeeMonthlyPayrollSummary,
    employeeAttendance: List<AttendanceRecord>,
    isBusy: Boolean,
    onUpdateDay: (dateIso: String, newStatus: AttendanceStatus, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    val markedRecords = remember(employeeAttendance) {
        employeeAttendance
            .filter { !PayrollCalculator.isFriday(it.dateIso) }
            .sortedByDescending { it.dateIso }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Edit Attendance · ${summary.employee.name}", fontWeight = FontWeight.Bold)
                Text(
                    text = "${summary.monthInfo.displayTitle} · P:${summary.presentDays}  A:${summary.absentDays}  PL:${summary.paidLeaves}  UL:${summary.unpaidLeaves}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (markedRecords.isEmpty()) {
                    item {
                        Text(
                            text = "No working-day attendance records marked yet for ${summary.employee.name} in ${summary.monthInfo.displayTitle}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(markedRecords, key = { "att_edit_${it.id}" }) { rec ->
                        val curStatus = rec.attendanceStatus()
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = PayrollCalculator.isoToDisplayDate(rec.dateIso),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    AttendanceStatus.entries.forEach { st ->
                                        FilterChip(
                                            selected = curStatus == st,
                                            enabled = !isBusy,
                                            onClick = {
                                                if (curStatus != st) {
                                                    onUpdateDay(rec.dateIso, st, rec.note)
                                                }
                                            },
                                            label = { Text(st.label) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}


