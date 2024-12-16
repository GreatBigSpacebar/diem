package io.diem.app.presentation.navigation.destination

import androidx.compose.runtime.Composable
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDeepLink
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.navigation


sealed interface DiemDestination {

    abstract class DiemLocation(
        override val id: String,
        override val simpleName: String,
        override val requiredParameters: List<NamedNavArgument>,
        override val optionalParameters: List<NamedNavArgument>,
        override val deepLinks: List<NavDeepLink>,
    ) : Destination.Location(id, simpleName, requiredParameters, optionalParameters, deepLinks)

    abstract class DiemLocus(
        override val id: String,
        override val simpleName: String,
        override val requiredParameters: List<NamedNavArgument>,
        override val optionalParameters: List<NamedNavArgument>,
        override val deepLinks: List<NavDeepLink>,
        override val loci: Set<DiemLocation>,
    ) : Destination.Locus(id, simpleName, requiredParameters, optionalParameters, deepLinks, loci)

    companion object {

        private val existingDestinations: MutableSet<String> = mutableSetOf()

        fun <T : DiemLocation> NavGraphBuilder.locus(
            locus: DiemLocus,
            resolveScreen: @Composable DiemLocation.(NavBackStackEntry) -> Unit
        ) {
            val registeredId = locus.id.registeredLocusId()

                        navigation(
                route = locus.genericRoute,
                startDestination = locus.loci.first().genericRoute
            ) {
                require(!existingDestinations.contains(registeredId)) {
                    LOCUS_ALREADY_EXISTS_ERROR.format(registeredId)
                }
                locus.loci.forEach {
                    location(it, resolveScreen)
                }
            }
            existingDestinations.add(registeredId)

        }

        fun <T : DiemLocation> NavGraphBuilder.location(
            location: T,
            resolveScreen: @Composable T.(NavBackStackEntry) -> Unit
        ) {
            val registeredId = location.id.registeredLocationId()
            require(!existingDestinations.contains(registeredId)) {
                LOCATION_ALREADY_EXISTS_ERROR.format(registeredId)
            }
            composable(
                route = location.genericRoute,
                arguments = location.navArguments,
                deepLinks = location.deepLinks
            ) {
                location.resolveScreen(it)
            }
            existingDestinations.add(registeredId)
        }
    }
}

private fun String.registeredLocationId() = "LTN_$this"
private fun String.registeredLocusId() = "LCS_$this"

private const val LOCUS_ALREADY_EXISTS_ERROR = "A Locus with the id %s already exists"
private const val LOCATION_ALREADY_EXISTS_ERROR = "A Location with the id %s already exists"
