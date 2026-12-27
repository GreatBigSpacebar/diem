package data.diem.lib.plan

import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.Breadcrumb
import core.diem.lib.entities.plan.BreadcrumbTrail
import core.diem.lib.entities.plan.GROUP_BASE_NAME
import core.diem.lib.entities.plan.PHASE_BASE_NAME
import core.diem.lib.entities.plan.PROJECT_BASE_NAME
import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.PlanRepository
import core.diem.lib.entities.plan.TASK_BASE_NAME
import core.diem.lib.entities.plan.request.PlanRequest
import core.diem.lib.entities.plan.request.PlanResultEntry
import core.diem.lib.entities.plan.trailOf
import core.diem.lib.entities.tag.CATEGORY_TAG_BASE_NAME
import core.diem.lib.entities.tag.HIGHLIGHT_TAG_BASE_NAME
import core.diem.lib.entities.tag.PRIORITY_TAG_BASE_NAME
import core.diem.lib.entities.tag.STATUS_TAG_BASE_NAME
import core.diem.lib.entities.tag.Tag
import core.diem.lib.entities.tag.ext.asTag
import core.diem.lib.entities.tag.ext.categoryOf
import core.diem.lib.entities.tag.ext.formalTag
import data.diem.lib.storage.DiemDatabase
import data.diem.lib.storage.DiemSnapshot
import data.diem.lib.storage.PlanRecord
import data.diem.lib.storage.TagRecord
import data.diem.lib.storage.resolvePlan
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class PlanRepositoryImpl(
    private val database: DiemDatabase,
) : PlanRepository {

    override fun generateKey(): Any = database.generateId()

    override fun restoreKey(abstractKey: String): Any = abstractKey

    override fun abstractKey(key: Any): String = key.toString()

    override suspend fun createNewPlan(kind: Plan.Kind, title: String): PlanResultEntry<Plan> {
        val cleanTitle = formatTitleForKind(kind, title.ifBlank { defaultTitleForKind(kind) })
        val defaultTags = buildList {
            if (kind == Plan.Kind.Task || kind == Plan.Kind.Group || kind == Plan.Kind.Project) {
                add(Priority.DEFAULT.asTag().tag)
                add(Status.DEFAULT.asTag().tag)
            }
        }

        return database.transaction { snapshot ->
            val id = "plan_${snapshot.nextId}"
            val record = PlanRecord(
                id = id,
                kind = kind.ordinal,
                title = cleanTitle,
                note = "",
                tags = defaultTags,
            )
            val next = snapshot.copy(
                nextId = snapshot.nextId + 1L,
                plans = snapshot.plans + record,
            )
            val plansById = next.plans.associateBy { it.id }
            val tagsByName = next.tags.associateBy { it.tag }
            next to PlanResultEntry(id, resolvePlan(record, plansById, tagsByName))
        }
    }

    override suspend fun getPrimaryKeyOfPlan(abstractKey: String): Any? {
        return database.snapshot.value.plans.firstOrNull { it.id == abstractKey }?.id
    }

    override suspend fun getPlanByPrimaryKey(key: Any): PlanResultEntry<Plan>? {
        val id = key.toString()
        val snapshot = database.snapshot.value
        val record = snapshot.plans.firstOrNull { it.id == id } ?: return null
        val plansById = snapshot.plans.associateBy { it.id }
        val tagsByName = snapshot.tags.associateBy { it.tag }
        return PlanResultEntry(id, resolvePlan(record, plansById, tagsByName))
    }

    override fun watchPlanByPrimaryKey(key: Any): Flow<PlanResultEntry<Plan>?> {
        val id = key.toString()
        return database.snapshot
            .map { snapshot ->
                val record = snapshot.plans.firstOrNull { it.id == id } ?: return@map null
                val plansById = snapshot.plans.associateBy { it.id }
                val tagsByName = snapshot.tags.associateBy { it.tag }
                PlanResultEntry(id, resolvePlan(record, plansById, tagsByName))
            }
            .distinctUntilChanged()
    }

    override suspend fun getPlansByPrimaryKey(vararg keys: Any): Flow<List<PlanResultEntry<Plan>>> {
        val keySet = keys.map { it.toString() }.toSet()
        return mapPlans { snapshot -> snapshot.plans.filter { it.id in keySet } }
    }

    override suspend fun getBreadcrumbTrailOf(key: Any): BreadcrumbTrail {
        val targetId = key.toString()
        val snapshot = database.snapshot.value
        val plansById = snapshot.plans.associateBy { it.id }
        val chain = mutableListOf<PlanRecord>()
        var currentId: String? = targetId
        val visited = mutableSetOf<String>()

        while (currentId != null && currentId !in visited) {
            visited += currentId
            val record = plansById[currentId] ?: break
            chain += record
            currentId = snapshot.plans.firstOrNull { currentId in it.subPlanIds }?.id
        }

        return trailOf(*chain.toTypedArray()) { item ->
            val rec = item as PlanRecord
            Breadcrumb(key = rec.id, title = rec.title.substringAfter('_', rec.title))
        }
    }

    override fun getAllPlans(): Flow<List<PlanResultEntry<Plan>>> =
        mapPlans { it.plans }

    override fun getAllHeadPlans(): Flow<List<PlanResultEntry<Plan>>> =
        mapPlans { snapshot ->
            val allChildIds = snapshot.plans.flatMap { it.subPlanIds }.toSet()
            snapshot.plans.filter { it.id !in allChildIds }
        }

    override suspend fun getParentOfPlan(abstractKey: String): PlanResultEntry<Plan>? {
        val snapshot = database.snapshot.value
        val parent = snapshot.plans.firstOrNull { abstractKey in it.subPlanIds } ?: return null
        val plansById = snapshot.plans.associateBy { it.id }
        val tagsByName = snapshot.tags.associateBy { it.tag }
        return PlanResultEntry(parent.id, resolvePlan(parent, plansById, tagsByName))
    }

    override suspend fun getChildrenOfPlan(abstractKey: String): PlanResultEntry<Plan>? {
        return getPlanByPrimaryKey(abstractKey)
    }

    override fun getAllProjects(): Flow<List<PlanResultEntry<Plan>>> =
        mapPlans { snapshot -> snapshot.plans.filter { it.kind == Plan.Kind.Project.ordinal } }

    override fun getAllGroups(): Flow<List<PlanResultEntry<Plan>>> =
        mapPlans { snapshot -> snapshot.plans.filter { it.kind == Plan.Kind.Group.ordinal } }

    override fun getAllTasks(): Flow<List<PlanResultEntry<Plan>>> =
        mapPlans { snapshot -> snapshot.plans.filter { it.kind == Plan.Kind.Task.ordinal } }

    override fun searchTasks(search: String): Flow<List<PlanResultEntry<Plan>>> {
        val needle = search.trim()
        return mapPlans { snapshot ->
            val tasks = snapshot.plans.filter { it.kind == Plan.Kind.Task.ordinal }
            if (needle.isEmpty()) tasks
            else {
                val lower = needle.lowercase()
                tasks.filter { rec ->
                    val simpleTitle = rec.title.substringAfter('_', rec.title).lowercase()
                    simpleTitle.contains(lower) ||
                        rec.note.lowercase().contains(lower) ||
                        rec.tags.any { it.lowercase().contains(lower) }
                }
            }
        }
    }

    override fun searchPlans(search: String): Flow<List<PlanResultEntry<Plan>>> {
        val needle = search.trim()
        return mapPlans { snapshot ->
            if (needle.isEmpty()) snapshot.plans
            else {
                val lower = needle.lowercase()
                snapshot.plans.filter { rec ->
                    val simpleTitle = rec.title.substringAfter('_', rec.title).lowercase()
                    simpleTitle.contains(lower) ||
                        rec.note.lowercase().contains(lower) ||
                        rec.tags.any { it.lowercase().contains(lower) }
                }
            }
        }
    }

    override suspend fun filterPlans(request: PlanRequest): Flow<List<PlanResultEntry<Plan>>> {
        return mapPlans { snapshot ->
            snapshot.plans.filter { rec -> matchesRequest(rec, request) }
        }
    }

    override suspend fun convertPlan(key: Any, kind: Plan.Kind, dumpChildren: Boolean): Any? {
        val id = key.toString()
        var converted = false
        database.update { snapshot ->
            val target = snapshot.plans.firstOrNull { it.id == id } ?: return@update snapshot
            val simpleName = target.title.substringAfter('_', target.title)
            val newTitle = formatTitleForKind(kind, simpleName)
            val nextSubPlans = if (dumpChildren || kind == Plan.Kind.Task) emptyList() else target.subPlanIds
            val updatedPlan = target.copy(
                kind = kind.ordinal,
                title = newTitle,
                subPlanIds = nextSubPlans,
            )
            converted = true
            snapshot.copy(plans = snapshot.plans.map { if (it.id == id) updatedPlan else it })
        }
        return if (converted) id else null
    }

    override suspend fun deletePlan(key: Any, recursive: Boolean) {
        val rootId = key.toString()
        database.update { snapshot ->
            val toDelete = mutableSetOf(rootId)
            if (recursive) {
                val plansById = snapshot.plans.associateBy { it.id }
                val queue = ArrayDeque<String>()
                queue.add(rootId)
                while (queue.isNotEmpty()) {
                    val current = queue.removeFirst()
                    val children = plansById[current]?.subPlanIds.orEmpty()
                    for (child in children) {
                        if (toDelete.add(child)) queue.add(child)
                    }
                }
            }
            snapshot.copy(
                plans = snapshot.plans
                    .filterNot { it.id in toDelete }
                    .map { rec ->
                        if (rec.subPlanIds.any { it in toDelete }) {
                            rec.copy(subPlanIds = rec.subPlanIds.filterNot { it in toDelete })
                        } else rec
                    },
            )
        }
    }

    override suspend fun highlightPlan(key: Any) = modifyPlan(key) { rec ->
        if (HIGHLIGHT_TAG_BASE_NAME in rec.tags) rec
        else rec.copy(tags = rec.tags + HIGHLIGHT_TAG_BASE_NAME)
    }

    override suspend fun removeHighlight(key: Any) = modifyPlan(key) { rec ->
        rec.copy(tags = rec.tags.filterNot { it == HIGHLIGHT_TAG_BASE_NAME })
    }

    override suspend fun setStatus(key: Any, status: Status) = updatePlanStatus(key, status)

    override suspend fun setPriority(key: Any, priority: Priority) = updatePlanPriority(key, priority)

    override suspend fun updatePlanTitle(key: Any, newTitle: String) = modifyPlan(key) { rec ->
        val kind = Plan.Kind.ofOrdinal(rec.kind)
        val clean = newTitle.trim().ifBlank { defaultTitleForKind(kind) }
        rec.copy(title = formatTitleForKind(kind, clean))
    }

    override suspend fun updatePlanNote(key: Any, newNote: String) = modifyPlan(key) { rec ->
        rec.copy(note = newNote)
    }

    override suspend fun updatePlanPriority(key: Any, priority: Priority) = modifyPlan(key) { rec ->
        val filtered = rec.tags.filterNot { it.startsWith("${PRIORITY_TAG_BASE_NAME}_") }
        rec.copy(tags = filtered + priority.asTag().tag)
    }

    override suspend fun updatePlanStatus(key: Any, status: Status) = modifyPlan(key) { rec ->
        val filtered = rec.tags.filterNot { it.startsWith("${STATUS_TAG_BASE_NAME}_") }
        rec.copy(tags = filtered + status.asTag().tag)
    }

    override suspend fun updatePlanCategory(key: Any, newCategory: String) {
        val id = key.toString()
        val trimmed = newCategory.trim()
        database.update { snapshot ->
            val tags = snapshot.tags.toMutableList()
            val categoryTagName = if (trimmed.isBlank()) {
                null
            } else {
                val formal = trimmed.removePrefix("${CATEGORY_TAG_BASE_NAME}_").formalTag()
                val tagName = Tag.categoryOf(formal).tag
                if (tags.none { it.tag == tagName }) {
                    tags += TagRecord(tag = tagName, kind = Tag.Kind.Category.ordinal)
                }
                tagName
            }
            val plans = snapshot.plans.map { rec ->
                if (rec.id != id) rec
                else {
                    val withoutCat = rec.tags.filterNot { it.startsWith("${CATEGORY_TAG_BASE_NAME}_") }
                    rec.copy(tags = if (categoryTagName != null) withoutCat + categoryTagName else withoutCat)
                }
            }
            snapshot.copy(tags = tags, plans = plans)
        }
    }

    override suspend fun clearPlanTags(key: Any) = modifyPlan(key) { rec ->
        rec.copy(tags = rec.tags.filter { isSpecialTag(it) })
    }

    override suspend fun addTagsToPlan(key: Any, vararg newTags: String) {
        val id = key.toString()
        val normalized = newTags.map { it.trim().formalTag() }.filter { it.isNotBlank() && !isSpecialTag(it) }
        if (normalized.isEmpty()) return

        database.update { snapshot ->
            val tags = snapshot.tags.toMutableList()
            normalized.forEach { tagName ->
                if (tags.none { it.tag == tagName }) {
                    tags += TagRecord(tag = tagName, kind = Tag.Kind.Generic.ordinal)
                }
            }
            val plans = snapshot.plans.map { rec ->
                if (rec.id != id) rec
                else {
                    val merged = (rec.tags + normalized).distinct()
                    rec.copy(tags = merged)
                }
            }
            snapshot.copy(tags = tags, plans = plans)
        }
    }

    override suspend fun removeTagsFromPlan(key: Any, vararg tagsToRemove: String) {
        val removeSet = tagsToRemove.map { it.trim().formalTag() }.toSet()
        modifyPlan(key) { rec ->
            rec.copy(tags = rec.tags.filterNot { it in removeSet || it in tagsToRemove })
        }
    }

    private suspend fun modifyPlan(key: Any, transform: (PlanRecord) -> PlanRecord) {
        val id = key.toString()
        database.update { snapshot ->
            snapshot.copy(
                plans = snapshot.plans.map { rec ->
                    if (rec.id == id) transform(rec) else rec
                },
            )
        }
    }

    private fun mapPlans(
        selector: (DiemSnapshot) -> List<PlanRecord>,
    ): Flow<List<PlanResultEntry<Plan>>> {
        return database.snapshot
            .map { snapshot ->
                val plansById = snapshot.plans.associateBy { it.id }
                val tagsByName = snapshot.tags.associateBy { it.tag }
                selector(snapshot).map { rec ->
                    PlanResultEntry(rec.id, resolvePlan(rec, plansById, tagsByName))
                }
            }
            .distinctUntilChanged()
    }

    private fun matchesRequest(rec: PlanRecord, request: PlanRequest): Boolean {
        val simpleTitle = rec.title.substringAfter('_', rec.title)
        val ignoreCase = !request.caseSensitiveText

        val titleOk = request.title.isEmpty() || if (request.strictMode) {
            request.title.all { simpleTitle.contains(it, ignoreCase) }
        } else {
            request.title.any { simpleTitle.contains(it, ignoreCase) }
        }

        val noteOk = request.note.isEmpty() || if (request.strictMode) {
            request.note.all { rec.note.contains(it, ignoreCase) }
        } else {
            request.note.any { rec.note.contains(it, ignoreCase) }
        }

        val tagSet = rec.tags.toSet()
        val includeOk = request.includedTags.isEmpty() || if (request.strictMode) {
            request.includedTags.all { it in tagSet }
        } else {
            request.includedTags.any { it in tagSet }
        }
        val excludeOk = request.excludedTags.none { it in tagSet }

        return titleOk && noteOk && includeOk && excludeOk
    }

    private fun isSpecialTag(tag: String): Boolean =
        tag == HIGHLIGHT_TAG_BASE_NAME ||
            tag.startsWith("${PRIORITY_TAG_BASE_NAME}_") ||
            tag.startsWith("${STATUS_TAG_BASE_NAME}_") ||
            tag.startsWith("${CATEGORY_TAG_BASE_NAME}_")

    private fun defaultTitleForKind(kind: Plan.Kind): String = when (kind) {
        Plan.Kind.Project -> "Untitled Project"
        Plan.Kind.Phase -> "Untitled Phase"
        Plan.Kind.Group -> "Untitled Group"
        Plan.Kind.Task, Plan.Kind.Generic -> "New Task"
    }

    private fun formatTitleForKind(kind: Plan.Kind, rawTitle: String): String {
        val stripped = rawTitle
            .removePrefix("${PROJECT_BASE_NAME}_")
            .removePrefix("${PHASE_BASE_NAME}_")
            .removePrefix("${GROUP_BASE_NAME}_")
            .removePrefix("${TASK_BASE_NAME}_")
            .trim()
            .ifBlank { defaultTitleForKind(kind) }

        return when (kind) {
            Plan.Kind.Project -> "${PROJECT_BASE_NAME}_$stripped"
            Plan.Kind.Phase -> "${PHASE_BASE_NAME}_$stripped"
            Plan.Kind.Group -> "${GROUP_BASE_NAME}_$stripped"
            Plan.Kind.Task, Plan.Kind.Generic -> "${TASK_BASE_NAME}_$stripped"
        }
    }
}
