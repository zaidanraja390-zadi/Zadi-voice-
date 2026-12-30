package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.CustomShortcutEntity
import com.example.data.ShortcutActionTemplate
import com.example.data.ShortcutStep
import com.example.ui.components.GlassCard
import com.example.ui.theme.ZadiCyan
import com.example.ui.theme.ZadiDanger

@Composable
fun AutomationScreen(
    shortcuts: List<CustomShortcutEntity>,
    onSaveShortcut: (CustomShortcutEntity) -> Unit,
    onToggleShortcut: (CustomShortcutEntity, Boolean) -> Unit,
    onDeleteShortcut: (CustomShortcutEntity) -> Unit,
    onRunShortcut: (CustomShortcutEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var editingShortcut by remember { mutableStateOf<CustomShortcutEntity?>(null) }
    var showBuilderDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(12.dp))

            Text(
                text = "Voice Shortcuts",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Chain approved Android actions under a custom phrase",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(14.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 96.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(shortcuts, key = { it.id }) { shortcut ->
                    val steps = remember(shortcut.stepsEncoded) {
                        ShortcutStep.decodeAll(shortcut.stepsEncoded)
                    }
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.AutoAwesome,
                                            contentDescription = null,
                                            tint = ZadiCyan,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = shortcut.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = "Say: \"${shortcut.triggerPhrase}\"",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                Switch(
                                    checked = shortcut.enabled,
                                    onCheckedChange = { onToggleShortcut(shortcut, it) },
                                    modifier = Modifier.testTag("toggle_shortcut_${shortcut.id}")
                                )
                            }

                            Text(
                                text = steps.joinToString("  →  ") { step ->
                                    val label = ShortcutActionTemplate.entries
                                        .firstOrNull { it.key == step.templateKey }?.label ?: step.templateKey
                                    if (step.param.isNotBlank()) "$label (${step.param})" else label
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (shortcut.requireConfirmation) "Asks confirmation" else "Instant run",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onRunShortcut(shortcut) },
                                        modifier = Modifier.testTag("run_shortcut_${shortcut.id}")
                                    ) {
                                        Icon(
                                            Icons.Filled.PlayArrow,
                                            contentDescription = "Run shortcut now",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            editingShortcut = shortcut
                                            showBuilderDialog = true
                                        },
                                        modifier = Modifier.testTag("edit_shortcut_${shortcut.id}")
                                    ) {
                                        Icon(
                                            Icons.Filled.Edit,
                                            contentDescription = "Edit shortcut",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteShortcut(shortcut) },
                                        modifier = Modifier.testTag("delete_shortcut_${shortcut.id}")
                                    ) {
                                        Icon(
                                            Icons.Filled.Delete,
                                            contentDescription = "Delete shortcut",
                                            tint = ZadiDanger
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingShortcut = null
                showBuilderDialog = true
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_shortcut_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Create custom shortcut")
        }
    }

    if (showBuilderDialog) {
        ShortcutBuilderDialog(
            existing = editingShortcut,
            onDismiss = { showBuilderDialog = false },
            onSave = {
                onSaveShortcut(it)
                showBuilderDialog = false
            }
        )
    }
}

@Composable
private fun ShortcutBuilderDialog(
    existing: CustomShortcutEntity?,
    onDismiss: () -> Unit,
    onSave: (CustomShortcutEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var trigger by remember { mutableStateOf(existing?.triggerPhrase.orEmpty()) }
    var requireConfirm by remember { mutableStateOf(existing?.requireConfirmation ?: false) }
    val steps = remember {
        mutableStateListOf<ShortcutStep>().apply {
            if (existing != null) {
                addAll(ShortcutStep.decodeAll(existing.stepsEncoded))
            } else {
                add(ShortcutStep(ShortcutActionTemplate.OPEN_APP.key, "YouTube"))
            }
        }
    }
    var actionMenuExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New Voice Shortcut" else "Edit Shortcut") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Shortcut name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("shortcut_name_input")
                )
                OutlinedTextField(
                    value = trigger,
                    onValueChange = { trigger = it },
                    label = { Text("Trigger phrase") },
                    placeholder = { Text("e.g., start night mode") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("shortcut_trigger_input")
                )

                Text(
                    "Action sequence",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                steps.forEachIndexed { idx, step ->
                    val template = ShortcutActionTemplate.entries.firstOrNull { it.key == step.templateKey }
                        ?: ShortcutActionTemplate.OPEN_APP
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${idx + 1}. ${template.label}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Row {
                                    if (idx > 0) {
                                        IconButton(onClick = {
                                            val item = steps.removeAt(idx)
                                            steps.add(idx - 1, item)
                                        }) {
                                            Icon(Icons.Filled.ArrowUpward, contentDescription = "Move step up", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    if (idx < steps.lastIndex) {
                                        IconButton(onClick = {
                                            val item = steps.removeAt(idx)
                                            steps.add(idx + 1, item)
                                        }) {
                                            Icon(Icons.Filled.ArrowDownward, contentDescription = "Move step down", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    IconButton(onClick = { if (steps.size > 1) steps.removeAt(idx) }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Remove step", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            if (template.needsParam) {
                                OutlinedTextField(
                                    value = step.param,
                                    onValueChange = { updated -> steps[idx] = step.copy(param = updated) },
                                    placeholder = { Text(template.paramHint) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                Box {
                    OutlinedButton(
                        onClick = { actionMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Approved Action")
                    }
                    DropdownMenu(
                        expanded = actionMenuExpanded,
                        onDismissRequest = { actionMenuExpanded = false }
                    ) {
                        ShortcutActionTemplate.entries.forEach { tpl ->
                            DropdownMenuItem(
                                text = { Text(tpl.label) },
                                onClick = {
                                    steps.add(ShortcutStep(tpl.key, if (tpl == ShortcutActionTemplate.VOLUME_SET) "40" else ""))
                                    actionMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { requireConfirm = !requireConfirm }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Confirm before running", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = requireConfirm, onCheckedChange = { requireConfirm = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safeName = name.trim().ifBlank { "Custom Shortcut" }
                    val safeTrigger = trigger.trim().lowercase().ifBlank { safeName.lowercase() }
                    onSave(
                        CustomShortcutEntity(
                            id = existing?.id ?: 0L,
                            name = safeName,
                            triggerPhrase = safeTrigger,
                            stepsEncoded = ShortcutStep.encodeAll(steps.toList()),
                            enabled = existing?.enabled ?: true,
                            requireConfirmation = requireConfirm
                        )
                    )
                },
                modifier = Modifier.testTag("save_shortcut_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
