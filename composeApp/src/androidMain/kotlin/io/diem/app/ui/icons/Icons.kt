package io.diem.app.ui.icons

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.LocalLibrary
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.ui.graphics.vector.ImageVector
import core.diem.lib.entities.plan.Plan

val Plan.Kind.icon: ImageVector
    get() = when (this) {
        Plan.Kind.Task -> Icons.Default.TaskAlt
        Plan.Kind.Group -> Icons.AutoMirrored.Filled.LibraryBooks
        Plan.Kind.Phase -> Icons.Default.Timeline
        Plan.Kind.Project -> Icons.Default.LocalLibrary
        else -> Icons.Default.Workspaces
    }


