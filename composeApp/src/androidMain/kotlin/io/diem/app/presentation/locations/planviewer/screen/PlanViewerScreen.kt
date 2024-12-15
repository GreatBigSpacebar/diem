/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package io.diem.app.presentation.locations.planviewer.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material.icons.automirrored.outlined.LabelOff
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.outlined.NewLabel
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.datasource.LoremIpsum
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.Plan.Companion.simpleTitle
import core.diem.lib.entities.plan.category
import core.diem.lib.entities.plan.dsl.NewPlan
import core.diem.lib.entities.plan.genericTags
import core.diem.lib.entities.plan.isHighlighted
import core.diem.lib.entities.plan.priority
import core.diem.lib.entities.plan.status
import core.diem.lib.entities.tag.Tag
import core.diem.lib.entities.tag.dsl.NewTag
import core.diem.lib.presentation.locus.planviewer.PlanViewerEvent
import io.diem.app.presentation.components.accessibility.HorizontalStickyItemLayout
import io.diem.app.presentation.components.accessibility.HorizontalStickyPlacement
import io.diem.app.presentation.components.command.Command
import io.diem.app.presentation.components.planlistitem.surface
import io.diem.app.presentation.components.priorityindicator.PriorityIndicatorCircle
import io.diem.app.presentation.components.priorityindicator.PrioritySymbol
import io.diem.app.presentation.components.tagchip.TagChip
import io.diem.app.presentation.components.tagchip.TagChipDecision
import io.diem.app.presentation.components.tagchip.TagNotFoundChip
import io.diem.app.presentation.components.tagchip.TagSearchInputField
import io.diem.app.presentation.locations.planviewer.components.InfoBlock
import io.diem.app.presentation.locations.planviewer.components.Note
import io.diem.app.ui.theme.HighlightColor
import io.diem.app.ui.theme.color
import io.diem.app.ui.theme.copy
import java.time.LocalDateTime

private val lorem_ipsum = LoremIpsum(50).values.joinToString(" ")

private val previewProject = NewPlan.project {
    name("new project")
    note(lorem_ipsum)
}
private val previewGroup = NewPlan.group {
    name("new group")
    note(lorem_ipsum)
}
private val previewTask = NewPlan.task {
    name("New Task")
    highlight()
    category(Tag.Category("Lorem Ipsum"))
    priority(Priority.DefaultAvailablePriorities.random())
    status(Status.DefaultAvailableStatuses.random())
    tags(
        tags = ((11..15).map { NewTag("New Tag  $it").build() }.toTypedArray())
    )
    note(lorem_ipsum)
}


