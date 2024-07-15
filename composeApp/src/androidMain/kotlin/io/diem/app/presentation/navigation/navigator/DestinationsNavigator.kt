package io.diem.app.presentation.navigation.navigator

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import io.diem.app.presentation.navigation.destination.Destination


@Composable
fun RootNavigator(startDestination: Destination, builder: NavGraphBuilder.(NavHostController) -> Unit) {

    Navigator(
        rememberNavController(),
        startDestination,
        builder
    )
}

@Composable
fun Navigator(
    navHostController: NavHostController = rememberNavController(),
    startDestination: Destination,
    builder: NavGraphBuilder.(NavHostController) -> Unit,
) {
    NavHost(
        modifier = Modifier
            .systemBarsPadding()
            .navigationBarsPadding(),
        navController = navHostController,
        startDestination = startDestination.genericRoute
    ) {
        builder(navHostController)
    }
}