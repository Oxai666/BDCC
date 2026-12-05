package me.rerere.rikkahub.ui.pages.extensions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Book03
import me.rerere.hugeicons.stroke.Folder01
import me.rerere.hugeicons.stroke.Puzzle
import me.rerere.hugeicons.stroke.Zap
import me.rerere.rikkahub.R
import me.rerere.rikkahub.Screen
import me.rerere.rikkahub.ui.components.nav.BackButton
import me.rerere.rikkahub.ui.components.nav.OneUITopAppBar
import me.rerere.rikkahub.ui.components.ui.SettingGroupItem
import me.rerere.rikkahub.ui.components.ui.SettingsGroup
import me.rerere.rikkahub.ui.context.LocalNavController
import me.rerere.rikkahub.utils.plus

@Composable
fun ExtensionsPage() {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val navController = LocalNavController.current

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            OneUITopAppBar(
                title = "扩展管理",
                scrollBehavior = scrollBehavior,
                expandedTitleHorizontalPadding = 32.dp,
                navigationIcon = { BackButton() },
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = paddingValues + PaddingValues(top = 8.dp, bottom = 16.dp),
        ) {
            item("extensions") {
                SettingsGroup(title = stringResource(R.string.extensions_page_section_extensions)) {
                    SettingGroupItem(
                        title = stringResource(R.string.assistant_page_quick_messages),
                        subtitle = stringResource(R.string.extensions_page_quick_messages_desc),
                        icon = { ExtensionCircleIcon(HugeIcons.Zap) },
                        onClick = { navController.navigate(Screen.QuickMessages) },
                    )
                    SettingGroupItem(
                        title = stringResource(R.string.extensions_page_prompts),
                        subtitle = stringResource(R.string.extensions_page_prompts_desc),
                        icon = { ExtensionCircleIcon(HugeIcons.Book03) },
                        onClick = { navController.navigate(Screen.Prompts) },
                    )
                    SettingGroupItem(
                        title = stringResource(R.string.extensions_page_agent_skills),
                        subtitle = stringResource(R.string.extensions_page_agent_skills_desc),
                        icon = { ExtensionCircleIcon(HugeIcons.Puzzle) },
                        onClick = { navController.navigate(Screen.Skills) },
                    )
                    SettingGroupItem(
                        title = stringResource(R.string.extensions_page_workspace),
                        subtitle = stringResource(R.string.extensions_page_workspace_desc),
                        icon = { ExtensionCircleIcon(HugeIcons.Folder01) },
                        onClick = { navController.navigate(Screen.Workspaces) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ExtensionCircleIcon(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}
