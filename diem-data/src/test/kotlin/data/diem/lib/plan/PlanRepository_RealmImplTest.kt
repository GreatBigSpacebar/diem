/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package data.diem.lib.plan

import com.google.common.truth.Truth.assertThat
import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.Plan
import core.diem.lib.entities.plan.Plan.Companion.simpleTitle
import core.diem.lib.entities.plan.PlanRepository
import core.diem.lib.entities.plan.dsl.NewPlan
import core.diem.lib.entities.plan.dsl.PlanBuilder.group
import core.diem.lib.entities.plan.ext.resolveKind
import core.diem.lib.entities.tag.Tag
import core.diem.lib.entities.tag.TagRepository
import core.diem.lib.entities.tag.dsl.NewTag
import core.diem.lib.entities.tag.dsl.tag
import core.diem.lib.entities.tag.dsl.with
import core.diem.lib.entities.tag.ext.asTag
import core.diem.lib.entities.tag.ext.categoryOf
import data.diem.lib.SetupTeardownWatcher
import data.diem.lib.TestAnnouncer
import data.diem.lib.logColor
import data.diem.lib.logT
import data.diem.lib.querydsl.peek
import data.diem.lib.tag.RealmTag
import data.diem.lib.tag.TagRepository_RealmImpl
import data.diem.lib.tag.copyAsNewRealmTag
import io.realm.kotlin.Realm
import io.realm.kotlin.RealmConfiguration
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mongodb.kbson.ObjectId


@Suppress("ClassName", "LocalVariableName")
class PlanRepository_RealmImplTest {

    @JvmField
    @Rule
    val testAnnouncer = TestAnnouncer()

    @JvmField
    @Rule
    val setupTeardownWatcher = SetupTeardownWatcher(testAnnouncer)
    private lateinit var existing_plans: List<Plan>
    private lateinit var found_plans: List<Plan>
    private lateinit var found_plan: Plan
    private lateinit var existing_tags: List<Tag>
    private lateinit var found_tags: List<Tag>
    private lateinit var found_tag: Tag

    private lateinit var config: RealmConfiguration
    private lateinit var realm: Realm
    private lateinit var plan_repo: PlanRepository
    private lateinit var tag_repo: TagRepository

    private fun printFoundPlans() {
        found_plans.forEach {
            printPlan(it.resolveKind())
        }
    }

    private fun printFoundPlan() {
        printPlan(found_plan.resolveKind())
    }

    private fun printPlan(plan: Plan) {
        fun StringBuilder.space() = append(" ")
        fun StringBuilder.dash() = append("-")
        fun StringBuilder.newLine() = append("\n")
        fun StringBuilder.tab() = append("\t")

        logT(
            buildString {
                append(plan.title)
                space()
                dash()
                space()
                append(plan.kind())
                newLine()
                append(logColor)
                tab()
                append(plan.simpleTitle)
                space()
                dash()
                space()
                append(plan.tags.joinToString(",", "{", "}") { it.tag })
            }
        )
    }

    @Before
    fun setUp() {

        existing_tags = (1..20).map { tagNum ->
            NewTag("$tagNum")
                .with {
                    tag("${(120 - tagNum)}")
                    tag("${(60 - tagNum)}")
                    Priority.entries
                        .filter { pri ->
                            try {
                                tagNum % pri.ordinal == 0
                            } catch (e: Exception) {
                                false
                            }
                        }
                        .maxByOrNull {
                            it.ordinal
                        }
                        ?.let {
                            tag(it.asTag())
                        }
                    Status.entries
                        .filter { sta ->
                            try {
                                tagNum % sta.ordinal == 0
                            } catch (e: Exception) {
                                false
                            }
                        }
                        .maxByOrNull {
                            it.ordinal
                        }
                        ?.let {
                            tag(it.asTag())
                        }
                    if (tagNum % 7 == 0) tag(Tag.HighlightTag)
                }
                .build()
        }
        val first = (1..14).map { planNum ->
            NewPlan.project {
                name("Plan $planNum")
                tags(
                    existing_tags.random(),
                    existing_tags.random(),
                    Tag.categoryOf("Category ${(planNum % 3) + 1}")
                )
                repeat(3) {
                    group {
                        name("Group $it-$it")
                        tags(Tag.categoryOf("Category ${(planNum % 3 + 1)}"))
                        repeat(7) { repetition ->
                            task {
                                name("task $repetition")
                                tags(
                                    existing_tags.random(),
                                    existing_tags.random(),
                                    existing_tags.random(),
                                    existing_tags.random(),
                                    existing_tags.random(),
                                    existing_tags.random(),
                                    existing_tags.random(),
                                    existing_tags.random(),
                                )
                            }
                        }
                    }
                }
            }
        }
        val second = (1..3).map { planNum ->
            NewPlan.group {
                name("Group $planNum")
                tags(Tag.categoryOf("Category ${(planNum % 3 + 1)}"))
                repeat(7) { repetition ->
                    task {
                        name("task $repetition")
                        tags(
                            existing_tags.random(),
                            existing_tags.random(),
                            existing_tags.random(),
                            existing_tags.random(),
                            existing_tags.random(),
                            existing_tags.random(),
                            existing_tags.random(),
                            existing_tags.random(),
                        )
                    }
                }
            }
        }
        existing_plans = listOf(first, second).flatten()
        config = RealmConfiguration
            .Builder(
                schema = setOf(RealmPlan::class, RealmTag::class)
            )
            .name("diem")
            .initialData {
                existing_plans.forEach { copyAsNewRealmPlan(it) }
                existing_tags.forEach { copyAsNewRealmTag(it) }
            }
            .deleteRealmIfMigrationNeeded()
            .build()
        realm = Realm.open(config)
        plan_repo = PlanRepository_RealmImpl(realm)
        tag_repo = TagRepository_RealmImpl(realm)
    }

