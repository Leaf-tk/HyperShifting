package dev.island.iosanim.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.island.iosanim.BuildConfig
import dev.island.iosanim.R
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.MotionPhoto
import top.yukonga.miuix.kmp.icon.symbol.OpenWithOtherApp
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/** Repository the module is published from. Opened by the project card on the about tab. */
internal const val PROJECT_HOMEPAGE = "https://github.com/Leaf-tk/HyperShifting"

/**
 * About tab content, switched from the floating glass navigation bar in [SettingsRoot].
 * Tapping the repository card opens [PROJECT_HOMEPAGE] in the browser; the card carries the
 * GitHub mark as its leading icon.
 */
@Composable
internal fun AboutContent(
    scrollBehavior: ScrollBehavior,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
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
        item(key = "identity") { IdentityCard() }
        item(key = "homepage") {
            HomepageCard(onOpenHomepage = { openProjectHomepage(context) })
        }
        item(key = "license") { LicenseCard() }
    }
}

@Composable
private fun IdentityCard() {
    val colors = MiuixTheme.colorScheme
    val styles = MiuixTheme.textStyles
    Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.linearGradient(listOf(colors.primary, colors.primaryVariant))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.MotionPhoto),
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                        tint = colors.onPrimary,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "iOS Island Anim",
                    style = styles.title3,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "版本 ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · LSPosed API 102",
                    style = styles.footnote1,
                    color = colors.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "把 iOS 的上岛动画带到 HyperOS。应用随手势缩小、侧移和转动，靠近摄像头时从上沿裁剪；岛层独立回弹、展开，并在多岛场景中平滑融合。",
                    style = styles.body2,
                    color = colors.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun HomepageCard(onOpenHomepage: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
        SmallTitle("项目主页")
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        ) {
            BasicComponent(
                title = "HyperShifting",
                summary = "在 GitHub 查看源码与更新",
                onClick = onOpenHomepage,
                startAction = {
                    Icon(
                        painter = painterResource(R.drawable.ic_github),
                        contentDescription = "GitHub",
                        modifier = Modifier.size(28.dp),
                        tint = colors.onSurface,
                    )
                },
                endActions = {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.OpenWithOtherApp),
                        contentDescription = "在浏览器中打开",
                        modifier = Modifier.size(20.dp),
                        tint = colors.onSurfaceVariantActions,
                    )
                },
            )
        }
    }
}

@Composable
private fun LicenseCard() {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
        SmallTitle("开源许可")
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        ) {
            BasicComponent(
                title = "MIT License",
                summary = "Copyright (c) 2026 Leaf-tk；本项目以 MIT 许可证开源。",
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            BasicComponent(
                title = "界面组件库",
                summary = "Miuix · Apache License 2.0 · OS4 Glass 风格",
            )
        }
    }
}

private fun openProjectHomepage(context: Context) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(PROJECT_HOMEPAGE)).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "没有可以打开链接的浏览器", Toast.LENGTH_SHORT).show()
    }
}
