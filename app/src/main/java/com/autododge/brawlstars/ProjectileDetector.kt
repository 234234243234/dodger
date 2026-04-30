package com.autododge.brawlstars

import android.graphics.Bitmap
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

class ProjectileDetector {
    /**
     * Mutable projectile representation to support object pooling.
     * Coordinates are in screen pixels of the downscaled capture.
     */
    class Projectile internal constructor() {
        var x: Float = 0f
        var y: Float = 0f
        var vx: Float = 0f
        var vy: Float = 0f
        var size: Float = 0f
        var confidence: Float = 0f
    }

    companion object {
        private const val MAX_PROJECTILES = 64
        private const val MAX_CONTOURS = 256

        // Enemy projectile hue ranges in OpenCV HSV (H: 0-179).
        private const val H1_LOW = 0.0
        private const val H1_HIGH = 10.0
        private const val H2_LOW = 160.0
        private const val H2_HIGH = 179.0

        private const val S_MIN = 150.0
        private const val V_MIN = 150.0

        private const val MIN_AREA = 12.0
        private const val MAX_AREA = 1200.0

        private const val MATCH_DIST_PX = 40f
    }

    // Pre-allocated OpenCV Mats (no per-frame allocations in the vision loop).
    private val rgba = Mat()
    private val bgr = Mat()
    private val hsv = Mat()
    private val mask1 = Mat()
    private val mask2 = Mat()
    private val mask = Mat()
    private val hierarchy = Mat()
    private val morphKernel = Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE, Size(3.0, 3.0))

    // Scalars for inRange.
    private val lowerRed1 = Scalar(H1_LOW, S_MIN, V_MIN)
    private val upperRed1 = Scalar(H1_HIGH, 255.0, 255.0)
    private val lowerRed2 = Scalar(H2_LOW, S_MIN, V_MIN)
    private val upperRed2 = Scalar(H2_HIGH, 255.0, 255.0)

    // Contours container (reused each frame).
    private val contours: ArrayList<MatOfPoint> = ArrayList(MAX_CONTOURS)

    // Projectile pooling.
    private val projectilePool: Array<Projectile> = Array(MAX_PROJECTILES) { Projectile() }
    private val projectilesOut: ArrayList<Projectile> = ArrayList(MAX_PROJECTILES)

    // Previous frame projectile state for velocity estimates.
    private val prevX: FloatArray = FloatArray(MAX_PROJECTILES)
    private val prevY: FloatArray = FloatArray(MAX_PROJECTILES)
    private var prevCount: Int = 0

    // Scratch for reading contour points without allocations.
    private val pointBuf = DoubleArray(2)

    init {
        // Prefer the standard OpenCV Android loader when using the Maven artifact.
        OpenCVLoader.initDebug()
    }

    fun detectProjectiles(bitmap: Bitmap): List<Projectile> {
        // Ensure output list is reused.
        projectilesOut.clear()

        // Convert to Mat (OpenCV expects RGBA from Android bitmaps).
        Utils.bitmapToMat(bitmap, rgba)

        // Convert to BGR then HSV.
        Imgproc.cvtColor(rgba, bgr, Imgproc.COLOR_RGBA2BGR)
        Imgproc.cvtColor(bgr, hsv, Imgproc.COLOR_BGR2HSV)

        // HSV masking for red/orange projectiles.
        Core.inRange(hsv, lowerRed1, upperRed1, mask1)
        Core.inRange(hsv, lowerRed2, upperRed2, mask2)
        Core.bitwise_or(mask1, mask2, mask)

        // Clean up small noise.
        Imgproc.morphologyEx(mask, mask, Imgproc.MORPH_OPEN, morphKernel)
        Imgproc.morphologyEx(mask, mask, Imgproc.MORPH_DILATE, morphKernel)

        // Contour extraction.
        contours.clear()
        Imgproc.findContours(mask, contours, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)

        // Stash previous detections for velocity estimation.
        val oldCount = prevCount

        var outCount = 0
        for (i in 0 until contours.size) {
            if (outCount >= MAX_PROJECTILES) break

            val c = contours[i]
            val area = Imgproc.contourArea(c)
            if (area < MIN_AREA || area > MAX_AREA) continue

            // Compute a bounding box without allocating Rect/Point objects.
            val rows = c.rows()
            if (rows <= 0) continue

            var minX = Int.MAX_VALUE
            var minY = Int.MAX_VALUE
            var maxX = Int.MIN_VALUE
            var maxY = Int.MIN_VALUE
            for (r in 0 until rows) {
                c.get(r, 0, pointBuf)
                val x = pointBuf[0].toInt()
                val y = pointBuf[1].toInt()

                if (x < minX) minX = x
                if (y < minY) minY = y
                if (x > maxX) maxX = x
                if (y > maxY) maxY = y
            }

            val cx = (minX + maxX) * 0.5f
            val cy = (minY + maxY) * 0.5f

            val p = projectilePool[outCount]
            p.x = cx
            p.y = cy
            p.size = kotlin.math.sqrt(area).toFloat()
            p.confidence = 0.85f

            // Velocity estimate via nearest-neighbor match in the previous set.
            var bestIdx = -1
            var bestD2 = (MATCH_DIST_PX * MATCH_DIST_PX)
            for (j in 0 until oldCount) {
                val dx = cx - prevX[j]
                val dy = cy - prevY[j]
                val d2 = dx * dx + dy * dy
                if (d2 < bestD2) {
                    bestD2 = d2
                    bestIdx = j
                }
            }

            if (bestIdx >= 0) {
                p.vx = cx - prevX[bestIdx]
                p.vy = cy - prevY[bestIdx]
            } else {
                p.vx = 0f
                p.vy = 0f
            }

            projectilesOut.add(p)
            outCount++
        }

        // Update prev arrays (reuse storage).
        prevCount = outCount
        for (i in 0 until outCount) {
            val p = projectilePool[i]
            prevX[i] = p.x
            prevY[i] = p.y
        }

        return projectilesOut
    }
}
