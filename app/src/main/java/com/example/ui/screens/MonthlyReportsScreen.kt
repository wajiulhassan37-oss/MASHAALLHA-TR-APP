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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.AttendanceRecord
import com.example.domain.Employee
import com.example.domain.EmployeeMonthlyPayrollSummary
import com.example.domain.MonthCalendarInfo
import com.example.domain.PayrollCalculator
import com.example.export.ReportExporter
import com.example.ui.components.MonthSelectorBar
import com.example.ui.theme.MonoFontFamily
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlyReportsScreen(
    companyName: String,
    monthInfo: MonthCalendarInfo,
    isMonthLocked: Boolean,
    selectedDateIso: String,
    employees: List<Employee>,
    monthAttendance: List<AttendanceRecord>,
    summaries: List<EmployeeMonthlyPayrollSummary>,
    isManagerMode: Boolean = false,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var previewTitle by remember { mutableStateOf<String?>(null) }
    var previewLines by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingSaveFile by remember { mutableStateOf<File?>(null) }

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val fileToCopy = pendingSaveFile
        if (uri != null && fileToCopy != null && fileToCopy.exists()) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    fileToCopy.inputStream().use { input ->
                        input.copyTo(out)
                    }
                }
                onMessage("Saved ${fileToCopy.name}")
            } catch (e: Exception) {
                onMessage("Save failed: ${e.localizedMessage}")
            }
        }
        pendingSaveFile = null
    }

    var selectedEmpId by remember(summaries) {
        mutableStateOf(summaries.firstOrNull()?.employee?.id.orEmpty())
    }
    var empMenuExpanded by remember { mutableStateOf(false) }
    val selectedSummary = summaries.firstOrNull { it.employee.id == selectedEmpId } ?: summaries.firstOrNull()

    fun handlePdf(fileName: String, title: String, subtitle: String, lines: List<String>, saveOnly: Boolean) {
        val file = ReportExporter.generatePdfReport(context, fileName, title, subtitle, lines)
        if (saveOnly) {
            pendingSaveFile = file
            saveDocumentLauncher.launch(fileName)
        } else {
            ReportExporter.shareFile(context, file, "application/pdf", title)
        }
    }

    fun handleCsv(fileName: String, title: String, csvContent: String, saveOnly: Boolean) {
        val file = ReportExporter.writeTextFile(context, fileName, csvContent)
        if (saveOnly) {
            pendingSaveFile = file
            saveDocumentLauncher.launch(fileName)
        } else {
            ReportExporter.shareFile(context, file, "text/csv", title)
        }
    }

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

        // 1. Daily Attendance Report
        item {
            val dateDisplay = PayrollCalculator.isoToDisplayDate(selectedDateIso)
            ReportCard(
                title = "Daily Attendance Report",
                subtitle = "Date: $dateDisplay (${if (PayrollCalculator.isFriday(selectedDateIso)) "Friday Paid Holiday" else "Working Day"})",
                onPreview = {
                    previewTitle = "Daily Attendance ($dateDisplay)"
                    previewLines = ReportExporter.buildDailyAttendancePdfLines(selectedDateIso, employees, monthAttendance)
                },
                onSharePdf = {
                    handlePdf(
                        fileName = "Daily_Attendance_$dateDisplay.pdf",
                        title = "$companyName - Daily Attendance",
                        subtitle = "Date: $dateDisplay",
                        lines = ReportExporter.buildDailyAttendancePdfLines(selectedDateIso, employees, monthAttendance),
                        saveOnly = false
                    )
                },
                onSavePdf = {
                    handlePdf(
                        fileName = "Daily_Attendance_$dateDisplay.pdf",
                        title = "$companyName - Daily Attendance",
                        subtitle = "Date: $dateDisplay",
                        lines = ReportExporter.buildDailyAttendancePdfLines(selectedDateIso, employees, monthAttendance),
                        saveOnly = true
                    )
                },
                onShareCsv = {
                    handleCsv(
                        fileName = "Daily_Attendance_$dateDisplay.csv",
                        title = "Daily Attendance ($dateDisplay)",
                        csvContent = ReportExporter.buildDailyAttendanceCsv(companyName, selectedDateIso, employees, monthAttendance),
                        saveOnly = false
                    )
                },
                onSaveCsv = {
                    handleCsv(
                        fileName = "Daily_Attendance_$dateDisplay.csv",
                        title = "Daily Attendance ($dateDisplay)",
                        csvContent = ReportExporter.buildDailyAttendanceCsv(companyName, selectedDateIso, employees, monthAttendance),
                        saveOnly = true
                    )
                }
            )
        }

        // 2. Monthly Attendance Report
        item {
            ReportCard(
                title = "Monthly Attendance Report",
                subtitle = "${monthInfo.displayTitle} · ${monthInfo.totalWorkingDays} Working Days (${monthInfo.totalFridays} Fridays Paid)",
                onPreview = {
                    previewTitle = "Monthly Attendance (${monthInfo.displayTitle})"
                    previewLines = ReportExporter.buildMonthlyAttendancePdfLines(summaries)
                },
                onSharePdf = {
                    handlePdf(
                        fileName = "Monthly_Attendance_${monthInfo.monthKey}.pdf",
                        title = "$companyName - Monthly Attendance",
                        subtitle = "${monthInfo.displayTitle} | Work Days: ${monthInfo.totalWorkingDays} | Fridays: ${monthInfo.totalFridays}",
                        lines = ReportExporter.buildMonthlyAttendancePdfLines(summaries),
                        saveOnly = false
                    )
                },
                onSavePdf = {
                    handlePdf(
                        fileName = "Monthly_Attendance_${monthInfo.monthKey}.pdf",
                        title = "$companyName - Monthly Attendance",
                        subtitle = "${monthInfo.displayTitle} | Work Days: ${monthInfo.totalWorkingDays} | Fridays: ${monthInfo.totalFridays}",
                        lines = ReportExporter.buildMonthlyAttendancePdfLines(summaries),
                        saveOnly = true
                    )
                },
                onShareCsv = {
                    handleCsv(
                        fileName = "Monthly_Attendance_${monthInfo.monthKey}.csv",
                        title = "Monthly Attendance (${monthInfo.displayTitle})",
                        csvContent = ReportExporter.buildMonthlyAttendanceCsv(companyName, monthInfo, summaries),
                        saveOnly = false
                    )
                },
                onSaveCsv = {
                    handleCsv(
                        fileName = "Monthly_Attendance_${monthInfo.monthKey}.csv",
                        title = "Monthly Attendance (${monthInfo.displayTitle})",
                        csvContent = ReportExporter.buildMonthlyAttendanceCsv(companyName, monthInfo, summaries),
                        saveOnly = true
                    )
                }
            )
        }

        if (!isManagerMode) {
            // 3. Individual Employee Salary Report (Admin only)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Individual Employee Salary Report",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        if (summaries.isNotEmpty()) {
                            ExposedDropdownMenuBox(
                                expanded = empMenuExpanded,
                                onExpandedChange = { empMenuExpanded = !empMenuExpanded }
                            ) {
                                OutlinedTextField(
                                    value = selectedSummary?.let { "${it.employee.employeeCode} · ${it.employee.name}" } ?: "Select Employee",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Employee") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = empMenuExpanded) },
                                    modifier = Modifier
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                        .fillMaxWidth()
                                )
                                ExposedDropdownMenu(
                                    expanded = empMenuExpanded,
                                    onDismissRequest = { empMenuExpanded = false }
                                ) {
                                    summaries.forEach { s ->
                                        DropdownMenuItem(
                                            text = { Text("${s.employee.employeeCode} · ${s.employee.name}") },
                                            onClick = {
                                                selectedEmpId = s.employee.id
                                                empMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if (selectedSummary != null) {
                            val s = selectedSummary
                            ReportActionButtons(
                                onPreview = {
                                    previewTitle = "Salary Slip · ${s.employee.name}"
                                    previewLines = ReportExporter.buildIndividualSalaryPdfLines(s)
                                },
                                onSharePdf = {
                                    handlePdf(
                                        fileName = "Salary_${s.employee.employeeCode}_${monthInfo.monthKey}.pdf",
                                        title = "$companyName - Salary Slip",
                                        subtitle = "${s.employee.employeeCode} ${s.employee.name} · ${monthInfo.displayTitle}",
                                        lines = ReportExporter.buildIndividualSalaryPdfLines(s),
                                        saveOnly = false
                                    )
                                },
                                onSavePdf = {
                                    handlePdf(
                                        fileName = "Salary_${s.employee.employeeCode}_${monthInfo.monthKey}.pdf",
                                        title = "$companyName - Salary Slip",
                                        subtitle = "${s.employee.employeeCode} ${s.employee.name} · ${monthInfo.displayTitle}",
                                        lines = ReportExporter.buildIndividualSalaryPdfLines(s),
                                        saveOnly = true
                                    )
                                },
                                onShareCsv = {
                                    handleCsv(
                                        fileName = "Salary_${s.employee.employeeCode}_${monthInfo.monthKey}.csv",
                                        title = "Salary Slip ${s.employee.name}",
                                        csvContent = ReportExporter.buildIndividualSalaryCsv(companyName, s),
                                        saveOnly = false
                                    )
                                },
                                onSaveCsv = {
                                    handleCsv(
                                        fileName = "Salary_${s.employee.employeeCode}_${monthInfo.monthKey}.csv",
                                        title = "Salary Slip ${s.employee.name}",
                                        csvContent = ReportExporter.buildIndividualSalaryCsv(companyName, s),
                                        saveOnly = true
                                    )
                                }
                            )
                        } else {
                            Text(
                                text = "No employees available for ${monthInfo.displayTitle}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 4. Complete Monthly Payroll Report (Admin only)
            item {
                ReportCard(
                    title = "Complete Monthly Payroll Report",
                    subtitle = "Full PKR payroll summary for ${monthInfo.displayTitle}",
                    onPreview = {
                        previewTitle = "Monthly Payroll (${monthInfo.displayTitle})"
                        previewLines = ReportExporter.buildMonthlyPayrollPdfLines(summaries)
                    },
                    onSharePdf = {
                        handlePdf(
                            fileName = "Monthly_Payroll_${monthInfo.monthKey}.pdf",
                            title = "$companyName - Monthly Payroll",
                            subtitle = "${monthInfo.displayTitle} | Work Days: ${monthInfo.totalWorkingDays} | Fridays: ${monthInfo.totalFridays}",
                            lines = ReportExporter.buildMonthlyPayrollPdfLines(summaries),
                            saveOnly = false
                        )
                    },
                    onSavePdf = {
                        handlePdf(
                            fileName = "Monthly_Payroll_${monthInfo.monthKey}.pdf",
                            title = "$companyName - Monthly Payroll",
                            subtitle = "${monthInfo.displayTitle} | Work Days: ${monthInfo.totalWorkingDays} | Fridays: ${monthInfo.totalFridays}",
                            lines = ReportExporter.buildMonthlyPayrollPdfLines(summaries),
                            saveOnly = true
                        )
                    },
                    onShareCsv = {
                        handleCsv(
                            fileName = "Monthly_Payroll_${monthInfo.monthKey}.csv",
                            title = "Monthly Payroll (${monthInfo.displayTitle})",
                            csvContent = ReportExporter.buildMonthlyPayrollCsv(companyName, monthInfo, summaries),
                            saveOnly = false
                        )
                    },
                    onSaveCsv = {
                        handleCsv(
                            fileName = "Monthly_Payroll_${monthInfo.monthKey}.csv",
                            title = "Monthly Payroll (${monthInfo.displayTitle})",
                            csvContent = ReportExporter.buildMonthlyPayrollCsv(companyName, monthInfo, summaries),
                            saveOnly = true
                        )
                    }
                )
            }
        }
    }

    if (previewTitle != null) {
        AlertDialog(
            onDismissRequest = { previewTitle = null },
            title = { Text(previewTitle!!) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    previewLines.forEach { line ->
                        Text(
                            text = if (line == "---") "--------------------------------" else line,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { previewTitle = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ReportCard(
    title: String,
    subtitle: String,
    onPreview: () -> Unit,
    onSharePdf: () -> Unit,
    onSavePdf: () -> Unit,
    onShareCsv: () -> Unit,
    onSaveCsv: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Assessment,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            ReportActionButtons(
                onPreview = onPreview,
                onSharePdf = onSharePdf,
                onSavePdf = onSavePdf,
                onShareCsv = onShareCsv,
                onSaveCsv = onSaveCsv
            )
        }
    }
}

@Composable
private fun ReportActionButtons(
    onPreview: () -> Unit,
    onSharePdf: () -> Unit,
    onSavePdf: () -> Unit,
    onShareCsv: () -> Unit,
    onSaveCsv: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = onPreview,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.size(6.dp))
            Text("Preview Report")
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onSavePdf,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(4.dp))
                Text("Save PDF")
            }
            OutlinedButton(
                onClick = onSharePdf,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(4.dp))
                Text("Share PDF")
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onSaveCsv,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(4.dp))
                Text("Save Excel")
            }
            OutlinedButton(
                onClick = onShareCsv,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(4.dp))
                Text("Share Excel")
            }
        }
    }
}
