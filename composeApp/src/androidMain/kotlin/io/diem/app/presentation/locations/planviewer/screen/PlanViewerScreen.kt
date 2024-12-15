package io.diem.app.presentation.locations.planviewer.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.datasource.LoremIpsum
import androidx.compose.ui.unit.dp
import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.Plan.Companion.simpleTitle
import core.diem.lib.entities.plan.dsl.NewPlan
import core.diem.lib.entities.plan.priority
import core.diem.lib.entities.plan.request.PlanResultEntry
import core.diem.lib.entities.plan.status
import core.diem.lib.presentation.locus.planviewer.PlanViewerEvent
import io.diem.app.ui.icons.icon
import io.diem.app.ui.theme.color
import io.diem.common.utils.debounce
import kotlinx.coroutines.Job

private val lorem_ipsum = LoremIpsum(50).values.joinToString(" ")

private val previewProject = NewPlan.project("new project") {
    note(lorem_ipsum)
}
private val previewGroup = NewPlan.group("new group") {
    note(lorem_ipsum)
}
private val previewTask = NewPlan.task("new task") {
    note(lorem_ipsum)
}


@Composable
fun PlanViewerTitle(
    title: String,
    editTitle: Boolean,
    requestEditTitle: () -> Unit = {},
    dismissEditTitle: () -> Unit = {},
    onPushTitleUpdate: (String) -> Unit
) {

    var coroutineScope = rememberCoroutineScope()
    var isFocused by remember {
        mutableStateOf(false)
    }
    val focusRequester = remember { FocusRequester() }
    var titleValue by remember(title, editTitle) {
        mutableStateOf(
            TextFieldValue(
                title,
                TextRange(title.lastIndex.coerceAtLeast(0))
            )
        )
    }

    val debounceTitleEdit = debounce<String>(300L, coroutineScope) {
        onPushTitleUpdate(titleValue.text)
    }

    fun pushTitleUpdate() {
        debounceTitleEdit(titleValue.text)
    }

    fun updateFocus(focusState: FocusState) {
        if (focusState.isFocused) {
            isFocused = true
        } else if (isFocused && !focusState.isFocused) {
            isFocused = false
            pushTitleUpdate()
        }
    }
    if (editTitle) {
        TextField(
            value = titleValue,
            onValueChange = {
                titleValue = it
            },
            modifier = Modifier
                .focusRequester(focusRequester)
                .onFocusChanged {
                    updateFocus(it)
                }
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            label = { Text(text = "Title") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                pushTitleUpdate()
                dismissEditTitle()
            }),
            maxLines = 1,
            trailingIcon = {
                IconButton(
                    onClick = {
                        pushTitleUpdate()
                        dismissEditTitle()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Done,
                        contentDescription = "Done"
                    )
                }
            }
        )
    } else {
        Text(
            modifier = Modifier.clickable(onClick = requestEditTitle),
            text = title,
        )
    }
}

@Preview
@Composable
private fun PlanViewerTopBar(
    title: String = "yoop",
    kind: Plan.Kind = Plan.Kind.Task,
    onPushTitleUpdate: (String) -> Unit = {},
    onDeletePlan: () -> Unit = {},
    onNavigateBack: () -> Unit = {},
    onConvertPlan: (Plan.Kind) -> Unit = {},
) {

    var editTitle by remember { mutableStateOf(false) }
    var convertPlanMenuOpen by remember { mutableStateOf(false) }
    TopAppBar(
        modifier = Modifier.fillMaxWidth(),
        navigationIcon = {
            if (editTitle) {
                IconButton(onClick = { convertPlanMenuOpen = true }) {
                    Icon(
                        imageVector = kind.icon,
                        contentDescription = "Task Symbol"
                    )
                }
                DropdownMenu(
                    expanded = convertPlanMenuOpen,
                    onDismissRequest = { convertPlanMenuOpen = false }
                ) {
                    Plan.Kind.conversionOptions(kind).forEach {
                        DropdownMenuItem(onClick = { convertPlanMenuOpen = false }) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(imageVector = it.icon, contentDescription = it.name)
                                Text(text = it.name)
                            }
                        }
                    }
                }

            } else {
                IconButton(onClick = onNavigateBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Default.ArrowBack,
                        contentDescription = "go back"
                    )
                }
            }
        },
        title = {
            PlanViewerTitle(
                title,
                editTitle,
                { editTitle = true },
                { editTitle = false },
                onPushTitleUpdate
            )
        },
        actions = {
            PlanViewerTopBarActions(
                editTitle,
                onDeletePlan,
                { editTitle = false },
                { editTitle = true })
        }
    )
}

