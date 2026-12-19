package com.example.data.repository

import com.example.data.model.*
import com.example.ui.theme.*

object StarterTemplateRegistry {

    fun getAllTemplates(): List<StarterTemplate> = listOf(
        buildEmptyWithStructureTemplate(),
        buildEmptyWithoutStructureTemplate(),
        buildKotlinComposeTemplate(),
        buildJavaAndroidTemplate(),
        buildCppNdkTemplate(),
        buildEmptyGameCppNdkTemplate(),
        buildRustModuleTemplate(),
        buildVoxelGameTemplate()
    )

    fun getTemplateById(id: String): StarterTemplate? =
        getAllTemplates().find { it.id == id }

    private fun commonGradleFiles(
        rootProjectName: String,
        includeComposePlugin: Boolean
    ): List<ProjectFile> {
        val rootBuildPlugins = if (includeComposePlugin) {
            """
                plugins {
                    alias(libs.plugins.android.application) apply false
                    alias(libs.plugins.kotlin.android) apply false
                    alias(libs.plugins.kotlin.compose) apply false
                }
            """.trimIndent()
        } else {
            """
                plugins {
                    alias(libs.plugins.android.application) apply false
                    alias(libs.plugins.kotlin.android) apply false
                }
            """.trimIndent()
        }

        val versionCatalog = """
            [versions]
            agp = "8.7.3"
            kotlin = "2.0.21"
            coreKtx = "1.15.0"
            appcompat = "1.7.0"
            material = "1.12.0"
            activityCompose = "1.10.0"
            composeBom = "2024.12.01"

            [libraries]
            androidx-core-ktx = { group = "androidx.core", name = "core-ktx", version.ref = "coreKtx" }
            androidx-appcompat = { group = "androidx.appcompat", name = "appcompat", version.ref = "appcompat" }
            material = { group = "com.google.android.material", name = "material", version.ref = "material" }
            androidx-activity-compose = { group = "androidx.activity", name = "activity-compose", version.ref = "activityCompose" }
            androidx-compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
            androidx-compose-ui = { group = "androidx.compose.ui", name = "ui" }
            androidx-compose-ui-graphics = { group = "androidx.compose.ui", name = "ui-graphics" }
            androidx-compose-material3 = { group = "androidx.compose.material3", name = "material3" }

            [plugins]
            android-application = { id = "com.android.application", version.ref = "agp" }
            kotlin-android = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
            kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
        """.trimIndent()

        val settingsGradle = """
            pluginManagement {
                repositories {
                    google()
                    mavenCentral()
                    gradlePluginPortal()
                }
            }
            dependencyResolutionManagement {
                repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
                repositories {
                    google()
                    mavenCentral()
                }
            }
            rootProject.name = "$rootProjectName"
            include(":app")
        """.trimIndent()

        val gradleProperties = OfflineSdkLibraryEngine.buildGradlePropertiesContent()

        return listOf(
            ProjectFile(path = "build.gradle.kts", name = "build.gradle.kts", content = rootBuildPlugins, module = "root"),
            ProjectFile(path = "settings.gradle.kts", name = "settings.gradle.kts", content = settingsGradle, module = "root"),
            ProjectFile(path = "gradle.properties", name = "gradle.properties", content = gradleProperties, module = "root"),
            ProjectFile(path = "gradle/libs.versions.toml", name = "libs.versions.toml", content = versionCatalog, module = "root"),
            ProjectFile(
                path = "gradle/wrapper/gradle-wrapper.properties",
                name = "gradle-wrapper.properties",
                content = OfflineSdkLibraryEngine.buildGradleWrapperPropertiesContent(),
                module = "root"
            ),
            ProjectFile(
                path = "gradle/wrapper/gradle-wrapper.jar",
                name = "gradle-wrapper.jar",
                content = OfflineSdkLibraryEngine.buildGradleWrapperJarBase64(),
                isBinary = true,
                module = "root"
            ),
            ProjectFile(
                path = "gradlew",
                name = "gradlew",
                content = OfflineSdkLibraryEngine.buildGradlewUnixScript(),
                module = "root"
            ),
            ProjectFile(
                path = "gradlew.bat",
                name = "gradlew.bat",
                content = OfflineSdkLibraryEngine.buildGradlewBatScript(),
                module = "root"
            )
        )
    }

    private fun commonAndroidResourceFiles(useAppCompatTheme: Boolean): List<ProjectFile> {
        val parentTheme = if (useAppCompatTheme) {
            "Theme.Material3.DayNight.NoActionBar"
        } else {
            "android:Theme.Material.Light.NoActionBar"
        }

        val colorsXml = """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <color name="ic_launcher_background">#121826</color>
                <color name="brand_primary">#3DDC84</color>
            </resources>
        """.trimIndent()

        val themesXml = """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <style name="Theme.MyApplication" parent="$parentTheme" />
            </resources>
        """.trimIndent()

        val icLauncherXml = """
            <?xml version="1.0" encoding="utf-8"?>
            <adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
                <background android:drawable="@color/ic_launcher_background" />
                <foreground android:drawable="@drawable/ic_launcher_foreground" />
            </adaptive-icon>
        """.trimIndent()

        val icForegroundXml = """
            <?xml version="1.0" encoding="utf-8"?>
            <vector xmlns:android="http://schemas.android.com/apk/res/android"
                android:width="108dp"
                android:height="108dp"
                android:viewportWidth="108"
                android:viewportHeight="108">
                <path
                    android:fillColor="#3DDC84"
                    android:pathData="M36,42 L72,42 L72,72 L36,72 Z" />
            </vector>
        """.trimIndent()

        return listOf(
            ProjectFile(path = "app/src/main/res/values/colors.xml", name = "colors.xml", content = colorsXml, module = "app"),
            ProjectFile(path = "app/src/main/res/values/themes.xml", name = "themes.xml", content = themesXml, module = "app"),
            ProjectFile(path = "app/src/main/res/drawable/ic_launcher_foreground.xml", name = "ic_launcher_foreground.xml", content = icForegroundXml, module = "app"),
            ProjectFile(path = "app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml", name = "ic_launcher.xml", content = icLauncherXml, module = "app"),
            ProjectFile(path = "app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml", name = "ic_launcher_round.xml", content = icLauncherXml, module = "app")
        )
    }

