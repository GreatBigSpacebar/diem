package io.diem.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.Plan.Companion.simpleTitle
import core.diem.lib.entities.plan.category
import core.diem.lib.entities.plan.genericTags
import core.diem.lib.entities.plan.isHighlighted
import core.diem.lib.entities.plan.priority
import core.diem.lib.entities.plan.status
import core.diem.lib.entities.tag.ext.formalTag
import core.diem.lib.presentation.locus.planviewer.PlanViewerEvent
import io.diem.app.platform.PlatformBackHandler
import io.diem.app.state.PlanViewerUiState
import io.diem.app.theme.HighlightGold
import io.diem.app.theme.LocalDiemTokens
import io.diem.app.theme.accentColor
import io.diem.app.theme.readableInk
import io.diem.app.theme.softContainer
import io.diem.app.ui.components.DiemTagChip
import io.diem.app.ui.components.EmptyStatePanel
import io.diem.app.ui.components.PlanKindBadge
import io.diem.app.ui.components.PriorityIndicatorCircle
import io.diem.app.ui.components.TagActionKind
import io.diem.app.ui.components.TagChipAction
import io.diem.app.ui.components.displayLabel
import io.diem.app.ui.components.iconVector

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanViewerScreen(
    state: PlanViewerUiState,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onEvent: (PlanViewerEvent) -> Unit,
    onCreateAndAddTag: (String) -> Unit,
    onCreateAndSetCategory: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val entry = state.entry
    val plan = entry?.plan

    if (showBackButton) {
        PlatformBackHandler(enabled = true, onBack = onBack)
    }

    if (plan == null) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            EmptyStatePanel(
                title = if (state.isMissing) "Plan removed" else "Select a plan",
                subtitle = "Choose any task, group, phase, or project from the list to edit details, priority, status, notes, and tags.",
                icon = {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp).size(34.dp),
                        )
                    }
                },
            )
        }
        return
    }

    val planKey = entry.key
    var titleDraft by remember(planKey) { mutableStateOf(plan.simpleTitle) }
    var noteDraft by remember(planKey) { mutableStateOf(plan.note) }
    var tagSearch by remember(planKey) { mutableStateOf("") }
    var showPriorityMenu by remember { mutableStateOf(false) }
    var showStatusMenu by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showConvertMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(plan.simpleTitle) {
        if (titleDraft.isEmpty()) titleDraft = plan.simpleTitle
    }

    val hasUnsavedChanges = titleDraft != plan.simpleTitle || noteDraft != plan.note

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (showBackButton) {
                    IconButton(
                        onClick = {
                            if (hasUnsavedChanges) {
                                if (titleDraft != plan.simpleTitle) onEvent(PlanViewerEvent.SetTitle(titleDraft))
                                if (noteDraft != plan.note) onEvent(PlanViewerEvent.SetNote(noteDraft))
                            }
                            onBack()
                        },
                        modifier = Modifier.testTag("viewer_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                } else {
                    Spacer(Modifier.size(8.dp))
                }

                Box {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary.softContainer(),
                        onClick = { showConvertMenu = true },
                        modifier = Modifier.testTag("viewer_kind_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = plan.kind().iconVector,
                                contentDescription = "Change plan kind",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = plan.kind().name,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = showConvertMenu,
                        onDismissRequest = { showConvertMenu = false },
                    ) {
                        Plan.Kind.conversionOptions(plan.kind()).forEach { targetKind ->
                            DropdownMenuItem(
                                text = { Text("Convert to ${targetKind.name}") },
                                leadingIcon = { Icon(targetKind.iconVector, contentDescription = null) },
                                onClick = {
                                    onEvent(PlanViewerEvent.ConvertPlan(targetKind))
                                    showConvertMenu = false
                                },
                            )
                        }
                    }
                }

                Spacer(Modifier.weight(1f))

                if (hasUnsavedChanges) {
                    FilledTonalButton(
                        onClick = {
                            if (titleDraft != plan.simpleTitle) onEvent(PlanViewerEvent.SetTitle(titleDraft))
                            if (noteDraft != plan.note) onEvent(PlanViewerEvent.SetNote(noteDraft))
                        },
                        modifier = Modifier.testTag("viewer_save_button"),
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Save")
                    }
                }

                IconButton(
                    onClick = {
                        if (plan.isHighlighted) onEvent(PlanViewerEvent.RemoveHighlight)
                        else onEvent(PlanViewerEvent.HighlightPlan)
                    },
                    modifier = Modifier.testTag("viewer_highlight_button"),
                ) {
                    Icon(
                        imageVector = if (plan.isHighlighted) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                        contentDescription = if (plan.isHighlighted) "Remove highlight" else "Highlight",
                        tint = if (plan.isHighlighted) HighlightGold else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                IconButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.testTag("viewer_delete_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete plan",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // Breadcrumbs if nested
                if (state.breadcrumbs.size > 1) {
                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            state.breadcrumbs.forEachIndexed { idx, crumb ->
                                Text(
                                    text = crumb.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (idx == state.breadcrumbs.lastIndex) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                                if (idx < state.breadcrumbs.lastIndex) {
                                    Icon(
                                        Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                // Editable Title
                item {
                    OutlinedTextField(
                        value = titleDraft,
                        onValueChange = { titleDraft = it },
                        label = { Text("Title") },
                        textStyle = MaterialTheme.typography.titleLarge,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("viewer_title_input"),
                    )
                }

                // Info Blocks (Priority, Status, Category)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Priority Block
                        Box(modifier = Modifier.weight(1f)) {
                            InfoSelectorCard(
                                label = "PRIORITY",
                                value = "${plan.priority.name} (${plan.priority.rank})",
                                accent = plan.priority.accentColor,
                                onClick = { showPriorityMenu = true },
                                icon = {
                                    PriorityIndicatorCircle(
                                        priority = plan.priority,
                                        indicatorSize = 24.dp,
                                    )
                                },
                                modifier = Modifier.testTag("viewer_priority_selector"),
                            )
                            DropdownMenu(
                                expanded = showPriorityMenu,
                                onDismissRequest = { showPriorityMenu = false },
                            ) {
                                Priority.DefaultAvailablePriorities.forEach { p ->
                                    DropdownMenuItem(
                                        text = { Text("${p.name} (${p.rank})") },
                                        leadingIcon = { PriorityIndicatorCircle(p, indicatorSize = 20.dp) },
                                        onClick = {
                                            onEvent(PlanViewerEvent.SetPriority(p))
                                            showPriorityMenu = false
                                        },
                                    )
                                }
                            }
                        }

                        // Status Block
                        Box(modifier = Modifier.weight(1f)) {
                            InfoSelectorCard(
                                label = "STATUS",
                                value = plan.status.name,
                                accent = plan.status.accentColor,
                                onClick = { showStatusMenu = true },
                                icon = {
                                    Icon(
                                        Icons.Rounded.Style,
                                        contentDescription = null,
                                        tint = plan.status.accentColor.readableInk(),
                                        modifier = Modifier.size(22.dp),
                                    )
                                },
                                modifier = Modifier.testTag("viewer_status_selector"),
                            )
                            DropdownMenu(
                                expanded = showStatusMenu,
                                onDismissRequest = { showStatusMenu = false },
                            ) {
                                Status.DefaultAvailableStatuses.forEach { st ->
                                    DropdownMenuItem(
                                        text = { Text(st.name) },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Style, null, tint = st.accentColor)
                                        },
                                        onClick = {
                                            onEvent(PlanViewerEvent.SetStatus(st))
                                            showStatusMenu = false
                                        },
                                    )
                                }
                            }
                        }

                        // Category Block
                        Box(modifier = Modifier.weight(1f)) {
                            InfoSelectorCard(
                                label = "CATEGORY",
                                value = plan.category?.displayLabel() ?: "None",
                                accent = MaterialTheme.colorScheme.secondary,
                                onClick = { showCategoryMenu = true },
                                icon = {
                                    Icon(
                                        Icons.Rounded.Category,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary.readableInk(),
                                        modifier = Modifier.size(22.dp),
                                    )
                                },
                                modifier = Modifier.testTag("viewer_category_selector"),
                            )
                            DropdownMenu(
                                expanded = showCategoryMenu,
                                onDismissRequest = { showCategoryMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("None") },
                                    onClick = {
                                        onEvent(PlanViewerEvent.SetCategory(""))
                                        showCategoryMenu = false
                                    },
                                )
                                state.availableCategories.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat.displayLabel()) },
                                        leadingIcon = { Icon(Icons.Rounded.Category, null) },
                                        onClick = {
                                            onCreateAndSetCategory(cat.simpleName)
                                            showCategoryMenu = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // Editable Note
                item {
                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = { noteDraft = it },
                        label = { Text("Notes") },
                        placeholder = { Text("Add context, steps, links, or ideas...") },
                        textStyle = MaterialTheme.typography.bodyLarge,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 140.dp, max = 320.dp)
                            .testTag("viewer_note_input"),
                    )
                }

                // Tags Section
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.Tag,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Tags",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                }
                                if (plan.genericTags.isNotEmpty()) {
                                    TextButton(onClick = { onEvent(PlanViewerEvent.ClearTags) }) {
                                        Text("Clear all")
                                    }
                                }
                            }

                            // Attached tags
                            if (plan.genericTags.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    plan.genericTags.forEach { tag ->
                                        DiemTagChip(
                                            label = tag.displayLabel(),
                                            containerColor = MaterialTheme.colorScheme.primary.softContainer(),
                                            contentColor = MaterialTheme.colorScheme.primary.readableInk(),
                                            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                            trailingAction = TagChipAction(
                                                kind = TagActionKind.Remove,
                                                contentDescription = "Remove ${tag.displayLabel()}",
                                                onClick = { onEvent(PlanViewerEvent.RemoveTag(tag.tag)) },
                                            ),
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = tagSearch,
                                onValueChange = { tagSearch = it },
                                placeholder = { Text("Search or create tag...") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("viewer_tag_search_input"),
                            )

                            val attachedNames = plan.genericTags.map { it.tag }.toSet()
                            val queryFormal = tagSearch.trim().formalTag()
                            val suggestions = state.availableTags
                                .filterNot { it.tag in attachedNames }
                                .filter {
                                    queryFormal.isBlank() ||
                                        it.tag.contains(queryFormal) ||
                                        it.simpleName.lowercase().contains(tagSearch.trim().lowercase())
                                }
                            val exactExists = state.availableTags.any { it.tag == queryFormal } || queryFormal in attachedNames

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (tagSearch.isNotBlank() && !exactExists) {
                                    DiemTagChip(
                                        label = "Create \"${tagSearch.trim()}\"",
                                        leadingIcon = Icons.Rounded.Add,
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                        borderColor = MaterialTheme.colorScheme.tertiary,
                                        onClick = {
                                            onCreateAndAddTag(tagSearch.trim())
                                            tagSearch = ""
                                        },
                                    )
                                }
                                suggestions.forEach { tag ->
                                    DiemTagChip(
                                        label = tag.displayLabel(),
                                        trailingAction = TagChipAction(
                                            kind = TagActionKind.Add,
                                            contentDescription = "Add ${tag.displayLabel()}",
                                            onClick = {
                                                onEvent(PlanViewerEvent.AddTag(tag.tag))
                                                tagSearch = ""
                                            },
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }

                // Sub-plans summary (for Project / Phase / Group)
                val children = when (plan) {
                    is Plan.Project -> plan.phases
                    is Plan.GenericPlan -> plan.subPlans
                    else -> emptyList()
                }
                if (children.isNotEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Sub-Plans (${children.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                children.forEach { child ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        PlanKindBadge(kind = child.kind())
                                        Text(
                                            text = child.simpleTitle,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete ${plan.kind().name}?") },
            text = { Text("\"${plan.simpleTitle}\" will be permanently removed from Diem.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showDeleteConfirm = false
                        onEvent(PlanViewerEvent.DeletePlan(false))
                        onBack()
                    },
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun InfoSelectorCard(
    label: String,
    value: String,
    accent: Color,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = accent.softContainer(),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                fontFamily = LocalDiemTokens.current.monoFont,
                style = MaterialTheme.typography.labelSmall,
                color = accent.readableInk(),
                maxLines = 1,
            )
            icon()
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = accent.readableInk(),
                maxLines = 1,
            )
        }
    }
}
