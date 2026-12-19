package com.example.data.repository

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.data.model.ModuleType
import com.example.data.model.ProjectFile
import com.example.data.model.ProjectModule
import org.json.JSONArray
import org.json.JSONObject
import java.io.*
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class SaveProjectResult(
    val isSuccess: Boolean,
    val fileName: String,
    val filePath: String?,
    val contentUri: Uri?,
    val sizeBytes: Long,
    val formattedSize: String,
    val fileCount: Int,
    val errorMessage: String? = null
)

data class RequiredModuleInfo(
    val id: String,
    val name: String,
    val type: ModuleType,
    val version: String,
    val description: String,
    val requiredByFiles: List<String>,
    val compilationError: String,
    val isInstalled: Boolean,
    val isEnabled: Boolean
)

data class LanguageBreakdown(
    val language: String,
    val fileCount: Int,
    val byteCount: Long,
    val percent: Int
)

data class ProjectAnalysisResult(
    val projectName: String,
    val extractedFiles: List<ProjectFile>,
    val formatCounts: Map<String, Int>,
    val detectedModules: List<RequiredModuleInfo>,
    val missingModules: List<RequiredModuleInfo>,
    val totalSizeBytes: Long,
    val formattedSize: String,
    val isReadyToCompile: Boolean,
    val logs: List<String>,
    val projectStructure: String = "Standalone Source Project",
    val primaryLanguage: String = "Kotlin",
    val languageStats: List<LanguageBreakdown> = emptyList(),
    val structureHighlights: List<String> = emptyList()
)

object ProjectArchiveManager {

    /**
     * Packages the entire project (source code, XML, drawables, images, config, modules)
     * into a standard ZIP archive and saves it directly to the user's public Downloads directory.
     * 100% Offline, Scoped Storage compliant.
     */
    fun saveProjectToDownloads(
        context: Context,
        projectName: String,
        files: List<ProjectFile>,
        modules: List<ProjectModule>
    ): SaveProjectResult {
        val cleanName = projectName.trim().ifBlank { "KotlinDroid_Project" }
            .replace("[^a-zA-Z0-9_-]".toRegex(), "_")
        val fileName = "${cleanName}.zip"

        try {
            // Step 1: Compress all files and project metadata into a temporary ZIP
            val tempZip = File(context.cacheDir, fileName)
            FileOutputStream(tempZip).use { fos ->
                ZipOutputStream(BufferedOutputStream(fos)).use { zos ->
                    // 1. Write Project Manifest JSON
                    val manifestJson = JSONObject().apply {
                        put("projectName", projectName)
                        put("version", "1.0")
                        put("exportedAt", System.currentTimeMillis())
                        put("generator", "KotlinDroid Studio (100% Offline)")
                        val modsArray = JSONArray()
                        modules.forEach { mod ->
                            modsArray.put(JSONObject().apply {
                                put("id", mod.id)
                                put("name", mod.name)
                                put("type", mod.type.name)
                                put("version", mod.version)
                                put("isEnabled", mod.isEnabled)
                            })
                        }
                        put("modules", modsArray)
                    }
                    val manifestBytes = manifestJson.toString(2).toByteArray(Charsets.UTF_8)
                    zos.putNextEntry(ZipEntry("kotlindroid_project.json"))
                    zos.write(manifestBytes)
                    zos.closeEntry()

                    // 2. Write all project files (text & binary PNG/JPEG)
                    val writtenEntries = HashSet<String>().apply { add("kotlindroid_project.json") }
                    files.forEach { file ->
                        val entryPath = file.path.replace('\\', '/').trimStart('/')
                        if (entryPath.isBlank() || entryPath.endsWith("/") ||
                            entryPath.split('/').any { it == ".." } ||
                            !writtenEntries.add(entryPath)
                        ) {
                            return@forEach
                        }
                        zos.putNextEntry(ZipEntry(entryPath))
                        if (file.isBinary) {
                            try {
                                val cleanB64 = if (file.content.contains(",")) file.content.substringAfter(",") else file.content
                                val bytes = Base64.decode(cleanB64, Base64.DEFAULT)
                                zos.write(bytes)
                            } catch (_: Throwable) {
                                zos.write(file.content.toByteArray(Charsets.UTF_8))
                            }
                        } else {
                            zos.write(file.content.toByteArray(Charsets.UTF_8))
                        }
                        zos.closeEntry()
                    }
                }
            }

            val totalBytes = tempZip.length()
            val mb = totalBytes.toDouble() / (1024.0 * 1024.0)
            val formattedSize = if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb) else "${totalBytes / 1024} KB"

            // Step 2: Save to device's public Downloads directory
            var savedPath: String? = null
            var contentUri: Uri? = null

            try {
                contentUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tempZip)
            } catch (_: Throwable) {}

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/zip")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }

