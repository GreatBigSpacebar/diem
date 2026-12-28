package io.diem.server

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.model.Task
import data.diem.lib.repository.ItemRepositoryImpl
import data.diem.lib.storage.DiemStore
import data.diem.lib.storage.createPlatformFileStore
import data.diem.lib.storage.createPlatformStore
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.InetAddress
import java.net.InetSocketAddress

@Serializable
data class HealthResponse(
    val status: String = "ok",
    val service: String = "diem-server",
    val workspacesCount: Int,
    val itemsCount: Int,
    val blocksCount: Int,
    val tagsCount: Int,
    val presetsCount: Int,
)

@Serializable
data class CreateTaskRequest(
    val workspaceId: String = "ws_personal",
    val title: String,
    val note: String = "",
)

@Serializable
data class ErrorResponse(val error: String)

fun createDiemServer(
    port: Int = 8080,
    store: DiemStore = DiemStore(createPlatformStore()),
    itemRepository: ItemRepositoryImpl = ItemRepositoryImpl(store, createPlatformFileStore()),
): HttpServer {
    val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "kind"
    }

    // Locked strictly to localhost (127.0.0.1); attachments are never served over HTTP.
    val loopback = InetAddress.getByName("127.0.0.1")
    val server = HttpServer.create(InetSocketAddress(loopback, port), 0)

    server.createContext("/health") { exchange ->
        val s = store.state.value
        exchange.sendJson(
            200,
            json.encodeToString(
                HealthResponse(
                    workspacesCount = s.workspaces.size,
                    itemsCount = s.items.size,
                    blocksCount = s.blocks.size,
                    tagsCount = s.tags.size,
                    presetsCount = s.presets.size,
                ),
            ),
        )
    }

    server.createContext("/api/workspaces") { exchange ->
        if (exchange.requestMethod != "GET") {
            exchange.sendJson(405, json.encodeToString(ErrorResponse("Method not allowed")))
            return@createContext
        }
        exchange.sendJson(200, json.encodeToString(store.state.value.workspaces))
    }

    server.createContext("/api/items") { exchange ->
        when (exchange.requestMethod) {
            "GET" -> exchange.sendJson(200, json.encodeToString(store.state.value.items))
            "DELETE" -> {
                val id = exchange.requestURI.path.removePrefix("/api/items").trim('/')
                if (id.isBlank()) {
                    exchange.sendJson(400, json.encodeToString(ErrorResponse("Missing item id")))
                } else {
                    runBlocking { itemRepository.delete(id) }
                    exchange.sendJson(204, "")
                }
            }
            else -> exchange.sendJson(405, json.encodeToString(ErrorResponse("Method not allowed")))
        }
    }

    server.createContext("/api/tasks") { exchange ->
        when (exchange.requestMethod) {
            "GET" -> {
                val tasks = store.state.value.items.filterIsInstance<Task>()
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
                    val id = itemRepository.nextId("task")
                    val task = Task(
                        id = id,
                        workspaceId = req.workspaceId,
                        title = req.title.trim(),
                        note = req.note.trim(),
                        status = Status.Active,
                        priority = Priority.DEFAULT,
                    )
                    itemRepository.upsert(task)
                    task
                }
                exchange.sendJson(201, json.encodeToString(created))
            }
            else -> exchange.sendJson(405, json.encodeToString(ErrorResponse("Method not allowed")))
        }
    }

    server.createContext("/api/blocks") { exchange ->
        if (exchange.requestMethod != "GET") {
            exchange.sendJson(405, json.encodeToString(ErrorResponse("Method not allowed")))
            return@createContext
        }
        exchange.sendJson(200, json.encodeToString(store.state.value.blocks))
    }

    server.createContext("/api/tags") { exchange ->
        if (exchange.requestMethod != "GET") {
            exchange.sendJson(405, json.encodeToString(ErrorResponse("Method not allowed")))
            return@createContext
        }
        exchange.sendJson(200, json.encodeToString(store.state.value.tags))
    }

    server.createContext("/api/presets") { exchange ->
        if (exchange.requestMethod != "GET") {
            exchange.sendJson(405, json.encodeToString(ErrorResponse("Method not allowed")))
            return@createContext
        }
        exchange.sendJson(200, json.encodeToString(store.state.value.presets))
    }

    server.executor = null
    return server
}

fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8080
    val server = createDiemServer(port = port)
    println("Diem server listening on http://127.0.0.1:${server.address.port}")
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
