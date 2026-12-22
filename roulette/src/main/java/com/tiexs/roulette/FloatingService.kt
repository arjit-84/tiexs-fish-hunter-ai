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
import android.app.AlertDialog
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
    // Model 1: frequency with recency weighting.
    private fun frequencyCandidates(data: List<Int>, window: Int): List<Int> {
        val sample = data.takeLast(window)
        return (0..36).sortedWith(
            compareByDescending<Int> { n ->
                sample.withIndex().filter { it.value == n }.sumOf { 0.75 + 0.25 * (it.index + 1).toDouble() / sample.size.coerceAtLeast(1) }
            }.thenByDescending { n -> sample.indexOfLast { it == n } }.thenBy { it }
        ).take(8)
    }

    // Model 2: physical proximity on a European single-zero wheel.
    private fun wheelCandidates(data: List<Int>, window: Int): List<Int> {
        val sample = data.takeLast(window)
        val scores = (0..36).associateWith { 0.0 }.toMutableMap()
        sample.forEachIndexed { index, result ->
            val recency = 0.75 + 0.25 * (index + 1).toDouble() / sample.size.coerceAtLeast(1)
            for (candidate in 0..36) {
                val weight = when (wheelDistance(result, candidate)) {
                    0 -> 2.0
                    1 -> 1.25
                    2 -> 0.65
                    3 -> 0.25
                    else -> 0.0
                }
                scores[candidate] = (scores[candidate] ?: 0.0) + weight * recency
            }
        }
        return (0..36).sortedWith(
            compareByDescending<Int> { scores[it] ?: 0.0 }
                .thenByDescending { sample.indexOfLast { n -> n == it } }
                .thenBy { it }
        ).take(8)
    }

    // Model 3: tail-group heuristic already defined above.
    private fun combinedCandidates(data: List<Int>, window: Int): List<Int> {
        val models = listOf(frequencyCandidates(data, window), wheelCandidates(data, window), tailCandidates(data, window))
        val points = (0..36).associateWith { 0 }.toMutableMap()
        models.forEach { ranking ->
            ranking.forEachIndexed { index, number ->
                points[number] = (points[number] ?: 0) + (ranking.size - index)
            }
        }
        return (0..36).sortedWith(
            compareByDescending<Int> { points[it] ?: 0 }
                .thenByDescending { data.takeLast(window).indexOfLast { n -> n == it } }
                .thenBy { it }
        )
    }

    private fun backtest(data: List<Int>, window: Int): String {
        if (data.size < 11) return "belum cukup data"
        var attempts = 0
        var hits = 0
        for (i in 10 until data.size) {
            val prior = data.subList(maxOf(0, i - window), i)
            if (data[i] in combinedCandidates(prior, window).take(3)) hits++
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
            text = "ARJ • ANALISIS 3 MODEL"
            textSize = 16f; setTextColor(0xffffffff.toInt())
        }
        val status = TextView(this).apply { setTextColor(0xffffd45c.toInt()); textSize=12f }
        val slots = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 10, 0, 8) }
        val balls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, 12, 0, 12) }
        val stats = TextView(this).apply { setTextColor(0xffffffff.toInt()); textSize=12f }
        val close = Button(this).apply { text = "TUTUP PANEL" }
        box.addView(title); box.addView(TextView(this).apply {
            text = "KETIK ANGKA DI BOLA KOSONG • TEKAN BOLA TERISI UNTUK HAPUS"
            setTextColor(0xffffd45c.toInt()); textSize = 11f
        }); box.addView(slots); box.addView(status); box.addView(balls); box.addView(stats); box.addView(close)

        fun saveHistory(values: List<Int>) {
            prefs.edit().putString("history", values.joinToString(",")).apply()
        }

        fun showNumberPicker(onPicked: (Int) -> Unit) {
            val typedNumber = EditText(this).apply {
                hint = "Ketik angka 0–36"
                inputType = 2
                textSize = 22f
                setTextColor(0xff202124.toInt())
                setPadding(24, 18, 24, 18)
            }
            AlertDialog.Builder(this)
                .setTitle("Ketik hasil")
                .setView(typedNumber)
                .setPositiveButton("SIMPAN") { _, _ ->
                    val value = typedNumber.text.toString().toIntOrNull()
                    if (value != null && value in 0..36) onPicked(value)
                    else status.text = "Masukkan angka 0 sampai 36."
                }
                .setNegativeButton("BATAL", null)
                .show()
        }

        fun refresh() {
            val h = history()
            slots.removeAllViews()
            val visible = h.takeLast(12)
            repeat(4) { rowIndex ->
                val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
                repeat(4) { colIndex ->
                    val slotIndex = rowIndex * 4 + colIndex
                    val historyIndex = h.size - visible.size + slotIndex
                    val number = if (slotIndex < 12) visible.getOrNull(slotIndex) else null
                    val ball = TextView(this).apply {
                        text = number?.toString() ?: "+"
                        textSize = if (number == null) 19f else 20f
                        gravity = Gravity.CENTER
                        setTextColor(0xffffffff.toInt())
                        val bg = android.graphics.drawable.GradientDrawable()
                        bg.shape = android.graphics.drawable.GradientDrawable.OVAL
                        bg.setColor(if (number == null) 0xff34363a.toInt() else if (number == 0) 0xff16833b.toInt() else if (listOf(1,3,5,7,9,12,14,16,18,19,21,23,25,27,30,32,34,36).contains(number)) 0xffc62828.toInt() else 0xff171717.toInt())
                        bg.setStroke(2, 0xffffd45c.toInt())
                        background = bg
                        val size = (resources.displayMetrics.density * 54).toInt()
                        layoutParams = LinearLayout.LayoutParams(size, size).apply { setMargins(7, 6, 7, 6) }
                        setOnClickListener {
                            if (number == null) {
                                showNumberPicker { picked ->
                                    val updated = history().toMutableList()
                                    updated.add(picked)
                                    saveHistory(updated)
                                    status.text = "Angka tersimpan otomatis"
                                    refresh()
                                }
                            } else {
                                val updated = history().toMutableList()
                                if (historyIndex in updated.indices) updated.removeAt(historyIndex)
                                saveHistory(updated)
                                status.text = "Angka dihapus dari riwayat"
                                refresh()
                            }
                        }
                    }
                    row.addView(ball)
                }
                slots.addView(row)
            }

            balls.removeAllViews()
            if (h.size >= 10) {
                combinedCandidates(h, 40).take(3).forEach { number ->
                    val ball = TextView(this).apply {
                        text = number.toString(); textSize = 22f; gravity = Gravity.CENTER
                        setTextColor(0xffffffff.toInt())
                        val bg = android.graphics.drawable.GradientDrawable()
                        bg.shape = android.graphics.drawable.GradientDrawable.OVAL
                        bg.setColor(if (number == 0) 0xff16833b.toInt() else if (listOf(1,3,5,7,9,12,14,16,18,19,21,23,25,27,30,32,34,36).contains(number)) 0xffc62828.toInt() else 0xff171717.toInt())
                        bg.setStroke(3, 0xffffd45c.toInt()); background = bg
                        val size = (resources.displayMetrics.density * 66).toInt()
                        layoutParams = LinearLayout.LayoutParams(size, size).apply { setMargins(8, 0, 8, 0) }
                    }
                    balls.addView(ball)
                }
            } else {
                balls.addView(TextView(this).apply {
                    text = "3 kandidat muncul setelah minimal 10 hasil"
                    setTextColor(0xffffd45c.toInt())
                })
            }
            val freq = if (h.size >= 10) frequencyCandidates(h, 40).take(5).joinToString(" • ") else "-"
            val wheelTop = if (h.size >= 10) wheelCandidates(h, 40).take(5).joinToString(" • ") else "-"
            val tail = if (h.size >= 10) tailCandidates(h, 40).take(5).joinToString(" • ").ifBlank { "Belum ada kelompok aktif" } else "-"
            val combined = if (h.size >= 10) combinedCandidates(h, 40).take(3).joinToString(" • ") else "-"
            stats.text = "GABUNGAN 3 MODEL — 3 KANDIDAT: $combined\n\n" +
                "MODEL 1 — FREKUENSI (5 teratas): $freq\n" +
                "MODEL 2 — POSISI RODA (5 teratas): $wheelTop\n" +
                "MODEL 3 — BUNTUT (5 teratas): $tail\n\n" +
                "UJI RIWAYAT buntut: 40=${tailBacktest(h, 40)} | 100=${tailBacktest(h, 100)} | 300=${tailBacktest(h, 300)}\n" +
                "Roulette tetap acak; pola historis bukan jaminan hasil berikutnya."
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