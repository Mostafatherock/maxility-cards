package com.maxility.cards.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.maxility.cards.MaxilityApp
import com.maxility.cards.R
import com.maxility.cards.ui.MainActivity
import java.util.concurrent.TimeUnit

/**
 * Phone notifications. Local ones are scheduled on the phone (work offline, no server): follow-up reminders
 * on a card and the "cards not backed up" reminder. Push messages ("News and offers") come from the owner
 * through Firebase Cloud Messaging; they work only in builds with Firebase settings (google-services.json).
 */
object Notifications {
    const val CHANNEL_REMINDERS = "reminders"
    const val CHANNEL_NEWS = "news"
    const val EXTRA_CARD = "openCard"
    private const val NEWS_TOPIC = "news"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL_REMINDERS, context.getString(R.string.notif_channel_reminders), NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(CHANNEL_NEWS, context.getString(R.string.notif_channel_news), NotificationManager.IMPORTANCE_LOW))
    }

    /** Android 13+ asks the user; ask only when it's needed (e.g. when setting the first reminder). */
    fun needsPermission(context: Context) = Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    fun show(context: Context, id: Int, channel: String, title: String, text: String, cardId: Long? = null) {
        if (needsPermission(context)) return
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (cardId != null) putExtra(EXTRA_CARD, cardId)
        }
        val pi = PendingIntent.getActivity(context, id, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pi).setAutoCancel(true).build()
        runCatching { NotificationManagerCompat.from(context).notify(id, n) }
    }

    // ---------- follow-up reminders ----------

    /** Schedules (or moves) the reminder for a card; [at] = 0 cancels it. */
    fun scheduleReminder(context: Context, cardId: Long, at: Long) {
        val wm = WorkManager.getInstance(context)
        val name = "remind_$cardId"
        if (at <= 0) { wm.cancelUniqueWork(name); return }
        val req = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay((at - System.currentTimeMillis()).coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf("card" to cardId))
            .build()
        wm.enqueueUniqueWork(name, ExistingWorkPolicy.REPLACE, req)
    }

    // ---------- backup reminder ----------

    /** Checks once a day whether to remind about backing up (cloud sync off and many cards not backed up). */
    fun scheduleBackupCheck(context: Context) {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "backup_check", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<BackupReminderWorker>(1, TimeUnit.DAYS).build(),
        )
    }

    // ---------- push ----------

    val pushAvailable: Boolean get() = runCatching { FirebaseApp.getApps(MaxilityApp.instance).isNotEmpty() }.getOrDefault(false)

    /** News and offers on/off: the owner sends them to the "news" topic from the Firebase console. */
    fun setNews(on: Boolean) {
        if (!pushAvailable) return
        runCatching {
            val m = FirebaseMessaging.getInstance()
            if (on) m.subscribeToTopic(NEWS_TOPIC) else m.unsubscribeFromTopic(NEWS_TOPIC)
        }
    }

    /** This phone's notification ID, for "Send test message" in the Firebase console. */
    fun pushToken(onResult: (String?) -> Unit) {
        if (!pushAvailable) { onResult(null); return }
        runCatching { FirebaseMessaging.getInstance().token.addOnCompleteListener { onResult(it.result) } }.onFailure { onResult(null) }
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as MaxilityApp
        if (!app.settings.remindersOn) return Result.success()
        val id = inputData.getLong("card", 0L)
        val card = app.repository.get(id) ?: return Result.success()
        if (card.remindAt <= 0) return Result.success()
        val who = card.name.ifBlank { card.company }
        Notifications.show(
            applicationContext, (id % Int.MAX_VALUE).toInt(), Notifications.CHANNEL_REMINDERS,
            applicationContext.getString(R.string.notif_follow_up, who),
            listOf(card.company.takeIf { it != who }, card.memoText.lines().firstOrNull()).filterNotNull().filter { it.isNotBlank() }
                .joinToString(" · ").ifBlank { applicationContext.getString(R.string.notif_follow_up_text) },
            cardId = id,
        )
        app.repository.update(card.copy(remindAt = 0))
        return Result.success()
    }
}

class BackupReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as MaxilityApp
        if (!app.settings.remindersOn || app.cloudSync.enabled) return Result.success()
        val prefs = applicationContext.getSharedPreferences("backup_reminder", Context.MODE_PRIVATE)
        val lastBackup = app.settings.lastBackupAt
        val newer = app.repository.getAll().count { it.createdAt > lastBackup }
        val lastShown = prefs.getLong("shown", 0L)
        val twoWeeks = 14L * 24 * 3600 * 1000
        if (newer >= 10 && System.currentTimeMillis() - lastShown > twoWeeks) {
            Notifications.show(
                applicationContext, 7001, Notifications.CHANNEL_REMINDERS,
                applicationContext.getString(R.string.notif_backup_title),
                applicationContext.getString(R.string.notif_backup_text, newer),
            )
            prefs.edit().putLong("shown", System.currentTimeMillis()).apply()
        }
        return Result.success()
    }
}

/** Push messages from the Firebase console while the app is open (in the background Android shows them itself). */
class PushService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val n = message.notification ?: return
        if (!(applicationContext as MaxilityApp).settings.newsOn) return
        Notifications.show(applicationContext, (System.currentTimeMillis() % 100000).toInt(), Notifications.CHANNEL_NEWS, n.title.orEmpty(), n.body.orEmpty())
    }
}
