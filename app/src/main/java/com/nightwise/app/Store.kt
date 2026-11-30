package com.nightwise.app

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

/** Native-side state: the current tracking session and reminder settings. */
object Store {
    fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences("nightwise", Context.MODE_PRIVATE)

    private fun file(ctx: Context) = File(ctx.filesDir, "session.csv")

    fun startSession(ctx: Context, alarmEnd: Long, windowMin: Int) {
        file(ctx).delete()
        prefs(ctx).edit()
            .putBoolean("active", true)
            .putLong("start", System.currentTimeMillis())
            .putLong("alarmEnd", alarmEnd)
            .putInt("window", windowMin)
            .putBoolean("fired", false)
            .putLong("stoppedAt", 0L)
            .apply()
    }

    fun isActive(ctx: Context) = prefs(ctx).getBoolean("active", false)

    fun appendSample(ctx: Context, t: Long, activity: Double) {
        file(ctx).appendText(t.toString() + "," + String.format(Locale.US, "%.3f", activity) + "\n")
    }

    fun markStopped(ctx: Context) {
        val p = prefs(ctx)
        if (p.getBoolean("active", false) && p.getLong("stoppedAt", 0L) == 0L) {
            p.edit().putLong("stoppedAt", System.currentTimeMillis()).apply()
        }
    }

    fun state(ctx: Context): String {
        val p = prefs(ctx)
        val o = JSONObject()
        o.put("active", p.getBoolean("active", false))
        o.put("start", p.getLong("start", 0L))
        o.put("alarmEnd", p.getLong("alarmEnd", 0L))
        o.put("window", p.getInt("window", 0))
        o.put("stoppedAt", p.getLong("stoppedAt", 0L))
        return o.toString()
    }

    /** Ends the session and returns {start, end, alarmEnd, samples:[[ms, activity], ...]}. */
    fun endSession(ctx: Context): String {
        val p = prefs(ctx)
        if (!p.getBoolean("active", false)) return "{}"
        val stopped = p.getLong("stoppedAt", 0L)
        val o = JSONObject()
        o.put("start", p.getLong("start", 0L))
        o.put("end", if (stopped > 0L) stopped else System.currentTimeMillis())
        o.put("alarmEnd", p.getLong("alarmEnd", 0L))
        val arr = JSONArray()
        val f = file(ctx)
        if (f.exists()) {
            f.forEachLine { line ->
                val parts = line.split(',')
                if (parts.size == 2) {
                    val t = parts[0].toLongOrNull()
                    val a = parts[1].toDoubleOrNull()
                    if (t != null && a != null) arr.put(JSONArray().put(t).put(a))
                }
            }
            f.delete()
        }
        o.put("samples", arr)
        p.edit().putBoolean("active", false).putLong("stoppedAt", 0L).apply()
        return o.toString()
    }
}
