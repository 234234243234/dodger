package com.autododge.brawlstars.utils

import android.accessibilityservice.GestureDescription
import android.graphics.Path

/** Utility helpers for building accessibility gestures. */
object GestureUtils {
    // Fastest practical swipe duration for joystick snaps.
    const val FAST_SWIPE_DURATION_MS: Long = 1L

    fun createGesture(path: Path, startTimeMs: Long, durationMs: Long): GestureDescription {
        val builder = GestureDescription.Builder()
        val stroke = GestureDescription.StrokeDescription(path, startTimeMs, durationMs)
        return builder.addStroke(stroke).build()
    }

    fun createSwipeGesture(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long = FAST_SWIPE_DURATION_MS,
    ): GestureDescription {
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }

        return createGesture(path, 0L, durationMs)
    }

    fun createTapGesture(x: Float, y: Float, durationMs: Long = 50L): GestureDescription {
        val path = Path().apply {
            moveTo(x, y)
            lineTo(x, y)
        }
        return createGesture(path, 0L, durationMs)
    }
}
