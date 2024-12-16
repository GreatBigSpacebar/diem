/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package io.diem.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.diem.app.presentation.locations.planviewer.PlanViewerLocation
import io.diem.app.presentation.locations.planviewer.PlanViewerLocationTokens.OptionalParameters.OBJECT_ID_ARGUMENT_KEY
import io.diem.app.presentation.locations.planviewer.PlanViewerViewModel
import io.diem.app.presentation.locations.taskpool.TaskPoolLocation
import io.diem.app.presentation.locations.taskpool.TaskPoolViewModel
import io.diem.app.presentation.navigation.destination.DiemDestination.Companion.location
import io.diem.app.presentation.navigation.destination.Screen
import io.diem.app.presentation.navigation.navigator.RootNavigator
import org.koin.androidx.compose.koinViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    AndroidApp()
                }
            }
        }
    }
}


@Suppress("LocalVariableName", "SpellCheckingInspection", "UNUSED_ANONYMOUS_PARAMETER")
@Composable
fun AndroidApp() {
    RootNavigator(startDestination = TaskPoolLocation) { NHC ->
        location(TaskPoolLocation) { NBSE ->
            val vm: TaskPoolViewModel = koinViewModel()
            TaskPoolLocation.Screen(NHC, vm)
        }
        location(PlanViewerLocation) { NBSE ->
            NBSE.savedStateHandle.apply {
                set(
                    OBJECT_ID_ARGUMENT_KEY,
                    NBSE.arguments?.getString(OBJECT_ID_ARGUMENT_KEY)
                )
            }
            val vm: PlanViewerViewModel = koinViewModel()
            PlanViewerLocation.Screen(navHostController = NHC, viewmodel = vm)
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    AndroidApp()
}