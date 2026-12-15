package dev.island.iosanim.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.rememberTopAppBarState
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Reset
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.springAnimateToPage

private const val PAGE_HOME = 0
private const val PAGE_ABOUT = 1
private const val PAGE_COUNT = 2

/**
 * Root of the Miuix HyperOS 4 (OS4) glass frontend.
 *
 * Two independent top-level tabs (主页 / 关于) live in a swipeable [HorizontalPager] and share one
 * Scaffold: a progressive-blur [GlassTopAppBar], a floating [GlassNavigationBar] at the bottom,
 * and a page backdrop recorded from the pager content. Swiping horizontally or selecting a tab
 * both drive the same pager state. The top bar and navigation bar sit in Scaffold slots outside
 * that captured layer; dropdown popups and the confirmation dialog are drawn by the Scaffold
 * popup host, so every glass surface samples the page without ever sampling itself.
 */
@Composable
internal fun SettingsRoot(
    snapshot: SettingsSnapshot,
    status: ServiceStatus,
    editable: Boolean,
    actions: SettingsActions,
) {
    val pagerState = rememberPagerState(initialPage = PAGE_HOME, pageCount = { PAGE_COUNT })
    val scope = rememberCoroutineScope()
    val page = pagerState.currentPage.coerceIn(0, PAGE_COUNT - 1)
    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    val surface = MiuixTheme.colorScheme.surface
    val glassSupported = remember { isRuntimeShaderSupported() }
    val backdrop = rememberLayerBackdrop(backgroundColor = surface)
    val glassBackdrop = if (glassSupported) backdrop else null
    // Each tab keeps its own scroll behavior. Pager pages save their LazyColumn scroll
    // position, so a freshly recreated behavior would leave the bar expanded over a list
    // that is still scrolled and let the content draw underneath the bar.
    val homeScrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    val aboutScrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    val isHome = page == PAGE_HOME
    val scrollBehavior = if (isHome) homeScrollBehavior else aboutScrollBehavior
    // Fade the shared top bar titles with the pager offset. They reach zero at the midpoint,
    // where the title strings swap to the other page, then fade back in as the page settles.
    val tabTitleAlpha = remember(pagerState) {
        { (1f - 2f * abs(pagerState.currentPageOffsetFraction)).coerceIn(0f, 1f) }
    }

    val navItems = remember {
        listOf(
            GlassNavigationItem(
                icon = MiuixIcons.Symbol.HomeScreen.toImageVector(weight = SymbolWeights.Regular),
                label = "主页",
            ),
            GlassNavigationItem(
                icon = MiuixIcons.Symbol.Info.toImageVector(weight = SymbolWeights.Regular),
                label = "关于",
            ),
        )
    }

    // The about tab is a top-level page: system back returns to the home tab first.
    BackHandler(enabled = !isHome) {
        scope.launch { pagerState.springAnimateToPage(PAGE_HOME) }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = surface,
        topBar = {
            GlassTopAppBar(
                title = if (isHome) "iOS Island Anim" else "关于",
                largeTitle = if (isHome) "iOS Island Anim" else "关于",
                subtitle = if (isHome) "上岛动画设置" else "版本与项目信息",
                scrollBehavior = scrollBehavior,
                backdrop = glassBackdrop,
                progressiveBlur = glassBackdrop != null,
                titleAlpha = tabTitleAlpha,
                actions = {
                    if (isHome) {
                        GlassIconButton(
                            onClick = { if (editable) showResetDialog = true },
                            modifier = Modifier.graphicsLayer { alpha = tabTitleAlpha() },
                            surfaceAlpha = if (editable) 1f else 0.4f,
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Reset),
                                contentDescription = "恢复默认设置",
                                modifier = Modifier.size(24.dp),
                                tint = if (editable) {
                                    MiuixTheme.colorScheme.onSurface
                                } else {
                                    MiuixTheme.colorScheme.disabledOnSurface
                                },
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            GlassNavigationBar(
                items = navItems,
                selectedIndex = page,
                onSelect = { selected ->
                    scope.launch {
                        pagerState.springAnimateToPage(selected.coerceIn(0, PAGE_COUNT - 1))
                    }
                },
                backdrop = glassBackdrop,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            // The captured page layer must contain neither the glass bars nor the popups.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop),
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    flingBehavior = PagerDefaults.flingBehavior(
                        state = pagerState,
                        snapAnimationSpec = PagerNavigationSpringSpec,
                    ),
                ) { target ->
                    if (target == PAGE_ABOUT) {
                        AboutContent(
                            scrollBehavior = aboutScrollBehavior,
                            contentPadding = innerPadding,
                        )
                    } else {
                        SettingsContent(
                            snapshot = snapshot,
                            status = status,
                            editable = editable,
                            actions = actions,
                            scrollBehavior = homeScrollBehavior,
                            contentPadding = innerPadding,
                            backdrop = glassBackdrop,
                        )
                    }
                }
            }

            // Must stay composed while hidden and live inside a Scaffold slot (this content
            // lambda). It is a sibling of the captured Box so the dialog samples the page.
            GlassDialog(
                onDismissRequest = { showResetDialog = false },
                show = showResetDialog,
                backdrop = glassBackdrop,
                title = "恢复默认设置？",
                summary = "所有选项将恢复为初始值，并在下一次上岛时生效。",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlassDialogButton(
                        onClick = { showResetDialog = false },
                        modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Normal,
                    ) {
                        Text("取消", style = MiuixTheme.textStyles.button)
                    }
                    GlassDialogButton(
                        onClick = {
                            actions.onResetDefaults()
                            showResetDialog = false
                        },
                        modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Primary,
                    ) {
                        Text("恢复默认", style = MiuixTheme.textStyles.button)
                    }
                }
            }
        }
    }
}
