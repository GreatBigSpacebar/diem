package data.diem.lib

import core.diem.lib.model.Attachment
import core.diem.lib.model.AttachmentSource
import core.diem.lib.model.CustomFieldDefinition
import core.diem.lib.model.Dependency
import core.diem.lib.model.FieldType
import core.diem.lib.model.FieldValue
import core.diem.lib.model.FileSaveResult
import core.diem.lib.model.FileStore
import core.diem.lib.model.MAX_ATTACHMENT_BYTES
import core.diem.lib.model.OccurrenceState
import core.diem.lib.model.RecurrenceException
import core.diem.lib.model.SchedulerPreset
import core.diem.lib.model.SnoozeRecord
import core.diem.lib.model.Task
import core.diem.lib.model.Workspace
import core.diem.lib.model.contentHashHex
import data.diem.lib.repository.AttachmentRepositoryImpl
import data.diem.lib.repository.CustomFieldRepositoryImpl
import data.diem.lib.repository.ItemRepositoryImpl
import data.diem.lib.repository.PresetRepositoryImpl
import data.diem.lib.repository.RecurrenceRepositoryImpl
import data.diem.lib.repository.SettingsRepositoryImpl
import data.diem.lib.repository.WorkspaceRepositoryImpl
import data.diem.lib.storage.DiemKeyValueStore
import data.diem.lib.storage.DiemStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

private class FakeKvStore : DiemKeyValueStore {
    private val map = mutableMapOf<String, String>()
    override fun readTable(table: String): String? = map[table]
    override fun writeTable(table: String, content: String) {
        map[table] = content
    }
    override fun backupCorruptTable(table: String, rawContent: String) {
        map["$table.corrupt"] = rawContent
    }
}

private class FakeFileStore : FileStore {
    val files = mutableMapOf<String, ByteArray>()
    val deletedHashes = mutableListOf<String>()

    override suspend fun save(bytes: ByteArray, mime: String): FileSaveResult {
        if (bytes.size.toLong() > MAX_ATTACHMENT_BYTES) {
            return FileSaveResult.TooLarge(bytes.size.toLong())
        }
        val hash = contentHashHex(bytes)
        files[hash] = bytes
        return FileSaveResult.Saved(hash, bytes.size.toLong())
    }

    override suspend fun readBytes(hash: String): ByteArray? = files[hash]
    override suspend fun exists(hash: String): Boolean = hash in files
    override suspend fun delete(hash: String) {
        files.remove(hash)
        deletedHashes += hash
    }

    override suspend fun openExternally(hash: String, name: String, mime: String): Result<Unit> =
        Result.success(Unit)
}

class RepositoryInvariantsTest {

    private val now = Instant.parse("2026-12-28T09:00:00Z")

    @Test
    fun attachmentRefCountingAndFilesFieldCleanup() = runTest {
        val store = DiemStore(FakeKvStore())
        val fileStore = FakeFileStore()
        val items = ItemRepositoryImpl(store, fileStore)
        val atts = AttachmentRepositoryImpl(store, fileStore)

        val saved = fileStore.save("shared-bytes".encodeToByteArray(), "text/plain") as FileSaveResult.Saved
        items.upsert(
            Task(
                id = "t1",
                workspaceId = "ws_personal",
                title = "Task 1",
                fields = mapOf("f_invoice" to FieldValue.Files(listOf("a1", "a_keep"))),
            ),
        )
        items.upsert(Task(id = "t2", workspaceId = "ws_personal", title = "Task 2"))

        atts.add(Attachment("a1", "t1", "f_invoice", "inv.txt", AttachmentSource.StoredFile(saved.hash, "text/plain", saved.size), now))
        atts.add(Attachment("a2", "t2", null, "copy.txt", AttachmentSource.StoredFile(saved.hash, "text/plain", saved.size), now))

        // Delete first attachment -> file must remain because a2 still references it, and t1 field loses a1
        atts.delete("a1")
        assertTrue(fileStore.exists(saved.hash))
        val t1After = store.state.value.items.first { it.id == "t1" }
        assertEquals(FieldValue.Files(listOf("a_keep")), t1After.fields["f_invoice"])

        // Delete second attachment -> file is now orphaned and deleted
        atts.delete("a2")
        assertFalse(fileStore.exists(saved.hash))
        assertEquals(listOf(saved.hash), fileStore.deletedHashes)
    }

    @Test
    fun workspaceDeleteCascadesCleanupAndOrphanFileCollection() = runTest {
        val store = DiemStore(FakeKvStore())
        val fileStore = FakeFileStore()
        val wsRepo = WorkspaceRepositoryImpl(store, fileStore)
        val items = ItemRepositoryImpl(store, fileStore)
        val atts = AttachmentRepositoryImpl(store, fileStore)
        val presets = PresetRepositoryImpl(store)
        val rec = RecurrenceRepositoryImpl(store)
        val settings = SettingsRepositoryImpl(store)

        wsRepo.upsert(Workspace("ws_temp", "Temp"))
        val saved = fileStore.save("ws-only-file".encodeToByteArray(), "text/plain") as FileSaveResult.Saved
        items.upsert(Task(id = "t_ws", workspaceId = "ws_temp", title = "Temp task"))
        items.upsert(
            Task(
                id = "t_other",
                workspaceId = "ws_personal",
                title = "Cross task",
                parentId = "t_ws",
                dependsOn = listOf(Dependency("t_ws")),
            ),
        )
        atts.add(Attachment("att_ws", "t_ws", null, "temp.txt", AttachmentSource.StoredFile(saved.hash, "text/plain", saved.size), now))
        presets.upsert(SchedulerPreset("p_1", "Default", windowIds = setOf("t_ws")))
        rec.upsertException(RecurrenceException("t_ws", LocalDate(2026, Month.JANUARY, 4), cancelled = true))
        rec.upsertOccurrenceState(OccurrenceState("t_ws", LocalDate(2026, Month.JANUARY, 4), skipped = true))
        settings.snooze(SnoozeRecord("t_ws", null, now))

        wsRepo.delete("ws_temp")

        assertFalse(fileStore.exists(saved.hash))
        val cross = store.state.value.items.first { it.id == "t_other" } as Task
        assertEquals(null, cross.parentId)
        assertTrue(cross.dependsOn.isEmpty())
        assertTrue(store.state.value.recurrenceExceptions.isEmpty())
        assertTrue(store.state.value.occurrenceStates.isEmpty())
        assertTrue(store.state.value.snoozes.isEmpty())
        assertTrue(presets.observePresets().first().first { it.id == "p_1" }.windowIds.isEmpty())
    }

    @Test
    fun customFieldTypeCannotBeChangedAfterCreation() = runTest {
        val store = DiemStore(FakeKvStore())
        val fields = CustomFieldRepositoryImpl(store)

        val def = CustomFieldDefinition("f1", "ws_personal", "Estimate note", FieldType.TEXT)
        fields.upsert(def)
        // Renaming is allowed
        fields.upsert(def.copy(name = "Notes"))
        assertEquals("Notes", fields.observeFields().first().first { it.id == "f1" }.name)

        // Changing type must be rejected
        assertFailsWith<IllegalArgumentException> {
            fields.upsert(def.copy(type = FieldType.NUMBER))
        }
    }
}
