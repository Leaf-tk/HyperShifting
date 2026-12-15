package dev.island.iosanim.ui

import dev.island.iosanim.config.IslandPrefs
import dev.island.iosanim.miniwindow.MiniWindowEntryMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class SettingsStateTest {

    @Test
    fun defaultsMatchHookFallbacks() {
        val defaults = SettingsSnapshot.Defaults
        assertEquals(true, defaults.enabled)
        assertEquals(IslandPrefs.PROFILE_TABLE, defaults.profile)
        assertFalse(defaults.miniWindowEnabled)
        assertEquals(1f, defaults.miniWindowSpeed, 1e-6f)
        assertEquals(1f, defaults.desktopDurationScale, 1e-6f)
        assertEquals(1f, defaults.islandDurationScale, 1e-6f)
        assertEquals(65f, defaults.seedPositionPercent, 1e-6f)
        assertEquals(0f, defaults.handoffOffsetMs, 1e-6f)
        assertTrue(defaults.islandHorizontalFollow)
        assertEquals(100f, defaults.initialBlur, 1e-6f)
        assertEquals(IslandPrefs.TARGET_NATIVE, defaults.targetMode)
        assertEquals(134f, defaults.pillWidthDp, 1e-4f)
        assertEquals(36.67f, defaults.pillHeightDp, 1e-4f)
        assertEquals(IslandPrefs.ALPHA_IOS, defaults.alphaMode)
        assertEquals(true, defaults.logging)
        assertEquals(defaults, SettingsSnapshot.from(null))
    }

    @Test
    fun miniWindowAvailabilityFollowsModuleAndProfile() {
        val defaults = SettingsSnapshot.Defaults
        assertTrue(defaults.miniWindowAvailable)
        assertTrue(defaults.copy(profile = IslandPrefs.PROFILE_SPRING).miniWindowAvailable)
        assertFalse(defaults.copy(profile = IslandPrefs.PROFILE_NATIVE).miniWindowAvailable)
        assertFalse(defaults.copy(enabled = false).miniWindowAvailable)
        assertFalse(defaults.copy(enabled = false).miniWindowEnabled)
        assertTrue(defaults.copy(miniWindowEnabled = true).miniWindowEnabled)
    }

    @Test
    fun optionLabelsMatchStoredEnumIndices() {
        assertEquals(3, SettingsSpec.ProfileLabels.size)
        assertEquals(2, SettingsSpec.TargetLabels.size)
        assertEquals(2, SettingsSpec.AlphaLabels.size)
        assertTrue(defaultsIndexValid(IslandPrefs.DEFAULT_PROFILE, SettingsSpec.ProfileLabels.indices))
        assertTrue(defaultsIndexValid(IslandPrefs.DEFAULT_TARGET_MODE, SettingsSpec.TargetLabels.indices))
        assertTrue(defaultsIndexValid(IslandPrefs.DEFAULT_ALPHA_MODE, SettingsSpec.AlphaLabels.indices))
    }

    @Test
    fun validPreferenceValuesMapToTheSnapshot() {
        val snapshot = SettingsSnapshot.fromValues(
            mapOf(
                IslandPrefs.KEY_ENABLED to false,
                IslandPrefs.KEY_PROFILE to IslandPrefs.PROFILE_SPRING,
                IslandPrefs.KEY_MINI_WINDOW_ENABLED to true,
                IslandPrefs.KEY_MINI_WINDOW_SPEED to 1.5f,
                IslandPrefs.KEY_DESKTOP_DURATION_SCALE to 1.5f,
                IslandPrefs.KEY_ISLAND_DURATION_SCALE to 0.75f,
                IslandPrefs.KEY_SEED_POSITION_PERCENT to 35f,
                IslandPrefs.KEY_HANDOFF_OFFSET_MS to 120f,
                IslandPrefs.KEY_ISLAND_HORIZONTAL_FOLLOW to false,
                IslandPrefs.KEY_INITIAL_BLUR to 50f,
                IslandPrefs.KEY_TARGET_MODE to IslandPrefs.TARGET_IOS_PILL,
                IslandPrefs.KEY_PILL_WIDTH_DP to 150f,
                IslandPrefs.KEY_PILL_HEIGHT_DP to 40f,
                IslandPrefs.KEY_ALPHA_MODE to IslandPrefs.ALPHA_NATIVE,
                IslandPrefs.KEY_LOGGING to false,
            ),
        )
        assertEquals(
            SettingsSnapshot(
                enabled = false,
                profile = IslandPrefs.PROFILE_SPRING,
                miniWindowEnabled = true,
                miniWindowSpeed = 1.5f,
                desktopDurationScale = 1.5f,
                islandDurationScale = 0.75f,
                seedPositionPercent = 35f,
                handoffOffsetMs = 120f,
                islandHorizontalFollow = false,
                initialBlur = 50f,
                targetMode = IslandPrefs.TARGET_IOS_PILL,
                pillWidthDp = 150f,
                pillHeightDp = 40f,
                alphaMode = IslandPrefs.ALPHA_NATIVE,
                logging = false,
            ),
            snapshot,
        )
    }

    @Test
    fun newRangesAcceptTheirInclusiveEndpoints() {
        val low = SettingsSnapshot.fromValues(
            mapOf(
                IslandPrefs.KEY_DESKTOP_DURATION_SCALE to 0.5f,
                IslandPrefs.KEY_MINI_WINDOW_SPEED to 0.5f,
                IslandPrefs.KEY_ISLAND_DURATION_SCALE to 2f,
                IslandPrefs.KEY_SEED_POSITION_PERCENT to 10f,
                IslandPrefs.KEY_HANDOFF_OFFSET_MS to 0f,
            ),
        )
        assertEquals(0.5f, low.desktopDurationScale, 1e-6f)
        assertEquals(0.5f, low.miniWindowSpeed, 1e-6f)
        assertEquals(2f, low.islandDurationScale, 1e-6f)
        assertEquals(10f, low.seedPositionPercent, 1e-6f)
        assertEquals(0f, low.handoffOffsetMs, 1e-6f)

        val high = SettingsSnapshot.fromValues(
            mapOf(
                IslandPrefs.KEY_MINI_WINDOW_SPEED to 2f,
                IslandPrefs.KEY_SEED_POSITION_PERCENT to 90f,
                IslandPrefs.KEY_HANDOFF_OFFSET_MS to 300f,
            ),
        )
        assertEquals(2f, high.miniWindowSpeed, 1e-6f)
        assertEquals(90f, high.seedPositionPercent, 1e-6f)
        assertEquals(300f, high.handoffOffsetMs, 1e-6f)
    }

    @Test
    fun mistypedAndOutOfRangeValuesFallBackToDefaults() {
        val snapshot = SettingsSnapshot.fromValues(
            mapOf(
                IslandPrefs.KEY_ENABLED to "true",
                IslandPrefs.KEY_PROFILE to 3,
                IslandPrefs.KEY_MINI_WINDOW_ENABLED to 1,
                IslandPrefs.KEY_MINI_WINDOW_SPEED to 9f,
                IslandPrefs.KEY_DESKTOP_DURATION_SCALE to Float.NaN,
                IslandPrefs.KEY_ISLAND_DURATION_SCALE to 3f,
                IslandPrefs.KEY_SEED_POSITION_PERCENT to 5f,
                IslandPrefs.KEY_HANDOFF_OFFSET_MS to 301f,
                IslandPrefs.KEY_ISLAND_HORIZONTAL_FOLLOW to "true",
                IslandPrefs.KEY_INITIAL_BLUR to 900f,
                IslandPrefs.KEY_TARGET_MODE to -1,
                IslandPrefs.KEY_PILL_WIDTH_DP to 5f,
                IslandPrefs.KEY_PILL_HEIGHT_DP to 999f,
                IslandPrefs.KEY_ALPHA_MODE to 7,
                IslandPrefs.KEY_LOGGING to 1,
            ),
        )
        assertEquals(SettingsSnapshot.Defaults, snapshot)
        assertEquals(SettingsSnapshot.Defaults, SettingsSnapshot.fromValues(emptyMap<String, Any>()))
    }

    @Test
    fun slidersSnapToTheirDisplayedGrids() {
        assertEquals(0.5f, SettingsSpec.snap(Float.NaN, SettingsSpec.DurationRange, SettingsSpec.DurationStep), 1e-6f)
        assertEquals(1.05f, SettingsSpec.snap(1.03f, SettingsSpec.DurationRange, SettingsSpec.DurationStep), 1e-4f)
        assertEquals(2f, SettingsSpec.snap(9f, SettingsSpec.DurationRange, SettingsSpec.DurationStep), 1e-6f)
        assertEquals(100f, SettingsSpec.snap(102f, SettingsSpec.BlurRange, SettingsSpec.BlurStep), 1e-4f)
        assertEquals(105f, SettingsSpec.snap(103f, SettingsSpec.BlurRange, SettingsSpec.BlurStep), 1e-4f)
        assertEquals(0f, SettingsSpec.snap(-10f, SettingsSpec.BlurRange, SettingsSpec.BlurStep), 1e-6f)
        assertEquals(37f, SettingsSpec.snap(36.67f, SettingsSpec.PillHeightRange, 1f), 1e-4f)
        assertEquals(134f, SettingsSpec.snap(134f, SettingsSpec.PillWidthRange, 1f), 1e-4f)
        assertEquals(15f, SettingsSpec.snap(13f, SettingsSpec.SeedPositionRange, SettingsSpec.SeedPositionStep), 1e-4f)
        assertEquals(90f, SettingsSpec.snap(95f, SettingsSpec.SeedPositionRange, SettingsSpec.SeedPositionStep), 1e-4f)
        assertEquals(110f, SettingsSpec.snap(112f, SettingsSpec.HandoffOffsetRange, SettingsSpec.HandoffOffsetStep), 1e-4f)
        assertEquals(300f, SettingsSpec.snap(999f, SettingsSpec.HandoffOffsetRange, SettingsSpec.HandoffOffsetStep), 1e-4f)
        assertEquals(0.5f, SettingsSpec.snap(Float.NaN, SettingsSpec.MiniWindowSpeedRange, SettingsSpec.MiniWindowSpeedStep), 1e-6f)
        assertEquals(1.35f, SettingsSpec.snap(1.33f, SettingsSpec.MiniWindowSpeedRange, SettingsSpec.MiniWindowSpeedStep), 1e-4f)
        assertEquals(2f, SettingsSpec.snap(9f, SettingsSpec.MiniWindowSpeedRange, SettingsSpec.MiniWindowSpeedStep), 1e-6f)
    }

    @Test
    fun sliderTicksEqualTheIntervalCountMinusOne() {
        // Miuix counts intermediate ticks: N steps produce N + 1 intervals.
        assertEquals(30, SettingsSpec.DurationSteps + 1)
        assertEquals(30, SettingsSpec.MiniWindowSpeedSteps + 1)
        assertEquals(40, SettingsSpec.BlurSteps + 1)
        assertEquals(160, SettingsSpec.PillWidthSteps + 1)
        assertEquals(60, SettingsSpec.PillHeightSteps + 1)
        assertEquals(16, SettingsSpec.SeedPositionSteps + 1)
        assertEquals(60, SettingsSpec.HandoffOffsetSteps + 1)
    }

    @Test
    fun valuesAreFormattedLikeTheOldScreen() {
        assertEquals("1", SettingsSpec.format(1f))
        assertEquals("1.05", SettingsSpec.format(1.05f))
        assertEquals("0", SettingsSpec.format(0f))
        assertEquals("100", SettingsSpec.format(100f))
        assertEquals("36.67", SettingsSpec.format(36.67f))
        assertEquals("134", SettingsSpec.format(134f))
        assertEquals("65", SettingsSpec.format(65f))
        assertEquals("120", SettingsSpec.format(120f))
    }

    @Test
    fun miniWindowSpeedSetsTheFlightDuration() {
        assertEquals(333, (MiniWindowEntryMotion.FLIGHT_MS / 1f).roundToInt())
        assertEquals(167, (MiniWindowEntryMotion.FLIGHT_MS / 2f).roundToInt())
        assertEquals(666, (MiniWindowEntryMotion.FLIGHT_MS / 0.5f).roundToInt())
    }

    private fun defaultsIndexValid(value: Int, indices: IntRange): Boolean = value in indices
}
