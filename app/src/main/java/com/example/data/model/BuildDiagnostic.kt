package com.example.data.model

enum class BuildTaskType(
    val id: String,
    val displayName: String,
    val shortName: String,
    val description: String,
    val gradleTask: String
) {
    FULL_APK(
        id = "full_apk",
        displayName = "Assemble Full APK",
        shortName = "Full APK",
        description = "Compiles all sources, resources, NDK/Rust libraries, dexes bytecode, and signs APK",
        gradleTask = ":app:assembleDebug"
    ),
    KOTLIN_JAVA(
        id = "kotlin_java",
        displayName = "Compile Kotlin & Java Sources",
        shortName = "Kotlinc & Javac",
        description = "Validates Kotlin Compose & Java syntax, type checking, and compiles to JVM bytecode",
        gradleTask = ":app:compileDebugKotlin"
    ),
    AAPT2_RESOURCES(
        id = "aapt2_resources",
        displayName = "Compile AAPT2 Resources & Manifest",
        shortName = "AAPT2 XML",
        description = "Parses and compiles AndroidManifest.xml, XML layouts, drawables, strings, and generates R.java",
        gradleTask = ":app:processDebugResources"
    ),
    CPP_NDK(
        id = "cpp_ndk",
        displayName = "Compile C++ Native (NDK / CMake)",
        shortName = "C++ NDK",
        description = "Invokes Clang 18.0.0 with CMake to compile native C++ sources into libnative-lib.so",
        gradleTask = ":app:externalNativeBuildDebug"
    ),
    RUST_CARGO(
        id = "rust_cargo",
        displayName = "Compile Rust Native Crate (Cargo)",
        shortName = "Rust Cargo",
        description = "Compiles Cargo.toml and lib.rs into aarch64 cdylib with zero-cost JNI FFI bindings",
        gradleTask = ":app:cargoBuildDebug"
    ),
    AAR_LIBRARY(
        id = "aar_library",
        displayName = "Assemble Android Library (.aar)",
        shortName = "Library .AAR",
        description = "Packages compiled classes, manifest, and resources into a reusable offline AAR package",
        gradleTask = ":core-lib:bundleDebugAar"
    ),
    DEX_BYTECODE(
        id = "dex_bytecode",
        displayName = "D8 Dexing & Shrinking",
        shortName = "D8 Dexer",
        description = "Translates compiled JVM bytecode into Dalvik/ART classes.dex without APK packaging",
        gradleTask = ":app:dexDebug"
    )
}

enum class DiagnosticSeverity {
    ERROR,
    WARNING,
    INFO
}

data class BuildIssue(
    val id: String = java.util.UUID.randomUUID().toString(),
    val severity: DiagnosticSeverity = DiagnosticSeverity.ERROR,
    val tool: String,
    val filePath: String,
    val fileName: String,
    val lineNumber: Int,
    val columnNumber: Int = 1,
    val message: String,
    val codeSnippet: String? = null,
    val suggestion: String? = null
)

data class BuildStageResult(
    val stageName: String,
    val status: String, // "SUCCESS", "FAILED", "WARNING", "UP-TO-DATE"
    val durationMs: Long,
    val details: String,
    val isSuccess: Boolean
)

data class BuildOutputReport(
    val id: String = java.util.UUID.randomUUID().toString(),
    val taskType: BuildTaskType,
    val isSuccess: Boolean,
    val timestamp: Long = System.currentTimeMillis(),
    val durationMs: Long,
    val stages: List<BuildStageResult>,
    val issues: List<BuildIssue>,
    val rawLogs: List<String>,
    val outputArtifactName: String? = null,
    val outputArtifactSize: Long = 0,
    val artifactPath: String? = null
)
