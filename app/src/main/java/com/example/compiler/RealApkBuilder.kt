package com.example.compiler

import android.content.Context
import com.android.apksig.ApkSigner
import com.example.data.model.ModuleType
import com.example.data.model.ProjectFile
import com.example.data.model.ProjectModule
import com.example.data.repository.OfflineLibraryCatalog
import com.example.data.repository.OfficialAndroidSdkManager
import com.example.data.repository.SdkInstallStatus
import com.example.data.repository.SdkToolchainBuildMetadata
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.PrintWriter
import java.io.StringWriter
import java.net.URLClassLoader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import javax.tools.DiagnosticCollector
import javax.tools.JavaFileObject
import javax.tools.ToolProvider

data class ApkEntrySummary(
    val path: String,
    val description: String,
    val sizeBytes: Int
)

class ApkCompilationException(
    val stageName: String,
    message: String,
    val buildLogs: List<String> = emptyList(),
    cause: Throwable? = null
) : IllegalStateException("[$stageName] $message", cause)

data class RealApkBuildResult(
    val apkBytes: ByteArray,
    val spec: CompiledProjectSpec,
    val dexResult: RealDexCompiler.DexCompileResult,
    val dexFiles: List<RealDexCompiler.DexFileArtifact>,
    val entries: List<ApkEntrySummary>,
    val sha256Hex: String,
    val variant: String,
    val enabledModulesCount: Int = 0,
    val sdkMetadata: SdkToolchainBuildMetadata = SdkToolchainBuildMetadata(
        sdkStatus = SdkInstallStatus.NOT_INSTALLED,
        sdkRootPath = "",
        platformApiLevel = "35",
        buildToolsRevision = "35.0.0",
        androidJarVerified = false,
        androidJarClassCount = 0,
        verifiedFrameworkSymbols = emptyList(),
        missingFrameworkSymbols = emptyList(),
        verifiedFilesCount = 0,
        totalRequiredFiles = 0
    ),
    val buildLogs: List<String> = emptyList(),
    val compilationMode: String = "ARM64 On-Device"
) {
    val totalDexClasses: Int get() = dexFiles.sumOf { it.classCount }
    val totalDexMethods: Int get() = dexFiles.sumOf { it.methodCount }
    val totalDexStrings: Int get() = dexFiles.sumOf { it.stringCount }
}

/**
 * Genuine End-to-End Android APK Compilation Pipeline:
 * 1. **Toolchain & Architecture Resolution:** On ARM64 devices (`targetSdk = 28`), resolves
 *    `filesDir/sdk/build-tools/aapt2` (downloaded ARM64 Android bionic binary, verified via ELF
 *    AArch64 header and `setExecutable(true)`), plus platform-independent `android.jar` & `d8.jar`
 *    (never executing desktop x86_64 binaries). Automatically extracts bundled `d8-dex.jar` and
 *    `ecj-dex.jar` from `context.assets` if needed and sets them read-only for Android 14+.
 * 2. **Resource Compilation (`aapt2 compile` & `aapt2 link`):** Compiles `res/` & `.aar` overlays
 *    into genuine binary `AndroidManifest.xml`, `resources.arsc`, compiled resources, and `R.java`,
 *    passing `--extra-packages` extracted from unpacked `.aar` library manifests.
 * 3. **Java / Kotlin Compilation:** Compiles `.kt` via `K2JVMCompiler` (loaded via `PathClassLoader` on ART
 *    using pre-dexed compiler JARs) and `.java` + `R.java` via `ecj` / `javac` against `android.jar`
 *    and `kotlin-stdlib.jar` into JVM `.class` files.
 * 4. **DEX Bytecode Generation (`com.android.tools.r8.D8`):** Converts `.class` files, library
 *    JARs, and `kotlin-stdlib.jar` into spec-compliant `classes.dex` (+ `classes2.dex`, ...) via `d8.jar`.
 * 5. **Packaging, Alignment & V1+V2 Signing (`com.android.apksig.ApkSigner`):** Packages
 *    uncompressed 4-byte aligned `resources.arsc`, DEX files, 4096-byte aligned `.so` libraries, and signs
 *    with both V1 (JAR) and V2 (APK Signature Scheme v2).
 */
object RealApkBuilder {

    const val BASE64_BIN_PREFIX = "BASE64_BIN:"

    const val BUNDLED_COMPILERS_VERSION = "2026.12.d8-36.0.ecj-3.40.kt-2.2.10"
    const val ASSET_D8_DEX = "compilers/d8-dex.jar"
    const val ASSET_ECJ_DEX = "compilers/ecj-dex.jar"
    const val ASSET_KOTLIN_COMPILER_DEX = "compilers/kotlin-compiler-dex.jar"
    const val ASSET_KOTLIN_RUNTIME_DEX = "compilers/kotlin-runtime-dex.jar"
    const val ASSET_KOTLIN_STDLIB_JVM = "compilers/kotlin-stdlib-jvm.jar"
    private const val COMPILERS_VERSION_FILE = ".bundled_compilers_version"

    private const val ELF_MAGIC_0: Byte = 0x7F
    private const val ELF_MAGIC_1: Byte = 'E'.code.toByte()
    private const val ELF_MAGIC_2: Byte = 'L'.code.toByte()
    private const val ELF_MAGIC_3: Byte = 'F'.code.toByte()
    private const val ELF_MACHINE_ARM = 40
    private const val ELF_MACHINE_AARCH64 = 183
    private const val ELF_MACHINE_X86 = 3
    private const val ELF_MACHINE_X86_64 = 62

    private data class ResolvedToolchain(
        val isJvmHostMode: Boolean,
        val aapt2Binary: File,
        val androidJar: File,
        val d8Jar: File,
        val ecjJar: File?,
        val kotlinCompilerDexJars: List<File>,
        val kotlinRuntimeDexJar: File?,
        val kotlinStdlibJvmJar: File?,
        val sdkRootDir: File?
    )

    private data class StagedZipEntry(
        val path: String,
        val data: ByteArray,
        val compress: Boolean,
        val alignBytes: Int = 1,
        val description: String
    )

    private data class Quad(val c: Int, val m: Int, val f: Int, val s: Int)