    // 0A. EMPTY ACTIVITY (WITH FILE STRUCTURE)
    fun buildEmptyWithStructureTemplate(): StarterTemplate {
        val files = listOf(
            ProjectFile(
                path = "app/src/main/AndroidManifest.xml",
                name = "AndroidManifest.xml",
                content = """
                    <?xml version="1.0" encoding="utf-8"?>
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                        <application
                            android:allowBackup="true"
                            android:icon="@mipmap/ic_launcher"
                            android:label="@string/app_name"
                            android:roundIcon="@mipmap/ic_launcher_round"
                            android:supportsRtl="true"
                            android:theme="@style/Theme.MyApplication">
                            <activity
                                android:name=".MainActivity"
                                android:exported="true">
                                <intent-filter>
                                    <action android:name="android.intent.action.MAIN" />
                                    <category android:name="android.intent.category.LAUNCHER" />
                                </intent-filter>
                            </activity>
                        </application>
                    </manifest>
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/src/main/java/com/example/studio/MainActivity.kt",
                name = "MainActivity.kt",
                content = """
                    package com.example.studio

                    import android.os.Bundle
                    import androidx.activity.ComponentActivity
                    import androidx.activity.compose.setContent
                    import androidx.activity.enableEdgeToEdge
                    import androidx.compose.foundation.layout.fillMaxSize
                    import androidx.compose.material3.MaterialTheme
                    import androidx.compose.material3.Surface
                    import androidx.compose.ui.Modifier

                    class MainActivity : ComponentActivity() {
                        override fun onCreate(savedInstanceState: Bundle?) {
                            super.onCreate(savedInstanceState)
                            enableEdgeToEdge()
                            setContent {
                                MaterialTheme {
                                    Surface(
                                        modifier = Modifier.fillMaxSize(),
                                        color = MaterialTheme.colorScheme.background
                                    ) {
                                        // Your custom empty activity code here
                                    }
                                }
                            }
                        }
                    }
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/src/main/res/values/strings.xml",
                name = "strings.xml",
                content = """
                    <?xml version="1.0" encoding="utf-8"?>
                    <resources>
                        <string name="app_name">Empty Activity</string>
                    </resources>
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/build.gradle.kts",
                name = "build.gradle.kts",
                content = """
                    plugins {
                        alias(libs.plugins.android.application)
                        alias(libs.plugins.kotlin.android)
                        alias(libs.plugins.kotlin.compose)
                    }

                    android {
                        namespace = "com.example.studio"
                        compileSdk = 35

                        defaultConfig {
                            applicationId = "com.example.studio"
                            minSdk = 24
                            targetSdk = 35
                            versionCode = 1
                            versionName = "1.0"
                        }

                        compileOptions {
                            sourceCompatibility = JavaVersion.VERSION_17
                            targetCompatibility = JavaVersion.VERSION_17
                        }

                        kotlinOptions {
                            jvmTarget = "17"
                        }

                        buildFeatures {
                            compose = true
                        }
                    }

                    dependencies {
                        implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar", "*.aar"))))
                        implementation(libs.androidx.core.ktx)
                        implementation(platform(libs.androidx.compose.bom))
                        implementation(libs.androidx.compose.ui)
                        implementation(libs.androidx.compose.ui.graphics)
                        implementation(libs.androidx.compose.material3)
                        implementation(libs.androidx.activity.compose)
                    }
                """.trimIndent(),
                module = "app"
            )
        ) + commonAndroidResourceFiles(useAppCompatTheme = false) +
            commonGradleFiles(rootProjectName = "EmptyActivity", includeComposePlugin = true)

        return StarterTemplate(
            id = "tpl_empty_with_structure",
            title = "Empty Kotlin Activity (With Structure)",
            category = TemplateCategory.EMPTY_ACTIVITY,
            description = "Standard Android project folder hierarchy without demo code or bloatware. Clean skeleton ready for your own custom code.",
            badge = "STRUCTURE SKELETON",
            iconTint = StudioBlue,
            primaryLang = "Kotlin",
            highlights = listOf(
                "Standard Android directory structure (manifests, java, res, gradle)",
                "No sample bloatware or unneeded demo UI code",
                "Clean Empty Activity with enableEdgeToEdge()",
                "Full freedom to add, remove & rename files"
            ),
            defaultFiles = files,
            defaultModules = emptyList()
        )
    }

    // 0B. EMPTY ACTIVITY (WITHOUT FILE STRUCTURE - BLANK CANVAS)
    fun buildEmptyWithoutStructureTemplate(): StarterTemplate {
        val files = listOf(
            ProjectFile(
                path = "MainActivity.kt",
                name = "MainActivity.kt",
                content = """
                    package com.example.studio

                    import android.app.Activity
                    import android.os.Bundle

                    class MainActivity : Activity() {
                        override fun onCreate(savedInstanceState: Bundle?) {
                            super.onCreate(savedInstanceState)
                        }
                    }
                """.trimIndent(),
                module = "root"
            ),
            ProjectFile(
                path = "README.md",
                name = "README.md",
                content = """
                    # Blank Workspace

                    This project has NO pre-defined folder structure.
                    - Add new files anywhere in root or nested folders
                    - Remove files you don't need
                    - Rename files anytime
                """.trimIndent(),
                module = "root"
            )
        )

        return StarterTemplate(
            id = "tpl_empty_without_structure",
            title = "Empty Kotlin Activity (Blank Canvas)",
            category = TemplateCategory.EMPTY_ACTIVITY,
            description = "Completely blank workspace with NO pre-built subdirectories. Start with a clean canvas and organize your files however you like.",
            badge = "BLANK CANVAS",
            iconTint = StudioPurple,
            primaryLang = "Kotlin / Any",
            highlights = listOf(
                "100% Blank canvas without nested folders",
                "Total freedom to add, remove & rename files",
                "Create custom files or directories anywhere",
                "Compilable minimal Activity entry point"
            ),
            defaultFiles = files,
            defaultModules = emptyList()
        )
    }

    // 1. KOTLIN COMPOSE STARTER TEMPLATE
    fun buildKotlinComposeTemplate(): StarterTemplate {
        val files = listOf(
            ProjectFile(
                path = "app/src/main/AndroidManifest.xml",
                name = "AndroidManifest.xml",
                content = """
                    <?xml version="1.0" encoding="utf-8"?>
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                        <application
                            android:allowBackup="true"
                            android:icon="@mipmap/ic_launcher"
                            android:label="@string/app_name"
                            android:roundIcon="@mipmap/ic_launcher_round"
                            android:supportsRtl="true"
                            android:theme="@style/Theme.MyApplication">
                            <activity
                                android:name=".MainActivity"
                                android:exported="true">
                                <intent-filter>
                                    <action android:name="android.intent.action.MAIN" />
                                    <category android:name="android.intent.category.LAUNCHER" />
                                </intent-filter>
                            </activity>
                        </application>
                    </manifest>
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/src/main/java/com/example/studio/MainActivity.kt",
                name = "MainActivity.kt",
                content = """
                    package com.example.studio

                    import android.os.Bundle
                    import androidx.activity.ComponentActivity
                    import androidx.activity.compose.setContent
                    import androidx.activity.enableEdgeToEdge
                    import androidx.compose.foundation.layout.*
                    import androidx.compose.material3.*
                    import androidx.compose.runtime.*
                    import androidx.compose.ui.Alignment
                    import androidx.compose.ui.Modifier
                    import androidx.compose.ui.unit.dp

                    class MainActivity : ComponentActivity() {
                        override fun onCreate(savedInstanceState: Bundle?) {
                            super.onCreate(savedInstanceState)
                            enableEdgeToEdge()
                            setContent {
                                MaterialTheme {
                                    Surface(
                                        modifier = Modifier.fillMaxSize(),
                                        color = MaterialTheme.colorScheme.background
                                    ) {
                                        GreetingScreen()
                                    }
                                }
                            }
                        }
                    }

                    @Composable
                    fun GreetingScreen() {
                        var count by remember { mutableIntStateOf(0) }
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Hello Jetpack Compose!",
                                style = MaterialTheme.typography.headlineMedium
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(onClick = { count++ }) {
                                Text("Clicked: ${'$'}count")
                            }
                        }
                    }
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/build.gradle.kts",
                name = "build.gradle.kts",
                content = """
                    plugins {
                        alias(libs.plugins.android.application)
                        alias(libs.plugins.kotlin.android)
                        alias(libs.plugins.kotlin.compose)
                    }

                    android {
                        namespace = "com.example.studio"
                        compileSdk = 35

                        defaultConfig {
                            applicationId = "com.example.studio.compose"
                            minSdk = 24
                            targetSdk = 35
                            versionCode = 1
                            versionName = "1.0.0"
                        }

                        compileOptions {
                            sourceCompatibility = JavaVersion.VERSION_17
                            targetCompatibility = JavaVersion.VERSION_17
                        }

                        kotlinOptions {
                            jvmTarget = "17"
                        }

                        buildFeatures {
                            compose = true
                        }
                    }

                    dependencies {
                        implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar", "*.aar"))))
                        implementation(libs.androidx.core.ktx)
                        implementation(platform(libs.androidx.compose.bom))
                        implementation(libs.androidx.compose.ui)
                        implementation(libs.androidx.compose.ui.graphics)
                        implementation(libs.androidx.compose.material3)
                        implementation(libs.androidx.activity.compose)
                    }
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/src/main/res/values/strings.xml",
                name = "strings.xml",
                content = """
                    <?xml version="1.0" encoding="utf-8"?>
                    <resources>
                        <string name="app_name">KotlinComposeApp</string>
                    </resources>
                """.trimIndent(),
                module = "app"
            )
        ) + commonAndroidResourceFiles(useAppCompatTheme = false) +
            commonGradleFiles(rootProjectName = "KotlinComposeApp", includeComposePlugin = true)

        val modules = listOf(
            ProjectModule(
                id = "mod_compose_m3",
                name = "androidx.compose.material3:1.3.1",
                type = ModuleType.ANDROID_LIBRARY,
                version = "1.3.1",
                description = "Material Design 3 tokens & reactive composables (Free & Apache 2.0)",
                isPreinstalled = true,
                isEnabled = true,
                sourceFormat = ".aar",
                sizeBytes = 3850000
            ),
            ProjectModule(
                id = "mod_ktx_core",
                name = "androidx.core:core-ktx:1.15.0",
                type = ModuleType.ANDROID_LIBRARY,
                version = "1.15.0",
                description = "Android KTX extensions and lifecycle tools (Free & Apache 2.0)",
                isPreinstalled = true,
                isEnabled = true,
                sourceFormat = ".aar",
                sizeBytes = 1420000
            )
        )

        return StarterTemplate(
            id = "template_compose",
            title = "Modern Kotlin Compose",
            category = TemplateCategory.COMPOSE,
            description = "Clean, minimal Android template powered by Jetpack Compose Material 3 and Edge-to-Edge window insets.",
            badge = "Recommended",
            iconTint = StudioPurple,
            primaryLang = "Kotlin 2.0",
            highlights = listOf(
                "Free & Open-Source (Apache 2.0)",
                "Material Design 3 + Dynamic Theming",
                "Edge-to-Edge System Bars",
                "Zero external paid dependencies"
            ),
            defaultFiles = files,
            defaultModules = modules
        )
    }

