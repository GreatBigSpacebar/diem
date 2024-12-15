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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.datasource.LoremIpsum
import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.dsl.NewPlan
import core.diem.lib.entities.plan.request.PlanResultEntry
import core.diem.lib.entities.plan.status
import core.diem.lib.presentation.locus.taskpool.TaskPoolEvent
import io.diem.app.presentation.components.planlistitem.PlanListItem

private val previewTasks = (1..30).map {
    PlanResultEntry(
        it,
        NewPlan.task("Task $it") {
            note(
                LoremIpsum(50).values
                    .joinToString(" ") { it }
                    .replace(Regex("\\s+"), " ")
            )
        }
    )
}

@Composable
fun TaskPoolScreen(
    tasks: List<PlanResultEntry<Plan.Task>>,
    requestAbstractKey: (Any) -> String,
    onCreateNewTask: () -> Unit,
    onOpenTask: (String) -> Unit,
    onEvent: (TaskPoolEvent) -> Unit,
) {
    Scaffold(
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
                PlanListItem(
                    plan = it.plan,
                    onOpenPlan = { onOpenTask(requestAbstractKey(it.key)) },
                    onLongPress = { onEvent(TaskPoolEvent.DeleteTask(it.key, it.plan.taskName)) },
                    onDoublePress = {
                        val newStatus =
                            if (it.plan.status == Status.Complete) Status.Active else Status.Complete
                        onEvent(
                            TaskPoolEvent.SetTaskStatus(
                                it.key,
                                newStatus,
                                it.plan.taskName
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
    TaskPoolScreen(previewTasks, { "" }, {}, {}, { println(it.message) })
}
