package io.diem.server

import data.diem.lib.storage.DiemKeyValueStore
import data.diem.lib.storage.DiemStore
import java.net.HttpURLConnection
import java.net.URI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private class InMemoryServerTableStore : DiemKeyValueStore {
    private val tables = mutableMapOf<String, String>()
    override fun readTable(table: String): String? = tables[table]
    override fun writeTable(table: String, content: String) {
        tables[table] = content
    }
    override fun backupCorruptTable(table: String, rawContent: String) {
        tables["$table.corrupt"] = rawContent
    }
}

class ServerTest {

    @Test
    fun serverBindsStrictlyToLoopbackAndNeverServesAttachments() {
        val backing = InMemoryServerTableStore()
        val server = createDiemServer(port = 0, store = DiemStore(backing))
        server.start()
        try {
            assertTrue(server.address.address.isLoopbackAddress, "Server must bind only to loopback")
            assertEquals("127.0.0.1", server.address.address.hostAddress)
            val base = "http://127.0.0.1:${server.address.port}"

            val health = request("$base/health", "GET")
            assertEquals(200, health.first)
            assertTrue(health.second.contains("\"status\""))

            val attachments = request("$base/api/attachments", "GET")
            assertEquals(404, attachments.first)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun taskCreatedViaApiSurvivesServerRestart() {
        val backing = InMemoryServerTableStore()
        val server1 = createDiemServer(port = 0, store = DiemStore(backing))
        server1.start()
        try {
            val base1 = "http://127.0.0.1:${server1.address.port}"
            val created = request(
                "$base1/api/tasks",
                "POST",
                """{"workspaceId":"ws_personal","title":"Restart task"}""",
            )
            assertEquals(201, created.first)
        } finally {
            server1.stop(0)
        }

        val server2 = createDiemServer(port = 0, store = DiemStore(backing))
        server2.start()
        try {
            val base2 = "http://127.0.0.1:${server2.address.port}"
            val tasks = request("$base2/api/tasks", "GET")
            assertEquals(200, tasks.first)
            assertTrue(tasks.second.contains("Restart task"))
        } finally {
            server2.stop(0)
        }
    }

    private fun request(url: String, method: String, body: String? = null): Pair<Int, String> {
        val conn = URI(url).toURL().openConnection() as HttpURLConnection
        conn.requestMethod = method
        if (body != null) {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.readText().orEmpty()
        return code to text
    }
}
