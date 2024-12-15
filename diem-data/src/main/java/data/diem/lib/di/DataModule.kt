/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package data.diem.lib.di

import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.plan.PlanRepository
import core.diem.lib.entities.tag.Tag
import core.diem.lib.entities.tag.TagRepository
import core.diem.lib.entities.tag.ext.asTag
import core.diem.lib.entities.tag.ext.categoryOf
import data.diem.lib.plan.PlanRepository_RealmImpl
import data.diem.lib.plan.RealmPlan
import data.diem.lib.tag.RealmTag
import data.diem.lib.tag.TagRepository_RealmImpl
import data.diem.lib.tag.copyAsNewRealmTag
import io.realm.kotlin.Realm
import io.realm.kotlin.RealmConfiguration
import org.koin.core.qualifier.named
import org.koin.core.scope.Scope
import org.koin.dsl.module

private const val DATA_MODULE_NAME = "diem-data-module"
fun dataModule() = module {
    named(DATA_MODULE_NAME)

    single<RealmConfiguration>(createdAtStart = true) {
        RealmConfiguration
            .Builder(setOf(RealmPlan::class, RealmTag::class))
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
                listOf(
                    "personal",
                    "work",
                    "leisure",
                    "health",
                ).forEach {
                    copyAsNewRealmTag(Tag.categoryOf(it.trim()))
                }
//                (1..30)
//                    .map {
//                        NewPlan.task("Task $it") {
//                            note(
//                                """Lorem ipsum dolor sit amet, consectetur adipiscing elit, sed do eiusmod tempor incididunt ut labore et dolore magna aliqua.
//                                |Diam ut venenatis tellus in metus vulputate eu scelerisque. Iaculis at erat pellentesque adipiscing commodo elit at.
//                                |Mauris in aliquam sem fringilla ut morbi tincidunt augue interdum. Venenatis cras sed felis eget velit aliquet sagittis id.
//                                |Ornare lectus sit amet est placerat in egestas erat. Sagittis nisl rhoncus mattis rhoncus urna neque.
//                                |Integer eget aliquet nibh praesent tristique. Ut lectus arcu bibendum at. Sed pulvinar proin gravida hendrerit.""".trimMargin()
//                            )
//                        }
//                    }
//                    .forEach {
//                        copyAsNewRealmPlan(it)
//                    }
            }
            .deleteRealmIfMigrationNeeded()
            .build()
    }

    single<Realm>(createdAtStart = true) {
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