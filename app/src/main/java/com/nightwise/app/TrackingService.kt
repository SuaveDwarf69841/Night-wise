package com.nightwise.app

import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import java.util.Date
import kotlin.math.abs

/**
 * Records phone movement once a minute through the night (actigraphy) and,
 * inside the wake window, rings the alarm as soon as movement shows light sleep.
 */
class TrackingService : Service(), SensorEventListener {
    private var sm: SensorManager? = null
    private var wl: PowerManager.WakeLock? = null
    private var lx = 0f
    private var ly = 0f
    private var lz = 0f
    private var have = false
    private var acc = 0.0
    private var minuteStart = 0L
    private val recent = ArrayList<Double>()
    private val night = ArrayList<Double>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val p = Store.prefs(this)
        val end = p.getLong("alarmEnd", 0L)
        val text = if (end > 0L) {
            "Alarm " + DateFormat.getTimeFormat(this).format(Date(end)) +
                (if (p.getInt("window", 0) > 0) " (smart window ${p.getInt("window", 0)} min)" else "")
        } else "No alarm set"
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(this, App.CH_TRACK)
            .setSmallIcon(R.drawable.ic_moon)
            .setContentTitle("Tracking your sleep")
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(open)
            .build()
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH else 0
        ServiceCompat.startForeground(this, 1, n, type)

        if (!Store.isActive(this) || Store.stopIfStale(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (sm == null) {
            val manager = getSystemService(SensorManager::class.java)
            sm = manager
            manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
                manager.registerListener(this, it, 200_000)
            }
            val lock = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "nightwise:tracking")
            lock.setReferenceCounted(false)
            lock.acquire(14L * 3600L * 1000L)
            wl = lock
            minuteStart = System.currentTimeMillis()
        }
        return START_STICKY
    }

    override fun onSensorChanged(event: SensorEvent) {
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        if (have) acc += (abs(x - lx) + abs(y - ly) + abs(z - lz)).toDouble()
        lx = x; ly = y; lz = z; have = true
        val now = System.currentTimeMillis()
        if (now - minuteStart >= 60_000L) flushMinute(now)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun flushMinute(now: Long) {
        val a = acc
        acc = 0.0
        minuteStart = now
        Store.appendSample(this, now, a)
        night.add(a)
        recent.add(a)
        while (recent.size > 3) recent.removeAt(0)
        checkSmartAlarm(now)
    }

    private fun checkSmartAlarm(now: Long) {
        val p = Store.prefs(this)
        val next = Alarms.next(this) ?: return
        val end = next.second
        val win = next.first.win
        if (win <= 0) return
        if (now < end - win * 60_000L || now >= end) return
        if (night.size < 30) return
        val sorted = night.sorted()
        val median = sorted[sorted.size / 2]
        val r = recent.average()
        if (r > median * 3.0 + 0.5) {
            p.edit().putBoolean("fired", true).putLong("smartAt", now).apply()
            Alarms.handled(this, next.first.id, end)
            Alarms.setSnoozes(this, next.first.id, 0)
            Alarm.fire(this, next.first.id)
        }
    }

    override fun onDestroy() {
        sm?.unregisterListener(this)
        sm = null
        wl?.let { if (it.isHeld) it.release() }
        wl = null
        super.onDestroy()
    }
}
