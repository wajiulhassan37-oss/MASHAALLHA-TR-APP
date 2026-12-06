package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Weekend
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.auth.UserRole
import com.example.domain.PayrollCalculator
import com.example.ui.AppDataSnapshot
import com.example.ui.components.APP_OFFICIAL_TITLE
import com.example.ui.components.AdminLeaveNotificationCard
import com.example.ui.components.CorporateBrandLogo
import com.example.ui.components.FridayHolidayBadge
import com.example.ui.theme.BrandDisplayFontFamily
import com.example.ui.theme.BrandNavy
import com.example.ui.theme.BrandNavyDeep
import com.example.ui.theme.BrandRoyalBlue
import com.example.ui.theme.BrandRoyalBright
import com.example.ui.theme.BrandSkyGlow
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusAbsentBg
import com.example.ui.theme.StatusAbsentFg
import com.example.ui.theme.StatusPaidLeaveBg
import com.example.ui.theme.StatusPaidLeaveFg
import com.example.ui.theme.StatusPresentBg
import com.example.ui.theme.StatusPresentFg
import com.example.ui.theme.StatusUnpaidLeaveBg
import com.example.ui.theme.StatusUnpaidLeaveFg

@Composable
fun DashboardScreen(
    snapshot: AppDataSnapshot,
    isOnline: Boolean = true,
    isSyncing: Boolean = false,
    lastSyncText: String = "Auto-sync active (Every 30m)",
    isLeaveAlertUnacknowledged: Boolean = false,
    onPlayLeaveBeep: () -> Unit = {},
    onAcknowledgeLeaveAlerts: () -> Unit = {},
    onSyncNow: () -> Unit = {},
    onNavigateDailyAttendance: () -> Unit,
    onNavigateAttendanceHistory: () -> Unit,
    onNavigateEmployees: () -> Unit,
    onNavigateSalary: () -> Unit,
    onNavigateReports: () -> Unit,
    onNavigateManagers: () -> Unit
) {
    val isAdmin = snapshot.role == UserRole.ADMIN
    val metrics = snapshot.dashboardMetrics
    val monthInfo = metrics.currentMonthInfo
    val pendingSubmissionsCount = snapshot.staffSubmissions.count { it.status == "PENDING" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Corporate Hero Branding Header Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = BrandNavy),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(BrandNavyDeep, BrandNavy, BrandRoyalBlue)
                        )
                    )
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawCircle(
                        color = BrandSkyGlow.copy(alpha = 0.14f),
                        radius = size.minDimension * 0.65f,
                        center = Offset(size.width * 0.94f, size.height * 0.15f)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.06f),
                        radius = size.minDimension * 0.45f,
                        center = Offset(size.width * 0.08f, size.height * 0.95f)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CorporateBrandLogo(
                            size = 56.dp,
                            cornerRadius = 15.dp,
                            showLightBorder = true
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = if (isAdmin) "ADMIN PORTAL" else "MANAGER · ${snapshot.activeUserDisplayName.uppercase()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                                if (metrics.todayIsFriday) {
                                    FridayHolidayBadge()
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = APP_OFFICIAL_TITLE,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = BrandDisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.45.sp,
                                    lineHeight = 20.sp
                                ),
                                color = Color.White
                            )
                            if (snapshot.companyName.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    color = Color.White.copy(alpha = 0.20f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                    modifier = Modifier.testTag("dashboard_business_name_badge")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Business,
                                            contentDescription = "Business Name",
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = snapshot.companyName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Today: ${metrics.todayDisplayDate} · ${monthInfo.displayTitle}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.86f)
                            )
                        }
                    }

                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Weekend,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Friday Weekly Holiday Auto-Excluded",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                            Text(
                                text = "${monthInfo.totalWorkingDays}/${monthInfo.totalCalendarDays} work days",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        if (isAdmin && snapshot.todayLeaveAlerts.isNotEmpty()) {
            AdminLeaveNotificationCard(
                alerts = snapshot.todayLeaveAlerts,
                todayDisplayDate = metrics.todayDisplayDate,
                isUnacknowledged = isLeaveAlertUnacknowledged,
                onPlayBeep = onPlayLeaveBeep,
                onAcknowledge = onAcknowledgeLeaveAlerts,
                onViewAttendance = onNavigateDailyAttendance
            )
        }

        // Internet Cloud Sync Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isOnline) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.errorContainer
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudSync,
                            contentDescription = null,
                            tint = if (isOnline) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (pendingSubmissionsCount > 0) {
                                if (isAdmin) "$pendingSubmissionsCount Manager Staff Pending Sync"
                                else "$pendingSubmissionsCount New Staff Waiting Sync"
                            } else {
                                lastSyncText
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (!isOnline) {
                                "Internet OFF · Will auto-sync when internet turns ON"
                            } else if (isAdmin) {
                                "Auto-syncs on internet ON & every 30 min · Tap Sync anytime"
                            } else {
                                "Auto-syncs to Main Admin on internet ON & every 30 min"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedButton(
                    enabled = !isSyncing,
                    onClick = onSyncNow,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    modifier = Modifier.testTag("dashboard_sync_button")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(if (isSyncing) "Syncing" else "Sync Now")
                }
            }
        }

        // Today's Day Close Status Card
        val todayClosed = snapshot.todayDayClose?.closed == true
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onNavigateDailyAttendance)
                .testTag("dashboard_day_close_card"),
            colors = CardDefaults.cardColors(
                containerColor = if (todayClosed) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.surface
                }
            ),
            border = BorderStroke(
                1.dp,
                if (todayClosed) MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                else MaterialTheme.colorScheme.outlineVariant
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (todayClosed) MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.primaryContainer
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (todayClosed) Icons.Filled.Lock else Icons.Filled.LockOpen,
                            contentDescription = null,
                            tint = if (todayClosed) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (todayClosed) {
                                "Today Closed (${metrics.todayDisplayDate})"
                            } else {
                                "Today Open (${metrics.todayDisplayDate})"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (todayClosed) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                        Text(
                            text = if (todayClosed) {
                                val by = snapshot.todayDayClose?.closedByName?.ifBlank { "Closed" } ?: "Closed"
                                "Closed by $by · Only Admin can edit closed days"
                            } else {
                                "Close day before midnight to lock edits for Manager"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (todayClosed) {
                                MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
                OutlinedButton(
                    onClick = onNavigateDailyAttendance,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(if (todayClosed) (if (isAdmin) "Manage" else "View") else "Close Day")
                }
            }
        }

        // Attendance KPI Section
        Text(
            text = "Today's Staff Overview",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onNavigateEmployees)
                .testTag("dashboard_total_staff_card"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Groups,
                            contentDescription = "Total Staff",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Total Staff",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${metrics.totalActiveEmployees} Active · ${metrics.totalInactiveEmployees} Inactive",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "${metrics.totalEmployees}",
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val useFourCols = maxWidth >= 640.dp
            if (useFourCols) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DashboardKpiCard(
                        title = "Active Staff",
                        value = "${metrics.totalActiveEmployees}",
                        icon = Icons.Filled.Groups,
                        badgeBg = MaterialTheme.colorScheme.primaryContainer,
                        badgeFg = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateEmployees
                    )
                    DashboardKpiCard(
                        title = if (metrics.todayIsFriday) "Friday Holiday" else "Today Present",
                        value = "${metrics.todayPresent}",
                        icon = Icons.Filled.CheckCircle,
                        badgeBg = StatusPresentBg,
                        badgeFg = StatusPresentFg,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateDailyAttendance
                    )
                    DashboardKpiCard(
                        title = "Today Absent",
                        value = "${metrics.todayAbsent}",
                        icon = Icons.Filled.EventBusy,
                        badgeBg = StatusAbsentBg,
                        badgeFg = StatusAbsentFg,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateDailyAttendance
                    )
                    DashboardKpiCard(
                        title = "On Leave",
                        value = "${metrics.todayOnLeave}",
                        icon = Icons.Filled.Badge,
                        badgeBg = StatusPaidLeaveBg,
                        badgeFg = StatusPaidLeaveFg,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateDailyAttendance
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DashboardKpiCard(
                            title = "Active Staff",
                            value = "${metrics.totalActiveEmployees}",
                            icon = Icons.Filled.Groups,
                            badgeBg = MaterialTheme.colorScheme.primaryContainer,
                            badgeFg = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateEmployees
                        )
                        DashboardKpiCard(
                            title = if (metrics.todayIsFriday) "Friday Holiday" else "Today Present",
                            value = "${metrics.todayPresent}",
                            icon = Icons.Filled.CheckCircle,
                            badgeBg = StatusPresentBg,
                            badgeFg = StatusPresentFg,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateDailyAttendance
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DashboardKpiCard(
                            title = "Today Absent",
                            value = "${metrics.todayAbsent}",
                            icon = Icons.Filled.EventBusy,
                            badgeBg = StatusAbsentBg,
                            badgeFg = StatusAbsentFg,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateDailyAttendance
                        )
                        DashboardKpiCard(
                            title = "On Leave",
                            value = "${metrics.todayOnLeave}",
                            icon = Icons.Filled.Badge,
                            badgeBg = StatusPaidLeaveBg,
                            badgeFg = StatusPaidLeaveFg,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateDailyAttendance
                        )
                    }
                }
            }
        }

        if (isAdmin) {
            // Salary KPI Grid (Admin ONLY)
            Text(
                text = "${monthInfo.displayTitle} Payroll Summary (PKR)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val useFourCols = maxWidth >= 680.dp
                if (useFourCols) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DashboardKpiCard(
                            title = "Month Salary Total",
                            value = PayrollCalculator.formatPkr(metrics.currentMonthSalaryTotal),
                            icon = Icons.Filled.AccountBalanceWallet,
                            badgeBg = MaterialTheme.colorScheme.primaryContainer,
                            badgeFg = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateSalary
                        )
                        DashboardKpiCard(
                            title = "Total Deductions",
                            value = PayrollCalculator.formatPkr(metrics.totalSalaryDeductions),
                            icon = Icons.Filled.MoneyOff,
                            badgeBg = StatusAbsentBg,
                            badgeFg = StatusAbsentFg,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateSalary
                        )
                        DashboardKpiCard(
                            title = "Salary Paid",
                            value = PayrollCalculator.formatPkr(metrics.salaryPaid),
                            icon = Icons.Filled.Paid,
                            badgeBg = StatusPresentBg,
                            badgeFg = StatusPresentFg,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateSalary
                        )
                        DashboardKpiCard(
                            title = "Remaining Salary",
                            value = PayrollCalculator.formatPkr(metrics.remainingSalary),
                            icon = Icons.Filled.PendingActions,
                            badgeBg = StatusUnpaidLeaveBg,
                            badgeFg = StatusUnpaidLeaveFg,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateSalary
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            DashboardKpiCard(
                                title = "Month Salary Total",
                                value = PayrollCalculator.formatPkr(metrics.currentMonthSalaryTotal),
                                icon = Icons.Filled.AccountBalanceWallet,
                                badgeBg = MaterialTheme.colorScheme.primaryContainer,
                                badgeFg = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f),
                                onClick = onNavigateSalary
                            )
                            DashboardKpiCard(
                                title = "Total Deductions",
                                value = PayrollCalculator.formatPkr(metrics.totalSalaryDeductions),
                                icon = Icons.Filled.MoneyOff,
                                badgeBg = StatusAbsentBg,
                                badgeFg = StatusAbsentFg,
                                modifier = Modifier.weight(1f),
                                onClick = onNavigateSalary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            DashboardKpiCard(
                                title = "Salary Paid",
                                value = PayrollCalculator.formatPkr(metrics.salaryPaid),
                                icon = Icons.Filled.Paid,
                                badgeBg = StatusPresentBg,
                                badgeFg = StatusPresentFg,
                                modifier = Modifier.weight(1f),
                                onClick = onNavigateSalary
                            )
                            DashboardKpiCard(
                                title = "Remaining Salary",
                                value = PayrollCalculator.formatPkr(metrics.remainingSalary),
                                icon = Icons.Filled.PendingActions,
                                badgeBg = StatusUnpaidLeaveBg,
                                badgeFg = StatusUnpaidLeaveFg,
                                modifier = Modifier.weight(1f),
                                onClick = onNavigateSalary
                            )
                        }
                    }
                }
            }
        }

        // Quick Actions
        Text(
            text = "Quick Actions",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (isAdmin) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onNavigateDailyAttendance,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("quick_mark_attendance_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandRoyalBright)
                ) {
                    Icon(Icons.Filled.EventAvailable, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Mark Attendance", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onNavigateSalary,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("quick_payroll_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Manage Payroll", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onNavigateManagers,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("quick_managers_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(Icons.Filled.ManageAccounts, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Managers (${snapshot.managers.size})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onNavigateReports,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("quick_reports_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(Icons.Filled.Assessment, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("PDF / Excel Reports", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onNavigateDailyAttendance,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("quick_mark_attendance_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandRoyalBright)
                ) {
                    Icon(Icons.Filled.EventAvailable, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Mark Attendance", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onNavigateEmployees,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("quick_add_staff_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(Icons.Filled.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Staff / Add New", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onNavigateAttendanceHistory,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("quick_history_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("History", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onNavigateReports,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("quick_reports_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(Icons.Filled.Assessment, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Reports (PDF)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun DashboardKpiCard(
    title: String,
    value: String,
    icon: ImageVector,
    badgeBg: Color,
    badgeFg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = badgeFg,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
