package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.AppSession
import com.example.auth.SessionStore
import com.example.auth.UserRole
import com.example.auth.signOutAdmin
import com.example.data.AttendanceRepository
import com.example.domain.PayrollCalculator
import com.example.sync.AutoSyncScheduler
import com.example.ui.AppDataSnapshot
import com.example.ui.AppViewModel
import com.example.ui.UiState
import com.example.ui.screens.AttendanceHistoryScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DailyAttendanceScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EmployeesScreen
import com.example.ui.screens.ManagersScreen
import com.example.ui.screens.MonthlyReportsScreen
import com.example.ui.screens.SalaryManagementScreen
import com.example.ui.screens.SettingsScreen
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import com.example.ui.components.APP_OFFICIAL_TITLE
import com.example.ui.components.BeepAlertPlayer
import com.example.ui.components.CorporateBrandLogo
import com.example.ui.components.LeaveNotificationsDialog
import com.example.ui.theme.BrandDisplayFontFamily
import com.example.ui.theme.BrandNavy
import com.example.ui.theme.BrandNavyDeep
import com.example.ui.theme.BrandRoyalBlue
import com.example.ui.theme.StaffManagementTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

object AppRoutes {
    const val ROUTE_DASHBOARD = "dashboard"
    const val ROUTE_EMPLOYEES = "employees"
    const val ROUTE_DAILY_ATTENDANCE = "daily_attendance"
    const val ROUTE_ATTENDANCE_HISTORY = "attendance_history"
    const val ROUTE_SALARY_MANAGEMENT = "salary_management"
    const val ROUTE_MONTHLY_REPORTS = "monthly_reports"
    const val ROUTE_MANAGERS = "managers"
    const val ROUTE_SETTINGS = "settings"
}

private data class NavDestination(
    val route: String,
    val title: String,
    val shortTitle: String,
    val icon: ImageVector,
    val showInBottomBar: Boolean
)

private val adminDestinations = listOf(
    NavDestination(AppRoutes.ROUTE_DASHBOARD, "Dashboard", "Home", Icons.Filled.Dashboard, true),
    NavDestination(AppRoutes.ROUTE_EMPLOYEES, "Employees", "Staff", Icons.Filled.Groups, true),
    NavDestination(AppRoutes.ROUTE_DAILY_ATTENDANCE, "Daily Attendance", "Attend", Icons.Filled.EventAvailable, true),
    NavDestination(AppRoutes.ROUTE_ATTENDANCE_HISTORY, "Attendance History", "History", Icons.Filled.History, false),
    NavDestination(AppRoutes.ROUTE_SALARY_MANAGEMENT, "Salary Management", "Salary", Icons.Filled.Payments, true),
    NavDestination(AppRoutes.ROUTE_MONTHLY_REPORTS, "Monthly Reports", "Reports", Icons.Filled.Assessment, true),
    NavDestination(AppRoutes.ROUTE_MANAGERS, "Manage Managers", "Managers", Icons.Filled.ManageAccounts, false),
    NavDestination(AppRoutes.ROUTE_SETTINGS, "Settings", "Settings", Icons.Filled.Settings, false)
)

private val managerDestinations = listOf(
    NavDestination(AppRoutes.ROUTE_DASHBOARD, "Dashboard", "Home", Icons.Filled.Dashboard, true),
    NavDestination(AppRoutes.ROUTE_EMPLOYEES, "Staff", "Staff", Icons.Filled.Groups, true),
    NavDestination(AppRoutes.ROUTE_DAILY_ATTENDANCE, "Daily Attendance", "Attend", Icons.Filled.EventAvailable, true),
    NavDestination(AppRoutes.ROUTE_ATTENDANCE_HISTORY, "Attendance History", "History", Icons.Filled.History, false),
    NavDestination(AppRoutes.ROUTE_MONTHLY_REPORTS, "Attendance Reports", "Reports", Icons.Filled.Assessment, true),
    NavDestination(AppRoutes.ROUTE_SETTINGS, "Settings", "Settings", Icons.Filled.Settings, true)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StaffManagementTheme {
                AppRoot()
            }
        }
    }
}

