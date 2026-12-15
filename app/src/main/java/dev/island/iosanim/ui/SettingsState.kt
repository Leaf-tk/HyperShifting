package dev.island.iosanim.ui

import android.content.SharedPreferences
import dev.island.iosanim.anim.IosProfile
import dev.island.iosanim.config.IslandPrefs
import java.util.Locale
import kotlin.math.roundToInt

/** Connection to the LSPosed manager service that owns the remote preferences. */
internal sealed interface ServiceStatus {
    data object Disconnected : ServiceStatus

    data class Connected(val frameworkName: String, val frameworkVersion: String) : ServiceStatus {
        val displayName: String
            get() = listOf(frameworkName, frameworkVersion)
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .ifBlank { "LSPosed" }
    }

    data object Unavailable : ServiceStatus
}

/**
 * Immutable snapshot of the remote preference group. Missing, mistyped or out-of-range
 * values fall back to the same defaults the hooks use.
 */
internal data class SettingsSnapshot(
    val enabled: Boolean,
    val profile: Int,
    val miniWindowEnabled: Boolean,
    val miniWindowSpeed: Float,
    val desktopDurationScale: Float,
    val islandDurationScale: Float,
    val seedPositionPercent: Float,
    val handoffOffsetMs: Float,
    val islandHorizontalFollow: Boolean,
    val initialBlur: Float,
    val targetMode: Int,
    val pillWidthDp: Float,
    val pillHeightDp: Float,
    val alphaMode: Int,
    val logging: Boolean,
) {
    /** True when the module is enabled and the selected curve supports the mini-window animation. */
    val miniWindowAvailable: Boolean
        get() = enabled && IslandPrefs.supportsMiniWindowProfile(profile)

    companion object {
        val Defaults: SettingsSnapshot by lazy {
            val profile = IosProfile.load()
            SettingsSnapshot(
                enabled = IslandPrefs.DEFAULT_ENABLED,
                profile = IslandPrefs.DEFAULT_PROFILE,
                miniWindowEnabled = IslandPrefs.DEFAULT_MINI_WINDOW_ENABLED,
                miniWindowSpeed = IslandPrefs.DEFAULT_MINI_WINDOW_SPEED,
                desktopDurationScale = IslandPrefs.DEFAULT_DURATION_SCALE,
                islandDurationScale = IslandPrefs.DEFAULT_DURATION_SCALE,
                seedPositionPercent = IslandPrefs.DEFAULT_SEED_POSITION_PERCENT.toFloat(),
                handoffOffsetMs = IslandPrefs.DEFAULT_HANDOFF_OFFSET_MS.toFloat(),
                islandHorizontalFollow = IslandPrefs.DEFAULT_ISLAND_HORIZONTAL_FOLLOW,
                initialBlur = IslandPrefs.DEFAULT_INITIAL_BLUR,
                targetMode = IslandPrefs.DEFAULT_TARGET_MODE,
                pillWidthDp = profile.pillWidthDp,
                pillHeightDp = profile.pillHeightDp,
                alphaMode = IslandPrefs.DEFAULT_ALPHA_MODE,
                logging = IslandPrefs.DEFAULT_LOGGING,
            )
        }

        fun from(preferences: SharedPreferences?): SettingsSnapshot {
            if (preferences == null) return Defaults
            val values = try {
                preferences.all
            } catch (_: RuntimeException) {
                return Defaults
            }
            return fromValues(values)
        }

        /** Maps raw preference entries while rejecting wrong types and out-of-range values. */
        internal fun fromValues(values: Map<String, *>): SettingsSnapshot {
            val defaults = Defaults
            return SettingsSnapshot(
                enabled = values[IslandPrefs.KEY_ENABLED] as? Boolean ?: defaults.enabled,
                profile = (values[IslandPrefs.KEY_PROFILE] as? Int)
                    ?.takeIf { it in SettingsSpec.ProfileLabels.indices } ?: defaults.profile,
                miniWindowEnabled = values[IslandPrefs.KEY_MINI_WINDOW_ENABLED] as? Boolean
                    ?: defaults.miniWindowEnabled,
                miniWindowSpeed = (values[IslandPrefs.KEY_MINI_WINDOW_SPEED] as? Float)
                    ?.takeIf { it.isFinite() && it in SettingsSpec.MiniWindowSpeedRange }
                    ?: defaults.miniWindowSpeed,
                desktopDurationScale = (values[IslandPrefs.KEY_DESKTOP_DURATION_SCALE] as? Float)
                    ?.takeIf { it.isFinite() && it in SettingsSpec.DurationRange }
                    ?: defaults.desktopDurationScale,
                islandDurationScale = (values[IslandPrefs.KEY_ISLAND_DURATION_SCALE] as? Float)
                    ?.takeIf { it.isFinite() && it in SettingsSpec.DurationRange }
                    ?: defaults.islandDurationScale,
                seedPositionPercent = (values[IslandPrefs.KEY_SEED_POSITION_PERCENT] as? Float)
                    ?.takeIf { it.isFinite() && it in SettingsSpec.SeedPositionRange }
                    ?: defaults.seedPositionPercent,
                handoffOffsetMs = (values[IslandPrefs.KEY_HANDOFF_OFFSET_MS] as? Float)
                    ?.takeIf { it.isFinite() && it in SettingsSpec.HandoffOffsetRange }
                    ?: defaults.handoffOffsetMs,
                islandHorizontalFollow = values[IslandPrefs.KEY_ISLAND_HORIZONTAL_FOLLOW] as? Boolean
                    ?: defaults.islandHorizontalFollow,
                initialBlur = (values[IslandPrefs.KEY_INITIAL_BLUR] as? Float)
                    ?.takeIf { it.isFinite() && it in SettingsSpec.BlurRange }
                    ?: defaults.initialBlur,
                targetMode = (values[IslandPrefs.KEY_TARGET_MODE] as? Int)
                    ?.takeIf { it in SettingsSpec.TargetLabels.indices } ?: defaults.targetMode,
                pillWidthDp = (values[IslandPrefs.KEY_PILL_WIDTH_DP] as? Float)
                    ?.takeIf { it.isFinite() && it in SettingsSpec.PillWidthRange }
                    ?: defaults.pillWidthDp,
                pillHeightDp = (values[IslandPrefs.KEY_PILL_HEIGHT_DP] as? Float)
                    ?.takeIf { it.isFinite() && it in SettingsSpec.PillHeightRange }
                    ?: defaults.pillHeightDp,
                alphaMode = (values[IslandPrefs.KEY_ALPHA_MODE] as? Int)
                    ?.takeIf { it in SettingsSpec.AlphaLabels.indices } ?: defaults.alphaMode,
                logging = values[IslandPrefs.KEY_LOGGING] as? Boolean ?: defaults.logging,
            )
        }
    }
}

