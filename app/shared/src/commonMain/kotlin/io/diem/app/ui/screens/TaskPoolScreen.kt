package io.diem.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.Plan.Companion.simpleTitle
import core.diem.lib.entities.plan.isComplete
import core.diem.lib.entities.plan.isHighlighted
import core.diem.lib.presentation.locus.taskpool.TaskPoolEvent
import io.diem.app.state.TaskFilter
import io.diem.app.state.TaskPoolUiState
import io.diem.app.state.TaskSort
import io.diem.app.theme.HighlightGold
import io.diem.app.theme.LocalDiemTokens
import io.diem.app.theme.accentColor
import io.diem.app.theme.softContainer
import io.diem.app.ui.components.CreatePlanDialog
import io.diem.app.ui.components.DiemBrandMark
import io.diem.app.ui.components.EmptyStatePanel
import io.diem.app.ui.components.PlanCard

@Composable
fun TaskPoolScreen(
    state: TaskPoolUiState,
    selectedPlanKey: String?,
    showCompactHeaderControls: Boolean,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    requestAbstractKey: (Any) -> String,
    onOpenPlan: (String) -> Unit,
    onCreateTask: (String) -> Unit,
    onFilterChange: (TaskFilter) -> Unit,
    onSortChange: (TaskSort) -> Unit,
    onEvent: (TaskPoolEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("task_pool_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create new task")
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(12.dp))

            // Editorial header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (showCompactHeaderControls) {
                    DiemBrandMark(size = 38.dp)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Task Pool",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Capture, prioritize, and execute",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box {
                    IconButton(
                        onClick = { sortMenuExpanded = true },
                        modifier = Modifier.testTag("task_sort_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = "Sort tasks",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false },
                    ) {
                        TaskSort.entries.forEach { order ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (state.sortOrder == order) "Sort: ${order.label} •" else "Sort: ${order.label}",
                                    )
                                },
                                onClick = {
                                    onSortChange(order)
                                    sortMenuExpanded = false
                                },
                            )
                        }
                    }
                }
                if (showCompactHeaderControls) {
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("theme_toggle_button"),
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle theme",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Compact live metrics strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatChip("Total", state.totalCount, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                StatChip("Active", state.activeCount, Status.Active.accentColor, Modifier.weight(1f))
                StatChip("Starred", state.highlightedCount, HighlightGold, Modifier.weight(1f))
                StatChip("Done", state.completeCount, Status.Complete.accentColor, Modifier.weight(1f))
            }

            Spacer(Modifier.height(12.dp))

            // Search bar
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = { q ->
                    if (q.isEmpty()) onEvent(TaskPoolEvent.LoadAllTasks)
                    else onEvent(TaskPoolEvent.SearchAllTasks(q))
                },
                placeholder = { Text("Search tasks, notes, or tags...") },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onEvent(TaskPoolEvent.LoadAllTasks) }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_search_input"),
            )

            Spacer(Modifier.height(10.dp))

            // Filter chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 8.dp),
            ) {
                items(TaskFilter.entries) { filter ->
                    FilterChip(
                        selected = state.activeFilter == filter,
                        onClick = { onFilterChange(filter) },
                        label = { Text(filter.label) },
                        border = BorderStroke(
                            1.dp,
                            if (state.activeFilter == filter) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            val visible = state.visibleTasks
            if (visible.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    val isFiltered = state.searchQuery.isNotBlank() || state.activeFilter != TaskFilter.All
                    EmptyStatePanel(
                        title = if (isFiltered) "No matching tasks" else "Your pool is clear",
                        subtitle = if (isFiltered) {
                            "Try clearing your search or switching filter pills."
                        } else {
                            "Create your first task and rank it with Diem's S–F priority rail."
                        },
                        actionLabel = if (isFiltered) "Show all tasks" else "New Task",
                        onAction = {
                            if (isFiltered) {
                                onFilterChange(TaskFilter.All)
                                onEvent(TaskPoolEvent.LoadAllTasks)
                            } else {
                                showCreateDialog = true
                            }
                        },
                        icon = {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.primary.softContainer(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Inbox,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(18.dp).size(34.dp),
                                )
                            }
                        },
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 92.dp),
                ) {
                    items(
                        items = visible,
                        key = { requestAbstractKey(it.key) },
                    ) { entry ->
                        val absKey = requestAbstractKey(entry.key)
                        val plan = entry.plan
                        PlanCard(
                            plan = plan,
                            isSelected = absKey == selectedPlanKey,
                            onOpen = { onOpenPlan(absKey) },
                            onToggleComplete = {
                                val next = if (plan.isComplete) Status.Active else Status.Complete
                                onEvent(TaskPoolEvent.SetTaskStatus(entry.key, next, plan.simpleTitle))
                            },
                            onToggleHighlight = {
                                if (plan.isHighlighted) {
                                    onEvent(TaskPoolEvent.UnhighlightTask(entry.key, plan.simpleTitle))
                                } else {
                                    onEvent(TaskPoolEvent.HighlightTask(entry.key, plan.simpleTitle))
                                }
                            },
                            onUpdateStatus = { st ->
                                onEvent(TaskPoolEvent.SetTaskStatus(entry.key, st, plan.simpleTitle))
                            },
                            onUpdatePriority = { p ->
                                onEvent(TaskPoolEvent.SetTaskPriority(entry.key, p, plan.simpleTitle))
                            },
                            onDelete = {
                                onEvent(TaskPoolEvent.DeleteTask(entry.key, plan.simpleTitle))
                            },
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreatePlanDialog(
            initialKind = core.diem.lib.entities.plan.Plan.Kind.Task,
            allowKindSelection = false,
            onDismiss = { showCreateDialog = false },
            onCreate = { _, title ->
                showCreateDialog = false
                onCreateTask(title)
            },
        )
    }
}

@Composable
private fun StatChip(
    label: String,
    count: Int,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = count.toString(),
                fontFamily = LocalDiemTokens.current.monoFont,
                style = MaterialTheme.typography.titleMedium,
                color = accent,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
