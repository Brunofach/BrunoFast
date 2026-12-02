package com.brunofach.brunofast.notify

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.brunofach.brunofast.MainActivity
import com.brunofach.brunofast.R
import com.brunofach.brunofast.data.Repository
import java.time.LocalDate
import java.time.LocalTime

object Notifier {
    const val CHANNEL_FAST = "fast"
    const val CHANNEL_WATER = "water"

    const val ACTION_FAST_END = "com.brunofach.brunofast.FAST_END"
    const val ACTION_WINDOW_END = "com.brunofach.brunofast.WINDOW_END"
    const val ACTION_WATER = "com.brunofach.brunofast.WATER"

    private const val RC_FAST_END = 1
    private const val RC_WINDOW_END = 2
    private const val RC_WATER = 3

    private const val WATER_INTERVAL_MS = 2 * 60 * 60 * 1000L

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_FAST, "Digiuno", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Inizio e fine del digiuno"
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_WATER, "Acqua", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Promemoria per bere"
            }
        )
    }

    // ---------- programmazione ----------

    /** Chiamato quando inizia un digiuno: avviso alla fine prevista. */
    fun onFastStarted(context: Context, startMillis: Long, fastHours: Int) {
        cancel(context, ACTION_WINDOW_END, RC_WINDOW_END)
        if (!enabled(context)) return
        schedule(context, startMillis + fastHours * 3_600_000L, ACTION_FAST_END, RC_FAST_END)
    }

    /** Chiamato quando finisce un digiuno: avviso a fine finestra alimentare. */
    fun onFastEnded(context: Context, endMillis: Long, eatHours: Int) {
        cancel(context, ACTION_FAST_END, RC_FAST_END)
        if (!enabled(context)) return
        schedule(context, endMillis + eatHours * 3_600_000L, ACTION_WINDOW_END, RC_WINDOW_END)
    }

    fun cancelFastAlarms(context: Context) {
        cancel(context, ACTION_FAST_END, RC_FAST_END)
        cancel(context, ACTION_WINDOW_END, RC_WINDOW_END)
    }

    fun scheduleWaterReminders(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = pending(context, ACTION_WATER, RC_WATER)
        am.cancel(pi)
        val profile = Repository.get(context).current.profile ?: return
        if (!profile.waterRemindersEnabled) return
        am.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            System.currentTimeMillis() + WATER_INTERVAL_MS,
            WATER_INTERVAL_MS,
            pi,
        )
    }

    /** Riprogramma tutto (dopo un riavvio o un cambio impostazioni). */
    fun rescheduleAll(context: Context) {
        val s = Repository.get(context).current
        cancelFastAlarms(context)
        if (enabled(context)) {
            val start = s.activeFastStart
            val end = s.lastFastEnd
            val now = System.currentTimeMillis()
            if (start != null) {
                val at = start + s.activeFastTargetHours * 3_600_000L
                if (at > now) schedule(context, at, ACTION_FAST_END, RC_FAST_END)
            } else if (end != null) {
                val at = end + s.activePlan().eatHours * 3_600_000L
                if (at > now) schedule(context, at, ACTION_WINDOW_END, RC_WINDOW_END)
            }
        }
        scheduleWaterReminders(context)
    }

    private fun enabled(context: Context): Boolean =
        Repository.get(context).current.profile?.notificationsEnabled == true

    private fun pending(context: Context, action: String, rc: Int): PendingIntent {
        val i = Intent(context, AlarmReceiver::class.java).setAction(action)
        return PendingIntent.getBroadcast(
            context, rc, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun schedule(context: Context, atMillis: Long, action: String, rc: Int) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = pending(context, action, rc)
        try {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
        }
    }

    private fun cancel(context: Context, action: String, rc: Int) {
        context.getSystemService(AlarmManager::class.java)?.cancel(pending(context, action, rc))
    }

    // ---------- visualizzazione ----------

    fun show(context: Context, channel: String, id: Int, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return

        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, n)
        } catch (e: SecurityException) {
            // permesso revocato nel frattempo
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val repo = Repository.get(context)
        val s = repo.current
        when (intent.action) {
            Notifier.ACTION_FAST_END -> {
                if (s.activeFastStart != null) {
                    Notifier.show(
                        context, Notifier.CHANNEL_FAST, 10,
                        "Digiuno completato",
                        "Hai raggiunto le ${s.activeFastTargetHours} ore. Apri BrunoFast per terminare il digiuno.",
                    )
                }
            }
            Notifier.ACTION_WINDOW_END -> {
                if (s.activeFastStart == null) {
                    Notifier.show(
                        context, Notifier.CHANNEL_FAST, 11,
                        "Finestra alimentare chiusa",
                        "È ora di iniziare il digiuno ${s.activePlan().label}. Avvialo da BrunoFast.",
                    )
                }
            }
            Notifier.ACTION_WATER -> {
                val p = s.profile ?: return
                val hour = LocalTime.now().hour
                if (hour < 9 || hour >= 21) return
                val drunk = s.waterByDay[LocalDate.now().toEpochDay()] ?: 0
                if (drunk < p.waterGoalMl) {
                    Notifier.show(
                        context, Notifier.CHANNEL_WATER, 12,
                        "Ricordati di bere",
                        "Oggi hai bevuto $drunk ml su ${p.waterGoalMl} ml.",
                    )
                }
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Notifier.createChannels(context)
            Notifier.rescheduleAll(context)
        }
    }
}
