package com.autododge.brawlstars.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.WindowManager

class ScreenCaptureManager(
    private val context: Context,
    private val mediaProjection: MediaProjection,
) {
    companion object {
        private const val VIRTUAL_DISPLAY_NAME = "auto_dodge_screen_capture"
        private const val DOWNSCALE = 3
    }

    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private val handler = Handler(Looper.getMainLooper())

    private var captureWidth = 0
    private var captureHeight = 0
    private var screenDensity = 0

    init {
        setupScreenMetrics()
        setupImageReader()
        createVirtualDisplay()
    }

    private fun setupScreenMetrics() {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val metrics = DisplayMetrics()

        @Suppress("DEPRECATION")
        wm.defaultDisplay.getMetrics(metrics)

        captureWidth = metrics.widthPixels / DOWNSCALE
        captureHeight = metrics.heightPixels / DOWNSCALE
        screenDensity = metrics.densityDpi
    }

    private fun setupImageReader() {
        imageReader = ImageReader.newInstance(
            captureWidth,
            captureHeight,
            PixelFormat.RGBA_8888,
            2,
        )
    }

    private fun createVirtualDisplay() {
        virtualDisplay = mediaProjection.createVirtualDisplay(
            VIRTUAL_DISPLAY_NAME,
            captureWidth,
            captureHeight,
            screenDensity,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface,
            null,
            handler,
        )
    }

    fun captureScreen(callback: (Bitmap) -> Unit) {
        try {
            val reader = imageReader ?: return
            val image = reader.acquireLatestImage() ?: return
            try {
                callback(imageToBitmap(image))
            } finally {
                image.close()
            }
        } catch (_: Throwable) {
            // Screen capture can fail transiently if projection is revoked.
        }
    }

    private fun imageToBitmap(image: Image): Bitmap {
        val width = image.width
        val height = image.height

        val plane = image.planes[0]
        val buffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * width

        // The buffer may include row padding; create a bitmap that matches the buffer's row stride.
        val paddedBitmap = Bitmap.createBitmap(
            width + rowPadding / pixelStride,
            height,
            Bitmap.Config.ARGB_8888,
        )
        paddedBitmap.copyPixelsFromBuffer(buffer)

        // Crop back to the real frame size.
        return Bitmap.createBitmap(paddedBitmap, 0, 0, width, height)
    }

    fun release() {
        virtualDisplay?.release()
        imageReader?.close()
        mediaProjection.stop()
    }

    fun getScreenWidth(): Int = captureWidth * DOWNSCALE
    fun getScreenHeight(): Int = captureHeight * DOWNSCALE
}
