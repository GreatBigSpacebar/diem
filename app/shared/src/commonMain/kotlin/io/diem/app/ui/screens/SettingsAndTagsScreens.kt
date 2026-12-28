package io.diem.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import core.diem.lib.model.AppSettings
import core.diem.lib.model.AutoPolicy
import core.diem.lib.model.CustomFieldDefinition
import core.diem.lib.model.SchedulerPreset
import core.diem.lib.model.Workspace
import io.diem.app.state.DiemUiState
import io.diem.app.ui.components.DiemTagChip
import io.diem.app.ui.components.TagActionKind
import io.diem.app.ui.components.TagChipAction

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagsManageScreen(
    state: DiemUiState,
    onCreateTag: (String) -> Unit,
    onDeleteTag: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var newTag by remember { mutableStateOf("") }
    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 720.dp)) {
                Text("Tags", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Shared tags used in tasks, events, windows, and filter rules.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = newTag,
                    onValueChange = { newTag = it },
                    placeholder = { Text("Create tag...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = {
                        onCreateTag(newTag)
                        newTag = ""
                    },
                    enabled = newTag.isNotBlank(),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add tag")
                }
            }
        }
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.widthIn(max = 720.dp),
            ) {
                state.tags.forEach { tag ->
                    DiemTagChip(
                        label = tag.simpleName,
                        trailingAction = TagChipAction(TagActionKind.Remove, "Delete ${tag.simpleName}") {
                            onDeleteTag(tag.tag)
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: DiemUiState,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onTogglePreset: (String) -> Unit,
    onEditPreset: (SchedulerPreset?) -> Unit,
    onDeletePreset: (String) -> Unit,
    onNewCustomField: () -> Unit,
    onEditCustomField: (CustomFieldDefinition) -> Unit,
    onDeleteCustomField: (String) -> Unit,
    onNewWorkspace: () -> Unit,
    onEditWorkspace: (Workspace) -> Unit,
    onDeleteWorkspace: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = state.settings
    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text("Settings & Configuration", style = MaterialTheme.typography.headlineSmall)
        }

        // Scheduler policies
        item {
            SettingsCard(title = "Automation Policies") {
                Text("Rescheduling when schedule is out of date", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AutoPolicy.entries.forEach { policy ->
                        FilterChip(
                            selected = s.reschedulePolicy == policy,
                            onClick = { onUpdateSettings { it.copy(reschedulePolicy = policy) } },
                            label = { Text(policy.label()) },
                        )
                    }
                }
                Text("Deadline inheritance on new dependency", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AutoPolicy.entries.forEach { policy ->
                        FilterChip(
                            selected = s.deadlineInheritancePolicy == policy,
                            onClick = { onUpdateSettings { it.copy(deadlineInheritancePolicy = policy) } },
                            label = { Text(policy.label()) },
                        )
                    }
                }
                Text(
                    "Default task estimate: ${s.defaultEstimateMinutes}m • Horizon: ${s.horizonDays} days • Timezone: ${state.timeZone.id}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Presets
        item {
            SettingsCard(title = "Scheduler Presets") {
                state.presets.forEach { preset ->
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = preset.enabled, onCheckedChange = { onTogglePreset(preset.id) })
                        Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${preset.maxDailyHours}h/day cap • ${preset.bufferMinutes}m buffer • ${preset.windowIds.size} window(s)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OutlinedButton(onClick = { onEditPreset(preset) }) {
                            Text("Edit", maxLines = 1, softWrap = false)
                        }
                        IconButton(onClick = { onDeletePreset(preset.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete preset", modifier = Modifier.size(18.dp))
                        }
                    }
                }
                OutlinedButton(onClick = { onEditPreset(null) }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New preset")
                }
            }
        }

        // Custom fields
        item {
            SettingsCard(title = "Custom Fields") {
                if (state.customFields.isEmpty()) {
                    Text(
                        "No custom fields yet. Add fields scoped to a workspace to extend the Table view.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    state.customFields.forEach { field ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                Text(
                                    text = field.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${field.type.name} • ${state.workspaceNames[field.workspaceId] ?: field.workspaceId}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            OutlinedButton(onClick = { onEditCustomField(field) }) {
                                Text("Edit", maxLines = 1, softWrap = false)
                            }
                            IconButton(onClick = { onDeleteCustomField(field.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete field", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                OutlinedButton(onClick = onNewCustomField) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add custom field")
                }
            }
        }

        // Workspaces
        item {
            SettingsCard(title = "Workspaces") {
                state.workspaces.forEach { ws ->
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = ws.name,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 6.dp),
                        )
                        OutlinedButton(onClick = { onEditWorkspace(ws) }) {
                            Text("Edit", maxLines = 1, softWrap = false)
                        }
                        if (state.workspaces.size > 1) {
                            IconButton(onClick = { onDeleteWorkspace(ws.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete workspace", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                OutlinedButton(onClick = onNewWorkspace) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New workspace")
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

private fun AutoPolicy.label(): String = when (this) {
    AutoPolicy.ASK -> "Ask me"
    AutoPolicy.AUTO -> "Automatic"
    AutoPolicy.MANUAL -> "Manual only"
}
