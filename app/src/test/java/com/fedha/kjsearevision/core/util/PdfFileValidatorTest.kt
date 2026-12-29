package com.fedha.kjsearevision.core.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PdfFileValidatorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `accepts valid pdf header and matching content length`() {
        val file = tempFolder.newFile("valid.pdf")
        val content = "%PDF-1.7\n1 0 obj\n<<>>\nendobj\n%%EOF".toByteArray()
        file.writeBytes(content)

        assertTrue(PdfFileValidator.isValidPdfFile(file, expectedContentLength = content.size.toLong()))
    }

    @Test
    fun `rejects truncated file when expected content length mismatches`() {
        val file = tempFolder.newFile("partial.pdf")
        file.writeBytes("%PDF-1.7\npartial".toByteArray())

        assertFalse(PdfFileValidator.isValidPdfFile(file, expectedContentLength = 10_000L))
    }

    @Test
    fun `rejects html error page masquerading as pdf`() {
        val file = tempFolder.newFile("fake.pdf")
        file.writeText("<!DOCTYPE html><html><body>404 Not Found</body></html>")

        assertFalse(PdfFileValidator.isValidPdfFile(file))
    }

    @Test
    fun `rejects empty file`() {
        val file = tempFolder.newFile("empty.pdf")
        assertFalse(PdfFileValidator.isValidPdfFile(file))
    }

    @Test
    fun `verifies sha256 when provided`() {
        val file = tempFolder.newFile("hash.pdf")
        file.writeBytes("hello".toByteArray())
        val expected = "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824"

        assertTrue(PdfFileValidator.verifySha256(file, expected))
        assertFalse(PdfFileValidator.verifySha256(file, "deadbeef"))
        assertTrue(PdfFileValidator.verifySha256(file, null))
    }
}
