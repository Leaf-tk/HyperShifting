package dev.island.iosanim.ui

import android.os.Build
import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.island.iosanim.BuildConfig
import dev.island.iosanim.config.IslandPrefs
import dev.island.iosanim.miniwindow.MiniWindowEntryMotion
import top.yukonga.miuix.kmp.anim.folmeSpring
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Error1
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import kotlin.math.roundToInt

// Semantic status palette for the active-module banner (the Miuix scheme has no success role).
private val StatusActiveAccent = Color(0xFF6ACF73)
private val StatusActiveContainerLight = Color(0xFFE4F9E6)
private val StatusActiveContainerDark = Color(0xFF1B3324)
private val StatusActiveContentLight = Color(0xFF0B1B0E)
private val StatusActiveContentDark = Color(0xFFE9F7EC)

/** Callbacks for the settings screen. Kept in one @Stable holder so recomposition can skip. */
@Stable
internal class SettingsActions(
    val onEnabledChange: (Boolean) -> Unit,
    val onProfileChange: (Int) -> Unit,
    val onMiniWindowChange: (Boolean) -> Unit,
    val onMiniWindowSpeedChange: (Float) -> Unit,
    val onMiniWindowSpeedChangeFinished: () -> Unit,
    val onIslandHorizontalFollowChange: (Boolean) -> Unit,
    val onDesktopDurationChange: (Float) -> Unit,
    val onDesktopDurationChangeFinished: () -> Unit,
    val onIslandDurationChange: (Float) -> Unit,
    val onIslandDurationChangeFinished: () -> Unit,
    val onSeedPositionChange: (Float) -> Unit,
    val onSeedPositionChangeFinished: () -> Unit,
    val onHandoffOffsetChange: (Float) -> Unit,
    val onHandoffOffsetChangeFinished: () -> Unit,
    val onBlurChange: (Float) -> Unit,
    val onBlurChangeFinished: () -> Unit,
    val onTargetModeChange: (Int) -> Unit,
    val onPillWidthChange: (Float) -> Unit,
    val onPillWidthChangeFinished: () -> Unit,
    val onPillHeightChange: (Float) -> Unit,
    val onPillHeightChangeFinished: () -> Unit,
    val onAlphaModeChange: (Int) -> Unit,
    val onLoggingChange: (Boolean) -> Unit,
    val onResetDefaults: () -> Unit,
)

/**
 * Home tab content: the settings list in Miuix's HyperOS 4 (OS4) style. The glass top bar,
 * floating glass navigation bar and confirmation dialog live in [SettingsRoot]; the list
 * itself is recorded into the page backdrop, so its choice rows use the glass dropdown
 * preference whose popup is rendered by the Scaffold host outside this captured layer.
 */
@Composable
internal fun SettingsContent(
    snapshot: SettingsSnapshot,
    status: ServiceStatus,
    editable: Boolean,
    actions: SettingsActions,
    scrollBehavior: ScrollBehavior,
    contentPadding: PaddingValues,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .scrollEndHaptic()
            .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
        overscrollEffect = null,
    ) {
        item(key = "status") { StatusSection(status) }
        item(key = "overview") { OverviewSection(snapshot, status is ServiceStatus.Connected) }
        item(key = "animation") { AnimationSection(snapshot, editable, actions, backdrop) }
        item(key = "timing") { TimingSection(snapshot, editable, actions) }
        item(key = "appearance") { AppearanceSection(snapshot, editable, actions, backdrop) }
        item(key = "diagnostics") { DiagnosticsSection(snapshot, editable, actions) }
        item(key = "tips") { TipsSection() }
        item(key = "footer") { Footer() }
    }
}

@Composable
private fun StatusSection(status: ServiceStatus) {
    val colors = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles
    val dark = colors.background.luminance() < 0.5f
    val accent = when (status) {
        is ServiceStatus.Connected -> StatusActiveAccent
        ServiceStatus.Unavailable -> colors.error
        ServiceStatus.Disconnected -> colors.onSurfaceContainerVariant
    }
    val container = when (status) {
        is ServiceStatus.Connected -> if (dark) StatusActiveContainerDark else StatusActiveContainerLight
        ServiceStatus.Unavailable -> colors.errorContainer
        ServiceStatus.Disconnected -> colors.surfaceContainerHigh
    }
    val content = when (status) {
        is ServiceStatus.Connected -> if (dark) StatusActiveContentDark else StatusActiveContentLight
        ServiceStatus.Unavailable -> colors.onErrorContainer
        ServiceStatus.Disconnected -> colors.onSurface
    }
    val headline = when (status) {
        is ServiceStatus.Connected -> "模块已激活"
        ServiceStatus.Unavailable -> "模块状态异常"
        ServiceStatus.Disconnected -> "模块未激活"
    }
    val cornerRadius = 28.dp

    Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
        SmallTitle("模块状态")
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            cornerRadius = cornerRadius,
            colors = CardDefaults.defaultColors(color = container, contentColor = content),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(122.dp)
                    .squircleClip(cornerRadius),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(start = 18.dp, top = 15.dp, end = 104.dp, bottom = 13.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = headline,
                            style = textStyles.title2,
                            fontWeight = FontWeight.Bold,
                            color = content,
                        )
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            style = textStyles.title4,
                            color = content,
                        )
                    }
                    Text(
                        text = "iOS Island Anim",
                        style = textStyles.title3,
                        fontWeight = FontWeight.Bold,
                        color = content,
                    )
                }
                StatusGlyph(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 26.dp, y = 22.dp)
                        .size(96.dp),
                    status = status,
                    accent = accent,
                )
            }
        }
    }
}