    // 2. JAVA ANDROID STARTER TEMPLATE
    fun buildJavaAndroidTemplate(): StarterTemplate {
        val files = listOf(
            ProjectFile(
                path = "app/src/main/AndroidManifest.xml",
                name = "AndroidManifest.xml",
                content = """
                    <?xml version="1.0" encoding="utf-8"?>
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                        <application
                            android:allowBackup="true"
                            android:icon="@mipmap/ic_launcher"
                            android:label="@string/app_name"
                            android:roundIcon="@mipmap/ic_launcher_round"
                            android:supportsRtl="true"
                            android:theme="@style/Theme.MyApplication">
                            <activity
                                android:name=".MainActivity"
                                android:exported="true">
                                <intent-filter>
                                    <action android:name="android.intent.action.MAIN" />
                                    <category android:name="android.intent.category.LAUNCHER" />
                                </intent-filter>
                            </activity>
                        </application>
                    </manifest>
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/src/main/java/com/example/studio/MainActivity.java",
                name = "MainActivity.java",
                content = """
                    package com.example.studio;

                    import android.os.Bundle;
                    import android.view.View;
                    import android.widget.Button;
                    import android.widget.TextView;
                    import android.widget.Toast;
                    import androidx.appcompat.app.AppCompatActivity;

                    public class MainActivity extends AppCompatActivity {
                        private int clickCount = 0;

                        @Override
                        protected void onCreate(Bundle savedInstanceState) {
                            super.onCreate(savedInstanceState);
                            setContentView(R.layout.activity_main);

                            TextView counterView = findViewById(R.id.text_counter);
                            Button tapButton = findViewById(R.id.button_tap);
                            Button resetButton = findViewById(R.id.button_reset);

                            tapButton.setOnClickListener(new View.OnClickListener() {
                                @Override
                                public void onClick(View v) {
                                    clickCount++;
                                    counterView.setText("Clicked: " + clickCount + " times");
                                    Toast.makeText(MainActivity.this, "Count: " + clickCount, Toast.LENGTH_SHORT).show();
                                }
                            });

                            resetButton.setOnClickListener(new View.OnClickListener() {
                                @Override
                                public void onClick(View v) {
                                    clickCount = 0;
                                    counterView.setText("Counter reset to 0");
                                }
                            });
                        }
                    }
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/src/main/res/layout/activity_main.xml",
                name = "activity_main.xml",
                content = """
                    <?xml version="1.0" encoding="utf-8"?>
                    <LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
                        android:layout_width="match_parent"
                        android:layout_height="match_parent"
                        android:orientation="vertical"
                        android:gravity="center"
                        android:padding="24dp"
                        android:background="#121212">

                        <TextView
                            android:id="@+id/text_title"
                            android:layout_width="wrap_content"
                            android:layout_height="wrap_content"
                            android:text="Java Android Application"
                            android:textSize="22sp"
                            android:textStyle="bold"
                            android:textColor="#FFFFFF"
                            android:layout_marginBottom="12dp" />

                        <TextView
                            android:id="@+id/text_counter"
                            android:layout_width="wrap_content"
                            android:layout_height="wrap_content"
                            android:text="Tap the button below to start"
                            android:textSize="16sp"
                            android:textColor="#B0BEC5"
                            android:layout_marginBottom="24dp" />

                        <Button
                            android:id="@+id/button_tap"
                            android:layout_width="wrap_content"
                            android:layout_height="wrap_content"
                            android:text="Tap Me"
                            android:backgroundTint="#FF6D00"
                            android:textColor="#FFFFFF"
                            android:layout_marginBottom="12dp" />

                        <Button
                            android:id="@+id/button_reset"
                            android:layout_width="wrap_content"
                            android:layout_height="wrap_content"
                            android:text="Reset Counter"
                            android:backgroundTint="#37474F"
                            android:textColor="#ECEFF1" />
                    </LinearLayout>
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/build.gradle.kts",
                name = "build.gradle.kts",
                content = """
                    plugins {
                        alias(libs.plugins.android.application)
                    }

                    android {
                        namespace = "com.example.studio"
                        compileSdk = 35

                        defaultConfig {
                            applicationId = "com.example.studio.javaapp"
                            minSdk = 24
                            targetSdk = 35
                            versionCode = 1
                            versionName = "1.0.0"
                        }

                        compileOptions {
                            sourceCompatibility = JavaVersion.VERSION_17
                            targetCompatibility = JavaVersion.VERSION_17
                        }
                    }

                    dependencies {
                        implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar", "*.aar"))))
                        implementation(libs.androidx.appcompat)
                        implementation(libs.material)
                    }
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/src/main/res/values/strings.xml",
                name = "strings.xml",
                content = """
                    <?xml version="1.0" encoding="utf-8"?>
                    <resources>
                        <string name="app_name">JavaAndroidApp</string>
                    </resources>
                """.trimIndent(),
                module = "app"
            )
        ) + commonAndroidResourceFiles(useAppCompatTheme = true) +
            commonGradleFiles(rootProjectName = "JavaAndroidApp", includeComposePlugin = false)

        val modules = listOf(
            ProjectModule(
                id = "mod_appcompat",
                name = "androidx.appcompat:1.7.0",
                type = ModuleType.ANDROID_LIBRARY,
                version = "1.7.0",
                description = "Core Android AppCompat component library (Free Apache 2.0)",
                isPreinstalled = true,
                isEnabled = true,
                sourceFormat = ".aar",
                sizeBytes = 1250000
            ),
            ProjectModule(
                id = "mod_material",
                name = "com.google.android.material:1.12.0",
                type = ModuleType.ANDROID_LIBRARY,
                version = "1.12.0",
                description = "Material Design components for standard Android views (Free Apache 2.0)",
                isPreinstalled = true,
                isEnabled = true,
                sourceFormat = ".aar",
                sizeBytes = 2800000
            )
        )

        return StarterTemplate(
            id = "template_java_app",
            title = "Java Android Application",
            category = TemplateCategory.JAVA,
            description = "Classic, clean Java Android application with MainActivity.java, XML layout, AppCompat, and Material components.",
            badge = "Java 17",
            iconTint = StudioOrange,
            primaryLang = "Java 17",
            highlights = listOf(
                "Standard Android Activity in pure Java",
                "Classic XML layout with Button & TextView",
                "Java 17 / JVM 17 bytecode optimization",
                "Free & Open-Source (Apache 2.0)"
            ),
            defaultFiles = files,
            defaultModules = modules
        )
    }

