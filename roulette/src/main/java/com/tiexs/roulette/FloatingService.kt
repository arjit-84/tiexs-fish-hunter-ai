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
            text = "T\nAI"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(0xffffffff.toInt())
            setBackgroundColor(0xffb71c1c.toInt())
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

    private fun showPanel() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18,18,18,18)
            setBackgroundColor(0xff202124.toInt())
        }
        val title = TextView(this).apply {
            text = "ROULETTE LIVE • CATAT HASIL"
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
            val counts = (0..36).map { it to h.count { n -> n == it } }.sortedByDescending { it.second }.take(5)
            stats.text = "Data tersimpan: ${h.size}\nTerbanyak: " + counts.joinToString("  ") { "${it.first}(${it.second})" } +
                "\n\nFrekuensi masa lalu bukan prediksi hasil berikutnya."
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
        val p = params(300, WindowManager.LayoutParams.WRAP_CONTENT).apply {
            gravity=Gravity.TOP or Gravity.START; x=80; y=250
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
