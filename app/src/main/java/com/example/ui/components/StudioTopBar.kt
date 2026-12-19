package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BuildTaskType
import com.example.data.repository.SdkInstallStatus
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun StudioTopBar(
    selectedTarget: String,
    onTargetChange: (String) -> Unit,
    selectedVariant: String,
    onVariantChange: (String) -> Unit,
    isBuilding: Boolean,
    onBuildClick: () -> Unit,
    onBuildApkClick: () -> Unit = {},
    selectedBuildTask: BuildTaskType = BuildTaskType.FULL_APK,
    onSelectBuildTask: (BuildTaskType) -> Unit = {},
    onExecuteBuildTask: (BuildTaskType) -> Unit = {},
    onOpenBuildOutputClick: () -> Unit = {},
    issuesCount: Int = 0,
    onSyncClick: () -> Unit,
    onOpenModulesClick: () -> Unit,
    onOpenIconStudioClick: () -> Unit,
    onOpenApkAnalyzerClick: () -> Unit,
    onOpenVcsClick: () -> Unit,
    onOpenManifestStudioClick: () -> Unit,
    onOpenSdkManagerClick: () -> Unit,
    onToggleSidebarClick: () -> Unit,
    onOutputApkClick: () -> Unit,
    onOpenOfflineProofClick: () -> Unit = {},
    onOpenRustImportClick: () -> Unit = {},
    onOpenNewProjectWizard: () -> Unit = {},
    onOpenSavedProjectsClick: () -> Unit = {},
    onOpenGlobalSearchClick: () -> Unit = {},
    onOpenDexDisassemblerClick: () -> Unit = {},
    onReplayBootAnimationClick: () -> Unit = {},
    onOpenSettingsClick: () -> Unit = {},
    isAutoSaveEnabled: Boolean = true,
    onToggleAutoSave: (Boolean) -> Unit = {},
    activeTab: String = "Editor",
    onTabSelect: (String) -> Unit = {},
    onSaveProjectToDownloadsClick: () -> Unit = {},
    onOpenProjectImporterClick: () -> Unit = {},
    onImportPhotoClick: () -> Unit = {},
    showTopSliderBar: Boolean = true,
    onToggleTopSliderBar: () -> Unit = {},
    editorFontSize: Float = 12f,
    onFontSizeChange: (Float) -> Unit = {},
    sdkStatus: SdkInstallStatus = SdkInstallStatus.NOT_INSTALLED,
    isSyncingGradle: Boolean = false,
    modifier: Modifier = Modifier
) {
    var showTargetMenu by remember { mutableStateOf(false) }
    var showVariantMenu by remember { mutableStateOf(false) }
    var showBuildTaskMenu by remember { mutableStateOf(false) }

    val targets = listOf("app", "voxel-game", "cxx-native", "rust-engine")
    val variants = listOf("debug", "release")

    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val canScrollLeft by remember { derivedStateOf { scrollState.value > 10 } }
    val canScrollRight by remember { derivedStateOf { scrollState.value < scrollState.maxValue - 10 } }

    Surface(
        color = StudioDarkHeader,
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 4.dp),
                contentAlignment = Alignment.CenterStart
            ) {
            // Horizontally slidable top bar with generous touch buffer to prevent notification drag
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .horizontalScroll(scrollState)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
            // ==========================================
            // GROUP 1: Drawer Toggle & Brand / Offline
            // ==========================================
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(StudioDarkSurface, RoundedCornerShape(8.dp))
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                IconButton(
                    onClick = onToggleSidebarClick,
                    modifier = Modifier.testTag("toggle_sidebar_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Menu,
                        contentDescription = "Toggle Project View",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .background(StudioGreen, RoundedCornerShape(4.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Android,
                        contentDescription = "Studio Icon",
                        tint = Color.Black,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "KotlinDroid",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.width(6.dp))

                // Official Android SDK status badge (triggers SDK downloader/verifier)
                val (sdkLabel, sdkBadgeColor, sdkIcon) = when (sdkStatus) {
                    SdkInstallStatus.READY -> Triple("SDK READY", StudioGreen, Icons.Default.Verified)
                    SdkInstallStatus.PARTIAL_MISSING -> Triple("FIX SDK", StudioOrange, Icons.Default.Warning)
                    SdkInstallStatus.NOT_INSTALLED -> Triple("GET SDK", StudioBlueLight, Icons.Default.CloudDownload)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(sdkBadgeColor.copy(alpha = 0.16f))
                        .clickable { onOpenSdkManagerClick() }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("topbar_sdk_status_badge")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = sdkIcon,
                            contentDescription = "Android SDK Status",
                            tint = sdkBadgeColor,
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = sdkLabel,
                            color = sdkBadgeColor,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(modifier = Modifier.width(3.dp))

                // Auto-Save Status Badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isAutoSaveEnabled) StudioGreen.copy(alpha = 0.2f) else StudioOrange.copy(alpha = 0.2f))
                        .clickable { onToggleAutoSave(!isAutoSaveEnabled) }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("topbar_autosave_badge")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Save,
                            contentDescription = "Auto Save Status",
                            tint = if (isAutoSaveEnabled) StudioGreen else StudioOrange,
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = if (isAutoSaveEnabled) "AUTO-SAVE: ON" else "AUTO-SAVE: OFF",
                            color = if (isAutoSaveEnabled) StudioGreen else StudioOrange,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(modifier = Modifier.width(3.dp))

                // Prominent New Project Button
                Button(
                    onClick = onOpenNewProjectWizard,
                    colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(30.dp)
                        .testTag("topbar_new_project_wizard_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AddCircleOutline,
                        contentDescription = "New Project",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "New Project",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))

                // Open Saved Projects Button
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioGreen.copy(alpha = 0.2f))
                        .clickable { onOpenSavedProjectsClick() }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("topbar_saved_projects_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = "Saved Projects",
                            tint = StudioGreen,
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "SAVED PROJECTS",
                            color = StudioGreen,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(modifier = Modifier.width(4.dp))

                // Replay Code Boot Animation Button
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioPurple.copy(alpha = 0.2f))
                        .clickable { onReplayBootAnimationClick() }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("topbar_replay_boot_animation_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.PlayCircleOutline,
                            contentDescription = "Code Animation",
                            tint = StudioPurpleLight,
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "CODE INTRO",
                            color = StudioPurpleLight,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(modifier = Modifier.width(4.dp))
            }

            // Group Divider
            Box(modifier = Modifier.width(1.dp).height(24.dp).background(StudioDarkBorder))

            // ==========================================
            // QUICK NAVIGATION: Editor, Files, 3D Voxel, Logs, Shell
            // ==========================================
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .background(StudioDarkSurface, RoundedCornerShape(8.dp))
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                val navTabs = listOf(
                    Triple("Editor", Icons.Default.Code, "Editor"),
                    Triple("Project", Icons.Default.Folder, "Files"),
                    Triple("Voxel", Icons.Default.ViewInAr, "3D Voxel"),
                    Triple("Logs", Icons.Default.FilterList, "Logcat"),
                    Triple("Terminal", Icons.Default.Terminal, "Shell")
                )

                navTabs.forEach { (tabId, icon, label) ->
                    val isTabActive = activeTab == tabId
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isTabActive) StudioBlue else Color.Transparent)
                            .clickable { onTabSelect(tabId) }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = if (isTabActive) Color.White else Color.LightGray,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = label,
                                color = if (isTabActive) Color.White else Color.LightGray,
                                fontSize = 11.sp,
                                fontWeight = if (isTabActive) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            // Group Divider
            Box(modifier = Modifier.width(1.dp).height(24.dp).background(StudioDarkBorder))

            // ==========================================
            // GROUP 2: Target & Variant Dropdowns
            // ==========================================
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Target selector
                Box {
                    Row(
                        modifier = Modifier
                            .background(StudioDarkSurface, RoundedCornerShape(6.dp))
                            .clickable { showTargetMenu = true }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("target_selector"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Widgets,
                            contentDescription = null,
                            tint = StudioBlue,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = selectedTarget,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = null,
                            tint = Color.Gray,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showTargetMenu,
                        onDismissRequest = { showTargetMenu = false },
                        modifier = Modifier.background(StudioDarkSurface)
                    ) {
                        targets.forEach { target ->
                            DropdownMenuItem(
                                text = { Text(target, color = Color.White, fontSize = 12.sp) },
                                onClick = {
                                    onTargetChange(target)
                                    showTargetMenu = false
                                }
                            )
                        }
                    }
                }

                // Build Variant selector (debug / release)
                Box {
                    Row(
                        modifier = Modifier
                            .background(StudioDarkSurface, RoundedCornerShape(6.dp))
                            .clickable { showVariantMenu = true }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedVariant,
                            color = if (selectedVariant == "debug") StudioGreenLight else StudioOrange,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = null,
                            tint = Color.Gray,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showVariantMenu,
                        onDismissRequest = { showVariantMenu = false },
                        modifier = Modifier.background(StudioDarkSurface)
                    ) {
                        variants.forEach { v ->
                            DropdownMenuItem(
                                text = { Text(v, color = Color.White, fontSize = 12.sp) },
                                onClick = {
                                    onVariantChange(v)
                                    showVariantMenu = false
                                }
                            )
                        }
                    }
                }
            }

            // Group Divider
            Box(modifier = Modifier.width(1.dp).height(24.dp).background(StudioDarkBorder))

            // ==========================================
            // GROUP 3: Build & Output Actions (Separate Target & Full APK)
            // ==========================================
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // BUILD BUTTON ("Build" ONLY - no build target selector on slider bar)
                val isRelease = selectedVariant == "release"
                val buttonColor = if (isRelease) StudioOrange else StudioGreen

                Button(
                    onClick = onBuildClick,
                    enabled = !isBuilding,
                    colors = ButtonDefaults.buttonColors(containerColor = buttonColor),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("compile_target_button")
                ) {
                    if (isBuilding) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            color = Color.Black,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Building...",
                            color = Color.Black,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Build",
                            tint = Color.Black,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Build",
                            color = Color.Black,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // DEDICATED BUILD APK BUTTON ON SLIDER BAR
                Button(
                    onClick = onBuildApkClick,
                    enabled = !isBuilding,
                    colors = ButtonDefaults.buttonColors(containerColor = StudioGreen),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("build_apk_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = "Build APK",
                        tint = Color.Black,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Build APK",
                        color = Color.Black,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // DEDICATED BUILD OUTPUT & OFFLINE PROBLEM DETECTOR BUTTON
                OutlinedButton(
                    onClick = onOpenBuildOutputClick,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (issuesCount > 0) StudioRed else StudioBlue.copy(alpha = 0.8f)
                    ),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("open_build_output_button")
                ) {
                    Icon(
                        imageVector = if (issuesCount > 0) Icons.Default.ErrorOutline else Icons.Default.Analytics,
                        contentDescription = "Build Output & Problem Detector",
                        tint = if (issuesCount > 0) StudioRed else StudioBlueLight,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (issuesCount > 0) "$issuesCount Problems" else "Build Output",
                        color = if (issuesCount > 0) StudioRed else StudioBlueLight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // APK Output Center icon
                IconButton(
                    onClick = onOutputApkClick,
                    modifier = Modifier.testTag("output_apk_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Inventory2,
                        contentDescription = "View Output APK",
                        tint = StudioGreenLight,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // SAVE PROJECT DIRECTLY TO DOWNLOADS
                Button(
                    onClick = onSaveProjectToDownloadsClick,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A8A)),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("save_project_downloads_button")
                ) {
                    Icon(Icons.Default.SaveAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Save Project", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                // IMPORT PROJECT ARCHIVE
                OutlinedButton(
                    onClick = onOpenProjectImporterClick,
                    border = androidx.compose.foundation.BorderStroke(1.dp, StudioBlue.copy(alpha = 0.8f)),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("open_project_importer_button")
                ) {
                    Icon(Icons.Default.DriveFolderUpload, contentDescription = null, tint = StudioBlueLight, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Import Project", color = StudioBlueLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                // IMPORT PHOTO (PNG/JPEG)
                OutlinedButton(
                    onClick = onImportPhotoClick,
                    border = androidx.compose.foundation.BorderStroke(1.dp, StudioGreen.copy(alpha = 0.8f)),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("import_photo_button")
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = StudioGreenLight, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("+ Photo", color = StudioGreenLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                // Toggle Top Slider Bar
                IconButton(
                    onClick = onToggleTopSliderBar,
                    modifier = Modifier.testTag("toggle_top_slider_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Toggle Slider Bar",
                        tint = if (showTopSliderBar) StudioBlue else Color.LightGray,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Group Divider
            Box(modifier = Modifier.width(1.dp).height(24.dp).background(StudioDarkBorder))

            // ==========================================
            // GROUP 4: Native & Modules (Rust / NDK)
            // ==========================================
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Rust .so & ZIP Native Library Importer
                IconButton(
                    onClick = onOpenRustImportClick,
                    modifier = Modifier.testTag("open_rust_import_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Memory,
                        contentDescription = "Import Rust .so / ZIP",
                        tint = StudioOrange,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Modules Manager (.aar, .jar, .zip)
                IconButton(
                    onClick = onOpenModulesClick,
                    modifier = Modifier.testTag("open_modules_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Extension,
                        contentDescription = "Modules (.aar, .jar, .zip)",
                        tint = StudioPurple,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Group Divider
            Box(modifier = Modifier.width(1.dp).height(24.dp).background(StudioDarkBorder))

            // ==========================================
            // GROUP 5: Studio Tools & Diagnostics
            // ==========================================
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // APK Analyzer
                IconButton(
                    onClick = onOpenApkAnalyzerClick
                ) {
                    Icon(
                        imageVector = Icons.Default.Analytics,
                        contentDescription = "APK Analyzer",
                        tint = StudioBlue,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Global Project Search & Grep Engine
                IconButton(
                    onClick = onOpenGlobalSearchClick,
                    modifier = Modifier.testTag("open_global_search_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search & Grep in Project",
                        tint = StudioBlue,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // DEX & Smali Bytecode Disassembler
                IconButton(
                    onClick = onOpenDexDisassemblerClick,
                    modifier = Modifier.testTag("open_dex_disassembler_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DataObject,
                        contentDescription = "DEX & Smali Disassembler",
                        tint = StudioPurple,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Local Git VCS
                IconButton(
                    onClick = onOpenVcsClick
                ) {
                    Icon(
                        imageVector = Icons.Default.Commit,
                        contentDescription = "Git VCS",
                        tint = StudioOrange,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Manifest Permissions Studio
                IconButton(
                    onClick = onOpenManifestStudioClick
                ) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = "Manifest Permissions",
                        tint = StudioYellow,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // SDK & Gradle Config Manager
                IconButton(
                    onClick = onOpenSdkManagerClick
                ) {
                    Icon(
                        imageVector = Icons.Default.SettingsSuggest,
                        contentDescription = "SDK Manager",
                        tint = Color.LightGray,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // App Icon Studio
                IconButton(
                    onClick = onOpenIconStudioClick,
                    modifier = Modifier.testTag("open_icon_studio_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = "App Icon",
                        tint = StudioOrange,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Project Sync Gradle Button
                OutlinedButton(
                    onClick = onSyncClick,
                    enabled = !isSyncingGradle,
                    border = androidx.compose.foundation.BorderStroke(1.dp, StudioBlue.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("sync_gradle_button")
                ) {
                    if (isSyncingGradle) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            color = StudioBlueLight,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Syncing...", color = StudioBlueLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = "Sync Gradle",
                            tint = StudioBlueLight,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sync Gradle", color = StudioBlueLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // IDE Preferences & Settings
                IconButton(
                    onClick = onOpenSettingsClick,
                    modifier = Modifier.testTag("open_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "IDE Preferences & Auto-Save",
                        tint = StudioBlue,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Right End Padding
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 4.dp, end = 10.dp)
            ) {
                Text(
                    text = "More",
                    color = Color(0xFF6B7280),
                    fontFamily = StudioSansFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Left scroll assist arrow (tappable to slide without touching screen edge)
        if (canScrollLeft) {
            IconButton(
                onClick = {
                    coroutineScope.launch {
                        scrollState.animateScrollBy(-220f)
                    }
                },
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 2.dp)
                    .background(StudioDarkHeader.copy(alpha = 0.95f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.ChevronLeft,
                    contentDescription = "Scroll Left",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Right scroll assist arrow (tappable to slide without touching screen edge)
        if (canScrollRight) {
            IconButton(
                onClick = {
                    coroutineScope.launch {
                        scrollState.animateScrollBy(220f)
                    }
                },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 2.dp)
                    .background(StudioDarkHeader.copy(alpha = 0.95f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Scroll Right",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }

    // ==========================================
    // TOP SLIDER BAR: Live Zoom & Editor Scale Controller
    // ==========================================
        AnimatedVisibility(
            visible = showTopSliderBar,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Surface(
                color = Color(0xFF16181D),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("top_slider_bar_container")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Editor Scale",
                                tint = StudioBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Editor Font Scale",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(StudioBlue.copy(alpha = 0.2f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "${editorFontSize.toInt()} sp",
                                    color = StudioBlueLight,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Preset chips row & dismiss button
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(10f to "Compact", 12f to "Default", 14f to "Medium", 18f to "Large").forEach { (size, label) ->
                                val isSelected = (editorFontSize.toInt() == size.toInt())
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(
                                            if (isSelected) StudioBlue else Color(0xFF22252B)
                                        )
                                        .clickable { onFontSizeChange(size) }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                        .testTag("font_preset_${size.toInt()}sp")
                                ) {
                                    Text(
                                        text = label,
                                        color = if (isSelected) Color.White else Color(0xFFA1A3A7),
                                        fontSize = 9.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }

                            IconButton(
                                onClick = onToggleTopSliderBar,
                                modifier = Modifier
                                    .testTag("close_top_slider_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Hide Slider Bar",
                                    tint = Color.Gray,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    // Interactive Slider
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "8sp",
                            color = Color.DarkGray,
                            fontSize = 9.sp
                        )
                        Slider(
                            value = editorFontSize,
                            onValueChange = { onFontSizeChange(it) },
                            valueRange = 8f..24f,
                            steps = 15,
                            colors = SliderDefaults.colors(
                                thumbColor = StudioBlue,
                                activeTrackColor = StudioBlue,
                                inactiveTrackColor = Color(0xFF2A2E37)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(28.dp)
                                .padding(horizontal = 6.dp)
                                .testTag("top_font_slider")
                        )
                        Text(
                            text = "24sp",
                            color = Color.DarkGray,
                            fontSize = 9.sp
                        )
                    }
                }
            }
        }
    }
}
}