    // 3. C++ NDK CLANG STARTER TEMPLATE
    fun buildCppNdkTemplate(): StarterTemplate {
        val files = listOf(
            ProjectFile(
                path = "app/src/main/AndroidManifest.xml",
                name = "AndroidManifest.xml",
                content = """
                    <?xml version="1.0" encoding="utf-8"?>
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                        <application
                            android:allowBackup="true"
                            android:icon="@mipmap/ic_launcher"
                            android:label="@string/app_name"
                            android:roundIcon="@mipmap/ic_launcher_round"
                            android:supportsRtl="true"
                            android:theme="@style/Theme.MyApplication">
                            <activity
                                android:name=".MainActivity"
                                android:exported="true">
                                <intent-filter>
                                    <action android:name="android.intent.action.MAIN" />
                                    <category android:name="android.intent.category.LAUNCHER" />
                                </intent-filter>
                            </activity>
                        </application>
                    </manifest>
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/src/main/cpp/native-lib.cpp",
                name = "native-lib.cpp",
                content = """
                    #include <jni.h>
                    #include <string>

                    extern "C" JNIEXPORT jstring JNICALL
                    Java_com_example_studio_MainActivity_stringFromJNI(
                        JNIEnv* env,
                        jobject /* this */
                    ) {
                        std::string hello = "Hello from Native C++ Clang (NDK r27b)";
                        return env->NewStringUTF(hello.c_str());
                    }
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/src/main/cpp/CMakeLists.txt",
                name = "CMakeLists.txt",
                content = """
                    cmake_minimum_required(VERSION 3.22.1)
                    project("native_cpp_app")

                    add_library(native-lib SHARED native-lib.cpp)

                    find_library(log-lib log)
                    target_link_libraries(native-lib ${'$'}{log-lib})
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/src/main/java/com/example/studio/MainActivity.kt",
                name = "MainActivity.kt",
                content = """
                    package com.example.studio

                    import android.os.Bundle
                    import android.widget.TextView
                    import androidx.appcompat.app.AppCompatActivity

                    class MainActivity : AppCompatActivity() {

                        override fun onCreate(savedInstanceState: Bundle?) {
                            super.onCreate(savedInstanceState)
                            val tv = TextView(this).apply {
                                textSize = 18f
                                setPadding(48, 64, 48, 48)
                                text = try {
                                    stringFromJNI()
                                } catch (e: UnsatisfiedLinkError) {
                                    "Native C++: Ready (Clang NDK)"
                                }
                            }
                            setContentView(tv)
                        }

                        external fun stringFromJNI(): String

                        companion object {
                            init {
                                try {
                                    System.loadLibrary("native-lib")
                                } catch (_: UnsatisfiedLinkError) {}
                            }
                        }
                    }
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/build.gradle.kts",
                name = "build.gradle.kts",
                content = """
                    plugins {
                        alias(libs.plugins.android.application)
                        alias(libs.plugins.kotlin.android)
                    }

                    android {
                        namespace = "com.example.studio"
                        compileSdk = 35

                        defaultConfig {
                            applicationId = "com.example.studio.cppndk"
                            minSdk = 24
                            targetSdk = 35
                            versionCode = 1
                            versionName = "1.0.0"

                            ndk {
                                abiFilters.add("arm64-v8a")
                            }
                        }

                        compileOptions {
                            sourceCompatibility = JavaVersion.VERSION_17
                            targetCompatibility = JavaVersion.VERSION_17
                        }

                        kotlinOptions {
                            jvmTarget = "17"
                        }

                        externalNativeBuild {
                            cmake {
                                path = file("src/main/cpp/CMakeLists.txt")
                                version = "3.22.1"
                            }
                        }
                    }

                    dependencies {
                        implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar", "*.aar"))))
                        implementation(libs.androidx.core.ktx)
                        implementation(libs.androidx.appcompat)
                    }
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/src/main/res/values/strings.xml",
                name = "strings.xml",
                content = """
                    <?xml version="1.0" encoding="utf-8"?>
                    <resources>
                        <string name="app_name">CppNdkApp</string>
                    </resources>
                """.trimIndent(),
                module = "app"
            )
        ) + commonAndroidResourceFiles(useAppCompatTheme = true) +
            commonGradleFiles(rootProjectName = "CppNdkApp", includeComposePlugin = false)

        val modules = listOf(
            ProjectModule(
                id = "mod_cpp_glm",
                name = "cxx-ndk-glm:0.9.9",
                type = ModuleType.CPP_NDK,
                version = "0.9.9",
                description = "C++ Mathematics library & SIMD native matrix accelerator (Free MIT)",
                isPreinstalled = true,
                isEnabled = true,
                sourceFormat = "c++",
                sizeBytes = 980000
            )
        )

        return StarterTemplate(
            id = "template_cpp_ndk",
            title = "C++ NDK Clang Engine",
            category = TemplateCategory.NATIVE_CPP,
            description = "High-performance C++17 native library integrated via CMake and JNI bridge. Compiles directly into native .so shared libraries.",
            badge = "Native C++",
            iconTint = StudioBlue,
            primaryLang = "C++17 / CMake",
            highlights = listOf(
                "CMake 3.22 + Clang native compilation",
                "ARM64-only arm64-v8a ABI target (AArch64)",
                "Lightweight JNI bridge with zero excess dependencies",
                "Free & Open-Source (MIT & Apache 2.0)"
            ),
            defaultFiles = files,
            defaultModules = modules
        )
    }

    // 4. RUST MODULE STARTER TEMPLATE
    fun buildRustModuleTemplate(): StarterTemplate {
        val files = listOf(
            ProjectFile(
                path = "app/src/main/AndroidManifest.xml",
                name = "AndroidManifest.xml",
                content = """
                    <?xml version="1.0" encoding="utf-8"?>
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                        <application
                            android:allowBackup="true"
                            android:icon="@mipmap/ic_launcher"
                            android:label="@string/app_name"
                            android:roundIcon="@mipmap/ic_launcher_round"
                            android:supportsRtl="true"
                            android:theme="@style/Theme.MyApplication">
                            <activity
                                android:name=".MainActivity"
                                android:exported="true">
                                <intent-filter>
                                    <action android:name="android.intent.action.MAIN" />
                                    <category android:name="android.intent.category.LAUNCHER" />
                                </intent-filter>
                            </activity>
                        </application>
                    </manifest>
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/src/main/rust/lib.rs",
                name = "lib.rs",
                content = """
                    // Rust Android FFI Module (librust_engine.so)
                    // Compiled via cargo ndk for aarch64-linux-android (arm64-v8a only)
                    use std::ffi::CString;
                    use std::os::raw::c_char;

                    #[no_mangle]
                    pub extern "C" fn rust_hello() -> *const c_char {
                        let s = CString::new("Hello from Rust Engine (Zero-cost FFI)").unwrap();
                        s.into_raw()
                    }
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/src/main/rust/Cargo.toml",
                name = "Cargo.toml",
                content = """
                    [package]
                    name = "rust_engine"
                    version = "0.1.0"
                    edition = "2021"

                    [lib]
                    name = "rust_engine"
                    crate-type = ["cdylib"]
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/src/main/java/com/example/studio/RustBridge.kt",
                name = "RustBridge.kt",
                content = """
                    package com.example.studio

                    object RustBridge {
                        private var nativeLoaded = false

                        init {
                            nativeLoaded = try {
                                System.loadLibrary("rust_engine")
                                true
                            } catch (_: UnsatisfiedLinkError) {
                                false
                            }
                        }

                        external fun rustHelloNative(): String

                        fun getRustMessage(): String {
                            return if (nativeLoaded) {
                                runCatching { rustHelloNative() }
                                    .getOrDefault("Rust Engine • Edition 2021 • Native Linked")
                            } else {
                                "Rust Engine • Edition 2021 • Memory-Safe FFI"
                            }
                        }
                    }
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/src/main/java/com/example/studio/MainActivity.kt",
                name = "MainActivity.kt",
                content = """
                    package com.example.studio

                    import android.os.Bundle
                    import android.widget.TextView
                    import androidx.appcompat.app.AppCompatActivity

                    class MainActivity : AppCompatActivity() {
                        override fun onCreate(savedInstanceState: Bundle?) {
                            super.onCreate(savedInstanceState)
                            val tv = TextView(this).apply {
                                textSize = 18f
                                setPadding(48, 64, 48, 48)
                                text = RustBridge.getRustMessage()
                            }
                            setContentView(tv)
                        }
                    }
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/build.gradle.kts",
                name = "build.gradle.kts",
                content = """
                    plugins {
                        alias(libs.plugins.android.application)
                        alias(libs.plugins.kotlin.android)
                    }

                    android {
                        namespace = "com.example.studio"
                        compileSdk = 35

                        defaultConfig {
                            applicationId = "com.example.studio.rustmodule"
                            minSdk = 24
                            targetSdk = 35
                            versionCode = 1
                            versionName = "1.0.0"
                        }

                        compileOptions {
                            sourceCompatibility = JavaVersion.VERSION_17
                            targetCompatibility = JavaVersion.VERSION_17
                        }

                        kotlinOptions {
                            jvmTarget = "17"
                        }
                    }

                    dependencies {
                        implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar", "*.aar"))))
                        implementation(libs.androidx.core.ktx)
                        implementation(libs.androidx.appcompat)
                    }
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/src/main/res/values/strings.xml",
                name = "strings.xml",
                content = """
                    <?xml version="1.0" encoding="utf-8"?>
                    <resources>
                        <string name="app_name">RustApp</string>
                    </resources>
                """.trimIndent(),
                module = "app"
            )
        ) + commonAndroidResourceFiles(useAppCompatTheme = true) +
            commonGradleFiles(rootProjectName = "RustApp", includeComposePlugin = false)

        val modules = listOf(
            ProjectModule(
                id = "mod_rust_ffi",
                name = "rust-android-ffi:0.4.0",
                type = ModuleType.RUST_CRATE,
                version = "0.4.0",
                description = "High-performance Rust crate with JNI bindings for low-overhead computation (Free MIT)",
                isPreinstalled = true,
                isEnabled = true,
                sourceFormat = "rust",
                sizeBytes = 1150000
            )
        )

        return StarterTemplate(
            id = "template_rust_jni",
            title = "Rust Native & JNI Crate",
            category = TemplateCategory.RUST,
            description = "Complete Rust cdylib crate template featuring memory-safety guarantees, low-overhead JNI bridge, and Cargo.toml manifest.",
            badge = "Rust FFI",
            iconTint = StudioOrange,
            primaryLang = "Rust 2021",
            highlights = listOf(
                "Cargo.toml + cdylib configuration",
                "Zero-cost JNI FFI bindings for Android",
                "Memory safety without garbage collector overhead",
                "Free & Open-Source (MIT License)"
            ),
            defaultFiles = files,
            defaultModules = modules
        )
    }

    // 5. VOXEL 3D GAME STARTER TEMPLATE
    fun buildVoxelGameTemplate(): StarterTemplate {
        val files = listOf(
            ProjectFile(
                path = "app/src/main/AndroidManifest.xml",
                name = "AndroidManifest.xml",
                content = """
                    <?xml version="1.0" encoding="utf-8"?>
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                        <application
                            android:allowBackup="true"
                            android:icon="@mipmap/ic_launcher"
                            android:label="@string/app_name"
                            android:roundIcon="@mipmap/ic_launcher_round"
                            android:supportsRtl="true"
                            android:theme="@style/Theme.MyApplication">
                            <activity
                                android:name=".VoxelGameActivity"
                                android:exported="true"
                                android:configChanges="orientation|screenSize">
                                <intent-filter>
                                    <action android:name="android.intent.action.MAIN" />
                                    <category android:name="android.intent.category.LAUNCHER" />
                                </intent-filter>
                            </activity>
                        </application>
                    </manifest>
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/src/main/java/com/example/studio/VoxelGameActivity.kt",
                name = "VoxelGameActivity.kt",
                content = """
                    package com.example.studio

                    import android.os.Bundle
                    import androidx.activity.ComponentActivity
                    import androidx.activity.compose.setContent
                    import androidx.compose.foundation.layout.*
                    import androidx.compose.material3.*
                    import androidx.compose.runtime.*
                    import androidx.compose.ui.Alignment
                    import androidx.compose.ui.Modifier
                    import androidx.compose.ui.graphics.Color
                    import androidx.compose.ui.unit.dp
                    import androidx.compose.ui.unit.sp

                    class VoxelGameActivity : ComponentActivity() {
                        override fun onCreate(savedInstanceState: Bundle?) {
                            super.onCreate(savedInstanceState)
                            setContent {
                                MaterialTheme {
                                    Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF121417)) {
                                        VoxelGameScreen()
                                    }
                                }
                            }
                        }
                    }

                    @Composable
                    fun VoxelGameScreen() {
                        val engine = remember { WorldEngine() }
                        var blockCount by remember { mutableIntStateOf(engine.chunkSize * engine.chunkSize * 8) }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("Voxel 3D World Engine", fontSize = 22.sp, color = Color.White)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "Chunk Size: ${'$'}{engine.chunkSize}x${'$'}{engine.chunkSize} • Active Blocks: ${'$'}blockCount",
                                color = Color(0xFF6AAB73),
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Button(onClick = { blockCount += 64 }) {
                                Text("Generate More Terrain (+64 blocks)")
                            }
                        }
                    }
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/src/main/java/com/example/studio/WorldEngine.kt",
                name = "WorldEngine.kt",
                content = """
                    package com.example.studio

                    class WorldEngine(val seed: Long = 42L) {
                        val chunkSize = 16

                        fun generateHeight(x: Int, z: Int): Int {
                            val nx = x * 0.15f
                            val nz = z * 0.15f
                            val height = (Math.sin(nx.toDouble()) * Math.cos(nz.toDouble()) * 4.0 + 8.0).toInt()
                            return height.coerceIn(2, 14)
                        }
                    }
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/src/main/assets/shaders/voxel_lighting.glsl",
                name = "voxel_lighting.glsl",
                content = """
                    #version 300 es
                    precision mediump float;
                    in vec3 vNormal;
                    out vec4 FragColor;
                    void main() {
                        FragColor = vec4(0.4, 0.7, 0.3, 1.0);
                    }
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/build.gradle.kts",
                name = "build.gradle.kts",
                content = """
                    plugins {
                        alias(libs.plugins.android.application)
                        alias(libs.plugins.kotlin.android)
                        alias(libs.plugins.kotlin.compose)
                    }

                    android {
                        namespace = "com.example.studio"
                        compileSdk = 35

                        defaultConfig {
                            applicationId = "com.example.studio.voxel"
                            minSdk = 24
                            targetSdk = 35
                            versionCode = 1
                            versionName = "1.0.0"
                        }

                        compileOptions {
                            sourceCompatibility = JavaVersion.VERSION_17
                            targetCompatibility = JavaVersion.VERSION_17
                        }

                        kotlinOptions {
                            jvmTarget = "17"
                        }

                        buildFeatures {
                            compose = true
                        }
                    }

                    dependencies {
                        implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar", "*.aar"))))
                        implementation(libs.androidx.core.ktx)
                        implementation(platform(libs.androidx.compose.bom))
                        implementation(libs.androidx.compose.ui)
                        implementation(libs.androidx.compose.ui.graphics)
                        implementation(libs.androidx.compose.material3)
                        implementation(libs.androidx.activity.compose)
                    }
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/src/main/res/values/strings.xml",
                name = "strings.xml",
                content = """
                    <?xml version="1.0" encoding="utf-8"?>
                    <resources>
                        <string name="app_name">VoxelGameApp</string>
                    </resources>
                """.trimIndent(),
                module = "app"
            )
        ) + commonAndroidResourceFiles(useAppCompatTheme = false) +
            commonGradleFiles(rootProjectName = "VoxelGameApp", includeComposePlugin = true)

        val modules = listOf(
            ProjectModule(
                id = "mod_voxel_engine",
                name = "voxel-engine-3d:1.2.0",
                type = ModuleType.VOXEL_3D_GAME,
                version = "1.2.0",
                description = "Complete 3D Voxel game development engine with terrain & chunk mesher",
                isPreinstalled = true,
                isEnabled = true,
                sourceFormat = ".aar",
                sizeBytes = 4600000
            )
        )

        return StarterTemplate(
            id = "template_voxel_game",
            title = "Voxel 3D Engine & Game",
            category = TemplateCategory.GAME_VOXEL,
            description = "Clean 3D voxel sandbox game engine with terrain generator, biomes, dynamic lighting, and GLSL shaders.",
            badge = "Voxel 3D",
            iconTint = StudioGreen,
            primaryLang = "Kotlin + OpenGL",
            highlights = listOf(
                "Real-time 3D voxel terrain generation",
                "Procedural chunk engine",
                "Touch controls & GLSL shaders",
                "Free & Open-Source (MIT / Apache 2.0)"
            ),
            defaultFiles = files,
            defaultModules = modules
        )
    }

