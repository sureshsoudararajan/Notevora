package com.notevora.notely.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.notevora.notely.core.security.vault.VaultCryptoManager
import com.notevora.notely.domain.model.RepeatInterval
import com.notevora.notely.domain.repository.ProductivityRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

@HiltWorker
class ReminderNotificationWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val productivityRepository: ProductivityRepository,
    private val vaultCryptoManager: VaultCryptoManager,
) : CoroutineWorker(appContext, params) {

    companion object {
        const val CHANNEL_ID = "notely_reminders"
        const val WORK_NAME = "notely_reminder_check"
    }

    override suspend fun doWork(): Result {
        if (vaultCryptoManager.isLocked.value) return Result.success()
        val lockConfig = vaultCryptoManager.appLockConfigFlow.first()
        val reminders = productivityRepository.observeReminders(includeCompleted = false).first()
        val now = System.currentTimeMillis()
        val due = reminders.filter { it.triggerAtMs <= now }
        if (due.isEmpty()) return Result.success()

        val nm = applicationContext.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Note Reminders", NotificationManager.IMPORTANCE_DEFAULT),
            )
        }

        due.forEachIndexed { idx, rem ->
            val contentText = if (lockConfig.hideSensitiveNotifications) {
                "Open Notevora to view your encrypted reminder."
            } else {
                rem.title
            }
            val notif = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Notevora Reminder")
                .setContentText(contentText)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setAutoCancel(true)
                .build()
            nm.notify(5200 + idx, notif)

            if (rem.repeatInterval == RepeatInterval.NONE) {
                productivityRepository.markReminderCompleted(rem.id, true)
            } else {
                val delta = when (rem.repeatInterval) {
                    RepeatInterval.DAILY -> 86_400_000L
                    RepeatInterval.WEEKLY -> 7 * 86_400_000L
                    RepeatInterval.MONTHLY -> 30 * 86_400_000L
                    RepeatInterval.NONE -> 0L
                }
                productivityRepository.saveReminder(rem.copy(triggerAtMs = rem.triggerAtMs + delta))
            }
        }
        return Result.success()
    }
}
