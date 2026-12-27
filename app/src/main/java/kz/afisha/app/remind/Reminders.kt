package kz.afisha.app.remind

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
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit
import kz.afisha.app.AfishaApp
import kz.afisha.app.MainActivity
import kz.afisha.app.R
import kz.afisha.app.data.Event
import kz.afisha.app.data.Mark
import kz.afisha.app.logic.reminderDelay
import kz.afisha.app.ui.Strings

/** Іс-шарадан бір күн бұрын еске салу. WorkManager телефон өшіп қосылса да тапсырманы жоғалтпайды. */
object Reminders {
    const val EXTRA_EVENT = "eventId"
    private const val CHANNEL = "reminders"

    fun schedule(context: Context, event: Event, mark: Mark) {
        if (mark.remindedFor == event.startAt) return
        val delay = reminderDelay(event.startAt, System.currentTimeMillis())
        if (delay == null) cancel(context, event.id) else enqueue(context, event.id, delay, test = false)
    }

    /** Баптаудағы тексеру батырмасы: хабарлама 10 секундтан кейін келеді. */
    fun test(context: Context, eventId: String) = enqueue(context, eventId, 10_000, test = true)

    fun cancel(context: Context, eventId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(name(eventId))
    }

    private fun name(eventId: String) = "reminder-$eventId"

    private fun enqueue(context: Context, eventId: String, delay: Long, test: Boolean) {
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf("eventId" to eventId, "test" to test))
            .build()
        val unique = if (test) "reminder-test" else name(eventId)
        WorkManager.getInstance(context).enqueueUniqueWork(unique, ExistingWorkPolicy.REPLACE, request)
    }

    fun canNotify(context: Context): Boolean =
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun show(context: Context, event: Event, s: Strings): Boolean {
        if (!canNotify(context)) return false
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, s.reminders, NotificationManager.IMPORTANCE_HIGH)
        )
        val open = Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_EVENT, event.id)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pending = PendingIntent.getActivity(
            context, event.id.hashCode(), open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val body = "${s.whenText(event)}. ${s.venue(event)}, ${s.city(event)}"
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_alem)
            .setContentTitle(s.title(event))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        manager.notify(event.id.hashCode(), notification)
        return true
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val eventId = inputData.getString("eventId") ?: return Result.failure()
        val test = inputData.getBoolean("test", false)
        val repository = (applicationContext as AfishaApp).repository
        val event = repository.dao.event(eventId) ?: return Result.success()
        if (!test && event.startAt <= System.currentTimeMillis()) return Result.success()
        val shown = Reminders.show(applicationContext, event, Strings(repository.prefs.russian.value))
        if (shown && !test) {
            repository.dao.mark(eventId)?.let {
                repository.dao.saveMark(it.copy(remindedFor = event.startAt))
            }
        }
        return Result.success()
    }
}