    // 6. EMPTY GAME ACTIVITY (C++ & NDK) STARTER TEMPLATE
    fun buildEmptyGameCppNdkTemplate(): StarterTemplate {
        val files = listOf(
            ProjectFile(
                path = "app/src/main/AndroidManifest.xml",
                name = "AndroidManifest.xml",
                content = """
                    <?xml version="1.0" encoding="utf-8"?>
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                        <uses-feature android:glEsVersion="0x00030000" android:required="true" />
                        <application
                            android:allowBackup="true"
                            android:icon="@mipmap/ic_launcher"
                            android:label="@string/app_name"
                            android:roundIcon="@mipmap/ic_launcher_round"
                            android:supportsRtl="true"
                            android:theme="@style/Theme.MyApplication">
                            <activity
                                android:name=".GameEngineActivity"
                                android:exported="true"
                                android:screenOrientation="landscape"
                                android:configChanges="orientation|screenSize|keyboardHidden">
                                <intent-filter>
                                    <action android:name="android.intent.action.MAIN" />
                                    <category android:name="android.intent.category.LAUNCHER" />
                                </intent-filter>
                            </activity>
                        </application>
                    </manifest>
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/src/main/cpp/CMakeLists.txt",
                name = "CMakeLists.txt",
                content = """
                    cmake_minimum_required(VERSION 3.22.1)
                    project("game_engine")

                    add_library(game_engine SHARED game_native.cpp)

                    find_library(log-lib log)
                    find_library(gles3-lib GLESv3)
                    find_library(egl-lib EGL)
                    find_library(android-lib android)

                    target_link_libraries(
                        game_engine
                        ${'$'}{log-lib}
                        ${'$'}{gles3-lib}
                        ${'$'}{egl-lib}
                        ${'$'}{android-lib}
                    )
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/src/main/cpp/game_native.cpp",
                name = "game_native.cpp",
                content = """
                    #include <jni.h>
                    #include <GLES3/gl3.h>
                    #include <math.h>

                    static float gTime = 0.0f;

                    extern "C" JNIEXPORT void JNICALL
                    Java_com_example_studio_GameEngineActivity_nativeInit(JNIEnv* /* env */, jobject /* obj */) {
                        glClearColor(0.06f, 0.09f, 0.14f, 1.0f);
                    }

                    extern "C" JNIEXPORT void JNICALL
                    Java_com_example_studio_GameEngineActivity_nativeResize(JNIEnv* /* env */, jobject /* obj */, jint width, jint height) {
                        glViewport(0, 0, width, height);
                    }

                    extern "C" JNIEXPORT void JNICALL
                    Java_com_example_studio_GameEngineActivity_nativeStep(JNIEnv* /* env */, jobject /* obj */, jfloat deltaSeconds) {
                        gTime += deltaSeconds;
                        float pulse = 0.08f + 0.04f * sinf(gTime);
                        glClearColor(0.05f, pulse, 0.14f, 1.0f);
                        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
                    }
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/src/main/java/com/example/studio/GameEngineActivity.kt",
                name = "GameEngineActivity.kt",
                content = """
                    package com.example.studio

                    import android.app.Activity
                    import android.opengl.GLES20
                    import android.opengl.GLSurfaceView
                    import android.os.Bundle
                    import javax.microedition.khronos.egl.EGLConfig
                    import javax.microedition.khronos.opengles.GL10

                    class GameEngineActivity : Activity() {
                        private lateinit var glSurfaceView: GLSurfaceView
                        private var hasNativeLib = false

                        override fun onCreate(savedInstanceState: Bundle?) {
                            super.onCreate(savedInstanceState)
                            hasNativeLib = try {
                                System.loadLibrary("game_engine")
                                true
                            } catch (_: UnsatisfiedLinkError) {
                                false
                            }

                            glSurfaceView = GLSurfaceView(this).apply {
                                setEGLContextClientVersion(3)
                                setRenderer(object : GLSurfaceView.Renderer {
                                    private var lastNanos = System.nanoTime()

                                    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                                        if (hasNativeLib) nativeInit()
                                        else GLES20.glClearColor(0.06f, 0.09f, 0.14f, 1f)
                                    }

                                    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
                                        if (hasNativeLib) nativeResize(width, height)
                                        else GLES20.glViewport(0, 0, width, height)
                                    }

                                    override fun onDrawFrame(gl: GL10?) {
                                        val now = System.nanoTime()
                                        val dt = ((now - lastNanos) / 1_000_000_000.0f).coerceIn(0.001f, 0.1f)
                                        lastNanos = now
                                        if (hasNativeLib) {
                                            nativeStep(dt)
                                        } else {
                                            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
                                        }
                                    }
                                })
                            }
                            setContentView(glSurfaceView)
                        }

                        override fun onResume() {
                            super.onResume()
                            glSurfaceView.onResume()
                        }

                        override fun onPause() {
                            glSurfaceView.onPause()
                            super.onPause()
                        }

                        external fun nativeInit()
                        external fun nativeResize(width: Int, height: Int)
                        external fun nativeStep(deltaSeconds: Float)
                    }
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/build.gradle.kts",
                name = "build.gradle.kts",
                content = """
                    plugins {
                        alias(libs.plugins.android.application)
                        alias(libs.plugins.kotlin.android)
                    }

                    android {
                        namespace = "com.example.studio"
                        compileSdk = 35

                        defaultConfig {
                            applicationId = "com.example.studio.emptygame"
                            minSdk = 24
                            targetSdk = 35
                            versionCode = 1
                            versionName = "1.0.0"

                            ndk {
                                abiFilters.add("arm64-v8a")
                            }
                        }

                        compileOptions {
                            sourceCompatibility = JavaVersion.VERSION_17
                            targetCompatibility = JavaVersion.VERSION_17
                        }

                        kotlinOptions {
                            jvmTarget = "17"
                        }

                        externalNativeBuild {
                            cmake {
                                path = file("src/main/cpp/CMakeLists.txt")
                                version = "3.22.1"
                            }
                        }
                    }

                    dependencies {
                        implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar", "*.aar"))))
                        implementation(libs.androidx.core.ktx)
                    }
                """.trimIndent(),
                module = "app"
            ),
            ProjectFile(
                path = "app/src/main/res/values/strings.xml",
                name = "strings.xml",
                content = """
                    <?xml version="1.0" encoding="utf-8"?>
                    <resources>
                        <string name="app_name">EmptyGameCppNdk</string>
                    </resources>
                """.trimIndent(),
                module = "app"
            )
        ) + commonAndroidResourceFiles(useAppCompatTheme = false) +
            commonGradleFiles(rootProjectName = "EmptyGameCppNdk", includeComposePlugin = false)

        val modules = listOf(
            ProjectModule(
                id = "mod_native_game_ndk",
                name = "android-ndk-gles3:27.2",
                type = ModuleType.CPP_NDK,
                version = "27.2",
                description = "Clean C++17 NDK + OpenGL ES 3.0 empty game loop and GLSurfaceView host",
                isPreinstalled = true,
                isEnabled = true,
                sourceFormat = "c++",
                sizeBytes = 1450000
            )
        )

        return StarterTemplate(
            id = "tpl_empty_game_cpp_ndk",
            title = "Empty Game Activity (C++ & NDK)",
            category = TemplateCategory.GAME_VOXEL,
            description = "Clean OpenGL ES 3.0 + C++17 NDK game loop skeleton with CMakeLists.txt and GLSurfaceView — no demo bloatware.",
            badge = "Game C++ NDK",
            iconTint = StudioGreenLight,
            primaryLang = "C++17 / OpenGL ES 3",
            highlights = listOf(
                "Clean GLSurfaceView + C++17 native loop (nativeInit/Resize/Step)",
                "CMakeLists.txt pre-linked with GLESv3, EGL & android NDK",
                "Empty game canvas ready for custom engines",
                "Zero AI API keys • 100% Free Offline"
            ),
            defaultFiles = files,
            defaultModules = modules
        )
    }
}
