package io.diem.app.presentation.locations.taskpool

import io.diem.app.presentation.locations.taskpool.TaskPoolLocationTokens.TASK_POOL_ID
import io.diem.app.presentation.navigation.destination.DiemDestination

object TaskPoolLocation : DiemDestination.DiemLocation(
    id = TASK_POOL_ID,
    requiredParameters = listOf(),
    optionalParameters = listOf(),
    deepLinks = listOf()
)


object TaskPoolLocationTokens {
    const val TASK_POOL_ID = "task_pool"
}