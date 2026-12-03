package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.auth.ManagerAuthUtils
import com.example.domain.ManagerAccount
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusChip
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusAbsentBg
import com.example.ui.theme.StatusAbsentFg
import com.example.ui.theme.StatusPresentBg
import com.example.ui.theme.StatusPresentFg

@Composable
fun ManagersScreen(
    companyName: String,
    managers: List<ManagerAccount>,
    isBusy: Boolean,
    onAddManager: (name: String, mobile: String, password: String, onDone: () -> Unit) -> Unit,
    onUpdatePassword: (manager: ManagerAccount, newPassword: String, onDone: () -> Unit) -> Unit,
    onToggleActive: (ManagerAccount) -> Unit,
    onDeleteManager: (ManagerAccount) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var resetTarget by remember { mutableStateOf<ManagerAccount?>(null) }
    var deleteTarget by remember { mutableStateOf<ManagerAccount?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Manager Role Access",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Add a Manager with their mobile number and password. Managers can log in on their phone to view Dashboard, mark Daily Attendance, and export Attendance Reports — without seeing staff salaries or payroll settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            if (managers.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.ManageAccounts,
                        title = "No Managers Added Yet",
                        subtitle = "Tap Add Manager to create a separate Mobile + Password login for your supervisor or branch manager.",
                        action = {
                            Button(
                                onClick = { showAddDialog = true },
                                modifier = Modifier.testTag("empty_add_manager_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Add Manager")
                            }
                        }
                    )
                }
            } else {
                items(managers, key = { it.id }) { mgr ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mgr.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PhoneAndroid,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = mgr.mobile,
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                StatusChip(
                                    text = if (mgr.active) "Active" else "Disabled",
                                    bg = if (mgr.active) StatusPresentBg else StatusAbsentBg,
                                    fg = if (mgr.active) StatusPresentFg else StatusAbsentFg
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (mgr.active) "Login Enabled" else "Login Disabled",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Switch(
                                    checked = mgr.active,
                                    enabled = !isBusy,
                                    onCheckedChange = { onToggleActive(mgr) }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    enabled = !isBusy,
                                    onClick = { resetTarget = mgr },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Change Password")
                                }
                                OutlinedButton(
                                    enabled = !isBusy,
                                    onClick = { deleteTarget = mgr },
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    ),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete manager", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_manager_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Add Manager")
        }
    }

    if (showAddDialog) {
        AddManagerDialog(
            companyName = companyName,
            isBusy = isBusy,
            onDismiss = { showAddDialog = false },
            onConfirm = { name, mobile, password ->
                onAddManager(name, mobile, password) {
                    showAddDialog = false
                }
            }
        )
    }

    val targetForReset = resetTarget
    if (targetForReset != null) {
        ResetManagerPasswordDialog(
            manager = targetForReset,
            isBusy = isBusy,
            onDismiss = { resetTarget = null },
            onConfirm = { newPass ->
                onUpdatePassword(targetForReset, newPass) {
                    resetTarget = null
                }
            }
        )
    }

    val targetForDelete = deleteTarget
    if (targetForDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Manager?") },
            text = {
                Text("Remove ${targetForDelete.name} (${targetForDelete.mobile})? They will immediately lose Manager login access.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteManager(targetForDelete)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AddManagerDialog(
    companyName: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (name: String, mobile: String, password: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add New Manager") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "For $companyName. Share the mobile number and password with your Manager to log in on their phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; validationError = null },
                    label = { Text("Manager Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("manager_name_input")
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it; validationError = null },
                    label = { Text("Mobile Number (e.g. 03001234567)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("manager_mobile_input")
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; validationError = null },
                    label = { Text("Password (min 6 characters)") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("manager_password_input")
                )
                if (validationError != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = validationError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    val cleanName = name.trim()
                    val normMobile = ManagerAuthUtils.normalizeMobile(mobile)
                    when {
                        cleanName.isEmpty() -> validationError = "Enter manager name."
                        !ManagerAuthUtils.isValidMobile(normMobile) -> validationError = "Enter a valid mobile number (7–15 digits)."
                        password.length < 6 -> validationError = "Password must be at least 6 characters."
                        else -> onConfirm(cleanName, normMobile, password)
                    }
                },
                modifier = Modifier.testTag("save_manager_button")
            ) {
                Text(if (isBusy) "Creating..." else "Create Manager")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ResetManagerPasswordDialog(
    manager: ManagerAccount,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var newPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change Password · ${manager.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Mobile: ${manager.mobile}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily)
                )
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it; err = null },
                    label = { Text("New Password (min 6 chars)") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                if (err != null) {
                    Text(
                        text = err!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    if (newPassword.length < 6) {
                        err = "Password must be at least 6 characters."
                    } else {
                        onConfirm(newPassword)
                    }
                }
            ) {
                Text(if (isBusy) "Updating..." else "Save Password")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
