package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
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
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ProjectFile
import com.example.data.model.ProjectModule
import com.example.data.repository.ProjectAnalysisResult
import com.example.data.repository.ProjectArchiveManager
import com.example.data.repository.RequiredModuleInfo
import com.example.data.repository.ZipModuleImporter
import com.example.data.util.DocumentPickerHelper
import com.example.ui.theme.*
import java.io.ByteArrayInputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ProjectImporterDialog(
    installedModules: List<ProjectModule>,
    onImportProjectConfirmed: (List<ProjectFile>, List<ProjectModule>) -> Unit,
    onInstallOfflineModule: (ProjectModule) -> Unit,
    onDismiss: () -> Unit,
    initialAnalysisResult: ProjectAnalysisResult? = null,
    onPickProjectFolder: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var analysisResult by remember(initialAnalysisResult) { mutableStateOf(initialAnalysisResult) }
    var isAnalyzing by remember { mutableStateOf(false) }
    var selectedArchiveName by remember(initialAnalysisResult) {
        mutableStateOf(initialAnalysisResult?.projectName)
    }

    // System File Picker for ZIP archives via SAF OpenDocument
    val zipPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isAnalyzing = true
                try {
                    val outcome = withContext(Dispatchers.IO) {
                        DocumentPickerHelper.readPickedDocument(
                            context = context,
                            uri = uri,
                            fallbackName = "Imported_Project.zip"
                        ).mapCatching { (resolvedName, bytes) ->
                            val result = ProjectArchiveManager.analyzeProjectArchive(
                                archiveName = resolvedName,
                                inputStream = ByteArrayInputStream(bytes),
                                currentInstalledModules = installedModules
                            )
                            resolvedName to result
                        }
                    }
                    outcome.onSuccess { (resolvedName, result) ->
                        analysisResult = result
                        selectedArchiveName = resolvedName
                    }.onFailure { e ->
                        Toast.makeText(context, "Unable to read archive: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Toast.makeText(context, "Unable to analyze archive: ${e.message}", Toast.LENGTH_LONG).show()
                } finally {
                    isAnalyzing = false
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, StudioDarkBorder, RoundedCornerShape(16.dp)),
            color = StudioDarkSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(StudioGreen.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileDownload,
                                contentDescription = null,
                                tint = StudioGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Project Importer & Format Analyzer",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "100% Offline • Format Analysis • Missing Module Detection",
                                color = StudioGreenLight,
                                fontSize = 11.sp
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_importer_dialog_button")) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.Gray)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Select Archive or Folder Source Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onPickProjectFolder,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("pick_project_folder_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = StudioGreen),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.DriveFolderUpload, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Open Folder", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }

                    Button(
                        onClick = { zipPickerLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*")) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("pick_zip_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Pick ZIP", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                isAnalyzing = true
                                selectedArchiveName = "Sample_Compose_App.zip"
                                try {
                                    val result = withContext(Dispatchers.IO) {
                                        val sampleBytes = ZipModuleImporter.createSampleArchive(
                                            com.example.data.model.ModuleType.ANDROID_APP,
                                            "Sample_Compose_App"
                                        )
                                        ProjectArchiveManager.analyzeProjectArchive(
                                            "Sample_Compose_App.zip",
                                            ByteArrayInputStream(sampleBytes),
                                            installedModules
                                        )
                                    }
                                    analysisResult = result
                                } catch (ce: CancellationException) {
                                    throw ce
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Unable to load sample: ${e.message}", Toast.LENGTH_LONG).show()
                                } finally {
                                    isAnalyzing = false
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(0.9f)
                            .heightIn(min = 48.dp)
                            .testTag("load_sample_project_button"),
                        border = androidx.compose.foundation.BorderStroke(1.dp, StudioDarkBorder),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Science, contentDescription = null, tint = StudioGreenLight, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sample", color = Color.White, fontSize = 11.sp, maxLines = 1)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (isAnalyzing) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = StudioBlue)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Analyzing file formats & modules...", color = Color.LightGray, fontSize = 12.sp)
                        }
                    }
                } else if (analysisResult == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(StudioDarkBg, RoundedCornerShape(10.dp))
                            .border(1.dp, StudioDarkBorder, RoundedCornerShape(10.dp))
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.CloudSync, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(48.dp))
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Select a ZIP file or load a sample project to analyze", color = Color.LightGray, fontSize = 13.sp)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("KotlinDroid will scan file types, check syntax imports, and identify missing offline modules", color = Color.Gray, fontSize = 11.sp)
                        }
                    }
                } else {
                    val result = analysisResult!!

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Section 0: Project Architecture & Structure Analysis
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF141B27)),
                                border = androidx.compose.foundation.BorderStroke(1.dp, StudioBlue.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = result.projectName,
                                                color = Color.White,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = result.projectStructure,
                                                color = StudioBlueLight,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        Surface(
                                            color = StudioPurple.copy(alpha = 0.25f),
                                            shape = RoundedCornerShape(6.dp),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, StudioPurple.copy(alpha = 0.6f))
                                        ) {
                                            Text(
                                                text = result.primaryLanguage,
                                                color = StudioPurpleLight,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    if (result.structureHighlights.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        result.structureHighlights.forEach { hl ->
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(vertical = 1.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = StudioGreen,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = hl,
                                                    color = Color(0xFFC8D0DC),
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Section 0B: Programming Languages Breakdown
                        if (result.languageStats.isNotEmpty()) {
                            item {
                                Text(
                                    text = "PROGRAMMING LANGUAGES DETECTED",
                                    color = StudioGreenLight,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(StudioDarkBg, RoundedCornerShape(8.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    result.languageStats.forEach { lang ->
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${lang.language} (${lang.fileCount} file${if (lang.fileCount == 1) "" else "s"})",
                                                    color = Color.White,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "${lang.percent}%",
                                                    color = StudioBlueLight,
                                                    fontSize = 10.sp,
                                                    fontFamily = StudioMonoFontFamily
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(3.dp))
                                            LinearProgressIndicator(
                                                progress = { (lang.percent / 100f).coerceIn(0.03f, 1f) },
                                                color = when (lang.language) {
                                                    "Kotlin" -> StudioPurple
                                                    "Java" -> StudioOrange
                                                    "C / C++" -> StudioBlue
                                                    "Rust" -> StudioRed
                                                    "GLSL Shader" -> StudioGreen
                                                    else -> StudioBlueLight
                                                },
                                                trackColor = StudioDarkBorder,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(5.dp)
                                                    .clip(RoundedCornerShape(3.dp))
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Section 1: File Format Analysis Breakdown
                        item {
                            Text(
                                text = "FILE FORMAT BREAKDOWN (${result.extractedFiles.size} FILES • ${result.formattedSize})",
                                color = StudioBlueLight,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .background(StudioDarkBg, RoundedCornerShape(8.dp))
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                result.formatCounts.entries.forEach { (format, count) ->
                                    Surface(
                                        color = Color(0xFF1B2332),
                                        shape = RoundedCornerShape(6.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, StudioDarkBorder)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(text = format, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(StudioBlue),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(text = "$count", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Section 2: Missing Module / Compilation Status
                        item {
                            Spacer(modifier = Modifier.height(4.dp))
                            if (result.missingModules.isEmpty()) {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0F2E1E)),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, StudioGreen.copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StudioGreen, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text("Ready to Compile!", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            Text("All required libraries & modules are installed offline in your workspace.", color = StudioGreenLight, fontSize = 11.sp)
                                        }
                                    }
                                }
                            } else {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFF381A1A)),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, StudioRed.copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Warning, contentDescription = null, tint = StudioRed, modifier = Modifier.size(20.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "COMPILATION WARNING: Missing ${result.missingModules.size} Required Module(s)",
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "The imported project relies on packages not yet active in your workspace. You must import them offline below to prevent compilation errors.",
                                            color = Color(0xFFFFB4AB),
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }

                        // Missing Module Cards
                        items(result.missingModules) { missingMod ->
                            MissingModuleCard(
                                moduleInfo = missingMod,
                                onImportOffline = {
                                    val def = ProjectArchiveManager.createOfflineModuleDefinition(missingMod.id)
                                    onInstallOfflineModule(def)
                                    Toast.makeText(context, "Imported ${def.name} offline!", Toast.LENGTH_SHORT).show()
                                    // Refresh analysis
                                    val updatedModules = installedModules + def
                                    analysisResult = result.copy(
                                        missingModules = result.missingModules.filter { it.id != missingMod.id },
                                        isReadyToCompile = result.missingModules.size <= 1
                                    )
                                }
                            )
                        }

                        // Section 3: Extracted File List Preview
                        item {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "PROJECT FILES TO IMPORT",
                                color = Color.LightGray,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                        }

                        items(result.extractedFiles.take(12)) { file ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(StudioDarkBg, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (file.isImageFile) Icons.Default.Image else Icons.AutoMirrored.Filled.InsertDriveFile,
                                        contentDescription = null,
                                        tint = if (file.isImageFile) StudioGreenLight else StudioBlueLight,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(text = file.path, color = Color.White, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                }
                                Text(
                                    text = if (file.isImageFile) "Photo" else file.language.name,
                                    color = Color.Gray,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Bottom Action Bar: Import All Files into Workspace
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(0.8f),
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, StudioDarkBorder)
                        ) {
                            Text("Cancel", color = Color.Gray, fontSize = 12.sp)
                        }

                        Button(
                            onClick = {
                                onImportProjectConfirmed(result.extractedFiles, emptyList())
                                Toast.makeText(context, "Imported ${result.extractedFiles.size} files into workspace!", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            },
                            modifier = Modifier.weight(1.4f).testTag("confirm_import_project_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (result.missingModules.isEmpty()) StudioGreen else StudioBlue
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.DownloadDone, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (result.missingModules.isEmpty()) "IMPORT INTO WORKSPACE" else "IMPORT ANYWAY",
                                color = Color.Black,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MissingModuleCard(
    moduleInfo: RequiredModuleInfo,
    onImportOffline: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1417)),
        border = androidx.compose.foundation.BorderStroke(1.dp, StudioRed.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = moduleInfo.name,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Text(
                        text = moduleInfo.description,
                        color = Color.LightGray,
                        fontSize = 10.sp
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onImportOffline,
                    colors = ButtonDefaults.buttonColors(containerColor = StudioGreen),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("import_offline_module_${moduleInfo.id}")
                ) {
                    Icon(Icons.Default.AddCircle, contentDescription = null, tint = Color.Black, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Import Offline", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Error diagnostic line
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF2B1214), RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "WARN: ${moduleInfo.compilationError}",
                    color = Color(0xFFFF8585),
                    fontSize = 10.sp,
                    fontFamily = StudioMonoFontFamily
                )
            }
        }
    }
}
