package core.diem.lib.entities

enum class Status {
    Unassigned,
    Complete,
    Active,
    Waiting,
    OnHold,
    Cancelled;

    companion object {
        val DefaultAvailableStatuses = setOf(
            Complete,
            Active,
            Waiting,
            OnHold,
            Cancelled
        )
    }
}