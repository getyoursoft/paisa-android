package com.paisa.finance.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.paisa.finance.core.common.CurrencyFormatter
import com.paisa.finance.core.common.DateUtils
import com.paisa.finance.core.preferences.UserPreferencesStore
import com.paisa.finance.data.local.dao.ReminderDao
import com.paisa.finance.data.local.dao.TransactionDao
import com.paisa.finance.data.repository.AuthRepository
import com.paisa.finance.data.repository.CloudSyncAndFamilyRepository
import com.paisa.finance.data.repository.LedgerRepository
import com.paisa.finance.data.repository.PlanningRepository
import com.paisa.finance.domain.model.TransactionType
import com.paisa.finance.widget.PaisaWidgetUpdater
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

@HiltWorker
class RecurringTransactionWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val planningRepository: PlanningRepository,
    private val ledgerRepository: LedgerRepository,
    private val preferencesStore: UserPreferencesStore
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return runCatching {
            val prefs = preferencesStore.current()
            val posted = planningRepository.processDueRecurringSchedules()
            if (posted.isNotEmpty() && prefs.notifyRecurring && !NotificationHelper.isInQuietHours(prefs.quietHoursStartHour, prefs.quietHoursEndHour)) {
                posted.take(3).forEach { schedule ->
                    NotificationHelper.notify(
                        context = applicationContext,
                        notificationId = schedule.id.hashCode(),
                        channelId = NotificationHelper.CHANNEL_RECURRING,
                        title = "Recurring entry added",
                        body = "${schedule.title}: ${CurrencyFormatter.format(schedule.amountPaise, prefs.currencyCode)}",
                        deepLinkRoute = "recurring"
                    )
                }
            }
            // Check newly crossed budget thresholds deduplicated via budget_alert_logs
            val uid = posted.firstOrNull()?.ownerUid ?: prefs.offlineLocalUid
            if (uid != null && prefs.notifyBudgets && !NotificationHelper.isInQuietHours(prefs.quietHoursStartHour, prefs.quietHoursEndHour)) {
                val alerts = ledgerRepository.checkAndConsumeNewBudgetAlerts(uid)
                alerts.forEach { (status, threshold) ->
                    val label = if (threshold >= 100) "Budget exceeded" else "Budget warning ($threshold%)"
                    NotificationHelper.notify(
                        context = applicationContext,
                        notificationId = "${status.budgetId}_$threshold".hashCode(),
                        channelId = NotificationHelper.CHANNEL_BUDGETS,
                        title = "$label: ${status.name}",
                        body = "Spent ${CurrencyFormatter.format(status.spentPaise, prefs.currencyCode)} of ${CurrencyFormatter.format(status.limitPaise, prefs.currencyCode)}.",
                        deepLinkRoute = "budgets"
                    )
                }
            }
            PaisaWidgetUpdater.refreshAll(applicationContext)
            Result.success()
        }.getOrElse { Result.retry() }
    }
}

@HiltWorker
class BillReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val reminderDao: ReminderDao,
    private val preferencesStore: UserPreferencesStore
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return runCatching {
            val prefs = preferencesStore.current()
            if (!prefs.notifyBills || NotificationHelper.isInQuietHours(prefs.quietHoursStartHour, prefs.quietHoursEndHour)) {
                return Result.success()
            }
            val now = System.currentTimeMillis()
            val pending = reminderDao.getPendingToNotify()
            pending.forEach { rem ->
                val triggerAt = rem.dueDateMillis - rem.remindBeforeHours * 3_600_000L
                if (now >= triggerAt && now <= rem.dueDateMillis + 86_400_000L) {
                    val amtSuffix = rem.amountPaise?.let { " • ${CurrencyFormatter.format(it, prefs.currencyCode)}" }.orEmpty()
                    NotificationHelper.notify(
                        context = applicationContext,
                        notificationId = rem.id.hashCode(),
                        channelId = NotificationHelper.CHANNEL_BILLS,
                        title = "Upcoming bill: ${rem.title}",
                        body = "Due ${DateUtils.formatRelativeDate(rem.dueDateMillis)}$amtSuffix",
                        deepLinkRoute = "reminders"
                    )
                    reminderDao.markNotified(rem.id)
                }
            }
            Result.success()
        }.getOrElse { Result.retry() }
    }
}

@HiltWorker
class SummaryNotificationWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val transactionDao: TransactionDao,
    private val authRepository: AuthRepository,
    private val preferencesStore: UserPreferencesStore
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return runCatching {
            val prefs = preferencesStore.current()
            if (NotificationHelper.isInQuietHours(prefs.quietHoursStartHour, prefs.quietHoursEndHour)) {
                return Result.success()
            }
            val uid = authRepository.currentUid ?: prefs.offlineLocalUid ?: return Result.success()
            if (prefs.notifyDailySummary) {
                val (start, end) = DateUtils.todayBounds()
                val spent = transactionDao.getInRange(uid, start, end)
                    .filter { it.type == TransactionType.EXPENSE }
                    .sumOf { it.amountPaise }
                NotificationHelper.notify(
                    context = applicationContext,
                    notificationId = 9001,
                    channelId = NotificationHelper.CHANNEL_SUMMARIES,
                    title = "Daily PAISA Summary",
                    body = "Today's recorded expenses: ${CurrencyFormatter.format(spent, prefs.currencyCode)}.",
                    deepLinkRoute = "reports"
                )
            }
            if (prefs.notifyBackupReminder) {
                val daysSinceSync = if (prefs.lastCloudSyncAt == 0L) 99L else (System.currentTimeMillis() - prefs.lastCloudSyncAt) / 86_400_000L
                if (!prefs.cloudSyncConsent && daysSinceSync >= 7L) {
                    NotificationHelper.notify(
                        context = applicationContext,
                        notificationId = 9002,
                        channelId = NotificationHelper.CHANNEL_GOALS,
                        title = "Keep your finances backed up",
                        body = "Create an encrypted local JSON backup in Settings → Backup & Sync.",
                        deepLinkRoute = "backup"
                    )
                }
            }
            Result.success()
        }.getOrElse { Result.success() }
    }
}

@HiltWorker
class CloudSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val authRepository: AuthRepository,
    private val syncRepository: CloudSyncAndFamilyRepository,
    private val preferencesStore: UserPreferencesStore
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val prefs = preferencesStore.current()
        if (!prefs.cloudSyncConsent) return Result.success()
        val uid = authRepository.currentUid ?: return Result.success()
        syncRepository.syncUserData(uid)
        return Result.success()
    }
}

object WorkScheduler {
    fun scheduleAll(context: Context) {
        val wm = WorkManager.getInstance(context)
        wm.enqueueUniquePeriodicWork(
            "paisa_recurring_work",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<RecurringTransactionWorker>(6, TimeUnit.HOURS).build()
        )
        wm.enqueueUniquePeriodicWork(
            "paisa_reminders_work",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<BillReminderWorker>(2, TimeUnit.HOURS).build()
        )
        wm.enqueueUniquePeriodicWork(
            "paisa_summary_work",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<SummaryNotificationWorker>(1, TimeUnit.DAYS).build()
        )
        wm.enqueueUniquePeriodicWork(
            "paisa_cloud_sync_work",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<CloudSyncWorker>(6, TimeUnit.HOURS)
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                )
                .build()
        )
    }
}

class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            NotificationHelper.createChannels(context)
            WorkScheduler.scheduleAll(context)
        }
    }
}
