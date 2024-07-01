package data.diem.lib.di

import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.PlanRepository
import core.diem.lib.entities.tag.ext.asTag
import core.diem.lib.entities.tag.ext.categoryOf
import core.diem.lib.tag.Tag
import core.diem.lib.tag.TagRepository
import data.diem.lib.plan.PlanRepository_RealmImpl
import data.diem.lib.tag.RealmTag
import data.diem.lib.tag.TagRepository_RealmImpl
import data.diem.lib.tag.copyAsNewRealmTag
import io.realm.kotlin.Realm
import io.realm.kotlin.RealmConfiguration
import org.koin.core.qualifier.named
import org.koin.core.scope.Scope
import org.koin.dsl.module

const val DATA_MODULE_NAME = "diem-data-module"
fun dataModule() = module {
    named(DATA_MODULE_NAME)

    single<RealmConfiguration> {
        RealmConfiguration
            .Builder(setOf(RealmTag::class))
            .name("diemrealmdb.realm")
            .schemaVersion(1)
            .compactOnLaunch()
            .initialData {
                //  create initial tags
                Priority.entries.forEach {
                    copyAsNewRealmTag(it.asTag())
                }
                Status.entries.forEach {
                    copyAsNewRealmTag(it.asTag())
                }
                copyAsNewRealmTag(Tag.HighlightTag)
                copyAsNewRealmTag(Tag.categoryOf("personal"))
            }
            .deleteRealmIfMigrationNeeded()
            .build()
    }

    single<Realm> {
        Realm.open(RealmConfigDependency)
    }

    single<TagRepository> {
        TagRepository_RealmImpl(RealmDependency)
    }

    single<PlanRepository> {
        PlanRepository_RealmImpl(RealmDependency)
    }
}

val Scope.RealmConfigDependency: RealmConfiguration
    get() = get<RealmConfiguration>()
val Scope.RealmDependency: Realm
    get() = get<Realm>()
val Scope.TagRepoDependency: TagRepository
    get() = get<TagRepository>()
val Scope.PlanRepoDependency: PlanRepository
    get() = get<PlanRepository>()