    @Test
    fun `can get primary key of plan`() {
        val target = plan_repo
            .getAllPlans()
            .peek()
            .random()

        require(target.plan is RealmPlan)
        printPlan(target.plan as RealmPlan)
        val abstractKey = (target.plan as RealmPlan)._id.toHexString()
        logT("targetAbsKey: $abstractKey")
        val pKey = runBlocking {
            plan_repo.getPrimaryKeyOfPlan(abstractKey)
        }
        require(pKey is ObjectId)
        logT("foundAbsKey: ${pKey.toHexString()}")

        val `found primary key matches known primaryAbsKey` = abstractKey == pKey.toHexString()

        assertThat(`found primary key matches known primaryAbsKey`).isTrue()
    }

    @Test
    fun `can get plan by primary key`() {

        val result = plan_repo
            .getAllPlans()
            .peek()
            .random()
        val target = result.plan
        require(target is RealmPlan)
        printPlan(target)
        val key = result.key
        require(key is ObjectId)
        logT("targetAbsKey: ${key.toHexString()}")
        val resultPlan = runBlocking {
            plan_repo.getPlanByPrimaryKey(key)
        }
        resultPlan?.plan?.let {
            found_plan = it
            printFoundPlan()
        }
        require(found_plan is RealmPlan)
        logT("foundAbsKey: ${(found_plan as RealmPlan)._id.toHexString()}")

        val `found plan matches known primaryAbsKey` =
            key.toHexString() == (found_plan as RealmPlan)._id.toHexString()

        assertThat(`found plan matches known primaryAbsKey`).isTrue()
    }

    @Test
    fun `can get all plans`() {
        found_plans = plan_repo
            .getAllPlans()
            .peek().map { it.plan }
        printFoundPlans()
    }

    @Test
    fun `can get all head plans`() {
        found_plans = plan_repo
            .getAllHeadPlans()
            .peek().map { it.plan }
        printFoundPlans()
    }

    @Test
    fun `can get parent plan`() {
        val target_parent = (plan_repo
            .getAllPlans()
            .peek().map { it.plan }
            .filter { plan ->
                require(plan is RealmPlan)
                plan.subPlans.size > 0
            }
            .random() as RealmPlan)
        printPlan(target_parent)

        val target_child = target_parent.subPlans.first()
        printPlan(target_child)

        found_plan = runBlocking {
            plan_repo.getParentOfPlan(target_child._id.toHexString())?.plan!!
        }
        printFoundPlan()

        val `parent and found plan match ids` =
            (found_plan as RealmPlan)._id.toHexString() == target_parent._id.toHexString()

        assertThat(`parent and found plan match ids`).isTrue()
    }

    @Test
    fun `can get all projects`() {
        found_plans = plan_repo
            .getAllProjects()
            .peek().map { it.plan }
        printFoundPlans()
        assertThat(found_plans.all { it.kind() == Plan.Kind.Project }).isTrue()
    }


    @Test
    fun `can get all groups`() {
        found_plans = plan_repo
            .getAllGroups()
            .peek().map { it.plan }
        printFoundPlans()
        assertThat(found_plans.all { it.kind() == Plan.Kind.Group }).isTrue()
    }

    @Test
    fun `can get all tasks`() {
        found_plans = plan_repo
            .getAllTasks()
            .peek().map { it.plan }
        printFoundPlans()
        assertThat(found_plans.all { it.kind() == Plan.Kind.Task }).isTrue()
    }

    @After
    fun tearDown() {
        realm.close()
        Realm.deleteRealm(config)
    }

    @Test
    fun `can get breadcrumb trail`() {
        TODO("Not yet implemented")
    }

    @Test
    fun `deletePlan - recursive deletes all descendants`() {
        found_plan = plan_repo
            .getAllPlans()
            .peek()
            .first().plan
        printFoundPlan()

        runBlocking {
            plan_repo.deletePlan((found_plan as RealmPlan)._id, true)
        }
        val `plan no longer exists in realm` = runBlocking {
            plan_repo.getPlanByPrimaryKey((found_plan as RealmPlan)._id) == null
        }

        assertThat(`plan no longer exists in realm`).isTrue()
    }


}

