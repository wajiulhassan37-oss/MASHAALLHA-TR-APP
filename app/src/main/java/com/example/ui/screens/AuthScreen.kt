package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.auth.AppSession
import com.example.auth.ManagerAuthUtils
import com.example.auth.SessionStore
import com.example.auth.UserRole
import com.example.auth.attemptAutoSignIn
import com.example.auth.ensureGoogleFirebaseSession
import com.example.auth.onGoogleSignInClicked
import com.example.data.AttendanceRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    sessionStore: SessionStore,
    repository: AttendanceRepository,
    onSessionAuthenticated: (AppSession) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var selectedRole by remember { mutableStateOf(UserRole.ADMIN) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Admin password gate field
    var adminPassword by remember { mutableStateOf("") }
    var showAdminPassword by remember { mutableStateOf(false) }

    // Manager login fields
    var managerMobile by remember { mutableStateOf("") }
    var managerPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (sessionStore.hasSavedSession()) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    val uid = Firebase.auth.currentUser?.uid
                    val restored = if (!uid.isNullOrBlank()) {
                        sessionStore.loadSessionForUid(uid)
                    } else {
                        null
                    }
                    if (restored != null) {
                        onSessionAuthenticated(restored)
                    }
                },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Column {
                    Image(
                        painter = painterResource(id = R.drawable.img_distribution_header_1796234889135),
                        contentDescription = "MashaAllah Traders Distribution Ledger",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(155.dp)
                            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
                        contentScale = ContentScale.Crop
                    )

                    Column(modifier = Modifier.padding(22.dp)) {
                        Text(
                            text = "MashaAllah Traders",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Staff Attendance & PKR Salary Management",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = selectedRole == UserRole.ADMIN,
                                onClick = {
                                    selectedRole = UserRole.ADMIN
                                    errorMessage = null
                                },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                icon = {
                                    Icon(
                                        imageVector = Icons.Filled.AdminPanelSettings,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier.testTag("role_tab_admin")
                            ) {
                                Text("Admin")
                            }
                            SegmentedButton(
                                selected = selectedRole == UserRole.MANAGER,
                                onClick = {
                                    selectedRole = UserRole.MANAGER
                                    errorMessage = null
                                },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                icon = {
                                    Icon(
                                        imageVector = Icons.Filled.ManageAccounts,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier.testTag("role_tab_manager")
                            ) {
                                Text("Manager")
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        if (selectedRole == UserRole.ADMIN) {
                            FeatureBullet(
                                icon = Icons.Filled.CalendarToday,
                                text = "Full control: Staff, Salaries, Payroll & Manager Accounts"
                            )
                            FeatureBullet(
                                icon = Icons.Filled.Payments,
                                text = "Automatic Friday holiday, PKR payroll & PDF/Excel reports"
                            )
                            FeatureBullet(
                                icon = Icons.Filled.CloudSync,
                                text = "Real-time cloud sync & encrypted backup via Firebase"
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = adminPassword,
                                onValueChange = { adminPassword = it; errorMessage = null },
                                label = { Text("Admin Password") },
                                placeholder = { Text("Enter owner password") },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                visualTransformation = if (showAdminPassword) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                trailingIcon = {
                                    IconButton(onClick = { showAdminPassword = !showAdminPassword }) {
                                        Icon(
                                            imageVector = if (showAdminPassword) {
                                                Icons.Filled.VisibilityOff
                                            } else {
                                                Icons.Filled.Visibility
                                            },
                                            contentDescription = if (showAdminPassword) {
                                                "Hide admin password"
                                            } else {
                                                "Show admin password"
                                            }
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_login_password_input")
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Multi-phone tip: Use the same Owner Gmail on Admin phones. Use the Manager tab on staff phones so data syncs to Main Admin.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (errorMessage != null) {
                                ErrorBanner(errorMessage!!)
                            }

                            Spacer(modifier = Modifier.height(18.dp))
                            Button(
                                onClick = {
                                    if (!ManagerAuthUtils.verifyAdminPassword(adminPassword)) {
                                        errorMessage = "Incorrect Admin password. Enter the owner password to sign in as Admin."
                                        return@Button
                                    }
                                    errorMessage = null
                                    isLoading = true
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = {
                                            isLoading = false
                                            val uid = Firebase.auth.currentUser?.uid
                                            if (!uid.isNullOrBlank() && ManagerAuthUtils.verifyAdminPassword(adminPassword)) {
                                                adminPassword = ""
                                                sessionStore.saveAdminSession(uid)
                                                onSessionAuthenticated(
                                                    AppSession(
                                                        role = UserRole.ADMIN,
                                                        authUid = uid,
                                                        adminUid = uid
                                                    )
                                                )
                                            } else {
                                                errorMessage = "Admin verification failed. Please try again."
                                            }
                                        },
                                        onAuthError = { msg ->
                                            isLoading = false
                                            errorMessage = msg
                                        },
                                        scope = scope,
                                        onAuthCancelled = {
                                            isLoading = false
                                        }
                                    )
                                },
                                enabled = !isLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("google_sign_in_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                )
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.5.dp
                                    )
                                    Spacer(modifier = Modifier.size(10.dp))
                                    Text("Signing in...", style = MaterialTheme.typography.labelLarge)
                                } else {
                                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(10.dp))
                                    Text("Sign in as Admin (Google)", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        } else {
                            FeatureBullet(
                                icon = Icons.Filled.EventAvailable,
                                text = "Mark Daily Attendance & view Staff Dashboard"
                            )
                            FeatureBullet(
                                icon = Icons.Filled.Assessment,
                                text = "View Attendance History & share Attendance Reports"
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = managerMobile,
                                onValueChange = { managerMobile = it; errorMessage = null },
                                label = { Text("Manager Mobile Number") },
                                placeholder = { Text("03001234567") },
                                leadingIcon = { Icon(Icons.Filled.PhoneAndroid, contentDescription = null) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("manager_login_mobile_input")
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = managerPassword,
                                onValueChange = { managerPassword = it; errorMessage = null },
                                label = { Text("Manager Password") },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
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
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("manager_login_password_input")
                            )

                            if (errorMessage != null) {
                                ErrorBanner(errorMessage!!)
                            }

                            Spacer(modifier = Modifier.height(18.dp))
                            Button(
                                onClick = {
                                    val normMobile = ManagerAuthUtils.normalizeMobile(managerMobile)
                                    if (!ManagerAuthUtils.isValidMobile(normMobile)) {
                                        errorMessage = "Enter a valid mobile number."
                                        return@Button
                                    }
                                    if (managerPassword.length < 4) {
                                        errorMessage = "Enter the password set by Admin."
                                        return@Button
                                    }
                                    errorMessage = null
                                    isLoading = true
                                    scope.launch {
                                        val authRes = ensureGoogleFirebaseSession(context, credentialManager)
                                        if (authRes.isFailure) {
                                            isLoading = false
                                            val ex = authRes.exceptionOrNull()
                                            if (ex !is GetCredentialCancellationException) {
                                                errorMessage = ex?.localizedMessage ?: "Device verification failed."
                                            }
                                            return@launch
                                        }
                                        val mgrRes = repository.authenticateManager(normMobile, managerPassword)
                                        isLoading = false
                                        mgrRes.onSuccess { session ->
                                            sessionStore.saveManagerSession(session)
                                            onSessionAuthenticated(session)
                                        }.onFailure { err ->
                                            errorMessage = err.localizedMessage ?: "Invalid mobile number or password."
                                        }
                                    }
                                },
                                enabled = !isLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("manager_login_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.5.dp
                                    )
                                    Spacer(modifier = Modifier.size(10.dp))
                                    Text("Logging in...", style = MaterialTheme.typography.labelLarge)
                                } else {
                                    Icon(Icons.Filled.ManageAccounts, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(10.dp))
                                    Text("Login as Manager", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Spacer(modifier = Modifier.height(14.dp))
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(12.dp)
        )
    }
}

@Composable
private fun FeatureBullet(icon: ImageVector, text: String) {
    Row(
        modifier = Modifier.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
