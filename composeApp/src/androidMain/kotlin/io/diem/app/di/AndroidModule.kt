package io.diem.app.di

import io.diem.app.presentation.locations.planviewer.PlanViewerViewModel
import io.diem.app.presentation.locations.taskpool.TaskPoolViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module


fun androidModule() = module {
    viewModel<TaskPoolViewModel> {
        TaskPoolViewModel(get())
    }

    viewModel<PlanViewerViewModel> {
        PlanViewerViewModel(
            savedStateHandle = get(),
            useCases = get()
        )
    }
}