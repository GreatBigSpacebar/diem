/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package io.diem.app.presentation.locations.taskpool.screen

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.ext.asTask
import core.diem.lib.entities.plan.request.PlanResultEntry
import core.diem.lib.presentation.locus.taskpool.TaskPoolEvent
import io.diem.app.presentation.components.planlistitem.TaskListItem_PlanCard
import io.diem.app.presentation.components.planlistitem.previewTasks

private val demoTasks: List<PlanResultEntry<Plan>> = previewTasks.map {
    PlanResultEntry(
        previewTasks.indexOf(it),
        it
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskPoolScreen(
    tasks: List<PlanResultEntry<Plan>>,
    requestAbstractKey: (Any) -> String,
    onCreateNewTask: () -> Unit,
    onOpenTask: (String) -> Unit,
    onEvent: (TaskPoolEvent) -> Unit,
) {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Task Pool") },
                actions = {
                    IconButton(onClick = { onCreateNewTask() }) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Create New Task"
                        )
                    }
                }
            )
        },
    ) { paddingValues ->

        LazyColumn(modifier = Modifier.padding(paddingValues)) {
            items(tasks) {
                TaskListItem_PlanCard(
                    task = it.plan.asTask(),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                    onOpenTask = { onOpenTask(requestAbstractKey(it.key)) },
                    onLongClick = { -> },
                    onDeleteTask = {
                        onEvent(
                            TaskPoolEvent.DeleteTask(
                                it.key,
                                it.plan.asTask().taskName
                            )
                        )
                    },
                    onUpdateTaskStatus = { status ->
                        onEvent(
                            TaskPoolEvent.SetTaskStatus(
                                it.key,
                                status,
                                it.plan.asTask().taskName
                            )
                        )
                    },
                    onUpdateTaskPriority = { priority ->
                        onEvent(
                            TaskPoolEvent.SetTaskPriority(
                                it.key,
                                priority,
                                it.plan.asTask().taskName
                            )
                        )
                    },
                    onMarkTaskComplete = {
                        onEvent(
                            TaskPoolEvent.SetTaskStatus(
                                it.key,
                                Status.Complete,
                                it.plan.asTask().taskName
                            )
                        )
                    },
                )
            }
        }
    }
}

@Preview
@Composable
fun TaskPoolPreview() {
    TaskPoolScreen(demoTasks, { "" }, {}, {}, { println(it.message) })
}
