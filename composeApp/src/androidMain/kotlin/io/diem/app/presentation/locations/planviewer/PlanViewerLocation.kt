package io.diem.app.presentation.locations.planviewer

import androidx.navigation.NavType
import androidx.navigation.navArgument
import io.diem.app.presentation.locations.planviewer.PlanViewerLocationTokens.OptionalParameters.KIND_ARGUMENT_KEY
import io.diem.app.presentation.locations.planviewer.PlanViewerLocationTokens.OptionalParameters.NEW_NAME_ARGUMENT_KEY
import io.diem.app.presentation.locations.planviewer.PlanViewerLocationTokens.OptionalParameters.OBJECT_ID_ARGUMENT_KEY
import io.diem.app.presentation.locations.planviewer.PlanViewerLocationTokens.PLAN_VIEWER_ID
import io.diem.app.presentation.navigation.destination.DiemDestination
import io.diem.common.utils.uniqueListOf

object PlanViewerLocation : DiemDestination.DiemLocation(
    id = PLAN_VIEWER_ID,
    requiredParameters = uniqueListOf { name },
    optionalParameters = uniqueListOf(
        navArgument(OBJECT_ID_ARGUMENT_KEY) {
            type = NavType.StringType
            nullable = true
            defaultValue = null
        },
        navArgument(NEW_NAME_ARGUMENT_KEY) {
            type = NavType.StringType
            nullable = true
            defaultValue = null
        },
        navArgument(KIND_ARGUMENT_KEY) {
            type = NavType.IntType
            nullable = false
            defaultValue = -1
        },
    ) { name },
    deepLinks = listOf()
)

object PlanViewerLocationTokens {

    const val PLAN_VIEWER_ID = "plan_viewer"

    object RequiredParameters

    object OptionalParameters {

        const val OBJECT_ID_ARGUMENT_KEY = "object_id"
        const val NEW_NAME_ARGUMENT_KEY = "new_name"
        const val KIND_ARGUMENT_KEY = "kind"
    }
}