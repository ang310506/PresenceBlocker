package com.presence.blocker

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import android.provider.Settings
import java.util.Calendar

object Usage {
    fun hasAccess(c: Context): Boolean {
        val ops = c.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun accessibilityOn(c: Context): Boolean {
        val s = Settings.Secure.getString(
            c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return s.contains(c.packageName + "/")
    }

    /**
     * Foreground time per package since local midnight, in ms.
     * Built from raw usage events so the app you are using right now is counted live.
     */
    fun today(c: Context): Map<String, Long> {
        val usm = c.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val now = System.currentTimeMillis()

        val events = usm.queryEvents(cal.timeInMillis, now)
        val ev = UsageEvents.Event()
        val started = HashMap<String, Long>()
        val total = HashMap<String, Long>()

        while (events.hasNextEvent()) {
            events.getNextEvent(ev)
            val p = ev.packageName ?: continue
            when (ev.eventType) {
                1 -> if (!started.containsKey(p)) started[p] = ev.timeStamp   // resumed / to foreground
                2 -> {                                                       // paused / to background
                    val s = started.remove(p)
                    if (s != null) total[p] = (total[p] ?: 0L) + (ev.timeStamp - s)
                }
                16, 26 -> {                                                  // screen off / shutdown
                    for ((q, s) in started) total[q] = (total[q] ?: 0L) + (ev.timeStamp - s)
                    started.clear()
                }
            }
        }
        for ((q, s) in started) total[q] = (total[q] ?: 0L) + (now - s)
        return total
    }
}
