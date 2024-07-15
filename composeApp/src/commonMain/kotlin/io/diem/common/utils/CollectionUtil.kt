package io.diem.common.utils

fun <T, K> uniqueListOf(vararg args: T, uniqueSelector: T.() -> K) =
    listOf(*args).distinctBy { (it.uniqueSelector()) }