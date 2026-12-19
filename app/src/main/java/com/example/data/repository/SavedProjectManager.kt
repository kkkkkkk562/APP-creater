package com.example.data.repository

import android.content.Context
import com.example.data.model.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class SavedProjectManager private constructor(private val context: Context) {

    private val storageDir = File(context.filesDir, "saved_projects").apply {
        if (!exists()) mkdirs()
    }

    /**
     * Returns all saved projects, combining built-in sample templates and user-saved projects.
     * User projects are sorted with most recently modified first.
     */
    fun getAllProjects(): List<SavedProject> {
        val userProjects = loadUserProjects()
        val defaultProjects = buildDefaultSampleProjects()

        // Combine: user projects first, followed by default sample projects
        return userProjects + defaultProjects
    }

    fun getProjectById(id: String): SavedProject? {
        return getAllProjects().find { it.id == id }
    }

    fun saveProject(
        name: String,
        packageName: String,
        files: List<ProjectFile>,
        modules: List<ProjectModule>,
        category: TemplateCategory = TemplateCategory.COMPOSE,
        description: String = "User created offline Android project"
    ): SavedProject {
        val id = "proj_" + UUID.randomUUID().toString().substring(0, 8)
        val project = SavedProject(
            id = id,
            name = name.ifBlank { "Untitled Project" },
            packageName = packageName.ifBlank { "com.example.project" },
            description = description,
            templateCategory = category,
            lastModified = System.currentTimeMillis(),
            fileCount = files.size,
            moduleCount = modules.size,
            isSample = false,
            files = files,
            modules = modules
        )

        saveToFile(project)
        return project
    }

    fun duplicateProject(id: String, newName: String): SavedProject? {
        val existing = getProjectById(id) ?: return null
        val newId = "proj_" + UUID.randomUUID().toString().substring(0, 8)
        val duplicate = existing.copy(
            id = newId,
            name = if (newName.isNotBlank()) newName else "${existing.name} (Copy)",
            lastModified = System.currentTimeMillis(),
            isSample = false
        )
        saveToFile(duplicate)
        return duplicate
    }

    fun deleteProject(id: String): Boolean {
        val cleanId = id.trim()
        if (cleanId.isBlank() || cleanId == "." || cleanId == ".." ||
            cleanId.contains('/') || cleanId.contains('\\') || cleanId.contains("..")
        ) {
            return false
        }
        val targetFile = File(storageDir, "$cleanId.json")
        if (!targetFile.canonicalPath.startsWith(storageDir.canonicalPath + File.separator)) {
            return false
        }
        return if (targetFile.exists()) {
            targetFile.delete()
        } else {
            false
        }
    }

    private fun saveToFile(project: SavedProject) {
        val file = File(storageDir, "${project.id}.json")
        val json = JSONObject().apply {
            put("id", project.id)
            put("name", project.name)
            put("packageName", project.packageName)
            put("description", project.description)
            put("templateCategory", project.templateCategory.name)
            put("lastModified", project.lastModified)
            put("fileCount", project.fileCount)
            put("moduleCount", project.moduleCount)
            put("isSample", false)

            val filesArray = JSONArray()
            for (f in project.files) {
                val fObj = JSONObject().apply {
                    put("path", f.path)
                    put("name", f.name)
                    put("content", f.content)
                    put("module", f.module)
                    put("isFolder", f.isFolder)
                    put("isBinary", f.isBinary)
                }
                filesArray.put(fObj)
            }
            put("files", filesArray)

            val modulesArray = JSONArray()
            for (m in project.modules) {
                val mObj = JSONObject().apply {
                    put("id", m.id)
                    put("name", m.name)
                    put("type", m.type.name)
                    put("version", m.version)
                    put("description", m.description)
                    put("isPreinstalled", m.isPreinstalled)
                    put("isEnabled", m.isEnabled)
                    put("sourceFormat", m.sourceFormat)
                }
                modulesArray.put(mObj)
            }
            put("modules", modulesArray)
        }

        file.writeText(json.toString())
    }

    private fun loadUserProjects(): List<SavedProject> {
        val list = mutableListOf<SavedProject>()
        val files = storageDir.listFiles { _, name -> name.endsWith(".json") } ?: return emptyList()

        for (file in files) {
            try {
                val json = JSONObject(file.readText())
                val categoryName = json.optString("templateCategory", TemplateCategory.COMPOSE.name)
                val category = try {
                    TemplateCategory.valueOf(categoryName)
                } catch (e: Exception) {
                    TemplateCategory.COMPOSE
                }

                val filesList = mutableListOf<ProjectFile>()
                val filesArray = json.optJSONArray("files")
                if (filesArray != null) {
                    for (i in 0 until filesArray.length()) {
                        val fObj = filesArray.getJSONObject(i)
                        filesList.add(
                            ProjectFile(
                                path = fObj.getString("path"),
                                name = fObj.getString("name"),
                                content = fObj.getString("content"),
                                module = fObj.optString("module", "app"),
                                isFolder = fObj.optBoolean("isFolder", false),
                                isBinary = fObj.optBoolean("isBinary", false)
                            )
                        )
                    }
                }

                val modulesList = mutableListOf<ProjectModule>()
                val modulesArray = json.optJSONArray("modules")
                if (modulesArray != null) {
                    for (i in 0 until modulesArray.length()) {
                        val mObj = modulesArray.getJSONObject(i)
                        val typeName = mObj.optString("type", ModuleType.ANDROID_APP.name)
                        val type = try {
                            ModuleType.valueOf(typeName)
                        } catch (e: Exception) {
                            ModuleType.ANDROID_APP
                        }
                        modulesList.add(
                            ProjectModule(
                                id = mObj.getString("id"),
                                name = mObj.getString("name"),
                                type = type,
                                version = mObj.optString("version", "1.0.0"),
                                description = mObj.optString("description", ""),
                                isPreinstalled = mObj.optBoolean("isPreinstalled", false),
                                isEnabled = mObj.optBoolean("isEnabled", true),
                                sourceFormat = mObj.optString("sourceFormat", "Internal")
                            )
                        )
                    }
                }

                list.add(
                    SavedProject(
                        id = json.getString("id"),
                        name = json.getString("name"),
                        packageName = json.optString("packageName", "com.example.project"),
                        description = json.optString("description", "Custom Offline Project"),
                        templateCategory = category,
                        lastModified = json.optLong("lastModified", file.lastModified()),
                        fileCount = filesList.size,
                        moduleCount = modulesList.size,
                        isSample = false,
                        files = filesList,
                        modules = modulesList
                    )
                )
            } catch (e: Exception) {
                // Ignore corrupted file
            }
        }

        return list.sortedByDescending { it.lastModified }
    }

    private fun buildDefaultSampleProjects(): List<SavedProject> {
        val composeTemplate = StarterTemplateRegistry.buildKotlinComposeTemplate()
        val voxelTemplate = StarterTemplateRegistry.buildVoxelGameTemplate()
        val rustTemplate = StarterTemplateRegistry.buildRustModuleTemplate()
        val cppTemplate = StarterTemplateRegistry.buildCppNdkTemplate()
        val javaTemplate = StarterTemplateRegistry.buildJavaAndroidTemplate()

        return listOf(
            SavedProject(
                id = "sample_compose_m3",
                name = "KotlinDroid Jetpack Workspace",
                packageName = "com.kotlindroid.sample.compose",
                description = "Modern Android app with Jetpack Compose M3, Material Design 3, and 100% Offline execution.",
                templateCategory = TemplateCategory.COMPOSE,
                lastModified = System.currentTimeMillis() - 1000 * 60 * 60 * 2, // 2 hours ago
                fileCount = composeTemplate.defaultFiles.size,
                moduleCount = composeTemplate.defaultModules.size,
                isSample = true,
                files = composeTemplate.defaultFiles,
                modules = composeTemplate.defaultModules
            ),
            SavedProject(
                id = "sample_voxel_3d",
                name = "Cyber Voxel 3D World Engine",
                packageName = "com.kotlindroid.sample.voxel",
                description = "Interactive 3D voxel terrain sandbox with SIMD greedy meshing, procedural terrain, and block editing.",
                templateCategory = TemplateCategory.GAME_VOXEL,
                lastModified = System.currentTimeMillis() - 1000 * 60 * 60 * 5, // 5 hours ago
                fileCount = voxelTemplate.defaultFiles.size,
                moduleCount = voxelTemplate.defaultModules.size,
                isSample = true,
                files = voxelTemplate.defaultFiles,
                modules = voxelTemplate.defaultModules
            ),
            SavedProject(
                id = "sample_rust_jni",
                name = "Rust JNI High-Speed Engine",
                packageName = "com.kotlindroid.sample.rust",
                description = "Rust native crate (cdylib) with Cargo NDK toolchain and Kotlin JNI high-throughput bridge.",
                templateCategory = TemplateCategory.RUST,
                lastModified = System.currentTimeMillis() - 1000 * 60 * 60 * 24, // 1 day ago
                fileCount = rustTemplate.defaultFiles.size,
                moduleCount = rustTemplate.defaultModules.size,
                isSample = true,
                files = rustTemplate.defaultFiles,
                modules = rustTemplate.defaultModules
            ),
            SavedProject(
                id = "sample_cpp_ndk",
                name = "C++ Native Raycaster & Math",
                packageName = "com.kotlindroid.sample.cppndk",
                description = "CMakeLists C++20 native physics and raycasting engine with JNI bindings.",
                templateCategory = TemplateCategory.NATIVE_CPP,
                lastModified = System.currentTimeMillis() - 1000 * 60 * 60 * 48, // 2 days ago
                fileCount = cppTemplate.defaultFiles.size,
                moduleCount = cppTemplate.defaultModules.size,
                isSample = true,
                files = cppTemplate.defaultFiles,
                modules = cppTemplate.defaultModules
            ),
            SavedProject(
                id = "sample_java_android",
                name = "Java Enterprise Android Suite",
                packageName = "com.kotlindroid.sample.java",
                description = "Classic Java Android architecture with Gradle and local JVM bytecode compilation.",
                templateCategory = TemplateCategory.JAVA,
                lastModified = System.currentTimeMillis() - 1000 * 60 * 60 * 72, // 3 days ago
                fileCount = javaTemplate.defaultFiles.size,
                moduleCount = javaTemplate.defaultModules.size,
                isSample = true,
                files = javaTemplate.defaultFiles,
                modules = javaTemplate.defaultModules
            )
        )
    }

    companion object {
        @Volatile
        private var INSTANCE: SavedProjectManager? = null

        fun getInstance(context: Context): SavedProjectManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: SavedProjectManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
