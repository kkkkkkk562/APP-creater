package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.compiler.RealApkBuildResult
import com.example.compiler.RealApkBuilder
import com.example.data.model.ProjectFile
import com.example.data.model.ProjectModule
import com.example.data.util.ApkDownloadHelper
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ApkOutputDialog(
    variant: String = "debug",
    compiledApkResult: RealApkBuildResult? = null,
    workspaceFiles: List<ProjectFile> = emptyList(),
    enabledModules: List<ProjectModule> = emptyList(),
    iconBackgroundHex: String = "#121826",
    iconForegroundStyle: String = "Android Robot",
    onCompiled: (RealApkBuildResult) -> Unit = {},
    onDismiss: () -> Unit,
    onOpenOfflineProof: () -> Unit = {},
    onOpenSdkManager: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isRelease = variant.equals("release", ignoreCase = true)
    val variantCapitalized = variant.replaceFirstChar { it.uppercase() }
    val apkFileName = if (isRelease) "app-release.apk" else "app-debug.apk"
    val themeColor = if (isRelease) StudioOrange else StudioGreen
    val themeLightColor = if (isRelease) StudioOrange else StudioGreenLight

    var activeBuildResult by remember(variant, compiledApkResult) {
        mutableStateOf(
            compiledApkResult?.takeIf { it.variant.equals(variant, ignoreCase = true) }
        )
    }
    var isExporting by remember { mutableStateOf(false) }
    var buildError by remember { mutableStateOf<String?>(null) }
    var apkSizeStr by remember(apkFileName, activeBuildResult) {
        mutableStateOf(
            activeBuildResult?.let { ApkDownloadHelper.formatSize(it.apkBytes.size.toLong()) }
                ?: ApkDownloadHelper.getRealApkSizeFormatted(context, apkFileName)
        )
    }
    var savedLocationPath by remember(apkFileName) {
        mutableStateOf<String?>("/storage/emulated/0/Download/$apkFileName")
    }
    var showContentsList by remember { mutableStateOf(false) }
    var hasPermission by remember { mutableStateOf(ApkDownloadHelper.hasStoragePermission(context)) }

    val spec = activeBuildResult?.spec
    val packageName = spec?.applicationId ?: if (buildError != null) "build failed" else "compiling..."
    val appName = spec?.appName ?: "App"
    val versionName = spec?.versionName ?: "1.0.0"
    val versionCode = (spec?.versionCode ?: 1).toString()
    val targetSdk = "API ${spec?.targetSdk ?: 36}"
    val minSdk = "API ${spec?.minSdk ?: 24}"
    val sha256Short = activeBuildResult?.sha256Hex?.take(24) ?: "..."

    // Compile (if stale/missing) and export the genuinely compiled user APK bytes
    LaunchedEffect(variant, compiledApkResult, workspaceFiles, enabledModules, iconBackgroundHex, iconForegroundStyle) {
        isExporting = true
        buildError = null
        try {
            val built = withContext(Dispatchers.IO) {
                val matching = compiledApkResult?.takeIf { it.variant.equals(variant, ignoreCase = true) }
                matching ?: RealApkBuilder.buildApk(
                    context = context,
                    files = workspaceFiles,
                    variant = variant,
                    iconBackgroundHex = iconBackgroundHex,
                    iconForegroundStyle = iconForegroundStyle,
                    enabledModules = enabledModules
                )
            }
            activeBuildResult = built
            if (compiledApkResult == null || !compiledApkResult.variant.equals(variant, ignoreCase = true)) {
                onCompiled(built)
            }
            val exportResult = withContext(Dispatchers.IO) {
                ApkDownloadHelper.exportRealApk(context, apkFileName, built.apkBytes)
            }
            if (exportResult.isSuccess) {
                savedLocationPath = exportResult.filePath
                apkSizeStr = exportResult.formattedSize
            } else {
                apkSizeStr = ApkDownloadHelper.formatSize(built.apkBytes.size.toLong())
            }
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (e: Exception) {
            activeBuildResult = null
            buildError = e.message?.takeIf { it.isNotBlank() } ?: e::class.java.simpleName
        } finally {
            isExporting = false
        }
    }

    fun requestManageStoragePermission() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                    data = Uri.parse("package:${context.packageName}")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
            } else {
                Toast.makeText(context, "Storage access granted via Scoped Storage", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            try {
                val generalIntent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(generalIntent)
            } catch (_: Exception) {}
        }
    }

    fun installApkNow() {
        val bytes = activeBuildResult?.apkBytes
        if (bytes == null) {
            Toast.makeText(context, "Compiling APK, please wait...", Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            val prep = withContext(Dispatchers.IO) {
                ApkDownloadHelper.exportRealApk(context, apkFileName, bytes)
            }
            if (prep.isSuccess) {
                val result = ApkDownloadHelper.launchInstallApk(context, apkFileName)
                if (result.isFailure) {
                    Toast.makeText(
                        context,
                        "Unable to open installer: ${result.exceptionOrNull()?.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            } else {
                Toast.makeText(context, "Failed to prepare APK: ${prep.errorMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun saveAgainToDownloads() {
        scope.launch {
            isExporting = true
            buildError = null
            try {
                val built = withContext(Dispatchers.IO) {
                    activeBuildResult ?: RealApkBuilder.buildApk(
                        context = context,
                        files = workspaceFiles,
                        variant = variant,
                        iconBackgroundHex = iconBackgroundHex,
                        iconForegroundStyle = iconForegroundStyle,
                        enabledModules = enabledModules
                    )
                }
                activeBuildResult = built
                onCompiled(built)
                val result = withContext(Dispatchers.IO) {
                    ApkDownloadHelper.exportRealApk(context, apkFileName, built.apkBytes)
                }
                if (result.isSuccess) {
                    savedLocationPath = result.filePath
                    apkSizeStr = result.formattedSize
                    Toast.makeText(context, "Exported $apkFileName (${result.formattedSize}) for ${built.spec.applicationId}", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(context, "Saved to internal storage: ${result.errorMessage}", Toast.LENGTH_SHORT).show()
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                activeBuildResult = null
                val msg = e.message?.takeIf { it.isNotBlank() } ?: e::class.java.simpleName
                buildError = msg
                Toast.makeText(context, "Compilation failed: $msg", Toast.LENGTH_LONG).show()
            } finally {
                isExporting = false
            }
        }
    }

    fun shareApk() {
        try {
            val shareIntent = ApkDownloadHelper.createShareApkIntent(
                context = context,
                fileName = apkFileName,
                subject = "$appName ($variantCapitalized APK): $apkFileName",
                text = "Compiled with KotlinDroid Android SDK Engine.\nApp: $appName ($packageName)\nArtifact: $apkFileName ($variantCapitalized, $apkSizeStr)\nSHA-256: $sha256Short..."
            )
            context.startActivity(Intent.createChooser(shareIntent, "Share $variantCapitalized APK"))
        } catch (e: Exception) {
            Toast.makeText(context, "Could not open share sheet: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    fun copyToClipboard(text: String, label: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(label, text)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, "Copied $label to clipboard", Toast.LENGTH_SHORT).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioDarkSurface,
        modifier = modifier.widthIn(max = 660.dp).fillMaxWidth(0.96f).fillMaxHeight(0.92f),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(themeColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.DownloadDone, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("$appName ($variantCapitalized APK)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(
                            text = "Compiled on-device • $packageName",
                            color = themeLightColor,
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                // PRIMARY ACTION 1: DIRECT INSTALL BUTTON
                Button(
                    onClick = { installApkNow() },
                    enabled = !isExporting && activeBuildResult != null && buildError == null,
                    colors = ButtonDefaults.buttonColors(containerColor = themeColor),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(vertical = 12.dp, horizontal = 16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("install_apk_button")
                ) {
                    Icon(Icons.Default.InstallMobile, contentDescription = null, tint = Color.Black, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            isExporting -> "Compiling $variantCapitalized APK..."
                            buildError != null -> "Compilation Failed"
                            else -> "Install $appName ($variantCapitalized APK)"
                        },
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // STATUS BANNER (Error / Compiling / Success)
                val currentError = buildError
                if (currentError != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF2B1214)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("apk_build_error_card")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = StudioRed, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("APK Compilation Failed", color = StudioRed, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = currentError,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    onDismiss()
                                    onOpenSdkManager()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.BuildCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open SDK Manager", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                    }
                } else if (isExporting && activeBuildResult == null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF131A29)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                color = themeColor,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Building and signing $apkFileName...",
                                color = Color.White,
                                fontSize = 12.sp
                            )
                        }
                    }
                } else {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isRelease) Color(0xFF2B1C0A) else Color(0xFF0C2414)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = themeColor, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Compiled Standalone APK ($apkSizeStr)", color = themeColor, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = savedLocationPath ?: "/storage/emulated/0/Download/$apkFileName",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { ApkDownloadHelper.openDownloadsFolder(context) },
                                    colors = ButtonDefaults.buttonColors(containerColor = themeColor),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.FolderOpen, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Open Downloads", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }

                                OutlinedButton(
                                    onClick = { copyToClipboard(savedLocationPath ?: "/storage/emulated/0/Download/$apkFileName", "APK Path") },
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, tint = themeColor, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Copy Path", color = themeColor, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Storage Permission Banner (Optional for Android 11+ All Files Access)
                if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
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
                                Text("Manage All Files Access", color = StudioYellow, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                Text("Grants full filesystem access for custom APK directories.", color = Color.Gray, fontSize = 10.sp)
                            }
                            TextButton(onClick = { requestManageStoragePermission() }) {
                                Text("Grant Permission", color = StudioBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // OFFICIAL ANDROID SDK VERIFICATION BANNER
                val sdkMeta = activeBuildResult?.sdkMetadata
                val isSdkVerified = sdkMeta?.androidJarVerified == true
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF131A29)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().clickable {
                        onDismiss()
                        onOpenSdkManager()
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = if (isSdkVerified) Icons.Default.Verified else Icons.Default.BuildCircle,
                                contentDescription = null,
                                tint = if (isSdkVerified) StudioGreen else StudioBlueLight,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (isSdkVerified) {
                                        "Official Android SDK API ${sdkMeta?.platformApiLevel ?: "35"} Verified"
                                    } else {
                                        "Android SDK Manager & Toolchain"
                                    },
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = if (isSdkVerified) {
                                        "android.jar (${sdkMeta?.androidJarClassCount ?: 0} classes) • Build-Tools ${sdkMeta?.buildToolsRevision ?: "35.0.0"}"
                                    } else {
                                        "Tap to download or verify official Android SDK files"
                                    },
                                    color = Color.LightGray,
                                    fontSize = 10.sp
                                )
                            }
                        }
                        Text("Manage SDK ›", color = StudioBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // APK Specs Card (Real compiled project specs)
                Card(
                    colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(apkFileName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(apkSizeStr, color = themeLightColor, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        HorizontalDivider(color = StudioDarkBorder, thickness = 1.dp, modifier = Modifier.padding(vertical = 6.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("App Label:", color = Color.Gray, fontSize = 10.sp)
                            Text(appName, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Package ID:", color = Color.Gray, fontSize = 10.sp)
                            Text(packageName, color = Color.White, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Version:", color = Color.Gray, fontSize = 10.sp)
                            Text("$versionName (code $versionCode)", color = Color.LightGray, fontSize = 10.sp)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Entry Activity:", color = Color.Gray, fontSize = 10.sp)
                            Text(spec?.launcherActivityFqcn ?: "...", color = StudioBlueLight, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Multi-DEX:", color = Color.Gray, fontSize = 10.sp)
                            Text(
                                activeBuildResult?.let {
                                    "${it.dexFiles.size} DEX (${it.totalDexClasses} classes, ${it.totalDexMethods} methods, ${it.enabledModulesCount} libs)"
                                } ?: "...",
                                color = StudioPurple,
                                fontSize = 10.sp
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("SDK Range:", color = Color.Gray, fontSize = 10.sp)
                            Text("$minSdk → $targetSdk", color = StudioBlue, fontSize = 10.sp)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Signing Keystore:", color = Color.Gray, fontSize = 10.sp)
                            Text(
                                if (isRelease) "release.keystore (v1+v2 RSA-2048)" else "debug.keystore (v1+v2 RSA-2048)",
                                color = if (isRelease) StudioOrange else StudioGreenLight,
                                fontSize = 10.sp
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("App Icon:", color = Color.Gray, fontSize = 10.sp)
                            val wired = sdkMeta?.appIconWired == true
                            Text(
                                text = "${sdkMeta?.appIconForeground ?: iconForegroundStyle} (${sdkMeta?.appIconBgHex ?: iconBackgroundHex})" +
                                    if (wired) " [SDK Synced]" else "",
                                color = if (wired) StudioGreenLight else Color.LightGray,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("SHA-256:", color = Color.Gray, fontSize = 10.sp)
                            Text("$sha256Short...", color = Color.LightGray, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Actions: Share & Re-Export
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { shareApk() },
                        enabled = !isExporting && activeBuildResult != null && buildError == null,
                        colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).testTag("share_apk_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share Real APK", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = { saveAgainToDownloads() },
                        enabled = !isExporting,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).testTag("save_apk_to_device_button")
                    ) {
                        Icon(Icons.Default.SaveAlt, contentDescription = null, tint = themeColor, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isExporting) "Compiling..." else "Re-Compile", color = themeColor, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Toggle Inspect APK Internal Contents
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showContentsList = !showContentsList }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (showContentsList) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = StudioBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (showContentsList) "Hide Compiled APK Contents" else "Inspect Compiled APK Entries (${activeBuildResult?.entries?.size ?: 0})",
                        color = StudioBlue,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (showContentsList) {
                    Surface(
                        color = Color.Black,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            val entries = activeBuildResult?.entries.orEmpty()
                            if (entries.isEmpty()) {
                                Text("Compiling APK entries...", color = Color.Gray, fontSize = 10.sp)
                            } else {
                                entries.forEach { entry ->
                                    val tint = when {
                                        entry.path.endsWith(".dex") -> StudioPurple
                                        entry.path.endsWith(".xml") -> StudioYellow
                                        entry.path == "resources.arsc" -> Color.LightGray
                                        entry.path.endsWith(".png") -> StudioGreenLight
                                        entry.path.startsWith("META-INF") -> if (isRelease) StudioOrange else StudioRed
                                        else -> StudioBlue
                                    }
                                    ApkContentRow(
                                        path = entry.path,
                                        description = entry.description,
                                        size = ApkDownloadHelper.formatSize(entry.sizeBytes.toLong()),
                                        tint = tint
                                    )
                                }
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
private fun ApkContentRow(
    path: String,
    description: String,
    size: String,
    tint: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(tint))
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text(path, color = Color.White, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                Text(description, color = Color.Gray, fontSize = 9.sp)
            }
        }
        Text(size, color = Color.LightGray, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
    }
}