@Composable
private fun RowScope.PlanViewerTopBarActions(
    editTitle: Boolean,
    onDeletePlan: () -> Unit,
    dismissEditTitle: () -> Unit,
    requestEditTitle: () -> Unit
) {
    var moreMenuOpen by remember { mutableStateOf(false) }
    AnimatedVisibility(
        !editTitle
    ) {
        IconButton(onClick = requestEditTitle) {
            Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit Title")
        }
    }
    IconButton(onClick = onDeletePlan) {
        Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete Plan")
    }
    Box {
        IconButton(onClick = { moreMenuOpen = true }) {
            Icon(imageVector = Icons.Default.MoreVert, contentDescription = "More Actions")
        }
        DropdownMenu(
            expanded = moreMenuOpen,
            onDismissRequest = { moreMenuOpen = false }
        ) {
            DropdownMenuItem(onClick = { moreMenuOpen = false }) {
                Text(text = "I am just a placeholder")
            }
        }
    }
}

@Composable
private fun ColumnScope.PlanViewerNote(
    note: String = "Hello Note",
    onPushNoteUpdate: (String) -> Unit = {}

) {

    Spacer(modifier = Modifier.padding(8.dp))
    var editNote by remember {
        mutableStateOf(false)
    }
    var noteValue by remember(editNote, note) {
        mutableStateOf(
            note
        )
    }

    fun pushNoteEdit() {
        onPushNoteUpdate(noteValue)
    }
    if (editNote) {
        OutlinedTextField(
            value = noteValue,
            onValueChange = {
                noteValue = it
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            label = { Text(text = "Note") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {

                pushNoteEdit()
                editNote = false
            }
            )
        )
    } else {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            Text(
                text = "Note",
                style = MaterialTheme.typography.h5
            )
            AnimatedVisibility(
                !editNote
            ) {
                IconButton(onClick = {
                    editNote = true
                }) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Close Edit"
                    )
                }
            }
        }
        Text(
            text = note,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            style = MaterialTheme.typography.body2
        )
    }
}

@Preview
@Composable
fun PlanViewerScreenA(
    plan: Plan = previewTask,
    onEvent: (PlanViewerEvent) -> Unit = {},
    onOpenPlan: (String) -> Unit = {},
    onConvertPlan: (Plan.Kind) -> Unit = {},
    onNavigateBack: () -> Unit = {},
) {
    Scaffold(
        topBar = {
//    TopBar
            PlanViewerTopBar(
                title = plan.simpleTitle,
                kind = plan.kind(),
                onPushTitleUpdate = { onEvent(PlanViewerEvent.SetTitle(it)) },
                onDeletePlan = {
                    onEvent(PlanViewerEvent.DeletePlan(false))
                    onNavigateBack()
                },
                onConvertPlan = { onEvent(PlanViewerEvent.ConvertPlan(it)) },
                onNavigateBack = onNavigateBack,
            )
        }
    ) { it ->
        Column {
            it.calculateTopPadding()
//    Note
            PlanViewerNote(
                note = plan.note,
                onPushNoteUpdate = {
                    onEvent(PlanViewerEvent.SetNote(it))
                }
            )
            Row(
                horizontalArrangement = Arrangement.SpaceAround,
                modifier = Modifier
                    .padding(vertical = 16.dp)
                    .fillMaxWidth()
            ) {
                PrioritySelector(
                    priority = plan.priority,
                    onPushPriorityUpdate = { onEvent(PlanViewerEvent.SetPriority(it)) }
                )
                StatusSelector(
                    status = plan.status,
                    onPushStatusUpdate = { onEvent(PlanViewerEvent.SetStatus(it)) })
            }
//    Priority / Status Buttons
        }
    }
}

@Composable
fun RowScope.PrioritySelector(
    priority: Priority,
    onPushPriorityUpdate: (Priority) -> Unit
) {
    var prioritiesExpanded by remember {
        mutableStateOf(false)
    }

    Box {
        Button(
            onClick = { prioritiesExpanded = true },
            colors = ButtonDefaults.buttonColors(backgroundColor = priority.color)
        ) {
            Column {
                Text(text = "Priority:")
                Text(text = priority.name)
            }
        }
        DropdownMenu(
            expanded = prioritiesExpanded,
            onDismissRequest = { prioritiesExpanded = false }
        ) {
            Priority.DefaultAvailablePriorities.forEach {
                DropdownMenuItem(onClick = {
                    onPushPriorityUpdate(it)
                    prioritiesExpanded = false
                }) {
                    Text(text = it.name)
                }
            }
        }
    }
}

