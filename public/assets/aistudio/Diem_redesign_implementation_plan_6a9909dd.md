# Diem redesign: implementation plan

*Final · 28 December 2026*

## What we are building

Diem replaces the Project / Phase / Group hierarchy with three things: **Tasks**, **Events** and **Windows**. A scheduling engine combines them with the rules in your enabled presets to produce a **Schedule**, shown two ways: a calendar and a feed of suggestions.

The plan rests on these points.

- Only unfinished tasks with a hard or risk-free deadline, their own or inherited, are auto-scheduled. Events always appear at their own times, and Windows appear as background bands.
- There is one calendar across all workspaces, since your time is shared between them.
- The app stays local-first, with no accounts or sync in this version.
- The scheduler is rule-based and predictable. It does not use an AI model.

## The domain model

The three types **share identity, not behaviour.** They get a small common interface for what they truly have in common, and keep their own fields. The table reads all of them through column definitions, so the domain model never has to pretend an Event has progress or a Window has a deadline.

```kotlin
sealed interface Item {
    val id: ItemId
    val workspaceId: WorkspaceId
    val title: String
    val note: String
    val tags: Set<TagId>
    val fields: Map<FieldId, FieldValue>   // custom fields
}

data class Task(
    /* Item fields */
    val parentId: ItemId?,
    val dependsOn: List<Dependency>,
    val status: Status,
    val priority: Priority,
    val startsAt: Instant?, // required if repeating
    val estimate: Duration?,
    val minBlock: Duration?,
    val safeBy: Instant?,   // risk-free deadline
    val dueBy: Instant?,    // hard deadline
    val recurrence: Recurrence?,
) : Item

data class Event(
    /* Item fields */
    val time: TimeSpan,     // timed, or whole days
    val isFree: Boolean,    // tasks may be scheduled over it
    val recurrence: Recurrence?,
) : Item

data class Window(
    /* Item fields */
    val time: TimeSpan,
    val recurrence: Recurrence?,
    val rule: Filter,
    val strength: Strength, // Required or Preferred
) : Item
```

A task needs an **estimate**, or the scheduler cannot know how much space to give it (use a default such as 30 minutes when empty). All three types need **recurrence**, because “work hours every weekday” is the normal case.

A task’s time on the calendar is not stored on the task. It lives in a separate `Block(taskId, start, end, pinned)`, so one task can be split across several sittings and rescheduled without editing the task.

### Task trees

- A parent is complete when all its children that are not cancelled are complete. This is calculated, never stored. A parent whose children are all cancelled counts as cancelled.
- Progress is completed leaf tasks divided by all non-cancelled leaf tasks, shown only on parents. Weighting by estimate can come later.
- Only leaf tasks are scheduled. A child’s effective deadline is the earliest of its own and its ancestors’.
- A risk-free deadline must not be later than the hard deadline. Moving a task under one of its own descendants is rejected.

### Dependencies

A task can depend on other tasks: B cannot start until A is finished.

- Each link is stored as `Dependency(taskId, releaseOnCancel, inheritDeadline)`.
- A task is **blocked** while any task it depends on is unfinished. A skipped occurrence counts as finished.
- **Release on cancel** is set on each dependency. If on, cancelling A unblocks B. If off (the default), B stays blocked until you remove the link or reopen A.
- **Inheriting a deadline** is manual by default. When a dated task depends on one whose deadline is missing or too late, a dialog offers **Inherit** or **Not now**, with **Don’t ask again**. Remembering Inherit makes it automatic; remembering Not now stops the prompts. Settings can change this.
- An inherited deadline leaves enough time for B and follows later changes to B’s deadline or estimate. An undated A that does not inherit is not scheduled, so B is shown as blocked.
- The scheduler places B after A’s last block.
- Depending on a parent means depending on all its subtasks. A parent’s dependencies apply to all its subtasks.
- Loops are rejected, as are dependencies between a task and its own parent or subtask.
- A repeating series can have many subtasks, with dependencies among them that repeat with each occurrence. It cannot depend on tasks outside the series. For now, outside tasks cannot depend on it either.

The table gets a **Blocked by** column, and the feed does not suggest blocked tasks.

## The table view

A `Column` has a name, a value type and a function from `Item` to a value or nothing. Cells that do not apply stay empty and read-only.

| Column | Task | Event | Window |
| --- | --- | --- | --- |
| Title, type, tags | Yes | Yes | Yes |
| Start and end | Next block (read-only) | Event time | Window time |
| Safe by and due by | Yes | Empty | Empty |
| Status, priority | Yes | Empty | Empty |
| Progress | Parents only | Empty | Empty |
| Rule | Empty | Empty | Yes |

Each saved view stores which types it includes, its columns, filter, sort and grouping. Empty values sort last. Edits go through a type-specific command, so an invalid change cannot be made from a cell. Tasks show as an expandable tree when the view is not grouped.