                val downloadUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                    ?: throw IOException("MediaStore failed to create download entry for $fileName")
                try {
                    val outStream = resolver.openOutputStream(downloadUri)
                        ?: throw IOException("MediaStore returned null output stream")
                    outStream.use { os ->
                        FileInputStream(tempZip).use { fis ->
                            fis.copyTo(os)
                        }
                    }
                    contentValues.clear()
                    contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(downloadUri, contentValues, null, null)
                    savedPath = "/storage/emulated/0/Download/$fileName"
                    contentUri = downloadUri
                } catch (writeEx: Exception) {
                    try {
                        resolver.delete(downloadUri, null, null)
                    } catch (_: Throwable) {}
                    throw writeEx
                }
            } else {
                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!downloadsDir.exists()) downloadsDir.mkdirs()
                val targetFile = File(downloadsDir, fileName)
                FileOutputStream(targetFile).use { fos ->
                    FileInputStream(tempZip).use { fis ->
                        fis.copyTo(fos)
                    }
                }
                savedPath = targetFile.absolutePath
            }

            return SaveProjectResult(
                isSuccess = true,
                fileName = fileName,
                filePath = savedPath ?: "/storage/emulated/0/Download/$fileName",
                contentUri = contentUri,
                sizeBytes = totalBytes,
                formattedSize = formattedSize,
                fileCount = files.size
            )
        } catch (e: Exception) {
            // Fallback: save to app external downloads
            return try {
                val fallbackDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
                val fallbackFile = File(fallbackDir, fileName)
                val tempZip = File(context.cacheDir, fileName)
                if (!tempZip.exists() || tempZip.length() == 0L) {
                    throw e
                }
                tempZip.copyTo(fallbackFile, overwrite = true)
                val size = fallbackFile.length()
                if (size == 0L) {
                    throw e
                }
                val mb = size.toDouble() / (1024.0 * 1024.0)
                val formattedSize = if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb) else "${size / 1024} KB"
                val uri = try {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", fallbackFile)
                } catch (_: Throwable) { null }

                SaveProjectResult(
                    isSuccess = true,
                    fileName = fileName,
                    filePath = fallbackFile.absolutePath,
                    contentUri = uri,
                    sizeBytes = size,
                    formattedSize = formattedSize,
                    fileCount = files.size
                )
            } catch (fallbackEx: Exception) {
                SaveProjectResult(
                    isSuccess = false,
                    fileName = fileName,
                    filePath = null,
                    contentUri = null,
                    sizeBytes = 0,
                    formattedSize = "0 KB",
                    fileCount = 0,
                    errorMessage = e.message ?: fallbackEx.message
                )
            }
        }
    }

    /**
     * Unzips and deep-analyzes an imported project archive.
     * Categorizes file formats (Kotlin, Java, Rust, C++, Images, XML, Gradle),
     * analyzes source code imports, and detects missing modules that would cause compilation errors.
     */
    fun analyzeProjectArchive(
        archiveName: String,
        inputStream: InputStream,
        currentInstalledModules: List<ProjectModule>
    ): ProjectAnalysisResult {
        val logs = mutableListOf<String>()
        val extractedFiles = mutableListOf<ProjectFile>()
        val formatCounts = mutableMapOf<String, Int>()
        var totalBytes = 0L

        logs.add("Analyzing archive format: $archiveName")

        ZipInputStream(BufferedInputStream(inputStream)).use { zipIn ->
            var entry = zipIn.nextEntry
            val buffer = ByteArray(4096)

            val maxTotalBytes = 64L * 1024L * 1024L
            var hitSizeLimit = false

            while (entry != null) {
                val entryName = entry.name.replace('\\', '/').trimStart('/')
                val isSafeEntry = entryName.isNotBlank() &&
                    !entryName.endsWith("/") &&
                    entryName.split('/').none { it == ".." }
                if (!entry.isDirectory && isSafeEntry && !entryName.startsWith("__MACOSX") && !entryName.endsWith(".DS_Store")) {
                    val bos = ByteArrayOutputStream()
                    var read: Int
                    while (zipIn.read(buffer).also { read = it } != -1) {
                        if (totalBytes + read > maxTotalBytes) {
                            hitSizeLimit = true
                            break
                        }
                        bos.write(buffer, 0, read)
                        totalBytes += read
                    }
                    if (hitSizeLimit) {
                        logs.add("[WARN] Archive exceeded 64 MB extraction limit; stopped reading remaining entries.")
                        zipIn.closeEntry()
                        break
                    }
                    val rawBytes = bos.toByteArray()
                    val ext = entryName.substringAfterLast('.', "").lowercase()

                    val isImage = ext in listOf("png", "jpg", "jpeg", "webp", "gif")
                    val isBinary = isImage || ext in listOf("so", "jar", "aar", "dex", "class")

                    val content = if (isImage) {
                        Base64.encodeToString(rawBytes, Base64.NO_WRAP)
                    } else if (isBinary) {
                        "[Binary file: ${rawBytes.size} bytes]"
                    } else {
                        try {
                            String(rawBytes, Charsets.UTF_8)
                        } catch (_: Throwable) {
                            "[Binary content]"
                        }
                    }

                    val formatCategory = when (ext) {
                        "kt", "kts" -> "Kotlin Source"
                        "java" -> "Java Source"
                        "rs" -> "Rust Source"
                        "cpp", "c", "cc", "h", "hpp" -> "C++ Native"
                        "xml" -> "XML Layout/Resource"
                        "png" -> "PNG Photo/Drawable"
                        "jpg", "jpeg" -> "JPEG Photo/Drawable"
                        "webp" -> "WebP Image"
                        "gradle" -> "Gradle Build"
                        "json" -> "JSON Data"
                        "toml" -> "TOML Config"
                        else -> "Other (${ext.uppercase()})"
                    }
                    formatCounts[formatCategory] = (formatCounts[formatCategory] ?: 0) + 1

                    extractedFiles.add(
                        ProjectFile(
                            path = entryName,
                            name = entryName.substringAfterLast('/'),
                            content = content,
                            isFolder = false,
                            module = if (entryName.startsWith("app/")) "app" else "core",
                            isBinary = isBinary,
                            isDirty = false
                        )
                    )
                } else if (!entry.isDirectory && !isSafeEntry && entryName.isNotBlank()) {
                    logs.add("[WARN] Skipped unsafe archive entry path: ${entry.name}")
                }
                zipIn.closeEntry()
                entry = zipIn.nextEntry
            }
        }

        val normalized = normalizeRootWrapper(extractedFiles)
        return analyzeFilesInternal(
            projectName = archiveName.substringBeforeLast('.'),
            files = normalized,
            currentInstalledModules = currentInstalledModules,
            totalBytes = totalBytes,
            initialLogs = logs
        )
    }

    /**
     * Analyzes an external project folder picked via SAF or local directory scan:
     * detects project architecture, programming language distribution, entry points, and missing libraries.
     */
    fun analyzeProjectFolder(
        folderName: String,
        rawFiles: List<ProjectFile>,
        currentInstalledModules: List<ProjectModule>,
        totalSizeBytes: Long = rawFiles.sumOf { it.content.length.toLong() }
    ): ProjectAnalysisResult {
        val normalized = normalizeRootWrapper(rawFiles)
        return analyzeFilesInternal(
            projectName = folderName.ifBlank { "ExternalProject" },
            files = normalized,
            currentInstalledModules = currentInstalledModules,
            totalBytes = totalSizeBytes,
            initialLogs = listOf("Scanned folder: $folderName (${normalized.size} file(s))")
        )
    }

    private fun normalizeRootWrapper(files: List<ProjectFile>): List<ProjectFile> {
        if (files.isEmpty()) return files
        val firstSegments = files.mapNotNull { file ->
            val clean = file.path.trimStart('/')
            if ('/' in clean) clean.substringBefore('/') else null
        }.toSet()
        val hasRootFiles = files.any { '/' !in it.path.trimStart('/') }
        if (!hasRootFiles && firstSegments.size == 1) {
            val wrapper = firstSegments.first()
            if (wrapper !in setOf("app", "src", "modules", "gradle", "res")) {
                val stripped = files.map { f ->
                    val newPath = f.path.trimStart('/').removePrefix("$wrapper/")
                    f.copy(
                        path = newPath,
                        module = if (newPath.startsWith("app/")) "app" else if (newPath.startsWith("modules/")) "modules" else "core"
                    )
                }
                val looksLikeRoot = stripped.any {
                    it.path == "settings.gradle.kts" || it.path == "settings.gradle" ||
                        it.path == "CMakeLists.txt" || it.path == "Cargo.toml" ||
                        it.path.startsWith("app/") || it.path.startsWith("src/")
                }
                if (looksLikeRoot) return stripped
            }
        }
        return files
    }

    private fun analyzeFilesInternal(
        projectName: String,
        files: List<ProjectFile>,
        currentInstalledModules: List<ProjectModule>,
        totalBytes: Long,
        initialLogs: List<String>
    ): ProjectAnalysisResult {
        val logs = initialLogs.toMutableList()
        val formatCounts = linkedMapOf<String, Int>()
        val langStatsMap = linkedMapOf<String, Pair<Int, Long>>()

        files.forEach { file ->
            val ext = file.name.substringAfterLast('.', "").lowercase()
            val formatCategory = when (ext) {
                "kt", "kts" -> if (file.name.contains("gradle")) "Gradle Kotlin DSL" else "Kotlin Source"
                "java" -> "Java Source"
                "rs" -> "Rust Source"
                "cpp", "c", "cc", "h", "hpp" -> "C/C++ Native"
                "xml" -> "XML Layout/Resource"
                "png" -> "PNG Photo/Drawable"
                "jpg", "jpeg" -> "JPEG Photo/Drawable"
                "webp" -> "WebP Image"
                "glsl", "vert", "frag" -> "GLSL Shader"
                "gradle" -> "Gradle Build"
                "json" -> "JSON Data"
                "toml" -> "TOML Config"
                "aar", "jar", "so" -> "Binary Library (.${ext})"
                else -> "Other (${ext.ifBlank { "FILE" }.uppercase()})"
            }
            formatCounts[formatCategory] = (formatCounts[formatCategory] ?: 0) + 1

            val langGroup = when {
                file.name == "build.gradle.kts" || file.name == "settings.gradle.kts" ||
                    ext in setOf("gradle", "toml", "properties") -> "Gradle / Config"
                file.name == "CMakeLists.txt" || ext in setOf("cpp", "c", "cc", "cxx", "h", "hpp") -> "C / C++"
                ext == "kt" || ext == "kts" -> "Kotlin"
                ext == "java" -> "Java"
                ext == "rs" || file.name == "Cargo.toml" -> "Rust"
                ext == "xml" -> "XML"
                ext in setOf("glsl", "vert", "frag") -> "GLSL Shader"
                else -> null
            }
            if (langGroup != null) {
                val byteWeight = file.content.length.toLong().coerceAtLeast(32L)
                val prev = langStatsMap[langGroup] ?: (0 to 0L)
                langStatsMap[langGroup] = (prev.first + 1) to (prev.second + byteWeight)
            }
        }

        val totalLangBytes = langStatsMap.values.sumOf { it.second }.coerceAtLeast(1L)
        val languageStats = langStatsMap.entries
            .sortedWith(compareByDescending<Map.Entry<String, Pair<Int, Long>>> { it.value.first }.thenByDescending { it.value.second })
            .map { (lang, pair) ->
                val pct = ((pair.second * 100.0) / totalLangBytes).toInt().coerceIn(1, 100)
                LanguageBreakdown(
                    language = lang,
                    fileCount = pair.first,
                    byteCount = pair.second,
                    percent = pct
                )
            }

        val codeLangPriority = listOf("Kotlin", "Java", "C / C++", "Rust", "GLSL Shader", "XML", "Gradle / Config")
        val primaryLanguage = languageStats
            .filter { it.language in codeLangPriority }
            .maxWithOrNull(compareBy<LanguageBreakdown> {
                if (it.language in listOf("Kotlin", "Java", "C / C++", "Rust")) 1 else 0
            }.thenBy { it.fileCount }.thenBy { it.byteCount })
            ?.language ?: "Kotlin"

        val hasSettingsGradle = files.any { it.name == "settings.gradle.kts" || it.name == "settings.gradle" }
        val hasAppGradle = files.any { it.path.contains("app/build.gradle") || it.name == "build.gradle.kts" || it.name == "build.gradle" }
        val hasManifest = files.any { it.name == "AndroidManifest.xml" }
        val hasCmakeOrCpp = files.any { it.name == "CMakeLists.txt" || it.name.endsWith(".cpp") || it.name.endsWith(".c") }
        val hasCargoOrRust = files.any { it.name == "Cargo.toml" || it.name.endsWith(".rs") }
        val hasMultipleModules = files.any { it.path.startsWith("modules/") } ||
            files.count { it.name == "build.gradle.kts" || it.name == "build.gradle" } >= 3

        val projectStructure = when {
            hasMultipleModules && hasSettingsGradle -> "Multi-Module Android Gradle Project"
            hasAppGradle && hasCmakeOrCpp && hasManifest -> "Android NDK + C++ Hybrid App"
            hasAppGradle && hasCargoOrRust && hasManifest -> "Android Rust FFI + Gradle App"
            hasAppGradle || (hasSettingsGradle && hasManifest) -> "Standard Android Gradle App"
            hasCmakeOrCpp -> "C++ / CMake Native Project"
            hasCargoOrRust -> "Rust Cargo Crate"
            hasManifest -> "Android Source Workspace"
            else -> "Standalone Multi-File Source Folder"
        }

        val structureHighlights = buildList {
            if (hasSettingsGradle) add("Gradle build system detected (settings.gradle)")
            if (hasManifest) add("AndroidManifest.xml entry point present")
            if (hasCmakeOrCpp) add("Native C/C++ or CMakeLists.txt build targets")
            if (hasCargoOrRust) add("Rust Cargo.toml / FFI source crate")
            if (files.any { it.content.contains("androidx.compose") || it.content.contains("@Composable") }) {
                add("Jetpack Compose declarative UI detected")
            }
            if (files.any { it.name.endsWith(".aar") || it.name.endsWith(".jar") }) {
                add("Bundled local .aar/.jar libraries detected")
            }
            if (isEmpty()) add("Plain source directory without Gradle wrapper")
        }

        // ==========================================
        // Missing Module & Dependency Analysis
        // ==========================================
        val allRequiredModules = mutableListOf<RequiredModuleInfo>()
        val installedIds = currentInstalledModules.filter { it.isEnabled }.map { it.id }.toSet()

        val composeFiles = files.filter { it.content.contains("androidx.compose") || it.content.contains("@Composable") }
        if (composeFiles.isNotEmpty()) {
            val isInstalled = installedIds.contains("mod_compose") || installedIds.contains("mod_androidx_compose")
            allRequiredModules.add(
                RequiredModuleInfo(
                    id = "mod_compose",
                    name = "androidx.compose:compose-bom:2024.09.00",
                    type = ModuleType.ANDROID_LIBRARY,
                    version = "2024.09.00",
                    description = "Jetpack Compose Modern Declarative UI Framework",
                    requiredByFiles = composeFiles.map { it.name }.take(3),
                    compilationError = "Unresolved reference: androidx.compose.* (Cannot resolve Compose UI)",
                    isInstalled = isInstalled,
                    isEnabled = isInstalled
                )
            )
        }

        val voxelFiles = files.filter { it.content.contains("Voxel3DEngine") || it.content.contains("com.example.voxel") }
        if (voxelFiles.isNotEmpty()) {
            val isInstalled = installedIds.contains("mod_voxel_engine")
            allRequiredModules.add(
                RequiredModuleInfo(
                    id = "mod_voxel_engine",
                    name = "com.kotlindroid:voxel-3d-engine:1.2.0",
                    type = ModuleType.VOXEL_3D_GAME,
                    version = "1.2.0",
                    description = "Offline 3D Voxel Engine with SIMD greedy meshing and physics",
                    requiredByFiles = voxelFiles.map { it.name }.take(3),
                    compilationError = "Unresolved reference: Voxel3DEngine (Cannot compile 3D voxel game)",
                    isInstalled = isInstalled,
                    isEnabled = isInstalled
                )
            )
        }

        val nativeFiles = files.filter {
            it.content.contains("NativeBridge") || it.name.endsWith(".cpp") || it.name.endsWith(".rs") || it.content.contains("RustBridge")
        }
        if (nativeFiles.isNotEmpty()) {
            val isInstalled = installedIds.contains("mod_native_bridge")
            allRequiredModules.add(
                RequiredModuleInfo(
                    id = "mod_native_bridge",
                    name = "com.kotlindroid:native-bridge-simd:2.0.0",
                    type = ModuleType.CPP_NDK,
                    version = "2.0.0",
                    description = "C++20 & Cargo NDK SIMD Cross-Compiled Native Bridge",
                    requiredByFiles = nativeFiles.map { it.name }.take(3),
                    compilationError = "Unresolved reference: NativeBridge / Missing NDK headers",
                    isInstalled = isInstalled,
                    isEnabled = isInstalled
                )
            )
        }

        val coroutineFiles = files.filter { it.content.contains("kotlinx.coroutines") }
        if (coroutineFiles.isNotEmpty()) {
            val isInstalled = installedIds.contains("mod_kotlinx_coroutines")
            allRequiredModules.add(
                RequiredModuleInfo(
                    id = "mod_kotlinx_coroutines",
                    name = "org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2",
                    type = ModuleType.JAVA_KOTLIN_LIB,
                    version = "1.10.2",
                    description = "Asynchronous concurrency and reactive StateFlow primitives",
                    requiredByFiles = coroutineFiles.map { it.name }.take(3),
                    compilationError = "Unresolved reference: kotlinx.coroutines.*",
                    isInstalled = isInstalled,
                    isEnabled = isInstalled
                )
            )
        }

        val roomFiles = files.filter { it.content.contains("androidx.room") }
        if (roomFiles.isNotEmpty()) {
            val isInstalled = installedIds.contains("mod_room_db")
            allRequiredModules.add(
                RequiredModuleInfo(
                    id = "mod_room_db",
                    name = "androidx.room:room-ktx:2.7.0",
                    type = ModuleType.ANDROID_LIBRARY,
                    version = "2.7.0",
                    description = "Robust on-device SQLite database abstraction layer",
                    requiredByFiles = roomFiles.map { it.name }.take(3),
                    compilationError = "Unresolved reference: androidx.room.*",
                    isInstalled = isInstalled,
                    isEnabled = isInstalled
                )
            )
        }

        val imageFiles = files.filter { it.isBinary || it.content.contains("BitmapFactory") || it.content.contains("painterResource") }
        if (imageFiles.isNotEmpty()) {
            val isInstalled = installedIds.contains("mod_photo_kit")
            allRequiredModules.add(
                RequiredModuleInfo(
                    id = "mod_photo_kit",
                    name = "com.kotlindroid:photo-drawable-kit:1.0.0",
                    type = ModuleType.ANDROID_LIBRARY,
                    version = "1.0.0",
                    description = "Offline PNG & JPEG Photo Decoder, Canvas Painter, and Asset Manager",
                    requiredByFiles = imageFiles.map { it.name }.take(3),
                    compilationError = "Unresolved reference: PhotoDrawableKit",
                    isInstalled = isInstalled,
                    isEnabled = isInstalled
                )
            )
        }

        val missingModules = allRequiredModules.filter { !it.isInstalled }
        val isReadyToCompile = missingModules.isEmpty()

        val mb = totalBytes.toDouble() / (1024.0 * 1024.0)
        val formattedSize = if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb) else "${totalBytes / 1024} KB"

        logs.add("Structure: $projectStructure • Primary Language: $primaryLanguage")
        logs.add("Indexed ${files.size} files ($formattedSize)")
        if (missingModules.isNotEmpty()) {
            logs.add("[WARN] Found ${missingModules.size} missing modules required for compilation.")
        } else {
            logs.add("[OK] All required modules are available and ready to compile.")
        }

        return ProjectAnalysisResult(
            projectName = projectName,
            extractedFiles = files,
            formatCounts = formatCounts,
            detectedModules = allRequiredModules,
            missingModules = missingModules,
            totalSizeBytes = totalBytes,
            formattedSize = formattedSize,
            isReadyToCompile = isReadyToCompile,
            logs = logs,
            projectStructure = projectStructure,
            primaryLanguage = primaryLanguage,
            languageStats = languageStats,
            structureHighlights = structureHighlights
        )
    }

    /**
     * Returns an offline definition of a missing module so it can be installed with 1 tap.
     */
    fun createOfflineModuleDefinition(moduleId: String): ProjectModule {
        return when (moduleId) {
            "mod_compose" -> ProjectModule(
                id = "mod_compose",
                name = "androidx.compose:compose-bom:2024.09.00",
                type = ModuleType.ANDROID_LIBRARY,
                version = "2024.09.00",
                description = "Jetpack Compose Modern Declarative UI Framework",
                isPreinstalled = true,
                isEnabled = true,
                sourceFormat = ".aar",
                sizeBytes = 2450000
            )
            "mod_voxel_engine" -> ProjectModule(
                id = "mod_voxel_engine",
                name = "com.kotlindroid:voxel-3d-engine:1.2.0",
                type = ModuleType.VOXEL_3D_GAME,
                version = "1.2.0",
                description = "Offline 3D Voxel Engine with SIMD greedy meshing and physics",
                isPreinstalled = true,
                isEnabled = true,
                sourceFormat = ".jar",
                sizeBytes = 890000
            )
            "mod_native_bridge" -> ProjectModule(
                id = "mod_native_bridge",
                name = "com.kotlindroid:native-bridge-simd:2.0.0",
                type = ModuleType.CPP_NDK,
                version = "2.0.0",
                description = "C++20 & Cargo NDK SIMD Cross-Compiled Native Bridge",
                isPreinstalled = true,
                isEnabled = true,
                sourceFormat = "c++",
                sizeBytes = 1250000
            )
            "mod_kotlinx_coroutines" -> ProjectModule(
                id = "mod_kotlinx_coroutines",
                name = "org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2",
                type = ModuleType.JAVA_KOTLIN_LIB,
                version = "1.10.2",
                description = "Asynchronous concurrency and reactive StateFlow primitives",
                isPreinstalled = true,
                isEnabled = true,
                sourceFormat = ".jar",
                sizeBytes = 1650000
            )
            "mod_room_db" -> ProjectModule(
                id = "mod_room_db",
                name = "androidx.room:room-ktx:2.7.0",
                type = ModuleType.ANDROID_LIBRARY,
                version = "2.7.0",
                description = "Robust on-device SQLite database abstraction layer",
                isPreinstalled = true,
                isEnabled = true,
                sourceFormat = ".aar",
                sizeBytes = 1820000
            )
            "mod_photo_kit" -> ProjectModule(
                id = "mod_photo_kit",
                name = "com.kotlindroid:photo-drawable-kit:1.0.0",
                type = ModuleType.ANDROID_LIBRARY,
                version = "1.0.0",
                description = "Offline PNG & JPEG Photo Decoder, Canvas Painter, and Asset Manager",
                isPreinstalled = true,
                isEnabled = true,
                sourceFormat = ".aar",
                sizeBytes = 750000
            )
            else -> ProjectModule(
                id = moduleId,
                name = moduleId,
                type = ModuleType.ANDROID_LIBRARY,
                version = "1.0.0",
                description = "Offline Imported Module",
                isPreinstalled = false,
                isEnabled = true,
                sourceFormat = ".jar",
                sizeBytes = 500000
            )
        }
    }
}
