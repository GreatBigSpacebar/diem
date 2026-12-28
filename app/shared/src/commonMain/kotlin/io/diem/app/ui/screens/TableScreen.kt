package io.diem.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import core.diem.lib.domain.CellValue
import core.diem.lib.domain.TableEngine
import core.diem.lib.domain.TableRow
import core.diem.lib.model.ColumnId
import core.diem.lib.model.Filter
import core.diem.lib.model.GroupBy
import core.diem.lib.model.ItemId
import core.diem.lib.model.ItemType
import core.diem.lib.model.SavedView
import core.diem.lib.model.SortSpec
import core.diem.lib.model.Task
import core.diem.lib.model.defaultTableColumns
import io.diem.app.state.DiemUiState
import io.diem.app.theme.accentColor
import io.diem.app.theme.readableInk
import io.diem.app.ui.components.ItemTypeBadge
import io.diem.app.ui.components.PriorityIndicatorCircle
import io.diem.app.ui.components.StatusPill
import io.diem.app.ui.components.iconVector

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TableScreen(
    state: DiemUiState,
    view: SavedView,
    onUpdateView: (SavedView) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleExpand: (ItemId) -> Unit,
    onSelectItem: (ItemId) -> Unit,
    onCreateItem: (ItemType, String) -> Unit,
    onOpenFilterDialog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = remember(state.items, state.blocks, state.customFields, state.workspaces, state.settings.timeZoneId) {
        state.tableContext()
    }
    val rows = remember(view, ctx, state.expandedTaskIds, state.searchQuery) {
        TableEngine.buildRows(view, ctx, state.expandedTaskIds, state.searchQuery)
    }

    var newTitle by remember { mutableStateOf("") }
    var newType by remember { mutableStateOf(ItemType.TASK) }
    var showTypeMenu by remember { mutableStateOf(false) }
    var showGroupMenu by remember { mutableStateOf(false) }
    var showColumnsMenu by remember { mutableStateOf(false) }
    val horizontalScroll = rememberScrollState()

    val workspaceCustomFields = remember(state.customFields, view.workspaceId) {
        state.customFields.filter { view.workspaceId == null || it.workspaceId == view.workspaceId }
    }
    val availableColumns = remember(workspaceCustomFields) {
        defaultTableColumns() + workspaceCustomFields.map { ColumnId.Custom(it.id) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Quick create bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box {
                OutlinedButton(
                    onClick = { showTypeMenu = true },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.height(48.dp).testTag("table_create_type_button"),
                ) {
                    Icon(newType.iconVector, contentDescription = newType.name, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = newType.name.lowercase().replaceFirstChar { it.uppercase() },
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                DropdownMenu(expanded = showTypeMenu, onDismissRequest = { showTypeMenu = false }) {
                    ItemType.entries.forEach { t ->
                        DropdownMenuItem(
                            text = { Text(t.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            leadingIcon = { Icon(t.iconVector, contentDescription = null) },
                            onClick = {
                                newType = t
                                showTypeMenu = false
                            },
                        )
                    }
                }
            }
            OutlinedTextField(
                value = newTitle,
                onValueChange = { newTitle = it },
                placeholder = {
                    Text(
                        text = "New ${newType.name.lowercase()}...",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("table_new_item_input"),
            )
            FilledTonalButton(
                onClick = {
                    onCreateItem(newType, newTitle)
                    newTitle = ""
                },
                enabled = newTitle.isNotBlank(),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.height(48.dp).testTag("table_add_item_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add item")
            }
        }

        // Toolbar: search, type toggles, filter, group, columns
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier.width(190.dp).testTag("table_search_input"),
            )

            ItemType.entries.forEach { t ->
                val active = t in view.includedTypes
                FilterChip(
                    selected = active,
                    onClick = {
                        val next = if (active) view.includedTypes - t else view.includedTypes + t
                        if (next.isNotEmpty()) onUpdateView(view.copy(includedTypes = next))
                    },
                    label = {
                        Text(
                            text = t.name.lowercase().replaceFirstChar { it.uppercase() },
                            maxLines = 1,
                            softWrap = false,
                        )
                    },
                    leadingIcon = {
                        Icon(t.iconVector, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                )
            }

            OutlinedButton(
                onClick = onOpenFilterDialog,
                modifier = Modifier.testTag("table_filter_button"),
            ) {
                Icon(Icons.Rounded.FilterList, contentDescription = "Filter", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Filter", maxLines = 1, softWrap = false)
            }

            Box {
                OutlinedButton(
                    onClick = { showGroupMenu = true },
                    modifier = Modifier.testTag("table_group_button"),
                ) {
                    Text(
                        text = "Group: ${view.groupBy.name.lowercase().replaceFirstChar { it.uppercase() }}",
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                DropdownMenu(expanded = showGroupMenu, onDismissRequest = { showGroupMenu = false }) {
                    GroupBy.entries.forEach { g ->
                        DropdownMenuItem(
                            text = { Text(g.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            onClick = {
                                onUpdateView(view.copy(groupBy = g))
                                showGroupMenu = false
                            },
                        )
                    }
                }
            }

            Box {
                OutlinedButton(
                    onClick = { showColumnsMenu = true },
                    modifier = Modifier.testTag("table_columns_button"),
                ) {
                    Icon(Icons.Rounded.ViewColumn, contentDescription = "Columns", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Columns", maxLines = 1, softWrap = false)
                }
                DropdownMenu(expanded = showColumnsMenu, onDismissRequest = { showColumnsMenu = false }) {
                    availableColumns.forEach { col ->
                        val label = TableEngine.columnLabel(col, ctx.fieldsById)
                        val visible = col in view.columns
                        DropdownMenuItem(
                            text = { Text(if (visible) "✓ $label" else label) },
                            onClick = {
                                val next = if (visible) view.columns - col else view.columns + col
                                if (next.isNotEmpty()) onUpdateView(view.copy(columns = next))
                            },
                        )
                    }
                }
            }
        }

        // Active filter & sort summary strip
        val hasActiveFilter = view.filter != Filter.All
        val activeSort = view.sort
        if (hasActiveFilter || activeSort != null) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (hasActiveFilter) {
                    FilterChip(
                        selected = true,
                        onClick = { onUpdateView(view.copy(filter = Filter.All)) },
                        label = {
                            Text(
                                text = "Filter: ${view.filter.summary(ctx.workspaceNames, ctx.itemTitles)}",
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        trailingIcon = {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear filter", modifier = Modifier.size(14.dp))
                        },
                    )
                }
                if (activeSort != null) {
                    val colLabel = TableEngine.columnLabel(activeSort.columnId, ctx.fieldsById)
                    val dir = if (activeSort.ascending) "↑" else "↓"
                    FilterChip(
                        selected = false,
                        onClick = { onUpdateView(view.copy(sort = null)) },
                        label = {
                            Text(
                                text = "Sort: $colLabel $dir",
                                maxLines = 1,
                                softWrap = false,
                            )
                        },
                        trailingIcon = {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear sort", modifier = Modifier.size(14.dp))
                        },
                    )
                }
            }
        }

        // Data Table surface
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxSize().horizontalScroll(horizontalScroll)) {
                // Header Row
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        view.columns.forEach { col ->
                            val isSorted = view.sort?.columnId == col
                            val label = TableEngine.columnLabel(col, ctx.fieldsById)
                            Surface(
                                color = androidx.compose.ui.graphics.Color.Transparent,
                                onClick = {
                                    val nextSort = if (isSorted) {
                                        SortSpec(col, ascending = !(view.sort?.ascending ?: true))
                                    } else {
                                        SortSpec(col, ascending = true)
                                    }
                                    onUpdateView(view.copy(sort = nextSort))
                                },
                                modifier = Modifier.width(columnWidth(col)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = label.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSorted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (isSorted) {
                                        Icon(
                                            imageVector = if (view.sort?.ascending == true) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                                            contentDescription = "Sort direction",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(13.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                if (rows.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(36.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No matching items yet. Create a Task, Event, or Window above.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 84.dp),
                    ) {
                        items(rows, key = { it.item.id }) { row ->
                            val groupHeader = row.groupHeader
                            if (groupHeader != null) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = groupHeader,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                            TableDataRow(
                                row = row,
                                columns = view.columns,
                                ctx = ctx,
                                selected = state.selectedItemId == row.item.id,
                                onToggleExpand = { onToggleExpand(row.item.id) },
                                onClick = { onSelectItem(row.item.id) },
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TableDataRow(
    row: TableRow,
    columns: List<ColumnId>,
    ctx: core.diem.lib.domain.TableContext,
    selected: Boolean,
    onToggleExpand: () -> Unit,
    onClick: () -> Unit,
) {
    val bg = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    Surface(color = bg, onClick = onClick) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            columns.forEach { col ->
                Box(
                    modifier = Modifier
                        .width(columnWidth(col))
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    when (col) {
                        ColumnId.Title -> {
                            Row(
                                modifier = Modifier.padding(start = (row.depth * 18).dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (row.isParent) {
                                    IconButton(onClick = onToggleExpand) {
                                        Icon(
                                            imageVector = if (row.isExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ChevronRight,
                                            contentDescription = if (row.isExpanded) "Collapse" else "Expand",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = row.item.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (row.isParent) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        ColumnId.Type -> ItemTypeBadge(row.item.type)
                        ColumnId.Status -> {
                            val st = row.effectiveStatus
                            if (st != null) StatusPill(st)
                        }
                        ColumnId.Priority -> {
                            val task = row.item as? Task
                            if (task != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    PriorityIndicatorCircle(task.priority, indicatorSize = 14.dp)
                                    Text(
                                        text = task.priority.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = task.priority.accentColor.readableInk(),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                        ColumnId.Progress -> {
                            val prog = row.progress
                            if (prog != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    LinearProgressIndicator(
                                        progress = { prog.ratio },
                                        modifier = Modifier.width(48.dp).height(6.dp),
                                    )
                                    Text(prog.label, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        ColumnId.BlockedBy -> {
                            if (row.blockingIds.isNotEmpty()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.Block,
                                        contentDescription = "Blocked",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = row.blockingIds.joinToString(", ") { ctx.itemTitles[it] ?: it },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        else -> {
                            val cell = TableEngine.extractCell(row.item, col, ctx)
                            val text = when (cell) {
                                is CellValue.Text -> cell.value
                                is CellValue.Timestamp -> cell.label
                                is CellValue.Number -> cell.label
                                is CellValue.Bool -> if (cell.value) "Yes" else "No"
                                is CellValue.PriorityValue -> cell.priority.name
                                is CellValue.StatusValue -> cell.status.name
                                null -> ""
                            }
                            if (text.isNotEmpty()) {
                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun columnWidth(col: ColumnId) = when (col) {
    ColumnId.Title -> 220.dp
    ColumnId.Type -> 96.dp
    ColumnId.Tags -> 140.dp
    ColumnId.Status -> 118.dp
    ColumnId.Priority -> 112.dp
    ColumnId.Progress -> 108.dp
    ColumnId.BlockedBy -> 150.dp
    ColumnId.Start, ColumnId.End, ColumnId.SafeBy, ColumnId.DueBy -> 124.dp
    ColumnId.Rule -> 190.dp
    is ColumnId.Custom -> 130.dp
}
