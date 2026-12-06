package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.domain.AttendanceRecord
import com.example.domain.Employee
import com.example.domain.EmployeeMonthlyPayrollSummary
import com.example.domain.MonthCalendarInfo
import com.example.domain.PayrollCalculator
import java.io.File
import java.io.FileOutputStream

object ReportExporter {

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun buildDailyAttendanceCsv(
        companyName: String,
        dateIso: String,
        employees: List<Employee>,
        records: List<AttendanceRecord>
    ): String {
        val sb = StringBuilder("\uFEFF")
        val displayDate = PayrollCalculator.isoToDisplayDate(dateIso)
        val isFri = PayrollCalculator.isFriday(dateIso)
        sb.appendLine("\"$companyName - Daily Attendance Report\"")
        sb.appendLine("\"Date\",\"$displayDate\",\"Weekly Holiday\",\"${if (isFri) "Friday (Paid Holiday)" else "Working Day"}\"")
        sb.appendLine()
        sb.appendLine("Employee ID,Employee Name,Status,Remarks")
        val map = records.filter { it.dateIso == dateIso }.associateBy { it.employeeId }
        val activeOrMarked = employees.filter { it.active || map.containsKey(it.id) }
        for (emp in activeOrMarked) {
            val statusLabel = if (isFri) {
                "Friday Paid Holiday"
            } else {
                map[emp.id]?.attendanceStatus()?.label ?: "Not Marked"
            }
            val note = map[emp.id]?.note.orEmpty().replace("\"", "\"\"")
            sb.appendLine("\"${emp.employeeCode}\",\"${emp.name.replace("\"", "\"\"")}\",\"$statusLabel\",\"$note\"")
        }
        return sb.toString()
    }

    fun buildMonthlyAttendanceCsv(
        companyName: String,
        monthInfo: MonthCalendarInfo,
        summaries: List<EmployeeMonthlyPayrollSummary>
    ): String {
        val sb = StringBuilder("\uFEFF")
        sb.appendLine("\"$companyName - Monthly Attendance Report\"")
        sb.appendLine("\"Month\",\"${monthInfo.displayTitle}\",\"Calendar Days\",${monthInfo.totalCalendarDays},\"Fridays (Paid)\",${monthInfo.totalFridays},\"Working Days\",${monthInfo.totalWorkingDays}")
        sb.appendLine()
        sb.appendLine("Employee ID,Employee Name,Working Days,Fridays (Paid),Present,Absent,Paid Leaves,Unpaid Leaves")
        for (s in summaries) {
            sb.appendLine(
                "\"${s.employee.employeeCode}\",\"${s.employee.name.replace("\"", "\"\"")}\"," +
                    "${s.monthInfo.totalWorkingDays},${s.monthInfo.totalFridays}," +
                    "${s.presentDays},${s.absentDays},${s.paidLeaves},${s.unpaidLeaves}"
            )
        }
        return sb.toString()
    }

    fun buildMonthlyPayrollCsv(
        companyName: String,
        monthInfo: MonthCalendarInfo,
        summaries: List<EmployeeMonthlyPayrollSummary>
    ): String {
        val sb = StringBuilder("\uFEFF")
        sb.appendLine("\"$companyName - Monthly Payroll Report (PKR)\"")
        sb.appendLine("\"Month\",\"${monthInfo.displayTitle}\",\"Calendar Days\",${monthInfo.totalCalendarDays},\"Fridays (Paid)\",${monthInfo.totalFridays},\"Working Days\",${monthInfo.totalWorkingDays}")
        sb.appendLine()
        sb.appendLine(
            "Employee ID,Employee Name,Basic Salary (PKR),Calendar Days,Fridays,Working Days," +
                "Present,Absent,Paid Leaves,Unpaid Leaves,Daily Salary (PKR),Attendance Deductions (PKR)," +
                "Other Adjustments (PKR),Advance Payments (PKR),Net Salary (PKR),Salary Paid (PKR),Remaining Balance (PKR),Status,Last Payment Date"
        )
        for (s in summaries) {
            sb.appendLine(
                "\"${s.employee.employeeCode}\",\"${s.employee.name.replace("\"", "\"\"")}\"," +
                    "${s.monthlyBasicSalary},${s.monthInfo.totalCalendarDays},${s.monthInfo.totalFridays},${s.monthInfo.totalWorkingDays}," +
                    "${s.presentDays},${s.absentDays},${s.paidLeaves},${s.unpaidLeaves}," +
                    "${s.dailySalary},${s.totalAttendanceDeductions},${s.otherAdjustments}," +
                    "${s.advancePayments},${s.netSalaryPayable},${s.salaryPaid},${s.remainingBalance}," +
                    "\"${s.paymentStatus.label}\",\"${s.lastPaymentDate}\""
            )
        }
        return sb.toString()
    }

    fun buildIndividualSalaryCsv(
        companyName: String,
        s: EmployeeMonthlyPayrollSummary
    ): String {
        val sb = StringBuilder("\uFEFF")
        sb.appendLine("\"$companyName - Individual Salary Slip\"")
        sb.appendLine("\"Employee ID\",\"${s.employee.employeeCode}\"")
        sb.appendLine("\"Employee Name\",\"${s.employee.name.replace("\"", "\"\"")}\"")
        sb.appendLine("\"Month\",\"${s.monthInfo.displayTitle}\"")
        sb.appendLine("\"Finalized\",\"${if (s.finalized) "Locked" else "Open"}\"")
        sb.appendLine()
        sb.appendLine("Metric,Value")
        sb.appendLine("\"Monthly Basic Salary\",\"${PayrollCalculator.formatPkr(s.monthlyBasicSalary)}\"")
        sb.appendLine("\"Total Calendar Days\",${s.monthInfo.totalCalendarDays}")
        sb.appendLine("\"Total Fridays (Paid Holiday)\",${s.monthInfo.totalFridays}")
        sb.appendLine("\"Total Working Days\",${s.monthInfo.totalWorkingDays}")
        sb.appendLine("\"Present Days\",${s.presentDays}")
        sb.appendLine("\"Absent Days\",${s.absentDays}")
        sb.appendLine("\"Paid Leaves\",${s.paidLeaves}")
        sb.appendLine("\"Unpaid Leaves\",${s.unpaidLeaves}")
        sb.appendLine("\"Daily Salary Rate\",\"${PayrollCalculator.formatPkr(s.dailySalary)}\"")
        sb.appendLine("\"Total Deductions (Absent + Unpaid Leave)\",\"${PayrollCalculator.formatPkr(s.totalAttendanceDeductions)}\"")
        sb.appendLine("\"Other Adjustments\",\"${PayrollCalculator.formatPkr(s.otherAdjustments)}\"")
        sb.appendLine("\"Advance Payments\",\"${PayrollCalculator.formatPkr(s.advancePayments)}\"")
        sb.appendLine("\"Net Salary Payable\",\"${PayrollCalculator.formatPkr(s.netSalaryPayable)}\"")
        sb.appendLine("\"Salary Paid\",\"${PayrollCalculator.formatPkr(s.salaryPaid)}\"")
        sb.appendLine("\"Remaining Balance\",\"${PayrollCalculator.formatPkr(s.remainingBalance)}\"")
        sb.appendLine("\"Status\",\"${s.paymentStatus.label}\"")
        return sb.toString()
    }

    fun writeTextFile(context: Context, fileName: String, content: String): File {
        val file = File(exportsDir(context), fileName)
        file.writeText(content, Charsets.UTF_8)
        return file
    }

    fun generatePdfReport(
        context: Context,
        fileName: String,
        title: String,
        subtitle: String,
        lines: List<String>
    ): File {
        val document = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f
        val lineHeight = 16f

        val titlePaint = Paint().apply {
            color = Color.parseColor("#0F294D")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint().apply {
            color = Color.parseColor("#374151")
            textSize = 11f
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#111827")
            textSize = 10f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val dividerPaint = Paint().apply {
            color = Color.parseColor("#D1D5DB")
            strokeWidth = 1f
        }

        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = document.startPage(pageInfo)
        var canvas = page.canvas

        fun drawHeader(): Float {
            var y = margin + 14f
            canvas.drawText(title, margin, y, titlePaint)
            y += 18f
            canvas.drawText(subtitle, margin, y, subPaint)
            y += 10f
            canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
            return y + 18f
        }

        var y = drawHeader()
        for (line in lines) {
            if (y > pageHeight - margin - 20f) {
                document.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                page = document.startPage(pageInfo)
                canvas = page.canvas
                y = drawHeader()
            }
            if (line == "---") {
                canvas.drawLine(margin, y - 4f, pageWidth - margin, y - 4f, dividerPaint)
                y += 10f
            } else {
                canvas.drawText(line, margin, y, bodyPaint)
                y += lineHeight
            }
        }
        document.finishPage(page)

        val file = File(exportsDir(context), fileName)
        FileOutputStream(file).use { out ->
            document.writeTo(out)
        }
        document.close()
        return file
    }

    fun buildDailyAttendancePdfLines(
        dateIso: String,
        employees: List<Employee>,
        records: List<AttendanceRecord>
    ): List<String> {
        val isFri = PayrollCalculator.isFriday(dateIso)
        val map = records.filter { it.dateIso == dateIso }.associateBy { it.employeeId }
        val activeOrMarked = employees.filter { it.active || map.containsKey(it.id) }
        val lines = mutableListOf<String>()
        lines.add(String.format("%-10s %-22s %-18s %s", "Emp ID", "Name", "Status", "Remarks"))
        lines.add("---")
        for (emp in activeOrMarked) {
            val status = if (isFri) {
                "Friday Paid Holiday"
            } else {
                map[emp.id]?.attendanceStatus()?.label ?: "Not Marked"
            }
            val remark = map[emp.id]?.note?.trim().orEmpty()
            val inlineRemark = remark.take(28)
            lines.add(String.format("%-10s %-22s %-18s %s", emp.employeeCode, emp.name.take(21), status.take(17), inlineRemark))
            if (remark.length > 28) {
                lines.add("           Remarks: ${remark.drop(28)}")
            }
        }
        return lines
    }

    fun buildMonthlyAttendancePdfLines(
        summaries: List<EmployeeMonthlyPayrollSummary>
    ): List<String> {
        val lines = mutableListOf<String>()
        lines.add(String.format("%-9s %-20s %4s %4s %4s %4s %4s %4s", "ID", "Name", "Work", "Fri", "Pres", "Abs", "PL", "UL"))
        lines.add("---")
        for (s in summaries) {
            lines.add(
                String.format(
                    "%-9s %-20s %4d %4d %4d %4d %4d %4d",
                    s.employee.employeeCode,
                    s.employee.name.take(19),
                    s.monthInfo.totalWorkingDays,
                    s.monthInfo.totalFridays,
                    s.presentDays,
                    s.absentDays,
                    s.paidLeaves,
                    s.unpaidLeaves
                )
            )
        }
        return lines
    }

    fun buildMonthlyPayrollPdfLines(
        summaries: List<EmployeeMonthlyPayrollSummary>
    ): List<String> {
        val lines = mutableListOf<String>()
        for (s in summaries) {
            lines.add("${s.employee.employeeCode} - ${s.employee.name} [${s.paymentStatus.label}]")
            lines.add(
                "  Basic: ${PayrollCalculator.formatPkr(s.monthlyBasicSalary)} | Daily: ${PayrollCalculator.formatPkr(s.dailySalary)} (${s.monthInfo.totalWorkingDays} work days, ${s.monthInfo.totalFridays} Fri)"
            )
            lines.add(
                "  Present: ${s.presentDays} | Absent: ${s.absentDays} | Paid L: ${s.paidLeaves} | Unpaid L: ${s.unpaidLeaves}"
            )
            lines.add(
                "  Deduct: ${PayrollCalculator.formatPkr(s.totalAttendanceDeductions)} | Adj: ${PayrollCalculator.formatPkr(s.otherAdjustments)} | Adv: ${PayrollCalculator.formatPkr(s.advancePayments)}"
            )
            lines.add(
                "  Net: ${PayrollCalculator.formatPkr(s.netSalaryPayable)} | Paid: ${PayrollCalculator.formatPkr(s.salaryPaid)} | Bal: ${PayrollCalculator.formatPkr(s.remainingBalance)}"
            )
            lines.add("---")
        }
        val totalNet = summaries.sumOf { it.netSalaryPayable }
        val totalPaid = summaries.sumOf { it.salaryPaid }
        val totalRem = summaries.sumOf { it.remainingBalance }
        lines.add("TOTAL NET: ${PayrollCalculator.formatPkr(totalNet)} | PAID: ${PayrollCalculator.formatPkr(totalPaid)} | REMAINING: ${PayrollCalculator.formatPkr(totalRem)}")
        return lines
    }

    fun buildIndividualSalaryPdfLines(s: EmployeeMonthlyPayrollSummary): List<String> = listOf(
        "Employee ID         : ${s.employee.employeeCode}",
        "Employee Name       : ${s.employee.name}",
        "Month               : ${s.monthInfo.displayTitle}",
        "Payroll Status      : ${if (s.finalized) "Finalized & Locked" else "Open (Live)"}",
        "---",
        "Total Calendar Days : ${s.monthInfo.totalCalendarDays}",
        "Total Fridays (Paid): ${s.monthInfo.totalFridays}",
        "Total Working Days  : ${s.monthInfo.totalWorkingDays}",
        "Present Days        : ${s.presentDays}",
        "Absent Days         : ${s.absentDays}",
        "Paid Leaves         : ${s.paidLeaves}",
        "Unpaid Leaves       : ${s.unpaidLeaves}",
        "---",
        "Monthly Basic Salary: ${PayrollCalculator.formatPkr(s.monthlyBasicSalary)}",
        "Daily Salary Rate   : ${PayrollCalculator.formatPkr(s.dailySalary)}",
        "Absent Deductions   : -${PayrollCalculator.formatPkr(s.absentDeductions)}",
        "Unpaid Leave Deduct.: -${PayrollCalculator.formatPkr(s.unpaidLeaveDeductions)}",
        "Other Adjustments   : ${PayrollCalculator.formatPkr(s.otherAdjustments)}",
        "Advance Payments    : -${PayrollCalculator.formatPkr(s.advancePayments)}",
        "---",
        "Net Salary Payable  : ${PayrollCalculator.formatPkr(s.netSalaryPayable)}",
        "Salary Paid         : ${PayrollCalculator.formatPkr(s.salaryPaid)}",
        "Remaining Balance   : ${PayrollCalculator.formatPkr(s.remainingBalance)}",
        "Payment Status      : ${s.paymentStatus.label}",
        "Last Payment Date   : ${s.lastPaymentDate.ifBlank { "-" }}"
    )
}
