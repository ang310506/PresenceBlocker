package com.presence.blocker

import android.content.Context

/** Per-app daily limits, in minutes. Stored only on this device. */
object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("limits", Context.MODE_PRIVATE)

    fun all(c: Context): Map<String, Int> {
        val out = HashMap<String, Int>()
        for ((k, v) in sp(c).all) {
            if (v is Int) out[k] = v
        }
        return out
    }

    fun set(c: Context, pkg: String, minutes: Int) {
        val e = sp(c).edit()
        if (minutes <= 0) e.remove(pkg) else e.putInt(pkg, minutes)
        e.apply()
    }
}
