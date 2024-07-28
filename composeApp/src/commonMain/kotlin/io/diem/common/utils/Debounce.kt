package io.diem.common.utils

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch


fun <T> debounce(
    waitMs: Long = 300L,
    coroutineScope: CoroutineScope,
    destinationFunction: (T) -> Unit
): (T) -> Unit {
    var debouncedJob: Job? = null
    return {
        debouncedJob?.cancel()
        debouncedJob = coroutineScope.launch {
            delay(waitMs)
            destinationFunction(it)
        }
    }
}