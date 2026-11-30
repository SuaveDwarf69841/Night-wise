package com.nightwise.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** Home-screen widget: tonight's target bedtime, wake time and sleep debt. */
class NightwiseWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        update(context)
    }

    companion object {
        fun update(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, NightwiseWidget::class.java))
            if (ids.isEmpty()) return
            val p = Store.prefs(ctx)
            val v = RemoteViews(ctx.packageName, R.layout.widget)
            v.setTextViewText(R.id.w_title, p.getString("wTitle", "Open Nightwise"))
            v.setTextViewText(R.id.w_sub, p.getString("wSub", "Your plan shows here"))
            val next = Alarms.next(ctx)
            val alarmText = if (next != null && next.second - System.currentTimeMillis() < 7L * 24 * 3_600_000L) {
                val day = android.text.format.DateFormat.format("EEE", next.second).toString()
                "Alarm $day " + android.text.format.DateFormat.getTimeFormat(ctx).format(java.util.Date(next.second)) +
                    (if (next.first.label.isNotBlank()) " · " + next.first.label else "")
            } else "No alarm set"
            v.setTextViewText(R.id.w_alarm, alarmText)
            val open = PendingIntent.getActivity(
                ctx, 30, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
            )
            v.setOnClickPendingIntent(R.id.widget_root, open)
            mgr.updateAppWidget(ids, v)
        }
    }
}
