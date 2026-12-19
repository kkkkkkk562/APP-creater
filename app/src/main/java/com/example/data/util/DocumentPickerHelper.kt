package com.example.data.util

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Base64
import com.example.data.model.ProjectFile
import java.io.File
import java.io.IOException

data class ScannedFolderPayload(
    val folderName: String,
    val files: List<ProjectFile>,
    val totalBytes: Long
)

/**
 * Reliable Storage Access Framework document and project-tree reader.
 * Preserves exact file names/extensions (including .aar and .jar) and reads external project trees
 * without requiring legacy storage permissions.
 */
object DocumentPickerHelper {

    private val IGNORED_DIRS = setOf(
        ".git", ".gradle", "build", ".idea", "node_modules", ".cxx", ".aistudio", "__MACOSX"
    )
    private const val MAX_FOLDER_FILES = 450
    private const val MAX_FILE_BYTES = 1_500_000L
    private const val MAX_PICKED_DOCUMENT_BYTES = 128L * 1024L * 1024L
    private const val MAX_WALK_DEPTH = 24

    private fun readBytesUpToLimit(input: java.io.InputStream, maxBytes: Long): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    internal fun resolveDocumentFileName(
        displayName: String?,
        uriPath: String?,
        mimeType: String?,
        fallbackName: String = "imported_sdk_library.bin"
    ): String {
        val candidate = displayName?.trim()?.takeIf { it.isNotBlank() }
            ?: uriPath?.substringAfterLast('/')?.substringAfterLast(':')?.trim()?.takeIf { it.isNotBlank() }

        if (candidate.isNullOrBlank()) {
            return appendExtensionIfMissing(fallbackName, mimeType)
        }
        return appendExtensionIfMissing(candidate, mimeType)
    }

    private fun appendExtensionIfMissing(name: String, mimeType: String?): String {
        if (name.contains('.') && name.substringAfterLast('.').isNotBlank()) {
            return name
        }
        val inferredExt = when (mimeType?.lowercase()) {
            "application/vnd.android.aar", "application/x-aar", "application/aar" -> "aar"
            "application/java-archive", "application/x-java-archive" -> "jar"
            "application/zip", "application/x-zip-compressed" -> "zip"
            "text/x-kotlin", "application/x-kotlin" -> "kt"
            "text/x-java-source" -> "java"
            "text/x-c++src", "text/x-csrc" -> "cpp"
            "application/xml", "text/xml" -> "xml"
            "application/json" -> "json"
            else -> null
        }
        return if (inferredExt != null) "$name.$inferredExt" else name
    }

    fun readPickedDocument(
        context: Context,
        uri: Uri,
        fallbackName: String = "imported_sdk_library.bin"
    ): Result<Pair<String, ByteArray>> {
        return try {
            val resolver = context.contentResolver
            var resolvedName: String? = null
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && nameIndex >= 0) {
                    resolvedName = cursor.getString(nameIndex)?.takeIf { it.isNotBlank() }
                }
            }
            val mimeType = runCatching { resolver.getType(uri) }.getOrNull()
            val finalName = resolveDocumentFileName(
                displayName = resolvedName,
                uriPath = uri.lastPathSegment ?: uri.path,
                mimeType = mimeType,
                fallbackName = fallbackName
            )

            val bytes = resolver.openInputStream(uri)?.use { input ->
                readBytesUpToLimit(input, MAX_PICKED_DOCUMENT_BYTES)
                    ?: throw IOException("Selected file '$finalName' exceeds the ${MAX_PICKED_DOCUMENT_BYTES / (1024 * 1024)} MB limit.")
            } ?: throw IOException("Unable to open selected document stream for $finalName.")

