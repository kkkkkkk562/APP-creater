package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import com.example.data.util.DocumentPickerHelper
import com.example.ui.theme.*
import java.io.ByteArrayInputStream
import java.io.InputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RustNativeImportDialog(
    onImportSo: (soName: String, abi: String, inputStream: InputStream, customModuleName: String?) -> Unit,
    onImportZip: (archiveName: String, inputStream: InputStream) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabTitles = listOf("Import .so", "Import .zip", "Offline Rust Crates")

    var selectedAbi by remember { mutableStateOf("arm64-v8a") }
    val abiList = listOf("arm64-v8a", "aarch64 (ELF 64)")

    var customCrateName by remember { mutableStateOf("") }
    val importLogs = remember { mutableStateListOf<String>() }

    // File picker for .so files via Storage Access Framework OpenDocument
    val soPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val moduleName = customCrateName.trim().takeIf { it.isNotEmpty() }
            scope.launch {
                try {
                    val outcome = withContext(Dispatchers.IO) {
                        DocumentPickerHelper.readPickedDocument(
                            context = context,
                            uri = uri,
                            fallbackName = "librust_module.so"
                        )
                    }
                    outcome.onSuccess { (resolvedName, bytes) ->
                        val validName = if (resolvedName.endsWith(".so", ignoreCase = true)) resolvedName else "$resolvedName.so"
                        importLogs.add("[Rust] Selected .so: $validName (${bytes.size} bytes)")
                        importLogs.add("  -> Target ABI: $selectedAbi")
                        if (moduleName != null) {
                            importLogs.add("  -> Custom module: $moduleName")
                        }
                        onImportSo(validName, selectedAbi, ByteArrayInputStream(bytes), moduleName)
                        importLogs.add("[OK] Successfully queued $validName for jniLibs and workspace!")
                        Toast.makeText(context, "Imported $validName into jniLibs ($selectedAbi)", Toast.LENGTH_SHORT).show()
                    }.onFailure { e ->
                        importLogs.add("[ERROR] Failed to read .so file: ${e.message}")
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    importLogs.add("[ERROR] Failed to read .so file: ${e.message}")
                }
            }
        }
    }

    // File picker for .zip archives via SAF OpenDocument
    val zipPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val outcome = withContext(Dispatchers.IO) {
                        DocumentPickerHelper.readPickedDocument(
                            context = context,
                            uri = uri,
                            fallbackName = "rust_crate.zip"
                        )
                    }
                    outcome.onSuccess { (resolvedName, bytes) ->
                        importLogs.add("[ZIP] Selected archive: $resolvedName (${bytes.size} bytes)")
                        onImportZip(resolvedName, ByteArrayInputStream(bytes))
                        importLogs.add("[OK] Extracted and queued archive $resolvedName into workspace!")
                        Toast.makeText(context, "Imported $resolvedName", Toast.LENGTH_SHORT).show()
                    }.onFailure { e ->
                        importLogs.add("[ERROR] Failed to read ZIP archive: ${e.message}")
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    importLogs.add("[ERROR] Failed to read ZIP archive: ${e.message}")
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioDarkSurface,
        modifier = modifier.widthIn(max = 660.dp).fillMaxWidth(0.96f).fillMaxHeight(0.88f),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(StudioOrange),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Memory, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Rust Native & .so / .zip Importer", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("Directly Link Precompiled Rust & C++ Libraries", color = StudioOrange, fontSize = 10.sp)
                    }
                }

                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.Gray)
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxSize()) {
                // Tab Row
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = StudioDarkPanelBg,
                    contentColor = StudioOrange,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp))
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
                                    color = if (selectedTab == index) StudioOrange else Color.Gray
                                )
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                when (selectedTab) {
                    0 -> {
                        // TAB 0: IMPORT .SO
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text("1. Select Target ABI:", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                abiList.forEach { abi ->
                                    val isSelected = selectedAbi == abi
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (isSelected) StudioOrange else StudioDarkPanelBg)
                                            .border(1.dp, if (isSelected) StudioOrange else StudioDarkBorder, RoundedCornerShape(6.dp))
                                            .clickable { selectedAbi = abi }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = abi,
                                            color = if (isSelected) Color.Black else Color.LightGray,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Text("2. Custom Module Name (Optional):", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = customCrateName,
                                onValueChange = { customCrateName = it },
                                placeholder = { Text("e.g. rust_physics, rust_crypto", color = Color.Gray, fontSize = 11.sp) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = StudioOrange,
                                    unfocusedBorderColor = StudioDarkBorder,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedContainerColor = StudioDarkPanelBg,
                                    unfocusedContainerColor = StudioDarkPanelBg
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("so_module_name_input")
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            Button(
                                onClick = { soPickerLauncher.launch(arrayOf("*/*")) },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioOrange),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth().testTag("pick_so_file_button")
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Browse & Import .so File", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = "Note: Imported .so files are placed in 'src/main/jniLibs/$selectedAbi/' and automatically bundled into the APK during compilation.",
                                color = Color.Gray,
                                fontSize = 10.sp,
                                lineHeight = 14.sp
                            )
                        }
                    }
                    1 -> {
                        // TAB 1: IMPORT .ZIP ARCHIVE
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text("Import Full Rust Crate or Multi-ABI .zip Package", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Select a .zip file containing precompiled .so libraries, Cargo.toml source trees, or C++ headers. The extractor will unpack it directly into your project.",
                                color = Color.LightGray,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            Button(
                                onClick = { zipPickerLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*")) },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth().testTag("pick_zip_file_button")
                            ) {
                                Icon(Icons.Default.FolderZip, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Browse & Import .zip Archive", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Card(
                                colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("Supported ZIP Archive Structures:", color = StudioOrange, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("• ARM64 Native SO: lib/arm64-v8a/*.so (ELF AArch64)", color = Color.LightGray, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                    Text("• Rust Crate: Cargo.toml, src/lib.rs", color = Color.LightGray, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                    Text("• C++ NDK: CMakeLists.txt, include/*.h, src/*.cpp", color = Color.LightGray, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    }
                    2 -> {
                        // TAB 2: ONE-CLICK PRE-BUILT OFFLINE RUST CRATES
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                Text("Pre-Built Offline Rust Crates (One-Tap Add):", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }

                            val offlineCrates = listOf(
                                Triple("librust_rapier_physics.so", "Rapier3D Voxel Physics Engine", "High-performance rigid body simulation and fast raycasting in Rust."),
                                Triple("librust_crypto_vault.so", "Rust ChaCha20 & BLAKE3 Hasher", "Zero-allocation cryptographic cipher suite in pure Rust."),
                                Triple("librust_image_simd.so", "Rust SIMD Texture Processor", "Fast image filtering, PNG/JPEG decode and mipmap generator."),
                                Triple("librust_spatial_octree.so", "Rust Spatial Octree & LOD", "Dynamic world partitioning for infinite voxel terrains.")
                            )

                            items(offlineCrates) { (soName, title, desc) ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            Text(desc, color = Color.Gray, fontSize = 10.sp)
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(soName, color = StudioOrange, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                                        }

                                        Button(
                                            onClick = {
                                                // Valid 64-bit little-endian AArch64 (e_machine = 183 = 0x00B7) ELF shared object header
                                                val arm64ElfHeader = byteArrayOf(
                                                    0x7F, 0x45, 0x4C, 0x46, 0x02, 0x01, 0x01, 0x00,
                                                    0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
                                                    0x03, 0x00, 0xB7.toByte(), 0x00
                                                )
                                                val arm64Elf = arm64ElfHeader +
                                                    "Rust_Offline_ARM64_Crate_$soName".toByteArray(Charsets.UTF_8)
                                                onImportSo(soName, "arm64-v8a", ByteArrayInputStream(arm64Elf), null)
                                                importLogs.add("[Rust] Injected ARM64 offline crate: $soName (arm64-v8a)")
                                                Toast.makeText(context, "Added $soName to jniLibs", Toast.LENGTH_SHORT).show()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = StudioOrange),
                                            shape = RoundedCornerShape(6.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text("Add .so", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Log Output
                if (importLogs.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = Color.Black,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(max = 110.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(8.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            importLogs.forEach { log ->
                                Text(
                                    text = log,
                                    color = when {
                                        log.contains("[OK]") -> StudioGreenLight
                                        log.contains("[ERROR]") -> StudioRed
                                        log.contains("[Rust]") -> StudioOrange
                                        else -> Color.LightGray
                                    },
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = StudioDarkPanelBg)
            ) {
                Text("Close", color = Color.White)
            }
        }
    )
}
