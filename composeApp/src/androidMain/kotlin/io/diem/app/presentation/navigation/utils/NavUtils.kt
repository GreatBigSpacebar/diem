package io.diem.app.presentation.navigation.utils

import androidx.lifecycle.Lifecycle
import androidx.navigation.NavHostController


fun NavHostController.popBackStackSafely() {
    if (currentEntryIsResumed
        && previousBackStackEntry != null
    ) {
        popBackStack()
    }
}

val NavHostController.currentEntryIsResumed
    get() = currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED

fun NavHostController.popBackStackResumed() {
    if (currentEntryIsResumed) {
        popBackStack()
    }
}

