package io.diem.app.presentation.locations.taskpool

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.ui.graphics.vector.ImageVector
import io.diem.app.presentation.locations.taskpool.TaskPoolLocationTokens.TASK_POOL_ID
import io.diem.app.presentation.locations.taskpool.TaskPoolLocationTokens.TASK_POOL_SIMPLE_NAME
import io.diem.app.presentation.navigation.destination.DiemDestination

object TaskPoolLocation : DiemDestination.DiemLocation(
    id = TASK_POOL_ID,
    simpleName = TASK_POOL_SIMPLE_NAME,
    requiredParameters = listOf(),
    optionalParameters = listOf(),
    deepLinks = listOf(),
) {
    override val locationSymbol: ImageVector
        get() = Icons.AutoMirrored.Default.ListAlt
}


object TaskPoolLocationTokens {
    const val TASK_POOL_ID = "task_pool"
    const val TASK_POOL_SIMPLE_NAME = "Task Pool"
}