@Composable
fun RowScope.StatusSelector(
    status: Status,
    onPushStatusUpdate: (Status) -> Unit
) {
    var prioritiesExpanded by remember {
        mutableStateOf(false)
    }

    Box {
        Button(
            onClick = { prioritiesExpanded = true },
            colors = ButtonDefaults.buttonColors(backgroundColor = status.color)
        ) {
            Column {
                Text(text = "Status:")
                Text(text = status.name)
            }
        }
        DropdownMenu(
            expanded = prioritiesExpanded,
            onDismissRequest = { prioritiesExpanded = false }
        ) {
            Status.DefaultAvailableStatuses.forEach {
                DropdownMenuItem(onClick = {
                    onPushStatusUpdate(it)
                    prioritiesExpanded = false
                }) {
                    Text(text = it.name)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun PlanViewerScreenB(
    plan: PlanResultEntry<Plan>,
    onEvent: (PlanViewerEvent) -> Unit,
    onNavigateBack: () -> Unit,
    onOpenTask: (String) -> Unit,
) {

    val localScope = rememberCoroutineScope()
    var editTitle by remember { mutableStateOf(false) }
    var editTitleJob by remember { mutableStateOf<Job?>(null) }
    var titleValue by remember(plan, editTitle) {
        mutableStateOf(
            TextFieldValue(
                plan.plan.simpleTitle,
                TextRange(plan.plan.simpleTitle.lastIndex.coerceAtLeast(0))
            )
        )
    }

    fun pushTitleEdit() {
        onEvent(PlanViewerEvent.SetTitle(titleValue.text))
    }

    var editNote by remember { mutableStateOf(false) }
    var editNoteJob by remember { mutableStateOf<Job?>(null) }
    var noteValue by remember(plan, editNote) {
        mutableStateOf(
            TextFieldValue(
                plan.plan.note,
                TextRange(plan.plan.note.lastIndex.coerceAtLeast(0))
            )
        )
    }

    fun pushNoteEdit() {

        onEvent(PlanViewerEvent.SetTitle(titleValue.text))
    }

    val focusRequester = remember { FocusRequester() }

    BottomSheetScaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (editTitle) {
                        TextField(
                            value = titleValue,
                            onValueChange = {
                                titleValue = it
                                pushTitleEdit()
                            },
                            modifier = Modifier
                                .focusRequester(focusRequester)
                                .onFocusChanged { pushTitleEdit() }
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            label = { Text(text = "Title") },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                pushTitleEdit()
                                editTitle = false
                            }),
                            trailingIcon = {
                                IconButton(onClick = { editTitle = false }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Close Edit"
                                    )
                                }
                            }
                        )
                    } else {
                        Text(
                            text = "${plan.plan.kind().name}: ${plan.plan.simpleTitle}",
                        )
                    }
                },
                actions = {
                    AnimatedVisibility(
                        !editTitle
                    ) {
                        IconButton(onClick = {
                            editTitle = true
                        }) {
                            Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit")
                        }
                    }
                    IconButton(onClick = { onEvent(PlanViewerEvent.DeletePlan(false)) }) {
                        Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete")
                    }
                }
            )
        },
        sheetContent = {
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(padding)
        ) {
            item {
                Spacer(modifier = Modifier.padding(8.dp))

                if (editNote) {
                    OutlinedTextField(
                        value = noteValue,
                        onValueChange = {
                            noteValue = it
                        },
                        modifier = Modifier
                            .onFocusChanged { pushNoteEdit() }
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        label = { Text(text = "Note") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            try {
                                pushNoteEdit()
                                editNote = false
                            } catch (_: Exception) {

                            }
                        })
                    )
                } else {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        Text(
                            text = "Note",
                            style = MaterialTheme.typography.h5
                        )
                        AnimatedVisibility(
                            !editNote
                        ) {
                            IconButton(onClick = {
                                editNote = true
                            }) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Close Edit"
                                )
                            }
                        }
                    }
                    Text(
                        text = plan.plan.note,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        style = MaterialTheme.typography.body2
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.SpaceAround,
                    modifier = Modifier
                        .padding(vertical = 16.dp)
                        .fillMaxWidth()
                ) {
                    var statusExpanded by remember {
                        mutableStateOf(false)
                    }

                    var priorityExpanded by remember {
                        mutableStateOf(false)

                    }
                    Box {
                        Button(
                            onClick = { statusExpanded = true },
                            colors = ButtonDefaults.buttonColors(backgroundColor = plan.plan.priority.color)
                        ) {
                            Column {
                                Text(text = "Priority:")
                                Text(text = plan.plan.priority.name)
                            }
                        }
                        DropdownMenu(
                            expanded = statusExpanded,
                            onDismissRequest = { statusExpanded = false }
                        ) {
                            Priority.DefaultAvailablePriorities.forEach {
                                DropdownMenuItem(onClick = {
                                    onEvent(PlanViewerEvent.SetPriority(it))
                                    statusExpanded = false
                                }) {
                                    Text(text = it.name)
                                }
                            }
                        }
                    }
                    Box {
                        Button(
                            onClick = { priorityExpanded = true },
                            colors = ButtonDefaults.buttonColors(backgroundColor = plan.plan.status.color)
                        ) {
                            Column {
                                Text(text = "Status:")
                                Text(text = plan.plan.status.name)
                            }
                        }
                        DropdownMenu(
                            expanded = priorityExpanded,
                            onDismissRequest = { priorityExpanded = false }
                        ) {
                            Status.DefaultAvailableStatuses.forEach {
                                DropdownMenuItem(onClick = {
                                    onEvent(PlanViewerEvent.SetStatus(it))
                                    priorityExpanded = false
                                }) {
                                    Text(text = it.name)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
