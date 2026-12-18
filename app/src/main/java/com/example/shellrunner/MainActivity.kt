package com.example.shellrunner

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }

        root.addView(TextView(this).apply {
            text = "Shell Runner"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
        })

        shortcutRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        root.addView(HorizontalScrollView(this).apply { addView(shortcutRow) })

        out = TextView(this).apply {
            typeface = Typeface.MONOSPACE
            textSize = 12f
            setTextColor(Color.parseColor("#33FF66"))
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setTextIsSelectable(true)
        }
        scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#101010"))
            addView(out)
        }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(8) })

        input = EditText(this).apply {
            hint = "Ketik perintah shell…"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            typeface = Typeface.MONOSPACE
            setSingleLine(true)
        }
        val runBtn = Button(this).apply {
            text = "Jalankan"
            setOnClickListener { run(input.text.toString()) }
        }
        val inputRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        inputRow.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        inputRow.addView(runBtn)
        root.addView(inputRow)

        rootSwitch = Switch(this).apply { text = "Root (su)" }
        val clearBtn = Button(this).apply {
            text = "Bersihkan"
            setOnClickListener { out.text = "" }
        }
        val stopBtn = Button(this).apply {
            text = "Stop"
            setOnClickListener { proc?.destroy() }
        }
        val addBtn = Button(this).apply {
            text = "+ Shortcut"
            setOnClickListener { addShortcutDialog() }
        }
        val toolRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        toolRow.addView(rootSwitch, LinearLayout.LayoutParams(0, -2, 1f))
        toolRow.addView(clearBtn)
        toolRow.addView(stopBtn)
        toolRow.addView(addBtn)
        root.addView(toolRow)

        setContentView(root)

        if (!prefs.contains("list")) saveShortcuts(defaultShortcuts())
        renderShortcuts()
        append("Shell Runner siap. Tekan shortcut atau ketik perintah.\n" +
               "Catatan: 'pm trim-caches' butuh root atau akses shell (ADB/Shizuku).\n\n")
    }

    private fun defaultShortcuts(): List<Pair<String, String>> = listOf(
        "Hapus Cache" to "rm -rf ${cacheDir.absolutePath}/* ; pm trim-caches 999G",
        "Sisa RAM" to "head -n 5 /proc/meminfo",
        "Storage" to "df -h /data",
        "Baterai" to "dumpsys battery",
        "Proses" to "ps -A | head -n 30",
        "Ping" to "ping -c 4 8.8.8.8",
        "Cek Resolusi" to "wm size; wm density",
        "Reset Resolusi" to "wm size reset; wm density reset"
    )

    private fun loadShortcuts(): MutableList<Pair<String, String>> {
        val list = mutableListOf<Pair<String, String>>()
        try {
            val arr = JSONArray(prefs.getString("list", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(o.getString("n") to o.getString("c"))
            }
        } catch (_: Exception) {}
        return list
    }

    private fun saveShortcuts(list: List<Pair<String, String>>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("n", it.first).put("c", it.second)) }
        prefs.edit().putString("list", arr.toString()).apply()
    }

    private fun renderShortcuts() {
        shortcutRow.removeAllViews()
        shortcutRow.addView(Button(this).apply {
            text = "Atur Resolusi"
            isAllCaps = false
            setOnClickListener { resolutionDialog() }
        })
        loadShortcuts().forEachIndexed { idx, (name, cmd) ->
            shortcutRow.addView(Button(this).apply {
                text = name
                isAllCaps = false
                setOnClickListener { run(cmd) }
                setOnLongClickListener {
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle(name)
                        .setMessage(cmd)
                        .setPositiveButton("Hapus") { _, _ ->
                            val l = loadShortcuts(); l.removeAt(idx)
                            saveShortcuts(l); renderShortcuts()
                        }
                        .setNegativeButton("Tutup", null)
                        .show()
                    true
                }
            })
        }
    }

    private fun resolutionDialog() {
        fun field(h: String) = EditText(this).apply {
            hint = h
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val w = field("Lebar (contoh 720)")
        val h = field("Tinggi (contoh 1600)")
        val d = field("Density/DPI (contoh 320)")
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(w); addView(h); addView(d)
        }
        AlertDialog.Builder(this)
            .setTitle("Atur Resolusi")
            .setMessage("Kosongkan kolom yang tidak ingin diubah. Butuh root atau akses shell (ADB/Shizuku).")
            .setView(box)
            .setPositiveButton("Terapkan") { _, _ ->
                val ws = w.text.toString().trim()
                val hs = h.text.toString().trim()
                val ds = d.text.toString().trim()
                val parts = mutableListOf<String>()
                if (ws.isNotEmpty() && hs.isNotEmpty()) parts.add("wm size ${ws}x${hs}")
                if (ds.isNotEmpty()) parts.add("wm density $ds")
                if (parts.isEmpty()) {
                    Toast.makeText(this, "Isi lebar+tinggi atau density", Toast.LENGTH_SHORT).show()
                } else {
                    run(parts.joinToString("; ") + "; wm size; wm density")
                }
            }
            .setNeutralButton("Reset") { _, _ -> run("wm size reset; wm density reset; wm size; wm density") }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun addShortcutDialog() {
        val cmd = input.text.toString().trim()
        if (cmd.isEmpty()) {
            Toast.makeText(this, "Ketik perintah dulu di kolom input", Toast.LENGTH_SHORT).show()
            return
        }
        val nameInput = EditText(this).apply { hint = "Nama shortcut" }
        AlertDialog.Builder(this)
            .setTitle("Simpan sebagai shortcut")
            .setMessage(cmd)
            .setView(nameInput)
            .setPositiveButton("Simpan") { _, _ ->
                val n = nameInput.text.toString().trim().ifEmpty { cmd.take(12) }
                val l = loadShortcuts(); l.add(n to cmd)
                saveShortcuts(l); renderShortcuts()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun append(s: String) {
        runOnUiThread {
            out.append(s)
            scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
        }
    }

    private fun run(cmd: String) {
        if (cmd.isBlank()) return
        val useRoot = rootSwitch.isChecked
        append("${if (useRoot) "#" else "$"} $cmd\n")
        Thread {
            try {
                val args = if (useRoot) listOf("su", "-c", cmd) else listOf("sh", "-c", cmd)
                val p = ProcessBuilder(args).redirectErrorStream(true).start()
                proc = p
                p.inputStream.bufferedReader().forEachLine { append(it + "\n") }
                append("[selesai, kode ${p.waitFor()}]\n\n")
            } catch (e: Exception) {
                append("[error: ${e.message}]\n\n")
            }
        }.start()
    }
}
