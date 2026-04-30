package com.autododge.brawlstars

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class DodgeController(private val accessibilityService: AutoDodgeService?) {
    companion object {
        private const val DODGE_DISTANCE = 200f
        private const val PLAYER_RADIUS_PX = 50
        private const val COOLDOWN_TIME_MS = 250L
    }

    private var lastDodgeTimeMs = 0L

    fun calculateAndExecuteDodge(
        projectiles: List<ProjectileDetector.Projectile>,
        screenWidth: Int,
        screenHeight: Int,
    ) {
        val service = accessibilityService ?: return
        if (projectiles.isEmpty()) return

        val nowMs = System.currentTimeMillis()
        if (nowMs - lastDodgeTimeMs < COOLDOWN_TIME_MS) return

        val playerX = screenWidth * 0.5f
        val playerY = screenHeight * 0.75f

        var urgent: ProjectileDetector.Projectile? = null
        var urgentTtc = Float.MAX_VALUE

        for (p in projectiles) {
            if (!isThreatening(p, playerX, playerY)) continue
            val ttc = timeToClosestApproach(p, playerX, playerY)
            if (ttc < urgentTtc) {
                urgentTtc = ttc
                urgent = p
            }
        }

        val threat = urgent ?: return

        val threatAngle = atan2(threat.vy, threat.vx)
        val left = threatAngle + Math.PI.toFloat() / 2f
        val right = threatAngle - Math.PI.toFloat() / 2f

        val leftScore = dodgeSafetyScore(left, projectiles, playerX, playerY, screenWidth, screenHeight)
        val rightScore = dodgeSafetyScore(right, projectiles, playerX, playerY, screenWidth, screenHeight)

        val best = if (leftScore >= rightScore) left else right
        val degrees = Math.toDegrees(best.toDouble()).toFloat()
        val normalized = ((degrees + 360f) % 360f)

        service.executeDodge(normalized, DODGE_DISTANCE, screenWidth, screenHeight)
        lastDodgeTimeMs = nowMs
    }

    private fun isThreatening(p: ProjectileDetector.Projectile, playerX: Float, playerY: Float): Boolean {
        // If we don't have a motion estimate, treat it as non-threatening.
        if (p.vx == 0f && p.vy == 0f) return false

        val dirX = playerX - p.x
        val dirY = playerY - p.y
        val dot = p.vx * dirX + p.vy * dirY
        return dot > 0f
    }

    private fun timeToClosestApproach(p: ProjectileDetector.Projectile, playerX: Float, playerY: Float): Float {
        // This is in "frames" (since vx/vy are frame-to-frame deltas), which is good enough
        // for prioritizing threats.
        val relX = playerX - p.x
        val relY = playerY - p.y
        val v2 = p.vx * p.vx + p.vy * p.vy
        if (v2 <= 1e-3f) return Float.MAX_VALUE
        val t = (relX * p.vx + relY * p.vy) / v2
        return if (t < 0f) Float.MAX_VALUE else t
    }

    private fun dodgeSafetyScore(
        dodgeAngleRad: Float,
        threats: List<ProjectileDetector.Projectile>,
        playerX: Float,
        playerY: Float,
        screenWidth: Int,
        screenHeight: Int,
    ): Float {
        val dodgeX = playerX + DODGE_DISTANCE * cos(dodgeAngleRad)
        val dodgeY = playerY - DODGE_DISTANCE * sin(dodgeAngleRad)

        if (dodgeX < PLAYER_RADIUS_PX || dodgeX > screenWidth - PLAYER_RADIUS_PX) return 0f
        if (dodgeY < PLAYER_RADIUS_PX || dodgeY > screenHeight - PLAYER_RADIUS_PX) return 0f

        var score = 100f
        for (t in threats) {
            if (t.vx == 0f && t.vy == 0f) continue

            // Predict ~1 frame ahead (our gesture duration is ~1ms, but frame capture is ~30 FPS).
            val predX = t.x + t.vx
            val predY = t.y + t.vy

            val dx = dodgeX - predX
            val dy = dodgeY - predY
            val dist = sqrt(dx * dx + dy * dy)

            val dangerRadius = PLAYER_RADIUS_PX + t.size
            if (dist < dangerRadius) {
                score -= 50f
            } else if (dist < dangerRadius * 3f) {
                score -= 30f * (dangerRadius * 3f - dist) / (dangerRadius * 2f)
            }
        }

        return if (score < 0f) 0f else score
    }
}
