package com.droidstorage.app.storage

import android.app.RecoverableSecurityException
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.droidstorage.app.domain.model.DeletionResult
import com.droidstorage.app.domain.model.FileSource
import com.droidstorage.app.domain.model.ScannedFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Encapsulates OS-compliant file opening and user-confirmed deletion across MediaStore
 * (Android 10 RecoverableSecurityException + Android 11+ MediaStore.createDeleteRequest)
 * and Storage Access Framework (DocumentsContract.deleteDocument).
 */
class FileOperationsManager(
    private val context: Context
) {

    /**
     * Opens a file using an external Android viewer app via [Intent.ACTION_VIEW].
     * Grants temporary read URI permission only to the target viewer.
     */
    fun openFile(file: ScannedFile): Result<Unit> {
        return runCatching {
            val uri = Uri.parse(file.uri)
            val effectiveMime = file.mimeType.takeIf { it.isNotBlank() } ?: "*/*"
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, effectiveMime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(viewIntent)
            } catch (_: ActivityNotFoundException) {
                val chooserIntent = Intent.createChooser(
                    Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "*/*")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    },
                    "Open ${file.name}"
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooserIntent)
            }
        }
    }

    /**
     * Deletes SAF documents directly (must ONLY be invoked after explicit in-app confirmation).
     * For MediaStore items:
     * - On Android 11+ (API 30+): marks URIs in [DeletionResult.requiresSystemConfirmationUris]
     *   so the UI invokes [MediaStore.createDeleteRequest] system dialog.
     * - On Android 10 (API 29): attempts contentResolver.delete(), falling back to
     *   [requiresSystemConfirmationUris] when the OS throws [RecoverableSecurityException].
     */
    suspend fun deleteFiles(files: List<ScannedFile>): DeletionResult = withContext(Dispatchers.IO) {
        val deleted = mutableListOf<String>()
        val failed = linkedMapOf<String, String>()
        val needsSystemConfirm = mutableListOf<String>()
        var freedBytes = 0L

        val resolver = context.contentResolver

        for (file in files) {
            val uri = Uri.parse(file.uri)
            when (file.source) {
                FileSource.SAF_TREE -> {
                    try {
                        val success = DocumentsContract.deleteDocument(resolver, uri)
                        if (success) {
                            deleted.add(file.uri)
                            freedBytes += file.sizeBytes
                        } else {
                            failed[file.uri] = "Folder provider refused to delete ${file.name}"
                        }
                    } catch (se: SecurityException) {
                        failed[file.uri] = "Read-only folder permission: ${se.message ?: "write access denied"}"
                    } catch (t: Throwable) {
                        failed[file.uri] = t.message ?: "Unable to delete ${file.name}"
                    }
                }

                FileSource.MEDIA_STORE -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        // Android 11–16 guarantees explicit OS-level user confirmation batch dialog
                        needsSystemConfirm.add(file.uri)
                    } else {
                        // Android 10 (API 29)
                        try {
                            val rows = resolver.delete(uri, null, null)
                            if (rows > 0) {
                                deleted.add(file.uri)
                                freedBytes += file.sizeBytes
                            } else {
                                failed[file.uri] = "File not found or already removed"
                            }
                        } catch (_: RecoverableSecurityException) {
                            needsSystemConfirm.add(file.uri)
                        } catch (se: SecurityException) {
                            failed[file.uri] = "Permission required: ${se.message ?: "denied"}"
                        } catch (t: Throwable) {
                            failed[file.uri] = t.message ?: "Unable to delete ${file.name}"
                        }
                    }
                }
            }
        }

        DeletionResult(
            deletedUris = deleted,
            failedUris = failed,
            freedBytes = freedBytes,
            requiresSystemConfirmationUris = needsSystemConfirm
        )
    }

    /**
     * Creates an OS [IntentSender] for deleting MediaStore URIs with native Android user approval.
     */
    fun buildMediaStoreDeleteIntentSender(uriStrings: List<String>): Result<IntentSender> {
        return runCatching {
            val uris = uriStrings.map { Uri.parse(it) }
            require(uris.isNotEmpty()) { "No URIs supplied for delete request" }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                MediaStore.createDeleteRequest(context.contentResolver, uris).intentSender
            } else {
                // On API 29, RecoverableSecurityException provides an IntentSender per item
                try {
                    context.contentResolver.delete(uris.first(), null, null)
                    throw IllegalStateException("File was deleted directly without system prompt.")
                } catch (rse: RecoverableSecurityException) {
                    rse.userAction.actionIntent.intentSender
                }
            }
        }
    }
}
