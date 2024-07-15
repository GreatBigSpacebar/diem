package io.diem.app.presentation.navigation.destination

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import io.diem.app.presentation.locations.planviewer.PlanViewerLocation
import io.diem.app.presentation.locations.planviewer.PlanViewerViewModel
import io.diem.app.presentation.locations.planviewer.screen.PlanViewerScreen
import io.diem.app.presentation.locations.taskpool.TaskPoolLocation
import io.diem.app.presentation.locations.taskpool.TaskPoolViewModel
import io.diem.app.presentation.locations.taskpool.screen.TaskPoolScreen
import io.diem.app.presentation.navigation.utils.openExistingTask
import io.diem.app.presentation.navigation.utils.openNewTask
import io.diem.app.presentation.navigation.utils.popBackSafely


@Composable
fun TaskPoolLocation.Screen(navHostController: NavHostController, viewmodel: TaskPoolViewModel) =
    TaskPoolScreen(
        tasks = viewmodel.state.value.list,
        onEvent = viewmodel::onEvent,
        requestAbstractKey = viewmodel::requestAbstractKey,
        onCreateNewTask = { navHostController.openNewTask() },
        onOpenTask = {
            navHostController.openExistingTask(it)
        },
    )

@Composable
fun PlanViewerLocation.Screen(
    navHostController: NavHostController,
    viewmodel: PlanViewerViewModel,
) {
    PlanViewerScreen(
        plan = viewmodel.state.value.result,
        onEvent = viewmodel::onEvent,
        onNavigateBack = { navHostController.popBackSafely() },
        onOpenTask = { _ -> },
    )
}