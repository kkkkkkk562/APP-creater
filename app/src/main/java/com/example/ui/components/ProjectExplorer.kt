package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowRight
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FileLanguage
import com.example.data.model.ProjectFile
import com.example.data.model.ProjectModule
import com.example.ui.theme.*

@Composable
fun ProjectExplorer(
    files: List<ProjectFile>,
    modules: List<ProjectModule>,
    activeFilePath: String?,
    onFileSelect: (ProjectFile) -> Unit,
    onAddNewFile: (path: String, name: String, template: String) -> Unit,
    onDeleteFile: (ProjectFile) -> Unit,
    onRenameFile: ((oldFile: ProjectFile, newName: String) -> Unit)? = null,
    onOpenModuleManager: () -> Unit,
    onOpenNewProjectWizard: () -> Unit = {},
    onOpenSavedProjects: () -> Unit = {},
    onOpenProjectFolder: () -> Unit = {},
    onSyncGradle: () -> Unit = {},
    isSyncingGradle: Boolean = false,
    modifier: Modifier = Modifier
) {
    var expandedFolders by remember {
        mutableStateOf(setOf("app", "manifests", "kotlin+java", "cpp", "rust", "voxel", "res", "modules", "Gradle Scripts", "root", "workspace"))
    }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var fileSearchFilter by remember { mutableStateOf("") }
    var fileToRename by remember { mutableStateOf<ProjectFile?>(null) }
    var fileToDelete by remember { mutableStateOf<ProjectFile?>(null) }
    var renameInput by remember { mutableStateOf("") }

    val hasAppStructure = remember(files) { files.any { it.path.startsWith("app/") } }
    var explorerViewMode by remember(hasAppStructure) { mutableStateOf(if (hasAppStructure) "Android" else "Project") }

    val filteredFiles = remember(files, fileSearchFilter) {
        if (fileSearchFilter.isBlank()) files
        else files.filter { it.name.contains(fileSearchFilter, ignoreCase = true) || it.path.contains(fileSearchFilter, ignoreCase = true) }
    }

    // Precompute categorized file lists
    val manifestFiles = remember(files) { files.filter { it.name.endsWith(".xml") && it.path.contains("manifest", ignoreCase = true) } }
    val kjFiles = remember(files) { files.filter { (it.language == FileLanguage.KOTLIN || it.language == FileLanguage.JAVA) && it.path.startsWith("app/") && !it.name.contains("gradle") } }
    val cppFiles = remember(files) { files.filter { it.language == FileLanguage.CPP || (it.path.contains("cpp") && it.path.startsWith("app/")) } }
    val rustFiles = remember(files) { files.filter { it.language == FileLanguage.RUST || (it.path.contains("rust") && it.path.startsWith("app/")) } }
    val voxelFiles = remember(files) { files.filter { it.path.contains("voxel") && it.path.startsWith("app/") } }
    val resFiles = remember(files) { files.filter { it.path.contains("res/") && !it.name.contains("manifest") } }
    val moduleFiles = remember(files) { files.filter { it.path.startsWith("modules/") } }
    val gradleFiles = remember(files) { files.filter { it.path.endsWith(".gradle.kts") || it.path.endsWith(".gradle") || it.path.endsWith(".properties") } }
    val rootAndCustomFiles = remember(files) {
        files.filter { !it.path.startsWith("app/") && !it.path.startsWith("modules/") && !it.path.endsWith(".gradle.kts") && !it.path.endsWith(".gradle") && !it.path.endsWith(".properties") }
    }

    // Direct folder mapping for Project Files view
    val (rootFiles, directFolderMap) = remember(files) {
        val roots = mutableListOf<ProjectFile>()
        val folders = mutableMapOf<String, MutableList<ProjectFile>>()
        files.forEach { file ->
            if (file.path.contains('/')) {
                val folderName = file.path.substringBefore('/')
                folders.getOrPut(folderName) { mutableListOf() }.add(file)
            } else {
                roots.add(file)
            }
        }
        Pair(roots.toList(), folders.mapValues { it.value.toList() })
    }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(StudioDarkSurface)
    ) {
        // Human-Crafted Explorer Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioDarkPanelBg)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // View Mode Toggle (Android vs Project)
                Surface(
                    color = StudioDarkActiveTab,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StudioDarkBorder),
                    modifier = Modifier.clickable {
                        explorerViewMode = if (explorerViewMode == "Android") "Project" else "Android"
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (explorerViewMode == "Android") Icons.Default.Android else Icons.Default.Folder,
                            contentDescription = null,
                            tint = if (explorerViewMode == "Android") StudioGreen else StudioBlue,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = explorerViewMode,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Default.UnfoldMore,
                            contentDescription = null,
                            tint = Color.Gray,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${files.size} files",
                    color = Color.Gray,
                    fontSize = 11.sp
                )
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onOpenProjectFolder,
                    modifier = Modifier.testTag("explorer_open_folder_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DriveFolderUpload,
                        contentDescription = "Open Project Folder",
                        tint = StudioBlueLight,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = onOpenSavedProjects,
                    modifier = Modifier.testTag("explorer_saved_projects_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = "Saved Projects",
                        tint = StudioGreen,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = onOpenNewProjectWizard,
                    modifier = Modifier.testTag("explorer_new_project_wizard_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoFixHigh,
                        contentDescription = "New Project Wizard",
                        tint = StudioBlue,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = { showNewFileDialog = true },
                    modifier = Modifier.testTag("new_file_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "New File",
                        tint = StudioGreenLight,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onOpenModuleManager,
                    modifier = Modifier.testTag("explorer_modules_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Extension,
                        contentDescription = "Modules",
                        tint = StudioPurple,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Quick Workspace Actions Strip (New Project, Sync Gradle, Open Folder)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioDarkPanelBg)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onOpenNewProjectWizard,
                colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                shape = RoundedCornerShape(6.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier
                    .height(30.dp)
                    .testTag("explorer_new_project_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("New Project", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = onSyncGradle,
                enabled = !isSyncingGradle,
                border = BorderStroke(1.dp, StudioGreen.copy(alpha = 0.65f)),
                shape = RoundedCornerShape(6.dp),
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                modifier = Modifier
                    .height(30.dp)
                    .testTag("explorer_sync_gradle_button")
            ) {
                if (isSyncingGradle) {
                    CircularProgressIndicator(modifier = Modifier.size(11.dp), color = StudioGreenLight, strokeWidth = 1.5.dp)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Syncing", color = StudioGreenLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Default.Sync, contentDescription = null, tint = StudioGreenLight, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Sync Gradle", color = StudioGreenLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }

            OutlinedButton(
                onClick = onOpenProjectFolder,
                border = BorderStroke(1.dp, StudioDarkBorder),
                shape = RoundedCornerShape(6.dp),
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                modifier = Modifier.height(30.dp)
            ) {
                Icon(Icons.Default.DriveFolderUpload, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(13.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Open Folder", color = Color.LightGray, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // Quick File Search Filter
        Surface(
            color = StudioDarkSurface,
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .height(26.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 6.dp)
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(13.dp))
                Spacer(modifier = Modifier.width(4.dp))
                BasicTextField(
                    value = fileSearchFilter,
                    onValueChange = { fileSearchFilter = it },
                    textStyle = TextStyle(color = Color.White, fontSize = 11.sp),
                    cursorBrush = SolidColor(StudioBlue),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (fileSearchFilter.isEmpty()) Text("Filter files...", color = Color.Gray, fontSize = 11.sp)
                        inner()
                    }
                )
                if (fileSearchFilter.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear",
                        tint = Color.Gray,
                        modifier = Modifier
                            .size(14.dp)
                            .clickable { fileSearchFilter = "" }
                    )
                }
            }
        }

        HorizontalDivider(color = StudioDarkBorder, thickness = 1.dp)

        // Empty Workspace State
        if (files.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StudioDarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(StudioBlue.copy(alpha = 0.2f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Layers, contentDescription = null, tint = StudioBlueLight, modifier = Modifier.size(24.dp))
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Empty Activity Workspace",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "No files in this project yet. Start with a blank canvas or create files with or without folder structure.",
                            color = Color.LightGray,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { showNewFileDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Create First File", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else if (fileSearchFilter.isNotBlank()) {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                items(filteredFiles) { file ->
                    TreeFileItem(
                        file = file,
                        isSelected = activeFilePath == file.path,
                        depth = 0,
                        onClick = { onFileSelect(file) },
                        onDelete = { fileToDelete = file },
                        onRename = {
                            fileToRename = file
                            renameInput = file.name
                        }
                    )
                }
            }
        } else if (explorerViewMode == "Project" || !hasAppStructure) {
            // Raw Project Hierarchy (Folders & Root Files)
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 4.dp)
            ) {
                // Folders
                val sortedFolders = directFolderMap.keys.sorted()
                sortedFolders.forEach { folderPath ->
                    val folderFiles = directFolderMap[folderPath] ?: emptyList()
                    item(key = "folder_$folderPath") {
                        TreeFolderItem(
                            title = folderPath,
                            icon = if (folderPath.startsWith("app")) Icons.Default.Android else Icons.Default.Folder,
                            iconTint = if (folderPath.startsWith("app")) StudioGreen else StudioBlueLight,
                            isExpanded = expandedFolders.contains(folderPath),
                            depth = 0,
                            onClick = {
                                expandedFolders = if (expandedFolders.contains(folderPath)) {
                                    expandedFolders - folderPath
                                } else {
                                    expandedFolders + folderPath
                                }
                            }
                        )
                    }
                    if (expandedFolders.contains(folderPath)) {
                        items(folderFiles, key = { "file_${it.path}" }) { file ->
                            TreeFileItem(
                                file = file,
                                isSelected = activeFilePath == file.path,
                                depth = 1,
                                onClick = { onFileSelect(file) },
                                onDelete = { fileToDelete = file },
                                onRename = {
                                    fileToRename = file
                                    renameInput = file.name
                                }
                            )
                        }
                    }
                }

                // Root Files (no parent folder)
                if (rootFiles.isNotEmpty()) {
                    item(key = "header_root_files") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, top = 8.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ROOT FILES (${rootFiles.size})",
                                color = Color.Gray,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }
                    items(rootFiles, key = { "root_${it.path}" }) { file ->
                        TreeFileItem(
                            file = file,
                            isSelected = activeFilePath == file.path,
                            depth = 0,
                            onClick = { onFileSelect(file) },
                            onDelete = { fileToDelete = file },
                            onRename = {
                                fileToRename = file
                                renameInput = file.name
                            }
                        )
                    }
                }
            }
        } else {
            // Android View Mode
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 4.dp)
            ) {
                // APP ROOT MODULE
                item {
                    TreeFolderItem(
                        title = "app",
                        icon = Icons.Default.Android,
                        iconTint = StudioGreen,
                        isExpanded = expandedFolders.contains("app"),
                        depth = 0,
                        onClick = {
                            expandedFolders = if (expandedFolders.contains("app")) expandedFolders - "app" else expandedFolders + "app"
                        }
                    )
                }

                if (expandedFolders.contains("app")) {
                    // Manifests
                    if (manifestFiles.isNotEmpty()) {
                        item {
                            TreeFolderItem(
                                title = "manifests",
                                icon = Icons.Default.Description,
                                iconTint = StudioYellow,
                                isExpanded = expandedFolders.contains("manifests"),
                                depth = 1,
                                onClick = {
                                    expandedFolders = if (expandedFolders.contains("manifests")) expandedFolders - "manifests" else expandedFolders + "manifests"
                                }
                            )
                        }
                        if (expandedFolders.contains("manifests")) {
                            items(manifestFiles) { file ->
                                TreeFileItem(
                                    file = file,
                                    isSelected = activeFilePath == file.path,
                                    depth = 2,
                                    onClick = { onFileSelect(file) },
                                    onDelete = { fileToDelete = file },
                                    onRename = { fileToRename = file; renameInput = file.name }
                                )
                            }
                        }
                    }

                    // Kotlin + Java Sources
                    if (kjFiles.isNotEmpty()) {
                        item {
                            TreeFolderItem(
                                title = "kotlin+java",
                                icon = Icons.Default.Code,
                                iconTint = StudioPurple,
                                isExpanded = expandedFolders.contains("kotlin+java"),
                                depth = 1,
                                onClick = {
                                    expandedFolders = if (expandedFolders.contains("kotlin+java")) expandedFolders - "kotlin+java" else expandedFolders + "kotlin+java"
                                }
                            )
                        }
                        if (expandedFolders.contains("kotlin+java")) {
                            items(kjFiles) { file ->
                                TreeFileItem(
                                    file = file,
                                    isSelected = activeFilePath == file.path,
                                    depth = 2,
                                    onClick = { onFileSelect(file) },
                                    onDelete = { fileToDelete = file },
                                    onRename = { fileToRename = file; renameInput = file.name }
                                )
                            }
                        }
                    }

                    // C++ Clang NDK Sources
                    if (cppFiles.isNotEmpty()) {
                        item {
                            TreeFolderItem(
                                title = "cpp (NDK Clang)",
                                icon = Icons.Default.Memory,
                                iconTint = StudioBlue,
                                isExpanded = expandedFolders.contains("cpp"),
                                depth = 1,
                                onClick = {
                                    expandedFolders = if (expandedFolders.contains("cpp")) expandedFolders - "cpp" else expandedFolders + "cpp"
                                }
                            )
                        }
                        if (expandedFolders.contains("cpp")) {
                            items(cppFiles) { file ->
                                TreeFileItem(
                                    file = file,
                                    isSelected = activeFilePath == file.path,
                                    depth = 2,
                                    onClick = { onFileSelect(file) },
                                    onDelete = { fileToDelete = file },
                                    onRename = { fileToRename = file; renameInput = file.name }
                                )
                            }
                        }
                    }

                    // Rust Cargo Sources
                    if (rustFiles.isNotEmpty()) {
                        item {
                            TreeFolderItem(
                                title = "rust (Cargo NDK)",
                                icon = Icons.Default.Settings,
                                iconTint = StudioOrange,
                                isExpanded = expandedFolders.contains("rust"),
                                depth = 1,
                                onClick = {
                                    expandedFolders = if (expandedFolders.contains("rust")) expandedFolders - "rust" else expandedFolders + "rust"
                                }
                            )
                        }
                        if (expandedFolders.contains("rust")) {
                            items(rustFiles) { file ->
                                TreeFileItem(
                                    file = file,
                                    isSelected = activeFilePath == file.path,
                                    depth = 2,
                                    onClick = { onFileSelect(file) },
                                    onDelete = { fileToDelete = file },
                                    onRename = { fileToRename = file; renameInput = file.name }
                                )
                            }
                        }
                    }

                    // Voxel 3D Engine Scripts
                    if (voxelFiles.isNotEmpty()) {
                        item {
                            TreeFolderItem(
                                title = "voxel (3D Game)",
                                icon = Icons.Default.ViewInAr,
                                iconTint = StudioGreenLight,
                                isExpanded = expandedFolders.contains("voxel"),
                                depth = 1,
                                onClick = {
                                    expandedFolders = if (expandedFolders.contains("voxel")) expandedFolders - "voxel" else expandedFolders + "voxel"
                                }
                            )
                        }
                        if (expandedFolders.contains("voxel")) {
                            items(voxelFiles) { file ->
                                TreeFileItem(
                                    file = file,
                                    isSelected = activeFilePath == file.path,
                                    depth = 2,
                                    onClick = { onFileSelect(file) },
                                    onDelete = { fileToDelete = file },
                                    onRename = { fileToRename = file; renameInput = file.name }
                                )
                            }
                        }
                    }

                    // Resources
                    if (resFiles.isNotEmpty()) {
                        item {
                            TreeFolderItem(
                                title = "res",
                                icon = Icons.Default.Image,
                                iconTint = Color(0xFF6AAB73),
                                isExpanded = expandedFolders.contains("res"),
                                depth = 1,
                                onClick = {
                                    expandedFolders = if (expandedFolders.contains("res")) expandedFolders - "res" else expandedFolders + "res"
                                }
                            )
                        }
                        if (expandedFolders.contains("res")) {
                            items(resFiles) { file ->
                                TreeFileItem(
                                    file = file,
                                    isSelected = activeFilePath == file.path,
                                    depth = 2,
                                    onClick = { onFileSelect(file) },
                                    onDelete = { fileToDelete = file },
                                    onRename = { fileToRename = file; renameInput = file.name }
                                )
                            }
                        }
                    }
                }

                // ROOT / CUSTOM FILES (Files not under app/ or gradle)
                if (rootAndCustomFiles.isNotEmpty()) {
                    item {
                        TreeFolderItem(
                            title = "project files (${rootAndCustomFiles.size})",
                            icon = Icons.Default.Layers,
                            iconTint = StudioBlueLight,
                            isExpanded = expandedFolders.contains("project_files"),
                            depth = 0,
                            onClick = {
                                expandedFolders = if (expandedFolders.contains("project_files")) expandedFolders - "project_files" else expandedFolders + "project_files"
                            }
                        )
                    }
                    if (expandedFolders.contains("project_files")) {
                        items(rootAndCustomFiles) { file ->
                            TreeFileItem(
                                file = file,
                                isSelected = activeFilePath == file.path,
                                depth = 1,
                                onClick = { onFileSelect(file) },
                                onDelete = { fileToDelete = file },
                                onRename = { fileToRename = file; renameInput = file.name }
                            )
                        }
                    }
                }

                // IMPORTED MODULES
                item {
                    TreeFolderItem(
                        title = "modules (${modules.size})",
                        icon = Icons.Default.Extension,
                        iconTint = StudioPurple,
                        isExpanded = expandedFolders.contains("modules"),
                        depth = 0,
                        onClick = {
                            expandedFolders = if (expandedFolders.contains("modules")) expandedFolders - "modules" else expandedFolders + "modules"
                        }
                    )
                }
                if (expandedFolders.contains("modules")) {
                    if (moduleFiles.isEmpty()) {
                        item {
                            Text(
                                text = "  No custom imports yet. Click + to add .aar, .jar or .zip",
                                color = Color.Gray,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(start = 24.dp, top = 2.dp, bottom = 2.dp)
                            )
                        }
                    } else {
                        items(moduleFiles) { file ->
                            TreeFileItem(
                                file = file,
                                isSelected = activeFilePath == file.path,
                                depth = 1,
                                onClick = { onFileSelect(file) },
                                onDelete = { fileToDelete = file },
                                onRename = { fileToRename = file; renameInput = file.name }
                            )
                        }
                    }
                }

                // GRADLE SCRIPTS
                item {
                    TreeFolderItem(
                        title = "Gradle Scripts",
                        icon = Icons.Default.Build,
                        iconTint = StudioBlue,
                        isExpanded = expandedFolders.contains("Gradle Scripts"),
                        depth = 0,
                        onClick = {
                            expandedFolders = if (expandedFolders.contains("Gradle Scripts")) expandedFolders - "Gradle Scripts" else expandedFolders + "Gradle Scripts"
                        }
                    )
                }
                if (expandedFolders.contains("Gradle Scripts")) {
                    items(gradleFiles) { file ->
                        TreeFileItem(
                            file = file,
                            isSelected = activeFilePath == file.path,
                            depth = 1,
                            onClick = { onFileSelect(file) },
                            onDelete = { fileToDelete = file },
                            onRename = { fileToRename = file; renameInput = file.name }
                        )
                    }
                }
            }
        }
    }

    // New File Dialog
    if (showNewFileDialog) {
        var newFileName by remember { mutableStateOf("") }
        var selectedType by remember { mutableStateOf("Kotlin Class (.kt)") }
        var targetLocation by remember { mutableStateOf(if (hasAppStructure) "Structured" else "Root") }
        var customFolderInput by remember { mutableStateOf("") }

        val languageTemplates = listOf(
            Triple("Kotlin", ".kt", Pair(Icons.Default.Code, StudioPurple)),
            Triple("Java", ".java", Pair(Icons.Default.Coffee, StudioOrange)),
            Triple("C++", ".cpp", Pair(Icons.Default.Memory, StudioBlue)),
            Triple("Rust", ".rs", Pair(Icons.Default.Settings, Color(0xFFE57373))),
            Triple("XML Layout", ".xml", Pair(Icons.Default.Code, Color(0xFF6AAB73))),
            Triple("Shader", ".glsl", Pair(Icons.Default.Lightbulb, StudioYellow)),
            Triple("Gradle", ".kts", Pair(Icons.Default.Build, StudioBlue)),
            Triple("Markdown", ".md", Pair(Icons.Default.Description, StudioBlueLight))
        )

        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            containerColor = StudioDarkSurface,
            title = {
                Text("New File", color = Color.White, fontWeight = FontWeight.Bold)
            },
            text = {
                Column {
                    Text("Select Programming Language:", color = Color.LightGray, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))

                    // Horizontal selection of programming languages
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        languageTemplates.forEach { (langName, ext, iconPair) ->
                            val fullKey = when (ext) {
                                ".kt" -> "Kotlin Class (.kt)"
                                ".java" -> "Java Class (.java)"
                                ".xml" -> "Layout XML (.xml)"
                                ".cpp" -> "C++ Source (.cpp)"
                                ".rs" -> "Rust Source (.rs)"
                                ".glsl" -> "Voxel Shader (.glsl)"
                                ".md" -> "Markdown Doc (.md)"
                                else -> "Gradle File (.kts)"
                            }
                            val isSelected = selectedType == fullKey
                            Surface(
                                color = if (isSelected) iconPair.second.copy(alpha = 0.25f) else StudioDarkPanelBg,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) iconPair.second else StudioDarkBorder
                                ),
                                modifier = Modifier
                                    .clickable { selectedType = fullKey }
                                    .padding(vertical = 2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = iconPair.first,
                                        contentDescription = null,
                                        tint = iconPair.second,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = langName,
                                        color = if (isSelected) Color.White else Color.LightGray,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 12.sp
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = ext,
                                        color = iconPair.second,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Target Placement:", color = Color.LightGray, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (hasAppStructure) {
                            FilterChip(
                                selected = targetLocation == "Structured",
                                onClick = { targetLocation = "Structured" },
                                label = { Text("Standard Module", fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = StudioBlue.copy(alpha = 0.25f),
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                        FilterChip(
                            selected = targetLocation == "Root",
                            onClick = { targetLocation = "Root" },
                            label = { Text("Root (/)", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StudioBlue.copy(alpha = 0.25f),
                                selectedLabelColor = Color.White
                            )
                        )
                        FilterChip(
                            selected = targetLocation == "Custom",
                            onClick = { targetLocation = "Custom" },
                            label = { Text("Custom Folder", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StudioBlue.copy(alpha = 0.25f),
                                selectedLabelColor = Color.White
                            )
                        )
                    }

                    if (targetLocation == "Custom") {
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = customFolderInput,
                            onValueChange = { customFolderInput = it },
                            label = { Text("Folder Name (e.g. src/utils)") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = StudioBlue,
                                unfocusedBorderColor = StudioDarkBorder,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newFileName,
                        onValueChange = { newFileName = it },
                        label = { Text("File Name (e.g. MyComponent)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = StudioBlue,
                            unfocusedBorderColor = StudioDarkBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("new_file_name_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newFileName.isNotBlank()) {
                            val ext = when {
                                selectedType.contains(".kt") -> ".kt"
                                selectedType.contains(".java") -> ".java"
                                selectedType.contains(".xml") -> ".xml"
                                selectedType.contains(".cpp") -> ".cpp"
                                selectedType.contains(".rs") -> ".rs"
                                selectedType.contains(".glsl") -> ".glsl"
                                selectedType.contains(".md") -> ".md"
                                else -> ".kts"
                            }
                            val cleanName = if (newFileName.endsWith(ext)) newFileName else "$newFileName$ext"
                            val path = when (targetLocation) {
                                "Root" -> cleanName
                                "Custom" -> {
                                    val folder = customFolderInput.trim().trim('/')
                                    if (folder.isNotEmpty()) "$folder/$cleanName" else cleanName
                                }
                                else -> {
                                    when {
                                        ext == ".kt" || ext == ".java" -> "app/src/main/java/com/example/studio/$cleanName"
                                        ext == ".xml" -> "app/src/main/res/layout/$cleanName"
                                        ext == ".cpp" -> "app/src/main/cpp/$cleanName"
                                        ext == ".rs" -> "app/src/main/rust/$cleanName"
                                        ext == ".glsl" -> "app/src/main/voxel/shaders/$cleanName"
                                        else -> "app/$cleanName"
                                    }
                                }
                            }
                            onAddNewFile(path, cleanName, selectedType)
                            showNewFileDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioGreen),
                    modifier = Modifier.testTag("confirm_create_file_button")
                ) {
                    Text("Create File", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFileDialog = false }) {
                    Text("Cancel", color = Color.Gray)
                }
            }
        )
    }

    // Rename File Dialog
    fileToRename?.let { target ->
        AlertDialog(
            onDismissRequest = { fileToRename = null },
            containerColor = StudioDarkSurface,
            title = { Text("Rename File", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Path: ${target.path}", color = Color.Gray, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = renameInput,
                        onValueChange = { renameInput = it },
                        label = { Text("New file name") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = StudioBlue,
                            unfocusedBorderColor = StudioDarkBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = renameInput.trim()
                        val isValidName = trimmed.isNotBlank() &&
                            trimmed != "." &&
                            trimmed != ".." &&
                            !trimmed.contains('/') &&
                            !trimmed.contains('\\')
                        if (isValidName && trimmed != target.name) {
                            if (onRenameFile != null) {
                                onRenameFile(target, trimmed)
                            } else {
                                val newPath = if (target.path.contains('/')) {
                                    target.path.substringBeforeLast('/') + "/" + trimmed
                                } else {
                                    trimmed
                                }
                                onAddNewFile(newPath, trimmed, target.content)
                                onDeleteFile(target)
                            }
                        }
                        fileToRename = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioBlue)
                ) {
                    Text("Rename")
                }
            },
            dismissButton = {
                TextButton(onClick = { fileToRename = null }) {
                    Text("Cancel", color = Color.Gray)
                }
            }
        )
    }

    // Delete File Confirmation Dialog
    fileToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { fileToDelete = null },
            containerColor = StudioDarkSurface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = StudioRed, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Delete File", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column {
                    Text("Are you sure you want to permanently delete this file?", color = Color.LightGray, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = StudioDarkPanelBg,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, StudioDarkBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = target.path,
                            color = StudioYellow,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteFile(target)
                        fileToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioRed)
                ) {
                    Text("Delete", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { fileToDelete = null }) {
                    Text("Cancel", color = Color.Gray)
                }
            }
        )
    }
}

@Composable
fun TreeFolderItem(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    isExpanded: Boolean,
    depth: Int,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = (8 + depth * 12).dp, top = 3.dp, bottom = 3.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isExpanded) Icons.Default.ArrowDropDown else Icons.AutoMirrored.Filled.ArrowRight,
            contentDescription = null,
            tint = Color.Gray,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(2.dp))
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = title,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TreeFileItem(
    file: ProjectFile,
    isSelected: Boolean,
    depth: Int,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onRename: () -> Unit = {}
) {
    var showMenu by remember { mutableStateOf(false) }

    val iconData = when (file.language) {
        FileLanguage.KOTLIN -> Pair(Icons.Default.Code, StudioPurple)
        FileLanguage.JAVA -> Pair(Icons.Default.Coffee, StudioOrange)
        FileLanguage.XML -> Pair(Icons.Default.Code, Color(0xFF6AAB73))
        FileLanguage.GRADLE -> Pair(Icons.Default.Build, StudioBlue)
        FileLanguage.CPP -> Pair(Icons.Default.Memory, StudioBlue)
        FileLanguage.RUST -> Pair(Icons.Default.Settings, StudioOrange)
        FileLanguage.GLSL -> Pair(Icons.Default.Lightbulb, StudioYellow)
        FileLanguage.JSON, FileLanguage.TOML -> Pair(Icons.Default.DataObject, StudioDarkBorder)
        else -> Pair(Icons.AutoMirrored.Filled.InsertDriveFile, Color.Gray)
    }

    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (isSelected) StudioDarkActiveTab else Color.Transparent,
                    RoundedCornerShape(4.dp)
                )
                .clickable(onClick = onClick)
                .padding(start = (20 + depth * 12).dp, top = 3.dp, bottom = 3.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = iconData.first,
                    contentDescription = null,
                    tint = iconData.second,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${file.name}${if (file.isDirty) " *" else ""}",
                    color = if (isSelected) Color.White else Color(0xFFBCBEC4),
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = { showMenu = true }
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "File Options",
                    tint = Color.Gray,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            modifier = Modifier.background(StudioDarkSurface)
        ) {
            DropdownMenuItem(
                text = { Text("Rename", color = Color.White, fontSize = 12.sp) },
                leadingIcon = {
                    Icon(Icons.Default.Edit, contentDescription = null, tint = StudioBlue, modifier = Modifier.size(16.dp))
                },
                onClick = {
                    showMenu = false
                    onRename()
                }
            )
            DropdownMenuItem(
                text = { Text("Delete", color = StudioRed, fontSize = 12.sp) },
                leadingIcon = {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = StudioRed, modifier = Modifier.size(16.dp))
                },
                onClick = {
                    showMenu = false
                    onDelete()
                }
            )
        }
    }
}
