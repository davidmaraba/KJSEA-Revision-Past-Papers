package com.fedha.kjsearevision.core.util

import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

/**
 * Validates downloaded PDF files without loading the whole file into memory.
 */
object PdfFileValidator {

    private val PDF_MAGIC = byteArrayOf('%'.code.toByte(), 'P'.code.toByte(), 'D'.code.toByte(), 'F'.code.toByte(), '-'.code.toByte())
    private const val HEADER_SCAN_BYTES = 1024

    fun isValidPdfFile(file: File, expectedContentLength: Long? = null): Boolean {
        if (!file.exists() || !file.isFile) return false
        val actualLength = file.length()
        if (actualLength < PDF_MAGIC.size.toLong()) return false
        if (expectedContentLength != null && expectedContentLength > 0L && actualLength != expectedContentLength) {
            return false
        }
        return hasPdfHeader(file)
    }

    fun hasPdfHeader(file: File): Boolean {
        return runCatching {
            FileInputStream(file).use { input ->
                val buffer = ByteArray(HEADER_SCAN_BYTES)
                val read = input.read(buffer)
                if (read < PDF_MAGIC.size) return false
                containsSubsequence(buffer, read, PDF_MAGIC)
            }
        }.getOrDefault(false)
    }

    fun verifySha256(file: File, expectedHex: String?): Boolean {
        if (expectedHex.isNullOrBlank()) return true
        val actual = runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { input ->
                val buf = ByteArray(8192)
                var read: Int
                while (input.read(buf).also { read = it } != -1) {
                    digest.update(buf, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull() ?: return false
        return actual.equals(expectedHex.trim(), ignoreCase = true)
    }

    private fun containsSubsequence(haystack: ByteArray, length: Int, needle: ByteArray): Boolean {
        val maxStart = length - needle.size
        for (i in 0..maxStart) {
            var match = true
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) {
                    match = false
                    break
                }
            }
            if (match) return true
        }
        return false
    }
}
