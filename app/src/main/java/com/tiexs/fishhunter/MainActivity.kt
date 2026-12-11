package com.tiexs.fishhunter

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.graphics.Color
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.content.Context.INPUT_METHOD_SERVICE
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

class MainActivity : Activity() {
    companion object {
        private const val REQ_CAPTURE = 4101
        private const val REQ_OVERLAY = 4102
    }

    private lateinit var status: TextView
    private lateinit var rewardInput: EditText
    private lateinit var shotCostInput: EditText
    private lateinit var shotsInput: EditText
    private lateinit var economyOutput: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(6, 21, 43)
        window.navigationBarColor = Color.rgb(6, 21, 43)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 30, 28, 28)
            setBackgroundColor(Color.rgb(6, 21, 43))
        }
        val title = TextView(this).apply {
            text = "TIEX’S\nFISH HUNTER AI"
            textSize = 29f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "DEMO ASSISTANT • ALPHA\nPengamatan visual layar — bukan akses server game."
            textSize = 14f
            setTextColor(Color.rgb(175, 218, 245))
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 22)
        }
        status = TextView(this).apply {
            text = "Status: belum aktif"
            textSize = 14f
            setTextColor(Color.rgb(120, 230, 190))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 18)
        }
        root.addView(title)
        root.addView(subtitle)
        root.addView(status)

        val detectorStatus = TextView(this).apply {
            text = "STATUS FITUR\\n" +
                "• Screen capture: siap diuji\\n" +
                "• Deteksi ikan: model YOLO belum terpasang\\n" +
                "• AUTO / MANUAL: logika dasar tersedia, kontrol langsung belum terhubung\\n\\n" +
                "TIEX belum menandai atau memilih ikan secara langsung. Jangan anggap FPS sebagai bukti deteksi."
            textSize = 13f
            setTextColor(Color.WHITE)
            setPadding(16, 14, 16, 14)
            setBackgroundColor(Color.rgb(15, 43, 70))
        }
        root.addView(detectorStatus)

        root.addView(actionButton("AKTIFKAN PENGAMATAN LAYAR") { beginCaptureSetup() })
        root.addView(actionButton("HENTIKAN PENGAMATAN") {
            stopService(Intent(this, ScreenCaptureService::class.java))
            status.text = "Status: dihentikan"
        })
        root.addView(actionButton("BUKA DEMO LATIHAN FISH LAB") {
            startActivity(Intent(this, DemoActivity::class.java))
        })

        val sectionTitle = TextView(this).apply {
            text = "HITUNG BIAYA TARGET"
            textSize = 18f
            setTextColor(Color.rgb(67, 232, 255))
            gravity = Gravity.CENTER
            setPadding(0, 20, 0, 8)
        }
        root.addView(sectionTitle)
        root.addView(infoText("Masukkan angka yang terlihat di game DEMO. Untuk sekarang pengisian masih manual; pembacaan otomatis belum tersambung."))
        rewardInput = numberInput("Nilai hadiah target (koin)")
        shotCostInput = numberInput("Biaya satu tembakan (koin)")
        shotsInput = numberInput("Jumlah tembakan ke target")
        root.addView(rewardInput)
        root.addView(shotCostInput)
        root.addView(shotsInput)
        root.addView(actionButton("HITUNG BIAYA TEMBAKAN") { calculateEconomy() })
        economyOutput = TextView(this).apply {
            text = "Biaya per tembakan: —\nTotal biaya tembakan: —\nNilai hadiah: —\nSisa selisih: —"
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(14, 16, 14, 16)
            setBackgroundColor(Color.rgb(15, 43, 70))
        }
        root.addView(economyOutput)
        val note = infoText("Perhitungan ini hanya membandingkan hadiah yang terlihat dengan biaya tembakan teramati. Bukan prediksi peluang tangkap atau jaminan untung.")
        note.setPadding(0, 16, 0, 0)
        root.addView(note)

        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)
    }

    private fun infoText(value: String) = TextView(this).apply {
        text = value
        textSize = 12f
        setTextColor(Color.LTGRAY)
        gravity = Gravity.CENTER
        setPadding(0, 6, 0, 10)
    }

    private fun numberInput(hintText: String) = EditText(this).apply {
        hint = hintText
        setHintTextColor(Color.rgb(160, 180, 195))
        setTextColor(Color.WHITE)
        textSize = 14f
        inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        setSingleLine(true)
        setPadding(14, 10, 14, 10)
        setBackgroundColor(Color.rgb(24, 55, 82))
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.bottomMargin = 8
        layoutParams = params
    }

    private fun actionButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            setOnClickListener { action() }
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.bottomMargin = 12
            layoutParams = params
        }

    private fun calculateEconomy() {
        val reward = rewardInput.text.toString().toDoubleOrNull()
        val shotCost = shotCostInput.text.toString().toDoubleOrNull()
        val shots = shotsInput.text.toString().toIntOrNull()
        val result = TargetEconomy.evaluate(
            TargetEconomyInput(reward, shotCost, shots, attributionCertain = true)
        )
        val fmt = { value: Double -> String.format(Locale.US, "%,.2f", value) }
        economyOutput.text = buildString {
            append("Status: ").append(when (result.status) {
                TargetEconomyStatus.VALUE_UNKNOWN -> "DATA BELUM LENGKAP"
                TargetEconomyStatus.INSUFFICIENT_EVIDENCE -> "BUKTI BELUM CUKUP"
                TargetEconomyStatus.COST_RISING -> "BIAYA MENDEKATI BATAS"
                TargetEconomyStatus.REWARD_ABOVE_OBSERVED_SPEND -> "HADIAH DI ATAS BIAYA TERAMATI"
            }).append("\n\n")
            append("Biaya per tembakan: ").append(shotCost?.let { fmt(it) } ?: "Belum diketahui").append(" koin\n")
            append("Total biaya tembakan: ").append(result.observedSpendCoins?.let { fmt(it) } ?: "Belum diketahui").append(" koin\n")
            append("Nilai hadiah: ").append(reward?.let { fmt(it) } ?: "Belum diketahui").append(" koin\n")
            append("Batas impas: ").append(result.breakEvenShotBudget?.let { fmt(it) } ?: "—").append(" tembakan\n")
            append("Sisa selisih: ").append(result.remainingBudgetCoins?.let { fmt(it) } ?: "Belum diketahui").append(" koin\n\n")
            append(result.note)
        }
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(shotsInput.windowToken, 0)
    }

    private fun beginCaptureSetup() {
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            startActivityForResult(intent, REQ_OVERLAY)
            return
        }
        requestCaptureConsent()
    }

    private fun requestCaptureConsent() {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(manager.createScreenCaptureIntent(), REQ_CAPTURE)
    }

    @Deprecated("Legacy callback retained for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_OVERLAY) {
            if (Settings.canDrawOverlays(this)) requestCaptureConsent()
            else Toast.makeText(this, "Izin tampilan mengambang belum diberikan.", Toast.LENGTH_LONG).show()
        } else if (requestCode == REQ_CAPTURE) {
            if (resultCode == RESULT_OK && data != null) {
                val service = Intent(this, ScreenCaptureService::class.java).apply {
                    putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
                    putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(service) else startService(service)
                status.text = "Status: izin diberikan, memulai pengamatan…"
            } else {
                status.text = "Status: izin tangkap layar ditolak"
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized && ScreenCaptureService.isRunning) {
            status.text = "Status: pengamatan layar aktif"
        }
    }
}
