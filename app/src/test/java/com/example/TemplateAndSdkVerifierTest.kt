package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.android.apksig.ApkVerifier
import com.example.compiler.ApkCompilationException
import com.example.compiler.RealApkBuilder
import com.example.data.model.ProjectFile
import com.example.data.repository.OfflineSdkLibraryEngine
import com.example.data.repository.OfflineSdkPackType
import com.example.data.repository.OfficialAndroidSdkManager
import com.example.data.repository.SdkInstallStatus
import com.example.data.repository.SdkLicenseInfo
import com.example.data.repository.StarterTemplateRegistry
import com.example.data.util.OfflineBuildInspector
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetSocketAddress
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TemplateAndSdkVerifierTest {

    @Test
    fun `all starter templates include Gradle wrapper and valid XML resources`() {
        val templates = StarterTemplateRegistry.getAllTemplates()
        assertTrue("Expected at least 6 starter templates", templates.size >= 6)

        templates.forEach { tpl ->
            if (tpl.id != "tpl_empty_without_structure") {
                val paths = tpl.defaultFiles.map { it.path }.toSet()
                assertTrue("${tpl.id} missing gradlew", paths.contains("gradlew"))
                assertTrue("${tpl.id} missing gradlew.bat", paths.contains("gradlew.bat"))
                assertTrue("${tpl.id} missing gradle-wrapper.properties", paths.contains("gradle/wrapper/gradle-wrapper.properties"))
                assertTrue("${tpl.id} missing gradle-wrapper.jar", paths.contains("gradle/wrapper/gradle-wrapper.jar"))
            }

            val issues = OfflineBuildInspector.inspectProject(tpl.defaultFiles)
            assertTrue("${tpl.id} has unexpected inspector issues: $issues", issues.isEmpty())
        }
    }

    @Test
    fun `SDK license acceptance persists hash to licenses directory and verifies READY when files exist`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        OfficialAndroidSdkManager.clearAllSdkFiles(app)

        val initialReport = OfficialAndroidSdkManager.verifySdkInstallation(app)
        assertEquals(SdkInstallStatus.NOT_INSTALLED, initialReport.status)

        val license = SdkLicenseInfo(
            licenseId = OfficialAndroidSdkManager.ANDROID_SDK_LICENSE_ID,
            licenseText = "Terms and Conditions for Android SDK",
            sha1Hash = "24333f8a63b6825ea9c5514f83c2829b004d1fee",
            isAcceptedOnDisk = false
        )
        OfficialAndroidSdkManager.acceptAndroidSdkLicense(app, license)

        val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(app)
        val licenseFile = File(sdkRoot, "licenses/android-sdk-license")
        assertTrue(licenseFile.exists())
        assertTrue(licenseFile.readText().contains(license.sha1Hash))

        fun writeJar(relPath: String, entry: String) {
            val f = File(sdkRoot, relPath)
            f.parentFile?.mkdirs()
            ByteArrayOutputStream().use { baos ->
                ZipOutputStream(baos).use { zos ->
                    zos.putNextEntry(ZipEntry(entry))
                    zos.write(byteArrayOf(1, 2, 3, 4))
                    zos.closeEntry()
                }
                f.writeBytes(baos.toByteArray())
            }
        }
        File(sdkRoot, "repository/repository2-1.xml").apply {
            parentFile?.mkdirs()
            writeText("<sdk:sdk-repository/>")
        }
        writeJar("platforms/android-35/android.jar", "android/app/Activity.class")
        File(sdkRoot, "platforms/android-35/build.prop").writeText("ro.build.version.sdk=35\n")
        File(sdkRoot, "platforms/android-35/source.properties").writeText("Pkg.Revision=2\n")
        File(sdkRoot, "build-tools/35.0.0/source.properties").apply {
            parentFile?.mkdirs()
            writeText("Pkg.Revision=35.0.0\n")
        }
        writeJar("build-tools/35.0.0/core-lambda-stubs.jar", "java/lang/invoke/LambdaMetafactory.class")
        writeJar("build-tools/35.0.0/lib/d8.jar", "com/android/tools/r8/D8.class")

        // Stage valid 64-bit ARM64 (e_machine = 183 = 0x00B7) bionic ELF at filesDir/sdk/build-tools/aapt2
        OfficialAndroidSdkManager.getArm64Aapt2File(app).apply {
            parentFile?.mkdirs()
            writeBytes(
                byteArrayOf(
                    0x7F, 0x45, 0x4C, 0x46, 0x02, 0x01, 0x01, 0x00,
                    0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
                    0x02, 0x00, 0xB7.toByte(), 0x00
                )
            )
            setExecutable(true)
        }

        val readyReport = OfficialAndroidSdkManager.verifySdkInstallation(app)
        assertEquals(SdkInstallStatus.READY, readyReport.status)
        assertTrue(readyReport.licenseAccepted)
        assertTrue(readyReport.arm64Aapt2Installed)
        val normalizedAapt2Path = readyReport.arm64Aapt2Path?.replace('\\', '/')
        assertTrue(
            "Expected ARM64 aapt2 path ending in sdk/build-tools/aapt2, got: ${readyReport.arm64Aapt2Path}",
            normalizedAapt2Path?.endsWith("sdk/build-tools/aapt2") == true
        )
    }

    @Test
    fun `OfflineSdkLibraryEngine wires Gradle wrapper and repairs missing pack files`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(app)

        val logs = OfflineSdkLibraryEngine.wireGradleAndWrapperToSdk(sdkRoot)
        assertTrue(logs.isNotEmpty())
        val gradleMeta = OfflineSdkLibraryEngine.readSdkGradleMetadata(sdkRoot)
        assertTrue(gradleMeta.isWiredToSdk)

        OfflineSdkPackType.entries.forEach { pack ->
            OfflineSdkLibraryEngine.installOfflinePackToSdk(sdkRoot, pack)
        }
        val impReport = OfflineSdkLibraryEngine.verifyInstalledSdkLibraries(sdkRoot)
        assertEquals(SdkInstallStatus.READY, impReport.status)

        val firstFile = impReport.packs.first().presentFiles.first()
        assertTrue(OfflineSdkLibraryEngine.deleteSdkExtrasFileForTest(sdkRoot, firstFile))
        val degraded = OfflineSdkLibraryEngine.verifyInstalledSdkLibraries(sdkRoot)
        assertEquals(SdkInstallStatus.PARTIAL_MISSING, degraded.status)

        val (_, repairLogs) = OfflineSdkLibraryEngine.repairMissingSdkLibraries(sdkRoot)
        assertFalse(repairLogs.isEmpty())
        val repaired = OfflineSdkLibraryEngine.verifyInstalledSdkLibraries(sdkRoot)
        assertEquals(SdkInstallStatus.READY, repaired.status)
    }

    @Test
    fun `emptyGameCppNdkTemplateContainsGameActivityCmakeAndCompilesStandaloneApk`() {
        val template = StarterTemplateRegistry.getTemplateById("tpl_empty_game_cpp_ndk")
        assertTrue("Empty Game C++ NDK template must exist", template != null)
        val files = template!!.defaultFiles
        assertTrue(files.any { it.name == "CMakeLists.txt" })
        assertTrue(files.any { it.name == "GameEngineActivity.kt" })

        val result = RealApkBuilder.buildApk(context = null, files = files, variant = "debug")
        val tmp = File.createTempFile("empty_game_verified_", ".apk")
        try {
            tmp.writeBytes(result.apkBytes)
            val v = ApkVerifier.Builder(tmp).setMinCheckedPlatformVersion(21).build().verify()
            assertTrue("ApkVerifier errors: ${v.errors}", v.isVerified)
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun `standard Android Studio ic_launcher XML code wires cleanly into SDK extras icons and workspace res`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        OfficialAndroidSdkManager.clearAllSdkFiles(app)
        val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(app)

        val customLauncher = """
            <?xml version="1.0" encoding="utf-8"?>
            <adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
                <background android:drawable="@drawable/ic_launcher_background" />
                <foreground android:drawable="@drawable/ic_launcher_foreground" />
                <monochrome android:drawable="@drawable/ic_launcher_foreground" />
            </adaptive-icon>
        """.trimIndent()
        val customRound = customLauncher
        val customFg = OfflineSdkLibraryEngine.buildAdaptiveForegroundVectorXml("Android Robot", "#3DDC84")
        val customBg = OfflineSdkLibraryEngine.buildDefaultIcLauncherBackgroundXml("#0F5132")

        val emittedFiles = OfflineSdkLibraryEngine.syncCustomIcLauncherCodeToSdkAndWorkspace(
            sdkRoot = sdkRoot,
            existingFiles = emptyList(),
            appName = "MyStudioApp",
            icLauncherXml = customLauncher,
            icLauncherRoundXml = customRound,
            foregroundXml = customFg,
            backgroundXml = customBg
        )

        val paths = emittedFiles.map { it.path }.toSet()
        assertTrue(paths.contains("app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml"))
        assertTrue(paths.contains("app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml"))
        assertTrue(paths.contains("app/src/main/res/drawable/ic_launcher_foreground.xml"))
        assertTrue(paths.contains("app/src/main/res/drawable/ic_launcher_background.xml"))
        assertTrue(paths.contains("app/src/main/res/mipmap-xxxhdpi/ic_launcher.png"))
        assertTrue(paths.contains("app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png"))

        val meta = OfficialAndroidSdkManager.readSdkAppIconMetadata(sdkRoot)
        assertTrue(meta.isWiredToSdk)
        assertTrue(meta.isCustomXml)
        assertEquals("#0F5132", meta.backgroundHex)
        assertTrue(meta.icLauncherXml.contains("<monochrome"))
        assertTrue(meta.icForegroundXml.contains("<vector"))
    }

    @Test
    fun `ARM64 audit passes all templates and ARM64 ELF while detecting and cleaning x86_64 binaries`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        OfficialAndroidSdkManager.clearAllSdkFiles(app)
        val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(app)

        // All starter templates must be ARM64 compliant with no x86/x86_64/armeabi-v7a filters
        StarterTemplateRegistry.getAllTemplates().forEach { tpl ->
            val audit = OfficialAndroidSdkManager.auditSdkAndWorkspaceArm64(sdkRoot, tpl.defaultFiles)
            assertTrue("Template ${tpl.id} had non-ARM64 violations: ${audit.violations}", audit.isArm64Compliant)
        }

        // Valid ARM64 (e_machine = 183 = 0x00B7) .so in workspace passes
        val arm64Elf = byteArrayOf(
            0x7F, 0x45, 0x4C, 0x46, 0x02, 0x01, 0x01, 0x00,
            0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
            0x03, 0x00, 0xB7.toByte(), 0x00
        )
        val arm64SoFile = ProjectFile(
            path = "app/src/main/jniLibs/arm64-v8a/libnative_ok.so",
            name = "libnative_ok.so",
            content = RealApkBuilder.encodeBinaryContent(arm64Elf),
            isBinary = true
        )
        val cleanAudit = OfficialAndroidSdkManager.auditSdkAndWorkspaceArm64(sdkRoot, listOf(arm64SoFile))
        assertTrue(cleanAudit.isArm64Compliant)
        assertEquals(1, cleanAudit.arm64ElfCount)

        // Inject an x86_64 (e_machine = 62 = 0x3E) binary into SDK and confirm audit catches & cleans it
        val badBin = File(sdkRoot, "build-tools/35.0.0/bad_x86_tool").apply {
            parentFile?.mkdirs()
            writeBytes(
                byteArrayOf(
                    0x7F, 0x45, 0x4C, 0x46, 0x02, 0x01, 0x01, 0x00,
                    0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
                    0x03, 0x00, 0x3E, 0x00
                )
            )
        }
        val failingAudit = OfficialAndroidSdkManager.auditSdkAndWorkspaceArm64(sdkRoot, listOf(arm64SoFile))
        assertFalse(failingAudit.isArm64Compliant)
        assertTrue(failingAudit.violations.any { it.path.contains("bad_x86_tool") })

        val cleaned = OfficialAndroidSdkManager.cleanNonArm64SdkFiles(sdkRoot)
        assertTrue(cleaned.isNotEmpty())
        assertFalse(badBin.exists())
        val afterClean = OfficialAndroidSdkManager.auditSdkAndWorkspaceArm64(sdkRoot, listOf(arm64SoFile))
        assertTrue(afterClean.isArm64Compliant)
    }

    @Test
    fun `ARM64 bionic aapt2 downloader saves verified executable ELF to filesDir sdk build-tools and rejects x86_64 or invalid responses`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        OfficialAndroidSdkManager.clearAllSdkFiles(app)

        val validArm64Elf = byteArrayOf(
            0x7F, 0x45, 0x4C, 0x46, 0x02, 0x01, 0x01, 0x00,
            0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
            0x02, 0x00, 0xB7.toByte(), 0x00, 0x01, 0x00, 0x00, 0x00
        )
        val badX86_64Elf = byteArrayOf(
            0x7F, 0x45, 0x4C, 0x46, 0x02, 0x01, 0x01, 0x00,
            0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
            0x02, 0x00, 0x3E, 0x00, 0x01, 0x00, 0x00, 0x00
        )
        val badHtmlBytes = "<html><body>Not an ELF binary</body></html>".toByteArray()

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/aapt2-arm64") { exchange ->
            exchange.sendResponseHeaders(200, validArm64Elf.size.toLong())
            exchange.responseBody.use { it.write(validArm64Elf) }
        }
        server.createContext("/aapt2-x86_64") { exchange ->
            exchange.sendResponseHeaders(200, badX86_64Elf.size.toLong())
            exchange.responseBody.use { it.write(badX86_64Elf) }
        }
        server.createContext("/aapt2-html") { exchange ->
            exchange.sendResponseHeaders(200, badHtmlBytes.size.toLong())
            exchange.responseBody.use { it.write(badHtmlBytes) }
        }
        server.createContext("/missing") { exchange ->
            exchange.sendResponseHeaders(404, -1)
            exchange.close()
        }
        server.start()

        try {
            val baseUrl = "http://127.0.0.1:${server.address.port}"
            val expectedFile = OfficialAndroidSdkManager.getArm64Aapt2File(app)

            // 1. Rejects x86_64 desktop ELF
            val x86Result = runBlocking {
                OfficialAndroidSdkManager.downloadArm64Aapt2Binary(
                    filesDir = app.filesDir,
                    urlStr = "$baseUrl/aapt2-x86_64"
                )
            }
            assertTrue("x86_64 ELF download must fail verification", x86Result.isFailure)
            assertTrue(
                "Expected clear x86_64 error, got: ${x86Result.exceptionOrNull()?.message}",
                x86Result.exceptionOrNull()?.message?.contains("x86_64", ignoreCase = true) == true
            )
            assertFalse("Corrupt/wrong-arch aapt2 must not persist on disk", expectedFile.exists())

            // 2. Rejects non-ELF HTML error response
            val htmlResult = runBlocking {
                OfficialAndroidSdkManager.downloadArm64Aapt2Binary(
                    filesDir = app.filesDir,
                    urlStr = "$baseUrl/aapt2-html"
                )
            }
            assertTrue("HTML response must fail ELF verification", htmlResult.isFailure)
            assertTrue(
                "Expected clear ELF header error, got: ${htmlResult.exceptionOrNull()?.message}",
                htmlResult.exceptionOrNull()?.message?.contains("ELF", ignoreCase = true) == true
            )
            assertFalse(expectedFile.exists())

            // 3. Rejects HTTP 404 cleanly
            val notFoundResult = runBlocking {
                OfficialAndroidSdkManager.downloadArm64Aapt2Binary(
                    filesDir = app.filesDir,
                    urlStr = "$baseUrl/missing"
                )
            }
            assertTrue("HTTP 404 must fail", notFoundResult.isFailure)
            assertTrue(
                "Expected HTTP 404 error message, got: ${notFoundResult.exceptionOrNull()?.message}",
                notFoundResult.exceptionOrNull()?.message?.contains("404") == true
            )
            assertFalse(expectedFile.exists())

            // 4. Accepts valid ARM64 (AArch64) ELF, writes to filesDir/sdk/build-tools/aapt2, sets executable
            val okResult = runBlocking {
                OfficialAndroidSdkManager.downloadArm64Aapt2Binary(
                    filesDir = app.filesDir,
                    urlStr = "$baseUrl/aapt2-arm64"
                )
            }
            assertTrue("Valid ARM64 ELF download must succeed: ${okResult.exceptionOrNull()}", okResult.isSuccess)
            val savedFile = okResult.getOrThrow()
            assertEquals(expectedFile.absolutePath, savedFile.absolutePath)
            assertTrue(savedFile.exists())
            assertTrue(savedFile.canExecute())
            assertTrue(OfficialAndroidSdkManager.verifyArm64ElfBinary(savedFile).isSuccess)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `RealApkBuilder refuses non-ARM64 x86_64 aapt2 in filesDir sdk build-tools`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        OfficialAndroidSdkManager.clearAllSdkFiles(app)

        val badX86_64Aapt2 = OfficialAndroidSdkManager.getArm64Aapt2File(app).apply {
            parentFile?.mkdirs()
            writeBytes(
                byteArrayOf(
                    0x7F, 0x45, 0x4C, 0x46, 0x02, 0x01, 0x01, 0x00,
                    0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
                    0x02, 0x00, 0x3E, 0x00, 0x01, 0x00, 0x00, 0x00
                )
            )
            setExecutable(true)
        }
        assertTrue(badX86_64Aapt2.exists())

        val tplFiles = StarterTemplateRegistry.getAllTemplates().first().defaultFiles
        try {
            RealApkBuilder.buildApk(context = app, files = tplFiles, variant = "debug")
            fail("Expected RealApkBuilder to reject non-ARM64 x86_64 aapt2 binary")
        } catch (e: ApkCompilationException) {
            val msg = e.message.orEmpty()
            assertTrue(
                "Expected clear ARM64/x86_64 error, got: $msg",
                msg.contains("ARM64", ignoreCase = true) || msg.contains("x86_64", ignoreCase = true)
            )
        }
    }

    @Test
    fun `all 5 bundled on-device compilers extract cleanly, pass DEX integrity, and wire into SDK Manager and ARM64 audit`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        OfficialAndroidSdkManager.clearAllSdkFiles(app)

        val logs = OfficialAndroidSdkManager.stageBundledCompilers(app)
        assertTrue("Expected extraction logs for bundled compilers", logs.isNotEmpty())

        val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(app)
        val compilersDir = File(sdkRoot, "extras/compilers")
        val dexedNames = listOf(
            "d8-dex.jar",
            "ecj-dex.jar",
            "kotlin-compiler-dex.jar",
            "kotlin-runtime-dex.jar"
        )
        dexedNames.forEach { name ->
            val f = File(compilersDir, name)
            assertTrue("Missing staged dexed compiler $name at ${f.absolutePath}", f.exists() && f.length() > 0L)
            assertTrue("Expected valid classes.dex inside $name", RealApkBuilder.jarContainsClassesDex(f))
        }

        val stdlibJvm = File(compilersDir, "kotlin-stdlib-jvm.jar")
        assertTrue("Missing kotlin-stdlib-jvm.jar", stdlibJvm.exists() && stdlibJvm.length() > 0L)
        java.util.zip.ZipFile(stdlibJvm).use { zip ->
            assertTrue("kotlin-stdlib-jvm.jar must contain kotlin/Unit.class", zip.getEntry("kotlin/Unit.class") != null)
        }

        // Verify ECJ resource files were preserved alongside classes.dex
        java.util.zip.ZipFile(File(compilersDir, "ecj-dex.jar")).use { zip ->
            val hasProps = zip.entries().asSequence().any { it.name.endsWith(".properties") }
            assertTrue("ecj-dex.jar must preserve compiler .properties resources", hasProps)
        }

        // Verify SDK Manager reports all 5/5 compilers ready
        val report = OfficialAndroidSdkManager.verifySdkInstallation(app)
        assertTrue("Expected all on-device compilers ready, got ${report.onDeviceCompilers.readyCount}/${report.onDeviceCompilers.totalCount}", report.onDeviceCompilers.allReady)
        assertEquals(5, report.onDeviceCompilers.readyCount)

        // Verify ARM64 audit marks bundled compiler JARs compliant
        val audit = OfficialAndroidSdkManager.auditSdkAndWorkspaceArm64(sdkRoot, emptyList())
        assertTrue("Bundled compilers should pass ARM64 audit: ${audit.violations}", audit.isArm64Compliant)
    }
}
