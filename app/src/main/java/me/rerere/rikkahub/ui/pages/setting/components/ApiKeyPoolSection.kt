package me.rerere.rikkahub.ui.pages.setting.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.uuid.Uuid
import me.rerere.ai.provider.ApiKeyEntry
import me.rerere.ai.provider.KeyPoolStrategy
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Add01
import me.rerere.hugeicons.stroke.Delete01
import me.rerere.hugeicons.stroke.FilterHorizontal
import me.rerere.hugeicons.stroke.Key01
import me.rerere.hugeicons.stroke.View
import me.rerere.hugeicons.stroke.ViewOff
import me.rerere.rikkahub.R
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.ui.theme.CustomColors
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.koinInject

/**
 * API 密钥池：一个 provider 可以挂多个 key，按策略挑一个用。
 *
 * 数据存在 Settings.keyPools / keyPoolStrategies 里（providerId → 列表/策略），
 * 不塞进 ProviderSetting —— 这样不用动 ai 模块的序列化结构，
 * 老配置里只有单个 apiKey 的用户完全不受影响。
 */
@Composable
fun ApiKeyPoolSection(
    providerId: Uuid,
    providerName: String,
    modifier: Modifier = Modifier,
    /** true = 只渲染顶部那一行「添加 API 密钥」按钮；false = 完整面板（标题 + 列表） */
    compact: Boolean = false,
) {
    val settingsStore: SettingsStore = koinInject()
    val scope = rememberCoroutineScope()
    val settings by settingsStore.settingsFlow.collectAsStateWithLifecycle()

    val pool = settings.keyPools[providerId].orEmpty()
    val strategy = settings.keyPoolStrategies[providerId] ?: KeyPoolStrategy.STICKY_UNTIL_FAILURE

    var showAdd by remember { mutableStateOf(false) }
    var showStrategy by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ApiKeyEntry?>(null) }

    fun updatePool(next: List<ApiKeyEntry>) {
        scope.launch {
            settingsStore.update { it.copy(keyPools = it.keyPools + (providerId to next)) }
        }
    }

    if (compact) {
        // 顶部快捷入口：LastChat 就是这么放的 ——「名称」下面只有一个「添加 API 密钥」，
        // 不再单独给一个 API Key 输入框（那样等于两个入口）
        Surface(
            color = CustomColors.listItemColors.containerColor,
            shape = RoundedCornerShape(16.dp),
            modifier = modifier.fillMaxWidth().clickable { showAdd = true },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(HugeIcons.Add01, contentDescription = null)
                Text(
                    text = stringResource(R.string.key_pool_add),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        if (showAdd) {
            ApiKeyEditDialog(
                initialName = "",
                initialKey = "",
                isEdit = false,
                onDismiss = { showAdd = false },
                onConfirm = { name, key ->
                    updatePool(pool + ApiKeyEntry(name = name, key = key))
                    showAdd = false
                },
            )
        }
        return
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.key_pool_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = providerName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { showStrategy = true }) {
                Icon(HugeIcons.FilterHorizontal, contentDescription = stringResource(R.string.key_pool_strategy))
            }
            IconButton(onClick = { showAdd = true }) {
                Icon(HugeIcons.Add01, contentDescription = stringResource(R.string.key_pool_add))
            }
        }

        Spacer(Modifier.padding(top = 8.dp))

        if (pool.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = CustomColors.listItemColors.containerColor),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = HugeIcons.Key01,
                        contentDescription = null,
                        modifier = Modifier.size(36.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.key_pool_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = { showAdd = true }) {
                        Icon(
                            imageVector = HugeIcons.Add01,
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.IconSize),
                        )
                        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        Text(stringResource(R.string.key_pool_add))
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                pool.forEachIndexed { index, entry ->
                    KeyPoolRow(
                        index = index + 1,
                        entry = entry,
                        onClick = { editing = entry },
                        onDelete = { updatePool(pool.filterNot { it.id == entry.id }) },
                    )
                }
            }
        }
    }

    if (showAdd || editing != null) {
        val target = editing
        ApiKeyEditDialog(
            initialName = target?.name.orEmpty(),
            initialKey = target?.key.orEmpty(),
            isEdit = target != null,
            onDismiss = {
                showAdd = false
                editing = null
            },
            onConfirm = { name, key ->
                if (target == null) {
                    updatePool(pool + ApiKeyEntry(name = name, key = key))
                } else {
                    updatePool(pool.map { if (it.id == target.id) it.copy(name = name, key = key) else it })
                }
                showAdd = false
                editing = null
            },
        )
    }

    if (showStrategy) {
        KeyPoolStrategyDialog(
            current = strategy,
            onDismiss = { showStrategy = false },
            onConfirm = { chosen ->
                scope.launch {
                    settingsStore.update {
                        it.copy(keyPoolStrategies = it.keyPoolStrategies + (providerId to chosen))
                    }
                }
                showStrategy = false
            },
        )
    }
}