@Composable
private fun StatusGlyph(status: ServiceStatus, accent: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.border(width = 9.dp, color = accent, shape = CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        val painter = when (status) {
            is ServiceStatus.Connected -> rememberSymbolPainter(MiuixIcons.Symbol.Ok, weight = SymbolWeights.Demibold)
            ServiceStatus.Unavailable -> rememberSymbolPainter(MiuixIcons.Symbol.Error1, weight = SymbolWeights.Demibold)
            ServiceStatus.Disconnected -> rememberSymbolPainter(MiuixIcons.Symbol.Info, weight = SymbolWeights.Demibold)
        }
        Icon(
            painter = painter,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = accent,
        )
    }
}

@Composable
private fun OverviewSection(snapshot: SettingsSnapshot, connected: Boolean) {
    SettingsSection(title = "当前配置") {
        BasicComponent(
            title = "上岛动画",
            summary = animationSummary(snapshot, connected),
        )
    }
}

@Composable
private fun AnimationSection(
    snapshot: SettingsSnapshot,
    editable: Boolean,
    actions: SettingsActions,
    backdrop: Backdrop?,
) {
    SettingsSection(title = "上岛动画") {
        SwitchPreference(
            checked = snapshot.enabled,
            onCheckedChange = actions.onEnabledChange,
            title = "启用模块",
            summary = "关闭后恢复 HyperOS 原生上岛动画",
            enabled = editable,
        )
        PreferenceDivider()
        GlassDropdownPreference(
            onSelectedIndexChange = actions.onProfileChange,
            items = SettingsSpec.ProfileLabels,
            selectedIndex = snapshot.profile.coerceIn(SettingsSpec.ProfileLabels.indices),
            title = "曲线来源",
            backdrop = backdrop,
            enabled = editable,
            summary = profileSummary(snapshot.profile),
        )
        if (Build.VERSION.SDK_INT >= 37) {
            PreferenceDivider()
            val miniWindowSummary = when {
                !snapshot.enabled -> "需先启用模块"
                !IslandPrefs.supportsMiniWindowProfile(snapshot.profile) ->
                    "仅 iOS 实测曲线或弹簧拟合可用"
                else -> "自由小窗返回时也套用上岛收拢动画，默认关闭"
            }
            SwitchPreference(
                checked = snapshot.miniWindowEnabled,
                onCheckedChange = actions.onMiniWindowChange,
                title = "小窗上岛动画",
                summary = miniWindowSummary,
                enabled = editable && snapshot.miniWindowAvailable,
            )
            CapturedAnimatedVisibility(
                visible = snapshot.miniWindowEnabled,
                enter = expandVertically(
                    animationSpec = folmeSpring<IntSize>(damping = 1f, response = 0.3f),
                ) + fadeIn(),
                exit = shrinkVertically(
                    animationSpec = folmeSpring<IntSize>(damping = 1f, response = 0.25f),
                ) + fadeOut(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    PreferenceDivider()
                    SliderPreference(
                        value = snapshot.miniWindowSpeed,
                        onValueChange = actions.onMiniWindowSpeedChange,
                        title = "小窗上岛动画速率",
                        summary = "数值越大动画越快；当前全程约 " +
                            "${(MiniWindowEntryMotion.FLIGHT_MS / snapshot.miniWindowSpeed).roundToInt()} ms。",
                        valueText = "${SettingsSpec.format(snapshot.miniWindowSpeed)}×",
                        enabled = editable && snapshot.miniWindowAvailable,
                        valueRange = SettingsSpec.MiniWindowSpeedRange,
                        steps = SettingsSpec.MiniWindowSpeedSteps,
                        onValueChangeFinished = actions.onMiniWindowSpeedChangeFinished,
                    )
                }
            }
        }
        PreferenceDivider()
        SwitchPreference(
            checked = snapshot.islandHorizontalFollow,
            onCheckedChange = actions.onIslandHorizontalFollowChange,
            title = "岛横向跟手",
            summary = "上岛种子与回弹跟随横向手势位移；关闭后只做纵向动画。",
            enabled = editable,
        )
        PreferenceDivider()
        SliderPreference(
            value = snapshot.initialBlur,
            onValueChange = actions.onBlurChange,
            title = "初始模糊度",
            summary = "收拢开始时应用内容的模糊强度，设为 0% 可关闭。",
            valueText = "${SettingsSpec.format(snapshot.initialBlur)}%",
            enabled = editable,
            valueRange = SettingsSpec.BlurRange,
            steps = SettingsSpec.BlurSteps,
            onValueChangeFinished = actions.onBlurChangeFinished,
        )
    }
}

