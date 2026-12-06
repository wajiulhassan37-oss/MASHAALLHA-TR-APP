package com.example.domain

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AttendanceStatus(val label: String, val shortLabel: String) {
    PRESENT("Present", "P"),
    ABSENT("Absent", "A"),
    PAID_LEAVE("Paid Leave", "PL"),
    UNPAID_LEAVE("Unpaid Leave", "UL");

    companion object {
        fun fromRaw(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.name == raw } ?: PRESENT
    }
}

enum class PaymentTransactionType(val label: String) {
    SALARY_PAYMENT("Salary Payment"),
    ADVANCE("Advance Payment"),
    EXTRA_PAYMENT("Extra Payment"),
    EXTRA_DEDUCTION("Extra Deduction");

    companion object {
        fun fromRaw(raw: String?): PaymentTransactionType =
            entries.firstOrNull { it.name == raw } ?: SALARY_PAYMENT
    }
}

enum class PaymentStatus(val label: String) {
    PENDING("Pending"),
    PARTIAL("Partial"),
    PAID("Paid");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class Employee(
    @DocumentId val id: String = "",
    val userId: String = "",
    val employeeCode: String = "",
    val name: String = "",
    val mobile: String = "",
    val basicSalaryPkr: Double = 0.0,
    val joiningDate: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val employeeId: String = "",
    val employeeCode: String = "",
    val employeeName: String = "",
    val dateIso: String = "",
    val monthKey: String = "",
    val status: String = AttendanceStatus.PRESENT.name,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun attendanceStatus(): AttendanceStatus = AttendanceStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class ManagerAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val mobile: String = "",
    val loginToken: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TeamRosterItem(
    val id: String = "",
    val employeeCode: String = "",
    val name: String = "",
    val joiningDate: String = "",
    val active: Boolean = true
) {
    fun toEmployee(ownerUserId: String): Employee = Employee(
        id = id,
        userId = ownerUserId,
        employeeCode = employeeCode,
        name = name,
        mobile = "",
        basicSalaryPkr = 0.0,
        joiningDate = joiningDate,
        active = active
    )
}

@Keep
@IgnoreExtraProperties
data class TeamRosterDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val companyName: String = "MashaAllah Traders",
    val staff: List<TeamRosterItem> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailyAttendanceMarkItem(
    val employeeId: String = "",
    val employeeCode: String = "",
    val employeeName: String = "",
    val status: String = AttendanceStatus.PRESENT.name,
    val note: String = ""
) {
    fun toAttendanceRecord(ownerUserId: String, dateIso: String, monthKey: String): AttendanceRecord =
        AttendanceRecord(
            id = "${dateIso}_${employeeId}",
            userId = ownerUserId,
            employeeId = employeeId,
            employeeCode = employeeCode,
            employeeName = employeeName,
            dateIso = dateIso,
            monthKey = monthKey,
            status = status,
            note = note
        )
}

@Keep
@IgnoreExtraProperties
data class DailyAttendanceDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateIso: String = "",
    val monthKey: String = "",
    val marks: List<DailyAttendanceMarkItem> = emptyList(),
    val markedByRole: String = "ADMIN",
    val markedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MonthlyPayrollMeta(
    @DocumentId val id: String = "",
    val userId: String = "",
    val monthKey: String = "",
    val locked: Boolean = false,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PayrollEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val monthKey: String = "",
    val employeeId: String = "",
    val employeeCode: String = "",
    val employeeName: String = "",
    val finalized: Boolean = false,
    val frozenBasicSalaryPkr: Double = 0.0,
    val frozenCalendarDays: Long = 0L,
    val frozenFridays: Long = 0L,
    val frozenWorkingDays: Long = 0L,
    val frozenPresentDays: Long = 0L,
    val frozenAbsentDays: Long = 0L,
    val frozenPaidLeaves: Long = 0L,
    val frozenUnpaidLeaves: Long = 0L,
    val frozenDailySalary: Double = 0.0,
    val frozenAttendanceDeductions: Double = 0.0,
    val frozenNetSalary: Double = 0.0,
    val otherAdjustmentsPkr: Double = 0.0,
    val advancePaymentsPkr: Double = 0.0,
    val salaryPaidPkr: Double = 0.0,
    val paymentStatus: String = PaymentStatus.PENDING.name,
    val lastPaymentDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val monthKey: String = "",
    val employeeId: String = "",
    val employeeCode: String = "",
    val employeeName: String = "",
    val type: String = PaymentTransactionType.SALARY_PAYMENT.name,
    val amountPkr: Double = 0.0,
    val dateDisplay: String = "",
    val dateIso: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun transactionType(): PaymentTransactionType = PaymentTransactionType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class CompanySettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val companyName: String = "MashaAllah Traders",
    val nextEmployeeSeq: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class MonthCalendarInfo(
    val monthKey: String,
    val displayTitle: String,
    val year: Int,
    val month: Int,
    val totalCalendarDays: Int,
    val totalFridays: Int,
    val totalWorkingDays: Int
)

data class EmployeeMonthlyPayrollSummary(
    val employee: Employee,
    val monthInfo: MonthCalendarInfo,
    val finalized: Boolean,
    val monthlyBasicSalary: Double,
    val presentDays: Int,
    val absentDays: Int,
    val paidLeaves: Int,
    val unpaidLeaves: Int,
    val dailySalary: Double,
    val absentDeductions: Double,
    val unpaidLeaveDeductions: Double,
    val totalAttendanceDeductions: Double,
    val extraPayments: Double,
    val extraDeductions: Double,
    val otherAdjustments: Double,
    val advancePayments: Double,
    val netSalaryPayable: Double,
    val salaryPaid: Double,
    val remainingBalance: Double,
    val paymentStatus: PaymentStatus,
    val lastPaymentDate: String
)

data class AttendanceMarkInput(
    val employeeId: String,
    val employeeCode: String,
    val employeeName: String,
    val status: AttendanceStatus,
    val note: String = ""
)

data class TodayLeaveAlert(
    val employeeId: String,
    val employeeCode: String,
    val employeeName: String,
    val status: AttendanceStatus,
    val note: String = "",
    val markedByRole: String = "ADMIN",
    val markedByName: String = ""
) {
    val isMarkedByManager: Boolean
        get() = markedByRole == "MANAGER"
}

@Keep
@IgnoreExtraProperties
data class StaffSubmission(
    @DocumentId val id: String = "",
    val userId: String = "",
    val submittedByAuthUid: String = "",
    val submittedByManagerId: String = "",
    val submittedByName: String = "",
    val name: String = "",
    val mobile: String = "",
    val proposedSalaryPkr: Double = 0.0,
    val joiningDate: String = "",
    val status: String = "PENDING",
    val assignedEmployeeId: String = "",
    val assignedEmployeeCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DayCloseDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateIso: String = "",
    val monthKey: String = "",
    val closed: Boolean = false,
    val closedByRole: String = "ADMIN",
    val closedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
