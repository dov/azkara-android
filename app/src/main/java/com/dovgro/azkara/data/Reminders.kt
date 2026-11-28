package com.dovgro.azkara.data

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
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.dovgro.azkara.MainActivity
import com.dovgro.azkara.R
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/** Daily 08:00 check: notifies on the day of a yahrzeit and on the day before (it begins that evening). */
class YahrzeitWorker(private val ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val today = java.time.LocalDate.now()
        val cards = Storage(ctx).load()
        for (c in cards) {
            val days = c.daysToYahrzeit(today) ?: continue
            val title = when (days) {
                0L -> "היום יום השנה"
                1L -> "מחר יום השנה (מתחיל הערב)"
                else -> continue
            }
            notify(c.id.hashCode(), title, c.name)
        }
        return Result.success()
    }

    private fun notify(id: Int, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        Reminders.ensureChannel(ctx)
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(ctx, Reminders.CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title).setContentText(text)
            .setContentIntent(open).setAutoCancel(true).build()
        NotificationManagerCompat.from(ctx).notify(id, n)
    }
}

object Reminders {
    const val CHANNEL = "yahrzeit"
    private const val WORK = "yahrzeit-daily"

    fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "ימי השנה", NotificationManager.IMPORTANCE_DEFAULT))
    }

    fun schedule(ctx: Context) {
        val now = LocalDateTime.now()
        var first = now.toLocalDate().atTime(LocalTime.of(8, 0))
        if (!first.isAfter(now)) first = first.plusDays(1)
        val req = PeriodicWorkRequestBuilder<YahrzeitWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(Duration.between(now, first)).build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, req)
    }
}
