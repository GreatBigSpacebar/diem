package core.diem.lib.di

import core.diem.lib.entities.plan.PlanRepository
import core.diem.lib.entities.tag.TagRepository
import core.diem.lib.presentation.TagManager
import core.diem.lib.presentation.locus.library.usecases.LibraryUseCases
import core.diem.lib.presentation.locus.planviewer.usecases.PlanViewerUseCases
import core.diem.lib.presentation.locus.taskpool.usecases.TaskPoolUseCases
import core.diem.lib.usecases.plan.AbstractPlanKey
import core.diem.lib.usecases.plan.CreatePlan
import core.diem.lib.usecases.plan.DeletePlan
import core.diem.lib.usecases.plan.GeneratePlanKey
import core.diem.lib.usecases.plan.GetHeadPlans
import core.diem.lib.usecases.plan.GetPlanByKey
import core.diem.lib.usecases.plan.GetProjects
import core.diem.lib.usecases.plan.GetTasks
import core.diem.lib.usecases.plan.HighlightPlan
import core.diem.lib.usecases.plan.RemoveHighlight
import core.diem.lib.usecases.plan.RestorePlanKey
import core.diem.lib.usecases.plan.SearchTasks
import core.diem.lib.usecases.plan.SetPlanPriority
import core.diem.lib.usecases.plan.SetPlanStatus
import core.diem.lib.usecases.plan.UpdatePlanNote
import core.diem.lib.usecases.plan.UpdatePlanTitle
import core.diem.lib.usecases.plan.WatchPlanByKey
import org.koin.core.qualifier.named
import org.koin.core.scope.Scope
import org.koin.dsl.module

private const val CORE_MODULE_NAME = "diem-core-module"

fun coreModule() = module {

    named(CORE_MODULE_NAME)
    single {
        PlanViewerUseCases(
            createPlan = CreatePlan(repository = PlanRepoDependency),
            getPlanByKey = GetPlanByKey(repository = PlanRepoDependency),
            updatePlanTitle = UpdatePlanTitle(repository = PlanRepoDependency),
            updatePlanNote = UpdatePlanNote(repository = PlanRepoDependency),
            setPlanStatus = SetPlanStatus(repository = PlanRepoDependency),
            setPlanPriority = SetPlanPriority(repository = PlanRepoDependency),
            highlightPlan = HighlightPlan(repository = PlanRepoDependency),
            removeHighlight = RemoveHighlight(repository = PlanRepoDependency),
            deletePlan = DeletePlan(repository = PlanRepoDependency),
            generatePlanKey = GeneratePlanKey(repository = PlanRepoDependency),
            restorePlanKey = RestorePlanKey(repository = PlanRepoDependency),
            abstractPlanKey = AbstractPlanKey(repository = PlanRepoDependency),
            watchPlanByKey = WatchPlanByKey(repository = PlanRepoDependency),
        )
    }

    single<LibraryUseCases> {
        LibraryUseCases(
            getHeadPlans = GetHeadPlans(repository = PlanRepoDependency),
            getProjects = GetProjects(repository = PlanRepoDependency),
            getTasks = GetTasks(repository = PlanRepoDependency),
            deletePlan = DeletePlan(repository = PlanRepoDependency),
            highlightPlan = HighlightPlan(repository = PlanRepoDependency),
            setPlanStatus = SetPlanStatus(repository = PlanRepoDependency),
            setPlanPriority = SetPlanPriority(repository = PlanRepoDependency),
        )
    }

    single<TaskPoolUseCases> {
        TaskPoolUseCases(
            getTasks = GetTasks(repository = PlanRepoDependency),
            searchTasks = SearchTasks(repository = PlanRepoDependency),
            highlightPlan = HighlightPlan(repository = PlanRepoDependency),
            deletePlan = DeletePlan(repository = PlanRepoDependency),
            setPlanStatus = SetPlanStatus(repository = PlanRepoDependency),
            setPlanPriority = SetPlanPriority(repository = PlanRepoDependency),
            abstractPlanKey = AbstractPlanKey(repository = PlanRepoDependency)
        )
    }

    single<TagManager> {
        TagManager(TagRepoDependency)
    }
}

val Scope.TagRepoDependency: TagRepository
    get() = get<TagRepository>()
val Scope.TagManagerDependency: TagManager
    get() = get<TagManager>()
val Scope.PlanRepoDependency: PlanRepository
    get() = get<PlanRepository>()