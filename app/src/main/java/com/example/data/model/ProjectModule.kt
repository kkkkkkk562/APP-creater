package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ModuleType(val displayName: String) {
    ANDROID_APP("Secondary App (.apk)"),
    ANDROID_LIBRARY("Android Library (.aar)"),
    JAVA_KOTLIN_LIB("Java/Kotlin Library (.jar)"),
    CPP_NDK("C++ Native NDK (CMake)"),
    RUST_CRATE("Rust Native Crate (Cargo)"),
    VOXEL_3D_GAME("Voxel 3D Engine Game")
}

@Entity(tableName = "project_modules")
data class ProjectModule(
    @PrimaryKey
    val id: String,
    val name: String,
    val type: ModuleType,
    val version: String,
    val description: String,
    val isPreinstalled: Boolean = false,
    val isEnabled: Boolean = true,
    val sourceFormat: String = "Internal", // ".aar", ".jar", ".zip", "c++", "rust", "voxel"
    val sizeBytes: Long = 0,
    val importedAt: Long = System.currentTimeMillis()
)
