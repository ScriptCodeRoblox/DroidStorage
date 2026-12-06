package com.droidstorage.app.storage

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import com.droidstorage.app.domain.model.ExplorerEntry
import com.droidstorage.app.domain.model.FileSource
import com.droidstorage.app.domain.model.SafFolderInfo
import com.droidstorage.app.domain.model.ScannedFile
import com.droidstorage.app.domain.model.StorageCategory
import com.droidstorage.app.scanner.SafTreeScanner
import com.droidstorage.app.util.FileCategoryClassifier
import com.droidstorage.app.util.PathUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Storage Access Framework (SAF) data source using direct [DocumentsContract] cursor queries
 * and an iterative traversal stack for fast, stack-safe scanning across Android 10–16.
 */
class SafStorageDataSource(
    private val context: Context
) : SafTreeScanner {

    private val contentResolver: ContentResolver
        get() = context.contentResolver

    suspend fun getPersistedFolders(): List<SafFolderInfo> = withContext(Dispatchers.IO) {
        contentResolver.persistedUriPermissions
            .filter { it.isReadPermission }
            .mapNotNull { permission ->
                val uri = permission.uri
                if (!DocumentsContract.isTreeUri(uri)) return@mapNotNull null
                val name = resolveTreeDisplayName(uri)
                SafFolderInfo(
                    treeUri = uri.toString(),
                    displayName = name,
                    canRead = permission.isReadPermission,
                    canWrite = permission.isWritePermission,
                    grantedAtMillis = permission.persistedTime
                )
            }
            .sortedBy { it.displayName.lowercase() }
    }

    suspend fun persistPermission(treeUriString: String): Result<SafFolderInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(treeUriString)
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                try {
                    contentResolver.takePersistableUriPermission(uri, flags)
                } catch (_: SecurityException) {
                    // Some read-only document providers only offer read grants
                    contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val persisted = contentResolver.persistedUriPermissions
                    .firstOrNull { it.uri == uri }
                SafFolderInfo(
                    treeUri = uri.toString(),
                    displayName = resolveTreeDisplayName(uri),
                    canRead = persisted?.isReadPermission ?: true,
                    canWrite = persisted?.isWritePermission ?: false,
                    grantedAtMillis = persisted?.persistedTime ?: System.currentTimeMillis()
                )
            }
        }

    suspend fun releasePermission(treeUriString: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(treeUriString)
                val existing = contentResolver.persistedUriPermissions
                    .firstOrNull { it.uri == uri }
                if (existing != null) {
                    var flags = 0
                    if (existing.isReadPermission) flags = flags or Intent.FLAG_GRANT_READ_URI_PERMISSION
                    if (existing.isWritePermission) flags = flags or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    if (flags != 0) {
                        contentResolver.releasePersistableUriPermission(uri, flags)
                    }
                }
            }
        }

    override suspend fun scanFolder(
        folder: SafFolderInfo,
        includeHidden: Boolean,
        onDiscovered: (count: Int, detail: String) -> Unit
    ): List<ScannedFile> = withContext(Dispatchers.IO) {
        val treeUri = Uri.parse(folder.treeUri)
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val results = ArrayList<ScannedFile>(256)
        val visitedDocIds = HashSet<String>()

        data class DirFrame(val docId: String, val relativePath: String, val depth: Int)

        val stack = ArrayDeque<DirFrame>()
        stack.addLast(DirFrame(rootDocId, folder.displayName, 0))

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )

        while (stack.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val frame = stack.removeLast()
            if (frame.depth > MAX_TRAVERSAL_DEPTH) continue
            if (!visitedDocIds.add(frame.docId)) continue

            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, frame.docId)

            runCatching {
                contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val modCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                    var rowCount = 0
                    while (cursor.moveToNext()) {
                        rowCount++
                        if (rowCount % CANCELLATION_BATCH == 0) {
                            currentCoroutineContext().ensureActive()
                        }

                        val docId = (if (idCol >= 0) cursor.getString(idCol) else null) ?: continue
                        val name = (if (nameCol >= 0) cursor.getString(nameCol) else null)
                            ?.takeIf { it.isNotBlank() } ?: continue

                        val isHidden = PathUtils.isHiddenName(name)
                        if (!includeHidden && isHidden) continue

                        val mimeType = (if (mimeCol >= 0) cursor.getString(mimeCol) else null)
                            .orEmpty()
                            .ifBlank { "application/octet-stream" }

                        if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                            stack.addLast(
                                DirFrame(
                                    docId = docId,
                                    relativePath = PathUtils.buildDisplayPath(frame.relativePath, name),
                                    depth = frame.depth + 1
                                )
                            )
                            continue
                        }

                        val size = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) {
                            cursor.getLong(sizeCol).coerceAtLeast(0L)
                        } else {
                            0L
                        }
                        val modified = if (modCol >= 0 && !cursor.isNull(modCol)) {
                            cursor.getLong(modCol).coerceAtLeast(0L)
                        } else {
                            0L
                        }

                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId).toString()
                        val category = FileCategoryClassifier.classify(name, mimeType)

                        results.add(
                            ScannedFile(
                                id = "saf_${docUri.hashCode()}_${results.size}",
                                uri = docUri,
                                name = name,
                                displayPath = PathUtils.buildDisplayPath(frame.relativePath, name),
                                relativeFolder = frame.relativePath,
                                sizeBytes = size,
                                mimeType = mimeType,
                                formatLabel = FileCategoryClassifier.formatLabel(name, mimeType),
                                category = category,
                                lastModifiedMillis = modified,
                                source = FileSource.SAF_TREE,
                                isHidden = isHidden,
                                treeRootUri = folder.treeUri
                            )
                        )

                        if (results.size % PROGRESS_BATCH == 0) {
                            onDiscovered(results.size, "${results.size} files in ${frame.relativePath}")
                        }
                    }
                }
            }
        }

        results
    }

    suspend fun listDirectory(
        treeRootUriString: String,
        directoryUriString: String,
        includeHidden: Boolean
    ): Result<List<ExplorerEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val treeUri = Uri.parse(treeRootUriString)
            val dirUri = Uri.parse(directoryUriString)
            val dirDocId = if (directoryUriString == treeRootUriString) {
                DocumentsContract.getTreeDocumentId(treeUri)
            } else {
                DocumentsContract.getDocumentId(dirUri)
            }
            val parentDisplay = formatDocIdPath(dirDocId)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, dirDocId)

            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            )

            val entries = mutableListOf<ExplorerEntry>()
            contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (cursor.moveToNext()) {
                    currentCoroutineContext().ensureActive()
                    val docId = (if (idCol >= 0) cursor.getString(idCol) else null) ?: continue
                    val name = (if (nameCol >= 0) cursor.getString(nameCol) else null)
                        ?.takeIf { it.isNotBlank() } ?: continue

                    val isHidden = PathUtils.isHiddenName(name)
                    if (!includeHidden && isHidden) continue

                    val mimeType = (if (mimeCol >= 0) cursor.getString(mimeCol) else null)
                        .orEmpty()
                        .ifBlank { "application/octet-stream" }

                    val isDir = mimeType == DocumentsContract.Document.MIME_TYPE_DIR
                    val size = if (!isDir && sizeCol >= 0 && !cursor.isNull(sizeCol)) {
                        cursor.getLong(sizeCol).coerceAtLeast(0L)
                    } else {
                        0L
                    }
                    val modified = if (modCol >= 0 && !cursor.isNull(modCol)) {
                        cursor.getLong(modCol).coerceAtLeast(0L)
                    } else {
                        0L
                    }
                    val itemUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId).toString()

                    entries.add(
                        ExplorerEntry(
                            id = "exp_${docId.hashCode()}_${entries.size}",
                            uri = itemUri,
                            name = name,
                            displayPath = PathUtils.buildDisplayPath(parentDisplay, name),
                            isDirectory = isDir,
                            sizeBytes = size,
                            mimeType = mimeType,
                            formatLabel = if (isDir) "FOLDER" else FileCategoryClassifier.formatLabel(name, mimeType),
                            category = if (isDir) StorageCategory.OTHER else FileCategoryClassifier.classify(name, mimeType),
                            lastModifiedMillis = modified,
                            source = FileSource.SAF_TREE,
                            isHidden = isHidden,
                            treeRootUri = treeRootUriString
                        )
                    )
                }
            }
            entries
        }
    }

    private fun resolveTreeDisplayName(treeUri: Uri): String {
        val docFileName = runCatching {
            DocumentFile.fromTreeUri(context, treeUri)?.name
        }.getOrNull()
        if (!docFileName.isNullOrBlank()) return docFileName

        return runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            formatDocIdPath(docId).substringAfterLast('/').ifBlank { docId }
        }.getOrDefault("Granted Folder")
    }

    private fun formatDocIdPath(docId: String): String {
        val afterColon = docId.substringAfter(':', docId)
        return PathUtils.cleanRelativePath(afterColon)
    }

    companion object {
        private const val MAX_TRAVERSAL_DEPTH = 32
        private const val CANCELLATION_BATCH = 64
        private const val PROGRESS_BATCH = 100
    }
}
