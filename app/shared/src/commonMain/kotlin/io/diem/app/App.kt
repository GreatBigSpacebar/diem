package io.diem.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TableRows
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import core.diem.lib.entities.Status
import core.diem.lib.model.CustomFieldDefinition
import core.diem.lib.model.ItemType
import core.diem.lib.model.SavedView
import core.diem.lib.model.SchedulerPreset
import core.diem.lib.model.ViewKind
import core.diem.lib.model.Window
import core.diem.lib.model.Workspace
import io.diem.app.state.DiemNavTarget
import io.diem.app.state.DiemStateController
import io.diem.app.theme.DiemTheme
import io.diem.app.ui.components.CustomFieldCreatorDialog
import io.diem.app.ui.components.DeadlineInheritanceDialog
import io.diem.app.ui.components.DiemBrandMark
import io.diem.app.ui.components.FilterBuilderDialog
import io.diem.app.ui.components.PresetEditorDialog
import io.diem.app.ui.components.RecurrenceScopeDialog
import io.diem.app.ui.components.ReschedulePromptDialog
import io.diem.app.ui.components.SavedViewDialog
import io.diem.app.ui.components.WorkspaceCreatorDialog
import io.diem.app.ui.screens.CalendarScreen
import io.diem.app.ui.screens.FeedScreen
import io.diem.app.ui.screens.ItemEditorPane
import io.diem.app.ui.screens.SettingsScreen
import io.diem.app.ui.screens.TableScreen
import io.diem.app.ui.screens.TagsManageScreen
import org.koin.mp.KoinPlatform.getKoin

