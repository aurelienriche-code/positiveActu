package fr.positiveactu.app.notification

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
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import fr.positiveactu.app.MainActivity
import fr.positiveactu.app.PositiveActuApplication
import fr.positiveactu.app.R
import fr.positiveactu.app.data.model.NewsArticle
import fr.positiveactu.app.domain.FlashSchedule
import fr.positiveactu.app.domain.usecase.GetPrioritizedNewsUseCase
import java.util.concurrent.TimeUnit

/**
 * Notification « Flash 5 » quotidienne : les 5 actualités en tête du fil, chaque jour
 * vers l'heure choisie (8 h par défaut). Désactivée par défaut, réglée depuis la fenêtre Flash 5.
 */
class FlashNotifications(context: Context) {

    private val context = context.applicationContext
    private val prefs = this.context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    private companion object {
        const val PREFERENCES_NAME = "positiveactu_notifications"
        const val KEY_ENABLED = "flashEnabled"
        const val KEY_MINUTE_OF_DAY = "flashMinuteOfDay"
        const val WORK_NAME = "flash5-daily"
        const val CHANNEL_ID = "flash5"
        const val NOTIFICATION_ID = 5
    }

    fun isEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, false)

    /** Heure d'envoi, en minutes depuis minuit. */
    fun minuteOfDay(): Int = prefs.getInt(KEY_MINUTE_OF_DAY, FlashSchedule.DEFAULT_MINUTE_OF_DAY)

    fun setMinuteOfDay(minuteOfDay: Int) {
        prefs.edit().putInt(KEY_MINUTE_OF_DAY, minuteOfDay).apply()
        if (isEnabled()) scheduleNext()
    }

    /** Vrai si l'appli peut afficher des notifications (permission Android 13+ incluse). */
    fun canPostNotifications(): Boolean {
        val permissionOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return permissionOk && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun enable() {
        prefs.edit().putBoolean(KEY_ENABLED, true).apply()
        scheduleNext()
    }

    /**
     * Fixe la date exacte du prochain envoi. Rappelée après chaque envoi : une simple période
     * de 24 h se décalerait au changement d'heure ou après un envoi retardé faute de réseau.
     */
    internal fun scheduleNext() {
        val request = PeriodicWorkRequestBuilder<FlashWorker>(24, TimeUnit.HOURS)
            .setNextScheduleTimeOverride(FlashSchedule.nextTriggerAt(System.currentTimeMillis(), minuteOfDay()))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        // UPDATE : remplace la date prévue sans interrompre un envoi en cours.
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun disable() {
        prefs.edit().putBoolean(KEY_ENABLED, false).apply()
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    internal fun show(articles: List<NewsArticle>) {
        if (articles.isEmpty() || !canPostNotifications()) return
        createChannel()

        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = context.getString(R.string.flash_notification_title)
        val inbox = NotificationCompat.InboxStyle().setBigContentTitle(title)
        articles.forEachIndexed { index, article ->
            inbox.addLine(context.getString(R.string.flash_item, index + 1, article.title))
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentTitle(title)
            .setContentText(articles.first().title)
            .setStyle(inbox)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        @Suppress("MissingPermission") // Vérifiée par canPostNotifications().
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.flash_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = context.getString(R.string.flash_channel_description) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
}

/**
 * Rafraîchit le fil (le cache est mis à jour : l'appli s'ouvre instantanément depuis
 * la notification) et publie le Flash 5 trié comme dans l'appli.
 */
class FlashWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as PositiveActuApplication).container
        val notifications = container.flashNotifications
        if (!notifications.isEnabled()) return Result.success()

        val repository = container.newsRepository
        repository.refreshArticles().join()
        val articles = repository.articles.value
        if (repository.refreshState.value.lastRefreshFailed || articles.isEmpty()) return Result.retry()

        val location = container.locationRepository.userLocation.value
        val top5 = GetPrioritizedNewsUseCase()(articles, location).take(5)
        notifications.show(top5)
        // Relu ici : le Flash a pu être désactivé pendant le téléchargement.
        if (notifications.isEnabled()) notifications.scheduleNext()
        return Result.success()
    }
}
