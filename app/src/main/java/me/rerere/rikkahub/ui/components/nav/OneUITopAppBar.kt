package me.rerere.rikkahub.ui.components.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp

/**
 * FLIT 的 One UI 式大标题顶栏。
 *
 * 展开时占屏高 30%，标题在标题区居中；滚动后折叠成 56dp 顶栏，
 * 折叠标题以粗体 titleLarge 出现在左侧。设置类的二级页统一用它。
 */
@Composable
fun OneUITopAppBar(
    title: String,
    scrollBehavior: TopAppBarScrollBehavior,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    expandedTitleHorizontalPadding: Dp = 24.dp,
) {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val screenHeight = configuration.screenHeightDp.dp

    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarHeight = 56.dp

    val expandedHeight = screenHeight * 0.30f
    val collapsedHeight = statusBarHeight + navBarHeight
    val titleAreaHeight = expandedHeight - collapsedHeight
    val heightDifference = expandedHeight - collapsedHeight
    val heightDifferencePx = with(density) { heightDifference.toPx() }

    SideEffect {
        scrollBehavior.state.heightOffsetLimit = -heightDifferencePx
    }

    val collapseProgress = scrollBehavior.state.collapsedFraction
    val currentHeight = lerp(expandedHeight, collapsedHeight, collapseProgress)

    val expandedTitleAlpha = if (collapseProgress < 0.50f) {
        1f - (collapseProgress / 0.50f)
    } else {
        0f
    }
    val collapsedTitleAlpha = if (collapseProgress > 0.80f) {
        ((collapseProgress - 0.80f) / 0.20f).coerceIn(0f, 1f)
    } else {
        0f
    }
    val currentTitleAreaHeight = lerp(titleAreaHeight, 0.dp, collapseProgress)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(currentHeight)
            .background(MaterialTheme.colorScheme.surface),
    ) {
        Spacer(modifier = Modifier.height(statusBarHeight))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(navBarHeight)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            navigationIcon()

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
            ) {
                if (collapsedTitleAlpha > 0f) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = collapsedTitleAlpha),
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.End,
                content = actions,
            )
        }

        if (currentTitleAreaHeight > 0.dp && expandedTitleAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(currentTitleAreaHeight)
                    .graphicsLayer {
                        alpha = expandedTitleAlpha
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 32.sp,
                        lineHeight = 38.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = expandedTitleHorizontalPadding),
                )
            }
        }
    }
}