    fun buildApk(
        context: Context?,
        files: List<ProjectFile>,
        variant: String = "debug",
        iconBackgroundHex: String = "#121826",
        iconForegroundStyle: String = "Android Robot",
        enabledModules: List<ProjectModule> = OfflineLibraryCatalog.buildAllModules().filter { it.isEnabled }
    ): RealApkBuildResult {
        val logs = mutableListOf<String>()
        val isRelease = variant.equals("release", ignoreCase = true)
        val modeLabel = if (context == null) "JVM Host Test Mode" else "ARM64 On-Device Mode"
        logs.add("=== KotlinDroid Real APK Build ($modeLabel | variant=$variant) ===")

        val spec = ProjectCompilerParser.parse(files)
        val rawSdkMeta = OfficialAndroidSdkManager.inspectInstalledSdkForBuild(context, spec.targetSdk)
        val effectiveFg = if (iconForegroundStyle != "Android Robot") iconForegroundStyle else rawSdkMeta.appIconForeground
        val effectiveBg = if (iconBackgroundHex != "#121826") iconBackgroundHex else rawSdkMeta.appIconBgHex
        val hasWorkspaceIconPng = files.any { it.path == "app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" }
        val sdkMeta = rawSdkMeta.copy(
            appIconWired = rawSdkMeta.appIconWired || hasWorkspaceIconPng,
            appIconForeground = effectiveFg,
            appIconBgHex = effectiveBg
        )

        val buildWorkDir = createBuildWorkDir(context)
        try {
            // =========================================================================
            // Stage 0: Resolve Toolchain (ARM64 filesDir/sdk/build-tools/aapt2 vs JVM Host SDK)
            // =========================================================================
            logs.add("[Stage 0/5] Resolving compiler & SDK toolchain ($modeLabel)...")
            val toolchain = resolveToolchain(context, logs)

            val manifestProjectFile = files.find {
                it.path == "app/src/main/AndroidManifest.xml" || it.name == "AndroidManifest.xml"
            } ?: throw ApkCompilationException(
                stageName = "Manifest Verification",
                message = "Missing AndroidManifest.xml in project workspace. Real compilation requires a valid AndroidManifest.xml.",
                buildLogs = logs
            )

            // Extract workspace + SDK .aar/.jar libraries and collect AAR package names
            val aarResDirs = mutableListOf<File>()
            val libraryJars = mutableListOf<File>()
            val nativeSoEntries = mutableListOf<Pair<String, ByteArray>>()
            val aarPackages = mutableListOf<String>()
            unpackProjectLibraries(
                files = files,
                sdkRootDir = toolchain.sdkRootDir,
                workDir = buildWorkDir,
                aarResDirs = aarResDirs,
                libraryJars = libraryJars,
                nativeSoEntries = nativeSoEntries,
                aarPackages = aarPackages,
                logs = logs
            )

            // =========================================================================
            // Stage 1: Resources Compilation (aapt2 compile + aapt2 link with --extra-packages)
            // =========================================================================
            logs.add("[Stage 1/5] Running aapt2 compile & link with ${toolchain.aapt2Binary.name}...")
            val stagedResDir = File(buildWorkDir, "res_staged").apply { mkdirs() }
            val compiledResDir = File(buildWorkDir, "res_compiled").apply { mkdirs() }
            val genJavaDir = File(buildWorkDir, "gen_java").apply { mkdirs() }
            val linkedResourcesApk = File(buildWorkDir, "linked_resources.ap_")

            val stagedManifestFile = File(buildWorkDir, "AndroidManifest.xml").apply {
                writeText(prepareStagedManifest(manifestProjectFile.content, files, spec))
            }

            stageWorkspaceResources(
                files = files,
                stagedResDir = stagedResDir,
                appName = spec.appName,
                iconBgHex = effectiveBg,
                iconFgStyle = effectiveFg,
                logs = logs
            )

            val compiledResZips = mutableListOf<File>()
            val mainResZip = File(compiledResDir, "app_res.flata.zip")
            runAapt2Compile(
                aapt2Binary = toolchain.aapt2Binary,
                resDir = stagedResDir,
                outputZip = mainResZip,
                logs = logs
            )
            compiledResZips.add(mainResZip)

            aarResDirs.forEachIndexed { idx, aarRes ->
                val aarZip = File(compiledResDir, "aar_${idx}_res.flata.zip")
                runAapt2Compile(
                    aapt2Binary = toolchain.aapt2Binary,
                    resDir = aarRes,
                    outputZip = aarZip,
                    logs = logs
                )
                compiledResZips.add(aarZip)
            }

            runAapt2Link(
                aapt2Binary = toolchain.aapt2Binary,
                androidJar = toolchain.androidJar,
                manifestFile = stagedManifestFile,
                genJavaDir = genJavaDir,
                outputApk = linkedResourcesApk,
                compiledResZips = compiledResZips,
                aarPackages = aarPackages,
                spec = spec,
                logs = logs
            )

            // =========================================================================
            // Stage 2: Java / Kotlin Compilation (kotlinc / ecj / javac -> .class)
            // =========================================================================
            logs.add("[Stage 2/5] Compiling Kotlin & Java sources (including generated R.java)...")
            val srcJavaDir = File(buildWorkDir, "src_java").apply { mkdirs() }
            val srcKotlinDir = File(buildWorkDir, "src_kotlin").apply { mkdirs() }
            val classesOutDir = File(buildWorkDir, "classes").apply { mkdirs() }

            val javaSourceFiles = mutableListOf<File>()
            val kotlinSourceFiles = mutableListOf<File>()

            // Include generated R.java from aapt2 link
            genJavaDir.walkTopDown().filter { it.isFile && it.name.endsWith(".java") }.forEach {
                javaSourceFiles.add(it)
            }

            for (pf in files) {
                if (pf.isFolder) continue
                when {
                    pf.name.endsWith(".java", ignoreCase = true) -> {
                        val rel = pf.path.removePrefix("app/src/main/java/").removePrefix("src/main/java/")
                            .trimStart('/')
                        val outF = File(srcJavaDir, rel)
                        outF.parentFile?.mkdirs()
                        outF.writeText(pf.content)
                        javaSourceFiles.add(outF)
                    }
                    pf.name.endsWith(".kt", ignoreCase = true) -> {
                        val rel = pf.path.removePrefix("app/src/main/java/").removePrefix("app/src/main/kotlin/")
                            .removePrefix("src/main/java/").removePrefix("src/main/kotlin/").trimStart('/')
                        val outF = File(srcKotlinDir, rel)
                        outF.parentFile?.mkdirs()
                        outF.writeText(pf.content)
                        kotlinSourceFiles.add(outF)
                    }
                }
            }

            val classpathJars = mutableListOf(toolchain.androidJar).apply {
                addAll(libraryJars)
                toolchain.kotlinStdlibJvmJar?.takeIf { it.exists() }?.let { add(it) }
            }

            if (kotlinSourceFiles.isNotEmpty()) {
                compileKotlinSources(
                    toolchain = toolchain,
                    kotlinFiles = kotlinSourceFiles,
                    javaSourceRoots = listOf(genJavaDir, srcJavaDir),
                    classpath = classpathJars,
                    classesOutDir = classesOutDir,
                    logs = logs
                )
            }

            if (javaSourceFiles.isNotEmpty()) {
                compileJavaSources(
                    toolchain = toolchain,
                    javaFiles = javaSourceFiles,
                    classpath = listOf(classesOutDir) + classpathJars,
                    classesOutDir = classesOutDir,
                    logs = logs
                )
            }

            val compiledClassFiles = classesOutDir.walkTopDown()
                .filter { it.isFile && it.name.endsWith(".class") }
                .toList()
            if (compiledClassFiles.isEmpty()) {
                throw ApkCompilationException(
                    stageName = "Java/Kotlin Compilation",
                    message = "Compilation produced 0 .class files. Ensure the workspace contains valid .java or .kt source files.",
                    buildLogs = logs
                )
            }
            logs.add("  Compiled ${compiledClassFiles.size} JVM .class file(s) -> classes/")

            // =========================================================================
            // Stage 3: Dexing via com.android.tools.r8.D8 (d8.jar)
            // =========================================================================
            logs.add("[Stage 3/5] Running com.android.tools.r8.D8 (${toolchain.d8Jar.name})...")
            val dexOutDir = File(buildWorkDir, "dex_out").apply { mkdirs() }
            val d8ProgramInputs = mutableListOf<File>().apply {
                addAll(compiledClassFiles)
                addAll(libraryJars)
                if (kotlinSourceFiles.isNotEmpty()) {
                    toolchain.kotlinStdlibJvmJar?.takeIf { it.exists() }?.let { add(it) }
                }
            }

            runD8Compiler(
                context = context,
                d8Jar = toolchain.d8Jar,
                androidJar = toolchain.androidJar,
                minSdk = spec.minSdk,
                isRelease = isRelease,
                programInputs = d8ProgramInputs,
                dexOutDir = dexOutDir,
                logs = logs
            )

            val dexArtifacts = mutableListOf<RealDexCompiler.DexFileArtifact>()
            val generatedDexFiles = dexOutDir.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".dex") }
                ?.sortedWith(compareBy<File> { it.name.length }.thenBy { it.name })
                .orEmpty()

            if (generatedDexFiles.isEmpty()) {
                throw ApkCompilationException(
                    stageName = "D8 Dexing",
                    message = "D8 completed without emitting classes.dex.",
                    buildLogs = logs
                )
            }

            generatedDexFiles.forEach { df ->
                val bytes = df.readBytes()
                if (!isValidDexBytes(bytes)) {
                    throw ApkCompilationException(
                        stageName = "D8 Dexing",
                        message = "Emitted ${df.name} failed Dalvik header verification.",
                        buildLogs = logs
                    )
                }
                val (clsCnt, mthCnt, fldCnt, strCnt) = readDexHeaderCounts(bytes)
                dexArtifacts.add(
                    RealDexCompiler.DexFileArtifact(
                        entryName = df.name,
                        dexBytes = bytes,
                        classCount = clsCnt,
                        methodCount = mthCnt,
                        fieldCount = fldCnt,
                        stringCount = strCnt,
                        description = "D8 Compiled DEX (${compiledClassFiles.size} class(es), minApi=${spec.minSdk})"
                    )
                )
                logs.add("  Generated ${df.name}: ${bytes.size} B ($clsCnt classes, $mthCnt methods, $strCnt strings)")
            }

            // Append valid pre-compiled .dex files from workspace libs if provided
            var nextDexNumber = dexArtifacts.size + 1
            files.filter { !it.isFolder && it.name.endsWith(".dex", ignoreCase = true) }
                .sortedBy { it.path }
                .forEach { extraDex ->
                    val decoded = decodeBinaryContent(extraDex.content)
                        ?: throw ApkCompilationException(
                            stageName = "DEX Packaging",
                            message = "Workspace DEX '${extraDex.path}' is not valid Base64 binary DEX.",
                            buildLogs = logs
                        )
                    if (!isValidDexBytes(decoded)) {
                        throw ApkCompilationException(
                            stageName = "DEX Packaging",
                            message = "Workspace DEX '${extraDex.path}' has invalid Dalvik header magic.",
                            buildLogs = logs
                        )
                    }
                    val entryName = "classes$nextDexNumber.dex"
                    nextDexNumber++
                    val (clsCnt, mthCnt, fldCnt, strCnt) = readDexHeaderCounts(decoded)
                    dexArtifacts.add(
                        RealDexCompiler.DexFileArtifact(
                            entryName = entryName,
                            dexBytes = decoded,
                            classCount = clsCnt,
                            methodCount = mthCnt,
                            fieldCount = fldCnt,
                            stringCount = strCnt,
                            description = "Workspace Pre-Compiled DEX (${extraDex.path})"
                        )
                    )
                }

            val primaryDex = dexArtifacts.first()
            val primaryDexResult = RealDexCompiler.DexCompileResult(
                dexBytes = primaryDex.dexBytes,
                classCount = primaryDex.classCount,
                methodCount = primaryDex.methodCount,
                fieldCount = primaryDex.fieldCount,
                stringCount = primaryDex.stringCount
            )

            // =========================================================================
            // Stage 4: Packaging & Alignment (linked_resources.ap_ + DEX + assets + lib/)
            // =========================================================================
            logs.add("[Stage 4/5] Packaging aligned unsigned APK archive...")
            val stagedEntries = mutableListOf<StagedZipEntry>()
            val seenPaths = HashSet<String>()

            // Extract real compiled entries emitted by `aapt2 link` (AndroidManifest.xml, resources.arsc, res/*)
            ZipFile(linkedResourcesApk).use { resZip ->
                val enum = resZip.entries()
                while (enum.hasMoreElements()) {
                    val ze = enum.nextElement()
                    if (ze.isDirectory) continue
                    val data = resZip.getInputStream(ze).use { it.readBytes() }
                    val isStoredResourceTableOrAsset = ze.name == "resources.arsc" ||
                        ze.name.endsWith(".png", true) ||
                        ze.name.endsWith(".webp", true)
                    stagedEntries.add(
                        StagedZipEntry(
                            path = ze.name,
                            data = data,
                            compress = !isStoredResourceTableOrAsset,
                            alignBytes = if (ze.name == "resources.arsc") 4 else 1,
                            description = when (ze.name) {
                                "AndroidManifest.xml" -> "aapt2 Binary Manifest (${spec.applicationId})"
                                "resources.arsc" -> "aapt2 Resource Table (app_name=\"${spec.appName}\")"
                                else -> "aapt2 Compiled Resource"
                            }
                        )
                    )
                    seenPaths.add(ze.name)
                }
            }

            // Add D8-compiled DEX files (uncompressed + 4-byte aligned)
            dexArtifacts.forEach { artifact ->
                stagedEntries.add(
                    StagedZipEntry(
                        path = artifact.entryName,
                        data = artifact.dexBytes,
                        compress = false,
                        alignBytes = 4,
                        description = "D8 Dalvik DEX (${artifact.classCount} classes, ${artifact.methodCount} methods)"
                    )
                )
                seenPaths.add(artifact.entryName)
            }

