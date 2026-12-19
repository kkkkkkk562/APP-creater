package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.repository.GradleConfigVerificationReport
import com.example.data.repository.OfflineSdkPackType
import com.example.data.repository.OfficialAndroidSdkManager
import com.example.data.repository.SdkArm64AuditReport
import com.example.data.repository.SdkComponentStatus
import com.example.data.repository.SdkDownloadProgress
import com.example.data.repository.SdkImporterPackVerifyStatus
import com.example.data.repository.SdkImporterVerificationReport
import com.example.data.repository.SdkInstallStatus
import com.example.data.repository.SdkInstalledLibraryInfo
import com.example.data.repository.SdkLicenseInfo
import com.example.data.repository.SdkVerificationReport
import com.example.data.util.DocumentPickerHelper
import com.example.ui.theme.*

@Composable
fun BuildSdkManagerDialog(
    sdkReport: SdkVerificationReport? = null,
    isDownloadingSdk: Boolean = false,
    sdkDownloadProgress: SdkDownloadProgress? = null,
    sdkDownloadError: String? = null,
    sdkDownloadLogs: List<String> = emptyList(),
    onDismissSdkDownloadError: () -> Unit = {},
    isFirstOpenPrompt: Boolean = false,
    isBuildTriggeredPrompt: Boolean = false,
    currentBuildGradle: String? = null,
    onDownloadOfficialSdk: () -> Unit = {},
    onDownloadMissingSdkOnly: () -> Unit = {},
    onCancelSdkDownload: () -> Unit = {},
    onVerifySdkFiles: () -> Unit = {},
    onDeleteSdkFileForTest: (String) -> Unit = {},
    onClearAllSdkFiles: () -> Unit = {},
    onProceedFallbackBuild: (() -> Unit)? = null,
    sdkInstalledLibraries: List<SdkInstalledLibraryInfo> = emptyList(),
    sdkLibraryLogs: List<String> = emptyList(),
    onInstallSdkLibraryPack: (OfflineSdkPackType) -> Unit = {},
    onInstallAllSdkLibraryPacks: () -> Unit = {},
    onImportLibraryToSdk: (fileName: String, rawBytes: ByteArray) -> Unit = { _, _ -> },
    onBuildApkNow: () -> Unit = {},
    appIconForeground: String = "Android Robot",
    appIconBackgroundHex: String = "#121826",
    appIconShape: String = "Circle",
    isAppIconSdkWired: Boolean = false,
    sdkImporterReport: SdkImporterVerificationReport? = null,
    gradleConfigReport: GradleConfigVerificationReport? = null,
    gradleConfigLogs: List<String> = emptyList(),
    onOpenAppIconStudio: () -> Unit = {},
    onSyncAppIconToSdk: () -> Unit = {},
    onVerifySdkImporter: () -> Unit = {},
    onRepairSdkImporter: () -> Unit = {},
    onDeleteSdkImporterFileForTest: (String) -> Unit = {},
    onVerifyGradleConfig: () -> Unit = {},
    onRepairGradleConfig: () -> Unit = {},
    onDeleteGradleConfigFileForTest: (String) -> Unit = {},
    isSyncingGradle: Boolean = false,
    pendingSdkLicense: SdkLicenseInfo? = null,
    onAcceptSdkLicense: () -> Unit = {},
    onDeclineSdkLicense: () -> Unit = {},
    onImportOfflineSdkZip: (fileName: String, rawBytes: ByteArray) -> Unit = { _, _ -> },
    onOpenNewProjectTemplates: () -> Unit = {},
    onWireGradleToSdk: () -> Unit = {},
    onSyncGradle: () -> Unit = {},
    arm64AuditReport: SdkArm64AuditReport? = null,
    onRunArm64Audit: () -> Unit = {},
    onCleanNonArm64SdkFiles: () -> Unit = {},
    onDismiss: () -> Unit,
    onSaveBuildGradle: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Official SDK, 1 = SDK Importer, 2 = Gradle Config
    var showVerifyDetails by remember { mutableStateOf(false) }
    var showImporterDetails by remember { mutableStateOf(true) }
    var showGradleFileDetails by remember { mutableStateOf(true) }
    var localPickerError by remember { mutableStateOf<String?>(null) }

    val sdkLibraryFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            localPickerError = null
            DocumentPickerHelper.readPickedDocument(
                context = context,
                uri = uri,
                fallbackName = "imported_sdk_library.bin"
            ).onSuccess { (resolvedName, bytes) ->
                onImportLibraryToSdk(resolvedName, bytes)
            }.onFailure { err ->
                localPickerError = "Unable to load selected library: ${err.message}"
            }
        }
    }

    val offlineSdkZipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            localPickerError = null
            DocumentPickerHelper.readPickedDocument(
                context = context,
                uri = uri,
                fallbackName = "android-sdk-offline.zip"
            ).onSuccess { (resolvedName, bytes) ->
                onImportOfflineSdkZip(resolvedName, bytes)
            }.onFailure { err ->
                localPickerError = "Unable to read offline SDK ZIP: ${err.message}"
            }
        }
    }

    val parsedNamespace = remember(currentBuildGradle) {
        currentBuildGradle?.let {
            Regex("""namespace\s*=\s*["']([^"']+)["']""").find(it)?.groupValues?.get(1)
        } ?: "com.example.studio"
    }
    val parsedApplicationId = remember(currentBuildGradle) {
        currentBuildGradle?.let {
            Regex("""applicationId\s*=\s*["']([^"']+)["']""").find(it)?.groupValues?.get(1)
        } ?: parsedNamespace
    }
    val initialCompileSdk = remember(currentBuildGradle) {
        currentBuildGradle?.let {
            Regex("""compileSdk\s*=\s*(\d+)""").find(it)?.groupValues?.get(1)?.toIntOrNull()
        } ?: 35
    }
    val initialMinSdk = remember(currentBuildGradle) {
        currentBuildGradle?.let {
            Regex("""minSdk\s*=\s*(\d+)""").find(it)?.groupValues?.get(1)?.toIntOrNull()
        } ?: 24
    }
    val initialTargetSdk = remember(currentBuildGradle) {
        currentBuildGradle?.let {
            Regex("""targetSdk\s*=\s*(\d+)""").find(it)?.groupValues?.get(1)?.toIntOrNull()
        } ?: 35
    }
    val initialVersionName = remember(currentBuildGradle) {
        currentBuildGradle?.let {
            Regex("""versionName\s*=\s*["']([^"']+)["']""").find(it)?.groupValues?.get(1)
        } ?: "1.0.0"
    }
    val initialVersionCode = remember(currentBuildGradle) {
        currentBuildGradle?.let {
            Regex("""versionCode\s*=\s*(\d+)""").find(it)?.groupValues?.get(1)
        } ?: "1"
    }

    var compileSdk by remember(initialCompileSdk) { mutableIntStateOf(initialCompileSdk) }
    var minSdk by remember(initialMinSdk) { mutableIntStateOf(initialMinSdk) }
    var targetSdk by remember(initialTargetSdk) { mutableIntStateOf(initialTargetSdk) }
    var versionName by remember(initialVersionName) { mutableStateOf(initialVersionName) }
    var versionCode by remember(initialVersionCode) { mutableStateOf(initialVersionCode) }
    var enableMinify by remember { mutableStateOf(false) }
    var enableMultiDex by remember { mutableStateOf(true) }

    fun generateBuildGradleKts(): String {
        val customArchiveLines = sdkInstalledLibraries
            .filter {
                it.isCustomImported && (
                    it.format.equals(".aar", ignoreCase = true) ||
                        it.format.equals(".jar", ignoreCase = true) ||
                        it.sdkRelativePath.endsWith(".aar", ignoreCase = true) ||
                        it.sdkRelativePath.endsWith(".jar", ignoreCase = true)
                    )
            }
            .distinctBy { it.sdkRelativePath }
            .map { lib -> """    implementation(files("${lib.sdkRelativePath}"))""" }

        val base = currentBuildGradle
        if (!base.isNullOrBlank()) {
            var updated = base
                .replace(Regex("""compileSdk\s*=\s*\d+"""), "compileSdk = $compileSdk")
                .replace(Regex("""minSdk\s*=\s*\d+"""), "minSdk = $minSdk")
                .replace(Regex("""targetSdk\s*=\s*\d+"""), "targetSdk = $targetSdk")
                .replace(Regex("""versionCode\s*=\s*\d+"""), "versionCode = ${versionCode.toIntOrNull() ?: 1}")
                .replace(Regex("""versionName\s*=\s*["'][^"']*["']"""), Regex.escapeReplacement("versionName = \"$versionName\""))

            val additions = buildList {
                if (!updated.contains("*.aar") && !updated.contains("fileTree(")) {
                    add("""    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar", "*.aar"))))""")
                }
                customArchiveLines.forEach { line ->
                    val pathToken = line.substringAfter("files(\"").substringBefore("\")")
                    if (!updated.contains(pathToken)) {
                        add(line)
                    }
                }
            }

            if (additions.isNotEmpty()) {
                val snippet = additions.joinToString("\n")
                val depsRegex = Regex("""dependencies\s*\{""")
                val depsMatch = depsRegex.find(updated)
                updated = if (depsMatch != null) {
                    updated.replaceRange(depsMatch.range, "${depsMatch.value}\n$snippet")
                } else {
                    "$updated\n\ndependencies {\n$snippet\n}"
                }
            }
            return updated
        }

        val customBlock = if (customArchiveLines.isNotEmpty()) {
            "\n" + customArchiveLines.joinToString("\n")
        } else ""

        return """
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "$parsedNamespace"
    compileSdk = $compileSdk

    defaultConfig {
        applicationId = "$parsedApplicationId"
        minSdk = $minSdk
        targetSdk = $targetSdk
        versionCode = ${versionCode.toIntOrNull() ?: 1}
        versionName = "$versionName"
        multiDexEnabled = $enableMultiDex
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildTypes {
        release {
            isMinifyEnabled = $enableMinify
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            isMinifyEnabled = false
        }
    }
}

dependencies {
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar", "*.aar"))))$customBlock
}
        """.trimIndent()
    }

    val status = sdkReport?.status ?: SdkInstallStatus.NOT_INSTALLED
    val missingCount = sdkReport?.missingFilesList?.size ?: 0
    val statusColor = when (status) {
        SdkInstallStatus.READY -> StudioGreen
        SdkInstallStatus.PARTIAL_MISSING -> StudioOrange
        SdkInstallStatus.NOT_INSTALLED -> StudioBlueLight
    }

    val iconBgColor = remember(appIconBackgroundHex) {
        try {
            Color(android.graphics.Color.parseColor(appIconBackgroundHex))
        } catch (_: Exception) {
            Color(0xFF121826)
        }
    }

    Dialog(
        onDismissRequest = { if (!isDownloadingSdk) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = StudioDarkSurface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, StudioDarkBorder),
            modifier = modifier
                .widthIn(max = 700.dp)
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(statusColor.copy(alpha = 0.18f))
                                .border(1.dp, statusColor.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when (status) {
                                    SdkInstallStatus.READY -> Icons.Default.Verified
                                    SdkInstallStatus.PARTIAL_MISSING -> Icons.Default.BuildCircle
                                    SdkInstallStatus.NOT_INSTALLED -> Icons.Default.CloudDownload
                                },
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Android SDK & Build",
                                color = Color.White,
                                fontFamily = StudioSansFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when (status) {
                                    SdkInstallStatus.READY -> "Verified (${sdkReport?.totalPresentFiles ?: 0}/${sdkReport?.totalRequiredFiles ?: 0} files) • dl.google.com"
                                    SdkInstallStatus.PARTIAL_MISSING -> "$missingCount missing file(s) • Fetches missing only"
                                    SdkInstallStatus.NOT_INSTALLED -> "Fetch official SDK via dl.google.com or offline ZIP"
                                },
                                color = statusColor,
                                fontFamily = StudioSansFontFamily,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = { if (!isDownloadingSdk) onDismiss() },
                        enabled = !isDownloadingSdk,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_sdk_manager_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.LightGray)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // Clean Human-Crafted Segmented Tab Selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioDarkBg, RoundedCornerShape(10.dp))
                        .border(1.dp, StudioDarkBorder, RoundedCornerShape(10.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val libsCount = sdkInstalledLibraries.size
                    val tabs = listOf(
                        "Official SDK",
                        if (libsCount > 0) "Importer ($libsCount)" else "SDK Importer",
                        "Gradle Config"
                    )
                    tabs.forEachIndexed { idx, label ->
                        val active = selectedTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 38.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (active) StudioBlue else Color.Transparent)
                                .clickable { selectedTab = idx }
                                .padding(vertical = 8.dp, horizontal = 6.dp)
                                .testTag("sdk_dialog_tab_$idx"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (active) Color.White else Color(0xFFB0B8C4),
                                fontFamily = StudioSansFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                when (selectedTab) {
                    0 -> {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = when (status) {
                                        SdkInstallStatus.READY -> Color(0xFF0E2517)
                                        SdkInstallStatus.PARTIAL_MISSING -> Color(0xFF2B1C0A)
                                        SdkInstallStatus.NOT_INSTALLED -> Color(0xFF101C2E)
                                    }
                                ),
                                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = when (status) {
                                                SdkInstallStatus.READY -> Icons.Default.CheckCircle
                                                SdkInstallStatus.PARTIAL_MISSING -> Icons.Default.Warning
                                                SdkInstallStatus.NOT_INSTALLED -> Icons.Default.Download
                                            },
                                            contentDescription = null,
                                            tint = statusColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = when {
                                                isBuildTriggeredPrompt && status == SdkInstallStatus.PARTIAL_MISSING ->
                                                    "Some Android SDK Files Are Missing"
                                                isBuildTriggeredPrompt && status == SdkInstallStatus.NOT_INSTALLED ->
                                                    "Download Official Android SDK to Compile"
                                                isFirstOpenPrompt && status == SdkInstallStatus.NOT_INSTALLED ->
                                                    "Welcome — Download Official Android SDK"
                                                status == SdkInstallStatus.READY ->
                                                    "All Required SDK Files Verified"
                                                status == SdkInstallStatus.PARTIAL_MISSING ->
                                                    "Missing SDK Files Detected ($missingCount file(s))"
                                                else ->
                                                    "Official Android SDK Not Installed"
                                            },
                                            color = Color.White,
                                            fontFamily = StudioSansFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = when (status) {
                                            SdkInstallStatus.READY ->
                                                "Verified android.jar (API ${sdkReport?.platformApiLevel ?: "35"}, ${sdkReport?.androidJarClassCount ?: 0} classes), build-tools ${sdkReport?.buildToolsRevision ?: "35.0.0"}, and ARM64 bionic aapt2 (${OfficialAndroidSdkManager.formatMb(sdkReport?.totalSizeBytes ?: 0L)}). Cached files are preserved across launches."
                                            SdkInstallStatus.PARTIAL_MISSING ->
                                                "Intact SDK files on disk are preserved. Tap 'Download Missing Only' to fetch missing SDK archives from dl.google.com and ARM64 bionic aapt2."
                                            SdkInstallStatus.NOT_INSTALLED ->
                                                "Download official Android SDK tools from dl.google.com and the ARM64 bionic aapt2 binary to compile with Android API 35."
                                        },
                                        color = Color(0xFFD0D7E2),
                                        fontFamily = StudioSansFontFamily,
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp
                                    )
                                }
                            }

                            val compilersReport = sdkReport?.onDeviceCompilers
                            if (compilersReport != null && compilersReport.items.isNotEmpty()) {
                                Surface(
                                    color = Color(0xFF0E1420),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (compilersReport.allReady) StudioGreen.copy(alpha = 0.45f) else StudioOrange.copy(alpha = 0.45f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("bundled_compilers_status_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "On-Device Compilers (ECJ • Kotlin • D8)",
                                                color = Color.White,
                                                fontFamily = StudioSansFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 11.sp
                                            )
                                            Text(
                                                text = "${compilersReport.readyCount}/${compilersReport.totalCount} Staged",
                                                color = if (compilersReport.allReady) StudioGreenLight else StudioOrange,
                                                fontFamily = StudioMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp
                                            )
                                        }
                                        compilersReport.items.forEach { item ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${if (item.isInstalled) "✓" else "○"} ${item.displayName}",
                                                    color = if (item.isInstalled) Color(0xFFD0F5E0) else Color(0xFFA0AABB),
                                                    fontFamily = StudioMonoFontFamily,
                                                    fontSize = 10.sp,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = if (item.isInstalled) OfficialAndroidSdkManager.formatMb(item.sizeBytes) else "Tap Verify",
                                                    color = if (item.isInstalled) StudioGreenLight else StudioOrange,
                                                    fontFamily = StudioMonoFontFamily,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (!sdkDownloadError.isNullOrBlank()) {
                                Surface(
                                    color = Color(0xFF2E1115),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, StudioRed.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("sdk_download_error_banner")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ErrorOutline,
                                            contentDescription = "SDK Download Error",
                                            tint = StudioRed,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Download / Verification Failed",
                                                color = Color.White,
                                                fontFamily = StudioSansFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = sdkDownloadError,
                                                color = Color(0xFFFFB4AB),
                                                fontFamily = StudioMonoFontFamily,
                                                fontSize = 10.sp,
                                                lineHeight = 14.sp
                                            )
                                        }
                                        IconButton(
                                            onClick = onDismissSdkDownloadError,
                                            modifier = Modifier.testTag("dismiss_sdk_download_error_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Dismiss error",
                                                tint = Color(0xFFFFB4AB),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            if (isDownloadingSdk && sdkDownloadProgress != null) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
                                    border = BorderStroke(1.dp, StudioBlue.copy(alpha = 0.5f)),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = sdkDownloadProgress.currentComponentName,
                                                color = Color.White,
                                                fontFamily = StudioSansFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "${(sdkDownloadProgress.overallFraction * 100).toInt()}%",
                                                color = StudioBlueLight,
                                                fontFamily = StudioMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        LinearProgressIndicator(
                                            progress = { sdkDownloadProgress.overallFraction },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(3.dp)),
                                            color = StudioBlueLight,
                                            trackColor = StudioDarkBg
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = sdkDownloadProgress.statusMessage,
                                            color = Color.LightGray,
                                            fontFamily = StudioMonoFontFamily,
                                            fontSize = 10.sp
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        OutlinedButton(
                                            onClick = onCancelSdkDownload,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, StudioRed.copy(alpha = 0.7f)),
                                            modifier = Modifier
                                                .align(Alignment.End)
                                                .heightIn(min = 40.dp)
                                        ) {
                                            Text(
                                                text = "Cancel Download",
                                                color = StudioRed,
                                                fontFamily = StudioSansFontFamily,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    when (status) {
                                        SdkInstallStatus.NOT_INSTALLED -> {
                                            Button(
                                                onClick = onDownloadOfficialSdk,
                                                colors = ButtonDefaults.buttonColors(containerColor = StudioGreen),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("download_official_sdk_button")
                                            ) {
                                                Icon(Icons.Default.Download, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Download Official SDK", color = Color.Black, fontFamily = StudioSansFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            }
                                        }
                                        SdkInstallStatus.PARTIAL_MISSING -> {
                                            Button(
                                                onClick = onDownloadMissingSdkOnly,
                                                colors = ButtonDefaults.buttonColors(containerColor = StudioOrange),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("download_missing_sdk_button")
                                            ) {
                                                Icon(Icons.Default.DownloadForOffline, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Download Missing Only (${sdkReport?.missingComponents?.size ?: 0})",
                                                    color = Color.Black,
                                                    fontFamily = StudioSansFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.sp,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        SdkInstallStatus.READY -> {
                                            OutlinedButton(
                                                onClick = onVerifySdkFiles,
                                                shape = RoundedCornerShape(8.dp),
                                                border = BorderStroke(1.dp, StudioGreen.copy(alpha = 0.7f)),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("reverify_sdk_files_button")
                                            ) {
                                                Icon(Icons.Default.Verified, contentDescription = null, tint = StudioGreen, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Re-Verify SDK Files", color = StudioGreen, fontFamily = StudioSansFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            }
                                        }
                                    }

                                    if (status != SdkInstallStatus.READY) {
                                        OutlinedButton(
                                            onClick = onVerifySdkFiles,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, StudioDarkBorder),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("verify_sdk_files_button")
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = "Verify", tint = Color.LightGray, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Verify", color = Color.LightGray, fontFamily = StudioSansFontFamily, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }

                                // Offline SDK (.zip) Import + Quick Starter Templates Launch Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            offlineSdkZipPicker.launch(
                                                arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*")
                                            )
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, StudioBlueLight.copy(alpha = 0.65f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 44.dp)
                                            .testTag("import_offline_sdk_zip_button")
                                    ) {
                                        Icon(Icons.Default.FolderZip, contentDescription = null, tint = StudioBlueLight, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("Import Offline SDK (.zip)", color = StudioBlueLight, fontFamily = StudioSansFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }

                                    Button(
                                        onClick = {
                                            onDismiss()
                                            onOpenNewProjectTemplates()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (status == SdkInstallStatus.READY) StudioGreen else StudioBlue
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 44.dp)
                                            .testTag("sdk_ready_open_templates_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AutoFixHigh,
                                            contentDescription = null,
                                            tint = if (status == SdkInstallStatus.READY) Color.Black else Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "Starter Templates",
                                            color = if (status == SdkInstallStatus.READY) Color.Black else Color.White,
                                            fontFamily = StudioSansFontFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            if (isBuildTriggeredPrompt && status != SdkInstallStatus.READY && onProceedFallbackBuild != null && !isDownloadingSdk) {
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onProceedFallbackBuild()
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, StudioBlue.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("fallback_compile_without_sdk_button")
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = StudioBlueLight, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Compile Now with Built-in Toolchain", color = StudioBlueLight, fontFamily = StudioSansFontFamily, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }

                            // Compact App Icon SDK Wiring Status Strip
                            Surface(
                                color = StudioDarkPanelBg,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (isAppIconSdkWired) StudioGreen.copy(alpha = 0.45f) else StudioOrange.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(iconBgColor)
                                                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.Android, contentDescription = null, tint = StudioGreen, modifier = Modifier.size(14.dp))
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = "App Icon SDK Link: $appIconForeground",
                                                color = Color.White,
                                                fontFamily = StudioSansFontFamily,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (isAppIconSdkWired) "Wired ($appIconBackgroundHex) • $appIconShape" else "Not synced to SDK ($appIconBackgroundHex)",
                                                color = if (isAppIconSdkWired) StudioGreenLight else StudioOrange,
                                                fontFamily = StudioMonoFontFamily,
                                                fontSize = 9.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    TextButton(
                                        onClick = { if (isAppIconSdkWired) onOpenAppIconStudio() else onSyncAppIconToSdk() },
                                        modifier = Modifier.testTag("sdk_tab_app_icon_action")
                                    ) {
                                        Text(
                                            text = if (isAppIconSdkWired) "Edit XML / Icon" else "Wire Icon",
                                            color = StudioBlueLight,
                                            fontFamily = StudioSansFontFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            // ARM64 Architecture Audit Card (checks all SDK & workspace files are ARM64, not x86/x86_64/ARM32)
                            val arm64Ok = arm64AuditReport?.isArm64Compliant ?: true
                            val arm64Color = if (arm64Ok) StudioGreen else StudioRed
                            Surface(
                                color = StudioDarkPanelBg,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, arm64Color.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            Icon(
                                                imageVector = if (arm64Ok) Icons.Default.VerifiedUser else Icons.Default.Warning,
                                                contentDescription = "ARM64 Verification",
                                                tint = arm64Color,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column {
                                                Text(
                                                    text = "ARM64-Only File Audit (No x86 / x86_64)",
                                                    color = Color.White,
                                                    fontFamily = StudioSansFontFamily,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = arm64AuditReport?.summary
                                                        ?: "Tap 'Audit ARM64' to scan SDK & project binaries.",
                                                    color = if (arm64Ok) StudioGreenLight else StudioOrange,
                                                    fontFamily = StudioMonoFontFamily,
                                                    fontSize = 9.sp,
                                                    lineHeight = 13.sp
                                                )
                                            }
                                        }
                                        Surface(
                                            color = arm64Color.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = if (arm64Ok) "ARM64" else "NON-ARM64",
                                                color = arm64Color,
                                                fontFamily = StudioMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    if (arm64AuditReport != null && arm64AuditReport.violations.isNotEmpty()) {
                                        arm64AuditReport.violations.take(5).forEach { v ->
                                            Text(
                                                text = "• [${v.scope}] ${v.path} -> ${v.detectedArch}",
                                                color = StudioOrange,
                                                fontFamily = StudioMonoFontFamily,
                                                fontSize = 9.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = onRunArm64Audit,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, arm64Color.copy(alpha = 0.7f)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 38.dp)
                                                .testTag("run_arm64_audit_button")
                                        ) {
                                            Icon(Icons.Default.Security, contentDescription = null, tint = arm64Color, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Audit ARM64 Files", color = arm64Color, fontFamily = StudioSansFontFamily, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                        if (arm64AuditReport != null && !arm64AuditReport.isArm64Compliant) {
                                            Button(
                                                onClick = onCleanNonArm64SdkFiles,
                                                colors = ButtonDefaults.buttonColors(containerColor = StudioRed),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 38.dp)
                                                    .testTag("clean_non_arm64_button")
                                            ) {
                                                Text("Strip Non-ARM64", color = Color.White, fontFamily = StudioSansFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "SDK Packages (${sdkReport?.installedComponentsCount ?: 0}/${sdkReport?.components?.size ?: 6})",
                                    color = Color.White,
                                    fontFamily = StudioSansFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (showVerifyDetails) "Hide Files" else "Inspect Files",
                                    color = StudioBlueLight,
                                    fontFamily = StudioSansFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier
                                        .clickable { showVerifyDetails = !showVerifyDetails }
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                        .testTag("inspect_sdk_files_toggle")
                                )
                            }

                            sdkReport?.components.orEmpty().forEach { comp ->
                                SdkComponentCard(
                                    component = comp,
                                    showFileList = showVerifyDetails,
                                    onDeleteFileForTest = onDeleteSdkFileForTest
                                )
                            }

                            if (sdkDownloadLogs.isNotEmpty()) {
                                Text(
                                    text = "SDK Verifier & Download Log",
                                    color = Color(0xFFB0B8C4),
                                    fontFamily = StudioSansFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    color = Color.Black,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, StudioDarkBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        sdkDownloadLogs.takeLast(14).forEach { line ->
                                            Text(
                                                text = line,
                                                color = when {
                                                    line.contains("failed", ignoreCase = true) || line.contains("rejected", ignoreCase = true) -> StudioRed
                                                    line.contains("error", ignoreCase = true) || line.contains("Missing", ignoreCase = true) -> StudioOrange
                                                    line.contains("Ready", ignoreCase = true) || line.contains("Saved", ignoreCase = true) || line.contains("Verified", ignoreCase = true) -> StudioGreenLight
                                                    else -> Color(0xFFBCBEC4)
                                                },
                                                fontFamily = StudioMonoFontFamily,
                                                fontSize = 10.sp
                                            )
                                        }
                                    }
                                }
                            }

                            if (status != SdkInstallStatus.NOT_INSTALLED && !isDownloadingSdk) {
                                TextButton(
                                    onClick = onClearAllSdkFiles,
                                    modifier = Modifier.align(Alignment.End)
                                ) {
                                    Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = StudioRed.copy(alpha = 0.85f), modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Remove Downloaded SDK Cache", color = StudioRed.copy(alpha = 0.85f), fontFamily = StudioSansFontFamily, fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    1 -> {
                        // Tab 1: Offline Kotlin, Java, C++ NDK, Rust, .aar & .jar SDK Importer + Verification
                        val importerStatus = sdkImporterReport?.status ?: SdkInstallStatus.NOT_INSTALLED
                        val importerColor = when (importerStatus) {
                            SdkInstallStatus.READY -> StudioGreen
                            SdkInstallStatus.PARTIAL_MISSING -> StudioOrange
                            SdkInstallStatus.NOT_INSTALLED -> StudioBlueLight
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Importer Integrity Verification Banner
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF101C2E)),
                                border = BorderStroke(1.dp, importerColor.copy(alpha = 0.4f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Multi-Language SDK Library Importer",
                                            color = Color.White,
                                            fontFamily = StudioSansFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            color = importerColor.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = if (sdkImporterReport != null) {
                                                    "${sdkImporterReport.totalPresentFiles}/${sdkImporterReport.totalExpectedFiles} OK"
                                                } else {
                                                    "UNVERIFIED"
                                                },
                                                color = importerColor,
                                                fontFamily = StudioMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = when {
                                            sdkImporterReport != null && sdkImporterReport.missingFilesList.isNotEmpty() ->
                                                "Detected ${sdkImporterReport.missingFilesList.size} missing library file(s) in android-sdk/extras/. Tap 'Repair Missing' to restore only missing packs."
                                            else ->
                                                "Stage Kotlin, Java, C++ NDK, Rust, .aar, .jar, .dex, and .so libraries into android-sdk/extras/ for Multi-DEX builds."
                                        },
                                        color = if (sdkImporterReport?.missingFilesList?.isNotEmpty() == true) StudioOrange else Color(0xFFD0D7E2),
                                        fontFamily = StudioSansFontFamily,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp
                                    )
                                    if (localPickerError != null) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = localPickerError!!,
                                            color = StudioRed,
                                            fontFamily = StudioMonoFontFamily,
                                            fontSize = 10.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = onInstallAllSdkLibraryPacks,
                                            colors = ButtonDefaults.buttonColors(containerColor = StudioGreen),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 44.dp)
                                                .testTag("install_all_offline_sdk_packs_button")
                                        ) {
                                            Icon(Icons.Default.LibraryAddCheck, contentDescription = null, tint = Color.Black, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("Install All 6 Packs", color = Color.Black, fontFamily = StudioSansFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = { sdkLibraryFilePicker.launch(arrayOf("*/*")) },
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, StudioBlueLight),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 44.dp)
                                                .testTag("import_library_file_to_sdk_button")
                                        ) {
                                            Icon(Icons.Default.UploadFile, contentDescription = null, tint = StudioBlueLight, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("Import File -> SDK", color = StudioBlueLight, fontFamily = StudioSansFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = onVerifySdkImporter,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, StudioDarkBorder),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 42.dp)
                                                .testTag("verify_sdk_importer_button")
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("Verify Files", color = Color.LightGray, fontFamily = StudioSansFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                                        }
                                        Button(
                                            onClick = onRepairSdkImporter,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (importerStatus == SdkInstallStatus.PARTIAL_MISSING) StudioOrange else StudioBlue
                                            ),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 42.dp)
                                                .testTag("repair_sdk_importer_button")
                                        ) {
                                            Icon(Icons.Default.Build, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = if (sdkImporterReport?.missingFilesList?.isNotEmpty() == true) {
                                                    "Repair Missing (${sdkImporterReport.missingFilesList.size})"
                                                } else {
                                                    "Repair Missing"
                                                },
                                                color = Color.Black,
                                                fontFamily = StudioSansFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Offline Library Packs (android-sdk/extras/)",
                                    color = Color.White,
                                    fontFamily = StudioSansFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (showImporterDetails) "Hide Files" else "Inspect Files",
                                    color = StudioBlueLight,
                                    fontFamily = StudioSansFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier
                                        .clickable { showImporterDetails = !showImporterDetails }
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                            }

                            OfflineSdkPackType.entries.forEach { pack ->
                                val installedInfo = sdkInstalledLibraries.find { !it.isCustomImported && it.category == pack }
                                val verifyPack = sdkImporterReport?.packs?.find { !it.isCustomImported && it.packType == pack }
                                val isComplete = verifyPack?.isComplete ?: (installedInfo != null)
                                val isPartial = verifyPack?.isPartiallyMissing == true
                                val borderTint = when {
                                    isPartial -> StudioOrange.copy(alpha = 0.7f)
                                    isComplete -> StudioGreen.copy(alpha = 0.55f)
                                    else -> StudioDarkBorder
                                }

                                Card(
                                    colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, borderTint, RoundedCornerShape(8.dp))
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Text(
                                                        text = pack.title,
                                                        color = Color.White,
                                                        fontFamily = StudioSansFontFamily,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 11.sp
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(4.dp))
                                                            .background(StudioBlue.copy(alpha = 0.2f))
                                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                                    ) {
                                                        Text(
                                                            text = pack.extensionLabel,
                                                            color = StudioBlueLight,
                                                            fontFamily = StudioMonoFontFamily,
                                                            fontSize = 9.sp
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = pack.description,
                                                    color = Color(0xFFA1A3A7),
                                                    fontFamily = StudioSansFontFamily,
                                                    fontSize = 10.sp,
                                                    lineHeight = 14.sp
                                                )
                                                if (verifyPack != null) {
                                                    Text(
                                                        text = if (isPartial) {
                                                            "Missing ${verifyPack.missingFiles.size} file(s) in android-sdk/${verifyPack.sdkRelativePath}"
                                                        } else {
                                                            "Verified ${verifyPack.presentFiles.size}/${verifyPack.presentFiles.size + verifyPack.missingFiles.size} files (${verifyPack.totalSizeBytes} B)"
                                                        },
                                                        color = if (isPartial) StudioOrange else if (isComplete) StudioGreenLight else Color.Gray,
                                                        fontFamily = StudioMonoFontFamily,
                                                        fontSize = 9.sp
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Button(
                                                onClick = { onInstallSdkLibraryPack(pack) },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = when {
                                                        isPartial -> StudioOrange
                                                        isComplete -> StudioDarkSurface
                                                        else -> StudioBlue
                                                    }
                                                ),
                                                shape = RoundedCornerShape(6.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 38.dp)
                                                    .testTag("install_sdk_pack_${pack.id}_button")
                                            ) {
                                                Text(
                                                    text = when {
                                                        isPartial -> "Repair"
                                                        isComplete -> "Ready"
                                                        else -> "Install"
                                                    },
                                                    color = when {
                                                        isPartial -> Color.Black
                                                        isComplete -> StudioGreenLight
                                                        else -> Color.White
                                                    },
                                                    fontFamily = StudioSansFontFamily,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }

                                        if ((showImporterDetails || isPartial) && verifyPack != null) {
                                            SdkImporterFilesChecklist(
                                                verifyPack = verifyPack,
                                                onDeleteFileForTest = onDeleteSdkImporterFileForTest
                                            )
                                        }
                                    }
                                }
                            }

                            val customImported = sdkInstalledLibraries.filter { it.isCustomImported }
                            if (customImported.isNotEmpty()) {
                                Text(
                                    text = "Custom Imported SDK Libraries (${customImported.size})",
                                    color = StudioPurpleLight,
                                    fontFamily = StudioSansFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                customImported.forEach { lib ->
                                    val verifyCustom = sdkImporterReport?.packs?.find { it.id == lib.id }
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
                                        border = BorderStroke(1.dp, if (verifyCustom?.isPartiallyMissing == true) StudioOrange else StudioDarkBorder),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(lib.name, color = Color.White, fontFamily = StudioSansFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                                    Text(
                                                        text = "android-sdk/${lib.sdkRelativePath} • ${lib.fileCount} file(s) • ${lib.sizeBytes} B",
                                                        color = if (verifyCustom?.isPartiallyMissing == true) StudioOrange else StudioGreenLight,
                                                        fontFamily = StudioMonoFontFamily,
                                                        fontSize = 9.sp
                                                    )
                                                }
                                                Text(
                                                    text = lib.format,
                                                    color = StudioPurpleLight,
                                                    fontFamily = StudioMonoFontFamily,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            if (showImporterDetails && verifyCustom != null) {
                                                SdkImporterFilesChecklist(
                                                    verifyPack = verifyCustom,
                                                    onDeleteFileForTest = onDeleteSdkImporterFileForTest
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (sdkLibraryLogs.isNotEmpty()) {
                                Surface(
                                    color = Color.Black,
                                    border = BorderStroke(1.dp, StudioDarkBorder),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        sdkLibraryLogs.takeLast(12).forEach { logLine ->
                                            Text(
                                                text = logLine,
                                                color = if (logLine.contains("missing", true) || logLine.contains("error", true)) StudioOrange else StudioGreenLight,
                                                fontFamily = StudioMonoFontFamily,
                                                fontSize = 9.sp
                                            )
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    onDismiss()
                                    onBuildApkNow()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioGreen),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("build_apk_from_sdk_importer_button")
                            ) {
                                Icon(Icons.Default.Build, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Build APK with SDK & Libraries Now", color = Color.Black, fontFamily = StudioSansFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }

                    else -> {
                        // Tab 2: Gradle Configuration, Adaptive App Icon SDK Sync & Config File Verifier
                        val cfgStatus = gradleConfigReport?.status ?: SdkInstallStatus.NOT_INSTALLED
                        val cfgColor = when (cfgStatus) {
                            SdkInstallStatus.READY -> StudioGreen
                            SdkInstallStatus.PARTIAL_MISSING -> StudioOrange
                            SdkInstallStatus.NOT_INSTALLED -> StudioBlueLight
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // 1. Adaptive App Icon SDK & Workspace Wiring Card
                            Card(
                                colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
                                border = BorderStroke(1.dp, if (isAppIconSdkWired) StudioGreen.copy(alpha = 0.5f) else StudioOrange.copy(alpha = 0.55f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            Box(
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(CircleShape)
                                                    .background(iconBgColor)
                                                    .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Android,
                                                    contentDescription = "Configured Launcher Icon",
                                                    tint = StudioGreen,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    text = "App Icon & SDK Resource Sync",
                                                    color = Color.White,
                                                    fontFamily = StudioSansFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp
                                                )
                                                Text(
                                                    text = "$appIconForeground • $appIconBackgroundHex • $appIconShape",
                                                    color = StudioBlueLight,
                                                    fontFamily = StudioMonoFontFamily,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }
                                        Surface(
                                            color = (if (isAppIconSdkWired) StudioGreen else StudioOrange).copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = if (isAppIconSdkWired) "SDK WIRED" else "UNSYNCED",
                                                color = if (isAppIconSdkWired) StudioGreenLight else StudioOrange,
                                                fontFamily = StudioMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                onDismiss()
                                                onOpenAppIconStudio()
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, StudioBlueLight),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 42.dp)
                                                .testTag("open_icon_studio_from_gradle_tab")
                                        ) {
                                            Icon(Icons.Default.Palette, contentDescription = null, tint = StudioBlueLight, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("Open Icon Studio", color = StudioBlueLight, fontFamily = StudioSansFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                                        }
                                        Button(
                                            onClick = onSyncAppIconToSdk,
                                            colors = ButtonDefaults.buttonColors(containerColor = StudioGreen),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 42.dp)
                                                .testTag("sync_app_icon_sdk_button")
                                        ) {
                                            Icon(Icons.Default.Sync, contentDescription = null, tint = Color.Black, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("Sync Icon to SDK", color = Color.Black, fontFamily = StudioSansFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                                        }
                                    }
                                }
                            }

                            // 1b. Gradle & Gradle Wrapper SDK Wiring + Project Sync Card
                            val gradleWired = gradleConfigReport?.gradleWiredToSdk == true || sdkReport?.gradleWiredToSdk == true
                            val gradleVer = gradleConfigReport?.gradleVersion ?: sdkReport?.gradleVersion ?: "8.11.1"
                            Card(
                                colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
                                border = BorderStroke(1.dp, if (gradleWired) StudioGreen.copy(alpha = 0.5f) else StudioOrange.copy(alpha = 0.55f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background((if (gradleWired) StudioGreen else StudioBlue).copy(alpha = 0.16f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.SyncAlt,
                                                    contentDescription = "Gradle SDK Link",
                                                    tint = if (gradleWired) StudioGreen else StudioBlueLight,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    text = "Gradle $gradleVer & Wrapper SDK Link",
                                                    color = Color.White,
                                                    fontFamily = StudioSansFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp
                                                )
                                                Text(
                                                    text = if (gradleWired) "Staged in android-sdk/gradle/ (gradlew + wrapper.jar)" else "Not wired to android-sdk/gradle/ yet",
                                                    color = if (gradleWired) StudioGreenLight else StudioOrange,
                                                    fontFamily = StudioMonoFontFamily,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }
                                        Surface(
                                            color = (if (gradleWired) StudioGreen else StudioOrange).copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = if (gradleWired) "WIRED" else "UNLINKED",
                                                color = if (gradleWired) StudioGreenLight else StudioOrange,
                                                fontFamily = StudioMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = onWireGradleToSdk,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, StudioBlueLight),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 42.dp)
                                                .testTag("wire_gradle_sdk_button")
                                        ) {
                                            Icon(Icons.Default.Link, contentDescription = null, tint = StudioBlueLight, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("Wire Gradle to SDK", color = StudioBlueLight, fontFamily = StudioSansFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                                        }
                                        Button(
                                            onClick = onSyncGradle,
                                            enabled = !isSyncingGradle,
                                            colors = ButtonDefaults.buttonColors(containerColor = StudioGreen),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 42.dp)
                                                .testTag("sdk_dialog_sync_gradle_button")
                                        ) {
                                            if (isSyncingGradle) {
                                                CircularProgressIndicator(modifier = Modifier.size(14.dp), color = Color.Black, strokeWidth = 2.dp)
                                                Spacer(modifier = Modifier.width(5.dp))
                                                Text("Syncing...", color = Color.Black, fontFamily = StudioSansFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                            } else {
                                                Icon(Icons.Default.Sync, contentDescription = null, tint = Color.Black, modifier = Modifier.size(15.dp))
                                                Spacer(modifier = Modifier.width(5.dp))
                                                Text("Sync Project Gradle", color = Color.Black, fontFamily = StudioSansFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }

                            // 2. Gradle & Icon Config File Verifier Card
                            Card(
                                colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
                                border = BorderStroke(1.dp, cfgColor.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Gradle & Icon Config Files (${gradleConfigReport?.presentCount ?: 0}/${gradleConfigReport?.totalRequiredCount ?: 12})",
                                            color = Color.White,
                                            fontFamily = StudioSansFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = if (showGradleFileDetails) "Hide Files" else "Inspect Files",
                                            color = StudioBlueLight,
                                            fontFamily = StudioSansFontFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier
                                                .clickable { showGradleFileDetails = !showGradleFileDetails }
                                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = onVerifyGradleConfig,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, StudioDarkBorder),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 42.dp)
                                                .testTag("verify_gradle_config_button")
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("Verify Config", color = Color.LightGray, fontFamily = StudioSansFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                                        }
                                        Button(
                                            onClick = onRepairGradleConfig,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (gradleConfigReport?.missingPaths?.isNotEmpty() == true) StudioOrange else StudioBlue
                                            ),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 42.dp)
                                                .testTag("repair_gradle_config_button")
                                        ) {
                                            Icon(Icons.Default.RestorePage, contentDescription = null, tint = Color.Black, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = if (gradleConfigReport?.missingPaths?.isNotEmpty() == true) {
                                                    "Restore Missing (${gradleConfigReport.missingPaths.size})"
                                                } else {
                                                    "Restore Missing"
                                                },
                                                color = Color.Black,
                                                fontFamily = StudioSansFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    if ((showGradleFileDetails || cfgStatus == SdkInstallStatus.PARTIAL_MISSING) && gradleConfigReport != null) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        gradleConfigReport.files.forEach { item ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = if (item.isPresent) "OK" else "MISSING",
                                                        color = if (item.isPresent) StudioGreenLight else StudioOrange,
                                                        fontFamily = StudioMonoFontFamily,
                                                        fontSize = 8.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.width(44.dp)
                                                    )
                                                    Text(
                                                        text = item.path,
                                                        color = if (item.isPresent) Color.LightGray else StudioOrange,
                                                        fontFamily = StudioMonoFontFamily,
                                                        fontSize = 9.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                if (item.isPresent) {
                                                    IconButton(
                                                        onClick = { onDeleteGradleConfigFileForTest(item.path) }
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.DeleteOutline,
                                                            contentDescription = "Delete ${item.path}",
                                                            tint = Color.Gray,
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (gradleConfigLogs.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Surface(
                                            color = Color.Black,
                                            border = BorderStroke(1.dp, StudioDarkBorder),
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                gradleConfigLogs.takeLast(6).forEach { logLine ->
                                                    Text(
                                                        text = logLine,
                                                        color = if (logLine.contains("missing", true)) StudioOrange else StudioGreenLight,
                                                        fontFamily = StudioMonoFontFamily,
                                                        fontSize = 9.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // 3. SDK API Level Configuration
                            Card(
                                colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
                                border = BorderStroke(1.dp, StudioDarkBorder),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("Target & Compile SDKs", color = Color.White, fontFamily = StudioSansFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Package: $parsedApplicationId",
                                        color = StudioBlueLight,
                                        fontSize = 10.sp,
                                        fontFamily = StudioMonoFontFamily
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))

                                    Text("compileSdk:", color = Color.LightGray, fontFamily = StudioSansFontFamily, fontSize = 11.sp)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(
                                            34 to "API 34 (14)",
                                            35 to "API 35 (15)",
                                            36 to "API 36 (16)"
                                        ).forEach { (sdk, label) ->
                                            val isSelected = compileSdk == sdk
                                            Surface(
                                                color = if (isSelected) StudioBlue else StudioDarkSurface,
                                                border = BorderStroke(1.dp, if (isSelected) StudioBlueLight else StudioDarkBorder),
                                                shape = RoundedCornerShape(6.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 36.dp)
                                                    .clickable {
                                                        compileSdk = sdk
                                                        targetSdk = sdk
                                                    }
                                            ) {
                                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                                                    Text(
                                                        text = label,
                                                        color = if (isSelected) Color.White else Color.Gray,
                                                        fontFamily = StudioSansFontFamily,
                                                        fontSize = 10.sp,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    Text("minSdk:", color = Color.LightGray, fontFamily = StudioSansFontFamily, fontSize = 11.sp)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(
                                            21 to "API 21",
                                            24 to "API 24",
                                            26 to "API 26",
                                            31 to "API 31"
                                        ).forEach { (sdk, label) ->
                                            val isSelected = minSdk == sdk
                                            Surface(
                                                color = if (isSelected) StudioGreen else StudioDarkSurface,
                                                border = BorderStroke(1.dp, if (isSelected) StudioGreen else StudioDarkBorder),
                                                shape = RoundedCornerShape(6.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 36.dp)
                                                    .clickable { minSdk = sdk }
                                            ) {
                                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                                                    Text(
                                                        text = label,
                                                        color = if (isSelected) Color.Black else Color.Gray,
                                                        fontFamily = StudioSansFontFamily,
                                                        fontSize = 10.sp,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Card(
                                colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
                                border = BorderStroke(1.dp, StudioDarkBorder),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("App Versioning", color = Color.White, fontFamily = StudioSansFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = versionName,
                                            onValueChange = { versionName = it },
                                            label = { Text("versionName") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = versionCode,
                                            onValueChange = { versionCode = it },
                                            label = { Text("versionCode") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            Card(
                                colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
                                border = BorderStroke(1.dp, StudioDarkBorder),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("Optimization & Packaging", color = Color.White, fontFamily = StudioSansFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Spacer(modifier = Modifier.height(8.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("R8 Code Minification", color = Color.White, fontFamily = StudioSansFontFamily, fontSize = 11.sp)
                                            Text("Shrinks APK bytecode and obfuscates classes", color = Color.Gray, fontFamily = StudioSansFontFamily, fontSize = 10.sp)
                                        }
                                        Switch(checked = enableMinify, onCheckedChange = { enableMinify = it })
                                    }

                                    HorizontalDivider(color = StudioDarkBorder, thickness = 1.dp, modifier = Modifier.padding(vertical = 6.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("MultiDex Support", color = Color.White, fontFamily = StudioSansFontFamily, fontSize = 11.sp)
                                            Text("Allows >65k method references cleanly", color = Color.Gray, fontFamily = StudioSansFontFamily, fontSize = 10.sp)
                                        }
                                        Switch(checked = enableMultiDex, onCheckedChange = { enableMultiDex = it })
                                    }
                                }
                            }
                        }
                    }
                }
                }
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = StudioDarkBorder)
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (selectedTab == 2) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Cancel", color = Color.Gray, fontFamily = StudioSansFontFamily)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onSaveBuildGradle(generateBuildGradleKts())
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Save to build.gradle.kts", color = Color.White, fontFamily = StudioSansFontFamily, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        TextButton(
                            onClick = { if (!isDownloadingSdk) onDismiss() },
                            enabled = !isDownloadingSdk,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Close", color = Color.LightGray, fontFamily = StudioSansFontFamily)
                        }
                    }
                }
            }
        }
    }

    if (pendingSdkLicense != null) {
        AlertDialog(
            onDismissRequest = onDeclineSdkLicense,
            containerColor = StudioDarkSurface,
            titleContentColor = Color.White,
            textContentColor = Color.LightGray,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Gavel,
                        contentDescription = null,
                        tint = StudioBlueLight,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Android SDK License Agreement",
                        fontFamily = StudioSansFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "License ID: ${pendingSdkLicense.licenseId} • Hash: ${pendingSdkLicense.sha1Hash.take(12)}...",
                        color = StudioGreenLight,
                        fontFamily = StudioMonoFontFamily,
                        fontSize = 10.sp
                    )
                    Text(
                        text = "Accepting this license records its SHA-1 hash in licenses/android-sdk-license before downloading platform-35_r02.zip and build-tools Java libraries from dl.google.com.",
                        color = Color(0xFFD0D7E2),
                        fontFamily = StudioSansFontFamily,
                        fontSize = 11.sp
                    )
                    Surface(
                        color = StudioDarkBg,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, StudioDarkBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 140.dp, max = 260.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(10.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = pendingSdkLicense.licenseText,
                                color = Color(0xFFBCBEC4),
                                fontFamily = StudioMonoFontFamily,
                                fontSize = 10.sp,
                                lineHeight = 14.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onAcceptSdkLicense,
                    colors = ButtonDefaults.buttonColors(containerColor = StudioGreen),
                    modifier = Modifier.testTag("accept_sdk_license_button")
                ) {
                    Text(
                        text = "Accept & Download",
                        color = Color.Black,
                        fontFamily = StudioSansFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDeclineSdkLicense,
                    modifier = Modifier.testTag("decline_sdk_license_button")
                ) {
                    Text("Decline", color = Color.LightGray, fontFamily = StudioSansFontFamily)
                }
            }
        )
    }
}

@Composable
private fun SdkImporterFilesChecklist(
    verifyPack: SdkImporterPackVerifyStatus,
    onDeleteFileForTest: (String) -> Unit
) {
    Spacer(modifier = Modifier.height(6.dp))
    val allEntries = (verifyPack.presentFiles.map { it to true } + verifyPack.missingFiles.map { it to false })
        .sortedBy { it.first }
    allEntries.forEach { (relPath, present) ->
        val isExtrasFile = relPath.startsWith("extras/")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Text(
                    text = if (present) "OK" else "MISSING",
                    color = if (present) StudioGreenLight else StudioOrange,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = StudioMonoFontFamily,
                    modifier = Modifier.width(42.dp)
                )
                Text(
                    text = relPath,
                    color = if (present) Color.LightGray else StudioOrange,
                    fontSize = 9.sp,
                    fontFamily = StudioMonoFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (present && isExtrasFile) {
                IconButton(
                    onClick = { onDeleteFileForTest(relPath) }
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Remove $relPath",
                        tint = Color.Gray,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SdkComponentCard(
    component: SdkComponentStatus,
    showFileList: Boolean,
    onDeleteFileForTest: (String) -> Unit
) {
    val color = when {
        component.isComplete -> StudioGreen
        component.isPartiallyPresent -> StudioOrange
        else -> Color.Gray
    }
    val totalCount = component.spec.requiredRelativeFiles.size
    val presentCount = component.installedFiles.size

    Card(
        colors = CardDefaults.cardColors(containerColor = StudioDarkPanelBg),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (component.isPartiallyPresent) StudioOrange.copy(alpha = 0.6f) else StudioDarkBorder, RoundedCornerShape(8.dp))
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = when {
                            component.isComplete -> Icons.Default.CheckCircle
                            component.isPartiallyPresent -> Icons.Default.Warning
                            else -> Icons.Default.RadioButtonUnchecked
                        },
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = component.spec.id.displayName,
                            color = Color.White,
                            fontFamily = StudioSansFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        )
                        Text(
                            text = component.spec.id.description,
                            color = Color.Gray,
                            fontFamily = StudioSansFontFamily,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(color.copy(alpha = 0.16f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = when {
                            component.isComplete -> "READY ($presentCount/$totalCount)"
                            component.isPartiallyPresent -> "MISSING (${component.missingFiles.size})"
                            else -> "~${component.spec.id.approxSizeMb} MB"
                        },
                        color = color,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = StudioMonoFontFamily
                    )
                }
            }

            if (showFileList || component.isPartiallyPresent) {
                Spacer(modifier = Modifier.height(6.dp))
                component.spec.requiredRelativeFiles.forEach { rel ->
                    val isInstalled = rel in component.installedFiles
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isInstalled) "OK" else "MISSING",
                                color = if (isInstalled) StudioGreenLight else StudioOrange,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = StudioMonoFontFamily,
                                modifier = Modifier.width(42.dp)
                            )
                            Text(
                                text = rel,
                                color = if (isInstalled) Color.LightGray else StudioOrange,
                                fontSize = 9.sp,
                                fontFamily = StudioMonoFontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isInstalled) {
                            IconButton(
                                onClick = { onDeleteFileForTest(rel) }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete $rel",
                                    tint = Color.Gray,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