@Composable
private fun KeyPoolRow(
    index: Int,
    entry: ApiKeyEntry,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        color = CustomColors.listItemColors.containerColor,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = index.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = entry.name.ifBlank { stringResource(R.string.key_pool_unnamed) },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                )
                Text(
                    text = maskKey(entry.key),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = HugeIcons.Delete01,
                    contentDescription = stringResource(R.string.key_pool_delete),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun ApiKeyEditDialog(
    initialName: String,
    initialKey: String,
    isEdit: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (name: String, key: String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var key by remember { mutableStateOf(initialKey) }
    var visible by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (isEdit) R.string.key_pool_edit_title else R.string.key_pool_add_title,
                ),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.key_pool_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = { Text(stringResource(R.string.key_pool_key_label)) },
                    singleLine = true,
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(
                                imageVector = if (visible) HugeIcons.ViewOff else HugeIcons.View,
                                contentDescription = null,
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name.trim(), key.trim()) },
                enabled = key.isNotBlank(),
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

@Composable
private fun KeyPoolStrategyDialog(
    current: KeyPoolStrategy,
    onDismiss: () -> Unit,
    onConfirm: (KeyPoolStrategy) -> Unit,
) {
    var selected by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.key_pool_strategy_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.key_pool_strategy_section),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                StrategyOption(
                    strategy = KeyPoolStrategy.STICKY_UNTIL_FAILURE,
                    selected = selected,
                    onSelect = { selected = it },
                )
                StrategyOption(
                    strategy = KeyPoolStrategy.PRIORITY_FAILOVER,
                    selected = selected,
                    onSelect = { selected = it },
                )
                StrategyOption(
                    strategy = KeyPoolStrategy.ROUND_ROBIN,
                    selected = selected,
                    onSelect = { selected = it },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selected) }) {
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
private fun StrategyOption(
    strategy: KeyPoolStrategy,
    selected: KeyPoolStrategy,
    onSelect: (KeyPoolStrategy) -> Unit,
) {
    val isSelected = strategy == selected
    Surface(
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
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
                    text = stringResource(strategyTitle(strategy)),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = stringResource(strategyDesc(strategy)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun strategyTitle(strategy: KeyPoolStrategy): Int = when (strategy) {
    KeyPoolStrategy.STICKY_UNTIL_FAILURE -> R.string.key_pool_strategy_sticky
    KeyPoolStrategy.PRIORITY_FAILOVER -> R.string.key_pool_strategy_priority
    KeyPoolStrategy.ROUND_ROBIN -> R.string.key_pool_strategy_round_robin
}

private fun strategyDesc(strategy: KeyPoolStrategy): Int = when (strategy) {
    KeyPoolStrategy.STICKY_UNTIL_FAILURE -> R.string.key_pool_strategy_sticky_desc
    KeyPoolStrategy.PRIORITY_FAILOVER -> R.string.key_pool_strategy_priority_desc
    KeyPoolStrategy.ROUND_ROBIN -> R.string.key_pool_strategy_round_robin_desc
}

/** 只露头尾各 3 位，中间打点；太短就整体打码。 */
private fun maskKey(key: String): String {
    if (key.length <= 8) return "•".repeat(key.length.coerceAtLeast(4))
    return key.take(3) + "•".repeat(8) + key.takeLast(3)
}
