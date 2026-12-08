package com.presence.blocker

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Watches which app is in front. When that app has used up its daily limit,
 * a full-screen cover is drawn over it until you go home or switch apps.
 */
class BlockerService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var current: String? = null
    private var overlay: View? = null

    private val poll = object : Runnable {
        override fun run() {
            evaluate()
            handler.postDelayed(this, 3000)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        handler.removeCallbacks(poll)
        handler.post(poll)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName && overlay != null) return   // ignore our own cover
        if (isIgnored(pkg)) return
        current = pkg
        evaluate()
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        handler.removeCallbacks(poll)
        hide()
        super.onDestroy()
    }

    private fun isIgnored(pkg: String): Boolean {
        if (pkg == "com.android.systemui" || pkg == "android") return true
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        return imm.enabledInputMethodList.any { it.packageName == pkg }
    }

    private fun evaluate() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!pm.isInteractive) return
        val pkg = current
        if (pkg == null) { hide(); return }
        val limit = Prefs.all(this)[pkg]
        if (limit == null || !Usage.hasAccess(this)) { hide(); return }
        val used = Usage.today(this)[pkg] ?: 0L
        if (used >= limit * 60000L) show(pkg, used, limit) else hide()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun show(pkg: String, usedMs: Long, limit: Int) {
        if (overlay != null) return
        val label = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) {
            pkg
        }

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.gravity = Gravity.CENTER
        root.setBackgroundColor(Color.parseColor("#0F1A17"))
        root.setPadding(dp(32), dp(32), dp(32), dp(32))

        val emoji = TextView(this)
        emoji.text = "🌱"
        emoji.textSize = 64f
        emoji.gravity = Gravity.CENTER

        val title = TextView(this)
        title.text = "Time's up for $label"
        title.textSize = 24f
        title.setTextColor(Color.parseColor("#E8F1EA"))
        title.gravity = Gravity.CENTER
        title.setPadding(0, dp(16), 0, dp(8))

        val sub = TextView(this)
        sub.text = "You've used ${usedMs / 60000} of your $limit minutes today.\nTake a breath and do something that matters."
        sub.textSize = 16f
        sub.setTextColor(Color.parseColor("#8FA89A"))
        sub.gravity = Gravity.CENTER
        sub.setPadding(0, 0, 0, dp(32))

        val btn = Button(this)
        btn.text = "Go home"
        btn.setOnClickListener {
            current = null
            hide()
            performGlobalAction(GLOBAL_ACTION_HOME)
        }

        root.addView(emoji)
        root.addView(title)
        root.addView(sub)
        root.addView(btn)

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.OPAQUE
        )
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        overlay = root
        try {
            wm.addView(root, lp)
        } catch (e: Exception) {
            overlay = null
        }
    }

    private fun hide() {
        val v = overlay ?: return
        overlay = null
        try {
            (getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(v)
        } catch (e: Exception) {
        }
    }
}
