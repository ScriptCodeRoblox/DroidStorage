package com.droidstorage.app.util

import com.droidstorage.app.domain.model.StorageCategory

/**
 * Classifies files into DroidStorage's six core storage categories using MIME types first,
 * falling back to known file extensions (including compound archive extensions like .tar.gz).
 */
object FileCategoryClassifier {

    private val IMAGE_EXTENSIONS = setOf(
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "avif",
        "svg", "ico", "tif", "tiff", "raw", "dng", "cr2", "nef", "arw", "jxl"
    )

    private val VIDEO_EXTENSIONS = setOf(
        "mp4", "mkv", "webm", "mov", "avi", "wmv", "flv", "m4v", "3gp",
        "3g2", "ts", "mts", "m2ts", "mpg", "mpeg", "ogv", "vob"
    )

    private val AUDIO_EXTENSIONS = setOf(
        "mp3", "wav", "flac", "aac", "ogg", "oga", "opus", "m4a", "wma",
        "aiff", "aif", "alac", "amr", "mid", "midi", "mka", "ac3", "dts"
    )

    private val DOCUMENT_EXTENSIONS = setOf(
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp",
        "txt", "md", "markdown", "rtf", "csv", "tsv", "json", "xml", "yaml", "yml",
        "epub", "mobi", "azw3", "html", "htm", "tex", "pages", "numbers", "key",
        "log", "ini", "cfg", "conf", "toml", "kt", "java", "py", "js", "ts", "c", "cpp", "h"
    )

    private val ARCHIVE_EXTENSIONS = setOf(
        "zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "tbz2", "xz", "txz",
        "zst", "lz4", "lzma", "cab", "iso", "img", "dmg", "jar", "war"
    )

    private val COMPOUND_ARCHIVE_SUFFIXES = listOf(
        ".tar.gz", ".tar.bz2", ".tar.xz", ".tar.zst", ".tar.lz4"
    )

    private val INSTALLER_EXTENSIONS = setOf("apk", "apks", "apkm", "xapk", "aab")

    private val TEMPORARY_EXTENSIONS = setOf(
        "tmp", "temp", "bak", "old", "swp", "swo", "dmp", "part", "crdownload", "download"
    )

    private val LOG_EXTENSIONS = setOf("log")

    private val DOCUMENT_MIME_TYPES = setOf(
        "application/pdf",
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.ms-excel",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/vnd.ms-powerpoint",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "application/vnd.oasis.opendocument.text",
        "application/vnd.oasis.opendocument.spreadsheet",
        "application/vnd.oasis.opendocument.presentation",
        "application/rtf",
        "application/json",
        "application/xml",
        "application/epub+zip"
    )

    private val ARCHIVE_MIME_TYPES = setOf(
        "application/zip",
        "application/x-zip-compressed",
        "application/x-rar-compressed",
        "application/vnd.rar",
        "application/x-7z-compressed",
        "application/x-tar",
        "application/gzip",
        "application/x-gzip",
        "application/x-bzip2",
        "application/x-xz",
        "application/zstd",
        "application/x-iso9660-image"
    )

    fun classify(fileName: String, mimeType: String? = null): StorageCategory {
        val normalizedName = fileName.trim().lowercase()
        val normalizedMime = mimeType?.trim()?.lowercase()?.substringBefore(';').orEmpty()

        // Compound archive names take precedence over generic suffixes
        if (COMPOUND_ARCHIVE_SUFFIXES.any { normalizedName.endsWith(it) }) {
            return StorageCategory.ARCHIVES
        }

        // Check authoritative MIME families first
        if (normalizedMime.isNotEmpty() && normalizedMime != "application/octet-stream") {
            when {
                normalizedMime.startsWith("image/") -> return StorageCategory.IMAGES
                normalizedMime.startsWith("video/") -> return StorageCategory.VIDEOS
                normalizedMime.startsWith("audio/") -> return StorageCategory.AUDIO
                normalizedMime == "application/vnd.android.package-archive" -> return StorageCategory.OTHER
                normalizedMime in DOCUMENT_MIME_TYPES || normalizedMime.startsWith("text/") ->
                    return StorageCategory.DOCUMENTS
                normalizedMime in ARCHIVE_MIME_TYPES -> return StorageCategory.ARCHIVES
            }
        }

        val extension = PathUtils.extractExtension(fileName)
        return when {
            extension in IMAGE_EXTENSIONS -> StorageCategory.IMAGES
            extension in VIDEO_EXTENSIONS -> StorageCategory.VIDEOS
            extension in AUDIO_EXTENSIONS -> StorageCategory.AUDIO
            extension in ARCHIVE_EXTENSIONS -> StorageCategory.ARCHIVES
            extension in DOCUMENT_EXTENSIONS -> StorageCategory.DOCUMENTS
            else -> StorageCategory.OTHER
        }
    }

    fun isInstallerPackage(fileName: String, mimeType: String? = null): Boolean {
        val ext = PathUtils.extractExtension(fileName)
        if (ext in INSTALLER_EXTENSIONS) return true
        return mimeType?.lowercase()?.substringBefore(';') ==
            "application/vnd.android.package-archive"
    }

    fun isTemporaryOrBackupFile(fileName: String): Boolean {
        val lower = fileName.trim().lowercase()
        val ext = PathUtils.extractExtension(lower)
        return ext in TEMPORARY_EXTENSIONS ||
            lower.endsWith("~") ||
            lower.startsWith("~$") ||
            lower == "thumbs.db" ||
            lower == ".ds_store"
    }

    fun isLogFile(fileName: String): Boolean {
        val ext = PathUtils.extractExtension(fileName)
        return ext in LOG_EXTENSIONS
    }

    fun formatLabel(fileName: String, mimeType: String? = null): String {
        val lower = fileName.trim().lowercase()
        val compound = COMPOUND_ARCHIVE_SUFFIXES.firstOrNull { lower.endsWith(it) }
        if (compound != null) {
            return compound.removePrefix(".").uppercase()
        }
        val ext = PathUtils.extractExtension(fileName)
        if (ext.isNotEmpty()) return ext.uppercase()

        val subtype = mimeType?.substringAfter('/', "")?.substringBefore(';').orEmpty()
        return if (subtype.isNotEmpty() && subtype != "octet-stream") {
            subtype.take(8).uppercase()
        } else {
            "FILE"
        }
    }
}