/** Option labels, ranges and slider grids shared by the state and the settings UI. */
internal object SettingsSpec {
    val ProfileLabels = listOf("iOS 实测曲线", "iOS 弹簧拟合", "HyperOS 原生")
    val TargetLabels = listOf("iOS 胶囊", "HyperOS 原生")
    val AlphaLabels = listOf("iOS（收拢末段再淡出）", "HyperOS 原生")

    val DurationRange = 0.5f..2f
    const val DurationStep = 0.05f

    /** Miuix steps are the intermediate ticks; 29 ticks split the range into 30 intervals. */
    const val DurationSteps = 29

    /** Speed multiplier for the mini-window entry; larger is faster. */
    val MiniWindowSpeedRange =
        IslandPrefs.MIN_MINI_WINDOW_SPEED..IslandPrefs.MAX_MINI_WINDOW_SPEED
    const val MiniWindowSpeedStep = 0.05f
    const val MiniWindowSpeedSteps = 29

    val BlurRange = 0f..IslandPrefs.MAX_INITIAL_BLUR
    const val BlurStep = 5f
    const val BlurSteps = 39

    val PillWidthRange = 60f..220f
    const val PillWidthSteps = 159
    val PillHeightRange = 20f..80f
    const val PillHeightSteps = 59

    val SeedPositionRange =
        IslandPrefs.MIN_SEED_POSITION_PERCENT.toFloat()..IslandPrefs.MAX_SEED_POSITION_PERCENT.toFloat()
    const val SeedPositionStep = 5f
    const val SeedPositionSteps = 15

    val HandoffOffsetRange = 0f..IslandPrefs.MAX_HANDOFF_OFFSET_MS.toFloat()
    const val HandoffOffsetStep = 5f
    const val HandoffOffsetSteps = 59

    fun snap(value: Float, range: ClosedFloatingPointRange<Float>, step: Float): Float {
        if (!value.isFinite()) return range.start
        val steps = ((value - range.start) / step).roundToInt()
        return (range.start + steps * step).coerceIn(range.start, range.endInclusive)
    }

    /** Formats a slider value without trailing zeroes, matching the old settings screen. */
    fun format(value: Float): String {
        var text = String.format(Locale.US, "%.2f", value)
        while ('.' in text && (text.endsWith("0") || text.endsWith("."))) {
            text = text.dropLast(1)
        }
        return text
    }
}
