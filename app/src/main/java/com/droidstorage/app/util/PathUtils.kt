package com.droidstorage.app.util

/**
 * Pure string helpers for extracting extensions, cleaning display paths, and identifying dotfiles.
 */
object PathUtils {

    fun extractExtension(fileName: String): String {
        val trimmed = fileName.trim()
        if (trimmed.isEmpty()) return ""
        val lastSlash = maxOf(trimmed.lastIndexOf('/'), trimmed.lastIndexOf('\\'))
        val base = if (lastSlash >= 0) trimmed.substring(lastSlash + 1) else trimmed
        val dot = base.lastIndexOf('.')
        if (dot <= 0 || dot == base.lastIndex) return ""
        return base.substring(dot + 1).lowercase()
    }

    fun isHiddenName(name: String): Boolean {
        return name.trim().startsWith(".")
    }

    fun cleanRelativePath(relativePath: String?): String {
        if (relativePath.isNullOrBlank()) return "Shared Storage"
        return relativePath
            .replace('\\', '/')
            .trim('/')
            .ifEmpty { "Shared Storage" }
    }

    fun buildDisplayPath(parentPath: String?, fileName: String): String {
        val cleanParent = parentPath?.replace('\\', '/')?.trim('/').orEmpty()
        return if (cleanParent.isEmpty()) fileName else "$cleanParent/$fileName"
    }

    fun shortenMiddle(text: String, maxLength: Int = 46): String {
        if (text.length <= maxLength || maxLength < 8) return text
        val head = (maxLength - 1) / 2
        val tail = maxLength - 1 - head
        return text.take(head) + "…" + text.takeLast(tail)
    }

    fun shortHash(fullHash: String, length: Int = 12): String {
        return fullHash.take(length).uppercase()
    }
}
