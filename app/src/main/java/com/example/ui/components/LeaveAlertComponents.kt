package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.AttendanceStatus
import com.example.domain.TodayLeaveAlert
import com.example.ui.theme.StatusPaidLeaveBg
import com.example.ui.theme.StatusPaidLeaveFg
import com.example.ui.theme.StatusUnpaidLeaveBg
import com.example.ui.theme.StatusUnpaidLeaveFg

@Composable
fun AdminLeaveNotificationCard(
    alerts: List<TodayLeaveAlert>,
    todayDisplayDate: String,
    isUnacknowledged: Boolean,
    onPlayBeep: () -> Unit,
    onAcknowledge: () -> Unit,
    onViewAttendance: () -> Unit
) {
    if (alerts.isEmpty()) return

    val infiniteTransition = rememberInfiniteTransition(label = "leave_beep_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isUnacknowledged) 1.14f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val managerMarkerNames = alerts
        .filter { it.isMarkedByManager }
        .map { it.markedByName.ifBlank { "Manager" } }
        .distinct()

    val containerBg = if (isUnacknowledged) {
        Color(0xFFFFF7ED)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderColor = if (isUnacknowledged) {
        Color(0xFFEA580C)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    val accentColor = if (isUnacknowledged) {
        Color(0xFFC2410C)
    } else {
        MaterialTheme.colorScheme.primary
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_leave_alert_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerBg),
        border = BorderStroke(if (isUnacknowledged) 1.5.dp else 1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isUnacknowledged) 3.dp else 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .scale(pulseScale)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = "Leave Notification",
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "On Leave Today (${alerts.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isUnacknowledged) Color(0xFF7C2D12) else MaterialTheme.colorScheme.onSurface
                            )
                            if (isUnacknowledged) {
                                Surface(
                                    color = Color(0xFFEA580C),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "NEW ALERT",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (managerMarkerNames.isNotEmpty()) {
                                "Marked by Manager (${managerMarkerNames.joinToString(", ")}) · $todayDisplayDate"
                            } else {
                                "Today ($todayDisplayDate) Staff Leave Summary"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isUnacknowledged) Color(0xFF9A3412) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            alerts.forEach { alert ->
                LeaveAlertRow(alert = alert)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onPlayBeep,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("dashboard_play_beep_button")
                ) {
                    Icon(Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("Beep")
                }
                if (isUnacknowledged) {
                    Button(
                        onClick = onAcknowledge,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEA580C)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_ack_leave_button")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Got It")
                    }
                } else {
                    OutlinedButton(
                        onClick = onViewAttendance,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.EventAvailable, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Open Attendance")
                    }
                }
            }
        }
    }
}

@Composable
fun LeaveAlertRow(alert: TodayLeaveAlert) {
    val (bg, fg) = when (alert.status) {
        AttendanceStatus.PAID_LEAVE -> StatusPaidLeaveBg to StatusPaidLeaveFg
        else -> StatusUnpaidLeaveBg to StatusUnpaidLeaveFg
    }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${alert.employeeCode} · ${alert.employeeName}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = bg,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = alert.status.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = fg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            if (alert.note.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Notes,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Remarks: ${alert.note}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun LeaveNotificationsDialog(
    alerts: List<TodayLeaveAlert>,
    todayDisplayDate: String,
    isUnacknowledged: Boolean,
    onPlayBeep: () -> Unit,
    onAcknowledge: () -> Unit,
    onOpenAttendance: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    tint = Color(0xFFEA580C)
                )
                Text(
                    text = "Leave Alerts ($todayDisplayDate)",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            if (alerts.isEmpty()) {
                Text(
                    text = "No staff members are marked on Paid Leave or Unpaid Leave today ($todayDisplayDate).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(alerts, key = { it.employeeId }) { alert ->
                        LeaveAlertRow(alert = alert)
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (alerts.isNotEmpty()) {
                    TextButton(onClick = onPlayBeep) {
                        Text("Beep")
                    }
                    if (isUnacknowledged) {
                        Button(
                            onClick = {
                                onAcknowledge()
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEA580C))
                        ) {
                            Text("Got It")
                        }
                    } else {
                        Button(onClick = {
                            onOpenAttendance()
                            onDismiss()
                        }) {
                            Text("Attendance")
                        }
                    }
                } else {
                    TextButton(onClick = onDismiss) { Text("Close") }
                }
            }
        },
        dismissButton = {
            if (alerts.isNotEmpty()) {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}
