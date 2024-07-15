package io.diem.app.ui.theme

import androidx.compose.ui.graphics.Color
import core.diem.lib.entities.Priority
import core.diem.lib.entities.PriorityGroup
import core.diem.lib.entities.Status


val UnassignedColor = Color(0xFFAEAEAE)
val PriorityGroup.color: Color
    get() = when (this) {
        PriorityGroup.Unassigned -> UnassignedColor
        PriorityGroup.High -> Color(0xFF723FE3)
        PriorityGroup.Medium -> Color(0xFF1DA3F1)
        PriorityGroup.Low -> Color(0xFF18E88D)
    }
val Priority.color: Color
    get() = group.color
val Status.color: Color
    get() = when (this) {
        Status.Unassigned -> UnassignedColor
        Status.Complete -> Color(0xFF388E3C)
        Status.Active, Status.Waiting -> Color(0xFF0288D1)
        Status.OnHold -> Color(0xFFFBC02D)
        Status.Cancelled -> Color(0xFFE64A19)
    }