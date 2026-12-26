package com.example.shoppinglist.data

import android.Manifest
import android.app.*
import android.app.job.*
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.edit
import com.example.shoppinglist.BuildConfig
import com.example.shoppinglist.MainActivity
import com.example.shoppinglist.R
import kotlinx.coroutines.*
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

internal fun activeEditions(rows: List<CatalogProduct>, now: Long): Map<CatalogStore, Long> =
    rows.filter { now in it.validFrom..it.validUntil }.groupBy { it.storeName }.mapValues { (store, offers) ->
        val startDay = if (store == CatalogStore.LIDL) DayOfWeek.MONDAY else DayOfWeek.WEDNESDAY
        val lastDay = offers.maxOf { it.validUntil }
        Instant.ofEpochMilli(lastDay).atZone(ZoneId.of("Europe/Bucharest")).toLocalDate()
            .with(TemporalAdjusters.previousOrSame(startDay)).toEpochDay()
    }

object WeeklyAlerts {
    private const val CHANNEL = "weekly_offers"
    private const val JOB = 3150
    const val OPEN = "com.example.shoppinglist.OFFERS"

    private fun prefs(context: Context) = context.getSharedPreferences(CHANNEL, Context.MODE_PRIVATE)

    fun allowed(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        return context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED &&
            manager.areNotificationsEnabled() && manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun enabled(context: Context) = prefs(context).getBoolean("enabled", false)

    fun set(context: Context, enabled: Boolean): Boolean {
        val scheduler = context.getSystemService(JobScheduler::class.java)
        if (enabled) {
            if (!allowed(context)) return false
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, "Reviste săptămânale", NotificationManager.IMPORTANCE_DEFAULT)
            )
            val job = JobInfo.Builder(JOB, ComponentName(context, OfferJob::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(6 * 60 * 60 * 1000L).setPersisted(true).build()
            if (scheduler.schedule(job) != JobScheduler.RESULT_SUCCESS) return false
        } else {
            scheduler.cancel(JOB)
        }
        prefs(context).edit { putBoolean("enabled", enabled) }
        return true
    }

    suspend fun check(context: Context) {
        if (!enabled(context) || !allowed(context)) return
        val rows = AppDatabase.getInstance(context).catalogDao().snapshot()
        val now = System.currentTimeMillis()
        val settings = prefs(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        for ((store, week) in activeEditions(rows, now)) {
            if (week <= settings.getLong(store.name, Long.MIN_VALUE)) continue
            val count = rows.count { it.storeName == store && now in it.validFrom..it.validUntil }
            val intent = Intent(context, MainActivity::class.java).setAction(OPEN)
                .putExtra("store", store.name).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val open = PendingIntent.getActivity(context, store.ordinal, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val notification = Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_tag)
                .setContentTitle("Revista ${store.displayName}")
                .setContentText(if (count == 1) "O ofertă activă. Vezi revista." else "$count oferte active. Vezi revista.")
                .setContentIntent(open).setAutoCancel(true).build()
            if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                manager.notify(JOB + store.ordinal, notification)
                settings.edit { putLong(store.name, week) }
            }
        }
    }
}

class OfferJob : JobService() {
    private var running: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        running = CoroutineScope(Dispatchers.Main).launch {
            try {
                val context = applicationContext
                val store = CatalogJsonStore(context)
                CatalogSync(store, BuildConfig.CATALOG_URL).refresh()
                CatalogImporter(context, AppDatabase.getInstance(context), store).importIfNeeded()
                WeeklyAlerts.check(context)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("OfferJob", "Verificarea revistei a eșuat", e)
            } finally {
                if (isActive) jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running?.cancel()
        return true
    }
}
