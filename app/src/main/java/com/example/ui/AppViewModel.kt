package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.AppSession
import com.example.auth.SessionStore
import com.example.auth.UserRole
import com.example.data.AttendanceRepository
import com.example.domain.AttendanceMarkInput
import com.example.domain.AttendanceRecord
import com.example.domain.AttendanceStatus
import com.example.domain.CompanySettings
import com.example.domain.DailyAttendanceDoc
import com.example.domain.DayCloseDoc
import com.example.domain.Employee
import com.example.domain.EmployeeMonthlyPayrollSummary
import com.example.domain.ManagerAccount
import com.example.domain.MonthCalendarInfo
import com.example.domain.MonthlyPayrollMeta
import com.example.domain.PaymentStatus
import com.example.domain.PaymentTransaction
import com.example.domain.PaymentTransactionType
import com.example.domain.PayrollCalculator
import com.example.domain.PayrollEntry
import com.example.domain.StaffSubmission
import com.example.domain.TeamRosterDoc
import com.example.domain.TodayLeaveAlert
import com.example.sync.AutoSyncScheduler
import com.example.sync.AutoSyncTimeFormatter
import com.example.sync.NetworkConnectivityObserver
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class DashboardMetrics(
    val totalEmployees: Int,
    val totalActiveEmployees: Int,
    val totalInactiveEmployees: Int,
    val todayPresent: Int,
    val todayAbsent: Int,
    val todayOnLeave: Int,
    val todayIsFriday: Boolean,
    val todayDisplayDate: String,
    val currentMonthInfo: MonthCalendarInfo,
    val currentMonthSalaryTotal: Double,
    val totalSalaryDeductions: Double,
    val salaryPaid: Double,
    val remainingSalary: Double
)

