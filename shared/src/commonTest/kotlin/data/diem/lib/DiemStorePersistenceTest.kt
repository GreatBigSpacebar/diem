package data.diem.lib

import core.diem.lib.entities.Status
import core.diem.lib.model.Task
import data.diem.lib.storage.DiemKeyValueStore
import data.diem.lib.storage.DiemStore
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private class InMemoryTestStore : DiemKeyValueStore {
    val tables = mutableMapOf<String, String>()
    val backups = mutableMapOf<String, String>()
    override fun readTable(table: String): String? = tables[table]
    override fun writeTable(table: String, content: String) {
        tables[table] = content
    }
    override fun backupCorruptTable(table: String, rawContent: String) {
        backups[table] = rawContent
    }
}

class DiemStorePersistenceTest {

    @Test
    fun corruptTableIsBackedUpAndSurfacedAsErrorWithoutOverwriting() {
        val backing = InMemoryTestStore()
        backing.tables["items"] = "{not valid json"

        val store = DiemStore(backing)
        assertEquals("{not valid json", backing.backups["items"])
        assertEquals("{not valid json", backing.tables["items"])
        assertNotNull(store.loadError.value)
        assertTrue(store.loadError.value!!.contains("items"))
    }

    @Test
    fun savedTaskPersistsAcrossRestartWithEnumNames() = runTest {
        val backing = InMemoryTestStore()
        val store1 = DiemStore(backing)
        val id = store1.nextId("task")
        store1.update { s ->
            s.copy(
                items = s.items + Task(
                    id = id,
                    workspaceId = "ws_personal",
                    title = "Persist me",
                    status = Status.Active,
                ),
            )
        }
        val rawItems = backing.tables["items"].orEmpty()
        assertTrue(rawItems.contains("\"Active\""))

        val store2 = DiemStore(backing)
        val loaded = store2.state.value.items.filterIsInstance<Task>()
        assertEquals(1, loaded.size)
        assertEquals("Persist me", loaded.first().title)
    }
}
