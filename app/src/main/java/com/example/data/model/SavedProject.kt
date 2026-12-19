package com.example.data.model

data class SavedProject(
    val id: String,
    val name: String,
    val packageName: String,
    val description: String,
    val templateCategory: TemplateCategory,
    val lastModified: Long = System.currentTimeMillis(),
    val fileCount: Int,
    val moduleCount: Int,
    val isSample: Boolean = false,
    val files: List<ProjectFile>,
    val modules: List<ProjectModule>
)