data class AppDataSnapshot(
    val role: UserRole,
    val activeUserDisplayName: String,
    val companyName: String,
    val employees: List<Employee>,
    val managers: List<ManagerAccount>,
    val staffSubmissions: List<StaffSubmission>,
    val selectedMonthKey: String,
    val selectedDateIso: String,
    val monthInfo: MonthCalendarInfo,
    val monthLocked: Boolean,
    val monthAttendance: List<AttendanceRecord>,
    val todayAttendance: List<AttendanceRecord>,
    val payrollEntries: List<PayrollEntry>,
    val monthTransactions: List<PaymentTransaction>,
    val allMonthMetas: List<MonthlyPayrollMeta>,
    val payrollSummaries: List<EmployeeMonthlyPayrollSummary>,
    val dashboardMetrics: DashboardMetrics,
    val monthDayCloses: Map<String, DayCloseDoc> = emptyMap(),
    val todayDayClose: DayCloseDoc? = null,
    val todayLeaveAlerts: List<TodayLeaveAlert> = emptyList(),
    val todayLeaveSignature: String = ""
)

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(
    private val repository: AttendanceRepository,
    private val session: AppSession,
    private val appContext: Context,
    private val sessionStore: SessionStore
) : ViewModel() {

    private val adminUid: String = session.adminUid
    private val isAdmin: Boolean = session.role == UserRole.ADMIN
    private val connectivityObserver = NetworkConnectivityObserver(appContext)
    private val syncMutex = Mutex()
    private var lastCompletedAutoSyncAtMs: Long = sessionStore.getLastSyncEpochMillis()

    private val _selectedDateIso = MutableStateFlow(PayrollCalculator.todayIso())
    val selectedDateIso: StateFlow<String> = _selectedDateIso.asStateFlow()

    private val _selectedMonthKey = MutableStateFlow(PayrollCalculator.currentMonthKey())
    val selectedMonthKey: StateFlow<String> = _selectedMonthKey.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _isOnline = MutableStateFlow(connectivityObserver.isCurrentlyOnline())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _lastSyncText = MutableStateFlow(
        sessionStore.getLastSyncStatus() ?: "Auto-sync active (Every 30m)"
    )
    val lastSyncText: StateFlow<String> = _lastSyncText.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _acknowledgedLeaveSignature = MutableStateFlow(
        sessionStore.getAcknowledgedLeaveSignature().orEmpty()
    )
    val acknowledgedLeaveSignature: StateFlow<String> = _acknowledgedLeaveSignature.asStateFlow()

    private val todayIso: String = PayrollCalculator.todayIso()
    private val currentMonthKey: String = PayrollCalculator.currentMonthKey()

    private val _managerMonthRecords = MutableStateFlow<List<AttendanceRecord>>(emptyList())
    private val _managerMonthDayCloses = MutableStateFlow<List<DayCloseDoc>>(emptyList())
    private var lastSyncedRosterSignature: String? = null
    private val syncedDailyAttendanceKeys = mutableSetOf<String>()
    private val attemptedSubmissionImportIds = mutableSetOf<String>()
    private var lastAdminLocalTodaySaveAtMs: Long = 0L

    init {
        AutoSyncScheduler.schedulePeriodicSync(appContext)

        if (isAdmin) {
            viewModelScope.launch {
                repository.ensureDefaultSettings(adminUid)
            }
        } else {
            viewModelScope.launch {
                _selectedMonthKey.collect { mk ->
                    refreshManagerMonthAttendance(mk)
                }
            }
        }

        // Auto-sync immediately whenever mobile internet turns ON
        viewModelScope.launch {
            var wasOffline = !connectivityObserver.isCurrentlyOnline()
            connectivityObserver.observeOnlineState().collect { online ->
                _isOnline.value = online
                if (!online) {
                    wasOffline = true
                    _lastSyncText.value = "Offline · Auto-sync when internet ON"
                } else {
                    val shouldAutoSyncNow = wasOffline ||
                        (System.currentTimeMillis() - lastCompletedAutoSyncAtMs >= 2 * 60 * 1000L)
                    wasOffline = false
                    if (shouldAutoSyncNow) {
                        delay(1500L)
                        if (_isOnline.value) {
                            performCloudSync(isAuto = true)
                        }
                    } else {
                        val saved = sessionStore.getLastSyncStatus()
                        if (!saved.isNullOrBlank()) {
                            _lastSyncText.value = saved
                        }
                    }
                }
            }
        }

        // Foreground 30-minute auto-sync timer while app stays open
        viewModelScope.launch {
            while (isActive) {
                delay(30 * 60 * 1000L)
                if (_isOnline.value) {
                    performCloudSync(isAuto = true)
                }
            }
        }
    }

    private suspend fun refreshManagerMonthAttendance(monthKey: String) {
        val res = repository.fetchMonthDailyAttendance(adminUid, monthKey)
        res.onSuccess { records ->
            _managerMonthRecords.value = records
        }
        val closesRes = repository.fetchMonthDayCloses(adminUid, monthKey)
        closesRes.onSuccess { closes ->
            _managerMonthDayCloses.value = closes
        }
    }

    private fun <T> Flow<T>.unwrapFirestoreErrors(label: String): Flow<Result<T>> =
        map { Result.success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w("AppViewModel", "Error observing $label", rootError)
                emit(Result.failure(rootError))
            }

    @Suppress("UNCHECKED_CAST")
    private fun buildAdminUiState(): Flow<UiState<AppDataSnapshot>> {
        val employeesFlow = repository.observeEmployees(adminUid).unwrapFirestoreErrors("employees")
        val settingsFlow = repository.observeSettings(adminUid).unwrapFirestoreErrors("settings")
        val allMetasFlow = repository.observeAllMonthlyPayrollMetas(adminUid).unwrapFirestoreErrors("metas")
        val managersFlow = repository.observeManagers(adminUid).unwrapFirestoreErrors("managers")

        val todayAttendanceFlow = repository.observeAttendanceForMonth(adminUid, currentMonthKey)
            .unwrapFirestoreErrors("todayAttendance")
        val currentMonthEntriesFlow = repository.observePayrollEntriesForMonth(adminUid, currentMonthKey)
            .unwrapFirestoreErrors("currentEntries")
        val currentMonthTxFlow = repository.observeTransactionsForMonth(adminUid, currentMonthKey)
            .unwrapFirestoreErrors("currentTx")

        val selectedMonthAttendanceFlow = _selectedMonthKey
            .flatMapLatest { mk -> repository.observeAttendanceForMonth(adminUid, mk) }
            .unwrapFirestoreErrors("selectedMonthAttendance")

        val selectedMonthMetaFlow = _selectedMonthKey
            .flatMapLatest { mk -> repository.observeMonthlyPayrollMeta(adminUid, mk, requireOwnerUid = true) }
            .unwrapFirestoreErrors("selectedMonthMeta")

        val selectedMonthEntriesFlow = _selectedMonthKey
            .flatMapLatest { mk -> repository.observePayrollEntriesForMonth(adminUid, mk) }
            .unwrapFirestoreErrors("selectedMonthEntries")

        val selectedMonthTxFlow = _selectedMonthKey
            .flatMapLatest { mk -> repository.observeTransactionsForMonth(adminUid, mk) }
            .unwrapFirestoreErrors("selectedMonthTx")

        val staffSubmissionsFlow = repository.observeAdminStaffSubmissions(adminUid)
            .unwrapFirestoreErrors("staffSubmissions")

        val selectedMonthDayClosesFlow = _selectedMonthKey
            .flatMapLatest { mk -> repository.observeDayClosesForMonth(adminUid, mk) }
            .unwrapFirestoreErrors("selectedMonthDayCloses")

        val todayDayCloseFlow = repository.observeDayCloseDoc(adminUid, todayIso)
            .unwrapFirestoreErrors("todayDayClose")

        val todayDailyDocFlow = repository.observeDailyAttendanceDoc(adminUid, todayIso)
            .unwrapFirestoreErrors("todayDailyDoc")

        return combine(
            employeesFlow,
            settingsFlow,
            allMetasFlow,
            todayAttendanceFlow,
            currentMonthEntriesFlow,
            currentMonthTxFlow,
            selectedMonthAttendanceFlow,
            selectedMonthMetaFlow,
            selectedMonthEntriesFlow,
            selectedMonthTxFlow,
            managersFlow,
            staffSubmissionsFlow,
            selectedMonthDayClosesFlow,
            todayDayCloseFlow,
            todayDailyDocFlow,
            _selectedMonthKey,
            _selectedDateIso
        ) { values ->
            val empRes = values[0] as Result<List<Employee>>
            val setRes = values[1] as Result<CompanySettings?>
            val metasRes = values[2] as Result<List<MonthlyPayrollMeta>>
            val todayAttRes = values[3] as Result<List<AttendanceRecord>>
            val curEntriesRes = values[4] as Result<List<PayrollEntry>>
            val curTxRes = values[5] as Result<List<PaymentTransaction>>
            val selAttRes = values[6] as Result<List<AttendanceRecord>>
            val selMetaRes = values[7] as Result<MonthlyPayrollMeta?>
            val selEntriesRes = values[8] as Result<List<PayrollEntry>>
            val selTxRes = values[9] as Result<List<PaymentTransaction>>
            val managersRes = values[10] as Result<List<ManagerAccount>>
            val submissionsRes = values[11] as Result<List<StaffSubmission>>
            val selDayClosesRes = values[12] as Result<List<DayCloseDoc>>
            val todayDayCloseRes = values[13] as Result<DayCloseDoc?>
            val todayDailyDocRes = values[14] as Result<DailyAttendanceDoc?>
            val monthKey = values[15] as String
            val dateIso = values[16] as String

            val firstFailure = listOf(
                empRes, setRes, metasRes, todayAttRes, curEntriesRes,
                curTxRes, selAttRes, selMetaRes, selEntriesRes, selTxRes,
                managersRes, submissionsRes, selDayClosesRes, todayDayCloseRes,
                todayDailyDocRes
            ).firstOrNull { it.isFailure }

            if (firstFailure != null) {
                val errMsg = firstFailure.exceptionOrNull()?.localizedMessage ?: "Failed to sync Firestore data"
                return@combine UiState.Error(errMsg)
            }

            val employees = empRes.getOrThrow()
            val settings = setRes.getOrNull()
            val companyName = settings?.companyName ?: "MashaAllah Traders"
            val allMetas = metasRes.getOrThrow()
            val todayMonthAtt = todayAttRes.getOrThrow()
            val curEntries = curEntriesRes.getOrThrow()
            val curTx = curTxRes.getOrThrow()
            val selAtt = selAttRes.getOrThrow()
            val selMeta = selMetaRes.getOrNull()
            val selEntries = selEntriesRes.getOrThrow()
            val selTx = selTxRes.getOrThrow()
            val managers = managersRes.getOrThrow()
            val staffSubmissions = submissionsRes.getOrThrow()
            val monthDayClosesMap = selDayClosesRes.getOrThrow().associateBy { it.dateIso }
            val todayDayClose = todayDayCloseRes.getOrNull() ?: monthDayClosesMap[todayIso]
            val todayDailyDoc = todayDailyDocRes.getOrNull()

            scheduleAdminSharedSync(companyName, employees, todayMonthAtt + selAtt)
            scheduleStaffSubmissionImport(staffSubmissions)

            val monthInfo = PayrollCalculator.getMonthCalendarInfo(monthKey)
            val selEntryMap = selEntries.associateBy { it.employeeId }
            val summaries = employees.filter { emp ->
                PayrollCalculator.shouldIncludeEmployeeForMonth(
                    employee = emp,
                    monthKey = monthKey,
                    monthAttendance = selAtt,
                    existingEntry = selEntryMap[emp.id],
                    monthTransactions = selTx
                )
            }.map { emp ->
                PayrollCalculator.calculateEmployeeMonthlyPayroll(
                    employee = emp,
                    monthKey = monthKey,
                    monthAttendance = selAtt,
                    monthTransactions = selTx,
                    existingEntry = selEntryMap[emp.id]
                )
            }

            val curMonthInfo = PayrollCalculator.getMonthCalendarInfo(currentMonthKey)
            val curEntryMap = curEntries.associateBy { it.employeeId }
            val curSummaries = employees.filter { emp ->
                PayrollCalculator.shouldIncludeEmployeeForMonth(
                    employee = emp,
                    monthKey = currentMonthKey,
                    monthAttendance = todayMonthAtt,
                    existingEntry = curEntryMap[emp.id],
                    monthTransactions = curTx
                )
            }.map { emp ->
                PayrollCalculator.calculateEmployeeMonthlyPayroll(
                    employee = emp,
                    monthKey = currentMonthKey,
                    monthAttendance = todayMonthAtt,
                    monthTransactions = curTx,
                    existingEntry = curEntryMap[emp.id]
                )
            }

            val activeEmployees = employees.filter { it.active }
            val activeIds = activeEmployees.map { it.id }.toSet()
            val todayRecords = todayMonthAtt.filter { it.dateIso == todayIso && activeIds.contains(it.employeeId) }
            val todayIsFri = PayrollCalculator.isFriday(todayIso)

            val todayPresent = if (todayIsFri) activeEmployees.size else todayRecords.count {
                it.attendanceStatus() == AttendanceStatus.PRESENT
            }
            val todayAbsent = if (todayIsFri) 0 else todayRecords.count {
                it.attendanceStatus() == AttendanceStatus.ABSENT
            }
            val todayOnLeave = if (todayIsFri) 0 else todayRecords.count {
                it.attendanceStatus() == AttendanceStatus.PAID_LEAVE ||
                    it.attendanceStatus() == AttendanceStatus.UNPAID_LEAVE
            }

            val dailyMarksByEmpId = todayDailyDoc?.marks?.associateBy { it.employeeId }.orEmpty()
            val docRole = todayDailyDoc?.markedByRole?.ifBlank { "ADMIN" } ?: "ADMIN"
            val docMarkerName = todayDailyDoc?.markedByName.orEmpty()
            val empById = activeEmployees.associateBy { it.id }

            val todayLeaveAlerts = if (todayIsFri) {
                emptyList()
            } else {
                val mergedLeaveMap = LinkedHashMap<String, TodayLeaveAlert>()
                for (rec in todayRecords) {
                    val st = rec.attendanceStatus()
                    if (st == AttendanceStatus.PAID_LEAVE || st == AttendanceStatus.UNPAID_LEAVE) {
                        val dailyItem = dailyMarksByEmpId[rec.employeeId]
                        val useDocMarker = dailyItem != null && dailyItem.status == st.name
                        mergedLeaveMap[rec.employeeId] = TodayLeaveAlert(
                            employeeId = rec.employeeId,
                            employeeCode = rec.employeeCode,
                            employeeName = rec.employeeName,
                            status = st,
                            note = rec.note.ifBlank { dailyItem?.note.orEmpty() },
                            markedByRole = if (useDocMarker) docRole else "ADMIN",
                            markedByName = if (useDocMarker) docMarkerName else ""
                        )
                    }
                }
                for (item in todayDailyDoc?.marks.orEmpty()) {
                    if (!activeIds.contains(item.employeeId) || mergedLeaveMap.containsKey(item.employeeId)) continue
                    val st = AttendanceStatus.fromRaw(item.status)
                    if (st == AttendanceStatus.PAID_LEAVE || st == AttendanceStatus.UNPAID_LEAVE) {
                        val emp = empById[item.employeeId]
                        mergedLeaveMap[item.employeeId] = TodayLeaveAlert(
                            employeeId = item.employeeId,
                            employeeCode = emp?.employeeCode ?: item.employeeCode,
                            employeeName = emp?.name ?: item.employeeName,
                            status = st,
                            note = item.note,
                            markedByRole = docRole,
                            markedByName = docMarkerName
                        )
                    }
                }
                mergedLeaveMap.values.sortedBy { it.employeeCode }
            }
            val todayLeaveSignature = if (todayLeaveAlerts.isEmpty()) {
                ""
            } else {
                "$todayIso|" + todayLeaveAlerts.joinToString(";") {
                    "${it.employeeId}:${it.status.name}:${it.markedByRole}"
                }
            }

            val curSalaryTotal = PayrollCalculator.round2(curSummaries.sumOf { it.netSalaryPayable })
            val curDeductions = PayrollCalculator.round2(
                curSummaries.sumOf { it.totalAttendanceDeductions + it.extraDeductions }
            )
            val curPaid = PayrollCalculator.round2(curSummaries.sumOf { it.salaryPaid })
            val curRemaining = PayrollCalculator.round2(curSummaries.sumOf { it.remainingBalance })

            UiState.Success(
                AppDataSnapshot(
                    role = UserRole.ADMIN,
                    activeUserDisplayName = "Admin",
                    companyName = companyName,
                    employees = employees,
                    managers = managers,
                    staffSubmissions = staffSubmissions,
                    selectedMonthKey = monthKey,
                    selectedDateIso = dateIso,
                    monthInfo = monthInfo,
                    monthLocked = selMeta?.locked == true,
                    monthAttendance = selAtt,
                    todayAttendance = todayRecords,
                    payrollEntries = selEntries,
                    monthTransactions = selTx,
                    allMonthMetas = allMetas,
                    payrollSummaries = summaries,
                    dashboardMetrics = DashboardMetrics(
                        totalEmployees = employees.size,
                        totalActiveEmployees = activeEmployees.size,
                        totalInactiveEmployees = employees.size - activeEmployees.size,
                        todayPresent = todayPresent,
                        todayAbsent = todayAbsent,
                        todayOnLeave = todayOnLeave,
                        todayIsFriday = todayIsFri,
                        todayDisplayDate = PayrollCalculator.isoToDisplayDate(todayIso),
                        currentMonthInfo = curMonthInfo,
                        currentMonthSalaryTotal = curSalaryTotal,
                        totalSalaryDeductions = curDeductions,
                        salaryPaid = curPaid,
                        remainingSalary = curRemaining
                    ),
                    monthDayCloses = monthDayClosesMap,
                    todayDayClose = todayDayClose,
                    todayLeaveAlerts = todayLeaveAlerts,
                    todayLeaveSignature = todayLeaveSignature
                )
            )
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun buildManagerUiState(): Flow<UiState<AppDataSnapshot>> {
        val rosterFlow = repository.observeTeamRoster(adminUid).unwrapFirestoreErrors("teamRoster")
        val todayDocFlow = repository.observeDailyAttendanceDoc(adminUid, todayIso).unwrapFirestoreErrors("todayDaily")
        val selectedDateDocFlow = _selectedDateIso
            .flatMapLatest { d -> repository.observeDailyAttendanceDoc(adminUid, d) }
            .unwrapFirestoreErrors("selectedDaily")
        val selectedMonthMetaFlow = _selectedMonthKey
            .flatMapLatest { mk -> repository.observeMonthlyPayrollMeta(adminUid, mk, requireOwnerUid = false) }
            .unwrapFirestoreErrors("managerMonthMeta")
        val managerSubmissionsFlow = repository.observeManagerStaffSubmissions(adminUid, session.authUid)
            .unwrapFirestoreErrors("managerSubmissions")
        val todayDayCloseFlow = repository.observeDayCloseDoc(adminUid, todayIso)
            .unwrapFirestoreErrors("managerTodayDayClose")
        val selectedDateDayCloseFlow = _selectedDateIso
            .flatMapLatest { d -> repository.observeDayCloseDoc(adminUid, d) }
            .unwrapFirestoreErrors("managerSelectedDayClose")

        return combine(
            rosterFlow,
            todayDocFlow,
            selectedDateDocFlow,
            selectedMonthMetaFlow,
            managerSubmissionsFlow,
            todayDayCloseFlow,
            selectedDateDayCloseFlow,
            _managerMonthRecords,
            _managerMonthDayCloses,
            _selectedMonthKey,
            _selectedDateIso
        ) { values ->
            val rosterRes = values[0] as Result<TeamRosterDoc?>
            val todayDocRes = values[1] as Result<DailyAttendanceDoc?>
            val selDocRes = values[2] as Result<DailyAttendanceDoc?>
            val selMetaRes = values[3] as Result<MonthlyPayrollMeta?>
            val submissionsRes = values[4] as Result<List<StaffSubmission>>
            val todayDayCloseRes = values[5] as Result<DayCloseDoc?>
            val selDayCloseRes = values[6] as Result<DayCloseDoc?>
            val cachedMonthRecords = values[7] as List<AttendanceRecord>
            val cachedMonthDayCloses = values[8] as List<DayCloseDoc>
            val monthKey = values[9] as String
            val dateIso = values[10] as String

            val firstFailure = listOf(
                rosterRes, todayDocRes, selDocRes, selMetaRes,
                submissionsRes, todayDayCloseRes, selDayCloseRes
            ).firstOrNull { it.isFailure }
            if (firstFailure != null) {
                val errMsg = firstFailure.exceptionOrNull()?.localizedMessage
                    ?: "Access revoked or failed to sync Manager data. Please contact Admin."
                return@combine UiState.Error(errMsg)
            }

            val roster = rosterRes.getOrNull()
            val managerSubmissions = submissionsRes.getOrThrow()
            val companyName = roster?.companyName?.ifBlank { session.companyName } ?: session.companyName
            val employees = (roster?.staff ?: emptyList())
                .map { it.toEmployee(adminUid) }
                .sortedBy { it.employeeCode }

            val todayDoc = todayDocRes.getOrNull()
            val selDateDoc = selDocRes.getOrNull()
            val selMeta = selMetaRes.getOrNull()
            val todayDayClose = todayDayCloseRes.getOrNull()
            val selDayClose = selDayCloseRes.getOrNull()
            val monthDayClosesMap = LinkedHashMap<String, DayCloseDoc>().apply {
                for (dc in cachedMonthDayCloses) {
                    if (dc.monthKey == monthKey) put(dc.dateIso, dc)
                }
                if (todayDayClose != null && todayDayClose.monthKey == monthKey) {
                    put(todayDayClose.dateIso, todayDayClose)
                }
                if (selDayClose != null && selDayClose.monthKey == monthKey) {
                    put(selDayClose.dateIso, selDayClose)
                }
            }

            // Merge live selectedDateDoc and todayDoc onto cachedMonthRecords for instant consistency
            val mergedById = LinkedHashMap<String, AttendanceRecord>()
            for (rec in cachedMonthRecords) {
                if (rec.monthKey == monthKey) mergedById[rec.id] = rec
            }
            if (todayDoc != null && todayDoc.monthKey == monthKey) {
                for (item in todayDoc.marks) {
                    val rec = item.toAttendanceRecord(adminUid, todayDoc.dateIso, todayDoc.monthKey)
                    mergedById[rec.id] = rec
                }
            }
            if (selDateDoc != null && selDateDoc.monthKey == monthKey) {
                for (item in selDateDoc.marks) {
                    val rec = item.toAttendanceRecord(adminUid, selDateDoc.dateIso, selDateDoc.monthKey)
                    mergedById[rec.id] = rec
                }
            }
            val selAtt = mergedById.values.toList()

            val monthInfo = PayrollCalculator.getMonthCalendarInfo(monthKey)
            val summaries = employees.filter { emp ->
                PayrollCalculator.shouldIncludeEmployeeForMonth(
                    employee = emp,
                    monthKey = monthKey,
                    monthAttendance = selAtt,
                    existingEntry = null,
                    monthTransactions = emptyList()
                )
            }.map { emp ->
                PayrollCalculator.calculateEmployeeMonthlyPayroll(
                    employee = emp,
                    monthKey = monthKey,
                    monthAttendance = selAtt,
                    monthTransactions = emptyList(),
                    existingEntry = null
                )
            }

            val activeEmployees = employees.filter { it.active }
            val activeIds = activeEmployees.map { it.id }.toSet()
            val todayRecords = (todayDoc?.marks ?: emptyList())
                .map { it.toAttendanceRecord(adminUid, todayIso, currentMonthKey) }
                .filter { activeIds.contains(it.employeeId) }
            val todayIsFri = PayrollCalculator.isFriday(todayIso)

            val todayPresent = if (todayIsFri) activeEmployees.size else todayRecords.count {
                it.attendanceStatus() == AttendanceStatus.PRESENT
            }
            val todayAbsent = if (todayIsFri) 0 else todayRecords.count {
                it.attendanceStatus() == AttendanceStatus.ABSENT
            }
            val todayOnLeave = if (todayIsFri) 0 else todayRecords.count {
                it.attendanceStatus() == AttendanceStatus.PAID_LEAVE ||
                    it.attendanceStatus() == AttendanceStatus.UNPAID_LEAVE
            }

            UiState.Success(
                AppDataSnapshot(
                    role = UserRole.MANAGER,
                    activeUserDisplayName = session.managerName.ifBlank { "Manager" },
                    companyName = companyName,
                    employees = employees,
                    managers = emptyList(),
                    staffSubmissions = managerSubmissions,
                    selectedMonthKey = monthKey,
                    selectedDateIso = dateIso,
                    monthInfo = monthInfo,
                    monthLocked = selMeta?.locked == true,
                    monthAttendance = selAtt,
                    todayAttendance = todayRecords,
                    payrollEntries = emptyList(),
                    monthTransactions = emptyList(),
                    allMonthMetas = emptyList(),
                    payrollSummaries = summaries,
                    dashboardMetrics = DashboardMetrics(
                        totalEmployees = employees.size,
                        totalActiveEmployees = activeEmployees.size,
                        totalInactiveEmployees = employees.size - activeEmployees.size,
                        todayPresent = todayPresent,
                        todayAbsent = todayAbsent,
                        todayOnLeave = todayOnLeave,
                        todayIsFriday = todayIsFri,
                        todayDisplayDate = PayrollCalculator.isoToDisplayDate(todayIso),
                        currentMonthInfo = PayrollCalculator.getMonthCalendarInfo(currentMonthKey),
                        currentMonthSalaryTotal = 0.0,
                        totalSalaryDeductions = 0.0,
                        salaryPaid = 0.0,
                        remainingSalary = 0.0
                    ),
                    monthDayCloses = monthDayClosesMap,
                    todayDayClose = todayDayClose
                )
            )
        }
    }

    val uiState: StateFlow<UiState<AppDataSnapshot>> =
        (if (isAdmin) buildAdminUiState() else buildManagerUiState())
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private fun scheduleAdminSharedSync(
        companyName: String,
        employees: List<Employee>,
        records: List<AttendanceRecord>
    ) {
        if (!isAdmin) return
        val rosterSignature = "$companyName|" + employees.joinToString(";") {
            "${it.id}:${it.employeeCode}:${it.name}:${it.joiningDate}:${it.active}"
        }
        if (rosterSignature != lastSyncedRosterSignature) {
            lastSyncedRosterSignature = rosterSignature
            viewModelScope.launch {
                repository.syncTeamRoster(adminUid, companyName, employees)
            }
        }
        val recordsToSync = records.filter { rec ->
            val key = "${rec.dateIso}_${rec.employeeId}_${rec.status}"
            !syncedDailyAttendanceKeys.contains(key)
        }
        if (recordsToSync.isNotEmpty()) {
            recordsToSync.forEach { rec ->
                syncedDailyAttendanceKeys.add("${rec.dateIso}_${rec.employeeId}_${rec.status}")
            }
            viewModelScope.launch {
                repository.syncMissingDailyAttendanceDocs(adminUid, records)
            }
        }
    }

    private fun scheduleStaffSubmissionImport(submissions: List<StaffSubmission>) {
        if (!isAdmin) return
        val newPending = submissions.filter {
            it.status == "PENDING" && it.id.isNotBlank() && !attemptedSubmissionImportIds.contains(it.id)
        }
        if (newPending.isEmpty()) return
        newPending.forEach { attemptedSubmissionImportIds.add(it.id) }
        viewModelScope.launch {
            val res = repository.syncPendingStaffSubmissionsToAdmin(adminUid, forceServer = false)
            res.onSuccess { count ->
                if (count > 0) {
                    _lastSyncText.value = "Synced +$count staff from Manager"
                    _events.emit("Synced $count new staff from Manager!")
                }
            }.onFailure {
                newPending.forEach { attemptedSubmissionImportIds.remove(it.id) }
            }
        }
    }

    fun syncWithCloud() {
        viewModelScope.launch {
            performCloudSync(isAuto = false)
        }
    }

    private suspend fun performCloudSync(isAuto: Boolean) {
        if (!connectivityObserver.isCurrentlyOnline()) {
            _isOnline.value = false
            _lastSyncText.value = "Offline · Auto-sync when internet ON"
            if (!isAuto) {
                _events.emit("No internet connection. App will auto-sync when internet turns ON.")
            }
            return
        }
        if (!syncMutex.tryLock()) return
        try {
            _isSyncing.value = true
            val timeStr = AutoSyncTimeFormatter.formatClockTime()
            if (isAdmin) {
                val res = repository.syncAdminFromServer(adminUid, _selectedMonthKey.value)
                res.onSuccess { summary ->
                    val prefix = if (isAuto) "Auto-synced" else "Synced"
                    val statusText = "$prefix $timeStr (${summary.totalEmployees} staff)"
                    lastCompletedAutoSyncAtMs = System.currentTimeMillis()
                    _lastSyncText.value = statusText
                    sessionStore.saveLastSyncStatus(statusText, lastCompletedAutoSyncAtMs)

                    if (!isAuto || summary.importedStaffCount > 0 || summary.reconciledAttendanceCount > 0) {
                        val msg = buildString {
                            append(if (isAuto) "Auto-sync: " else "Cloud sync complete: ")
                            append("${summary.totalEmployees} staff")
                            if (summary.importedStaffCount > 0) {
                                append(", +${summary.importedStaffCount} new from Manager")
                            }
                            if (summary.reconciledAttendanceCount > 0) {
                                append(", ${summary.reconciledAttendanceCount} attendance synced")
                            }
                        }
                        _events.emit(msg)
                    }
                }.onFailure { err ->
                    if (!isAuto) {
                        _events.emit(err.localizedMessage ?: "Sync failed. Check internet connection.")
                    } else {
                        _lastSyncText.value = "Auto-sync waiting for stable internet"
                    }
                }
            } else {
                val res = repository.syncManagerFromServer(
                    adminUid = adminUid,
                    managerAuthUid = session.authUid,
                    monthKey = _selectedMonthKey.value
                )
                res.onSuccess { summary ->
                    _managerMonthRecords.value = summary.monthRecords
                    _managerMonthDayCloses.value = summary.monthDayCloses
                    val prefix = if (isAuto) "Auto-synced" else "Synced"
                    val statusText = "$prefix $timeStr (${summary.totalStaffCount} staff)"
                    lastCompletedAutoSyncAtMs = System.currentTimeMillis()
                    _lastSyncText.value = statusText
                    sessionStore.saveLastSyncStatus(statusText, lastCompletedAutoSyncAtMs)

                    if (!isAuto) {
                        val msg = if (summary.pendingSubmissionCount > 0) {
                            "Uploaded to cloud! ${summary.pendingSubmissionCount} new staff waiting for Admin sync."
                        } else {
                            "Synced with Main Admin (${summary.totalStaffCount} staff)."
                        }
                        _events.emit(msg)
                    }
                }.onFailure { err ->
                    if (!isAuto) {
                        _events.emit(err.localizedMessage ?: "Sync failed. Check internet connection.")
                    } else {
                        _lastSyncText.value = "Auto-sync waiting for stable internet"
                    }
                }
            }
        } finally {
            _isSyncing.value = false
            syncMutex.unlock()
        }
    }

    fun submitNewStaffAsManager(
        name: String,
        mobile: String,
        proposedSalaryPkr: Double,
        joiningDate: String,
        onSuccess: () -> Unit = {}
    ) {
        if (isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitNewStaffAsManager(
                adminUid = adminUid,
                managerId = session.managerId,
                managerName = session.managerName,
                name = name,
                mobile = mobile,
                proposedSalaryPkr = proposedSalaryPkr,
                joiningDate = joiningDate
            )
            _isBusy.value = false
            res.onSuccess {
                _events.emit("Staff \"$name\" saved & queued to sync with Main Admin")
                onSuccess()
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Failed to submit new staff")
            }
        }
    }

    fun selectDateIso(dateIso: String) {
        _selectedDateIso.value = dateIso
        val mk = if (dateIso.length >= 7) dateIso.substring(0, 7) else _selectedMonthKey.value
        if (mk != _selectedMonthKey.value) {
            _selectedMonthKey.value = mk
        }
    }

    fun selectMonthKey(monthKey: String) {
        _selectedMonthKey.value = monthKey
    }

    fun shiftMonth(delta: Int) {
        _selectedMonthKey.value = PayrollCalculator.shiftMonthKey(_selectedMonthKey.value, delta)
    }

    fun addEmployee(
        name: String,
        mobile: String,
        basicSalaryPkr: Double,
        joiningDate: String,
        existingEmployees: List<Employee>,
        onSuccess: () -> Unit = {}
    ) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addEmployee(
                userId = adminUid,
                name = name,
                mobile = mobile,
                basicSalaryPkr = basicSalaryPkr,
                joiningDate = joiningDate,
                existingEmployees = existingEmployees
            )
            _isBusy.value = false
            res.onSuccess { code ->
                _events.emit("Added employee $code ($name)")
                onSuccess()
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Failed to add employee")
            }
        }
    }

    fun updateEmployee(
        employeeId: String,
        name: String,
        mobile: String,
        basicSalaryPkr: Double,
        joiningDate: String,
        active: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateEmployee(
                userId = adminUid,
                employeeId = employeeId,
                name = name,
                mobile = mobile,
                basicSalaryPkr = basicSalaryPkr,
                joiningDate = joiningDate,
                active = active
            )
            _isBusy.value = false
            res.onSuccess {
                _events.emit("Updated $name")
                onSuccess()
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Failed to update employee")
            }
        }
    }

    fun toggleEmployeeActive(employee: Employee) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            val target = !employee.active
            val res = repository.setEmployeeActive(adminUid, employee.id, target)
            _isBusy.value = false
            res.onSuccess {
                _events.emit(
                    if (target) "${employee.name} reactivated"
                    else "${employee.name} deactivated (history preserved)"
                )
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Failed to change employee status")
            }
        }
    }

    fun saveDailyAttendance(
        dateIso: String,
        marks: List<AttendanceMarkInput>,
        existingMonthRecords: List<AttendanceRecord>
    ) {
        viewModelScope.launch {
            if (isAdmin && dateIso == todayIso) {
                lastAdminLocalTodaySaveAtMs = System.currentTimeMillis()
            }
            _isBusy.value = true
            val res = repository.saveDailyAttendanceBatch(
                ownerAdminUid = adminUid,
                dateIso = dateIso,
                marks = marks,
                existingMonthRecords = existingMonthRecords,
                markedByRole = if (isAdmin) "ADMIN" else "MANAGER",
                markedByName = if (isAdmin) "Admin" else session.managerName.ifBlank { "Manager" }
            )
            _isBusy.value = false
            res.onSuccess {
                if (!isAdmin) {
                    refreshManagerMonthAttendance(dateIso.substring(0, 7))
                }
                _events.emit("Attendance saved for ${PayrollCalculator.isoToDisplayDate(dateIso)}")
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Failed to save attendance")
            }
        }
    }

    fun closeDay(
        dateIso: String,
        marksToSave: List<AttendanceMarkInput>?,
        existingMonthRecords: List<AttendanceRecord>
    ) {
        viewModelScope.launch {
            val todayNow = PayrollCalculator.todayIso()
            if (!isAdmin && dateIso != todayNow) {
                _events.emit("Manager can only close today's day before midnight. Only Admin can close or edit past days.")
                return@launch
            }
            if (isAdmin && dateIso == todayIso) {
                lastAdminLocalTodaySaveAtMs = System.currentTimeMillis()
            }
            _isBusy.value = true
            if (!marksToSave.isNullOrEmpty() && !PayrollCalculator.isFriday(dateIso)) {
                val saveRes = repository.saveDailyAttendanceBatch(
                    ownerAdminUid = adminUid,
                    dateIso = dateIso,
                    marks = marksToSave,
                    existingMonthRecords = existingMonthRecords,
                    markedByRole = if (isAdmin) "ADMIN" else "MANAGER",
                    markedByName = if (isAdmin) "Admin" else session.managerName.ifBlank { "Manager" }
                )
                if (saveRes.isFailure) {
                    _isBusy.value = false
                    _events.emit(
                        saveRes.exceptionOrNull()?.localizedMessage ?: "Failed to save attendance before closing day"
                    )
                    return@launch
                }
            }

            val closeRes = repository.setDayCloseStatus(
                ownerAdminUid = adminUid,
                dateIso = dateIso,
                closed = true,
                actorRole = if (isAdmin) "ADMIN" else "MANAGER",
                actorName = if (isAdmin) "Admin" else session.managerName.ifBlank { "Manager" }
            )
            _isBusy.value = false
            closeRes.onSuccess {
                if (!isAdmin) {
                    refreshManagerMonthAttendance(dateIso.substring(0, 7))
                }
                _events.emit("Day closed for ${PayrollCalculator.isoToDisplayDate(dateIso)}. Only Admin can edit this day.")
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Failed to close day")
            }
        }
    }

    fun reopenDay(dateIso: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.setDayCloseStatus(
                ownerAdminUid = adminUid,
                dateIso = dateIso,
                closed = false,
                actorRole = "ADMIN",
                actorName = "Admin"
            )
            _isBusy.value = false
            res.onSuccess {
                _events.emit("Day reopened for ${PayrollCalculator.isoToDisplayDate(dateIso)}")
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Failed to reopen day")
            }
        }
    }

    fun addManager(
        name: String,
        mobile: String,
        password: String,
        companyName: String,
        existingManagers: List<ManagerAccount>,
        onSuccess: () -> Unit = {}
    ) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addManager(
                adminUid = adminUid,
                name = name,
                mobile = mobile,
                password = password,
                companyName = companyName,
                existingManagers = existingManagers
            )
            _isBusy.value = false
            res.onSuccess {
                _events.emit("Manager account created for $name")
                onSuccess()
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Failed to create Manager")
            }
        }
    }

    fun updateManagerPassword(
        manager: ManagerAccount,
        newPassword: String,
        companyName: String,
        onSuccess: () -> Unit = {}
    ) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateManagerPassword(adminUid, manager, newPassword, companyName)
            _isBusy.value = false
            res.onSuccess {
                _events.emit("Password updated for ${manager.name}")
                onSuccess()
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Failed to update password")
            }
        }
    }

    fun toggleManagerActive(manager: ManagerAccount, companyName: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            val target = !manager.active
            val res = repository.setManagerActive(adminUid, manager, target, companyName)
            _isBusy.value = false
            res.onSuccess {
                _events.emit(
                    if (target) "${manager.name} activated"
                    else "${manager.name} disabled"
                )
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Failed to update Manager status")
            }
        }
    }

    fun deleteManager(manager: ManagerAccount) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteManager(adminUid, manager)
            _isBusy.value = false
            res.onSuccess {
                _events.emit("Deleted Manager ${manager.name}")
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Failed to delete Manager")
            }
        }
    }

    fun recordPaymentTransaction(
        summary: EmployeeMonthlyPayrollSummary,
        type: PaymentTransactionType,
        amountPkr: Double,
        dateDisplay: String,
        note: String,
        existingEntry: PayrollEntry?,
        onSuccess: () -> Unit = {}
    ) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.recordPaymentTransaction(
                userId = adminUid,
                summary = summary,
                type = type,
                amountPkr = amountPkr,
                dateDisplay = dateDisplay,
                note = note,
                existingEntry = existingEntry
            )
            _isBusy.value = false
            res.onSuccess {
                _events.emit("${type.label} recorded for ${summary.employee.name}")
                onSuccess()
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Failed to record transaction")
            }
        }
    }

    fun updatePaymentTransaction(
        transaction: PaymentTransaction,
        newType: PaymentTransactionType = transaction.transactionType(),
        newAmountPkr: Double,
        newDateDisplay: String,
        newNote: String,
        summary: EmployeeMonthlyPayrollSummary,
        existingEntry: PayrollEntry?,
        onSuccess: () -> Unit = {}
    ) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updatePaymentTransaction(
                userId = adminUid,
                transaction = transaction,
                newType = newType,
                newAmountPkr = newAmountPkr,
                newDateDisplay = newDateDisplay,
                newNote = newNote,
                summary = summary,
                existingEntry = existingEntry
            )
            _isBusy.value = false
            res.onSuccess {
                val rounded = PayrollCalculator.round2(newAmountPkr)
                _events.emit(
                    if (rounded <= 0.0) {
                        "Removed ${transaction.transactionType().label} for ${summary.employee.name}"
                    } else {
                        "Updated ${newType.label} to ${PayrollCalculator.formatPkr(rounded)}"
                    }
                )
                onSuccess()
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Failed to update entry")
            }
        }
    }

    fun deletePaymentTransaction(
        transaction: PaymentTransaction,
        summary: EmployeeMonthlyPayrollSummary,
        existingEntry: PayrollEntry?,
        onSuccess: () -> Unit = {}
    ) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deletePaymentTransaction(
                userId = adminUid,
                transaction = transaction,
                summary = summary,
                existingEntry = existingEntry
            )
            _isBusy.value = false
            res.onSuccess {
                _events.emit("Deleted ${transaction.transactionType().label} for ${summary.employee.name}")
                onSuccess()
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Failed to delete entry")
            }
        }
    }

    fun resetEmployeeAdvancesToZero(
        monthKey: String,
        summary: EmployeeMonthlyPayrollSummary,
        existingEntry: PayrollEntry?,
        onSuccess: () -> Unit = {}
    ) = resetEmployeeTransactionsByTypeToZero(
        monthKey = monthKey,
        summary = summary,
        targetType = PaymentTransactionType.ADVANCE,
        existingEntry = existingEntry,
        onSuccess = onSuccess
    )

    fun resetEmployeeTransactionsByTypeToZero(
        monthKey: String,
        summary: EmployeeMonthlyPayrollSummary,
        targetType: PaymentTransactionType,
        existingEntry: PayrollEntry?,
        onSuccess: () -> Unit = {}
    ) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.resetEmployeeTransactionsByTypeToZero(
                userId = adminUid,
                monthKey = monthKey,
                summary = summary,
                targetType = targetType,
                existingEntry = existingEntry
            )
            _isBusy.value = false
            res.onSuccess { removedCount ->
                _events.emit(
                    if (removedCount > 0) {
                        "Reset ${summary.employee.name}'s ${targetType.label} to Rs. 0 ($removedCount removed)"
                    } else {
                        "Reset ${summary.employee.name}'s ${targetType.label} to Rs. 0"
                    }
                )
                onSuccess()
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Failed to reset ${targetType.label}")
            }
        }
    }

    fun updateEmployeeBasicSalaryFromPayroll(
        summary: EmployeeMonthlyPayrollSummary,
        newBasicSalaryPkr: Double,
        existingEntry: PayrollEntry?,
        onSuccess: () -> Unit = {}
    ) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateEmployeeBasicSalaryFromPayroll(
                userId = adminUid,
                summary = summary,
                newBasicSalaryPkr = newBasicSalaryPkr,
                existingEntry = existingEntry
            )
            _isBusy.value = false
            res.onSuccess {
                _events.emit("Updated ${summary.employee.name}'s Basic Salary to ${PayrollCalculator.formatPkr(newBasicSalaryPkr)}")
                onSuccess()
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Failed to update Basic Salary")
            }
        }
    }

    fun setEmployeeCategoryTotal(
        monthKey: String,
        summary: EmployeeMonthlyPayrollSummary,
        targetType: PaymentTransactionType,
        newTotalPkr: Double,
        existingEntry: PayrollEntry?,
        onSuccess: () -> Unit = {}
    ) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.setEmployeeCategoryTotal(
                userId = adminUid,
                monthKey = monthKey,
                summary = summary,
                targetType = targetType,
                targetTotalPkr = newTotalPkr,
                existingEntry = existingEntry
            )
            _isBusy.value = false
            res.onSuccess {
                _events.emit("Updated ${summary.employee.name}'s ${targetType.label} to ${PayrollCalculator.formatPkr(newTotalPkr)}")
                onSuccess()
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Failed to update ${targetType.label}")
            }
        }
    }

    fun setEmployeeTotalDeductions(
        monthKey: String,
        summary: EmployeeMonthlyPayrollSummary,
        newTotalDeductionsPkr: Double,
        existingEntry: PayrollEntry?,
        onSuccess: () -> Unit = {}
    ) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.setEmployeeTotalDeductions(
                userId = adminUid,
                monthKey = monthKey,
                summary = summary,
                targetTotalDeductionsPkr = newTotalDeductionsPkr,
                existingEntry = existingEntry
            )
            _isBusy.value = false
            res.onSuccess {
                _events.emit("Updated ${summary.employee.name}'s Total Deductions to ${PayrollCalculator.formatPkr(newTotalDeductionsPkr)}")
                onSuccess()
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Failed to update Total Deductions")
            }
        }
    }

    fun updateEmployeeAttendanceDayFromPayroll(
        employee: Employee,
        dateIso: String,
        newStatus: AttendanceStatus,
        newNote: String,
        onSuccess: () -> Unit = {}
    ) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateSingleEmployeeAttendanceDay(
                userId = adminUid,
                employee = employee,
                dateIso = dateIso,
                newStatus = newStatus,
                newNote = newNote
            )
            _isBusy.value = false
            res.onSuccess {
                _events.emit("Updated ${employee.name} (${PayrollCalculator.isoToDisplayDate(dateIso)}) to ${newStatus.label}")
                onSuccess()
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Failed to update attendance day")
            }
        }
    }

    fun acknowledgeTodayLeaveAlerts(signature: String) {
        if (signature.isBlank()) return
        sessionStore.saveAcknowledgedLeaveSignature(signature)
        _acknowledgedLeaveSignature.value = signature
    }

    fun isAdminRecentLocalTodaySave(): Boolean =
        System.currentTimeMillis() - lastAdminLocalTodaySaveAtMs < 5000L

    fun markPaymentStatus(
        summary: EmployeeMonthlyPayrollSummary,
        targetStatus: PaymentStatus,
        existingEntry: PayrollEntry?
    ) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.markPaymentStatus(
                userId = adminUid,
                summary = summary,
                targetStatus = targetStatus,
                dateDisplay = PayrollCalculator.isoToDisplayDate(PayrollCalculator.todayIso()),
                existingEntry = existingEntry
            )
            _isBusy.value = false
            res.onSuccess {
                _events.emit("${summary.employee.name} marked ${targetStatus.label}")
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Failed to update payment status")
            }
        }
    }

    fun finalizeAndLockMonth(
        monthKey: String,
        summaries: List<EmployeeMonthlyPayrollSummary>,
        existingEntries: List<PayrollEntry>
    ) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.finalizeAndLockMonth(
                userId = adminUid,
                monthKey = monthKey,
                summaries = summaries,
                existingEntries = existingEntries.associateBy { it.employeeId }
            )
            _isBusy.value = false
            res.onSuccess {
                _events.emit("${PayrollCalculator.formatMonthTitle(monthKey)} finalized & locked")
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Failed to finalize month")
            }
        }
    }

    fun unlockMonth(monthKey: String, existingEntries: List<PayrollEntry>) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.unlockMonth(adminUid, monthKey, existingEntries)
            _isBusy.value = false
            res.onSuccess {
                _events.emit("${PayrollCalculator.formatMonthTitle(monthKey)} unlocked for edits")
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Failed to unlock month")
            }
        }
    }

    fun updateCompanyName(name: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateCompanyName(adminUid, name)
            _isBusy.value = false
            res.onSuccess {
                _events.emit("Company name updated")
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Failed to update company name")
            }
        }
    }

    fun exportBackupJson(onReady: (String) -> Unit) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.exportFullBackupJson(adminUid)
            _isBusy.value = false
            res.onSuccess { json ->
                onReady(json)
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Backup export failed")
            }
        }
    }

    fun restoreBackupJson(json: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.restoreFromBackupJson(adminUid, json)
            _isBusy.value = false
            res.onSuccess { count ->
                _events.emit("Restored $count records from backup")
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Invalid backup JSON file")
            }
        }
    }

    fun notifyMessage(msg: String) {
        viewModelScope.launch {
            _events.emit(msg)
        }
    }
}
