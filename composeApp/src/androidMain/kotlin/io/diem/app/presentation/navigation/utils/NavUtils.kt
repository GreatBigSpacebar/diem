package io.diem.app.presentation.navigation.utils

import android.util.Log
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavHostController
import io.diem.app.presentation.locations.planviewer.PlanViewerLocation
import io.diem.app.presentation.locations.planviewer.PlanViewerLocationTokens


fun NavHostController.openExistingTask(planAbstractKey: String) {

    val route = PlanViewerLocation
        .route {
            applyOptionalParameters {
                set(PlanViewerLocationTokens.OptionalParameters.OBJECT_ID_ARGUMENT_KEY, planAbstractKey)
            }
        }
    Log.d("SSH", "openExistingTask: $route")
    navigate(route = route)
}

fun NavHostController.openNewTask() {
    val route:String = PlanViewerLocation
        .route{}
    navigate(route = route)
}

fun NavHostController.popBackSafely() {
    if (currentEntryIsResumed
        && previousBackStackEntry != null
    ) {
        popBackStack()
    }
}

val NavHostController.currentEntryIsResumed
    get() = currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED

fun NavHostController.popBackStackSafely() {
    if (currentEntryIsResumed) {
        popBackStack()
    }
}