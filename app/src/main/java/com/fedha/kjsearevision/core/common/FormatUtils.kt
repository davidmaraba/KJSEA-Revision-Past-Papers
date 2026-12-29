package com.fedha.kjsearevision.core.common

import java.text.DecimalFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

object FormatUtils {

    private val oneDecimal = DecimalFormat("#,##0.#")

    fun formatFileSize(bytes: Long?): String {
        if (bytes == null || bytes <= 0L) return "Size unknown"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> "${oneDecimal.format(gb)} GB"
            mb >= 1.0 -> "${oneDecimal.format(mb)} MB"
            kb >= 1.0 -> "${oneDecimal.format(kb)} KB"
            else -> "$bytes B"
        }
    }

    fun formatEpochMillis(epochMillis: Long): String {
        if (epochMillis <= 0L) return "Never"
        val instant = Instant.ofEpochMilli(epochMillis)
        val localDateTime = instant.atZone(ZoneId.systemDefault()).toLocalDateTime()
        return localDateTime.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))
    }

    fun formatIsoDate(isoDate: String?): String? {
        if (isoDate.isNullOrBlank()) return null
        return runCatching {
            val date = LocalDate.parse(isoDate.trim().take(10))
            date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
        }.getOrElse { isoDate.trim() }
    }

    fun sanitizeFileName(id: String): String {
        return id.lowercase().replace(Regex("[^a-z0-9_-]"), "_") + ".pdf"
    }
}
