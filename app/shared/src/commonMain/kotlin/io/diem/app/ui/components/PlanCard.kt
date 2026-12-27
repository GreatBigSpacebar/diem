package io.diem.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.Plan.Companion.simpleTitle
import core.diem.lib.entities.plan.category
import core.diem.lib.entities.plan.genericTags
import core.diem.lib.entities.plan.isComplete
import core.diem.lib.entities.plan.isHighlighted
import core.diem.lib.entities.plan.priority
import core.diem.lib.entities.plan.status
import io.diem.app.theme.HighlightGold
import io.diem.app.theme.accentColor
import io.diem.app.theme.readableInk
import io.diem.app.theme.softContainer

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun PlanCard(
    plan: Plan,
    isSelected: Boolean = false,
    showKindBadge: Boolean = false,
    subPlanCount: Int = 0,
    onOpen: () -> Unit,
    onToggleComplete: () -> Unit,
    onToggleHighlight: () -> Unit,
    onUpdateStatus: (Status) -> Unit,
    onUpdatePriority: (Priority) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var statusMenuExpanded by remember { mutableStateOf(false) }
    var priorityMenuExpanded by remember { mutableStateOf(false) }
    var overflowExpanded by remember { mutableStateOf(false) }

    val complete = plan.isComplete
    val cardBorder = if (isSelected) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }
    val cardColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("plan_card_${plan.title}"),
        shape = RoundedCornerShape(16.dp),
        color = cardColor,
        border = cardBorder,
        tonalElevation = if (isSelected) 2.dp else 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            // Main content area
            Column(
                modifier = Modifier
                    .weight(1f)
                    .combinedClickable(
                        onClick = onOpen,
                        onLongClick = { overflowExpanded = true },
                    )
                    .padding(start = 4.dp, top = 6.dp, bottom = 10.dp, end = 6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onToggleComplete,
                        modifier = Modifier.testTag("plan_toggle_complete"),
                    ) {
                        Icon(
                            imageVector = if (complete) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = if (complete) "Mark incomplete" else "Mark complete",
                            tint = if (complete) Status.Complete.accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        if (showKindBadge && plan.kind() != Plan.Kind.Task) {
                            PlanKindBadge(kind = plan.kind())
                            Spacer(Modifier.height(3.dp))
                        }
                        Text(
                            text = plan.simpleTitle.ifBlank { "Untitled" },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (complete) 0.58f else 1f),
                            textDecoration = if (complete) TextDecoration.LineThrough else TextDecoration.None,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    IconButton(
                        onClick = onToggleHighlight,
                        modifier = Modifier.testTag("plan_toggle_highlight"),
                    ) {
                        Icon(
                            imageVector = if (plan.isHighlighted) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                            contentDescription = if (plan.isHighlighted) "Remove highlight" else "Highlight plan",
                            tint = if (plan.isHighlighted) HighlightGold else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.size(21.dp),
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { overflowExpanded = true },
                            modifier = Modifier.testTag("plan_overflow_menu"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More actions",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = overflowExpanded,
                            onDismissRequest = { overflowExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Change Priority") },
                                leadingIcon = {
                                    PriorityIndicatorCircle(
                                        priority = plan.priority,
                                        isComplete = complete,
                                        indicatorSize = 18.dp,
                                    )
                                },
                                onClick = {
                                    overflowExpanded = false
                                    priorityMenuExpanded = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Change Status") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.Style,
                                        contentDescription = null,
                                        tint = plan.status.accentColor,
                                    )
                                },
                                onClick = {
                                    overflowExpanded = false
                                    statusMenuExpanded = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                },
                                onClick = {
                                    overflowExpanded = false
                                    onDelete()
                                },
                            )
                        }
                    }
                }

                if (plan.note.isNotBlank()) {
                    Text(
                        text = plan.note.trim().replace(Regex("\\s+"), " "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(start = 12.dp, end = 8.dp, bottom = 8.dp)
                            .alpha(if (complete) 0.65f else 1f),
                    )
                } else {
                    Spacer(Modifier.height(2.dp))
                }

                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box {
                        StatusPill(
                            status = plan.status,
                            onClick = { statusMenuExpanded = true },
                        )
                        DropdownMenu(
                            expanded = statusMenuExpanded,
                            onDismissRequest = { statusMenuExpanded = false },
                        ) {
                            Status.DefaultAvailableStatuses.forEach { st ->
                                DropdownMenuItem(
                                    text = { Text(st.name) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Style,
                                            contentDescription = null,
                                            tint = st.accentColor,
                                        )
                                    },
                                    onClick = {
                                        onUpdateStatus(st)
                                        statusMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }

                    plan.category?.let { cat ->
                        DiemTagChip(
                            label = cat.displayLabel(),
                            leadingIcon = Icons.Rounded.Category,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    if (subPlanCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondary.softContainer(),
                        ) {
                            Text(
                                text = "$subPlanCount items",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary.readableInk(),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            )
                        }
                    }

                    plan.genericTags.take(4).forEach { tag ->
                        val pColor = MaterialTheme.colorScheme.primary
                        DiemTagChip(
                            label = tag.displayLabel(),
                            containerColor = pColor.softContainer(),
                            contentColor = pColor.readableInk(),
                            borderColor = pColor.copy(alpha = 0.25f),
                        )
                    }

                    if (plan.genericTags.size > 4) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                text = "+${plan.genericTags.size - 4}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            // Iconic Diem right-side Priority stripe & rank rail
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.outlineVariant),
            ) {
                PriorityIndicatorRail(
                    priority = plan.priority,
                    isComplete = complete,
                    onClick = { priorityMenuExpanded = true },
                    modifier = Modifier.fillMaxHeight().fillMaxWidth(),
                )
                DropdownMenu(
                    expanded = priorityMenuExpanded,
                    onDismissRequest = { priorityMenuExpanded = false },
                ) {
                    Priority.DefaultAvailablePriorities.forEach { p ->
                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(p.name, modifier = Modifier.weight(1f, fill = false))
                                    Text(
                                        p.rank,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = p.accentColor.readableInk(),
                                    )
                                }
                            },
                            leadingIcon = {
                                PriorityIndicatorCircle(priority = p, indicatorSize = 20.dp)
                            },
                            onClick = {
                                onUpdatePriority(p)
                                priorityMenuExpanded = false
                            },
                        )
                    }
                }
            }
        }
    }
}
