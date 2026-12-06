package com.droidstorage.app.storage

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.droidstorage.app.domain.model.FileSource
import com.droidstorage.app.domain.model.ScannedFile
import com.droidstorage.app.domain.model.StorageCategory
import com.droidstorage.app.permissions.StoragePermissionHelper
import com.droidstorage.app.scanner.MediaStoreScanner
import com.droidstorage.app.util.FileCategoryClassifier
import com.droidstorage.app.util.PathUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Queries Android's scoped [MediaStore] collections cleanly respecting runtime permissions
 * granted on Android 10–16 (API 29–36), including Android 14+ partial visual media selection.
 */
class MediaStoreDataSource(
    private val context: Context
) : MediaStoreScanner {

    private val contentResolver: ContentResolver
        get() = context.contentResolver

    override suspend fun scan(
        includeHidden: Boolean,
        onDiscovered: (count: Int, detail: String) -> Unit
    ): List<ScannedFile> = withContext(Dispatchers.IO) {
        val permState = StoragePermissionHelper.checkState(context)
        val results = ArrayList<ScannedFile>(512)
        val seenUris = HashSet<String>(512)

        val collections = buildList {
            if (permState.hasImagesAccess || permState.hasPartialVisualAccess || permState.hasLegacyReadStorage) {
                add(
                    CollectionTarget(
                        label = "Images",
                        contentUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        forcedCategory = StorageCategory.IMAGES
                    )
                )
            }
            if (permState.hasVideoAccess || permState.hasPartialVisualAccess || permState.hasLegacyReadStorage) {
                add(
                    CollectionTarget(
                        label = "Videos",
                        contentUri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        forcedCategory = StorageCategory.VIDEOS
                    )
                )
            }
            if (permState.hasAudioAccess || permState.hasLegacyReadStorage) {
                add(
                    CollectionTarget(
                        label = "Audio",
                        contentUri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        forcedCategory = StorageCategory.AUDIO
                    )
                )
            }
            // Downloads created by apps accessible under scoped storage
            add(
                CollectionTarget(
                    label = "Accessible Downloads",
                    contentUri = MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    forcedCategory = null
                )
            )
            // On Android 10-12 with legacy read access, also inspect non-media public files
            if (permState.hasLegacyReadStorage && permState.sdkInt < 33) {
                add(
                    CollectionTarget(
                        label = "Shared Documents & Archives",
                        contentUri = MediaStore.Files.getContentUri("external"),
                        forcedCategory = null,
                        excludeMediaTypes = true
                    )
                )
            }
        }

        for (target in collections) {
            currentCoroutineContext().ensureActive()
            onDiscovered(results.size, "Scanning MediaStore: ${target.label}")
            queryCollection(
                target = target,
                includeHidden = includeHidden,
                seenUris = seenUris,
                output = results,
                onProgress = { count ->
                    onDiscovered(count, "Scanning MediaStore: ${target.label} ($count files)")
                }
            )
        }

        results
    }

    private suspend fun queryCollection(
        target: CollectionTarget,
        includeHidden: Boolean,
        seenUris: HashSet<String>,
        output: MutableList<ScannedFile>,
        onProgress: (Int) -> Unit
    ) {
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.MediaColumns.IS_PENDING
        )

        val (selection, selectionArgs) = if (target.excludeMediaTypes) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                "${MediaStore.Files.FileColumns.MEDIA_TYPE} = ? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE} = ?" to
                    arrayOf(
                        MediaStore.Files.FileColumns.MEDIA_TYPE_NONE.toString(),
                        MediaStore.Files.FileColumns.MEDIA_TYPE_DOCUMENT.toString()
                    )
            } else {
                "${MediaStore.Files.FileColumns.MEDIA_TYPE} = ?" to
                    arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE_NONE.toString())
            }
        } else {
            "${MediaStore.MediaColumns.IS_PENDING} = 0" to null
        }

        val sortOrder = "${MediaStore.MediaColumns.SIZE} DESC"

        runCatching {
            contentResolver.query(
                target.contentUri,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                val modCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val relPathCol = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                val pendingCol = cursor.getColumnIndex(MediaStore.MediaColumns.IS_PENDING)

                var rowCounter = 0
                while (cursor.moveToNext()) {
                    rowCounter++
                    if (rowCounter % CANCELLATION_BATCH == 0) {
                        currentCoroutineContext().ensureActive()
                    }

                    if (pendingCol >= 0 && cursor.getInt(pendingCol) != 0) {
                        continue
                    }

                    val id = cursor.getLong(idCol)
                    val name = (if (nameCol >= 0) cursor.getString(nameCol) else null)
                        ?.takeIf { it.isNotBlank() } ?: continue

                    val isHidden = PathUtils.isHiddenName(name)
                    if (!includeHidden && isHidden) continue

                    val mimeType = (if (mimeCol >= 0) cursor.getString(mimeCol) else null)
                        .orEmpty()
                        .ifBlank { "application/octet-stream" }

                    // Skip synthetic directory rows returned by MediaStore.Files
                    if (mimeType == "vnd.android.document/directory") continue

                    val rawSize = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    if (rawSize < 0L) continue

                    val modifiedSeconds = if (modCol >= 0) cursor.getLong(modCol) else 0L
                    val modifiedMillis = if (modifiedSeconds > 0L) modifiedSeconds * 1000L else 0L

                    val relPath = PathUtils.cleanRelativePath(
                        if (relPathCol >= 0) cursor.getString(relPathCol) else null
                    )
                    val itemUri = ContentUris.withAppendedId(target.contentUri, id).toString()
                    if (!seenUris.add(itemUri)) continue

                    val category = target.forcedCategory
                        ?: FileCategoryClassifier.classify(name, mimeType)

                    output.add(
                        ScannedFile(
                            id = "ms_${target.label.lowercase()}_$id",
                            uri = itemUri,
                            name = name,
                            displayPath = PathUtils.buildDisplayPath(relPath, name),
                            relativeFolder = relPath,
                            sizeBytes = rawSize,
                            mimeType = mimeType,
                            formatLabel = FileCategoryClassifier.formatLabel(name, mimeType),
                            category = category,
                            lastModifiedMillis = modifiedMillis,
                            source = FileSource.MEDIA_STORE,
                            isHidden = isHidden
                        )
                    )

                    if (output.size % PROGRESS_BATCH == 0) {
                        onProgress(output.size)
                    }
                }
            }
        }
    }

    private data class CollectionTarget(
        val label: String,
        val contentUri: Uri,
        val forcedCategory: StorageCategory?,
        val excludeMediaTypes: Boolean = false
    )

    companion object {
        private const val CANCELLATION_BATCH = 64
        private const val PROGRESS_BATCH = 100
    }
}
