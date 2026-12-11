package com.tiexs.fishhunter

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(6, 21, 43)
        window.navigationBarColor = Color.rgb(6, 21, 43)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(28, 32, 28, 32); setBackgroundColor(Color.rgb(6, 21, 43)) }
        val title = TextView(this).apply { text = "TIEX’S\nFISH HUNTER AI"; textSize = 30f; setTextColor(Color.WHITE); gravity = Gravity.CENTER }
        val subtitle = TextView(this).apply { text = "DEMO ASSISTANT • V1.0 ALPHA\n\nFondasi aplikasi siap. Deteksi ikan dan overlay masih tahap pengembangan."; textSize = 15f; setTextColor(Color.rgb(175, 218, 245)); gravity = Gravity.CENTER; setPadding(0, 20, 0, 28) }
        root.addView(title); root.addView(subtitle)
        root.addView(Button(this).apply { text = "MODE MANUAL — SEGERA HADIR"; isEnabled = false })
        root.addView(Button(this).apply { text = "MODE OTOMATIS — SEGERA HADIR"; isEnabled = false })
        root.addView(Button(this).apply { text = "RIWAYAT DETEKSI — SEGERA HADIR"; isEnabled = false })
        setContentView(root)
    }
}
