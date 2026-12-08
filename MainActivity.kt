package com.presence.blocker

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView

class AppItem(
    val pkg: String,
    val label: String,
    val icon: Drawable,
    val usedMs: Long,
    val limit: Int
)

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var usageBtn: Button
    private lateinit var accBtn: Button
    private lateinit var adapter: BaseAdapter
    private val items = ArrayList<AppItem>()

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun fmt(ms: Long): String {
        val m = ms / 60000
        return if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Color.parseColor("#0F1A17"))
        root.setPadding(dp(16), dp(40), dp(16), dp(8))

        val title = TextView(this)
        title.text = "Presence Blocker"
        title.textSize = 24f
        title.setTextColor(Color.parseColor("#7BE0A4"))

        status = TextView(this)
        status.textSize = 14f
        status.setTextColor(Color.parseColor("#E8F1EA"))
        status.setPadding(0, dp(8), 0, dp(8))

        usageBtn = Button(this)
        usageBtn.text = "1. Grant usage access"
        usageBtn.setOnClickListener { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }

        accBtn = Button(this)
        accBtn.text = "2. Enable blocking service"
        accBtn.setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }

        val hint = TextView(this)
        hint.text = "Tap an app to set a daily limit."
        hint.textSize = 13f
        hint.setTextColor(Color.parseColor("#8FA89A"))
        hint.setPadding(0, dp(8), 0, dp(8))

        val list = ListView(this)
        list.divider = null

        adapter = object : BaseAdapter() {
            override fun getCount() = items.size
            override fun getItem(position: Int) = items[position]
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val a = items[position]
                val row = LinearLayout(this@MainActivity)
                row.orientation = LinearLayout.HORIZONTAL
                row.gravity = Gravity.CENTER_VERTICAL
                row.setPadding(dp(4), dp(10), dp(4), dp(10))

                val icon = ImageView(this@MainActivity)
                icon.setImageDrawable(a.icon)
                row.addView(icon, LinearLayout.LayoutParams(dp(40), dp(40)))

                val col = LinearLayout(this@MainActivity)
                col.orientation = LinearLayout.VERTICAL
                col.setPadding(dp(14), 0, 0, 0)

                val name = TextView(this@MainActivity)
                name.text = a.label
                name.textSize = 16f
                name.setTextColor(Color.parseColor("#E8F1EA"))

                val sub = TextView(this@MainActivity)
                val limited = a.limit > 0
                sub.text = "Used " + fmt(a.usedMs) + " today · " +
                    (if (limited) "limit ${a.limit}m" else "no limit")
                sub.textSize = 13f
                sub.setTextColor(Color.parseColor(if (limited) "#7BE0A4" else "#8FA89A"))

                col.addView(name)
                col.addView(sub)
                row.addView(col)
                return row
            }
        }
        list.adapter = adapter
        list.setOnItemClickListener { _, _, pos, _ -> editLimit(items[pos]) }

        root.addView(title)
        root.addView(status)
        root.addView(usageBtn)
        root.addView(accBtn)
        root.addView(hint)
        root.addView(
            list,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val usageOk = Usage.hasAccess(this)
        val accOk = Usage.accessibilityOn(this)
        status.text = "Usage access: " + (if (usageOk) "on" else "OFF") +
            "\nBlocking service: " + (if (accOk) "on" else "OFF")
        usageBtn.visibility = if (usageOk) View.GONE else View.VISIBLE
        accBtn.visibility = if (accOk) View.GONE else View.VISIBLE

        val used: Map<String, Long> = if (usageOk) Usage.today(this) else emptyMap()
        val limits = Prefs.all(this)
        val pm = packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val seen = HashSet<String>()

        items.clear()
        for (ri in pm.queryIntentActivities(launcher, 0)) {
            val pkg = ri.activityInfo.packageName
            if (pkg == packageName || !seen.add(pkg)) continue
            items.add(
                AppItem(pkg, ri.loadLabel(pm).toString(), ri.loadIcon(pm), used[pkg] ?: 0L, limits[pkg] ?: 0)
            )
        }
        items.sortWith(
            compareByDescending<AppItem> { it.limit > 0 }
                .thenByDescending { it.usedMs }
                .thenBy { it.label.lowercase() }
        )
        adapter.notifyDataSetChanged()
    }

    private fun editLimit(a: AppItem) {
        val input = EditText(this)
        input.inputType = InputType.TYPE_CLASS_NUMBER
        input.hint = "Minutes per day (0 = no limit)"
        if (a.limit > 0) input.setText(a.limit.toString())

        val b = AlertDialog.Builder(this)
            .setTitle(a.label)
            .setMessage("Daily limit. The app gets covered once you pass it.")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val m = input.text.toString().toIntOrNull() ?: 0
                Prefs.set(this, a.pkg, m)
                refresh()
            }
            .setNegativeButton("Cancel", null)
        if (a.limit > 0) {
            b.setNeutralButton("Remove limit") { _, _ ->
                Prefs.set(this, a.pkg, 0)
                refresh()
            }
        }
        b.show()
    }
}