@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Preview(device = Devices.PIXEL_7_PRO, showSystemUi = true)
@Composable
fun PlanViewerScreen(
    plan: Plan = previewTask,
    onEvent: (PlanViewerEvent) -> Unit = {},
    onNavigateBack: () -> Unit = {}
) {

    var priorityDropdownVisible by remember { mutableStateOf(false) }
    var statusDropdownVisible by remember { mutableStateOf(false) }
    fun deletePlan() {
        onEvent(PlanViewerEvent.DeletePlan(false))
    }
    // TAG PARAMETERS
    var editTags by remember { mutableStateOf(true) }
    fun enableEditTags() {
        editTags = true
    }

    fun disableEditTags() {
        editTags = false
    }

    var rawTagQuery by remember(editTags) { mutableStateOf("") }


    // TITLE PARAMETERS
    var editTitle by remember { mutableStateOf(false) }
    val titleCanAutofill = { plan.simpleTitle.isBlank() && plan.note.isNotBlank() }
    val titleFocusRequester = remember { FocusRequester() }
    var titleValue by remember(plan.simpleTitle, editTitle) {
        mutableStateOf(
            TextFieldValue(
                plan.simpleTitle, TextRange(plan.simpleTitle.lastIndex.coerceAtLeast(0) + 1)
            )
        )
    }


    // TITLE ACTIONS

    fun autofillTitle() {
        val autoTitle = plan.note.substring(0, plan.note.length.coerceAtMost(25))
        onEvent(PlanViewerEvent.SetTitle(autoTitle))
    }

    fun enableEditTitle() {
        editTitle = true
    }

    fun disableEditTitle() {
        editTitle = false
    }

    fun dismissEditTitle() {
        titleFocusRequester.freeFocus()
        titleValue = TextFieldValue(
            plan.simpleTitle, TextRange(plan.simpleTitle.lastIndex.coerceAtLeast(0) + 1)
        )
        disableEditTitle()
    }

    fun pushTitleUpdate() {
        onEvent(PlanViewerEvent.SetTitle(titleValue.text))
    }


    // NOTE ACTIONS
    var editNote by remember { mutableStateOf(false) }
    val noteFocusRequester = remember { FocusRequester() }
    fun enableEditNote() {
        editNote = true
    }

    fun disableEditNote() {
        editNote = false
    }

    var noteValue by remember(plan.note, editNote) {
        mutableStateOf(
            TextFieldValue(
                plan.note, TextRange(plan.note.lastIndex.coerceAtLeast(0) + 1)
            )
        )
    }

    fun dismissEditNote() {
        noteFocusRequester.freeFocus()
        noteValue = TextFieldValue(
            plan.note, TextRange(plan.note.lastIndex.coerceAtLeast(0) + 1)
        )
        disableEditNote()
    }

    fun pushNoteUpdate() {
        onEvent(PlanViewerEvent.SetNote(noteValue.text))
    }

    val keyboardController = LocalSoftwareKeyboardController.current
    val planIsEmpty = { plan.simpleTitle.isBlank() && plan.note.isBlank() }
    val mainColumnScrollState = rememberScrollState(0)

    Scaffold(topBar = {
        TopAppBar(navigationIcon = {
            IconButton({
                if (planIsEmpty()) deletePlan()
                if (titleCanAutofill()) autofillTitle()
                onNavigateBack()
            }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBackIos, "back")
            }
        }, title = {
            if (editTitle) {
                OutlinedTextField(
                    value = titleValue,
                    onValueChange = { titleValue = it },
                    maxLines = 1,
                    textStyle = LocalTextStyle.current.copy(fontSize = 16.sp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(titleFocusRequester),
                    label = { Text(text = "Title") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        pushTitleUpdate()
                        dismissEditTitle()
                    }),
                    colors = OutlinedTextFieldDefaults.colors()
                )
                SideEffect {
                    if (editNote) dismissEditNote()
                    titleFocusRequester.requestFocus()
                }
                BackHandler { dismissEditTitle() }
            } else {
                Text(modifier = Modifier.clickable(onClick = {
                    enableEditTitle()
                }), text = plan.simpleTitle.ifEmpty {
                    plan.note.substring(
                        0, plan.note.length.coerceAtMost(45)
                    ).replace(Regex("\n+"), " ")
                }, style = LocalTextStyle.current.copy(fontSize = 16.sp)
                )
            }
        })
    }, bottomBar = {
        val actionRowScrollState = rememberScrollState()
        HorizontalStickyItemLayout(modifier = Modifier
            .padding(
                start = 16.dp, top = 8.dp, end = 16.dp, bottom = 8.dp
            )
            .windowInsetsPadding(WindowInsets.navigationBars)
            .consumeWindowInsets(WindowInsets.ime)
            .surface(
                color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(8.dp)
            ),
            stickyPlacement = HorizontalStickyPlacement.End,
            contentPaddingValues = PaddingValues(8.dp),
            dividerThickness = 0.dp,
            stickyItems = {
                var moreCommandsDropdownVisible by remember { mutableStateOf(false) }
                Row {
                    VerticalDivider(thickness = Dp.Hairline)
                    Box {
                        Command(
                            "More", Icons.Rounded.MoreHoriz
                        ) { moreCommandsDropdownVisible = true }
                        DropdownMenu(
                            moreCommandsDropdownVisible,
                            {
                                moreCommandsDropdownVisible = false
                            },
                        ) {
                            DropdownMenuItem(onClick = {
                                onEvent(PlanViewerEvent.DeletePlan(false))
                                moreCommandsDropdownVisible = false
                                onNavigateBack()
                            }, leadingIcon = {

                                Icon(
                                    Icons.Rounded.Delete, "Delete", Modifier.padding(end = 8.dp)
                                )
                            }, text = {
                                Text("Delete")
                            })
                        }
                    }
                }
            }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .overscroll(ScrollableDefaults.overscrollEffect())
                    .horizontalScroll(
                        actionRowScrollState, flingBehavior = ScrollableDefaults.flingBehavior()
                    ), horizontalArrangement = Arrangement.SpaceAround
            ) {
                AnimatedVisibility(true) {
                    Command(
                        if (plan.isHighlighted) "Remove Highlight"
                        else "Highlight",
                        if (plan.isHighlighted) Icons.Rounded.Favorite
                        else Icons.Rounded.FavoriteBorder,
                        if (plan.isHighlighted) HighlightColor else null
                    ) {}
                }
                Command(
                    "Edit Title", Icons.Rounded.Title
                ) {
                    if (editTitle) {
                        keyboardController?.hide()
                        titleFocusRequester.freeFocus()
                        disableEditTitle()
                    } else {
                        disableEditNote()
                        enableEditTitle()
                    }
                }
                AnimatedVisibility(editTitle) {
                    Command(
                        "Save Title", Icons.Rounded.EditNote
                    ) {
                        pushTitleUpdate()
                        dismissEditTitle()
                    }
                }
                Command(
                    "Edit Note", Icons.Rounded.EditNote
                ) {
                    if (editNote) {
                        keyboardController?.hide()
                        noteFocusRequester.freeFocus()
                        disableEditNote()
                    } else {
                        disableEditTitle()
                        enableEditNote()
                    }
                }
                AnimatedVisibility(editNote) {
                    Command(
                        "Save Note", Icons.Rounded.EditNote
                    ) {
                        pushNoteUpdate()
                        dismissEditNote()
                    }
                }
                Box {
                    Command("Change Priority", { PrioritySymbol() }) {
                        priorityDropdownVisible = true
                    }
                    DropdownMenu(priorityDropdownVisible,
                        onDismissRequest = { priorityDropdownVisible = false }) {
                        Priority.DefaultAvailablePriorities.filter { it != plan.priority }.forEach {
                            DropdownMenuItem(onClick = {
                                onEvent(PlanViewerEvent.SetPriority(it))
                                priorityDropdownVisible = false
                            }, text = {
                                Text(text = it.name)
                            }, trailingIcon = {
                                PriorityIndicatorCircle(priority = it)
                            })
                        }
                    }
                }
                Box {
                    Command("Change Status", Icons.Outlined.Style) {
                        statusDropdownVisible = true
                    }
                    DropdownMenu(
                        statusDropdownVisible,
                        onDismissRequest = { statusDropdownVisible = false }) {
                        Status.DefaultAvailableStatuses.filter { it != plan.status }.forEach {
                            DropdownMenuItem(onClick = {
                                onEvent(PlanViewerEvent.SetStatus(it))
                                statusDropdownVisible = false
                            }, text = {
                                Text(it.name)

                            }, leadingIcon = {
                                Icon(
                                    Icons.Filled.Style,
                                    it.name,
                                    Modifier.padding(end = 8.dp),
                                    tint = it.color
                                )
                            })
                        }
                    }
                }
                AnimatedVisibility(true) {
                    Command(
                        "Edit Tags", Icons.Outlined.NewLabel
                    ) {}
                }

                AnimatedVisibility(true) {
                    Command(
                        "Clear Tag Search", Icons.Rounded.SearchOff
                    ) {}
                }

                AnimatedVisibility(true) {
                    Command(
                        "Remove All Tags", Icons.AutoMirrored.Outlined.LabelOff
                    ) {}
                }


            }
        }
    }) { scaffoldPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp)
                .padding(scaffoldPadding),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.Start
        ) {
            Column {
                Note(noteValue = noteValue,
                    modifier = Modifier.padding(top = 8.dp),
                    edit = editNote,
                    dismissEditNote = { dismissEditNote() },
                    focusRequester = noteFocusRequester,
                    pushNoteUpdate = { pushNoteUpdate() },
                    onValueChange = { noteValue = it },
                    requestEditNote = {
                        if (editTitle) dismissEditTitle()
                        enableEditNote()
                    })
                Spacer(Modifier.padding(top = 8.dp))
                Tags(
                    planTags = plan.genericTags,
                    edit = editTags,
                    result = TagResult.default(),
                    onRemoveTag = {},
                    onAddTag = {},
                    onCreateTag = {},
                )
            }
            Column(
                modifier = Modifier,

                ) {


                InfoBar(plan.priority, plan.status, plan.category)

            }

        }
    }
    BackHandler(!editTitle && !editNote) {
        if (planIsEmpty()) deletePlan()
        if (titleCanAutofill()) autofillTitle()
        onNavigateBack()
    }
}

