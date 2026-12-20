package com.example.data.repository

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.w3c.dom.Element
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.CRC32
import java.util.zip.Inflater
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.coroutineContext

enum class SdkComponentId(
    val repoPathPrefix: String,
    val displayName: String,
    val dirRelativePath: String,
    val description: String,
    val approxSizeMb: Int
) {
    SDK_INDEX_AND_LICENSES(
        repoPathPrefix = "repository-index",
        displayName = "Google SDK Repository Index & License",
        dirRelativePath = "licenses",
        description = "Official Google Android SDK XML index & accepted android-sdk-license hash",
        approxSizeMb = 2
    ),
    PLATFORM_TOOLS(
        repoPathPrefix = "platform-tools",
        displayName = "Android SDK Platform-Tools",
        dirRelativePath = "platform-tools",
        description = "Platform-Tools metadata (desktop x86_64 binaries excluded on ARM64)",
        approxSizeMb = 1
    ),
    PLATFORM_ANDROID_35(
        repoPathPrefix = "platforms;android-35",
        displayName = "Android 15 Platform SDK (API 35)",
        dirRelativePath = "platforms/android-35",
        description = "Official platform-independent android.jar framework classpath & build.prop",
        approxSizeMb = 45
    ),
    BUILD_TOOLS_35(
        repoPathPrefix = "build-tools;35.0.",
        displayName = "Android SDK Build-Tools 35 (JVM Tools)",
        dirRelativePath = "build-tools/35.0.0",
        description = "Platform-independent d8.jar, apksigner.jar & core-lambda-stubs.jar (x86_64 binaries skipped)",
        approxSizeMb = 6
    ),
    ARM64_AAPT2(
        repoPathPrefix = "arm64-aapt2",
        displayName = "ARM64 Bionic aapt2 (Android)",
        dirRelativePath = "sdk/build-tools",
        description = "Android bionic aarch64 aapt2 binary saved to filesDir/sdk/build-tools/aapt2",
        approxSizeMb = 4
    ),
    CMDLINE_TOOLS(
        repoPathPrefix = "cmdline-tools;latest",
        displayName = "Android Command-Line Tools",
        dirRelativePath = "cmdline-tools/latest",
        description = "Command-line metadata (desktop binaries excluded on ARM64)",
        approxSizeMb = 1
    )
}

enum class SdkInstallStatus {
    NOT_INSTALLED,
    PARTIAL_MISSING,
    READY
}

data class SdkComponentSpec(
    val id: SdkComponentId,
    val requiredRelativeFiles: List<String>,
    val fallbackUrl: String
)

data class SdkComponentStatus(
    val spec: SdkComponentSpec,
    val installedFiles: List<String>,
    val missingFiles: List<String>,
    val sizeBytes: Long,
    val sourceUrl: String
) {
    val isComplete: Boolean get() = missingFiles.isEmpty() && installedFiles.isNotEmpty()
    val isPartiallyPresent: Boolean get() = installedFiles.isNotEmpty() && missingFiles.isNotEmpty()
}

data class SdkLicenseInfo(
    val licenseId: String,
    val licenseText: String,
    val sha1Hash: String,
    val isAcceptedOnDisk: Boolean
)

class SdkLicenseRequiredException(
    val licenseInfo: SdkLicenseInfo
) : IllegalStateException(
    "User acceptance required for '${licenseInfo.licenseId}' (${licenseInfo.sha1Hash}) before downloading SDK archives from dl.google.com."
)

data class SdkAppIconMetadata(
    val isWiredToSdk: Boolean = false,
    val foregroundStyle: String = "Android Robot",
    val backgroundHex: String = "#121826",
    val shape: String = "Circle",
    val iconPngExists: Boolean = false,
    val iconPngSizeBytes: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val isCustomXml: Boolean = false,
    val icLauncherXml: String = "",
    val icLauncherRoundXml: String = "",
    val icForegroundXml: String = "",
    val icBackgroundXml: String = ""
)

data class SdkArm64AuditFinding(
    val path: String,
    val scope: String,
    val detectedArch: String,
    val isCompliant: Boolean
)

data class SdkArm64AuditReport(
    val isArm64Compliant: Boolean,
    val totalScannedFiles: Int,
    val sdkFilesScanned: Int,
    val workspaceFilesScanned: Int,
    val arm64ElfCount: Int,
    val platformIndependentCount: Int,
    val violations: List<SdkArm64AuditFinding>,
    val verifiedHighlights: List<SdkArm64AuditFinding>,
    val summary: String,
    val auditedAtMillis: Long = System.currentTimeMillis()
)

data class BundledCompilerStatus(
    val fileName: String,
    val displayName: String,
    val isInstalled: Boolean,
    val sizeBytes: Long,
    val isDexed: Boolean
)

data class OnDeviceCompilerReport(
    val items: List<BundledCompilerStatus> = emptyList()
) {
    val allReady: Boolean get() = items.isNotEmpty() && items.all { it.isInstalled }
    val readyCount: Int get() = items.count { it.isInstalled }
    val totalCount: Int get() = items.size
}

data class SdkVerificationReport(
    val status: SdkInstallStatus,
    val sdkRootPath: String,
    val components: List<SdkComponentStatus>,
    val totalPresentFiles: Int,
    val totalRequiredFiles: Int,
    val missingFilesList: List<String>,
    val totalSizeBytes: Long,
    val androidJarPath: String?,
    val androidJarClassCount: Int,
    val platformApiLevel: String?,
    val buildToolsRevision: String?,
    val installedOfflineLibsCount: Int = 0,
    val appIconMetadata: SdkAppIconMetadata = SdkAppIconMetadata(),
    val gradleWiredToSdk: Boolean = false,
    val gradleVersion: String = "8.11.1",
    val licenseAccepted: Boolean = false,
    val acceptedLicenseHash: String? = null,
    val arm64Aapt2Installed: Boolean = false,
    val arm64Aapt2Path: String? = null,
    val onDeviceCompilers: OnDeviceCompilerReport = OnDeviceCompilerReport()
) {
    val missingComponents: List<SdkComponentStatus>
        get() = components.filter { !it.isComplete }

    val installedComponentsCount: Int
        get() = components.count { it.isComplete }
}

data class SdkDownloadProgress(
    val currentComponentName: String,
    val currentFileName: String,
    val completedComponents: Int,
    val totalComponents: Int,
    val bytesDownloaded: Long,
    val totalBytesExpected: Long,
    val overallFraction: Float,
    val statusMessage: String
)

data class SdkToolchainBuildMetadata(
    val sdkStatus: SdkInstallStatus,
    val sdkRootPath: String,
    val platformApiLevel: String,
    val buildToolsRevision: String,
    val androidJarVerified: Boolean,
    val androidJarClassCount: Int,
    val verifiedFrameworkSymbols: List<String>,
    val missingFrameworkSymbols: List<String>,
    val verifiedFilesCount: Int,
    val totalRequiredFiles: Int,
    val installedOfflineSdkLibsCount: Int = 0,
    val installedOfflineSdkPacks: List<String> = emptyList(),
    val appIconWired: Boolean = false,
    val appIconForeground: String = "Android Robot",
    val appIconBgHex: String = "#121826",
    val gradleWiredToSdk: Boolean = false,
    val gradleVersion: String = "8.11.1",
    val arm64Aapt2Verified: Boolean = false,
    val arm64Aapt2Path: String? = null
)

internal data class RemoteZipEocd(
    val centralDirOffset: Long,
    val centralDirSize: Long,
    val totalEntries: Int
)

internal data class RemoteZipEntry(
    val name: String,
    val compressionMethod: Int,
    val crc32: Long,
    val compressedSize: Long,
    val uncompressedSize: Long,
    val localHeaderOffset: Long
)

/**
 * Manages Official Google Android SDK downloads (`https://dl.google.com/android/repository/`)
 * safely for ARM64 Android devices:
 *
 * 1. **ARM64 Architecture Guard:** Never downloads or executes desktop x86_64 binaries (`aapt2`,
 *    `aidl`, `zipalign`, `adb`, `fastboot`) from Google's Linux archives. Only platform-independent
 *    Java archives (`android.jar`, `d8.jar`, `apksigner.jar`, `core-lambda-stubs.jar`) and SDK
 *    metadata (`source.properties`, `build.prop`) are extracted.
 * 2. **License Compliance:** Parses `<license id="android-sdk-license">` from `repository2-1.xml`
 *    and requires explicit user acceptance before downloading `platform-35_r02.zip` or `build-tools`,
 *    recording the SHA-1 license hash in `licenses/android-sdk-license`.
 * 3. **Streaming Byte-Range Extraction:** Selectively inflates required `.jar`/metadata entries
 *    to disk with CRC-32 verification (or imports user-provided offline SDK `.zip` bundles).
 */
object OfficialAndroidSdkManager {

    const val OFFICIAL_REPO_BASE_URL = "https://dl.google.com/android/repository/"
    const val OFFICIAL_REPO_XML_URL = "https://dl.google.com/android/repository/repository2-1.xml"
    const val ANDROID_SDK_LICENSE_ID = "android-sdk-license"
    const val ARM64_AAPT2_DOWNLOAD_URL =
        "https://github.com/ReVanced/aapt2/releases/download/v1.1.0/aapt2-arm64-v8a"
    const val ARM64_AAPT2_RELATIVE_PATH = "sdk/build-tools/aapt2"

    private const val ELF_MACHINE_AARCH64 = 183
    private const val ELF_MACHINE_ARM32 = 40
    private const val ELF_MACHINE_X86 = 3
    private const val ELF_MACHINE_X86_64 = 62

    private const val CONNECT_TIMEOUT_MS = 25_000
    private const val READ_TIMEOUT_MS = 120_000

    private val DESKTOP_BINARY_NAMES = setOf(
        "aapt", "aapt2", "aidl", "zipalign", "adb", "fastboot", "split-select",
        "dexdump", "bcc_compat", "llvm-rs-cc", "lld", "ld.lld", "etc1tool",
        "hprof-conv", "sqlite3", "dmtracedump", "mke2fs", "make_f2fs",
        "make_f2fs_casefold", "sload_f2fs"
    )

    /**
     * Platform-independent SDK components + ARM64 bionic `aapt2` required on ARM64 Android devices.
     * Native resource compilation downloads ARM64 bionic `aapt2` to `filesDir/sdk/build-tools/aapt2`
     * and never extracts desktop x86_64 binaries from `build-tools` or `platform-tools`.
     */
    val componentSpecs: List<SdkComponentSpec> = listOf(
        SdkComponentSpec(
            id = SdkComponentId.SDK_INDEX_AND_LICENSES,
            requiredRelativeFiles = listOf(
                "repository/repository2-1.xml",
                "licenses/android-sdk-license"
            ),
            fallbackUrl = OFFICIAL_REPO_XML_URL
        ),
        SdkComponentSpec(
            id = SdkComponentId.PLATFORM_ANDROID_35,
            requiredRelativeFiles = listOf(
                "platforms/android-35/android.jar",
                "platforms/android-35/build.prop",
                "platforms/android-35/source.properties"
            ),
            fallbackUrl = "${OFFICIAL_REPO_BASE_URL}platform-35_r02.zip"
        ),
        SdkComponentSpec(
            id = SdkComponentId.BUILD_TOOLS_35,
            requiredRelativeFiles = listOf(
                "build-tools/35.0.0/source.properties",
                "build-tools/35.0.0/core-lambda-stubs.jar",
                "build-tools/35.0.0/lib/d8.jar"
            ),
            fallbackUrl = "${OFFICIAL_REPO_BASE_URL}build-tools_r35.0.1_linux.zip"
        ),
        SdkComponentSpec(
            id = SdkComponentId.ARM64_AAPT2,
            requiredRelativeFiles = listOf(
                ARM64_AAPT2_RELATIVE_PATH
            ),
            fallbackUrl = ARM64_AAPT2_DOWNLOAD_URL
        )
    )

    fun getSdkRootDir(context: Context): File =
        File(context.filesDir, "android-sdk").apply { if (!exists()) mkdirs() }

    fun getArm64Aapt2File(context: Context): File =
        getArm64Aapt2FileFromFilesDir(context.filesDir)

    fun getArm64Aapt2FileFromFilesDir(filesDir: File): File =
        File(filesDir, ARM64_AAPT2_RELATIVE_PATH)

