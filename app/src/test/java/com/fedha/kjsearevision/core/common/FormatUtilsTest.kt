package com.fedha.kjsearevision.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatUtilsTest {

    @Test
    fun `formats file sizes accurately`() {
        assertEquals("Size unknown", FormatUtils.formatFileSize(null))
        assertEquals("Size unknown", FormatUtils.formatFileSize(0L))
        assertEquals("512 B", FormatUtils.formatFileSize(512L))
        assertEquals("14 KB", FormatUtils.formatFileSize(14L * 1024L))
        assertEquals("20.3 MB", FormatUtils.formatFileSize(21_276_027L))
    }

    @Test
    fun `sanitizes filenames deterministically`() {
        assertEquals(
            "integrated-science-2025-paper-1-question_paper.pdf",
            FormatUtils.sanitizeFileName("integrated-science-2025-paper-1-question_paper")
        )
        assertEquals(
            "unsafe____name.pdf",
            FormatUtils.sanitizeFileName("Unsafe/../Name")
        )
    }

    @Test
    fun `formats iso dates safely`() {
        assertEquals("invalid-date", FormatUtils.formatIsoDate("invalid-date"))
        assertEquals(null, FormatUtils.formatIsoDate(""))
    }
}
