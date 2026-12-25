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
    private val bubbles = mutableListOf<View>()
    private val candidateBubbles = mutableListOf<View>()
    private var inputView: EditText? = null
    private val prefs by lazy { getSharedPreferences("roulette_history", MODE_PRIVATE) }

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (bubbles.isEmpty()) { showBubble(); updateCandidates() }
        return START_STICKY
    }

    private fun params(w: Int, h: Int) = WindowManager.LayoutParams(
        w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    )

    private fun showBubble() {
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val size = (resources.displayMetrics.density * 58).toInt()
        val addBall = TextView(this).apply {
            text = "+"
            textSize = 34f
            setTextColor(0xffffffff.toInt())
            gravity = Gravity.CENTER
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(0xff087eae.toInt())
                setStroke((2 * resources.displayMetrics.density).toInt(), 0xffffd45c.toInt())
            }
            elevation = 14f
            setOnClickListener { showNumberInput(0) }
        }
        val p = params(size, size).apply { gravity = Gravity.TOP or Gravity.START; x = 18; y = 240 }
        makeDraggable(addBall, p) { resetHistory() }
        wm.addView(addBall, p)
        bubbles.add(addBall)
    }

    private fun makeDraggable(view: View, p: WindowManager.LayoutParams, onLongPress: (() -> Unit)? = null) {
        view.setOnTouchListener(object : View.OnTouchListener {
            var sx = 0f; var sy = 0f; var ox = 0; var oy = 0; var moved = false; var downAt = 0L
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> { sx=e.rawX; sy=e.rawY; ox=p.x; oy=p.y; moved=false; downAt=android.os.SystemClock.elapsedRealtime(); return true }
                    MotionEvent.ACTION_MOVE -> {
                        val dx=(e.rawX-sx).toInt(); val dy=(e.rawY-sy).toInt()
                        if (kotlin.math.abs(dx)+kotlin.math.abs(dy)>8) moved=true
                        p.x=ox+dx; p.y=oy+dy; wm.updateViewLayout(v,p); return true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved) {
                            val heldMs = android.os.SystemClock.elapsedRealtime() - downAt
                            if (onLongPress != null && heldMs >= 2000L) onLongPress() else v.performClick()
                        }
                        return true
                    }
                }
                return false
            }
        })
    }
    private fun showNumberInput(index: Int) {
        inputView?.let { runCatching { wm.removeView(it) } }
        val field = EditText(this).apply {
            hint = "0–36"
            inputType = 2
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(0xffffffff.toInt())
            setHintTextColor(0xffcccccc.toInt())
            setPadding(12, 6, 12, 6)
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                cornerRadius = 18f
                setColor(0xff20242b.toInt())
                setStroke(2, 0xffffd54f.toInt())
            }
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
        }
        val p = params((resources.displayMetrics.density * 116).toInt(), (resources.displayMetrics.density * 58).toInt()).apply {
            gravity = Gravity.TOP or Gravity.START
            x = bubbles.getOrNull(index)?.let { (it.layoutParams as? WindowManager.LayoutParams)?.x } ?: 40
            y = 320
            flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        }
        field.setOnEditorActionListener { _, _, _ ->
            val number = field.text.toString().trim().toIntOrNull()
            if (number != null && number in 0..36) {
                val old = history().toMutableList()
                old.add(number)
                prefs.edit().putString("history", old.joinToString(",")).apply()
                updateCandidates()
                closeNumberInput()
            } else {
                field.error = "0–36"
            }
            true
        }
        wm.addView(field, p)
        inputView = field
        field.requestFocus()
        val imm = getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
        field.postDelayed({ imm.showSoftInput(field, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT) }, 180)
    }

    private fun resetHistory() {
        prefs.edit().remove("history").apply()
        closeNumberInput()
        updateCandidates()
        android.widget.Toast.makeText(this, "HISTORY BERHASIL DIHAPUS", android.widget.Toast.LENGTH_SHORT).show()
    }

    private fun closeNumberInput() {
        inputView?.let { view ->
            val imm = getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
            imm.hideSoftInputFromWindow(view.windowToken, 0)
            runCatching { wm.removeView(view) }
        }
        inputView = null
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

    // Model 4: analisis jarak angka berurutan.
    // Menggabungkan jarak absolut, arah naik/turun, dan pola jarak yang berulang.
    private fun numericDistanceCandidates(data: List<Int>, window: Int): List<Int> {
        val sample = data.takeLast(window)
        if (sample.size < 2) return emptyList()

        val deltas = sample.zipWithNext { a, b -> b - a }
        val gaps = deltas.map { kotlin.math.abs(it) }
        val last = sample.last()
        val scores = (0..36).associateWith { 0.0 }.toMutableMap()

        // Frekuensi jarak diberi bobot lebih besar untuk pola yang lebih baru.
        val rankedGaps = (1..36).map { gap ->
            val score = gaps.withIndex().sumOf { (i, value) ->
                if (value == gap) 0.7 + 0.6 * (i + 1).toDouble() / gaps.size else 0.0
            }
            gap to score
        }.filter { it.second > 0.0 }.sortedByDescending { it.second }.take(8)

        rankedGaps.forEachIndexed { rank, (gap, strength) ->
            val weight = strength * (1.0 + (7 - rank) * 0.12)
            listOf(last + gap, last - gap).filter { it in 0..36 }.forEach { n ->
                scores[n] = (scores[n] ?: 0.0) + weight
            }
        }

        // Uji pengulangan jarak bertanda: jika selisih terakhir pernah muncul,
        // angka sesudah kemunculan lama ikut menjadi kandidat.
        val latestDelta = deltas.last()
        for (i in 0 until deltas.lastIndex) {
            if (deltas[i] == latestDelta) {
                val nextIndex = i + 2
                if (nextIndex < sample.size) {
                    val candidate = sample[nextIndex]
                    scores[candidate] = (scores[candidate] ?: 0.0) + 2.5
                }
            }
        }

        // Cari pasangan dua jarak terakhir yang pernah berulang dalam history.
        if (deltas.size >= 2) {
            val a = deltas[deltas.lastIndex - 1]
            val b = deltas.last()
            for (i in 0 until deltas.size - 2) {
                if (deltas[i] == a && deltas[i + 1] == b) {
                    val nextIndex = i + 3
                    if (nextIndex < sample.size) {
                        val candidate = sample[nextIndex]
                        scores[candidate] = (scores[candidate] ?: 0.0) + 4.0
                    }
                }
            }
        }

        // Proyeksi arah dan besar jarak terakhir, dengan validasi rentang 0-36.
        listOf(last + latestDelta, last - latestDelta).filter { it in 0..36 }.forEach { n ->
            scores[n] = (scores[n] ?: 0.0) + 1.0
        }

        return (0..36).sortedWith(
            compareByDescending<Int> { scores[it] ?: 0.0 }
                .thenByDescending { sample.indexOfLast { n -> n == it } }
                .thenBy { it }
        ).filter { (scores[it] ?: 0.0) > 0.0 }
    }

    // Model 3: tail-group heuristic already defined above.
    private fun combinedCandidates(data: List<Int>, window: Int): List<Int> {
        val models = listOf(frequencyCandidates(data, window), wheelCandidates(data, window), tailCandidates(data, window), numericDistanceCandidates(data, window))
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



    private fun updateCandidates() {
        candidateBubbles.forEach { runCatching { wm.removeView(it) } }
        candidateBubbles.clear()
        val h = history()
        if (h.size < 10) return
        val numbers = combinedCandidates(h, 40).take(3)
        val size = (resources.displayMetrics.density * 78).toInt()
        val ball = TextView(this).apply {
            text = numbers.joinToString("\n")
            textSize = 17f
            gravity = Gravity.CENTER
            setTextColor(0xffffffff.toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(0xff252525.toInt())
                setStroke((3 * resources.displayMetrics.density).toInt(), 0xffffd45c.toInt())
            }
            elevation = 14f
            contentDescription = "Kandidat roulette"
        }
        val p = params(size, size).apply { gravity = Gravity.TOP or Gravity.START; x = 92; y = 230 }
        makeDraggable(ball, p)
        wm.addView(ball, p)
        candidateBubbles.add(ball)
    }
    private fun history(): List<Int> = prefs.getString("history","").orEmpty()
        .split(",").mapNotNull { it.toIntOrNull()?.takeIf { n -> n in 0..36 } }

    override fun onDestroy() {
        closeNumberInput()
        bubbles.forEach { runCatching { wm.removeView(it) } }; bubbles.clear()
        candidateBubbles.forEach { runCatching { wm.removeView(it) } }; candidateBubbles.clear()
        super.onDestroy()
    }
}