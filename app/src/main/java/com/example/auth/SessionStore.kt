package com.example.auth

import android.content.Context
import java.security.MessageDigest

enum class UserRole {
    ADMIN,
    MANAGER
}

data class AppSession(
    val role: UserRole,
    val authUid: String,
    val adminUid: String,
    val managerId: String = "",
    val managerName: String = "",
    val managerMobile: String = "",
    val companyName: String = "MashaAllah Traders",
    val loginToken: String = ""
)

object ManagerAuthUtils {
    private const val ADMIN_PASSCODE_SALT = "mt_admin_v1"
    private const val ADMIN_PASSCODE_HASH =
        "67a2343c9eb8074bc3abf2e150fcd72142d47939e8f800483113c1e66a43bc15"

    fun normalizeMobile(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        return when {
            digits.startsWith("0092") && digits.length > 4 -> "0" + digits.substring(4)
            digits.startsWith("92") && digits.length == 12 -> "0" + digits.substring(2)
            digits.length == 10 && digits.startsWith("3") -> "0$digits"
            else -> digits
        }
    }

    fun isValidMobile(normalizedMobile: String): Boolean =
        normalizedMobile.length in 7..15

    fun computeLoginToken(normalizedMobile: String, password: String): String {
        val payload = "mt_mgr_v1|$normalizedMobile|$password"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(payload.toByteArray(Charsets.UTF_8))
        return digest.joinToString(separator = "") { b -> "%02x".format(b) }
    }

    fun verifyAdminPassword(password: String): Boolean {
        if (password.isEmpty()) return false
        val payload = "$ADMIN_PASSCODE_SALT|$password"
        val digestHex = MessageDigest.getInstance("SHA-256")
            .digest(payload.toByteArray(Charsets.UTF_8))
            .joinToString(separator = "") { b -> "%02x".format(b) }
        return MessageDigest.isEqual(
            digestHex.toByteArray(Charsets.UTF_8),
            ADMIN_PASSCODE_HASH.toByteArray(Charsets.UTF_8)
        )
    }
}

class SessionStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("mashaallah_session_prefs", Context.MODE_PRIVATE)

    fun saveAdminSession(authUid: String) {
        prefs.edit()
            .putString(KEY_ROLE, UserRole.ADMIN.name)
            .putString(KEY_AUTH_UID, authUid)
            .putString(KEY_ADMIN_UID, authUid)
            .putBoolean(KEY_ADMIN_VERIFIED, true)
            .remove(KEY_MANAGER_ID)
            .remove(KEY_MANAGER_NAME)
            .remove(KEY_MANAGER_MOBILE)
            .remove(KEY_COMPANY_NAME)
            .remove(KEY_LOGIN_TOKEN)
            .apply()
    }

    fun saveManagerSession(session: AppSession) {
        prefs.edit()
            .putString(KEY_ROLE, UserRole.MANAGER.name)
            .putString(KEY_AUTH_UID, session.authUid)
            .putString(KEY_ADMIN_UID, session.adminUid)
            .remove(KEY_ADMIN_VERIFIED)
            .putString(KEY_MANAGER_ID, session.managerId)
            .putString(KEY_MANAGER_NAME, session.managerName)
            .putString(KEY_MANAGER_MOBILE, session.managerMobile)
            .putString(KEY_COMPANY_NAME, session.companyName)
            .putString(KEY_LOGIN_TOKEN, session.loginToken)
            .apply()
    }

    fun hasSavedSession(): Boolean {
        val storedRole = prefs.getString(KEY_ROLE, null) ?: return false
        val storedAuthUid = prefs.getString(KEY_AUTH_UID, null).orEmpty()
        if (storedAuthUid.isBlank()) return false
        return when (storedRole) {
            UserRole.ADMIN.name -> prefs.getBoolean(KEY_ADMIN_VERIFIED, false)
            UserRole.MANAGER.name -> {
                val adminUid = prefs.getString(KEY_ADMIN_UID, null).orEmpty()
                val managerId = prefs.getString(KEY_MANAGER_ID, null).orEmpty()
                val token = prefs.getString(KEY_LOGIN_TOKEN, null).orEmpty()
                adminUid.isNotBlank() && managerId.isNotBlank() && token.length == 64
            }
            else -> false
        }
    }

    fun loadSessionForUid(authUid: String): AppSession? {
        if (authUid.isBlank()) return null
        val storedRole = prefs.getString(KEY_ROLE, null) ?: return null
        val storedAuthUid = prefs.getString(KEY_AUTH_UID, null) ?: return null
        if (storedAuthUid != authUid) return null

        return when (storedRole) {
            UserRole.MANAGER.name -> {
                val adminUid = prefs.getString(KEY_ADMIN_UID, null).orEmpty()
                val managerId = prefs.getString(KEY_MANAGER_ID, null).orEmpty()
                val token = prefs.getString(KEY_LOGIN_TOKEN, null).orEmpty()
                if (adminUid.isNotBlank() && managerId.isNotBlank() && token.length == 64) {
                    AppSession(
                        role = UserRole.MANAGER,
                        authUid = authUid,
                        adminUid = adminUid,
                        managerId = managerId,
                        managerName = prefs.getString(KEY_MANAGER_NAME, "Manager").orEmpty(),
                        managerMobile = prefs.getString(KEY_MANAGER_MOBILE, "").orEmpty(),
                        companyName = prefs.getString(KEY_COMPANY_NAME, "MashaAllah Traders").orEmpty(),
                        loginToken = token
                    )
                } else {
                    null
                }
            }
            UserRole.ADMIN.name -> {
                if (prefs.getBoolean(KEY_ADMIN_VERIFIED, false)) {
                    AppSession(
                        role = UserRole.ADMIN,
                        authUid = authUid,
                        adminUid = authUid
                    )
                } else {
                    null
                }
            }
            else -> null
        }
    }

    fun saveLastSyncStatus(statusText: String, epochMillis: Long = System.currentTimeMillis()) {
        prefs.edit()
            .putString(KEY_LAST_SYNC_TEXT, statusText)
            .putLong(KEY_LAST_SYNC_TIME, epochMillis)
            .apply()
    }

    fun getLastSyncStatus(): String? = prefs.getString(KEY_LAST_SYNC_TEXT, null)

    fun getLastSyncEpochMillis(): Long = prefs.getLong(KEY_LAST_SYNC_TIME, 0L)

    fun saveAcknowledgedLeaveSignature(signature: String) {
        prefs.edit()
            .putString(KEY_ACKNOWLEDGED_LEAVE_SIG, signature)
            .apply()
    }

    fun getAcknowledgedLeaveSignature(): String? = prefs.getString(KEY_ACKNOWLEDGED_LEAVE_SIG, null)

    fun clearSession() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val KEY_ROLE = "role"
        const val KEY_AUTH_UID = "auth_uid"
        const val KEY_ADMIN_UID = "admin_uid"
        const val KEY_ADMIN_VERIFIED = "admin_verified"
        const val KEY_MANAGER_ID = "manager_id"
        const val KEY_MANAGER_NAME = "manager_name"
        const val KEY_MANAGER_MOBILE = "manager_mobile"
        const val KEY_COMPANY_NAME = "company_name"
        const val KEY_LOGIN_TOKEN = "login_token"
        const val KEY_LAST_SYNC_TEXT = "last_sync_text"
        const val KEY_LAST_SYNC_TIME = "last_sync_time"
        const val KEY_ACKNOWLEDGED_LEAVE_SIG = "acknowledged_leave_sig"
    }
}
