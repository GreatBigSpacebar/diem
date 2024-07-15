package io.diem.app.presentation.components.planlistitem

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.Plan.Companion.simpleTitle
import core.diem.lib.entities.plan.category
import core.diem.lib.entities.plan.priority
import core.diem.lib.entities.plan.status

@Composable
fun PlanListItem(
    plan: Plan, onOpenPlan: () -> Unit = {},
    onLongPress: () -> Unit = {},
    onDoublePress: () -> Unit = {},
) {
    when (plan) {
        is Plan.Project -> {}
        is Plan.Phase -> {}
        is Plan.Group -> {}
        is Plan.Task -> plan.PlanListItem(onOpenPlan, onLongPress, onDoublePress)
        else -> {}
    }

}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Plan.Task.PlanListItem(
    onClickPlan: () -> Unit,
    onLongPress: () -> Unit,
    onDoublePress: () -> Unit,
) {
    Box(
        modifier = Modifier
            .combinedClickable(
                onClick = onClickPlan,
                onLongClick = onLongPress,
                onDoubleClick = onDoublePress,
            ),

        ) {
        Surface(
            Modifier
                .fillMaxWidth()
                .padding(4.dp),

            color = MaterialTheme.colors.surface
        ) {
            Row {
                Column(
                    modifier = Modifier
                        .weight(2f)
                ) {
                    Text(simpleTitle)
                    Text(note, maxLines = 3)
                }
                Column(
                    modifier = Modifier
                        .padding(top = 16.dp)
                        .weight(1f)
                ) {
                    Text("Priority: ${priority.name}")
                    Text("Status: ${status.name}")
                    category?.let {
                        Text("Category: ${it.category}")
                    }
                }
            }
        }
    }
}