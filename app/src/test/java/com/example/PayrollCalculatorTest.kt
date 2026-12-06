package com.example

import com.example.domain.AttendanceRecord
import com.example.domain.AttendanceStatus
import com.example.domain.Employee
import com.example.domain.PaymentStatus
import com.example.domain.PaymentTransaction
import com.example.domain.PaymentTransactionType
import com.example.domain.PayrollCalculator
import com.example.domain.PayrollEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PayrollCalculatorTest {

    @Test
    fun `four friday month November 2026 computes 26 working days and Rs 1153_85 daily salary`() {
        // November 2026: 30 days, Fridays on 6, 13, 20, 27 -> 4 Fridays -> 26 working days
        val info = PayrollCalculator.getMonthCalendarInfo("2026-11")
        assertEquals(30, info.totalCalendarDays)
        assertEquals(4, info.totalFridays)
        assertEquals(26, info.totalWorkingDays)

        val daily = PayrollCalculator.calculateDailySalary(30000.0, info.totalWorkingDays)
        assertEquals(1153.85, daily, 0.001)
    }

    @Test
    fun `five friday month October 2026 computes 26 working days from 31 calendar days`() {
        // October 2026: 31 days, Fridays on 2, 9, 16, 23, 30 -> 5 Fridays -> 26 working days
        val info = PayrollCalculator.getMonthCalendarInfo("2026-10")
        assertEquals(31, info.totalCalendarDays)
        assertEquals(5, info.totalFridays)
        assertEquals(26, info.totalWorkingDays)
        assertTrue(PayrollCalculator.isFriday("2026-10-02"))
        assertTrue(PayrollCalculator.isFriday("2026-10-30"))
        assertFalse(PayrollCalculator.isFriday("2026-10-01"))
    }

    @Test
    fun `five friday month May 2026 computes 26 working days and exact deductions`() {
        // May 2026: 31 days, Fridays on 1, 8, 15, 22, 29 -> 5 Fridays -> 26 working days
        val info = PayrollCalculator.getMonthCalendarInfo("2026-05")
        assertEquals(31, info.totalCalendarDays)
        assertEquals(5, info.totalFridays)
        assertEquals(26, info.totalWorkingDays)

        val emp = Employee(
            id = "emp_1",
            employeeCode = "MT-001",
            name = "Bilal Khan",
            basicSalaryPkr = 30000.0,
            joiningDate = "01-01-2026",
            active = true
        )

        val attendance = listOf(
            // Friday record should NEVER cause deduction even if present in legacy data
            AttendanceRecord(employeeId = "emp_1", dateIso = "2026-05-01", monthKey = "2026-05", status = AttendanceStatus.ABSENT.name),
            // Working day records: 1 Absent, 1 Paid Leave, 1 Unpaid Leave, 2 Present
            AttendanceRecord(employeeId = "emp_1", dateIso = "2026-05-02", monthKey = "2026-05", status = AttendanceStatus.ABSENT.name),
            AttendanceRecord(employeeId = "emp_1", dateIso = "2026-05-03", monthKey = "2026-05", status = AttendanceStatus.PAID_LEAVE.name),
            AttendanceRecord(employeeId = "emp_1", dateIso = "2026-05-04", monthKey = "2026-05", status = AttendanceStatus.UNPAID_LEAVE.name),
            AttendanceRecord(employeeId = "emp_1", dateIso = "2026-05-05", monthKey = "2026-05", status = AttendanceStatus.PRESENT.name),
            AttendanceRecord(employeeId = "emp_1", dateIso = "2026-05-06", monthKey = "2026-05", status = AttendanceStatus.PRESENT.name)
        )

        val transactions = listOf(
            PaymentTransaction(
                employeeId = "emp_1",
                monthKey = "2026-05",
                type = PaymentTransactionType.EXTRA_PAYMENT.name,
                amountPkr = 2000.0,
                dateDisplay = "15-05-2026",
                dateIso = "2026-05-15"
            ),
            PaymentTransaction(
                employeeId = "emp_1",
                monthKey = "2026-05",
                type = PaymentTransactionType.ADVANCE.name,
                amountPkr = 5000.0,
                dateDisplay = "18-05-2026",
                dateIso = "2026-05-18"
            ),
            PaymentTransaction(
                employeeId = "emp_1",
                monthKey = "2026-05",
                type = PaymentTransactionType.SALARY_PAYMENT.name,
                amountPkr = 10000.0,
                dateDisplay = "31-05-2026",
                dateIso = "2026-05-31"
            )
        )

        val summary = PayrollCalculator.calculateEmployeeMonthlyPayroll(
            employee = emp,
            monthKey = "2026-05",
            monthAttendance = attendance,
            monthTransactions = transactions,
            existingEntry = null
        )

        assertEquals(2, summary.presentDays)
        assertEquals(1, summary.absentDays) // Friday absent excluded!
        assertEquals(1, summary.paidLeaves)
        assertEquals(1, summary.unpaidLeaves)
        assertEquals(1153.85, summary.dailySalary, 0.001)
        assertEquals(1153.85, summary.absentDeductions, 0.001)
        assertEquals(1153.85, summary.unpaidLeaveDeductions, 0.001)
        assertEquals(2307.70, summary.totalAttendanceDeductions, 0.001)
        assertEquals(2000.0, summary.otherAdjustments, 0.001)
        assertEquals(5000.0, summary.advancePayments, 0.001)
        // Net = 30000 - 1153.85 - 1153.85 + 2000 - 5000 = 24692.30
        assertEquals(24692.30, summary.netSalaryPayable, 0.001)
        assertEquals(10000.0, summary.salaryPaid, 0.001)
        assertEquals(14692.30, summary.remainingBalance, 0.001)
        assertEquals(PaymentStatus.PARTIAL, summary.paymentStatus)
    }

    @Test
    fun `finalized month remains immutable when employee current salary changes`() {
        val updatedEmp = Employee(
            id = "emp_1",
            employeeCode = "MT-001",
            name = "Bilal Khan",
            basicSalaryPkr = 50000.0, // Raised later!
            joiningDate = "01-01-2026",
            active = true
        )

        val frozenEntry = PayrollEntry(
            monthKey = "2026-11",
            employeeId = "emp_1",
            employeeCode = "MT-001",
            employeeName = "Bilal Khan",
            finalized = true,
            frozenBasicSalaryPkr = 30000.0,
            frozenCalendarDays = 30L,
            frozenFridays = 4L,
            frozenWorkingDays = 26L,
            frozenPresentDays = 26L,
            frozenAbsentDays = 0L,
            frozenPaidLeaves = 0L,
            frozenUnpaidLeaves = 0L,
            frozenDailySalary = 1153.85,
            frozenAttendanceDeductions = 0.0,
            frozenNetSalary = 30000.0,
            salaryPaidPkr = 30000.0,
            paymentStatus = PaymentStatus.PAID.name,
            lastPaymentDate = "30-11-2026"
        )

        val summary = PayrollCalculator.calculateEmployeeMonthlyPayroll(
            employee = updatedEmp,
            monthKey = "2026-11",
            monthAttendance = emptyList(),
            monthTransactions = emptyList(),
            existingEntry = frozenEntry
        )

        assertTrue(summary.finalized)
        assertEquals(30000.0, summary.monthlyBasicSalary, 0.001)
        assertEquals(30000.0, summary.netSalaryPayable, 0.001)
        assertEquals(0.0, summary.remainingBalance, 0.001)
        assertEquals(PaymentStatus.PAID, summary.paymentStatus)
    }

    @Test
    fun `resetting a 25000 advance back to zero restores full net salary payable`() {
        val emp = Employee(
            id = "emp_adv",
            employeeCode = "MT-002",
            name = "Ahsan Ali",
            basicSalaryPkr = 40000.0,
            joiningDate = "01-01-2026",
            active = true
        )
        val withAdvanceEntry = PayrollEntry(
            monthKey = "2026-12",
            employeeId = "emp_adv",
            employeeCode = "MT-002",
            employeeName = "Ahsan Ali",
            finalized = false,
            advancePaymentsPkr = 25000.0,
            salaryPaidPkr = 0.0,
            paymentStatus = PaymentStatus.PENDING.name
        )
        val advanceTx = listOf(
            PaymentTransaction(
                id = "tx_1",
                employeeId = "emp_adv",
                monthKey = "2026-12",
                type = PaymentTransactionType.ADVANCE.name,
                amountPkr = 25000.0,
                dateDisplay = "05-12-2026",
                dateIso = "2026-12-05"
            )
        )

        val beforeReset = PayrollCalculator.calculateEmployeeMonthlyPayroll(
            employee = emp,
            monthKey = "2026-12",
            monthAttendance = emptyList(),
            monthTransactions = advanceTx,
            existingEntry = withAdvanceEntry
        )
        assertEquals(25000.0, beforeReset.advancePayments, 0.001)
        assertEquals(15000.0, beforeReset.netSalaryPayable, 0.001)

        val clearedEntry = withAdvanceEntry.copy(advancePaymentsPkr = 0.0)
        val afterReset = PayrollCalculator.calculateEmployeeMonthlyPayroll(
            employee = emp,
            monthKey = "2026-12",
            monthAttendance = emptyList(),
            monthTransactions = emptyList(),
            existingEntry = clearedEntry
        )
        assertEquals(0.0, afterReset.advancePayments, 0.001)
        assertEquals(40000.0, afterReset.netSalaryPayable, 0.001)
        assertEquals(40000.0, afterReset.remainingBalance, 0.001)
    }

    @Test
    fun `resetting extra deduction back to zero restores net salary payable`() {
        val emp = Employee(
            id = "emp_ded",
            employeeCode = "MT-002",
            name = "Waqas Gujjar DM",
            basicSalaryPkr = 27000.0,
            joiningDate = "01-01-2026",
            active = true
        )
        val deductionTx = listOf(
            PaymentTransaction(
                id = "tx_ded_1",
                employeeId = "emp_ded",
                monthKey = "2026-12",
                type = PaymentTransactionType.EXTRA_DEDUCTION.name,
                amountPkr = 3000.0,
                dateDisplay = "06-12-2026",
                dateIso = "2026-12-06"
            )
        )
        val beforeReset = PayrollCalculator.calculateEmployeeMonthlyPayroll(
            employee = emp,
            monthKey = "2026-12",
            monthAttendance = emptyList(),
            monthTransactions = deductionTx,
            existingEntry = null
        )
        assertEquals(3000.0, beforeReset.extraDeductions, 0.001)
        assertEquals(24000.0, beforeReset.netSalaryPayable, 0.001)

        val afterReset = PayrollCalculator.calculateEmployeeMonthlyPayroll(
            employee = emp,
            monthKey = "2026-12",
            monthAttendance = emptyList(),
            monthTransactions = emptyList(),
            existingEntry = PayrollEntry(
                monthKey = "2026-12",
                employeeId = "emp_ded",
                otherAdjustmentsPkr = 0.0
            )
        )
        assertEquals(0.0, afterReset.extraDeductions, 0.001)
        assertEquals(27000.0, afterReset.netSalaryPayable, 0.001)
    }
}