@Composable
fun DiemApp() {
    val systemDark = isSystemInDarkTheme()
    var darkTheme by remember { mutableStateOf(systemDark) }
    val scope = rememberCoroutineScope()
    val koin = remember { getKoin() }

    val controller = remember {
        DiemStateController(
            workspaceRepo = koin.get(),
            itemRepo = koin.get(),
            blockRepo = koin.get(),
            fieldRepo = koin.get(),
            attachmentRepo = koin.get(),
            presetRepo = koin.get(),
            viewRepo = koin.get(),
            recurrenceRepo = koin.get(),
            settingsRepo = koin.get(),
            tagManager = koin.get(),
            fileStore = koin.get(),
            scope = scope,
        )
    }

    val state by controller.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var showWorkspaceDialog by remember { mutableStateOf(false) }
    var editingWorkspace by remember { mutableStateOf<Workspace?>(null) }
    var showCustomFieldDialog by remember { mutableStateOf(false) }
    var editingCustomField by remember { mutableStateOf<CustomFieldDefinition?>(null) }
    var editingPreset by remember { mutableStateOf<Pair<Boolean, SchedulerPreset?>?>(null) }
    var filterDialogTarget by remember { mutableStateOf<SavedView?>(null) }
    var windowRuleTarget by remember { mutableStateOf<Window?>(null) }
    var newViewWorkspaceId by remember { mutableStateOf<String?>(null) }
    var renamingView by remember { mutableStateOf<SavedView?>(null) }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        controller.dismissToast()
    }

    DiemTheme(darkTheme = darkTheme) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
        ) { innerPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                val isWide = maxWidth >= 760.dp

                Column(modifier = Modifier.fillMaxSize()) {
                    // Surface corrupt-table load error clearly without overwriting data
                    state.loadError?.let { err ->
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = controller::dismissLoadError) {
                                    Text("Dismiss", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }

                    if (isWide) {
                        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            // ClickUp-style left workspace rail
                            WorkspaceRail(
                                state = state,
                                isDark = darkTheme,
                                onToggleTheme = { darkTheme = !darkTheme },
                                onNavigate = controller::navigate,
                                onNewWorkspace = { showWorkspaceDialog = true },
                                modifier = Modifier.width(216.dp).fillMaxHeight(),
                            )
                            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            // Main workspace/global canvas
                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                MainCanvas(
                                    state = state,
                                    controller = controller,
                                    isCompact = false,
                                    onOpenFilterDialog = { filterDialogTarget = it },
                                    onOpenPresetEditor = { editingPreset = true to it },
                                    onNewCustomField = { showCustomFieldDialog = true },
                                    onEditCustomField = { editingCustomField = it },
                                    onNewWorkspace = { showWorkspaceDialog = true },
                                    onEditWorkspace = { editingWorkspace = it },
                                    onNewSavedView = { newViewWorkspaceId = it },
                                    onRenameSavedView = { renamingView = it },
                                )
                            }
                        }

                        // Google Calendar Web–inspired centered progressive modal on wide screens
                        if (state.selectedItem != null) {
                            Dialog(
                                onDismissRequest = { controller.selectItem(null) },
                                properties = DialogProperties(usePlatformDefaultWidth = false),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    tonalElevation = 6.dp,
                                    shadowElevation = 12.dp,
                                    modifier = Modifier
                                        .padding(24.dp)
                                        .widthIn(min = 420.dp, max = 560.dp)
                                        .heightIn(max = 760.dp)
                                        .fillMaxWidth(),
                                ) {
                                    ItemEditorPane(
                                        item = state.selectedItem,
                                        state = state,
                                        showBackButton = true,
                                        onBack = { controller.selectItem(null) },
                                        onSave = { controller.saveItem(it, state.selectedOccurrenceDate) },
                                        onDelete = { controller.deleteItem(it, state.selectedOccurrenceDate) },
                                        onAddDependency = { dep, pre -> controller.addDependency(dep, pre) },
                                        onRemoveDependency = controller::removeDependency,
                                        onToggleReleaseOnCancel = controller::toggleDependencyReleaseOnCancel,
                                        onToggleInheritDeadline = controller::toggleDependencyInheritDeadline,
                                        onAddLinkAttachment = { id, name, url, fieldId ->
                                            controller.addLinkAttachment(id, name, url, fieldId)
                                        },
                                        onAddStoredFileAttachment = { id, name, bytes, mime, fieldId ->
                                            controller.addStoredFileAttachment(id, name, bytes, mime, fieldId)
                                        },
                                        onOpenStoredAttachment = controller::openStoredAttachment,
                                        onDeleteAttachment = controller::deleteAttachment,
                                        onAttachmentError = controller::showToast,
                                        onOpenWindowRuleBuilder = { windowRuleTarget = it },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    } else {
                        // Compact phone layout
                        if (state.selectedItem != null) {
                            ItemEditorPane(
                                item = state.selectedItem,
                                state = state,
                                showBackButton = true,
                                onBack = { controller.selectItem(null) },
                                onSave = { controller.saveItem(it, state.selectedOccurrenceDate) },
                                onDelete = { controller.deleteItem(it, state.selectedOccurrenceDate) },
                                onAddDependency = { dep, pre -> controller.addDependency(dep, pre) },
                                onRemoveDependency = controller::removeDependency,
                                onToggleReleaseOnCancel = controller::toggleDependencyReleaseOnCancel,
                                onToggleInheritDeadline = controller::toggleDependencyInheritDeadline,
                                onAddLinkAttachment = { id, name, url, fieldId ->
                                    controller.addLinkAttachment(id, name, url, fieldId)
                                },
                                onAddStoredFileAttachment = { id, name, bytes, mime, fieldId ->
                                    controller.addStoredFileAttachment(id, name, bytes, mime, fieldId)
                                },
                                onOpenStoredAttachment = controller::openStoredAttachment,
                                onDeleteAttachment = controller::deleteAttachment,
                                onAttachmentError = controller::showToast,
                                onOpenWindowRuleBuilder = { windowRuleTarget = it },
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                            )
                        } else {
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                MainCanvas(
                                    state = state,
                                    controller = controller,
                                    isCompact = true,
                                    onOpenFilterDialog = { filterDialogTarget = it },
                                    onOpenPresetEditor = { editingPreset = true to it },
                                    onNewCustomField = { showCustomFieldDialog = true },
                                    onEditCustomField = { editingCustomField = it },
                                    onNewWorkspace = { showWorkspaceDialog = true },
                                    onEditWorkspace = { editingWorkspace = it },
                                    onNewSavedView = { newViewWorkspaceId = it },
                                    onRenameSavedView = { renamingView = it },
                                )
                            }
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                windowInsets = WindowInsets.navigationBars,
                            ) {
                                val firstWsId = state.workspaces.firstOrNull()?.id
                                NavigationBarItem(
                                    selected = state.navTarget == DiemNavTarget.GlobalFeed,
                                    onClick = { controller.navigate(DiemNavTarget.GlobalFeed) },
                                    icon = { Icon(Icons.Rounded.DynamicFeed, contentDescription = "Feed") },
                                    label = { Text("Feed", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                )
                                NavigationBarItem(
                                    selected = state.navTarget == DiemNavTarget.GlobalCalendar,
                                    onClick = { controller.navigate(DiemNavTarget.GlobalCalendar) },
                                    icon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = "Calendar") },
                                    label = { Text("Calendar", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                )
                                NavigationBarItem(
                                    selected = state.navTarget is DiemNavTarget.WorkspaceView,
                                    onClick = {
                                        if (firstWsId != null) controller.navigate(DiemNavTarget.WorkspaceView(firstWsId))
                                    },
                                    icon = { Icon(Icons.Rounded.TableRows, contentDescription = "Table") },
                                    label = { Text("Table", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                )
                                NavigationBarItem(
                                    selected = state.navTarget == DiemNavTarget.Settings,
                                    onClick = { controller.navigate(DiemNavTarget.Settings) },
                                    icon = { Icon(Icons.Rounded.Settings, contentDescription = "Settings") },
                                    label = { Text("Settings", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Modal Dialogs
        state.recurrenceScopePrompt?.let { prompt ->
            RecurrenceScopeDialog(prompt = prompt, onDismiss = controller::dismissRecurrencePrompt)
        }
        if (state.showRescheduleDialog) {
            ReschedulePromptDialog(onDecision = controller::resolveReschedulePrompt)
        }
        state.pendingInheritance?.let { suggestion ->
            val preTitle = state.items.firstOrNull { it.id == suggestion.predecessorTaskId }?.title ?: suggestion.predecessorTaskId
            val depTitle = state.items.firstOrNull { it.id == suggestion.dependentTaskId }?.title ?: suggestion.dependentTaskId
            DeadlineInheritanceDialog(
                suggestion = suggestion,
                predecessorTitle = preTitle,
                dependentTitle = depTitle,
                onDecision = controller::resolveDeadlineInheritance,
            )
        }
        if (showWorkspaceDialog) {
            WorkspaceCreatorDialog(
                onCreate = { name, color ->
                    controller.createWorkspace(name, color)
                    showWorkspaceDialog = false
                },
                onDismiss = { showWorkspaceDialog = false },
            )
        }
        editingWorkspace?.let { ws ->
            WorkspaceCreatorDialog(
                initial = ws,
                onCreate = { name, color ->
                    controller.updateWorkspace(ws.copy(name = name, colorHex = color))
                    editingWorkspace = null
                },
                onDismiss = { editingWorkspace = null },
            )
        }
        if (showCustomFieldDialog) {
            val defaultWs = state.activeWorkspaceId ?: state.workspaces.firstOrNull()?.id ?: "ws_personal"
            CustomFieldCreatorDialog(
                workspaces = state.workspaces,
                defaultWorkspaceId = defaultWs,
                onCreate = { wsId, name, type, applies, currency, decimals, maxRating, options, required ->
                    controller.createCustomField(wsId, name, type, applies, currency, decimals, maxRating, options, required)
                    showCustomFieldDialog = false
                },
                onDismiss = { showCustomFieldDialog = false },
            )
        }
        editingCustomField?.let { existingField ->
            CustomFieldCreatorDialog(
                workspaces = state.workspaces,
                defaultWorkspaceId = existingField.workspaceId,
                initial = existingField,
                onCreate = { _, name, _, applies, currency, decimals, maxRating, options, required ->
                    controller.updateCustomField(
                        existingField.copy(
                            name = name,
                            appliesTo = applies,
                            currency = currency,
                            decimals = decimals,
                            maxRating = maxRating,
                            options = options,
                            required = required,
                        ),
                    )
                    editingCustomField = null
                },
                onDismiss = { editingCustomField = null },
            )
        }
        newViewWorkspaceId?.let { wsId ->
            SavedViewDialog(
                title = "New Saved View",
                allowKindPicker = true,
                onConfirm = { name, kind ->
                    controller.createSavedView(wsId, name, kind)
                    newViewWorkspaceId = null
                },
                onDismiss = { newViewWorkspaceId = null },
            )
        }
        renamingView?.let { targetView ->
            SavedViewDialog(
                title = "Rename View",
                initialName = targetView.name,
                allowKindPicker = false,
                onConfirm = { name, _ ->
                    controller.renameView(targetView.id, name)
                    renamingView = null
                },
                onDismiss = { renamingView = null },
            )
        }
        editingPreset?.let { (_, existing) ->
            PresetEditorDialog(
                initial = existing,
                windows = state.items.filterIsInstance<Window>(),
                onSave = { preset ->
                    controller.upsertPreset(preset)
                    editingPreset = null
                },
                onDismiss = { editingPreset = null },
            )
        }
        filterDialogTarget?.let { view ->
            FilterBuilderDialog(
                title = "Filter view: ${view.name}",
                initialFilter = view.filter,
                workspaces = state.workspaces,
                items = state.items,
                onApply = { filter ->
                    controller.updateView(view.copy(filter = filter))
                    filterDialogTarget = null
                },
                onDismiss = { filterDialogTarget = null },
            )
        }
        windowRuleTarget?.let { window ->
            FilterBuilderDialog(
                title = "Window rule: ${window.title}",
                initialFilter = window.rule,
                workspaces = state.workspaces,
                items = state.items,
                onApply = { filter ->
                    controller.saveItem(window.copy(rule = filter))
                    windowRuleTarget = null
                },
                onDismiss = { windowRuleTarget = null },
            )
        }
    }
}

@Composable
private fun WorkspaceRail(
    state: io.diem.app.state.DiemUiState,
    isDark: Boolean,
    onToggleTheme: () -> Unit,
    onNavigate: (DiemNavTarget) -> Unit,
    onNewWorkspace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DiemBrandMark(size = 34.dp)
            Text("Diem", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = onToggleTheme) {
                Icon(
                    imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = "Toggle theme",
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Global Calendar & Feed above workspaces list
        RailItem(
            label = "Global Calendar",
            icon = Icons.Rounded.CalendarMonth,
            selected = state.navTarget == DiemNavTarget.GlobalCalendar,
            onClick = { onNavigate(DiemNavTarget.GlobalCalendar) },
        )
        RailItem(
            label = "Global Feed",
            icon = Icons.Rounded.DynamicFeed,
            selected = state.navTarget == DiemNavTarget.GlobalFeed,
            onClick = { onNavigate(DiemNavTarget.GlobalFeed) },
        )

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp),
            color = MaterialTheme.colorScheme.outlineVariant,
        )

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "WORKSPACES",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
            )
            IconButton(onClick = onNewWorkspace) {
                Icon(Icons.Rounded.Add, contentDescription = "New workspace", modifier = Modifier.size(18.dp))
            }
        }

        state.workspaces.forEach { ws ->
            val selected = (state.navTarget as? DiemNavTarget.WorkspaceView)?.workspaceId == ws.id
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else Color.Transparent,
                onClick = { onNavigate(DiemNavTarget.WorkspaceView(ws.id)) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(Color(ws.colorHex)))
                    Text(
                        text = ws.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(Modifier.weight(1f))
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp),
            color = MaterialTheme.colorScheme.outlineVariant,
        )
        RailItem(
            label = "Tags",
            icon = Icons.Rounded.Tag,
            selected = state.navTarget == DiemNavTarget.Tags,
            onClick = { onNavigate(DiemNavTarget.Tags) },
        )
        RailItem(
            label = "Settings",
            icon = Icons.Rounded.Settings,
            selected = state.navTarget == DiemNavTarget.Settings,
            onClick = { onNavigate(DiemNavTarget.Settings) },
        )
    }
}

@Composable
private fun RailItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else Color.Transparent,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MainCanvas(
    state: io.diem.app.state.DiemUiState,
    controller: DiemStateController,
    isCompact: Boolean,
    onOpenFilterDialog: (SavedView) -> Unit,
    onOpenPresetEditor: (SchedulerPreset?) -> Unit,
    onNewCustomField: () -> Unit,
    onEditCustomField: (CustomFieldDefinition) -> Unit,
    onNewWorkspace: () -> Unit,
    onEditWorkspace: (Workspace) -> Unit,
    onNewSavedView: (String) -> Unit,
    onRenameSavedView: (SavedView) -> Unit,
) {
    when (val nav = state.navTarget) {
        DiemNavTarget.GlobalCalendar -> CalendarScreen(
            state = state,
            workspaceFilter = null,
            onShiftDays = controller::shiftCalendar,
            onSelectDate = controller::setCalendarDate,
            onSetWeekMode = controller::setCalendarWeekMode,
            onTogglePreset = controller::togglePreset,
            onNewPreset = { onOpenPresetEditor(null) },
            onRequestSchedule = controller::requestSchedulePreview,
            onAcceptPreview = controller::acceptSchedulePreview,
            onDiscardPreview = controller::discardSchedulePreview,
            onUndoSchedule = controller::undoLastSchedule,
            onSelectItem = { id, occDate -> controller.selectItem(id, occDate) },
            onCreateTask = { wsId, title, pinStart, est ->
                controller.createTask(wsId, title, pinStart = pinStart, estimateMinutes = est, openEditor = pinStart == null)
            },
            onCreateEvent = { wsId, title, isFree, date, time, dur, allDay ->
                controller.createEvent(wsId, title, isFree, date, time, dur, allDay, openEditor = false)
            },
            onCreateWindow = { wsId, title, strength, date, time, dur, repeating ->
                controller.createWindow(wsId, title, strength, date, time, dur, repeating, openEditor = false)
            },
            onCreatePinnedBlock = controller::createPinnedBlock,
            onUpdateBlock = controller::updateBlock,
            onDeleteBlock = controller::deleteBlock,
            onDeleteItem = { controller.deleteItem(it, null) },
        )

        DiemNavTarget.GlobalFeed -> FeedScreen(
            state = state,
            workspaceFilter = null,
            onDone = { controller.updateTaskStatus(it, Status.Complete) },
            onStartNow = controller::startTaskNow,
            onSnooze = controller::snoozeItem,
            onSelectItem = controller::selectItem,
            onRequestSchedule = controller::requestSchedulePreview,
        )

        is DiemNavTarget.WorkspaceView -> {
            val wsViews = state.viewsForWorkspace(nav.workspaceId)
            val activeView = state.currentView() ?: wsViews.firstOrNull()
            var showViewMenu by remember { mutableStateOf(false) }
            Column(modifier = Modifier.fillMaxSize()) {
                if (isCompact && state.workspaces.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        state.workspaces.forEach { ws ->
                            FilterChip(
                                selected = ws.id == nav.workspaceId,
                                onClick = { controller.navigate(DiemNavTarget.WorkspaceView(ws.id)) },
                                label = {
                                    Text(
                                        text = ws.name,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Color(ws.colorHex)),
                                    )
                                },
                            )
                        }
                        IconButton(onClick = onNewWorkspace) {
                            Icon(Icons.Rounded.Add, contentDescription = "New workspace", modifier = Modifier.size(18.dp))
                        }
                    }
                }
                if (wsViews.isNotEmpty() && activeView != null) {
                    val selectedIndex = wsViews.indexOfFirst { it.id == activeView.id }.coerceAtLeast(0)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PrimaryTabRow(
                            selectedTabIndex = selectedIndex,
                            modifier = Modifier.weight(1f),
                        ) {
                            wsViews.forEach { v ->
                                Tab(
                                    selected = v.id == activeView.id,
                                    onClick = { controller.navigate(DiemNavTarget.WorkspaceView(nav.workspaceId, v.id)) },
                                    text = {
                                        Text(
                                            text = v.name,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                )
                            }
                        }
                        Box {
                            IconButton(onClick = { showViewMenu = true }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Manage views")
                            }
                            DropdownMenu(expanded = showViewMenu, onDismissRequest = { showViewMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("New saved view") },
                                    onClick = {
                                        showViewMenu = false
                                        onNewSavedView(nav.workspaceId)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Rename '${activeView.name}'") },
                                    onClick = {
                                        showViewMenu = false
                                        onRenameSavedView(activeView)
                                    },
                                )
                                if (wsViews.size > 1) {
                                    DropdownMenuItem(
                                        text = { Text("Delete '${activeView.name}'") },
                                        onClick = {
                                            showViewMenu = false
                                            controller.deleteView(activeView.id)
                                        },
                                    )
                                }
                            }
                        }
                    }
                    when (activeView.kind) {
                        ViewKind.TABLE -> TableScreen(
                            state = state,
                            view = activeView,
                            onUpdateView = controller::updateView,
                            onSearchChange = controller::setSearchQuery,
                            onToggleExpand = controller::toggleTaskExpanded,
                            onSelectItem = controller::selectItem,
                            onCreateItem = { type, title ->
                                when (type) {
                                    ItemType.TASK -> controller.createTask(nav.workspaceId, title)
                                    ItemType.EVENT -> controller.createEvent(nav.workspaceId, title)
                                    ItemType.WINDOW -> controller.createWindow(nav.workspaceId, title)
                                }
                            },
                            onOpenFilterDialog = { onOpenFilterDialog(activeView) },
                            modifier = Modifier.weight(1f),
                        )
                        ViewKind.CALENDAR -> CalendarScreen(
                            state = state,
                            workspaceFilter = nav.workspaceId,
                            onShiftDays = controller::shiftCalendar,
                            onSelectDate = controller::setCalendarDate,
                            onSetWeekMode = controller::setCalendarWeekMode,
                            onTogglePreset = controller::togglePreset,
                            onNewPreset = { onOpenPresetEditor(null) },
                            onRequestSchedule = controller::requestSchedulePreview,
                            onAcceptPreview = controller::acceptSchedulePreview,
                            onDiscardPreview = controller::discardSchedulePreview,
                            onUndoSchedule = controller::undoLastSchedule,
                            onSelectItem = { id, occDate -> controller.selectItem(id, occDate) },
                            onCreateTask = { wsId, title, pinStart, est ->
                                controller.createTask(wsId, title, pinStart = pinStart, estimateMinutes = est, openEditor = pinStart == null)
                            },
                            onCreateEvent = { wsId, title, isFree, date, time, dur, allDay ->
                                controller.createEvent(wsId, title, isFree, date, time, dur, allDay, openEditor = false)
                            },
                            onCreateWindow = { wsId, title, strength, date, time, dur, repeating ->
                                controller.createWindow(wsId, title, strength, date, time, dur, repeating, openEditor = false)
                            },
                            onCreatePinnedBlock = controller::createPinnedBlock,
                            onUpdateBlock = controller::updateBlock,
                            onDeleteBlock = controller::deleteBlock,
                            onDeleteItem = { controller.deleteItem(it, null) },
                            modifier = Modifier.weight(1f),
                        )
                        ViewKind.FEED -> FeedScreen(
                            state = state,
                            workspaceFilter = nav.workspaceId,
                            onDone = { controller.updateTaskStatus(it, Status.Complete) },
                            onStartNow = controller::startTaskNow,
                            onSnooze = controller::snoozeItem,
                            onSelectItem = controller::selectItem,
                            onRequestSchedule = controller::requestSchedulePreview,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        DiemNavTarget.Tags -> TagsManageScreen(
            state = state,
            onCreateTag = controller::createTag,
            onDeleteTag = controller::deleteTag,
        )

        DiemNavTarget.Settings -> SettingsScreen(
            state = state,
            onUpdateSettings = controller::updateSettings,
            onTogglePreset = controller::togglePreset,
            onEditPreset = onOpenPresetEditor,
            onDeletePreset = controller::deletePreset,
            onNewCustomField = onNewCustomField,
            onEditCustomField = onEditCustomField,
            onDeleteCustomField = controller::deleteCustomField,
            onNewWorkspace = onNewWorkspace,
            onEditWorkspace = onEditWorkspace,
            onDeleteWorkspace = controller::deleteWorkspace,
        )
    }
}