            // Add valid ARM64 ELF .so libraries (from workspace & unpacked .aar) 4096-byte aligned; filter non-ARM64
            for (pf in files) {
                if (!pf.isFolder && pf.name.endsWith(".so", ignoreCase = true)) {
                    val elfBytes = decodeBinaryContent(pf.content) ?: continue
                    if (isValidElfBinary(elfBytes)) {
                        val normalizedPath = pf.path.replace('\\', '/').lowercase()
                        val isNonArm64Path = normalizedPath.contains("/armeabi-v7a/") ||
                            normalizedPath.startsWith("armeabi-v7a/") ||
                            normalizedPath.contains("/armeabi/") ||
                            normalizedPath.startsWith("armeabi/") ||
                            normalizedPath.contains("/x86_64/") ||
                            normalizedPath.startsWith("x86_64/") ||
                            normalizedPath.contains("/x86/") ||
                            normalizedPath.startsWith("x86/")
                        val machine = if (elfBytes.size >= 20) {
                            ByteBuffer.wrap(elfBytes, 18, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt() and 0xFFFF
                        } else null
                        if (isNonArm64Path || (machine != null && machine != ELF_MACHINE_AARCH64)) {
                            logs.add("  [ARM64 Guard] Skipped non-ARM64 .so library: ${pf.path} (e_machine=$machine)")
                            continue
                        }
                        val libPath = "lib/arm64-v8a/${pf.name}"
                        if (seenPaths.add(libPath)) {
                            stagedEntries.add(
                                StagedZipEntry(
                                    path = libPath,
                                    data = elfBytes,
                                    compress = false,
                                    alignBytes = 4096,
                                    description = "Native ARM64 ELF Library (arm64-v8a)"
                                )
                            )
                        }
                    }
                }
            }
            nativeSoEntries.forEach { (libPath, elfBytes) ->
                if (isValidElfBinary(elfBytes)) {
                    val isNonArm64Path = libPath.contains("/armeabi-v7a/") ||
                        libPath.contains("/armeabi/") ||
                        libPath.contains("/x86_64/") ||
                        libPath.contains("/x86/")
                    val machine = if (elfBytes.size >= 20) {
                        ByteBuffer.wrap(elfBytes, 18, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt() and 0xFFFF
                    } else null
                    if (isNonArm64Path || (machine != null && machine != ELF_MACHINE_AARCH64)) {
                        logs.add("  [ARM64 Guard] Skipped non-ARM64 AAR .so entry: $libPath (e_machine=$machine)")
                    } else if (seenPaths.add(libPath)) {
                        stagedEntries.add(
                            StagedZipEntry(
                                path = libPath,
                                data = elfBytes,
                                compress = false,
                                alignBytes = 4096,
                                description = "AAR Native ARM64 ELF Library"
                            )
                        )
                    }
                }
            }

            // Add metadata & project assets
            val activeModules = enabledModules.filter { it.isEnabled }
            val librariesJson = buildLibrariesManifestJson(activeModules, dexArtifacts)
            if (seenPaths.add("assets/libraries_manifest.json")) {
                stagedEntries.add(
                    StagedZipEntry(
                        path = "assets/libraries_manifest.json",
                        data = librariesJson.toByteArray(Charsets.UTF_8),
                        compress = true,
                        description = "Libraries & DEX Manifest (${activeModules.size} modules)"
                    )
                )
            }

            val sdkReportJson = buildSdkToolchainReportJson(sdkMeta)
            if (seenPaths.add("assets/sdk_toolchain_report.json")) {
                stagedEntries.add(
                    StagedZipEntry(
                        path = "assets/sdk_toolchain_report.json",
                        data = sdkReportJson.toByteArray(Charsets.UTF_8),
                        compress = true,
                        description = "SDK Toolchain Report (API ${sdkMeta.platformApiLevel})"
                    )
                )
            }

            for ((assetPath, assetBytes) in spec.assetEntries) {
                if (seenPaths.add(assetPath)) {
                    stagedEntries.add(
                        StagedZipEntry(
                            path = assetPath,
                            data = assetBytes,
                            compress = true,
                            description = "Bundled Project Asset"
                        )
                    )
                }
            }

            val unsignedApkFile = File(buildWorkDir, "app-unsigned-aligned.apk")
            writeAlignedUnsignedApk(unsignedApkFile, stagedEntries)
            logs.add("  Packaged unsigned aligned APK (${unsignedApkFile.length()} B, ${stagedEntries.size} entries).")

            // =========================================================================
            // Stage 5: V1 + V2 APK Signing via Google apksig (ApkSigner)
            // =========================================================================
            logs.add("[Stage 5/5] Signing APK with com.android.apksig.ApkSigner (V1 JAR + V2 Scheme)...")
            val signedApkFile = File(buildWorkDir, if (isRelease) "app-release.apk" else "app-debug.apk")
            signWithGoogleApkSigner(
                context = context,
                unsignedApk = unsignedApkFile,
                signedApk = signedApkFile,
                minSdk = spec.minSdk,
                isRelease = isRelease,
                logs = logs
            )

            val signedApkBytes = signedApkFile.readBytes()
            val sha256 = MessageDigest.getInstance("SHA-256")
                .digest(signedApkBytes)
                .joinToString("") { "%02x".format(it) }

            val summaries = stagedEntries.map { ApkEntrySummary(it.path, it.description, it.data.size) } +
                ApkEntrySummary(
                    path = "META-INF/CERT.RSA (+ APK Sig Block v2)",
                    description = if (isRelease) "apksig Release RSA-2048 V1+V2" else "apksig Debug RSA-2048 V1+V2",
                    sizeBytes = (signedApkBytes.size - unsignedApkFile.length().toInt()).coerceAtLeast(1024)
                )

            logs.add("=== BUILD SUCCESSFUL: ${signedApkFile.name} (${signedApkBytes.size} B, SHA-256=${sha256.take(12)}...) ===")

            return RealApkBuildResult(
                apkBytes = signedApkBytes,
                spec = spec,
                dexResult = primaryDexResult,
                dexFiles = dexArtifacts,
                entries = summaries,
                sha256Hex = sha256,
                variant = variant,
                enabledModulesCount = activeModules.size,
                sdkMetadata = sdkMeta,
                buildLogs = logs,
                compilationMode = modeLabel
            )
        } catch (ace: ApkCompilationException) {
            throw ace
        } catch (t: Throwable) {
            val errMsg = t.message ?: t::class.java.simpleName
            logs.add("BUILD FAILED: $errMsg")
            throw ApkCompilationException(
                stageName = "APK Build Pipeline",
                message = errMsg,
                buildLogs = logs,
                cause = t
            )
        } finally {
            buildWorkDir.deleteRecursively()
        }
    }

    private fun createBuildWorkDir(context: Context?): File {
        val base = context?.cacheDir ?: File(System.getProperty("java.io.tmpdir") ?: "/tmp")
        return File(base, "kotlindroid_build_${System.nanoTime()}").apply { mkdirs() }
    }

    internal fun jarContainsClassesDex(file: File): Boolean {
        if (!file.exists() || !file.isFile || file.length() == 0L) return false
        return try {
            java.util.zip.ZipFile(file).use { zip ->
                zip.getEntry("classes.dex") != null
            }
        } catch (_: Exception) {
            false
        }
    }

    internal fun isValidZipFile(file: File): Boolean {
        if (!file.exists() || !file.isFile || file.length() == 0L) return false
        return try {
            java.util.zip.ZipFile(file).use { zip ->
                zip.size() > 0
            }
        } catch (_: Exception) {
            false
        }
    }

    internal data class StagedBundledCompilers(
        val d8DexJar: File?,
        val ecjDexJar: File?,
        val kotlinCompilerDexJar: File?,
        val kotlinRuntimeDexJar: File?,
        val kotlinStdlibJvmJar: File?
    )

    internal fun stageAllBundledCompilers(
        context: Context,
        sdkRoot: File,
        logs: MutableList<String> = mutableListOf()
    ): StagedBundledCompilers {
        val targetDir = File(sdkRoot, "extras/compilers").apply { mkdirs() }
        val versionFile = File(targetDir, COMPILERS_VERSION_FILE)
        val versionMatches = versionFile.exists() &&
            runCatching { versionFile.readText().trim() == BUNDLED_COMPILERS_VERSION }.getOrDefault(false)

        val d8 = ensureAssetCompilerStaged(context, sdkRoot, ASSET_D8_DEX, "d8-dex.jar", requireDex = true, forceRefresh = !versionMatches, logs = logs)
        val ecj = ensureAssetCompilerStaged(context, sdkRoot, ASSET_ECJ_DEX, "ecj-dex.jar", requireDex = true, forceRefresh = !versionMatches, logs = logs)
        val ktCompiler = ensureAssetCompilerStaged(context, sdkRoot, ASSET_KOTLIN_COMPILER_DEX, "kotlin-compiler-dex.jar", requireDex = true, forceRefresh = !versionMatches, logs = logs)
        val ktRuntime = ensureAssetCompilerStaged(context, sdkRoot, ASSET_KOTLIN_RUNTIME_DEX, "kotlin-runtime-dex.jar", requireDex = true, forceRefresh = !versionMatches, logs = logs)
        val ktStdlib = ensureAssetCompilerStaged(context, sdkRoot, ASSET_KOTLIN_STDLIB_JVM, "kotlin-stdlib-jvm.jar", requireDex = false, forceRefresh = !versionMatches, logs = logs)

        if (d8 != null && ecj != null && ktCompiler != null && ktRuntime != null && ktStdlib != null && !versionMatches) {
            runCatching { versionFile.writeText(BUNDLED_COMPILERS_VERSION) }
        }
        return StagedBundledCompilers(d8, ecj, ktCompiler, ktRuntime, ktStdlib)
    }