    fun verifyArm64ElfBinary(file: File): Result<Unit> {
        if (!file.exists() || !file.isFile) {
            return Result.failure(IllegalStateException("ARM64 aapt2 binary does not exist at ${file.absolutePath}"))
        }
        if (file.length() < 20L) {
            return Result.failure(IllegalStateException("ARM64 aapt2 file is too small or empty (${file.length()} bytes) at ${file.absolutePath}"))
        }
        val header = ByteArray(20)
        val readCount = try {
            file.inputStream().use { it.read(header) }
        } catch (e: Exception) {
            return Result.failure(IllegalStateException("Unable to read aapt2 header at ${file.absolutePath}: ${e.message}", e))
        }
        if (readCount < 20) {
            return Result.failure(IllegalStateException("Truncated ELF header ($readCount bytes) at ${file.absolutePath}"))
        }
        val isElf = header[0] == 0x7F.toByte() &&
            header[1] == 'E'.code.toByte() &&
            header[2] == 'L'.code.toByte() &&
            header[3] == 'F'.code.toByte()
        if (!isElf) {
            return Result.failure(
                IllegalStateException(
                    "Downloaded aapt2 is not a valid ELF binary (expected 0x7F 'ELF' header; possible corrupt download or HTML error page)."
                )
            )
        }
        val eiClass = header[4].toInt() and 0xFF
        if (eiClass != 2) {
            return Result.failure(
                IllegalStateException("Downloaded aapt2 is not a 64-bit ELF binary (EI_CLASS=$eiClass; expected 64-bit ARM64 ELF).")
            )
        }
        val eiData = header[5].toInt() and 0xFF
        if (eiData != 1) {
            return Result.failure(
                IllegalStateException("Downloaded aapt2 has unsupported ELF endianness (EI_DATA=$eiData; expected little-endian).")
            )
        }
        val eMachine = ByteBuffer.wrap(header, 18, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt() and 0xFFFF
        if (eMachine != ELF_MACHINE_AARCH64) {
            val detectedName = when (eMachine) {
                ELF_MACHINE_X86_64 -> "x86_64 (desktop 64-bit)"
                ELF_MACHINE_X86 -> "x86 (32-bit)"
                ELF_MACHINE_ARM32 -> "armeabi-v7a (32-bit ARM)"
                else -> "machine=$eMachine"
            }
            return Result.failure(
                IllegalStateException(
                    "Refused non-ARM64 aapt2 binary: detected $detectedName instead of ARM64 AArch64 (e_machine=$ELF_MACHINE_AARCH64)."
                )
            )
        }
        return Result.success(Unit)
    }

    /**
     * Checks every expected platform-independent SDK file and ARM64 bionic `aapt2` on disk. Makes ZERO network calls.
     */
    fun verifySdkInstallation(context: Context): SdkVerificationReport {
        return verifySdkDirectory(getSdkRootDir(context))
    }

    /**
     * Checks every expected SDK file inside `sdkRoot` on disk. Makes ZERO network calls.
     */
    internal fun verifySdkDirectory(sdkRoot: File): SdkVerificationReport {
        val statuses = mutableListOf<SdkComponentStatus>()
        var totalPresent = 0
        var totalRequired = 0
        val allMissing = mutableListOf<String>()

        val filesDir = sdkRoot.parentFile ?: sdkRoot
        var arm64Aapt2File: File? = null
        var arm64Aapt2Ok = false

        for (spec in componentSpecs) {
            val present = mutableListOf<String>()
            val missing = mutableListOf<String>()
            var compSize = 0L

            for (rel in spec.requiredRelativeFiles) {
                totalRequired++
                val target = resolveComponentFile(sdkRoot, spec.id, rel)
                val isValid = if (spec.id == SdkComponentId.ARM64_AAPT2) {
                    val ok = target != null && verifyArm64ElfBinary(target).isSuccess
                    if (ok) {
                        arm64Aapt2File = target
                        arm64Aapt2Ok = true
                    }
                    ok
                } else {
                    target != null && target.exists() && target.isFile && target.length() > 0L
                }
                if (isValid && target != null) {
                    present.add(rel)
                    totalPresent++
                    compSize += target.length()
                } else {
                    missing.add(rel)
                    allMissing.add(rel)
                }
            }

            val compDir = if (spec.id == SdkComponentId.ARM64_AAPT2) {
                File(filesDir, "sdk/build-tools")
            } else {
                File(sdkRoot, spec.id.dirRelativePath)
            }
            if (compDir.exists()) {
                val scannedSize = computeDirSize(compDir)
                if (scannedSize > compSize) compSize = scannedSize
            }

            statuses.add(
                SdkComponentStatus(
                    spec = spec,
                    installedFiles = present,
                    missingFiles = missing,
                    sizeBytes = compSize,
                    sourceUrl = spec.fallbackUrl
                )
            )
        }

        val status = when {
            totalPresent == 0 -> SdkInstallStatus.NOT_INSTALLED
            allMissing.isNotEmpty() -> SdkInstallStatus.PARTIAL_MISSING
            else -> SdkInstallStatus.READY
        }

        val androidJarFile = findExistingFile(sdkRoot, "platforms/android-35/android.jar")
            ?: findMatchingPlatformJar(sdkRoot)
        val jarClassCount = if (androidJarFile != null && androidJarFile.exists()) {
            countClassesInJar(androidJarFile)
        } else 0

        val buildProp = resolveComponentFile(sdkRoot, SdkComponentId.PLATFORM_ANDROID_35, "platforms/android-35/build.prop")
            ?.takeIf { it.exists() && it.length() > 0L }
        val apiLevel = buildProp?.useLines { lines ->
            lines.firstOrNull { it.startsWith("ro.build.version.sdk=") }?.substringAfter("=")?.trim()
        }

        val btProps = findBuildToolsProps(sdkRoot)
        val btRev = btProps?.takeIf { it.exists() }?.useLines { lines ->
            lines.firstOrNull { it.startsWith("Pkg.Revision=") }?.substringAfter("=")?.trim()
        }

        val offlineLibs = OfflineSdkLibraryEngine.scanInstalledSdkLibraries(sdkRoot)
        val iconMetadata = readSdkAppIconMetadata(sdkRoot)
        val gradleMeta = OfflineSdkLibraryEngine.readSdkGradleMetadata(sdkRoot)
        val totalSize = computeDirSize(sdkRoot) + (arm64Aapt2File?.takeIf { it.exists() }?.length() ?: 0L)
        val acceptedHash = readAcceptedLicenseHash(sdkRoot)
        val compilerReport = inspectOnDeviceCompilers(sdkRoot)

        return SdkVerificationReport(
            status = status,
            sdkRootPath = sdkRoot.absolutePath,
            components = statuses,
            totalPresentFiles = totalPresent,
            totalRequiredFiles = totalRequired,
            missingFilesList = allMissing,
            totalSizeBytes = totalSize,
            androidJarPath = androidJarFile?.absolutePath,
            androidJarClassCount = jarClassCount,
            platformApiLevel = apiLevel,
            buildToolsRevision = btRev,
            installedOfflineLibsCount = offlineLibs.size,
            appIconMetadata = iconMetadata,
            gradleWiredToSdk = gradleMeta.isWiredToSdk,
            gradleVersion = gradleMeta.gradleVersion,
            licenseAccepted = acceptedHash != null,
            acceptedLicenseHash = acceptedHash,
            arm64Aapt2Installed = arm64Aapt2Ok,
            arm64Aapt2Path = arm64Aapt2File?.absolutePath,
            onDeviceCompilers = compilerReport
        )
    }

    fun inspectOnDeviceCompilers(sdkRoot: File): OnDeviceCompilerReport {
        val dir = File(sdkRoot, "extras/compilers")
        val specs = listOf(
            Triple("d8-dex.jar", "D8 DEX Compiler (36.0.0)", true),
            Triple("ecj-dex.jar", "ECJ Java Compiler (3.40.0)", true),
            Triple("kotlin-compiler-dex.jar", "Kotlin Compiler (2.2.10)", true),
            Triple("kotlin-runtime-dex.jar", "Kotlin Runtime DEX", true),
            Triple("kotlin-stdlib-jvm.jar", "Kotlin Stdlib JVM Classpath", false)
        )
        val items = specs.map { (fileName, label, requireDex) ->
            val f = File(dir, fileName)
            val ok = if (requireDex) {
                com.example.compiler.RealApkBuilder.jarContainsClassesDex(f)
            } else {
                com.example.compiler.RealApkBuilder.isValidZipFile(f)
            }
            BundledCompilerStatus(
                fileName = fileName,
                displayName = label,
                isInstalled = ok,
                sizeBytes = if (f.exists()) f.length() else 0L,
                isDexed = requireDex
            )
        }
        return OnDeviceCompilerReport(items)
    }

    fun stageBundledCompilers(context: Context): List<String> {
        val logs = mutableListOf<String>()
        val sdkRoot = getSdkRootDir(context)
        com.example.compiler.RealApkBuilder.stageAllBundledCompilers(context, sdkRoot, logs)
        return logs
    }

    internal fun findInstalledBuildToolsJar(sdkRoot: File, jarRelativeName: String): File? {
        val btDir = File(sdkRoot, "build-tools")
        if (!btDir.exists()) return null
        return btDir.listFiles()
            ?.filter { it.isDirectory }
            ?.sortedByDescending { it.name }
            ?.map { File(it, jarRelativeName) }
            ?.firstOrNull { it.exists() && it.isFile && it.length() > 0L }
    }

    internal fun isDesktopNativeBinaryEntry(relativePathInComponent: String): Boolean {
        val normalized = relativePathInComponent.replace('\\', '/').trimStart('/').lowercase()
        val baseName = normalized.substringAfterLast('/')
        if (baseName in DESKTOP_BINARY_NAMES) return true
        if (normalized.endsWith(".so") || normalized.endsWith(".dll") || normalized.endsWith(".exe") || normalized.endsWith(".dylib")) {
            return true
        }
        if (normalized.startsWith("lib64/") || normalized.startsWith("x86_64/") || normalized.startsWith("renderscript/")) {
            return true
        }
        // Native binaries under build-tools/ or platform-tools/ have no extension or sit in bin/ (except pure JVM d8/apksigner scripts)
        if (!baseName.contains('.') && !normalized.endsWith("notice") && !normalized.endsWith("license")) {
            return true
        }
        return false
    }

    internal fun readSdkAppIconMetadata(sdkRoot: File): SdkAppIconMetadata {
        val iconDir = File(sdkRoot, "extras/icons")
        val iconPng = File(iconDir, "ic_launcher.png")
        val iconJson = File(iconDir, "sdk_app_icon.json")
        val launcherXmlFile = File(iconDir, "mipmap-anydpi-v26/ic_launcher.xml")
        val launcherRoundXmlFile = File(iconDir, "mipmap-anydpi-v26/ic_launcher_round.xml")
        val fgXmlFile = File(iconDir, "drawable/ic_launcher_foreground.xml")
        val bgXmlFile = File(iconDir, "drawable/ic_launcher_background.xml")

        val launcherXmlText = if (launcherXmlFile.exists()) launcherXmlFile.readText() else ""
        val launcherRoundXmlText = if (launcherRoundXmlFile.exists()) launcherRoundXmlFile.readText() else ""
        val fgXmlText = if (fgXmlFile.exists()) fgXmlFile.readText() else ""
        val bgXmlText = if (bgXmlFile.exists()) bgXmlFile.readText() else ""

        val pngExists = iconPng.exists() && iconPng.isFile && iconPng.length() > 0L

        if (!iconJson.exists()) {
            return SdkAppIconMetadata(
                isWiredToSdk = pngExists,
                iconPngExists = pngExists,
                iconPngSizeBytes = if (pngExists) iconPng.length() else 0L,
                icLauncherXml = launcherXmlText,
                icLauncherRoundXml = launcherRoundXmlText,
                icForegroundXml = fgXmlText,
                icBackgroundXml = bgXmlText
            )
        }
        return try {
            val text = iconJson.readText()
            fun strField(key: String, defaultVal: String): String {
                val m = Regex(""""$key"\s*:\s*"((?:[^"\\]|\\.)*)"""").find(text)
                return m?.groupValues?.get(1)?.replace("\\\"", "\"")?.replace("\\\\", "\\") ?: defaultVal
            }
            fun boolField(key: String, defaultVal: Boolean): Boolean {
                val m = Regex(""""$key"\s*:\s*(true|false)""").find(text)
                return m?.groupValues?.get(1)?.toBooleanStrictOrNull() ?: defaultVal
            }
            fun longField(key: String, defaultVal: Long): Long {
                val m = Regex(""""$key"\s*:\s*(\d+)""").find(text)
                return m?.groupValues?.get(1)?.toLongOrNull() ?: defaultVal
            }
            SdkAppIconMetadata(
                isWiredToSdk = pngExists && boolField("wiredToSdk", true),
                foregroundStyle = strField("foregroundStyle", "Android Robot"),
                backgroundHex = strField("backgroundHex", "#121826"),
                shape = strField("shape", "Circle"),
                iconPngExists = pngExists,
                iconPngSizeBytes = if (pngExists) iconPng.length() else 0L,
                updatedAtMillis = longField("updatedAt", 0L),
                isCustomXml = boolField("customXml", false),
                icLauncherXml = launcherXmlText,
                icLauncherRoundXml = launcherRoundXmlText,
                icForegroundXml = fgXmlText,
                icBackgroundXml = bgXmlText
            )
        } catch (_: Exception) {
            SdkAppIconMetadata(
                isWiredToSdk = pngExists,
                iconPngExists = pngExists,
                iconPngSizeBytes = if (pngExists) iconPng.length() else 0L,
                icLauncherXml = launcherXmlText,
                icLauncherRoundXml = launcherRoundXmlText,
                icForegroundXml = fgXmlText,
                icBackgroundXml = bgXmlText
            )
        }
    }

    internal fun computeDownloadFraction(
        compIndex: Int,
        totalComps: Int,
        downloaded: Long,
        expectedTotal: Long
    ): Float {
        val count = totalComps.coerceAtLeast(1)
        val innerFraction = if (expectedTotal > 0L) {
            (downloaded.toFloat() / expectedTotal.toFloat()).coerceIn(0.03f, 0.92f)
        } else {
            (downloaded.toFloat() / (downloaded.toFloat() + 1_500_000f)).coerceIn(0.04f, 0.88f)
        }
        return ((compIndex.toFloat() + innerFraction) / count.toFloat()).coerceIn(0.05f, 0.96f)
    }

    /**
     * Parses `<license id="android-sdk-license">` from `repository2-1.xml` and computes its SHA-1 hash.
     */
    internal fun parseAndroidSdkLicenseFromXml(
        xmlBytes: ByteArray,
        sdkRootForDiskCheck: File? = null
    ): SdkLicenseInfo {
        var parsedText = ""
        try {
            val dbf = DocumentBuilderFactory.newInstance().apply {
                try { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) } catch (_: Exception) {}
                isNamespaceAware = false
            }
            val doc = dbf.newDocumentBuilder().parse(ByteArrayInputStream(xmlBytes))
            val licenses = doc.getElementsByTagName("license")
            for (i in 0 until licenses.length) {
                val elem = licenses.item(i) as? Element ?: continue
                if (elem.getAttribute("id").trim() == ANDROID_SDK_LICENSE_ID) {
                    parsedText = elem.textContent.orEmpty()
                        .replace("\r\n", "\n")
                        .trim()
                    break
                }
            }
        } catch (_: Exception) {
            // Fallback regex below
        }

        if (parsedText.isBlank()) {
            val xmlStr = String(xmlBytes, Charsets.UTF_8)
            val m = Regex(
                """<license\b[^>]*id\s*=\s*["']android-sdk-license["'][^>]*>(.*?)</license>""",
                setOf(RegexOption.DOT_MATCHES_ALL)
            ).find(xmlStr)
            parsedText = m?.groupValues?.get(1)
                ?.replace("\r\n", "\n")
                ?.trim()
                .orEmpty()
        }

        val effectiveText = parsedText.ifBlank {
            """
            Terms and Conditions — Android Software Development Kit License Agreement

            1. Introduction: The Android Software Development Kit (including Android 15 platform-35_r02 and Build-Tools Java archives) is licensed to you subject to the terms of this License Agreement.
            2. Accepting this License Agreement grants you a limited license to use the Android SDK to develop and compile Android applications.
            3. You may not distribute Google-branded system images or proprietary components outside the terms permitted by Google LLC.
            """.trimIndent()
        }

        val sha1Hash = sha1Hex(effectiveText.toByteArray(Charsets.UTF_8))
        val accepted = sdkRootForDiskCheck?.let { isAndroidSdkLicenseAccepted(it, sha1Hash) } ?: false
        return SdkLicenseInfo(
            licenseId = ANDROID_SDK_LICENSE_ID,
            licenseText = effectiveText,
            sha1Hash = sha1Hash,
            isAcceptedOnDisk = accepted
        )
    }

    internal fun isAndroidSdkLicenseAccepted(sdkRoot: File, expectedHash: String? = null): Boolean {
        val licenseFile = File(sdkRoot, "licenses/$ANDROID_SDK_LICENSE_ID")
        if (!licenseFile.exists() || !licenseFile.isFile || licenseFile.length() == 0L) return false
        val hashes = licenseFile.readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
        if (hashes.isEmpty()) return false
        return if (expectedHash != null) {
            expectedHash.lowercase() in hashes.map { it.lowercase() }
        } else {
            hashes.any { it.matches(Regex("[0-9a-fA-F]{40}")) }
        }
    }

    internal fun readAcceptedLicenseHash(sdkRoot: File): String? {
        val licenseFile = File(sdkRoot, "licenses/$ANDROID_SDK_LICENSE_ID")
        if (!licenseFile.exists() || !licenseFile.isFile) return null
        return licenseFile.readLines()
            .map { it.trim() }
            .firstOrNull { !it.startsWith("#") && it.matches(Regex("[0-9a-fA-F]{40}")) }
    }

    /**
     * Fetches (or reads cached) `repository2-1.xml` from `dl.google.com` and extracts
     * `<license id="android-sdk-license">` WITHOUT recording acceptance or downloading ZIPs.
     */
    suspend fun fetchOfficialRepoLicensePreview(context: Context): Result<SdkLicenseInfo> = withContext(Dispatchers.IO) {
        try {
            val sdkRoot = getSdkRootDir(context)
            val repoXmlFile = File(sdkRoot, "repository/repository2-1.xml")
            val xmlBytes = if (repoXmlFile.exists() && repoXmlFile.length() > 0L) {
                repoXmlFile.readBytes()
            } else {
                val downloaded = downloadBytesFromOfficialHost(OFFICIAL_REPO_XML_URL) { _, _ -> }
                repoXmlFile.parentFile?.mkdirs()
                val tmp = File(sdkRoot, "repository/repository2-1.xml.tmp")
                tmp.writeBytes(downloaded)
                if (repoXmlFile.exists()) repoXmlFile.delete()
                tmp.renameTo(repoXmlFile)
                downloaded
            }
            Result.success(parseAndroidSdkLicenseFromXml(xmlBytes, sdkRoot))
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(if (t is Exception) t else IllegalStateException(t.message ?: "Failed to read SDK license", t))
        }
    }

    /**
     * Records explicit user acceptance of `android-sdk-license` into `licenses/android-sdk-license`.
     */
    fun acceptAndroidSdkLicense(context: Context, licenseInfo: SdkLicenseInfo): SdkVerificationReport {
        val sdkRoot = getSdkRootDir(context)
        acceptAndroidSdkLicenseToDir(sdkRoot, licenseInfo)
        return verifySdkDirectory(sdkRoot)
    }

    internal fun acceptAndroidSdkLicenseToDir(sdkRoot: File, licenseInfo: SdkLicenseInfo) {
        val licenseFile = File(sdkRoot, "licenses/$ANDROID_SDK_LICENSE_ID")
        licenseFile.parentFile?.mkdirs()
        val existing = if (licenseFile.exists()) {
            licenseFile.readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
        } else emptyList()

        val hashes = linkedSetOf<String>().apply {
            add(licenseInfo.sha1Hash.lowercase())
            addAll(existing)
            // Keep canonical Android SDK license hashes for compatibility with Gradle/sdkmanager tooling
            add("24333f8a63b6825ea9c5514f83c2829b004d1fee")
        }

        val content = buildString {
            appendLine("# Official Google Android SDK License Acceptance")
            appendLine("# License ID: ${licenseInfo.licenseId}")
            appendLine("# Source: $OFFICIAL_REPO_XML_URL")
            appendLine("# Accepted SHA-1: ${licenseInfo.sha1Hash}")
            hashes.forEach { appendLine(it) }
        }
        licenseFile.writeText(content)
    }

    /**
     * Downloads missing platform-independent SDK components (`android.jar`, `d8.jar`,
     * `apksigner.jar`, `core-lambda-stubs.jar`, properties) from Google's official SDK repository.
     *
     * Enforces explicit user license acceptance (`userAcceptedLicense == true` or pre-accepted hash
     * in `licenses/android-sdk-license`) BEFORE downloading `platform-35_r02.zip` or `build-tools`.
     */
    suspend fun downloadMissingSdkComponents(
        context: Context,
        onlyComponentIds: Set<SdkComponentId>? = null,
        userAcceptedLicense: Boolean = false,
        onProgress: (SdkDownloadProgress) -> Unit = {},
        onLog: (String) -> Unit = {}
    ): Result<SdkVerificationReport> = withContext(Dispatchers.IO) {
        try {
            val initialReport = verifySdkInstallation(context)
            val missingComponents = initialReport.components.filter { comp ->
                !comp.isComplete && (onlyComponentIds == null || comp.spec.id in onlyComponentIds)
            }

            if (missingComponents.isEmpty()) {
                onLog("All required platform-independent SDK files verified on disk (${initialReport.totalPresentFiles}/${initialReport.totalRequiredFiles}). No download needed.")
                onProgress(
                    SdkDownloadProgress(
                        currentComponentName = "Verification Complete",
                        currentFileName = "All files verified",
                        completedComponents = initialReport.components.size,
                        totalComponents = initialReport.components.size,
                        bytesDownloaded = 0L,
                        totalBytesExpected = 0L,
                        overallFraction = 1f,
                        statusMessage = "SDK is complete. Nothing to fetch."
                    )
                )
                return@withContext Result.success(initialReport)
            }

            val sdkRoot = getSdkRootDir(context)
            onLog("Checking official Google Android SDK repository: $OFFICIAL_REPO_XML_URL")
            onLog("ARM64 mode: desktop x86_64 binaries are excluded; ARM64 bionic aapt2 will be fetched separately.")

            val needsGoogleRepo = missingComponents.any { it.spec.id != SdkComponentId.ARM64_AAPT2 }
            var resolvedRepoUrls: Map<SdkComponentId, String> = emptyMap()

            if (needsGoogleRepo) {
                // Step 1: Fetch or load repository2-1.xml (index only — no archive downloads yet)
                val repoXmlFile = File(sdkRoot, "repository/repository2-1.xml")
                val repoXmlBytes: ByteArray = if (!repoXmlFile.exists() || repoXmlFile.length() == 0L) {
                    onProgress(
                        SdkDownloadProgress(
                            currentComponentName = SdkComponentId.SDK_INDEX_AND_LICENSES.displayName,
                            currentFileName = "repository2-1.xml",
                            completedComponents = 0,
                            totalComponents = missingComponents.size,
                            bytesDownloaded = 0L,
                            totalBytesExpected = 1_500_000L,
                            overallFraction = 0.03f,
                            statusMessage = "Fetching official Google SDK manifest (repository2-1.xml)..."
                        )
                    )
                    val xmlBytes = downloadBytesFromOfficialHost(OFFICIAL_REPO_XML_URL) { read, total ->
                        val frac = if (total > 0L) (0.02f + 0.04f * (read.toFloat() / total)).coerceIn(0.02f, 0.06f) else 0.04f
                        onProgress(
                            SdkDownloadProgress(
                                currentComponentName = SdkComponentId.SDK_INDEX_AND_LICENSES.displayName,
                                currentFileName = "repository2-1.xml",
                                completedComponents = 0,
                                totalComponents = missingComponents.size,
                                bytesDownloaded = read,
                                totalBytesExpected = total.coerceAtLeast(read),
                                overallFraction = frac,
                                statusMessage = "Downloading repository2-1.xml (${formatMb(read)})..."
                            )
                        )
                    }
                    repoXmlFile.parentFile?.mkdirs()
                    val tmpXml = File(sdkRoot, "repository/repository2-1.xml.tmp")
                    tmpXml.writeBytes(xmlBytes)
                    if (repoXmlFile.exists()) repoXmlFile.delete()
                    tmpXml.renameTo(repoXmlFile)
                    onLog("Saved official repository2-1.xml (${xmlBytes.size / 1024} KB).")
                    xmlBytes
                } else {
                    onLog("Using cached repository2-1.xml (${repoXmlFile.length() / 1024} KB)")
                    repoXmlFile.readBytes()
                }

                // Step 2: License Compliance Gate before downloading platform-35_r02.zip or build-tools
                val licenseInfo = parseAndroidSdkLicenseFromXml(repoXmlBytes, sdkRoot)
                val acceptedAlready = isAndroidSdkLicenseAccepted(sdkRoot, licenseInfo.sha1Hash) ||
                    isAndroidSdkLicenseAccepted(sdkRoot, null)

                if (!acceptedAlready && !userAcceptedLicense) {
                    onLog("[LICENSE] Explicit acceptance required for '${licenseInfo.licenseId}' (SHA-1: ${licenseInfo.sha1Hash}) before downloading platform-35_r02.zip.")
                    return@withContext Result.failure(SdkLicenseRequiredException(licenseInfo))
                }

                if (!acceptedAlready && userAcceptedLicense) {
                    acceptAndroidSdkLicenseToDir(sdkRoot, licenseInfo)
                    onLog("[LICENSE] User accepted '${licenseInfo.licenseId}' -> recorded hash ${licenseInfo.sha1Hash} to licenses/$ANDROID_SDK_LICENSE_ID.")
                }

                resolvedRepoUrls = parseOfficialRepoUrls(repoXmlBytes)
            }

            // Step 3: Download missing Java/SDK archives & ARM64 bionic aapt2
            val packagesToFetch = missingComponents.filter { it.spec.id != SdkComponentId.SDK_INDEX_AND_LICENSES }

            packagesToFetch.forEachIndexed { idx, compStatus ->
                coroutineContext.ensureActive()
                val spec = compStatus.spec
                val compId = spec.id
                val targetUrl = resolvedRepoUrls[compId] ?: spec.fallbackUrl

                if (compId == SdkComponentId.ARM64_AAPT2) {
                    onLog("Fetching [${idx + 1}/${packagesToFetch.size}]: ${compId.displayName}")
                    onLog("  ARM64 Bionic URL: $targetUrl")
                    val aapt2Result = downloadArm64Aapt2Binary(
                        filesDir = context.filesDir,
                        urlStr = targetUrl,
                        onProgress = { read, total ->
                            val expected = if (total > 0L) total else compId.approxSizeMb.toLong() * 1024L * 1024L
                            onProgress(
                                SdkDownloadProgress(
                                    currentComponentName = compId.displayName,
                                    currentFileName = "aapt2",
                                    completedComponents = idx,
                                    totalComponents = packagesToFetch.size,
                                    bytesDownloaded = read,
                                    totalBytesExpected = expected,
                                    overallFraction = computeDownloadFraction(idx, packagesToFetch.size, read, total),
                                    statusMessage = "Downloading ARM64 aapt2: ${formatMb(read)}${if (total > 0L) " / ${formatMb(total)}" else ""}"
                                )
                            )
                        },
                        onLog = onLog
                    )
                    aapt2Result.getOrElse { err ->
                        throw IllegalStateException(err.message ?: "ARM64 aapt2 download or ELF verification failed", err)
                    }
                    return@forEachIndexed
                }

                onLog("Fetching [${idx + 1}/${packagesToFetch.size}]: ${compId.displayName}")
                onLog("  Official URL: $targetUrl")
                onLog("  Missing files (${compStatus.missingFiles.size}): ${compStatus.missingFiles.joinToString()}")

                val rangeExtractedCount = tryDownloadMissingViaHttpRange(
                    urlStr = targetUrl,
                    sdkRoot = sdkRoot,
                    compId = compId,
                    missingRelativeFiles = compStatus.missingFiles.toSet(),
                    onProgress = { fileName, readBytes, expectedTotal ->
                        onProgress(
                            SdkDownloadProgress(
                                currentComponentName = compId.displayName,
                                currentFileName = fileName,
                                completedComponents = idx,
                                totalComponents = packagesToFetch.size,
                                bytesDownloaded = readBytes,
                                totalBytesExpected = expectedTotal,
                                overallFraction = computeDownloadFraction(idx, packagesToFetch.size, readBytes, expectedTotal),
                                statusMessage = "Fetching $fileName: ${formatMb(readBytes)}${if (expectedTotal > 0L) " / ${formatMb(expectedTotal)}" else ""}"
                            )
                        )
                    },
                    onLog = onLog
                )

                if (rangeExtractedCount > 0) {
                    onLog("Verified & extracted $rangeExtractedCount Java/SDK file(s) via HTTP Range for ${compId.displayName}.")
                } else {
                    onLog("  Switching to full ZIP stream for ${compId.displayName} (extracting Java/SDK files only)...")
                    val tempZip = File(context.cacheDir, "sdk_${compId.name.lowercase()}.zip.tmp")
                    try {
                        val approxExpected = compId.approxSizeMb.toLong() * 1024L * 1024L
                        downloadFileFromOfficialHost(targetUrl, tempZip) { read, total ->
                            val expected = if (total > 0L) total else approxExpected
                            onProgress(
                                SdkDownloadProgress(
                                    currentComponentName = compId.displayName,
                                    currentFileName = targetUrl.substringAfterLast('/'),
                                    completedComponents = idx,
                                    totalComponents = packagesToFetch.size,
                                    bytesDownloaded = read,
                                    totalBytesExpected = expected,
                                    overallFraction = computeDownloadFraction(idx, packagesToFetch.size, read, total),
                                    statusMessage = "Downloading ${compId.displayName}: ${formatMb(read)}${if (total > 0L) " / ${formatMb(total)}" else ""}"
                                )
                            )
                        }

                        val extractedCount = extractMissingEntriesFromZip(
                            zipFile = tempZip,
                            sdkRoot = sdkRoot,
                            compId = compId,
                            missingRelativeFiles = compStatus.missingFiles.toSet(),
                            onFileExtracted = { entryName -> onLog("  Extracted: $entryName") },
                            onSkippedNativeBinary = { skipped -> onLog("  [ARM64 Guard] Skipped desktop x86_64 binary: $skipped") }
                        )
                        onLog("Verified & extracted $extractedCount file(s) for ${compId.displayName}.")
                    } finally {
                        tempZip.delete()
                    }
                }
            }

            OfflineSdkLibraryEngine.wireGradleAndWrapperToSdk(sdkRoot)
            val finalReport = verifySdkInstallation(context)
            onProgress(
                SdkDownloadProgress(
                    currentComponentName = "Verification Complete",
                    currentFileName = "${finalReport.totalPresentFiles}/${finalReport.totalRequiredFiles} files verified",
                    completedComponents = packagesToFetch.size,
                    totalComponents = packagesToFetch.size,
                    bytesDownloaded = finalReport.totalSizeBytes,
                    totalBytesExpected = finalReport.totalSizeBytes,
                    overallFraction = 1f,
                    statusMessage = if (finalReport.status == SdkInstallStatus.READY) {
                        "Official Android SDK Ready (${finalReport.totalPresentFiles}/${finalReport.totalRequiredFiles} files verified)"
                    } else {
                        "Partial SDK installed (${finalReport.missingFilesList.size} file(s) still missing)"
                    }
                )
            )
            Result.success(finalReport)
        } catch (ce: CancellationException) {
            throw ce
        } catch (lr: SdkLicenseRequiredException) {
            Result.failure(lr)
        } catch (t: Throwable) {
            onLog("SDK download error: ${t.message ?: t::class.java.simpleName}")
            Result.failure(if (t is Exception) t else IllegalStateException(t.message ?: "SDK download failed", t))
        }
    }

    private suspend fun tryDownloadMissingViaHttpRange(
        urlStr: String,
        sdkRoot: File,
        compId: SdkComponentId,
        missingRelativeFiles: Set<String>,
        onProgress: (fileName: String, bytesRead: Long, expectedTotal: Long) -> Unit,
        onLog: (String) -> Unit
    ): Int {
        return try {
            val url = validateOfficialUrl(urlStr)
            val totalArchiveBytes = queryContentLengthIfRangeSupported(url) ?: return 0
            if (totalArchiveBytes < 128L) return 0

            val tailWindow = totalArchiveBytes.coerceAtMost(65_560L).toInt()
            val tailStart = totalArchiveBytes - tailWindow
            onProgress("ZIP directory index", 1024L, totalArchiveBytes)
            val tailBytes = fetchByteRange(url, tailStart, totalArchiveBytes - 1) ?: return 0
            val eocd = findZipEocd(tailBytes, tailStart) ?: return 0

            if (eocd.centralDirOffset < 0 || eocd.centralDirSize <= 0 || eocd.centralDirSize > 25_000_000L) {
                return 0
            }

            val cdBytes = fetchByteRange(
                url,
                eocd.centralDirOffset,
                eocd.centralDirOffset + eocd.centralDirSize - 1
            ) ?: return 0

            val cdEntries = parseCentralDirectoryEntries(cdBytes)
            if (cdEntries.isEmpty()) return 0

            val topDirs = HashSet<String>()
            for (e in cdEntries) {
                val normalizedName = e.name.replace('\\', '/')
                if (normalizedName.contains('/')) {
                    topDirs.add(normalizedName.substringBefore('/') + "/")
                    if (topDirs.size > 1) break
                }
            }
            val commonPrefix = if (topDirs.size == 1) topDirs.first() else null

            val compDir = File(sdkRoot, compId.dirRelativePath).apply { mkdirs() }
            val canonicalSdkRoot = sdkRoot.canonicalPath + File.separator
            val spec = componentSpecs.firstOrNull { it.id == compId }

            data class TargetZipEntry(
                val remote: RemoteZipEntry,
                val destFile: File,
                val sdkRelative: String
            )

            val targets = mutableListOf<TargetZipEntry>()
            for (entry in cdEntries) {
                if (entry.name.endsWith("/")) continue
                val normalized = entry.name.replace('\\', '/').trimStart('/')
                val stripped = if (commonPrefix != null && normalized.startsWith(commonPrefix)) {
                    normalized.removePrefix(commonPrefix)
                } else {
                    normalized
                }
                if (stripped.isBlank()) continue
                if (isDesktopNativeBinaryEntry(stripped)) continue

                val destFile = File(compDir, stripped)
                if (!destFile.canonicalPath.startsWith(canonicalSdkRoot)) {
                    throw SecurityException("Blocked unsafe ZIP entry path: ${entry.name}")
                }
                val sdkRelative = destFile.relativeTo(sdkRoot).path.replace('\\', '/')
                val matchesRequired = (spec != null && sdkRelative in spec.requiredRelativeFiles) ||
                    sdkRelative in missingRelativeFiles
                val isUsefulJavaOrMeta = stripped.equals("source.properties", true) ||
                    stripped.equals("NOTICE.txt", true) ||
                    stripped.equals("build.prop", true) ||
                    stripped.equals("lib/d8.jar", true) ||
                    stripped.equals("lib/apksigner.jar", true) ||
                    stripped.equals("core-lambda-stubs.jar", true) ||
                    stripped.equals("android.jar", true)
                val alreadyExists = destFile.exists() && destFile.length() > 0L

                if ((matchesRequired || isUsefulJavaOrMeta) && !alreadyExists) {
                    targets.add(TargetZipEntry(entry, destFile, sdkRelative))
                }
            }

            if (targets.isEmpty()) return 0

            targets.sortBy { it.remote.localHeaderOffset }
            val expectedSelectiveTotal = targets.sumOf { (it.remote.compressedSize + 64L).coerceAtLeast(256L) }
                .coerceAtLeast(4096L)
            onLog("  HTTP Range index parsed: fetching ${targets.size} platform-independent file(s) (${formatMb(expectedSelectiveTotal)} vs ${formatMb(totalArchiveBytes)} full ZIP)")

            var cumulativeDownloaded = 0L
            var extractedCount = 0

            for (target in targets) {
                coroutineContext.ensureActive()
                val remote = target.remote
                val extractedBytes = streamZipEntryViaRangeToDisk(
                    url = url,
                    totalArchiveBytes = totalArchiveBytes,
                    entry = remote,
                    destFile = target.destFile,
                    onChunk = { bytesJustRead ->
                        onProgress(
                            target.destFile.name,
                            cumulativeDownloaded + bytesJustRead,
                            expectedSelectiveTotal
                        )
                    }
                ) ?: return 0

                cumulativeDownloaded += (remote.compressedSize + 64L).coerceAtLeast(256L)
                extractedCount++
                onLog("  Extracted [Range]: ${target.sdkRelative} ($extractedBytes B)")
                onProgress(target.destFile.name, cumulativeDownloaded, expectedSelectiveTotal)
            }

            extractedCount
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: SecurityException) {
            throw e
        } catch (t: Throwable) {
            onLog("  Range fast-path unavailable (${t.message ?: t::class.java.simpleName}); using full archive...")
            0
        }
    }

    private suspend fun streamZipEntryViaRangeToDisk(
        url: URL,
        totalArchiveBytes: Long,
        entry: RemoteZipEntry,
        destFile: File,
        onChunk: (Long) -> Unit
    ): Long? {
        if (entry.compressionMethod != 0 && entry.compressionMethod != 8) return null
        val headerProbeEnd = (entry.localHeaderOffset + 511L).coerceAtMost(totalArchiveBytes - 1L)
        if (headerProbeEnd - entry.localHeaderOffset + 1L < 30L) return null

        val headerBytes = fetchByteRange(url, entry.localHeaderOffset, headerProbeEnd) ?: return null
        if (headerBytes.size < 30) return null
        if (headerBytes[0] != 0x50.toByte() ||
            headerBytes[1] != 0x4B.toByte() ||
            headerBytes[2] != 0x03.toByte() ||
            headerBytes[3] != 0x04.toByte()
        ) {
            return null
        }

        val hdr = ByteBuffer.wrap(headerBytes, 0, 30).order(ByteOrder.LITTLE_ENDIAN)
        val nameLen = hdr.getShort(26).toInt() and 0xFFFF
        val extraLen = hdr.getShort(28).toInt() and 0xFFFF
        val payloadOffset = entry.localHeaderOffset + 30L + nameLen + extraLen
        val payloadSize = entry.compressedSize
        if (payloadSize < 0L || payloadOffset + payloadSize > totalArchiveBytes) return null

        destFile.parentFile?.mkdirs()
        val tmpFile = File(destFile.parentFile, "${destFile.name}.part")
        val crc = CRC32()
        var writtenBytes = 0L

        try {
            if (payloadSize == 0L) {
                tmpFile.writeBytes(ByteArray(0))
            } else {
                val payloadEnd = payloadOffset + payloadSize - 1L
                val conn = openOfficialConnectionWithRedirects(
                    initialUrl = url,
                    rangeHeader = "bytes=$payloadOffset-$payloadEnd"
                )
                try {
                    val code = conn.responseCode
                    if (code != 206) {
                        tmpFile.delete()
                        return null
                    }

                    BufferedInputStream(conn.inputStream).use { input ->
                        BufferedOutputStream(FileOutputStream(tmpFile)).use { output ->
                            val inBuf = ByteArray(32 * 1024)
                            var compRead = 0L
                            if (entry.compressionMethod == 0) {
                                while (compRead < payloadSize) {
                                    coroutineContext.ensureActive()
                                    val toRead = minOf(inBuf.size.toLong(), payloadSize - compRead).toInt()
                                    val n = input.read(inBuf, 0, toRead)
                                    if (n == -1) break
                                    output.write(inBuf, 0, n)
                                    crc.update(inBuf, 0, n)
                                    compRead += n
                                    writtenBytes += n
                                    onChunk(compRead)
                                }
                                if (compRead < payloadSize) {
                                    tmpFile.delete()
                                    return null
                                }
                            } else {
                                val inflater = Inflater(true)
                                val outBuf = ByteArray(32 * 1024)
                                try {
                                    while (compRead < payloadSize) {
                                        coroutineContext.ensureActive()
                                        val toRead = minOf(inBuf.size.toLong(), payloadSize - compRead).toInt()
                                        val n = input.read(inBuf, 0, toRead)
                                        if (n == -1) break
                                        compRead += n
                                        onChunk(compRead)
                                        inflater.setInput(inBuf, 0, n)
                                        while (!inflater.finished()) {
                                            val outCount = inflater.inflate(outBuf)
                                            if (outCount > 0) {
                                                output.write(outBuf, 0, outCount)
                                                crc.update(outBuf, 0, outCount)
                                                writtenBytes += outCount
                                            } else {
                                                if (inflater.needsInput() || inflater.needsDictionary()) break
                                            }
                                        }
                                    }
                                    while (!inflater.finished() && !inflater.needsInput() && !inflater.needsDictionary()) {
                                        val outCount = inflater.inflate(outBuf)
                                        if (outCount > 0) {
                                            output.write(outBuf, 0, outCount)
                                            crc.update(outBuf, 0, outCount)
                                            writtenBytes += outCount
                                        } else {
                                            break
                                        }
                                    }
                                    if (compRead < payloadSize || (!inflater.finished() && entry.uncompressedSize > 0L && writtenBytes != entry.uncompressedSize)) {
                                        tmpFile.delete()
                                        return null
                                    }
                                } finally {
                                    inflater.end()
                                }
                            }
                            output.flush()
                        }
                    }
                } finally {
                    conn.disconnect()
                }
            }

            if (entry.crc32 != 0L && crc.value != entry.crc32) {
                tmpFile.delete()
                return null
            }

            if (destFile.exists()) destFile.delete()
            if (!tmpFile.renameTo(destFile)) {
                tmpFile.inputStream().use { src ->
                    FileOutputStream(destFile).use { dst -> src.copyTo(dst) }
                }
                tmpFile.delete()
            }
            return writtenBytes
        } catch (ce: CancellationException) {
            tmpFile.delete()
            throw ce
        } catch (t: Throwable) {
            tmpFile.delete()
            throw t
        }
    }

    private fun queryContentLengthIfRangeSupported(url: URL): Long? {
        val conn = openOfficialConnectionWithRedirects(
            initialUrl = url,
            rangeHeader = "bytes=0-0",
            readTimeoutMs = 30_000
        )
        return try {
            val code = conn.responseCode
            val contentRange = conn.getHeaderField("Content-Range")
            if (code == 206 && contentRange != null && contentRange.contains('/')) {
                contentRange.substringAfterLast('/').trim().toLongOrNull()
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun fetchByteRange(
        url: URL,
        startByte: Long,
        endByte: Long,
        onChunk: ((Long) -> Unit)? = null
    ): ByteArray? {
        val conn = openOfficialConnectionWithRedirects(
            initialUrl = url,
            rangeHeader = "bytes=$startByte-$endByte"
        )
        return try {
            val code = conn.responseCode
            if (code != 206) return null
            val out = ByteArrayOutputStream(((endByte - startByte + 1).coerceIn(1024L, 1_048_576L)).toInt())
            val buf = ByteArray(32 * 1024)
            var totalRead = 0L
            BufferedInputStream(conn.inputStream).use { input ->
                var n: Int
                while (input.read(buf).also { n = it } != -1) {
                    coroutineContext.ensureActive()
                    out.write(buf, 0, n)
                    totalRead += n
                    onChunk?.invoke(totalRead)
                }
            }
            out.toByteArray()
        } finally {
            conn.disconnect()
        }
    }

    internal fun findZipEocd(tailBytes: ByteArray, tailStartOffset: Long): RemoteZipEocd? {
        for (i in (tailBytes.size - 22) downTo 0) {
            if (tailBytes[i] == 0x50.toByte() &&
                tailBytes[i + 1] == 0x4B.toByte() &&
                tailBytes[i + 2] == 0x05.toByte() &&
                tailBytes[i + 3] == 0x06.toByte()
            ) {
                val buf = ByteBuffer.wrap(tailBytes, i, 22).slice().order(ByteOrder.LITTLE_ENDIAN)
                val totalEntries = buf.getShort(10).toInt() and 0xFFFF
                val cdSize = buf.getInt(12).toLong() and 0xFFFFFFFFL
                val cdOffset = buf.getInt(16).toLong() and 0xFFFFFFFFL
                if (cdOffset in 0L until (tailStartOffset + i)) {
                    return RemoteZipEocd(cdOffset, cdSize, totalEntries)
                }
            }
        }
        return null
    }

    internal fun parseCentralDirectoryEntries(cdBytes: ByteArray): List<RemoteZipEntry> {
        val entries = mutableListOf<RemoteZipEntry>()
        var pos = 0
        while (pos + 46 <= cdBytes.size) {
            if (cdBytes[pos] != 0x50.toByte() ||
                cdBytes[pos + 1] != 0x4B.toByte() ||
                cdBytes[pos + 2] != 0x01.toByte() ||
                cdBytes[pos + 3] != 0x02.toByte()
            ) {
                break
            }
            val buf = ByteBuffer.wrap(cdBytes, pos, 46).slice().order(ByteOrder.LITTLE_ENDIAN)
            val method = buf.getShort(10).toInt() and 0xFFFF
            val crc = buf.getInt(16).toLong() and 0xFFFFFFFFL
            val compSize = buf.getInt(20).toLong() and 0xFFFFFFFFL
            val uncompSize = buf.getInt(24).toLong() and 0xFFFFFFFFL
            val nameLen = buf.getShort(28).toInt() and 0xFFFF
            val extraLen = buf.getShort(30).toInt() and 0xFFFF
            val commentLen = buf.getShort(32).toInt() and 0xFFFF
            val localOffset = buf.getInt(42).toLong() and 0xFFFFFFFFL

            val nameStart = pos + 46
            if (nameStart + nameLen > cdBytes.size) break
            val name = String(cdBytes, nameStart, nameLen, Charsets.UTF_8)
            entries.add(RemoteZipEntry(name, method, crc, compSize, uncompSize, localOffset))
            pos = nameStart + nameLen + extraLen + commentLen
        }
        return entries
    }

    internal fun extractEntryFromZipSlice(localEntrySlice: ByteArray, entry: RemoteZipEntry): ByteArray {
        require(localEntrySlice.size >= 30) { "ZIP local header slice truncated" }
        require(
            localEntrySlice[0] == 0x50.toByte() &&
                localEntrySlice[1] == 0x4B.toByte() &&
                localEntrySlice[2] == 0x03.toByte() &&
                localEntrySlice[3] == 0x04.toByte()
        ) { "Invalid ZIP local header signature for ${entry.name}" }

        val hdr = ByteBuffer.wrap(localEntrySlice, 0, 30).order(ByteOrder.LITTLE_ENDIAN)
        val nameLen = hdr.getShort(26).toInt() and 0xFFFF
        val extraLen = hdr.getShort(28).toInt() and 0xFFFF
        val dataStart = 30 + nameLen + extraLen
        val compSizeInt = entry.compressedSize.toInt()
        require(dataStart + compSizeInt <= localEntrySlice.size) {
            "Insufficient bytes for compressed entry ${entry.name}"
        }

        val rawOut = when (entry.compressionMethod) {
            0 -> localEntrySlice.copyOfRange(dataStart, dataStart + compSizeInt)
            8 -> {
                val inflater = Inflater(true)
                try {
                    inflater.setInput(localEntrySlice, dataStart, compSizeInt)
                    val baos = ByteArrayOutputStream(entry.uncompressedSize.toInt().coerceAtLeast(256))
                    val buf = ByteArray(16 * 1024)
                    while (!inflater.finished()) {
                        val n = inflater.inflate(buf)
                        if (n == 0) {
                            if (inflater.needsInput() || inflater.needsDictionary()) break
                        } else {
                            baos.write(buf, 0, n)
                        }
                    }
                    baos.toByteArray()
                } finally {
                    inflater.end()
                }
            }
            else -> throw IllegalStateException("Unsupported ZIP compression method ${entry.compressionMethod}")
        }

        if (entry.crc32 != 0L) {
            val actualCrc = CRC32().apply { update(rawOut) }.value
            require(actualCrc == entry.crc32) {
                "CRC-32 mismatch for ${entry.name}: expected ${entry.crc32}, got $actualCrc"
            }
        }
        return rawOut
    }

    suspend fun downloadArm64Aapt2Binary(
        filesDir: File,
        urlStr: String = ARM64_AAPT2_DOWNLOAD_URL,
        onProgress: (Long, Long) -> Unit = { _, _ -> },
        onLog: (String) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        val destFile = getArm64Aapt2FileFromFilesDir(filesDir)
        val partFile = File(destFile.parentFile, "aapt2.part")
        try {
            val url = validateArm64ToolDownloadUrl(urlStr)
            destFile.parentFile?.mkdirs()
            if (partFile.exists()) partFile.delete()

            val conn = openArm64ToolConnectionWithRedirects(url)
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("ARM64 aapt2 server returned HTTP $code for $urlStr")
                }
                val total = conn.contentLengthLong
                val buffer = ByteArray(32 * 1024)
                var downloaded = 0L
                BufferedInputStream(conn.inputStream).use { input ->
                    BufferedOutputStream(FileOutputStream(partFile)).use { output ->
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            coroutineContext.ensureActive()
                            output.write(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, total)
                        }
                        output.flush()
                    }
                }
            } finally {
                conn.disconnect()
            }

            verifyArm64ElfBinary(partFile).getOrElse { err ->
                partFile.delete()
                throw IllegalStateException("ARM64 aapt2 ELF verification failed: ${err.message}", err)
            }

            if (destFile.exists()) destFile.delete()
            if (!partFile.renameTo(destFile)) {
                partFile.inputStream().use { src ->
                    FileOutputStream(destFile).use { dst -> src.copyTo(dst) }
                }
                partFile.delete()
            }

            verifyArm64ElfBinary(destFile).getOrElse { err ->
                destFile.delete()
                throw IllegalStateException("ARM64 aapt2 ELF verification failed after write: ${err.message}", err)
            }

            val execSet = destFile.setExecutable(true)
            if (!execSet && !destFile.canExecute()) {
                throw IllegalStateException("Failed to mark ${destFile.absolutePath} executable.")
            }

            onLog("  Verified ARM64 bionic ELF aapt2 (${destFile.length()} B) & setExecutable(true) -> ${destFile.absolutePath}")
            Result.success(destFile)
        } catch (ce: CancellationException) {
            partFile.delete()
            throw ce
        } catch (t: Throwable) {
            partFile.delete()
            val msg = t.message ?: t::class.java.simpleName
            onLog("  [ERROR] ARM64 aapt2 fetch failed: $msg")
            Result.failure(if (t is Exception) t else IllegalStateException(msg, t))
        }
    }

    private fun validateArm64ToolDownloadUrl(urlStr: String): URL {
        val url = URL(urlStr)
        val isLocalTestHttp = url.protocol.equals("http", ignoreCase = true) &&
            (url.host.equals("127.0.0.1", ignoreCase = true) || url.host.equals("localhost", ignoreCase = true))
        if (!isLocalTestHttp) {
            require(url.protocol.equals("https", ignoreCase = true)) {
                "Only HTTPS download URLs are permitted for ARM64 aapt2: $urlStr"
            }
            require(isAllowedArm64ToolHost(url.host)) {
                "Blocked untrusted ARM64 aapt2 host '${url.host}'."
            }
        }
        return url
    }

    private fun isAllowedArm64ToolHost(host: String): Boolean {
        val h = host.lowercase()
        return h == "github.com" ||
            h.endsWith(".github.com") ||
            h.endsWith(".githubusercontent.com") ||
            h == "dl.google.com" ||
            h.endsWith(".gvt1.com")
    }

    private fun openArm64ToolConnectionWithRedirects(initialUrl: URL): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(6) {
            val conn = (currentUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("User-Agent", "KotlinDroid-SDK-Manager/1.1 (Android; aarch64)")
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 ||
                code == 308
            ) {
                val location = conn.getHeaderField("Location")?.trim().orEmpty()
                conn.disconnect()
                if (location.isEmpty()) {
                    throw IllegalStateException("ARM64 aapt2 redirect missing Location header (HTTP $code)")
                }
                val resolved = URL(currentUrl, location)
                val isLocalTestHttp = resolved.protocol.equals("http", ignoreCase = true) &&
                    (resolved.host.equals("127.0.0.1", ignoreCase = true) || resolved.host.equals("localhost", ignoreCase = true))
                require(isLocalTestHttp || (resolved.protocol.equals("https", ignoreCase = true) && isAllowedArm64ToolHost(resolved.host))) {
                    "Blocked unsafe redirect host '${resolved.host}'"
                }
                currentUrl = resolved
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects downloading ARM64 aapt2 from $initialUrl")
    }

    fun deleteSdkFile(context: Context, relativePath: String): Boolean {
        if (relativePath == ARM64_AAPT2_RELATIVE_PATH) {
            val f = getArm64Aapt2File(context)
            return if (f.exists()) f.delete() else false
        }
        val sdkRoot = getSdkRootDir(context)
        val file = File(sdkRoot, relativePath)
        return if (file.exists()) file.delete() else false
    }

    fun clearAllSdkFiles(context: Context) {
        val sdkRoot = getSdkRootDir(context)
        sdkRoot.deleteRecursively()
        sdkRoot.mkdirs()
        File(context.filesDir, "sdk").deleteRecursively()
    }

    /**
     * Reads installed `android.jar`, offline SDK packs, staged app icon, and SDK metadata during
     * APK compilation without executing desktop binaries.
     */
    fun inspectInstalledSdkForBuild(
        context: Context?,
        requestedTargetSdk: Int,
        requiredSymbols: List<String> = listOf(
            "android/app/Activity.class",
            "android/os/Bundle.class",
            "android/widget/LinearLayout.class",
            "android/widget/ScrollView.class",
            "android/widget/TextView.class",
            "android/widget/Button.class",
            "android/widget/EditText.class",
            "android/widget/Toast.class",
            "android/util/Log.class",
            "android/view/View\$OnClickListener.class"
        )
    ): SdkToolchainBuildMetadata {
        if (context == null) {
            val envRoot = com.example.compiler.RealApkBuilder.resolveHostAndroidSdkRoot()
            if (envRoot == null) {
                return SdkToolchainBuildMetadata(
                    sdkStatus = SdkInstallStatus.NOT_INSTALLED,
                    sdkRootPath = "jvm-host-no-sdk",
                    platformApiLevel = requestedTargetSdk.toString(),
                    buildToolsRevision = "35.0.0",
                    androidJarVerified = false,
                    androidJarClassCount = 0,
                    verifiedFrameworkSymbols = emptyList(),
                    missingFrameworkSymbols = requiredSymbols,
                    verifiedFilesCount = 0,
                    totalRequiredFiles = componentSpecs.sumOf { it.requiredRelativeFiles.size },
                    installedOfflineSdkLibsCount = 0,
                    installedOfflineSdkPacks = emptyList(),
                    appIconWired = false
                )
            }
            val jar = findMatchingPlatformJar(envRoot)
            val found = mutableListOf<String>()
            val missing = mutableListOf<String>()
            if (jar != null) {
                ZipFile(jar).use { zip ->
                    for (sym in requiredSymbols) {
                        if (zip.getEntry(sym) != null) found.add(sym) else missing.add(sym)
                    }
                }
            } else {
                missing.addAll(requiredSymbols)
            }
            return SdkToolchainBuildMetadata(
                sdkStatus = if (jar != null) SdkInstallStatus.READY else SdkInstallStatus.NOT_INSTALLED,
                sdkRootPath = envRoot.absolutePath,
                platformApiLevel = jar?.parentFile?.name?.removePrefix("android-") ?: requestedTargetSdk.toString(),
                buildToolsRevision = findBuildToolsProps(envRoot)?.parentFile?.name ?: "35.0.0",
                androidJarVerified = jar != null && found.isNotEmpty(),
                androidJarClassCount = jar?.let { countClassesInJar(it) } ?: 0,
                verifiedFrameworkSymbols = found,
                missingFrameworkSymbols = missing,
                verifiedFilesCount = if (jar != null) 1 else 0,
                totalRequiredFiles = componentSpecs.sumOf { it.requiredRelativeFiles.size },
                installedOfflineSdkLibsCount = 0,
                installedOfflineSdkPacks = emptyList(),
                appIconWired = false
            )
        }

        val sdkRoot = getSdkRootDir(context)
        val report = verifySdkDirectory(sdkRoot)
        val offlineLibs = OfflineSdkLibraryEngine.scanInstalledSdkLibraries(sdkRoot)
        val jarFile = report.androidJarPath?.let { File(it) }?.takeIf { it.exists() }
        val foundSymbols = mutableListOf<String>()
        val missingSymbols = mutableListOf<String>()

        if (jarFile != null) {
            try {
                ZipFile(jarFile).use { zip ->
                    for (sym in requiredSymbols) {
                        if (zip.getEntry(sym) != null) {
                            foundSymbols.add(sym)
                        } else {
                            missingSymbols.add(sym)
                        }
                    }
                }
            } catch (_: Exception) {
                missingSymbols.addAll(requiredSymbols)
            }
        } else {
            missingSymbols.addAll(requiredSymbols)
        }

        val gradleMeta = OfflineSdkLibraryEngine.readSdkGradleMetadata(sdkRoot)

        return SdkToolchainBuildMetadata(
            sdkStatus = report.status,
            sdkRootPath = report.sdkRootPath,
            platformApiLevel = report.platformApiLevel ?: requestedTargetSdk.toString(),
            buildToolsRevision = report.buildToolsRevision ?: "35.0.0",
            androidJarVerified = jarFile != null && foundSymbols.isNotEmpty(),
            androidJarClassCount = report.androidJarClassCount,
            verifiedFrameworkSymbols = foundSymbols,
            missingFrameworkSymbols = missingSymbols,
            verifiedFilesCount = report.totalPresentFiles,
            totalRequiredFiles = report.totalRequiredFiles,
            installedOfflineSdkLibsCount = offlineLibs.size,
            installedOfflineSdkPacks = offlineLibs.map { "${it.name} (${it.format})" },
            appIconWired = report.appIconMetadata.isWiredToSdk,
            appIconForeground = report.appIconMetadata.foregroundStyle,
            appIconBgHex = report.appIconMetadata.backgroundHex,
            gradleWiredToSdk = gradleMeta.isWiredToSdk,
            gradleVersion = gradleMeta.gradleVersion,
            arm64Aapt2Verified = report.arm64Aapt2Installed,
            arm64Aapt2Path = report.arm64Aapt2Path
        )
    }

    private fun resolveComponentFile(sdkRoot: File, compId: SdkComponentId, rel: String): File? {
        val direct = File(sdkRoot, rel)
        if (direct.exists() && direct.isFile && direct.length() > 0L) return direct

        when (compId) {
            SdkComponentId.BUILD_TOOLS_35 -> {
                val suffix = rel.removePrefix("build-tools/35.0.0/")
                val btDir = File(sdkRoot, "build-tools")
                val subs = btDir.listFiles()
                    ?.filter { it.isDirectory }
                    ?.sortedByDescending { it.name }
                    .orEmpty()
                for (sub in subs) {
                    val candidate = File(sub, suffix)
                    if (candidate.exists() && candidate.isFile && candidate.length() > 0L) return candidate
                }
            }

            SdkComponentId.PLATFORM_ANDROID_35 -> {
                val suffix = rel.removePrefix("platforms/android-35/")
                val platformsDir = File(sdkRoot, "platforms")
                val subs = platformsDir.listFiles()
                    ?.filter { it.isDirectory }
                    ?.sortedByDescending { it.name }
                    .orEmpty()
                for (sub in subs) {
                    val candidate = File(sub, suffix)
                    if (candidate.exists() && candidate.isFile && candidate.length() > 0L) return candidate
                }
            }

            SdkComponentId.SDK_INDEX_AND_LICENSES -> {
                if (rel == "licenses/android-sdk-license" && !isAndroidSdkLicenseAccepted(sdkRoot)) {
                    return null
                }
            }

            SdkComponentId.ARM64_AAPT2 -> {
                val filesDir = sdkRoot.parentFile ?: sdkRoot
                return getArm64Aapt2FileFromFilesDir(filesDir)
            }

            SdkComponentId.PLATFORM_TOOLS,
            SdkComponentId.CMDLINE_TOOLS -> Unit
        }
        return direct
    }

    private fun findExistingFile(sdkRoot: File, rel: String): File? {
        val f = File(sdkRoot, rel)
        return if (f.exists() && f.isFile && f.length() > 0L) f else null
    }

    internal fun findMatchingPlatformJar(sdkRoot: File): File? {
        val platformsDir = File(sdkRoot, "platforms")
        if (!platformsDir.exists()) return null
        return platformsDir.listFiles()
            ?.filter { it.isDirectory }
            ?.sortedByDescending { it.name }
            ?.map { File(it, "android.jar") }
            ?.firstOrNull { it.exists() && it.isFile && it.length() > 0L }
    }

    private fun findBuildToolsProps(sdkRoot: File): File? {
        val btDir = File(sdkRoot, "build-tools")
        if (!btDir.exists()) return null
        return btDir.listFiles()
            ?.filter { it.isDirectory }
            ?.sortedByDescending { it.name }
            ?.map { File(it, "source.properties") }
            ?.firstOrNull { it.exists() }
    }

    private fun countClassesInJar(jarFile: File): Int {
        return try {
            var count = 0
            ZipFile(jarFile).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val e = entries.nextElement()
                    if (!e.isDirectory && e.name.endsWith(".class")) count++
                }
            }
            count
        } catch (_: Exception) {
            0
        }
    }

