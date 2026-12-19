package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.compiler.RealApkBuildResult
import com.example.data.util.ApkDownloadHelper
import com.example.ui.theme.*
import java.util.Locale

@Composable
fun ApkAnalyzerDialog(
    compiledApkResult: RealApkBuildResult? = null,
    variant: String = "debug",
    onDismiss: () -> Unit,
    onOpenSmaliDisassembler: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabTitles = listOf("DEX & Methods", "File Sizes Breakdown", "Assets & Manifest", "Compiler Spec")
    val isRelease = variant.equals("release", ignoreCase = true)
    val apkName = if (isRelease) "app-release.apk" else "app-debug.apk"
    val totalBytes = compiledApkResult?.apkBytes?.size?.toLong() ?: 0L
    val totalFormatted = if (compiledApkResult != null) ApkDownloadHelper.formatSize(totalBytes) else "Not built yet"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioDarkSurface,
        modifier = modifier.widthIn(max = 660.dp).fillMaxWidth(0.96f).fillMaxHeight(0.85f),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Analytics,
                        contentDescription = null,
                        tint = StudioBlue,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("APK Analyzer & DEX Inspector", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(
                            text = if (compiledApkResult != null) {
                                "$apkName ($totalFormatted) • ${compiledApkResult.spec.applicationId}"
                            } else {
                                "Build project first to inspect compiled $apkName"
                            },
                            color = Color.Gray,
                            fontSize = 10.sp
                        )
                    }
                }

                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.Gray)
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxSize()) {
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

                Spacer(modifier = Modifier.height(12.dp))

                if (compiledApkResult == null) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.BuildCircle, contentDescription = null, tint = StudioBlue, modifier = Modifier.size(40.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("No compiled APK yet", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Tap Build or Output APK to compile classes.dex, resources.arsc, and AndroidManifest.xml.",
                                color = Color.Gray,
                                fontSize = 11.sp
                            )
                        }
                    }
                } else {
                    val dex = compiledApkResult.dexResult
                    val spec = compiledApkResult.spec

                    when (selectedTab) {
                        0 -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Text("Compiled Multi-DEX 035 Metrics (${compiledApkResult.dexFiles.size} DEX file(s))", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    "Total Methods: ${compiledApkResult.totalDexMethods} • Classes: ${compiledApkResult.totalDexClasses} • Strings: ${compiledApkResult.totalDexStrings} • Libraries: ${compiledApkResult.enabledModulesCount}",
                                    color = StudioGreen,
                                    fontSize = 11.sp
                                )

                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { (dex.methodCount.toFloat() / 65536f).coerceIn(0.01f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                                    color = StudioGreen,
                                    trackColor = StudioDarkPanelBg
                                )

                                Spacer(modifier = Modifier.height(12.dp))
                                Text("Bundled DEX Files:", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                Spacer(modifier = Modifier.height(6.dp))
                                compiledApkResult.dexFiles.forEach { d ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(StudioDarkPanelBg, RoundedCornerShape(6.dp))
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(d.entryName, color = StudioPurpleLight, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                            Text(d.description, color = Color.Gray, fontSize = 9.sp)
                                        }
                                        Text("${d.classCount} cls • ${d.methodCount} mtd", color = StudioGreenLight, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Text("App Classes in classes.dex:", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                Spacer(modifier = Modifier.height(6.dp))

                                val classRows = buildList {
                                    add(Triple(spec.launcherActivityFqcn, "${spec.uiElements.size} UI view(s), ${spec.stateVars.size} state var(s)", StudioGreenLight))
                                    spec.userClasses.forEach { uc ->
                                        val fqcn = if (uc.packageName.isNotBlank()) "${uc.packageName}.${uc.simpleName}" else uc.simpleName
                                        add(Triple(fqcn, "${uc.methodNames.size} method(s)", StudioBlue))
                                    }
                                }

                                classRows.forEach { (cls, info, tint) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(StudioDarkPanelBg, RoundedCornerShape(6.dp))
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(tint))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(cls, color = Color.White, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                        }
                                        Text(info, color = tint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = {
                                        onDismiss()
                                        onOpenSmaliDisassembler()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = StudioPurple),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.DataObject, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Open Smali Bytecode Disassembler", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        1 -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Text("Compiled APK Archive Entries ($totalFormatted):", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Spacer(modifier = Modifier.height(10.dp))

                                val sumEntries = compiledApkResult.entries.sumOf { it.sizeBytes.toLong() }.coerceAtLeast(1L)
                                compiledApkResult.entries.forEach { entry ->
                                    val pct = String.format(Locale.US, "%.1f%%", entry.sizeBytes.toLong() * 100.0 / sumEntries)
                                    val color = when {
                                        entry.path.endsWith(".dex") -> StudioPurple
                                        entry.path.endsWith(".xml") -> StudioYellow
                                        entry.path == "resources.arsc" -> Color.LightGray
                                        entry.path.endsWith(".png") -> StudioGreenLight
                                        entry.path.startsWith("META-INF") -> StudioRed
                                        else -> StudioBlue
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(StudioDarkPanelBg, RoundedCornerShape(6.dp))
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column {
                                                Text(entry.path, color = Color.White, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                                Text(entry.description, color = Color.Gray, fontSize = 9.sp)
                                            }
                                        }
                                        Text("${ApkDownloadHelper.formatSize(entry.sizeBytes.toLong())} ($pct)", color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                }
                            }
                        }

                        2 -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Text("Manifest Permissions & Bundled Assets", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Spacer(modifier = Modifier.height(6.dp))

                                AdvisorItem(
                                    "Permissions (${spec.permissions.size})",
                                    if (spec.permissions.isEmpty()) "Zero dangerous permissions requested."
                                    else spec.permissions.joinToString("\n"),
                                    StudioBlue
                                )

                                AdvisorItem(
                                    "Bundled Assets & Native Sources (${spec.assetEntries.size})",
                                    if (spec.assetEntries.isEmpty()) "No extra assets/native source files bundled."
                                    else spec.assetEntries.entries.joinToString("\n") { "${it.key} (${it.value.size} B)" },
                                    StudioOrange
                                )

                                AdvisorItem(
                                    "XML Layouts (${spec.xmlLayouts.size})",
                                    if (spec.xmlLayouts.isEmpty()) "Programmatic UI / Compose layout compiled directly into DEX."
                                    else spec.xmlLayouts.keys.joinToString(", "),
                                    StudioGreenLight
                                )
                            }
                        }

                        3 -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Text("Compiled Package Report", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Spacer(modifier = Modifier.height(10.dp))

                                AdvisorItem("Standalone Package Identity", "${spec.appName} (${spec.applicationId})", StudioGreen)
                                AdvisorItem("APK Signature Scheme v2 + v1 JAR", "Signed with RSA-2048 • SHA-256: ${compiledApkResult.sha256Hex.take(24)}...", StudioGreen)
                                AdvisorItem("ZipAlign & Binary Resources", "resources.arsc & PNG stored uncompressed & 4-byte aligned for Android 11+.", StudioBlue)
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

@Composable
private fun AdvisorItem(title: String, desc: String, tint: Color) {
    Card(
        colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(title, color = tint, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(2.dp))
            Text(desc, color = Color.LightGray, fontSize = 11.sp)
        }
    }
}
