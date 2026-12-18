package com.example.shellrunner

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {

    private lateinit var out: TextView
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var rootSwitch: Switch
    private lateinit var shortcutRow: LinearLayout
    @Volatile private var proc: Process? = null

    private val prefs by lazy { getSharedPreferences("shortcuts", MODE_PRIVATE) }

    private fun dp(i: Int) = (i * resources.displayMetrics.density).toInt()

    private fun box(color: String, radius: Int) = GradientDrawable().apply {
        cornerRadius = dp(radius).toFloat()
        setColor(Color.parseColor(color))
    }

    private fun chip(label: String, primary: Boolean = false, bg: String? = null): Button = Button(this).apply {
        text = label
        isAllCaps = false
        stateListAnimator = null
        textSize = 13f
        setTextColor(Color.parseColor(if (primary) "#2B1600" else "#F0E6DF"))
        background = box(bg ?: if (primary) "#FFB27A" else "#2A2624", 22)
        setPadding(dp(16), 0, dp(16), 0)
        minHeight = 0
        minimumHeight = 0
        minWidth = 0
        minimumWidth = 0
        layoutParams = LinearLayout.LayoutParams(-2, dp(42)).apply { marginEnd = dp(8) }
    }

    private fun label(t: String) = TextView(this).apply {
        text = t
        textSize = 14f
        setTextColor(Color.parseColor("#FFB27A"))
        typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(4), 0, 0, 0)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.parseColor("#141110")
