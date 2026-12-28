package io.diem.app

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.Workspaces
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import core.diem.lib.presentation.TagManager
import core.diem.lib.presentation.locus.library.usecases.LibraryUseCases
import core.diem.lib.presentation.locus.planviewer.usecases.PlanViewerUseCases
import core.diem.lib.presentation.locus.taskpool.usecases.TaskPoolUseCases
import io.diem.app.state.DiemTab
import io.diem.app.state.LibraryController
import io.diem.app.state.PlanViewerController
import io.diem.app.state.TagsController
import io.diem.app.state.TaskPoolController
import io.diem.app.theme.DiemTheme
import io.diem.app.ui.components.DiemBrandMark
import io.diem.app.ui.screens.LibraryScreen
import io.diem.app.ui.screens.PlanViewerScreen
import io.diem.app.ui.screens.TagsScreen
import io.diem.app.ui.screens.TaskPoolScreen
import org.koin.mp.KoinPlatform.getKoin


@Composable
fun DiemApp() {
    val systemDark = isSystemInDarkTheme()
    var darkTheme by remember { mutableStateOf(systemDark) }

    val scope = rememberCoroutineScope()
    val koin = remember {
        getKoin()
    }
    val taskPoolController =
        remember { TaskPoolController(koin.get<TaskPoolUseCases>(), scope) }
    val libraryController =
        remember { LibraryController(koin.get<LibraryUseCases>(), scope) }
    val tagsController =
        remember { TagsController(koin.get<TagManager>(), scope) }
    val planViewerController = remember {
        PlanViewerController(
            koin.get<PlanViewerUseCases>(),
            koin.get<TagManager>(),
            scope
        )
    }

    var activeTab by remember { mutableStateOf(DiemTab.TaskPool) }
    var selectedPlanKey by remember { mutableStateOf<String?>(null) }

    val taskPoolState by taskPoolController.state.collectAsState()
    val libraryState by libraryController.state.collectAsState()
    val tagsState by tagsController.state.collectAsState()
    val viewerState by planViewerController.state.collectAsState()

    fun openPlan(absKey: String) {
        selectedPlanKey = absKey
        planViewerController.openPlan(absKey)
    }

    fun closePlan() {
        selectedPlanKey = null
        planViewerController.openPlan(null)
    }

    DiemTheme(darkTheme = darkTheme) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            val isWideScreen = maxWidth >= 700.dp

            if (isWideScreen) {
                // Tablet / Desktop / Web canonical NavigationRail + List-Detail layout
                Row(modifier = Modifier.fillMaxSize()) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        header = {
                            Column(
                                modifier = Modifier.padding(
                                    top = 12.dp,
                                    bottom = 12.dp
                                ),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                DiemBrandMark(size = 40.dp)
                            }
                        },
                    ) {
                        DiemTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = tab.iconFor(selected),
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(
                            onClick = { darkTheme = !darkTheme },
                            modifier = Modifier.padding(bottom = 12.dp),
                        ) {
                            Icon(
                                imageVector = if (darkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = "Toggle theme",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    if (activeTab == DiemTab.Tags) {
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            TagsScreen(
                                state = tagsState,
                                showCompactHeaderControls = false,
                                isDarkTheme = darkTheme,
                                onToggleTheme = { darkTheme = !darkTheme },
                                onCreateTag = tagsController::createTag,
                                onCreateCategory = tagsController::createCategory,
                                onRenameTag = tagsController::renameTag,
                                onDeleteTag = tagsController::deleteTag,
                                modifier = Modifier.widthIn(max = 900.dp),
                            )
                        }
                    } else {
                        // List pane
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            Crossfade(targetState = activeTab) { tab ->
                                when (tab) {
                                    DiemTab.TaskPool -> TaskPoolScreen(
                                        state = taskPoolState,
                                        selectedPlanKey = selectedPlanKey,
                                        showCompactHeaderControls = false,
                                        isDarkTheme = darkTheme,
                                        onToggleTheme = {
                                            darkTheme = !darkTheme
                                        },
                                        requestAbstractKey = taskPoolController::requestAbstractKey,
                                        onOpenPlan = ::openPlan,
                                        onCreateTask = { title ->
                                            taskPoolController.createTask(
                                                title,
                                                ::openPlan
                                            )
                                        },
                                        onFilterChange = taskPoolController::setFilter,
                                        onSortChange = taskPoolController::setSort,
                                        onEvent = taskPoolController::onEvent,
                                    )

                                    DiemTab.Library -> LibraryScreen(
                                        state = libraryState,
                                        selectedPlanKey = selectedPlanKey,
                                        showCompactHeaderControls = false,
                                        isDarkTheme = darkTheme,
                                        onToggleTheme = {
                                            darkTheme = !darkTheme
                                        },
                                        requestAbstractKey = libraryController::requestAbstractKey,
                                        onFilterChange = libraryController::setFilter,
                                        onOpenPlan = ::openPlan,
                                        onCreatePlan = { kind, title ->
                                            libraryController.createPlan(
                                                kind,
                                                title,
                                                ::openPlan
                                            )
                                        },
                                        onToggleHighlight = libraryController::toggleHighlight,
                                        onUpdateStatus = libraryController::setStatus,
                                        onUpdatePriority = libraryController::setPriority,
                                        onDeletePlan = libraryController::deletePlan,
                                    )

                                    DiemTab.Tags -> Unit
                                }
                            }
                        }

                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Detail inspector pane
                        Box(modifier = Modifier.weight(1.12f).fillMaxHeight()) {
                            PlanViewerScreen(
                                state = viewerState,
                                showBackButton = false,
                                onBack = ::closePlan,
                                onEvent = planViewerController::onEvent,
                                onCreateAndAddTag = planViewerController::createAndAddTag,
                                onCreateAndSetCategory = planViewerController::createAndSetCategory,
                            )
                        }
                    }
                }
            } else {
                // Compact mobile layout
                if (selectedPlanKey != null) {
                    PlanViewerScreen(
                        state = viewerState,
                        showBackButton = true,
                        onBack = ::closePlan,
                        onEvent = planViewerController::onEvent,
                        onCreateAndAddTag = planViewerController::createAndAddTag,
                        onCreateAndSetCategory = planViewerController::createAndSetCategory,
                    )
                } else {
                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        bottomBar = {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                windowInsets = WindowInsets.navigationBars,
                            ) {
                                DiemTab.entries.forEach { tab ->
                                    val selected = activeTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { activeTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = tab.iconFor(
                                                    selected
                                                ),
                                                contentDescription = tab.label,
                                            )
                                        },
                                        label = { Text(tab.label) },
                                    )
                                }
                            }
                        },
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                        ) {
                            Crossfade(targetState = activeTab) { tab ->
                                when (tab) {
                                    DiemTab.TaskPool -> TaskPoolScreen(
                                        state = taskPoolState,
                                        selectedPlanKey = null,
                                        showCompactHeaderControls = true,
                                        isDarkTheme = darkTheme,
                                        onToggleTheme = {
                                            darkTheme = !darkTheme
                                        },
                                        requestAbstractKey = taskPoolController::requestAbstractKey,
                                        onOpenPlan = ::openPlan,
                                        onCreateTask = { title ->
                                            taskPoolController.createTask(
                                                title,
                                                ::openPlan
                                            )
                                        },
                                        onFilterChange = taskPoolController::setFilter,
                                        onSortChange = taskPoolController::setSort,
                                        onEvent = taskPoolController::onEvent,
                                    )

                                    DiemTab.Library -> LibraryScreen(
                                        state = libraryState,
                                        selectedPlanKey = null,
                                        showCompactHeaderControls = true,
                                        isDarkTheme = darkTheme,
                                        onToggleTheme = {
                                            darkTheme = !darkTheme
                                        },
                                        requestAbstractKey = libraryController::requestAbstractKey,
                                        onFilterChange = libraryController::setFilter,
                                        onOpenPlan = ::openPlan,
                                        onCreatePlan = { kind, title ->
                                            libraryController.createPlan(
                                                kind,
                                                title,
                                                ::openPlan
                                            )
                                        },
                                        onToggleHighlight = libraryController::toggleHighlight,
                                        onUpdateStatus = libraryController::setStatus,
                                        onUpdatePriority = libraryController::setPriority,
                                        onDeletePlan = libraryController::deletePlan,
                                    )

                                    DiemTab.Tags -> TagsScreen(
                                        state = tagsState,
                                        showCompactHeaderControls = true,
                                        isDarkTheme = darkTheme,
                                        onToggleTheme = {
                                            darkTheme = !darkTheme
                                        },
                                        onCreateTag = tagsController::createTag,
                                        onCreateCategory = tagsController::createCategory,
                                        onRenameTag = tagsController::renameTag,
                                        onDeleteTag = tagsController::deleteTag,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun DiemTab.iconFor(selected: Boolean) = when (this) {
    DiemTab.TaskPool -> if (selected) Icons.AutoMirrored.Rounded.ListAlt else Icons.AutoMirrored.Outlined.ListAlt
    DiemTab.Library -> if (selected) Icons.Rounded.Workspaces else Icons.Outlined.Workspaces
    DiemTab.Tags -> if (selected) Icons.Rounded.Tag else Icons.Outlined.Tag
}
