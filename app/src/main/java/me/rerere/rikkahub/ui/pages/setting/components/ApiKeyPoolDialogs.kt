package me.rerere.rikkahub.ui.pages.setting.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import me.rerere.ai.provider.KeyPoolStrategy
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Setting07
import me.rerere.hugeicons.stroke.View
import me.rerere.hugeicons.stroke.ViewOff
import me.rerere.rikkahub.R

/** 添加 / 编辑单个密钥。只有两个字段：名称与密钥，密钥可切换明文。 */
@Composable
internal fun ApiKeyEditDialog(
    title: String,
    initialName: String,
    initialKey: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, key: String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var key by remember { mutableStateOf(initialKey) }
    var keyVisible by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.key_pool_name_label)) },
                    placeholder = { Text(initialName) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = { Text(stringResource(R.string.key_pool_key_label)) },
                    placeholder = { Text("sk-...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    visualTransformation = if (keyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { keyVisible = !keyVisible }) {
                            Icon(
                                imageVector = if (keyVisible) HugeIcons.ViewOff else HugeIcons.View,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, key) },
                enabled = key.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(stringResource(R.string.key_pool_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.key_pool_cancel))
            }
        },
    )
}

/** 路由策略：三张卡片，与上游一致。 */
@Composable
internal fun ApiKeyPoolSettingsDialog(
    initialStrategy: KeyPoolStrategy,
    onConfirm: (KeyPoolStrategy) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by remember { mutableStateOf(initialStrategy) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        icon = {
            Icon(
                imageVector = HugeIcons.Setting07,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        title = {
            Text(
                text = stringResource(R.string.key_pool_strategy_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.key_pool_strategy_section),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                StrategyCard(
                    strategy = KeyPoolStrategy.STICKY_UNTIL_FAILURE,
                    selected = selected,
                    onSelect = { selected = it },
                    title = stringResource(R.string.key_pool_strategy_sticky),
                    desc = stringResource(R.string.key_pool_strategy_sticky_desc),
                )
                StrategyCard(
                    strategy = KeyPoolStrategy.PRIORITY_FAILOVER,
                    selected = selected,
                    onSelect = { selected = it },
                    title = stringResource(R.string.key_pool_strategy_priority),
                    desc = stringResource(R.string.key_pool_strategy_priority_desc),
                )
                StrategyCard(
                    strategy = KeyPoolStrategy.ROUND_ROBIN,
                    selected = selected,
                    onSelect = { selected = it },
                    title = stringResource(R.string.key_pool_strategy_round_robin),
                    desc = stringResource(R.string.key_pool_strategy_round_robin_desc),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selected) },
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(stringResource(R.string.key_pool_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.key_pool_cancel))
            }
        },
    )
}

@Composable
private fun StrategyCard(
    strategy: KeyPoolStrategy,
    selected: KeyPoolStrategy,
    onSelect: (KeyPoolStrategy) -> Unit,
    title: String,
    desc: String,
) {
    val isSelected = strategy == selected
    Surface(
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        shape = RoundedCornerShape(16.dp),
        border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier.fillMaxWidth().clickable { onSelect(strategy) },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RadioButton(selected = isSelected, onClick = { onSelect(strategy) })
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
