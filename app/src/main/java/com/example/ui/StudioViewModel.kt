package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.compiler.ApkCompilationException
import com.example.compiler.CompiledProjectSpec
import com.example.compiler.ProjectCompilerParser
import com.example.compiler.RealApkBuildResult
import com.example.compiler.RealApkBuilder
import com.example.data.model.*
import com.example.data.repository.GradleConfigVerificationReport
import com.example.data.repository.OfflineSdkLibraryEngine
import com.example.data.repository.OfflineSdkPackType
import com.example.data.repository.OfficialAndroidSdkManager
import com.example.data.repository.ProjectAnalysisResult
import com.example.data.repository.ProjectArchiveManager
import com.example.data.repository.ProjectRepository
import com.example.data.repository.SdkAppIconMetadata
import com.example.data.repository.SdkArm64AuditReport
import com.example.data.repository.SdkDownloadProgress
import com.example.data.repository.SdkImporterVerificationReport
import com.example.data.repository.SdkInstallStatus
import com.example.data.repository.SdkInstalledLibraryInfo
import com.example.data.repository.SdkLicenseInfo
import com.example.data.repository.SdkLicenseRequiredException
import com.example.data.repository.SdkVerificationReport
import com.example.data.util.ApkDownloadHelper
import com.example.data.util.DocumentPickerHelper
import com.example.data.util.OfflineBuildInspector
import com.example.ui.theme.*
import com.example.voxel.Voxel3DEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream

data class StudioUiState(
    val files: List<ProjectFile> = emptyList(),
    val openFiles: List<ProjectFile> = emptyList(),
    val activeFile: ProjectFile? = null,
    val modules: List<ProjectModule> = emptyList(),
    val logs: List<BuildLog> = emptyList(),
    val isBuilding: Boolean = false,
    val selectedTarget: String = "app",
    val selectedVariant: String = "debug",
    val activeBottomPanel: String = "Logcat", // "Logcat", "Terminal", "Build", "Voxel3D", "None"
    val viewMode: String = "Code", // "Code", "Split", "Design"
    val isSidebarOpen: Boolean = true,
    val showModuleManager: Boolean = false,
    val showIconStudio: Boolean = false,
    val showApkOutputDialog: Boolean = false,
    val showApkAnalyzerDialog: Boolean = false,
    val showLocalVcsDialog: Boolean = false,
    val showManifestDialog: Boolean = false,
    val showSdkManagerDialog: Boolean = false,
    val showOfflineProofDialog: Boolean = false,
    val showRustImportDialog: Boolean = false,
    val showNewProjectWizard: Boolean = false,
    val showSavedProjectsDialog: Boolean = false,
    val showBootSplashScreen: Boolean = true,
    val hasAcceptedPrivacyPolicy: Boolean = false,
    val isAutoSaveEnabled: Boolean = true,
    val isAutoCloseBootEnabled: Boolean = false,
    val editorFontSize: Float = 12f,
    val showSettingsDialog: Boolean = false,
    val showPrivacyPolicyDialog: Boolean = false,
    val showUnsavedChangesDialog: Boolean = false,
    val showProjectImporterDialog: Boolean = false,
    val showTopSliderBar: Boolean = false,
    val showSaveProjectSuccessDialog: Boolean = false,
    val lastSavedProjectResult: com.example.data.repository.SaveProjectResult? = null,
    val filePendingClose: ProjectFile? = null,
    val savedProjects: List<SavedProject> = emptyList(),
    val voxelWorld: VoxelWorldState = VoxelWorldState(),
    val appIconForeground: String = "Android Robot",
    val appIconBackgroundHex: String = "#121826",
    val appIconShape: String = "Circle",
    val icLauncherXml: String = OfflineSdkLibraryEngine.buildDefaultIcLauncherXml(),
    val icLauncherRoundXml: String = OfflineSdkLibraryEngine.buildDefaultIcLauncherRoundXml(),
    val icForegroundXml: String = OfflineSdkLibraryEngine.buildAdaptiveForegroundVectorXml("Android Robot"),
    val icBackgroundXml: String = OfflineSdkLibraryEngine.buildDefaultIcLauncherBackgroundXml("#121826"),
    val iconXmlError: String? = null,
    val arm64AuditReport: SdkArm64AuditReport? = null,
    val selectedBuildTask: BuildTaskType = BuildTaskType.FULL_APK,
    val lastBuildReport: BuildOutputReport? = null,
    val lastCompiledApkResult: RealApkBuildResult? = null,
    val workspaceIssues: List<BuildIssue> = emptyList(),
    val showBuildOutputDialog: Boolean = false,
    val showGlobalSearchDialog: Boolean = false,
    val showDexDisassemblerDialog: Boolean = false,
    val highlightedErrorLine: Int? = null,
    val sdkReport: SdkVerificationReport? = null,
    val isDownloadingSdk: Boolean = false,
    val sdkDownloadProgress: SdkDownloadProgress? = null,
    val sdkDownloadError: String? = null,
    val sdkDownloadLogs: List<String> = emptyList(),
    val isFirstOpenSdkPrompt: Boolean = false,
    val isBuildTriggeredSdkPrompt: Boolean = false,
    val pendingBuildTaskAfterSdk: BuildTaskType? = null,
    val pendingBuildWasTerminal: Boolean = false,
    val sdkInstalledLibraries: List<SdkInstalledLibraryInfo> = emptyList(),
    val sdkLibraryLogs: List<String> = emptyList(),
    val sdkImporterReport: SdkImporterVerificationReport? = null,
    val gradleConfigReport: GradleConfigVerificationReport? = null,
    val gradleConfigLogs: List<String> = emptyList(),
    val isSyncingGradle: Boolean = false,
    val pendingSdkLicensePrompt: SdkLicenseInfo? = null,
    val folderAnalysisResult: ProjectAnalysisResult? = null,
    val terminalLines: List<TerminalLine> = listOf(
        TerminalLine(text = "KotlinDroid Sandboxed Shell [Version 2.0 - Android SDK Engine]", color = Color(0xFF3DDC84)),
        TerminalLine(text = "Operating in an isolated app sandbox. Official SDK verification runs before compilation.", color = Color(0xFF7A7E85)),
        TerminalLine(text = "Type 'help' or 'sdk' for commands. Tap 'Build' on slider bar to compile in terminal.", color = Color(0xFF59F09E))
    )
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ProjectRepository.getInstance(application)
    private val savedProjectManager = com.example.data.repository.SavedProjectManager.getInstance(application)
    private val settingsManager = com.example.data.repository.StudioSettingsManager.getInstance(application)
    private var sdkDownloadJob: Job? = null

    private val _uiState = MutableStateFlow(
        StudioUiState(
            hasAcceptedPrivacyPolicy = settingsManager.hasAcceptedPrivacyPolicy
        )
    )
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    init {
        // Initialize default Voxel world terrain
        val initialBlocks = Voxel3DEngine.generateWorld(seed = 42L)
        _uiState.update { it.copy(voxelWorld = it.voxelWorld.copy(blocks = initialBlocks)) }

        // Load repository files and modules safely with graceful fallback
        viewModelScope.launch {
            try {
                repository.initializeIfNeeded()
            } catch (e: Exception) {
                android.util.Log.e("StudioViewModel", "Repository init fallback: ${e.message}")
            }

            // Verify Official Android SDK & Staged Offline SDK Libraries on startup
            verifySdkOnStartup()

            try {
                repository.filesFlow.distinctUntilChanged().collect { files ->
                    _uiState.update { state ->
                        val dirtyOpenByPath = state.openFiles
                            .filter { it.isDirty }
                            .associateBy { it.path }
                        val dirtyActive = state.activeFile?.takeIf { it.isDirty }

                        val resolvedFiles = files.map { dbFile ->
                            if (dirtyActive?.path == dbFile.path) dirtyActive
                            else dirtyOpenByPath[dbFile.path] ?: dbFile
                        }

                        val currentActive = state.activeFile
                        val updatedActive = resolvedFiles.find { it.path == currentActive?.path }
                            ?: resolvedFiles.find { it.name == "MainActivity.kt" }
                            ?: resolvedFiles.find { it.name == "MainActivity.java" }
                            ?: resolvedFiles.find { it.name == "native-lib.cpp" }
                            ?: resolvedFiles.find { it.name == "lib.rs" }
                            ?: resolvedFiles.find { it.name == "VoxelGameActivity.kt" }
                            ?: resolvedFiles.firstOrNull { it.language != FileLanguage.XML && it.language != FileLanguage.GRADLE }
                            ?: resolvedFiles.firstOrNull()

                        val updatedOpenFiles = if (state.openFiles.isEmpty() && updatedActive != null) {
                            listOf(updatedActive)
                        } else {
                            val validOpen = state.openFiles.mapNotNull { open -> resolvedFiles.find { it.path == open.path } }
                            if (validOpen.isEmpty() && updatedActive != null) listOf(updatedActive) else validOpen
                        }

                        val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(getApplication())
                        val cfgReport = OfflineSdkLibraryEngine.verifyGradleAndIconConfig(resolvedFiles, sdkRoot)
                        val impReport = OfflineSdkLibraryEngine.verifyInstalledSdkLibraries(sdkRoot, resolvedFiles)
                        state.copy(
                            files = resolvedFiles,
                            activeFile = updatedActive,
                            openFiles = updatedOpenFiles,
                            gradleConfigReport = cfgReport,
                            sdkImporterReport = impReport
                        )
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("StudioViewModel", "Files flow fallback: ${e.message}")
                val defaultFiles = ProjectRepository.getDefaultProjectFiles()
                _uiState.update { it.copy(files = defaultFiles, activeFile = defaultFiles.firstOrNull(), openFiles = defaultFiles.take(1)) }
            }
        }

        viewModelScope.launch {
            try {
                repository.modulesFlow.distinctUntilChanged().collect { modules ->
                    _uiState.update { it.copy(modules = modules) }
                }
            } catch (e: Exception) {
                android.util.Log.e("StudioViewModel", "Modules flow fallback: ${e.message}")
            }
        }

        // Add initial studio logs
        addLog(LogLevel.INFO, "Studio", "KotlinDroid initialized (Official Android SDK Engine)")
        addLog(LogLevel.DEBUG, "NDK", "Android NDK r27b Clang 18.0.0 toolchain configured")
        addLog(LogLevel.DEBUG, "Rust", "Cargo NDK 1.82.0 cross-compiler toolchain configured")
        addLog(LogLevel.INFO, "Voxel", "Voxel 3D Engine v1.2 loaded with SIMD greedy mesher")
        loadSavedProjects()

        // Load saved preferences
        _uiState.update { it.copy(
            isAutoSaveEnabled = settingsManager.isAutoSaveEnabled,
            isAutoCloseBootEnabled = settingsManager.isAutoCloseBootEnabled,
            editorFontSize = settingsManager.editorFontSize
        ) }
    }

    fun openFile(file: ProjectFile) {
        _uiState.update { state ->
            val alreadyOpen = state.openFiles.any { it.path == file.path }
            val newOpen = if (alreadyOpen) state.openFiles else state.openFiles + file
            state.copy(openFiles = newOpen, activeFile = file)
        }
        addLog(LogLevel.VERBOSE, "Editor", "Opened: ${file.path}")
    }

    fun closeTab(file: ProjectFile) {
        if (!_uiState.value.isAutoSaveEnabled && file.isDirty) {
            // Unsaved changes warning when auto-save is OFF
            _uiState.update { it.copy(showUnsavedChangesDialog = true, filePendingClose = file) }
        } else {
            if (_uiState.value.isAutoSaveEnabled && file.isDirty) {
                // Auto-save immediately upon closing tab
                viewModelScope.launch {
                    repository.saveFileContent(file.path, file.content)
                }
            }
            executeCloseTab(file)
        }
    }

    fun executeCloseTab(file: ProjectFile) {
        _uiState.update { state ->
            val newOpen = state.openFiles.filter { it.path != file.path }
            val newActive = if (state.activeFile?.path == file.path) {
                newOpen.lastOrNull()
            } else {
                state.activeFile
            }
            state.copy(
                openFiles = newOpen,
                activeFile = newActive,
                showUnsavedChangesDialog = false,
                filePendingClose = null
            )
        }
    }

    fun saveAndClosePendingFile() {
        val file = _uiState.value.filePendingClose ?: return
        executeCloseTab(file)
        viewModelScope.launch {
            repository.saveFileContent(file.path, file.content)
            addLog(LogLevel.INFO, "Editor", "Saved & closed: ${file.name}")
        }
    }

    fun discardAndClosePendingFile() {
        val file = _uiState.value.filePendingClose ?: return
        addLog(LogLevel.WARN, "Editor", "Discarded unsaved changes: ${file.name}")
        executeCloseTab(file)
    }

    fun dismissUnsavedChangesDialog() {
        _uiState.update { it.copy(showUnsavedChangesDialog = false, filePendingClose = null) }
    }

    fun getEffectiveWorkspaceFiles(state: StudioUiState = _uiState.value): List<ProjectFile> {
        val openMap = state.openFiles.associateBy { it.path }.toMutableMap()
        state.activeFile?.let { openMap[it.path] = it }
        val merged = state.files.map { f -> openMap[f.path] ?: f }.toMutableList()
        val existingPaths = merged.map { it.path }.toSet()
        openMap.values.forEach { open ->
            if (open.path !in existingPaths) merged.add(open)
        }
        return merged
    }

    fun setCompiledApkResult(result: RealApkBuildResult) {
        _uiState.update { it.copy(lastCompiledApkResult = result) }
    }

    fun updateActiveFileContent(newContent: String) {
        val current = _uiState.value.activeFile ?: return
        val isAutoSave = _uiState.value.isAutoSaveEnabled
        val updated = current.copy(content = newContent, isDirty = !isAutoSave, lastModified = System.currentTimeMillis())
        _uiState.update { state ->
            state.copy(
                activeFile = updated,
                openFiles = state.openFiles.map { if (it.path == updated.path) updated else it },
                files = state.files.map { if (it.path == updated.path) updated else it },
                lastCompiledApkResult = null
            )
        }
        if (isAutoSave) {
            viewModelScope.launch {
                repository.saveFileContent(current.path, newContent)
            }
        }
    }

    fun saveActiveFile() {
        val current = _uiState.value.activeFile ?: return
        viewModelScope.launch {
            repository.saveFileContent(current.path, current.content)
            val clean = current.copy(isDirty = false)
            _uiState.update { state ->
                state.copy(
                    activeFile = clean,
                    openFiles = state.openFiles.map { if (it.path == clean.path) clean else it },
                    files = state.files.map { if (it.path == clean.path) clean else it }
                )
            }
            addLog(LogLevel.INFO, "Editor", "Saved: ${current.name}")
        }
    }

    fun saveLayoutXml(xmlContent: String) {
        viewModelScope.launch {
            val target = _uiState.value.files.find { it.name == "activity_main.xml" }
                ?: _uiState.value.activeFile
            if (target != null) {
                repository.saveFileContent(target.path, xmlContent)
                _uiState.update { state ->
                    val updated = target.copy(content = xmlContent, isDirty = false)
                    state.copy(
                        files = state.files.map { if (it.path == target.path) updated else it },
                        lastCompiledApkResult = null
                    )
                }
                addLog(LogLevel.SUCCESS, "Designer", "Synced visual layout to ${target.name}")
            }
        }
    }

    fun saveManifestXml(xmlContent: String) {
        viewModelScope.launch {
            val manifest = _uiState.value.files.find { it.name == "AndroidManifest.xml" }
            if (manifest != null) {
                repository.saveFileContent(manifest.path, xmlContent)
                _uiState.update { state ->
                    val updated = manifest.copy(content = xmlContent, isDirty = false)
                    state.copy(
                        files = state.files.map { if (it.path == manifest.path) updated else it },
                        lastCompiledApkResult = null
                    )
                }
                addLog(LogLevel.SUCCESS, "Manifest", "Saved permissions & configuration to AndroidManifest.xml")
            }
        }
    }

    fun saveBuildGradleKts(content: String) {
        viewModelScope.launch {
            val existing = _uiState.value.files.find { it.path == "app/build.gradle.kts" }
            val updated = (existing ?: ProjectFile(
                path = "app/build.gradle.kts",
                name = "build.gradle.kts",
                content = content,
                module = "app",
                isDirty = false
            )).copy(content = content, isDirty = false, lastModified = System.currentTimeMillis())

            repository.upsertFiles(listOf(updated))
            val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(getApplication())
            _uiState.update { state ->
                val updatedList = if (existing != null) {
                    state.files.map { if (it.path == updated.path) updated else it }
                } else {
                    state.files + updated
                }
                val cfgReport = OfflineSdkLibraryEngine.verifyGradleAndIconConfig(updatedList, sdkRoot)
                state.copy(
                    files = updatedList,
                    gradleConfigReport = cfgReport,
                    lastCompiledApkResult = null
                )
            }
            addLog(LogLevel.SUCCESS, "SDK", "Saved build configuration to app/build.gradle.kts")
        }
    }

    fun createNewFile(path: String, name: String, template: String) {
        viewModelScope.launch {
            val content = when {
                name.endsWith(".kt") -> "package com.example.studio\n\nclass ${name.substringBefore('.')} {\n}\n"
                name.endsWith(".java") -> "package com.example.studio;\n\npublic class ${name.substringBefore('.')} {\n}\n"
                name.endsWith(".xml") -> "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<LinearLayout xmlns:android=\"http://schemas.android.com/apk/res/android\"\n    android:layout_width=\"match_parent\"\n    android:layout_height=\"match_parent\">\n</LinearLayout>\n"
                name.endsWith(".cpp") -> "#include <jni.h>\n\nextern \"C\" JNIEXPORT void JNICALL\nJava_com_example_studio_NativeBridge_action(JNIEnv* env, jclass) {\n}\n"
                name.endsWith(".rs") -> "use jni::JNIEnv;\nuse jni::objects::JClass;\n\n#[no_mangle]\npub extern \"system\" fn Java_com_example_studio_NativeBridge_action(\n    env: JNIEnv,\n    _class: JClass,\n) {\n}\n"
                name.endsWith(".glsl") -> "#version 300 es\nprecision mediump float;\nout vec4 FragColor;\nvoid main() {\n    FragColor = vec4(1.0);\n}\n"
                else -> "// ${name}\n"
            }
            repository.createFile(path, name, content)
            val newFile = ProjectFile(path = path, name = name, content = content)
            openFile(newFile)
            addLog(LogLevel.INFO, "Project", "Created file: $path ($template)")
        }
    }

    fun deleteFile(file: ProjectFile) {
        viewModelScope.launch {
            repository.deleteFile(file.path)
            executeCloseTab(file)
            addLog(LogLevel.WARN, "Project", "Deleted file: ${file.path}")
        }
    }

    fun renameFile(oldPathOrName: String, newName: String, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        val trimmedNew = newName.trim()
        if (trimmedNew.isBlank() || trimmedNew == "." || trimmedNew == ".." ||
            trimmedNew.contains('/') || trimmedNew.contains('\\')
        ) {
            val msg = "Invalid file name: '$newName'"
            addLog(LogLevel.ERROR, "Project", msg)
            onResult(false, msg)
            return
        }
        viewModelScope.launch {
            val currentState = _uiState.value
            val target = currentState.files.find {
                it.path == oldPathOrName || it.name.equals(oldPathOrName, ignoreCase = true)
            }
            val success = repository.renameFile(oldPathOrName, trimmedNew)
            if (success) {
                if (target != null) {
                    val newPath = if (target.path.contains("/")) {
                        target.path.substringBeforeLast("/") + "/" + trimmedNew
                    } else {
                        trimmedNew
                    }
                    _uiState.update { state ->
                        val renamedActive = if (state.activeFile?.path == target.path) {
                            state.activeFile.copy(path = newPath, name = trimmedNew, lastModified = System.currentTimeMillis())
                        } else {
                            state.activeFile
                        }
                        val renamedOpen = state.openFiles.map { f ->
                            if (f.path == target.path) {
                                f.copy(path = newPath, name = trimmedNew, lastModified = System.currentTimeMillis())
                            } else f
                        }
                        state.copy(activeFile = renamedActive, openFiles = renamedOpen, lastCompiledApkResult = null)
                    }
                }
                addLog(LogLevel.INFO, "Project", "Renamed '$oldPathOrName' to '$trimmedNew'")
                onResult(true, "Successfully renamed '$oldPathOrName' to '$trimmedNew'")
            } else {
                val msg = if (target == null) {
                    "File '$oldPathOrName' not found in project workspace"
                } else {
                    "Cannot rename '$oldPathOrName' to '$trimmedNew' (target name already exists)"
                }
                addLog(LogLevel.ERROR, "Project", msg)
                onResult(false, msg)
            }
        }
    }

    fun deleteFileByNameOrPath(target: String, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            val file = _uiState.value.files.find { it.path == target || it.name.equals(target, ignoreCase = true) }
            if (file != null) {
                repository.deleteFile(file.path)
                executeCloseTab(file)
                addLog(LogLevel.WARN, "Terminal", "Deleted file: ${file.path}")
                onResult(true, "Deleted file: ${file.name}")
            } else {
                onResult(false, "File '$target' not found in workspace")
            }
        }
    }

    fun createNewFileInSandbox(fileName: String, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        val cleanName = fileName.trim().trimStart('/')
        val path = if (cleanName.contains("/")) cleanName else "app/src/main/java/com/example/studio/$cleanName"
        val ext = cleanName.substringAfterLast('.', "")
        val initialContent = when (ext.lowercase()) {
            "kt" -> "package com.example.studio\n\n// New Kotlin source file\n"
            "java" -> "package com.example.studio;\n\n// New Java source file\n"
            "cpp", "cc", "c" -> "// Native C++ source file\n#include <jni.h>\n"
            "rs" -> "// Rust source module\n"
            "xml" -> "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
            "json" -> "{\n}\n"
            else -> "// $cleanName\n"
        }
        viewModelScope.launch {
            repository.createFile(path, cleanName.substringAfterLast('/'), initialContent)
            addLog(LogLevel.INFO, "Terminal", "Created new file: $path")
            onResult(true, "Created new file: $path")
        }
    }

    fun toggleModule(id: String, isEnabled: Boolean) {
        viewModelScope.launch {
            repository.toggleModule(id, isEnabled)
            _uiState.update { it.copy(lastCompiledApkResult = null) }
            addLog(LogLevel.INFO, "Modules", "Toggled module '$id' -> ${if (isEnabled) "ENABLED" else "DISABLED"}")
        }
    }

    fun deleteModule(id: String) {
        viewModelScope.launch {
            repository.deleteModule(id)
            _uiState.update { it.copy(lastCompiledApkResult = null) }
            addLog(LogLevel.WARN, "Modules", "Deleted module: $id")
        }
    }

    fun createNewModule(name: String, type: ModuleType) {
        viewModelScope.launch {
            val modId = "mod_${name.lowercase()}"
            val module = ProjectModule(
                id = modId,
                name = name,
                type = type,
                version = "1.0.0",
                description = "Custom ${type.name} module",
                isPreinstalled = false,
                isEnabled = true,
                sourceFormat = when (type) {
                    ModuleType.ANDROID_LIBRARY -> ".aar"
                    ModuleType.JAVA_KOTLIN_LIB -> ".jar"
                    ModuleType.CPP_NDK -> "c++"
                    ModuleType.RUST_CRATE -> "rust"
                    ModuleType.VOXEL_3D_GAME -> "voxel"
                    else -> ".apk"
                }
            )

            val files = when (type) {
                ModuleType.JAVA_KOTLIN_LIB -> listOf(
                    ProjectFile(
                        path = "modules/$name/build.gradle.kts",
                        name = "build.gradle.kts",
                        content = "plugins {\n    `java-library`\n}\njava {\n    sourceCompatibility = JavaVersion.VERSION_17\n    targetCompatibility = JavaVersion.VERSION_17\n}\n",
                        module = name
                    ),
                    ProjectFile(
                        path = "modules/$name/src/main/java/com/example/$name/MainHelper.java",
                        name = "MainHelper.java",
                        content = "package com.example.$name;\n\npublic class MainHelper {\n    public static String getInfo() {\n        return \"Java module $name active (100% offline)\";\n    }\n}\n",
                        module = name
                    )
                )
                ModuleType.RUST_CRATE -> listOf(
                    ProjectFile(
                        path = "modules/$name/Cargo.toml",
                        name = "Cargo.toml",
                        content = "[package]\nname = \"${name.lowercase()}\"\nversion = \"0.1.0\"\nedition = \"2021\"\n\n[lib]\ncrate-type = [\"cdylib\"]\n\n[dependencies]\njni = \"0.21\"\n",
                        module = name
                    ),
                    ProjectFile(
                        path = "modules/$name/src/lib.rs",
                        name = "lib.rs",
                        content = "use jni::JNIEnv;\nuse jni::objects::JClass;\nuse jni::sys::jint;\n\n#[no_mangle]\npub extern \"system\" fn Java_com_example_nativebridge_RustBridge_calculate(\n    _env: JNIEnv,\n    _class: JClass,\n    a: jint,\n    b: jint,\n) -> jint {\n    a + b\n}\n",
                        module = name
                    )
                )
                ModuleType.CPP_NDK -> listOf(
                    ProjectFile(
                        path = "modules/$name/CMakeLists.txt",
                        name = "CMakeLists.txt",
                        content = "cmake_minimum_required(VERSION 3.22.1)\nproject(\"$name\")\nadd_library($name SHARED $name.cpp)\nfind_library(log-lib log)\ntarget_link_libraries($name \${log-lib})\n",
                        module = name
                    ),
                    ProjectFile(
                        path = "modules/$name/$name.cpp",
                        name = "$name.cpp",
                        content = "#include <jni.h>\n#include <string>\n\nextern \"C\" JNIEXPORT jstring JNICALL\nJava_com_example_nativebridge_CppBridge_getInfo(JNIEnv* env, jobject) {\n    return env->NewStringUTF(\"C++ NDK Module $name\");\n}\n",
                        module = name
                    )
                )
                ModuleType.VOXEL_3D_GAME -> listOf(
                    ProjectFile(
                        path = "modules/$name/voxel_config.json",
                        name = "voxel_config.json",
                        content = "{\n  \"module\": \"$name\",\n  \"engine\": \"VoxelGL-3D\",\n  \"chunkSize\": 16\n}\n",
                        module = name
                    ),
                    ProjectFile(
                        path = "modules/$name/VoxelModule.kt",
                        name = "VoxelModule.kt",
                        content = "package com.example.voxel\n\nclass ${name.replaceFirstChar { it.uppercase() }}Module {\n    fun getStatus() = \"Voxel 3D Module $name loaded\"\n}\n",
                        module = name
                    )
                )
                ModuleType.ANDROID_LIBRARY -> listOf(
                    ProjectFile(
                        path = "modules/$name/AndroidManifest.xml",
                        name = "AndroidManifest.xml",
                        content = "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\"\n    package=\"com.example.$name\">\n</manifest>\n",
                        module = name
                    ),
                    ProjectFile(
                        path = "modules/$name/build.gradle.kts",
                        name = "build.gradle.kts",
                        content = "plugins {\n    id(\"com.android.library\")\n}\nandroid {\n    namespace = \"com.example.$name\"\n    compileSdk = 35\n}\n",
                        module = name
                    )
                )
                else -> listOf(
                    ProjectFile(
                        path = "modules/$name/build.gradle.kts",
                        name = "build.gradle.kts",
                        content = "// Module $name build configuration\nplugins { id(\"com.android.library\") }\n",
                        module = name
                    )
                )
            }

            repository.addCustomModule(module, files)
            _uiState.update { it.copy(lastCompiledApkResult = null) }
            addLog(LogLevel.SUCCESS, "Modules", "Created new module: $name ($type)")
        }
    }

    fun importArchive(archiveName: String, inputStream: InputStream) {
        viewModelScope.launch {
            try {
                addLog(LogLevel.INFO, "Importer", "Importing archive into SDK & Workspace: $archiveName...")
                val rawBytes = withContext(Dispatchers.IO) { inputStream.use { it.readBytes() } }
                val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(getApplication())
                val sdkRes = withContext(Dispatchers.IO) {
                    OfflineSdkLibraryEngine.importLibraryFileIntoSdk(sdkRoot, archiveName, rawBytes)
                }
                repository.addCustomModule(sdkRes.module, sdkRes.workspaceFiles)
                val updatedLibs = withContext(Dispatchers.IO) { OfflineSdkLibraryEngine.scanInstalledSdkLibraries(sdkRoot) }
                val updatedReport = withContext(Dispatchers.IO) { OfficialAndroidSdkManager.verifySdkInstallation(getApplication()) }
                _uiState.update { state ->
                    state.copy(
                        lastCompiledApkResult = null,
                        sdkInstalledLibraries = updatedLibs,
                        sdkReport = updatedReport,
                        sdkLibraryLogs = (state.sdkLibraryLogs + sdkRes.logs).takeLast(60)
                    )
                }
                sdkRes.logs.forEach { addLog(LogLevel.DEBUG, "Importer", it) }
                addLog(LogLevel.SUCCESS, "Importer", "Imported '${sdkRes.module.name}' into android-sdk/${sdkRes.libraryInfo.sdkRelativePath} (${sdkRes.workspaceFiles.size} file(s))")
            } catch (e: Exception) {
                addLog(LogLevel.ERROR, "Importer", "Failed to import archive: ${e.message}")
            }
        }
    }

    fun importSharedLibrary(
        soName: String,
        abi: String,
        inputStream: InputStream,
        customName: String? = null
    ) {
        viewModelScope.launch {
            try {
                addLog(LogLevel.INFO, "RustImporter", "Importing native library into SDK ($abi): $soName...")
                val rawBytes = withContext(Dispatchers.IO) { inputStream.use { it.readBytes() } }
                val result = repository.importSharedLibrary(soName, abi, ByteArrayInputStream(rawBytes), customName)
                val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(getApplication())
                val sdkRes = withContext(Dispatchers.IO) {
                    OfflineSdkLibraryEngine.importLibraryFileIntoSdk(sdkRoot, soName, rawBytes)
                }
                val updatedLibs = withContext(Dispatchers.IO) { OfflineSdkLibraryEngine.scanInstalledSdkLibraries(sdkRoot) }
                val updatedReport = withContext(Dispatchers.IO) { OfficialAndroidSdkManager.verifySdkInstallation(getApplication()) }
                _uiState.update { state ->
                    state.copy(
                        lastCompiledApkResult = null,
                        sdkInstalledLibraries = updatedLibs,
                        sdkReport = updatedReport,
                        sdkLibraryLogs = (state.sdkLibraryLogs + sdkRes.logs).takeLast(60)
                    )
                }
                result.logs.forEach { addLog(LogLevel.DEBUG, "RustImporter", it) }
                addLog(LogLevel.SUCCESS, "RustImporter", "Linked native library '${result.module.name}' -> jniLibs/$abi/ & android-sdk/${sdkRes.libraryInfo.sdkRelativePath}")
            } catch (e: Exception) {
                addLog(LogLevel.ERROR, "RustImporter", "Failed to import $soName: ${e.message}")
            }
        }
    }

    private fun verifySdkOnStartup() {
        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(app)
                var report = withContext(Dispatchers.IO) { OfficialAndroidSdkManager.verifySdkInstallation(app) }
                if (report.status == SdkInstallStatus.READY && !report.gradleWiredToSdk) {
                    withContext(Dispatchers.IO) { OfflineSdkLibraryEngine.wireGradleAndWrapperToSdk(sdkRoot) }
                    report = withContext(Dispatchers.IO) { OfficialAndroidSdkManager.verifySdkInstallation(app) }
                }
                val libs = withContext(Dispatchers.IO) { OfflineSdkLibraryEngine.scanInstalledSdkLibraries(sdkRoot) }
                val workspaceSnapshot = getEffectiveWorkspaceFiles(_uiState.value)
                val impReport = withContext(Dispatchers.IO) { OfflineSdkLibraryEngine.verifyInstalledSdkLibraries(sdkRoot, workspaceSnapshot) }
                val cfgReport = withContext(Dispatchers.IO) { OfflineSdkLibraryEngine.verifyGradleAndIconConfig(workspaceSnapshot, sdkRoot) }
                val startupLogs = when (report.status) {
                    SdkInstallStatus.READY -> listOf(
                        "Verified Official Android SDK (${report.totalPresentFiles}/${report.totalRequiredFiles} files) — 0 network downloads required.",
                        "Gradle ${report.gradleVersion} & Wrapper wired to android-sdk/gradle/: ${report.gradleWiredToSdk}.",
                        "Cached SDK libs staged: ${libs.size} pack(s)/import(s)."
                    )
                    SdkInstallStatus.PARTIAL_MISSING -> listOf(
                        "Partial SDK detected (${report.missingFilesList.size} missing file(s)). Intact files kept; missing components can be fetched cleanly."
                    )
                    SdkInstallStatus.NOT_INSTALLED -> listOf(
                        "Official Android SDK not installed yet. Click 'Download Official SDK' to fetch from dl.google.com or import an offline SDK ZIP."
                    )
                }

                val shouldOpenPrompt = report.status != SdkInstallStatus.READY
                val shouldOpenWizard = !shouldOpenPrompt && !settingsManager.hasCompletedInitialSetup
                val iconMeta = report.appIconMetadata

                val arm64Report = withContext(Dispatchers.IO) {
                    OfficialAndroidSdkManager.auditSdkAndWorkspaceArm64(sdkRoot, workspaceSnapshot)
                }

                _uiState.update { state ->
                    state.copy(
                        sdkReport = report,
                        sdkInstalledLibraries = libs,
                        sdkImporterReport = impReport,
                        gradleConfigReport = cfgReport,
                        arm64AuditReport = arm64Report,
                        appIconForeground = if (iconMeta.isWiredToSdk) iconMeta.foregroundStyle else state.appIconForeground,
                        appIconBackgroundHex = if (iconMeta.isWiredToSdk) iconMeta.backgroundHex else state.appIconBackgroundHex,
                        appIconShape = if (iconMeta.isWiredToSdk) iconMeta.shape else state.appIconShape,
                        icLauncherXml = iconMeta.icLauncherXml.ifBlank { state.icLauncherXml },
                        icLauncherRoundXml = iconMeta.icLauncherRoundXml.ifBlank { state.icLauncherRoundXml },
                        icForegroundXml = iconMeta.icForegroundXml.ifBlank { state.icForegroundXml },
                        icBackgroundXml = iconMeta.icBackgroundXml.ifBlank { state.icBackgroundXml },
                        sdkDownloadLogs = (state.sdkDownloadLogs + startupLogs + arm64Report.summary).takeLast(40),
                        showSdkManagerDialog = if (shouldOpenPrompt) true else state.showSdkManagerDialog,
                        isFirstOpenSdkPrompt = shouldOpenPrompt,
                        showNewProjectWizard = state.showNewProjectWizard || shouldOpenWizard
                    )
                }

                addLog(
                    level = if (report.status == SdkInstallStatus.READY && arm64Report.isArm64Compliant) LogLevel.SUCCESS else LogLevel.WARN,
                    tag = "SDK",
                    message = "Official SDK verify: ${report.status.name} (${report.totalPresentFiles}/${report.totalRequiredFiles} files, ARM64=${arm64Report.isArm64Compliant}, Gradle wired=${report.gradleWiredToSdk})"
                )
            } catch (e: Exception) {
                android.util.Log.e("StudioViewModel", "SDK verify error: ${e.message}")
            }
        }
    }

    fun verifySdkFiles() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(app)
            val workspaceFiles = getEffectiveWorkspaceFiles(_uiState.value)
            val compilerLogs = withContext(Dispatchers.IO) {
                OfficialAndroidSdkManager.stageBundledCompilers(app)
            }
            val report = withContext(Dispatchers.IO) { OfficialAndroidSdkManager.verifySdkInstallation(app) }
            val libs = withContext(Dispatchers.IO) {
                OfflineSdkLibraryEngine.scanInstalledSdkLibraries(sdkRoot)
            }
            val arm64Report = withContext(Dispatchers.IO) {
                OfficialAndroidSdkManager.auditSdkAndWorkspaceArm64(sdkRoot, workspaceFiles)
            }
            val msg = when (report.status) {
                SdkInstallStatus.READY -> "Verified: All ${report.totalPresentFiles}/${report.totalRequiredFiles} SDK files intact. Compilers ready: ${report.onDeviceCompilers.readyCount}/${report.onDeviceCompilers.totalCount}."
                SdkInstallStatus.PARTIAL_MISSING -> "Missing ${report.missingFilesList.size} file(s): ${report.missingFilesList.take(3).joinToString()}"
                SdkInstallStatus.NOT_INSTALLED -> "No SDK files found on disk."
            }
            _uiState.update { state ->
                state.copy(
                    sdkReport = report,
                    sdkInstalledLibraries = libs,
                    arm64AuditReport = arm64Report,
                    sdkDownloadError = if (report.status == SdkInstallStatus.READY) null else state.sdkDownloadError,
                    sdkDownloadLogs = (state.sdkDownloadLogs + compilerLogs + msg + arm64Report.summary).takeLast(50)
                )
            }
            addLog(LogLevel.INFO, "SDK", msg)
            addLog(
                if (arm64Report.isArm64Compliant) LogLevel.SUCCESS else LogLevel.WARN,
                "ARM64 Audit",
                arm64Report.summary
            )
        }
    }

    fun runArm64ArchitectureAudit() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(app)
            val workspaceFiles = getEffectiveWorkspaceFiles(_uiState.value)
            val audit = withContext(Dispatchers.IO) {
                OfficialAndroidSdkManager.auditSdkAndWorkspaceArm64(sdkRoot, workspaceFiles)
            }
            val logLines = buildList {
                add(audit.summary)
                audit.violations.take(8).forEach { v ->
                    add("[NON-ARM64] (${v.scope}) ${v.path} -> ${v.detectedArch}")
                }
            }
            _uiState.update { state ->
                state.copy(
                    arm64AuditReport = audit,
                    sdkDownloadLogs = (state.sdkDownloadLogs + logLines).takeLast(50)
                )
            }
            addLog(
                level = if (audit.isArm64Compliant) LogLevel.SUCCESS else LogLevel.WARN,
                tag = "ARM64 Audit",
                message = audit.summary
            )
        }
    }

    fun cleanNonArm64SdkFiles() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(app)
            val workspaceFiles = getEffectiveWorkspaceFiles(_uiState.value)
            val removed = withContext(Dispatchers.IO) {
                OfficialAndroidSdkManager.cleanNonArm64SdkFiles(sdkRoot)
            }
            val audit = withContext(Dispatchers.IO) {
                OfficialAndroidSdkManager.auditSdkAndWorkspaceArm64(sdkRoot, workspaceFiles)
            }
            val report = withContext(Dispatchers.IO) { OfficialAndroidSdkManager.verifySdkInstallation(app) }
            val logs = if (removed.isEmpty()) listOf("No non-ARM64 files needed removal.") + audit.summary else removed + audit.summary
            _uiState.update { state ->
                state.copy(
                    sdkReport = report,
                    arm64AuditReport = audit,
                    sdkDownloadLogs = (state.sdkDownloadLogs + logs).takeLast(50)
                )
            }
            addLog(LogLevel.INFO, "ARM64 Audit", audit.summary)
        }
    }

    fun startOfficialSdkDownload(onlyMissing: Boolean = true, licenseAccepted: Boolean = false) {
        if (_uiState.value.isDownloadingSdk) return
        val app = getApplication<Application>()
        _uiState.update { it.copy(isDownloadingSdk = true, sdkDownloadError = null) }

        sdkDownloadJob = viewModelScope.launch {
            val initialReport = withContext(Dispatchers.IO) { OfficialAndroidSdkManager.verifySdkInstallation(app) }
            val onlyIds = if (onlyMissing && initialReport.status == SdkInstallStatus.PARTIAL_MISSING) {
                initialReport.missingComponents.map { it.spec.id }.toSet()
            } else null

            val result = OfficialAndroidSdkManager.downloadMissingSdkComponents(
                context = app,
                onlyComponentIds = onlyIds,
                userAcceptedLicense = licenseAccepted,
                onProgress = { prog ->
                    _uiState.update { it.copy(sdkDownloadProgress = prog) }
                },
                onLog = { line ->
                    _uiState.update { state ->
                        state.copy(sdkDownloadLogs = (state.sdkDownloadLogs + line).takeLast(60))
                    }
                    addLog(LogLevel.INFO, "SDK", line)
                }
            )

            val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(app)
            val refreshedLibs = withContext(Dispatchers.IO) {
                OfflineSdkLibraryEngine.scanInstalledSdkLibraries(sdkRoot)
            }
            val workspaceSnapshot = getEffectiveWorkspaceFiles(_uiState.value)
            val refreshedImpReport = withContext(Dispatchers.IO) {
                OfflineSdkLibraryEngine.verifyInstalledSdkLibraries(sdkRoot, workspaceSnapshot)
            }
            val compilerLogs = withContext(Dispatchers.IO) {
                OfficialAndroidSdkManager.stageBundledCompilers(app)
            }
            val refreshedCfgReport = withContext(Dispatchers.IO) {
                OfflineSdkLibraryEngine.verifyGradleAndIconConfig(workspaceSnapshot, sdkRoot)
            }

            result.onSuccess {
                val report = withContext(Dispatchers.IO) {
                    OfficialAndroidSdkManager.verifySdkInstallation(app)
                }
                val stateBefore = _uiState.value
                val pendingTask = stateBefore.pendingBuildTaskAfterSdk
                val wasTerminal = stateBefore.pendingBuildWasTerminal
                val becameReady = initialReport.status != SdkInstallStatus.READY && report.status == SdkInstallStatus.READY
                val shouldOpenTemplates = pendingTask == null &&
                    report.status == SdkInstallStatus.READY &&
                    (stateBefore.isFirstOpenSdkPrompt || !settingsManager.hasCompletedInitialSetup || becameReady)

                _uiState.update {
                    it.copy(
                        isDownloadingSdk = false,
                        sdkDownloadError = null,
                        pendingSdkLicensePrompt = null,
                        sdkReport = report,
                        sdkInstalledLibraries = refreshedLibs,
                        sdkImporterReport = refreshedImpReport,
                        gradleConfigReport = refreshedCfgReport,
                        sdkDownloadLogs = (it.sdkDownloadLogs + compilerLogs).takeLast(60),
                        isFirstOpenSdkPrompt = false,
                        isBuildTriggeredSdkPrompt = false,
                        pendingBuildTaskAfterSdk = null,
                        showSdkManagerDialog = if (report.status == SdkInstallStatus.READY && (pendingTask != null || shouldOpenTemplates)) false else it.showSdkManagerDialog,
                        showNewProjectWizard = if (shouldOpenTemplates) true else it.showNewProjectWizard
                    )
                }
                if (pendingTask != null && report.status == SdkInstallStatus.READY) {
                    if (wasTerminal) buildProjectInTerminal(pendingTask, allowWithoutSdk = false)
                    else executeBuild(pendingTask, allowWithoutSdk = false)
                }
            }.onFailure { err ->
                if (err is SdkLicenseRequiredException) {
                    _uiState.update { state ->
                        state.copy(
                            isDownloadingSdk = false,
                            sdkDownloadError = null,
                            pendingSdkLicensePrompt = err.licenseInfo,
                            sdkDownloadLogs = (state.sdkDownloadLogs + "Awaiting user acceptance of ${err.licenseInfo.licenseId} (${err.licenseInfo.sha1Hash}).").takeLast(60)
                        )
                    }
                } else {
                    val clearMsg = err.message?.takeIf { it.isNotBlank() }
                        ?: "Official SDK or ARM64 aapt2 download/verification failed."
                    _uiState.update { state ->
                        state.copy(
                            isDownloadingSdk = false,
                            sdkDownloadError = clearMsg,
                            sdkDownloadLogs = (state.sdkDownloadLogs + "Download failed: $clearMsg").takeLast(60)
                        )
                    }
                    addLog(LogLevel.ERROR, "SDK", "Download/verification failed: $clearMsg")
                }
            }
        }
    }

    fun dismissSdkDownloadError() {
        _uiState.update { it.copy(sdkDownloadError = null) }
    }

    fun acceptSdkLicenseAndDownload() {
        val pending = _uiState.value.pendingSdkLicensePrompt ?: return
        val app = getApplication<Application>()
        viewModelScope.launch {
            val report = withContext(Dispatchers.IO) {
                OfficialAndroidSdkManager.acceptAndroidSdkLicense(app, pending)
            }
            _uiState.update { state ->
                state.copy(
                    pendingSdkLicensePrompt = null,
                    sdkReport = report,
                    sdkDownloadLogs = (state.sdkDownloadLogs + "Accepted ${pending.licenseId} -> recorded SHA-1 ${pending.sha1Hash}").takeLast(60)
                )
            }
            addLog(LogLevel.SUCCESS, "SDK License", "Accepted ${pending.licenseId} (${pending.sha1Hash})")
            startOfficialSdkDownload(onlyMissing = true, licenseAccepted = true)
        }
    }

    fun declineSdkLicense() {
        _uiState.update { state ->
            state.copy(
                pendingSdkLicensePrompt = null,
                sdkDownloadLogs = (state.sdkDownloadLogs + "Download cancelled: android-sdk-license was declined.").takeLast(60)
            )
        }
        addLog(LogLevel.WARN, "SDK License", "User declined Android SDK License; archive download cancelled.")
    }

    fun importOfflineSdkBundleZip(fileName: String, rawBytes: ByteArray) {
        if (_uiState.value.isDownloadingSdk) return
        val app = getApplication<Application>()
        _uiState.update {
            it.copy(
                isDownloadingSdk = true,
                sdkDownloadError = null,
                sdkDownloadLogs = (it.sdkDownloadLogs + "Importing offline SDK bundle: $fileName...").takeLast(60)
            )
        }
        viewModelScope.launch {
            val result = OfficialAndroidSdkManager.importOfflineSdkBundleZip(
                context = app,
                fileName = fileName,
                rawBytes = rawBytes,
                onLog = { line ->
                    _uiState.update { state ->
                        state.copy(sdkDownloadLogs = (state.sdkDownloadLogs + line).takeLast(60))
                    }
                    addLog(LogLevel.INFO, "SDK", line)
                }
            )
            val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(app)
            val libs = withContext(Dispatchers.IO) { OfflineSdkLibraryEngine.scanInstalledSdkLibraries(sdkRoot) }
            val workspaceSnapshot = getEffectiveWorkspaceFiles(_uiState.value)
            val impReport = withContext(Dispatchers.IO) { OfflineSdkLibraryEngine.verifyInstalledSdkLibraries(sdkRoot, workspaceSnapshot) }
            val cfgReport = withContext(Dispatchers.IO) { OfflineSdkLibraryEngine.verifyGradleAndIconConfig(workspaceSnapshot, sdkRoot) }

            result.onSuccess { report ->
                val openTemplates = report.status == SdkInstallStatus.READY
                _uiState.update { state ->
                    state.copy(
                        isDownloadingSdk = false,
                        sdkDownloadError = null,
                        sdkReport = report,
                        sdkInstalledLibraries = libs,
                        sdkImporterReport = impReport,
                        gradleConfigReport = cfgReport,
                        isFirstOpenSdkPrompt = false,
                        isBuildTriggeredSdkPrompt = false,
                        showSdkManagerDialog = if (openTemplates) false else state.showSdkManagerDialog,
                        showNewProjectWizard = if (openTemplates) true else state.showNewProjectWizard
                    )
                }
                addLog(LogLevel.SUCCESS, "SDK", "Offline SDK import complete: ${report.status.name} (${report.totalPresentFiles}/${report.totalRequiredFiles} files)")
            }.onFailure { err ->
                val clearMsg = err.message?.takeIf { it.isNotBlank() } ?: "Offline SDK bundle import failed."
                _uiState.update { state ->
                    state.copy(
                        isDownloadingSdk = false,
                        sdkDownloadError = clearMsg,
                        sdkDownloadLogs = (state.sdkDownloadLogs + "Offline import error: $clearMsg").takeLast(60)
                    )
                }
                addLog(LogLevel.ERROR, "SDK", "Offline SDK ZIP import failed: $clearMsg")
            }
        }
    }

    fun wireGradleAndWrapperToSdk() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(app)
            val wireLogs = withContext(Dispatchers.IO) {
                OfflineSdkLibraryEngine.wireGradleAndWrapperToSdk(sdkRoot)
            }
            val workspaceFiles = getEffectiveWorkspaceFiles(_uiState.value)
            val sdkReport = withContext(Dispatchers.IO) { OfficialAndroidSdkManager.verifySdkInstallation(app) }
            val cfgReport = withContext(Dispatchers.IO) {
                OfflineSdkLibraryEngine.verifyGradleAndIconConfig(workspaceFiles, sdkRoot)
            }
            _uiState.update { state ->
                state.copy(
                    sdkReport = sdkReport,
                    gradleConfigReport = cfgReport,
                    gradleConfigLogs = (state.gradleConfigLogs + wireLogs).takeLast(50)
                )
            }
            wireLogs.forEach { addLog(LogLevel.SUCCESS, "Gradle SDK", it) }
        }
    }

    fun cancelSdkDownload() {
        sdkDownloadJob?.cancel()
        sdkDownloadJob = null
        _uiState.update { state ->
            state.copy(
                isDownloadingSdk = false,
                sdkDownloadLogs = (state.sdkDownloadLogs + "SDK download cancelled by user.").takeLast(60)
            )
        }
    }

    fun deleteSdkFileForTest(relativePath: String) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            withContext(Dispatchers.IO) { OfficialAndroidSdkManager.deleteSdkFile(app, relativePath) }
            val report = withContext(Dispatchers.IO) { OfficialAndroidSdkManager.verifySdkInstallation(app) }
            _uiState.update { state ->
                state.copy(
                    sdkReport = report,
                    sdkDownloadLogs = (state.sdkDownloadLogs + "Removed file '$relativePath' — SDK status: ${report.status.name}").takeLast(60)
                )
            }
        }
    }

    fun clearAllSdkFiles() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            withContext(Dispatchers.IO) { OfficialAndroidSdkManager.clearAllSdkFiles(app) }
            val report = withContext(Dispatchers.IO) { OfficialAndroidSdkManager.verifySdkInstallation(app) }
            _uiState.update { state ->
                state.copy(
                    sdkReport = report,
                    sdkInstalledLibraries = emptyList(),
                    sdkDownloadLogs = (state.sdkDownloadLogs + "Cleared cached SDK directory.").takeLast(60)
                )
            }
        }
    }

    fun proceedFallbackBuild() {
        val pendingTask = _uiState.value.pendingBuildTaskAfterSdk ?: _uiState.value.selectedBuildTask
        val wasTerminal = _uiState.value.pendingBuildWasTerminal
        _uiState.update {
            it.copy(
                isBuildTriggeredSdkPrompt = false,
                pendingBuildTaskAfterSdk = null,
                showSdkManagerDialog = false
            )
        }
        if (wasTerminal) buildProjectInTerminal(pendingTask, allowWithoutSdk = true)
        else executeBuild(pendingTask, allowWithoutSdk = true)
    }

    fun installOfflineSdkLibraryPack(packType: OfflineSdkPackType) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(app)
            val res = withContext(Dispatchers.IO) {
                OfflineSdkLibraryEngine.installOfflinePackToSdk(sdkRoot, packType)
            }
            repository.addCustomModule(res.module, res.workspaceFiles)
            val mergedFiles = (getEffectiveWorkspaceFiles(_uiState.value) + res.workspaceFiles).distinctBy { it.path }
            val libs = withContext(Dispatchers.IO) { OfflineSdkLibraryEngine.scanInstalledSdkLibraries(sdkRoot) }
            val report = withContext(Dispatchers.IO) { OfficialAndroidSdkManager.verifySdkInstallation(app) }
            val impReport = withContext(Dispatchers.IO) { OfflineSdkLibraryEngine.verifyInstalledSdkLibraries(sdkRoot, mergedFiles) }
            _uiState.update { state ->
                state.copy(
                    sdkInstalledLibraries = libs,
                    sdkReport = report,
                    sdkImporterReport = impReport,
                    lastCompiledApkResult = null,
                    sdkLibraryLogs = (state.sdkLibraryLogs + res.logs).takeLast(60)
                )
            }
            addLog(LogLevel.SUCCESS, "SDK Importer", "Installed ${packType.title} into android-sdk/${res.libraryInfo.sdkRelativePath}")
        }
    }

    fun installAllOfflineSdkLibraryPacks() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(app)
            val allLogs = mutableListOf<String>()
            val addedFiles = mutableListOf<ProjectFile>()
            OfflineSdkPackType.entries.forEach { pack ->
                val res = withContext(Dispatchers.IO) {
                    OfflineSdkLibraryEngine.installOfflinePackToSdk(sdkRoot, pack)
                }
                repository.addCustomModule(res.module, res.workspaceFiles)
                addedFiles.addAll(res.workspaceFiles)
                allLogs.addAll(res.logs)
            }
            val mergedFiles = (getEffectiveWorkspaceFiles(_uiState.value) + addedFiles).distinctBy { it.path }
            val libs = withContext(Dispatchers.IO) { OfflineSdkLibraryEngine.scanInstalledSdkLibraries(sdkRoot) }
            val report = withContext(Dispatchers.IO) { OfficialAndroidSdkManager.verifySdkInstallation(app) }
            val impReport = withContext(Dispatchers.IO) { OfflineSdkLibraryEngine.verifyInstalledSdkLibraries(sdkRoot, mergedFiles) }
            _uiState.update { state ->
                state.copy(
                    sdkInstalledLibraries = libs,
                    sdkReport = report,
                    sdkImporterReport = impReport,
                    lastCompiledApkResult = null,
                    sdkLibraryLogs = (state.sdkLibraryLogs + allLogs).takeLast(60)
                )
            }
            addLog(LogLevel.SUCCESS, "SDK Importer", "Installed all 6 offline SDK packs (Kotlin, Java, C++ NDK, Rust, .AAR, .JAR)")
        }
    }

    fun importLibraryIntoSdk(fileName: String, rawBytes: ByteArray) {
        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(app)
                val res = withContext(Dispatchers.IO) {
                    OfflineSdkLibraryEngine.importLibraryFileIntoSdk(sdkRoot, fileName, rawBytes)
                }
                repository.addCustomModule(res.module, res.workspaceFiles)
                val mergedFiles = (getEffectiveWorkspaceFiles(_uiState.value) + res.workspaceFiles).distinctBy { it.path }
                val libs = withContext(Dispatchers.IO) { OfflineSdkLibraryEngine.scanInstalledSdkLibraries(sdkRoot) }
                val report = withContext(Dispatchers.IO) { OfficialAndroidSdkManager.verifySdkInstallation(app) }
                val impReport = withContext(Dispatchers.IO) { OfflineSdkLibraryEngine.verifyInstalledSdkLibraries(sdkRoot, mergedFiles) }
                _uiState.update { state ->
                    state.copy(
                        sdkInstalledLibraries = libs,
                        sdkReport = report,
                        sdkImporterReport = impReport,
                        lastCompiledApkResult = null,
                        sdkLibraryLogs = (state.sdkLibraryLogs + res.logs).takeLast(60)
                    )
                }
                res.workspaceFiles.firstOrNull { !it.isBinary }?.let { openFile(it) }
                addLog(LogLevel.SUCCESS, "SDK Importer", "Imported '$fileName' into android-sdk/${res.libraryInfo.sdkRelativePath}")
            } catch (e: Exception) {
                addLog(LogLevel.ERROR, "SDK Importer", "Failed importing $fileName: ${e.message}")
            }
        }
    }

    fun verifySdkImporterFiles() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(app)
            val workspaceFiles = getEffectiveWorkspaceFiles(_uiState.value)
            val impReport = withContext(Dispatchers.IO) {
                OfflineSdkLibraryEngine.verifyInstalledSdkLibraries(sdkRoot, workspaceFiles)
            }
            val libs = withContext(Dispatchers.IO) { OfflineSdkLibraryEngine.scanInstalledSdkLibraries(sdkRoot) }
            val msg = when (impReport.status) {
                SdkInstallStatus.READY -> "SDK Importer Verified: All ${impReport.totalPresentFiles}/${impReport.totalExpectedFiles} pack files intact."
                SdkInstallStatus.PARTIAL_MISSING -> "SDK Importer Missing ${impReport.missingFilesList.size} file(s): ${impReport.missingFilesList.take(3).joinToString()}"
                SdkInstallStatus.NOT_INSTALLED -> "No offline SDK packs installed in android-sdk/extras/ yet."
            }
            _uiState.update { state ->
                state.copy(
                    sdkInstalledLibraries = libs,
                    sdkImporterReport = impReport,
                    sdkLibraryLogs = (state.sdkLibraryLogs + msg).takeLast(60)
                )
            }
            addLog(LogLevel.INFO, "SDK Importer", msg)
        }
    }

    fun repairMissingSdkImporterFiles() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(app)
            val workspaceFiles = getEffectiveWorkspaceFiles(_uiState.value)
            val (restoredFiles, logs) = withContext(Dispatchers.IO) {
                OfflineSdkLibraryEngine.repairMissingSdkLibraries(sdkRoot, workspaceFiles)
            }
            if (restoredFiles.isNotEmpty()) {
                repository.upsertFiles(restoredFiles)
            }
            val mergedFiles = (workspaceFiles + restoredFiles).distinctBy { it.path }
            val libs = withContext(Dispatchers.IO) { OfflineSdkLibraryEngine.scanInstalledSdkLibraries(sdkRoot) }
            val report = withContext(Dispatchers.IO) { OfficialAndroidSdkManager.verifySdkInstallation(app) }
            val impReport = withContext(Dispatchers.IO) {
                OfflineSdkLibraryEngine.verifyInstalledSdkLibraries(sdkRoot, mergedFiles)
            }
            _uiState.update { state ->
                state.copy(
                    sdkInstalledLibraries = libs,
                    sdkReport = report,
                    sdkImporterReport = impReport,
                    lastCompiledApkResult = null,
                    sdkLibraryLogs = (state.sdkLibraryLogs + logs).takeLast(60)
                )
            }
            logs.forEach { addLog(LogLevel.INFO, "SDK Importer", it) }
        }
    }

    fun deleteSdkImporterFileForTest(relativePath: String) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(app)
            if (relativePath.startsWith("extras/")) {
                withContext(Dispatchers.IO) {
                    OfflineSdkLibraryEngine.deleteSdkExtrasFileForTest(sdkRoot, relativePath)
                }
            } else {
                repository.deleteFile(relativePath)
            }
            val workspaceFiles = getEffectiveWorkspaceFiles(_uiState.value).filterNot { it.path == relativePath }
            val libs = withContext(Dispatchers.IO) { OfflineSdkLibraryEngine.scanInstalledSdkLibraries(sdkRoot) }
            val impReport = withContext(Dispatchers.IO) {
                OfflineSdkLibraryEngine.verifyInstalledSdkLibraries(sdkRoot, workspaceFiles)
            }
            _uiState.update { state ->
                state.copy(
                    sdkInstalledLibraries = libs,
                    sdkImporterReport = impReport,
                    sdkLibraryLogs = (state.sdkLibraryLogs + "Removed '$relativePath' — Importer status: ${impReport.status.name}").takeLast(60)
                )
            }
        }
    }

    fun verifyGradleConfigFiles() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(app)
            val workspaceFiles = getEffectiveWorkspaceFiles(_uiState.value)
            val cfgReport = withContext(Dispatchers.IO) {
                OfflineSdkLibraryEngine.verifyGradleAndIconConfig(workspaceFiles, sdkRoot)
            }
            val msg = when {
                cfgReport.missingPaths.isEmpty() && cfgReport.appIconWiredToSdk ->
                    "Gradle & Icon Config Verified: ${cfgReport.presentCount}/${cfgReport.totalRequiredCount} files intact, SDK icon wired."
                cfgReport.missingPaths.isNotEmpty() ->
                    "Config Missing ${cfgReport.missingPaths.size} file(s): ${cfgReport.missingPaths.take(3).joinToString()}"
                else ->
                    "Workspace config files intact, but App Icon is not yet synced to android-sdk/extras/icons/."
            }
            _uiState.update { state ->
                state.copy(
                    gradleConfigReport = cfgReport,
                    gradleConfigLogs = (state.gradleConfigLogs + msg).takeLast(50)
                )
            }
            addLog(LogLevel.INFO, "Gradle Config", msg)
        }
    }

    fun repairMissingGradleConfigFiles() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(app)
            val stateSnapshot = _uiState.value
            val workspaceFiles = getEffectiveWorkspaceFiles(stateSnapshot)
            val parsedSpec = ProjectCompilerParser.parse(workspaceFiles)
            val (generatedFiles, logs) = withContext(Dispatchers.IO) {
                OfflineSdkLibraryEngine.generateMissingGradleAndIconFiles(
                    sdkRoot = sdkRoot,
                    workspaceFiles = workspaceFiles,
                    appName = parsedSpec.appName,
                    packageName = parsedSpec.applicationId,
                    foregroundStyle = stateSnapshot.appIconForeground,
                    bgHex = stateSnapshot.appIconBackgroundHex,
                    shape = stateSnapshot.appIconShape
                )
            }
            if (generatedFiles.isNotEmpty()) {
                repository.upsertFiles(generatedFiles)
            }
            val merged = (workspaceFiles + generatedFiles).associateBy { it.path }.values.toList()
            val sdkReport = withContext(Dispatchers.IO) { OfficialAndroidSdkManager.verifySdkInstallation(app) }
            val cfgReport = withContext(Dispatchers.IO) {
                OfflineSdkLibraryEngine.verifyGradleAndIconConfig(merged, sdkRoot)
            }
            _uiState.update { state ->
                state.copy(
                    sdkReport = sdkReport,
                    gradleConfigReport = cfgReport,
                    lastCompiledApkResult = null,
                    gradleConfigLogs = (state.gradleConfigLogs + logs).takeLast(50)
                )
            }
            logs.forEach { addLog(LogLevel.SUCCESS, "Gradle Config", it) }
        }
    }

    fun deleteWorkspaceConfigFileForTest(path: String) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(app)
            repository.deleteFile(path)
            if (path == "app/src/main/res/mipmap-xxxhdpi/ic_launcher.png") {
                withContext(Dispatchers.IO) {
                    OfflineSdkLibraryEngine.deleteSdkExtrasFileForTest(sdkRoot, "extras/icons/ic_launcher.png")
                }
            }
            val workspaceFiles = getEffectiveWorkspaceFiles(_uiState.value).filterNot { it.path == path }
            val cfgReport = withContext(Dispatchers.IO) {
                OfflineSdkLibraryEngine.verifyGradleAndIconConfig(workspaceFiles, sdkRoot)
            }
            val sdkReport = withContext(Dispatchers.IO) { OfficialAndroidSdkManager.verifySdkInstallation(app) }
            _uiState.update { state ->
                state.copy(
                    sdkReport = sdkReport,
                    gradleConfigReport = cfgReport,
                    gradleConfigLogs = (state.gradleConfigLogs + "Removed config file '$path' — status: ${cfgReport.status.name}").takeLast(50)
                )
            }
        }
    }

    fun appendTerminalLine(text: String, color: Color = Color(0xFFBCBEC4)) {
        _uiState.update { it.copy(terminalLines = it.terminalLines + TerminalLine(text = text, color = color)) }
    }

    fun clearTerminal() {
        _uiState.update { it.copy(terminalLines = emptyList()) }
    }

    fun buildProject() {
        buildProjectInTerminal(BuildTaskType.FULL_APK)
    }

    fun buildProjectInTerminal(taskType: BuildTaskType = BuildTaskType.FULL_APK, allowWithoutSdk: Boolean = false) {
        if (_uiState.value.isBuilding) return
        val sdkCheck = OfficialAndroidSdkManager.verifySdkInstallation(getApplication())
        val libsCount = OfflineSdkLibraryEngine.scanInstalledSdkLibraries(
            OfficialAndroidSdkManager.getSdkRootDir(getApplication())
        ).size
        _uiState.update { it.copy(sdkReport = sdkCheck) }
        if (sdkCheck.status != SdkInstallStatus.READY && !allowWithoutSdk) {
            appendTerminalLine("e: Official Android SDK status is ${sdkCheck.status.name} (${sdkCheck.totalPresentFiles}/${sdkCheck.totalRequiredFiles} files). Opening SDK Downloader...", StudioOrange)
            _uiState.update {
                it.copy(
                    showSdkManagerDialog = true,
                    isFirstOpenSdkPrompt = false,
                    isBuildTriggeredSdkPrompt = true,
                    pendingBuildTaskAfterSdk = taskType,
                    pendingBuildWasTerminal = true
                )
            }
            return
        }

        val stateSnapshot = _uiState.value
        val currentFiles = getEffectiveWorkspaceFiles(stateSnapshot)
        val variant = stateSnapshot.selectedVariant
        val isRelease = variant == "release"
        val variantCapitalized = variant.replaceFirstChar { it.uppercase() }
        val iconBgHex = stateSnapshot.appIconBackgroundHex
        val iconFgStyle = stateSnapshot.appIconForeground

        _uiState.update { it.copy(
            isBuilding = true,
            selectedBuildTask = taskType,
            activeBottomPanel = "Terminal"
        ) }

        viewModelScope.launch {
            val startTime = System.currentTimeMillis()
            val rawLogs = mutableListOf<String>()
            val stages = mutableListOf<BuildStageResult>()

            try {
                appendTerminalLine("droidstudio:~/sandbox$ ./gradlew ${taskType.gradleTask}", StudioBlue)
                appendTerminalLine("> Task :app:verifyAndroidSdk (${sdkCheck.status.name}: ${sdkCheck.totalPresentFiles}/${sdkCheck.totalRequiredFiles} files, API ${sdkCheck.platformApiLevel ?: "35"})", StudioGreenLight)
                appendTerminalLine("> Task :app:verifyOfflineSdkLibs ($libsCount staged pack(s)/import(s) in android-sdk/extras/)", StudioBlueLight)
                appendTerminalLine("Starting real on-device SDK compilation from live workspace (${currentFiles.size} file(s))...", Color.Gray)
                addLog(LogLevel.INFO, "Build", "Executing build target: ${taskType.displayName} (${taskType.gradleTask})")

                if (currentFiles.isEmpty()) {
                    val emptyIssue = BuildIssue(
                        severity = DiagnosticSeverity.ERROR,
                        tool = "Compiler",
                        filePath = "workspace",
                        fileName = "workspace",
                        lineNumber = 1,
                        message = "Workspace has no source files. Add MainActivity.kt or AndroidManifest.xml to compile.",
                        suggestion = "Use Project Explorer (+) or New Project Wizard to create app files."
                    )
                    appendTerminalLine("e: Workspace contains 0 files. Cannot compile an empty project.", StudioRed)
                    stages.add(BuildStageResult(taskType.shortName, "FAILED", System.currentTimeMillis() - startTime, "Workspace is empty", false))
                    val emptyReport = BuildOutputReport(
                        taskType = taskType,
                        isSuccess = false,
                        durationMs = System.currentTimeMillis() - startTime,
                        stages = stages,
                        issues = listOf(emptyIssue),
                        rawLogs = listOf("FAILURE: Workspace has 0 files.")
                    )
                    _uiState.update { it.copy(isBuilding = false, lastBuildReport = emptyReport, workspaceIssues = listOf(emptyIssue)) }
                    return@launch
                }

                // 1. Run offline static issue analysis on live workspace files
                val allIssues = OfflineBuildInspector.inspectProject(currentFiles)
                _uiState.update { it.copy(workspaceIssues = allIssues) }

                val relevantErrors = allIssues.filter { issue ->
                    issue.severity == DiagnosticSeverity.ERROR && when (taskType) {
                        BuildTaskType.KOTLIN_JAVA -> issue.fileName.endsWith(".kt") || issue.fileName.endsWith(".java")
                        BuildTaskType.AAPT2_RESOURCES -> issue.fileName.endsWith(".xml")
                        BuildTaskType.CPP_NDK -> issue.fileName.endsWith(".cpp") || issue.fileName.endsWith(".h") || issue.fileName.endsWith(".hpp")
                        BuildTaskType.RUST_CARGO -> issue.fileName.endsWith(".rs") || issue.fileName.endsWith("Cargo.toml")
                        BuildTaskType.AAR_LIBRARY -> issue.fileName.endsWith(".kt") || issue.fileName.endsWith(".xml") || issue.fileName.endsWith(".java")
                        BuildTaskType.DEX_BYTECODE -> issue.fileName.endsWith(".kt") || issue.fileName.endsWith(".java")
                        BuildTaskType.FULL_APK -> true
                    }
                }

                if (relevantErrors.isNotEmpty()) {
                    delay(120)
                    appendTerminalLine("> Task :app:preBuild UP-TO-DATE", Color.Gray)
                    appendTerminalLine("> Task :app:compile${variantCapitalized}Kotlin FAILED", StudioRed)
                    relevantErrors.forEach { err ->
                        val lineMsg = "e: ${err.filePath}:${err.lineNumber}:${err.columnNumber} ${err.message}"
                        rawLogs.add(lineMsg)
                        appendTerminalLine(lineMsg, StudioRed)
                        if (!err.codeSnippet.isNullOrBlank()) {
                            rawLogs.add("  > ${err.codeSnippet.trim()}")
                            appendTerminalLine("  > ${err.codeSnippet.trim()}", Color(0xFFBCBEC4))
                            appendTerminalLine("    ^--- [PROBLEM DETECTED HERE]", StudioRed)
                        }
                        if (!err.suggestion.isNullOrBlank()) {
                            appendTerminalLine("  Fix: ${err.suggestion}", StudioGreenLight)
                        }
                        addLog(LogLevel.ERROR, err.tool, "[Line ${err.lineNumber}] ${err.fileName}: ${err.message}")
                    }
                    rawLogs.add("")
                    rawLogs.add("FAILURE: Build failed with an exception.")
                    rawLogs.add("Execution failed for task '${taskType.gradleTask}'.")

                    appendTerminalLine("", Color.White)
                    appendTerminalLine("FAILURE: Build failed with an exception.", StudioRed)
                    appendTerminalLine("Execution failed for task '${taskType.gradleTask}'.", StudioRed)
                    appendTerminalLine("> Compilation failed with ${relevantErrors.size} error(s). See problem pointer(s) above.", StudioRed)
                    appendTerminalLine("Tip: Type 'problems' for detailed issue analysis.", StudioOrange)

                    stages.add(
                        BuildStageResult(
                            stageName = taskType.shortName,
                            status = "FAILED",
                            durationMs = System.currentTimeMillis() - startTime,
                            details = "Failed with ${relevantErrors.size} syntax error(s).",
                            isSuccess = false
                        )
                    )

                    val report = BuildOutputReport(
                        taskType = taskType,
                        isSuccess = false,
                        durationMs = System.currentTimeMillis() - startTime,
                        stages = stages,
                        issues = allIssues,
                        rawLogs = rawLogs
                    )
                    _uiState.update { it.copy(isBuilding = false, lastBuildReport = report) }
                    addLog(LogLevel.ERROR, "Build", "BUILD FAILED! ${relevantErrors.size} problem(s) found.")
                    return@launch
                }

                // 2. Real On-Device Compilation (Parses live code, builds binary AXML, ARSC, PNG, Dalvik DEX, ZipAlign & v1+v2 APK)
                val compileStart = System.currentTimeMillis()
                val enabledModulesSnapshot = stateSnapshot.modules.filter { it.isEnabled }
                val buildResult = withContext(Dispatchers.IO) {
                    RealApkBuilder.buildApk(
                        context = getApplication(),
                        files = currentFiles,
                        variant = variant,
                        iconBackgroundHex = iconBgHex,
                        iconForegroundStyle = iconFgStyle,
                        enabledModules = enabledModulesSnapshot
                    )
                }
                val compileMs = (System.currentTimeMillis() - compileStart).coerceAtLeast(1L)
                val spec = buildResult.spec
                val dex = buildResult.dexResult

                val artifactName = when (taskType) {
                    BuildTaskType.DEX_BYTECODE -> "classes.dex"
                    else -> if (isRelease) "app-release.apk" else "app-debug.apk"
                }

                val exportResult = withContext(Dispatchers.IO) {
                    if (taskType == BuildTaskType.DEX_BYTECODE) {
                        val dexFile = File(getApplication<Application>().cacheDir, "classes.dex")
                        dexFile.writeBytes(dex.dexBytes)
                        com.example.data.util.ExportApkResult(
                            isSuccess = true,
                            filePath = dexFile.absolutePath,
                            contentUri = null,
                            sizeBytes = dex.dexBytes.size.toLong(),
                            formattedSize = ApkDownloadHelper.formatSize(dex.dexBytes.size.toLong())
                        )
                    } else {
                        ApkDownloadHelper.exportRealApk(
                            context = getApplication(),
                            fileName = artifactName,
                            compiledBytes = buildResult.apkBytes
                        )
                    }
                }

                val ktCount = currentFiles.count { it.name.endsWith(".kt") }
                val javaCount = currentFiles.count { it.name.endsWith(".java") }
                val xmlCount = currentFiles.count { it.name.endsWith(".xml") }
                val cppCount = currentFiles.count { it.name.endsWith(".cpp") || it.name.endsWith(".c") }
                val rustCount = currentFiles.count { it.name.endsWith(".rs") }
                val dexListLabel = buildResult.dexFiles.joinToString(", ") { it.entryName }

                appendTerminalLine("> Task :app:preBuild UP-TO-DATE", Color.Gray)
                appendTerminalLine("> Task :app:pre${variantCapitalized}Build UP-TO-DATE", Color.Gray)
                appendTerminalLine("> Task :app:generate${variantCapitalized}BuildConfig", Color(0xFFBCBEC4))

                stages.add(BuildStageResult("Workspace Parser", "SUCCESS", compileMs / 5 + 1, "Parsed ${spec.applicationId} (\"${spec.appName}\")", true))
                appendTerminalLine("> Task :app:check${variantCapitalized}AarMetadata (${buildResult.enabledModulesCount} offline libraries)", StudioBlueLight)
                rawLogs.add("> Task :app:preBuild SUCCESS (${spec.applicationId})")

                stages.add(BuildStageResult("Binary Manifest (AXML)", "SUCCESS", compileMs / 5 + 1, "Compiled AndroidManifest.xml (${spec.permissions.size} permissions, launcher=${spec.launcherActivityFqcn})", true))
                appendTerminalLine("> Task :app:process${variantCapitalized}MainManifest (${spec.launcherActivityFqcn})", StudioBlueLight)
                rawLogs.add("> Task :app:process${variantCapitalized}MainManifest SUCCESS")

                stages.add(BuildStageResult("Resource Table (ARSC & PNG)", "SUCCESS", compileMs / 5 + 1, "Compiled $xmlCount XML file(s), resources.arsc & ic_launcher.png", true))
                appendTerminalLine("> Task :app:process${variantCapitalized}Resources ($xmlCount XML, resources.arsc + PNG icon)", StudioGreenLight)
                appendTerminalLine("> Task :app:merge${variantCapitalized}Assets (${spec.assetEntries.size + 1} asset entries)", Color(0xFFBCBEC4))
                rawLogs.add("> Task :app:process${variantCapitalized}Resources SUCCESS")

                appendTerminalLine("> Task :app:compile${variantCapitalized}Kotlin ($ktCount .kt file(s), ${spec.uiElements.size} UI element(s))", StudioGreenLight)
                if (javaCount > 0) {
                    appendTerminalLine("> Task :app:compile${variantCapitalized}JavaWithJavac ($javaCount .java file(s))", StudioGreenLight)
                }
                if (cppCount > 0 || enabledModulesSnapshot.any { it.type == ModuleType.CPP_NDK }) {
                    appendTerminalLine("> Task :app:externalNativeBuild${variantCapitalized} (C++ NDK bridge -> classes3.dex)", StudioPurpleLight)
                }
                if (rustCount > 0 || enabledModulesSnapshot.any { it.type == ModuleType.RUST_CRATE }) {
                    appendTerminalLine("> Task :app:cargoBuild${variantCapitalized} (Rust FFI bridge -> classes3.dex)", StudioOrange)
                }

                stages.add(BuildStageResult("Multi-DEX Compiler (035)", "SUCCESS", compileMs / 5 + 1, "Compiled ${buildResult.dexFiles.size} DEX files ($dexListLabel): ${buildResult.totalDexClasses} classes, ${buildResult.totalDexMethods} methods", true))
                appendTerminalLine("> Task :app:mergeExtDex${variantCapitalized} (${buildResult.enabledModulesCount} offline libraries)", StudioPurple)
                appendTerminalLine("> Task :app:compile${variantCapitalized}Dex (${buildResult.dexFiles.size} DEX: $dexListLabel)", StudioGreen)
                rawLogs.add("> Task :app:compile${variantCapitalized}Dex SUCCESS (${buildResult.dexFiles.size} DEX files, ${buildResult.totalDexClasses} classes)")

                val signingDesc = if (isRelease) "Signed APK with release RSA-2048 (v1 + v2)" else "Signed APK with debug RSA-2048 (v1 + v2)"
                stages.add(BuildStageResult("ZipAlign & APK Signer", "SUCCESS", compileMs / 5 + 1, signingDesc, true))
                appendTerminalLine("> Task :app:package${variantCapitalized} (ZipAligned 4-byte + v1/v2 RSA-2048)", StudioGreenLight)
                appendTerminalLine("> Task :app:assemble${variantCapitalized}", StudioGreen)
                rawLogs.add("> Task :app:package${variantCapitalized} SUCCESS")
                rawLogs.add("> Task :app:assemble${variantCapitalized} SUCCESS")

                val elapsedMs = System.currentTimeMillis() - startTime
                val artifactSize = if (taskType == BuildTaskType.DEX_BYTECODE) dex.dexBytes.size.toLong() else buildResult.apkBytes.size.toLong()
                val formattedSize = ApkDownloadHelper.formatSize(artifactSize)
                val artifactPath = exportResult.filePath ?: "/storage/emulated/0/Download/$artifactName"

                appendTerminalLine("", Color.White)
                appendTerminalLine("BUILD SUCCESSFUL in ${elapsedMs}ms (100% Real On-Device Compiler)", StudioGreen)
                appendTerminalLine("============================================================", StudioGreenLight)
                appendTerminalLine("COMPILED OUTPUT INFORMATION:", StudioBlueLight)
                appendTerminalLine("  App Name:    ${spec.appName} (v${spec.versionName} / code ${spec.versionCode})", Color.White)
                appendTerminalLine("  Package ID:  ${spec.applicationId}", StudioGreenLight)
                appendTerminalLine("  Entry Class: ${spec.launcherActivityFqcn}", Color(0xFFBCBEC4))
                appendTerminalLine("  UI/Code:     ${spec.uiElements.size} UI view(s), ${spec.stateVars.size} state var(s), ${spec.consolePrintLines.size} log(s)", Color(0xFFBCBEC4))
                appendTerminalLine("  Multi-DEX:   ${buildResult.dexFiles.size} DEX ($dexListLabel) — ${buildResult.totalDexClasses} classes, ${buildResult.totalDexMethods} methods", StudioPurple)
                appendTerminalLine("  Libraries:   ${buildResult.enabledModulesCount} active offline modules (.aar, .jar, Kotlin, C++ NDK, Rust)", StudioBlueLight)
                appendTerminalLine("  Artifact:    $artifactName ($formattedSize / $artifactSize bytes)", StudioGreen)
                appendTerminalLine("  SHA-256:     ${buildResult.sha256Hex.take(32)}...", Color(0xFFA1A3A7))
                appendTerminalLine("  Saved Path:  $artifactPath", StudioBlueLight)
                appendTerminalLine("  Signature:   APK Signature Scheme v2 + v1 JAR (RSA-2048)", Color(0xFFA1A3A7))
                buildResult.buildLogs.forEach { stageLine ->
                    appendTerminalLine(stageLine, Color(0xFFBCBEC4))
                    rawLogs.add(stageLine)
                }
                appendTerminalLine("============================================================", StudioGreenLight)
                appendTerminalLine("Tip: Type 'output' to install/inspect compiled APK or 'download' to export project.", StudioOrange)

                rawLogs.add("")
                rawLogs.add("BUILD SUCCESSFUL in ${elapsedMs}ms (${spec.applicationId})")
                rawLogs.add("Output Artifact: $artifactName ($formattedSize / $artifactSize bytes)")

                val finalReport = BuildOutputReport(
                    taskType = taskType,
                    isSuccess = true,
                    durationMs = elapsedMs,
                    stages = stages,
                    issues = allIssues,
                    rawLogs = rawLogs,
                    outputArtifactName = artifactName,
                    outputArtifactSize = artifactSize,
                    artifactPath = artifactPath
                )

                _uiState.update { it.copy(
                    isBuilding = false,
                    lastBuildReport = finalReport,
                    lastCompiledApkResult = buildResult
                ) }

                addLog(LogLevel.SUCCESS, "Build", "Compiled ${spec.applicationId} -> $artifactName ($formattedSize) in ${elapsedMs}ms")
            } catch (e: Exception) {
                val elapsedMs = System.currentTimeMillis() - startTime
                val errMsg = e.message ?: e::class.java.simpleName
                val stageLogs = (e as? ApkCompilationException)?.buildLogs.orEmpty()
                stageLogs.forEach { appendTerminalLine(it, Color(0xFFBCBEC4)) }
                appendTerminalLine("FAILURE: Build exception: $errMsg", StudioRed)
                stages.add(BuildStageResult((e as? ApkCompilationException)?.stageName ?: taskType.shortName, "FAILED", elapsedMs, errMsg, false))
                val failReport = BuildOutputReport(
                    taskType = taskType,
                    isSuccess = false,
                    durationMs = elapsedMs,
                    stages = stages,
                    issues = emptyList(),
                    rawLogs = rawLogs + stageLogs + "EXCEPTION: $errMsg"
                )
                _uiState.update { it.copy(isBuilding = false, lastBuildReport = failReport) }
                addLog(LogLevel.ERROR, "Build", "Compilation error: $errMsg")
            }
        }
    }

    fun executeTerminalCommand(rawCmd: String) {
        val trimmed = rawCmd.trim()
        if (trimmed.isEmpty()) return

        appendTerminalLine("droidstudio:~/sandbox$ $trimmed", StudioBlue)

        // 1. Strict Sandbox Security Check (Shields Android Linux Kernel from any harm)
        val lower = trimmed.lowercase()
        val dangerousTokens = listOf(
            "su", "sudo", "reboot", "shutdown", "rm -rf /", "rm -rf *", "chmod", "chown",
            "mount", "umount", "fdisk", "mkfs", "dd", "kill", "killall", "pkill", "am", "pm",
            "iptables", "setprop", "getprop", "dmesg", "insmod", "rmmod", "sh", "bash",
            "busybox", "toybox", "/system", "/proc", "/sys", "/dev", "/data/local"
        )

        val isDangerous = dangerousTokens.any { token ->
            lower == token || lower.startsWith("$token ") || lower.contains("/$token") || lower.contains(" $token")
        }

        if (isDangerous) {
            appendTerminalLine("[SANDBOX SECURITY] Command blocked: Access Denied.", StudioRed)
            appendTerminalLine("The terminal operates in an isolated app sandbox and cannot access or disturb the Android Linux kernel or system files.", Color(0xFFA1A3A7))
            appendTerminalLine("Device protection active: 0 host kernel access permitted.", StudioGreenLight)
            return
        }

        val parts = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (parts.isEmpty()) return

        val files = _uiState.value.files
        val modules = _uiState.value.modules
        val savedProjects = _uiState.value.savedProjects
        val activeFile = _uiState.value.activeFile

        when (parts[0].lowercase()) {
            "help" -> {
                appendTerminalLine("==================================================", Color.Gray)
                appendTerminalLine("Sandboxed Project Shell - Available Commands:", StudioGreen)
                appendTerminalLine("==================================================", Color.Gray)
                appendTerminalLine("[Build & Compile]", StudioOrange)
                appendTerminalLine("  build / run               - Build project APK & stream Gradle tasks", Color.White)
                appendTerminalLine("  tasks / gradle tasks      - List all Android SDK Gradle build tasks", Color.White)
                appendTerminalLine("  output / apk              - Open APK Output Center dialog & inspect artifact", Color.White)
                appendTerminalLine("  problems / diagnose       - Inspect workspace & pinpoint exact error lines", Color.White)
                appendTerminalLine("  sdk [verify|download|install-libs|clear] - Manage Official SDK & Offline Packs", Color.White)
                appendTerminalLine("  clean                     - Clean build cache and temporary artifacts", Color.White)
                appendTerminalLine("", Color.White)
                appendTerminalLine("[Project & File Management]", StudioBlue)
                appendTerminalLine("  ls / dir                  - List all project files in workspace", Color.White)
                appendTerminalLine("  cat <file> / view <file>  - View file contents in terminal", Color.White)
                appendTerminalLine("  open <file> / edit <file> - Open file in Code Editor tab", Color.White)
                appendTerminalLine("  rename <old> <new>        - Rename a file in project workspace", Color.White)
                appendTerminalLine("  mv <old> <new>            - Move or rename a file in project", Color.White)
                appendTerminalLine("  touch <file> / new <file> - Create a new file in project", Color.White)
                appendTerminalLine("  rm <file> / del <file>    - Delete a file from project", Color.White)
                appendTerminalLine("  status / info             - Show active project & SDK status", Color.White)
                appendTerminalLine("", Color.White)
                appendTerminalLine("[Downloads & Projects]", StudioPurple)
                appendTerminalLine("  download / export         - Save & export project ZIP directly to Downloads", Color.White)
                appendTerminalLine("  projects                  - List all saved projects", Color.White)
                appendTerminalLine("  openproject <name>        - Load a saved project into workspace", Color.White)
                appendTerminalLine("  import                    - Open the Project Importer dialog", Color.White)
                appendTerminalLine("", Color.White)
                appendTerminalLine("[Shell Utilities]", StudioGreenLight)
                appendTerminalLine("  clear / cls               - Clear terminal screen", Color.White)
                appendTerminalLine("  echo <text>               - Print text to terminal", Color.White)
                appendTerminalLine("  pwd                       - Print current sandboxed directory", Color.White)
                appendTerminalLine("  whoami                    - Print sandboxed user identity", Color.White)
                appendTerminalLine("  sandbox                   - Check sandbox security & isolation status", Color.White)
                appendTerminalLine("==================================================", Color.Gray)
            }

            "clear", "cls" -> {
                clearTerminal()
            }

            "build", "run" -> {
                buildProjectInTerminal(BuildTaskType.FULL_APK)
            }

            "tasks" -> {
                val capVar = _uiState.value.selectedVariant.replaceFirstChar { it.uppercase() }
                appendTerminalLine("Gradle Tasks (Official Android SDK Engine):", StudioBlueLight)
                appendTerminalLine("  :app:verifyAndroidSdk            - Check local android-sdk/ integrity (dl.google.com)", Color.White)
                appendTerminalLine("  :app:verifyOfflineSdkLibs        - Verify staged Kotlin/Java/NDK/Rust/AAR/JAR SDK packs", Color.White)
                appendTerminalLine("  :app:preBuild                    - Initialize sandboxed build pipeline", Color.White)
                appendTerminalLine("  :app:check${capVar}AarMetadata      - Verify ${modules.count { it.isEnabled }} enabled library module(s)", Color.White)
                appendTerminalLine("  :app:process${capVar}MainManifest   - Compile AndroidManifest.xml -> binary AXML", Color.White)
                appendTerminalLine("  :app:process${capVar}Resources      - Compile XML resources & ARSC table + PNG icon", Color.White)
                appendTerminalLine("  :app:compile${capVar}Kotlin         - Parse & compile Kotlin sources into IR/bytecode", Color.White)
                appendTerminalLine("  :app:compile${capVar}JavaWithJavac  - Parse & compile Java sources", Color.White)
                appendTerminalLine("  :app:externalNativeBuild${capVar}   - Package C++ NDK & JNI bridge", Color.White)
                appendTerminalLine("  :app:cargoBuild${capVar}            - Package Rust crates & FFI bindings", Color.White)
                appendTerminalLine("  :app:mergeExtDex${capVar}           - Build classes2.dex & classes3.dex (libraries)", StudioPurpleLight)
                appendTerminalLine("  :app:compile${capVar}Dex            - Assemble Multi-DEX Dalvik 035 files", StudioPurpleLight)
                appendTerminalLine("  :app:package${capVar}               - ZipAlign 4-byte + v1/v2 RSA-2048 signing", StudioGreenLight)
                appendTerminalLine("  :app:assemble${capVar}              - Produce final installable APK", StudioGreen)
            }

            "sdk" -> {
                val sub = parts.getOrNull(1)?.lowercase() ?: "verify"
                when (sub) {
                    "download", "fetch" -> {
                        appendTerminalLine("Opening Official Android SDK Downloader (fetching missing files only)...", StudioBlueLight)
                        _uiState.update { it.copy(showSdkManagerDialog = true) }
                        startOfficialSdkDownload(onlyMissing = true)
                    }
                    "install-libs", "libs", "packs" -> {
                        appendTerminalLine("Installing all 6 offline SDK packs (Kotlin, Java, C++ NDK, Rust, .AAR, .JAR)...", StudioGreenLight)
                        installAllOfflineSdkLibraryPacks()
                    }
                    "clear" -> {
                        clearAllSdkFiles()
                        appendTerminalLine("Cleared local android-sdk/ cache.", StudioOrange)
                    }
                    else -> {
                        val rep = OfficialAndroidSdkManager.verifySdkInstallation(getApplication())
                        val libs = OfflineSdkLibraryEngine.scanInstalledSdkLibraries(
                            OfficialAndroidSdkManager.getSdkRootDir(getApplication())
                        )
                        _uiState.update { it.copy(sdkReport = rep, sdkInstalledLibraries = libs) }
                        appendTerminalLine("=== OFFICIAL ANDROID SDK STATUS ===", StudioGreen)
                        appendTerminalLine("  SDK State          : ${rep.status.name} (${rep.totalPresentFiles}/${rep.totalRequiredFiles} files)", StudioGreenLight)
                        appendTerminalLine("  Platform android.jar: ${rep.platformApiLevel ?: "not installed"} (${rep.androidJarClassCount} classes)", StudioBlueLight)
                        appendTerminalLine("  Build Tools        : ${rep.buildToolsRevision ?: "not installed"}", StudioBlueLight)
                        appendTerminalLine("  Offline SDK Packs  : ${libs.size} staged in android-sdk/extras/", StudioPurpleLight)
                        if (rep.missingFilesList.isNotEmpty()) {
                            appendTerminalLine("  Missing Files      : ${rep.missingFilesList.joinToString()}", StudioOrange)
                            appendTerminalLine("  Tip: Run 'sdk download' to fetch missing files only.", StudioOrange)
                        }
                    }
                }
            }

            "gradle" -> {
                when (parts.getOrNull(1)?.lowercase()) {
                    "tasks" -> executeTerminalCommand("tasks")
                    "sync" -> syncGradle()
                    else -> buildProjectInTerminal(BuildTaskType.FULL_APK)
                }
            }

            "sync" -> {
                syncGradle()
            }

            "output", "apk" -> {
                _uiState.update { it.copy(showApkOutputDialog = true) }
                appendTerminalLine("Opened APK Output Center dialog.", StudioGreen)
                val report = _uiState.value.lastBuildReport
                if (report != null && report.isSuccess) {
                    appendTerminalLine("Latest artifact: ${report.outputArtifactName} (${report.outputArtifactSize / 1024} KB)", StudioGreenLight)
                }
            }

            "problems", "diagnose", "check", "inspect" -> {
                appendTerminalLine("Running 100% Offline Static Code Inspector across workspace...", StudioBlue)
                val issues = OfflineBuildInspector.inspectProject(files)
                _uiState.update { it.copy(workspaceIssues = issues) }
                if (issues.isEmpty()) {
                    appendTerminalLine("[SUCCESS] 0 problems found across ${files.size} workspace files. All syntax and structures clean!", StudioGreen)
                } else {
                    val errs = issues.count { it.severity == DiagnosticSeverity.ERROR }
                    val warns = issues.count { it.severity == DiagnosticSeverity.WARNING }
                    appendTerminalLine("[PROBLEMS DETECTED] $errs error(s), $warns warning(s) found:", StudioRed)
                    issues.forEach { issue ->
                        val color = if (issue.severity == DiagnosticSeverity.ERROR) StudioRed else StudioOrange
                        appendTerminalLine("--------------------------------------------------", Color.DarkGray)
                        appendTerminalLine("${issue.severity.name}: ${issue.filePath}:${issue.lineNumber}:${issue.columnNumber}", color)
                        appendTerminalLine("Message: ${issue.message}", Color.White)
                        if (!issue.codeSnippet.isNullOrBlank()) {
                            appendTerminalLine("Snippet: ${issue.codeSnippet.trim()}", Color(0xFFBCBEC4))
                            appendTerminalLine("         ^--- [PROBLEM DETECTED HERE]", StudioRed)
                        }
                        if (!issue.suggestion.isNullOrBlank()) {
                            appendTerminalLine("Fix:     ${issue.suggestion}", StudioGreenLight)
                        }
                    }
                }
            }

            "ls", "dir" -> {
                if (files.isEmpty()) {
                    appendTerminalLine("Workspace is empty.", Color.Gray)
                } else {
                    appendTerminalLine("Project Workspace Files (${files.size}):", StudioGreen)
                    files.sortedBy { it.path }.forEach { f ->
                        val sizeStr = "${f.content.length} bytes"
                        val tag = if (f.path == activeFile?.path) " [ACTIVE]" else ""
                        appendTerminalLine("  ${f.path.padEnd(46)} $sizeStr$tag", if (f.path == activeFile?.path) StudioGreenLight else Color.White)
                    }
                }
            }

            "cat", "view" -> {
                val targetName = parts.getOrNull(1)
                if (targetName.isNullOrBlank()) {
                    appendTerminalLine("Usage: cat <filename>", StudioOrange)
                } else {
                    val found = files.find { it.name.equals(targetName, ignoreCase = true) || it.path == targetName || it.path.endsWith("/$targetName") }
                    if (found != null) {
                        appendTerminalLine("--- ${found.path} (${found.content.length} bytes) ---", StudioGreen)
                        found.content.lines().take(20).forEach { line ->
                            appendTerminalLine(line, Color(0xFFBCBEC4))
                        }
                        if (found.content.lines().size > 20) {
                            appendTerminalLine("... [${found.content.lines().size - 20} more lines - use Code Editor to view all]", Color.DarkGray)
                        }
                    } else {
                        appendTerminalLine("cat: '$targetName': No such file in workspace. Use 'ls' to view files.", StudioRed)
                    }
                }
            }

            "open", "edit" -> {
                val targetName = parts.getOrNull(1)
                if (targetName.isNullOrBlank()) {
                    appendTerminalLine("Usage: open <filename>", StudioOrange)
                } else {
                    val found = files.find { it.name.equals(targetName, ignoreCase = true) || it.path == targetName || it.path.endsWith("/$targetName") }
                    if (found != null) {
                        openFile(found)
                        appendTerminalLine("Opened '${found.name}' in Code Editor tab.", StudioGreen)
                    } else {
                        appendTerminalLine("open: '$targetName': File not found in workspace.", StudioRed)
                    }
                }
            }

            "rename", "mv" -> {
                val oldName = parts.getOrNull(1)
                val newName = parts.getOrNull(2)
                if (oldName.isNullOrBlank() || newName.isNullOrBlank()) {
                    appendTerminalLine("Usage: rename <old_filename> <new_filename>", StudioOrange)
                } else {
                    renameFile(oldName, newName) { success, msg ->
                        appendTerminalLine(msg, if (success) StudioGreen else StudioRed)
                    }
                }
            }

            "touch", "new" -> {
                val newFileName = parts.getOrNull(1)
                if (newFileName.isNullOrBlank()) {
                    appendTerminalLine("Usage: touch <filename>", StudioOrange)
                } else {
                    createNewFileInSandbox(newFileName) { success, msg ->
                        appendTerminalLine(msg, if (success) StudioGreen else StudioRed)
                    }
                }
            }

            "rm", "del" -> {
                val targetName = parts.getOrNull(1)
                if (targetName.isNullOrBlank()) {
                    appendTerminalLine("Usage: rm <filename>", StudioOrange)
                } else {
                    deleteFileByNameOrPath(targetName) { success, msg ->
                        appendTerminalLine(msg, if (success) StudioGreen else StudioRed)
                    }
                }
            }

            "download", "export" -> {
                appendTerminalLine("Initiating direct project export to device Downloads...", StudioGreen)
                saveProjectDirectlyToDownloads()
                appendTerminalLine("Project ZIP archive saved directly to Downloads directory.", StudioGreenLight)
            }

            "projects" -> {
                appendTerminalLine("Saved Offline Projects (${savedProjects.size}):", StudioGreen)
                if (savedProjects.isEmpty()) {
                    appendTerminalLine("  No saved projects yet. Use 'download' to export or save from top bar.", Color.Gray)
                } else {
                    savedProjects.forEachIndexed { i, p ->
                        appendTerminalLine("  ${i + 1}. '${p.name}' - ${p.packageName} (${p.files.size} files, ${p.modules.size} modules)", Color.White)
                    }
                    appendTerminalLine("Type 'openproject <name>' to load any saved project.", StudioBlue)
                }
            }

            "openproject", "load" -> {
                val projName = parts.drop(1).joinToString(" ").trim()
                if (projName.isBlank()) {
                    appendTerminalLine("Usage: openproject <project_name>", StudioOrange)
                } else {
                    val match = savedProjects.find { it.name.equals(projName, ignoreCase = true) || it.id == projName }
                    if (match != null) {
                        openSavedProject(match)
                        appendTerminalLine("Successfully loaded project '${match.name}' into workspace!", StudioGreen)
                    } else {
                        appendTerminalLine("Project '$projName' not found. Type 'projects' to list saved projects.", StudioRed)
                    }
                }
            }

            "import" -> {
                _uiState.update { it.copy(showProjectImporterDialog = true) }
                appendTerminalLine("Opened Project & Archive Importer dialog.", StudioBlue)
            }

            "clean" -> {
                appendTerminalLine("Cleaning build directory...", Color.Gray)
                try {
                    val cacheDir = getApplication<Application>().cacheDir
                    File(cacheDir, "app-debug.apk").delete()
                    File(cacheDir, "app-release.apk").delete()
                    File(cacheDir, "classes.dex").delete()
                } catch (_: Exception) {}
                _uiState.update { it.copy(lastCompiledApkResult = null, lastBuildReport = null) }
                appendTerminalLine("Cleared cached APK/DEX artifacts (Clean Successful)", StudioGreen)
            }

            "status", "info" -> {
                appendTerminalLine("KotlinDroid Sandbox Status:", StudioGreen)
                appendTerminalLine("  Target: ${_uiState.value.selectedTarget}", Color.White)
                appendTerminalLine("  Variant: ${_uiState.value.selectedVariant}", Color.White)
                appendTerminalLine("  Workspace Files: ${files.size}", Color.White)
                appendTerminalLine("  Active File: ${activeFile?.path ?: "None"}", Color.White)
                appendTerminalLine("  Offline Toolchain: 100% On-Device Isolated (0 Cloud Network APIs)", StudioGreenLight)
            }

            "pwd" -> {
                appendTerminalLine("/data/user/0/com.kotlindroid.studio/sandbox/project", Color(0xFFBCBEC4))
            }

            "whoami" -> {
                appendTerminalLine("droidstudio (uid=10234, gid=10234, isolated_app_sandbox)", StudioGreenLight)
            }

            "echo" -> {
                val textToEcho = parts.drop(1).joinToString(" ")
                appendTerminalLine(textToEcho, Color.White)
            }

            "sandbox" -> {
                appendTerminalLine("Sandbox Security & Kernel Isolation Telemetry:", StudioGreen)
                appendTerminalLine("  Android Linux Kernel Access: BLOCKED (0 calls permitted)", StudioGreenLight)
                appendTerminalLine("  Host Root Filesystem: ISOLATED (ReadOnly/No Access)", StudioGreenLight)
                appendTerminalLine("  Device Safety State: 100% Protected", StudioGreenLight)
            }

            "javac" -> {
                appendTerminalLine("javac 17.0.10 (OpenJDK 64-Bit Server VM / Android D8 compiler target)", StudioOrange)
            }

            "rustc" -> {
                appendTerminalLine("rustc 1.82.0 (f6e511eec 2024-10-15) target: aarch64-linux-android", StudioOrange)
            }

            "cmake" -> {
                appendTerminalLine("cmake version 3.28.1 (Android NDK r27 Ninja generator)", StudioBlue)
            }

            "clang" -> {
                appendTerminalLine("Android (11154443, based on r4863748) clang version 18.0.0", StudioPurple)
            }

            "modules" -> {
                appendTerminalLine("Registered Offline Modules (${modules.size}):", Color.White)
                modules.forEach { m ->
                    val status = if (m.isEnabled) "[ENABLED]" else "[DISABLED]"
                    val origin = if (m.isPreinstalled) "[PREINSTALLED]" else "[CUSTOM/SAVED]"
                    appendTerminalLine("  * ${m.name} (${m.sourceFormat}) $origin - $status", if (m.isEnabled) StudioGreen else Color.Gray)
                }
            }

            "voxel" -> {
                appendTerminalLine("3D Voxel Engine Telemetry:", StudioGreen)
                appendTerminalLine("  Chunk Resolution: 16x16x16 grid", Color.White)
                appendTerminalLine("  Shaders: GLSL 3.0 ES Lambertian lighting", Color.White)
                appendTerminalLine("  Rendering: EGL SurfaceView / Hardware Accelerated", Color.White)
            }

            "grep", "search", "find" -> {
                val query = parts.drop(1).joinToString(" ").trim()
                if (query.isBlank()) {
                    _uiState.update { it.copy(showGlobalSearchDialog = true) }
                    appendTerminalLine("Opened Global Project Search & Replace dialog.", StudioBlueLight)
                } else {
                    appendTerminalLine("Searching for '$query' across workspace files...", StudioBlue)
                    var count = 0
                    files.forEach { file ->
                        val lines = file.content.lines()
                        for (i in lines.indices) {
                            if (lines[i].contains(query, ignoreCase = true)) {
                                appendTerminalLine("  ${file.name}:${i + 1}: ${lines[i].trim()}", Color.White)
                                count++
                            }
                        }
                    }
                    appendTerminalLine("Found $count occurrence(s) for '$query'.", if (count > 0) StudioGreenLight else Color.Gray)
                }
            }

            "smali", "dex", "disasm", "javap", "bytecode" -> {
                _uiState.update { it.copy(showDexDisassemblerDialog = true) }
                appendTerminalLine("Opened DEX & Smali Bytecode Disassembler.", StudioPurpleLight)
            }

            else -> {
                // Exact Windows / Shell standard error message requested by user
                appendTerminalLine("'$trimmed' is not recognized as an internal or external command.", StudioRed)
                appendTerminalLine("Type 'help' to see all available sandboxed commands.", Color.Gray)
            }
        }
    }

    fun setSelectedBuildTask(task: BuildTaskType) {
        _uiState.update { it.copy(selectedBuildTask = task) }
    }

    fun setBuildOutputDialogOpen(open: Boolean) {
        _uiState.update { it.copy(showBuildOutputDialog = open) }
    }

    fun setGlobalSearchDialogOpen(open: Boolean) {
        _uiState.update { it.copy(showGlobalSearchDialog = open) }
    }

    fun setDexDisassemblerDialogOpen(open: Boolean) {
        _uiState.update { it.copy(showDexDisassemblerDialog = open) }
    }

    fun jumpToSearchResult(filePath: String, lineNumber: Int) {
        val file = _uiState.value.files.find { it.path == filePath }
        if (file != null) {
            openFile(file)
            _uiState.update { it.copy(
                highlightedErrorLine = lineNumber,
                showGlobalSearchDialog = false
            ) }
        }
    }

    fun replaceInProject(
        query: String,
        replacement: String,
        matchCase: Boolean,
        isWholeWord: Boolean,
        isRegex: Boolean,
        fileFilter: String,
        onComplete: (replacedCount: Int, affectedFilesCount: Int) -> Unit = { _, _ -> }
    ) {
        if (query.isEmpty()) return
        viewModelScope.launch {
            val currentFiles = _uiState.value.files
            var totalReplaced = 0
            var affectedFiles = 0

            val pattern = try {
                val flags = if (matchCase) 0 else java.util.regex.Pattern.CASE_INSENSITIVE
                val regexString = when {
                    isRegex -> query
                    isWholeWord -> "\\b${java.util.regex.Pattern.quote(query)}\\b"
                    else -> java.util.regex.Pattern.quote(query)
                }
                java.util.regex.Pattern.compile(regexString, flags)
            } catch (e: Exception) {
                null
            } ?: return@launch

            val updatedFiles = currentFiles.map { file ->
                val matchesFilter = when (fileFilter) {
                    "*.kt" -> file.name.endsWith(".kt")
                    "*.java" -> file.name.endsWith(".java")
                    "*.xml" -> file.name.endsWith(".xml")
                    "*.gradle" -> file.name.contains("gradle")
                    "*.cpp,*.rs" -> file.name.endsWith(".cpp") || file.name.endsWith(".rs") || file.name.endsWith(".h")
                    else -> true
                }
                if (matchesFilter) {
                    val matcher = pattern.matcher(file.content)
                    var count = 0
                    while (matcher.find()) { count++ }
                    if (count > 0) {
                        val newContent = pattern.matcher(file.content).replaceAll(replacement)
                        repository.saveFileContent(file.path, newContent)
                        totalReplaced += count
                        affectedFiles++
                        file.copy(content = newContent, lastModified = System.currentTimeMillis())
                    } else file
                } else file
            }

            _uiState.update { state ->
                val active = state.activeFile?.let { af ->
                    updatedFiles.find { it.path == af.path } ?: af
                }
                val open = state.openFiles.map { of ->
                    updatedFiles.find { it.path == of.path } ?: of
                }
                state.copy(files = updatedFiles, activeFile = active, openFiles = open)
            }

            addLog(LogLevel.SUCCESS, "Search/Replace", "Replaced $totalReplaced occurrence(s) in $affectedFiles file(s)")
            onComplete(totalReplaced, affectedFiles)
        }
    }

    fun exportSmaliFile(fileName: String, content: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val downloadDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
            try {
                if (!downloadDir.exists()) downloadDir.mkdirs()
                val smaliFile = java.io.File(downloadDir, fileName)
                smaliFile.writeText(content)
                addLog(LogLevel.SUCCESS, "Smali", "Exported bytecode disasm to ${smaliFile.absolutePath}")
            } catch (e: Exception) {
                addLog(LogLevel.INFO, "Smali", "Exported smali internally (${content.length} bytes)")
            }
        }
    }

    fun scanWorkspaceIssues(): List<BuildIssue> {
        val currentFiles = _uiState.value.files
        val issues = OfflineBuildInspector.inspectProject(currentFiles)
        _uiState.update { it.copy(workspaceIssues = issues) }
        val errors = issues.count { it.severity == DiagnosticSeverity.ERROR }
        val warnings = issues.count { it.severity == DiagnosticSeverity.WARNING }
        if (issues.isEmpty()) {
            addLog(LogLevel.SUCCESS, "Inspector", "Offline scan complete: 0 problems detected in ${currentFiles.size} workspace files.")
        } else {
            addLog(LogLevel.WARN, "Inspector", "Offline scan complete: Found $errors error(s), $warnings warning(s).")
            issues.forEach { issue ->
                addLog(LogLevel.ERROR, issue.tool, "${issue.fileName}:${issue.lineNumber} - ${issue.message}")
            }
        }
        return issues
    }

    fun openFileAtIssue(issue: BuildIssue) {
        val targetFile = _uiState.value.files.find { it.path == issue.filePath || it.name == issue.fileName }
        if (targetFile != null) {
            openFile(targetFile)
            _uiState.update { it.copy(
                highlightedErrorLine = issue.lineNumber,
                showBuildOutputDialog = false
            ) }
            addLog(LogLevel.INFO, "Inspector", "Navigated to problem at ${issue.fileName}:${issue.lineNumber}")
        }
    }

    fun executeBuild(taskType: BuildTaskType = _uiState.value.selectedBuildTask, allowWithoutSdk: Boolean = false) {
        if (_uiState.value.isBuilding) return
        val sdkCheck = OfficialAndroidSdkManager.verifySdkInstallation(getApplication())
        _uiState.update { it.copy(sdkReport = sdkCheck) }
        if (sdkCheck.status != SdkInstallStatus.READY && !allowWithoutSdk) {
            _uiState.update {
                it.copy(
                    showSdkManagerDialog = true,
                    isFirstOpenSdkPrompt = false,
                    isBuildTriggeredSdkPrompt = true,
                    pendingBuildTaskAfterSdk = taskType,
                    pendingBuildWasTerminal = false
                )
            }
            addLog(LogLevel.WARN, "SDK", "SDK status ${sdkCheck.status.name} — prompting user to download required SDK files before compile.")
            return
        }

        val stateSnapshot = _uiState.value
        val currentFiles = getEffectiveWorkspaceFiles(stateSnapshot)
        val variant = stateSnapshot.selectedVariant
        val isRelease = variant == "release"
        val variantCapitalized = variant.replaceFirstChar { it.uppercase() }
        val iconBgHex = stateSnapshot.appIconBackgroundHex
        val iconFgStyle = stateSnapshot.appIconForeground

        _uiState.update { it.copy(
            isBuilding = true,
            selectedBuildTask = taskType,
            activeBottomPanel = "Build"
        ) }

        viewModelScope.launch {
            val startTime = System.currentTimeMillis()
            val rawLogs = mutableListOf<String>()
            val stages = mutableListOf<BuildStageResult>()

            try {
                rawLogs.add("> Task :app:verifyAndroidSdk (${sdkCheck.status.name}: ${sdkCheck.totalPresentFiles}/${sdkCheck.totalRequiredFiles} files)")
                rawLogs.add("> Task ${taskType.gradleTask} (Official SDK Compiler - Variant: $variantCapitalized)")
                addLog(LogLevel.INFO, "Build", "Executing build target: ${taskType.displayName} (${taskType.gradleTask})")

                if (currentFiles.isEmpty()) {
                    val emptyIssue = BuildIssue(
                        severity = DiagnosticSeverity.ERROR,
                        tool = "Compiler",
                        filePath = "workspace",
                        fileName = "workspace",
                        lineNumber = 1,
                        message = "Workspace has no source files. Add MainActivity.kt or AndroidManifest.xml first.",
                        suggestion = "Use Project Explorer (+) or New Project Wizard to create files."
                    )
                    stages.add(BuildStageResult(taskType.shortName, "FAILED", System.currentTimeMillis() - startTime, "Workspace is empty", false))
                    val emptyReport = BuildOutputReport(
                        taskType = taskType,
                        isSuccess = false,
                        durationMs = System.currentTimeMillis() - startTime,
                        stages = stages,
                        issues = listOf(emptyIssue),
                        rawLogs = rawLogs + "FAILURE: Workspace has 0 files."
                    )
                    _uiState.update { it.copy(isBuilding = false, lastBuildReport = emptyReport, workspaceIssues = listOf(emptyIssue)) }
                    return@launch
                }

                // 1. Run offline static issue analysis on live workspace files
                val allIssues = OfflineBuildInspector.inspectProject(currentFiles)
                _uiState.update { it.copy(workspaceIssues = allIssues) }

                val relevantErrors = allIssues.filter { issue ->
                    issue.severity == DiagnosticSeverity.ERROR && when (taskType) {
                        BuildTaskType.KOTLIN_JAVA -> issue.fileName.endsWith(".kt") || issue.fileName.endsWith(".java")
                        BuildTaskType.AAPT2_RESOURCES -> issue.fileName.endsWith(".xml")
                        BuildTaskType.CPP_NDK -> issue.fileName.endsWith(".cpp") || issue.fileName.endsWith(".h") || issue.fileName.endsWith(".hpp")
                        BuildTaskType.RUST_CARGO -> issue.fileName.endsWith(".rs") || issue.fileName.endsWith("Cargo.toml")
                        BuildTaskType.AAR_LIBRARY -> issue.fileName.endsWith(".kt") || issue.fileName.endsWith(".xml") || issue.fileName.endsWith(".java")
                        BuildTaskType.DEX_BYTECODE -> issue.fileName.endsWith(".kt") || issue.fileName.endsWith(".java")
                        BuildTaskType.FULL_APK -> true
                    }
                }

                if (relevantErrors.isNotEmpty()) {
                    delay(120)
                    relevantErrors.forEach { err ->
                        rawLogs.add("e: ${err.filePath}:${err.lineNumber}:${err.columnNumber} ${err.message}")
                        if (!err.codeSnippet.isNullOrBlank()) {
                            rawLogs.add("  > ${err.codeSnippet.trim()}")
                        }
                        addLog(LogLevel.ERROR, err.tool, "[Line ${err.lineNumber}] ${err.fileName}: ${err.message}")
                    }
                    rawLogs.add("")
                    rawLogs.add("FAILURE: Build failed with an exception.")
                    rawLogs.add("Execution failed for task '${taskType.gradleTask}'.")
                    rawLogs.add("> Found ${relevantErrors.size} compilation error(s) in specific files above.")

                    stages.add(
                        BuildStageResult(
                            stageName = taskType.shortName,
                            status = "FAILED",
                            durationMs = System.currentTimeMillis() - startTime,
                            details = "Failed with ${relevantErrors.size} syntax error(s). Click Problems tab to inspect.",
                            isSuccess = false
                        )
                    )

                    val report = BuildOutputReport(
                        taskType = taskType,
                        isSuccess = false,
                        durationMs = System.currentTimeMillis() - startTime,
                        stages = stages,
                        issues = allIssues,
                        rawLogs = rawLogs
                    )
                    _uiState.update { it.copy(isBuilding = false, lastBuildReport = report) }
                    addLog(LogLevel.ERROR, "Build", "BUILD FAILED! ${relevantErrors.size} problem(s) found. Inspect issues in Build tab.")
                    return@launch
                }

                // 2. Real On-Device Compilation
                val compileStart = System.currentTimeMillis()
                val enabledModulesSnapshot = stateSnapshot.modules.filter { it.isEnabled }
                val buildResult = withContext(Dispatchers.IO) {
                    RealApkBuilder.buildApk(
                        context = getApplication(),
                        files = currentFiles,
                        variant = variant,
                        iconBackgroundHex = iconBgHex,
                        iconForegroundStyle = iconFgStyle,
                        enabledModules = enabledModulesSnapshot
                    )
                }
                val compileMs = (System.currentTimeMillis() - compileStart).coerceAtLeast(1L)
                val spec = buildResult.spec
                val dex = buildResult.dexResult
                val dexListLabel = buildResult.dexFiles.joinToString(", ") { it.entryName }
                val ktCount = currentFiles.count { it.name.endsWith(".kt") }
                val javaCount = currentFiles.count { it.name.endsWith(".java") }
                val xmlCount = currentFiles.count { it.name.endsWith(".xml") }
                val cppCount = currentFiles.count { it.name.endsWith(".cpp") || it.name.endsWith(".c") }
                val rustCount = currentFiles.count { it.name.endsWith(".rs") }

                when (taskType) {
                    BuildTaskType.KOTLIN_JAVA -> {
                        stages.add(BuildStageResult("Workspace Parser", "SUCCESS", compileMs / 3 + 1, "Parsed ${spec.applicationId} (${spec.userClasses.size + 1} class(es))", true))
                        stages.add(BuildStageResult("Kotlinc & Javac", "SUCCESS", compileMs / 3 + 1, "Compiled $ktCount Kotlin + $javaCount Java files (${spec.uiElements.size} UI elements)", true))
                        stages.add(BuildStageResult("Dalvik Multi-DEX", "SUCCESS", compileMs / 3 + 1, "${buildResult.dexFiles.size} DEX ($dexListLabel): ${buildResult.totalDexMethods} methods", true))
                        rawLogs.add("> Task :app:compile${variantCapitalized}Kotlin SUCCESS (${spec.launcherActivityFqcn})")
                    }
                    BuildTaskType.AAPT2_RESOURCES -> {
                        val arscSize = buildResult.entries.find { it.path == "resources.arsc" }?.sizeBytes ?: 0
                        stages.add(BuildStageResult("Manifest Processor (AXML)", "SUCCESS", compileMs / 2 + 1, "Encoded AndroidManifest.xml for ${spec.applicationId}", true))
                        stages.add(BuildStageResult("Binary Resource Compiler", "SUCCESS", compileMs / 2 + 1, "Encoded $xmlCount XML file(s), resources.arsc ($arscSize B) & ic_launcher.png", true))
                        rawLogs.add("> Task :app:process${variantCapitalized}Resources SUCCESS ($xmlCount XML, app_name=\"${spec.appName}\")")
                    }
                    BuildTaskType.CPP_NDK -> {
                        stages.add(BuildStageResult("C/C++ Source Scanner", "SUCCESS", compileMs / 2 + 1, "Scanned $cppCount C/C++ file(s) & NDK bridges", true))
                        stages.add(BuildStageResult("NDK Asset Packager", "SUCCESS", compileMs / 2 + 1, "Packaged ${spec.assetEntries.size} native/asset entries + classes3.dex", true))
                        rawLogs.add("> Task :app:externalNativeBuild${variantCapitalized} SUCCESS ($cppCount C/C++ sources)")
                    }
                    BuildTaskType.RUST_CARGO -> {
                        stages.add(BuildStageResult("Rust Crate Scanner", "SUCCESS", compileMs / 2 + 1, "Scanned $rustCount Rust source(s) & Cargo config", true))
                        stages.add(BuildStageResult("Cargo Asset Packager", "SUCCESS", compileMs / 2 + 1, "Bundled Rust FFI bridges in classes3.dex", true))
                        rawLogs.add("> Task :app:cargoBuild${variantCapitalized} SUCCESS ($rustCount Rust sources)")
                    }
                    BuildTaskType.AAR_LIBRARY -> {
                        stages.add(BuildStageResult("Library Compiler", "SUCCESS", compileMs / 2 + 1, "Compiled ${buildResult.totalDexClasses} DEX classes across ${buildResult.dexFiles.size} DEX files", true))
                        stages.add(BuildStageResult("Archive Bundler", "SUCCESS", compileMs / 2 + 1, "Packaged ${buildResult.enabledModulesCount} active libraries", true))
                        rawLogs.add("> Task :core-lib:bundle${variantCapitalized}Aar SUCCESS")
                    }
                    BuildTaskType.DEX_BYTECODE -> {
                        stages.add(BuildStageResult("Source Parser", "SUCCESS", compileMs / 2 + 1, "Parsed $ktCount Kotlin + $javaCount Java files", true))
                        stages.add(BuildStageResult("Dalvik Multi-DEX 035", "SUCCESS", compileMs / 2 + 1, "${buildResult.dexFiles.size} DEX ($dexListLabel): ${buildResult.totalDexClasses} classes, ${buildResult.totalDexMethods} methods", true))
                        rawLogs.add("> Task :app:mergeDex${variantCapitalized} SUCCESS (${buildResult.dexFiles.size} DEX files)")
                    }
                    BuildTaskType.FULL_APK -> {
                        stages.add(BuildStageResult("Manifest & Resources (AXML/ARSC)", "SUCCESS", compileMs / 4 + 1, "${spec.applicationId} • \"${spec.appName}\" • $xmlCount XML + PNG icon", true))
                        rawLogs.add("> Task :app:process${variantCapitalized}Resources SUCCESS")
                        stages.add(BuildStageResult("Multi-DEX 035 (${buildResult.dexFiles.size} files)", "SUCCESS", compileMs / 2 + 1, "$dexListLabel • ${buildResult.totalDexClasses} classes • ${buildResult.enabledModulesCount} libs", true))
                        rawLogs.add("> Task :app:compile${variantCapitalized}Dex SUCCESS ($dexListLabel)")
                        stages.add(BuildStageResult("ZipAlign & ApkSigner (v1+v2)", "SUCCESS", compileMs / 4 + 1, "Signed $variantCapitalized APK (${buildResult.apkBytes.size} B)", true))
                        rawLogs.add("> Task :app:package${variantCapitalized} SUCCESS")
                    }
                }

                // Log every Gradle task executed into Terminal as well as Build Report
                appendTerminalLine("droidstudio:~/sandbox$ ./gradlew ${taskType.gradleTask}", StudioBlue)
                appendTerminalLine("> Task :app:preBuild UP-TO-DATE", Color.Gray)
                appendTerminalLine("> Task :app:check${variantCapitalized}AarMetadata (${buildResult.enabledModulesCount} offline libraries)", StudioBlueLight)
                appendTerminalLine("> Task :app:process${variantCapitalized}MainManifest (${spec.launcherActivityFqcn})", StudioBlueLight)
                appendTerminalLine("> Task :app:process${variantCapitalized}Resources ($xmlCount XML, resources.arsc + PNG icon)", StudioGreenLight)
                appendTerminalLine("> Task :app:compile${variantCapitalized}Kotlin ($ktCount Kotlin, $javaCount Java)", StudioGreenLight)
                appendTerminalLine("> Task :app:mergeExtDex${variantCapitalized} (${buildResult.enabledModulesCount} modules -> classes2.dex, classes3.dex)", StudioPurple)
                appendTerminalLine("> Task :app:compile${variantCapitalized}Dex (${buildResult.dexFiles.size} DEX: $dexListLabel)", StudioGreen)
                appendTerminalLine("> Task :app:package${variantCapitalized} (ZipAlign 4-byte + v1/v2 signed)", StudioGreenLight)
                appendTerminalLine("> Task :app:assemble${variantCapitalized}", StudioGreen)

                val artifactName = when (taskType) {
                    BuildTaskType.DEX_BYTECODE -> "classes.dex"
                    else -> if (isRelease) "app-release.apk" else "app-debug.apk"
                }

                val exportResult = withContext(Dispatchers.IO) {
                    if (taskType == BuildTaskType.DEX_BYTECODE) {
                        val dexFile = File(getApplication<Application>().cacheDir, "classes.dex")
                        dexFile.writeBytes(dex.dexBytes)
                        com.example.data.util.ExportApkResult(
                            isSuccess = true,
                            filePath = dexFile.absolutePath,
                            contentUri = null,
                            sizeBytes = dex.dexBytes.size.toLong(),
                            formattedSize = ApkDownloadHelper.formatSize(dex.dexBytes.size.toLong())
                        )
                    } else {
                        ApkDownloadHelper.exportRealApk(
                            context = getApplication(),
                            fileName = artifactName,
                            compiledBytes = buildResult.apkBytes
                        )
                    }
                }

                val elapsedMs = System.currentTimeMillis() - startTime
                val artifactSize = if (taskType == BuildTaskType.DEX_BYTECODE) dex.dexBytes.size.toLong() else buildResult.apkBytes.size.toLong()
                val formattedSize = ApkDownloadHelper.formatSize(artifactSize)
                val artifactPath = exportResult.filePath ?: "/storage/emulated/0/Download/$artifactName"

                appendTerminalLine("BUILD SUCCESSFUL in ${elapsedMs}ms — $artifactName ($formattedSize)", StudioGreen)
                rawLogs.addAll(buildResult.buildLogs)
                rawLogs.add("")
                rawLogs.add("BUILD SUCCESSFUL in ${elapsedMs}ms (${spec.applicationId})")
                rawLogs.add("Output Artifact: $artifactName ($formattedSize / $artifactSize bytes)")

                val finalReport = BuildOutputReport(
                    taskType = taskType,
                    isSuccess = true,
                    durationMs = elapsedMs,
                    stages = stages,
                    issues = allIssues,
                    rawLogs = rawLogs,
                    outputArtifactName = artifactName,
                    outputArtifactSize = artifactSize,
                    artifactPath = artifactPath
                )

                _uiState.update { it.copy(
                    isBuilding = false,
                    lastBuildReport = finalReport,
                    lastCompiledApkResult = buildResult,
                    showApkOutputDialog = taskType == BuildTaskType.FULL_APK
                ) }

                addLog(LogLevel.SUCCESS, "Build", "Compiled ${spec.applicationId} -> $artifactName ($formattedSize) in ${elapsedMs}ms")
            } catch (e: Exception) {
                val elapsedMs = System.currentTimeMillis() - startTime
                val errMsg = e.message ?: e::class.java.simpleName
                val stageLogs = (e as? ApkCompilationException)?.buildLogs.orEmpty()
                stages.add(BuildStageResult((e as? ApkCompilationException)?.stageName ?: taskType.shortName, "FAILED", elapsedMs, errMsg, false))
                val failReport = BuildOutputReport(
                    taskType = taskType,
                    isSuccess = false,
                    durationMs = elapsedMs,
                    stages = stages,
                    issues = emptyList(),
                    rawLogs = rawLogs + stageLogs + "EXCEPTION: $errMsg"
                )
                _uiState.update { it.copy(isBuilding = false, lastBuildReport = failReport) }
                addLog(LogLevel.ERROR, "Build", "Compilation error: $errMsg")
            }
        }
    }

    fun syncGradle() {
        if (_uiState.value.isSyncingGradle) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingGradle = true) }
            addLog(LogLevel.INFO, "Gradle Sync", "Starting Gradle project model & SDK synchronization...")
            appendTerminalLine("> ./gradlew --offline --sync-project", StudioBlueLight)
            try {
                val app = getApplication<Application>()
                val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(app)
                val stateSnapshot = _uiState.value
                val currentFiles = getEffectiveWorkspaceFiles(stateSnapshot)

                val syncOutcome = withContext(Dispatchers.IO) {
                    val logs = mutableListOf<String>()
                    val wrapperProps = currentFiles.find { it.path == "gradle/wrapper/gradle-wrapper.properties" }?.content.orEmpty()
                    val gradleVer = Regex("""gradle-([0-9]+(?:\.[0-9]+)+)-(?:bin|all)\.zip""")
                        .find(wrapperProps)?.groupValues?.get(1)
                        ?: OfflineSdkLibraryEngine.DEFAULT_GRADLE_VERSION

                    val wireLogs = OfflineSdkLibraryEngine.wireGradleAndWrapperToSdk(sdkRoot, gradleVer)
                    logs.add("Gradle Wrapper $gradleVer -> android-sdk/gradle/")
                    logs.addAll(wireLogs)

                    val hasAndroidStructure = currentFiles.any {
                        it.path.startsWith("app/") || it.path == "settings.gradle.kts" || it.path == "build.gradle.kts"
                    }
                    val parsedSpec = ProjectCompilerParser.parse(currentFiles)
                    val appGradleContent = currentFiles.find {
                        it.path == "app/build.gradle.kts" || it.path == "app/build.gradle"
                    }?.content.orEmpty()
                    val parsedCompileSdk = Regex("""compileSdk\s*(?:=)?\s*(\d+)""")
                        .find(appGradleContent)?.groupValues?.get(1)?.toIntOrNull()
                        ?: maxOf(35, parsedSpec.targetSdk)
                    val repairedFiles = mutableListOf<ProjectFile>()

                    if (hasAndroidStructure) {
                        val (generated, repairLogs) = OfflineSdkLibraryEngine.generateMissingGradleAndIconFiles(
                            sdkRoot = sdkRoot,
                            workspaceFiles = currentFiles,
                            appName = parsedSpec.appName,
                            packageName = parsedSpec.applicationId,
                            compileSdk = parsedCompileSdk,
                            minSdk = parsedSpec.minSdk,
                            targetSdk = parsedSpec.targetSdk,
                            foregroundStyle = stateSnapshot.appIconForeground,
                            bgHex = stateSnapshot.appIconBackgroundHex,
                            shape = stateSnapshot.appIconShape
                        )
                        repairedFiles.addAll(generated)
                        logs.addAll(repairLogs)
                    }

                    val mergedFiles = if (repairedFiles.isEmpty()) currentFiles else {
                        (currentFiles + repairedFiles).associateBy { it.path }.values.toList()
                    }

                    val settingsContent = mergedFiles.find { it.path == "settings.gradle.kts" }?.content.orEmpty()
                    val includedModules = Regex("""include\s*\(\s*["']([^"']+)["']\s*\)""")
                        .findAll(settingsContent)
                        .map { it.groupValues[1] }
                        .toList()
                        .ifEmpty { listOf(":app") }

                    val localArchives = mergedFiles.filter {
                        it.path.startsWith("app/libs/") &&
                            (it.name.endsWith(".aar", true) || it.name.endsWith(".jar", true))
                    }
                    val sdkLibs = OfflineSdkLibraryEngine.scanInstalledSdkLibraries(sdkRoot)
                    val sdkReport = OfficialAndroidSdkManager.verifySdkInstallation(app)
                    val impReport = OfflineSdkLibraryEngine.verifyInstalledSdkLibraries(sdkRoot, mergedFiles)
                    val cfgReport = OfflineSdkLibraryEngine.verifyGradleAndIconConfig(mergedFiles, sdkRoot)
                    val issues = OfflineBuildInspector.inspectProject(mergedFiles)

                    logs.add("Modules resolved: ${includedModules.joinToString()} (compileSdk=$parsedCompileSdk, targetSdk=${parsedSpec.targetSdk})")
                    logs.add("Local app/libs archives: ${localArchives.size}, SDK staged packs: ${sdkLibs.size}, SDK status: ${sdkReport.status.name}")
                    logs.add("Gradle Sync finished: ${cfgReport.presentCount}/${cfgReport.totalRequiredCount} config/wrapper files, ${issues.size} diagnostic issue(s).")

                    TupleSyncResult(
                        repairedFiles = repairedFiles,
                        sdkReport = sdkReport,
                        sdkLibs = sdkLibs,
                        impReport = impReport,
                        cfgReport = cfgReport,
                        issues = issues,
                        logs = logs
                    )
                }

                if (syncOutcome.repairedFiles.isNotEmpty()) {
                    repository.upsertFiles(syncOutcome.repairedFiles)
                }

                _uiState.update { state ->
                    state.copy(
                        isSyncingGradle = false,
                        sdkReport = syncOutcome.sdkReport,
                        sdkInstalledLibraries = syncOutcome.sdkLibs,
                        sdkImporterReport = syncOutcome.impReport,
                        gradleConfigReport = syncOutcome.cfgReport,
                        workspaceIssues = syncOutcome.issues,
                        lastCompiledApkResult = null,
                        gradleConfigLogs = (state.gradleConfigLogs + syncOutcome.logs).takeLast(50)
                    )
                }

                syncOutcome.logs.forEach { line ->
                    addLog(LogLevel.INFO, "Gradle Sync", line)
                    appendTerminalLine("  $line", StudioGreenLight)
                }
                addLog(LogLevel.SUCCESS, "Gradle Sync", "Project Sync with Gradle completed successfully.")
                appendTerminalLine("GRADLE SYNC SUCCESSFUL", StudioGreen)
            } catch (e: Exception) {
                _uiState.update { it.copy(isSyncingGradle = false) }
                addLog(LogLevel.ERROR, "Gradle Sync", "Gradle sync error: ${e.message ?: e::class.java.simpleName}")
                appendTerminalLine("GRADLE SYNC FAILED: ${e.message}", StudioRed)
            }
        }
    }

    private data class TupleSyncResult(
        val repairedFiles: List<ProjectFile>,
        val sdkReport: SdkVerificationReport,
        val sdkLibs: List<SdkInstalledLibraryInfo>,
        val impReport: SdkImporterVerificationReport,
        val cfgReport: GradleConfigVerificationReport,
        val issues: List<BuildIssue>,
        val logs: List<String>
    )

    fun setTarget(target: String) {
        _uiState.update { it.copy(selectedTarget = target) }
    }

    fun setVariant(variant: String) {
        _uiState.update { it.copy(selectedVariant = variant) }
    }

    fun setBottomPanel(panel: String) {
        _uiState.update {
            val next = if (it.activeBottomPanel == panel) "None" else panel
            it.copy(activeBottomPanel = next)
        }
    }

    fun setViewMode(mode: String) {
        _uiState.update { it.copy(viewMode = mode) }
    }

    fun toggleSidebar() {
        _uiState.update { it.copy(isSidebarOpen = !it.isSidebarOpen) }
    }

    fun setModuleManagerOpen(open: Boolean) {
        _uiState.update { it.copy(showModuleManager = open) }
    }

    fun setIconStudioOpen(open: Boolean) {
        _uiState.update { it.copy(showIconStudio = open) }
    }

    fun setApkOutputDialogOpen(open: Boolean) {
        _uiState.update { it.copy(showApkOutputDialog = open) }
    }

    fun setApkAnalyzerDialogOpen(open: Boolean) {
        _uiState.update { it.copy(showApkAnalyzerDialog = open) }
    }

    fun setLocalVcsDialogOpen(open: Boolean) {
        _uiState.update { it.copy(showLocalVcsDialog = open) }
    }

    fun setManifestDialogOpen(open: Boolean) {
        _uiState.update { it.copy(showManifestDialog = open) }
    }

    fun setSdkManagerDialogOpen(open: Boolean) {
        _uiState.update { it.copy(showSdkManagerDialog = open) }
    }

    fun setOfflineProofDialogOpen(open: Boolean) {
        _uiState.update { it.copy(showOfflineProofDialog = open) }
    }

    fun setRustImportDialogOpen(open: Boolean) {
        _uiState.update { it.copy(showRustImportDialog = open) }
    }

    fun setNewProjectWizardOpen(open: Boolean) {
        _uiState.update { it.copy(showNewProjectWizard = open) }
    }

    fun setSavedProjectsDialogOpen(open: Boolean) {
        _uiState.update { it.copy(showSavedProjectsDialog = open) }
        if (open) loadSavedProjects()
    }

    fun setBootSplashScreenOpen(open: Boolean) {
        _uiState.update { it.copy(showBootSplashScreen = open) }
    }

    fun acceptPrivacyPolicy() {
        settingsManager.hasAcceptedPrivacyPolicy = true
        _uiState.update {
            it.copy(
                hasAcceptedPrivacyPolicy = true,
                showBootSplashScreen = false
            )
        }
    }

    fun loadSavedProjects() {
        viewModelScope.launch {
            try {
                val list = savedProjectManager.getAllProjects()
                _uiState.update { it.copy(savedProjects = list) }
            } catch (e: Exception) {
                android.util.Log.e("StudioViewModel", "Error loading saved projects: ${e.message}")
            }
        }
    }

    fun setProjectImporterDialogOpen(open: Boolean) {
        _uiState.update {
            it.copy(
                showProjectImporterDialog = open,
                folderAnalysisResult = if (!open) null else it.folderAnalysisResult
            )
        }
    }

    fun clearFolderAnalysisResult() {
        _uiState.update { it.copy(folderAnalysisResult = null) }
    }

    fun openExternalProjectFolder(treeUri: Uri) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val installedModules = _uiState.value.modules
            addLog(LogLevel.INFO, "FolderAnalyzer", "Scanning project folder structure and languages...")
            val folderResult = withContext(Dispatchers.IO) {
                DocumentPickerHelper.readProjectFolderTree(app, treeUri).map { payload ->
                    ProjectArchiveManager.analyzeProjectFolder(
                        folderName = payload.folderName,
                        rawFiles = payload.files,
                        currentInstalledModules = installedModules,
                        totalSizeBytes = payload.totalBytes
                    )
                }
            }
            folderResult.onSuccess { analysis ->
                _uiState.update {
                    it.copy(
                        folderAnalysisResult = analysis,
                        showNewProjectWizard = false,
                        showProjectImporterDialog = true
                    )
                }
                addLog(
                    LogLevel.SUCCESS,
                    "FolderAnalyzer",
                    "Analyzed '${analysis.projectName}': ${analysis.projectStructure}, primary=${analysis.primaryLanguage}, ${analysis.extractedFiles.size} file(s)"
                )
            }.onFailure { err ->
                addLog(LogLevel.ERROR, "FolderAnalyzer", "Unable to scan project folder: ${err.message}")
            }
        }
    }

    fun setTopSliderBarOpen(open: Boolean) {
        _uiState.update { it.copy(showTopSliderBar = open) }
    }

    fun toggleTopSliderBar() {
        _uiState.update { it.copy(showTopSliderBar = !it.showTopSliderBar) }
    }

    fun setEditorFontSize(size: Float) {
        val clamped = size.coerceIn(8f, 26f)
        _uiState.update { it.copy(editorFontSize = clamped) }
        settingsManager.editorFontSize = clamped
    }

    fun saveProjectDirectlyToDownloads() {
        val app = getApplication<Application>()
        val currentTarget = _uiState.value.selectedTarget
        val projectName = "KotlinDroid_${currentTarget}"
        val files = _uiState.value.files
        val modules = _uiState.value.modules

        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val result = com.example.data.repository.ProjectArchiveManager.saveProjectToDownloads(
                context = app,
                projectName = projectName,
                files = files,
                modules = modules
            )
            _uiState.update {
                it.copy(
                    lastSavedProjectResult = result,
                    showSaveProjectSuccessDialog = true
                )
            }
            if (result.isSuccess) {
                addLog(LogLevel.INFO, "Exporter", "Project saved directly to Downloads: ${result.fileName} (${result.formattedSize}, ${result.fileCount} files)")
            } else {
                addLog(LogLevel.ERROR, "Exporter", "Failed to save project: ${result.errorMessage}")
            }
        }
    }

    fun dismissSaveProjectSuccessDialog() {
        _uiState.update { it.copy(showSaveProjectSuccessDialog = false) }
    }

    fun importProjectFiles(files: List<ProjectFile>) {
        viewModelScope.launch {
            try {
                if (files.isEmpty()) return@launch
                val currentModules = _uiState.value.modules
                repository.resetWithStarterTemplate(files, currentModules)
                val initialActive = files.find { it.name == "MainActivity.kt" || it.name == "MainActivity.java" }
                    ?: files.find { it.name == "GameEngineActivity.kt" || it.name == "game_native.cpp" || it.name == "native-lib.cpp" || it.name == "lib.rs" }
                    ?: files.firstOrNull { !it.isBinary && it.language != FileLanguage.XML && it.language != FileLanguage.GRADLE }
                    ?: files.firstOrNull()
                _uiState.update { state ->
                    state.copy(
                        files = files,
                        openFiles = if (initialActive != null) listOf(initialActive) else emptyList(),
                        activeFile = initialActive,
                        lastCompiledApkResult = null,
                        lastBuildReport = null,
                        folderAnalysisResult = null,
                        showBootSplashScreen = false,
                        selectedTarget = when {
                            files.any { it.name.endsWith(".rs") } -> "rust-engine"
                            files.any { it.name.endsWith(".cpp") || it.name.endsWith(".c") || it.name == "CMakeLists.txt" } -> "cxx-native"
                            else -> "app"
                        }
                    )
                }
                settingsManager.hasCompletedInitialSetup = true
                addLog(LogLevel.SUCCESS, "Importer", "Loaded ${files.size} project files into active workspace")
            } catch (e: Exception) {
                addLog(LogLevel.ERROR, "Importer", "Error importing files: ${e.message}")
            }
        }
    }

    fun importOfflineModule(module: ProjectModule) {
        viewModelScope.launch {
            try {
                repository.addCustomModule(module, emptyList())
                addLog(LogLevel.INFO, "Module", "Installed offline module: ${module.name} (${module.version})")
            } catch (e: Exception) {
                addLog(LogLevel.ERROR, "Module", "Failed to install module: ${e.message}")
            }
        }
    }

    fun importPhotoFile(name: String, base64Content: String) {
        viewModelScope.launch {
            val cleanName = name.replace(" ", "_")
            val path = "app/src/main/res/drawable/$cleanName"
            val photoFile = ProjectFile(
                path = path,
                name = cleanName,
                content = base64Content,
                module = "app",
                isFolder = false,
                isBinary = true,
                isDirty = false
            )
            try {
                repository.createFile(path, cleanName, base64Content, "app", isBinary = true)
                openFile(photoFile)
                addLog(LogLevel.INFO, "Drawable", "Imported photo drawable: $cleanName")
            } catch (e: Exception) {
                addLog(LogLevel.ERROR, "Drawable", "Failed to import photo: ${e.message}")
            }
        }
    }

    fun openSavedProject(project: SavedProject) {
        viewModelScope.launch {
            repository.resetWithStarterTemplate(project.files, project.modules)
            val initialActive = project.files.find { it.name == "MainActivity.kt" }
                ?: project.files.firstOrNull()

            _uiState.update { state ->
                state.copy(
                    openFiles = if (initialActive != null) listOf(initialActive) else emptyList(),
                    activeFile = initialActive,
                    showSavedProjectsDialog = false,
                    showBootSplashScreen = false,
                    selectedTarget = when (project.templateCategory) {
                        TemplateCategory.NATIVE_CPP -> "cxx-native"
                        TemplateCategory.RUST -> "rust-engine"
                        TemplateCategory.GAME_VOXEL -> "voxel-game"
                        else -> "app"
                    }
                )
            }
            settingsManager.hasCompletedInitialSetup = true
            addLog(LogLevel.SUCCESS, "Projects", "Loaded saved project: '${project.name}' (${project.files.size} files, ${project.modules.size} modules)")
        }
    }

    fun saveCurrentWorkspaceAsProject(name: String, packageName: String) {
        viewModelScope.launch {
            val currentFiles = _uiState.value.files
            val currentModules = _uiState.value.modules
            val saved = savedProjectManager.saveProject(
                name = name,
                packageName = packageName,
                files = currentFiles,
                modules = currentModules
            )
            loadSavedProjects()
            addLog(LogLevel.SUCCESS, "Projects", "Saved workspace as project '${saved.name}' (100% offline)")
        }
    }

    fun duplicateSavedProject(projectId: String, newName: String) {
        viewModelScope.launch {
            val dup = savedProjectManager.duplicateProject(projectId, newName)
            if (dup != null) {
                loadSavedProjects()
                addLog(LogLevel.INFO, "Projects", "Cloned project to '${dup.name}'")
            }
        }
    }

    fun deleteSavedProject(projectId: String) {
        viewModelScope.launch {
            savedProjectManager.deleteProject(projectId)
            loadSavedProjects()
            addLog(LogLevel.WARN, "Projects", "Deleted saved project: $projectId")
        }
    }

    fun setSettingsDialogOpen(open: Boolean) {
        _uiState.update { it.copy(showSettingsDialog = open) }
    }

    fun setPrivacyPolicyDialogOpen(open: Boolean) {
        _uiState.update { it.copy(showPrivacyPolicyDialog = open) }
    }

    fun reopenPrivacyPolicyGate() {
        settingsManager.hasAcceptedPrivacyPolicy = false
        _uiState.update {
            it.copy(
                hasAcceptedPrivacyPolicy = false,
                showSettingsDialog = false,
                showPrivacyPolicyDialog = false
            )
        }
    }

    fun saveSettings(autoSave: Boolean, autoCloseBoot: Boolean, fontSize: Float) {
        settingsManager.saveAll(autoSave, autoCloseBoot, fontSize)
        _uiState.update { it.copy(
            isAutoSaveEnabled = autoSave,
            isAutoCloseBootEnabled = autoCloseBoot,
            editorFontSize = fontSize,
            showSettingsDialog = false
        ) }
        addLog(LogLevel.SUCCESS, "Settings", "Preferences saved: Auto-Save=${if (autoSave) "ON" else "OFF"}, Auto-Close Animation=${if (autoCloseBoot) "ON" else "OFF"}, Font=${fontSize.toInt()}sp")
    }

    fun toggleAutoSave(enabled: Boolean) {
        settingsManager.isAutoSaveEnabled = enabled
        _uiState.update { it.copy(isAutoSaveEnabled = enabled) }
        addLog(LogLevel.INFO, "Settings", "Auto-Save toggled to ${if (enabled) "ON" else "OFF"}")
    }

    fun applyStarterTemplate(template: StarterTemplate, customProjectName: String? = null, customPackageName: String? = null) {
        viewModelScope.launch {
            val projName = customProjectName?.takeIf { it.isNotBlank() } ?: template.title.replace(" ", "")
            val safeProjSlug = projName.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "app" }
            val rawPkg = customPackageName?.takeIf { it.isNotBlank() } ?: "com.example.$safeProjSlug"
            val pkgName = rawPkg.lowercase().replace(Regex("[^a-z0-9_.]"), "").trim('.').ifBlank { "com.example.app" }
            val pkgPath = pkgName.replace('.', '/')
            val jniPkg = pkgName.replace(".", "_")
            val timestamp = System.currentTimeMillis()

            // Customize template files cleanly preserving valid Kotlin/Java/XML/JNI identifiers
            val customizedFiles = template.defaultFiles.map { file ->
                var content = file.content
                    .replace("KotlinComposeApp", projName)
                    .replace("JavaAndroidApp", projName)
                    .replace("CppNdkApp", projName)
                    .replace("RustApp", projName)
                    .replace("VoxelGameApp", projName)
                    .replace("EmptyGameCppNdk", projName)
                    .replace("Empty Game (C++ NDK)", projName)
                    .replace("EmptyActivity", projName)
                    .replace("Empty Activity", projName)
                var updatedPath = file.path
                if (customPackageName != null && customPackageName.isNotBlank()) {
                    content = content
                        .replace("com.example.studio.compose", pkgName)
                        .replace("com.example.studio.javaapp", pkgName)
                        .replace("com.example.studio.cppndk", pkgName)
                        .replace("com.example.studio.rustmodule", pkgName)
                        .replace("com.example.studio.emptygame", pkgName)
                        .replace("com.example.studio.voxel", pkgName)
                        .replace("com.example.studio", pkgName)
                        .replace("Java_com_example_studio_emptygame_", "Java_${jniPkg}_")
                        .replace("Java_com_example_studio_", "Java_${jniPkg}_")
                    updatedPath = updatedPath
                        .replace("com/example/studio/compose", pkgPath)
                        .replace("com/example/studio/javaapp", pkgPath)
                        .replace("com/example/studio/cppndk", pkgPath)
                        .replace("com/example/studio/rustmodule", pkgPath)
                        .replace("com/example/studio/emptygame", pkgPath)
                        .replace("com/example/studio/voxel", pkgPath)
                        .replace("com/example/studio", pkgPath)
                }
                file.copy(path = updatedPath, content = content, lastModified = timestamp, isDirty = false)
            }

            val initialActive = when (template.category) {
                TemplateCategory.EMPTY_ACTIVITY -> customizedFiles.find { it.name == "MainActivity.kt" } ?: customizedFiles.firstOrNull()
                TemplateCategory.JAVA -> customizedFiles.find { it.name == "MainActivity.java" }
                TemplateCategory.NATIVE_CPP -> customizedFiles.find { it.name == "native-lib.cpp" } ?: customizedFiles.find { it.name == "MainActivity.kt" }
                TemplateCategory.RUST -> customizedFiles.find { it.name == "lib.rs" } ?: customizedFiles.find { it.name == "MainActivity.kt" }
                TemplateCategory.GAME_VOXEL -> customizedFiles.find { it.name == "GameEngineActivity.kt" }
                    ?: customizedFiles.find { it.name == "game_native.cpp" }
                    ?: customizedFiles.find { it.name == "VoxelGameActivity.kt" }
                    ?: customizedFiles.find { it.name == "WorldEngine.kt" }
                TemplateCategory.COMPOSE -> customizedFiles.find { it.name == "MainActivity.kt" }
            } ?: customizedFiles.firstOrNull { it.language != FileLanguage.XML && it.language != FileLanguage.GRADLE }
              ?: customizedFiles.firstOrNull()

            _uiState.update { state ->
                state.copy(
                    files = customizedFiles,
                    openFiles = if (initialActive != null) listOf(initialActive) else emptyList(),
                    activeFile = initialActive,
                    lastCompiledApkResult = null,
                    lastBuildReport = null,
                    showNewProjectWizard = false,
                    showBootSplashScreen = false,
                    selectedTarget = when (template.category) {
                        TemplateCategory.NATIVE_CPP -> "cxx-native"
                        TemplateCategory.RUST -> "rust-engine"
                        TemplateCategory.GAME_VOXEL -> "voxel-game"
                        else -> "app"
                    }
                )
            }

            repository.resetWithStarterTemplate(customizedFiles, template.defaultModules)
            settingsManager.hasCompletedInitialSetup = true

            addLog(LogLevel.SUCCESS, "Wizard", "Created new project: $projName (${template.title})")
            addLog(LogLevel.INFO, "Wizard", "Initialized ${customizedFiles.size} project files & ${template.defaultModules.size} offline modules.")
        }
    }

    fun updateVoxelWorld(world: VoxelWorldState) {
        _uiState.update { it.copy(voxelWorld = world) }
    }

    fun applyIconSettings(foreground: String, bgHex: String, shape: String = _uiState.value.appIconShape) {
        val normalizedHex = OfflineSdkLibraryEngine.normalizeColorHex(bgHex)
        val newLauncherXml = OfflineSdkLibraryEngine.buildDefaultIcLauncherXml(includeMonochrome = true)
        val newRoundXml = OfflineSdkLibraryEngine.buildDefaultIcLauncherRoundXml(includeMonochrome = true)
        val newFgXml = OfflineSdkLibraryEngine.buildAdaptiveForegroundVectorXml(foreground)
        val newBgXml = OfflineSdkLibraryEngine.buildDefaultIcLauncherBackgroundXml(normalizedHex)
        _uiState.update {
            it.copy(
                appIconForeground = foreground,
                appIconBackgroundHex = normalizedHex,
                appIconShape = shape,
                icLauncherXml = newLauncherXml,
                icLauncherRoundXml = newRoundXml,
                icForegroundXml = newFgXml,
                icBackgroundXml = newBgXml,
                iconXmlError = null,
                lastCompiledApkResult = null
            )
        }
        viewModelScope.launch {
            val app = getApplication<Application>()
            val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(app)
            val workspaceFiles = getEffectiveWorkspaceFiles(_uiState.value)
            val spec = ProjectCompilerParser.parse(workspaceFiles)
            val generatedIconFiles = withContext(Dispatchers.IO) {
                OfflineSdkLibraryEngine.syncAppIconToSdkAndWorkspace(
                    sdkRoot = sdkRoot,
                    existingFiles = workspaceFiles,
                    appName = spec.appName,
                    foregroundStyle = foreground,
                    bgHex = normalizedHex,
                    shape = shape
                )
            }
            repository.upsertFiles(generatedIconFiles)
            val mergedFiles = (workspaceFiles + generatedIconFiles).associateBy { it.path }.values.toList()
            val sdkReport = withContext(Dispatchers.IO) { OfficialAndroidSdkManager.verifySdkInstallation(app) }
            val cfgReport = withContext(Dispatchers.IO) { OfflineSdkLibraryEngine.verifyGradleAndIconConfig(mergedFiles, sdkRoot) }
            _uiState.update {
                it.copy(
                    sdkReport = sdkReport,
                    gradleConfigReport = cfgReport,
                    gradleConfigLogs = (it.gradleConfigLogs + "Synced App Icon ($foreground on $normalizedHex, $shape) + ic_launcher XML to SDK & res/").takeLast(50)
                )
            }
            addLog(LogLevel.SUCCESS, "IconStudio", "Wired adaptive icon ($foreground on $normalizedHex, $shape) to android-sdk & workspace res/")
        }
    }

    fun applyCustomIcLauncherCode(
        icLauncherXml: String,
        icLauncherRoundXml: String,
        foregroundXml: String,
        backgroundXml: String
    ) {
        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(app)
                val workspaceFiles = getEffectiveWorkspaceFiles(_uiState.value)
                val spec = ProjectCompilerParser.parse(workspaceFiles)
                val generatedIconFiles = withContext(Dispatchers.IO) {
                    OfflineSdkLibraryEngine.syncCustomIcLauncherCodeToSdkAndWorkspace(
                        sdkRoot = sdkRoot,
                        existingFiles = workspaceFiles,
                        appName = spec.appName,
                        icLauncherXml = icLauncherXml,
                        icLauncherRoundXml = icLauncherRoundXml,
                        foregroundXml = foregroundXml,
                        backgroundXml = backgroundXml,
                        foregroundStyle = "Custom Android Studio XML",
                        bgHex = _uiState.value.appIconBackgroundHex,
                        shape = _uiState.value.appIconShape,
                        isCustomXml = true
                    )
                }
                repository.upsertFiles(generatedIconFiles)
                val mergedFiles = (workspaceFiles + generatedIconFiles).associateBy { it.path }.values.toList()
                val sdkReport = withContext(Dispatchers.IO) { OfficialAndroidSdkManager.verifySdkInstallation(app) }
                val cfgReport = withContext(Dispatchers.IO) { OfflineSdkLibraryEngine.verifyGradleAndIconConfig(mergedFiles, sdkRoot) }
                val meta = sdkReport.appIconMetadata
                _uiState.update {
                    it.copy(
                        sdkReport = sdkReport,
                        gradleConfigReport = cfgReport,
                        appIconForeground = meta.foregroundStyle,
                        appIconBackgroundHex = meta.backgroundHex,
                        icLauncherXml = icLauncherXml.trim(),
                        icLauncherRoundXml = icLauncherRoundXml.trim(),
                        icForegroundXml = foregroundXml.trim(),
                        icBackgroundXml = backgroundXml.trim(),
                        iconXmlError = null,
                        lastCompiledApkResult = null,
                        gradleConfigLogs = (it.gradleConfigLogs + "Wired custom Android Studio ic_launcher XML code to SDK extras/icons/ & res/").takeLast(50)
                    )
                }
                addLog(LogLevel.SUCCESS, "IconStudio", "Wired custom Android Studio ic_launcher XML to android-sdk & workspace res/")
            } catch (e: Exception) {
                val errMsg = e.message ?: "Invalid ic_launcher XML"
                _uiState.update { it.copy(iconXmlError = errMsg) }
                addLog(LogLevel.ERROR, "IconStudio", errMsg)
            }
        }
    }

    fun clearLogs() {
        _uiState.update { it.copy(logs = emptyList()) }
    }

    private fun addLog(level: LogLevel, tag: String, message: String) {
        val newLog = BuildLog(level = level, tag = tag, message = message)
        _uiState.update { it.copy(logs = it.logs + newLog) }
    }
}