## Repetition

Tasks, events and windows repeat the same way they do in Google Calendar, using one shared rule modelled on the iCalendar `RRULE` standard.

| Setting | Options |
| --- | --- |
| Presets | Does not repeat, daily, weekly on this day, monthly on this weekday (such as the second Tuesday), annually, every weekday, custom |
| Custom interval | Every N days, weeks, months or years |
| Weekly | Any set of weekdays |
| Monthly | On the same date, or on the same weekday position |
| Ends | Never, on a date, or after N occurrences |

Editing or deleting an occurrence asks: **this one**, **this and following**, or **all**. A single change is stored as an exception keyed by the occurrence’s original date. “This and following” ends the old series and starts a new one.

Store the rule, not endless copies. Occurrences are generated for the dates being viewed or scheduled. Keep the local time and time zone so 09:00 stays 09:00. As in the standard, a series on the 31st skips shorter months.

### Repeating tasks

A repeating task needs a start date. Each date the rule produces is a **slot**, and each occurrence has its own status, progress and scheduled blocks. It cannot be auto-scheduled before its slot begins.

**Deadlines** work in one of two ways:

| Mode | Meaning | Missed when |
| --- | --- | --- |
| Per occurrence | A duration from the slot start, the same for all, such as safe after 2 days and due after 3 | Its hard deadline passes (or risk-free, if that is the only one) |
| Whole series | One fixed date by which every occurrence must be done | The next slot begins, or the series deadline passes |

**Missed occurrences** follow a setting on the series:

- **Skip:** the occurrence is completed automatically and marked as skipped, so you can tell it apart from work you did.
- **Reschedule:** the missed occurrence and every later one move forward by one slot, so the number of planned occurrences stays the same. For a weekly series of four on 4, 11, 18 and 25 January, missing the first gives 11, 18, 25 January and 1 February.

A rule that ends after N occurrences still has N. A rule that ends on a date gets a later last slot. A whole-series deadline never moves: if rescheduled work no longer fits before it, the occurrences are flagged **At risk** or **Unschedulable**.

**Subtasks:** repeating a parent repeats all its subtasks, and they cannot have their own rule for now. The occurrence is missed if any are unfinished. Skip completes the rest; Reschedule moves the whole set and keeps finished subtasks done.

Custom fields and attachments come from the series unless changed on one occurrence.

## Custom fields

Built-in fields such as status, estimate and deadlines stay as typed properties because the scheduler depends on them. Custom fields are data: a definition (name, type, settings, which item types it applies to) and a value per item. The table reads both through `Column`.

| Type | Stored as |
| --- | --- |
| Text, Long text, Website, Email, Phone | String, validated by type |
| Number, Money, Rating, Progress (manual) | Scaled whole number; the definition gives decimals or currency |
| Checkbox | True or false |
| Date | Date with optional time |
| Dropdown, Labels | One or several option IDs |
| Files | Attachment IDs |

Refer to fields and options by ID so renaming breaks nothing. A field belongs to one workspace, so a window rule that uses it matches only that workspace’s items. A field’s type cannot be changed at first. Formula, Relationship, Rollup, People and Location come later.

## Attachments

Tasks, events and windows can all carry attachments: files or links. A **Files** custom field uses the same mechanism, for cases such as a separate “Invoice” column.

```kotlin
data class Attachment(
    val id: AttachmentId,
    val itemId: ItemId,
    val fieldId: FieldId?,   // null = the item's general attachments
    val name: String,
    val source: Source,      // StoredFile(hash, mime, size) or Link(url)
    val addedAt: Instant,
)
```

- File contents live outside the database, behind a `FileStore` interface: app storage on Android, `~/.diem/files` on desktop and the browser’s private file system on web.
- Files are copied in and named by content hash, so moving the original breaks nothing and duplicates are stored once.
- Deleting an item removes its attachment records. A stored file is removed only when no record points to it.
- Start with a 25 MB limit per file. Web storage has a browser quota, so show a clear error when a save fails.
- Export and backup must include the files. Android’s automatic backup has a 25 MB total limit, so exclude attachments from it and offer a manual export.
- Files open in the system’s default app. The local server does not serve them.

## Windows and filters

Build **one filter model** and use it for window rules, saved views and preset sources. It combines conditions on type, tag, priority, workspace or specific item with AND, OR and NOT.

What a window means:

- A **Required** window accepts only matching items. A **Preferred** window ranks matching items higher but allows others.
- Where windows overlap, an item must satisfy every Required one.
- The scheduler never breaks a Required rule. Manual placement is allowed with a visible warning.
- A fixed-time event that breaks a rule is flagged, not moved.

A window limits what goes inside it. It does not reserve matching tasks, which can still be placed elsewhere.

## Scheduler presets

