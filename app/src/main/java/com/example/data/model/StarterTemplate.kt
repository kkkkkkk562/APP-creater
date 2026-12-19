package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.*

enum class TemplateCategory(val title: String) {
    EMPTY_ACTIVITY("Empty Activity"),
    COMPOSE("Jetpack Compose"),
    JAVA("Java Android"),
    NATIVE_CPP("C++ NDK"),
    RUST("Rust & JNI"),
    GAME_VOXEL("Voxel 3D Engine")
}

data class StarterTemplate(
    val id: String,
    val title: String,
    val category: TemplateCategory,
    val description: String,
    val badge: String,
    val iconTint: Color,
    val primaryLang: String,
    val targetPlatform: String = "Android 7.0 - 16 (API 24-36)",
    val isFreeAndOpenSource: Boolean = true,
    val highlights: List<String>,
    val defaultFiles: List<ProjectFile>,
    val defaultModules: List<ProjectModule>
)