@Composable
private fun InfoBar(
    priority: Priority = Priority.DefaultAvailablePriorities.random(),
    status: Status = Status.DefaultAvailableStatuses.random(),
    category: Tag.Category? = null,
    deadline: LocalDateTime? = null,
    minimize: Boolean = false,
) {

    val bgSaturation = 0.2f
    val bgBrightness = 1f

    val fgSaturation = 0.8f
    val fgBrightness = 0.2f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp, 16.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceAround
    ) {


        InfoBlock(label = Priority::class.simpleName.toString(),
            text = priority.name,
            contentColor = priority.color.copy(
                saturation = if (priority != Priority.Unassigned) fgSaturation else 0f,
                brightness = fgBrightness
            ),
            containerColor = priority.color.copy(
                saturation = if (priority != Priority.Unassigned) bgSaturation else 0f,
                brightness = if (priority == Priority.Unassigned) 0.9f else bgBrightness
            ),
            symbol = {
                PriorityIndicatorCircle(priority, indicatorSize = 36.dp)
            })
        InfoBlock(label = Status::class.simpleName.toString(),
            text = status.name,
            contentColor = status.color.copy(
                saturation = if (status != Status.Unassigned) fgSaturation else 0f,
                brightness = fgBrightness
            ),
            containerColor = status.color.copy(
                saturation = if (status != Status.Unassigned) bgSaturation else 0f,
                brightness = if (status == Status.Unassigned) 0.9f else bgBrightness
            ),
            symbol = {
                Icon(
                    imageVector = Icons.Filled.Style,
                    contentDescription = "Status",
                    modifier = Modifier.size(36.dp),
                    tint = status.color.copy(brightness = 0.70f)
                )
            })
        category?.let {
            InfoBlock(label = Tag.Category::class.simpleName.toString(),
                text = category.category,
                contentColor = LocalContentColor.current,
                containerColor = Color(0xFFE5E5E5),
                symbol = {
                    Icon(
                        imageVector = Icons.Rounded.Category,
                        contentDescription = "Status",
                        modifier = Modifier.size(36.dp),
                        tint = LocalContentColor.current
                    )
                })
        }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Tags(
    modifier: Modifier = Modifier,
    planTags: List<Tag> = emptyList(),
    edit: Boolean = true,
    result: TagResult = TagResult.default(),
    onRemoveTag: (Tag) -> Unit,
    onAddTag: (Tag) -> Unit,
    onCreateTag: (String) -> Unit,
) {
    val ox = LocalContext.current

    Column {
        AnimatedVisibility(edit) {
            HorizontalDivider(Modifier.fillMaxWidth().padding(vertical = 4.dp, horizontal = 16.dp))
        }
        AnimatedVisibility(edit) {
            TagSearchInputField()
        }
        AnimatedVisibility(edit, Modifier.requiredHeightIn(min = 0.dp, max = 120.dp)) {
            Column(Modifier.verticalScroll(rememberScrollState())) {

                Spacer(Modifier.height(12.dp))

                FlowRow {
                    planTags.forEach { tag ->
                        TagChip(tag,
                            modifier = Modifier.tagChipFlowPadding(),
                            enableDecision = edit,
                            decision = TagChipDecision.Remove,
                            onDecision = { onRemoveTag(tag) })
                    }
                    result.notFound.forEach {
                        TagNotFoundChip(Modifier.tagChipFlowPadding(), it)
                    }
                    result.found.forEach {
                        TagChip(
                            tag = it,
                            modifier = Modifier.tagChipFlowPadding(),
                            enableDecision = edit,
                            decision = TagChipDecision.Add,
                            onClick = null,
                            onDecision = { onAddTag(it) },
                        )
                    }
                }
            }
        }
    }
}


data class TagResult private constructor(
    val found: List<Tag> = emptyList(),
    val notFound: List<String> = emptyList(),
) {
    companion object {
        fun default() =
            TagResult(
                (1..6).map { NewTag("Tag $it").build() },
                (7..10).map { "Tag $it" }
            )
    }
}


fun Modifier.tagChipFlowPadding(item: Dp = 4.dp, line: Dp = 4.dp): Modifier =
    this.padding(end = item, bottom = line)

fun Modifier.tagChipFlowPadding(padding: Dp = 4.dp): Modifier =
    this.tagChipFlowPadding(padding, padding)
