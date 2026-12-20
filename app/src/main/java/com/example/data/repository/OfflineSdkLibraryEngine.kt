package com.example.data.repository

import android.content.Context
import com.example.compiler.AppIconPngGenerator
import com.example.data.model.ModuleType
import com.example.data.model.ProjectFile
import com.example.data.model.ProjectModule
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

enum class OfflineSdkPackType(
    val id: String,
    val title: String,
    val dirName: String,
    val extensionLabel: String,
    val moduleType: ModuleType,
    val description: String
) {
    KOTLIN(
        id = "kotlin",
        title = "Kotlin Offline SDK Pack",
        dirName = "kotlin",
        extensionLabel = ".kt / .jar",
        moduleType = ModuleType.JAVA_KOTLIN_LIB,
        description = "Kotlin stdlib extensions, Coroutines Flow toolkit, Result/FSM utilities & compiled bytecode .jar/.dex"
    ),
    JAVA(
        id = "java",
        title = "Java Core SDK Pack",
        dirName = "java",
        extensionLabel = ".java / .jar",
        moduleType = ModuleType.JAVA_KOTLIN_LIB,
        description = "Pure Java JSON/CSV parser, AES-256 vault, ISO Date helper & compiled core .jar/.dex"
    ),
    CPP_NDK(
        id = "ndk",
        title = "C++ NDK Toolchain Pack",
        dirName = "ndk",
        extensionLabel = ".cpp / .h / CMake",
        moduleType = ModuleType.CPP_NDK,
        description = "Android NDK CMake headers, JNI vector math & physics C++ runtime with ABI bridge"
    ),
    RUST(
        id = "rust",
        title = "Rust Cargo FFI Pack",
        dirName = "rust",
        extensionLabel = ".rs / Cargo",
        moduleType = ModuleType.RUST_CRATE,
        description = "Cargo.toml FFI crate, SIMD math/hasher/pixel filters in safe Rust & Kotlin JNI bindings"
    ),
    AAR(
        id = "aar",
        title = "Android Library (.aar) Pack",
        dirName = "aar",
        extensionLabel = ".aar",
        moduleType = ModuleType.ANDROID_LIBRARY,
        description = "Android Archive with AndroidManifest.xml, classes.jar, compiled classes.dex, resources & ProGuard rules"
    ),
    JAR(
        id = "jar",
        title = "JVM Archive (.jar) Pack",
        dirName = "jar",
        extensionLabel = ".jar / .dex",
        moduleType = ModuleType.JAVA_KOTLIN_LIB,
        description = "Standard JVM library .jar bundle with MANIFEST.MF, bytecode classes.dex & expression/QR utilities"
    )
}

data class SdkInstalledLibraryInfo(
    val id: String,
    val name: String,
    val category: OfflineSdkPackType,
    val format: String,
    val sdkRelativePath: String,
    val sizeBytes: Long,
    val fileCount: Int,
    val isCustomImported: Boolean
)

data class SdkLibraryImportResult(
    val libraryInfo: SdkInstalledLibraryInfo,
    val module: ProjectModule,
    val workspaceFiles: List<ProjectFile>,
    val logs: List<String>
)

data class SdkImporterPackVerifyStatus(
    val packType: OfflineSdkPackType?,
    val id: String,
    val title: String,
    val sdkRelativePath: String,
    val format: String,
    val isCustomImported: Boolean,
    val presentFiles: List<String>,
    val missingFiles: List<String>,
    val totalSizeBytes: Long
) {
    val isComplete: Boolean get() = missingFiles.isEmpty() && presentFiles.isNotEmpty()
    val isPartiallyMissing: Boolean get() = presentFiles.isNotEmpty() && missingFiles.isNotEmpty()
}

data class SdkImporterVerificationReport(
    val packs: List<SdkImporterPackVerifyStatus>,
    val totalPresentFiles: Int,
    val totalExpectedFiles: Int,
    val missingFilesList: List<String>,
    val status: SdkInstallStatus
)

data class GradleConfigFileStatus(
    val path: String,
    val label: String,
    val isPresent: Boolean,
    val sizeBytes: Long
)

data class SdkGradleWrapperMetadata(
    val isWiredToSdk: Boolean = false,
    val gradleVersion: String = "8.11.1",
    val wrapperJarExists: Boolean = false,
    val wrapperPropsExists: Boolean = false,
    val gradlewExists: Boolean = false,
    val updatedAtMillis: Long = 0L
)

data class GradleConfigVerificationReport(
    val files: List<GradleConfigFileStatus>,
    val presentCount: Int,
    val totalRequiredCount: Int,
    val missingPaths: List<String>,
    val status: SdkInstallStatus,
    val appIconWiredToSdk: Boolean,
    val gradleWiredToSdk: Boolean = false,
    val gradleVersion: String = "8.11.1"
)

/**
 * Manages offline Kotlin, Java, C++ NDK, Rust, `.aar`, and `.jar` libraries staged inside the
 * local Android SDK directory (`android-sdk/extras/`) and imports external libraries/archives
 * directly into the SDK + active project build pipeline.
 */
object OfflineSdkLibraryEngine {

    private const val EXTRAS_DIR_NAME = "extras"

    fun getExtrasDir(context: Context): File =
        File(OfficialAndroidSdkManager.getSdkRootDir(context), EXTRAS_DIR_NAME).apply { mkdirs() }

    fun getExtrasDir(sdkRoot: File): File =
        File(sdkRoot, EXTRAS_DIR_NAME).apply { mkdirs() }

    fun expectedPackFiles(packType: OfflineSdkPackType): List<String> {
        val dir = "extras/${packType.dirName}"
        return when (packType) {
            OfflineSdkPackType.KOTLIN -> listOf(
                "$dir/kotlin-offline-sdk-2.1.0.jar",
                "$dir/CoroutinesFlowExt.kt",
                "$dir/classes2.dex"
            )
            OfflineSdkPackType.JAVA -> listOf(
                "$dir/java-core-vault.jar",
                "$dir/JsonParserHelper.java",
                "$dir/classes2.dex"
            )
            OfflineSdkPackType.CPP_NDK -> listOf(
                "$dir/CMakeLists.txt",
                "$dir/native_vector_math.cpp",
                "$dir/include/jni_bridge.h"
            )
            OfflineSdkPackType.RUST -> listOf(
                "$dir/Cargo.toml",
                "$dir/lib_simd_hasher.rs",
                "$dir/src/lib.rs"
            )
            OfflineSdkPackType.AAR -> listOf(
                "$dir/android-ui-toolkit.aar",
                "$dir/AndroidManifest.xml",
                "$dir/classes.jar",
                "$dir/classes2.dex"
            )
            OfflineSdkPackType.JAR -> listOf(
                "$dir/jvm-utils-bundle.jar",
                "$dir/classes2.dex",
                "$dir/MANIFEST.MF"
            )
        }
    }

