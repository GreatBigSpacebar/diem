package io.diem.app.presentation.navigation.destination

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import io.diem.app.presentation.locations.planviewer.PlanViewerLocation
import io.diem.app.presentation.locations.planviewer.PlanViewerViewModel
import io.diem.app.presentation.locations.planviewer.planViewer
import io.diem.app.presentation.locations.planviewer.screen.PlanViewerScreenA
import io.diem.app.presentation.locations.taskpool.TaskPoolLocation
import io.diem.app.presentation.locations.taskpool.TaskPoolViewModel
import io.diem.app.presentation.locations.taskpool.screen.TaskPoolScreen
import io.diem.app.presentation.navigation.utils.popBackStackSafely


@Composable
fun TaskPoolLocation.Screen(navHostController: NavHostController, viewmodel: TaskPoolViewModel) {
    TaskPoolScreen(
        tasks = viewmodel.state.value.list,
        onEvent = viewmodel::onEvent,
        requestAbstractKey = viewmodel::requestAbstractKey,
        onCreateNewTask = { navHostController.planViewer() },
        onOpenTask = {
            navHostController.planViewer(it)
        },
    )
    this
}

@Composable
fun PlanViewerLocation.Screen(
    navHostController: NavHostController,
    viewmodel: PlanViewerViewModel,
) {
    PlanViewerScreenA(
        plan = viewmodel.state.value.result.plan,
        onEvent = viewmodel::onEvent,
        onNavigateBack = { navHostController.popBackStackSafely() },
        onOpenPlan = { },
        onConvertPlan = { },
    )
    this
}