    private fun ensureAssetCompilerStaged(
        context: Context?,
        sdkRoot: File,
        assetName: String,
        targetFileName: String,
        requireDex: Boolean = true,
        forceRefresh: Boolean = false,
        logs: MutableList<String>
    ): File? {
        val targetDir = File(sdkRoot, "extras/compilers").apply { mkdirs() }
        val targetFile = File(targetDir, targetFileName)
        val existingValid = !forceRefresh && if (requireDex) {
            jarContainsClassesDex(targetFile)
        } else {
            isValidZipFile(targetFile)
        }
        if (existingValid) {
            targetFile.setReadOnly()
            return targetFile
        }
        if (context != null) {
            val tempFile = File(targetDir, "$targetFileName.tmp")
            try {
                context.assets.open(assetName).use { input ->
                    FileOutputStream(tempFile).use { output ->
                        input.copyTo(output)
                    }
                }
                val valid = if (requireDex) jarContainsClassesDex(tempFile) else isValidZipFile(tempFile)
                if (valid) {
                    if (targetFile.exists()) {
                        targetFile.setWritable(true)
                        targetFile.delete()
                    }
                    if (!tempFile.renameTo(targetFile)) {
                        tempFile.copyTo(targetFile, overwrite = true)
                        tempFile.delete()
                    }
                    targetFile.setReadOnly()
                    logs.add("  Extracted bundled $assetName -> ${targetFile.absolutePath} (${targetFile.length() / 1024} KB)")
                    return targetFile
                } else {
                    tempFile.delete()
                    logs.add("  [WARN] Bundled asset $assetName failed integrity check.")
                }
            } catch (e: Exception) {
                tempFile.delete()
                logs.add("  [WARN] Failed to extract $assetName: ${e.message}")
            }
        }
        return if (requireDex && jarContainsClassesDex(targetFile)) {
            targetFile.apply { setReadOnly() }
        } else if (!requireDex && isValidZipFile(targetFile)) {
            targetFile.apply { setReadOnly() }
        } else {
            null
        }
    }

    private fun resolveToolchain(context: Context?, logs: MutableList<String>): ResolvedToolchain {
        if (context == null) {
            // JVM Host Test Mode: locate valid host SDK tools via android.sdk.dir, env vars, local.properties, or standard OS SDK locations
            val hostSdkRoot = resolveHostAndroidSdkRoot()
                ?: throw ApkCompilationException(
                    stageName = "Toolchain Resolution (JVM)",
                    message = "Android SDK not found on JVM host (checked android.sdk.dir, ANDROID_SDK_ROOT, ANDROID_HOME, local.properties, and default OS SDK paths). Real compilation requires valid SDK tools (aapt2, d8.jar, android.jar).",
                    buildLogs = logs
                )

            val isWindows = System.getProperty("os.name").orEmpty().contains("win", true)
            val aapt2Name = if (isWindows) "aapt2.exe" else "aapt2"
            val buildToolsDirs = File(hostSdkRoot, "build-tools")
                .listFiles()?.filter { it.isDirectory }?.sortedByDescending { it.name }.orEmpty()
            val buildToolsDir = buildToolsDirs.firstOrNull { dir ->
                val bin = File(dir, aapt2Name)
                val d8 = File(dir, "lib/d8.jar")
                bin.exists() && bin.isFile && (isWindows || bin.canExecute()) && d8.exists() && d8.length() > 0L
            } ?: buildToolsDirs.firstOrNull()
                ?: throw ApkCompilationException(
                    stageName = "Toolchain Resolution (JVM)",
                    message = "No build-tools directory found under ${hostSdkRoot.absolutePath}/build-tools",
                    buildLogs = logs
                )

            val hostAapt2 = File(buildToolsDir, aapt2Name).takeIf {
                it.exists() && it.isFile && (isWindows || it.canExecute())
            } ?: throw ApkCompilationException(
                stageName = "Toolchain Resolution (JVM)",
                message = "Host aapt2 binary missing or not executable at ${buildToolsDir.absolutePath}/$aapt2Name",
                buildLogs = logs
            )

            val hostD8Jar = File(buildToolsDir, "lib/d8.jar").takeIf { it.exists() && it.length() > 0L }
                ?: throw ApkCompilationException(
                    stageName = "Toolchain Resolution (JVM)",
                    message = "Host d8.jar missing at ${buildToolsDir.absolutePath}/lib/d8.jar",
                    buildLogs = logs
                )

            val hostAndroidJar = OfficialAndroidSdkManager.findMatchingPlatformJar(hostSdkRoot)
                ?: throw ApkCompilationException(
                    stageName = "Toolchain Resolution (JVM)",
                    message = "Host android.jar missing under ${hostSdkRoot.absolutePath}/platforms/",
                    buildLogs = logs
                )

            val (kotlincJars, kotlinStdlib) = discoverHostKotlinCompilerJars()
            logs.add("  [JVM Host] aapt2: ${hostAapt2.absolutePath}")
            logs.add("  [JVM Host] android.jar: ${hostAndroidJar.absolutePath}")
            logs.add("  [JVM Host] d8.jar: ${hostD8Jar.absolutePath}")

            return ResolvedToolchain(
                isJvmHostMode = true,
                aapt2Binary = hostAapt2,
                androidJar = hostAndroidJar,
                d8Jar = hostD8Jar,
                ecjJar = findOptionalCompilerJar(hostSdkRoot, "ecj"),
                kotlinCompilerDexJars = kotlincJars,
                kotlinRuntimeDexJar = null,
                kotlinStdlibJvmJar = kotlinStdlib ?: findOptionalCompilerJar(hostSdkRoot, "kotlin-stdlib-jvm"),
                sdkRootDir = hostSdkRoot
            )
        }

        // ARM64 On-Device Mode: NEVER execute desktop x86_64 binaries downloaded from Google build-tools
        val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(context)
        val aapt2Binary = OfficialAndroidSdkManager.getArm64Aapt2File(context)

        if (!aapt2Binary.exists() || !aapt2Binary.isFile || aapt2Binary.length() == 0L) {
            throw ApkCompilationException(
                stageName = "ARM64 Native Toolchain",
                message = "ARM64 bionic aapt2 binary not found at ${aapt2Binary.absolutePath}. " +
                    "Open SDK Manager and tap 'Download Official SDK' to download the ARM64 Android (bionic) aapt2 binary; " +
                    "desktop x86_64 binaries from build-tools are never used.",
                buildLogs = logs
            )
        }

        OfficialAndroidSdkManager.verifyArm64ElfBinary(aapt2Binary).getOrElse { err ->
            throw ApkCompilationException(
                stageName = "ARM64 Native Toolchain",
                message = "Refused executing ${aapt2Binary.absolutePath}: ${err.message}",
                buildLogs = logs,
                cause = err
            )
        }

        val execOk = aapt2Binary.setExecutable(true)
        if (!execOk && !aapt2Binary.canExecute()) {
            throw ApkCompilationException(
                stageName = "ARM64 Native Toolchain",
                message = "Failed to mark ${aapt2Binary.absolutePath} executable (setExecutable(true) returned false). " +
                    "Ensure targetSdk = 28 is configured so Android permits executing binaries from filesDir.",
                buildLogs = logs
            )
        }

        val androidJar = File(sdkRoot, "platforms/android-35/android.jar").takeIf { it.exists() && it.length() > 0L }
            ?: OfficialAndroidSdkManager.findMatchingPlatformJar(sdkRoot)
            ?: throw ApkCompilationException(
                stageName = "SDK Platform Missing",
                message = "Official android.jar not installed in ${sdkRoot.absolutePath}/platforms/. Open SDK Manager and download Official Android SDK first.",
                buildLogs = logs
            )

        // Auto-extract all bundled on-device compilers (D8, ECJ, K2JVMCompiler, Kotlin runtime DEX, Kotlin stdlib JVM)
        val staged = stageAllBundledCompilers(context, sdkRoot, logs)
        val d8Jar = staged.d8DexJar
            ?: findOptionalCompilerJar(sdkRoot, "d8-dex")?.takeIf { jarContainsClassesDex(it) }
            ?: OfficialAndroidSdkManager.findInstalledBuildToolsJar(sdkRoot, "lib/d8.jar")?.takeIf { jarContainsClassesDex(it) }
            ?: throw ApkCompilationException(
                stageName = "SDK Build-Tools Missing",
                message = "Dexed d8-dex.jar not found under ${sdkRoot.absolutePath}/extras/compilers/. Re-open SDK Manager to restore bundled compilers.",
                buildLogs = logs
            )
        d8Jar.setReadOnly()

        val ecjJar = staged.ecjDexJar
            ?: findOptionalCompilerJar(sdkRoot, "ecj")?.takeIf { jarContainsClassesDex(it) }
        ecjJar?.setReadOnly()

        val kotlinCompilerJar = staged.kotlinCompilerDexJar
            ?: findOptionalCompilerJar(sdkRoot, "kotlin-compiler")?.takeIf { jarContainsClassesDex(it) }
        kotlinCompilerJar?.setReadOnly()

        val kotlinRuntimeDexJar = staged.kotlinRuntimeDexJar
            ?: findOptionalCompilerJar(sdkRoot, "kotlin-runtime-dex")?.takeIf { jarContainsClassesDex(it) }
        kotlinRuntimeDexJar?.setReadOnly()

        val kotlinStdlibJvmJar = staged.kotlinStdlibJvmJar
            ?: findOptionalCompilerJar(sdkRoot, "kotlin-stdlib-jvm")?.takeIf { isValidZipFile(it) }
        kotlinStdlibJvmJar?.setReadOnly()

        logs.add("  [ARM64] bionic aapt2 verified (AArch64 ELF, executable): ${aapt2Binary.absolutePath}")
        logs.add("  [ARM64] android.jar: ${androidJar.absolutePath}")
        logs.add("  [ARM64] d8-dex.jar: ${d8Jar.absolutePath}")
        if (ecjJar != null) logs.add("  [ARM64] ecj-dex.jar: ${ecjJar.absolutePath}")
        if (kotlinCompilerJar != null) logs.add("  [ARM64] kotlin-compiler-dex.jar: ${kotlinCompilerJar.absolutePath}")
        if (kotlinRuntimeDexJar != null) logs.add("  [ARM64] kotlin-runtime-dex.jar: ${kotlinRuntimeDexJar.absolutePath}")
        if (kotlinStdlibJvmJar != null) logs.add("  [ARM64] kotlin-stdlib-jvm.jar: ${kotlinStdlibJvmJar.absolutePath}")

        return ResolvedToolchain(
            isJvmHostMode = false,
            aapt2Binary = aapt2Binary,
            androidJar = androidJar,
            d8Jar = d8Jar,
            ecjJar = ecjJar,
            kotlinCompilerDexJars = listOfNotNull(kotlinCompilerJar),
            kotlinRuntimeDexJar = kotlinRuntimeDexJar,
            kotlinStdlibJvmJar = kotlinStdlibJvmJar,
            sdkRootDir = sdkRoot
        )
    }