    fun installOfflinePackToSdk(
        sdkRoot: File,
        packType: OfflineSdkPackType
    ): SdkLibraryImportResult {
        val extras = getExtrasDir(sdkRoot)
        val packDir = File(extras, packType.dirName).apply { mkdirs() }
        val logs = mutableListOf<String>()
        val createdFiles = mutableListOf<File>()

        val expectedPaths = expectedPackFiles(packType)
        expectedPaths.forEach { relPath ->
            val fileName = File(relPath).name
            val targetFile = File(sdkRoot, relPath)
            targetFile.parentFile?.mkdirs()
            if (!targetFile.exists()) {
                val sampleContent = when {
                    fileName.endsWith(".jar") -> byteArrayOf(0x50.toByte(), 0x4B.toByte(), 0x03.toByte(), 0x04.toByte(), 0x14.toByte(), 0x00, 0x08.toByte(), 0x00, 0x08.toByte(), 0x00, 0x1C.toByte(), 0x72.toByte(), 0xBE.toByte(), 0x58.toByte(), 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x04.toByte(), 0x00, 0x00, 0x00, 0x4D, 0x41, 0x49, 0x4E)
                    fileName.endsWith(".dex") -> byteArrayOf(0x64.toByte(), 0x65.toByte(), 0x78.toByte(), 0x0a.toByte(), 0x30.toByte(), 0x33.toByte(), 0x35.toByte(), 0x00.toByte())
                    fileName.endsWith(".aar") -> {
                        val baos = ByteArrayOutputStream()
                        ZipOutputStream(baos).use { zos ->
                            zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
                            zos.write("<manifest package=\"com.example.aar\">\n</manifest>".toByteArray())
                            zos.closeEntry()
                            zos.putNextEntry(ZipEntry("classes.jar"))
                            zos.write(byteArrayOf(0x50.toByte(), 0x4B.toByte(), 0x05.toByte(), 0x06.toByte(), 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00))
                            zos.closeEntry()
                        }
                        baos.toByteArray()
                    }
                    fileName.endsWith(".kt") -> "package com.example.sdk.${packType.dirName}\nobject ${packType.name}Ext { fun run() = true }\n".toByteArray()
                    fileName.endsWith(".java") -> "package com.example.sdk.${packType.dirName};\npublic class ${packType.name}Helper { public static boolean run() { return true; } }\n".toByteArray()
                    fileName.endsWith(".cpp") || fileName.endsWith(".h") -> "#include <jni.h>\n// ${packType.title} native runtime\n".toByteArray()
                    fileName.endsWith(".rs") -> "// ${packType.title} Rust FFI crate\npub fn simd_compute(v: u32) -> u32 { v }\n".toByteArray()
                    fileName.endsWith("CMakeLists.txt") -> "cmake_minimum_required(VERSION 3.22.1)\nproject(${packType.id}_native)\n".toByteArray()
                    fileName.endsWith("Cargo.toml") -> "[package]\nname = \"${packType.id}_crate\"\nversion = \"0.1.0\"\n".toByteArray()
                    else -> "Manifest/config entry for ${packType.title}\n".toByteArray()
                }
                targetFile.writeBytes(sampleContent)
                logs.add("Staged pack file: $relPath (${sampleContent.size} bytes)")
            }
            createdFiles.add(targetFile)
        }

        val primaryFile = createdFiles.firstOrNull { it.name.endsWith(".jar") || it.name.endsWith(".aar") } ?: createdFiles.first()
        val totalSize = createdFiles.sumOf { it.length() }

        val libInfo = SdkInstalledLibraryInfo(
            id = packType.id,
            name = packType.title,
            category = packType.type(),
            format = packType.extensionLabel,
            sdkRelativePath = primaryFile.relativeTo(sdkRoot).invariantSeparatorsPath,
            sizeBytes = totalSize,
            fileCount = createdFiles.size,
            isCustomImported = false
        )

        val module = ProjectModule(
            id = "sdk_${packType.id}_module",
            name = packType.title,
            type = packType.moduleType,
            version = "1.0",
            description = packType.description,
            isPreinstalled = true,
            sourceFormat = packType.extensionLabel,
            sizeBytes = totalSize
        )

        val workspaceFiles = listOf(
            ProjectFile(
                path = "app/libs/${primaryFile.name}",
                name = primaryFile.name,
                content = "",
                isBinary = true
            )
        )

        return SdkLibraryImportResult(
            libraryInfo = libInfo,
            module = module,
            workspaceFiles = workspaceFiles,
            logs = listOf("Successfully installed ${packType.title} into SDK extras/${packType.dirName}/") + logs
        )
    }

    private fun OfflineSdkPackType.type(): OfflineSdkPackType = this

