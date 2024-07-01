package core.diem.lib.entities

enum class Priority {
    Unassigned,
    Critical,
    Essential,
    Major,
    Important,
    Significant,
    Minor,
    Casual;
    
    val group: PriorityGroup
        get() = when (this) {
            Priority.Unassigned -> PriorityGroup.Unassigned
            Priority.Critical -> PriorityGroup.High
            Priority.Essential -> PriorityGroup.High
            Priority.Major -> PriorityGroup.Medium
            Priority.Important -> PriorityGroup.Medium
            Priority.Significant -> PriorityGroup.Medium
            Priority.Minor -> PriorityGroup.Low
            Priority.Casual -> PriorityGroup.Low
        }
    val rank: String
        get() = when (this) {
            Priority.Unassigned -> "?"
            Priority.Critical -> "S"
            Priority.Essential -> "A"
            Priority.Major -> "B"
            Priority.Important -> "C"
            Priority.Significant -> "D"
            Priority.Minor -> "E"
            Priority.Casual -> "F"
        }
    
    companion object {
        
        val DEFAULT = Priority.Minor
        val DefaultAvailablePriorities =
            setOf(
                Priority.Critical,
                Priority.Essential,
                Priority.Major,
                Priority.Important,
                Priority.Significant,
                Priority.Minor,
                Priority.Casual
            )
        val SimplifiedAvailablePriorities =
            setOf(
                PriorityGroup.High.priority,
                PriorityGroup.Medium.priority,
                PriorityGroup.Low.priority
            )
        
        fun valueOf(ordinal: Int): Priority {
            return entries.first { it.ordinal == ordinal }
        }
    }
}

enum class PriorityGroup {
    Unassigned,
    High,
    Medium,
    Low;
    
    val priority: Priority
        get() = when (this) {
            PriorityGroup.Unassigned -> Priority.Unassigned
            PriorityGroup.High -> Priority.Critical
            PriorityGroup.Medium -> Priority.Major
            PriorityGroup.Low -> Priority.Minor
        }
    
    companion object {
        
        fun valueOf(ordinal: Int): PriorityGroup {
            return entries.first { it.ordinal == ordinal }
        }
    }
}