@Composable
private fun TimingSection(
    snapshot: SettingsSnapshot,
    editable: Boolean,
    actions: SettingsActions,
) {
    SettingsSection(title = "时序调节") {
        SliderPreference(
            value = snapshot.desktopDurationScale,
            onValueChange = actions.onDesktopDurationChange,
            title = "桌面收拢时长倍率",
            summary = "缩放桌面应用窗口的收拢时长；以 333 ms 为基准，接管时窗口已缩小会缩短剩余时间。",
            valueText = "${SettingsSpec.format(snapshot.desktopDurationScale)}×",
            enabled = editable,
            valueRange = SettingsSpec.DurationRange,
            steps = SettingsSpec.DurationSteps,
            onValueChangeFinished = actions.onDesktopDurationChangeFinished,
        )
        PreferenceDivider()
        SliderPreference(
            value = snapshot.islandDurationScale,
            onValueChange = actions.onIslandDurationChange,
            title = "岛内动画时长倍率",
            summary = "独立缩放上岛后的岛内动画，不影响桌面收拢时长。",
            valueText = "${SettingsSpec.format(snapshot.islandDurationScale)}×",
            enabled = editable,
            valueRange = SettingsSpec.DurationRange,
            steps = SettingsSpec.DurationSteps,
            onValueChangeFinished = actions.onIslandDurationChangeFinished,
        )
        PreferenceDivider()
        SliderPreference(
            value = snapshot.seedPositionPercent,
            onValueChange = actions.onSeedPositionChange,
            title = "上岛动画触发位置（越小越早）",
            summary = "岛内动画在桌面收拢进度中的起始位置；默认 65%，范围 10%–90%。",
            valueText = "${SettingsSpec.format(snapshot.seedPositionPercent)}%",
            enabled = editable,
            valueRange = SettingsSpec.SeedPositionRange,
            steps = SettingsSpec.SeedPositionSteps,
            onValueChangeFinished = actions.onSeedPositionChangeFinished,
        )
        PreferenceDivider()
        SliderPreference(
            value = snapshot.handoffOffsetMs,
            onValueChange = actions.onHandoffOffsetChange,
            title = "上岛触发后的延迟",
            summary = "上岛触发后延后岛内动画交接的时间；0 ms 表示立即开始。",
            valueText = "${SettingsSpec.format(snapshot.handoffOffsetMs)} ms",
            enabled = editable,
            valueRange = SettingsSpec.HandoffOffsetRange,
            steps = SettingsSpec.HandoffOffsetSteps,
            onValueChangeFinished = actions.onHandoffOffsetChangeFinished,
        )
    }
}

@Composable
private fun AppearanceSection(
    snapshot: SettingsSnapshot,
    editable: Boolean,
    actions: SettingsActions,
    backdrop: Backdrop?,
) {
    SettingsSection(title = "收拢形态") {
        GlassDropdownPreference(
            onSelectedIndexChange = actions.onTargetModeChange,
            items = SettingsSpec.TargetLabels,
            selectedIndex = snapshot.targetMode.coerceIn(SettingsSpec.TargetLabels.indices),
            title = "收拢目标",
            backdrop = backdrop,
            enabled = editable,
            summary = targetSummary(snapshot.targetMode),
        )
        if (snapshot.targetMode == IslandPrefs.TARGET_IOS_PILL) {
            PreferenceDivider()
            SliderPreference(
                value = snapshot.pillWidthDp,
                onValueChange = actions.onPillWidthChange,
                title = "胶囊宽度",
                summary = "仅 iOS 胶囊模式生效；桌面交接时对齐真实岛的位置与大小。",
                valueText = "${SettingsSpec.format(snapshot.pillWidthDp)} dp",
                enabled = editable,
                valueRange = SettingsSpec.PillWidthRange,
                steps = SettingsSpec.PillWidthSteps,
                onValueChangeFinished = actions.onPillWidthChangeFinished,
            )
            PreferenceDivider()
            SliderPreference(
                value = snapshot.pillHeightDp,
                onValueChange = actions.onPillHeightChange,
                title = "胶囊高度",
                summary = "高度不会超过胶囊宽度，避免收拢目标比例失效。",
                valueText = "${SettingsSpec.format(snapshot.pillHeightDp)} dp",
                enabled = editable,
                valueRange = SettingsSpec.PillHeightRange,
                steps = SettingsSpec.PillHeightSteps,
                onValueChangeFinished = actions.onPillHeightChangeFinished,
            )
        }
        PreferenceDivider()
        GlassDropdownPreference(
            onSelectedIndexChange = actions.onAlphaModeChange,
            items = SettingsSpec.AlphaLabels,
            selectedIndex = snapshot.alphaMode.coerceIn(SettingsSpec.AlphaLabels.indices),
            title = "透明度",
            backdrop = backdrop,
            enabled = editable,
            summary = alphaSummary(snapshot.alphaMode),
        )
    }
}

