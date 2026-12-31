package com.lieumanh.fintracking.domain.model

enum class CategorySetup { EMPTY, SUGGESTED, EXISTING }

fun List<Category>.activeCategories(): List<Category> {
    val archivedIds = filter { it.isArchived }.mapTo(HashSet<String>()) { it.id }
    return filter { !it.isArchived && (it.parentId == null || it.parentId !in archivedIds) }
}

fun List<Category>.inCategoryHierarchyOrder(): List<Category> {
    val children = filter { it.parentId != null }.groupBy { it.parentId }
    val roots = filter { it.parentId == null }
    val rootIds = roots.mapTo(HashSet<String>()) { it.id }
    return roots.flatMap { listOf(it) + children[it.id].orEmpty() } +
        filter { it.parentId != null && it.parentId !in rootIds }
}
