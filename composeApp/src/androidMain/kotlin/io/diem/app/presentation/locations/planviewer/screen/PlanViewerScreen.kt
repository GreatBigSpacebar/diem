package io.diem.app.presentation.locations.planviewer.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.BottomSheetScaffold
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Text
import androidx.compose.material.TextField
import androidx.compose.material.TopAppBar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import io.diem.app.ui.theme.color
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

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun PlanViewerScreen(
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
                            pushNoteEdit()
                        },
                        modifier = Modifier
                            .onFocusChanged { pushNoteEdit() }
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        label = { Text(text = "Note") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            pushNoteEdit()
                            editNote = false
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

@Preview
@Composable
fun PlanViewerPreview() {
    MaterialTheme {
        PlanViewerScreen(PlanResultEntry(0, previewTask), {}, {}, {})
    }
}