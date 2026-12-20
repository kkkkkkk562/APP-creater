package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ProjectFile
import com.example.data.model.DiagnosticSeverity
import com.example.data.model.BuildTaskType
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun StudioScreen(
    viewModel: StudioViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var mobileActiveTab by remember { mutableStateOf("Editor") } // "Editor", "Project", "Voxel", "Logs", "Terminal", "Build"

    // Zero-Permission System Photo Picker for PNG & JPEG drawables
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: android.net.Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        val maxPhotoBytes = 20L * 1024L * 1024L
                        val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                            val out = java.io.ByteArrayOutputStream()
                            val buf = ByteArray(8192)
                            var total = 0L
                            while (true) {
                                val read = stream.read(buf)
                                if (read == -1) break
                                total += read
                                if (total > maxPhotoBytes) {
                                    throw java.io.IOException("Selected image exceeds the 20 MB limit.")
                                }
                                out.write(buf, 0, read)
                            }
                            out.toByteArray()
                        } ?: return@withContext null

                        var fileName = "photo_${System.currentTimeMillis()}.png"
                        context.contentResolver.query(
                            uri,
                            arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                            null,
                            null,
                            null
                        )?.use { cursor ->
                            val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                            if (cursor.moveToFirst() && nameIndex >= 0) {
                                val resolvedName = cursor.getString(nameIndex)
                                if (!resolvedName.isNullOrBlank()) {
                                    fileName = resolvedName
                                }
                            }
                        }
                        val base64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                        fileName to base64
                    }
                    if (result != null) {
                        viewModel.importPhotoFile(result.first, result.second)
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.e("StudioScreen", "Error reading photo: ${e.message}")
                }
            }
        }
    }

    // Play-policy-compliant SAF Directory Picker for inspecting & loading external project folders
    val folderTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: android.net.Uri? ->
        if (uri != null) {
            viewModel.openExternalProjectFolder(uri)
        }
    }

    // Stable remembered callbacks for CodeEditorView to prevent unnecessary recompositions
    val onSelectFileTab = remember(viewModel) { { file: ProjectFile -> viewModel.openFile(file) } }
    val onCloseFileTab = remember(viewModel) { { file: ProjectFile -> viewModel.closeTab(file) } }
    val onUpdateEditorContent = remember(viewModel) { { content: String -> viewModel.updateActiveFileContent(content) } }
    val onSaveActiveFile = remember(viewModel) { { viewModel.saveActiveFile() } }
    val onSwitchEditorViewMode = remember(viewModel) { { mode: String -> viewModel.setViewMode(mode) } }
    val onToggleEditorAutoSave = remember(viewModel) { { enabled: Boolean -> viewModel.toggleAutoSave(enabled) } }

    // BackHandler: handle open dialogs
    val hasOpenDialog = state.showBuildOutputDialog || state.showModuleManager || state.showIconStudio || state.showApkOutputDialog ||
            state.showApkAnalyzerDialog || state.showLocalVcsDialog || state.showGlobalSearchDialog || state.showDexDisassemblerDialog ||
            state.showManifestDialog || state.showSdkManagerDialog || state.showOfflineProofDialog || state.showRustImportDialog ||
            state.showNewProjectWizard || state.showSavedProjectsDialog || state.showBootSplashScreen || state.showSettingsDialog ||
            state.showPrivacyPolicyDialog || state.showUnsavedChangesDialog || state.showProjectImporterDialog || state.showSaveProjectSuccessDialog

    BackHandler(enabled = hasOpenDialog) {
        if (state.showBuildOutputDialog) viewModel.setBuildOutputDialogOpen(false)
        else if (state.showSaveProjectSuccessDialog) viewModel.dismissSaveProjectSuccessDialog()
        else if (state.showProjectImporterDialog) viewModel.setProjectImporterDialogOpen(false)
        else if (state.showPrivacyPolicyDialog) viewModel.setPrivacyPolicyDialogOpen(false)
        else if (state.showSettingsDialog) viewModel.setSettingsDialogOpen(false)
        else if (state.showUnsavedChangesDialog) viewModel.dismissUnsavedChangesDialog()
        else if (state.showSavedProjectsDialog) viewModel.setSavedProjectsDialogOpen(false)
        else if (state.showBootSplashScreen) viewModel.setBootSplashScreenOpen(false)
        else if (state.showNewProjectWizard) viewModel.setNewProjectWizardOpen(false)
        else if (state.showRustImportDialog) viewModel.setRustImportDialogOpen(false)
        else if (state.showOfflineProofDialog) viewModel.setOfflineProofDialogOpen(false)
        else if (state.showApkOutputDialog) viewModel.setApkOutputDialogOpen(false)
        else if (state.showApkAnalyzerDialog) viewModel.setApkAnalyzerDialogOpen(false)
        else if (state.showLocalVcsDialog) viewModel.setLocalVcsDialogOpen(false)
        else if (state.showGlobalSearchDialog) viewModel.setGlobalSearchDialogOpen(false)
        else if (state.showDexDisassemblerDialog) viewModel.setDexDisassemblerDialogOpen(false)
        else if (state.showManifestDialog) viewModel.setManifestDialogOpen(false)
        else if (state.showSdkManagerDialog) viewModel.setSdkManagerDialogOpen(false)
        else if (state.showModuleManager) viewModel.setModuleManagerOpen(false)
        else if (state.showIconStudio) viewModel.setIconStudioOpen(false)
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val availableWidth = maxWidth
        val isCompact = availableWidth < 680.dp
        val isExpanded = availableWidth >= 1000.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = StudioDarkBg,
            topBar = {
                StudioTopBar(
                    selectedTarget = state.selectedTarget,
                    onTargetChange = { viewModel.setTarget(it) },
                    selectedVariant = state.selectedVariant,
                    onVariantChange = { viewModel.setVariant(it) },
                    isBuilding = state.isBuilding,
                    onBuildClick = {
                        if (isCompact) {
                            mobileActiveTab = "Terminal"
                        } else {
                            viewModel.setBottomPanel("Terminal")
                        }
                        viewModel.buildProjectInTerminal(state.selectedBuildTask)
                    },
                    onBuildApkClick = {
                        viewModel.executeBuild(BuildTaskType.FULL_APK)
                    },
                    onSelectBuildTask = { viewModel.setSelectedBuildTask(it) },
                    onExecuteBuildTask = { viewModel.executeBuild(it) },
                    onOpenBuildOutputClick = { viewModel.setBuildOutputDialogOpen(true) },
                    issuesCount = state.workspaceIssues.count { it.severity == DiagnosticSeverity.ERROR },
                    onSyncClick = { viewModel.syncGradle() },
                    onOpenModulesClick = { viewModel.setModuleManagerOpen(true) },
                    onOpenRustImportClick = { viewModel.setRustImportDialogOpen(true) },
                    onOpenIconStudioClick = { viewModel.setIconStudioOpen(true) },
                    onOpenApkAnalyzerClick = { viewModel.setApkAnalyzerDialogOpen(true) },
                    onOpenVcsClick = { viewModel.setLocalVcsDialogOpen(true) },
                    onOpenManifestStudioClick = { viewModel.setManifestDialogOpen(true) },
                    onOpenSdkManagerClick = { viewModel.setSdkManagerDialogOpen(true) },
                    onOutputApkClick = { viewModel.setApkOutputDialogOpen(true) },
                    onOpenOfflineProofClick = { viewModel.setOfflineProofDialogOpen(true) },
                    onOpenNewProjectWizard = { viewModel.setNewProjectWizardOpen(true) },
                    onOpenSavedProjectsClick = { viewModel.setSavedProjectsDialogOpen(true) },
                    onOpenGlobalSearchClick = { viewModel.setGlobalSearchDialogOpen(true) },
                    onOpenDexDisassemblerClick = { viewModel.setDexDisassemblerDialogOpen(true) },
                    onReplayBootAnimationClick = { viewModel.setBootSplashScreenOpen(true) },
                    onOpenSettingsClick = { viewModel.setSettingsDialogOpen(true) },
                    isAutoSaveEnabled = state.isAutoSaveEnabled,
                    onToggleAutoSave = { viewModel.toggleAutoSave(it) },
                    activeTab = mobileActiveTab,
                    onTabSelect = { mobileActiveTab = it },
                    onSaveProjectToDownloadsClick = { viewModel.saveProjectDirectlyToDownloads() },
                    onOpenProjectImporterClick = { viewModel.setProjectImporterDialogOpen(true) },
                    onImportPhotoClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    showTopSliderBar = state.showTopSliderBar,
                    onToggleTopSliderBar = { viewModel.toggleTopSliderBar() },
                    editorFontSize = state.editorFontSize,
                    onFontSizeChange = { viewModel.setEditorFontSize(it) },
                    sdkStatus = state.sdkReport?.status ?: com.example.data.repository.SdkInstallStatus.NOT_INSTALLED,
                    isSyncingGradle = state.isSyncingGradle,
                    onToggleSidebarClick = {
                        if (isCompact) {
                            mobileActiveTab = if (mobileActiveTab == "Project") "Editor" else "Project"
                        } else {
                            viewModel.toggleSidebar()
                        }
                    }
                )
            },
            bottomBar = {
                // Phone single pane bottom navigation bar: hidden on tablets to maximize vertical workspace
                if (isCompact) {
                    Surface(
                        color = StudioDarkHeader,
                        tonalElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceAround,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val tabs = listOf(
                                Triple("Editor", Icons.Default.Code, "Editor"),
                                Triple("Project", Icons.Default.Folder, "Files"),
                                Triple("Voxel", Icons.Default.ViewInAr, "3D Voxel"),
                                Triple("Logs", Icons.Default.FilterList, "Logcat"),
                                Triple("Terminal", Icons.Default.Terminal, "Shell")
                            )

                            tabs.forEach { (tabId, icon, label) ->
                                val isSelected = mobileActiveTab == tabId
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSelected) StudioDarkSurface else Color.Transparent)
                                        .clickable { mobileActiveTab = tabId }
                                        .padding(vertical = 3.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = label,
                                            tint = if (isSelected) StudioBlue else Color.LightGray,
                                            modifier = Modifier.size(19.dp)
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = label,
                                            fontSize = 10.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) Color.White else Color.Gray
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
            if (isCompact) {
                // High-performance single pane: only active tab is measured & composed (Zero Lag, Instant Switching)
                when (mobileActiveTab) {
                    "Project" -> {
                        ProjectExplorer(
                            files = state.files,
                            modules = state.modules,
                            activeFilePath = state.activeFile?.path,
                            onFileSelect = {
                                viewModel.openFile(it)
                                mobileActiveTab = "Editor"
                            },
                            onAddNewFile = { path, name, template ->
                                viewModel.createNewFile(path, name, template)
                                mobileActiveTab = "Editor"
                            },
                            onDeleteFile = { viewModel.deleteFile(it) },
                            onRenameFile = { oldFile, newName -> viewModel.renameFile(oldFile.path, newName) },
                            onOpenModuleManager = { viewModel.setModuleManagerOpen(true) },
                            onOpenNewProjectWizard = { viewModel.setNewProjectWizardOpen(true) },
                            onOpenSavedProjects = { viewModel.setSavedProjectsDialogOpen(true) },
                            onOpenProjectFolder = { folderTreeLauncher.launch(null) },
                            onSyncGradle = { viewModel.syncGradle() },
                            isSyncingGradle = state.isSyncingGradle,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    "Voxel" -> {
                        VoxelStudioView(
                            worldState = state.voxelWorld,
                            onWorldStateChange = { viewModel.updateVoxelWorld(it) },
                            isActiveTab = true,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    "Logs" -> {
                        LogcatPanel(
                            logs = state.logs,
                            onClearLogs = { viewModel.clearLogs() },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    "Build" -> {
                        BuildOutputPanel(
                            report = state.lastBuildReport,
                            issues = state.workspaceIssues,
                            selectedTask = state.selectedBuildTask,
                            onSelectTask = { viewModel.setSelectedBuildTask(it) },
                            isBuilding = state.isBuilding,
                            onRunBuild = { viewModel.executeBuild(it) },
                            onScanIssues = { viewModel.scanWorkspaceIssues() },
                            onJumpToIssue = {
                                viewModel.openFileAtIssue(it)
                                mobileActiveTab = "Editor"
                            },
                            onClose = { mobileActiveTab = "Editor" },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    "Terminal" -> {
                        TerminalPanel(
                            terminalLines = state.terminalLines,
                            onSendCommand = { viewModel.executeTerminalCommand(it) },
                            onClearTerminal = { viewModel.clearTerminal() },
                            files = state.files,
                            modules = state.modules,
                            savedProjects = state.savedProjects,
                            selectedTarget = state.selectedTarget,
                            activeFile = state.activeFile,
                            onBackToEditor = { mobileActiveTab = "Editor" },
                            onTriggerBuild = { viewModel.buildProjectInTerminal(state.selectedBuildTask) },
                            onExecuteBuildTask = { viewModel.buildProjectInTerminal(it) },
                            onOpenFile = {
                                viewModel.openFile(it)
                                mobileActiveTab = "Editor"
                            },
                            onRenameFile = { oldName, newName, cb -> viewModel.renameFile(oldName, newName, cb) },
                            onCreateFile = { name, cb -> viewModel.createNewFileInSandbox(name, cb) },
                            onDeleteFile = { target, cb -> viewModel.deleteFileByNameOrPath(target, cb) },
                            onExportToDownloads = { viewModel.saveProjectDirectlyToDownloads() },
                            onOpenProject = { viewModel.openSavedProject(it) },
                            onOpenProjectImporter = { viewModel.setProjectImporterDialogOpen(true) },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    else -> { // "Editor"
                        if (state.viewMode == "Design") {
                            VisualLayoutPreview(
                                activeFile = state.activeFile,
                                onSwitchToVoxelEngine = { mobileActiveTab = "Voxel" },
                                onSaveXmlLayout = { viewModel.saveLayoutXml(it) },
                                onSwitchViewMode = { viewModel.setViewMode(it) },
                                onBackToCode = { viewModel.setViewMode("Code") },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            CodeEditorView(
                                openFiles = state.openFiles,
                                activeFile = state.activeFile,
                                onSelectTab = onSelectFileTab,
                                onCloseTab = onCloseFileTab,
                                onContentChange = onUpdateEditorContent,
                                onSaveFile = onSaveActiveFile,
                                onSwitchViewMode = onSwitchEditorViewMode,
                                currentViewMode = state.viewMode,
                                isAutoSaveEnabled = state.isAutoSaveEnabled,
                                fontSize = state.editorFontSize,
                                onToggleAutoSave = onToggleEditorAutoSave,
                                highlightedLine = state.highlightedErrorLine,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            } else {
                // Wide Screen / Tablet / Foldable Multi-Pane Layout
                Row(modifier = Modifier.fillMaxSize()) {
                    // Left Navigation Rail for Ergonomic Tablet Navigation
                    NavigationRail(
                        containerColor = StudioDarkHeader,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        NavigationRailItem(
                            selected = mobileActiveTab == "Editor",
                            onClick = { mobileActiveTab = "Editor" },
                            icon = { Icon(Icons.Default.Code, contentDescription = "Editor") },
                            label = { Text("Editor", fontSize = 10.sp) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = StudioBlue,
                                selectedTextColor = Color.White,
                                unselectedIconColor = Color.LightGray,
                                unselectedTextColor = Color.Gray,
                                indicatorColor = StudioDarkSurface
                            )
                        )
                        NavigationRailItem(
                            selected = state.isSidebarOpen,
                            onClick = { viewModel.toggleSidebar() },
                            icon = { Icon(Icons.Default.Folder, contentDescription = "Files") },
                            label = { Text("Files", fontSize = 10.sp) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = StudioGreen,
                                selectedTextColor = Color.White,
                                unselectedIconColor = Color.LightGray,
                                unselectedTextColor = Color.Gray,
                                indicatorColor = StudioDarkSurface
                            )
                        )
                        NavigationRailItem(
                            selected = mobileActiveTab == "Voxel" || state.activeBottomPanel == "Voxel3D",
                            onClick = {
                                if (mobileActiveTab == "Voxel") {
                                    mobileActiveTab = "Editor"
                                } else {
                                    mobileActiveTab = "Voxel"
                                }
                            },
                            icon = { Icon(Icons.Default.ViewInAr, contentDescription = "3D Voxel") },
                            label = { Text("3D Voxel", fontSize = 10.sp) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = StudioPurple,
                                selectedTextColor = Color.White,
                                unselectedIconColor = Color.LightGray,
                                unselectedTextColor = Color.Gray,
                                indicatorColor = StudioDarkSurface
                            )
                        )
                        NavigationRailItem(
                            selected = state.activeBottomPanel == "Logcat",
                            onClick = { viewModel.setBottomPanel("Logcat") },
                            icon = { Icon(Icons.Default.FilterList, contentDescription = "Logcat") },
                            label = { Text("Logcat", fontSize = 10.sp) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = StudioGreenLight,
                                selectedTextColor = Color.White,
                                unselectedIconColor = Color.LightGray,
                                unselectedTextColor = Color.Gray,
                                indicatorColor = StudioDarkSurface
                            )
                        )
                        NavigationRailItem(
                            selected = state.activeBottomPanel == "Build",
                            onClick = {
                                if (state.activeBottomPanel == "Build") viewModel.setBottomPanel("None")
                                else viewModel.setBottomPanel("Build")
                            },
                            icon = {
                                val errorCount = state.workspaceIssues.count { it.severity == DiagnosticSeverity.ERROR }
                                BadgedBox(
                                    badge = {
                                        if (errorCount > 0) {
                                            Badge(containerColor = StudioRed) {
                                                Text("$errorCount", color = Color.White)
                                            }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.BuildCircle, contentDescription = "Build Output & Issues")
                                }
                            },
                            label = { Text("Build", fontSize = 10.sp) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = StudioBlueLight,
                                selectedTextColor = Color.White,
                                unselectedIconColor = Color.LightGray,
                                unselectedTextColor = Color.Gray,
                                indicatorColor = StudioDarkSurface
                            )
                        )
                        NavigationRailItem(
                            selected = state.activeBottomPanel == "Terminal",
                            onClick = { viewModel.setBottomPanel("Terminal") },
                            icon = { Icon(Icons.Default.Terminal, contentDescription = "Terminal") },
                            label = { Text("Shell", fontSize = 10.sp) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = StudioOrange,
                                selectedTextColor = Color.White,
                                unselectedIconColor = Color.LightGray,
                                unselectedTextColor = Color.Gray,
                                indicatorColor = StudioDarkSurface
                            )
                        )

                        Spacer(modifier = Modifier.weight(1f))

                        // Quick Build FAB on Navigation Rail
                        IconButton(
                            onClick = {
                                viewModel.setBottomPanel("Terminal")
                                viewModel.buildProjectInTerminal(state.selectedBuildTask)
                            },
                            modifier = Modifier
                                .padding(bottom = 12.dp)
                                .size(48.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(StudioGreen, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Build", tint = Color.Black, modifier = Modifier.size(22.dp))
                            }
                        }
                    }

                    VerticalDivider(color = StudioDarkBorder, thickness = 1.dp)

                    // If Voxel tab selected directly on tablet, show full-screen 3D Voxel Studio
                    if (mobileActiveTab == "Voxel") {
                        VoxelStudioView(
                            worldState = state.voxelWorld,
                            onWorldStateChange = { viewModel.updateVoxelWorld(it) },
                            isActiveTab = true,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    } else {
                        // Left Tool Window: Project Explorer (Adaptive width: 280dp on expanded, 230dp on medium)
                        if (state.isSidebarOpen) {
                            val sidebarWidth = if (isExpanded) 280.dp else 230.dp
                            Box(
                                modifier = Modifier
                                    .width(sidebarWidth)
                                    .fillMaxHeight()
                            ) {
                                ProjectExplorer(
                                    files = state.files,
                                    modules = state.modules,
                                    activeFilePath = state.activeFile?.path,
                                    onFileSelect = { viewModel.openFile(it) },
                                    onAddNewFile = { path, name, template -> viewModel.createNewFile(path, name, template) },
                                    onDeleteFile = { viewModel.deleteFile(it) },
                                    onRenameFile = { oldFile, newName -> viewModel.renameFile(oldFile.path, newName) },
                                    onOpenModuleManager = { viewModel.setModuleManagerOpen(true) },
                                    onOpenNewProjectWizard = { viewModel.setNewProjectWizardOpen(true) },
                                    onOpenSavedProjects = { viewModel.setSavedProjectsDialogOpen(true) },
                                    onOpenProjectFolder = { folderTreeLauncher.launch(null) },
                                    onSyncGradle = { viewModel.syncGradle() },
                                    isSyncingGradle = state.isSyncingGradle,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            VerticalDivider(color = StudioDarkBorder, thickness = 1.dp)
                        }

                        // Main Center Area (Editor + Optional Split Design + Bottom Tool Window)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            // Editor and Design Pane
                            Box(
                                modifier = Modifier
                                    .weight(if (state.activeBottomPanel != "None") 0.65f else 1f)
                                    .fillMaxWidth()
                            ) {
                                when (state.viewMode) {
                                    "Design" -> {
                                        VisualLayoutPreview(
                                            activeFile = state.activeFile,
                                            onSwitchToVoxelEngine = { viewModel.setBottomPanel("Voxel3D") },
                                            onSaveXmlLayout = { viewModel.saveLayoutXml(it) },
                                            onSwitchViewMode = { viewModel.setViewMode(it) },
                                            onBackToCode = { viewModel.setViewMode("Code") },
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    "Split" -> {
                                        Row(modifier = Modifier.fillMaxSize()) {
                                            CodeEditorView(
                                                openFiles = state.openFiles,
                                                activeFile = state.activeFile,
                                                onSelectTab = onSelectFileTab,
                                                onCloseTab = onCloseFileTab,
                                                onContentChange = onUpdateEditorContent,
                                                onSaveFile = onSaveActiveFile,
                                                onSwitchViewMode = onSwitchEditorViewMode,
                                                currentViewMode = state.viewMode,
                                                isAutoSaveEnabled = state.isAutoSaveEnabled,
                                                fontSize = state.editorFontSize,
                                                onToggleAutoSave = onToggleEditorAutoSave,
                                                highlightedLine = state.highlightedErrorLine,
                                                modifier = Modifier.weight(0.5f).fillMaxHeight()
                                            )
                                            VerticalDivider(color = StudioDarkBorder, thickness = 1.dp)
                                            VisualLayoutPreview(
                                                activeFile = state.activeFile,
                                                onSwitchToVoxelEngine = { viewModel.setBottomPanel("Voxel3D") },
                                                onSaveXmlLayout = { viewModel.saveLayoutXml(it) },
                                                onSwitchViewMode = { viewModel.setViewMode(it) },
                                                onBackToCode = { viewModel.setViewMode("Code") },
                                                modifier = Modifier.weight(0.5f).fillMaxHeight()
                                            )
                                        }
                                    }
                                    else -> {
                                        CodeEditorView(
                                            openFiles = state.openFiles,
                                            activeFile = state.activeFile,
                                            onSelectTab = onSelectFileTab,
                                            onCloseTab = onCloseFileTab,
                                            onContentChange = onUpdateEditorContent,
                                            onSaveFile = onSaveActiveFile,
                                            onSwitchViewMode = onSwitchEditorViewMode,
                                            currentViewMode = state.viewMode,
                                            isAutoSaveEnabled = state.isAutoSaveEnabled,
                                            fontSize = state.editorFontSize,
                                            onToggleAutoSave = onToggleEditorAutoSave,
                                            highlightedLine = state.highlightedErrorLine,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }

                            // Bottom Panel (Logcat / Terminal / Build / Voxel3D)
                            if (state.activeBottomPanel != "None") {
                                HorizontalDivider(color = StudioDarkBorder, thickness = 1.dp)
                                Box(
                                    modifier = Modifier
                                        .weight(0.35f)
                                        .fillMaxWidth()
                                ) {
                                    when (state.activeBottomPanel) {
                                        "Logcat" -> {
                                            LogcatPanel(
                                                logs = state.logs,
                                                onClearLogs = { viewModel.clearLogs() },
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        "Build" -> {
                                            BuildOutputPanel(
                                                report = state.lastBuildReport,
                                                issues = state.workspaceIssues,
                                                selectedTask = state.selectedBuildTask,
                                                onSelectTask = { viewModel.setSelectedBuildTask(it) },
                                                isBuilding = state.isBuilding,
                                                onRunBuild = { viewModel.executeBuild(it) },
                                                onScanIssues = { viewModel.scanWorkspaceIssues() },
                                                onJumpToIssue = { viewModel.openFileAtIssue(it) },
                                                onClose = { viewModel.setBottomPanel("None") },
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        "Terminal" -> {
                                            TerminalPanel(
                                                terminalLines = state.terminalLines,
                                                onSendCommand = { viewModel.executeTerminalCommand(it) },
                                                onClearTerminal = { viewModel.clearTerminal() },
                                                files = state.files,
                                                modules = state.modules,
                                                savedProjects = state.savedProjects,
                                                selectedTarget = state.selectedTarget,
                                                activeFile = state.activeFile,
                                                onBackToEditor = { viewModel.setBottomPanel("None") },
                                                onTriggerBuild = { viewModel.buildProjectInTerminal(state.selectedBuildTask) },
                                                onExecuteBuildTask = { viewModel.buildProjectInTerminal(it) },
                                                onOpenFile = { viewModel.openFile(it) },
                                                onRenameFile = { oldName, newName, cb -> viewModel.renameFile(oldName, newName, cb) },
                                                onCreateFile = { name, cb -> viewModel.createNewFileInSandbox(name, cb) },
                                                onDeleteFile = { target, cb -> viewModel.deleteFileByNameOrPath(target, cb) },
                                                onExportToDownloads = { viewModel.saveProjectDirectlyToDownloads() },
                                                onOpenProject = { viewModel.openSavedProject(it) },
                                                onOpenProjectImporter = { viewModel.setProjectImporterDialogOpen(true) },
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        "Voxel3D" -> {
                                            VoxelStudioView(
                                                worldState = state.voxelWorld,
                                                onWorldStateChange = { viewModel.updateVoxelWorld(it) },
                                                isActiveTab = state.activeBottomPanel == "Voxel3D",
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // DIALOGS

            // Dialog: Build Output & Problem Inspector (Offline static analyzer & target compiler)
            if (state.showBuildOutputDialog) {
                BuildOutputDialog(
                    report = state.lastBuildReport,
                    issues = state.workspaceIssues,
                    selectedTask = state.selectedBuildTask,
                    onSelectTask = { viewModel.setSelectedBuildTask(it) },
                    isBuilding = state.isBuilding,
                    onRunBuild = { viewModel.executeBuild(it) },
                    onScanIssues = { viewModel.scanWorkspaceIssues() },
                    onJumpToIssue = {
                        viewModel.openFileAtIssue(it)
                        viewModel.setBuildOutputDialogOpen(false)
                        mobileActiveTab = "Editor"
                    },
                    onDismiss = { viewModel.setBuildOutputDialogOpen(false) }
                )
            }

            // Dialog: APK Output Center (Opens directly after compiling or on click)
            if (state.showApkOutputDialog) {
                ApkOutputDialog(
                    variant = state.selectedVariant,
                    compiledApkResult = state.lastCompiledApkResult,
                    workspaceFiles = viewModel.getEffectiveWorkspaceFiles(state),
                    enabledModules = state.modules.filter { it.isEnabled },
                    iconBackgroundHex = state.appIconBackgroundHex,
                    iconForegroundStyle = state.appIconForeground,
                    onCompiled = { viewModel.setCompiledApkResult(it) },
                    onDismiss = { viewModel.setApkOutputDialogOpen(false) },
                    onOpenOfflineProof = { viewModel.setOfflineProofDialogOpen(true) },
                    onOpenSdkManager = { viewModel.setSdkManagerDialogOpen(true) }
                )
            }

            // Dialog: Offline Privacy & Zero Data Sharing Proof
            if (state.showOfflineProofDialog) {
                OfflineProofDialog(
                    onDismiss = { viewModel.setOfflineProofDialogOpen(false) }
                )
            }

            // Dialog: APK Analyzer & DEX Decompiler
            if (state.showApkAnalyzerDialog) {
                ApkAnalyzerDialog(
                    compiledApkResult = state.lastCompiledApkResult,
                    variant = state.selectedVariant,
                    onDismiss = { viewModel.setApkAnalyzerDialogOpen(false) },
                    onOpenSmaliDisassembler = { viewModel.setDexDisassemblerDialogOpen(true) }
                )
            }

            // Dialog: Local Git VCS
            if (state.showLocalVcsDialog) {
                LocalVcsDialog(
                    onDismiss = { viewModel.setLocalVcsDialogOpen(false) }
                )
            }

            // Dialog: Global Project Search & Replace (Offline Grep Engine)
            if (state.showGlobalSearchDialog) {
                GlobalSearchReplaceDialog(
                    files = state.files,
                    onDismiss = { viewModel.setGlobalSearchDialogOpen(false) },
                    onJumpToMatch = { path, line ->
                        viewModel.jumpToSearchResult(path, line)
                        mobileActiveTab = "Editor"
                    },
                    onReplaceAll = { query, replacement, matchCase, wholeWord, isRegex, filter ->
                        viewModel.replaceInProject(query, replacement, matchCase, wholeWord, isRegex, filter)
                    }
                )
            }

            // Dialog: DEX & Smali Bytecode Disassembler
            if (state.showDexDisassemblerDialog) {
                DexDisassemblerDialog(
                    files = state.files,
                    onDismiss = { viewModel.setDexDisassemblerDialogOpen(false) },
                    onExportSmali = { name, content -> viewModel.exportSmaliFile(name, content) }
                )
            }

            // Dialog: Manifest Permissions Studio
            if (state.showManifestDialog) {
                ManifestPermissionDialog(
                    onDismiss = { viewModel.setManifestDialogOpen(false) },
                    onSaveManifest = { viewModel.saveManifestXml(it) }
                )
            }

            // Dialog: Official Android SDK & Gradle Config Manager
            if (state.showSdkManagerDialog) {
                BuildSdkManagerDialog(
                    sdkReport = state.sdkReport,
                    isDownloadingSdk = state.isDownloadingSdk,
                    sdkDownloadProgress = state.sdkDownloadProgress,
                    sdkDownloadError = state.sdkDownloadError,
                    sdkDownloadLogs = state.sdkDownloadLogs,
                    onDismissSdkDownloadError = { viewModel.dismissSdkDownloadError() },
                    isFirstOpenPrompt = state.isFirstOpenSdkPrompt,
                    isBuildTriggeredPrompt = state.isBuildTriggeredSdkPrompt,
                    currentBuildGradle = viewModel.getEffectiveWorkspaceFiles(state)
                        .find { it.path == "app/build.gradle.kts" }?.content,
                    onDownloadOfficialSdk = { viewModel.startOfficialSdkDownload(onlyMissing = false) },
                    onDownloadMissingSdkOnly = { viewModel.startOfficialSdkDownload(onlyMissing = true) },
                    onCancelSdkDownload = { viewModel.cancelSdkDownload() },
                    onVerifySdkFiles = { viewModel.verifySdkFiles() },
                    onDeleteSdkFileForTest = { relPath -> viewModel.deleteSdkFileForTest(relPath) },
                    onClearAllSdkFiles = { viewModel.clearAllSdkFiles() },
                    onProceedFallbackBuild = if (state.isBuildTriggeredSdkPrompt) {
                        { viewModel.proceedFallbackBuild() }
                    } else null,
                    sdkInstalledLibraries = state.sdkInstalledLibraries,
                    sdkLibraryLogs = state.sdkLibraryLogs,
                    onInstallSdkLibraryPack = { pack -> viewModel.installOfflineSdkLibraryPack(pack) },
                    onInstallAllSdkLibraryPacks = { viewModel.installAllOfflineSdkLibraryPacks() },
                    onImportLibraryToSdk = { fileName, rawBytes -> viewModel.importLibraryIntoSdk(fileName, rawBytes) },
                    onBuildApkNow = {
                        viewModel.buildProjectInTerminal(state.selectedBuildTask, allowWithoutSdk = true)
                    },
                    appIconForeground = state.appIconForeground,
                    appIconBackgroundHex = state.appIconBackgroundHex,
                    appIconShape = state.appIconShape,
                    isAppIconSdkWired = state.sdkReport?.appIconMetadata?.isWiredToSdk == true ||
                        state.gradleConfigReport?.appIconWiredToSdk == true,
                    sdkImporterReport = state.sdkImporterReport,
                    gradleConfigReport = state.gradleConfigReport,
                    gradleConfigLogs = state.gradleConfigLogs,
                    onOpenAppIconStudio = { viewModel.setIconStudioOpen(true) },
                    onSyncAppIconToSdk = {
                        viewModel.applyIconSettings(
                            state.appIconForeground,
                            state.appIconBackgroundHex,
                            state.appIconShape
                        )
                    },
                    onVerifySdkImporter = { viewModel.verifySdkImporterFiles() },
                    onRepairSdkImporter = { viewModel.repairMissingSdkImporterFiles() },
                    onDeleteSdkImporterFileForTest = { relPath -> viewModel.deleteSdkImporterFileForTest(relPath) },
                    onVerifyGradleConfig = { viewModel.verifyGradleConfigFiles() },
                    onRepairGradleConfig = { viewModel.repairMissingGradleConfigFiles() },
                    onDeleteGradleConfigFileForTest = { path -> viewModel.deleteWorkspaceConfigFileForTest(path) },
                    isSyncingGradle = state.isSyncingGradle,
                    pendingSdkLicense = state.pendingSdkLicensePrompt,
                    onAcceptSdkLicense = { viewModel.acceptSdkLicenseAndDownload() },
                    onDeclineSdkLicense = { viewModel.declineSdkLicense() },
                    onImportOfflineSdkZip = { fileName, rawBytes -> viewModel.importOfflineSdkBundleZip(fileName, rawBytes) },
                    onOpenNewProjectTemplates = { viewModel.setNewProjectWizardOpen(true) },
                    onWireGradleToSdk = { viewModel.wireGradleAndWrapperToSdk() },
                    onSyncGradle = { viewModel.syncGradle() },
                    arm64AuditReport = state.arm64AuditReport,
                    onRunArm64Audit = { viewModel.runArm64ArchitectureAudit() },
                    onCleanNonArm64SdkFiles = { viewModel.cleanNonArm64SdkFiles() },
                    onDismiss = { viewModel.setSdkManagerDialogOpen(false) },
                    onSaveBuildGradle = { viewModel.saveBuildGradleKts(it) }
                )
            }

            // Dialog: Module & Library Manager
            if (state.showModuleManager) {
                ModuleManagerDialog(
                    modules = state.modules,
                    onToggleModule = { id, enabled -> viewModel.toggleModule(id, enabled) },
                    onDeleteModule = { id -> viewModel.deleteModule(id) },
                    onCreateNewModule = { name, type -> viewModel.createNewModule(name, type) },
                    onImportArchive = { name, stream -> viewModel.importArchive(name, stream) },
                    onDismiss = { viewModel.setModuleManagerOpen(false) }
                )
            }

            // Dialog: Rust Native .so & ZIP Importer
            if (state.showRustImportDialog) {
                RustNativeImportDialog(
                    onImportSo = { name, abi, stream, customName ->
                        viewModel.importSharedLibrary(name, abi, stream, customName)
                    },
                    onImportZip = { name, stream -> viewModel.importArchive(name, stream) },
                    onDismiss = { viewModel.setRustImportDialogOpen(false) }
                )
            }

            // Dialog: Adaptive App Icon & Background Studio
            if (state.showIconStudio) {
                AppIconStudio(
                    initialForeground = state.appIconForeground,
                    initialBgHex = state.appIconBackgroundHex,
                    initialShape = state.appIconShape,
                    initialLauncherXml = state.icLauncherXml,
                    initialLauncherRoundXml = state.icLauncherRoundXml,
                    initialForegroundXml = state.icForegroundXml,
                    initialBackgroundXml = state.icBackgroundXml,
                    xmlError = state.iconXmlError,
                    isSdkWired = state.sdkReport?.appIconMetadata?.isWiredToSdk == true ||
                        state.gradleConfigReport?.appIconWiredToSdk == true,
                    onDismiss = { viewModel.setIconStudioOpen(false) },
                    onApplyIcon = { fg, bg, shape -> viewModel.applyIconSettings(fg, bg, shape) },
                    onApplyCustomXml = { launcher, round, fg, bg ->
                        viewModel.applyCustomIcLauncherCode(launcher, round, fg, bg)
                    }
                )
            }

            // Dialog: Project Creation Wizard (Empty Kotlin, Empty Game C++ NDK, Compose, Rust, Voxel)
            if (state.showNewProjectWizard) {
                NewProjectWizardDialog(
                    onDismiss = { viewModel.setNewProjectWizardOpen(false) },
                    onApplyTemplate = { template, projName, pkgName ->
                        viewModel.applyStarterTemplate(template, projName, pkgName)
                    },
                    onOpenProjectFolder = { folderTreeLauncher.launch(null) }
                )
            }

            // Dialog: Saved Projects Manager
            if (state.showSavedProjectsDialog) {
                SavedProjectsDialog(
                    projects = state.savedProjects,
                    onOpenProject = { viewModel.openSavedProject(it) },
                    onSaveCurrentWorkspace = { name, pkg -> viewModel.saveCurrentWorkspaceAsProject(name, pkg) },
                    onDuplicateProject = { id, name -> viewModel.duplicateSavedProject(id, name) },
                    onDeleteProject = { id -> viewModel.deleteSavedProject(id) },
                    onOpenNewProject = { viewModel.setNewProjectWizardOpen(true) },
                    onDismiss = { viewModel.setSavedProjectsDialogOpen(false) }
                )
            }

            // Dialog: Studio Settings & Auto-Save Configuration
            if (state.showSettingsDialog) {
                StudioSettingsDialog(
                    initialAutoSave = state.isAutoSaveEnabled,
                    initialAutoCloseBoot = state.isAutoCloseBootEnabled,
                    initialFontSize = state.editorFontSize,
                    onSaveSettings = { autoSave, autoClose, fontSize ->
                        viewModel.saveSettings(autoSave, autoClose, fontSize)
                    },
                    onDismiss = { viewModel.setSettingsDialogOpen(false) },
                    onViewPrivacyPolicy = { viewModel.setPrivacyPolicyDialogOpen(true) },
                    onReopenPrivacyConsent = { viewModel.reopenPrivacyPolicyGate() }
                )
            }

            // Full-screen Dialog: Read-only Privacy Policy Viewer from Settings
            if (state.showPrivacyPolicyDialog) {
                androidx.compose.ui.window.Dialog(
                    onDismissRequest = { viewModel.setPrivacyPolicyDialogOpen(false) },
                    properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    PrivacyPolicyScreen(
                        onAccept = {},
                        onReject = {},
                        isReadOnlyViewer = true,
                        onCloseViewer = { viewModel.setPrivacyPolicyDialogOpen(false) }
                    )
                }
            }

            // Dialog: Unsaved Changes Confirmation (when Auto-Save is OFF and dirty file tab is closed)
            if (state.showUnsavedChangesDialog && state.filePendingClose != null) {
                AlertDialog(
                    onDismissRequest = { viewModel.dismissUnsavedChangesDialog() },
                    containerColor = StudioDarkSurface,
                    icon = {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = "Unsaved Changes",
                            tint = StudioOrange,
                            modifier = Modifier.size(32.dp)
                        )
                    },
                    title = {
                        Text(
                            text = "Unsaved Changes",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                    },
                    text = {
                        Text(
                            text = "Do you want to save changes to '${state.filePendingClose?.name}' before closing? Auto-Save is currently turned OFF.",
                            color = Color.LightGray,
                            fontSize = 13.sp
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = { viewModel.saveAndClosePendingFile() },
                            colors = ButtonDefaults.buttonColors(containerColor = StudioGreen),
                            modifier = Modifier.testTag("save_and_close_button")
                        ) {
                            Text("Save & Close", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = { viewModel.discardAndClosePendingFile() },
                                colors = ButtonDefaults.textButtonColors(contentColor = StudioRed),
                                modifier = Modifier.testTag("discard_changes_button")
                            ) {
                                Text("Discard")
                            }
                            TextButton(
                                onClick = { viewModel.dismissUnsavedChangesDialog() },
                                colors = ButtonDefaults.textButtonColors(contentColor = Color.LightGray),
                                modifier = Modifier.testTag("cancel_close_button")
                            ) {
                                Text("Cancel")
                            }
                        }
                    }
                )
            }

            // Dialog: Project Importer & Offline Module Analyzer
            if (state.showProjectImporterDialog) {
                ProjectImporterDialog(
                    installedModules = state.modules,
                    onImportProjectConfirmed = { importedFiles, importedModules ->
                        viewModel.importProjectFiles(importedFiles)
                        importedModules.forEach { viewModel.importOfflineModule(it) }
                        viewModel.setProjectImporterDialogOpen(false)
                    },
                    onInstallOfflineModule = { module ->
                        viewModel.importOfflineModule(module)
                    },
                    onDismiss = { viewModel.setProjectImporterDialogOpen(false) },
                    initialAnalysisResult = state.folderAnalysisResult,
                    onPickProjectFolder = { folderTreeLauncher.launch(null) }
                )
            }

            // Dialog: Save Project to Downloads Confirmation
            if (state.showSaveProjectSuccessDialog) {
                val saveResult = state.lastSavedProjectResult
                val isSuccess = saveResult?.isSuccess == true
                AlertDialog(
                    onDismissRequest = { viewModel.dismissSaveProjectSuccessDialog() },
                    containerColor = StudioDarkSurface,
                    icon = {
                        Icon(
                            imageVector = if (isSuccess) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = if (isSuccess) StudioGreen else StudioRed,
                            modifier = Modifier.size(36.dp)
                        )
                    },
                    title = {
                        Text(
                            text = if (isSuccess) "Project Saved to Downloads" else "Save Project Failed",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                    },
                    text = {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (isSuccess && saveResult != null) {
                                Text(
                                    text = "Your project has been packaged as a standalone offline ZIP archive and written directly to your Android device's Downloads directory.",
                                    color = Color.LightGray,
                                    fontSize = 13.sp
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(StudioDarkBg)
                                        .padding(10.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row {
                                            Text("File: ", color = Color.Gray, fontSize = 11.sp)
                                            Text(saveResult.fileName, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Row {
                                            Text("Size: ", color = Color.Gray, fontSize = 11.sp)
                                            Text(saveResult.formattedSize, color = StudioGreen, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text("Files: ", color = Color.Gray, fontSize = 11.sp)
                                            Text("${saveResult.fileCount} items", color = Color.White, fontSize = 11.sp)
                                        }
                                        Row {
                                            Text("Path: ", color = Color.Gray, fontSize = 11.sp)
                                            Text(saveResult.filePath ?: "Downloads/${saveResult.fileName}", color = StudioBlueLight, fontSize = 10.sp, maxLines = 2)
                                        }
                                    }
                                }
                                Text(
                                    text = "Zero API keys or cloud connections required. This archive can be opened in Android Studio or imported back into KotlinDroid via 'Import Project'.",
                                    color = Color(0xFFA1A3A7),
                                    fontSize = 11.sp
                                )
                            } else {
                                Text(
                                    text = saveResult?.errorMessage ?: "An unexpected error occurred while saving project to Downloads.",
                                    color = StudioRed,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = { viewModel.dismissSaveProjectSuccessDialog() },
                            colors = ButtonDefaults.buttonColors(containerColor = StudioGreen),
                            modifier = Modifier.testTag("dismiss_save_success_dialog_button")
                        ) {
                            Text("OK", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = if (isSuccess) {
                        {
                            TextButton(
                                onClick = {
                                    viewModel.dismissSaveProjectSuccessDialog()
                                    viewModel.setProjectImporterDialogOpen(true)
                                }
                            ) {
                                Text("Open Importer", color = StudioBlueLight)
                            }
                        }
                    } else null
                )
            }
        }
    }
}
}

