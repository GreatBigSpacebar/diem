/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package core.diem.lib.entities

enum class Status {
    Unassigned,
    Complete,
    Active,
    Waiting,
    OnHold,
    Cancelled;

    companion object {
        val DEFAULT = Waiting
        val DefaultAvailableStatuses = setOf(
            Complete,
            Active,
            Waiting,
            OnHold,
            Cancelled
        )
    }
}