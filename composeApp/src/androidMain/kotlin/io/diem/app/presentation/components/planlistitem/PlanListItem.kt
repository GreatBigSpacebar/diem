/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */


package io.diem.app.presentation.components.planlistitem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.datasource.LoremIpsum
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEach
import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.dsl.NewPlan
import core.diem.lib.entities.plan.genericTags
import core.diem.lib.entities.plan.isComplete
import core.diem.lib.entities.plan.isHighlighted
import core.diem.lib.entities.plan.priority
import core.diem.lib.entities.plan.status
import core.diem.lib.entities.tag.Tag
import core.diem.lib.entities.tag.dsl.NewTag
import io.diem.app.presentation.components.priorityindicator.PriorityIndicatorBox
import io.diem.app.presentation.components.priorityindicator.PriorityIndicatorCircle
import io.diem.app.ui.components.dragtoreveal.DragToRevealContainer
import io.diem.app.ui.components.dragtoreveal.HorizontalDragValue
import io.diem.app.ui.theme.HighlightColor
import io.diem.app.ui.theme.bg
import io.diem.app.ui.theme.color
import io.diem.app.ui.theme.fg
import kotlinx.coroutines.CoroutineScope


@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun TaskListItem_PlanCard(
    modifier: Modifier = Modifier,
    task: Plan.Task = previewTasks.random(),
    onOpenTask: () -> Unit = {},
    onLongClick: () -> Unit = {},
    onDeleteTask: () -> Unit = {},
    onUpdateTaskStatus: (Status) -> Unit = {},
    onUpdateTaskPriority: (Priority) -> Unit = {},
    onMarkTaskComplete: () -> Unit = {},
    onClickPriority: (Priority) -> Unit = {},
    onClickStatus: (Status) -> Unit = {}
) {

    var priorityDropdownVisible by remember { mutableStateOf(false) }
    var statusDropdownVisible by remember { mutableStateOf(false) }
    var moreDropdownVisible by remember { mutableStateOf(false) }
    var height by remember { mutableStateOf(0.dp) }
    DragToRevealContainer(
        start = { _, _ ->
            val startAction = PlanListItemAction(label = "Delete Task",
                icon = Icons.Default.DeleteForever,
                backgroundColor = Color(0xFFC02004),
                foregroundColor = Color.White,
                callback = { onDeleteTask() })
            Row(
                Modifier
                    .fillMaxHeight()
                    .padding(4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                PlanListItemIconAction(startAction, modifier = Modifier.size(48.dp))
            }
        },
        end = { currentPosition: HorizontalDragValue, updatePosition: CoroutineScope.(HorizontalDragValue) -> Unit ->
            val endActions = listOf(
                PlanListItemAction(label = "Mark Task Complete",
                    icon = Icons.Default.DoneAll,
                    backgroundColor = Status.Complete.color,
                    foregroundColor = Color.White,
                    callback = { onMarkTaskComplete() }),
                PlanListItemAction(label = "More",
                    icon = Icons.Default.MoreHoriz,
                    backgroundColor = MaterialTheme.colorScheme.onSurface,
                    foregroundColor = Color.White,
                    callback = { moreDropdownVisible = true }),
            )
            Box(
                modifier = Modifier
                    .fillMaxHeight(),
                contentAlignment = Alignment.BottomStart
            ) {

                LazyHorizontalGrid(
                    rows = GridCells.Adaptive(52.dp),
                    modifier = Modifier
                        .padding(4.dp),
                    verticalArrangement = Arrangement.Bottom,
                    horizontalArrangement = Arrangement.Start
                ) {
                    items(endActions) {
                        PlanListItemIconAction(
                            action = it,
                            modifier = Modifier.size(48.dp),
                            showLabel = false
                        )
                    }
                }
            }
        }
    ) { _, _ ->

        PlanCardLayout(
            modifier = Modifier.combinedClickable(onClick = { onOpenTask() },
                onLongClick = { onLongClick() }),
            title = {
                Row(
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, top = 8.dp, end = 8.dp, bottom = 4.dp)
                ) {
                    Text(
                        task.taskName,
                        style = MaterialTheme.typography.titleSmall,
                        textAlign = TextAlign.Start
                    )
                    if (task.isHighlighted) {
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Filled.Stars, "Highlight", tint = HighlightColor)
                    }
                }
            },
            tags = {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 8.dp, end = 8.dp, bottom = 4.dp
                        )
                ) {
                    Surface(
                        modifier = Modifier.padding(2.dp),
                        color = task.status.color.bg,
                        shape = CircleShape,
                        border = BorderStroke(2.dp, task.status.color.fg)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .combinedClickable(
                                    enabled = true,
                                    onClick = { onClickStatus(task.status) },
                                    onLongClick = {
                                        statusDropdownVisible = true
                                    },
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                .height(24.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Style,
                                contentDescription = "status: ${task.status.name}",
                                modifier = Modifier.size(16.dp), tint = task.status.color
                            )
                            Text(
                                text = task.status.name,
                                color = task.status.color.fg,
                                modifier = Modifier.padding(4.dp),
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = statusDropdownVisible,
                        onDismissRequest = { statusDropdownVisible = false },
                        modifier = Modifier
                    ) {
                        Status.DefaultAvailableStatuses.filter { it != task.status }.forEach {
                            DropdownMenuItem(
                                onClick = {
                                    onUpdateTaskStatus(it)
                                    statusDropdownVisible = false
                                },
                                text = {
                                    Text(it.name)
                                }, leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Style,
                                        contentDescription = "Status",
                                        tint = it.color
                                    )
                                })
                        }
                    }
                    task.genericTags.leadingTags().ifNotEmpty {
                        it.forEach {
                            val color = MaterialTheme.colorScheme.primary
                            Surface(
                                modifier = Modifier.padding(2.dp),
                                color = color.bg,
                                shape = CircleShape,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                        .height(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Tag,
                                        contentDescription = "tag: ${it.simpleName}",
                                        modifier = Modifier.size(16.dp),
                                        tint = color.fg
                                    )
                                    Text(
                                        text = it.simpleName,
                                        color = color.fg,
                                        modifier = Modifier.padding(4.dp),
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            },
            priorityIndicator = {
                Box(modifier = Modifier.combinedClickable(enabled = true,
                    onClickLabel = null,
                    role = null,
                    onLongClickLabel = null,
                    onLongClick = { priorityDropdownVisible = true },
                    onDoubleClick = { onUpdateTaskStatus(Status.Complete) },
                    onClick = { onClickPriority(task.priority) }

                )

                ) {
                    Column {
                        PriorityIndicatorBox(
                            modifier = Modifier.fillMaxSize(),
                            priority = task.priority,
                            isComplete = task.isComplete
                        )
                    }
                    DropdownMenu(
                        expanded = priorityDropdownVisible,
                        onDismissRequest = { priorityDropdownVisible = false },
                        modifier = Modifier
                    ) {
                        Priority.DefaultAvailablePriorities.filter { it != task.priority }.forEach {
                            DropdownMenuItem(onClick = {
                                onUpdateTaskPriority(it)
                                priorityDropdownVisible = false
                            },
                                leadingIcon = {

                                    PriorityIndicatorCircle(
                                        priority = it, indicatorSize = 20.dp, modifier = Modifier
                                    )
                                },
                                text = {

                                    Text(it.name)
                                }
                            )
                        }
                    }
                }
            },
            note = if (task.note.isNotEmpty()) (@Composable {
                Text(
                    modifier = Modifier.padding(
                        start = 8.dp, end = 8.dp, bottom = 4.dp
                    ),
                    text = task.note.replace(Regex("\\s"), " "),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 7,
                    overflow = TextOverflow.Ellipsis
                )
            })//.let { null }
            else null,
        )
    }
}


//@Preview
@Composable
private fun PlanListItemPreview() {
    LazyColumn {
        items(previewTasks) {
            TaskListItem_PlanCard(task = it)
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

val previewTasks = (1..7).map {
    NewPlan.task {
        name("Task $it")
        note(LoremIpsum(50).values.joinToString())
        priority(Priority.entries.filter { it != Priority.Unassigned }.random())
        status(Status.entries.filter { it != Status.Unassigned }.random())
        tags(*LoremIpsum(50).values.joinToString().replace(Regex("[.\\s,]+"), "-").split("-")
            .filter { it.length >= 3 }.map {
                NewTag(it).build()
            }.toList().shuffled().toTypedArray()
        )
    }
}

private fun List<Tag>.leadingTags(): List<Tag> {
    return if (isNotEmpty()) {
        subList(0, lastIndex.coerceAtMost(5))
    } else {
        emptyList()
    }

}

inline fun <T> Collection<T>.ifNotEmpty(block: (Collection<T>) -> Unit) {
    if (isNotEmpty()) block(this)
}


@Composable
private fun PlanCardLayout(
    title: @Composable () -> Unit,
    tags: @Composable () -> Unit,
    priorityIndicator: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    note: @Composable (() -> Unit)? = null,
) {
    Box(
        modifier = modifier.surface(shape = RoundedCornerShape(8.dp))
    ) {
        SubcomposeLayout(
            Modifier.wrapContentSize()
        ) { constraints ->
            val priorityIndicatorWidth = (((1f / 6f) * constraints.maxWidth).toInt())
            val contentWidth = constraints.maxWidth - priorityIndicatorWidth

            val titlePlaceables = subcompose(TitleSlotID, title).map {
                it.measure(constraints.copy(maxWidth = contentWidth))
            }
            val notePlaceables = note?.let { noteContent ->
                subcompose(NoteSlotID, noteContent).map {
                    it.measure(constraints.copy(maxWidth = contentWidth))
                }
            }
            val tagsPlaceables = subcompose(TagsSlotID, tags).map {
                it.measure(constraints.copy(maxWidth = contentWidth))
            }

            val titleHeight = titlePlaceables.maxBy { it.height }.height
            val noteHeight = notePlaceables?.maxBy { it.height }?.height ?: 0
            val tagsHeight = tagsPlaceables.maxBy { it.height }.height
            val maxHeight = titleHeight + noteHeight + tagsHeight
            val priorityIndicatorConstraints = constraints.copy(
                maxWidth = priorityIndicatorWidth, maxHeight = titleHeight + noteHeight + tagsHeight
            )
            val priorityIndicatorPlaceables =
                subcompose(PriorityIndicatorSlotID, priorityIndicator).map {
                    it.measure(priorityIndicatorConstraints)
                }
            layout(width = constraints.maxWidth, height = maxHeight) {

                titlePlaceables.fastForEach {
                    it.place(x = 0, y = 0)
                }
                notePlaceables?.fastForEach {
                    it.place(x = 0, y = titleHeight)
                }
                tagsPlaceables.fastForEach {
                    it.place(x = 0, y = titleHeight + noteHeight)
                }
                priorityIndicatorPlaceables.fastForEach {
                    it.place(x = contentWidth, y = 0)
                }
            }
        }
    }
}


private const val TitleSlotID = "Title"
private const val NoteSlotID = "Note"
private const val TagsSlotID = "Tags"
private const val PriorityIndicatorSlotID = "Priority Indicator"

fun Modifier.surface(
    shape: Shape = RectangleShape,
    color: Color = Color(0xFFFFFFFF),
    border: BorderStroke? = null,
    elevation: Dp = 0.dp,
) = this
    .shadow(elevation, shape, clip = false)
    .then(if (border != null) Modifier.border(border, shape) else Modifier)
    .background(color = color, shape = shape)
    .clip(shape)

@Preview
@Composable
private fun PlanCardPreview() {
    var task = previewTasks.random().copy()
    task = task.copy(tags = listOf(task.tags, listOf(Tag.HighlightTag)).flatten())
    Scaffold { innerPadding ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            item {
                TaskListItem_PlanCard(task = task)
            }
        }
    }
}