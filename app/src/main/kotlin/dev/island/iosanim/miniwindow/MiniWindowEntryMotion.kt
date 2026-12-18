package dev.island.iosanim.miniwindow

import dev.island.iosanim.anim.RateCurve
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

internal object MiniWindowEntryMotion {
    // Use the desktop flight's duration, spring and contact phase.
    const val FLIGHT_MS = 333
    const val CONTACT = .88f
    const val FADE_START = .74f
    const val FADE_END = .96f
    private const val DAMPING = .489
    private const val RESPONSE_SECONDS = .560
    private val contactSpring = spring(CONTACT)

    data class Frame(val x: Float, val y: Float, val width: Float, val height: Float, val radius: Float) {
        val valid: Boolean
            get() = x.isFinite() && y.isFinite() && width > 0f && height > 0f &&
                width.isFinite() && height.isFinite() && radius.isFinite()
    }

    data class Velocity(val x: Float, val y: Float) {
        companion object { val REST = Velocity(0f, 0f) }
    }

    data class GenieWarp(
        val active: Boolean,
        val topY: Float,
        val botY: Float,
        val topCenterX: Float,
        val topWidth: Float,
        val botCenterX: Float,
        val botWidth: Float,
        val radius: Float,
        val alpha: Float,
        val cropTop: Float,
        val cropH: Float,
    )

    data class SuctionResult(
        val frame: Frame,
        val appAlpha: Float,
        val islandAlpha: Float,
        val genie: GenieWarp,
    )

    fun frame(start: Frame, target: Frame, phase: Float, durationMs: Float = FLIGHT_MS.toFloat(),
              release: Velocity = Velocity.REST): Frame {
        if (phase <= 0f) return start
        if (phase >= 1f) return target
        val travel = smooth(.04f, CONTACT, phase)
        val time = (phase / CONTACT).coerceAtMost(1f)
        val carry = time * (1f - time) * (1f - time)
        val secondsToContact = durationMs * CONTACT / 1000f
        val horizontalLimit = start.width * .6f
        val horizontalTangent = (release.x * secondsToContact).coerceIn(-horizontalLimit, horizontalLimit)
        val upDistance = (start.y - target.y).coerceAtLeast(0f)
        // The bounded Hermite tangent keeps ascent monotonic even for a very fast release.
        val verticalTangent = (release.y * secondsToContact).coerceIn(-2.7f * upDistance, 0f)
        // Let the window arc toward the island as it rises, with no overshoot at contact.
        val x = mix(start.x, target.x, travel + .72f * travel * (1f - travel)) + horizontalTangent * carry
        val verticalTravel = if (verticalTangent == 0f) travel else smooth(0f, 1f, time)
        val y = mix(start.y, target.y, verticalTravel) + verticalTangent * carry
        val landingScale = (minOf(target.width / start.width, target.height / start.height) * .86f)
            .coerceIn(.01f, 1f)
        val zoom = (spring(phase.coerceAtMost(CONTACT)) / contactSpring).toFloat().coerceIn(0f, 1f)
        val scale = mix(1f, landingScale, zoom)
        // Only the hidden tail converges to the system's crop and corner radius.
        val morph = smooth(FADE_END, 1f, phase)
        return Frame(
            x, y, mix(start.width * scale, target.width, morph),
            mix(start.height * scale, target.height, morph),
            mix(start.radius * scale, target.radius, morph),
        )
    }

