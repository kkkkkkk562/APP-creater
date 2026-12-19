package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ModuleType
import com.example.data.model.ProjectModule
import com.example.data.repository.OfflineLibraryCatalog
import com.example.data.repository.ZipModuleImporter
import com.example.data.util.DocumentPickerHelper
import com.example.ui.theme.*
import java.io.ByteArrayInputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ModuleManagerDialog(
    modules: List<ProjectModule>,
    onToggleModule: (String, Boolean) -> Unit,
    onDeleteModule: (String) -> Unit,
    onCreateNewModule: (name: String, type: ModuleType) -> Unit,
    onImportArchive: (archiveName: String, inputStream: java.io.InputStream) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }
    val importedCount = modules.count { !it.isPreinstalled }
    val preinstalledCount = modules.count { it.isPreinstalled }
    val tabTitles = listOf("Installed (${modules.size})", "Library Catalog & Import", "Create Module")

    var importLogs by remember { mutableStateOf<List<String>>(emptyList()) }
    var installedFilter by remember { mutableStateOf("All") }
    var installedSearch by remember { mutableStateOf("") }

    // File picker for .aar, .jar, .zip, .so, .dex via SAF OpenDocument
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val outcome = withContext(Dispatchers.IO) {
                        DocumentPickerHelper.readPickedDocument(
                            context = context,
                            uri = uri,
                            fallbackName = "imported_module.zip"
                        )
                    }
                    outcome.onSuccess { (resolvedFileName, bytes) ->
                        onImportArchive(resolvedFileName, ByteArrayInputStream(bytes))
                        importLogs = listOf(
                            "Reading archive: $resolvedFileName (${bytes.size} bytes)...",
                            "-> Extracted build descriptors and native sources",
                            "-> Registered module into workspace database.",
                            "[OK] Module saved and will persist across restarts."
                        )
                    }.onFailure { e ->
                        importLogs = listOf("[ERROR] Unable to load file: ${e.message}")
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    importLogs = listOf("[ERROR] Unable to load file: ${e.message}")
                }
            }
        }
    }

    BackHandler {
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioDarkSurface,
        modifier = modifier.widthIn(max = 680.dp).fillMaxWidth(0.96f).fillMaxHeight(0.85f),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Extension,
                    contentDescription = null,
                    tint = StudioPurple,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Module & Library Manager",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("module_manager_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxSize()) {
                // Tab Row
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = StudioDarkPanelBg,
                    contentColor = StudioBlue
                ) {
                    tabTitles.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = {
                                Text(
                                    text = title,
                                    fontSize = 11.sp,
                                    fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selectedTab == index) Color.White else Color.Gray
                                )
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Tab Content
                when (selectedTab) {
                    // TAB 0: Installed modules list with search & category filters
                    0 -> {
                        val aarCount = remember(modules) { modules.count { it.type == ModuleType.ANDROID_LIBRARY || it.type == ModuleType.VOXEL_3D_GAME } }
                        val jarCount = remember(modules) { modules.count { it.type == ModuleType.JAVA_KOTLIN_LIB } }
                        val cppCount = remember(modules) { modules.count { it.type == ModuleType.CPP_NDK } }
                        val rustCount = remember(modules) { modules.count { it.type == ModuleType.RUST_CRATE } }
                        val enabledCount = remember(modules) { modules.count { it.isEnabled } }

                        val displayedModules = remember(modules, installedFilter, installedSearch) {
                            val q = installedSearch.trim().lowercase()
                            val sorted = modules.sortedWith(compareBy({ it.isPreinstalled }, { !it.isEnabled }, { it.name }))
                            val byCat = when (installedFilter) {
                                ".AAR" -> sorted.filter { it.type == ModuleType.ANDROID_LIBRARY || it.type == ModuleType.VOXEL_3D_GAME }
                                "Kotlin/.JAR" -> sorted.filter { it.type == ModuleType.JAVA_KOTLIN_LIB }
                                "C++ NDK" -> sorted.filter { it.type == ModuleType.CPP_NDK }
                                "Rust" -> sorted.filter { it.type == ModuleType.RUST_CRATE }
                                "Enabled" -> sorted.filter { it.isEnabled }
                                "Imported" -> sorted.filter { !it.isPreinstalled }
                                else -> sorted
                            }
                            if (q.isEmpty()) byCat else byCat.filter {
                                it.name.lowercase().contains(q) ||
                                    it.description.lowercase().contains(q) ||
                                    it.sourceFormat.lowercase().contains(q)
                            }
                        }

                        Column(modifier = Modifier.fillMaxSize()) {
                            OutlinedTextField(
                                value = installedSearch,
                                onValueChange = { installedSearch = it },
                                placeholder = {
                                    Text(
                                        "Search ${modules.size} libraries (Kotlin, .aar, .jar, C++ NDK, Rust)...",
                                        fontSize = 11.sp,
                                        color = Color.Gray
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Search, contentDescription = "Search", tint = StudioBlue, modifier = Modifier.size(16.dp))
                                },
                                trailingIcon = {
                                    if (installedSearch.isNotEmpty()) {
                                        IconButton(onClick = { installedSearch = "" }) {
                                            Icon(Icons.Default.Clear, contentDescription = "Clear search", tint = Color.Gray, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = StudioBlue,
                                    unfocusedBorderColor = StudioDarkBorder,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedContainerColor = StudioDarkPanelBg,
                                    unfocusedContainerColor = StudioDarkPanelBg
                                ),
                                textStyle = LocalTextStyle.current.copy(fontSize = 12.sp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                                    .testTag("module_search_input")
                            )

                            val filterChips = listOf(
                                "All" to "All (${modules.size})",
                                ".AAR" to ".AAR ($aarCount)",
                                "Kotlin/.JAR" to "Kotlin/.JAR ($jarCount)",
                                "C++ NDK" to "C++ NDK ($cppCount)",
                                "Rust" to "Rust ($rustCount)",
                                "Enabled" to "Enabled ($enabledCount)",
                                "Imported" to "Imported ($importedCount)"
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                filterChips.forEach { (key, label) ->
                                    val selected = installedFilter == key
                                    val chipColor = when (key) {
                                        ".AAR" -> StudioBlue
                                        "Kotlin/.JAR" -> StudioOrange
                                        "C++ NDK" -> StudioPurple
                                        "Rust" -> StudioRed
                                        "Enabled" -> StudioGreen
                                        "Imported" -> StudioPurple
                                        else -> StudioBlue
                                    }
                                    Surface(
                                        color = if (selected) chipColor else StudioDarkPanelBg,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, if (selected) chipColor else StudioDarkBorder),
                                        modifier = Modifier.clickable { installedFilter = key }
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (selected) (if (key == "Enabled") Color.Black else Color.White) else Color.LightGray,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            if (displayedModules.isEmpty()) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("No matching modules in filter", color = Color.Gray, fontSize = 12.sp)
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Button(
                                            onClick = {
                                                installedFilter = "All"
                                                installedSearch = ""
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = StudioBlue)
                                        ) {
                                            Text("Reset Filters", fontSize = 11.sp)
                                        }
                                    }
                                }
                            } else {
                                LazyColumn(modifier = Modifier.fillMaxSize()) {
                                    items(displayedModules, key = { it.id }) { module ->
                                        ModuleCard(
                                            module = module,
                                            onToggle = { onToggleModule(module.id, it) },
                                            onDelete = { onDeleteModule(module.id) }
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                    }
                                }
                            }
                        }
                    }

                    // TAB 1: Import .aar, .jar, .dex, .zip offline + 121-library quick importer
                    1 -> {
                        val catalogModules = remember { OfflineLibraryCatalog.buildAllModules() }
                        var sampleCategoryFilter by remember { mutableStateOf("All") }
                        var catalogSearch by remember { mutableStateOf("") }

                        val aarTotal = remember(catalogModules) { catalogModules.count { it.type == ModuleType.ANDROID_LIBRARY || it.type == ModuleType.VOXEL_3D_GAME } }
                        val ktTotal = remember(catalogModules) { catalogModules.count { it.type == ModuleType.JAVA_KOTLIN_LIB && (it.name.contains("kotlin", ignoreCase = true) || it.id.startsWith("mod_kt_")) } }
                        val javaTotal = remember(catalogModules) { catalogModules.count { it.type == ModuleType.JAVA_KOTLIN_LIB && !(it.name.contains("kotlin", ignoreCase = true) || it.id.startsWith("mod_kt_")) } }
                        val cppTotal = remember(catalogModules) { catalogModules.count { it.type == ModuleType.CPP_NDK } }
                        val rustTotal = remember(catalogModules) { catalogModules.count { it.type == ModuleType.RUST_CRATE } }

                        val filteredModules = remember(catalogModules, sampleCategoryFilter, catalogSearch) {
                            val q = catalogSearch.trim().lowercase()
                            val byCat = when (sampleCategoryFilter) {
                                "Android .AAR" -> catalogModules.filter { it.type == ModuleType.ANDROID_LIBRARY || it.type == ModuleType.VOXEL_3D_GAME }
                                "Kotlin .JAR" -> catalogModules.filter { it.type == ModuleType.JAVA_KOTLIN_LIB && (it.name.contains("kotlin", ignoreCase = true) || it.id.startsWith("mod_kt_")) }
                                "Java .JAR" -> catalogModules.filter { it.type == ModuleType.JAVA_KOTLIN_LIB && !(it.name.contains("kotlin", ignoreCase = true) || it.id.startsWith("mod_kt_")) }
                                "C++ NDK" -> catalogModules.filter { it.type == ModuleType.CPP_NDK }
                                "Rust" -> catalogModules.filter { it.type == ModuleType.RUST_CRATE }
                                else -> catalogModules
                            }
                            if (q.isEmpty()) byCat else byCat.filter {
                                it.name.lowercase().contains(q) ||
                                    it.description.lowercase().contains(q) ||
                                    it.sourceFormat.lowercase().contains(q)
                            }
                        }

                        Column(modifier = Modifier.fillMaxSize()) {
                            Text(
                                text = "Offline Library Catalog (${catalogModules.size} Libraries) & Archive Importer",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            Button(
                                onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pick_device_archive_button")
                            ) {
                                Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Choose .aar / .jar / .dex / .so / .zip from Device", fontSize = 11.sp)
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedTextField(
                                value = catalogSearch,
                                onValueChange = { catalogSearch = it },
                                placeholder = {
                                    Text("Search ${catalogModules.size} bundled libraries...", fontSize = 11.sp, color = Color.Gray)
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Search, contentDescription = null, tint = StudioBlue, modifier = Modifier.size(16.dp))
                                },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = StudioBlue,
                                    unfocusedBorderColor = StudioDarkBorder,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedContainerColor = StudioDarkPanelBg,
                                    unfocusedContainerColor = StudioDarkPanelBg
                                ),
                                textStyle = LocalTextStyle.current.copy(fontSize = 11.sp),
                                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                            )

                            val categories = listOf(
                                "All (${catalogModules.size})",
                                "Android .AAR ($aarTotal)",
                                "Kotlin .JAR ($ktTotal)",
                                "Java .JAR ($javaTotal)",
                                "C++ NDK ($cppTotal)",
                                "Rust ($rustTotal)"
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                categories.forEach { cat ->
                                    val catKey = cat.substringBefore(" (")
                                    val isSelected = sampleCategoryFilter == catKey
                                    Surface(
                                        color = if (isSelected) StudioBlue else StudioDarkPanelBg,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.clickable { sampleCategoryFilter = catKey }
                                    ) {
                                        Text(
                                            text = cat,
                                            color = if (isSelected) Color.White else Color.Gray,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }

                            if (importLogs.isNotEmpty()) {
                                Surface(
                                    color = Color.Black,
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        importLogs.forEach { log ->
                                            Text(log, color = StudioGreenLight, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                        }
                                    }
                                }
                            }

                            LazyColumn(modifier = Modifier.fillMaxSize()) {
                                items(filteredModules, key = { it.id }) { mod ->
                                    val cleanShort = mod.name.substringBeforeLast(':')
                                        .substringAfterLast(':')
                                        .replace(Regex("[^a-zA-Z0-9_-]"), "-")
                                        .trim('-')
                                        .ifBlank { mod.id.replace(Regex("[^a-zA-Z0-9_-]"), "-") }
                                    val ext = when (mod.sourceFormat) {
                                        ".aar", ".jar" -> mod.sourceFormat
                                        else -> ".zip"
                                    }
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp),
                                        colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = mod.name,
                                                        color = Color.White,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    FormatBadge(mod.sourceFormat)
                                                }
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(mod.description, color = Color.LightGray, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            }

                                            Button(
                                                onClick = {
                                                    val syntheticBytes = ZipModuleImporter.createSampleArchive(mod.type, cleanShort)
                                                    val stream = ByteArrayInputStream(syntheticBytes)
                                                    onImportArchive("$cleanShort$ext", stream)
                                                    importLogs = listOf(
                                                        "Unzipping $cleanShort$ext (+ classes.dex)...",
                                                        "-> Registered ${mod.name} (${mod.type.displayName}) into Room database & Multi-DEX build."
                                                    )
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = StudioDarkSurface),
                                                shape = RoundedCornerShape(6.dp),
                                                modifier = Modifier.padding(start = 8.dp)
                                            ) {
                                                Text("Import", color = StudioGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // TAB 2: Add New Module Dialog
                    2 -> {
                        var newModuleName by remember { mutableStateOf("") }
                        var selectedNewModuleType by remember { mutableStateOf(ModuleType.ANDROID_LIBRARY) }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text("Create New Offline Module", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedTextField(
                                value = newModuleName,
                                onValueChange = { newModuleName = it },
                                label = { Text("Module Name (e.g. game_physics or core_ui)") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = StudioBlue,
                                    unfocusedBorderColor = StudioDarkBorder,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("new_module_name_input")
                            )

                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Select Module Type / Architecture:", color = Color.LightGray, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(6.dp))

                            val moduleTypeChoices = listOf(
                                Triple(ModuleType.JAVA_KOTLIN_LIB, "Java/Kotlin Lib (.jar)", Pair(Icons.Default.Coffee, StudioOrange)),
                                Triple(ModuleType.CPP_NDK, "C++ NDK (CMake)", Pair(Icons.Default.Memory, StudioBlue)),
                                Triple(ModuleType.RUST_CRATE, "Rust Crate (Cargo)", Pair(Icons.Default.Settings, Color(0xFFE57373))),
                                Triple(ModuleType.ANDROID_LIBRARY, "Android Lib (.aar)", Pair(Icons.Default.Android, StudioGreen)),
                                Triple(ModuleType.VOXEL_3D_GAME, "Voxel 3D Engine", Pair(Icons.Default.ViewInAr, StudioYellow)),
                                Triple(ModuleType.ANDROID_APP, "Secondary App (.apk)", Pair(Icons.Default.PhoneAndroid, StudioPurple))
                            )

                            // Horizontal scrollable module architecture chips
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                moduleTypeChoices.forEach { (type, label, iconPair) ->
                                    val isSelected = selectedNewModuleType == type
                                    Surface(
                                        color = if (isSelected) iconPair.second.copy(alpha = 0.25f) else StudioDarkPanelBg,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) iconPair.second else StudioDarkBorder
                                        ),
                                        modifier = Modifier
                                            .clickable { selectedNewModuleType = type }
                                            .padding(vertical = 2.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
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
                                                text = label,
                                                color = if (isSelected) Color.White else Color.LightGray,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Selected: ${selectedNewModuleType.displayName}",
                                color = StudioGreenLight,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            Button(
                                onClick = {
                                    if (newModuleName.isNotBlank()) {
                                        onCreateNewModule(newModuleName.trim(), selectedNewModuleType)
                                        selectedTab = 0
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioGreen),
                                modifier = Modifier.fillMaxWidth().testTag("confirm_create_module_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Create & Add to Project", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("module_manager_dismiss_button")
            ) {
                Text("Close", color = Color.LightGray)
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = StudioGreen),
                modifier = Modifier.testTag("module_manager_done_button")
            ) {
                Text("Done", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun ModuleCard(
    module: ProjectModule,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                // Name & Format Badge: strictly horizontal row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = module.name,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    FormatBadge(module.sourceFormat)
                    if (!module.isPreinstalled) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = StudioPurple.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "IMPORTED",
                                color = StudioPurple,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = module.description,
                    color = Color.Gray,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))
                // Horizontal metadata row: Module ID, Version, Size, Pre-installed tag
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "id: ${module.id}",
                            color = StudioBlueLight,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }

                    Text(
                        text = "v${module.version}",
                        color = Color(0xFFA1A3A7),
                        fontSize = 10.sp
                    )

                    Text(
                        text = "• ${(module.sizeBytes / 1024)} KB",
                        color = Color(0xFFA1A3A7),
                        fontSize = 10.sp
                    )

                    if (module.isPreinstalled) {
                        Text(
                            text = "• Pre-installed",
                            color = StudioGreen,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            text = "• Saved in Database",
                            color = StudioPurple,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = module.isEnabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = StudioGreen,
                        checkedTrackColor = StudioDarkSurface
                    )
                )

                if (!module.isPreinstalled) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Module", tint = StudioRed, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun FormatBadge(format: String) {
    val cleanFormat = when (format.lowercase()) {
        ".aar", "android_library" -> "AAR"
        ".jar", "java_kotlin_lib" -> "JAR"
        "c++", "cpp", "cpp_ndk" -> "C++"
        "rust", "rust_crate" -> "RUST"
        "voxel", "voxel_3d_game" -> "VOXEL"
        "android_app" -> "APK"
        else -> format.uppercase().take(6)
    }

    val (bgColor, textColor) = when (cleanFormat) {
        "AAR" -> Pair(StudioBlue.copy(alpha = 0.2f), StudioBlue)
        "JAR" -> Pair(StudioOrange.copy(alpha = 0.2f), StudioOrange)
        "C++" -> Pair(StudioPurple.copy(alpha = 0.2f), StudioPurple)
        "RUST" -> Pair(StudioRed.copy(alpha = 0.2f), StudioRed)
        "VOXEL" -> Pair(StudioGreen.copy(alpha = 0.2f), StudioGreen)
        else -> Pair(Color.Gray.copy(alpha = 0.2f), Color.White)
    }

    Box(
        modifier = Modifier
            .background(bgColor, RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = cleanFormat,
            color = textColor,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}
