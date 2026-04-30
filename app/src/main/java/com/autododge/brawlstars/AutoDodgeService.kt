package com.autododge.brawlstars

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import com.autododge.brawlstars.utils.GestureUtils

class AutoDodgeService : AccessibilityService() {
    companion object {
        private var instance: AutoDodgeService? = null

        fun getInstance(): AutoDodgeService? = instance
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        mainHandler.post {
            Toast.makeText(this, "Auto Dodge accessibility connected", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Not used.
    }

    override fun onInterrupt() {
        // Not used.
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    /**
     * Executes a dodge movement in the specified direction.
     *
     * @param direction Degrees (0-360). 0 is right, 90 is up.
     */
    fun executeDodge(direction: Float, distance: Float, screenWidth: Int, screenHeight: Int) {
        val centerX = screenWidth / 2f
        val centerY = screenHeight * 0.75f

        val angleRadians = Math.toRadians(direction.toDouble())
        val endX = centerX + (Math.cos(angleRadians) * distance).toFloat()
        val endY = centerY - (Math.sin(angleRadians) * distance).toFloat()

        val path = Path().apply {
            moveTo(centerX, centerY)
            lineTo(endX, endY)
        }

        // Minimum duration the framework will accept for a swipe-like gesture.
        val gesture = GestureUtils.createGesture(path, 0, 1L)
        dispatchGesture(gesture, null, null)
    }

    fun executeTap(x: Float, y: Float) {
        val path = Path().apply {
            moveTo(x, y)
            lineTo(x, y)
        }
        val gesture = GestureUtils.createGesture(path, 0, 50L)
        dispatchGesture(gesture, null, null)
    }
}