    private fun findOptionalCompilerJar(sdkRoot: File, namePrefix: String): File? {
        val dirs = listOf(File(sdkRoot, "extras/compilers"), File(sdkRoot, "extras/jar"))
        for (dir in dirs) {
            if (!dir.exists()) continue
            val match = dir.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".jar", true) && it.name.contains(namePrefix, true) }
                ?.sortedByDescending { it.name }
                ?.firstOrNull()
            if (match != null) return match
        }
        return null
    }

    internal fun resolveHostAndroidSdkRoot(): File? {
        val candidates = mutableListOf<String>()
        System.getProperty("android.sdk.dir")?.takeIf { it.isNotBlank() }?.let { candidates.add(it) }
        System.getenv("ANDROID_SDK_ROOT")?.takeIf { it.isNotBlank() }?.let { candidates.add(it) }
        System.getenv("ANDROID_HOME")?.takeIf { it.isNotBlank() }?.let { candidates.add(it) }

        listOf(File("local.properties"), File("../local.properties")).forEach { propsFile ->
            if (propsFile.exists() && propsFile.isFile) {
                runCatching {
                    val props = java.util.Properties()
                    propsFile.reader().use { props.load(it) }
                    props.getProperty("sdk.dir")?.takeIf { it.isNotBlank() }?.let { candidates.add(it) }
                }
            }
        }

        val userHome = System.getProperty("user.home").orEmpty()
        System.getenv("LOCALAPPDATA")?.takeIf { it.isNotBlank() }?.let {
            candidates.add(File(it, "Android/Sdk").absolutePath)
        }
        if (userHome.isNotBlank()) {
            candidates.add(File(userHome, "AppData/Local/Android/Sdk").absolutePath)
            candidates.add(File(userHome, "Library/Android/sdk").absolutePath)
            candidates.add(File(userHome, "Android/Sdk").absolutePath)
        }

        return candidates.asSequence()
            .map { File(it) }
            .firstOrNull { dir -> dir.exists() && dir.isDirectory && File(dir, "platforms").exists() }
            ?: candidates.asSequence().map { File(it) }.firstOrNull { it.exists() && it.isDirectory }
    }

    private fun discoverHostKotlinCompilerJars(): Pair<List<File>, File?> {
        val gradleUserHome = System.getenv("GRADLE_USER_HOME")
            ?.takeIf { it.isNotBlank() }
            ?: "${System.getProperty("user.home")}/.gradle"
        val modulesRoot = File(gradleUserHome, "caches/modules-2/files-2.1")
        if (!modulesRoot.exists()) return emptyList<File>() to null

        fun findCachedJar(group: String, artifact: String, preferredVersion: String): File? {
            val artifactDir = File(modulesRoot, "$group/$artifact")
            if (!artifactDir.exists()) return null
            val verDir = File(artifactDir, preferredVersion).takeIf { it.exists() }
                ?: artifactDir.listFiles()?.filter { it.isDirectory }?.sortedByDescending { it.name }?.firstOrNull()
                ?: return null
            return verDir.walkTopDown().firstOrNull {
                it.isFile && it.name.endsWith(".jar") && !it.name.endsWith("-sources.jar") && !it.name.endsWith("-javadoc.jar")
            }
        }

        val embeddable = findCachedJar("org.jetbrains.kotlin", "kotlin-compiler-embeddable", "2.2.10")
            ?: return emptyList<File>() to null
        val stdlib = findCachedJar("org.jetbrains.kotlin", "kotlin-stdlib", "2.2.10")
        val scriptRuntime = findCachedJar("org.jetbrains.kotlin", "kotlin-script-runtime", "2.2.10")
        val reflect = findCachedJar("org.jetbrains.kotlin", "kotlin-reflect", "1.6.10")
        val daemonEmbeddable = findCachedJar("org.jetbrains.kotlin", "kotlin-daemon-embeddable", "2.2.10")
        val coroutinesJvm = findCachedJar("org.jetbrains.kotlinx", "kotlinx-coroutines-core-jvm", "1.8.0")
        val annotations = findCachedJar("org.jetbrains", "annotations", "23.0.0")
        val jars = listOfNotNull(
            embeddable,
            stdlib,
            scriptRuntime,
            reflect,
            daemonEmbeddable,
            coroutinesJvm,
            annotations
        ).distinct()
        return jars to stdlib
    }

    private fun unpackProjectLibraries(
        files: List<ProjectFile>,
        sdkRootDir: File?,
        workDir: File,
        aarResDirs: MutableList<File>,
        libraryJars: MutableList<File>,
        nativeSoEntries: MutableList<Pair<String, ByteArray>>,
        aarPackages: MutableList<String>,
        logs: MutableList<String>
    ) {
        val libsWorkDir = File(workDir, "unpacked_libs").apply { mkdirs() }
        var libIdx = 0

        fun handleArchiveBytes(name: String, bytes: ByteArray) {
            val safeArchiveName = File(name.replace('\\', '/')).name.ifBlank { "lib_${libIdx}" }
            if (safeArchiveName.endsWith(".jar", true)) {
                val jarFile = File(libsWorkDir, "${libIdx++}_$safeArchiveName")
                jarFile.writeBytes(bytes)
                jarFile.setReadOnly()
                libraryJars.add(jarFile)
                logs.add("  Wired library JAR: $safeArchiveName (${bytes.size} B)")
            } else if (safeArchiveName.endsWith(".aar", true)) {
                val aarBase = safeArchiveName.substringBeforeLast('.').replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val aarOutDir = File(libsWorkDir, "aar_${libIdx++}_$aarBase").apply { mkdirs() }
                val aarOutCanonicalPrefix = aarOutDir.canonicalPath + File.separator
                ZipInputStream(BufferedInputStream(ByteArrayInputStream(bytes))).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val norm = entry.name.replace('\\', '/').trimStart('/')
                            val isSafeNorm = norm.isNotBlank() && norm.split('/').none { it == ".." }
                            if (!isSafeNorm) {
                                logs.add("  [WARN] Skipped unsafe AAR entry path: ${entry.name}")
                                zis.closeEntry()
                                entry = zis.nextEntry
                                continue
                            }
                            val entryData = zis.readBytes()
                            when {
                                norm == "classes.jar" -> {
                                    val classesJar = File(aarOutDir, "classes.jar")
                                    classesJar.writeBytes(entryData)
                                    classesJar.setReadOnly()
                                    libraryJars.add(classesJar)
                                }
                                norm.startsWith("libs/") && norm.endsWith(".jar", true) -> {
                                    val subJar = File(aarOutDir, norm)
                                    if (!subJar.canonicalPath.startsWith(aarOutCanonicalPrefix)) {
                                        throw SecurityException("Blocked unsafe AAR libs entry: ${entry.name}")
                                    }
                                    subJar.parentFile?.mkdirs()
                                    subJar.writeBytes(entryData)
                                    subJar.setReadOnly()
                                    libraryJars.add(subJar)
                                }
                                norm.startsWith("res/") -> {
                                    val resOut = File(aarOutDir, norm)
                                    if (!resOut.canonicalPath.startsWith(aarOutCanonicalPrefix)) {
                                        throw SecurityException("Blocked unsafe AAR res entry: ${entry.name}")
                                    }
                                    resOut.parentFile?.mkdirs()
                                    resOut.writeBytes(entryData)
                                }
                                norm.startsWith("jni/") && norm.endsWith(".so", true) -> {
                                    nativeSoEntries.add("lib/${norm.removePrefix("jni/")}" to entryData)
                                }
                                norm == "AndroidManifest.xml" -> {
                                    val manifestText = String(entryData, Charsets.UTF_8)
                                    Regex("""package\s*=\s*["']([^"']+)["']""").find(manifestText)?.groupValues?.get(1)?.let { pkg ->
                                        if (pkg.isNotBlank()) aarPackages.add(pkg)
                                    }
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
                val resDir = File(aarOutDir, "res")
                if (resDir.exists() && resDir.listFiles()?.isNotEmpty() == true) {
                    aarResDirs.add(resDir)
                }
                logs.add("  Unpacked library AAR: $name (${bytes.size} B, aarPackages=${aarPackages.lastOrNull() ?: "none"})")
            }
        }

        // 1. Workspace app/libs/*.jar & *.aar
        files.filter {
            !it.isFolder &&
                (it.path.startsWith("app/libs/") || it.path.startsWith("libs/")) &&
                (it.name.endsWith(".jar", true) || it.name.endsWith(".aar", true))
        }.forEach { pf ->
            val raw = decodeBinaryContent(pf.content) ?: pf.content.toByteArray(Charsets.ISO_8859_1)
            if (raw.size >= 4 && raw[0] == 0x50.toByte() && raw[1] == 0x4B.toByte()) {
                handleArchiveBytes(pf.name, raw)
            }
        }

        // 2. SDK-staged custom .jar / .aar imports under extras/jar & extras/aar
        if (sdkRootDir != null) {
            listOf("extras/jar", "extras/aar").forEach { rel ->
                val dir = File(sdkRootDir, rel)
                dir.listFiles()?.filter { it.isFile && (it.name.endsWith(".jar", true) || it.name.endsWith(".aar", true)) }
                    ?.forEach { archiveFile ->
                        val bytes = archiveFile.readBytes()
                        if (bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
                            handleArchiveBytes(archiveFile.name, bytes)
                        }
                    }
            }
        }
    }

    private fun stageWorkspaceResources(
        files: List<ProjectFile>,
        stagedResDir: File,
        appName: String,
        iconBgHex: String,
        iconFgStyle: String,
        logs: MutableList<String>
    ) {
        var stagedCount = 0
        for (pf in files) {
            if (pf.isFolder) continue
            val relResPath = when {
                pf.path.startsWith("app/src/main/res/") -> pf.path.removePrefix("app/src/main/res/")
                pf.path.startsWith("src/main/res/") -> pf.path.removePrefix("src/main/res/")
                pf.path.startsWith("res/") -> pf.path.removePrefix("res/")
                else -> null
            } ?: continue

            val outFile = File(stagedResDir, relResPath)
            outFile.parentFile?.mkdirs()
            val bin = decodeBinaryContent(pf.content)
            if (bin != null) {
                outFile.writeBytes(bin)
            } else {
                outFile.writeText(pf.content)
            }
            stagedCount++
        }

        val stringsFile = File(stagedResDir, "values/strings.xml")
        if (!stringsFile.exists()) {
            stringsFile.parentFile?.mkdirs()
            stringsFile.writeText(
                """<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="app_name">${escapeXml(appName)}</string>
</resources>
"""
            )
            stagedCount++
        }

        val iconPngFile = File(stagedResDir, "mipmap-xxxhdpi/ic_launcher.png")
        if (!iconPngFile.exists()) {
            iconPngFile.parentFile?.mkdirs()
            iconPngFile.writeBytes(
                AppIconPngGenerator.generateLauncherIconPng(
                    appName = appName,
                    bgHex = iconBgHex,
                    foregroundStyle = iconFgStyle
                )
            )
            stagedCount++
        }

        logs.add("  Staged $stagedCount resource file(s) for aapt2 compile.")
    }

    private fun runAapt2Compile(
        aapt2Binary: File,
        resDir: File,
        outputZip: File,
        logs: MutableList<String>
    ) {
        val cmd = listOf(
            aapt2Binary.absolutePath,
            "compile",
            "--dir", resDir.absolutePath,
            "-o", outputZip.absolutePath
        )
        val (exitCode, output) = executeCommand(cmd, resDir.parentFile)
        if (output.isNotBlank()) {
            output.lines().filter { it.isNotBlank() }.forEach { logs.add("  [aapt2 compile] $it") }
        }
        if (exitCode != 0 || !outputZip.exists() || outputZip.length() == 0L) {
            throw ApkCompilationException(
                stageName = "aapt2 compile",
                message = "aapt2 compile failed (exit=$exitCode): ${output.ifBlank { "no output" }}",
                buildLogs = logs
            )
        }
    }

    private fun runAapt2Link(
        aapt2Binary: File,
        androidJar: File,
        manifestFile: File,
        genJavaDir: File,
        outputApk: File,
        compiledResZips: List<File>,
        aarPackages: List<String>,
        spec: CompiledProjectSpec,
        logs: MutableList<String>
    ) {
        val cmd = mutableListOf(
            aapt2Binary.absolutePath,
            "link",
            "-o", outputApk.absolutePath,
            "-I", androidJar.absolutePath,
            "--manifest", manifestFile.absolutePath,
            "--java", genJavaDir.absolutePath,
            "--min-sdk-version", spec.minSdk.toString(),
            "--target-sdk-version", spec.targetSdk.toString(),
            "--version-code", spec.versionCode.toString(),
            "--version-name", spec.versionName,
            "--auto-add-overlay"
        )
        if (aarPackages.isNotEmpty()) {
            cmd.add("--extra-packages")
            cmd.add(aarPackages.distinct().joinToString(":"))
            logs.add("  aapt2 link --extra-packages: ${aarPackages.distinct().joinToString(":")}")
        }
        compiledResZips.forEach { cmd.add(it.absolutePath) }

        val (exitCode, output) = executeCommand(cmd, outputApk.parentFile)
        if (output.isNotBlank()) {
            output.lines().filter { it.isNotBlank() }.forEach { logs.add("  [aapt2 link] $it") }
        }
        if (exitCode != 0 || !outputApk.exists() || outputApk.length() == 0L) {
            throw ApkCompilationException(
                stageName = "aapt2 link",
                message = "aapt2 link failed (exit=$exitCode): ${output.ifBlank { "no output" }}",
                buildLogs = logs
            )
        }
        logs.add("  aapt2 link generated resources.arsc, binary AndroidManifest.xml, and R.java.")
    }

    private fun compileKotlinSources(
        toolchain: ResolvedToolchain,
        kotlinFiles: List<File>,
        javaSourceRoots: List<File>,
        classpath: List<File>,
        classesOutDir: File,
        logs: MutableList<String>
    ) {
        if (toolchain.kotlinCompilerDexJars.isEmpty() && !toolchain.isJvmHostMode) {
            throw ApkCompilationException(
                stageName = "Kotlin Compilation",
                message = "Found ${kotlinFiles.size} .kt file(s), but kotlin-compiler-embeddable.jar is not staged. " +
                    "Stage kotlin-compiler-embeddable.jar under android-sdk/extras/compilers/ or compile Java sources.",
                buildLogs = logs
            )
        }

        val effectiveClasspath = classpath.toMutableList()
        toolchain.kotlinStdlibJvmJar?.takeIf { it.exists() && it !in effectiveClasspath }?.let {
            effectiveClasspath.add(it)
        }

        val args = mutableListOf<String>().apply {
            add("-d"); add(classesOutDir.absolutePath)
            add("-jvm-target"); add("11")
            add("-no-stdlib")
            add("-no-reflect")
            val cpString = effectiveClasspath.joinToString(File.pathSeparator) { it.absolutePath }
            if (cpString.isNotBlank()) {
                add("-classpath"); add(cpString)
            }
            javaSourceRoots
                .filter { root -> root.exists() && root.walkTopDown().any { it.isFile && it.name.endsWith(".java") } }
                .forEach { root -> add(root.absolutePath) }
            kotlinFiles.forEach { add(it.absolutePath) }
        }

        if (toolchain.isJvmHostMode) {
            val isWindows = System.getProperty("os.name").orEmpty().contains("win", ignoreCase = true)
            val javaHome = System.getProperty("java.home")
            val javaExe = if (isWindows) {
                File(javaHome, "bin/java.exe").takeIf { it.exists() } ?: File(javaHome, "bin/java")
            } else {
                File(javaHome, "bin/java")
            }.absolutePath
            val cp = (toolchain.kotlinCompilerDexJars + listOfNotNull(toolchain.kotlinStdlibJvmJar)).joinToString(File.pathSeparator) { it.absolutePath }
            val cmd = listOf(javaExe, "-cp", cp, "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler") + args
            val (exitCode, output) = executeCommand(cmd, classesOutDir.parentFile)
            if (output.isNotBlank()) {
                output.lines().filter { it.isNotBlank() }.forEach { logs.add("  [kotlinc] $it") }
            }
            if (exitCode != 0) {
                throw ApkCompilationException(
                    stageName = "Kotlin Compilation",
                    message = "kotlinc failed (exit=$exitCode): ${output.ifBlank { "compilation error" }}",
                    buildLogs = logs
                )
            }
        } else {
            // On Android ART, execute staged dexed kotlin-compiler + kotlin-runtime-dex via PathClassLoader
            val compilerJar = toolchain.kotlinCompilerDexJars.first()
            compilerJar.setReadOnly()
            val dexCpJars = toolchain.kotlinCompilerDexJars + listOfNotNull(toolchain.kotlinRuntimeDexJar)
            dexCpJars.forEach { it.setReadOnly() }
            val cpJoined = dexCpJars.joinToString(File.pathSeparator) { it.absolutePath }
            val prevHeadless = System.getProperty("java.awt.headless")
            val prevErr = System.err
            val errBuffer = ByteArrayOutputStream()
            val exitCodeInt: Int
            try {
                System.setProperty("java.awt.headless", "true")
                System.setErr(java.io.PrintStream(errBuffer, true, "UTF-8"))
                val loader = createAndroidPathClassLoader(cpJoined, RealApkBuilder::class.java.classLoader)
                val compilerCls = loader.loadClass("org.jetbrains.kotlin.cli.jvm.K2JVMCompiler")
                val doMainNoExit = compilerCls.methods.firstOrNull {
                    it.name == "doMainNoExit" && it.parameterCount == 2
                } ?: throw ApkCompilationException(
                    stageName = "Kotlin Compilation",
                    message = "K2JVMCompiler.doMainNoExit method not found in ${compilerJar.name}.",
                    buildLogs = logs
                )
                val compilerInstance = compilerCls.getDeclaredConstructor().newInstance()
                val exitCodeEnum = doMainNoExit.invoke(null, compilerInstance, args.toTypedArray())
                exitCodeInt = (exitCodeEnum?.javaClass?.getMethod("getCode")?.invoke(exitCodeEnum) as? Int) ?: -1
            } finally {
                System.setErr(prevErr)
                if (prevHeadless != null) System.setProperty("java.awt.headless", prevHeadless)
                else System.clearProperty("java.awt.headless")
            }
            val errText = errBuffer.toString("UTF-8").trim()
            if (errText.isNotBlank()) {
                errText.lines().filter { it.isNotBlank() }.forEach { logs.add("  [kotlinc] $it") }
            }
            if (exitCodeInt != 0) {
                throw ApkCompilationException(
                    stageName = "Kotlin Compilation",
                    message = "K2JVMCompiler exited with code $exitCodeInt${if (errText.isNotBlank()) ":\n$errText" else "."}",
                    buildLogs = logs
                )
            }
        }
        logs.add("  Compiled ${kotlinFiles.size} Kotlin source file(s) with K2JVMCompiler.")
    }

    private fun compileJavaSources(
        toolchain: ResolvedToolchain,
        javaFiles: List<File>,
        classpath: List<File>,
        classesOutDir: File,
        logs: MutableList<String>
    ) {
        val cpString = classpath.joinToString(File.pathSeparator) { it.absolutePath }

        val ecjJar = toolchain.ecjJar
        if (ecjJar != null) {
            ecjJar.setReadOnly()
            val outWriter = StringWriter()
            val errWriter = StringWriter()
            val args = mutableListOf(
                "-11",
                "-encoding", "UTF-8",
                "-proc:none",
                "-d", classesOutDir.absolutePath,
                "-classpath", cpString
            ).apply {
                javaFiles.forEach { add(it.absolutePath) }
            }.toTypedArray()

            val ok = if (toolchain.isJvmHostMode) {
                URLClassLoader(arrayOf(ecjJar.toURI().toURL()), ClassLoader.getSystemClassLoader().parent).use { loader ->
                    val mainCls = loader.loadClass("org.eclipse.jdt.internal.compiler.batch.Main")
                    val compileMethod = mainCls.getMethod(
                        "compile",
                        Array<String>::class.java,
                        PrintWriter::class.java,
                        PrintWriter::class.java,
                        Class.forName("org.eclipse.jdt.core.compiler.CompilationProgress", false, loader)
                    )
                    compileMethod.invoke(null, args, PrintWriter(outWriter), PrintWriter(errWriter), null) as? Boolean ?: false
                }
            } else {
                val loader = createAndroidPathClassLoader(ecjJar.absolutePath, RealApkBuilder::class.java.classLoader)
                val mainCls = loader.loadClass("org.eclipse.jdt.internal.compiler.batch.Main")
                val compileMethod = mainCls.getMethod(
                    "compile",
                    Array<String>::class.java,
                    PrintWriter::class.java,
                    PrintWriter::class.java,
                    Class.forName("org.eclipse.jdt.core.compiler.CompilationProgress", false, loader)
                )
                compileMethod.invoke(null, args, PrintWriter(outWriter), PrintWriter(errWriter), null) as? Boolean ?: false
            }
            val combined = (outWriter.toString() + "\n" + errWriter.toString()).trim()
            if (combined.isNotBlank()) {
                combined.lines().filter { it.isNotBlank() }.forEach { logs.add("  [ecj] $it") }
            }
            if (!ok) {
                throw ApkCompilationException(
                    stageName = "ECJ Java Compilation",
                    message = "ecj compilation failed:\n$combined",
                    buildLogs = logs
                )
            }
            logs.add("  Compiled ${javaFiles.size} Java source file(s) via ecj.")
            return
        }

        val javac = ToolProvider.getSystemJavaCompiler()
            ?: throw ApkCompilationException(
                stageName = "Java Compilation",
                message = "No Java compiler available. On Android devices, stage ecj-dex.jar in android-sdk/extras/compilers/.",
                buildLogs = logs
            )

        val diagnostics = DiagnosticCollector<JavaFileObject>()
        val fileManager = javac.getStandardFileManager(diagnostics, null, Charsets.UTF_8)
        fileManager.use { fm ->
            val compilationUnits = fm.getJavaFileObjectsFromFiles(javaFiles)
            val options = listOf(
                "-source", "11",
                "-target", "11",
                "-encoding", "UTF-8",
                "-classpath", cpString,
                "-d", classesOutDir.absolutePath
            )
            val task = javac.getTask(null, fm, diagnostics, options, null, compilationUnits)
            val success = task.call()
            if (!success) {
                val errSummary = diagnostics.diagnostics
                    .filter { it.kind == javax.tools.Diagnostic.Kind.ERROR }
                    .joinToString("\n") { "${it.source?.name ?: ""}:${it.lineNumber}: ${it.getMessage(null)}" }
                throw ApkCompilationException(
                    stageName = "Javac Compilation",
                    message = "Java compilation failed:\n${errSummary.ifBlank { "Unknown javac error" }}",
                    buildLogs = logs
                )
            }
        }
        logs.add("  Compiled ${javaFiles.size} Java source file(s) via javac.")
    }

    private fun runD8Compiler(
        context: Context?,
        d8Jar: File,
        androidJar: File,
        minSdk: Int,
        isRelease: Boolean,
        programInputs: List<File>,
        dexOutDir: File,
        logs: MutableList<String>
    ) {
        d8Jar.setReadOnly()
        val args = mutableListOf<String>().apply {
            add(if (isRelease) "--release" else "--debug")
            add("--min-api"); add(minSdk.coerceAtLeast(21).toString())
            add("--lib"); add(androidJar.absolutePath)
            add("--output"); add(dexOutDir.absolutePath)
            programInputs.forEach { add(it.absolutePath) }
        }

        if (context == null) {
            URLClassLoader(arrayOf(d8Jar.toURI().toURL()), ClassLoader.getSystemClassLoader().parent).use { loader ->
                invokeD8RunWithClassLoader(loader, args, logs)
            }
            return
        }

        val loader = createAndroidPathClassLoader(d8Jar.absolutePath, RealApkBuilder::class.java.classLoader)
        invokeD8RunWithClassLoader(loader, args, logs)
    }

    private fun invokeD8RunWithClassLoader(
        loader: ClassLoader,
        args: List<String>,
        logs: MutableList<String>
    ) {
        try {
            val originCls = loader.loadClass("com.android.tools.r8.origin.Origin")
            val unknownOrigin = originCls.getMethod("unknown").invoke(null)
            val d8CommandCls = loader.loadClass("com.android.tools.r8.D8Command")
            val parseMethod = d8CommandCls.getMethod("parse", Array<String>::class.java, originCls)
            val builder = parseMethod.invoke(null, args.toTypedArray(), unknownOrigin)
            val command = builder.javaClass.getMethod("build").invoke(builder)
            val d8Cls = loader.loadClass("com.android.tools.r8.D8")
            d8Cls.getMethod("run", d8CommandCls).invoke(null, command)
        } catch (ite: java.lang.reflect.InvocationTargetException) {
            val target = ite.targetException ?: ite
            throw ApkCompilationException(
                stageName = "D8 Dexing",
                message = "D8 failed: ${target.message ?: target::class.java.simpleName}",
                buildLogs = logs,
                cause = target
            )
        }
    }

    private fun createAndroidPathClassLoader(jarPath: String, parent: ClassLoader?): ClassLoader {
        val pathClassLoaderCls = Class.forName("dalvik.system.PathClassLoader")
        val ctor = pathClassLoaderCls.getConstructor(String::class.java, ClassLoader::class.java)
        return ctor.newInstance(jarPath, parent) as ClassLoader
    }

    private fun signWithGoogleApkSigner(
        context: Context?,
        unsignedApk: File,
        signedApk: File,
        minSdk: Int,
        isRelease: Boolean,
        logs: MutableList<String>
    ) {
        val identity = ApkSignerEngine.getOrCreateSigningIdentity(context, isRelease)
        val certFactory = CertificateFactory.getInstance("X.509")
        val x509Cert = certFactory.generateCertificate(ByteArrayInputStream(identity.certDer)) as X509Certificate

        val signerName = if (isRelease) "RELEASE" else "CERT"
        val signerConfig = ApkSigner.SignerConfig.Builder(
            signerName,
            com.android.apksig.KeyConfig.Jca(identity.keyPair.private),
            listOf(x509Cert)
        ).build()

        ApkSigner.Builder(listOf(signerConfig))
            .setInputApk(unsignedApk)
            .setOutputApk(signedApk)
            .setMinSdkVersion(minSdk.coerceAtLeast(21))
            .setV1SigningEnabled(true)
            .setV2SigningEnabled(true)
            .setV3SigningEnabled(false)
            .setAlignFileSize(true)
            .setCreatedBy("KotlinDroid ApkSigner (com.android.apksig)")
            .build()
            .sign()

        if (!signedApk.exists() || signedApk.length() == 0L) {
            throw ApkCompilationException(
                stageName = "APK Signing (apksig)",
                message = "ApkSigner finished without writing signed APK output.",
                buildLogs = logs
            )
        }
        logs.add("  Signed ${signedApk.name} with V1 (JAR) + V2 (APK Signature Scheme v2) via com.android.apksig.ApkSigner.")
    }

    private fun writeAlignedUnsignedApk(outputFile: File, entries: List<StagedZipEntry>) {
        data class WrittenMeta(
            val nameBytes: ByteArray,
            val method: Int,
            val crc: Long,
            val compressedSize: Int,
            val uncompressedSize: Int,
            val localHeaderOffset: Int
        )

        val metas = mutableListOf<WrittenMeta>()
        FileOutputStream(outputFile).use { fos ->
            var offset = 0
            for (entry in entries) {
                val nameBytes = entry.path.toByteArray(Charsets.UTF_8)
                val crc32 = CRC32().apply { update(entry.data) }.value

                val compressedData: ByteArray
                val method: Int
                if (entry.compress && entry.data.size > 64) {
                    val deflated = rawDeflate(entry.data)
                    if (deflated.size < entry.data.size) {
                        compressedData = deflated
                        method = 8
                    } else {
                        compressedData = entry.data
                        method = 0
                    }
                } else {
                    compressedData = entry.data
                    method = 0
                }

                val localOffset = offset
                val align = entry.alignBytes.coerceAtLeast(1)
                val extraLen = if (method == 0 && align > 1) {
                    val dataStartWithoutExtra = localOffset + 30 + nameBytes.size
                    (align - (dataStartWithoutExtra % align)) % align
                } else {
                    0
                }

                val lfh = ByteBuffer.allocate(30).order(ByteOrder.LITTLE_ENDIAN)
                lfh.putInt(0x04034b50)
                lfh.putShort(20)
                lfh.putShort(0x0800.toShort())
                lfh.putShort(method.toShort())
                lfh.putShort(0)
                lfh.putShort(0x5421.toShort())
                lfh.putInt(crc32.toInt())
                lfh.putInt(compressedData.size)
                lfh.putInt(entry.data.size)
                lfh.putShort(nameBytes.size.toShort())
                lfh.putShort(extraLen.toShort())
                fos.write(lfh.array())
                fos.write(nameBytes)
                if (extraLen > 0) {
                    fos.write(ByteArray(extraLen))
                }
                fos.write(compressedData)

                offset += 30 + nameBytes.size + extraLen + compressedData.size
                metas.add(
                    WrittenMeta(
                        nameBytes = nameBytes,
                        method = method,
                        crc = crc32,
                        compressedSize = compressedData.size,
                        uncompressedSize = entry.data.size,
                        localHeaderOffset = localOffset
                    )
                )
            }

            val cdOffset = offset
            for (m in metas) {
                val cdh = ByteBuffer.allocate(46).order(ByteOrder.LITTLE_ENDIAN)
                cdh.putInt(0x02014b50)
                cdh.putShort(20)
                cdh.putShort(20)
                cdh.putShort(0x0800.toShort())
                cdh.putShort(m.method.toShort())
                cdh.putShort(0)
                cdh.putShort(0x5421.toShort())
                cdh.putInt(m.crc.toInt())
                cdh.putInt(m.compressedSize)
                cdh.putInt(m.uncompressedSize)
                cdh.putShort(m.nameBytes.size.toShort())
                cdh.putShort(0)
                cdh.putShort(0)
                cdh.putShort(0)
                cdh.putShort(0)
                cdh.putInt(0)
                cdh.putInt(m.localHeaderOffset)
                fos.write(cdh.array())
                fos.write(m.nameBytes)
                offset += 46 + m.nameBytes.size
            }

            val cdSize = offset - cdOffset
            val eocd = ByteBuffer.allocate(22).order(ByteOrder.LITTLE_ENDIAN)
            eocd.putInt(0x06054b50)
            eocd.putShort(0)
            eocd.putShort(0)
            eocd.putShort(metas.size.toShort())
            eocd.putShort(metas.size.toShort())
            eocd.putInt(cdSize)
            eocd.putInt(cdOffset)
            eocd.putShort(0)
            fos.write(eocd.array())
            fos.flush()
        }
    }

    private fun rawDeflate(input: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(input.size)
        val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, true)
        try {
            deflater.setInput(input)
            deflater.finish()
            val buf = ByteArray(8192)
            while (!deflater.finished()) {
                val count = deflater.deflate(buf)
                if (count == 0) break
                out.write(buf, 0, count)
            }
        } finally {
            deflater.end()
        }
        return out.toByteArray()
    }

    private fun executeCommand(cmd: List<String>, workDir: File?): Pair<Int, String> {
        val pb = ProcessBuilder(cmd).redirectErrorStream(true)
        if (workDir != null && workDir.exists()) pb.directory(workDir)
        val proc = pb.start()
        val output = proc.inputStream.bufferedReader().use { it.readText() }
        val exitCode = proc.waitFor()
        return exitCode to output.trim()
    }

    private fun prepareStagedManifest(
        rawManifestXml: String,
        files: List<ProjectFile>,
        spec: CompiledProjectSpec
    ): String {
        val gradleFile = files.find {
            it.path == "app/build.gradle.kts" || it.path == "app/build.gradle" || it.name == "build.gradle.kts"
        }
        val gradleNamespace = gradleFile?.content?.let {
            Regex("""namespace\s*=?\s*["']([^"']+)["']""").find(it)?.groupValues?.get(1)
        }
        val resolvedPkg = gradleNamespace
            ?: spec.launcherActivityFqcn.substringBeforeLast('.', "").takeIf { it.contains('.') }
            ?: spec.applicationId

        val manifestOpenTagRegex = Regex("""<manifest\b([^>]*)>""", setOf(RegexOption.DOT_MATCHES_ALL))
        val match = manifestOpenTagRegex.find(rawManifestXml) ?: return rawManifestXml
        val attrs = match.groupValues[1]
        if (Regex("""\bpackage\s*=""").containsMatchIn(attrs)) {
            return rawManifestXml
        }
        val updatedTag = "<manifest package=\"${escapeXml(resolvedPkg)}\"$attrs>"
        return rawManifestXml.replaceRange(match.range, updatedTag)
    }

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun buildLibrariesManifestJson(
        modules: List<ProjectModule>,
        dexFiles: List<RealDexCompiler.DexFileArtifact>
    ): String = buildString {
        appendLine("{")
        appendLine("  \"multiDexCount\": ${dexFiles.size},")
        appendLine("  \"enabledLibraryCount\": ${modules.size},")
        appendLine("  \"dexFiles\": [")
        dexFiles.forEachIndexed { i, d ->
            val comma = if (i < dexFiles.lastIndex) "," else ""
            appendLine("    {\"entry\": \"${escapeJson(d.entryName)}\", \"classes\": ${d.classCount}, \"methods\": ${d.methodCount}, \"bytes\": ${d.dexBytes.size}}$comma")
        }
        appendLine("  ],")
        appendLine("  \"libraries\": [")
        modules.forEachIndexed { i, m ->
            val comma = if (i < modules.lastIndex) "," else ""
            appendLine("    {\"id\": \"${escapeJson(m.id)}\", \"name\": \"${escapeJson(m.name)}\", \"type\": \"${m.type.name}\", \"format\": \"${escapeJson(m.sourceFormat)}\", \"version\": \"${escapeJson(m.version)}\"}$comma")
        }
        appendLine("  ]")
        appendLine("}")
    }

    private fun buildSdkToolchainReportJson(meta: SdkToolchainBuildMetadata): String = buildString {
        appendLine("{")
        appendLine("  \"sdkStatus\": \"${meta.sdkStatus.name}\",")
        appendLine("  \"platformApiLevel\": \"${escapeJson(meta.platformApiLevel)}\",")
        appendLine("  \"buildToolsRevision\": \"${escapeJson(meta.buildToolsRevision)}\",")
        appendLine("  \"androidJarVerified\": ${meta.androidJarVerified},")
        appendLine("  \"androidJarClassCount\": ${meta.androidJarClassCount},")
        appendLine("  \"verifiedFilesCount\": ${meta.verifiedFilesCount},")
        appendLine("  \"totalRequiredFiles\": ${meta.totalRequiredFiles},")
        appendLine("  \"installedOfflineSdkLibsCount\": ${meta.installedOfflineSdkLibsCount},")
        appendLine("  \"installedOfflineSdkPacks\": [${meta.installedOfflineSdkPacks.joinToString(", ") { "\"${escapeJson(it)}\"" }}],")
        appendLine("  \"appIconWired\": ${meta.appIconWired},")
        appendLine("  \"appIconForeground\": \"${escapeJson(meta.appIconForeground)}\",")
        appendLine("  \"appIconBgHex\": \"${escapeJson(meta.appIconBgHex)}\",")
        appendLine("  \"verifiedFrameworkSymbols\": [${meta.verifiedFrameworkSymbols.joinToString(", ") { "\"${escapeJson(it)}\"" }}]")
        appendLine("}")
    }

    private fun escapeJson(s: String): String = s.replace("\\", "\\\\").replace("\"", "\\\"")

    private fun isValidDexBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 0x70) return false
        return bytes[0] == 'd'.code.toByte() &&
            bytes[1] == 'e'.code.toByte() &&
            bytes[2] == 'x'.code.toByte() &&
            bytes[3] == '\n'.code.toByte()
    }

    private fun isValidElfBinary(bytes: ByteArray): Boolean {
        if (bytes.size < 16) return false
        return bytes[0] == ELF_MAGIC_0 &&
            bytes[1] == ELF_MAGIC_1 &&
            bytes[2] == ELF_MAGIC_2 &&
            bytes[3] == ELF_MAGIC_3
    }

    private fun readDexHeaderCounts(bytes: ByteArray): Quad {
        return try {
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val strCount = buf.getInt(56)
            val fldCount = buf.getInt(80)
            val mthCount = buf.getInt(88)
            val clsCount = buf.getInt(96)
            Quad(clsCount, mthCount, fldCount, strCount)
        } catch (_: Exception) {
            Quad(1, 1, 0, 1)
        }
    }

    fun encodeBinaryContent(bytes: ByteArray): String {
        val table = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        val sb = StringBuilder(BASE64_BIN_PREFIX.length + ((bytes.size + 2) / 3) * 4)
        sb.append(BASE64_BIN_PREFIX)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val hasB1 = i + 1 < bytes.size
            val hasB2 = i + 2 < bytes.size
            val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0

            val n = (b0 shl 16) or (b1 shl 8) or b2
            sb.append(table[(n ushr 18) and 0x3F])
            sb.append(table[(n ushr 12) and 0x3F])
            sb.append(if (hasB1) table[(n ushr 6) and 0x3F] else '=')
            sb.append(if (hasB2) table[n and 0x3F] else '=')
            i += 3
        }
        return sb.toString()
    }

    fun decodeBinaryContent(content: String): ByteArray? {
        if (!content.startsWith(BASE64_BIN_PREFIX)) return null
        val b64 = content.substring(BASE64_BIN_PREFIX.length).filterNot { it.isWhitespace() }
        val rev = IntArray(128) { -1 }
        val table = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        for (idx in table.indices) rev[table[idx].code] = idx

        val out = ByteArrayOutputStream((b64.length * 3) / 4)
        var i = 0
        while (i + 3 < b64.length) {
            val c0 = b64[i]; val c1 = b64[i + 1]; val c2 = b64[i + 2]; val c3 = b64[i + 3]
            val v0 = if (c0.code < 128) rev[c0.code] else -1
            val v1 = if (c1.code < 128) rev[c1.code] else -1
            if (v0 < 0 || v1 < 0) return null
            val v2 = if (c2 == '=') 0 else if (c2.code < 128) rev[c2.code] else -1
            val v3 = if (c3 == '=') 0 else if (c3.code < 128) rev[c3.code] else -1
            if (v2 < 0 || v3 < 0) return null

            val n = (v0 shl 18) or (v1 shl 12) or (v2 shl 6) or v3
            out.write((n ushr 16) and 0xFF)
            if (c2 != '=') out.write((n ushr 8) and 0xFF)
            if (c3 != '=') out.write(n and 0xFF)
            i += 4
        }
        return out.toByteArray()
    }
}
