package dev.island.iosanim.ui

import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.island.iosanim.ModuleApplication
import dev.island.iosanim.config.IslandPrefs
import io.github.libxposed.service.XposedService
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import kotlin.math.min

/**
 * Miuix settings screen for iOS Island Anim.
 *
 * Values are read from and written to the LSPosed remote preference group that the hooked
 * SystemUI and launcher read. Compose only observes an immutable snapshot; the Xposed service
 * listener and the SharedPreferences listener stay on the Activity and push updates into it.
 */
class SettingsActivity : ComponentActivity(), ModuleApplication.ServiceListener {

    private var snapshot by mutableStateOf(SettingsSnapshot.Defaults)
    private var status by mutableStateOf<ServiceStatus>(ServiceStatus.Disconnected)
    private var editable by mutableStateOf(false)

    private var preferences: SharedPreferences? = null
    private var boundService: XposedService? = null

    private val preferenceListener =
        SharedPreferences.OnSharedPreferenceChangeListener { source, _ ->
            runOnUiThread {
                if (source === preferences) {
                    snapshot = SettingsSnapshot.from(preferences)
                    editable = canEdit()
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeController = remember { ThemeController(ColorSchemeMode.System) }
            MiuixTheme(controller = themeController) {
                val actions = remember { createActions() }
                SettingsRoot(
                    snapshot = snapshot,
                    status = status,
                    editable = editable,
                    actions = actions,
                )
            }
        }
        ModuleApplication.addListener(this)
    }

    override fun onDestroy() {
        ModuleApplication.removeListener(this)
        unbindPreferences()
        super.onDestroy()
    }

    override fun onServiceChanged(service: XposedService?) {
        // A queued death notification can arrive after a replacement service has bound.
        if (service !== ModuleApplication.getService()) return
        unbindPreferences()
        if (service == null) {
            status = ServiceStatus.Disconnected
        } else {
            try {
                val remote = service.getRemotePreferences(IslandPrefs.GROUP)
                val name = service.getFrameworkName().orEmpty()
                val version = service.getFrameworkVersion().orEmpty()
                boundService = service
                preferences = remote
                remote.registerOnSharedPreferenceChangeListener(preferenceListener)
                status = ServiceStatus.Connected(name, version)
            } catch (_: XposedService.ServiceException) {
                unbindPreferences()
                status = ServiceStatus.Unavailable
            } catch (_: RuntimeException) {
                unbindPreferences()
                status = ServiceStatus.Unavailable
            }
        }
        snapshot = SettingsSnapshot.from(preferences)
        editable = canEdit()
    }

    private fun unbindPreferences() {
        preferences?.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        preferences = null
        boundService = null
    }

    private fun canEdit(): Boolean = preferences != null && boundService === ModuleApplication.getService()

    private fun createActions(): SettingsActions = SettingsActions(
        onEnabledChange = ::setEnabled,
        onProfileChange = ::setProfile,
        onMiniWindowChange = ::setMiniWindowEnabled,
        onMiniWindowSpeedChange = ::changeMiniWindowSpeed,
        onMiniWindowSpeedChangeFinished = ::finishMiniWindowSpeed,
        onIslandHorizontalFollowChange = ::setIslandHorizontalFollow,
        onDesktopDurationChange = ::changeDesktopDuration,
        onDesktopDurationChangeFinished = ::finishDesktopDuration,
        onIslandDurationChange = ::changeIslandDuration,
        onIslandDurationChangeFinished = ::finishIslandDuration,
        onSeedPositionChange = ::changeSeedPosition,
        onSeedPositionChangeFinished = ::finishSeedPosition,
        onHandoffOffsetChange = ::changeHandoffOffset,
        onHandoffOffsetChangeFinished = ::finishHandoffOffset,
        onBlurChange = ::changeBlur,
        onBlurChangeFinished = ::finishBlur,
        onTargetModeChange = ::setTargetMode,
        onPillWidthChange = ::changePillWidth,
        onPillWidthChangeFinished = ::finishPillWidth,
        onPillHeightChange = ::changePillHeight,
        onPillHeightChangeFinished = ::finishPillHeight,
        onAlphaModeChange = ::setAlphaMode,
        onLoggingChange = ::setLogging,
        onResetDefaults = ::resetDefaults,
    )

    private fun setEnabled(value: Boolean) = mutate(
        write = { putBoolean(IslandPrefs.KEY_ENABLED, value) },
        next = { it.copy(enabled = value) },
    )

    private fun setProfile(value: Int) {
        if (value !in SettingsSpec.ProfileLabels.indices) return
        mutate(
            write = { putInt(IslandPrefs.KEY_PROFILE, value) },
            next = { it.copy(profile = value) },
        )
    }

    private fun setMiniWindowEnabled(value: Boolean) = mutate(
        write = { putBoolean(IslandPrefs.KEY_MINI_WINDOW_ENABLED, value) },
        next = { it.copy(miniWindowEnabled = value) },
    )

    private fun setIslandHorizontalFollow(value: Boolean) = mutate(
        write = { putBoolean(IslandPrefs.KEY_ISLAND_HORIZONTAL_FOLLOW, value) },
        next = { it.copy(islandHorizontalFollow = value) },
    )

    private fun setTargetMode(value: Int) {
        if (value !in SettingsSpec.TargetLabels.indices) return
        mutate(
            write = { putInt(IslandPrefs.KEY_TARGET_MODE, value) },
            next = { it.copy(targetMode = value) },
        )
    }

    private fun setAlphaMode(value: Int) {
        if (value !in SettingsSpec.AlphaLabels.indices) return
        mutate(
            write = { putInt(IslandPrefs.KEY_ALPHA_MODE, value) },
            next = { it.copy(alphaMode = value) },
        )
    }

    private fun setLogging(value: Boolean) = mutate(
        write = { putBoolean(IslandPrefs.KEY_LOGGING, value) },
        next = { it.copy(logging = value) },
    )

    // Sliders update the snapshot on every tick for a live value label, but only write the
    // remote preference once the gesture (or keyboard step) finishes, like the old SeekBar.
    private fun changeMiniWindowSpeed(value: Float) {
        if (!editable) return
        snapshot = snapshot.copy(
            miniWindowSpeed = SettingsSpec.snap(
                value,
                SettingsSpec.MiniWindowSpeedRange,
                SettingsSpec.MiniWindowSpeedStep,
            ),
        )
    }

    private fun finishMiniWindowSpeed() =
        persistFloat(IslandPrefs.KEY_MINI_WINDOW_SPEED, snapshot.miniWindowSpeed)

    private fun changeDesktopDuration(value: Float) {
        if (!editable) return
        snapshot = snapshot.copy(
            desktopDurationScale = SettingsSpec.snap(value, SettingsSpec.DurationRange, SettingsSpec.DurationStep),
        )
    }

    private fun finishDesktopDuration() =
        persistFloat(IslandPrefs.KEY_DESKTOP_DURATION_SCALE, snapshot.desktopDurationScale)

    private fun changeIslandDuration(value: Float) {
        if (!editable) return
        snapshot = snapshot.copy(
            islandDurationScale = SettingsSpec.snap(value, SettingsSpec.DurationRange, SettingsSpec.DurationStep),
        )
    }

    private fun finishIslandDuration() =
        persistFloat(IslandPrefs.KEY_ISLAND_DURATION_SCALE, snapshot.islandDurationScale)

    private fun changeSeedPosition(value: Float) {
        if (!editable) return
        snapshot = snapshot.copy(
            seedPositionPercent = SettingsSpec.snap(
                value,
                SettingsSpec.SeedPositionRange,
                SettingsSpec.SeedPositionStep,
            ),
        )
    }

    private fun finishSeedPosition() =
        persistFloat(IslandPrefs.KEY_SEED_POSITION_PERCENT, snapshot.seedPositionPercent)

    private fun changeHandoffOffset(value: Float) {
        if (!editable) return
        snapshot = snapshot.copy(
            handoffOffsetMs = SettingsSpec.snap(
                value,
                SettingsSpec.HandoffOffsetRange,
                SettingsSpec.HandoffOffsetStep,
            ),
        )
    }

    private fun finishHandoffOffset() =
        persistFloat(IslandPrefs.KEY_HANDOFF_OFFSET_MS, snapshot.handoffOffsetMs)

    private fun changeBlur(value: Float) {
        if (!editable) return
        snapshot = snapshot.copy(
            initialBlur = SettingsSpec.snap(value, SettingsSpec.BlurRange, SettingsSpec.BlurStep),
        )
    }

    private fun finishBlur() = persistFloat(IslandPrefs.KEY_INITIAL_BLUR, snapshot.initialBlur)

    private fun changePillWidth(value: Float) {
        if (!editable) return
        val width = SettingsSpec.snap(value, SettingsSpec.PillWidthRange, 1f)
        snapshot = snapshot.copy(
            pillWidthDp = width,
            // Keep the persisted pair valid for the hooks; height may never exceed width.
            pillHeightDp = min(snapshot.pillHeightDp, width),
        )
    }

    private fun finishPillWidth() {
        if (!editable) return
        val width = snapshot.pillWidthDp
        val height = snapshot.pillHeightDp
        mutate(
            write = {
                putFloat(IslandPrefs.KEY_PILL_WIDTH_DP, width)
                putFloat(IslandPrefs.KEY_PILL_HEIGHT_DP, height)
            },
            next = { it },
        )
    }

    private fun changePillHeight(value: Float) {
        if (!editable) return
        val height = SettingsSpec.snap(value, SettingsSpec.PillHeightRange, 1f)
        snapshot = snapshot.copy(pillHeightDp = min(height, snapshot.pillWidthDp))
    }

    private fun finishPillHeight() = persistFloat(IslandPrefs.KEY_PILL_HEIGHT_DP, snapshot.pillHeightDp)

    private fun persistFloat(key: String, value: Float) {
        if (!canEdit()) return
        val target = preferences?.edit() ?: return
        target.putFloat(key, value)
        target.apply()
    }

    private fun mutate(
        write: SharedPreferences.Editor.() -> Unit,
        next: (SettingsSnapshot) -> SettingsSnapshot,
    ) {
        if (!canEdit()) return
        val current = preferences ?: return
        val editor = current.edit()
        editor.write()
        editor.apply()
        snapshot = next(snapshot)
    }

    private fun resetDefaults() {
        if (!canEdit()) return
        val current = preferences ?: return
        val defaults = SettingsSnapshot.Defaults
        current.edit()
            .putBoolean(IslandPrefs.KEY_ENABLED, defaults.enabled)
            .putInt(IslandPrefs.KEY_PROFILE, defaults.profile)
            .putBoolean(IslandPrefs.KEY_MINI_WINDOW_ENABLED, defaults.miniWindowEnabled)
            .putFloat(IslandPrefs.KEY_MINI_WINDOW_SPEED, defaults.miniWindowSpeed)
            .putFloat(IslandPrefs.KEY_DESKTOP_DURATION_SCALE, defaults.desktopDurationScale)
            .putFloat(IslandPrefs.KEY_ISLAND_DURATION_SCALE, defaults.islandDurationScale)
            .putFloat(IslandPrefs.KEY_SEED_POSITION_PERCENT, defaults.seedPositionPercent)
            .putFloat(IslandPrefs.KEY_HANDOFF_OFFSET_MS, defaults.handoffOffsetMs)
            .putBoolean(IslandPrefs.KEY_ISLAND_HORIZONTAL_FOLLOW, defaults.islandHorizontalFollow)
            .putFloat(IslandPrefs.KEY_INITIAL_BLUR, defaults.initialBlur)
            .putInt(IslandPrefs.KEY_TARGET_MODE, defaults.targetMode)
            .putFloat(IslandPrefs.KEY_PILL_WIDTH_DP, defaults.pillWidthDp)
            .putFloat(IslandPrefs.KEY_PILL_HEIGHT_DP, defaults.pillHeightDp)
            .putInt(IslandPrefs.KEY_ALPHA_MODE, defaults.alphaMode)
            .putBoolean(IslandPrefs.KEY_LOGGING, defaults.logging)
            .apply()
        snapshot = defaults
    }
}
