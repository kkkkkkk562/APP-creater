package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class FileLanguage {
    KOTLIN,
    JAVA,
    XML,
    GRADLE,
    CPP,
    RUST,
    GLSL,
    JSON,
    TOML,
    MARKDOWN,
    PROPERTIES,
    IMAGE,
    PLAIN
}

@Entity(tableName = "project_files")
data class ProjectFile(
    @PrimaryKey
    val path: String, // e.g. "app/src/main/java/com/example/MainActivity.kt"
    val name: String,
    val content: String,
    val isFolder: Boolean = false,
    val module: String = "app",
    val isBinary: Boolean = false,
    val isDirty: Boolean = false,
    val lastModified: Long = System.currentTimeMillis()
) {
    val extension: String
        get() = name.substringAfterLast('.', "")

    val isImageFile: Boolean
        get() = extension.lowercase() in listOf("png", "jpg", "jpeg", "webp", "gif", "bmp")

    val isNonImageBinary: Boolean
        get() = isBinary && !isImageFile

    val nameWithoutExtension: String
        get() = name.substringBeforeLast('.')

    val language: FileLanguage
        get() = when (extension.lowercase()) {
            "kt", "kts" -> if (name.contains("gradle")) FileLanguage.GRADLE else FileLanguage.KOTLIN
            "java" -> FileLanguage.JAVA
            "xml" -> FileLanguage.XML
            "gradle" -> FileLanguage.GRADLE
            "cpp", "c", "cc", "cxx", "hpp", "h" -> FileLanguage.CPP
            "rs" -> FileLanguage.RUST
            "glsl", "vert", "frag" -> FileLanguage.GLSL
            "json" -> FileLanguage.JSON
            "toml" -> FileLanguage.TOML
            "md" -> FileLanguage.MARKDOWN
            "properties" -> FileLanguage.PROPERTIES
            "png", "jpg", "jpeg", "webp", "gif", "bmp" -> FileLanguage.IMAGE
            else -> FileLanguage.PLAIN
        }
}
