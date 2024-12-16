package io.diem.app.presentation.navigation.destination

import androidx.navigation.NamedNavArgument
import androidx.navigation.NavDeepLink


sealed class Destination(
    open val id: String,
    open val simpleName: String,
    open val requiredParameters: List<NamedNavArgument>,
    open val optionalParameters: List<NamedNavArgument>,
    open val deepLinks: List<NavDeepLink>,
) : NavigationLocation {

    val genericRoute: String
        get() {

            val requiredParamsComponent = if (requiredParameters.isNotEmpty()) {
                requiredParameters.joinToString("") {
                    "/{${it.name}}"
                }
            } else ""
            val optionalParamsComponent =

                if (optionalParameters.isNotEmpty()) {
                    "?" +
                            optionalParameters
                                .joinToString(separator = "&") {
                                    "${it.name}={${it.name}}"
                                }
                } else {
                    ""
                }

            return "${id}${requiredParamsComponent}$optionalParamsComponent"

        }

    val navArguments
        get() = setOf(requiredParameters, optionalParameters).flatten()

    abstract class Location(
        override val id: String,
        override val simpleName: String,
        override val requiredParameters: List<NamedNavArgument>,
        override val optionalParameters: List<NamedNavArgument>,
        override val deepLinks: List<NavDeepLink>,
    ) : Destination(id, simpleName, requiredParameters, optionalParameters, deepLinks)

    abstract class Locus(
        override val id: String,
        override val simpleName: String,
        override val requiredParameters: List<NamedNavArgument>,
        override val optionalParameters: List<NamedNavArgument>,
        override val deepLinks: List<NavDeepLink>,
        open val loci: Set<Location>,
    ) : Destination(id, simpleName, requiredParameters, optionalParameters, deepLinks)

    fun route(): RouteBuilder {
        return RouteBuilder.new(this)
    }

    fun route(builder: RouteBuilder.() -> Unit = {}): String {
        return RouteBuilder
            .new(this)
            .apply(builder)
            .build()
    }
}

interface RouteBuilder {

    val genericRoute: String

    fun applyRequiredParameters(
        parameterValues: MutableMap<String, Any?>.() -> Unit,
    ): RouteBuilder

    fun applyOptionalParameters(
        parameterValues: MutableMap<String, Any?>.() -> Unit,
    ): RouteBuilder

    fun build(): String

    companion object {

        fun new(destination: Destination): RouteBuilder {
            return RouteBuilderImpl(destination.genericRoute)
        }
    }
}

private class RouteBuilderImpl(override val genericRoute: String) : RouteBuilder {

    private var requiredApplicator: String.() -> String = { this }
    private var optionalApplicator: String.() -> String = { this }

    override fun applyRequiredParameters(
        parameterValues: MutableMap<String, Any?>.() -> Unit,
    ): RouteBuilder {
        requiredApplicator = {
            var localAppliedRoute = this
            buildMap(parameterValues).forEach {
                localAppliedRoute =
                    localAppliedRoute.replace("/${it.key}", "/${it.value.toString()}")
            }
            localAppliedRoute
        }
        return this
    }

    override fun applyOptionalParameters(
        parameterValues: MutableMap<String, Any?>.() -> Unit,
    ): RouteBuilder {
        optionalApplicator = {
            var localAppliedRoute = this
            buildMap(parameterValues).forEach {
                localAppliedRoute = localAppliedRoute.replace(
                    oldValue = "{${it.key}}",
                    newValue = it.value.toString()
                )
            }
            localAppliedRoute
        }
        return this
    }

    override fun build(): String {
        val finalRoute = genericRoute
            .requiredApplicator()
            .optionalApplicator()

        return finalRoute
    }
}