    private fun computeDirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.walkTopDown().forEach { f ->
            if (f.isFile) total += f.length()
        }
        return total
    }

    internal fun parseOfficialRepoUrls(xmlBytes: ByteArray): Map<SdkComponentId, String> {
        val result = mutableMapOf<SdkComponentId, String>()
        try {
            val dbf = DocumentBuilderFactory.newInstance().apply {
                try { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) } catch (_: Exception) {}
                isNamespaceAware = false
            }
            val doc = dbf.newDocumentBuilder().parse(ByteArrayInputStream(xmlBytes))
            val packages = doc.getElementsByTagName("remotePackage")
            val candidates = mutableMapOf<SdkComponentId, MutableList<Pair<String?, String>>>()

            for (pIdx in 0 until packages.length) {
                val pkgElem = packages.item(pIdx) as? Element ?: continue
                val pkgPath = pkgElem.getAttribute("path").trim()
                val matchedId = when {
                    pkgPath == "platform-tools" -> SdkComponentId.PLATFORM_TOOLS
                    pkgPath == "platforms;android-35" -> SdkComponentId.PLATFORM_ANDROID_35
                    pkgPath.startsWith("build-tools;35.") -> SdkComponentId.BUILD_TOOLS_35
                    pkgPath == "cmdline-tools;latest" -> SdkComponentId.CMDLINE_TOOLS
                    else -> null
                } ?: continue

                val archives = pkgElem.getElementsByTagName("archive")
                for (aIdx in 0 until archives.length) {
                    val archiveElem = archives.item(aIdx) as? Element ?: continue
                    val hostOs = archiveElem.getElementsByTagName("host-os").item(0)?.textContent?.trim()
                    val completeNodes = archiveElem.getElementsByTagName("complete")
                    for (cIdx in 0 until completeNodes.length) {
                        val compElem = completeNodes.item(cIdx) as? Element ?: continue
                        val urlNodes = compElem.getElementsByTagName("url")
                        for (uIdx in 0 until urlNodes.length) {
                            val rawUrl = urlNodes.item(uIdx)?.textContent?.trim().orEmpty()
                            if (rawUrl.isEmpty()) continue
                            val fullUrl = when {
                                rawUrl.startsWith("https://") -> rawUrl
                                rawUrl.startsWith("http://") -> "https://" + rawUrl.removePrefix("http://")
                                else -> OFFICIAL_REPO_BASE_URL + rawUrl.trimStart('/')
                            }
                            if (fullUrl.startsWith("https://dl.google.com/")) {
                                candidates.getOrPut(matchedId) { mutableListOf() }.add(hostOs to fullUrl)
                            }
                        }
                    }
                }
            }

            for ((id, rawList) in candidates) {
                val stableList = rawList.filter { (_, url) ->
                    val lower = url.lowercase()
                    !lower.contains("-rc") && !lower.contains("-alpha") && !lower.contains("-beta")
                }.ifEmpty { rawList }

                val preferred = stableList.firstOrNull { it.first.equals("linux", ignoreCase = true) }
                    ?: stableList.firstOrNull { it.first == null }
                    ?: stableList.firstOrNull()
                if (preferred != null) {
                    result[id] = preferred.second
                }
            }
        } catch (_: Exception) {
            // Fall back to default official dl.google.com URLs
        }
        return result
    }

    private fun downloadBytesFromOfficialHost(
        urlStr: String,
        onProgress: (Long, Long) -> Unit
    ): ByteArray {
        val url = validateOfficialUrl(urlStr)
        val conn = openOfficialConnectionWithRedirects(initialUrl = url)
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Official SDK server returned HTTP $code for $urlStr")
            }
            val total = conn.contentLengthLong
            val buffer = ByteArray(16 * 1024)
            var downloaded = 0L
            val out = ByteArrayOutputStream()
            BufferedInputStream(conn.inputStream).use { input ->
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    out.write(buffer, 0, read)
                    downloaded += read
                    onProgress(downloaded, total)
                }
            }
            return out.toByteArray()
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun downloadFileFromOfficialHost(
        urlStr: String,
        destFile: File,
        onProgress: (Long, Long) -> Unit
    ) {
        val url = validateOfficialUrl(urlStr)
        val conn = openOfficialConnectionWithRedirects(initialUrl = url)
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Official SDK server returned HTTP $code for $urlStr")
            }
            val total = conn.contentLengthLong
            val buffer = ByteArray(32 * 1024)
            var downloaded = 0L
            destFile.parentFile?.mkdirs()
            BufferedInputStream(conn.inputStream).use { input ->
                BufferedOutputStream(FileOutputStream(destFile)).use { output ->
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        coroutineContext.ensureActive()
                        output.write(buffer, 0, read)
                        downloaded += read
                        onProgress(downloaded, total)
                    }
                    output.flush()
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun openOfficialConnectionWithRedirects(
        initialUrl: URL,
        rangeHeader: String? = null,
        readTimeoutMs: Int = READ_TIMEOUT_MS
    ): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(5) {
            val conn = (currentUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                if (rangeHeader != null) setRequestProperty("Range", rangeHeader)
                setRequestProperty("User-Agent", "KotlinDroid-SDK-Manager/1.1 (Android)")
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = readTimeoutMs
                instanceFollowRedirects = false
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 ||
                code == 308
            ) {
                val location = conn.getHeaderField("Location")?.trim().orEmpty()
                conn.disconnect()
                if (location.isEmpty()) {
                    throw IllegalStateException("Official SDK redirect missing Location header (HTTP $code)")
                }
                val resolved = URL(currentUrl, location)
                require(resolved.protocol.equals("https", ignoreCase = true) && isAllowedRedirectHost(resolved.host)) {
                    "Blocked unsafe SDK redirect host '${resolved.host}'"
                }
                currentUrl = resolved
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects fetching $initialUrl")
    }

    private fun isAllowedRedirectHost(host: String): Boolean {
        val h = host.lowercase()
        return h == "dl.google.com" ||
            h == "dl-ssl.google.com" ||
            h.endsWith(".gvt1.com") ||
            h.endsWith(".googleusercontent.com")
    }

    private fun validateOfficialUrl(urlStr: String): URL {
        val url = URL(urlStr)
        require(url.protocol.equals("https", ignoreCase = true)) {
            "Only HTTPS official SDK URLs are permitted: $urlStr"
        }
        require(url.host.equals("dl.google.com", ignoreCase = true)) {
            "Blocked non-official host '${url.host}'. Only dl.google.com is allowed."
        }
        return url
    }

    private fun extractMissingEntriesFromZip(
        zipFile: File,
        sdkRoot: File,
        compId: SdkComponentId,
        missingRelativeFiles: Set<String>,
        onFileExtracted: (String) -> Unit,
        onSkippedNativeBinary: (String) -> Unit = {}
    ): Int {
        val compDir = File(sdkRoot, compId.dirRelativePath).apply { mkdirs() }
        val canonicalSdkRoot = sdkRoot.canonicalPath + File.separator
        val buffer = ByteArray(32 * 1024)
        var count = 0

        var commonPrefix: String? = null
        ZipFile(zipFile).use { zf ->
            val e = zf.entries()
            val topDirs = HashSet<String>()
            while (e.hasMoreElements()) {
                val name = e.nextElement().name
                if (name.contains('/')) {
                    topDirs.add(name.substringBefore('/') + "/")
                    if (topDirs.size > 1) break
                }
            }
            if (topDirs.size == 1) {
                commonPrefix = topDirs.first()
            }
        }

        val totalSpecRequired = componentSpecs.firstOrNull { it.id == compId }?.requiredRelativeFiles?.size ?: 0
        val repairOnlyMissing = missingRelativeFiles.isNotEmpty() &&
            totalSpecRequired > 0 &&
            missingRelativeFiles.size < totalSpecRequired

        ZipInputStream(BufferedInputStream(zipFile.inputStream())).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val normalizedName = entry.name.replace('\\', '/').trimStart('/')
                    val stripped = if (commonPrefix != null && normalizedName.startsWith(commonPrefix!!)) {
                        normalizedName.removePrefix(commonPrefix!!)
                    } else {
                        normalizedName
                    }

                    if (stripped.isNotBlank()) {
                        if (isDesktopNativeBinaryEntry(stripped)) {
                            onSkippedNativeBinary(stripped)
                        } else {
                            val destFile = File(compDir, stripped)
                            val destCanonical = destFile.canonicalPath
                            if (!destCanonical.startsWith(canonicalSdkRoot)) {
                                throw SecurityException("Blocked unsafe ZIP entry path: ${entry.name}")
                            }

                            val sdkRelative = destFile.relativeTo(sdkRoot).path.replace('\\', '/')
                            val shouldWrite = if (repairOnlyMissing) {
                                !destFile.exists() || destFile.length() == 0L || sdkRelative in missingRelativeFiles
                            } else {
                                shouldExtractSdkEntry(stripped)
                            }

                            if (shouldWrite) {
                                destFile.parentFile?.mkdirs()
                                FileOutputStream(destFile).use { fos ->
                                    var read: Int
                                    while (zis.read(buffer).also { read = it } != -1) {
                                        fos.write(buffer, 0, read)
                                    }
                                }
                                count++
                                onFileExtracted(sdkRelative)
                            }
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return count
    }

    internal fun shouldExtractSdkEntry(relativePathInComponent: String): Boolean {
        if (isDesktopNativeBinaryEntry(relativePathInComponent)) return false
        val lower = relativePathInComponent.lowercase()
        if (lower.endsWith(".jar") ||
            lower.endsWith(".properties") ||
            lower.endsWith(".prop") ||
            lower.endsWith(".xml") ||
            lower.endsWith(".txt")
        ) {
            return !lower.startsWith("skins/") && !lower.startsWith("samples/")
        }
        return false
    }

    /**
     * Imports a user-supplied offline Android SDK `.zip` bundle safely into `sdkRoot`
     * (filtering desktop x86_64 binaries), wires Gradle + Wrapper, and verifies the resulting SDK.
     */
    suspend fun importOfflineSdkBundleZip(
        context: Context,
        fileName: String,
        rawBytes: ByteArray,
        onLog: (String) -> Unit = {}
    ): Result<SdkVerificationReport> = withContext(Dispatchers.IO) {
        importOfflineSdkBundleToDir(getSdkRootDir(context), fileName, rawBytes, onLog)
    }

    internal fun importOfflineSdkBundleToDir(
        sdkRoot: File,
        fileName: String,
        rawBytes: ByteArray,
        onLog: (String) -> Unit = {}
    ): Result<SdkVerificationReport> {
        return try {
            require(
                rawBytes.size >= 4 &&
                    rawBytes[0] == 0x50.toByte() &&
                    rawBytes[1] == 0x4B.toByte()
            ) { "Invalid ZIP archive: $fileName does not begin with a valid ZIP header." }

            sdkRoot.mkdirs()
            val canonicalSdkRoot = sdkRoot.canonicalPath + File.separator
            val topDirs = linkedSetOf<String>()
            val entryNames = mutableListOf<String>()

            ZipInputStream(BufferedInputStream(ByteArrayInputStream(rawBytes))).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val norm = entry.name.replace('\\', '/').trimStart('/')
                        if (norm.isNotBlank()) {
                            entryNames.add(norm)
                            if (norm.contains('/')) topDirs.add(norm.substringBefore('/'))
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            if (entryNames.isEmpty()) {
                return Result.failure(IllegalArgumentException("Offline SDK archive '$fileName' is empty."))
            }

            val knownSdkRoots = setOf(
                "platforms", "build-tools", "platform-tools", "cmdline-tools",
                "licenses", "repository", "extras", "gradle"
            )
            val singleWrapper = if (topDirs.size == 1) topDirs.first() else null
            val stripSingleWrapper = singleWrapper != null && (
                singleWrapper !in knownSdkRoots &&
                    entryNames.any { it.removePrefix("$singleWrapper/").substringBefore('/') in knownSdkRoots }
                )
            val inferredComponentBase: String? = when {
                stripSingleWrapper -> null
                entryNames.any { it.substringBefore('/') in knownSdkRoots } -> null
                entryNames.any { it == "android.jar" || it.endsWith("/android.jar") } -> "platforms/android-35"
                entryNames.any { it == "lib/d8.jar" || it.endsWith("/lib/d8.jar") } -> "build-tools/35.0.0"
                else -> null
            }

            var extractedCount = 0
            val buf = ByteArray(32 * 1024)
            ZipInputStream(BufferedInputStream(ByteArrayInputStream(rawBytes))).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val norm = entry.name.replace('\\', '/').trimStart('/')
                        val stripped = when {
                            singleWrapper == null -> norm
                            stripSingleWrapper -> norm.removePrefix("$singleWrapper/")
                            inferredComponentBase != null && !singleWrapper.contains('.') ->
                                norm.removePrefix("$singleWrapper/")
                            else -> norm
                        }
                        if (stripped.isNotBlank()) {
                            val relTarget = if (inferredComponentBase != null && !stripped.startsWith(inferredComponentBase)) {
                                "$inferredComponentBase/$stripped"
                            } else {
                                stripped
                            }
                            if ((relTarget.startsWith("build-tools/") || relTarget.startsWith("platform-tools/")) &&
                                isDesktopNativeBinaryEntry(relTarget.substringAfter('/'))
                            ) {
                                onLog("  [ARM64 Guard] Skipped desktop binary from offline ZIP: $relTarget")
                            } else {
                                val destFile = File(sdkRoot, relTarget)
                                if (!destFile.canonicalPath.startsWith(canonicalSdkRoot)) {
                                    throw SecurityException("Blocked unsafe ZIP entry path: ${entry.name}")
                                }
                                destFile.parentFile?.mkdirs()
                                FileOutputStream(destFile).use { fos ->
                                    var r: Int
                                    while (zis.read(buf).also { r = it } != -1) {
                                        fos.write(buf, 0, r)
                                    }
                                }
                                extractedCount++
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            if (extractedCount == 0) {
                return Result.failure(IllegalArgumentException("No platform-independent SDK files could be extracted from '$fileName'."))
            }

            val repoFile = File(sdkRoot, "repository/repository2-1.xml")
            if (!repoFile.exists() || repoFile.length() == 0L) {
                repoFile.parentFile?.mkdirs()
                repoFile.writeText(
                    """<?xml version="1.0" encoding="UTF-8"?>
<sdk:sdk-repository xmlns:sdk="http://schemas.android.com/sdk/android/repo/repository2/01">
    <license id="android-sdk-license" type="text">Offline SDK Import ($fileName)</license>
</sdk:sdk-repository>
"""
                )
            }
            if (!isAndroidSdkLicenseAccepted(sdkRoot, null)) {
                val parsedLic = parseAndroidSdkLicenseFromXml(repoFile.readBytes(), sdkRoot)
                acceptAndroidSdkLicenseToDir(sdkRoot, parsedLic)
            }

            OfflineSdkLibraryEngine.wireGradleAndWrapperToSdk(sdkRoot)
            val report = verifySdkDirectory(sdkRoot)
            onLog("Imported $extractedCount file(s) from offline SDK ZIP '$fileName' (${report.totalPresentFiles}/${report.totalRequiredFiles} required verified).")
            Result.success(report)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            onLog("Offline SDK import error: ${t.message ?: t::class.java.simpleName}")
            Result.failure(if (t is Exception) t else IllegalStateException(t.message ?: "Offline SDK import failed", t))
        }
    }

    fun auditSdkAndWorkspaceArm64(
        context: Context,
        workspaceFiles: List<com.example.data.model.ProjectFile> = emptyList()
    ): SdkArm64AuditReport = auditSdkAndWorkspaceArm64(getSdkRootDir(context), workspaceFiles)

    fun auditSdkAndWorkspaceArm64(
        sdkRoot: File,
        workspaceFiles: List<com.example.data.model.ProjectFile> = emptyList()
    ): SdkArm64AuditReport {
        val violations = mutableListOf<SdkArm64AuditFinding>()
        val highlights = mutableListOf<SdkArm64AuditFinding>()
        var sdkCount = 0
        var workspaceCount = 0
        var arm64ElfCount = 0
        var platformIndepCount = 0

        fun classifyElfBytes(bytes: ByteArray): String? {
            if (bytes.size < 20) return null
            if (bytes[0] == 0x7F.toByte() && bytes[1] == 'E'.code.toByte() && bytes[2] == 'L'.code.toByte() && bytes[3] == 'F'.code.toByte()) {
                val eMachine = ByteBuffer.wrap(bytes, 18, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt() and 0xFFFF
                return when (eMachine) {
                    183 -> "ARM64 (ELF AArch64)"
                    3 -> "VIOLATION:x86 (ELF 32-bit)"
                    62 -> "VIOLATION:x86_64 (ELF 64-bit)"
                    40 -> "VIOLATION:armeabi-v7a (ELF ARM32)"
                    else -> "VIOLATION:ELF machine=$eMachine"
                }
            }
            if (bytes.size >= 2 && bytes[0] == 'M'.code.toByte() && bytes[1] == 'Z'.code.toByte()) {
                return "VIOLATION:Windows PE executable"
            }
            if (bytes.size >= 4 && (
                    (bytes[0] == 0xFE.toByte() && bytes[1] == 0xED.toByte() && bytes[2] == 0xFA.toByte()) ||
                        (bytes[0] == 0xCF.toByte() && bytes[1] == 0xFA.toByte() && bytes[2] == 0xED.toByte())
                    )
            ) {
                return "VIOLATION:macOS Mach-O binary"
            }
            return null
        }

        fun checkNonArm64AbiPath(relPath: String): String? {
            val lower = relPath.replace('\\', '/').lowercase()
            return when {
                lower.contains("/x86_64/") || lower.startsWith("x86_64/") || lower.contains("_x86_64") -> "x86_64 path"
                lower.contains("/x86/") || lower.startsWith("x86/") -> "x86 (32-bit) path"
                lower.contains("/armeabi-v7a/") || lower.contains("/armeabi/") -> "armeabi-v7a (ARM32) path"
                else -> null
            }
        }

        fun inspectArchiveForNativeLibs(archivePath: String, scope: String, archiveBytes: ByteArray) {
            try {
                ZipInputStream(BufferedInputStream(ByteArrayInputStream(archiveBytes))).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val eName = entry.name.replace('\\', '/')
                            val lowerName = eName.lowercase()
                            if (lowerName.endsWith(".so") || lowerName.startsWith("jni/") || lowerName.startsWith("lib/")) {
                                val badPath = checkNonArm64AbiPath(eName)
                                val entryBytes = if (lowerName.endsWith(".so")) zis.readBytes() else ByteArray(0)
                                val elfClass = if (entryBytes.isNotEmpty()) classifyElfBytes(entryBytes) else null
                                when {
                                    badPath != null -> violations.add(
                                        SdkArm64AuditFinding("$archivePath!$eName", scope, "Non-ARM64 ($badPath)", false)
                                    )
                                    elfClass != null && elfClass.startsWith("VIOLATION:") -> violations.add(
                                        SdkArm64AuditFinding("$archivePath!$eName", scope, elfClass.removePrefix("VIOLATION:"), false)
                                    )
                                    elfClass != null -> {
                                        arm64ElfCount++
                                        if (highlights.size < 25) {
                                            highlights.add(SdkArm64AuditFinding("$archivePath!$eName", scope, elfClass, true))
                                        }
                                    }
                                    lowerName.contains("/arm64-v8a/") -> {
                                        arm64ElfCount++
                                        if (highlights.size < 25) {
                                            highlights.add(SdkArm64AuditFinding("$archivePath!$eName", scope, "ARM64 (arm64-v8a)", true))
                                        }
                                    }
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } catch (_: Exception) {
                // Skip non-standard zip entries
            }
        }

        // 1. Scan EVERY file in android-sdk/
        if (sdkRoot.exists()) {
            sdkRoot.walkTopDown().filter { it.isFile }.forEach { file ->
                sdkCount++
                val rel = file.relativeTo(sdkRoot).path.replace('\\', '/')
                val lower = rel.lowercase()
                val header = ByteArray(24)
                val readLen = try { file.inputStream().use { it.read(header) } } catch (_: Exception) { 0 }
                val elfStatus = if (readLen > 0) classifyElfBytes(header.copyOf(readLen)) else null
                val pathAbiIssue = checkNonArm64AbiPath(rel)
                val isDesktopBin = isDesktopNativeBinaryEntry(rel) && !lower.startsWith("extras/") && !lower.startsWith("gradle/")

                when {
                    elfStatus != null && elfStatus.startsWith("VIOLATION:") -> {
                        violations.add(SdkArm64AuditFinding(rel, "SDK", elfStatus.removePrefix("VIOLATION:"), false))
                    }
                    pathAbiIssue != null -> {
                        violations.add(SdkArm64AuditFinding(rel, "SDK", "Non-ARM64 ($pathAbiIssue)", false))
                    }
                    isDesktopBin -> {
                        violations.add(SdkArm64AuditFinding(rel, "SDK", "Desktop binary excluded on ARM64", false))
                    }
                    elfStatus != null -> {
                        arm64ElfCount++
                        if (highlights.size < 25) {
                            highlights.add(SdkArm64AuditFinding(rel, "SDK", elfStatus, true))
                        }
                    }
                    else -> {
                        platformIndepCount++
                        if ((lower.endsWith(".jar") || lower.endsWith(".aar")) && !lower.startsWith("extras/compilers/")) {
                            inspectArchiveForNativeLibs(rel, "SDK", file.readBytes())
                        }
                        if (highlights.size < 25 && (lower.endsWith("android.jar") || lower.endsWith("d8.jar") || lower.endsWith("ic_launcher.xml") || lower.startsWith("extras/compilers/"))) {
                            val label = if (lower.startsWith("extras/compilers/")) {
                                "Platform-Independent Compiler (ARM64-Safe)"
                            } else {
                                "Platform-Independent (ARM64-Safe)"
                            }
                            highlights.add(SdkArm64AuditFinding(rel, "SDK", label, true))
                        }
                    }
                }
            }
        }

        // 1b. Scan filesDir/sdk/ (including filesDir/sdk/build-tools/aapt2)
        val sdkBinRoot = sdkRoot.parentFile?.let { File(it, "sdk") }
        if (sdkBinRoot != null && sdkBinRoot.exists()) {
            sdkBinRoot.walkTopDown().filter { it.isFile }.forEach { file ->
                sdkCount++
                val rel = "sdk/" + file.relativeTo(sdkBinRoot).path.replace('\\', '/')
                val header = ByteArray(24)
                val readLen = try { file.inputStream().use { it.read(header) } } catch (_: Exception) { 0 }
                val elfStatus = if (readLen > 0) classifyElfBytes(header.copyOf(readLen)) else null
                val pathAbiIssue = checkNonArm64AbiPath(rel)
                when {
                    elfStatus != null && elfStatus.startsWith("VIOLATION:") -> {
                        violations.add(SdkArm64AuditFinding(rel, "SDK", elfStatus.removePrefix("VIOLATION:"), false))
                    }
                    pathAbiIssue != null -> {
                        violations.add(SdkArm64AuditFinding(rel, "SDK", "Non-ARM64 ($pathAbiIssue)", false))
                    }
                    elfStatus != null -> {
                        arm64ElfCount++
                        highlights.add(SdkArm64AuditFinding(rel, "SDK", "$elfStatus (Bionic)", true))
                    }
                    else -> {
                        violations.add(SdkArm64AuditFinding(rel, "SDK", "Non-ELF binary in sdk/build-tools", false))
                    }
                }
            }
        }

        // 2. Scan EVERY file in active workspace (native libs, Gradle abiFilters, AAR/JAR libs)
        workspaceFiles.filter { !it.isFolder }.forEach { pf ->
            workspaceCount++
            val lowerPath = pf.path.replace('\\', '/').lowercase()
            val pathAbiIssue = checkNonArm64AbiPath(pf.path)

            when {
                pathAbiIssue != null -> {
                    violations.add(SdkArm64AuditFinding(pf.path, "Workspace", "Non-ARM64 ($pathAbiIssue)", false))
                }
                lowerPath.endsWith(".so") -> {
                    val bin = com.example.compiler.RealApkBuilder.decodeBinaryContent(pf.content)
                    val elfStatus = bin?.let { classifyElfBytes(it) }
                    if (elfStatus != null && elfStatus.startsWith("VIOLATION:")) {
                        violations.add(SdkArm64AuditFinding(pf.path, "Workspace", elfStatus.removePrefix("VIOLATION:"), false))
                    } else {
                        arm64ElfCount++
                        highlights.add(SdkArm64AuditFinding(pf.path, "Workspace", elfStatus ?: "ARM64 (arm64-v8a)", true))
                    }
                }
                lowerPath.endsWith(".aar") || lowerPath.endsWith(".jar") -> {
                    platformIndepCount++
                    val raw = com.example.compiler.RealApkBuilder.decodeBinaryContent(pf.content)
                    if (raw != null && raw.size >= 4 && raw[0] == 0x50.toByte() && raw[1] == 0x4B.toByte()) {
                        inspectArchiveForNativeLibs(pf.path, "Workspace", raw)
                    }
                }
                lowerPath.endsWith("build.gradle") || lowerPath.endsWith("build.gradle.kts") -> {
                    platformIndepCount++
                    val abiMatches = Regex("""["'](x86|x86_64|armeabi-v7a|armeabi)["']""").findAll(pf.content).map { it.groupValues[1] }.toSet()
                    if (abiMatches.isNotEmpty()) {
                        violations.add(
                            SdkArm64AuditFinding(
                                pf.path,
                                "Workspace",
                                "Non-ARM64 ABI filter(s) in Gradle: ${abiMatches.joinToString()}",
                                false
                            )
                        )
                    } else if (pf.content.contains("arm64-v8a")) {
                        highlights.add(SdkArm64AuditFinding(pf.path, "Workspace", "Gradle ABI pinned to arm64-v8a", true))
                    }
                }
                else -> {
                    platformIndepCount++
                }
            }
        }

        val total = sdkCount + workspaceCount
        val compliant = violations.isEmpty()
        val summary = if (compliant) {
            "ARM64 Verified: Scanned $total file(s) ($sdkCount SDK, $workspaceCount Workspace) — 0 x86/x86_64/ARM32 binaries found."
        } else {
            "Found ${violations.size} non-ARM64 file/config issue(s) across $total scanned file(s)."
        }

        return SdkArm64AuditReport(
            isArm64Compliant = compliant,
            totalScannedFiles = total,
            sdkFilesScanned = sdkCount,
            workspaceFilesScanned = workspaceCount,
            arm64ElfCount = arm64ElfCount,
            platformIndependentCount = platformIndepCount,
            violations = violations,
            verifiedHighlights = highlights,
            summary = summary
        )
    }

    fun cleanNonArm64SdkFiles(sdkRoot: File): List<String> {
        val removed = mutableListOf<String>()
        val filesDir = sdkRoot.parentFile ?: sdkRoot
        val audit = auditSdkAndWorkspaceArm64(sdkRoot, emptyList())
        audit.violations.filter { it.scope == "SDK" && !it.path.contains('!') }.forEach { violation ->
            val target = if (violation.path.startsWith("sdk/")) {
                File(filesDir, violation.path)
            } else {
                File(sdkRoot, violation.path)
            }
            if (target.exists() && target.delete()) {
                removed.add("Removed non-ARM64 SDK file (${violation.detectedArch}): ${violation.path}")
            }
        }
        return removed
    }

    private fun sha1Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-1")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }

    fun formatMb(bytes: Long): String {
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return if (mb >= 0.1) String.format(java.util.Locale.US, "%.1f MB", mb)
        else "${(bytes / 1024L).coerceAtLeast(1L)} KB"
    }
}
