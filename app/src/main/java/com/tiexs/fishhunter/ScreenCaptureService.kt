package com.tiexs.fishhunter

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast

class ScreenCaptureService : Service() {
    companion object {
        const val EXTRA_RESULT_CODE = "capture_result_code"
        const val EXTRA_RESULT_DATA = "capture_result_data"
        private const val CHANNEL_ID = "tiex_fish_capture"
        private const val NOTIFICATION_ID = 5101
        @Volatile var isRunning: Boolean = false
            private set
    }

    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var overlay: View? = null
    private var windowManager: WindowManager? = null
    private var bubbleLabel: TextView? = null
    private var bubbleExpanded = false
    private var selectedTargetMode = "MANUAL"
    private var captureThread: HandlerThread? = null
    private var captureHandler: Handler? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile private var capturedFrameCount = 0
    @Volatile private var framesInLastSecond = 0
    @Volatile private var captureFps = 0

    private val frameTicker = object : Runnable {
        override fun run() {
            if (!isRunning) return
            captureFps = framesInLastSecond
            framesInLastSecond = 0
            if (!bubbleExpanded) {
                bubbleLabel?.text = selectedTargetMode + "\n" + captureFps + " FPS"
                bubbleLabel?.contentDescription = "TIEX mode $selectedTargetMode. Pengamatan $captureFps FPS. Deteksi ikan belum aktif."
            }
            mainHandler.postDelayed(this, 1000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        val resultData = if (Build.VERSION.SDK_INT >= 33) {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        }
        if (resultCode == 0 || resultData == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())

        try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, resultData)
            projection?.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    stopSelf()
                }
            }, null)
            startDisplayCapture()
            showFloatingBubble()
            isRunning = true
            mainHandler.post(frameTicker)
        } catch (e: Exception) {
            Toast.makeText(this, "Pengamatan gagal dimulai: ${e.message}", Toast.LENGTH_LONG).show()
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startDisplayCapture() {
        val metrics = android.util.DisplayMetrics()
        @Suppress("DEPRECATION")
        val display = (getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay
        @Suppress("DEPRECATION")
        display.getRealMetrics(metrics)
        val width = metrics.widthPixels.coerceAtLeast(1)
        val height = metrics.heightPixels.coerceAtLeast(1)
        val density = metrics.densityDpi
        captureThread = HandlerThread("TIEX-FrameReader").also { it.start() }
        captureHandler = Handler(captureThread!!.looper)
        imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 3).apply {
            setOnImageAvailableListener({ reader ->
                val frame = reader.acquireLatestImage()
                if (frame != null) {
                    try {
                        // Capture-health telemetry only; this is not fish detection.
                        capturedFrameCount += 1
                        framesInLastSecond += 1
                    } finally {
                        frame.close()
                    }
                }
            }, captureHandler)
        }
        virtualDisplay = projection?.createVirtualDisplay(
            "TIEX-Fish-Hunter-Capture",
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface,
            null,
            captureHandler
        )
    }

    private fun showFloatingBubble() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val density = resources.displayMetrics.density
        val small = (64 * density).toInt()
        val large = (188 * density).toInt()
        val bubble = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xEE102C50.toInt())
                setStroke((3 * density).toInt(), 0xFF43E8FF.toInt())
            }
            elevation = 12f
        }
        val params = WindowManager.LayoutParams(
            small, small, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 18; y = 210 }

        fun collapse() {
            bubbleExpanded = false
            bubble.removeAllViews()
            val label = TextView(this).apply {
                text = selectedTargetMode + "\\n" + captureFps + " FPS"
                textSize = 12f
                setTextColor(0xFFFFFFFF.toInt())
                gravity = Gravity.CENTER
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                contentDescription = "TIEX $selectedTargetMode. Ketuk untuk membuka pilihan mode."
            }
            bubbleLabel = label
            bubble.addView(label, FrameLayout.LayoutParams(-1, -1))
            params.width = small
            params.height = small
            try { windowManager?.updateViewLayout(bubble, params) } catch (_: Exception) {}
        }

        fun action(label: String, color: Int, onChoose: () -> Unit): TextView =
            TextView(this).apply {
                text = label
                textSize = 13f
                setTextColor(0xFFFFFFFF.toInt())
                gravity = Gravity.CENTER
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 18 * density
                    setColor(color)
                    setStroke((1 * density).toInt(), 0xFF8BDCF0.toInt())
                }
                isClickable = true
                isFocusable = true
                setPadding(8, 7, 8, 7)
                setOnClickListener { onChoose() }
            }

        fun choose(mode: String) {
            selectedTargetMode = mode
            Toast.makeText(
                this,
                if (mode == "AUTO") "AUTO TARGET dipilih; deteksi ikan belum aktif." else "MANUAL dipilih; panduan visual belum aktif.",
                Toast.LENGTH_SHORT
            ).show()
            collapse()
        }

        fun expand() {
            bubbleExpanded = true
            bubbleLabel = null
            bubble.removeAllViews()
            val menu = android.widget.LinearLayout(this).apply {
                orientation = android.widget.LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding((20 * density).toInt(), (25 * density).toInt(), (20 * density).toInt(), (20 * density).toInt())
            }
            val title = TextView(this).apply {
                text = "TIEX\\nPILIH MODE"
                textSize = 14f
                setTextColor(0xFFFFFFFF.toInt())
                gravity = Gravity.CENTER
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            }
            menu.addView(title, android.widget.LinearLayout.LayoutParams(-1, 0, 1f))
            menu.addView(action("AUTO TARGET", 0xFF176B50.toInt()) { choose("AUTO") },
                android.widget.LinearLayout.LayoutParams(-1, (42 * density).toInt()).apply { bottomMargin = (7 * density).toInt() })
            menu.addView(action("MANUAL", 0xFF24558A.toInt()) { choose("MANUAL") },
                android.widget.LinearLayout.LayoutParams(-1, (42 * density).toInt()))
            val note = TextView(this).apply {
                text = "Deteksi menunggu YOLO"
                textSize = 9f
                setTextColor(0xFFB9D8E8.toInt())
                gravity = Gravity.CENTER
            }
            menu.addView(note, android.widget.LinearLayout.LayoutParams(-1, 0, 1f))
            bubble.addView(menu, FrameLayout.LayoutParams(-1, -1))
            params.width = large
            params.height = large
            try { windowManager?.updateViewLayout(bubble, params) } catch (_: Exception) {}
        }

        collapse()
        var originX = 0
        var originY = 0
        var downX = 0f
        var downY = 0f
        var dragged = false
        bubble.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    originX = params.x
                    originY = params.y
                    downX = event.rawX
                    downY = event.rawY
                    dragged = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (kotlin.math.abs(dx) > 6 || kotlin.math.abs(dy) > 6) dragged = true
                    params.x = originX + dx.toInt()
                    params.y = originY + dy.toInt()
                    try { windowManager?.updateViewLayout(bubble, params) } catch (_: Exception) {}
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragged) {
                        if (bubbleExpanded) collapse() else expand()
                    }
                    true
                }
                else -> true
            }
        }
        try {
            windowManager?.addView(bubble, params)
            overlay = bubble
        } catch (_: Exception) {
            Toast.makeText(this, "Balon mengambang tidak dapat ditampilkan.", Toast.LENGTH_LONG).show()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "TIEX Fish Hunter", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            Notification.Builder(this, CHANNEL_ID) else Notification.Builder(this)
        return builder.setContentTitle("TIEX’S FISH HUNTER AI")
            .setContentText("Pengamatan layar DEMO sedang aktif")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        isRunning = false
        mainHandler.removeCallbacks(frameTicker)
        try { overlay?.let { windowManager?.removeView(it) } } catch (_: Exception) {}
        overlay = null
        bubbleLabel = null
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.setOnImageAvailableListener(null, null)
        imageReader?.close()
        imageReader = null
        captureThread?.quitSafely()
        captureThread = null
        captureHandler = null
        projection?.stop()
        projection = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}