package me.rerere.rikkahub.ui.pages.extensions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.rerere.rikkahub.R
import me.rerere.rikkahub.Screen
import me.rerere.rikkahub.ui.components.nav.BackButton
import me.rerere.rikkahub.ui.components.nav.OneUITopAppBar
import me.rerere.rikkahub.ui.components.ui.SettingGroupIcon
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
                title = "扩展",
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
                        icon = { SettingGroupIcon(Icons.Rounded.Bolt) },
                        trailing = { Icon(Icons.Rounded.ChevronRight, null, modifier = Modifier.size(20.dp)) },
                        onClick = { navController.navigate(Screen.QuickMessages) },
                    )
                    SettingGroupItem(
                        title = stringResource(R.string.extensions_page_prompts),
                        subtitle = stringResource(R.string.extensions_page_prompts_desc),
                        icon = { SettingGroupIcon(Icons.Rounded.Code) },
                        trailing = { Icon(Icons.Rounded.ChevronRight, null, modifier = Modifier.size(20.dp)) },
                        onClick = { navController.navigate(Screen.Prompts) },
                    )
                    SettingGroupItem(
                        title = stringResource(R.string.extensions_page_agent_skills),
                        subtitle = stringResource(R.string.extensions_page_agent_skills_desc),
                        icon = { SettingGroupIcon(Icons.Rounded.Extension) },
                        trailing = { Icon(Icons.Rounded.ChevronRight, null, modifier = Modifier.size(20.dp)) },
                        onClick = { navController.navigate(Screen.Skills) },
                    )
                    SettingGroupItem(
                        title = stringResource(R.string.extensions_page_workspace),
                        subtitle = stringResource(R.string.extensions_page_workspace_desc),
                        icon = { SettingGroupIcon(Icons.Rounded.Folder) },
                        trailing = { Icon(Icons.Rounded.ChevronRight, null, modifier = Modifier.size(20.dp)) },
                        onClick = { navController.navigate(Screen.Workspaces) },
                    )
                }
            }
        }
    }
}

