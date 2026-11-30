package com.nightwise.app

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import java.util.Date
import androidx.core.app.NotificationCompat
import java.util.Calendar

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra("id")
        val snooze = intent.getBooleanExtra("snooze", false)
        val t = intent.getLongExtra("t", 0L)
        if (!snooze && id != null) {
            // Already rung early by the smart window: skip this one and line up the next alarm.
            if (Alarms.wasHandled(context, id, t)) {
                Alarms.reschedule(context)
                return
            }
            Alarms.handled(context, id, t)
        }
        Alarm.fire(context, id)
    }
}

class BedtimeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val p = Store.prefs(context)
        if (p.getBoolean("remOn", false)) {
            val bed = Calendar.getInstance()
            bed.set(Calendar.HOUR_OF_DAY, p.getInt("remH", 22))
            bed.set(Calendar.MINUTE, p.getInt("remM", 30))
            val time = DateFormat.getTimeFormat(context).format(bed.time)
            val lead = p.getInt("remLead", 30)
            val open = PendingIntent.getActivity(
                context, 20, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
            )
            val n = NotificationCompat.Builder(context, App.CH_BED)
                .setSmallIcon(R.drawable.ic_moon)
                .setContentTitle("Wind down: bedtime at $time")
                .setContentText("Dim the lights and put screens away. Bed in $lead min.")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            try {
                context.getSystemService(NotificationManager::class.java).notify(3, n)
            } catch (_: SecurityException) { }
        }
        Bedtime.schedule(context)
    }
}

class LightReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Store.prefs(context).getBoolean("lightOn", false)) {
            val open = PendingIntent.getActivity(
                context, 40, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
            )
            val n = NotificationCompat.Builder(context, App.CH_BED)
                .setSmallIcon(R.drawable.ic_moon)
                .setContentTitle("Time for some daylight")
                .setContentText("10 to 30 minutes outside, or by a bright window, sets your body clock for the day.")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            try {
                context.getSystemService(NotificationManager::class.java).notify(4, n)
            } catch (_: SecurityException) { }
        }
        LightNudge.schedule(context)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        Bedtime.schedule(context)
        LightNudge.schedule(context)
        Alarms.reschedule(context)
    }
}

/** "Upcoming alarm" notice an hour ahead, with a button to dismiss that ring early. */
class UpcomingReceiver : BroadcastReceiver() {
    companion object { const val NOTIF_ID = 5 }

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra("id") ?: return
        val t = intent.getLongExtra("t", 0L)
        val nm = context.getSystemService(NotificationManager::class.java)
        if (intent.getBooleanExtra("dismiss", false)) {
            Alarms.handled(context, id, t)
            nm.cancel(NOTIF_ID)
            return
        }
        if (Alarms.wasHandled(context, id, t)) return
        val a = Alarms.find(context, id)
        val dismiss = PendingIntent.getBroadcast(
            context, 53,
            Intent(context, UpcomingReceiver::class.java).putExtra("id", id).putExtra("t", t).putExtra("dismiss", true),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val open = PendingIntent.getActivity(context, 54, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(context, App.CH_BED)
            .setSmallIcon(R.drawable.ic_moon)
            .setContentTitle("Upcoming alarm " + DateFormat.getTimeFormat(context).format(Date(t)))
            .setContentText(a?.label?.takeIf { it.isNotBlank() } ?: "Alarm")
            .setContentIntent(open)
            .addAction(0, "Dismiss now", dismiss)
            .setAutoCancel(true)
            .build()
        try { nm.notify(NOTIF_ID, n) } catch (_: SecurityException) { }
    }
}

/** Wake-up check: 5 minutes after you turn off an alarm, asks if you're up; rings again 2 minutes later if not. */
class CheckReceiver : BroadcastReceiver() {
    companion object {
        const val NOTIF_ID = 6
        private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

        fun start(ctx: Context, id: String?) {
            val am = ctx.getSystemService(android.app.AlarmManager::class.java)
            val i = Intent(ctx, CheckReceiver::class.java).putExtra("ask", true)
            if (id != null) i.putExtra("id", id)
            am.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 5 * 60_000L,
                PendingIntent.getBroadcast(ctx, 60, i, FLAGS))
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val nm = context.getSystemService(NotificationManager::class.java)
        val id = intent.getStringExtra("id")
        if (intent.getBooleanExtra("ack", false)) {
            Alarm.cancel(context) // cancels the pending re-ring
            nm.cancel(NOTIF_ID)
            return
        }
        if (intent.getBooleanExtra("ask", false)) {
            Alarm.schedule(context, System.currentTimeMillis() + 2 * 60_000L, id)
            val ackI = Intent(context, CheckReceiver::class.java).putExtra("ack", true)
            val ack = PendingIntent.getBroadcast(context, 61, ackI, FLAGS)
            val n = NotificationCompat.Builder(context, App.CH_ALARM)
                .setSmallIcon(R.drawable.ic_moon)
                .setContentTitle("Still awake?")
                .setContentText("Tap within 2 minutes or the alarm rings again.")
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setContentIntent(ack)
                .addAction(0, "I'm up", ack)
                .setAutoCancel(true)
                .build()
            try { nm.notify(NOTIF_ID, n) } catch (_: SecurityException) { }
        }
    }
}
