package com.example.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.R
import com.example.auth.SessionStore
import com.example.auth.UserRole
import com.example.data.AttendanceRepository
import com.example.domain.PayrollCalculator
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

object AutoSyncTimeFormatter {
    fun formatClockTime(epochMillis: Long = System.currentTimeMillis()): String {
        val formatter = SimpleDateFormat("hh:mm a", Locale.getDefault())
        return formatter.format(Date(epochMillis))
    }
}

class NetworkConnectivityObserver(context: Context) {
    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    fun isCurrentlyOnline(): Boolean {
        val activeNetwork = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun observeOnlineState(): Flow<Boolean> = callbackFlow {
        trySend(isCurrentlyOnline())
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(isCurrentlyOnline())
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                trySend(networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
            }

            override fun onLost(network: Network) {
                trySend(isCurrentlyOnline())
            }

            override fun onUnavailable() {
                trySend(false)
            }
        }

        try {
            connectivityManager.registerDefaultNetworkCallback(callback)
        } catch (e: Exception) {
            Log.w("NetworkObserver", "Failed to register network callback", e)
            trySend(isCurrentlyOnline())
        }

        awaitClose {
            try {
                connectivityManager.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
            }
        }
    }.distinctUntilChanged()
}

class CloudSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.success()
        val sessionStore = SessionStore(applicationContext)
        val session = sessionStore.loadSessionForUid(uid) ?: return Result.success()

        val databaseId = applicationContext.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(databaseId)
        val repository = AttendanceRepository(db)
        val monthKey = PayrollCalculator.currentMonthKey()

        return try {
            val syncResult = if (session.role == UserRole.ADMIN) {
                repository.syncAdminFromServer(session.adminUid, monthKey).map { summary ->
                    "Auto-synced ${AutoSyncTimeFormatter.formatClockTime()} (${summary.totalEmployees} staff)"
                }
            } else {
                repository.syncManagerFromServer(
                    adminUid = session.adminUid,
                    managerAuthUid = session.authUid,
                    monthKey = monthKey
                ).map { summary ->
                    "Auto-synced ${AutoSyncTimeFormatter.formatClockTime()} (${summary.totalStaffCount} staff)"
                }
            }

            if (syncResult.isSuccess) {
                val status = syncResult.getOrDefault("Auto-synced ${AutoSyncTimeFormatter.formatClockTime()}")
                sessionStore.saveLastSyncStatus(status)
                Result.success()
            } else {
                if (runAttemptCount < 3) Result.retry() else Result.failure()
            }
        } catch (e: Exception) {
            Log.w("CloudSyncWorker", "Background auto-sync attempt failed", e)
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}

object AutoSyncScheduler {
    const val AUTO_SYNC_INTERVAL_MINUTES = 30L
    private const val UNIQUE_SYNC_WORK_NAME = "mashaallah_traders_auto_sync"

    fun schedulePeriodicSync(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<CloudSyncWorker>(
            AUTO_SYNC_INTERVAL_MINUTES,
            TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag("auto_sync")
            .build()

        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(
                UNIQUE_SYNC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
    }

    fun cancelPeriodicSync(context: Context) {
        WorkManager.getInstance(context.applicationContext)
            .cancelUniqueWork(UNIQUE_SYNC_WORK_NAME)
    }
}
