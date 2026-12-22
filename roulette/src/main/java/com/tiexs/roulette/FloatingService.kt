package com.tiexs.roulette

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class FloatingService : Service() {
    private lateinit var wm: WindowManager
    private var bubble: View? = null
    private var panel: View? = null
    private val prefs by lazy { getSharedPreferences("roulette_history", MODE_PRIVATE) }

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (bubble == null) showBubble()
        return START_STICKY
    }

    private fun params(w: Int, h: Int) = WindowManager.LayoutParams(
        w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    )

    private fun showBubble() {
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val b = TextView(this).apply {
            text = "T\nAI"; textSize = 14f; gravity = Gravity.CENTER
            setTextColor(0xffffffff.toInt()); setBackgroundColor(0xffb71c1c.toInt())
            setOnClickListener { if (panel == null) showPanel() else hidePanel() }
        }
        val p = params(58, 58).apply { gravity = Gravity.TOP or Gravity.START; x = 18; y = 240 }
        b.setOnTouchListener(object : View.OnTouchListener {
            var sx = 0f; var sy = 0f; var ox = 0; var oy = 0; var moved = false
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> { sx=e.rawX; sy=e.rawY; ox=p.x; oy=p.y; moved=false; return true }
                    MotionEvent.ACTION_MOVE -> {
                        val dx=(e.rawX-sx).toInt(); val dy=(e.rawY-sy).toInt()
                        if (kotlin.math.abs(dx)+kotlin.math.abs(dy)>8) moved=true
                        p.x=ox+dx; p.y=oy+dy; wm.updateViewLayout(v,p); return true
                    }
                    MotionEvent.ACTION_UP -> { if (!moved) v.performClick(); return true }
                }
                return false
            }
        })
        wm.addView(b,p); bubble=b
    }

    // Standard European single-zero wheel order, clockwise.
    private val wheel = listOf(
        0, 32, 15, 19, 4, 21, 2, 25, 17, 34, 6, 27, 13, 36, 11, 30, 8,
        23, 10, 5, 24, 16, 33, 1, 20, 14, 31, 9, 22, 18, 29, 7, 28, 12,
        35, 3, 26
    )

    private fun wheelDistance(a: Int, b: Int): Int {
        val ia = wheel.indexOf(a)
        val ib = wheel.indexOf(b)
        val raw = kotlin.math.abs(ia - ib)
        return minOf(raw, wheel.size - raw)
    }

    // Kelompok buntut sesuai pola pengamatan pengguna.
    private val tailGroups = listOf(
        listOf(1, 6, 11, 16, 21, 26, 31),
        listOf(2, 7, 12, 22, 27, 32),
        listOf(3, 8, 13, 18, 23, 28, 33),
        listOf(4, 9, 14, 19, 24, 29),
        listOf(5, 10, 15, 20, 25, 30)
    )

    private fun tailCandidates(data: List<Int>, window: Int): List<Int> {
        val sample = data.takeLast(window)
        val groupScores = tailGroups.map { group -> group.sumOf { n -> sample.count { it == n } } }
        val bestScore = groupScores.maxOrNull() ?: 0
        if (bestScore == 0) return emptyList()
        val active = tailGroups.filterIndexed { index, _ -> groupScores[index] == bestScore }.flatten().distinct()
        return active.sortedWith(
            compareByDescending<Int> { n -> sample.count { it == n } }
                .thenByDescending { n -> sample.indexOfLast { it == n } }
                .thenBy { it }
        )
    }

    private fun tailBacktest(data: List<Int>, window: Int): String {
        if (data.size < 11) return "belum cukup data"
        var attempts = 0
        var hits = 0
        for (i in 10 until data.size) {
            val prior = data.subList(maxOf(0, i - window), i)
            if (data[i] in tailCandidates(prior, window)) hits++
            attempts++
        }
        val rate = hits * 100.0 / attempts
        return "$hits/$attempts (" + String.format(java.util.Locale.US, "%.1f", rate) + "%)"
    }
    // Combines direct frequency with nearby pockets on the physical wheel.
    private fun candidates(data: List<Int>, window: Int): List<Int> {
        val sample = data.takeLast(window)
        val scores = (0..36).associateWith { 0.0 }.toMutableMap()
        val lastSeen = (0..36).associateWith { n -> sample.indexOfLast { it == n } }

        sample.forEachIndexed { index, result ->
            val recencyWeight = 0.75 + 0.25 * (index + 1).toDouble() / sample.size.coerceAtLeast(1)
            for (candidate in 0..36) {
                val distance = wheelDistance(result, candidate)
                val wheelWeight = when (distance) {
                    0 -> 2.0
                    1 -> 1.25
                    2 -> 0.65
                    3 -> 0.25
                    else -> 0.0
                }
                if (wheelWeight > 0.0) {
                    scores[candidate] = (scores[candidate] ?: 0.0) + wheelWeight * recencyWeight
                }
            }
        }

        return (0..36).sortedWith(
            compareByDescending<Int> { scores[it] ?: 0.0 }
                .thenByDescending { lastSeen[it] ?: -1 }
                .thenBy { it }
        ).take(5)
    }

    private fun backtest(data: List<Int>, window: Int): String {
        if (data.size < 11) return "belum cukup data"
        var attempts = 0
        var hits = 0
        for (i in 10 until data.size) {
            val prior = data.subList(maxOf(0, i - window), i)
            if (data[i] in candidates(prior, window)) hits++
            attempts++
        }
        val rate = hits * 100.0 / attempts
        return "$hits/$attempts (" + String.format(java.util.Locale.US, "%.1f", rate) + "%)"
    }

    private fun showPanel() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18,18,18,18)
            setBackgroundColor(0xff202124.toInt())
        }
        val title = TextView(this).apply {
            text = "ROULETTE LIVE • 3 MODEL ANALISIS"
            textSize = 16f; setTextColor(0xffffffff.toInt())
        }
        val input = EditText(this).apply {
            hint = "Masukkan angka 0–36"; inputType = 2; setTextColor(0xffffffff.toInt())
        }
        val status = TextView(this).apply { setTextColor(0xffffffff.toInt()); textSize=13f }
        val add = Button(this).apply { text = "SIMPAN ANGKA" }
        val stats = TextView(this).apply { setTextColor(0xffffffff.toInt()); textSize=13f }
        val close = Button(this).apply { text = "TUTUP PANEL" }
        box.addView(title); box.addView(input); box.addView(add); box.addView(status); box.addView(stats); box.addView(close)

        fun refresh() {
            val h = history()
            val prediction = if (h.size >= 10) candidates(h, 40).joinToString("  •  ") else "Masukkan minimal 10 hasil"
            val tail = if (h.size >= 10) tailCandidates(h, 40).joinToString("  •  ").ifBlank { "Belum ada kelompok buntut yang aktif" } else "Masukkan minimal 10 hasil"
            stats.text = "HISTORY TERSIMPAN: ${h.size}\n" +
                "MODEL 1 — FREKUENSI + POSISI RODA (40 terakhir):\n$prediction\n\n" +
                "MODEL 2 — BUNTUT / KELOMPOK POLA (40 terakhir):\n$tail\n" +
                "Kelompok 1: 1, 6, 11, 16, 21, 26, 31\n" +
                "Kelompok 2: 2, 7, 12, 22, 27, 32\n" +
                "Kelompok 3: 3, 8, 13, 18, 23, 28, 33\n" +
                "Kelompok 4: 4, 9, 14, 19, 24, 29\n" +
                "Kelompok 5: 5, 10, 15, 20, 25, 30\n\n" +
                "UJI RIWAYAT — frekuensi/roda: 40=${backtest(h, 40)} | 100=${backtest(h, 100)} | 300=${backtest(h, 300)}\n" +
                "UJI RIWAYAT — buntut: 40=${tailBacktest(h, 40)} | 100=${tailBacktest(h, 100)} | 300=${tailBacktest(h, 300)}\n\n" +
                "Model buntut memakai lima kelompok pola dan mengutamakan kelompok dengan kemunculan terbanyak pada histori. " +
                "Asumsi roda single-zero Eropa untuk model posisi roda. Roulette tetap acak; hasil historis bukan peluang pasti atau jaminan akurasi."
        }
        add.setOnClickListener {
            val n = input.text.toString().toIntOrNull()
            if (n == null || n !in 0..36) status.text = "Masukkan angka 0 sampai 36."
            else {
                val h = history().toMutableList(); h.add(n)
                prefs.edit().putString("history", h.joinToString(",")).apply()
                status.text = "Tersimpan: $n"; input.text.clear(); refresh()
            }
        }
        close.setOnClickListener { hidePanel() }
        refresh()
        val p = params(320, WindowManager.LayoutParams.WRAP_CONTENT).apply {
            gravity=Gravity.TOP or Gravity.START; x=48; y=180
            flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        }
        wm.addView(box,p); panel=box
    }

    private fun history(): List<Int> = prefs.getString("history","").orEmpty()
        .split(",").mapNotNull { it.toIntOrNull()?.takeIf { n -> n in 0..36 } }

    private fun hidePanel() { panel?.let { wm.removeView(it) }; panel=null }
    override fun onDestroy() {
        hidePanel()
        bubble?.let { wm.removeView(it) }; bubble=null
        super.onDestroy()
    }
}