@Composable
fun AppRoot() {
    val context = LocalContext.current
    val sessionStore = remember(context) { SessionStore(context) }
    val authRepository = remember(context) { AttendanceRepository(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var activeSession by remember {
        mutableStateOf(currentUser?.uid?.let { sessionStore.loadSessionForUid(it) })
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val u = auth.currentUser
            currentUser = u
            activeSession = u?.uid?.let { sessionStore.loadSessionForUid(it) }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    val session = activeSession
    if (user == null || session == null) {
        AuthScreen(
            sessionStore = sessionStore,
            repository = authRepository,
            onSessionAuthenticated = { newSession ->
                activeSession = newSession
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        key(user.uid, session.role, session.adminUid, session.managerId, session.loginToken) {
            AuthenticatedAppShell(
                session = session,
                sessionStore = sessionStore
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedAppShell(
    session: AppSession,
    sessionStore: SessionStore
) {
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()
    val isAdmin = session.role == UserRole.ADMIN
    val destinations = remember(isAdmin) { if (isAdmin) adminDestinations else managerDestinations }

    val vmKey = "${session.authUid}_${session.role.name}_${session.adminUid}_${session.managerId}"
    val viewModel: AppViewModel = viewModel(
        key = vmKey,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AppViewModel(
                    repository = AttendanceRepository(db),
                    session = session,
                    appContext = app.applicationContext,
                    sessionStore = sessionStore
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val lastSyncText by viewModel.lastSyncText.collectAsStateWithLifecycle()
    val acknowledgedLeaveSig by viewModel.acknowledgedLeaveSignature.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val successSnapshot = (uiState as? UiState.Success<AppDataSnapshot>)?.data
    val leaveAlerts = if (isAdmin) successSnapshot?.todayLeaveAlerts.orEmpty() else emptyList()
    val leaveSignature = if (isAdmin) successSnapshot?.todayLeaveSignature.orEmpty() else ""
    val hasUnacknowledgedLeave = isAdmin &&
        leaveAlerts.isNotEmpty() &&
        leaveSignature.isNotBlank() &&
        leaveSignature != acknowledgedLeaveSig

    var lastBeepedSignature by remember { mutableStateOf("") }
    var showLeaveAlertsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(isAdmin, leaveSignature, acknowledgedLeaveSig) {
        if (isAdmin &&
            leaveAlerts.isNotEmpty() &&
            leaveSignature.isNotBlank() &&
            leaveSignature != acknowledgedLeaveSig &&
            leaveSignature != lastBeepedSignature
        ) {
            val anyFromManager = leaveAlerts.any { it.isMarkedByManager }
            if (anyFromManager || !viewModel.isAdminRecentLocalTodaySave()) {
                lastBeepedSignature = leaveSignature
                BeepAlertPlayer.playLeaveAlertBeep(context)
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppRoutes.ROUTE_DASHBOARD
    val currentDest = destinations.firstOrNull { it.route == currentRoute } ?: destinations.first()

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun performSignOut() {
        AutoSyncScheduler.cancelPeriodicSync(context)
        signOutAdmin(
            credentialManager = credentialManager,
            scope = scope,
            onBeforeSignOut = { sessionStore.clearSession() }
        )
    }

    val drawerState = rememberDrawerState(DrawerValue.Closed)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        val mainScaffold: @Composable () -> Unit = {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    Column {
                        TopAppBar(
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CorporateBrandLogo(
                                        size = 34.dp,
                                        cornerRadius = 10.dp,
                                        showLightBorder = false
                                    )
                                    Column {
                                        Text(
                                            text = currentDest.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (isAdmin) {
                                                "Staff Attendance & Salary · Admin"
                                            } else {
                                                "Staff Attendance & Salary · Manager (${session.managerName})"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            },
                            navigationIcon = {
                                if (!useRail) {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.testTag("open_menu_button")
                                    ) {
                                        Icon(Icons.Filled.Menu, contentDescription = "Open main menu")
                                    }
                                }
                            },
                            actions = {
                                if (isAdmin) {
                                    IconButton(
                                        onClick = { showLeaveAlertsDialog = true },
                                        modifier = Modifier.testTag("topbar_leave_alert_button")
                                    ) {
                                        BadgedBox(
                                            badge = {
                                                if (leaveAlerts.isNotEmpty()) {
                                                    Badge(
                                                        containerColor = if (hasUnacknowledgedLeave) {
                                                            Color(0xFFEA580C)
                                                        } else {
                                                            MaterialTheme.colorScheme.primary
                                                        }
                                                    ) {
                                                        Text("${leaveAlerts.size}")
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = when {
                                                    hasUnacknowledgedLeave -> Icons.Filled.NotificationsActive
                                                    leaveAlerts.isNotEmpty() -> Icons.Filled.Notifications
                                                    else -> Icons.Filled.NotificationsNone
                                                },
                                                contentDescription = "Today Leave Notifications",
                                                tint = if (hasUnacknowledgedLeave) {
                                                    Color(0xFFEA580C)
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = { viewModel.syncWithCloud() },
                                    enabled = !isSyncing,
                                    modifier = Modifier.testTag("topbar_sync_button")
                                ) {
                                    if (isSyncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(Icons.Filled.Sync, contentDescription = "Sync with Cloud")
                                    }
                                }
                                if (!useRail && currentRoute != AppRoutes.ROUTE_SETTINGS) {
                                    IconButton(
                                        onClick = { navigateTo(AppRoutes.ROUTE_SETTINGS) },
                                        modifier = Modifier.testTag("topbar_settings_button")
                                    ) {
                                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                                    }
                                }
                                if (!isAdmin) {
                                    IconButton(
                                        onClick = { performSignOut() },
                                        modifier = Modifier.testTag("topbar_manager_logout_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Logout")
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(windowInsets = WindowInsets.navigationBars) {
                            destinations.filter { it.showInBottomBar }.forEach { dest ->
                                NavigationBarItem(
                                    selected = currentRoute == dest.route,
                                    onClick = { navigateTo(dest.route) },
                                    icon = { Icon(dest.icon, contentDescription = dest.title) },
                                    label = {
                                        Text(
                                            text = dest.shortTitle,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }
                    }
                },
                containerColor = MaterialTheme.colorScheme.background
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            header = {
                                Box(modifier = Modifier.padding(vertical = 10.dp)) {
                                    CorporateBrandLogo(
                                        size = 40.dp,
                                        cornerRadius = 11.dp,
                                        showLightBorder = false
                                    )
                                }
                            }
                        ) {
                            destinations.forEach { dest ->
                                NavigationRailItem(
                                    selected = currentRoute == dest.route,
                                    onClick = { navigateTo(dest.route) },
                                    icon = { Icon(dest.icon, contentDescription = dest.title) },
                                    label = { Text(dest.shortTitle, maxLines = 1) }
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            NavigationRailItem(
                                selected = false,
                                onClick = { performSignOut() },
                                icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Logout") },
                                label = { Text("Logout", maxLines = 1) }
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 920.dp)
                                .fillMaxSize()
                        ) {
                            when (val state = uiState) {
                                is UiState.Loading -> {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        CorporateBrandLogo(
                                            size = 64.dp,
                                            cornerRadius = 16.dp,
                                            showLightBorder = false
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))
                                        CircularProgressIndicator()
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(
                                            text = "Syncing Staff Attendance & Salary ledger...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                is UiState.Error -> {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(24.dp),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = if (isAdmin) "Sync Error" else "Access Unavailable",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.error,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = state.message,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Button(onClick = { performSignOut() }) {
                                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Sign Out")
                                        }
                                    }
                                }

                                is UiState.Success<AppDataSnapshot> -> {
                                    val snapshot = state.data
                                    NavHost(
                                        navController = navController,
                                        startDestination = AppRoutes.ROUTE_DASHBOARD,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        composable(AppRoutes.ROUTE_DASHBOARD) {
                                            DashboardScreen(
                                                snapshot = snapshot,
                                                isOnline = isOnline,
                                                isSyncing = isSyncing,
                                                lastSyncText = lastSyncText,
                                                isLeaveAlertUnacknowledged = hasUnacknowledgedLeave,
                                                onPlayLeaveBeep = { BeepAlertPlayer.playLeaveAlertBeep(context) },
                                                onAcknowledgeLeaveAlerts = {
                                                    viewModel.acknowledgeTodayLeaveAlerts(leaveSignature)
                                                },
                                                onSyncNow = viewModel::syncWithCloud,
                                                onNavigateDailyAttendance = { navigateTo(AppRoutes.ROUTE_DAILY_ATTENDANCE) },
                                                onNavigateAttendanceHistory = { navigateTo(AppRoutes.ROUTE_ATTENDANCE_HISTORY) },
                                                onNavigateEmployees = { navigateTo(AppRoutes.ROUTE_EMPLOYEES) },
                                                onNavigateSalary = { navigateTo(AppRoutes.ROUTE_SALARY_MANAGEMENT) },
                                                onNavigateReports = { navigateTo(AppRoutes.ROUTE_MONTHLY_REPORTS) },
                                                onNavigateManagers = { navigateTo(AppRoutes.ROUTE_MANAGERS) }
                                            )
                                        }

                                        composable(AppRoutes.ROUTE_EMPLOYEES) {
                                            EmployeesScreen(
                                                employees = snapshot.employees,
                                                isBusy = isBusy,
                                                isManagerMode = !isAdmin,
                                                staffSubmissions = snapshot.staffSubmissions,
                                                isSyncing = isSyncing,
                                                onSyncNow = viewModel::syncWithCloud,
                                                onAddEmployee = { name, mobile, salary, joining, onDone ->
                                                    if (isAdmin) {
                                                        viewModel.addEmployee(name, mobile, salary, joining, snapshot.employees, onDone)
                                                    } else {
                                                        viewModel.submitNewStaffAsManager(name, mobile, salary, joining, onDone)
                                                    }
                                                },
                                                onUpdateEmployee = { id, name, mobile, salary, joining, active, onDone ->
                                                    viewModel.updateEmployee(id, name, mobile, salary, joining, active, onDone)
                                                },
                                                onToggleActive = { emp -> viewModel.toggleEmployeeActive(emp) }
                                            )
                                        }

                                        composable(AppRoutes.ROUTE_DAILY_ATTENDANCE) {
                                            DailyAttendanceScreen(
                                                selectedDateIso = snapshot.selectedDateIso,
                                                employees = snapshot.employees,
                                                monthAttendance = snapshot.monthAttendance,
                                                isMonthLocked = snapshot.monthLocked,
                                                isBusy = isBusy,
                                                showSalaryDetails = isAdmin,
                                                dayClose = snapshot.monthDayCloses[snapshot.selectedDateIso]
                                                    ?: if (snapshot.selectedDateIso == PayrollCalculator.todayIso()) snapshot.todayDayClose else null,
                                                isAdmin = isAdmin,
                                                onSelectDateIso = viewModel::selectDateIso,
                                                onSaveAttendance = { dateIso, marks ->
                                                    viewModel.saveDailyAttendance(dateIso, marks, snapshot.monthAttendance)
                                                },
                                                onCloseDay = { dateIso, marks ->
                                                    viewModel.closeDay(dateIso, marks, snapshot.monthAttendance)
                                                },
                                                onReopenDay = viewModel::reopenDay,
                                                onNavigateEmployees = {
                                                    navigateTo(AppRoutes.ROUTE_EMPLOYEES)
                                                }
                                            )
                                        }

                                        composable(AppRoutes.ROUTE_ATTENDANCE_HISTORY) {
                                            AttendanceHistoryScreen(
                                                monthInfo = snapshot.monthInfo,
                                                isMonthLocked = snapshot.monthLocked,
                                                selectedDateIso = snapshot.selectedDateIso,
                                                employees = snapshot.employees,
                                                monthAttendance = snapshot.monthAttendance,
                                                summaries = snapshot.payrollSummaries,
                                                monthDayCloses = snapshot.monthDayCloses,
                                                isAdmin = isAdmin,
                                                onPreviousMonth = { viewModel.shiftMonth(-1) },
                                                onNextMonth = { viewModel.shiftMonth(1) },
                                                onSelectDateIso = viewModel::selectDateIso,
                                                onEditDateInDailyRegister = { dateIso ->
                                                    viewModel.selectDateIso(dateIso)
                                                    navigateTo(AppRoutes.ROUTE_DAILY_ATTENDANCE)
                                                }
                                            )
                                        }

                                        composable(AppRoutes.ROUTE_MONTHLY_REPORTS) {
                                            MonthlyReportsScreen(
                                                companyName = snapshot.companyName,
                                                monthInfo = snapshot.monthInfo,
                                                isMonthLocked = snapshot.monthLocked,
                                                selectedDateIso = snapshot.selectedDateIso,
                                                employees = snapshot.employees,
                                                monthAttendance = snapshot.monthAttendance,
                                                summaries = snapshot.payrollSummaries,
                                                isManagerMode = !isAdmin,
                                                onPreviousMonth = { viewModel.shiftMonth(-1) },
                                                onNextMonth = { viewModel.shiftMonth(1) },
                                                onMessage = viewModel::notifyMessage
                                            )
                                        }

                                        composable(AppRoutes.ROUTE_SETTINGS) {
                                            SettingsScreen(
                                                companyName = snapshot.companyName,
                                                monthInfo = snapshot.monthInfo,
                                                summaries = snapshot.payrollSummaries,
                                                payrollEntries = snapshot.payrollEntries,
                                                transactions = snapshot.monthTransactions,
                                                managersCount = snapshot.managers.size,
                                                isBusy = isBusy,
                                                isOnline = isOnline,
                                                isSyncing = isSyncing,
                                                lastSyncText = lastSyncText,
                                                onSyncNow = viewModel::syncWithCloud,
                                                isManagerMode = !isAdmin,
                                                managerName = session.managerName,
                                                managerMobile = session.managerMobile,
                                                onOpenManagers = { navigateTo(AppRoutes.ROUTE_MANAGERS) },
                                                onUpdateCompanyName = viewModel::updateCompanyName,
                                                onPreviousMonth = { viewModel.shiftMonth(-1) },
                                                onNextMonth = { viewModel.shiftMonth(1) },
                                                onResetAdvancesToZero = { summary, entry, onDone ->
                                                    viewModel.resetEmployeeAdvancesToZero(
                                                        snapshot.selectedMonthKey,
                                                        summary,
                                                        entry,
                                                        onDone
                                                    )
                                                },
                                                onUpdateTransaction = { tx, newType, amt, dateDisp, note, summary, entry, onDone ->
                                                    viewModel.updatePaymentTransaction(
                                                        tx, newType, amt, dateDisp, note, summary, entry, onDone
                                                    )
                                                },
                                                onDeleteTransaction = { tx, summary, entry, onDone ->
                                                    viewModel.deletePaymentTransaction(tx, summary, entry, onDone)
                                                },
                                                onRequestExportJson = viewModel::exportBackupJson,
                                                onRestoreBackupJson = viewModel::restoreBackupJson,
                                                onBeforeSignOut = {
                                                    AutoSyncScheduler.cancelPeriodicSync(context)
                                                    sessionStore.clearSession()
                                                },
                                                onMessage = viewModel::notifyMessage
                                            )
                                        }

                                        if (isAdmin) {

                                            composable(AppRoutes.ROUTE_SALARY_MANAGEMENT) {
                                                SalaryManagementScreen(
                                                    monthInfo = snapshot.monthInfo,
                                                    isMonthLocked = snapshot.monthLocked,
                                                    summaries = snapshot.payrollSummaries,
                                                    payrollEntries = snapshot.payrollEntries,
                                                    transactions = snapshot.monthTransactions,
                                                    monthAttendance = snapshot.monthAttendance,
                                                    isBusy = isBusy,
                                                    onPreviousMonth = { viewModel.shiftMonth(-1) },
                                                    onNextMonth = { viewModel.shiftMonth(1) },
                                                    onRecordTransaction = { summary, type, amount, dateDisplay, note, entry, onDone ->
                                                        viewModel.recordPaymentTransaction(
                                                            summary, type, amount, dateDisplay, note, entry, onDone
                                                        )
                                                    },
                                                    onMarkStatus = { summary, status, entry ->
                                                        viewModel.markPaymentStatus(summary, status, entry)
                                                    },
                                                    onResetAdvancesToZero = { summary, entry, onDone ->
                                                        viewModel.resetEmployeeAdvancesToZero(
                                                            snapshot.selectedMonthKey,
                                                            summary,
                                                            entry,
                                                            onDone
                                                        )
                                                    },
                                                    onResetTypeToZero = { summary, type, entry, onDone ->
                                                        viewModel.resetEmployeeTransactionsByTypeToZero(
                                                            snapshot.selectedMonthKey,
                                                            summary,
                                                            type,
                                                            entry,
                                                            onDone
                                                        )
                                                    },
                                                    onUpdateBasicSalary = { summary, newBasic, entry, onDone ->
                                                        viewModel.updateEmployeeBasicSalaryFromPayroll(
                                                            summary, newBasic, entry, onDone
                                                        )
                                                    },
                                                    onSetTotalDeductions = { summary, newDed, entry, onDone ->
                                                        viewModel.setEmployeeTotalDeductions(
                                                            snapshot.selectedMonthKey, summary, newDed, entry, onDone
                                                        )
                                                    },
                                                    onSetCategoryTotal = { summary, type, newTotal, entry, onDone ->
                                                        viewModel.setEmployeeCategoryTotal(
                                                            snapshot.selectedMonthKey, summary, type, newTotal, entry, onDone
                                                        )
                                                    },
                                                    onUpdateAttendanceDay = { employee, dateIso, status, note, onDone ->
                                                        viewModel.updateEmployeeAttendanceDayFromPayroll(
                                                            employee, dateIso, status, note, onDone
                                                        )
                                                    },
                                                    onUpdateTransaction = { tx, newType, amt, dateDisp, note, summary, entry, onDone ->
                                                        viewModel.updatePaymentTransaction(
                                                            tx, newType, amt, dateDisp, note, summary, entry, onDone
                                                        )
                                                    },
                                                    onDeleteTransaction = { tx, summary, entry, onDone ->
                                                        viewModel.deletePaymentTransaction(tx, summary, entry, onDone)
                                                    },
                                                    onFinalizeMonth = {
                                                        viewModel.finalizeAndLockMonth(
                                                            snapshot.selectedMonthKey,
                                                            snapshot.payrollSummaries,
                                                            snapshot.payrollEntries
                                                        )
                                                    },
                                                    onUnlockMonth = {
                                                        viewModel.unlockMonth(snapshot.selectedMonthKey, snapshot.payrollEntries)
                                                    }
                                                )
                                            }

                                            composable(AppRoutes.ROUTE_MANAGERS) {
                                                ManagersScreen(
                                                    companyName = snapshot.companyName,
                                                    managers = snapshot.managers,
                                                    isBusy = isBusy,
                                                    onAddManager = { name, mobile, password, onDone ->
                                                        viewModel.addManager(
                                                            name = name,
                                                            mobile = mobile,
                                                            password = password,
                                                            companyName = snapshot.companyName,
                                                            existingManagers = snapshot.managers,
                                                            onSuccess = onDone
                                                        )
                                                    },
                                                    onUpdatePassword = { mgr, newPass, onDone ->
                                                        viewModel.updateManagerPassword(
                                                            manager = mgr,
                                                            newPassword = newPass,
                                                            companyName = snapshot.companyName,
                                                            onSuccess = onDone
                                                        )
                                                    },
                                                    onToggleActive = { mgr ->
                                                        viewModel.toggleManagerActive(mgr, snapshot.companyName)
                                                    },
                                                    onDeleteManager = { mgr ->
                                                        viewModel.deleteManager(mgr)
                                                    }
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
        }

        if (useRail) {
            mainScaffold()
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(modifier = Modifier.width(300.dp)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(BrandNavyDeep, BrandNavy, BrandRoyalBlue)
                                    )
                                )
                                .statusBarsPadding()
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CorporateBrandLogo(
                                size = 48.dp,
                                cornerRadius = 13.dp,
                                showLightBorder = true
                            )
                            Text(
                                text = APP_OFFICIAL_TITLE,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = BrandDisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.4.sp,
                                    lineHeight = 18.sp
                                ),
                                color = Color.White
                            )
                            Text(
                                text = if (isAdmin) {
                                    "Admin Portal · Full Access"
                                } else {
                                    "Manager: ${session.managerName} (${session.managerMobile})"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        destinations.forEach { dest ->
                            NavigationDrawerItem(
                                label = { Text(dest.title) },
                                selected = currentRoute == dest.route,
                                icon = { Icon(dest.icon, contentDescription = null) },
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    navigateTo(dest.route)
                                },
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        OutlinedButton(
                            onClick = {
                                scope.launch { drawerState.close() }
                                performSignOut()
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .testTag("drawer_logout_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isAdmin) "Logout Admin" else "Logout Manager")
                        }
                    }
                }
            ) {
                mainScaffold()
            }
        }
    }

    if (showLeaveAlertsDialog && isAdmin) {
        LeaveNotificationsDialog(
            alerts = leaveAlerts,
            todayDisplayDate = successSnapshot?.dashboardMetrics?.todayDisplayDate
                ?: PayrollCalculator.isoToDisplayDate(PayrollCalculator.todayIso()),
            isUnacknowledged = hasUnacknowledgedLeave,
            onPlayBeep = { BeepAlertPlayer.playLeaveAlertBeep(context) },
            onAcknowledge = { viewModel.acknowledgeTodayLeaveAlerts(leaveSignature) },
            onOpenAttendance = { navigateTo(AppRoutes.ROUTE_DAILY_ATTENDANCE) },
            onDismiss = { showLeaveAlertsDialog = false }
        )
    }
}
