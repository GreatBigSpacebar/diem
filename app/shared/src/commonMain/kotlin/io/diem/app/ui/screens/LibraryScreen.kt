package io.diem.app.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.isComplete
import core.diem.lib.entities.plan.isHighlighted
import io.diem.app.state.LibraryFilter
import io.diem.app.state.LibraryUiState
import io.diem.app.theme.softContainer
import io.diem.app.ui.components.CreatePlanDialog
import io.diem.app.ui.components.DiemBrandMark
import io.diem.app.ui.components.EmptyStatePanel
import io.diem.app.ui.components.PlanCard

@Composable
fun LibraryScreen(
    state: LibraryUiState,
    selectedPlanKey: String?,
    showCompactHeaderControls: Boolean,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    requestAbstractKey: (Any) -> String,
    onFilterChange: (LibraryFilter) -> Unit,
    onOpenPlan: (String) -> Unit,
    onCreatePlan: (Plan.Kind, String) -> Unit,
    onToggleHighlight: (Any, Boolean) -> Unit,
    onUpdateStatus: (Any, Status) -> Unit,
    onUpdatePriority: (Any, Priority) -> Unit,
    onDeletePlan: (Any) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("library_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create new plan")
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
                        text = "Library",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Projects, phases, groups, and standalone plans",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (showCompactHeaderControls) {
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle theme",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 8.dp),
            ) {
                items(LibraryFilter.entries) { filter ->
                    FilterChip(
                        selected = state.filter == filter,
                        onClick = { onFilterChange(filter) },
                        label = { Text(filter.label) },
                        border = BorderStroke(
                            1.dp,
                            if (state.filter == filter) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            if (state.plans.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyStatePanel(
                        title = "No ${state.filter.label.lowercase()} yet",
                        subtitle = "Structure bigger work into Projects, Phases, Groups, and Tasks.",
                        actionLabel = "Create Plan",
                        onAction = { showCreateDialog = true },
                        icon = {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.primary.softContainer(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Workspaces,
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
                        items = state.plans,
                        key = { requestAbstractKey(it.key) },
                    ) { entry ->
                        val absKey = requestAbstractKey(entry.key)
                        val plan = entry.plan
                        val childCount = when (plan) {
                            is Plan.Project -> plan.phases.size
                            is Plan.GenericPlan -> plan.subPlans.size
                            else -> 0
                        }
                        PlanCard(
                            plan = plan,
                            isSelected = absKey == selectedPlanKey,
                            showKindBadge = true,
                            subPlanCount = childCount,
                            onOpen = { onOpenPlan(absKey) },
                            onToggleComplete = {
                                val next = if (plan.isComplete) Status.Active else Status.Complete
                                onUpdateStatus(entry.key, next)
                            },
                            onToggleHighlight = { onToggleHighlight(entry.key, plan.isHighlighted) },
                            onUpdateStatus = { st -> onUpdateStatus(entry.key, st) },
                            onUpdatePriority = { p -> onUpdatePriority(entry.key, p) },
                            onDelete = { onDeletePlan(entry.key) },
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        val defaultKind = when (state.filter) {
            LibraryFilter.Projects -> Plan.Kind.Project
            LibraryFilter.Phases -> Plan.Kind.Phase
            LibraryFilter.Groups -> Plan.Kind.Group
            else -> Plan.Kind.Project
        }
        CreatePlanDialog(
            initialKind = defaultKind,
            allowKindSelection = true,
            onDismiss = { showCreateDialog = false },
            onCreate = { kind, title ->
                showCreateDialog = false
                onCreatePlan(kind, title)
            },
        )
    }
}
