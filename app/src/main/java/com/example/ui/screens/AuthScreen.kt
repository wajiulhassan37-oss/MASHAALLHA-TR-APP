package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.auth.AppSession
import com.example.auth.ManagerAuthUtils
import com.example.auth.SessionStore
import com.example.auth.UserRole
import com.example.auth.attemptAutoSignIn
import com.example.auth.ensureGoogleFirebaseSession
import com.example.auth.onGoogleSignInClicked
import com.example.data.AttendanceRepository
import com.example.ui.components.APP_OFFICIAL_TITLE
import com.example.ui.components.CorporateBrandLogo
import com.example.ui.theme.BrandDisplayFontFamily
import com.example.ui.theme.BrandNavy
import com.example.ui.theme.BrandNavyDeep
import com.example.ui.theme.BrandRoyalBlue
import com.example.ui.theme.BrandRoyalBright
import com.example.ui.theme.BrandSkyGlow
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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isWideScreen = maxWidth >= 780.dp

        if (isWideScreen) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Left Brand Showcase Panel (Tablet / Desktop)
                Box(
                    modifier = Modifier
                        .weight(0.48f)
                        .fillMaxHeight()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(BrandNavyDeep, BrandNavy, BrandRoyalBlue)
                            )
                        )
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    CorporatePatternCanvas(modifier = Modifier.fillMaxSize())
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 36.dp, vertical = 32.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        CorporateBrandLogo(size = 84.dp, cornerRadius = 22.dp)
                        Spacer(modifier = Modifier.height(24.dp))
                        Surface(
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "ENTERPRISE WORKFORCE SUITE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = APP_OFFICIAL_TITLE,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = BrandDisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.7.sp,
                                lineHeight = 34.sp
                            ),
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Centralized employee attendance, day-close control, time tracking, and automated Friday-aware PKR salary management.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Spacer(modifier = Modifier.height(28.dp))
                        ShowcaseFeatureRow(
                            icon = Icons.Filled.EventAvailable,
                            title = "Daily Attendance & Day Close",
                            subtitle = "Lock completed days so past work remains protected"
                        )
                        ShowcaseFeatureRow(
                            icon = Icons.Filled.Payments,
                            title = "Automated PKR Payroll",
                            subtitle = "Instant deduction calculations & Friday weekly holiday rules"
                        )
                        ShowcaseFeatureRow(
                            icon = Icons.Filled.CloudSync,
                            title = "Real-Time Multi-Device Sync",
                            subtitle = "Automatic 30-min cloud sync across Admin & Manager phones"
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        CreatorContactFooter(darkBackground = true)
                    }
                }

                // Right Login Form Panel
                Box(
                    modifier = Modifier
                        .weight(0.52f)
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LoginCard(
                        selectedRole = selectedRole,
                        onSelectRole = { role ->
                            selectedRole = role
                            errorMessage = null
                        },
                        adminPassword = adminPassword,
                        onAdminPasswordChange = { adminPassword = it; errorMessage = null },
                        showAdminPassword = showAdminPassword,
                        onToggleShowAdminPassword = { showAdminPassword = !showAdminPassword },
                        managerMobile = managerMobile,
                        onManagerMobileChange = { managerMobile = it; errorMessage = null },
                        managerPassword = managerPassword,
                        onManagerPasswordChange = { managerPassword = it; errorMessage = null },
                        showManagerPassword = showPassword,
                        onToggleShowManagerPassword = { showPassword = !showPassword },
                        isLoading = isLoading,
                        errorMessage = errorMessage,
                        onAdminSignIn = {
                            if (!ManagerAuthUtils.verifyAdminPassword(adminPassword)) {
                                errorMessage = "Incorrect Admin password. Enter the owner password to sign in as Admin."
                                return@LoginCard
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
                                onAuthCancelled = { isLoading = false }
                            )
                        },
                        onManagerSignIn = {
                            val normMobile = ManagerAuthUtils.normalizeMobile(managerMobile)
                            if (!ManagerAuthUtils.isValidMobile(normMobile)) {
                                errorMessage = "Enter a valid mobile number."
                                return@LoginCard
                            }
                            if (managerPassword.length < 4) {
                                errorMessage = "Enter the password set by Admin."
                                return@LoginCard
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
                        modifier = Modifier.widthIn(max = 460.dp)
                    )
                }
            }
        } else {
            // Mobile / Compact Vertical Layout
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                // Navy-to-Royal-Blue Corporate Hero Backdrop
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(295.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(BrandNavyDeep, BrandNavy, BrandRoyalBlue)
                            )
                        )
                ) {
                    CorporatePatternCanvas(modifier = Modifier.fillMaxSize())
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(6.dp))
                    CorporateBrandLogo(
                        size = 86.dp,
                        cornerRadius = 22.dp,
                        showLightBorder = true
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = APP_OFFICIAL_TITLE,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = BrandDisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.6.sp,
                            lineHeight = 25.sp
                        ),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 440.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "Workforce Tracking · Payroll · Cloud Sync",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.94f),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    LoginCard(
                        selectedRole = selectedRole,
                        onSelectRole = { role ->
                            selectedRole = role
                            errorMessage = null
                        },
                        adminPassword = adminPassword,
                        onAdminPasswordChange = { adminPassword = it; errorMessage = null },
                        showAdminPassword = showAdminPassword,
                        onToggleShowAdminPassword = { showAdminPassword = !showAdminPassword },
                        managerMobile = managerMobile,
                        onManagerMobileChange = { managerMobile = it; errorMessage = null },
                        managerPassword = managerPassword,
                        onManagerPasswordChange = { managerPassword = it; errorMessage = null },
                        showManagerPassword = showPassword,
                        onToggleShowManagerPassword = { showPassword = !showPassword },
                        isLoading = isLoading,
                        errorMessage = errorMessage,
                        onAdminSignIn = {
                            if (!ManagerAuthUtils.verifyAdminPassword(adminPassword)) {
                                errorMessage = "Incorrect Admin password. Enter the owner password to sign in as Admin."
                                return@LoginCard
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
                                onAuthCancelled = { isLoading = false }
                            )
                        },
                        onManagerSignIn = {
                            val normMobile = ManagerAuthUtils.normalizeMobile(managerMobile)
                            if (!ManagerAuthUtils.isValidMobile(normMobile)) {
                                errorMessage = "Enter a valid mobile number."
                                return@LoginCard
                            }
                            if (managerPassword.length < 4) {
                                errorMessage = "Enter the password set by Admin."
                                return@LoginCard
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
                        modifier = Modifier.widthIn(max = 500.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    CreatorContactFooter(
                        darkBackground = false,
                        modifier = Modifier.widthIn(max = 500.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Secured Cloud Portal · Role-Based Access",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun CreatorContactFooter(
    darkBackground: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("login_creator_footer"),
        shape = RoundedCornerShape(16.dp),
        color = if (darkBackground) {
            Color.White.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (darkBackground) {
                Color.White.copy(alpha = 0.22f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = "Creator",
                    tint = if (darkBackground) Color.White else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Created by Waji Ul Hassan",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (darkBackground) Color.White else MaterialTheme.colorScheme.onSurface
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Phone,
                    contentDescription = "Contact Number",
                    tint = if (darkBackground) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Contact No: 0345-1111143",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (darkBackground) Color.White.copy(alpha = 0.92f) else MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun LoginCard(
    selectedRole: UserRole,
    onSelectRole: (UserRole) -> Unit,
    adminPassword: String,
    onAdminPasswordChange: (String) -> Unit,
    showAdminPassword: Boolean,
    onToggleShowAdminPassword: () -> Unit,
    managerMobile: String,
    onManagerMobileChange: (String) -> Unit,
    managerPassword: String,
    onManagerPasswordChange: (String) -> Unit,
    showManagerPassword: Boolean,
    onToggleShowManagerPassword: () -> Unit,
    isLoading: Boolean,
    errorMessage: String?,
    onAdminSignIn: () -> Unit,
    onManagerSignIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        focusedContainerColor = MaterialTheme.colorScheme.surface,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(modifier = Modifier.padding(22.dp)) {
            Text(
                text = "Portal Sign In",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Choose Admin or Manager credentials to access your workspace",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedRole == UserRole.ADMIN,
                    onClick = { onSelectRole(UserRole.ADMIN) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = BrandNavy,
                        activeContentColor = Color.White
                    ),
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.AdminPanelSettings,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("role_tab_admin")
                ) {
                    Text("Admin", fontWeight = FontWeight.SemiBold)
                }
                SegmentedButton(
                    selected = selectedRole == UserRole.MANAGER,
                    onClick = { onSelectRole(UserRole.MANAGER) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = BrandNavy,
                        activeContentColor = Color.White
                    ),
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.ManageAccounts,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("role_tab_manager")
                ) {
                    Text("Manager", fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            AnimatedContent(targetState = selectedRole, label = "role_auth_content") { role ->
                if (role == UserRole.ADMIN) {
                    Column {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FeatureBullet(
                                    icon = Icons.Filled.AdminPanelSettings,
                                    text = "Full control over Staff, Salaries & Day Reopen"
                                )
                                FeatureBullet(
                                    icon = Icons.Filled.CloudSync,
                                    text = "Real-time cloud sync & PDF/Excel reporting"
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedTextField(
                            value = adminPassword,
                            onValueChange = onAdminPasswordChange,
                            label = { Text("Admin Password") },
                            placeholder = { Text("Enter owner password") },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            visualTransformation = if (showAdminPassword) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(onClick = onToggleShowAdminPassword) {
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
                            ErrorBanner(errorMessage)
                        }

                        Spacer(modifier = Modifier.height(18.dp))
                        CorporateGradientButton(
                            text = if (isLoading) "Signing in..." else "Sign in as Admin (Google)",
                            icon = Icons.Filled.Lock,
                            isLoading = isLoading,
                            onClick = onAdminSignIn,
                            modifier = Modifier.testTag("google_sign_in_button")
                        )
                    }
                } else {
                    Column {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FeatureBullet(
                                    icon = Icons.Filled.EventAvailable,
                                    text = "Mark Daily Attendance & Close Day"
                                )
                                FeatureBullet(
                                    icon = Icons.Filled.Assessment,
                                    text = "View Staff Dashboard & Attendance Reports"
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedTextField(
                            value = managerMobile,
                            onValueChange = onManagerMobileChange,
                            label = { Text("Manager Mobile Number") },
                            placeholder = { Text("03001234567") },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.PhoneAndroid,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manager_login_mobile_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = managerPassword,
                            onValueChange = onManagerPasswordChange,
                            label = { Text("Manager Password") },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            visualTransformation = if (showManagerPassword) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(onClick = onToggleShowManagerPassword) {
                                    Icon(
                                        imageVector = if (showManagerPassword) {
                                            Icons.Filled.VisibilityOff
                                        } else {
                                            Icons.Filled.Visibility
                                        },
                                        contentDescription = if (showManagerPassword) {
                                            "Hide password"
                                        } else {
                                            "Show password"
                                        }
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manager_login_password_input")
                        )

                        if (errorMessage != null) {
                            ErrorBanner(errorMessage)
                        }

                        Spacer(modifier = Modifier.height(18.dp))
                        CorporateGradientButton(
                            text = if (isLoading) "Logging in..." else "Login as Manager",
                            icon = Icons.Filled.ManageAccounts,
                            isLoading = isLoading,
                            onClick = onManagerSignIn,
                            modifier = Modifier.testTag("manager_login_button")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CorporateGradientButton(
    text: String,
    icon: ImageVector,
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = !isLoading,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = Color.White,
            disabledContainerColor = BrandRoyalBlue.copy(alpha = 0.55f),
            disabledContentColor = Color.White.copy(alpha = 0.85f)
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(BrandNavy, BrandRoyalBlue, BrandRoyalBright)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun CorporatePatternCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawCircle(
            color = BrandSkyGlow.copy(alpha = 0.12f),
            radius = size.minDimension * 0.45f,
            center = Offset(size.width * 0.9f, size.height * 0.15f)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.06f),
            radius = size.minDimension * 0.35f,
            center = Offset(size.width * 0.12f, size.height * 0.82f)
        )
    }
}

@Composable
private fun ShowcaseFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = Color.White.copy(alpha = 0.14f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.size(42.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.78f)
            )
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
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun FeatureBullet(icon: ImageVector, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
