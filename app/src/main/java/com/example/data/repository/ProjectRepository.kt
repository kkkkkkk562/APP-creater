package com.example.data.repository

import android.content.Context
import com.example.data.db.ProjectDao
import com.example.data.db.StudioDatabase
import com.example.data.model.ModuleType
import com.example.data.model.ProjectFile
import com.example.data.model.ProjectModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.InputStream

class ProjectRepository(private val projectDao: ProjectDao) {

    val filesFlow: Flow<List<ProjectFile>> = projectDao.getAllFiles()
    val modulesFlow: Flow<List<ProjectModule>> = projectDao.getAllModules()

    suspend fun initializeIfNeeded() = withContext(Dispatchers.IO) {
        val currentFiles = filesFlow.first()
        if (currentFiles.isEmpty()) {
            val initialFiles = buildDefaultProjectFiles()
            projectDao.insertFiles(initialFiles)
        }

        val currentModules = modulesFlow.first()
        if (currentModules.isEmpty()) {
            val preinstalledModules = buildPreinstalledModules()
            projectDao.insertModules(preinstalledModules)
        } else {
            // Keep all existing modules (including custom imported modules) and add any missing pre-installed modules
            val existingIds = currentModules.map { it.id }.toSet()
            val missingPreinstalled = buildPreinstalledModules().filter { it.id !in existingIds }
            if (missingPreinstalled.isNotEmpty()) {
                projectDao.insertModules(missingPreinstalled)
            }
        }
    }

    suspend fun saveFileContent(path: String, content: String) = withContext(Dispatchers.IO) {
        projectDao.updateFileContent(path, content)
    }

    suspend fun createFile(
        path: String,
        name: String,
        content: String,
        module: String = "app",
        isBinary: Boolean = false
    ) = withContext(Dispatchers.IO) {
        val newFile = ProjectFile(
            path = path,
            name = name,
            content = content,
            module = module,
            isFolder = false,
            isBinary = isBinary,
            isDirty = false
        )
        projectDao.insertFile(newFile)
    }

    suspend fun upsertFiles(files: List<ProjectFile>) = withContext(Dispatchers.IO) {
        if (files.isNotEmpty()) {
            projectDao.insertFiles(files)
        }
    }

    suspend fun deleteFile(path: String) = withContext(Dispatchers.IO) {
        projectDao.deleteFile(path)
    }

    suspend fun renameFile(oldPathOrName: String, newName: String): Boolean = withContext(Dispatchers.IO) {
        val trimmedNew = newName.trim()
        if (trimmedNew.isBlank() || trimmedNew == "." || trimmedNew == ".." ||
            trimmedNew.contains('/') || trimmedNew.contains('\\')
        ) {
            return@withContext false
        }
        val currentFiles = filesFlow.first()
        val target = currentFiles.find { it.path == oldPathOrName || it.name.equals(oldPathOrName, ignoreCase = true) }
            ?: return@withContext false

        val newPath = if (target.path.contains("/")) {
            target.path.substringBeforeLast("/") + "/" + trimmedNew
        } else {
            trimmedNew
        }
        if (newPath != target.path && currentFiles.any { it.path == newPath }) {
            return@withContext false
        }

        val renamed = target.copy(
            path = newPath,
            name = trimmedNew,
            lastModified = System.currentTimeMillis()
        )
        projectDao.deleteFile(target.path)
        projectDao.insertFile(renamed)
        true
    }

    suspend fun toggleModule(id: String, isEnabled: Boolean) = withContext(Dispatchers.IO) {
        projectDao.toggleModule(id, isEnabled)
    }

    suspend fun deleteModule(id: String) = withContext(Dispatchers.IO) {
        val allModules = modulesFlow.first()
        val target = allModules.find { it.id == id }
        if (target != null) {
            val escapedPrefix = "modules/${target.name}/"
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_")
            projectDao.deleteFolder(escapedPrefix)
        }
        projectDao.deleteModule(id)
    }

    suspend fun resetWithStarterTemplate(
        files: List<ProjectFile>,
        modules: List<ProjectModule>
    ) = withContext(Dispatchers.IO) {
        projectDao.resetProjectWithFilesAndModules(files, modules)
    }

    suspend fun addCustomModule(module: ProjectModule, files: List<ProjectFile>) = withContext(Dispatchers.IO) {
        projectDao.insertModule(module)
        projectDao.insertFiles(files)
    }

    suspend fun importArchive(archiveName: String, inputStream: InputStream): ImportedModuleResult = withContext(Dispatchers.IO) {
        val result = ZipModuleImporter.importArchive(archiveName, inputStream)
        projectDao.insertModule(result.module)
        projectDao.insertFiles(result.extractedFiles)
        result
    }

    suspend fun importSharedLibrary(
        soName: String,
        abi: String,
        inputStream: InputStream,
        customName: String? = null
    ): ImportedModuleResult = withContext(Dispatchers.IO) {
        val result = ZipModuleImporter.importSharedLibrary(soName, abi, inputStream, customName)
        projectDao.insertModule(result.module)
        projectDao.insertFiles(result.extractedFiles)
        result
    }

    companion object {
        @Volatile
        private var INSTANCE: ProjectRepository? = null

        fun getInstance(context: Context): ProjectRepository {
            return INSTANCE ?: synchronized(this) {
                val db = StudioDatabase.getDatabase(context)
                val instance = ProjectRepository(db.projectDao())
                INSTANCE = instance
                instance
            }
        }

        fun getDefaultProjectFiles(): List<ProjectFile> = buildDefaultProjectFiles()

        fun buildPreinstalledModules(): List<ProjectModule> = OfflineLibraryCatalog.buildAllModules()

        internal fun buildDefaultProjectFiles(): List<ProjectFile> =
            StarterTemplateRegistry.buildKotlinComposeTemplate().defaultFiles
    }
}