    /**
     * Mirrors the full-screen app suction curve (`Motion::appAt` + `GenieRenderer`):
     * squeezes width inside the emerging capsule before contact, keeps the top edge
     * bounded above `holeTop` (never overshooting off-screen), and shapes an S-curve
     * Genie funnel when `cardTilt` is enabled.
     */
    fun suctionFrame(
        start: Frame,
        target: Frame,
        phase: Float,
        screenWidth: Float,
        durationMs: Float = FLIGHT_MS.toFloat(),
        release: Velocity = Velocity.REST,
        cardTilt: Boolean = false,
        rateCurve: RateCurve? = null,
    ): SuctionResult {
        val clampedPhase = phase.coerceIn(0f, 1f)
        val u = (rateCurve?.at(clampedPhase) ?: clampedPhase).coerceIn(0f, 1f)
        // Match the non-tilted full-screen app-to-island suction: keep exact aspect ratio
        // throughout the visible flight so HyperOS freeform never pads blank space below,
        // and converge cleanly inside the camera cutout before handoff.
        val suctionH = minOf(target.height * .85f, start.height).coerceAtLeast(8f)
        val endScale = (suctionH / maxOf(start.height, 1f)).coerceIn(.02f, 1f)
        val suctionW = (start.width * endScale).coerceAtLeast(8f)
        val targetTop = target.y - target.height * .5f
        val maxHoleTop = targetTop + (target.height - suctionH).coerceAtLeast(0f)
        val holeTop = (target.y - suctionH * .5f).coerceIn(targetTop, maxHoleTop)
        val startTop = start.y - start.height * .5f

        if (u <= 0f) {
            return SuctionResult(
                frame = start,
                appAlpha = 1f,
                islandAlpha = 0f,
                genie = GenieWarp(false, startTop, startTop + start.height, start.x, start.width, start.x, start.width, start.radius, 1f, 0f, 1f),
            )
        }
        if (u >= 1f) {
            val endFrame = Frame(target.x, holeTop + suctionH * .5f, suctionW, suctionH, minOf(suctionW, suctionH) * .5f)
            return SuctionResult(
                frame = endFrame,
                appAlpha = 0f,
                islandAlpha = 1f,
                genie = GenieWarp(false, holeTop, holeTop + suctionH, target.x, suctionW, target.x, suctionW, minOf(suctionW, suctionH) * .5f, 0f, 1f, .001f),
            )
        }

        val secondsToContact = durationMs * CONTACT / 1000f
        val t = (u / CONTACT).coerceIn(0f, 1f)
        val carry = t * (1f - t) * (1f - t)

        // Smooth monotonic ease-out shrink matching iOS non-tilted close suction (no overshoot stall).
        val scaleProg = 1f - (1f - t).pow(2.35f)
        val scale = mix(1f, endScale, scaleProg)
        val width = start.width * scale
        val height = start.height * scale

        // Pull top edge cleanly into holeTop with bounded release velocity boost; never overshoot.
        val upDistance = (startTop - holeTop).coerceAtLeast(1f)
        val velocityBoost = ((-release.y * secondsToContact) / upDistance).coerceIn(0f, 1.1f) * carry
        val topProg = (1f - (1f - t).pow(2.0f) + velocityBoost * .30f).coerceIn(0f, 1f)
        val top = mix(startTop, holeTop, topProg)
        val centerY = top + height * .5f

        // Smooth horizontal arc into target.x carrying horizontal release momentum.
        val horizontalLimit = start.width * .50f
        val horizontalTangent = (release.x * secondsToContact).coerceIn(-horizontalLimit, horizontalLimit)
        val xTravel = smooth(0f, .76f, u)
        val centerX = mix(start.x, target.x, xTravel + .35f * xTravel * (1f - xTravel)) +
            horizontalTangent * carry * (1f - smooth(.45f, .90f, u))

        // Keep crisp card corners during flight and round into a capsule only inside the cutout.
        val shortSide = minOf(width, height)
        val initialRatio = start.radius / maxOf(1f, minOf(start.width, start.height))
        val cardRatio = mix(initialRatio, .22f, smooth(0f, .58f, u))
        val tucked = smooth(.68f, .92f, u)
        val radius = shortSide * mix(minOf(.5f, cardRatio), .5f, tucked)

        val appAlpha = 1f - smooth(FADE_START, FADE_END, u)
        val islandAlpha = smooth(CONTACT, 1f, u)

        val morph = smooth(FADE_END, 1f, u)
        val outFrame = Frame(
            mix(centerX, target.x, morph),
            mix(centerY, target.y, morph),
            mix(width, target.width, morph),
            mix(height, target.height, morph),
            mix(radius, target.radius, morph),
        )
        return SuctionResult(
            frame = outFrame,
            appAlpha = appAlpha,
            islandAlpha = islandAlpha,
            genie = GenieWarp(
                active = false,
                topY = top,
                botY = top + height,
                topCenterX = centerX,
                topWidth = width,
                botCenterX = centerX,
                botWidth = width,
                radius = radius,
                alpha = appAlpha,
                cropTop = 0f,
                cropH = 1f,
            ),
        )
    }

    fun appOpacity(phase: Float): Float = 1f - smooth(.79f, FADE_END, phase)

    fun islandOpacity(phase: Float): Float = smooth(CONTACT, 1f, phase)

    private fun spring(phase: Float): Double {
        val time = 2.0 * Math.PI * phase * FLIGHT_MS / (1000.0 * RESPONSE_SECONDS)
        val frequency = sqrt(1.0 - DAMPING * DAMPING)
        return 1.0 - exp(-DAMPING * time) *
            (cos(frequency * time) + DAMPING * sin(frequency * time) / frequency)
    }

    private fun mix(start: Float, end: Float, fraction: Float): Float = start + (end - start) * fraction

    private fun smooth(start: Float, end: Float, phase: Float): Float {
        val t = ((phase - start) / (end - start)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    fun displayBlurPx(progress: Float, intensity: Int, screenWidth: Int): Float {
        if (!progress.isFinite() || progress >= 1f || intensity <= 0 || screenWidth <= 0) return 0f
        val phase = progress.coerceAtLeast(0f)
        val focus = smooth(0f, .22f, phase) * (1f - smooth(.28f, 1f, phase))
        val px = (7.5f / 590f) * (1.73205f / .668f) * screenWidth * (intensity / 100f) * focus
        return px.coerceIn(0f, 96f)
    }

    fun blurRadius(progress: Float, intensity: Int, screenWidth: Int, surfaceScale: Float): Int {
        if (!progress.isFinite() || progress >= 1f || intensity <= 0 || !surfaceScale.isFinite() ||
            surfaceScale <= 0f || screenWidth <= 0
        ) return 0
        val phase = progress.coerceAtLeast(0f)
        val focus = smooth(0f, .22f, phase) * (1f - smooth(.28f, 1f, phase))
        val displayRadius = (7.5f / 590f) * (1.73205f / .668f) * screenWidth * (intensity / 100f) * focus
        // MIUI takes self-blur in the leash's source pixels.
        return (displayRadius / surfaceScale.coerceAtLeast(.15f)).roundToInt().coerceIn(0, 150)
    }
}