Presets behave like Google Calendar’s sidebar calendars: a list with a colour and a checkbox each. A preset holds references to windows, plus settings such as which tasks it draws from, buffer between blocks and maximum scheduled hours per day.

Enabled presets are merged into one **ruleset** before scheduling. Window rules combine as above, and for conflicting limits the stricter value wins: the longest buffer and the lowest daily cap. Task sources are combined, so a task is eligible if any enabled preset includes it. With no preset enabled, nothing is auto-scheduled.

## Auto-scheduling

The engine is a pure function in `core`: items, ruleset, existing blocks, current time and horizon go in; proposed blocks and problems come out.

1. Expand recurring tasks, events and windows over the horizon (two weeks to start).
2. Remove time taken by events and pinned blocks. Events marked free take no time.
3. Collect eligible leaf tasks with an effective deadline. Skip Waiting and On hold.
4. Order them by least slack before the risk-free deadline, then priority, then creation order, but never place a task before the ones it depends on.
5. Place each in the earliest slot its windows allow, splitting down to its minimum block.
6. If it cannot finish by the risk-free deadline, use time up to the hard deadline and mark it **At risk**.
7. If it still does not fit, mark it **Unschedulable** and say why: no time, no matching window, blocked, or already overdue.

With only a hard deadline, treat it as both targets. With only a risk-free deadline, treat it as a soft target that may be overrun with a warning.

By default the schedule is rearranged **only when you ask**, and you see a preview to accept or discard. When a change makes the schedule out of date, a dialog offers **Reschedule** or **Not now**, with a **Don’t ask again** checkbox. Ticking it with Reschedule turns on automatic rescheduling, with Undo. Ticking it with Not now keeps it manual and shows only an “out of date” marker. Settings can change this later.

Pinned blocks never move. The same inputs must always give the same result, which makes the engine easy to test. This greedy method will not always find the best arrangement; improve it only when real use shows where.

## Calendar and feed

The calendar takes Google Calendar’s layout: Day, Week, Month and Agenda views, a mini month and preset list in the sidebar, and an all-day row for multi-day items. Windows are tinted bands behind events and blocks. Dragging a block moves and pins it. Start with Week and Day, without drag and drop.

The feed ranks what to do now: the current block first, then at-risk tasks, then upcoming blocks and events, then undated tasks that match the current window. Each card offers Done, Start, Snooze or Not now. The last group is how undated tasks still get suggested without being placed on the calendar.

## Workspaces and navigation

As in ClickUp, a left rail lists workspaces. Each workspace has tabs for its saved views, starting with Table, then Calendar and Feed filtered to that workspace. A global Calendar and Feed sit above the list. Filtering what you see does not change what the scheduler treats as busy.

## Architecture and storage

Keep the Kotlin Multiplatform module split, Compose, Koin, tags and the priority and status concepts. Replace the plan entities, builder, plan repository, plan use cases and snapshot format.

Move from the single JSON file to a database. **Room 3.0** is the candidate to try first: it is stable and supports Wasm alongside Android and desktop. Its web storage runs in a web worker and its database calls are suspending, so prove it on all three targets before committing. This also removes the current risk of a failed read overwriting your data.

Store enums as stable names, not ordinals. Store exact moments as instants, and recurring windows as local time plus a time zone.

## Delivery phases

Each phase ends with something you can use or verify.

| Phase | Work | Done when |
| --- | --- | --- |
| 0. Foundations | Test setup and CI; Room spike; lock the server to localhost | All targets build in CI and a record survives restart on each |
| 1. Model | Task, Event, Window, task tree rules, dependencies, filter model, custom field and attachment storage, repetition rules and exceptions, repositories | Unit tests cover completion, progress, deadlines, cycles and filters |
| 2. Workspaces and table | Workspace rail, table view, create and edit forms, custom columns, attachments, saved filter and sort | You can manage all three types without the old screens |
| 3. Calendar | Week and Day views, recurrence, window bands, manual pinned blocks | Recurring items render correctly, including across midnight |
| 4. Scheduler | Presets, ruleset merge, engine, preview and accept, problem list, missed occurrences, rescheduling and deadline-inheritance dialogs | Scenario tests pass and the same input gives the same schedule |
| 5. Feed | Ranking, card actions, snooze | You can run a day from the feed |
| 6. Polish | Month and Agenda views, drag and resize, more grouping | Decided by what annoys you in daily use |

Delete the old plan code at the end of phase 2. There is no real data to import, so the new database starts empty.

## Decisions made

1. Windows do not reserve tasks for themselves.
2. Events can be marked free.
3. Rescheduling happens only on request by default, with an opt-in to automatic.
4. Tasks support dependencies. Release on cancel is set per dependency.
5. Dependency deadline inheritance is manual by default, with an opt-in to automatic.
6. A repeating series cannot depend on outside tasks.
7. There is no real data to import.
