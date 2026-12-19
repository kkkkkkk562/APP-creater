package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.android.apksig.ApkVerifier
import com.example.compiler.RealApkBuilder
import com.example.compiler.RealDexCompiler
import com.example.data.model.ProjectFile
import com.example.data.repository.OfflineLibraryCatalog
import com.example.ui.StudioViewModel
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.Adler32
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RealApkCompilerTest {

    @Before
    fun requireHostAndroidSdk() {
        Assume.assumeTrue(
            "Skipping RealApkCompilerTest: host Android SDK not found. Set ANDROID_SDK_ROOT/ANDROID_HOME or sdk.dir in local.properties.",
            RealApkBuilder.resolveHostAndroidSdkRoot() != null
        )
    }

    private fun readZipEntries(apkBytes: ByteArray): Map<String, ByteArray> {
        val entries = LinkedHashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(apkBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries[entry.name] = zis.readBytes()
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return entries
    }

    private fun makeProject(
        applicationId: String,
        appName: String,
        ktCode: String
    ): List<ProjectFile> = listOf(
        ProjectFile(
            path = "app/build.gradle.kts",
            name = "build.gradle.kts",
            content = """
                plugins { id("com.android.application") }
                android {
                    namespace = "$applicationId"
                    compileSdk = 35
                    defaultConfig {
                        applicationId = "$applicationId"
                        minSdk = 24
                        targetSdk = 35
                        versionCode = 3
                        versionName = "2.1.0"
                    }
                }
            """.trimIndent()
        ),
        ProjectFile(
            path = "app/src/main/res/values/strings.xml",
            name = "strings.xml",
            content = """
                <resources>
                    <string name="app_name">$appName</string>
                </resources>
            """.trimIndent()
        ),
        ProjectFile(
            path = "app/src/main/AndroidManifest.xml",
            name = "AndroidManifest.xml",
            content = """
                <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="$applicationId">
                    <uses-permission android:name="android.permission.VIBRATE" />
                    <application android:label="@string/app_name">
                        <activity android:name=".MainActivity" android:exported="true">
                            <intent-filter>
                                <action android:name="android.intent.action.MAIN" />
                                <category android:name="android.intent.category.LAUNCHER" />
                            </intent-filter>
                        </activity>
                    </application>
                </manifest>
            """.trimIndent()
        ),
        ProjectFile(
            path = "app/src/main/java/${applicationId.replace('.', '/')}/MainActivity.kt",
            name = "MainActivity.kt",
            content = ktCode
        )
    )

    @Test
    fun `compiled APK contains valid DEX 035 checksums, binary XML, ARSC, PNG icon, and v1+v2 signatures`() {
        val files = makeProject(
            applicationId = "com.user.calculator",
            appName = "QuickCalc",
            ktCode = """
                package com.user.calculator
                import android.app.Activity
                import android.os.Bundle
                import android.widget.Button
                import android.widget.LinearLayout
                import android.widget.TextView
                class MainActivity : Activity() {
                    private var taps = 0
                    override fun onCreate(savedInstanceState: Bundle?) {
                        super.onCreate(savedInstanceState)
                        val label = TextView(this).apply { text = "Total taps: ${'$'}taps" }
                        val btn = Button(this).apply {
                            text = "Add One"
                            setOnClickListener {
                                taps++
                                label.text = "Total taps: ${'$'}taps"
                            }
                        }
                        val root = LinearLayout(this).apply {
                            orientation = LinearLayout.VERTICAL
                            addView(label)
                            addView(btn)
                        }
                        setContentView(root)
                        println("QuickCalc booted")
                    }
                }
            """.trimIndent()
        )

        val result = RealApkBuilder.buildApk(context = null, files = files, variant = "debug")
        val entries = readZipEntries(result.apkBytes)

        // Must contain core Android APK entries + v1 signature files
        assertTrue(entries.containsKey("AndroidManifest.xml"))
        assertTrue(entries.containsKey("classes.dex"))
        assertTrue(entries.containsKey("resources.arsc"))
        val launcherIconKey = entries.keys.firstOrNull {
            it.startsWith("res/mipmap-xxxhdpi") && it.endsWith("ic_launcher.png")
        }
        assertTrue("Missing mipmap-xxxhdpi ic_launcher.png in ${entries.keys}", launcherIconKey != null)
        assertTrue(entries.containsKey("META-INF/MANIFEST.MF"))
        assertTrue(entries.containsKey("META-INF/CERT.SF"))
        assertTrue(entries.containsKey("META-INF/CERT.RSA"))

        // 1. Verify DEX header, file size, SHA-1 signature, and Adler32 checksum
        val dex = entries["classes.dex"]!!
        val magic = String(dex.copyOfRange(0, 8), Charsets.US_ASCII)
        assertTrue("Expected valid dex035+ header, got $magic", magic.startsWith("dex\n0"))

        val dexBuf = ByteBuffer.wrap(dex).order(ByteOrder.LITTLE_ENDIAN)
        val storedChecksum = dexBuf.getInt(8).toLong() and 0xFFFFFFFFL
        val storedSha1 = dex.copyOfRange(12, 32)
        val storedFileSize = dexBuf.getInt(32)
        assertEquals(dex.size, storedFileSize)

        val actualSha1 = MessageDigest.getInstance("SHA-1").digest(dex.copyOfRange(32, dex.size))
        assertArrayEquals("DEX SHA-1 signature must match payload", actualSha1, storedSha1)

        val adler = Adler32()
        adler.update(dex, 12, dex.size - 12)
        assertEquals("DEX Adler32 checksum must match", adler.value, storedChecksum)

        // Verify user strings & activity class descriptor compiled into DEX
        val dexUtf8 = String(dex, Charsets.UTF_8)
        assertTrue(dexUtf8.contains("Lcom/user/calculator/MainActivity;"))
        assertTrue(dexUtf8.contains("QuickCalc booted"))
        assertTrue(dexUtf8.contains("Add One"))

        // Verify never contains KotlinDroid's own host package name
        assertFalse("Compiled APK must NOT contain host IDE package", dexUtf8.contains("xrtkvo"))

        // 2. Verify Binary AndroidManifest.xml (AXML magic 0x0003)
        val manifest = entries["AndroidManifest.xml"]!!
        val mBuf = ByteBuffer.wrap(manifest).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0x0003.toShort(), mBuf.getShort(0))
        assertEquals(manifest.size, mBuf.getInt(4))

        // 3. Verify Binary resources.arsc (RES_TABLE_TYPE 0x0002)
        val arsc = entries["resources.arsc"]!!
        val aBuf = ByteBuffer.wrap(arsc).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0x0002.toShort(), aBuf.getShort(0))
        assertEquals(arsc.size, aBuf.getInt(4))

        // 4. Verify PNG launcher icon signature
        val png = entries[launcherIconKey!!]!!
        assertEquals(0x89.toByte(), png[0])
        assertEquals('P'.code.toByte(), png[1])
        assertEquals('N'.code.toByte(), png[2])
        assertEquals('G'.code.toByte(), png[3])

        // 5. Verify APK Signature Scheme v2 Signing Block & ApkVerifier V1+V2 validation
        val apkUtf8 = String(result.apkBytes, Charsets.ISO_8859_1)
        assertTrue("APK must contain APK Signature Scheme v2 block", apkUtf8.contains("APK Sig Block 42"))
        val tmpApk = File.createTempFile("real_calc_verified_", ".apk")
        try {
            tmpApk.writeBytes(result.apkBytes)
            val verifyRes = ApkVerifier.Builder(tmpApk).setMinCheckedPlatformVersion(21).build().verify()
            assertTrue("ApkVerifier errors: ${verifyRes.errors}", verifyRes.isVerified)
            assertTrue(verifyRes.isVerifiedUsingV1Scheme)
            assertTrue(verifyRes.isVerifiedUsingV2Scheme)
        } finally {
            tmpApk.delete()
        }
    }

    @Test
    fun `changing user code, app name, and package produces genuinely different DEX, Manifest, ARSC, and APK bytes`() {
        val projA = makeProject(
            applicationId = "com.alpha.notes",
            appName = "AlphaNotes",
            ktCode = """
                package com.alpha.notes
                import android.app.Activity
                import android.os.Bundle
                import android.widget.TextView
                class MainActivity : Activity() {
                    override fun onCreate(savedInstanceState: Bundle?) {
                        super.onCreate(savedInstanceState)
                        setContentView(TextView(this).apply { text = "Screen Alpha Greeting" })
                    }
                }
            """.trimIndent()
        )

        val projB = makeProject(
            applicationId = "com.beta.tracker",
            appName = "BetaTracker",
            ktCode = """
                package com.beta.tracker
                import android.app.Activity
                import android.os.Bundle
                import android.widget.Button
                import android.widget.TextView
                class MainActivity : Activity() {
                    override fun onCreate(savedInstanceState: Bundle?) {
                        super.onCreate(savedInstanceState)
                        val b = Button(this).apply {
                            text = "Go Beta"
                            setOnClickListener { println("Beta Clicked") }
                        }
                        val tv = TextView(this).apply { text = "Completely Different Beta Screen" }
                        setContentView(b)
                        println(tv.text)
                    }
                }
            """.trimIndent()
        )

        val apkA = RealApkBuilder.buildApk(context = null, files = projA, variant = "debug")
        val apkB = RealApkBuilder.buildApk(context = null, files = projB, variant = "debug")

        assertEquals("com.alpha.notes", apkA.spec.applicationId)
        assertEquals("com.beta.tracker", apkB.spec.applicationId)
        assertFalse("APKs for different projects must differ", apkA.apkBytes.contentEquals(apkB.apkBytes))

        val entriesA = readZipEntries(apkA.apkBytes)
        val entriesB = readZipEntries(apkB.apkBytes)

        assertFalse(entriesA["classes.dex"]!!.contentEquals(entriesB["classes.dex"]!!))
        assertFalse(entriesA["AndroidManifest.xml"]!!.contentEquals(entriesB["AndroidManifest.xml"]!!))
        assertFalse(entriesA["resources.arsc"]!!.contentEquals(entriesB["resources.arsc"]!!))
        val iconA = entriesA.entries.first { it.key.startsWith("res/mipmap-xxxhdpi") && it.key.endsWith("ic_launcher.png") }.value
        val iconB = entriesB.entries.first { it.key.startsWith("res/mipmap-xxxhdpi") && it.key.endsWith("ic_launcher.png") }.value
        assertFalse(iconA.contentEquals(iconB))
    }

    @Test
    fun `StudioViewModel updateActiveFileContent immediately reflects in compiled workspace`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = StudioViewModel(app)

        val customFile = ProjectFile(
            path = "app/src/main/java/com/example/live/MainActivity.kt",
            name = "MainActivity.kt",
            content = """
                package com.example.live
                import android.app.Activity
                import android.os.Bundle
                import android.widget.TextView
                class MainActivity : Activity() {
                    override fun onCreate(savedInstanceState: Bundle?) {
                        super.onCreate(savedInstanceState)
                        setContentView(TextView(this).apply { text = "Initial Unedited Text" })
                    }
                }
            """.trimIndent()
        )
        viewModel.openFile(customFile)
        viewModel.updateActiveFileContent(
            """
                package com.example.live
                import android.app.Activity
                import android.os.Bundle
                import android.widget.TextView
                class MainActivity : Activity() {
                    override fun onCreate(savedInstanceState: Bundle?) {
                        super.onCreate(savedInstanceState)
                        setContentView(TextView(this).apply { text = "Edited By User Right Now" })
                    }
                }
            """.trimIndent()
        )

        val effective = viewModel.getEffectiveWorkspaceFiles()
        val updatedEntry = effective.first { it.path == customFile.path }
        val standaloneProject = makeProject(
            applicationId = "com.example.live",
            appName = "LiveEditApp",
            ktCode = updatedEntry.content
        )
        val compiled = RealApkBuilder.buildApk(context = null, files = standaloneProject, variant = "debug")
        val dexUtf8 = String(compiled.dexResult.dexBytes, Charsets.UTF_8)
        assertTrue(dexUtf8.contains("Edited By User Right Now"))
        assertFalse(dexUtf8.contains("Initial Unedited Text"))
    }

    @Test
    fun `offline library catalog provides 100+ libraries across Kotlin, AAR, JAR, C++ NDK, and Rust and emits Multi-DEX APK`() {
        val catalog = OfflineLibraryCatalog.buildAllModules()

        // Minimum 100 offline libraries required
        assertTrue("Expected >= 100 offline libraries, got ${catalog.size}", catalog.size >= 100)

        val aarCount = catalog.count { it.sourceFormat == ".aar" }
        val jarCount = catalog.count { it.sourceFormat == ".jar" }
        val cppCount = catalog.count { it.sourceFormat == "c++" }
        val rustCount = catalog.count { it.sourceFormat == "rust" }

        assertTrue("Expected >= 20 .aar libraries, got $aarCount", aarCount >= 20)
        assertTrue("Expected >= 40 Kotlin/Java .jar libraries, got $jarCount", jarCount >= 40)
        assertTrue("Expected >= 15 C++ NDK libraries, got $cppCount", cppCount >= 15)
        assertTrue("Expected >= 15 Rust crates, got $rustCount", rustCount >= 15)

        // Include a custom workspace .dex file to verify extra DEX files are packaged sequentially (classes2.dex)
        val customDex = RealDexCompiler.compileLibraryClasses(
            packagePrefix = "com.user.custom",
            libraryClasses = listOf("CustomPluginEngine" to "Custom User DEX Plugin v1.0")
        )
        val extraDexFile = ProjectFile(
            path = "app/libs/plugin_extra.dex",
            name = "plugin_extra.dex",
            content = RealApkBuilder.encodeBinaryContent(customDex.dexBytes),
            isBinary = true
        )

        val files = makeProject(
            applicationId = "com.user.multidexapp",
            appName = "MultiDexApp",
            ktCode = """
                package com.user.multidexapp
                import android.app.Activity
                import android.os.Bundle
                import android.widget.TextView
                class MainActivity : Activity() {
                    override fun onCreate(savedInstanceState: Bundle?) {
                        super.onCreate(savedInstanceState)
                        setContentView(TextView(this).apply { text = "MultiDex Ready" })
                    }
                }
            """.trimIndent()
        ) + extraDexFile

        val result = RealApkBuilder.buildApk(
            context = null,
            files = files,
            variant = "debug",
            enabledModules = catalog
        )

        val entries = readZipEntries(result.apkBytes)
        assertTrue(entries.containsKey("classes.dex"))
        assertTrue(entries.containsKey("classes2.dex"))
        assertTrue(entries.containsKey("assets/libraries_manifest.json"))

        // Validate every single DEX file has valid dex header, fileSize, SHA-1 & Adler32
        listOf("classes.dex", "classes2.dex").forEach { dexName ->
            val bytes = entries[dexName]!!
            assertTrue(String(bytes.copyOfRange(0, 8), Charsets.US_ASCII).startsWith("dex\n0"))
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals(bytes.size, buf.getInt(32))
            val actualSha1 = MessageDigest.getInstance("SHA-1").digest(bytes.copyOfRange(32, bytes.size))
            assertArrayEquals("$dexName SHA-1 mismatch", actualSha1, bytes.copyOfRange(12, 32))
            val adler = Adler32().apply { update(bytes, 12, bytes.size - 12) }
            assertEquals("$dexName Adler32 mismatch", adler.value, buf.getInt(8).toLong() and 0xFFFFFFFFL)
        }

        val dex2Str = String(entries["classes2.dex"]!!, Charsets.UTF_8)
        assertTrue(dex2Str.contains("Lcom/user/custom/CustomPluginEngine;"))
        val manifestJson = String(entries["assets/libraries_manifest.json"]!!, Charsets.UTF_8)
        assertTrue(manifestJson.contains("\"enabledLibraryCount\": ${catalog.count { it.isEnabled }}"))
    }
}