            if (bytes.isEmpty()) {
                throw IOException("Selected file '$finalName' is empty (0 bytes).")
            }
            Result.success(finalName to bytes)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun readProjectFolderTree(
        context: Context,
        treeUri: Uri
    ): Result<ScannedFolderPayload> {
        return try {
            val resolver = context.contentResolver
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val rootDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            var rootName = rootDocId.substringAfterLast(':').substringAfterLast('/').ifBlank { "ImportedFolder" }
            resolver.query(
                rootDocUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { c ->
                val idx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                if (c.moveToFirst() && idx >= 0) {
                    c.getString(idx)?.takeIf { it.isNotBlank() }?.let { rootName = it }
                }
            }

            val collected = mutableListOf<ProjectFile>()
            val visitedDocIds = mutableSetOf<String>()
            var totalBytes = 0L

            fun walk(parentDocId: String, relativePrefix: String, depth: Int) {
                if (collected.size >= MAX_FOLDER_FILES || depth > MAX_WALK_DEPTH || !visitedDocIds.add(parentDocId)) return
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
                val projection = arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE
                )
                resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

                    while (cursor.moveToNext() && collected.size < MAX_FOLDER_FILES) {
                        val docId = if (idIdx >= 0) cursor.getString(idIdx) ?: continue else continue
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: continue else continue
                        val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) ?: "" else ""
                        val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L

                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (name !in IGNORED_DIRS && !name.startsWith(".")) {
                                val nextPrefix = if (relativePrefix.isEmpty()) name else "$relativePrefix/$name"
                                walk(docId, nextPrefix, depth + 1)
                            }
                        } else if (!name.endsWith(".DS_Store") && size <= MAX_FILE_BYTES) {
                            val relPath = if (relativePrefix.isEmpty()) name else "$relativePrefix/$name"
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            val rawBytes = runCatching {
                                resolver.openInputStream(docUri)?.use { readBytesUpToLimit(it, MAX_FILE_BYTES) }
                            }.getOrNull() ?: continue
                            totalBytes += rawBytes.size
                            collected.add(buildProjectFile(relPath, name, rawBytes))
                        }
                    }
                }
            }

            walk(rootDocId, "", 0)
            if (collected.isEmpty()) {
                throw IOException("Selected folder '$rootName' contains no readable project files.")
            }
            Result.success(ScannedFolderPayload(rootName, collected, totalBytes))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun scanLocalDirectory(rootDir: File): Result<ScannedFolderPayload> {
        return try {
            if (!rootDir.exists() || !rootDir.isDirectory) {
                throw IOException("Folder does not exist: ${rootDir.absolutePath}")
            }
            val collected = mutableListOf<ProjectFile>()
            val visitedDirs = mutableSetOf<String>()
            var totalBytes = 0L

            fun walkDir(dir: File, depth: Int) {
                if (collected.size >= MAX_FOLDER_FILES || depth > MAX_WALK_DEPTH) return
                val canonical = runCatching { dir.canonicalPath }.getOrElse { dir.absolutePath }
                if (!visitedDirs.add(canonical)) return
                val children = dir.listFiles()?.sortedBy { it.name } ?: return
                for (child in children) {
                    if (collected.size >= MAX_FOLDER_FILES) break
                    if (child.isDirectory) {
                        if (child.name !in IGNORED_DIRS && !child.name.startsWith(".")) {
                            walkDir(child, depth + 1)
                        }
                    } else if (child.isFile && child.name != ".DS_Store" && child.length() <= MAX_FILE_BYTES) {
                        val relPath = child.relativeTo(rootDir).invariantSeparatorsPath
                        val rawBytes = runCatching {
                            child.inputStream().use { readBytesUpToLimit(it, MAX_FILE_BYTES) }
                        }.getOrNull() ?: continue
                        totalBytes += rawBytes.size
                        collected.add(buildProjectFile(relPath, child.name, rawBytes))
                    }
                }
            }

            walkDir(rootDir, 0)
            if (collected.isEmpty()) {
                throw IOException("Folder '${rootDir.name}' contains no readable project files.")
            }
            Result.success(ScannedFolderPayload(rootDir.name, collected, totalBytes))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun buildProjectFile(relPath: String, name: String, rawBytes: ByteArray): ProjectFile {
        val ext = name.substringAfterLast('.', "").lowercase()
        val isImage = ext in setOf("png", "jpg", "jpeg", "webp", "gif")
        val isBinary = isImage || ext in setOf("so", "jar", "aar", "dex", "class", "o", "a", "zip")
        val content = when {
            isImage -> Base64.encodeToString(rawBytes, Base64.NO_WRAP)
            isBinary -> "[Binary file: ${rawBytes.size} bytes]"
            else -> runCatching { String(rawBytes, Charsets.UTF_8) }.getOrElse { "[Binary content]" }
        }
        return ProjectFile(
            path = relPath,
            name = name,
            content = content,
            isFolder = false,
            module = if (relPath.startsWith("app/")) "app" else "core",
            isBinary = isBinary,
            isDirty = false
        )
    }
}

