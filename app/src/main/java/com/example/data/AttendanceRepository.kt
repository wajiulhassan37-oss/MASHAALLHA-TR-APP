package com.example.data

import android.content.Context
import com.example.R
import com.example.auth.AppSession
import com.example.auth.ManagerAuthUtils
import com.example.auth.UserRole
import com.example.domain.AttendanceMarkInput
import com.example.domain.AttendanceRecord
import com.example.domain.AttendanceStatus
import com.example.domain.CompanySettings
import com.example.domain.DailyAttendanceDoc
import com.example.domain.DailyAttendanceMarkItem
import com.example.domain.DayCloseDoc
import com.example.domain.Employee
import com.example.domain.EmployeeMonthlyPayrollSummary
import com.example.domain.ManagerAccount
import com.example.domain.MonthlyPayrollMeta
import com.example.domain.PaymentStatus
import com.example.domain.PaymentTransaction
import com.example.domain.PaymentTransactionType
import com.example.domain.PayrollCalculator
import com.example.domain.PayrollEntry
import com.example.domain.StaffSubmission
import com.example.domain.TeamRosterDoc
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class AdminSyncSummary(
    val importedStaffCount: Int,
    val totalEmployees: Int,
    val reconciledAttendanceCount: Int
)

data class ManagerSyncSummary(
    val totalStaffCount: Int,
    val pendingSubmissionCount: Int,
    val monthRecords: List<AttendanceRecord>,
    val monthDayCloses: List<DayCloseDoc> = emptyList()
)

class AttendanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val importMutex = Mutex()
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireSignedInUid(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Must be signed in before accessing data.")
    }

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Admin must be signed in with Google before accessing data.")
        if (expectedUserId != null && uid != expectedUserId) {
            throw IllegalStateException("Signed-in user changed; refusing cross-user access.")
        }
        return uid
    }

    private fun <T> safeSnapshotFlow(
        userId: String,
        path: String,
        upstream: Flow<T>,
        requireOwnerUid: Boolean = true
    ): Flow<T> = flow {
        val signedInUid = if (requireOwnerUid) requireUserId(userId) else requireSignedInUid()
        emitAll(
            upstream.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == signedInUid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
        )
    }

    fun observeEmployees(userId: String): Flow<List<Employee>> {
        val path = "users/$userId/employees"
        return safeSnapshotFlow(
            userId,
            path,
            db.collection("users").document(userId).collection("employees")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Employee::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.employeeCode }
                }
        )
    }

    fun observeAttendanceForMonth(userId: String, monthKey: String): Flow<List<AttendanceRecord>> {
        val path = "users/$userId/attendance"
        return safeSnapshotFlow(
            userId,
            path,
            db.collection("users").document(userId).collection("attendance")
                .whereEqualTo("monthKey", monthKey)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
        )
    }

    fun observeMonthlyPayrollMeta(
        userId: String,
        monthKey: String,
        requireOwnerUid: Boolean = true
    ): Flow<MonthlyPayrollMeta?> {
        val path = "users/$userId/monthly_payrolls/$monthKey"
        return safeSnapshotFlow(
            userId = userId,
            path = path,
            requireOwnerUid = requireOwnerUid,
            upstream = db.collection("users").document(userId)
                .collection("monthly_payrolls").document(monthKey)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            MonthlyPayrollMeta::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
        )
    }

    fun observeAllMonthlyPayrollMetas(userId: String): Flow<List<MonthlyPayrollMeta>> {
        val path = "users/$userId/monthly_payrolls"
        return safeSnapshotFlow(
            userId,
            path,
            db.collection("users").document(userId).collection("monthly_payrolls")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MonthlyPayrollMeta::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.monthKey }
                }
        )
    }

    fun observePayrollEntriesForMonth(userId: String, monthKey: String): Flow<List<PayrollEntry>> {
        val path = "users/$userId/payroll_entries"
        return safeSnapshotFlow(
            userId,
            path,
            db.collection("users").document(userId).collection("payroll_entries")
                .whereEqualTo("monthKey", monthKey)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PayrollEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
        )
    }

    fun observeTransactionsForMonth(userId: String, monthKey: String): Flow<List<PaymentTransaction>> {
        val path = "users/$userId/payment_transactions"
        return safeSnapshotFlow(
            userId,
            path,
            db.collection("users").document(userId).collection("payment_transactions")
                .whereEqualTo("monthKey", monthKey)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PaymentTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.dateIso }
                }
        )
    }

    fun observeSettings(userId: String): Flow<CompanySettings?> {
        val path = "users/$userId/settings/company"
        return safeSnapshotFlow(
            userId,
            path,
            db.collection("users").document(userId)
                .collection("settings").document("company")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            CompanySettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
        )
    }

    suspend fun ensureDefaultSettings(userId: String): Result<Unit> {
        val path = "users/$userId/settings/company"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
                .collection("settings").document("company")
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "companyName" to "MashaAllah Traders",
                        "nextEmployeeSeq" to 1L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCompanyName(userId: String, companyName: String): Result<Unit> {
        val path = "users/$userId/settings/company"
        return try {
            val uid = requireUserId(userId)
            val trimmed = companyName.trim()
            require(trimmed.length in 1..80) { "Company name must be 1 to 80 characters." }
            val docRef = db.collection("users").document(uid)
                .collection("settings").document("company")
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "companyName" to trimmed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "companyName" to trimmed,
                        "nextEmployeeSeq" to 1L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addEmployee(
        userId: String,
        name: String,
        mobile: String,
        basicSalaryPkr: Double,
        joiningDate: String,
        existingEmployees: List<Employee>
    ): Result<String> {
        val path = "users/$userId/employees"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim()
            val cleanMobile = mobile.trim()
            val cleanJoining = joiningDate.trim()
            require(cleanName.length in 1..80) { "Employee name must be 1 to 80 characters." }
            require(cleanMobile.length <= 25) { "Mobile number must be 25 characters or less." }
            require(basicSalaryPkr in 0.0..10_000_000.0) { "Monthly basic salary must be valid." }
            require(PayrollCalculator.isValidDisplayDate(cleanJoining)) {
                "Joining date must be DD-MM-YYYY."
            }

            val settingsRef = db.collection("users").document(uid)
                .collection("settings").document("company")
            val settingsSnap = settingsRef.get().await()

            val maxExistingSeq = existingEmployees.mapNotNull { emp ->
                emp.employeeCode.removePrefix("MT-").toLongOrNull()
            }.maxOrNull() ?: 0L

            val currentSettingSeq = if (settingsSnap.exists()) {
                settingsSnap.getLong("nextEmployeeSeq") ?: 1L
            } else {
                1L
            }
            val seqToUse = maxOf(currentSettingSeq, maxExistingSeq + 1L)
            val employeeCode = String.format(Locale.US, "MT-%03d", seqToUse)

            val docRef = db.collection("users").document(uid).collection("employees").document()
            val batch = db.batch()
            batch.set(
                docRef,
                mapOf(
                    "userId" to uid,
                    "employeeCode" to employeeCode,
                    "name" to cleanName,
                    "mobile" to cleanMobile,
                    "basicSalaryPkr" to PayrollCalculator.round2(basicSalaryPkr),
                    "joiningDate" to cleanJoining,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (settingsSnap.exists()) {
                batch.update(
                    settingsRef,
                    mapOf(
                        "nextEmployeeSeq" to (seqToUse + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    settingsRef,
                    mapOf(
                        "userId" to uid,
                        "companyName" to "MashaAllah Traders",
                        "nextEmployeeSeq" to (seqToUse + 1L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(employeeCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateEmployee(
        userId: String,
        employeeId: String,
        name: String,
        mobile: String,
        basicSalaryPkr: Double,
        joiningDate: String,
        active: Boolean
    ): Result<Unit> {
        val path = "users/$userId/employees/$employeeId"
        return try {
            val uid = requireUserId(userId)
            require(employeeId.isNotBlank()) { "Employee ID is required." }
            val cleanName = name.trim()
            val cleanMobile = mobile.trim()
            val cleanJoining = joiningDate.trim()
            require(cleanName.length in 1..80) { "Employee name must be 1 to 80 characters." }
            require(cleanMobile.length <= 25) { "Mobile number must be 25 characters or less." }
            require(basicSalaryPkr in 0.0..10_000_000.0) { "Monthly basic salary must be valid." }
            require(PayrollCalculator.isValidDisplayDate(cleanJoining)) {
                "Joining date must be DD-MM-YYYY."
            }

            db.collection("users").document(uid).collection("employees").document(employeeId)
                .update(
                    mapOf(
                        "name" to cleanName,
                        "mobile" to cleanMobile,
                        "basicSalaryPkr" to PayrollCalculator.round2(basicSalaryPkr),
                        "joiningDate" to cleanJoining,
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setEmployeeActive(
        userId: String,
        employeeId: String,
        active: Boolean
    ): Result<Unit> {
        val path = "users/$userId/employees/$employeeId"
        return try {
            val uid = requireUserId(userId)
            require(employeeId.isNotBlank()) { "Employee ID is required." }
            db.collection("users").document(uid).collection("employees").document(employeeId)
                .update(
                    mapOf(
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveDailyAttendanceBatch(
        ownerAdminUid: String,
        dateIso: String,
        marks: List<AttendanceMarkInput>,
        existingMonthRecords: List<AttendanceRecord>,
        markedByRole: String = "ADMIN",
        markedByName: String = "Admin"
    ): Result<Unit> {
        val path = "users/$ownerAdminUid/attendance"
        return try {
            requireSignedInUid()
            require(!PayrollCalculator.isFriday(dateIso)) {
                "Friday is an automatic paid weekly holiday and cannot be marked in attendance."
            }
            require(marks.isNotEmpty()) { "No employees selected to save attendance." }
            val monthKey = dateIso.substring(0, 7)

            val userDoc = db.collection("users").document(ownerAdminUid)
            val dayCloseRef = userDoc.collection("day_closes").document(dateIso)
            if (markedByRole == "MANAGER") {
                require(dateIso >= PayrollCalculator.todayIso()) {
                    "Previous day is locked. Only Admin can edit past days."
                }
                val closeSnap = dayCloseRef.get().await()
                if (closeSnap.exists() && closeSnap.getBoolean("closed") == true) {
                    throw IllegalStateException(
                        "This day is closed. Only Admin can edit closed day records."
                    )
                }
            }

            val attendanceCol = userDoc.collection("attendance")
            val existingIds = existingMonthRecords
                .filter { it.dateIso == dateIso }
                .map { it.id }
                .toSet()

            val dailyRef = userDoc.collection("daily_attendance").document(dateIso)
            val dailyExists = dailyRef.get().await().exists()

            val batch = db.batch()
            for (mark in marks) {
                val docId = "${dateIso}_${mark.employeeId}"
                val docRef = attendanceCol.document(docId)
                val cleanNote = mark.note.trim().take(200)
                val alreadyExists = existingIds.contains(docId) || docRef.get().await().exists()
                if (alreadyExists) {
                    batch.update(
                        docRef,
                        mapOf(
                            "employeeName" to mark.employeeName.trim().take(80),
                            "employeeCode" to mark.employeeCode.trim().take(20),
                            "status" to mark.status.name,
                            "note" to cleanNote,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.set(
                        docRef,
                        mapOf(
                            "userId" to ownerAdminUid,
                            "employeeId" to mark.employeeId,
                            "employeeCode" to mark.employeeCode.trim().take(20),
                            "employeeName" to mark.employeeName.trim().take(80),
                            "dateIso" to dateIso,
                            "monthKey" to monthKey,
                            "status" to mark.status.name,
                            "note" to cleanNote,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            val dailyMarksList = marks.map { mark ->
                mapOf(
                    "employeeId" to mark.employeeId,
                    "employeeCode" to mark.employeeCode.trim().take(20),
                    "employeeName" to mark.employeeName.trim().take(80),
                    "status" to mark.status.name,
                    "note" to mark.note.trim().take(200)
                )
            }
            val cleanRole = if (markedByRole == "MANAGER") "MANAGER" else "ADMIN"
            val cleanMarkedByName = markedByName.trim().ifBlank { cleanRole }.take(80)
            if (dailyExists) {
                batch.update(
                    dailyRef,
                    mapOf(
                        "marks" to dailyMarksList,
                        "markedByRole" to cleanRole,
                        "markedByName" to cleanMarkedByName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    dailyRef,
                    mapOf(
                        "userId" to ownerAdminUid,
                        "dateIso" to dateIso,
                        "monthKey" to monthKey,
                        "marks" to dailyMarksList,
                        "markedByRole" to cleanRole,
                        "markedByName" to cleanMarkedByName,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordPaymentTransaction(
        userId: String,
        summary: EmployeeMonthlyPayrollSummary,
        type: PaymentTransactionType,
        amountPkr: Double,
        dateDisplay: String,
        note: String,
        existingEntry: PayrollEntry?
    ): Result<Unit> {
        val monthKey = summary.monthInfo.monthKey
        val empId = summary.employee.id
        val path = "users/$userId/payment_transactions"
        return try {
            val uid = requireUserId(userId)
            val roundedAmount = PayrollCalculator.round2(amountPkr)
            require(roundedAmount > 0.0 && roundedAmount <= 10_000_000.0) {
                "Amount must be greater than 0 PKR."
            }
            require(PayrollCalculator.isValidDisplayDate(dateDisplay)) {
                "Payment date must be in DD-MM-YYYY format."
            }
            val dateIso = PayrollCalculator.displayToIsoDate(dateDisplay)
            val cleanNote = note.trim().take(200)

            val txCol = db.collection("users").document(uid).collection("payment_transactions")
            val txRef = txCol.document()

            val entryId = "${monthKey}_${empId}"
            val entryRef = db.collection("users").document(uid)
                .collection("payroll_entries").document(entryId)
            val entryExists = existingEntry != null || entryRef.get().await().exists()

            val newExtraPayments = summary.extraPayments +
                if (type == PaymentTransactionType.EXTRA_PAYMENT) roundedAmount else 0.0
            val newExtraDeductions = summary.extraDeductions +
                if (type == PaymentTransactionType.EXTRA_DEDUCTION) roundedAmount else 0.0
            val newOtherAdjustments = PayrollCalculator.round2(newExtraPayments - newExtraDeductions)
            val newAdvances = PayrollCalculator.round2(
                summary.advancePayments +
                    if (type == PaymentTransactionType.ADVANCE) roundedAmount else 0.0
            )
            val newSalaryPaid = PayrollCalculator.round2(
                summary.salaryPaid +
                    if (type == PaymentTransactionType.SALARY_PAYMENT) roundedAmount else 0.0
            )
            val newNetSalary = if (summary.finalized) {
                summary.netSalaryPayable
            } else {
                PayrollCalculator.round2(
                    summary.monthlyBasicSalary -
                        summary.absentDeductions -
                        summary.unpaidLeaveDeductions +
                        newOtherAdjustments -
                        newAdvances
                )
            }
            val newStatus = when {
                newSalaryPaid <= 0.0 -> PaymentStatus.PENDING.name
                newSalaryPaid + 0.01 >= newNetSalary -> PaymentStatus.PAID.name
                else -> PaymentStatus.PARTIAL.name
            }
            val lastPayDate = if (type == PaymentTransactionType.SALARY_PAYMENT) {
                dateDisplay
            } else {
                summary.lastPaymentDate
            }

            val batch = db.batch()
            batch.set(
                txRef,
                mapOf(
                    "userId" to uid,
                    "monthKey" to monthKey,
                    "employeeId" to empId,
                    "employeeCode" to summary.employee.employeeCode,
                    "employeeName" to summary.employee.name,
                    "type" to type.name,
                    "amountPkr" to roundedAmount,
                    "dateDisplay" to dateDisplay,
                    "dateIso" to dateIso,
                    "note" to cleanNote,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (entryExists) {
                batch.update(
                    entryRef,
                    mapOf(
                        "employeeCode" to summary.employee.employeeCode,
                        "employeeName" to summary.employee.name,
                        "otherAdjustmentsPkr" to newOtherAdjustments,
                        "advancePaymentsPkr" to newAdvances,
                        "salaryPaidPkr" to newSalaryPaid,
                        "paymentStatus" to newStatus,
                        "lastPaymentDate" to lastPayDate,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    entryRef,
                    buildPayrollEntryCreateMap(
                        uid = uid,
                        summary = summary.copy(
                            otherAdjustments = newOtherAdjustments,
                            advancePayments = newAdvances,
                            salaryPaid = newSalaryPaid,
                            netSalaryPayable = newNetSalary,
                            paymentStatus = PaymentStatus.fromRaw(newStatus),
                            lastPaymentDate = lastPayDate
                        ),
                        finalized = false
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markPaymentStatus(
        userId: String,
        summary: EmployeeMonthlyPayrollSummary,
        targetStatus: PaymentStatus,
        dateDisplay: String,
        existingEntry: PayrollEntry?
    ): Result<Unit> {
        return try {
            val uid = requireUserId(userId)
            if (targetStatus == PaymentStatus.PAID && summary.remainingBalance > 0.01) {
                return recordPaymentTransaction(
                    userId = uid,
                    summary = summary,
                    type = PaymentTransactionType.SALARY_PAYMENT,
                    amountPkr = summary.remainingBalance,
                    dateDisplay = dateDisplay,
                    note = "Marked as Paid",
                    existingEntry = existingEntry
                )
            }
            val monthKey = summary.monthInfo.monthKey
            val entryId = "${monthKey}_${summary.employee.id}"
            val entryRef = db.collection("users").document(uid)
                .collection("payroll_entries").document(entryId)
            val entryExists = existingEntry != null || entryRef.get().await().exists()
            if (entryExists) {
                entryRef.update(
                    mapOf(
                        "paymentStatus" to targetStatus.name,
                        "lastPaymentDate" to if (targetStatus == PaymentStatus.PAID) dateDisplay else summary.lastPaymentDate,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                entryRef.set(
                    buildPayrollEntryCreateMap(
                        uid = uid,
                        summary = summary.copy(
                            paymentStatus = targetStatus,
                            lastPaymentDate = if (targetStatus == PaymentStatus.PAID) dateDisplay else ""
                        ),
                        finalized = false
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$userId/payroll_entries")
            Result.failure(e)
        }
    }

    suspend fun updatePaymentTransaction(
        userId: String,
        transaction: PaymentTransaction,
        newType: PaymentTransactionType = transaction.transactionType(),
        newAmountPkr: Double,
        newDateDisplay: String,
        newNote: String,
        summary: EmployeeMonthlyPayrollSummary,
        existingEntry: PayrollEntry?
    ): Result<Unit> {
        val roundedAmount = PayrollCalculator.round2(newAmountPkr)
        if (roundedAmount <= 0.0) {
            return deletePaymentTransaction(
                userId = userId,
                transaction = transaction,
                summary = summary,
                existingEntry = existingEntry
            )
        }
        val path = "users/$userId/payment_transactions/${transaction.id}"
        return try {
            val uid = requireUserId(userId)
            require(transaction.id.isNotBlank()) { "Transaction ID is required." }
            require(roundedAmount <= 10_000_000.0) { "Amount cannot exceed 10,000,000 PKR." }
            require(PayrollCalculator.isValidDisplayDate(newDateDisplay)) {
                "Date must be in DD-MM-YYYY format."
            }
            val dateIso = PayrollCalculator.displayToIsoDate(newDateDisplay)
            val cleanNote = newNote.trim().take(200)
            val monthKey = transaction.monthKey.ifBlank { summary.monthInfo.monthKey }
            val empId = transaction.employeeId.ifBlank { summary.employee.id }

            val userDoc = db.collection("users").document(uid)
            val monthTxList = userDoc.collection("payment_transactions")
                .whereEqualTo("monthKey", monthKey)
                .get()
                .await()
                .toObjects(PaymentTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { it.employeeId == empId }

            val updatedTxList = monthTxList.map { item ->
                if (item.id == transaction.id) {
                    item.copy(
                        type = newType.name,
                        amountPkr = roundedAmount,
                        dateDisplay = newDateDisplay,
                        dateIso = dateIso,
                        note = cleanNote
                    )
                } else {
                    item
                }
            }

            val txRef = userDoc.collection("payment_transactions").document(transaction.id)
            val entryRef = userDoc.collection("payroll_entries").document("${monthKey}_${empId}")
            val entrySnap = entryRef.get().await()

            val batch = db.batch()
            batch.update(
                txRef,
                mapOf(
                    "type" to newType.name,
                    "amountPkr" to roundedAmount,
                    "dateDisplay" to newDateDisplay,
                    "dateIso" to dateIso,
                    "note" to cleanNote,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            applyRecalculatedEntryToBatch(
                batch = batch,
                entryRef = entryRef,
                entrySnap = entrySnap,
                existingEntry = existingEntry,
                summary = summary,
                remainingEmpTransactions = updatedTxList
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePaymentTransaction(
        userId: String,
        transaction: PaymentTransaction,
        summary: EmployeeMonthlyPayrollSummary,
        existingEntry: PayrollEntry?
    ): Result<Unit> {
        val path = "users/$userId/payment_transactions/${transaction.id}"
        return try {
            val uid = requireUserId(userId)
            require(transaction.id.isNotBlank()) { "Transaction ID is required." }
            val monthKey = transaction.monthKey.ifBlank { summary.monthInfo.monthKey }
            val empId = transaction.employeeId.ifBlank { summary.employee.id }

            val userDoc = db.collection("users").document(uid)
            val monthTxList = userDoc.collection("payment_transactions")
                .whereEqualTo("monthKey", monthKey)
                .get()
                .await()
                .toObjects(PaymentTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { it.employeeId == empId }

            val remainingTxList = monthTxList.filterNot { it.id == transaction.id }
            val txRef = userDoc.collection("payment_transactions").document(transaction.id)
            val entryRef = userDoc.collection("payroll_entries").document("${monthKey}_${empId}")
            val entrySnap = entryRef.get().await()

            val batch = db.batch()
            batch.delete(txRef)
            applyRecalculatedEntryToBatch(
                batch = batch,
                entryRef = entryRef,
                entrySnap = entrySnap,
                existingEntry = existingEntry,
                summary = summary,
                remainingEmpTransactions = remainingTxList
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun resetEmployeeAdvancesToZero(
        userId: String,
        monthKey: String,
        summary: EmployeeMonthlyPayrollSummary,
        existingEntry: PayrollEntry?
    ): Result<Int> = resetEmployeeTransactionsByTypeToZero(
        userId = userId,
        monthKey = monthKey,
        summary = summary,
        targetType = PaymentTransactionType.ADVANCE,
        existingEntry = existingEntry
    )

    suspend fun resetEmployeeTransactionsByTypeToZero(
        userId: String,
        monthKey: String,
        summary: EmployeeMonthlyPayrollSummary,
        targetType: PaymentTransactionType,
        existingEntry: PayrollEntry?
    ): Result<Int> {
        val path = "users/$userId/payment_transactions"
        return try {
            val uid = requireUserId(userId)
            val empId = summary.employee.id
            val userDoc = db.collection("users").document(uid)
            val monthTxList = userDoc.collection("payment_transactions")
                .whereEqualTo("monthKey", monthKey)
                .get()
                .await()
                .toObjects(PaymentTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { it.employeeId == empId }

            val matchingTxs = monthTxList.filter { it.transactionType() == targetType }
            val remainingTxList = monthTxList.filterNot { it.transactionType() == targetType }
            val entryRef = userDoc.collection("payroll_entries").document("${monthKey}_${empId}")
            val entrySnap = entryRef.get().await()

            val batch = db.batch()
            for (tx in matchingTxs) {
                if (tx.id.isNotBlank()) {
                    batch.delete(userDoc.collection("payment_transactions").document(tx.id))
                }
            }
            applyRecalculatedEntryToBatch(
                batch = batch,
                entryRef = entryRef,
                entrySnap = entrySnap,
                existingEntry = existingEntry,
                summary = summary,
                remainingEmpTransactions = remainingTxList
            )
            batch.commit().await()
            Result.success(matchingTxs.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun applyRecalculatedEntryToBatch(
        batch: com.google.firebase.firestore.WriteBatch,
        entryRef: com.google.firebase.firestore.DocumentReference,
        entrySnap: DocumentSnapshot,
        existingEntry: PayrollEntry?,
        summary: EmployeeMonthlyPayrollSummary,
        remainingEmpTransactions: List<PaymentTransaction>
    ) {
        if (!entrySnap.exists()) return
        val extraPayments = PayrollCalculator.round2(
            remainingEmpTransactions
                .filter { it.transactionType() == PaymentTransactionType.EXTRA_PAYMENT }
                .sumOf { it.amountPkr }
        )
        val extraDeductions = PayrollCalculator.round2(
            remainingEmpTransactions
                .filter { it.transactionType() == PaymentTransactionType.EXTRA_DEDUCTION }
                .sumOf { it.amountPkr }
        )
        val newOtherAdjustments = PayrollCalculator.round2(extraPayments - extraDeductions)
        val newAdvances = PayrollCalculator.round2(
            remainingEmpTransactions
                .filter { it.transactionType() == PaymentTransactionType.ADVANCE }
                .sumOf { it.amountPkr }
        )
        val newSalaryPaid = PayrollCalculator.round2(
            remainingEmpTransactions
                .filter { it.transactionType() == PaymentTransactionType.SALARY_PAYMENT }
                .sumOf { it.amountPkr }
        )
        val lastPayDate = remainingEmpTransactions
            .filter { it.transactionType() == PaymentTransactionType.SALARY_PAYMENT }
            .maxByOrNull { it.dateIso }
            ?.dateDisplay
            .orEmpty()

        val isFinalized = if (entrySnap.exists()) {
            entrySnap.getBoolean("finalized") == true
        } else {
            existingEntry?.finalized == true
        }
        val baseBasic = if (isFinalized && entrySnap.exists()) {
            entrySnap.getDouble("frozenBasicSalaryPkr") ?: summary.monthlyBasicSalary
        } else {
            summary.monthlyBasicSalary
        }
        val baseAttDeductions = if (isFinalized && entrySnap.exists()) {
            entrySnap.getDouble("frozenAttendanceDeductions") ?: summary.totalAttendanceDeductions
        } else {
            summary.totalAttendanceDeductions
        }
        val newNetSalary = PayrollCalculator.round2(
            baseBasic - baseAttDeductions + newOtherAdjustments - newAdvances
        )
        val newStatus = when {
            newSalaryPaid <= 0.0 -> PaymentStatus.PENDING.name
            newSalaryPaid + 0.01 >= newNetSalary -> PaymentStatus.PAID.name
            else -> PaymentStatus.PARTIAL.name
        }

        val updates = mutableMapOf<String, Any>(
            "otherAdjustmentsPkr" to newOtherAdjustments,
            "advancePaymentsPkr" to newAdvances,
            "salaryPaidPkr" to newSalaryPaid,
            "paymentStatus" to newStatus,
            "lastPaymentDate" to lastPayDate,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isFinalized) {
            updates["frozenNetSalary"] = newNetSalary
        }
        batch.update(entryRef, updates)
    }

    suspend fun updateEmployeeBasicSalaryFromPayroll(
        userId: String,
        summary: EmployeeMonthlyPayrollSummary,
        newBasicSalaryPkr: Double,
        existingEntry: PayrollEntry?
    ): Result<Unit> {
        val monthKey = summary.monthInfo.monthKey
        val empId = summary.employee.id
        val path = "users/$userId/employees/$empId"
        return try {
            val uid = requireUserId(userId)
            val roundedBasic = PayrollCalculator.round2(newBasicSalaryPkr)
            require(roundedBasic in 0.0..10_000_000.0) {
                "Basic salary must be between 0 and 10,000,000 PKR."
            }

            val userDoc = db.collection("users").document(uid)
            val empRef = userDoc.collection("employees").document(empId)
            val entryRef = userDoc.collection("payroll_entries").document("${monthKey}_${empId}")
            val entrySnap = entryRef.get().await()

            val batch = db.batch()
            if (!summary.finalized) {
                batch.update(
                    empRef,
                    mapOf(
                        "basicSalaryPkr" to roundedBasic,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            if (entrySnap.exists()) {
                val workingDays = summary.monthInfo.totalWorkingDays.coerceAtLeast(1)
                val newDaily = PayrollCalculator.calculateDailySalary(roundedBasic, workingDays)
                val isFinalized = entrySnap.getBoolean("finalized") == true
                val absentDays = if (isFinalized) {
                    (entrySnap.getLong("frozenAbsentDays") ?: summary.absentDays.toLong()).toInt()
                } else {
                    summary.absentDays
                }
                val unpaidLeaves = if (isFinalized) {
                    (entrySnap.getLong("frozenUnpaidLeaves") ?: summary.unpaidLeaves.toLong()).toInt()
                } else {
                    summary.unpaidLeaves
                }
                val newAttDed = PayrollCalculator.round2((absentDays + unpaidLeaves) * newDaily)
                val newNetSalary = PayrollCalculator.round2(
                    roundedBasic - newAttDed + summary.otherAdjustments - summary.advancePayments
                )
                val newStatus = when {
                    summary.salaryPaid <= 0.0 -> PaymentStatus.PENDING.name
                    summary.salaryPaid + 0.01 >= newNetSalary -> PaymentStatus.PAID.name
                    else -> PaymentStatus.PARTIAL.name
                }
                val entryUpdates = mutableMapOf<String, Any>(
                    "paymentStatus" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (isFinalized) {
                    entryUpdates["frozenBasicSalaryPkr"] = roundedBasic
                    entryUpdates["frozenDailySalary"] = newDaily
                    entryUpdates["frozenAttendanceDeductions"] = newAttDed
                    entryUpdates["frozenNetSalary"] = newNetSalary
                }
                batch.update(entryRef, entryUpdates)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setEmployeeCategoryTotal(
        userId: String,
        monthKey: String,
        summary: EmployeeMonthlyPayrollSummary,
        targetType: PaymentTransactionType,
        targetTotalPkr: Double,
        existingEntry: PayrollEntry?
    ): Result<Unit> {
        val path = "users/$userId/payment_transactions"
        return try {
            val uid = requireUserId(userId)
            val roundedTarget = PayrollCalculator.round2(targetTotalPkr)
            require(roundedTarget in 0.0..10_000_000.0) {
                "Amount must be between 0 and 10,000,000 PKR."
            }

            val empId = summary.employee.id
            val userDoc = db.collection("users").document(uid)
            val monthTxList = userDoc.collection("payment_transactions")
                .whereEqualTo("monthKey", monthKey)
                .get()
                .await()
                .toObjects(PaymentTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { it.employeeId == empId }

            val matchingTxs = monthTxList.filter { it.transactionType() == targetType }
            val keptTxs = monthTxList.filterNot { it.transactionType() == targetType }.toMutableList()
            val entryRef = userDoc.collection("payroll_entries").document("${monthKey}_${empId}")
            val entrySnap = entryRef.get().await()

            val batch = db.batch()
            for (tx in matchingTxs) {
                if (tx.id.isNotBlank()) {
                    batch.delete(userDoc.collection("payment_transactions").document(tx.id))
                }
            }

            val todayIso = PayrollCalculator.todayIso()
            val todayDisplay = PayrollCalculator.isoToDisplayDate(todayIso)
            if (roundedTarget > 0.0) {
                val newTxRef = userDoc.collection("payment_transactions").document()
                val note = "Adjusted by Admin"
                batch.set(
                    newTxRef,
                    mapOf(
                        "userId" to uid,
                        "monthKey" to monthKey,
                        "employeeId" to empId,
                        "employeeCode" to summary.employee.employeeCode,
                        "employeeName" to summary.employee.name,
                        "type" to targetType.name,
                        "amountPkr" to roundedTarget,
                        "dateDisplay" to todayDisplay,
                        "dateIso" to todayIso,
                        "note" to note,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                keptTxs.add(
                    PaymentTransaction(
                        id = newTxRef.id,
                        userId = uid,
                        monthKey = monthKey,
                        employeeId = empId,
                        employeeCode = summary.employee.employeeCode,
                        employeeName = summary.employee.name,
                        type = targetType.name,
                        amountPkr = roundedTarget,
                        dateDisplay = todayDisplay,
                        dateIso = todayIso,
                        note = note
                    )
                )
            }

            if (entrySnap.exists()) {
                applyRecalculatedEntryToBatch(
                    batch = batch,
                    entryRef = entryRef,
                    entrySnap = entrySnap,
                    existingEntry = existingEntry,
                    summary = summary,
                    remainingEmpTransactions = keptTxs
                )
            } else if (roundedTarget > 0.0) {
                val extraPayments = PayrollCalculator.round2(
                    keptTxs.filter { it.transactionType() == PaymentTransactionType.EXTRA_PAYMENT }.sumOf { it.amountPkr }
                )
                val extraDeductions = PayrollCalculator.round2(
                    keptTxs.filter { it.transactionType() == PaymentTransactionType.EXTRA_DEDUCTION }.sumOf { it.amountPkr }
                )
                val newOtherAdj = PayrollCalculator.round2(extraPayments - extraDeductions)
                val newAdvances = PayrollCalculator.round2(
                    keptTxs.filter { it.transactionType() == PaymentTransactionType.ADVANCE }.sumOf { it.amountPkr }
                )
                val newPaid = PayrollCalculator.round2(
                    keptTxs.filter { it.transactionType() == PaymentTransactionType.SALARY_PAYMENT }.sumOf { it.amountPkr }
                )
                val newNet = PayrollCalculator.round2(
                    summary.monthlyBasicSalary - summary.totalAttendanceDeductions + newOtherAdj - newAdvances
                )
                val newStatus = when {
                    newPaid <= 0.0 -> PaymentStatus.PENDING
                    newPaid + 0.01 >= newNet -> PaymentStatus.PAID
                    else -> PaymentStatus.PARTIAL
                }
                val lastPayDate = keptTxs
                    .filter { it.transactionType() == PaymentTransactionType.SALARY_PAYMENT }
                    .maxByOrNull { it.dateIso }
                    ?.dateDisplay
                    .orEmpty()
                batch.set(
                    entryRef,
                    buildPayrollEntryCreateMap(
                        uid = uid,
                        summary = summary.copy(
                            otherAdjustments = newOtherAdj,
                            advancePayments = newAdvances,
                            salaryPaid = newPaid,
                            netSalaryPayable = newNet,
                            paymentStatus = newStatus,
                            lastPaymentDate = lastPayDate
                        ),
                        finalized = false
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun setEmployeeTotalDeductions(
        userId: String,
        monthKey: String,
        summary: EmployeeMonthlyPayrollSummary,
        targetTotalDeductionsPkr: Double,
        existingEntry: PayrollEntry?
    ): Result<Unit> {
        val path = "users/$userId/payroll_entries"
        return try {
            val uid = requireUserId(userId)
            val roundedTarget = PayrollCalculator.round2(targetTotalDeductionsPkr)
            require(roundedTarget in 0.0..10_000_000.0) {
                "Deduction amount must be between 0 and 10,000,000 PKR."
            }

            val empId = summary.employee.id
            val userDoc = db.collection("users").document(uid)
            val monthTxList = userDoc.collection("payment_transactions")
                .whereEqualTo("monthKey", monthKey)
                .get()
                .await()
                .toObjects(PaymentTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { it.employeeId == empId }

            val existingExtraDedTxs = monthTxList.filter { it.transactionType() == PaymentTransactionType.EXTRA_DEDUCTION }
            val keptTxs = monthTxList.filterNot { it.transactionType() == PaymentTransactionType.EXTRA_DEDUCTION }.toMutableList()
            val entryRef = userDoc.collection("payroll_entries").document("${monthKey}_${empId}")
            val entrySnap = entryRef.get().await()

            val batch = db.batch()
            for (tx in existingExtraDedTxs) {
                if (tx.id.isNotBlank()) {
                    batch.delete(userDoc.collection("payment_transactions").document(tx.id))
                }
            }

            val isFinalized = summary.finalized || (entrySnap.exists() && entrySnap.getBoolean("finalized") == true)
            var updatedAttendanceDeductions = summary.totalAttendanceDeductions

            if (isFinalized) {
                if (roundedTarget < updatedAttendanceDeductions) {
                    updatedAttendanceDeductions = roundedTarget
                }
            } else if (roundedTarget + 0.001 < summary.totalAttendanceDeductions) {
                val empAttendance = userDoc.collection("attendance")
                    .whereEqualTo("monthKey", monthKey)
                    .get()
                    .await()
                    .toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter {
                        it.employeeId == empId &&
                            !PayrollCalculator.isFriday(it.dateIso) &&
                            (it.attendanceStatus() == AttendanceStatus.ABSENT ||
                                it.attendanceStatus() == AttendanceStatus.UNPAID_LEAVE)
                    }
                    .sortedByDescending { it.dateIso }

                val daily = summary.dailySalary
                val keepCount = if (daily <= 0.0 || roundedTarget <= 0.0) {
                    0
                } else {
                    kotlin.math.floor((roundedTarget + 0.01) / daily).toInt().coerceIn(0, empAttendance.size)
                }
                val toConvert = empAttendance.take((empAttendance.size - keepCount).coerceAtLeast(0))
                updatedAttendanceDeductions = PayrollCalculator.round2(keepCount * daily)

                for (rec in toConvert) {
                    val attRef = userDoc.collection("attendance").document(rec.id)
                    val updatedNote = if (rec.note.isBlank()) {
                        "Deduction adjusted by Admin"
                    } else {
                        "${rec.note.take(170)} (Waived)"
                    }.take(200)
                    batch.update(
                        attRef,
                        mapOf(
                            "status" to AttendanceStatus.PAID_LEAVE.name,
                            "note" to updatedNote,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    val dailyRef = userDoc.collection("daily_attendance").document(rec.dateIso)
                    val dailySnap = dailyRef.get().await()
                    if (dailySnap.exists()) {
                        val dailyDoc = dailySnap.toObject(
                            DailyAttendanceDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        if (dailyDoc != null) {
                            val newMarks = dailyDoc.marks.map { m ->
                                val updatedM = if (m.employeeId == empId) {
                                    m.copy(status = AttendanceStatus.PAID_LEAVE.name, note = updatedNote)
                                } else m
                                mapOf(
                                    "employeeId" to updatedM.employeeId,
                                    "employeeCode" to updatedM.employeeCode,
                                    "employeeName" to updatedM.employeeName,
                                    "status" to updatedM.status,
                                    "note" to updatedM.note
                                )
                            }
                            batch.update(
                                dailyRef,
                                mapOf(
                                    "marks" to newMarks,
                                    "markedByRole" to "ADMIN",
                                    "markedByName" to "Admin",
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                }
            }

            val neededExtraDed = PayrollCalculator.round2((roundedTarget - updatedAttendanceDeductions).coerceAtLeast(0.0))
            val todayIso = PayrollCalculator.todayIso()
            val todayDisplay = PayrollCalculator.isoToDisplayDate(todayIso)
            if (neededExtraDed > 0.0) {
                val txRef = userDoc.collection("payment_transactions").document()
                val note = "Adjusted Deduction by Admin"
                batch.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "monthKey" to monthKey,
                        "employeeId" to empId,
                        "employeeCode" to summary.employee.employeeCode,
                        "employeeName" to summary.employee.name,
                        "type" to PaymentTransactionType.EXTRA_DEDUCTION.name,
                        "amountPkr" to neededExtraDed,
                        "dateDisplay" to todayDisplay,
                        "dateIso" to todayIso,
                        "note" to note,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                keptTxs.add(
                    PaymentTransaction(
                        id = txRef.id,
                        userId = uid,
                        monthKey = monthKey,
                        employeeId = empId,
                        employeeCode = summary.employee.employeeCode,
                        employeeName = summary.employee.name,
                        type = PaymentTransactionType.EXTRA_DEDUCTION.name,
                        amountPkr = neededExtraDed,
                        dateDisplay = todayDisplay,
                        dateIso = todayIso,
                        note = note
                    )
                )
            }

            val extraPayments = PayrollCalculator.round2(
                keptTxs.filter { it.transactionType() == PaymentTransactionType.EXTRA_PAYMENT }.sumOf { it.amountPkr }
            )
            val newOtherAdj = PayrollCalculator.round2(extraPayments - neededExtraDed)
            val newAdvances = PayrollCalculator.round2(
                keptTxs.filter { it.transactionType() == PaymentTransactionType.ADVANCE }.sumOf { it.amountPkr }
            )
            val newPaid = PayrollCalculator.round2(
                keptTxs.filter { it.transactionType() == PaymentTransactionType.SALARY_PAYMENT }.sumOf { it.amountPkr }
            )
            val newNet = PayrollCalculator.round2(
                summary.monthlyBasicSalary - updatedAttendanceDeductions + newOtherAdj - newAdvances
            )
            val newStatus = when {
                newPaid <= 0.0 -> PaymentStatus.PENDING.name
                newPaid + 0.01 >= newNet -> PaymentStatus.PAID.name
                else -> PaymentStatus.PARTIAL.name
            }
            val lastPayDate = keptTxs
                .filter { it.transactionType() == PaymentTransactionType.SALARY_PAYMENT }
                .maxByOrNull { it.dateIso }
                ?.dateDisplay
                .orEmpty()

            if (entrySnap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "otherAdjustmentsPkr" to newOtherAdj,
                    "advancePaymentsPkr" to newAdvances,
                    "salaryPaidPkr" to newPaid,
                    "paymentStatus" to newStatus,
                    "lastPaymentDate" to lastPayDate,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (isFinalized) {
                    updates["frozenAttendanceDeductions"] = updatedAttendanceDeductions
                    updates["frozenNetSalary"] = newNet
                }
                batch.update(entryRef, updates)
            } else if (neededExtraDed > 0.0) {
                batch.set(
                    entryRef,
                    buildPayrollEntryCreateMap(
                        uid = uid,
                        summary = summary.copy(
                            totalAttendanceDeductions = updatedAttendanceDeductions,
                            otherAdjustments = newOtherAdj,
                            advancePayments = newAdvances,
                            salaryPaid = newPaid,
                            netSalaryPayable = newNet,
                            paymentStatus = PaymentStatus.fromRaw(newStatus),
                            lastPaymentDate = lastPayDate
                        ),
                        finalized = false
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSingleEmployeeAttendanceDay(
        userId: String,
        employee: Employee,
        dateIso: String,
        newStatus: AttendanceStatus,
        newNote: String
    ): Result<Unit> {
        val path = "users/$userId/attendance/${dateIso}_${employee.id}"
        return try {
            val uid = requireUserId(userId)
            require(!PayrollCalculator.isFriday(dateIso)) {
                "Friday is a paid weekly holiday and cannot be marked."
            }
            val monthKey = dateIso.substring(0, 7)
            val cleanNote = newNote.trim().take(200)
            val userDoc = db.collection("users").document(uid)
            val attRef = userDoc.collection("attendance").document("${dateIso}_${employee.id}")
            val dailyRef = userDoc.collection("daily_attendance").document(dateIso)

            val attSnap = attRef.get().await()
            val dailySnap = dailyRef.get().await()

            val batch = db.batch()
            if (attSnap.exists()) {
                batch.update(
                    attRef,
                    mapOf(
                        "employeeName" to employee.name.trim().take(80),
                        "employeeCode" to employee.employeeCode.trim().take(20),
                        "status" to newStatus.name,
                        "note" to cleanNote,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    attRef,
                    mapOf(
                        "userId" to uid,
                        "employeeId" to employee.id,
                        "employeeCode" to employee.employeeCode.trim().take(20),
                        "employeeName" to employee.name.trim().take(80),
                        "dateIso" to dateIso,
                        "monthKey" to monthKey,
                        "status" to newStatus.name,
                        "note" to cleanNote,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val existingMarks = if (dailySnap.exists()) {
                dailySnap.toObject(
                    DailyAttendanceDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.marks.orEmpty()
            } else {
                emptyList()
            }
            val updatedItem = DailyAttendanceMarkItem(
                employeeId = employee.id,
                employeeCode = employee.employeeCode.trim().take(20),
                employeeName = employee.name.trim().take(80),
                status = newStatus.name,
                note = cleanNote
            )
            val mergedMarks = (existingMarks.filterNot { it.employeeId == employee.id } + updatedItem)
                .sortedBy { it.employeeCode }
                .map { m ->
                    mapOf(
                        "employeeId" to m.employeeId,
                        "employeeCode" to m.employeeCode,
                        "employeeName" to m.employeeName,
                        "status" to m.status,
                        "note" to m.note
                    )
                }

            if (dailySnap.exists()) {
                batch.update(
                    dailyRef,
                    mapOf(
                        "marks" to mergedMarks,
                        "markedByRole" to "ADMIN",
                        "markedByName" to "Admin",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    dailyRef,
                    mapOf(
                        "userId" to uid,
                        "dateIso" to dateIso,
                        "monthKey" to monthKey,
                        "marks" to mergedMarks,
                        "markedByRole" to "ADMIN",
                        "markedByName" to "Admin",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun finalizeAndLockMonth(
        userId: String,
        monthKey: String,
        summaries: List<EmployeeMonthlyPayrollSummary>,
        existingEntries: Map<String, PayrollEntry>
    ): Result<Unit> {
        val path = "users/$userId/monthly_payrolls/$monthKey"
        return try {
            val uid = requireUserId(userId)
            val metaRef = db.collection("users").document(uid)
                .collection("monthly_payrolls").document(monthKey)
            val metaExists = metaRef.get().await().exists()
            val entriesCol = db.collection("users").document(uid).collection("payroll_entries")

            val batch = db.batch()
            if (metaExists) {
                batch.update(
                    metaRef,
                    mapOf(
                        "locked" to true,
                        "notes" to "Finalized & Locked",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    metaRef,
                    mapOf(
                        "userId" to uid,
                        "monthKey" to monthKey,
                        "locked" to true,
                        "notes" to "Finalized & Locked",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            for (summary in summaries) {
                val entryId = "${monthKey}_${summary.employee.id}"
                val entryRef = entriesCol.document(entryId)
                val exists = existingEntries.containsKey(summary.employee.id) || entryRef.get().await().exists()
                if (exists) {
                    batch.update(
                        entryRef,
                        mapOf(
                            "employeeCode" to summary.employee.employeeCode,
                            "employeeName" to summary.employee.name,
                            "finalized" to true,
                            "frozenBasicSalaryPkr" to summary.monthlyBasicSalary,
                            "frozenCalendarDays" to summary.monthInfo.totalCalendarDays.toLong(),
                            "frozenFridays" to summary.monthInfo.totalFridays.toLong(),
                            "frozenWorkingDays" to summary.monthInfo.totalWorkingDays.toLong(),
                            "frozenPresentDays" to summary.presentDays.toLong(),
                            "frozenAbsentDays" to summary.absentDays.toLong(),
                            "frozenPaidLeaves" to summary.paidLeaves.toLong(),
                            "frozenUnpaidLeaves" to summary.unpaidLeaves.toLong(),
                            "frozenDailySalary" to summary.dailySalary,
                            "frozenAttendanceDeductions" to summary.totalAttendanceDeductions,
                            "frozenNetSalary" to summary.netSalaryPayable,
                            "otherAdjustmentsPkr" to summary.otherAdjustments,
                            "advancePaymentsPkr" to summary.advancePayments,
                            "salaryPaidPkr" to summary.salaryPaid,
                            "paymentStatus" to summary.paymentStatus.name,
                            "lastPaymentDate" to summary.lastPaymentDate,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.set(entryRef, buildPayrollEntryCreateMap(uid, summary, finalized = true))
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun unlockMonth(
        userId: String,
        monthKey: String,
        existingEntries: List<PayrollEntry>
    ): Result<Unit> {
        val path = "users/$userId/monthly_payrolls/$monthKey"
        return try {
            val uid = requireUserId(userId)
            val metaRef = db.collection("users").document(uid)
                .collection("monthly_payrolls").document(monthKey)
            val metaExists = metaRef.get().await().exists()
            val entriesCol = db.collection("users").document(uid).collection("payroll_entries")

            val batch = db.batch()
            if (metaExists) {
                batch.update(
                    metaRef,
                    mapOf(
                        "locked" to false,
                        "notes" to "Unlocked for correction",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    metaRef,
                    mapOf(
                        "userId" to uid,
                        "monthKey" to monthKey,
                        "locked" to false,
                        "notes" to "Unlocked for correction",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            for (entry in existingEntries) {
                if (entry.id.isNotBlank()) {
                    batch.update(
                        entriesCol.document(entry.id),
                        mapOf(
                            "finalized" to false,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun exportFullBackupJson(userId: String): Result<String> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val userDoc = db.collection("users").document(uid)

            val settingsSnap = userDoc.collection("settings").get().await()
            val employeesSnap = userDoc.collection("employees").get().await()
            val attendanceSnap = userDoc.collection("attendance").get().await()
            val metasSnap = userDoc.collection("monthly_payrolls").get().await()
            val entriesSnap = userDoc.collection("payroll_entries").get().await()
            val txSnap = userDoc.collection("payment_transactions").get().await()

            val root = JSONObject().apply {
                put("app", "MashaAllah Traders Attendance")
                put("version", 1)
                put("exportedAtIso", PayrollCalculator.todayIso())
                put("settings", docsToJsonArray(settingsSnap.documents))
                put("employees", docsToJsonArray(employeesSnap.documents))
                put("attendance", docsToJsonArray(attendanceSnap.documents))
                put("monthly_payrolls", docsToJsonArray(metasSnap.documents))
                put("payroll_entries", docsToJsonArray(entriesSnap.documents))
                put("payment_transactions", docsToJsonArray(txSnap.documents))
            }
            Result.success(root.toString(2))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun restoreFromBackupJson(userId: String, jsonString: String): Result<Int> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val root = JSONObject(jsonString)
            val userDoc = db.collection("users").document(uid)
            val operations = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>()

            fun queueCollection(key: String, builder: (JSONObject) -> Map<String, Any>) {
                val arr = root.optJSONArray(key) ?: return
                val col = userDoc.collection(key)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val docId = obj.optString("_docId").takeIf { it.isNotBlank() } ?: continue
                    val payload = builder(obj)
                    operations.add(col.document(docId) to payload)
                }
            }

            queueCollection("settings") { obj ->
                mapOf(
                    "userId" to uid,
                    "companyName" to obj.optString("companyName", "MashaAllah Traders").take(80),
                    "nextEmployeeSeq" to obj.optLong("nextEmployeeSeq", 1L).coerceAtLeast(1L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            queueCollection("employees") { obj ->
                mapOf(
                    "userId" to uid,
                    "employeeCode" to obj.optString("employeeCode", "MT-001").take(20),
                    "name" to obj.optString("name", "Staff").take(80),
                    "mobile" to obj.optString("mobile", "").take(25),
                    "basicSalaryPkr" to obj.optDouble("basicSalaryPkr", 0.0),
                    "joiningDate" to obj.optString("joiningDate", "01-01-2026").take(10),
                    "active" to obj.optBoolean("active", true),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            queueCollection("attendance") { obj ->
                mapOf(
                    "userId" to uid,
                    "employeeId" to obj.optString("employeeId"),
                    "employeeCode" to obj.optString("employeeCode").take(20),
                    "employeeName" to obj.optString("employeeName").take(80),
                    "dateIso" to obj.optString("dateIso"),
                    "monthKey" to obj.optString("monthKey"),
                    "status" to obj.optString("status", "PRESENT"),
                    "note" to obj.optString("note", "").take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            queueCollection("monthly_payrolls") { obj ->
                mapOf(
                    "userId" to uid,
                    "monthKey" to obj.optString("monthKey"),
                    "locked" to obj.optBoolean("locked", false),
                    "notes" to obj.optString("notes", "").take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            queueCollection("payroll_entries") { obj ->
                mapOf(
                    "userId" to uid,
                    "monthKey" to obj.optString("monthKey"),
                    "employeeId" to obj.optString("employeeId"),
                    "employeeCode" to obj.optString("employeeCode").take(20),
                    "employeeName" to obj.optString("employeeName").take(80),
                    "finalized" to obj.optBoolean("finalized", false),
                    "frozenBasicSalaryPkr" to obj.optDouble("frozenBasicSalaryPkr", 0.0),
                    "frozenCalendarDays" to obj.optLong("frozenCalendarDays", 0L),
                    "frozenFridays" to obj.optLong("frozenFridays", 0L),
                    "frozenWorkingDays" to obj.optLong("frozenWorkingDays", 0L),
                    "frozenPresentDays" to obj.optLong("frozenPresentDays", 0L),
                    "frozenAbsentDays" to obj.optLong("frozenAbsentDays", 0L),
                    "frozenPaidLeaves" to obj.optLong("frozenPaidLeaves", 0L),
                    "frozenUnpaidLeaves" to obj.optLong("frozenUnpaidLeaves", 0L),
                    "frozenDailySalary" to obj.optDouble("frozenDailySalary", 0.0),
                    "frozenAttendanceDeductions" to obj.optDouble("frozenAttendanceDeductions", 0.0),
                    "frozenNetSalary" to obj.optDouble("frozenNetSalary", 0.0),
                    "otherAdjustmentsPkr" to obj.optDouble("otherAdjustmentsPkr", 0.0),
                    "advancePaymentsPkr" to obj.optDouble("advancePaymentsPkr", 0.0),
                    "salaryPaidPkr" to obj.optDouble("salaryPaidPkr", 0.0),
                    "paymentStatus" to obj.optString("paymentStatus", "PENDING"),
                    "lastPaymentDate" to obj.optString("lastPaymentDate", "").take(10),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            queueCollection("payment_transactions") { obj ->
                mapOf(
                    "userId" to uid,
                    "monthKey" to obj.optString("monthKey"),
                    "employeeId" to obj.optString("employeeId"),
                    "employeeCode" to obj.optString("employeeCode").take(20),
                    "employeeName" to obj.optString("employeeName").take(80),
                    "type" to obj.optString("type", "SALARY_PAYMENT"),
                    "amountPkr" to obj.optDouble("amountPkr", 1.0),
                    "dateDisplay" to obj.optString("dateDisplay"),
                    "dateIso" to obj.optString("dateIso"),
                    "note" to obj.optString("note", "").take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }

            // Firestore batch limit is 500 writes
            for (chunk in operations.chunked(400)) {
                val batch = db.batch()
                for ((ref, payload) in chunk) {
                    batch.set(ref, payload)
                }
                batch.commit().await()
            }
            Result.success(operations.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun docsToJsonArray(docs: List<DocumentSnapshot>): JSONArray {
        val arr = JSONArray()
        for (doc in docs) {
            val obj = JSONObject()
            obj.put("_docId", doc.id)
            val data = doc.data ?: emptyMap()
            for ((k, v) in data) {
                if (k == "createdAt" || k == "updatedAt" || k == "userId") continue
                obj.put(k, v)
            }
            arr.put(obj)
        }
        return arr
    }

    private fun buildPayrollEntryCreateMap(
        uid: String,
        summary: EmployeeMonthlyPayrollSummary,
        finalized: Boolean
    ): Map<String, Any> = mapOf(
        "userId" to uid,
        "monthKey" to summary.monthInfo.monthKey,
        "employeeId" to summary.employee.id,
        "employeeCode" to summary.employee.employeeCode,
        "employeeName" to summary.employee.name,
        "finalized" to finalized,
        "frozenBasicSalaryPkr" to summary.monthlyBasicSalary,
        "frozenCalendarDays" to summary.monthInfo.totalCalendarDays.toLong(),
        "frozenFridays" to summary.monthInfo.totalFridays.toLong(),
        "frozenWorkingDays" to summary.monthInfo.totalWorkingDays.toLong(),
        "frozenPresentDays" to summary.presentDays.toLong(),
        "frozenAbsentDays" to summary.absentDays.toLong(),
        "frozenPaidLeaves" to summary.paidLeaves.toLong(),
        "frozenUnpaidLeaves" to summary.unpaidLeaves.toLong(),
        "frozenDailySalary" to summary.dailySalary,
        "frozenAttendanceDeductions" to summary.totalAttendanceDeductions,
        "frozenNetSalary" to summary.netSalaryPayable,
        "otherAdjustmentsPkr" to summary.otherAdjustments,
        "advancePaymentsPkr" to summary.advancePayments,
        "salaryPaidPkr" to summary.salaryPaid,
        "paymentStatus" to summary.paymentStatus.name,
        "lastPaymentDate" to summary.lastPaymentDate,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    // ==================== MANAGER ACCOUNTS & SHARED TEAM SYNC ====================

    fun observeManagers(adminUid: String): Flow<List<ManagerAccount>> {
        val path = "users/$adminUid/managers"
        return safeSnapshotFlow(
            userId = adminUid,
            path = path,
            upstream = db.collection("users").document(adminUid).collection("managers")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ManagerAccount::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name }
                }
        )
    }

    suspend fun addManager(
        adminUid: String,
        name: String,
        mobile: String,
        password: String,
        companyName: String,
        existingManagers: List<ManagerAccount>
    ): Result<Unit> {
        val path = "users/$adminUid/managers"
        return try {
            val uid = requireUserId(adminUid)
            val cleanName = name.trim()
            val normMobile = ManagerAuthUtils.normalizeMobile(mobile)
            val cleanCompany = companyName.trim().ifBlank { "MashaAllah Traders" }.take(80)
            require(cleanName.length in 1..80) { "Manager name must be 1 to 80 characters." }
            require(ManagerAuthUtils.isValidMobile(normMobile)) {
                "Enter a valid mobile number (7 to 15 digits)."
            }
            require(password.length in 6..64) {
                "Password must be at least 6 characters."
            }
            require(existingManagers.none { it.mobile == normMobile }) {
                "A Manager with this mobile number already exists."
            }

            val loginToken = ManagerAuthUtils.computeLoginToken(normMobile, password)
            val mgrRef = db.collection("users").document(uid).collection("managers").document()
            val loginRef = db.collection("manager_logins").document(loginToken)

            val batch = db.batch()
            batch.set(
                mgrRef,
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "mobile" to normMobile,
                    "loginToken" to loginToken,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                loginRef,
                mapOf(
                    "adminUid" to uid,
                    "managerId" to mgrRef.id,
                    "managerName" to cleanName,
                    "mobile" to normMobile,
                    "companyName" to cleanCompany,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateManagerPassword(
        adminUid: String,
        manager: ManagerAccount,
        newPassword: String,
        companyName: String
    ): Result<Unit> {
        val path = "users/$adminUid/managers/${manager.id}"
        return try {
            val uid = requireUserId(adminUid)
            require(newPassword.length in 6..64) {
                "New password must be at least 6 characters."
            }
            val cleanCompany = companyName.trim().ifBlank { "MashaAllah Traders" }.take(80)
            val newToken = ManagerAuthUtils.computeLoginToken(manager.mobile, newPassword)
            val mgrRef = db.collection("users").document(uid).collection("managers").document(manager.id)
            val oldLoginRef = db.collection("manager_logins").document(manager.loginToken)
            val newLoginRef = db.collection("manager_logins").document(newToken)

            val batch = db.batch()
            if (manager.loginToken.isNotBlank() && manager.loginToken != newToken) {
                batch.delete(oldLoginRef)
            }
            if (newLoginRef.get().await().exists()) {
                batch.update(
                    newLoginRef,
                    mapOf(
                        "managerName" to manager.name,
                        "mobile" to manager.mobile,
                        "companyName" to cleanCompany,
                        "active" to manager.active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    newLoginRef,
                    mapOf(
                        "adminUid" to uid,
                        "managerId" to manager.id,
                        "managerName" to manager.name,
                        "mobile" to manager.mobile,
                        "companyName" to cleanCompany,
                        "active" to manager.active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.update(
                mgrRef,
                mapOf(
                    "loginToken" to newToken,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setManagerActive(
        adminUid: String,
        manager: ManagerAccount,
        active: Boolean,
        companyName: String
    ): Result<Unit> {
        val path = "users/$adminUid/managers/${manager.id}"
        return try {
            val uid = requireUserId(adminUid)
            val cleanCompany = companyName.trim().ifBlank { "MashaAllah Traders" }.take(80)
            val mgrRef = db.collection("users").document(uid).collection("managers").document(manager.id)
            val loginRef = db.collection("manager_logins").document(manager.loginToken)
            val loginExists = loginRef.get().await().exists()

            val batch = db.batch()
            batch.update(
                mgrRef,
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (loginExists) {
                batch.update(
                    loginRef,
                    mapOf(
                        "managerName" to manager.name,
                        "mobile" to manager.mobile,
                        "companyName" to cleanCompany,
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    loginRef,
                    mapOf(
                        "adminUid" to uid,
                        "managerId" to manager.id,
                        "managerName" to manager.name,
                        "mobile" to manager.mobile,
                        "companyName" to cleanCompany,
                        "active" to active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteManager(adminUid: String, manager: ManagerAccount): Result<Unit> {
        val path = "users/$adminUid/managers/${manager.id}"
        return try {
            val uid = requireUserId(adminUid)
            val batch = db.batch()
            batch.delete(db.collection("users").document(uid).collection("managers").document(manager.id))
            if (manager.loginToken.length == 64) {
                batch.delete(db.collection("manager_logins").document(manager.loginToken))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun authenticateManager(mobile: String, password: String): Result<AppSession> {
        val path = "manager_logins"
        return try {
            val currentUid = requireSignedInUid()
            val normMobile = ManagerAuthUtils.normalizeMobile(mobile)
            require(ManagerAuthUtils.isValidMobile(normMobile)) {
                "Enter a valid mobile number."
            }
            require(password.length >= 4) {
                "Enter your password."
            }
            val loginToken = ManagerAuthUtils.computeLoginToken(normMobile, password)
            val loginSnap = db.collection("manager_logins").document(loginToken).get().await()
            if (!loginSnap.exists()) {
                return Result.failure(IllegalArgumentException("Invalid mobile number or password."))
            }
            val active = loginSnap.getBoolean("active") == true
            if (!active) {
                return Result.failure(IllegalStateException("This Manager account has been disabled by Admin."))
            }
            val adminUid = loginSnap.getString("adminUid").orEmpty()
            val managerId = loginSnap.getString("managerId").orEmpty()
            val managerName = loginSnap.getString("managerName").orEmpty().ifBlank { "Manager" }
            val companyName = loginSnap.getString("companyName").orEmpty().ifBlank { "MashaAllah Traders" }
            if (adminUid.isBlank() || managerId.isBlank()) {
                return Result.failure(IllegalStateException("Manager account record is incomplete."))
            }

            val memberRef = db.collection("users").document(adminUid)
                .collection("manager_memberships").document(currentUid)
            val existingMember = memberRef.get().await()
            if (existingMember.exists()) {
                memberRef.update(
                    mapOf(
                        "managerId" to managerId,
                        "managerName" to managerName,
                        "loginToken" to loginToken,
                        "active" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                memberRef.set(
                    mapOf(
                        "adminUid" to adminUid,
                        "memberUid" to currentUid,
                        "managerId" to managerId,
                        "managerName" to managerName,
                        "loginToken" to loginToken,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(
                AppSession(
                    role = UserRole.MANAGER,
                    authUid = currentUid,
                    adminUid = adminUid,
                    managerId = managerId,
                    managerName = managerName,
                    managerMobile = normMobile,
                    companyName = companyName,
                    loginToken = loginToken
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun syncTeamRoster(
        adminUid: String,
        companyName: String,
        employees: List<Employee>
    ): Result<Unit> {
        val path = "users/$adminUid/team_roster/current"
        return try {
            val uid = requireUserId(adminUid)
            val cleanCompany = companyName.trim().ifBlank { "MashaAllah Traders" }.take(80)
            val staffList = employees.take(500).map { emp ->
                mapOf(
                    "id" to emp.id,
                    "employeeCode" to emp.employeeCode.take(20),
                    "name" to emp.name.take(80),
                    "joiningDate" to emp.joiningDate.take(10),
                    "active" to emp.active
                )
            }
            val docRef = db.collection("users").document(uid)
                .collection("team_roster").document("current")
            if (docRef.get().await().exists()) {
                docRef.update(
                    mapOf(
                        "companyName" to cleanCompany,
                        "staff" to staffList,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "companyName" to cleanCompany,
                        "staff" to staffList,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncMissingDailyAttendanceDocs(
        adminUid: String,
        records: List<AttendanceRecord>
    ): Result<Unit> {
        val path = "users/$adminUid/daily_attendance"
        return try {
            val uid = requireUserId(adminUid)
            val grouped = records.groupBy { it.dateIso }
            if (grouped.isEmpty()) return Result.success(Unit)
            val col = db.collection("users").document(uid).collection("daily_attendance")
            for ((dateIso, dayRecords) in grouped) {
                if (PayrollCalculator.isFriday(dateIso) || dayRecords.isEmpty()) continue
                val docRef = col.document(dateIso)
                if (!docRef.get().await().exists()) {
                    val monthKey = dateIso.substring(0, 7)
                    val marksList = dayRecords.take(500).map { rec ->
                        mapOf(
                            "employeeId" to rec.employeeId,
                            "employeeCode" to rec.employeeCode.take(20),
                            "employeeName" to rec.employeeName.take(80),
                            "status" to rec.status,
                            "note" to rec.note.take(200)
                        )
                    }
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "dateIso" to dateIso,
                            "monthKey" to monthKey,
                            "marks" to marksList,
                            "markedByRole" to "ADMIN",
                            "markedByName" to "Admin",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeTeamRoster(adminUid: String): Flow<TeamRosterDoc?> {
        val path = "users/$adminUid/team_roster/current"
        return safeSnapshotFlow(
            userId = adminUid,
            path = path,
            requireOwnerUid = false,
            upstream = db.collection("users").document(adminUid)
                .collection("team_roster").document("current")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            TeamRosterDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
        )
    }

    fun observeDailyAttendanceDoc(adminUid: String, dateIso: String): Flow<DailyAttendanceDoc?> {
        val path = "users/$adminUid/daily_attendance/$dateIso"
        return safeSnapshotFlow(
            userId = adminUid,
            path = path,
            requireOwnerUid = false,
            upstream = db.collection("users").document(adminUid)
                .collection("daily_attendance").document(dateIso)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            DailyAttendanceDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
        )
    }

    suspend fun fetchMonthDailyAttendance(
        adminUid: String,
        monthKey: String,
        source: Source = Source.DEFAULT
    ): Result<List<AttendanceRecord>> {
        val path = "users/$adminUid/daily_attendance"
        return try {
            requireSignedInUid()
            val workingDates = PayrollCalculator.listDatesInMonth(monthKey)
                .filter { !PayrollCalculator.isFriday(it) }
            val col = db.collection("users").document(adminUid).collection("daily_attendance")
            val docs = coroutineScope {
                workingDates.map { dateIso ->
                    async {
                        val snap = col.document(dateIso).get(source).await()
                        if (snap.exists()) {
                            snap.toObject(
                                DailyAttendanceDoc::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        } else null
                    }
                }.awaitAll()
            }
            val records = docs.filterNotNull().flatMap { doc ->
                doc.marks.map { item ->
                    item.toAttendanceRecord(adminUid, doc.dateIso, doc.monthKey)
                }
            }
            Result.success(records)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    fun observeAdminStaffSubmissions(adminUid: String): Flow<List<StaffSubmission>> {
        val path = "users/$adminUid/staff_submissions"
        return safeSnapshotFlow(
            userId = adminUid,
            path = path,
            requireOwnerUid = true,
            upstream = db.collection("users").document(adminUid)
                .collection("staff_submissions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StaffSubmission::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        )
    }

    fun observeManagerStaffSubmissions(
        adminUid: String,
        managerAuthUid: String
    ): Flow<List<StaffSubmission>> {
        val path = "users/$adminUid/staff_submissions"
        return safeSnapshotFlow(
            userId = adminUid,
            path = path,
            requireOwnerUid = false,
            upstream = db.collection("users").document(adminUid)
                .collection("staff_submissions")
                .whereEqualTo("submittedByAuthUid", managerAuthUid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StaffSubmission::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        )
    }

    suspend fun submitNewStaffAsManager(
        adminUid: String,
        managerId: String,
        managerName: String,
        name: String,
        mobile: String,
        proposedSalaryPkr: Double,
        joiningDate: String
    ): Result<Unit> {
        val path = "users/$adminUid/staff_submissions"
        return try {
            val authUid = requireSignedInUid()
            val cleanName = name.trim()
            val cleanMobile = mobile.trim()
            val cleanJoining = joiningDate.trim()
            val cleanManagerName = managerName.trim().ifBlank { "Manager" }.take(80)
            require(cleanName.length in 1..80) { "Staff name must be 1 to 80 characters." }
            require(cleanMobile.length <= 25) { "Mobile number must be 25 characters or less." }
            require(proposedSalaryPkr in 0.0..10_000_000.0) { "Proposed salary must be valid." }
            require(PayrollCalculator.isValidDisplayDate(cleanJoining)) {
                "Joining date must be DD-MM-YYYY."
            }

            val docRef = db.collection("users").document(adminUid)
                .collection("staff_submissions").document()
            docRef.set(
                mapOf(
                    "userId" to adminUid,
                    "submittedByAuthUid" to authUid,
                    "submittedByManagerId" to managerId.ifBlank { "manager" }.take(128),
                    "submittedByName" to cleanManagerName,
                    "name" to cleanName,
                    "mobile" to cleanMobile,
                    "proposedSalaryPkr" to PayrollCalculator.round2(proposedSalaryPkr),
                    "joiningDate" to cleanJoining,
                    "status" to "PENDING",
                    "assignedEmployeeId" to "",
                    "assignedEmployeeCode" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncPendingStaffSubmissionsToAdmin(
        adminUid: String,
        forceServer: Boolean = false
    ): Result<Int> {
        val path = "users/$adminUid/staff_submissions"
        return try {
            importMutex.withLock {
                val uid = requireUserId(adminUid)
                val source = if (forceServer) Source.SERVER else Source.DEFAULT
                val userDoc = db.collection("users").document(uid)
                val pendingSnap = userDoc.collection("staff_submissions")
                    .whereEqualTo("status", "PENDING")
                    .get(source)
                    .await()
                val pendingDocs = pendingSnap.toObjects(
                    StaffSubmission::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (pendingDocs.isEmpty()) {
                    return@withLock Result.success(0)
                }

                val employeesSnap = userDoc.collection("employees").get(source).await()
                val existingEmployees = employeesSnap.toObjects(
                    Employee::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).toMutableList()

                val settingsRef = userDoc.collection("settings").document("company")
                val settingsSnap = settingsRef.get(source).await()
                val companyName = if (settingsSnap.exists()) {
                    settingsSnap.getString("companyName").orEmpty().ifBlank { "MashaAllah Traders" }
                } else {
                    "MashaAllah Traders"
                }

                val maxExistingSeq = existingEmployees.mapNotNull { emp ->
                    emp.employeeCode.removePrefix("MT-").toLongOrNull()
                }.maxOrNull() ?: 0L
                val currentSettingSeq = if (settingsSnap.exists()) {
                    settingsSnap.getLong("nextEmployeeSeq") ?: 1L
                } else {
                    1L
                }
                var nextSeq = maxOf(currentSettingSeq, maxExistingSeq + 1L)

                val batch = db.batch()
                var importedCount = 0
                for (sub in pendingDocs) {
                    if (sub.id.isBlank() || sub.name.isBlank()) continue
                    val employeeCode = String.format(Locale.US, "MT-%03d", nextSeq)
                    nextSeq += 1L
                    val empRef = userDoc.collection("employees").document()
                    val cleanName = sub.name.trim().take(80)
                    val cleanMobile = sub.mobile.trim().take(25)
                    val cleanJoining = sub.joiningDate.trim().take(10)
                    val cleanSalary = PayrollCalculator.round2(sub.proposedSalaryPkr.coerceIn(0.0, 10_000_000.0))

                    batch.set(
                        empRef,
                        mapOf(
                            "userId" to uid,
                            "employeeCode" to employeeCode,
                            "name" to cleanName,
                            "mobile" to cleanMobile,
                            "basicSalaryPkr" to cleanSalary,
                            "joiningDate" to cleanJoining,
                            "active" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.update(
                        userDoc.collection("staff_submissions").document(sub.id),
                        mapOf(
                            "status" to "SYNCED",
                            "assignedEmployeeId" to empRef.id,
                            "assignedEmployeeCode" to employeeCode,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    existingEmployees.add(
                        Employee(
                            id = empRef.id,
                            userId = uid,
                            employeeCode = employeeCode,
                            name = cleanName,
                            mobile = cleanMobile,
                            basicSalaryPkr = cleanSalary,
                            joiningDate = cleanJoining,
                            active = true
                        )
                    )
                    importedCount += 1
                }

                if (importedCount == 0) {
                    return@withLock Result.success(0)
                }

                if (settingsSnap.exists()) {
                    batch.update(
                        settingsRef,
                        mapOf(
                            "nextEmployeeSeq" to nextSeq,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.set(
                        settingsRef,
                        mapOf(
                            "userId" to uid,
                            "companyName" to companyName.take(80),
                            "nextEmployeeSeq" to nextSeq,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()

                syncTeamRoster(uid, companyName, existingEmployees)
                Result.success(importedCount)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncAdminFromServer(
        adminUid: String,
        monthKey: String
    ): Result<AdminSyncSummary> {
        val path = "users/$adminUid"
        return try {
            val uid = requireUserId(adminUid)
            withTimeoutOrNull(4000L) {
                db.waitForPendingWrites().await()
            }

            val importedCount = syncPendingStaffSubmissionsToAdmin(uid, forceServer = true).getOrThrow()

            val userDoc = db.collection("users").document(uid)
            val employeesSnap = userDoc.collection("employees").get(Source.SERVER).await()
            val freshEmployees = employeesSnap.toObjects(
                Employee::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).sortedBy { it.employeeCode }

            val settingsSnap = userDoc.collection("settings").document("company").get(Source.SERVER).await()
            val companyName = if (settingsSnap.exists()) {
                settingsSnap.getString("companyName").orEmpty().ifBlank { "MashaAllah Traders" }
            } else {
                "MashaAllah Traders"
            }

            // Reconcile any Manager-marked daily_attendance docs against attendance collection on server
            val dailyDocs = userDoc.collection("daily_attendance")
                .whereEqualTo("monthKey", monthKey)
                .get(Source.SERVER)
                .await()
                .toObjects(
                    DailyAttendanceDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            val attSnap = userDoc.collection("attendance")
                .whereEqualTo("monthKey", monthKey)
                .get(Source.SERVER)
                .await()
            val existingAttMap = attSnap.toObjects(
                AttendanceRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).associateBy { it.id }

            var reconciled = 0
            val attCol = userDoc.collection("attendance")
            val reconcileOps = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>()
            for (dayDoc in dailyDocs) {
                if (PayrollCalculator.isFriday(dayDoc.dateIso)) continue
                for (mark in dayDoc.marks) {
                    if (mark.employeeId.isBlank()) continue
                    val docId = "${dayDoc.dateIso}_${mark.employeeId}"
                    val existing = existingAttMap[docId]
                    if (existing == null) {
                        reconcileOps.add(
                            attCol.document(docId) to mapOf(
                                "userId" to uid,
                                "employeeId" to mark.employeeId,
                                "employeeCode" to mark.employeeCode.trim().take(20),
                                "employeeName" to mark.employeeName.trim().take(80),
                                "dateIso" to dayDoc.dateIso,
                                "monthKey" to dayDoc.monthKey,
                                "status" to mark.status,
                                "note" to mark.note.trim().take(200),
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }
            if (reconcileOps.isNotEmpty()) {
                for (chunk in reconcileOps.chunked(400)) {
                    val batch = db.batch()
                    for ((ref, payload) in chunk) {
                        batch.set(ref, payload)
                    }
                    batch.commit().await()
                }
                reconciled = reconcileOps.size
            }

            syncTeamRoster(uid, companyName, freshEmployees)
            Result.success(
                AdminSyncSummary(
                    importedStaffCount = importedCount,
                    totalEmployees = freshEmployees.size,
                    reconciledAttendanceCount = reconciled
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun syncManagerFromServer(
        adminUid: String,
        managerAuthUid: String,
        monthKey: String
    ): Result<ManagerSyncSummary> {
        val path = "users/$adminUid"
        return try {
            requireSignedInUid()
            withTimeoutOrNull(4000L) {
                db.waitForPendingWrites().await()
            }

            val rosterSnap = db.collection("users").document(adminUid)
                .collection("team_roster").document("current")
                .get(Source.SERVER)
                .await()
            val roster = if (rosterSnap.exists()) {
                rosterSnap.toObject(
                    TeamRosterDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else null

            val subsSnap = db.collection("users").document(adminUid)
                .collection("staff_submissions")
                .whereEqualTo("submittedByAuthUid", managerAuthUid)
                .get(Source.SERVER)
                .await()
            val pendingCount = subsSnap.toObjects(
                StaffSubmission::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).count { it.status == "PENDING" }

            val monthRecords = fetchMonthDailyAttendance(
                adminUid = adminUid,
                monthKey = monthKey,
                source = Source.SERVER
            ).getOrThrow()

            val monthDayCloses = fetchMonthDayCloses(
                adminUid = adminUid,
                monthKey = monthKey,
                source = Source.SERVER
            ).getOrDefault(emptyList())

            Result.success(
                ManagerSyncSummary(
                    totalStaffCount = roster?.staff?.size ?: 0,
                    pendingSubmissionCount = pendingCount,
                    monthRecords = monthRecords,
                    monthDayCloses = monthDayCloses
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    fun observeDayClosesForMonth(adminUid: String, monthKey: String): Flow<List<DayCloseDoc>> {
        val path = "users/$adminUid/day_closes"
        return safeSnapshotFlow(
            userId = adminUid,
            path = path,
            requireOwnerUid = true,
            upstream = db.collection("users").document(adminUid)
                .collection("day_closes")
                .whereEqualTo("monthKey", monthKey)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DayCloseDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
        )
    }

    fun observeDayCloseDoc(adminUid: String, dateIso: String): Flow<DayCloseDoc?> {
        val path = "users/$adminUid/day_closes/$dateIso"
        return safeSnapshotFlow(
            userId = adminUid,
            path = path,
            requireOwnerUid = false,
            upstream = db.collection("users").document(adminUid)
                .collection("day_closes").document(dateIso)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            DayCloseDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
        )
    }

    suspend fun fetchMonthDayCloses(
        adminUid: String,
        monthKey: String,
        source: Source = Source.DEFAULT
    ): Result<List<DayCloseDoc>> {
        val path = "users/$adminUid/day_closes"
        return try {
            requireSignedInUid()
            val dates = PayrollCalculator.listDatesInMonth(monthKey)
            val col = db.collection("users").document(adminUid).collection("day_closes")
            val docs = coroutineScope {
                dates.map { dateIso ->
                    async {
                        val snap = col.document(dateIso).get(source).await()
                        if (snap.exists()) {
                            snap.toObject(
                                DayCloseDoc::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        } else null
                    }
                }.awaitAll()
            }
            Result.success(docs.filterNotNull())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun setDayCloseStatus(
        ownerAdminUid: String,
        dateIso: String,
        closed: Boolean,
        actorRole: String,
        actorName: String
    ): Result<Unit> {
        val path = "users/$ownerAdminUid/day_closes/$dateIso"
        return try {
            requireSignedInUid()
            require(dateIso.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) {
                "Invalid date format."
            }
            val cleanRole = if (actorRole == "MANAGER") "MANAGER" else "ADMIN"
            val cleanName = actorName.trim().ifBlank { cleanRole }.take(80)
            val monthKey = dateIso.substring(0, 7)

            if (cleanRole == "MANAGER") {
                require(closed) {
                    "Only Admin can reopen a closed day."
                }
                require(dateIso == PayrollCalculator.todayIso()) {
                    "Manager can only close today's day before the next day starts."
                }
            }

            val ref = db.collection("users").document(ownerAdminUid)
                .collection("day_closes").document(dateIso)
            val existing = ref.get().await()
            if (existing.exists()) {
                if (cleanRole == "MANAGER" && existing.getBoolean("closed") == true) {
                    throw IllegalStateException("This day is already closed. Only Admin can reopen or edit it.")
                }
                ref.update(
                    mapOf(
                        "closed" to closed,
                        "closedByRole" to cleanRole,
                        "closedByName" to cleanName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to ownerAdminUid,
                        "dateIso" to dateIso,
                        "monthKey" to monthKey,
                        "closed" to closed,
                        "closedByRole" to cleanRole,
                        "closedByName" to cleanName,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
