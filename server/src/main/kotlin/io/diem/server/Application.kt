package io.diem.server

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import core.diem.lib.entities.plan.Plan
import data.diem.lib.plan.PlanRepositoryImpl
import data.diem.lib.storage.DiemDatabase
import data.diem.lib.storage.createPlatformStore
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.InetSocketAddress

@Serializable
data class HealthResponse(
    val status: String = "ok",
    val service: String = "diem-server",
    val plansCount: Int,
    val tagsCount: Int,
)

@Serializable
data class CreateTaskRequest(
    val title: String,
    val note: String = "",
)

@Serializable
data class ErrorResponse(val error: String)

fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8080
    val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val database = DiemDatabase(createPlatformStore())
    val planRepository = PlanRepositoryImpl(database)

    val server = HttpServer.create(InetSocketAddress(port), 0)

    server.createContext("/health") { exchange ->
        val snap = database.snapshot.value
        exchange.sendJson(
            200,
            json.encodeToString(
                HealthResponse(
                    plansCount = snap.plans.size,
                    tagsCount = snap.tags.size,
                ),
            ),
        )
    }

    server.createContext("/api/snapshot") { exchange ->
        if (exchange.requestMethod != "GET") {
            exchange.sendJson(405, json.encodeToString(ErrorResponse("Method not allowed")))
            return@createContext
        }
        exchange.sendJson(200, json.encodeToString(database.snapshot.value))
    }

    server.createContext("/api/plans") { exchange ->
        when (exchange.requestMethod) {
            "GET" -> exchange.sendJson(200, json.encodeToString(database.snapshot.value.plans))
            "DELETE" -> {
                val id = exchange.requestURI.path.removePrefix("/api/plans").trim('/')
                if (id.isBlank()) {
                    exchange.sendJson(400, json.encodeToString(ErrorResponse("Missing plan id")))
                } else {
                    runBlocking { planRepository.deletePlan(id, recursive = false) }
                    exchange.sendJson(204, "")
                }
            }
            else -> exchange.sendJson(405, json.encodeToString(ErrorResponse("Method not allowed")))
        }
    }

    server.createContext("/api/tasks") { exchange ->
        when (exchange.requestMethod) {
            "GET" -> {
                val tasks = database.snapshot.value.plans.filter { it.kind == Plan.Kind.Task.ordinal }
                exchange.sendJson(200, json.encodeToString(tasks))
            }
            "POST" -> {
                val body = exchange.requestBody.bufferedReader().readText()
                val req = runCatching { json.decodeFromString<CreateTaskRequest>(body) }.getOrNull()
                if (req == null || req.title.isBlank()) {
                    exchange.sendJson(400, json.encodeToString(ErrorResponse("Invalid CreateTaskRequest")))
                    return@createContext
                }
                val created = runBlocking {
                    val entry = planRepository.createNewPlan(Plan.Kind.Task, req.title)
                    if (req.note.isNotBlank()) {
                        planRepository.updatePlanNote(entry.key, req.note)
                    }
                    database.snapshot.value.plans.firstOrNull { it.id == entry.key.toString() }
                }
                if (created != null) {
                    exchange.sendJson(201, json.encodeToString(created))
                } else {
                    exchange.sendJson(500, json.encodeToString(ErrorResponse("Failed to create task")))
                }
            }
            else -> exchange.sendJson(405, json.encodeToString(ErrorResponse("Method not allowed")))
        }
    }

    server.createContext("/api/tags") { exchange ->
        if (exchange.requestMethod != "GET") {
            exchange.sendJson(405, json.encodeToString(ErrorResponse("Method not allowed")))
            return@createContext
        }
        exchange.sendJson(200, json.encodeToString(database.snapshot.value.tags))
    }

    server.executor = null
    println("Diem server listening on http://0.0.0.0:$port")
    server.start()
}

private fun HttpExchange.sendJson(status: Int, payload: String) {
    val bytes = payload.toByteArray(Charsets.UTF_8)
    responseHeaders.add("Content-Type", "application/json; charset=utf-8")
    sendResponseHeaders(status, if (bytes.isEmpty()) -1L else bytes.size.toLong())
    if (bytes.isNotEmpty()) {
        responseBody.use { it.write(bytes) }
    } else {
        responseBody.close()
    }
}
