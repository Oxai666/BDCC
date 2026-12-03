package me.rerere.rikkahub.ui.pages.setting

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Cancel01
import me.rerere.rikkahub.R
import me.rerere.rikkahub.data.preferences.ToolApprovalPreferences
import me.rerere.rikkahub.ui.components.nav.BackButton
import me.rerere.rikkahub.ui.components.setting.ConfirmDialogState
import me.rerere.rikkahub.ui.components.setting.request
import me.rerere.rikkahub.ui.components.ui.CardGroup
import me.rerere.rikkahub.ui.theme.CustomColors
import me.rerere.rikkahub.utils.plus
import me.rerere.ui.components.RikkaConfirmDialog
import org.koin.compose.koinInject

/**
 * 工具授权页。
 *
 * 两件事：
 * 1. 列出所有「永久允许」的工具（持久化在 DataStore），可单条撤销或全部撤销；
 *    工作区工具的允许是**按工作区**存的（WorkspaceRepository.setToolApproval），
 *    不在这张全局表里，所以这里永远看不到 workspace_ 前缀的条目。
 * 2. 「自动批准一切」开关（YOLO）：打开后所有工具调用不再询问，HARDLINE 仍然拦截。
 *    打开前必须过一道确认弹窗 —— 它是个实打实的脚枪，得让用户明确选一次。
 *
 * 「本次会话允许」的授权只存在内存里，进程重启就没了，不进这张表。
 */
@Composable
fun SettingToolApprovalsPage() {
    val prefs: ToolApprovalPreferences = koinInject()
    val granted by prefs.alwaysAllowFlow.collectAsStateWithLifecycle(initialValue = emptySet())
    val yolo by prefs.globalYoloFlow.collectAsStateWithLifecycle(initialValue = false)
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val scope = rememberCoroutineScope()

    var pendingYoloEnable by remember { mutableStateOf(false) }
    val pendingRevoke = remember { ConfirmDialogState<String>() }
    val pendingRevokeAll = remember { ConfirmDialogState<Unit>() }

    if (pendingYoloEnable) {
        AlertDialog(
            onDismissRequest = { pendingYoloEnable = false },
            title = {
                Text(
                    text = stringResource(R.string.tool_approvals_yolo_dialog_title),
                    fontWeight = FontWeight.Bold,
                )
            },
            text = { Text(stringResource(R.string.tool_approvals_yolo_dialog_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingYoloEnable = false
                        scope.launch { prefs.setYolo(true) }
                    },
                ) {
                    Text(
                        text = stringResource(R.string.tool_approvals_yolo_dialog_confirm),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingYoloEnable = false }) {
                    Text(stringResource(R.string.tool_approvals_cancel))
                }
            },
        )
    }

    RikkaConfirmDialog(
        show = pendingRevoke.isShowing,
        title = stringResource(R.string.tool_approvals_revoke_confirm_title),
        confirmText = stringResource(R.string.tool_approvals_revoke),
        dismissText = stringResource(R.string.tool_approvals_cancel),
        onConfirm = {
            val target = pendingRevoke.confirm()
            if (target != null) scope.launch { prefs.revoke(target) }
        },
        onDismiss = { pendingRevoke.dismiss() },
    ) {
        Text(stringResource(R.string.tool_approvals_revoke_confirm_message, pendingRevoke.pending.orEmpty()))
    }

    RikkaConfirmDialog(
        show = pendingRevokeAll.isShowing,
        title = stringResource(R.string.tool_approvals_revoke_all_confirm_title),
        confirmText = stringResource(R.string.tool_approvals_revoke_all),
        dismissText = stringResource(R.string.tool_approvals_cancel),
        onConfirm = {
            pendingRevokeAll.confirm()
            scope.launch { prefs.revokeAll() }
        },
        onDismiss = { pendingRevokeAll.dismiss() },
    ) {
        Text(stringResource(R.string.tool_approvals_revoke_all_confirm_message, granted.size))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.setting_page_tool_approvals)) },
                navigationIcon = { BackButton() },
                scrollBehavior = scrollBehavior,
                colors = CustomColors.topBarColors,
            )
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = CustomColors.topBarColors.containerColor,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = innerPadding + PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                val containerColor = if (yolo) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
                val onContainer = if (yolo) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(containerColor)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.tool_approvals_yolo_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = onContainer,
                        )
                        Text(
                            text = stringResource(
                                if (yolo) R.string.tool_approvals_yolo_on else R.string.tool_approvals_yolo_off,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = onContainer,
                        )
                    }
                    Switch(
                        checked = yolo,
                        onCheckedChange = { wantOn ->
                            if (wantOn) pendingYoloEnable = true
                            else scope.launch { prefs.setYolo(false) }
                        },
                        colors = if (yolo) {
                            SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.error,
                                checkedTrackColor = MaterialTheme.colorScheme.error.copy(alpha = 0.3f),
                            )
                        } else {
                            SwitchDefaults.colors()
                        },
                    )
                }
            }

            item {
                Text(
                    text = stringResource(R.string.tool_approvals_header),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            if (granted.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.tool_approvals_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            } else {
                item {
                    CardGroup(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    ) {
                        granted.sorted().forEach { toolName ->
                            item(
                                headlineContent = { Text(toolName) },
                                trailingContent = {
                                    IconButton(onClick = { pendingRevoke.request(toolName) }) {
                                        Icon(
                                            imageVector = HugeIcons.Cancel01,
                                            contentDescription = stringResource(R.string.tool_approvals_revoke),
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
                item {
                    TextButton(
                        onClick = { pendingRevokeAll.request() },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) {
                        Text(stringResource(R.string.tool_approvals_revoke_all))
                    }
                }
            }
        }
    }
}
