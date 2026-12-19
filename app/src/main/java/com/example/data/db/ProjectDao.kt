package com.example.data.db

import androidx.room.*
import com.example.data.model.ProjectFile
import com.example.data.model.ProjectModule
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM project_files ORDER BY isFolder DESC, path ASC")
    fun getAllFiles(): Flow<List<ProjectFile>>

    @Query("SELECT * FROM project_files WHERE path = :path LIMIT 1")
    suspend fun getFileByPath(path: String): ProjectFile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFile(file: ProjectFile)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFiles(files: List<ProjectFile>)

    @Query("UPDATE project_files SET content = :content, isDirty = 0, lastModified = :timestamp WHERE path = :path")
    suspend fun updateFileContent(path: String, content: String, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM project_files WHERE path = :path")
    suspend fun deleteFile(path: String)

    @Query("DELETE FROM project_files WHERE path LIKE :folderPrefix || '%' ESCAPE '\\'")
    suspend fun deleteFolder(folderPrefix: String)

    @Query("SELECT * FROM project_modules ORDER BY name ASC")
    fun getAllModules(): Flow<List<ProjectModule>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertModule(module: ProjectModule)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertModules(modules: List<ProjectModule>)

    @Query("UPDATE project_modules SET isEnabled = :isEnabled WHERE id = :id")
    suspend fun toggleModule(id: String, isEnabled: Boolean)

    @Query("DELETE FROM project_files")
    suspend fun deleteAllFiles()

    @Query("DELETE FROM project_files WHERE path NOT LIKE 'modules/%'")
    suspend fun deleteAppProjectFiles()

    @Query("DELETE FROM project_modules")
    suspend fun deleteAllModules()

    @Query("DELETE FROM project_modules WHERE isPreinstalled = 1")
    suspend fun deletePreinstalledModules()

    @Query("SELECT * FROM project_modules WHERE isPreinstalled = 0")
    suspend fun getCustomModules(): List<ProjectModule>

    @Transaction
    suspend fun resetProjectWithFilesAndModules(files: List<ProjectFile>, modules: List<ProjectModule>) {
        // Delete only app project files so user-imported module files (modules/...) are permanently preserved
        deleteAppProjectFiles()
        // Delete only preinstalled modules so user-imported custom modules are permanently preserved
        deletePreinstalledModules()
        insertFiles(files)
        insertModules(modules)
    }

    @Query("DELETE FROM project_modules WHERE id = :id")
    suspend fun deleteModule(id: String)
}
