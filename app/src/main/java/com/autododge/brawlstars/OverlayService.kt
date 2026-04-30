package com.autododge.brawlstars

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.Switch
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.autododge.brawlstars.utils.ScreenCaptureManager

class OverlayService : Service() {
    companion object {
        private const val NOTIFICATION_ID = 1
        private const val CHANNEL_ID = "AutoDodgeChannel"
        private const val SCREEN_CAPTURE_FPS = 30L
    }

    private lateinit var windowManager: WindowManager
    private lateinit var overlayView: View
    private lateinit var projectileDetector: ProjectileDetector
    private lateinit var dodgeController: DodgeController
    private lateinit var screenCaptureManager: ScreenCaptureManager

    private val handler = Handler(Looper.getMainLooper())
    private var isServiceRunning = false
    private var isAutoDodgeEnabled = false

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, createNotification())

        projectileDetector = ProjectileDetector()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        initOverlay()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent != null) {
            val resultCode = intent.getIntExtra("resultCode", 0)
            val data = intent.getParcelableExtra<Intent>("data")

            if (resultCode != 0 && data != null) {
                val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                val projection = mpm.getMediaProjection(resultCode, data)
                if (projection != null) {
                    setupScreenCapture(projection)
                }
            }
        }

        return START_STICKY
    }

    private fun setupScreenCapture(mediaProjection: MediaProjection) {
        screenCaptureManager = ScreenCaptureManager(this, mediaProjection)
        dodgeController = DodgeController(AutoDodgeService.getInstance())
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Auto Dodge Service",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Notification for Auto Dodge Service"
        }

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(channel)
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Auto Dodge")
            .setContentText("Auto Dodge service is running")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun initOverlay() {
        val inflater = getSystemService(Context.LAYOUT_INFLATER_SERVICE) as LayoutInflater
        overlayView = inflater.inflate(R.layout.overlay_controls, null)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
        }

        overlayView.findViewById<Button>(R.id.closeButton).setOnClickListener { stopSelf() }

        overlayView.findViewById<Switch>(R.id.autoDodgeSwitch)
            .setOnCheckedChangeListener { _, isChecked ->
                isAutoDodgeEnabled = isChecked
                if (isChecked && !isServiceRunning) startScreenCaptureLoop()
                Toast.makeText(
                    this,
                    if (isChecked) "Auto dodge enabled" else "Auto dodge disabled",
                    Toast.LENGTH_SHORT
                ).show()
            }

        windowManager.addView(overlayView, params)
    }

    private fun startScreenCaptureLoop() {
        if (!::screenCaptureManager.isInitialized) {
            Toast.makeText(this, "Screen capture not initialized", Toast.LENGTH_SHORT).show()
            return
        }

        isServiceRunning = true
        val frameIntervalMs = 1000L / SCREEN_CAPTURE_FPS

        val captureRunnable = object : Runnable {
            override fun run() {
                if (!isServiceRunning) return

                if (isAutoDodgeEnabled) {
                    screenCaptureManager.captureScreen { bitmap ->
                        processFrame(bitmap)
                    }
                }

                handler.postDelayed(this, frameIntervalMs)
            }
        }

        handler.post(captureRunnable)
    }

    private fun processFrame(bitmap: Bitmap) {
        val projectiles = projectileDetector.detectProjectiles(bitmap)
        if (projectiles.isEmpty()) return

        dodgeController.calculateAndExecuteDodge(projectiles, bitmap.width, bitmap.height)
    }

    override fun onDestroy() {
        isServiceRunning = false
        isAutoDodgeEnabled = false

        if (::windowManager.isInitialized && overlayView.isAttachedToWindow) {
            windowManager.removeView(overlayView)
        }

        if (::screenCaptureManager.isInitialized) {
            screenCaptureManager.release()
        }

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
