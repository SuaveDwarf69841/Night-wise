package com.nightwise.app

import android.graphics.Color
import android.os.Bundle
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity

/** Shown by Health Connect when you ask how Nightwise uses your sleep data. */
class PrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (24 * resources.displayMetrics.density).toInt()
        val t = TextView(this)
        t.setTextColor(Color.parseColor("#E8EEE9"))
        t.textSize = 16f
        t.setPadding(pad, pad * 2, pad, pad)
        t.text = "How Nightwise uses your sleep data\n\n" +
            "Nightwise reads sleep sessions from Health Connect so it can learn your body-clock type, " +
            "sleep need and sleep debt, and plan your bedtime.\n\n" +
            "If you turn on \"Save nights I track here to Health Connect\", nights recorded by Nightwise " +
            "are written back so other apps can use them.\n\n" +
            "Your data stays on this phone. Nightwise has no internet access and never sends your data anywhere."
        val s = ScrollView(this)
        s.setBackgroundColor(Color.parseColor("#0B1418"))
        s.addView(t)
        setContentView(s)
    }
}
