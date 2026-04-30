package com.autododge.brawlstars

import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    companion object {
        private const val REQUEST_MEDIA_PROJECTION = 100
        private const val REQUEST_OVERLAY_PERMISSION = 101
        private const val REQUEST_ACCESSIBILITY_SETTINGS = 102
    }

    private lateinit var startServiceButton: Button
    private lateinit var permissionStatusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        startServiceButton = findViewById(R.id.startServiceButton)
        permissionStatusText = findViewById(R.id.permissionStatusText)

        startServiceButton.setOnClickListener { checkAndRequestPermissions() }
        updatePermissionStatus()
    }

    override fun onResume() {
        super.onResume()
        updatePermissionStatus()
    }

    private fun updatePermissionStatus() {
        val canDrawOverlays = Settings.canDrawOverlays(this)
        val accessibilityEnabled = isAccessibilityServiceEnabled()

        val overlayStatus = if (canDrawOverlays) "OK" else "MISSING"
        val accessibilityStatus = if (accessibilityEnabled) "OK" else "MISSING"

        permissionStatusText.text = "Overlay permission: $overlayStatus\nAccessibility permission: $accessibilityStatus"
        startServiceButton.isEnabled = canDrawOverlays && accessibilityEnabled
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val accessibilityEnabled = try {
            Settings.Secure.getInt(contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED)
        } catch (_: Settings.SettingNotFoundException) {
            0
        }

        if (accessibilityEnabled != 1) return false

        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        return enabledServices.contains("$packageName/$packageName.AutoDodgeService")
    }

    private fun checkAndRequestPermissions() {
        if (!Settings.canDrawOverlays(this)) {
            requestOverlayPermission()
            return
        }

        if (!isAccessibilityServiceEnabled()) {
            requestAccessibilityPermission()
            return
        }

        requestScreenCapturePermission()
    }

    private fun requestOverlayPermission() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivityForResult(intent, REQUEST_OVERLAY_PERMISSION)
        Toast.makeText(this, "Grant overlay permission", Toast.LENGTH_LONG).show()
    }

    private fun requestAccessibilityPermission() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        startActivityForResult(intent, REQUEST_ACCESSIBILITY_SETTINGS)
        Toast.makeText(this, "Enable AutoDodge accessibility service", Toast.LENGTH_LONG).show()
    }

    private fun requestScreenCapturePermission() {
        val mpm = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(mpm.createScreenCaptureIntent(), REQUEST_MEDIA_PROJECTION)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        when (requestCode) {
            REQUEST_MEDIA_PROJECTION -> {
                if (resultCode == RESULT_OK && data != null) {
                    startOverlayService(data)
                } else {
                    Toast.makeText(this, "Screen capture permission denied", Toast.LENGTH_SHORT).show()
                }
            }

            REQUEST_OVERLAY_PERMISSION, REQUEST_ACCESSIBILITY_SETTINGS -> updatePermissionStatus()
        }
    }

    private fun startOverlayService(screenCaptureIntent: Intent) {
        val intent = Intent(this, OverlayService::class.java).apply {
            putExtra("resultCode", RESULT_OK)
            putExtra("data", screenCaptureIntent)
        }
        ContextCompat.startForegroundService(this, intent)
        Toast.makeText(this, "Auto Dodge service started", Toast.LENGTH_SHORT).show()
        moveTaskToBack(true)
    }
}
