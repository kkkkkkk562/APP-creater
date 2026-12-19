package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.android.apksig.ApkVerifier
import com.example.compiler.RealApkBuilder
import com.example.data.model.DiagnosticSeverity
import com.example.data.model.ProjectFile
import com.example.data.repository.OfflineSdkLibraryEngine
import com.example.data.repository.OfficialAndroidSdkManager
import com.example.data.repository.SdkInstallStatus
import com.example.data.repository.SdkLicenseInfo
import com.example.data.repository.StarterTemplateRegistry
import com.example.data.util.OfflineBuildInspector
import com.example.ui.StudioViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private fun seedMinimalValidSdk(context: Context) {
        val sdkRoot = OfficialAndroidSdkManager.getSdkRootDir(context)
        fun createZipJar(target: File, entryName: String) {
            target.parentFile?.mkdirs()
            ByteArrayOutputStream().use { baos ->
                ZipOutputStream(baos).use { zos ->
                    zos.putNextEntry(ZipEntry(entryName))
                    zos.write(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
                    zos.closeEntry()
                }
                target.writeBytes(baos.toByteArray())
            }
        }
        File(sdkRoot, "repository/repository2-1.xml").apply {
            parentFile?.mkdirs()
            writeText("<sdk:sdk-repository xmlns:sdk=\"http://schemas.android.com/sdk/android/repository/01\"/>")
        }
        OfficialAndroidSdkManager.acceptAndroidSdkLicense(
            context,
            SdkLicenseInfo(
                licenseId = OfficialAndroidSdkManager.ANDROID_SDK_LICENSE_ID,
                licenseText = "Android SDK License Terms",
                sha1Hash = "24333f8a63b6825ea9c5514f83c2829b004d1fee",
                isAcceptedOnDisk = true
            )
        )
        createZipJar(File(sdkRoot, "platforms/android-35/android.jar"), "android/app/Activity.class")
        File(sdkRoot, "platforms/android-35/build.prop").apply {
            parentFile?.mkdirs()
            writeText("ro.build.version.sdk=35\n")
        }
        File(sdkRoot, "platforms/android-35/source.properties").apply {
            parentFile?.mkdirs()
            writeText("Pkg.Revision=2\nAndroidVersion.ApiLevel=35\n")
        }
        File(sdkRoot, "build-tools/35.0.0/source.properties").apply {
            parentFile?.mkdirs()
            writeText("Pkg.Revision=35.0.0\n")
        }
        createZipJar(File(sdkRoot, "build-tools/35.0.0/core-lambda-stubs.jar"), "java/lang/invoke/LambdaMetafactory.class")
        createZipJar(File(sdkRoot, "build-tools/35.0.0/lib/d8.jar"), "com/android/tools/r8/D8.class")
        OfficialAndroidSdkManager.getArm64Aapt2File(context).apply {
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
    }

    private fun makeFastRealJavaAppFiles(): List<ProjectFile> = listOf(
        ProjectFile(
            path = "app/build.gradle.kts",
            name = "build.gradle.kts",
            content = """
                plugins { id("com.android.application") }
                android {
                    namespace = "com.example.fastjava"
                    compileSdk = 35
                    defaultConfig {
                        applicationId = "com.example.fastjava"
                        minSdk = 24
                        targetSdk = 35
                        versionCode = 1
                        versionName = "1.0"
                    }
                }
            """.trimIndent()
        ),
        ProjectFile(
            path = "app/src/main/res/values/strings.xml",
            name = "strings.xml",
            content = "<resources><string name=\"app_name\">FastJava</string></resources>"
        ),
        ProjectFile(
            path = "app/src/main/AndroidManifest.xml",
            name = "AndroidManifest.xml",
            content = """
                <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.example.fastjava">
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
            path = "app/src/main/java/com/example/fastjava/MainActivity.java",
            name = "MainActivity.java",
            content = """
                package com.example.fastjava;
                import android.app.Activity;
                import android.os.Bundle;
                import android.widget.TextView;
                public class MainActivity extends Activity {
                    @Override
                    protected void onCreate(Bundle savedInstanceState) {
                        super.onCreate(savedInstanceState);
                        TextView tv = new TextView(this);
                        tv.setText("Fast Java APK Ready");
                        setContentView(tv);
                    }
                }
            """.trimIndent()
        )
    )

    @Test
    fun `MainActivity launch and transition to StudioScreen`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).create()
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val activity = controller.get()
        assertNotNull(activity)
        assertEquals("KotlinDroid", activity.getString(R.string.app_name))
    }

    @Test
    fun `StudioViewModel preserves installed SDK across restart and syncs Gradle Wrapper to SDK`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        OfficialAndroidSdkManager.clearAllSdkFiles(app)
        seedMinimalValidSdk(app)

        val restartedVm = StudioViewModel(app)
        val deadline = System.currentTimeMillis() + 10_000L
        while (restartedVm.uiState.value.sdkReport?.status != SdkInstallStatus.READY && System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(25)
        }
        assertEquals(SdkInstallStatus.READY, restartedVm.uiState.value.sdkReport?.status)

        restartedVm.syncGradle()
        val syncDeadline = System.currentTimeMillis() + 10_000L
        while (restartedVm.uiState.value.isSyncingGradle && System.currentTimeMillis() < syncDeadline) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(25)
        }
        assertFalse(restartedVm.uiState.value.isSyncingGradle)
        val sdkMeta = OfflineSdkLibraryEngine.readSdkGradleMetadata(OfficialAndroidSdkManager.getSdkRootDir(app))
        assertTrue("Gradle wrapper should be wired into android-sdk/gradle", sdkMeta.isWiredToSdk)
    }

    @Test
    fun `OfflineBuildInspector passes valid XML and flags malformed XML`() {
        val validXml = ProjectFile(
            path = "app/src/main/res/values/strings.xml",
            name = "strings.xml",
            content = """
                <?xml version="1.0" encoding="utf-8"?>
                <resources>
                    <string name="app_name">My App</string>
                </resources>
            """.trimIndent()
        )
        val validLayout = ProjectFile(
            path = "app/src/main/res/layout/activity_main.xml",
            name = "activity_main.xml",
            content = """
                <?xml version="1.0" encoding="utf-8"?>
                <LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
                    android:layout_width="match_parent"
                    android:layout_height="match_parent">
                    <TextView android:text="@string/app_name"
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content" />
                </LinearLayout>
            """.trimIndent()
        )
        assertTrue(OfflineBuildInspector.inspectProject(listOf(validXml, validLayout)).isEmpty())

        val brokenXml = ProjectFile(
            path = "app/src/main/res/values/broken.xml",
            name = "broken.xml",
            content = "<resources><string name=\"a\">unclosed</resources>"
        )
        val issues = OfflineBuildInspector.inspectProject(listOf(brokenXml))
        assertTrue(issues.any { it.severity == DiagnosticSeverity.ERROR && it.fileName == "broken.xml" })
    }

    @Test
    fun `fast Java project compiles into valid signed APK on host toolchain`() {
        val files = makeFastRealJavaAppFiles()
        val result = RealApkBuilder.buildApk(context = null, files = files, variant = "debug")
        val tmp = File.createTempFile("fast_java_test_", ".apk")
        try {
            tmp.writeBytes(result.apkBytes)
            val verification = ApkVerifier.Builder(tmp).setMinCheckedPlatformVersion(21).build().verify()
            assertTrue("Errors: ${verification.errors}", verification.isVerified)
            assertTrue(verification.isVerifiedUsingV1Scheme)
            assertTrue(verification.isVerifiedUsingV2Scheme)
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun `applying starter template updates workspace with Gradle wrapper files`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = StudioViewModel(app)
        val template = StarterTemplateRegistry.getAllTemplates().first()
        vm.applyStarterTemplate(template, "DemoProject", "com.example.demoproject")

        val deadline = System.currentTimeMillis() + 5_000L
        while (vm.uiState.value.files.none { it.path == "settings.gradle.kts" } && System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        val paths = vm.uiState.value.files.map { it.path }.toSet()
        assertTrue(paths.contains("gradlew"))
        assertTrue(paths.contains("gradle/wrapper/gradle-wrapper.properties"))
    }
}
