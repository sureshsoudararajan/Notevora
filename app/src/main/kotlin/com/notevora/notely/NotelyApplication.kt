package com.notevora.notely

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.hilt.work.HiltWorkerFactory
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.notevora.notely.core.common.ExternalPickerLockGuard
import com.notevora.notely.core.common.SafeLogger
import com.notevora.notely.core.security.vault.VaultCryptoManager
import com.notevora.notely.domain.model.LockTimeout
import com.notevora.notely.worker.ReminderNotificationWorker
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltAndroidApp
class NotelyApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var vaultCryptoManager: VaultCryptoManager

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var lastBackgroundedAtMs: Long = 0L

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        SafeLogger.isDebugEnabled = BuildConfig.DEBUG

        // Pre-warm vault DEK off main thread immediately so notes/folders appear without delay
        appScope.launch(Dispatchers.IO) {
            runCatching { vaultCryptoManager.ensureInitialized() }
        }

        scheduleReminderChecks()
        observeLifecycleLockPolicy()
        registerScreenOffLockReceiver()
    }

    private fun scheduleReminderChecks() {
        val req = PeriodicWorkRequestBuilder<ReminderNotificationWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            ReminderNotificationWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            req,
        )
    }

    private fun observeLifecycleLockPolicy() {
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                lastBackgroundedAtMs = System.currentTimeMillis()
                if (ExternalPickerLockGuard.shouldSuppressImmediateLock()) return
                appScope.launch {
                    val cfg = vaultCryptoManager.appLockConfigFlow.first()
                    if (cfg.isEnabled && cfg.lockTimeout == LockTimeout.IMMEDIATE) {
                        vaultCryptoManager.lockNow()
                    }
                }
            }

            override fun onStart(owner: LifecycleOwner) {
                if (lastBackgroundedAtMs == 0L) return
                val elapsed = System.currentTimeMillis() - lastBackgroundedAtMs
                val returnedFromPicker = ExternalPickerLockGuard.consumePickerReturn()
                if (returnedFromPicker) return
                appScope.launch {
                    val cfg = vaultCryptoManager.appLockConfigFlow.first()
                    if (cfg.isEnabled && elapsed >= cfg.lockTimeout.durationMs) {
                        vaultCryptoManager.lockNow()
                    }
                }
            }
        })
    }

    private fun registerScreenOffLockReceiver() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                    appScope.launch {
                        val cfg = vaultCryptoManager.appLockConfigFlow.first()
                        if (cfg.isEnabled && cfg.lockOnScreenOff) {
                            vaultCryptoManager.lockNow()
                        }
                    }
                }
            }
        }
        registerReceiver(receiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
    }
}
