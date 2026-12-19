package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.*
import com.example.ui.theme.*

@Composable
fun BuildOutputPanel(
    selectedTask: BuildTaskType,
    onSelectTask: (BuildTaskType) -> Unit,
    report: BuildOutputReport?,
    issues: List<BuildIssue>,
    isBuilding: Boolean,
    onRunBuild: (BuildTaskType) -> Unit,
    onScanIssues: () -> Unit,
    onJumpToIssue: (BuildIssue) -> Unit,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0: Problems, 1: Build Stages, 2: Console Log, 3: Artifacts
    var showTaskDropdown by remember { mutableStateOf(false) }

    val errorCount = issues.count { it.severity == DiagnosticSeverity.ERROR }
    val warningCount = issues.count { it.severity == DiagnosticSeverity.WARNING }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF141619))
    ) {
        // TOP CONTROL BAR
        Surface(
            color = StudioDarkHeader,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Construction,
                        contentDescription = null,
                        tint = StudioGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Build Output & Offline Inspector",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    // Separate Build Target Selector
                    Box {
                        Surface(
                            color = StudioDarkSurface,
                            shape = RoundedCornerShape(6.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, StudioDarkBorder),
                            modifier = Modifier
                                .clickable { showTaskDropdown = true }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("build_task_selector_button")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = selectedTask.displayName,
                                    color = StudioBlueLight,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                            }
                        }

                        DropdownMenu(
                            expanded = showTaskDropdown,
                            onDismissRequest = { showTaskDropdown = false },
                            modifier = Modifier.background(StudioDarkSurface)
                        ) {
                            BuildTaskType.values().forEach { task ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(task.displayName, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            Text(task.description, color = Color.Gray, fontSize = 10.sp)
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = when (task) {
                                                BuildTaskType.FULL_APK -> Icons.Default.Android
                                                BuildTaskType.KOTLIN_JAVA -> Icons.Default.Code
                                                BuildTaskType.AAPT2_RESOURCES -> Icons.Default.Description
                                                BuildTaskType.CPP_NDK -> Icons.Default.Terminal
                                                BuildTaskType.RUST_CARGO -> Icons.Default.Settings
                                                BuildTaskType.AAR_LIBRARY -> Icons.Default.Extension
                                                BuildTaskType.DEX_BYTECODE -> Icons.Default.Layers
                                            },
                                            contentDescription = null,
                                            tint = StudioGreen,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    onClick = {
                                        onSelectTask(task)
                                        showTaskDropdown = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Action buttons
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Run Separate Build Button
                    Button(
                        onClick = { onRunBuild(selectedTask) },
                        enabled = !isBuilding,
                        colors = ButtonDefaults.buttonColors(containerColor = StudioGreen),
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("run_separate_build_button")
                    ) {
                        if (isBuilding) {
                            CircularProgressIndicator(modifier = Modifier.size(13.dp), color = Color.Black, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Building...", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Build ${selectedTask.shortName}", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // Scan Issues Button
                    OutlinedButton(
                        onClick = onScanIssues,
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, StudioBlue.copy(alpha = 0.8f))
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, tint = StudioBlueLight, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Inspect Issues", color = StudioBlueLight, fontSize = 11.sp)
                    }

                    if (onClose != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(onClick = onClose) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.LightGray, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // STATUS SUMMARY STRIP
        Surface(
            color = Color(0xFF1E2024),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (report != null) {
                        val statusBg = if (report.isSuccess) StudioGreen.copy(alpha = 0.2f) else StudioRed.copy(alpha = 0.2f)
                        val statusColor = if (report.isSuccess) StudioGreen else StudioRed
                        val statusIcon = if (report.isSuccess) Icons.Default.CheckCircle else Icons.Default.Error

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(statusBg)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(statusIcon, contentDescription = null, tint = statusColor, modifier = Modifier.size(12.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (report.isSuccess) "BUILD SUCCESSFUL" else "BUILD FAILED",
                                    color = statusColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "in ${report.durationMs}ms",
                            color = Color.LightGray,
                            fontSize = 11.sp
                        )

                        if (report.outputArtifactName != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "• Artifact: ${report.outputArtifactName} (${report.outputArtifactSize / 1024} KB)",
                                color = StudioGreenLight,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    } else {
                        Text(
                            text = "Ready to build offline. Select a component above to compile separately.",
                            color = Color.Gray,
                            fontSize = 11.sp
                        )
                    }
                }

                // Problems counter chip
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (errorCount > 0) {
                        Surface(
                            color = StudioRed.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.padding(end = 4.dp).clickable { selectedTab = 0 }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Error, contentDescription = null, tint = StudioRed, modifier = Modifier.size(12.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("$errorCount Errors", color = StudioRed, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (warningCount > 0) {
                        Surface(
                            color = StudioOrange.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.clickable { selectedTab = 0 }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = StudioOrange, modifier = Modifier.size(12.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("$warningCount Warnings", color = StudioOrange, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (errorCount == 0 && warningCount == 0) {
                        Surface(
                            color = StudioGreen.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = StudioGreen, modifier = Modifier.size(12.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("0 Problems", color = StudioGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // TABS: Problems, Stages, Console Logs, Artifacts
        val tabNames = listOf(
            "Problems (${issues.size})",
            "Build Stages (${report?.stages?.size ?: 0})",
            "Console Output",
            "Artifacts"
        )

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = StudioDarkPanelBg,
            contentColor = StudioBlue
        ) {
            tabNames.forEachIndexed { index, name ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text = name,
                            fontSize = 11.sp,
                            fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                            color = if (selectedTab == index) {
                                if (index == 0 && errorCount > 0) StudioRed else Color.White
                            } else Color.Gray
                        )
                    }
                )
            }
        }

        // TAB CONTENT
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp)
        ) {
            when (selectedTab) {
                // TAB 0: PROBLEMS / SPECIFIC AREA INSPECTOR
                0 -> {
                    if (issues.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircleOutline,
                                    contentDescription = null,
                                    tint = StudioGreen,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "No problems found in workspace!",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "All Kotlin, Java, XML, C++, Rust, and Gradle files passed offline syntax checks.",
                                    color = Color.Gray,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(issues) { issue ->
                                IssueCard(
                                    issue = issue,
                                    onJump = { onJumpToIssue(issue) }
                                )
                            }
                        }
                    }
                }

                // TAB 1: BUILD STAGES PIPELINE
                1 -> {
                    if (report == null || report.stages.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Run a build above to inspect individual pipeline stages.",
                                color = Color.Gray,
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(report.stages) { stage ->
                                StageCard(stage = stage)
                            }
                        }
                    }
                }

                // TAB 2: CONSOLE LOG
                2 -> {
                    val logs = report?.rawLogs ?: emptyList()
                    if (logs.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No build log output available. Run a build to see compiler logs.", color = Color.Gray, fontSize = 12.sp)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black, RoundedCornerShape(6.dp))
                                .padding(8.dp)
                        ) {
                            items(logs) { log ->
                                val color = when {
                                    log.contains("SUCCESS", ignoreCase = true) || log.contains("BUILD SUCCESSFUL") -> StudioGreenLight
                                    log.contains("ERROR", ignoreCase = true) || log.contains("FAILED") -> StudioRed
                                    log.contains("WARN", ignoreCase = true) -> StudioOrange
                                    log.contains("UP-TO-DATE") -> Color.Gray
                                    else -> Color(0xFFD4D4D4)
                                }
                                Text(
                                    text = log,
                                    color = color,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp
                                )
                            }
                        }
                    }
                }

                // TAB 3: ARTIFACTS
                3 -> {
                    ArtifactsView(report = report)
                }
            }
        }
    }
}

@Composable
private fun IssueCard(
    issue: BuildIssue,
    onJump: () -> Unit
) {
    val isError = issue.severity == DiagnosticSeverity.ERROR
    val borderColor = if (isError) StudioRed.copy(alpha = 0.6f) else StudioOrange.copy(alpha = 0.6f)
    val badgeBg = if (isError) StudioRed.copy(alpha = 0.15f) else StudioOrange.copy(alpha = 0.15f)
    val badgeColor = if (isError) StudioRed else StudioOrange

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
        shape = RoundedCornerShape(8.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            // Header Row: Tool tag, File name, Line number, Jump button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = issue.severity.name,
                            color = badgeColor,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Text(
                        text = "${issue.fileName}:${issue.lineNumber}",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    Surface(
                        color = Color.Black.copy(alpha = 0.3f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = issue.tool,
                            color = StudioBlueLight,
                            fontSize = 9.sp,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }

                // Clickable Jump to Code Button
                Button(
                    onClick = onJump,
                    colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                    shape = RoundedCornerShape(4.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.minimumInteractiveComponentSize().heightIn(min = 32.dp)
                ) {
                    Icon(Icons.Default.ArrowOutward, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Jump to Line", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // File path
            Text(
                text = issue.filePath,
                color = Color.Gray,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Error Message
            Text(
                text = issue.message,
                color = if (isError) Color(0xFFFFB4AB) else Color(0xFFFFDDB3),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )

            // Problematic Code Snippet
            if (!issue.codeSnippet.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    color = Color.Black,
                    shape = RoundedCornerShape(4.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF331B1B)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${issue.lineNumber} | ",
                                color = Color.Gray,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = issue.codeSnippet,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        // Visual problem pointer
                        Row {
                            Text(
                                text = "     ",
                                color = Color.Transparent,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "^--- [PROBLEM DETECTED HERE]",
                                color = StudioRed,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            // Actionable Suggestion
            if (!issue.suggestion.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Lightbulb, contentDescription = null, tint = StudioGreenLight, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Fix Hint: ${issue.suggestion}",
                        color = StudioGreenLight,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun StageCard(stage: BuildStageResult) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
        shape = RoundedCornerShape(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = if (stage.isSuccess) Icons.Default.CheckCircle else Icons.Default.Cancel,
                    contentDescription = null,
                    tint = if (stage.isSuccess) StudioGreen else StudioRed,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(stage.stageName, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(stage.details, color = Color.LightGray, fontSize = 10.sp)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = Color.Black.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = "${stage.durationMs}ms",
                        color = Color.Gray,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    color = if (stage.isSuccess) StudioGreen.copy(alpha = 0.2f) else StudioRed.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = stage.status,
                        color = if (stage.isSuccess) StudioGreen else StudioRed,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtifactsView(report: BuildOutputReport?) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(8.dp)
    ) {
        Text("Generated Build Artifacts (Offline):", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(8.dp))

        if (report != null && report.outputArtifactName != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(StudioGreen.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Inventory2, contentDescription = null, tint = StudioGreen, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(report.outputArtifactName, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("Location: ${report.artifactPath ?: "/storage/emulated/0/Download/${report.outputArtifactName}"}", color = Color.Gray, fontSize = 10.sp)
                        Text("Size: ${report.outputArtifactSize / 1024} KB • Target: ${report.taskType.displayName}", color = StudioGreenLight, fontSize = 10.sp)
                    }
                }
            }
        } else {
            Surface(
                color = StudioDarkPanelBg,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("• app-debug.apk / app-release.apk (Target: :app:assemble)", color = Color.LightGray, fontSize = 11.sp)
                    Text("• classes.jar / classes.dex (Target: Kotlinc / D8)", color = Color.LightGray, fontSize = 11.sp)
                    Text("• libnative-lib.so (Target: C++ CMake)", color = Color.LightGray, fontSize = 11.sp)
                    Text("• librust_engine.so (Target: Cargo NDK)", color = Color.LightGray, fontSize = 11.sp)
                    Text("• core-lib-debug.aar (Target: Android Library)", color = Color.LightGray, fontSize = 11.sp)
                }
            }
        }
    }
}
