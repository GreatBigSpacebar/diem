package io.diem.app.presentation.locations.planviewer

import android.util.Log
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import core.diem.lib.entities.plan.Plan
import io.diem.app.presentation.locations.planviewer.PlanViewerLocationTokens.OptionalParameters.KIND_ARGUMENT_KEY
import io.diem.app.presentation.locations.planviewer.PlanViewerLocationTokens.OptionalParameters.NEW_NAME_ARGUMENT_KEY
import io.diem.app.presentation.locations.planviewer.PlanViewerLocationTokens.OptionalParameters.OBJECT_ID_ARGUMENT_KEY


fun NavHostController.planViewer(planAbstractKey: String) {

    val route = PlanViewerLocation
        .route {
            applyOptionalParameters {
                set(
                    OBJECT_ID_ARGUMENT_KEY,
                    planAbstractKey
                )
            }
        }
    Log.d("SSH", "openExistingTask: $route")
    navigate(route = route)
}

fun NavHostController.planViewer(kind: Plan.Kind?, newName: String?) {
    val route = PlanViewerLocation
        .route {
            applyOptionalParameters {
                kind?.let {
                    set(
                        KIND_ARGUMENT_KEY,
                        it.ordinal
                    )
                }
                newName?.let {
                    set(
                        NEW_NAME_ARGUMENT_KEY,
                        it
                    )
                }
            }
        }
    Log.d("SSH", "openExistingTask: $route")
    navigate(route)

}

fun NavHostController.planViewer() {
    val route: String = PlanViewerLocation
        .route {}
    navigate(route = route)
}

fun PlanViewerLocation.generateSavedStateHandle(
    navBackStackEntry: NavBackStackEntry,
) {
    with(navBackStackEntry) {
        savedStateHandle.apply {
            arguments?.getString(OBJECT_ID_ARGUMENT_KEY)?.let {
                set(
                    OBJECT_ID_ARGUMENT_KEY,
                    it
                )
            }
            arguments?.getString(NEW_NAME_ARGUMENT_KEY)?.let {
                set(
                    NEW_NAME_ARGUMENT_KEY,
                    it
                )
            }
            arguments?.getInt(NEW_NAME_ARGUMENT_KEY)?.let {
                set(
                    NEW_NAME_ARGUMENT_KEY,
                    it
                )
            }
        }
    }
}