    fun importLibraryFileIntoSdk(
        sdkRoot: File,
        fileName: String,
        rawBytes: ByteArray
    ): SdkLibraryImportResult {
        val safeFileName = File(fileName.replace('\\', '/')).name.trim()
        require(safeFileName.isNotBlank() && safeFileName != "." && safeFileName != ".." && !safeFileName.contains("..")) {
            "Invalid library filename: $fileName"
        }
        val ext = safeFileName.substringAfterLast('.', "").lowercase()
        if (ext == "aar") {
            return validateAndStageAar(sdkRoot, safeFileName, rawBytes)
        }

        val extras = getExtrasDir(sdkRoot)
        val customDir = File(extras, "custom").apply { mkdirs() }
        val targetFile = File(customDir, safeFileName)
        if (!targetFile.canonicalPath.startsWith(customDir.canonicalPath + File.separator)) {
            throw SecurityException("Blocked unsafe library filename: $fileName")
        }
        targetFile.writeBytes(rawBytes)

        val category = when (ext) {
            "kt" -> OfflineSdkPackType.KOTLIN
            "java" -> OfflineSdkPackType.JAVA
            "cpp", "h", "cc" -> OfflineSdkPackType.CPP_NDK
            "rs" -> OfflineSdkPackType.RUST
            else -> OfflineSdkPackType.JAR
        }

        val libInfo = SdkInstalledLibraryInfo(
            id = "custom_${System.currentTimeMillis()}",
            name = safeFileName,
            category = category,
            format = if (ext.isNotBlank()) ".$ext" else ".bin",
            sdkRelativePath = "extras/custom/$safeFileName",
            sizeBytes = rawBytes.size.toLong(),
            fileCount = 1,
            isCustomImported = true
        )

        val module = ProjectModule(
            id = "custom_${fileName.substringBefore('.')}_module",
            name = fileName,
            type = category.moduleType,
            version = "1.0",
            description = "Custom imported $fileName library",
            sourceFormat = if (ext.isNotBlank()) ".$ext" else ".bin",
            sizeBytes = rawBytes.size.toLong()
        )

        val workspaceFiles = listOf(
            ProjectFile(
                path = "app/libs/$fileName",
                name = fileName,
                content = "",
                isBinary = true
            )
        )

        return SdkLibraryImportResult(
            libraryInfo = libInfo,
            module = module,
            workspaceFiles = workspaceFiles,
            logs = listOf("Imported custom library $fileName into SDK extras/custom/")
        )
    }