@Composable
private fun DiagnosticsSection(
    snapshot: SettingsSnapshot,
    editable: Boolean,
    actions: SettingsActions,
) {
    SettingsSection(title = "诊断") {
        SwitchPreference(
            checked = snapshot.logging,
            onCheckedChange = actions.onLoggingChange,
            title = "输出调试日志",
            summary = "在 LSPosed 模块日志与系统日志中搜索 IslandAnim。",
            enabled = editable,
        )
    }
}

@Composable
private fun TipsSection() {
    SettingsSection(title = "使用提示") {
        BasicComponent(
            title = "首次启用或升级",
            summary = "重启设备可同时重载 HYOS 原生库与系统界面；SystemUI 的 Java Hook 支持热重载。",
        )
        PreferenceDivider()
        BasicComponent(
            title = "恢复系统动画",
            summary = "关闭「启用模块」，或将「曲线来源」改为「HyperOS 原生」。",
        )
        PreferenceDivider()
        BasicComponent(
            title = "生效时机",
            summary = "Android 17 的桌面会在下一次上岛时读取最新配置。",
        )
    }
}

@Composable
private fun Footer() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "iOS Island Anim ${BuildConfig.VERSION_NAME} · LSPosed API 102",
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onBackgroundVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "Miuix OS4 Glass · HyperOS 4 风格",
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onBackgroundVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
        SmallTitle(title)
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            content = content,
        )
    }
}

@Composable
private fun PreferenceDivider() {
    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
}

private fun animationSummary(snapshot: SettingsSnapshot, connected: Boolean): String {
    if (!snapshot.enabled) return "模块已停用，由 HyperOS 原生动画接管"
    if (snapshot.profile == IslandPrefs.PROFILE_NATIVE) return "HyperOS 原生动画"
    val profile = SettingsSpec.ProfileLabels.getOrElse(snapshot.profile) { "HyperOS 原生" }
    val target = if (snapshot.targetMode == IslandPrefs.TARGET_IOS_PILL) {
        "iOS 胶囊 ${SettingsSpec.format(snapshot.pillWidthDp)}×${SettingsSpec.format(snapshot.pillHeightDp)} dp"
    } else {
        "HyperOS 原生收拢"
    }
    val source = if (connected) "" else "默认值 · "
    val miniWindow = if (snapshot.miniWindowEnabled && snapshot.miniWindowAvailable) {
        " · 小窗上岛 ${SettingsSpec.format(snapshot.miniWindowSpeed)}×"
    } else {
        ""
    }
    return "$source$profile · 桌面 ${SettingsSpec.format(snapshot.desktopDurationScale)}× / " +
        "岛内 ${SettingsSpec.format(snapshot.islandDurationScale)}× · $target$miniWindow"
}

private fun profileSummary(profile: Int): String = when (profile) {
    IslandPrefs.PROFILE_TABLE -> "回放 iOS 实测曲线；窗口已缩小时从对应进度接入"
    IslandPrefs.PROFILE_SPRING -> "解析弹簧拟合，沿用交接状态与手势速度"
    else -> "不接管动画，保持 HyperOS 系统原样"
}

private fun targetSummary(targetMode: Int): String = when (targetMode) {
    IslandPrefs.TARGET_IOS_PILL -> "收紧为自定义 iOS 胶囊比例，可在下方继续调整宽高"
    else -> "沿用 HyperOS 真实岛的位置与尺寸，交接更稳定"
}

private fun alphaSummary(alphaMode: Int): String = when (alphaMode) {
    IslandPrefs.ALPHA_IOS -> "跟随 iOS 节奏，在收拢末段渐隐应用内容"
    else -> "沿用 HyperOS 原生透明度变化"
}
