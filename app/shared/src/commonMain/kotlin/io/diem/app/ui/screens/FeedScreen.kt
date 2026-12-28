package io.diem.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import core.diem.lib.domain.FeedCard
import core.diem.lib.domain.FeedGroup
import core.diem.lib.domain.formatInstantShort
import core.diem.lib.entities.Status
import core.diem.lib.model.ItemId
import core.diem.lib.model.WorkspaceId
import io.diem.app.state.DiemUiState
import io.diem.app.ui.components.PriorityIndicatorRail

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeedScreen(
    state: DiemUiState,
    workspaceFilter: WorkspaceId?,
    onDone: (ItemId) -> Unit,
    onStartNow: (ItemId) -> Unit,
    onSnooze: (ItemId, Int) -> Unit,
    onSelectItem: (ItemId) -> Unit,
    onRequestSchedule: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cards = remember(
        state.items, state.blocks, state.presets, state.snoozes, state.settings, workspaceFilter,
    ) {
        state.feedCards(workspaceFilter = workspaceFilter)
    }
    val grouped = remember(cards) { cards.groupBy { it.group } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).widthIn(min = 180.dp)) {
                    Text(
                        text = if (workspaceFilter == null) "Global Feed" else "${state.workspaceNames[workspaceFilter] ?: "Workspace"} Feed",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = "Ranked suggestions: now, at risk, upcoming, then window-matched undated tasks.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = onRequestSchedule,
                    modifier = Modifier.testTag("feed_schedule_button"),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Schedule", maxLines = 1, softWrap = false)
                }
            }
        }

        if (cards.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp),
                        )
                        Text("You're clear for now", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Add Tasks with deadlines to auto-schedule, or undated Tasks to appear as suggestions inside matching windows.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        FeedGroup.entries.forEach { group ->
            val groupCards = grouped[group].orEmpty()
            if (groupCards.isNotEmpty()) {
                item(key = "hdr_${group.name}") {
                    Text(
                        text = group.label().uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (group == FeedGroup.AT_RISK) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                items(groupCards, key = { it.id }) { card ->
                    FeedActionCard(
                        card = card,
                        timeZone = state.timeZone,
                        onSelect = { onSelectItem(card.itemId) },
                        onDone = { onDone(card.itemId) },
                        onStart = { onStartNow(card.itemId) },
                        onSnooze = { hours -> onSnooze(card.itemId, hours) },
                        modifier = Modifier.widthIn(max = 760.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeedActionCard(
    card: FeedCard,
    timeZone: kotlinx.datetime.TimeZone,
    onSelect: () -> Unit,
    onDone: () -> Unit,
    onStart: () -> Unit,
    onSnooze: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            width = 1.dp,
            color = if (card.isAtRisk) MaterialTheme.colorScheme.error.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant,
        ),
        onClick = onSelect,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            val cardTask = card.task
            if (cardTask != null) {
                PriorityIndicatorRail(
                    priority = cardTask.priority,
                    isComplete = cardTask.status == Status.Complete,
                    modifier = Modifier.width(34.dp).fillMaxHeight(),
                )
            }
            Column(
                modifier = Modifier.weight(1f).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (card.isAtRisk) {
                        Icon(
                            Icons.Rounded.WarningAmber,
                            contentDescription = "At risk",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(card.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                }
                val timeHint = card.block?.let {
                    " • ${formatInstantShort(it.start, timeZone)} → ${formatInstantShort(it.end, timeZone)}"
                }.orEmpty()
                Text(
                    text = card.subtitle + timeHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    if (card.task != null) {
                        Button(onClick = onDone) {
                            Icon(Icons.Rounded.CheckCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Done", maxLines = 1, softWrap = false)
                        }
                        FilledTonalButton(onClick = onStart) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Start", maxLines = 1, softWrap = false)
                        }
                    }
                    OutlinedButton(onClick = { onSnooze(1) }) {
                        Icon(Icons.Rounded.Snooze, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Snooze", maxLines = 1, softWrap = false)
                    }
                    TextButton(onClick = { onSnooze(4) }) {
                        Text("Not now", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

private fun FeedGroup.label(): String = when (this) {
    FeedGroup.NOW -> "Now"
    FeedGroup.AT_RISK -> "At Risk & Unschedulable"
    FeedGroup.UPCOMING -> "Upcoming"
    FeedGroup.SUGGESTED -> "Suggested (Undated)"
}
