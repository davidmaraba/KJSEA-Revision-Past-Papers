package com.fedha.kjsearevision.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeUrlResolverTest {

    private val baseUrl = "https://kjsea.jorabtravel.com/"

    @Test
    fun `resolves relative path with spaces safely`() {
        val resolved = SafeUrlResolver.resolvePdfUrl(baseUrl, "agriculture/AGR NUT KJSEA 2025.pdf")
        assertEquals(
            "https://kjsea.jorabtravel.com/agriculture/AGR%20NUT%20KJSEA%202025.pdf",
            resolved
        )
    }

    @Test
    fun `avoids double encoding already percent-encoded path`() {
        val resolved = SafeUrlResolver.resolvePdfUrl(baseUrl, "maths/MAT%20KJSEA%202025.pdf")
        assertEquals(
            "https://kjsea.jorabtravel.com/maths/MAT%20KJSEA%202025.pdf",
            resolved
        )
    }

    @Test
    fun `resolves nested marking scheme path with leading slash`() {
        val resolved = SafeUrlResolver.resolvePdfUrl(
            baseUrl,
            "/int_science/paper1/markingscheme/2025-ms.pdf"
        )
        assertEquals(
            "https://kjsea.jorabtravel.com/int_science/paper1/markingscheme/2025-ms.pdf",
            resolved
        )
    }

    @Test
    fun `allows absolute https urls`() {
        val url = "https://kjsea.jorabtravel.com/cre/CRE.pdf"
        assertEquals(url, SafeUrlResolver.resolvePdfUrl(baseUrl, url))
    }

    @Test
    fun `rejects unsafe schemes`() {
        assertNull(SafeUrlResolver.resolvePdfUrl(baseUrl, "http://kjsea.jorabtravel.com/a.pdf"))
        assertNull(SafeUrlResolver.resolvePdfUrl(baseUrl, "file:///etc/passwd"))
        assertNull(SafeUrlResolver.resolvePdfUrl(baseUrl, "javascript:alert(1)"))
        assertNull(SafeUrlResolver.resolvePdfUrl(baseUrl, "data:application/pdf;base64,abc"))
        assertNull(SafeUrlResolver.resolvePdfUrl(baseUrl, "content://media/external/file/1"))
        assertNull(SafeUrlResolver.resolvePdfUrl(baseUrl, "//evil.example/paper.pdf"))
    }

    @Test
    fun `rejects path traversal and blank paths`() {
        assertNull(SafeUrlResolver.resolvePdfUrl(baseUrl, "../secret.pdf"))
        assertNull(SafeUrlResolver.resolvePdfUrl(baseUrl, "maths/../../etc/passwd"))
        assertNull(SafeUrlResolver.resolvePdfUrl(baseUrl, "   "))
        assertNull(SafeUrlResolver.resolvePdfUrl(baseUrl, null))
    }

    @Test
    fun `rejects non-https base url`() {
        assertNull(SafeUrlResolver.resolvePdfUrl("http://kjsea.jorabtravel.com/", "cre/CRE.pdf"))
    }

    @Test
    fun `isSafeHttpsUrl validates schemes correctly`() {
        assertTrue(SafeUrlResolver.isSafeHttpsUrl("https://kjsea.jorabtravel.com/cre/CRE.pdf"))
        assertFalse(SafeUrlResolver.isSafeHttpsUrl("http://kjsea.jorabtravel.com/cre/CRE.pdf"))
        assertFalse(SafeUrlResolver.isSafeHttpsUrl("javascript:void(0)"))
        assertFalse(SafeUrlResolver.isSafeHttpsUrl(""))
    }
}