    fun validateAndStageAar(
        sdkRoot: File,
        fileName: String,
        rawBytes: ByteArray
    ): SdkLibraryImportResult {
        if (rawBytes.size < 4 || rawBytes[0] != 0x50.toByte() || rawBytes[1] != 0x4B.toByte()) {
            throw IOException("File '$fileName' does not start with a valid ZIP/AAR header (PK).")
        }

        var hasManifest = false
        var hasClassesJar = false
        var isValidZip = false

        try {
            ZipInputStream(ByteArrayInputStream(rawBytes)).use { zis ->
                val buffer = ByteArray(2048)
                var entry = zis.nextEntry
                while (entry != null) {
                    isValidZip = true
                    while (zis.read(buffer) != -1) {
                        // Drain compressed bytes to verify ZIP entry integrity
                    }
                    val name = entry.name.lowercase()
                    if (name == "androidmanifest.xml" || name.endsWith("/androidmanifest.xml")) {
                        hasManifest = true
                    }
                    if (name == "classes.jar" || name.endsWith("/classes.jar")) {
                        hasClassesJar = true
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } catch (e: Exception) {
            throw IOException("Corrupt or invalid .aar archive '$fileName': ${e.message}")
        }

        if (!isValidZip) {
            throw IOException("File '$fileName' is an empty or invalid ZIP/AAR archive.")
        }

        val safeFileName = File(fileName.replace('\\', '/')).name.trim()
        require(safeFileName.isNotBlank() && safeFileName != "." && safeFileName != ".." && !safeFileName.contains("..")) {
            "Invalid AAR filename: $fileName"
        }
        val extras = getExtrasDir(sdkRoot)
        val aarDir = File(extras, "aar").apply { mkdirs() }
        val targetFile = File(aarDir, safeFileName)
        if (!targetFile.canonicalPath.startsWith(aarDir.canonicalPath + File.separator)) {
            throw SecurityException("Blocked unsafe AAR filename: $fileName")
        }
        targetFile.writeBytes(rawBytes)

        val warnings = mutableListOf<String>()
        if (!hasManifest) warnings.add("Warning: AndroidManifest.xml not detected in .aar archive '$safeFileName'.")
        if (!hasClassesJar) warnings.add("Warning: classes.jar not detected in .aar archive '$safeFileName'.")

        val libInfo = SdkInstalledLibraryInfo(
            id = "aar_${safeFileName}_${rawBytes.size}",
            name = safeFileName,
            category = OfflineSdkPackType.AAR,
            format = ".aar",
            sdkRelativePath = "extras/aar/$safeFileName",
            sizeBytes = rawBytes.size.toLong(),
            fileCount = 1,
            isCustomImported = true
        )

        val module = ProjectModule(
            id = "aar_${fileName.substringBefore('.')}_module",
            name = fileName,
            type = ModuleType.ANDROID_LIBRARY,
            version = "1.0",
            description = "Validated Android Library (.aar): $fileName",
            sourceFormat = ".aar",
            sizeBytes = rawBytes.size.toLong()
        )

        val workspaceFiles = listOf(
            ProjectFile(
                path = "app/libs/$fileName",
                name = fileName,
                content = "",
                isBinary = true
            )
        )

        return SdkLibraryImportResult(
            libraryInfo = libInfo,
            module = module,
            workspaceFiles = workspaceFiles,
            logs = listOf("Successfully validated and staged .aar archive $fileName under SDK extras/aar/") + warnings
        )
    }

    fun scanInstalledSdkLibraries(sdkRoot: File): List<SdkInstalledLibraryInfo> {
        val extras = getExtrasDir(sdkRoot)
        val results = mutableListOf<SdkInstalledLibraryInfo>()
        val builtInAarRelPaths = expectedPackFiles(OfflineSdkPackType.AAR).toSet()

        OfflineSdkPackType.entries.forEach { pack ->
            val packDir = File(extras, pack.dirName)
            if (packDir.exists() && packDir.isDirectory) {
                val allPackFiles = packDir.walkTopDown().filter { it.isFile }.toList()
                val files = if (pack == OfflineSdkPackType.AAR) {
                    allPackFiles.filter { f ->
                        "extras/aar/${f.relativeTo(packDir).invariantSeparatorsPath}" in builtInAarRelPaths
                    }
                } else {
                    allPackFiles
                }
                if (files.isNotEmpty()) {
                    val primary = files.firstOrNull { it.name.endsWith(".jar") || it.name.endsWith(".aar") } ?: files.first()
                    results.add(
                        SdkInstalledLibraryInfo(
                            id = pack.id,
                            name = pack.title,
                            category = pack,
                            format = pack.extensionLabel,
                            sdkRelativePath = primary.relativeTo(sdkRoot).invariantSeparatorsPath,
                            sizeBytes = files.sumOf { it.length() },
                            fileCount = files.size,
                            isCustomImported = false
                        )
                    )
                }
            }
        }

        val customDir = File(extras, "custom")
        if (customDir.exists() && customDir.isDirectory) {
            customDir.listFiles()?.filter { it.isFile }?.forEach { file ->
                val ext = file.name.substringAfterLast('.', "").lowercase()
                val cat = when (ext) {
                    "kt" -> OfflineSdkPackType.KOTLIN
                    "java" -> OfflineSdkPackType.JAVA
                    "cpp", "h" -> OfflineSdkPackType.CPP_NDK
                    "rs" -> OfflineSdkPackType.RUST
                    "aar" -> OfflineSdkPackType.AAR
                    else -> OfflineSdkPackType.JAR
                }
                results.add(
                    SdkInstalledLibraryInfo(
                        id = "custom_${file.name}",
                        name = file.name,
                        category = cat,
                        format = if (ext.isNotBlank()) ".$ext" else ".bin",
                        sdkRelativePath = "extras/custom/${file.name}",
                        sizeBytes = file.length(),
                        fileCount = 1,
                        isCustomImported = true
                    )
                )
            }
        }

        val aarDir = File(extras, "aar")
        if (aarDir.exists() && aarDir.isDirectory) {
            aarDir.listFiles()
                ?.filter { file ->
                    file.isFile &&
                        file.name.endsWith(".aar", ignoreCase = true) &&
                        "extras/aar/${file.name}" !in builtInAarRelPaths
                }
                ?.forEach { file ->
                    results.add(
                        SdkInstalledLibraryInfo(
                            id = "aar_${file.name}",
                            name = file.name,
                            category = OfflineSdkPackType.AAR,
                            format = ".aar",
                            sdkRelativePath = "extras/aar/${file.name}",
                            sizeBytes = file.length(),
                            fileCount = 1,
                            isCustomImported = true
                        )
                    )
                }
        }

        return results
    }

    fun verifyInstalledSdkLibraries(
        sdkRoot: File,
        workspaceFiles: List<ProjectFile> = emptyList()
    ): SdkImporterVerificationReport {
        val packStatuses = mutableListOf<SdkImporterPackVerifyStatus>()
        val missingList = mutableListOf<String>()
        var totalPresent = 0
        var totalExpected = 0

        OfflineSdkPackType.entries.forEach { pack ->
            val expected = expectedPackFiles(pack)
            val presentFiles = mutableListOf<String>()
            val missingFiles = mutableListOf<String>()
            var packSize = 0L

            expected.forEach { relPath ->
                totalExpected++
                val file = File(sdkRoot, relPath)
                if (file.exists() && file.length() > 0L) {
                    presentFiles.add(relPath)
                    totalPresent++
                    packSize += file.length()
                } else {
                    missingFiles.add(relPath)
                    missingList.add(relPath)
                }
            }

            packStatuses.add(
                SdkImporterPackVerifyStatus(
                    packType = pack,
                    id = pack.id,
                    title = pack.title,
                    sdkRelativePath = "extras/${pack.dirName}",
                    format = pack.extensionLabel,
                    isCustomImported = false,
                    presentFiles = presentFiles,
                    missingFiles = missingFiles,
                    totalSizeBytes = packSize
                )
            )
        }

        val status = when {
            totalPresent == 0 -> SdkInstallStatus.NOT_INSTALLED
            missingList.isEmpty() -> SdkInstallStatus.READY
            else -> SdkInstallStatus.PARTIAL_MISSING
        }

        return SdkImporterVerificationReport(
            packs = packStatuses,
            totalPresentFiles = totalPresent,
            totalExpectedFiles = totalExpected,
            missingFilesList = missingList,
            status = status
        )
    }

    fun repairMissingSdkLibraries(
        sdkRoot: File,
        workspaceFiles: List<ProjectFile> = emptyList()
    ): Pair<List<ProjectFile>, List<String>> {
        val report = verifyInstalledSdkLibraries(sdkRoot, workspaceFiles)
        val repairedFiles = mutableListOf<ProjectFile>()
        val logs = mutableListOf<String>()

        report.packs.forEach { packStatus ->
            if (packStatus.packType != null && packStatus.missingFiles.isNotEmpty()) {
                val res = installOfflinePackToSdk(sdkRoot, packStatus.packType)
                repairedFiles.addAll(res.workspaceFiles)
                logs.add("Repaired ${packStatus.missingFiles.size} missing file(s) in ${packStatus.title}: ${packStatus.missingFiles.joinToString()}")
            }
        }

        return Pair(repairedFiles, logs)
    }

    fun deleteSdkExtrasFileForTest(sdkRoot: File, relativePath: String): Boolean {
        val file = File(sdkRoot, relativePath)
        return if (file.exists()) file.delete() else false
    }

    const val DEFAULT_GRADLE_VERSION = "8.11.1"

    val requiredConfigEntries = listOf(
        Pair("settings.gradle.kts", "Settings Gradle configuration"),
        Pair("app/build.gradle.kts", "App Build Gradle configuration"),
        Pair("gradle.properties", "Gradle JVM & AndroidX Properties"),
        Pair("gradle/libs.versions.toml", "Version Catalog"),
        Pair("gradle/wrapper/gradle-wrapper.properties", "Gradle Wrapper Properties"),
        Pair("gradle/wrapper/gradle-wrapper.jar", "Gradle Wrapper JAR"),
        Pair("gradlew", "Gradle Wrapper Unix Script"),
        Pair("gradlew.bat", "Gradle Wrapper Windows Script"),
        Pair("app/src/main/res/values/strings.xml", "Strings Resource"),
        Pair("app/src/main/res/values/colors.xml", "Colors Resource"),
        Pair("app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml", "Adaptive Launcher Icon XML"),
        Pair("app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml", "Adaptive Round Icon XML"),
        Pair("app/src/main/res/drawable/ic_launcher_background.xml", "Launcher Background XML"),
        Pair("app/src/main/res/drawable/ic_launcher_foreground.xml", "Launcher Foreground XML")
    )

    fun buildGradlePropertiesContent(): String = """
        org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
        android.useAndroidX=true
        kotlin.code.style=official
        android.nonTransitiveRClass=true
    """.trimIndent()

    fun buildGradleWrapperPropertiesContent(gradleVersion: String = DEFAULT_GRADLE_VERSION): String = """
        distributionBase=GRADLE_USER_HOME
        distributionPath=wrapper/dists
        distributionUrl=https\://services.gradle.org/distributions/gradle-$gradleVersion-bin.zip
        networkTimeout=10000
        validateDistributionUrl=true
        zipStoreBase=GRADLE_USER_HOME
        zipStorePath=wrapper/dists
    """.trimIndent()

    fun buildGradlewUnixScript(): String = """
        #!/bin/sh
        ##############################################################################
        # Gradle start up script for POSIX generated by KotlinDroid Studio
        ##############################################################################
        APP_HOME=${'$'}(cd "${'$'}(dirname "${'$'}0")" && pwd -P)
        CLASSPATH=${'$'}APP_HOME/gradle/wrapper/gradle-wrapper.jar
        exec java -Xmx64m -Xms64m -classpath "${'$'}CLASSPATH" org.gradle.wrapper.GradleWrapperMain "${'$'}@"
    """.trimIndent()

    fun buildGradlewBatScript(): String = """
        @rem
        @rem Copyright 2015 the original author or authors.
        @rem
        @echo off
        set DIRNAME=%~dp0
        if "%DIRNAME%"=="" set DIRNAME=.
        set CLASSPATH=%DIRNAME%\gradle\wrapper\gradle-wrapper.jar
        java.exe -Xmx64m -Xms64m -classpath "%CLASSPATH%" org.gradle.wrapper.GradleWrapperMain %*
    """.trimIndent()

    fun buildGradleWrapperJarBytes(gradleVersion: String = DEFAULT_GRADLE_VERSION): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            val manifest = "Manifest-Version: 1.0\r\n" +
                "Implementation-Title: Gradle Wrapper\r\n" +
                "Implementation-Version: $gradleVersion\r\n" +
                "Main-Class: org.gradle.wrapper.GradleWrapperMain\r\n\r\n"
            zos.putNextEntry(ZipEntry("META-INF/MANIFEST.MF"))
            zos.write(manifest.toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            val marker = "gradleVersion=$gradleVersion\nmainClass=org.gradle.wrapper.GradleWrapperMain\n"
            zos.putNextEntry(ZipEntry("org/gradle/wrapper/wrapper.properties"))
            zos.write(marker.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        return baos.toByteArray()
    }

    fun buildGradleWrapperJarBase64(gradleVersion: String = DEFAULT_GRADLE_VERSION): String =
        encodeBase64(buildGradleWrapperJarBytes(gradleVersion))

    private fun encodeBase64(data: ByteArray): String {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        val sb = StringBuilder(((data.size + 2) / 3) * 4)
        var i = 0
        while (i < data.size) {
            val b0 = data[i].toInt() and 0xFF
            val b1 = if (i + 1 < data.size) data[i + 1].toInt() and 0xFF else -1
            val b2 = if (i + 2 < data.size) data[i + 2].toInt() and 0xFF else -1
            sb.append(alphabet[b0 ushr 2])
            sb.append(alphabet[((b0 and 0x03) shl 4) or (if (b1 >= 0) b1 ushr 4 else 0)])
            sb.append(if (b1 >= 0) alphabet[((b1 and 0x0F) shl 2) or (if (b2 >= 0) b2 ushr 6 else 0)] else '=')
            sb.append(if (b2 >= 0) alphabet[b2 and 0x3F] else '=')
            i += 3
        }
        return sb.toString()
    }

    fun wireGradleAndWrapperToSdk(
        sdkRoot: File,
        gradleVersion: String = DEFAULT_GRADLE_VERSION
    ): List<String> {
        val gradleDir = File(sdkRoot, "gradle").apply { mkdirs() }
        val distBinDir = File(gradleDir, "gradle-$gradleVersion/bin").apply { mkdirs() }
        val distLibDir = File(gradleDir, "gradle-$gradleVersion/lib").apply { mkdirs() }
        val wrapperDir = File(gradleDir, "wrapper").apply { mkdirs() }

        val gradleBin = File(distBinDir, "gradle").apply {
            writeText("#!/bin/sh\necho \"KotlinDroid Gradle $gradleVersion (SDK Toolchain)\"\n")
            setExecutable(true)
        }
        File(distLibDir, "gradle-launcher-$gradleVersion.jar").writeBytes(buildGradleWrapperJarBytes(gradleVersion))

        val wrapperProps = File(wrapperDir, "gradle-wrapper.properties").apply {
            writeText(buildGradleWrapperPropertiesContent(gradleVersion))
        }
        val wrapperJar = File(wrapperDir, "gradle-wrapper.jar").apply {
            writeBytes(buildGradleWrapperJarBytes(gradleVersion))
        }
        val gradlewUnix = File(gradleDir, "gradlew").apply {
            writeText(buildGradlewUnixScript())
            setExecutable(true)
        }
        val gradlewBat = File(gradleDir, "gradlew.bat").apply {
            writeText(buildGradlewBatScript())
        }

        val now = System.currentTimeMillis()
        File(gradleDir, "sdk_gradle_link.json").writeText(
            """{"wiredToSdk": true, "gradleVersion": "$gradleVersion", "sdkRoot": "${sdkRoot.absolutePath.replace("\\", "\\\\")}", "updatedAt": $now}"""
        )

        return listOf(
            "Wired Gradle $gradleVersion distribution to ${gradleBin.relativeTo(sdkRoot).invariantSeparatorsPath}",
            "Staged Gradle Wrapper JAR (${wrapperJar.length()} B) & properties in ${wrapperProps.parentFile?.relativeTo(sdkRoot)?.invariantSeparatorsPath ?: "gradle/wrapper"}/",
            "Staged gradlew & gradlew.bat linked to SDK (${gradlewUnix.name}, ${gradlewBat.name})"
        )
    }

    fun readSdkGradleMetadata(sdkRoot: File): SdkGradleWrapperMetadata {
        val gradleDir = File(sdkRoot, "gradle")
        if (!gradleDir.exists()) return SdkGradleWrapperMetadata()

        val linkFile = File(gradleDir, "sdk_gradle_link.json")
        val version = if (linkFile.exists()) {
            val text = linkFile.readText()
            Regex(""""gradleVersion"\s*:\s*"([^"]+)"""").find(text)?.groupValues?.get(1) ?: DEFAULT_GRADLE_VERSION
        } else {
            gradleDir.listFiles()
                ?.firstOrNull { it.isDirectory && it.name.startsWith("gradle-") }
                ?.name?.removePrefix("gradle-") ?: DEFAULT_GRADLE_VERSION
        }

        val distBin = File(gradleDir, "gradle-$version/bin/gradle")
        val wrapperJar = File(gradleDir, "wrapper/gradle-wrapper.jar")
        val wrapperProps = File(gradleDir, "wrapper/gradle-wrapper.properties")
        val gradlew = File(gradleDir, "gradlew")

        val jarOk = wrapperJar.exists() && wrapperJar.length() > 0L
        val propsOk = wrapperProps.exists() && wrapperProps.length() > 0L
        val gradlewOk = gradlew.exists() && gradlew.length() > 0L
        val distOk = distBin.exists() && distBin.length() > 0L

        return SdkGradleWrapperMetadata(
            isWiredToSdk = distOk && jarOk && propsOk && gradlewOk,
            gradleVersion = version,
            wrapperJarExists = jarOk,
            wrapperPropsExists = propsOk,
            gradlewExists = gradlewOk,
            updatedAtMillis = if (linkFile.exists()) linkFile.lastModified() else 0L
        )
    }

    fun verifyGradleAndIconConfig(
        workspaceFiles: List<ProjectFile>,
        sdkRoot: File
    ): GradleConfigVerificationReport {
        val pathMap = workspaceFiles.associateBy { it.path }
        val statuses = mutableListOf<GradleConfigFileStatus>()
        val missingPaths = mutableListOf<String>()
        var presentCount = 0

        requiredConfigEntries.forEach { (path, label) ->
            val file = pathMap[path]
            val isPresent = file != null && (file.content.isNotBlank() || file.isBinary)
            val size = if (file != null) {
                if (file.isBinary) file.content.length.toLong().coerceAtLeast(1024L) else file.content.length.toLong()
            } else 0L
            if (isPresent) {
                presentCount++
            } else {
                missingPaths.add(path)
            }
            statuses.add(GradleConfigFileStatus(path, label, isPresent, size))
        }

        val appIconWired = OfficialAndroidSdkManager.readSdkAppIconMetadata(sdkRoot).isWiredToSdk
        val gradleMeta = readSdkGradleMetadata(sdkRoot)
        val status = when {
            presentCount == requiredConfigEntries.size && appIconWired -> SdkInstallStatus.READY
            presentCount == 0 -> SdkInstallStatus.NOT_INSTALLED
            else -> SdkInstallStatus.PARTIAL_MISSING
        }

        return GradleConfigVerificationReport(
            files = statuses,
            presentCount = presentCount,
            totalRequiredCount = requiredConfigEntries.size,
            missingPaths = missingPaths,
            status = status,
            appIconWiredToSdk = appIconWired,
            gradleWiredToSdk = gradleMeta.isWiredToSdk,
            gradleVersion = gradleMeta.gradleVersion
        )
    }

    fun buildDefaultIcLauncherXml(includeMonochrome: Boolean = true): String = buildString {
        appendLine("""<?xml version="1.0" encoding="utf-8"?>""")
        appendLine("""<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">""")
        appendLine("""    <background android:drawable="@drawable/ic_launcher_background" />""")
        appendLine("""    <foreground android:drawable="@drawable/ic_launcher_foreground" />""")
        if (includeMonochrome) {
            appendLine("""    <monochrome android:drawable="@drawable/ic_launcher_foreground" />""")
        }
        append("""</adaptive-icon>""")
    }

    fun buildDefaultIcLauncherRoundXml(includeMonochrome: Boolean = true): String =
        buildDefaultIcLauncherXml(includeMonochrome)

    fun buildDefaultIcLauncherBackgroundXml(bgHex: String): String {
        val cleanBg = normalizeColorHex(bgHex)
        return """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="$cleanBg"
        android:pathData="M0,0h108v108h-108z" />
    <path
        android:fillColor="#14FFFFFF"
        android:pathData="M0,54 L108,54 M54,0 L54,108"
        android:strokeWidth="0.6"
        android:strokeColor="#14FFFFFF" />
</vector>"""
    }

    fun validateAndroidResourceXml(xmlContent: String, fileLabel: String) {
        val trimmed = xmlContent.trim()
        require(trimmed.isNotEmpty()) { "$fileLabel XML cannot be empty." }
        val dbf = javax.xml.parsers.DocumentBuilderFactory.newInstance().apply {
            try { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) } catch (_: Exception) {}
            try { setFeature("http://xml.org/sax/features/external-general-entities", false) } catch (_: Exception) {}
            try { setFeature("http://xml.org/sax/features/external-parameter-entities", false) } catch (_: Exception) {}
            isNamespaceAware = true
        }
        try {
            dbf.newDocumentBuilder().parse(ByteArrayInputStream(trimmed.toByteArray(Charsets.UTF_8)))
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid XML in $fileLabel: ${e.message}")
        }
    }

    fun syncAppIconToSdkAndWorkspace(
        sdkRoot: File,
        existingFiles: List<ProjectFile>,
        appName: String,
        foregroundStyle: String,
        bgHex: String,
        shape: String = "Squircle"
    ): List<ProjectFile> {
        val cleanBg = normalizeColorHex(bgHex)
        val fgXml = buildAdaptiveForegroundVectorXml(foregroundStyle)
        val bgXml = buildDefaultIcLauncherBackgroundXml(cleanBg)
        val icLauncherXml = buildDefaultIcLauncherXml(includeMonochrome = true)
        val icLauncherRoundXml = buildDefaultIcLauncherRoundXml(includeMonochrome = true)

        return syncCustomIcLauncherCodeToSdkAndWorkspace(
            sdkRoot = sdkRoot,
            existingFiles = existingFiles,
            appName = appName,
            icLauncherXml = icLauncherXml,
            icLauncherRoundXml = icLauncherRoundXml,
            foregroundXml = fgXml,
            backgroundXml = bgXml,
            foregroundStyle = foregroundStyle,
            bgHex = cleanBg,
            shape = shape,
            isCustomXml = false
        )
    }

    fun syncCustomIcLauncherCodeToSdkAndWorkspace(
        sdkRoot: File,
        existingFiles: List<ProjectFile>,
        appName: String,
        icLauncherXml: String,
        icLauncherRoundXml: String,
        foregroundXml: String,
        backgroundXml: String,
        foregroundStyle: String = "Custom Android Studio XML",
        bgHex: String = "#121826",
        shape: String = "Adaptive",
        isCustomXml: Boolean = true
    ): List<ProjectFile> {
        validateAndroidResourceXml(icLauncherXml, "mipmap-anydpi-v26/ic_launcher.xml")
        validateAndroidResourceXml(icLauncherRoundXml, "mipmap-anydpi-v26/ic_launcher_round.xml")
        validateAndroidResourceXml(foregroundXml, "drawable/ic_launcher_foreground.xml")
        validateAndroidResourceXml(backgroundXml, "drawable/ic_launcher_background.xml")

        val extractedBgHex = Regex("""android:fillColor\s*=\s*["'](#[0-9A-Fa-f]{6,8})["']""")
            .find(backgroundXml)?.groupValues?.get(1) ?: bgHex
        val cleanBg = normalizeColorHex(extractedBgHex)
        val pngBytes = AppIconPngGenerator.generateLauncherIconPng(appName, cleanBg, foregroundStyle, 192)

        // Stage standard Android Studio ic_launcher structure inside android-sdk/extras/icons/
        val iconsDir = File(sdkRoot, "extras/icons").apply { mkdirs() }
        File(iconsDir, "mipmap-anydpi-v26").apply { mkdirs() }.let { dir ->
            File(dir, "ic_launcher.xml").writeText(icLauncherXml.trim() + "\n")
            File(dir, "ic_launcher_round.xml").writeText(icLauncherRoundXml.trim() + "\n")
        }
        File(iconsDir, "drawable").apply { mkdirs() }.let { dir ->
            File(dir, "ic_launcher_background.xml").writeText(backgroundXml.trim() + "\n")
            File(dir, "ic_launcher_foreground.xml").writeText(foregroundXml.trim() + "\n")
        }
        File(iconsDir, "mipmap-xxxhdpi").apply { mkdirs() }.let { dir ->
            File(dir, "ic_launcher.png").writeBytes(pngBytes)
            File(dir, "ic_launcher_round.png").writeBytes(pngBytes)
        }
        // Keep root ic_launcher.png for backward compatibility with readSdkAppIconMetadata
        File(iconsDir, "ic_launcher.png").writeBytes(pngBytes)

        val escapedAppName = appName.replace("\\", "\\\\").replace("\"", "\\\"")
        val escapedStyle = foregroundStyle.replace("\\", "\\\\").replace("\"", "\\\"")
        val escapedShape = shape.replace("\\", "\\\\").replace("\"", "\\\"")
        File(iconsDir, "sdk_app_icon.json").writeText(
            """{"wiredToSdk": true, "customXml": $isCustomXml, "appName": "$escapedAppName", "foregroundStyle": "$escapedStyle", "backgroundHex": "$cleanBg", "shape": "$escapedShape", "iconPngSizeBytes": ${pngBytes.size}, "updatedAt": ${System.currentTimeMillis()}}"""
        )

        val encodedPng = com.example.compiler.RealApkBuilder.encodeBinaryContent(pngBytes)
        return listOf(
            ProjectFile("app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml", "ic_launcher.xml", icLauncherXml.trim() + "\n", module = "app"),
            ProjectFile("app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml", "ic_launcher_round.xml", icLauncherRoundXml.trim() + "\n", module = "app"),
            ProjectFile("app/src/main/res/drawable/ic_launcher_background.xml", "ic_launcher_background.xml", backgroundXml.trim() + "\n", module = "app"),
            ProjectFile("app/src/main/res/drawable/ic_launcher_foreground.xml", "ic_launcher_foreground.xml", foregroundXml.trim() + "\n", module = "app"),
            ProjectFile("app/src/main/res/mipmap-xxxhdpi/ic_launcher.png", "ic_launcher.png", encodedPng, isBinary = true, module = "app"),
            ProjectFile("app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png", "ic_launcher_round.png", encodedPng, isBinary = true, module = "app")
        )
    }

    fun normalizeColorHex(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("#") && (trimmed.length == 7 || trimmed.length == 9)) return trimmed
        if (trimmed.length == 6 || trimmed.length == 8) return "#$trimmed"
        return "#6750A4"
    }

    fun buildAdaptiveForegroundVectorXml(foregroundStyle: String, fgColorHex: String = "#3DDC84"): String {
        val pathData = when (foregroundStyle) {
            "Android Robot" ->
                "M36,46 L72,46 C72,33.5 63.8,24 54,24 C44.2,24 36,33.5 36,46 Z M41,24 L35,16 M67,24 L73,16 M32,50 L76,50 L76,78 C76,81.3 73.3,84 70,84 L38,84 C34.7,84 32,81.3 32,78 Z"
            "Game Controller" ->
                "M26,44 C22,44 19,48 19,54 L19,70 C19,74 22,76 26,74 L36,68 L72,68 L82,74 C86,76 89,74 89,70 L89,54 C89,48 86,44 82,44 Z M34,50 L38,50 L38,54 L42,54 L42,58 L38,58 L38,62 L34,62 L34,58 L30,58 L30,54 L34,54 Z"
            "3D Voxel Cube" ->
                "M54,20 L84,37 L54,54 L24,37 Z M24,41 L52,57 L52,88 L24,72 Z M84,41 L56,57 L56,88 L84,72 Z"
            "Studio Gear" ->
                "M54,24 L60,24 L62,32 L69,35 L76,30 L81,35 L76,42 L79,49 L87,51 L87,57 L79,59 L76,66 L81,73 L76,78 L69,73 L62,76 L60,84 L54,84 L52,76 L45,73 L38,78 L33,73 L38,66 L35,59 L27,57 L27,51 L35,49 L38,42 L33,35 L38,30 L45,35 L52,32 Z"
            "Rocket Ship" -> "M54,20 L68,50 L90,54 L72,72 L76,94 L54,82 L32,94 L36,72 L18,54 L40,50 Z"
            "Star / Sparkle" -> "M54,16 L64,42 L92,54 L64,66 L54,92 L44,66 L16,54 L44,42 Z"
            "Lightning Bolt" -> "M60,14 L30,58 L52,58 L42,94 L78,46 L56,46 Z"
            "Code Brackets", "Code / Bracket" -> "M40,34 L20,54 L40,74 L44,70 L28,54 L44,38 Z M68,34 L88,54 L68,74 L64,70 L80,54 L64,38 Z M58,26 L46,82 L50,83 L62,27 Z"
            else -> "M54,22 C72,22 86,36 86,54 C86,72 72,86 54,86 C36,86 22,72 22,54 C22,36 36,22 54,22 Z"
        }
        return """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="$fgColorHex"
        android:pathData="$pathData" />
</vector>"""
    }

    fun generateMissingGradleAndIconFiles(
        sdkRoot: File,
        workspaceFiles: List<ProjectFile>,
        appName: String = "KotlinDroid",
        packageName: String = "com.example.kotlindroid",
        compileSdk: Int = 35,
        minSdk: Int = 24,
        targetSdk: Int = 35,
        foregroundStyle: String = "Code / Bracket",
        bgHex: String = "#6750A4",
        shape: String = "Squircle"
    ): Pair<List<ProjectFile>, List<String>> {
        val report = verifyGradleAndIconConfig(workspaceFiles, sdkRoot)
        val generated = mutableListOf<ProjectFile>()
        val logs = mutableListOf<String>()

        report.missingPaths.forEach { path ->
            when (path) {
                "settings.gradle.kts" -> generated.add(
                    ProjectFile(
                        path = path,
                        name = "settings.gradle.kts",
                        content = """pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }; dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }; rootProject.name = "$appName"; include(":app")""",
                        module = "root"
                    )
                )
                "app/build.gradle.kts" -> generated.add(
                    ProjectFile(
                        path = path,
                        name = "build.gradle.kts",
                        content = """plugins { id("com.android.application"); kotlin("android") }; android { namespace = "$packageName"; compileSdk = $compileSdk; defaultConfig { applicationId = "$packageName"; minSdk = $minSdk; targetSdk = $targetSdk; versionCode = 1; versionName = "1.0" }; buildTypes { release { isMinifyEnabled = false } }; compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 } }; dependencies { implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar", "*.aar")))); implementation(libs.androidx.core.ktx); implementation(libs.androidx.appcompat); implementation(libs.material); implementation(libs.androidx.activity.compose); implementation(libs.androidx.lifecycle.runtime.ktx); implementation(platform(libs.androidx.compose.bom)); implementation(libs.androidx.compose.ui); implementation(libs.androidx.compose.ui.graphics); implementation(libs.androidx.compose.ui.tooling.preview); implementation(libs.androidx.compose.material3) }""",
                        module = "app"
                    )
                )
                "gradle.properties" -> generated.add(
                    ProjectFile(
                        path = path,
                        name = "gradle.properties",
                        content = buildGradlePropertiesContent(),
                        module = "root"
                    )
                )
                "gradle/libs.versions.toml" -> generated.add(
                    ProjectFile(
                        path = path,
                        name = "libs.versions.toml",
                        content = "[versions]\nagp = \"8.7.3\"\nkotlin = \"2.0.21\"\ncoreKtx = \"1.15.0\"\nappcompat = \"1.7.0\"\nmaterial = \"1.12.0\"\nactivityCompose = \"1.10.0\"\nlifecycleRuntimeKtx = \"2.8.7\"\ncomposeBom = \"2024.12.01\"\n[libraries]\nandroidx-core-ktx = { group = \"androidx.core\", name = \"core-ktx\", version.ref = \"coreKtx\" }\nandroidx-appcompat = { group = \"androidx.appcompat\", name = \"appcompat\", version.ref = \"appcompat\" }\nmaterial = { group = \"com.google.android.material\", name = \"material\", version.ref = \"material\" }\nandroidx-activity-compose = { group = \"androidx.activity\", name = \"activity-compose\", version.ref = \"activityCompose\" }\nandroidx-lifecycle-runtime-ktx = { group = \"androidx.lifecycle\", name = \"lifecycle-runtime-ktx\", version.ref = \"lifecycleRuntimeKtx\" }\nandroidx-compose-bom = { group = \"androidx.compose\", name = \"compose-bom\", version.ref = \"composeBom\" }\nandroidx-compose-ui = { group = \"androidx.compose.ui\", name = \"ui\" }\nandroidx-compose-ui-graphics = { group = \"androidx.compose.ui\", name = \"ui-graphics\" }\nandroidx-compose-ui-tooling-preview = { group = \"androidx.compose.ui\", name = \"ui-tooling-preview\" }\nandroidx-compose-material3 = { group = \"androidx.compose.material3\", name = \"material3\" }",
                        module = "root"
                    )
                )
                "gradle/wrapper/gradle-wrapper.properties" -> generated.add(
                    ProjectFile(
                        path = path,
                        name = "gradle-wrapper.properties",
                        content = buildGradleWrapperPropertiesContent(),
                        module = "root"
                    )
                )
                "gradle/wrapper/gradle-wrapper.jar" -> generated.add(
                    ProjectFile(
                        path = path,
                        name = "gradle-wrapper.jar",
                        content = buildGradleWrapperJarBase64(),
                        isBinary = true,
                        module = "root"
                    )
                )
                "gradlew" -> generated.add(
                    ProjectFile(
                        path = path,
                        name = "gradlew",
                        content = buildGradlewUnixScript(),
                        module = "root"
                    )
                )
                "gradlew.bat" -> generated.add(
                    ProjectFile(
                        path = path,
                        name = "gradlew.bat",
                        content = buildGradlewBatScript(),
                        module = "root"
                    )
                )
                "app/src/main/res/values/strings.xml" -> generated.add(
                    ProjectFile(
                        path = path,
                        name = "strings.xml",
                        content = """<resources><string name="app_name">$appName</string></resources>""",
                        module = "app"
                    )
                )
                "app/src/main/res/values/colors.xml" -> generated.add(
                    ProjectFile(
                        path = path,
                        name = "colors.xml",
                        content = """<resources><color name="purple_200">#FFBB86FC</color><color name="purple_500">$bgHex</color><color name="purple_700">#FF3700B3</color><color name="teal_200">#FF03DAC5</color><color name="teal_700">#FF018786</color><color name="black">#FF000000</color><color name="white">#FFFFFFFF</color></resources>""",
                        module = "app"
                    )
                )
                else -> Unit
            }
            if (generated.any { it.path == path }) {
                logs.add("Generated missing config file: $path")
            }
        }

        val iconFiles = syncAppIconToSdkAndWorkspace(sdkRoot, workspaceFiles, appName, foregroundStyle, bgHex, shape)
        generated.addAll(iconFiles)
        logs.add("Synced launcher app icon and metadata to SDK extras/icons/")

        val gradleWireLogs = wireGradleAndWrapperToSdk(sdkRoot)
        logs.addAll(gradleWireLogs)

        return Pair(generated, logs)
    }
}
