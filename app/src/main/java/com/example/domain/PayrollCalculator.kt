package com.example.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import kotlin.math.round

object PayrollCalculator {

    private val monthNames = arrayOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )

    fun round2(value: Double): Double = round(value * 100.0) / 100.0

    fun formatPkr(amount: Double): String {
        val rounded = round2(amount)
        val symbols = DecimalFormatSymbols(Locale.US)
        val hasDecimals = kotlin.math.abs(rounded - rounded.toLong().toDouble()) >= 0.005
        val pattern = if (hasDecimals) "#,##0.00" else "#,##0"
        val df = DecimalFormat(pattern, symbols)
        val prefix = if (rounded < 0) "-Rs. " else "Rs. "
        return prefix + df.format(kotlin.math.abs(rounded))
    }

    fun todayIso(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = GregorianCalendar.getInstance().apply { timeInMillis = nowMillis }
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun currentMonthKey(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = GregorianCalendar.getInstance().apply { timeInMillis = nowMillis }
        return String.format(
            Locale.US,
            "%04d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1
        )
    }

    fun isoToDisplayDate(dateIso: String): String {
        val parts = dateIso.split("-")
        return if (parts.size == 3) "${parts[2]}-${parts[1]}-${parts[0]}" else dateIso
    }

    fun displayToIsoDate(displayDate: String): String {
        val parts = displayDate.split("-")
        return if (parts.size == 3) "${parts[2]}-${parts[1]}-${parts[0]}" else displayDate
    }

    fun isValidDisplayDate(displayDate: String): Boolean {
        val regex = Regex("^\\d{2}-\\d{2}-\\d{4}$")
        if (!regex.matches(displayDate)) return false
        val parts = displayDate.split("-")
        val day = parts[0].toIntOrNull() ?: return false
        val month = parts[1].toIntOrNull() ?: return false
        val year = parts[2].toIntOrNull() ?: return false
        if (month !in 1..12 || year !in 1970..2100) return false
        val maxDay = countDaysInMonth(year, month)
        return day in 1..maxDay
    }

    fun parseMonthKey(monthKey: String): Pair<Int, Int> {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: 1).coerceIn(1, 12)
        return year to month
    }

    fun shiftMonthKey(monthKey: String, deltaMonths: Int): String {
        val (year, month) = parseMonthKey(monthKey)
        val cal = GregorianCalendar(year, month - 1, 1)
        cal.add(Calendar.MONTH, deltaMonths)
        return String.format(
            Locale.US,
            "%04d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1
        )
    }

    fun formatMonthTitle(monthKey: String): String {
        val (year, month) = parseMonthKey(monthKey)
        return "${monthNames[month - 1]} $year"
    }

    fun countDaysInMonth(year: Int, month1Based: Int): Int {
        val cal = GregorianCalendar(year, month1Based - 1, 1)
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun countFridaysInMonth(year: Int, month1Based: Int): Int {
        val days = countDaysInMonth(year, month1Based)
        var fridays = 0
        val cal = GregorianCalendar(year, month1Based - 1, 1)
        for (day in 1..days) {
            cal.set(Calendar.DAY_OF_MONTH, day)
            if (cal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) {
                fridays++
            }
        }
        return fridays
    }

    fun isFriday(dateIso: String): Boolean {
        val parts = dateIso.split("-")
        if (parts.size != 3) return false
        val year = parts[0].toIntOrNull() ?: return false
        val month = parts[1].toIntOrNull() ?: return false
        val day = parts[2].toIntOrNull() ?: return false
        val cal = GregorianCalendar(year, month - 1, day)
        return cal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
    }

    fun listDatesInMonth(monthKey: String): List<String> {
        val (year, month) = parseMonthKey(monthKey)
        val totalDays = countDaysInMonth(year, month)
        return (1..totalDays).map { day ->
            String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
        }
    }

    fun getMonthCalendarInfo(monthKey: String): MonthCalendarInfo {
        val (year, month) = parseMonthKey(monthKey)
        val totalCalendarDays = countDaysInMonth(year, month)
        val totalFridays = countFridaysInMonth(year, month)
        val totalWorkingDays = (totalCalendarDays - totalFridays).coerceAtLeast(1)
        return MonthCalendarInfo(
            monthKey = monthKey,
            displayTitle = formatMonthTitle(monthKey),
            year = year,
            month = month,
            totalCalendarDays = totalCalendarDays,
            totalFridays = totalFridays,
            totalWorkingDays = totalWorkingDays
        )
    }

    fun calculateDailySalary(monthlyBasicSalary: Double, workingDays: Int): Double {
        if (workingDays <= 0 || monthlyBasicSalary <= 0.0) return 0.0
        return round2(monthlyBasicSalary / workingDays.toDouble())
    }

    fun shouldIncludeEmployeeForMonth(
        employee: Employee,
        monthKey: String,
        monthAttendance: List<AttendanceRecord>,
        existingEntry: PayrollEntry?,
        monthTransactions: List<PaymentTransaction>
    ): Boolean {
        if (existingEntry != null) return true
        if (monthAttendance.any { it.employeeId == employee.id }) return true
        if (monthTransactions.any { it.employeeId == employee.id }) return true
        if (!employee.active) return false
        val joiningIso = displayToIsoDate(employee.joiningDate)
        val joiningMonth = if (joiningIso.length >= 7) joiningIso.substring(0, 7) else ""
        return joiningMonth.isEmpty() || joiningMonth <= monthKey
    }

    fun calculateEmployeeMonthlyPayroll(
        employee: Employee,
        monthKey: String,
        monthAttendance: List<AttendanceRecord>,
        monthTransactions: List<PaymentTransaction>,
        existingEntry: PayrollEntry?
    ): EmployeeMonthlyPayrollSummary {
        val monthInfo = getMonthCalendarInfo(monthKey)

        val empTransactions = monthTransactions.filter { it.employeeId == employee.id }
        val extraPaymentsFromTx = round2(
            empTransactions
                .filter { it.transactionType() == PaymentTransactionType.EXTRA_PAYMENT }
                .sumOf { it.amountPkr }
        )
        val extraDeductionsFromTx = round2(
            empTransactions
                .filter { it.transactionType() == PaymentTransactionType.EXTRA_DEDUCTION }
                .sumOf { it.amountPkr }
        )
        val advancesFromTx = round2(
            empTransactions
                .filter { it.transactionType() == PaymentTransactionType.ADVANCE }
                .sumOf { it.amountPkr }
        )
        val salaryPaidFromTx = round2(
            empTransactions
                .filter { it.transactionType() == PaymentTransactionType.SALARY_PAYMENT }
                .sumOf { it.amountPkr }
        )
        val lastPaymentDateFromTx = empTransactions
            .filter { it.transactionType() == PaymentTransactionType.SALARY_PAYMENT }
            .maxByOrNull { it.dateIso }
            ?.dateDisplay
            .orEmpty()

        val otherAdjustments = round2(extraPaymentsFromTx - extraDeductionsFromTx)
        val advancePayments = if (empTransactions.isNotEmpty()) {
            advancesFromTx
        } else {
            round2(existingEntry?.advancePaymentsPkr ?: 0.0)
        }
        val salaryPaid = if (empTransactions.isNotEmpty()) {
            salaryPaidFromTx
        } else {
            round2(existingEntry?.salaryPaidPkr ?: 0.0)
        }
        val lastPaymentDate = lastPaymentDateFromTx.ifBlank { existingEntry?.lastPaymentDate.orEmpty() }

        if (existingEntry != null && existingEntry.finalized) {
            val frozenMonthInfo = monthInfo.copy(
                totalCalendarDays = existingEntry.frozenCalendarDays.toInt(),
                totalFridays = existingEntry.frozenFridays.toInt(),
                totalWorkingDays = existingEntry.frozenWorkingDays.toInt()
            )
            val frozenAbsentDed = round2(existingEntry.frozenAbsentDays.toInt() * existingEntry.frozenDailySalary)
            val frozenUnpaidDed = round2(existingEntry.frozenUnpaidLeaves.toInt() * existingEntry.frozenDailySalary)
            val netPayable = existingEntry.frozenNetSalary
            val remaining = round2(netPayable - salaryPaid)
            val status = resolvePaymentStatus(netPayable, salaryPaid, existingEntry.paymentStatus)

            return EmployeeMonthlyPayrollSummary(
                employee = employee.copy(
                    name = existingEntry.employeeName.ifBlank { employee.name },
                    employeeCode = existingEntry.employeeCode.ifBlank { employee.employeeCode }
                ),
                monthInfo = frozenMonthInfo,
                finalized = true,
                monthlyBasicSalary = existingEntry.frozenBasicSalaryPkr,
                presentDays = existingEntry.frozenPresentDays.toInt(),
                absentDays = existingEntry.frozenAbsentDays.toInt(),
                paidLeaves = existingEntry.frozenPaidLeaves.toInt(),
                unpaidLeaves = existingEntry.frozenUnpaidLeaves.toInt(),
                dailySalary = existingEntry.frozenDailySalary,
                absentDeductions = frozenAbsentDed,
                unpaidLeaveDeductions = frozenUnpaidDed,
                totalAttendanceDeductions = existingEntry.frozenAttendanceDeductions,
                extraPayments = extraPaymentsFromTx,
                extraDeductions = extraDeductionsFromTx,
                otherAdjustments = if (empTransactions.isNotEmpty()) otherAdjustments else existingEntry.otherAdjustmentsPkr,
                advancePayments = advancePayments,
                netSalaryPayable = netPayable,
                salaryPaid = salaryPaid,
                remainingBalance = remaining,
                paymentStatus = status,
                lastPaymentDate = lastPaymentDate
            )
        }

        // Live calculation (unlocked month) — strictly exclude Fridays from absences/unpaid leaves
        val workingDayRecords = monthAttendance.filter {
            it.employeeId == employee.id && !isFriday(it.dateIso)
        }

        val presentDays = workingDayRecords.count { it.attendanceStatus() == AttendanceStatus.PRESENT }
        val absentDays = workingDayRecords.count { it.attendanceStatus() == AttendanceStatus.ABSENT }
        val paidLeaves = workingDayRecords.count { it.attendanceStatus() == AttendanceStatus.PAID_LEAVE }
        val unpaidLeaves = workingDayRecords.count { it.attendanceStatus() == AttendanceStatus.UNPAID_LEAVE }

        val dailySalary = calculateDailySalary(employee.basicSalaryPkr, monthInfo.totalWorkingDays)
        val absentDeductions = round2(absentDays * dailySalary)
        val unpaidLeaveDeductions = round2(unpaidLeaves * dailySalary)
        val totalAttendanceDeductions = round2(absentDeductions + unpaidLeaveDeductions)

        // Net Salary = Monthly Basic Salary - Total Unpaid Absences - Unpaid Leave Deductions + Other Adjustments - Advance Payments
        val netSalaryPayable = round2(
            employee.basicSalaryPkr -
                absentDeductions -
                unpaidLeaveDeductions +
                otherAdjustments -
                advancePayments
        )
        val remainingBalance = round2(netSalaryPayable - salaryPaid)
        val paymentStatus = resolvePaymentStatus(netSalaryPayable, salaryPaid, existingEntry?.paymentStatus)

        return EmployeeMonthlyPayrollSummary(
            employee = employee,
            monthInfo = monthInfo,
            finalized = false,
            monthlyBasicSalary = round2(employee.basicSalaryPkr),
            presentDays = presentDays,
            absentDays = absentDays,
            paidLeaves = paidLeaves,
            unpaidLeaves = unpaidLeaves,
            dailySalary = dailySalary,
            absentDeductions = absentDeductions,
            unpaidLeaveDeductions = unpaidLeaveDeductions,
            totalAttendanceDeductions = totalAttendanceDeductions,
            extraPayments = extraPaymentsFromTx,
            extraDeductions = extraDeductionsFromTx,
            otherAdjustments = otherAdjustments,
            advancePayments = advancePayments,
            netSalaryPayable = netSalaryPayable,
            salaryPaid = salaryPaid,
            remainingBalance = remainingBalance,
            paymentStatus = paymentStatus,
            lastPaymentDate = lastPaymentDate
        )
    }

    private fun resolvePaymentStatus(
        netPayable: Double,
        salaryPaid: Double,
        storedStatus: String?
    ): PaymentStatus {
        return when {
            netPayable <= 0.0 && storedStatus == PaymentStatus.PAID.name -> PaymentStatus.PAID
            salaryPaid <= 0.0 -> PaymentStatus.PENDING
            salaryPaid + 0.01 >= netPayable -> PaymentStatus.PAID
            else -> PaymentStatus.PARTIAL
        }
    }
}
